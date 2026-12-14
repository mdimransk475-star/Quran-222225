package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import com.example.data.AmbientChannel
import com.example.data.AmbientChannelState
import com.example.data.CustomAmbientSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synchronized ambient sound mixer supporting:
 * 1. Built-in real-time PCM synthesized soundscapes (Rain, Ocean, Wind, Stream) via AudioTrack.
 * 2. Admin-uploaded custom ambient audio loops (.mp3, .wav, .ogg) via looping MediaPlayer.
 *
 * Strictly bound to main Quran/Story playback state: when main audio pauses, stops, or completes,
 * all ambient sound output immediately pauses/stops and resumes automatically when Play resumes.
 */
class AmbientSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var synthJob: Job? = null
    private var audioTrack: AudioTrack? = null

    private var customPlayer: MediaPlayer? = null
    private var customPreparedUrl: String? = null
    private var customIsPrepared: Boolean = false

    private val _channels = MutableStateFlow(
        AmbientChannel.entries.map { AmbientChannelState(channel = it, enabled = false, volume = 0.45f) }
    )
    val channels: StateFlow<List<AmbientChannelState>> = _channels.asStateFlow()

    private val _activeCustomSound = MutableStateFlow<CustomAmbientSound?>(null)
    val activeCustomSound: StateFlow<CustomAmbientSound?> = _activeCustomSound.asStateFlow()

    private val _customVolume = MutableStateFlow(0.55f)
    val customVolume: StateFlow<Float> = _customVolume.asStateFlow()

    private val _masterVolume = MutableStateFlow(1.0f)
    val masterVolume: StateFlow<Float> = _masterVolume.asStateFlow()

    private val _isMasterMuted = MutableStateFlow(false)
    val isMasterMuted: StateFlow<Boolean> = _isMasterMuted.asStateFlow()

    private val _isMainPlaybackActive = MutableStateFlow(false)
    val isMainPlaybackActive: StateFlow<Boolean> = _isMainPlaybackActive.asStateFlow()

    @Volatile private var rainGain = 0f
    @Volatile private var oceanGain = 0f
    @Volatile private var windGain = 0f
    @Volatile private var streamGain = 0f
    @Volatile private var masterGain = 1f
    @Volatile private var fadeMultiplier = 1f

    private fun effectiveMasterGain(): Float =
        ((if (_isMasterMuted.value) 0f else _masterVolume.value) * fadeMultiplier).coerceIn(0f, 1f)

    private fun refreshMasterGainAndCustomVolume() {
        masterGain = if (_isMasterMuted.value) 0f else _masterVolume.value
        val effVol = (_customVolume.value * effectiveMasterGain()).coerceIn(0f, 1f)
        try {
            if (customIsPrepared) {
                customPlayer?.setVolume(effVol, effVol)
            }
        } catch (_: Exception) {
        }
    }

    fun setMasterVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _masterVolume.value = clamped
        if (clamped > 0.01f && _isMasterMuted.value) {
            _isMasterMuted.value = false
        }
        refreshMasterGainAndCustomVolume()
        syncOutputs()
    }

    fun setMasterMuted(muted: Boolean) {
        _isMasterMuted.value = muted
        refreshMasterGainAndCustomVolume()
        syncOutputs()
    }

    fun toggleMasterMute() {
        _isMasterMuted.value = !_isMasterMuted.value
        refreshMasterGainAndCustomVolume()
        syncOutputs()
    }

    fun setMainPlaybackActive(active: Boolean) {
        if (_isMainPlaybackActive.value == active) {
            // Still ensure outputs match state strictly
            syncOutputs()
            return
        }
        _isMainPlaybackActive.value = active
        if (active) {
            fadeMultiplier = 1f
        }
        syncOutputs()
    }

    fun setFadeMultiplier(multiplier: Float) {
        fadeMultiplier = multiplier.coerceIn(0f, 1f)
        refreshMasterGainAndCustomVolume()
    }

    fun toggleChannel(channel: AmbientChannel) {
        val updated = _channels.value.map {
            if (it.channel == channel) it.copy(enabled = !it.enabled) else it
        }
        _channels.value = updated
        refreshBuiltInGains(updated)
        syncOutputs()
    }

    fun selectSingleBuiltInChannel(channel: AmbientChannel) {
        _activeCustomSound.value = null
        releaseCustomPlayer()
        val updated = _channels.value.map {
            it.copy(enabled = it.channel == channel)
        }
        _channels.value = updated
        refreshBuiltInGains(updated)
        syncOutputs()
    }

    fun setVolume(channel: AmbientChannel, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val updated = _channels.value.map {
            if (it.channel == channel) {
                it.copy(volume = clamped, enabled = if (clamped > 0.01f) true else it.enabled)
            } else it
        }
        _channels.value = updated
        refreshBuiltInGains(updated)
        syncOutputs()
    }

    fun toggleCustomSound(sound: CustomAmbientSound) {
        if (_activeCustomSound.value?.id == sound.id) {
            _activeCustomSound.value = null
            releaseCustomPlayer()
        } else {
            // Switch custom selection cleanly and disable other conflicting custom player
            _activeCustomSound.value = sound
            // Keep built-in channels or disable them if user is picking custom ambient directly;
            // we turn off built-in so the pill reflects the newly chosen sound cleanly while still allowing layering via toggles.
            val cleared = _channels.value.map { it.copy(enabled = false) }
            _channels.value = cleared
            refreshBuiltInGains(cleared)
            prepareCustomPlayer(sound)
        }
        syncOutputs()
    }

    fun setCustomVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _customVolume.value = clamped
        refreshMasterGainAndCustomVolume()
        syncOutputs()
    }

    fun syncCustomCatalog(sounds: List<CustomAmbientSound>) {
        val current = _activeCustomSound.value ?: return
        val match = sounds.firstOrNull { it.id == current.id && it.published }
        if (match == null) {
            _activeCustomSound.value = null
            releaseCustomPlayer()
            syncOutputs()
        } else if (match.audioUrl != current.audioUrl || match.title != current.title) {
            _activeCustomSound.value = match
            if (match.audioUrl != current.audioUrl) {
                prepareCustomPlayer(match)
            }
        }
    }

    fun stopAll() {
        val updated = _channels.value.map { it.copy(enabled = false) }
        _channels.value = updated
        refreshBuiltInGains(updated)
        _activeCustomSound.value = null
        releaseCustomPlayer()
        syncOutputs()
    }

    private fun refreshBuiltInGains(updated: List<AmbientChannelState>) {
        rainGain = updated.first { it.channel == AmbientChannel.RAIN }.let { if (it.enabled) it.volume else 0f }
        oceanGain = updated.first { it.channel == AmbientChannel.OCEAN }.let { if (it.enabled) it.volume else 0f }
        windGain = updated.first { it.channel == AmbientChannel.WIND }.let { if (it.enabled) it.volume else 0f }
        streamGain = updated.first { it.channel == AmbientChannel.STREAM }.let { if (it.enabled) it.volume else 0f }
    }

    private fun syncOutputs() {
        val mainActive = _isMainPlaybackActive.value

        // 1. Built-in procedural AudioTrack sync
        val anyBuiltInEnabled = _channels.value.any { it.enabled && it.volume > 0.01f }
        if (mainActive && anyBuiltInEnabled) {
            if (synthJob == null) {
                startSynthLoop()
            }
        } else {
            if (synthJob != null) {
                stopSynthLoop()
            }
        }

        // 2. Custom uploaded ambient audio sync
        val custom = _activeCustomSound.value
        val customVol = _customVolume.value
        val effMaster = effectiveMasterGain()
        if (mainActive && custom != null && customVol > 0.01f) {
            if (customPreparedUrl != custom.audioUrl || customPlayer == null) {
                prepareCustomPlayer(custom)
            } else if (customIsPrepared) {
                try {
                    val effVol = (customVol * effMaster).coerceIn(0f, 1f)
                    customPlayer?.setVolume(effVol, effVol)
                    if (customPlayer?.isPlaying == false) {
                        customPlayer?.start()
                    }
                } catch (_: Exception) {
                }
            }
        } else {
            try {
                if (customIsPrepared && customPlayer?.isPlaying == true) {
                    customPlayer?.pause()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun prepareCustomPlayer(sound: CustomAmbientSound) {
        val url = sound.audioUrl.trim()
        if (url.isEmpty()) return
        releaseCustomPlayer()
        customPreparedUrl = url
        customIsPrepared = false

        val mp = try {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = true
                setOnPreparedListener { preparedMp ->
                    if (_activeCustomSound.value?.id != sound.id || customPlayer !== this) {
                        return@setOnPreparedListener
                    }
                    customIsPrepared = true
                    try {
                        preparedMp.isLooping = true
                        val effVol = (_customVolume.value * effectiveMasterGain()).coerceIn(0f, 1f)
                        preparedMp.setVolume(effVol, effVol)
                        if (_isMainPlaybackActive.value && _customVolume.value > 0.01f) {
                            preparedMp.start()
                        }
                    } catch (_: Throwable) {
                    }
                }
                setOnErrorListener { _, _, _ ->
                    customIsPrepared = false
                    true
                }
            }
        } catch (_: Throwable) {
            customPreparedUrl = null
            customIsPrepared = false
            return
        }
        customPlayer = mp

        mainScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (customPlayer !== mp) return@withContext
                    if (url.startsWith("content://") || url.startsWith("file://")) {
                        mp.setDataSource(appContext, Uri.parse(url))
                    } else {
                        mp.setDataSource(url)
                    }
                    if (customPlayer !== mp) return@withContext
                    mp.prepareAsync()
                }
            } catch (_: Throwable) {
                if (customPlayer === mp) {
                    releaseCustomPlayer()
                }
            }
        }
    }

    private fun releaseCustomPlayer() {
        customIsPrepared = false
        customPreparedUrl = null
        try {
            customPlayer?.reset()
        } catch (_: Throwable) {
        }
        try {
            customPlayer?.release()
        } catch (_: Throwable) {
        } finally {
            customPlayer = null
        }
    }

    private fun startSynthLoop() {
        val sampleRate = 22050
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            return
        }

        audioTrack = track
        try {
            track.play()
        } catch (_: Exception) {
            track.release()
            audioTrack = null
            return
        }

        synthJob = scope.launch {
            val chunkSize = 1024
            val buffer = ShortArray(chunkSize)
            val rng = Random(System.nanoTime())

            var rainLp = 0f
            var rainDropAmp = 0f
            var oceanLp1 = 0f
            var oceanLp2 = 0f
            var windLp = 0f
            var windBp = 0f
            var streamLp = 0f
            var streamMod = 0f
            var sampleIndex = 0L

            while (isActive) {
                val mult = (masterGain * fadeMultiplier).coerceIn(0f, 1f)
                val rG = rainGain * mult
                val oG = oceanGain * mult
                val wG = windGain * mult
                val sG = streamGain * mult

                for (i in 0 until chunkSize) {
                    val t = sampleIndex / sampleRate.toDouble()
                    val white = (rng.nextFloat() * 2f - 1f)
                    var mixed = 0f

                    if (rG > 0.001f) {
                        rainLp = rainLp * 0.84f + white * 0.16f
                        if (rng.nextFloat() < 0.0022f) {
                            rainDropAmp = 0.25f + rng.nextFloat() * 0.25f
                        }
                        rainDropAmp *= 0.96f
                        val rainSample = (rainLp * 1.4f + white * 0.08f + rainDropAmp * white * 0.35f)
                        mixed += rainSample * rG * 0.55f
                    }

                    if (oG > 0.001f) {
                        val swell = (0.5 + 0.5 * sin(2.0 * PI * 0.095 * t)).toFloat()
                        val swellCurve = swell * swell
                        oceanLp1 = oceanLp1 * 0.94f + white * 0.06f
                        oceanLp2 = oceanLp2 * 0.90f + oceanLp1 * 0.10f
                        val foam = white * 0.04f * swellCurve
                        mixed += (oceanLp2 * (0.6f + 1.8f * swellCurve) + foam) * oG * 0.75f
                    }

                    if (wG > 0.001f) {
                        val gust = (0.55 + 0.45 * sin(2.0 * PI * 0.14 * t + 1.2)).toFloat()
                        val cutoff = 0.03f + 0.05f * gust
                        windLp += cutoff * (white - windLp)
                        windBp = windBp * 0.96f + (windLp - windBp) * 0.18f
                        mixed += windBp * gust * wG * 0.70f
                    }

                    if (sG > 0.001f) {
                        val ripple = (0.65 + 0.35 * sin(2.0 * PI * 2.3 * t) * sin(2.0 * PI * 0.41 * t)).toFloat()
                        streamLp = streamLp * 0.72f + white * 0.28f
                        streamMod = streamMod * 0.92f + (white - streamLp) * 0.08f
                        mixed += (streamLp * 0.55f + streamMod * 1.4f) * ripple * sG * 0.48f
                    }

                    val clipped = mixed.coerceIn(-0.92f, 0.92f)
                    buffer[i] = (clipped * Short.MAX_VALUE).toInt().toShort()
                    sampleIndex++
                }

                try {
                    track.write(buffer, 0, chunkSize)
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun stopSynthLoop() {
        synthJob?.cancel()
        synthJob = null
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    fun release() {
        _isMainPlaybackActive.value = false
        stopSynthLoop()
        releaseCustomPlayer()
    }
}
