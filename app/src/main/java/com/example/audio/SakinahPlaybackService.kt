package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Snapshot of active playback metadata & state mirrored to Android's native
 * MediaSession and Lock Screen / Quick Settings media player card.
 */
data class SakinahMediaSnapshot(
    val mediaId: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "Sakinah",
    val artworkUrl: String? = null,
    val isStory: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val canSkipPrevious: Boolean = true,
    val canSkipNext: Boolean = true
) {
    val hasActiveMedia: Boolean get() = mediaId.isNotBlank() && title.isNotBlank()
}

interface SakinahMediaControlCallbacks {
    fun onMediaPlay()
    fun onMediaPause()
    fun onMediaTogglePlayPause()
    fun onMediaSkipPrevious()
    fun onMediaSkipNext()
    fun onMediaSeekTo(positionMs: Long)
    fun onMediaSeekBy(deltaMs: Long)
    fun onMediaStop()
}

/**
 * Process-local bridge connecting [SakinahPlayerController] and [SakinahPlaybackService].
 */
object SakinahMediaBridge {
    private val _snapshot = MutableStateFlow(SakinahMediaSnapshot())
    val snapshot: StateFlow<SakinahMediaSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var callbacks: SakinahMediaControlCallbacks? = null

    @Volatile
    private var serviceStarted: Boolean = false

    fun attachController(controlCallbacks: SakinahMediaControlCallbacks) {
        callbacks = controlCallbacks
    }

    fun detachController(controlCallbacks: SakinahMediaControlCallbacks) {
        if (callbacks === controlCallbacks) {
            callbacks = null
        }
    }

    fun markServiceRunning(running: Boolean) {
        serviceStarted = running
    }

    fun publishState(context: Context, newSnapshot: SakinahMediaSnapshot) {
        val previous = _snapshot.value
        _snapshot.value = newSnapshot

        if (!newSnapshot.hasActiveMedia) {
            if (serviceStarted) {
                stopService(context)
            }
            return
        }

        val shouldStartForeground =
            (!serviceStarted && (newSnapshot.isPlaying || newSnapshot.isBuffering)) ||
                (newSnapshot.isPlaying && !previous.isPlaying)

        if (shouldStartForeground) {
            val intent = Intent(context.applicationContext, SakinahPlaybackService::class.java).apply {
                action = SakinahPlaybackService.ACTION_SYNC_STATE
            }
            try {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            } catch (_: Throwable) {
                try {
                    context.applicationContext.startService(intent)
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun stopService(context: Context) {
        _snapshot.value = SakinahMediaSnapshot()
        val intent = Intent(context.applicationContext, SakinahPlaybackService::class.java).apply {
            action = SakinahPlaybackService.ACTION_STOP
        }
        try {
            if (serviceStarted) {
                context.applicationContext.startService(intent)
            } else {
                context.applicationContext.stopService(
                    Intent(context.applicationContext, SakinahPlaybackService::class.java)
                )
            }
        } catch (_: Throwable) {
        }
    }

    internal fun dispatchPlay() {
        callbacks?.onMediaPlay()
    }

    internal fun dispatchPause() {
        callbacks?.onMediaPause()
    }

    internal fun dispatchTogglePlayPause() {
        callbacks?.onMediaTogglePlayPause()
    }

    internal fun dispatchSkipPrevious() {
        callbacks?.onMediaSkipPrevious()
    }

    internal fun dispatchSkipNext() {
        callbacks?.onMediaSkipNext()
    }

    internal fun dispatchSeekTo(positionMs: Long) {
        callbacks?.onMediaSeekTo(positionMs)
    }

    internal fun dispatchSeekBy(deltaMs: Long) {
        callbacks?.onMediaSeekBy(deltaMs)
    }

    internal fun dispatchStop() {
        callbacks?.onMediaStop()
    }
}

/**
 * Native Android Foreground Media Playback Service hosting a platform [MediaSession]
 * and [Notification.MediaStyle] notification so Sakinah provides full Lock Screen controls,
 * artwork thumbnails, live scrubber progress bar, and uninterrupted background playback.
 */
class SakinahPlaybackService : Service() {

    companion object {
        const val CHANNEL_ID = "sakinah_media_playback_channel"
        const val NOTIFICATION_ID = 4102

        const val ACTION_SYNC_STATE = "com.example.audio.action.SYNC_STATE"
        const val ACTION_PLAY = "com.example.audio.action.PLAY"
        const val ACTION_PAUSE = "com.example.audio.action.PAUSE"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.audio.action.TOGGLE_PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.example.audio.action.PREVIOUS"
        const val ACTION_NEXT = "com.example.audio.action.NEXT"
        const val ACTION_REWIND = "com.example.audio.action.REWIND"
        const val ACTION_FAST_FORWARD = "com.example.audio.action.FAST_FORWARD"
        const val ACTION_STOP = "com.example.audio.action.STOP"

        private const val SKIP_STEP_MS = 10_000L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaSession: MediaSession
    private lateinit var notificationManager: NotificationManager
    private lateinit var audioManager: AudioManager

    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var isInForeground = false
    private var noisyReceiverRegistered = false

    private var cachedArtworkUrl: String? = null
    private var cachedArtworkBitmap: Bitmap? = null
    private var fallbackQuranBitmap: Bitmap? = null
    private var fallbackStoryBitmap: Bitmap? = null
    private var artworkLoadJob: Job? = null

    private var lastNotificationSignature: String = ""
    private var lastMetadataSignature: String = ""
    private var lastPlaybackStateSyncElapsedMs: Long = 0L
    private var lastSyncedStateCode: Int = PlaybackState.STATE_NONE
    private var lastSyncedSpeed: Float = 0f
    private var lastSyncedPositionMs: Long = -1L

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                SakinahMediaBridge.dispatchPause()
            }
        }
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                SakinahMediaBridge.dispatchPause()
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
            }
        }
    }

    private val mediaSessionCallback = object : MediaSession.Callback() {
        override fun onPlay() {
            requestAudioFocusIfNeeded()
            SakinahMediaBridge.dispatchPlay()
        }

        override fun onPause() {
            SakinahMediaBridge.dispatchPause()
        }

        override fun onSkipToPrevious() {
            SakinahMediaBridge.dispatchSkipPrevious()
        }

        override fun onSkipToNext() {
            SakinahMediaBridge.dispatchSkipNext()
        }

        override fun onSeekTo(pos: Long) {
            SakinahMediaBridge.dispatchSeekTo(pos.coerceAtLeast(0L))
        }

        override fun onRewind() {
            SakinahMediaBridge.dispatchSeekBy(-SKIP_STEP_MS)
        }

        override fun onFastForward() {
            SakinahMediaBridge.dispatchSeekBy(SKIP_STEP_MS)
        }

        override fun onStop() {
            SakinahMediaBridge.dispatchStop()
            stopSelfAndClearNotification()
        }
    }

    override fun onCreate() {
        super.onCreate()
        SakinahMediaBridge.markServiceRunning(true)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        createNotificationChannel()

        mediaSession = MediaSession(this, "SakinahMediaSession").apply {
            setCallback(mediaSessionCallback)
            setSessionActivity(createOpenAppPendingIntent())
            isActive = true
        }

        registerBecomingNoisyReceiver()

        serviceScope.launch {
            SakinahMediaBridge.snapshot.collect { snap ->
                handleSnapshotUpdate(snap)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                requestAudioFocusIfNeeded()
                SakinahMediaBridge.dispatchPlay()
            }
            ACTION_PAUSE -> SakinahMediaBridge.dispatchPause()
            ACTION_TOGGLE_PLAY_PAUSE -> SakinahMediaBridge.dispatchTogglePlayPause()
            ACTION_PREVIOUS -> SakinahMediaBridge.dispatchSkipPrevious()
            ACTION_NEXT -> SakinahMediaBridge.dispatchSkipNext()
            ACTION_REWIND -> SakinahMediaBridge.dispatchSeekBy(-SKIP_STEP_MS)
            ACTION_FAST_FORWARD -> SakinahMediaBridge.dispatchSeekBy(SKIP_STEP_MS)
            ACTION_STOP -> {
                SakinahMediaBridge.dispatchStop()
                stopSelfAndClearNotification()
                return START_NOT_STICKY
            }
        }

        // Satisfy Android 12+/14+ foreground service startup contract immediately
        val current = SakinahMediaBridge.snapshot.value
        if (current.hasActiveMedia) {
            handleSnapshotUpdate(current, forceForegroundIfNeeded = true)
        } else if (!isInForeground) {
            val placeholder = buildMediaNotification(
                snapshot = SakinahMediaSnapshot(
                    mediaId = "sakinah_loading",
                    title = "Sakinah",
                    artist = "Preparing audio...",
                    isBuffering = true
                ),
                artwork = getFallbackBitmap(isStory = false)
            )
            promoteToForeground(placeholder)
            stopSelfAndClearNotification()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        val snap = SakinahMediaBridge.snapshot.value
        if (!snap.isPlaying) {
            stopSelfAndClearNotification()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        SakinahMediaBridge.markServiceRunning(false)
        artworkLoadJob?.cancel()
        unregisterBecomingNoisyReceiver()
        abandonAudioFocus()
        try {
            mediaSession.isActive = false
            mediaSession.release()
        } catch (_: Exception) {
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun handleSnapshotUpdate(
        snapshot: SakinahMediaSnapshot,
        forceForegroundIfNeeded: Boolean = false
    ) {
        if (!snapshot.hasActiveMedia) {
            stopSelfAndClearNotification()
            return
        }

        if (snapshot.isPlaying) {
            requestAudioFocusIfNeeded()
        }

        val normalizedArtUrl = snapshot.artworkUrl?.takeIf { it.isNotBlank() }
        if (normalizedArtUrl != cachedArtworkUrl) {
            cachedArtworkUrl = normalizedArtUrl
            cachedArtworkBitmap = null
            loadArtworkBitmapAsync(normalizedArtUrl, snapshot.isStory)
        }

        val currentArtwork = cachedArtworkBitmap ?: getFallbackBitmap(snapshot.isStory)

        // 1. Update MediaMetadata whenever title, artist, album, duration, or artwork changes
        val metaSig = "${snapshot.mediaId}|${snapshot.title}|${snapshot.artist}|${snapshot.album}|${snapshot.durationMs}|${cachedArtworkBitmap?.generationId ?: 0}"
        if (metaSig != lastMetadataSignature) {
            lastMetadataSignature = metaSig
            updateMediaMetadata(snapshot, currentArtwork)
        }

        // 2. Sync live PlaybackState (drives lock-screen play/pause state & interactive progress scrubber)
        updatePlaybackState(snapshot)

        // 3. Post or update MediaStyle notification & foreground state
        val notifSig = "${snapshot.mediaId}|${snapshot.title}|${snapshot.artist}|${snapshot.isPlaying}|${snapshot.isBuffering}|${snapshot.canSkipPrevious}|${snapshot.canSkipNext}|${cachedArtworkBitmap?.generationId ?: 0}"
        if (notifSig != lastNotificationSignature || (forceForegroundIfNeeded && !isInForeground)) {
            lastNotificationSignature = notifSig
            val notification = buildMediaNotification(snapshot, currentArtwork)
            if (snapshot.isPlaying || snapshot.isBuffering || forceForegroundIfNeeded) {
                promoteToForeground(notification)
            } else {
                if (isInForeground) {
                    try {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
                    } catch (_: Exception) {
                    }
                    isInForeground = false
                }
                try {
                    notificationManager.notify(NOTIFICATION_ID, notification)
                } catch (_: SecurityException) {
                    // POST_NOTIFICATIONS not granted yet on Android 13+; MediaSession still remains active
                }
            }
        }
    }

    private fun updateMediaMetadata(snapshot: SakinahMediaSnapshot, artwork: Bitmap?) {
        val builder = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, snapshot.mediaId)
            .putString(MediaMetadata.METADATA_KEY_TITLE, snapshot.title)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, snapshot.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, snapshot.artist)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, snapshot.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, snapshot.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, snapshot.durationMs.coerceAtLeast(0L))

        if (artwork != null) {
            builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
            builder.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork)
        }
        try {
            mediaSession.setMetadata(builder.build())
        } catch (_: Exception) {
        }
    }

    private fun updatePlaybackState(snapshot: SakinahMediaSnapshot) {
        val stateCode = when {
            snapshot.isBuffering -> PlaybackState.STATE_BUFFERING
            snapshot.isPlaying -> PlaybackState.STATE_PLAYING
            else -> PlaybackState.STATE_PAUSED
        }
        val speed = if (snapshot.isPlaying) snapshot.playbackSpeed.coerceIn(0.5f, 2.5f) else 0f
        val nowElapsed = SystemClock.elapsedRealtime()

        // Avoid redundant IPC updates every 400ms when position is progressing smoothly;
        // always push immediately on state change, speed change, seek jump (>1.5s), or every 2.5s
        val expectedPos = if (lastSyncedStateCode == PlaybackState.STATE_PLAYING && lastSyncedPositionMs >= 0L) {
            lastSyncedPositionMs + ((nowElapsed - lastPlaybackStateSyncElapsedMs) * lastSyncedSpeed).toLong()
        } else {
            lastSyncedPositionMs
        }
        val drifted = kotlin.math.abs(snapshot.positionMs - expectedPos) > 1500L
        val elapsedEnough = (nowElapsed - lastPlaybackStateSyncElapsedMs) >= 2500L
        if (stateCode == lastSyncedStateCode && speed == lastSyncedSpeed && !drifted && !elapsedEnough) {
            return
        }

        lastSyncedStateCode = stateCode
        lastSyncedSpeed = speed
        lastSyncedPositionMs = snapshot.positionMs
        lastPlaybackStateSyncElapsedMs = nowElapsed

        var actions = PlaybackState.ACTION_PLAY or
            PlaybackState.ACTION_PAUSE or
            PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_STOP or
            PlaybackState.ACTION_SEEK_TO or
            PlaybackState.ACTION_REWIND or
            PlaybackState.ACTION_FAST_FORWARD

        if (snapshot.canSkipPrevious) {
            actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        }
        if (snapshot.canSkipNext) {
            actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
        }

        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(
                stateCode,
                snapshot.positionMs.coerceAtLeast(0L),
                speed,
                nowElapsed
            )
            .build()

        try {
            mediaSession.setPlaybackState(playbackState)
            if (!mediaSession.isActive) {
                mediaSession.isActive = true
            }
        } catch (_: Exception) {
        }
    }

    private fun buildMediaNotification(
        snapshot: SakinahMediaSnapshot,
        artwork: Bitmap?
    ): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            "Previous",
            createServiceActionPendingIntent(ACTION_PREVIOUS, 101)
        ).build()

        val rewindAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_rew),
            "Back 10s",
            createServiceActionPendingIntent(ACTION_REWIND, 102)
        ).build()

        val playPauseIcon = if (snapshot.isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (snapshot.isPlaying) "Pause" else "Play"
        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(this, playPauseIcon),
            playPauseLabel,
            createServiceActionPendingIntent(ACTION_TOGGLE_PLAY_PAUSE, 103)
        ).build()

        val forwardAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_ff),
            "Forward 10s",
            createServiceActionPendingIntent(ACTION_FAST_FORWARD, 104)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_next),
            "Next",
            createServiceActionPendingIntent(ACTION_NEXT, 105)
        ).build()

        val mediaStyle = Notification.MediaStyle()
            .setMediaSession(mediaSession.sessionToken)
            .setShowActionsInCompactView(0, 2, 4)

        builder
            .setSmallIcon(R.drawable.ic_stat_sakinah)
            .setContentTitle(snapshot.title)
            .setContentText(snapshot.artist)
            .setSubText(snapshot.album)
            .setContentIntent(createOpenAppPendingIntent())
            .setDeleteIntent(createServiceActionPendingIntent(ACTION_STOP, 106))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(snapshot.isPlaying || snapshot.isBuffering)
            .addAction(prevAction)
            .addAction(rewindAction)
            .addAction(playPauseAction)
            .addAction(forwardAction)
            .addAction(nextAction)
            .setStyle(mediaStyle)

        if (artwork != null) {
            builder.setLargeIcon(artwork)
        }

        return builder.build()
    }

    private fun promoteToForeground(notification: Notification) {
        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            isInForeground = true
        } catch (_: Throwable) {
            try {
                notificationManager.notify(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {
            }
        }
    }

    private fun stopSelfAndClearNotification() {
        abandonAudioFocus()
        try {
            mediaSession.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_STOPPED, 0L, 0f)
                    .build()
            )
            mediaSession.isActive = false
        } catch (_: Exception) {
        }
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        try {
            notificationManager.cancel(NOTIFICATION_ID)
        } catch (_: Exception) {
        }
        isInForeground = false
        stopSelf()
    }

    private fun loadArtworkBitmapAsync(url: String?, isStory: Boolean) {
        artworkLoadJob?.cancel()
        if (url.isNullOrBlank()) {
            val current = SakinahMediaBridge.snapshot.value
            if (current.hasActiveMedia) {
                val fallback = getFallbackBitmap(isStory)
                lastMetadataSignature = ""
                lastNotificationSignature = ""
                updateMediaMetadata(current, fallback)
                val notif = buildMediaNotification(current, fallback)
                if (isInForeground) {
                    promoteToForeground(notif)
                } else {
                    try {
                        notificationManager.notify(NOTIFICATION_ID, notif)
                    } catch (_: Throwable) {
                    }
                }
            }
            return
        }

        artworkLoadJob = serviceScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                try {
                    val request = ImageRequest.Builder(this@SakinahPlaybackService)
                        .data(url)
                        .size(512, 512)
                        .allowHardware(false)
                        .build()
                    val result = imageLoader.execute(request)
                    if (result is SuccessResult) {
                        (result.drawable as? BitmapDrawable)?.bitmap
                    } else null
                } catch (_: Throwable) {
                    null
                }
            }

            if (url == cachedArtworkUrl) {
                cachedArtworkBitmap = loaded
                val snap = SakinahMediaBridge.snapshot.value
                if (snap.hasActiveMedia) {
                    val finalArt = loaded ?: getFallbackBitmap(snap.isStory)
                    lastMetadataSignature = ""
                    lastNotificationSignature = ""
                    updateMediaMetadata(snap, finalArt)
                    val notif = buildMediaNotification(snap, finalArt)
                    if (isInForeground) {
                        promoteToForeground(notif)
                    } else {
                        try {
                            notificationManager.notify(NOTIFICATION_ID, notif)
                        } catch (_: Throwable) {
                        }
                    }
                }
            }
        }
    }

    private fun getFallbackBitmap(isStory: Boolean): Bitmap? {
        return try {
            if (isStory) {
                fallbackStoryBitmap ?: decodeScaledDrawable(R.drawable.img_story_cover).also {
                    fallbackStoryBitmap = it
                }
            } else {
                fallbackQuranBitmap ?: decodeScaledDrawable(R.drawable.img_hero_sanctuary).also {
                    fallbackQuranBitmap = it
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun decodeScaledDrawable(resId: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        return BitmapFactory.decodeResource(resources, resId, opts)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Audio Playback Controls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Lock screen and notification media controls for Sakinah Quran & Stories playback"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createOpenAppPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createServiceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SakinahPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestAudioFocusIfNeeded() {
        if (hasAudioFocus) return
        try {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .build()
                audioFocusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
            }
            hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Throwable) {
        }
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus && audioFocusRequest == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(audioFocusChangeListener)
            }
        } catch (_: Throwable) {
        } finally {
            hasAudioFocus = false
        }
    }

    private fun registerBecomingNoisyReceiver() {
        if (noisyReceiverRegistered) return
        try {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        } catch (_: Throwable) {
        }
    }

    private fun unregisterBecomingNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        try {
            unregisterReceiver(becomingNoisyReceiver)
        } catch (_: Throwable) {
        } finally {
            noisyReceiverRegistered = false
        }
    }
}
