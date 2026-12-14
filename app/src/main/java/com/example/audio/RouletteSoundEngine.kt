package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.Random
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Pure PCM-synthesized mechanical ratchet wheel sound & haptic engine (zero external MP3s).
 *
 * Synthesizes:
 * 1. Crisp wooden/mechanical ratchet tick ("prrrr" at high spin speeds, fuller "pot... pot..." on deceleration)
 *    combining a short band-limited noise click transient with damped low-mid woody resonances.
 * 2. Warm acoustic lock-in chime when the roulette lands on the winning reciter.
 * 3. Subtle 25ms Android haptic pulse on winner lock-in (plus delicate micro-ticks on final pegs).
 */
class RouletteSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val sampleRate = 44_100

    private val fastTickPool = mutableListOf<AudioTrack>()
    private val slowTickPool = mutableListOf<AudioTrack>()
    private var chimeTrack: AudioTrack? = null

    private var fastPoolCursor = 0
    private var slowPoolCursor = 0
    @Volatile
    private var released = false

    init {
        val fastPcm = synthesizeWoodenRatchetTick(
            durationMs = 20,
            fundamentalHz = 540.0,
            overtoneHz = 1180.0,
            snapHz = 2350.0,
            noiseMix = 0.42,
            decayRate = 220.0,
            gain = 0.56
        )
        val slowPcm = synthesizeWoodenRatchetTick(
            durationMs = 30,
            fundamentalHz = 365.0,
            overtoneHz = 790.0,
            snapHz = 1620.0,
            noiseMix = 0.34,
            decayRate = 145.0,
            gain = 0.72
        )
        val chimePcm = synthesizeWarmLockChime(durationMs = 460)

        repeat(4) {
            createStaticTrack(fastPcm)?.let { fastTickPool.add(it) }
        }
        repeat(4) {
            createStaticTrack(slowPcm)?.let { slowTickPool.add(it) }
        }
        chimeTrack = createStaticTrack(chimePcm)
    }

    /**
     * Fires a single mechanical peg click.
     * [isSlowDecelerating] switches to the slightly fuller woody "pot" click during final deceleration.
     */
    fun playRatchetTick(isSlowDecelerating: Boolean, volumeScale: Float = 1.0f) {
        if (released) return
        val pool = if (isSlowDecelerating) slowTickPool else fastTickPool
        if (pool.isEmpty()) return

        val idx = if (isSlowDecelerating) {
            val i = slowPoolCursor % pool.size
            slowPoolCursor++
            i
        } else {
            val i = fastPoolCursor % pool.size
            fastPoolCursor++
            i
        }
        val track = pool[idx]
        val vol = volumeScale.coerceIn(0.15f, 1.0f)
        playStaticTrack(track, vol)
    }

    /**
     * Plays the warm acoustic lock-in chime + subtle 25ms haptic pulse when the winner is selected.
     */
    fun playLockInChimeAndHaptic() {
        if (released) return
        chimeTrack?.let { playStaticTrack(it, 0.85f) }
        triggerHapticPulse(durationMs = 25L, amplitude = 160)
    }

    /**
     * Tiny tactile tick for the final 3-4 slow pegs before stopping.
     */
    fun triggerMicroTickHaptic() {
        if (released) return
        triggerHapticPulse(durationMs = 10L, amplitude = 75)
    }

    private fun triggerHapticPulse(durationMs: Long, amplitude: Int) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (vibrator.hasAmplitudeControl()) {
                    amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun playStaticTrack(track: AudioTrack, volume: Float) {
        try {
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
            } else {
                track.stop()
            }
            track.reloadStaticData()
            track.setVolume(volume)
            track.play()
        } catch (_: Throwable) {
        }
    }

    private fun createStaticTrack(samples: ShortArray): AudioTrack? {
        return try {
            val byteSize = samples.size * 2
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.write(samples, 0, samples.size)
                track
            } else {
                track.release()
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Synthesizes a realistic woody mechanical ratchet click:
     * - Ultra-short band-passed noise burst (2-5ms peg snap)
     * - Low-mid damped woody body knock (fundamental + hollow overtone)
     * - Subtle pitch-drop thump for authentic physical "pot" character
     */
    private fun synthesizeWoodenRatchetTick(
        durationMs: Int,
        fundamentalHz: Double,
        overtoneHz: Double,
        snapHz: Double,
        noiseMix: Double,
        decayRate: Double,
        gain: Double
    ): ShortArray {
        val totalSamples = (sampleRate * durationMs) / 1000
        val out = ShortArray(totalSamples)
        val rng = Random(42091L + durationMs)
        var prevNoise = 0.0
        var lowPassedNoise = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            // 0.7ms crisp attack to avoid harsh DC click
            val attack = (t / 0.0007).coerceAtMost(1.0)
            // Fast noise burst for physical peg impact
            val white = rng.nextDouble() * 2.0 - 1.0
            // Simple 1-pole band-pass approximation (high-pass then low-pass)
            val hp = white - prevNoise * 0.65
            prevNoise = white
            lowPassedNoise = lowPassedNoise * 0.55 + hp * 0.45
            val noiseEnv = exp(-t * 520.0)
            val noiseComp = lowPassedNoise * noiseEnv * noiseMix

            // Slight downward pitch bend over first 8ms gives a satisfying wooden "pot" pop
            val pitchBend = 1.0 + 0.16 * exp(-t * 320.0)
            val bodyEnv = exp(-t * decayRate)
            val snapEnv = exp(-t * (decayRate * 2.1))

            val body = (
                sin(2.0 * PI * fundamentalHz * pitchBend * t) * 0.65 +
                    sin(2.0 * PI * overtoneHz * t) * 0.28
                ) * bodyEnv
            val snap = sin(2.0 * PI * snapHz * t) * 0.18 * snapEnv

            val sample = (body + snap + noiseComp) * attack * gain
            out[i] = (sample.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    /**
     * Synthesizes a soft warm acoustic chord chime (C5 + E5 + G5 + soft C6 shimmer)
     * when the roulette locks onto the selected reciter.
     */
    private fun synthesizeWarmLockChime(durationMs: Int): ShortArray {
        val totalSamples = (sampleRate * durationMs) / 1000
        val out = ShortArray(totalSamples)
        val notes = listOf(
            Triple(523.25, 0.34, 6.2),   // C5
            Triple(659.25, 0.26, 7.0),   // E5
            Triple(783.99, 0.24, 7.6),   // G5
            Triple(1046.50, 0.12, 10.5)  // C6 gentle harmonic sparkle
        )
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            val attack = (t / 0.008).coerceAtMost(1.0)
            var sum = 0.0
            for (idx in notes.indices) {
                val (freq, amp, decay) = notes[idx]
                // Tiny 18ms arpeggio bloom across notes makes the chime feel warm & luxurious
                val noteStart = idx * 0.018
                if (t >= noteStart) {
                    val nt = t - noteStart
                    val noteAttack = (nt / 0.006).coerceAtMost(1.0)
                    sum += sin(2.0 * PI * freq * nt) * amp * exp(-nt * decay) * noteAttack
                }
            }
            val tailFade = if (i > totalSamples - 600) {
                (totalSamples - i).toDouble() / 600.0
            } else {
                1.0
            }
            val sample = sum * attack * tailFade * 0.72
            out[i] = (sample.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun release() {
        released = true
        fastTickPool.forEach { runCatching { it.release() } }
        fastTickPool.clear()
        slowTickPool.forEach { runCatching { it.release() } }
        slowTickPool.clear()
        runCatching { chimeTrack?.release() }
        chimeTrack = null
    }
}
