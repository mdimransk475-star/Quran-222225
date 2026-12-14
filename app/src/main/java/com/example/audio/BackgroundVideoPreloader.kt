package com.example.audio

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Immutable snapshot driving the GPU-composited TextureView layers in [PersistentCinematicBackgroundHost].
 */
data class DoubleBufferVideoState(
    /** Which slot (0 or 1) is currently visible on top, or -1 if no video is ready yet. */
    val activeSlot: Int = -1,
    val slot0Url: String = "",
    val slot1Url: String = "",
    val slot0Ready: Boolean = false,
    val slot1Ready: Boolean = false,
    val slot0VideoSize: Pair<Int, Int> = 0 to 0,
    val slot1VideoSize: Pair<Int, Int> = 0 to 0,
    /** True while a selected video stream is preparing or actively buffering. */
    val isBuffering: Boolean = false,
    /** The video URL currently loading/buffering (empty when idle or ready). */
    val loadingUrl: String = ""
) {
    val hasActiveVideo: Boolean
        get() = (activeSlot == 0 && slot0Ready) || (activeSlot == 1 && slot1Ready)
}

/**
 * Low-latency muted background video engine optimized for instant switching and smooth playback.
 *
 * Design:
 * - Immediately aborts/stops/resets/releases any previous video stream on switch so 100% of network
 *   bandwidth and hardware video decoder resources go directly to the newly selected video.
 * - Exposes [DoubleBufferVideoState.isBuffering] and [DoubleBufferVideoState.loadingUrl] so the
 *   background selector and corner indicator provide instant visual feedback while loading.
 * - Starts muted looping playback immediately upon onPrepared with a crisp 200ms fade-in.
 * - Caches local file copies of uploaded content:// URIs in app cache + memory map so switching
 *   between uploaded videos never re-reads large files from ContentResolver/storage.
 */
class BackgroundVideoPreloader(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val localVideoCacheDir = File(appContext.cacheDir, "bg_video_cache").apply { mkdirs() }
    private val resolvedSourceCache = ConcurrentHashMap<String, String>()

    private class VideoSlot(val index: Int) {
        @Volatile var mediaPlayer: MediaPlayer? = null
        @Volatile var surfaceTexture: SurfaceTexture? = null
        @Volatile var surface: Surface? = null
        @Volatile var url: String = ""
        @Volatile var isPrepared: Boolean = false
        @Volatile var isReady: Boolean = false
        @Volatile var generation: Long = 0L
        var prepareJob: Job? = null
        var readyFallbackJob: Job? = null
        var cleanupJob: Job? = null
    }

    private val slots = arrayOf(VideoSlot(0), VideoSlot(1))
    private var activeSlotIndex: Int = -1
    private var requestedUrl: String = ""
    private var isBufferingFlag: Boolean = false
    private var loadingUrlFlag: String = ""
    private var wantsPlay: Boolean = true
    private var autoPlayEnabled: Boolean = true
    private var globalGeneration: Long = 0L

    private val _doubleBufferState = MutableStateFlow(DoubleBufferVideoState())
    val doubleBufferState: StateFlow<DoubleBufferVideoState> = _doubleBufferState.asStateFlow()

    // Legacy compatibility flows for any observer still referencing single-stream flags
    private val _isVideoReady = MutableStateFlow(false)
    val isVideoReady: StateFlow<Boolean> = _isVideoReady.asStateFlow()

    private val _videoSize = MutableStateFlow(0 to 0)
    val videoSize: StateFlow<Pair<Int, Int>> = _videoSize.asStateFlow()

    fun setAutoPlayEnabled(enabled: Boolean) {
        autoPlayEnabled = enabled
        if (enabled) {
            wantsPlay = true
            startActiveSlotSafely()
        } else {
            pause()
        }
    }

    fun preloadVideo(videoUrl: String, forceReload: Boolean = false) {
        val cleanUrl = videoUrl.trim()
        if (cleanUrl.isEmpty()) {
            abortAllStreamsAndShowPoster()
            return
        }

        // Already displaying this exact URL cleanly
        val currentActive = slots.getOrNull(activeSlotIndex)
        if (!forceReload && currentActive != null && currentActive.url == cleanUrl && currentActive.mediaPlayer != null) {
            requestedUrl = cleanUrl
            if (currentActive.isPrepared && (wantsPlay || autoPlayEnabled)) {
                startSlotSafely(currentActive)
            }
            return
        }

        // Already actively loading this exact URL on a slot
        if (!forceReload && requestedUrl == cleanUrl) {
            val matching = slots.firstOrNull { it.url == cleanUrl && (it.prepareJob?.isActive == true || it.mediaPlayer != null) }
            if (matching != null) {
                if (matching.isReady) {
                    promoteSlotToActive(matching)
                }
                return
            }
        }

        requestedUrl = cleanUrl
        wantsPlay = wantsPlay || autoPlayEnabled
        isBufferingFlag = true
        loadingUrlFlag = cleanUrl

        val targetSlotIndex = when (activeSlotIndex) {
            0 -> 1
            else -> 0
        }
        val generation = ++globalGeneration

        // Immediately abort & release EVERY existing video stream so 100% of network bandwidth
        // and hardware decoder capacity immediately goes to the newly selected video.
        activeSlotIndex = -1
        slots.forEach { slot ->
            slot.prepareJob?.cancel()
            slot.prepareJob = null
            slot.readyFallbackJob?.cancel()
            slot.readyFallbackJob = null
            slot.cleanupJob?.cancel()
            slot.cleanupJob = null

            val oldMp = slot.mediaPlayer
            slot.mediaPlayer = null
            slot.isPrepared = false
            slot.isReady = false
            slot.url = if (slot.index == targetSlotIndex) cleanUrl else ""
            slot.generation = if (slot.index == targetSlotIndex) generation else ++globalGeneration
            abortAndReleasePlayerImmediately(oldMp)
        }

        val targetSlot = slots[targetSlotIndex]
        publishState()

        targetSlot.prepareJob = scope.launch {
            val resolvedSource = withContext(Dispatchers.IO) {
                resolveCachedSourceOffMain(cleanUrl)
            }
            if (!isActive || targetSlot.generation != generation || requestedUrl != cleanUrl) {
                return@launch
            }

            // Construct and prepare MediaPlayer entirely on Dispatchers.IO so UI buttons never stutter
            val createdMp = withContext(Dispatchers.IO) {
                createAndPreparePlayerOffMain(targetSlot, resolvedSource, cleanUrl, generation)
            }
            if (createdMp == null) {
                if (targetSlot.generation == generation && requestedUrl == cleanUrl) {
                    isBufferingFlag = false
                    loadingUrlFlag = ""
                    publishState()
                }
                return@launch
            }
            if (!isActive || targetSlot.generation != generation || requestedUrl != cleanUrl) {
                abortAndReleasePlayerImmediately(createdMp)
                return@launch
            }
            targetSlot.mediaPlayer = createdMp
        }
    }

    private fun createAndPreparePlayerOffMain(
        slot: VideoSlot,
        resolvedSource: String,
        originalUrl: String,
        generation: Long
    ): MediaPlayer? {
        val mp = try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                setOnVideoSizeChangedListener { preparedMp, width, height ->
                    if (slot.generation == generation && slot.mediaPlayer === preparedMp && width > 0 && height > 0) {
                        scope.launch {
                            updateSlotVideoSize(slot.index, width to height)
                        }
                    }
                }
                setOnInfoListener { preparedMp, what, _ ->
                    if (slot.generation == generation && slot.mediaPlayer === preparedMp) {
                        when (what) {
                            MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> {
                                scope.launch {
                                    markSlotReadyAndPromote(slot, generation, originalUrl)
                                }
                            }
                            MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                                scope.launch {
                                    if (slot.generation == generation && requestedUrl == originalUrl) {
                                        isBufferingFlag = true
                                        loadingUrlFlag = originalUrl
                                        publishState()
                                    }
                                }
                            }
                            MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                                scope.launch {
                                    if (slot.generation == generation && requestedUrl == originalUrl) {
                                        isBufferingFlag = false
                                        loadingUrlFlag = ""
                                        publishState()
                                    }
                                }
                            }
                        }
                    }
                    false
                }
                setOnPreparedListener { prepared ->
                    scope.launch {
                        if (slot.generation != generation || slot.mediaPlayer !== prepared || requestedUrl != originalUrl) {
                            return@launch
                        }
                        slot.isPrepared = true
                        withContext(Dispatchers.IO) {
                            try {
                                slot.surface?.takeIf { it.isValid }?.let { prepared.setSurface(it) }
                                prepared.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                                prepared.isLooping = true
                                prepared.setVolume(0f, 0f)
                                if (wantsPlay || autoPlayEnabled) {
                                    prepared.start()
                                } else {
                                    prepared.seekTo(0)
                                }
                            } catch (_: Throwable) {
                            }
                        }
                        // Fast 60ms fallback in case hardware/emulator decoder does not emit VIDEO_RENDERING_START
                        slot.readyFallbackJob?.cancel()
                        slot.readyFallbackJob = scope.launch {
                            delay(60L)
                            markSlotReadyAndPromote(slot, generation, originalUrl)
                        }
                    }
                }
                setOnErrorListener { erroredMp, _, _ ->
                    scope.launch {
                        if (slot.generation == generation && slot.mediaPlayer === erroredMp) {
                            slot.isPrepared = false
                            slot.isReady = false
                            slot.mediaPlayer = null
                            if (requestedUrl == originalUrl) {
                                isBufferingFlag = false
                                loadingUrlFlag = ""
                            }
                            abortAndReleasePlayerImmediately(erroredMp)
                            publishState()
                        }
                    }
                    true
                }
            }
        } catch (_: Throwable) {
            return null
        }

        return try {
            slot.surface?.takeIf { it.isValid }?.let { mp.setSurface(it) }
            if (resolvedSource.startsWith("content://") || resolvedSource.startsWith("file://")) {
                mp.setDataSource(appContext, Uri.parse(resolvedSource))
            } else {
                mp.setDataSource(resolvedSource)
            }
            mp.prepareAsync()
            mp
        } catch (_: Throwable) {
            abortAndReleasePlayerImmediately(mp)
            null
        }
    }

    private fun markSlotReadyAndPromote(slot: VideoSlot, generation: Long, originalUrl: String) {
        if (slot.generation != generation || requestedUrl != originalUrl) return
        slot.readyFallbackJob?.cancel()
        slot.readyFallbackJob = null
        isBufferingFlag = false
        loadingUrlFlag = ""
        if (!slot.isReady) {
            slot.isReady = true
            promoteSlotToActive(slot)
        } else {
            publishState()
        }
    }

    private fun promoteSlotToActive(newSlot: VideoSlot) {
        activeSlotIndex = newSlot.index
        isBufferingFlag = false
        loadingUrlFlag = ""
        publishState()
    }

    private fun abortAllStreamsAndShowPoster() {
        requestedUrl = ""
        activeSlotIndex = -1
        isBufferingFlag = false
        loadingUrlFlag = ""
        slots.forEach { slot ->
            slot.prepareJob?.cancel()
            slot.prepareJob = null
            slot.readyFallbackJob?.cancel()
            slot.readyFallbackJob = null
            slot.cleanupJob?.cancel()
            slot.cleanupJob = null
            val mp = slot.mediaPlayer
            slot.mediaPlayer = null
            slot.isPrepared = false
            slot.isReady = false
            slot.url = ""
            slot.generation = ++globalGeneration
            abortAndReleasePlayerImmediately(mp)
        }
        publishState()
    }

    fun attachSlotSurfaceTexture(slotIndex: Int, surfaceTexture: SurfaceTexture) {
        val slot = slots.getOrNull(slotIndex) ?: return
        if (slot.surfaceTexture === surfaceTexture && slot.surface?.isValid == true) {
            rebindSurfaceOffMain(slot)
            return
        }
        val oldSurface = slot.surface
        val newSurface = try {
            Surface(surfaceTexture)
        } catch (_: Throwable) {
            slot.surfaceTexture = null
            slot.surface = null
            return
        }
        slot.surfaceTexture = surfaceTexture
        slot.surface = newSurface
        if (oldSurface != null && oldSurface !== newSurface) {
            runCatching { oldSurface.release() }
        }
        rebindSurfaceOffMain(slot)
    }

    fun detachSlotSurfaceTexture(slotIndex: Int, surfaceTexture: SurfaceTexture? = null) {
        val slot = slots.getOrNull(slotIndex) ?: return
        if (surfaceTexture != null && slot.surfaceTexture != null && slot.surfaceTexture !== surfaceTexture) {
            return
        }
        val mp = slot.mediaPlayer
        val oldSurface = slot.surface
        slot.surfaceTexture = null
        slot.surface = null
        scope.launch(Dispatchers.IO) {
            try {
                mp?.setSurface(null)
            } catch (_: Throwable) {
            }
            try {
                oldSurface?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun rebindSurfaceOffMain(slot: VideoSlot) {
        val mp = slot.mediaPlayer ?: return
        val surface = slot.surface ?: return
        val shouldStart = slot.isPrepared && (wantsPlay || autoPlayEnabled)
        scope.launch(Dispatchers.IO) {
            try {
                if (surface.isValid) {
                    mp.setSurface(surface)
                }
                if (shouldStart && !mp.isPlaying) {
                    mp.isLooping = true
                    mp.setVolume(0f, 0f)
                    mp.start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Triggers playback on the currently active slot without blocking the UI thread.
     */
    fun playSynchronously() {
        wantsPlay = true
        startActiveSlotSafely()
    }

    fun pause() {
        wantsPlay = false
        slots.forEach { slot ->
            val mp = slot.mediaPlayer
            if (mp != null && slot.isPrepared) {
                scope.launch(Dispatchers.IO) {
                    try {
                        if (mp.isPlaying) mp.pause()
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun startActiveSlotSafely() {
        val active = slots.getOrNull(activeSlotIndex) ?: return
        startSlotSafely(active)
    }

    private fun startSlotSafely(slot: VideoSlot) {
        val mp = slot.mediaPlayer ?: return
        if (!slot.isPrepared) return
        val surface = slot.surface
        scope.launch(Dispatchers.IO) {
            try {
                if (surface != null && surface.isValid) {
                    mp.setSurface(surface)
                }
                mp.isLooping = true
                mp.setVolume(0f, 0f)
                if (!mp.isPlaying) {
                    mp.start()
                }
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Caches uploaded content:// video streams to an app-private cache file once, returning the fast
     * local file path on every subsequent switch so large files are never re-read from storage.
     */
    private fun resolveCachedSourceOffMain(url: String): String {
        resolvedSourceCache[url]?.let { cachedPath ->
            if (!cachedPath.startsWith("/") || File(cachedPath).exists()) {
                return cachedPath
            }
        }
        if (url.startsWith("content://")) {
            val cachedFile = File(localVideoCacheDir, "vid_${sha256Short(url)}.mp4")
            if (cachedFile.exists() && cachedFile.length() > 1024L) {
                resolvedSourceCache[url] = cachedFile.absolutePath
                return cachedFile.absolutePath
            }
            val copied = runCatching {
                val temp = File(localVideoCacheDir, "vid_${sha256Short(url)}.tmp")
                appContext.contentResolver.openInputStream(Uri.parse(url))?.use { input ->
                    temp.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                } ?: return@runCatching null
                if (temp.length() > 1024L) {
                    if (cachedFile.exists()) cachedFile.delete()
                    temp.renameTo(cachedFile)
                    cachedFile.absolutePath
                } else {
                    temp.delete()
                    null
                }
            }.getOrNull()
            if (copied != null) {
                resolvedSourceCache[url] = copied
                return copied
            }
        }
        resolvedSourceCache[url] = url
        return url
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }

    private fun updateSlotVideoSize(slotIndex: Int, size: Pair<Int, Int>) {
        val current = _doubleBufferState.value
        val updated = if (slotIndex == 0) {
            current.copy(slot0VideoSize = size)
        } else {
            current.copy(slot1VideoSize = size)
        }
        _doubleBufferState.value = updated
        if (activeSlotIndex == slotIndex) {
            _videoSize.value = size
        }
    }

    private fun publishState() {
        val s0 = slots[0]
        val s1 = slots[1]
        val prev = _doubleBufferState.value
        val next = prev.copy(
            activeSlot = activeSlotIndex,
            slot0Url = s0.url,
            slot1Url = s1.url,
            slot0Ready = s0.isReady,
            slot1Ready = s1.isReady,
            isBuffering = isBufferingFlag,
            loadingUrl = loadingUrlFlag
        )
        _doubleBufferState.value = next
        _isVideoReady.value = next.hasActiveVideo
        _videoSize.value = when (activeSlotIndex) {
            0 -> next.slot0VideoSize
            1 -> next.slot1VideoSize
            else -> 0 to 0
        }
    }

    /**
     * Immediately clears callbacks, detaches surface, pauses/stops, resets, and releases the outgoing
     * MediaPlayer off the main thread so any active HTTP download aborts right away.
     */
    private fun abortAndReleasePlayerImmediately(mp: MediaPlayer?) {
        if (mp == null) return
        // Detach listeners synchronously so no stale callback can fire after switch
        runCatching {
            mp.setOnPreparedListener(null)
            mp.setOnVideoSizeChangedListener(null)
            mp.setOnInfoListener(null)
            mp.setOnSeekCompleteListener(null)
            mp.setOnErrorListener(null)
        }
        scope.launch(Dispatchers.IO) {
            try {
                mp.setSurface(null)
            } catch (_: Throwable) {
            }
            try {
                if (mp.isPlaying) mp.pause()
            } catch (_: Throwable) {
            }
            try {
                mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.reset()
            } catch (_: Throwable) {
            }
            try {
                mp.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        requestedUrl = ""
        activeSlotIndex = -1
        isBufferingFlag = false
        loadingUrlFlag = ""
        slots.forEach { slot ->
            slot.prepareJob?.cancel()
            slot.prepareJob = null
            slot.readyFallbackJob?.cancel()
            slot.readyFallbackJob = null
            slot.cleanupJob?.cancel()
            slot.cleanupJob = null
            val mp = slot.mediaPlayer
            slot.mediaPlayer = null
            slot.isPrepared = false
            slot.isReady = false
            slot.url = ""
            abortAndReleasePlayerImmediately(mp)
            runCatching { slot.surface?.release() }
            slot.surface = null
            slot.surfaceTexture = null
        }
        publishState()
    }
}

fun applyCenterCropMatrix(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    try {
        val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()
        val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
        val (scaleX, scaleY) = if (videoAspect > viewAspect) {
            (videoAspect / viewAspect) to 1f
        } else {
            1f to (viewAspect / videoAspect)
        }
        val matrix = Matrix().apply {
            setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
        }
        textureView.setTransform(matrix)
    } catch (_: Throwable) {
    }
}
