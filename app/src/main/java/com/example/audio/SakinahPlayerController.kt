package com.example.audio

import android.app.DownloadManager
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.MediaStore
import com.example.data.PlayableSurahTrack
import com.example.data.PlaybackSource
import com.example.data.PlayerUiState
import com.example.data.SeriesEpisode
import com.example.data.StoryEpisode
import com.example.data.StorySeries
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

data class ReciterSwitchResumeSpec(
    val surahNumber: Int,
    val newReciterName: String,
    val savedVerseKey: String?,
    val savedVerseIndex: Int?,
    val savedTimeMs: Long,
    val progressRatio: Double,
    val preserveIsPlaying: Boolean
)

class SakinahPlayerController(
    private val context: Context,
    private val onRequestNextReciterQueue: (currentReciterId: String) -> List<PlayableSurahTrack>,
    private val onResolveOfflineTrackUri: (trackId: String) -> String? = { null },
    private val onResolveOfflineEpisodeUri: (episodeId: String) -> String? = { null },
    private val onResolveReciterPhotoUrl: (reciterId: String) -> String? = { null },
    private val onEpisodeProgressUpdated: (episodeId: String, positionMs: Long) -> Unit = { _, _ -> },
    private val onMainPlaybackActiveChanged: (Boolean) -> Unit = {},
    private val onShouldStopAtTrackCompletion: () -> Boolean = { false },
    private val onSleepEndOfSurahStopped: () -> Unit = {},
    private val onQuranTrackLoadError: (PlayableSurahTrack) -> Unit = {},
    private val onAutoAdvancedToReciter: (reciterName: String) -> Unit = {},
    private val onResolveReciterSwitchSeekMs: suspend (spec: ReciterSwitchResumeSpec, newDurationMs: Long) -> Long = { spec, newDur ->
        if (newDur > 0L && spec.progressRatio > 0.0) {
            minOf((spec.progressRatio * newDur).toLong(), maxOf(0L, newDur - 2_000L))
        } else {
            0L
        }
    }
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var prepareJob: Job? = null
    private var resumeResolveJob: Job? = null
    private var currentSpeed: Float = 1.0f
    private var sleepFadeScale: Float = 1.0f
    private var pendingSeekMs: Long = 0L
    private var pendingReciterResume: ReciterSwitchResumeSpec? = null
    private var lastReportedEpisodeProgressMs: Long = 0L

    private val _userVolume = MutableStateFlow(1.0f)
    val userVolume: StateFlow<Float> = _userVolume.asStateFlow()

    private val _isUserMuted = MutableStateFlow(false)
    val isUserMuted: StateFlow<Boolean> = _isUserMuted.asStateFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    private val mediaControlCallbacks = object : SakinahMediaControlCallbacks {
        override fun onMediaPlay() = resumeIfPaused()
        override fun onMediaPause() = pauseIfPlaying()
        override fun onMediaTogglePlayPause() = togglePlayPause()
        override fun onMediaSkipPrevious() = skipPrevious()
        override fun onMediaSkipNext() = skipNext()
        override fun onMediaSeekTo(positionMs: Long) = seekTo(positionMs)
        override fun onMediaSeekBy(deltaMs: Long) = seekBy(deltaMs)
        override fun onMediaStop() = stopPlayback()
    }

    init {
        SakinahMediaBridge.attachController(mediaControlCallbacks)
        scope.launch {
            _uiState.collect { state ->
                syncMediaSession(state)
            }
        }
    }

    private fun syncMediaSession(state: PlayerUiState) {
        val source = state.currentSource
        if (source == null) {
            SakinahMediaBridge.publishState(appContext, SakinahMediaSnapshot())
            return
        }

        val snapshot = when (source) {
            is PlaybackSource.QuranTrack -> {
                val track = source.track
                val title = track.customTitle?.takeIf { it.isNotBlank() }
                    ?: "${track.surahInfo.number}. ${track.surahInfo.englishName}"
                SakinahMediaSnapshot(
                    mediaId = "quran_${track.trackId}",
                    title = title,
                    artist = track.reciterName,
                    album = "Sakinah",
                    artworkUrl = onResolveReciterPhotoUrl(track.reciterId),
                    isStory = false,
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    positionMs = _playbackPositionMs.value,
                    durationMs = state.durationMs,
                    playbackSpeed = state.playbackSpeed,
                    canSkipPrevious = true,
                    canSkipNext = true
                )
            }
            is PlaybackSource.SeriesEpisodeTrack -> {
                val title = if (source.episode.title.contains(source.series.title, ignoreCase = true)) {
                    source.episode.title
                } else {
                    "${source.episode.title} - ${source.series.title}"
                }
                SakinahMediaSnapshot(
                    mediaId = "episode_${source.episode.id}",
                    title = title,
                    artist = source.series.narrator.ifBlank { source.series.title },
                    album = "Sakinah",
                    artworkUrl = source.episode.effectiveArtworkUrl(source.series),
                    isStory = true,
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    positionMs = _playbackPositionMs.value,
                    durationMs = state.durationMs,
                    playbackSpeed = state.playbackSpeed,
                    canSkipPrevious = true,
                    canSkipNext = state.episodeQueueIndex + 1 < state.episodeQueue.size
                )
            }
            is PlaybackSource.AudioStory -> {
                SakinahMediaSnapshot(
                    mediaId = "story_${source.episode.id}",
                    title = source.episode.title,
                    artist = source.episode.speaker.ifBlank { source.episode.category },
                    album = "Sakinah",
                    artworkUrl = source.episode.coverUrl?.takeIf { it.isNotBlank() },
                    isStory = true,
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    positionMs = _playbackPositionMs.value,
                    durationMs = state.durationMs,
                    playbackSpeed = state.playbackSpeed,
                    canSkipPrevious = true,
                    canSkipNext = false
                )
            }
        }
        SakinahMediaBridge.publishState(appContext, snapshot)
    }

    private fun effectiveVolume(): Float {
        val base = if (_isUserMuted.value) 0f else _userVolume.value
        return (base * sleepFadeScale).coerceIn(0f, 1f)
    }

    private fun applyCurrentVolume() {
        val v = effectiveVolume()
        try {
            mediaPlayer?.setVolume(v, v)
        } catch (_: Exception) {
        }
    }

    fun setUserVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _userVolume.value = clamped
        if (clamped > 0.01f && _isUserMuted.value) {
            _isUserMuted.value = false
        }
        applyCurrentVolume()
    }

    fun setUserMuted(muted: Boolean) {
        _isUserMuted.value = muted
        applyCurrentVolume()
    }

    fun toggleUserMute() {
        _isUserMuted.value = !_isUserMuted.value
        applyCurrentVolume()
    }

    fun playQuranQueue(
        tracks: List<PlayableSurahTrack>,
        startIndex: Int = 0,
        preserveAmbientOnAdvance: Boolean = false,
        resumeSpec: ReciterSwitchResumeSpec? = null
    ) {
        if (tracks.isEmpty()) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(
                errorMessage = "No playable Surahs are configured for this reciter yet."
            )
            return
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val track = tracks[safeIndex]
        val resolvedSource = onResolveOfflineTrackUri(track.trackId) ?: track.audioUrl
        sleepFadeScale = 1.0f
        pendingSeekMs = 0L
        pendingReciterResume = resumeSpec
        val initialDisplayPosMs = resumeSpec?.savedTimeMs?.coerceAtLeast(0L) ?: 0L
        _playbackPositionMs.value = initialDisplayPosMs
        if (!preserveAmbientOnAdvance) {
            onMainPlaybackActiveChanged(false)
        }
        _uiState.value = PlayerUiState(
            currentSource = PlaybackSource.QuranTrack(track),
            isPlaying = false,
            isBuffering = true,
            positionMs = initialDisplayPosMs,
            durationMs = 0L,
            playbackSpeed = currentSpeed,
            errorMessage = null,
            queue = tracks,
            queueIndex = safeIndex
        )
        startMediaPlayer(resolvedSource)
    }

    fun playAudioStory(episode: StoryEpisode) {
        if (episode.mediaUrl.isBlank()) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(errorMessage = "Audio source unavailable for this episode.")
            return
        }
        sleepFadeScale = 1.0f
        pendingSeekMs = 0L
        pendingReciterResume = null
        _playbackPositionMs.value = 0L
        onMainPlaybackActiveChanged(false)
        _uiState.value = PlayerUiState(
            currentSource = PlaybackSource.AudioStory(episode),
            isPlaying = false,
            isBuffering = true,
            positionMs = 0L,
            durationMs = 0L,
            playbackSpeed = currentSpeed,
            errorMessage = null,
            queue = emptyList(),
            queueIndex = -1
        )
        startMediaPlayer(episode.mediaUrl)
    }

    fun playSeriesEpisodeQueue(
        series: StorySeries,
        episodes: List<SeriesEpisode>,
        startIndex: Int = 0,
        resumePositionMs: Long = 0L,
        preserveAmbientOnAdvance: Boolean = false
    ) {
        if (episodes.isEmpty()) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(
                errorMessage = "No episodes are available in this series yet."
            )
            return
        }
        val safeIndex = startIndex.coerceIn(0, episodes.lastIndex)
        val episode = episodes[safeIndex]
        val resolvedSource = onResolveOfflineEpisodeUri(episode.id) ?: episode.audioUrl.trim()
        if (resolvedSource.isBlank()) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(
                errorMessage = "Audio URL is missing for ${episode.title}."
            )
            return
        }
        sleepFadeScale = 1.0f
        pendingSeekMs = resumePositionMs.coerceAtLeast(0L)
        pendingReciterResume = null
        _playbackPositionMs.value = pendingSeekMs
        lastReportedEpisodeProgressMs = pendingSeekMs
        if (!preserveAmbientOnAdvance) {
            onMainPlaybackActiveChanged(false)
        }
        _uiState.value = PlayerUiState(
            currentSource = PlaybackSource.SeriesEpisodeTrack(series = series, episode = episode),
            isPlaying = false,
            isBuffering = true,
            positionMs = pendingSeekMs,
            durationMs = 0L,
            playbackSpeed = currentSpeed,
            errorMessage = null,
            queue = emptyList(),
            queueIndex = -1,
            episodeQueue = episodes,
            episodeQueueSeries = series,
            episodeQueueIndex = safeIndex
        )
        startMediaPlayer(resolvedSource)
    }

    fun togglePlayPause() {
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                player.pause()
                reportCurrentEpisodeProgressIfApplicable()
                onMainPlaybackActiveChanged(false)
                _uiState.value = _uiState.value.copy(isPlaying = false)
            } else {
                sleepFadeScale = 1.0f
                applyCurrentVolume()
                player.start()
                applySpeedIfPlaying(player, currentSpeed)
                onMainPlaybackActiveChanged(true)
                _uiState.value = _uiState.value.copy(isPlaying = true, errorMessage = null)
            }
        } catch (e: Exception) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(
                isPlaying = false,
                errorMessage = "Unable to toggle playback: ${e.localizedMessage ?: "Player error"}"
            )
        }
    }

    fun resumeIfPaused() {
        val player = mediaPlayer ?: return
        try {
            if (!player.isPlaying) {
                sleepFadeScale = 1.0f
                applyCurrentVolume()
                player.start()
                applySpeedIfPlaying(player, currentSpeed)
                onMainPlaybackActiveChanged(true)
                _uiState.value = _uiState.value.copy(isPlaying = true, errorMessage = null)
            }
        } catch (e: Exception) {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(
                isPlaying = false,
                errorMessage = "Unable to resume playback: ${e.localizedMessage ?: "Player error"}"
            )
        }
    }

    fun pauseIfPlaying() {
        val player = mediaPlayer
        try {
            if (player != null && player.isPlaying) {
                player.pause()
                reportCurrentEpisodeProgressIfApplicable()
            }
        } catch (_: Exception) {
        } finally {
            onMainPlaybackActiveChanged(false)
            _uiState.value = _uiState.value.copy(isPlaying = false, isBuffering = false)
        }
    }

    fun setVolumeScale(scale: Float) {
        sleepFadeScale = scale.coerceIn(0f, 1f)
        applyCurrentVolume()
    }

    fun cyclePlaybackSpeed() {
        val options = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
        val idx = options.indexOfFirst { kotlin.math.abs(it - currentSpeed) < 0.05f }
        val next = options[(idx + 1) % options.size]
        setPlaybackSpeed(next)
    }

    fun setPlaybackSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.5f, 2.5f)
        _uiState.value = _uiState.value.copy(playbackSpeed = currentSpeed)
        val player = mediaPlayer ?: return
        try {
            if (player.isPlaying) {
                applySpeedIfPlaying(player, currentSpeed)
            }
        } catch (_: Exception) {
        }
    }

    private fun applySpeedIfPlaying(player: MediaPlayer, speed: Float) {
        try {
            if (kotlin.math.abs(speed - 1.0f) > 0.01f || kotlin.math.abs(player.playbackParams.speed - 1.0f) > 0.01f) {
                player.playbackParams = player.playbackParams.setSpeed(speed)
            }
        } catch (_: Exception) {
        }
    }

    private fun seekPlayerExact(player: MediaPlayer, targetMs: Long) {
        val safeMs = targetMs.coerceAtLeast(0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            player.seekTo(safeMs, MediaPlayer.SEEK_CLOSEST)
        } else {
            player.seekTo(safeMs.toInt())
        }
    }

    fun seekTo(positionMs: Long) {
        val player = mediaPlayer ?: return
        try {
            val maxDur = _uiState.value.durationMs.coerceAtLeast(0L)
            val target = if (maxDur > 0L) positionMs.coerceIn(0L, maxDur) else positionMs.coerceAtLeast(0L)
            seekPlayerExact(player, target)
            _playbackPositionMs.value = target
            syncMediaSession(_uiState.value)
            reportCurrentEpisodeProgressIfApplicable(force = true)
        } catch (_: Exception) {
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = _playbackPositionMs.value
        seekTo((current + deltaMs).coerceAtLeast(0L))
    }

    fun skipNext(fromCompletion: Boolean = false) {
        val state = _uiState.value
        when (val current = state.currentSource) {
            is PlaybackSource.QuranTrack -> {
                val queue = state.queue
                if (queue.isEmpty()) return
                if (state.queueIndex + 1 < queue.size) {
                    playQuranQueue(queue, state.queueIndex + 1, preserveAmbientOnAdvance = fromCompletion)
                } else {
                    // End of current reciter's available Surahs (e.g., Surah 114 or final available Surah):
                    // Auto-advance seamlessly to the next playable reciter (wrapping back to first reciter)
                    val nextReciterQueue = onRequestNextReciterQueue(current.track.reciterId)
                    if (nextReciterQueue.isNotEmpty()) {
                        val nextReciterName = nextReciterQueue.first().reciterName
                        playQuranQueue(nextReciterQueue, 0, preserveAmbientOnAdvance = fromCompletion)
                        if (nextReciterQueue.first().reciterId != current.track.reciterId) {
                            onAutoAdvancedToReciter(nextReciterName)
                        }
                    } else if (!fromCompletion && queue.size > 1) {
                        playQuranQueue(queue, 0, preserveAmbientOnAdvance = false)
                    } else {
                        onMainPlaybackActiveChanged(false)
                        _uiState.value = state.copy(
                            isPlaying = false,
                            isBuffering = false,
                            positionMs = state.durationMs
                        )
                    }
                }
            }
            is PlaybackSource.SeriesEpisodeTrack -> {
                val epQueue = state.episodeQueue
                val series = state.episodeQueueSeries ?: current.series
                if (epQueue.isNotEmpty() && state.episodeQueueIndex + 1 < epQueue.size) {
                    playSeriesEpisodeQueue(
                        series = series,
                        episodes = epQueue,
                        startIndex = state.episodeQueueIndex + 1,
                        resumePositionMs = 0L,
                        preserveAmbientOnAdvance = fromCompletion && state.isPlaying
                    )
                } else if (fromCompletion) {
                    onMainPlaybackActiveChanged(false)
                    _uiState.value = state.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = state.durationMs
                    )
                }
            }
            else -> Unit
        }
    }

    fun skipPrevious() {
        val state = _uiState.value
        if (_playbackPositionMs.value > 4000L) {
            seekTo(0L)
            return
        }
        when (val current = state.currentSource) {
            is PlaybackSource.QuranTrack -> {
                val queue = state.queue
                if (queue.isNotEmpty() && state.queueIndex > 0) {
                    playQuranQueue(queue, state.queueIndex - 1)
                } else {
                    seekTo(0L)
                }
            }
            is PlaybackSource.SeriesEpisodeTrack -> {
                val epQueue = state.episodeQueue
                val series = state.episodeQueueSeries ?: current.series
                if (epQueue.isNotEmpty() && state.episodeQueueIndex > 0) {
                    playSeriesEpisodeQueue(
                        series = series,
                        episodes = epQueue,
                        startIndex = state.episodeQueueIndex - 1,
                        resumePositionMs = 0L
                    )
                } else {
                    seekTo(0L)
                }
            }
            else -> seekTo(0L)
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun stopPlayback() {
        reportCurrentEpisodeProgressIfApplicable()
        resumeResolveJob?.cancel()
        resumeResolveJob = null
        pendingReciterResume = null
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        releasePlayer()
        onMainPlaybackActiveChanged(false)
        _playbackPositionMs.value = 0L
        _uiState.value = PlayerUiState(playbackSpeed = currentSpeed)
    }

    private fun reportCurrentEpisodeProgressIfApplicable(force: Boolean = false) {
        val state = _uiState.value
        val epTrack = state.currentSource as? PlaybackSource.SeriesEpisodeTrack ?: return
        val pos = _playbackPositionMs.value
        if (force || kotlin.math.abs(pos - lastReportedEpisodeProgressMs) >= 2000L) {
            lastReportedEpisodeProgressMs = pos
            onEpisodeProgressUpdated(epTrack.episode.id, pos)
        }
    }

    private fun startMediaPlayer(urlOrUri: String) {
        resumeResolveJob?.cancel()
        resumeResolveJob = null
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        releasePlayer()

        val player = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            try {
                setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
            } catch (_: Throwable) {
            }
            setOnPreparedListener { mp ->
                if (mp !== mediaPlayer) return@setOnPreparedListener
                val dur = mp.duration.toLong().coerceAtLeast(0L)
                val resumeSpec = pendingReciterResume
                pendingReciterResume = null

                if (resumeSpec != null) {
                    resumeResolveJob?.cancel()
                    resumeResolveJob = scope.launch {
                        val resolvedSeekMs = runCatching {
                            onResolveReciterSwitchSeekMs(resumeSpec, dur)
                        }.getOrDefault(0L).coerceIn(0L, dur.coerceAtLeast(0L))

                        if (!isActive || mp !== mediaPlayer) return@launch
                        try {
                            if (resolvedSeekMs > 0L) {
                                seekPlayerExact(mp, resolvedSeekMs)
                            }
                            _playbackPositionMs.value = resolvedSeekMs
                            val vol = effectiveVolume()
                            mp.setVolume(vol, vol)
                            if (resumeSpec.preserveIsPlaying) {
                                mp.start()
                                applySpeedIfPlaying(mp, currentSpeed)
                                onMainPlaybackActiveChanged(true)
                                _uiState.value = _uiState.value.copy(
                                    isPlaying = true,
                                    isBuffering = false,
                                    positionMs = resolvedSeekMs,
                                    durationMs = dur,
                                    playbackSpeed = currentSpeed,
                                    errorMessage = null
                                )
                            } else {
                                onMainPlaybackActiveChanged(false)
                                _uiState.value = _uiState.value.copy(
                                    isPlaying = false,
                                    isBuffering = false,
                                    positionMs = resolvedSeekMs,
                                    durationMs = dur,
                                    playbackSpeed = currentSpeed,
                                    errorMessage = null
                                )
                            }
                            startProgressLoop()
                        } catch (_: Exception) {
                        }
                    }
                    return@setOnPreparedListener
                }

                val targetSeek = pendingSeekMs
                pendingSeekMs = 0L
                if (targetSeek > 2000L && (dur == 0L || targetSeek < dur - 3000L)) {
                    try {
                        seekPlayerExact(mp, targetSeek)
                    } catch (_: Exception) {
                    }
                }
                val vol = effectiveVolume()
                mp.setVolume(vol, vol)
                mp.start()
                applySpeedIfPlaying(mp, currentSpeed)
                onMainPlaybackActiveChanged(true)
                _uiState.value = _uiState.value.copy(
                    isPlaying = true,
                    isBuffering = false,
                    durationMs = dur,
                    playbackSpeed = currentSpeed,
                    errorMessage = null
                )
                startProgressLoop()
            }
            setOnCompletionListener { mp ->
                if (mp !== mediaPlayer) return@setOnCompletionListener
                val state = _uiState.value
                val epTrack = state.currentSource as? PlaybackSource.SeriesEpisodeTrack
                if (epTrack != null) {
                    onEpisodeProgressUpdated(epTrack.episode.id, 0L)
                }
                if (onShouldStopAtTrackCompletion()) {
                    onMainPlaybackActiveChanged(false)
                    _uiState.value = state.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = state.durationMs
                    )
                    onSleepEndOfSurahStopped()
                } else if (state.currentSource is PlaybackSource.QuranTrack || state.currentSource is PlaybackSource.SeriesEpisodeTrack) {
                    skipNext(fromCompletion = true)
                } else {
                    onMainPlaybackActiveChanged(false)
                    _uiState.value = state.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = state.durationMs
                    )
                }
            }
            setOnErrorListener { mp, what, extra ->
                if (mp !== mediaPlayer) return@setOnErrorListener true
                onMainPlaybackActiveChanged(false)
                val failedQuran = (_uiState.value.currentSource as? PlaybackSource.QuranTrack)?.track
                if (failedQuran != null) {
                    _uiState.value = _uiState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = null
                    )
                    onQuranTrackLoadError(failedQuran)
                } else {
                    _uiState.value = _uiState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Audio stream error ($what/$extra). Check your connection or try another track."
                    )
                }
                true
            }
        }

        mediaPlayer = player

        prepareJob = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (!isActive || player !== mediaPlayer) return@withContext
                    if (urlOrUri.startsWith("content://") || urlOrUri.startsWith("file://")) {
                        player.setDataSource(appContext, Uri.parse(urlOrUri))
                    } else {
                        player.setDataSource(urlOrUri)
                    }
                    if (!isActive || player !== mediaPlayer) return@withContext
                    player.prepareAsync()
                }
            } catch (e: Exception) {
                if (!isActive || player !== mediaPlayer) return@launch
                onMainPlaybackActiveChanged(false)
                val failedQuran = (_uiState.value.currentSource as? PlaybackSource.QuranTrack)?.track
                if (failedQuran != null) {
                    _uiState.value = _uiState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = null
                    )
                    onQuranTrackLoadError(failedQuran)
                } else {
                    _uiState.value = _uiState.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Could not load audio: ${e.localizedMessage ?: "Invalid source"}"
                    )
                }
            }
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val player = mediaPlayer
                if (player != null) {
                    try {
                        val playing = player.isPlaying
                        val pos = player.currentPosition.toLong().coerceAtLeast(0L)
                        val dur = player.duration.toLong().coerceAtLeast(0L)
                        _playbackPositionMs.value = pos

                        val current = _uiState.value
                        if (current.durationMs != dur || current.isPlaying != playing) {
                            _uiState.value = current.copy(
                                durationMs = dur,
                                isPlaying = playing
                            )
                        } else if (tickCount % 6 == 0) {
                            // Keep lock-screen MediaSession position gently synced without touching global UI state
                            syncMediaSession(current)
                        }
                        if (playing) {
                            reportCurrentEpisodeProgressIfApplicable()
                        }
                    } catch (_: Exception) {
                    }
                }
                tickCount++
                delay(400L)
            }
        }
    }

    private fun releasePlayer() {
        val oldPlayer = mediaPlayer ?: return
        mediaPlayer = null
        try {
            oldPlayer.setOnPreparedListener(null)
            oldPlayer.setOnCompletionListener(null)
            oldPlayer.setOnErrorListener(null)
            oldPlayer.setVolume(0f, 0f)
            if (oldPlayer.isPlaying) {
                oldPlayer.pause()
            }
        } catch (_: Exception) {
        }
        scope.launch(Dispatchers.IO) {
            try {
                oldPlayer.stop()
            } catch (_: Exception) {
            }
            try {
                oldPlayer.reset()
            } catch (_: Exception) {
            }
            try {
                oldPlayer.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Downloads a single Quran Surah MP3 directly to the device's Downloads folder.
     */
    suspend fun downloadSurahMp3(track: PlayableSurahTrack): Result<String> = withContext(Dispatchers.IO) {
        try {
            val safeReciter = track.reciterName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val safeSurah = track.surahInfo.englishName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val numPadded = track.surahInfo.number.toString().padStart(3, '0')
            val fileName = "${safeReciter}_${numPadded}_${safeSurah}.mp3"

            if (track.audioUrl.startsWith("http://") || track.audioUrl.startsWith("https://")) {
                val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val request = DownloadManager.Request(Uri.parse(track.audioUrl))
                    .setTitle("${track.surahInfo.englishName} — ${track.reciterName}")
                    .setDescription("Downloading Sakinah Quran Surah MP3")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Sakinah/$fileName")
                    .setAllowedOverMetered(true)
                    .setAllowedOverRoaming(true)
                dm.enqueue(request)
                Result.success("Downloading $fileName to Downloads/Sakinah/")
            } else {
                val sourceUri = Uri.parse(track.audioUrl)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, "audio/mpeg")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Sakinah")
                    }
                    val resolver = appContext.contentResolver
                    val destUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext Result.failure(IllegalStateException("Unable to create download file"))
                    resolver.openInputStream(sourceUri)?.use { input ->
                        resolver.openOutputStream(destUri)?.use { output ->
                            input.copyTo(output)
                        }
                    } ?: return@withContext Result.failure(IllegalStateException("Unable to read audio source"))
                    Result.success("Saved $fileName to Downloads/Sakinah/")
                } else {
                    Result.failure(IllegalStateException("Local URI export requires Android 10 or newer"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun release() {
        resumeResolveJob?.cancel()
        resumeResolveJob = null
        pendingReciterResume = null
        prepareJob?.cancel()
        prepareJob = null
        progressJob?.cancel()
        progressJob = null
        releasePlayer()
        onMainPlaybackActiveChanged(false)
        SakinahMediaBridge.detachController(mediaControlCallbacks)
        SakinahMediaBridge.stopService(appContext)
    }
}
