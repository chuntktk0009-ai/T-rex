package com.example.sound

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

class DinoSoundPlayer {

    enum class Effect {
        HAPPY_CHIRP,
        EAT_NOM,
        JUMP_BOING,
        SLEEP_LULLABY,
        LEVEL_UP
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun play(effect: Effect, enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            runCatching {
                when (effect) {
                    Effect.HAPPY_CHIRP -> playSequence(
                        listOf(523.25 to 70, 659.25 to 80, 783.99 to 110)
                    )
                    Effect.EAT_NOM -> playSequence(
                        listOf(392.0 to 65, 493.88 to 65, 392.0 to 70, 523.25 to 90)
                    )
                    Effect.JUMP_BOING -> playSweep(320.0, 840.0, 160)
                    Effect.SLEEP_LULLABY -> playSequence(
                        listOf(523.25 to 120, 440.0 to 140, 392.0 to 190)
                    )
                    Effect.LEVEL_UP -> playSequence(
                        listOf(523.25 to 80, 659.25 to 80, 783.99 to 80, 1046.5 to 160)
                    )
                }
            }
        }
    }

    private fun playSequence(notes: List<Pair<Double, Int>>) {
        val sampleRate = 22050
        val totalSamples = notes.sumOf { (sampleRate * it.second) / 1000 }
        val pcm = ShortArray(totalSamples)
        var offset = 0
        for ((freq, durationMs) in notes) {
            val count = (sampleRate * durationMs) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val env = fadeEnvelope(i, count)
                val sample = sin(2.0 * PI * freq * t) * env * 0.28
                pcm[offset + i] = (sample * Short.MAX_VALUE).toInt().toShort()
            }
            offset += count
        }
        writePcm(sampleRate, pcm)
    }

    private fun playSweep(startFreq: Double, endFreq: Double, durationMs: Int) {
        val sampleRate = 22050
        val count = (sampleRate * durationMs) / 1000
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val progress = i.toDouble() / count
            val freq = startFreq + (endFreq - startFreq) * progress
            phase += 2.0 * PI * freq / sampleRate
            val env = fadeEnvelope(i, count)
            pcm[i] = (sin(phase) * env * 0.28 * Short.MAX_VALUE).toInt().toShort()
        }
        writePcm(sampleRate, pcm)
    }

    private fun fadeEnvelope(index: Int, total: Int): Double {
        val attack = (total * 0.12).coerceAtLeast(1.0)
        val release = (total * 0.35).coerceAtLeast(1.0)
        return when {
            index < attack -> index / attack
            index > total - release -> ((total - index) / release).coerceAtLeast(0.0)
            else -> 1.0
        }
    }

    private fun writePcm(sampleRate: Int, pcm: ShortArray) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / sampleRate) + 40L)
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }
}
