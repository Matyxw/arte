package com.sonorastream.app.media.dsp

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.sonorastream.app.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sonic Logo acústico de CUT 33 (v7.0 §9.4), estrictamente opt-in:
 * micro-relé 1.8 kHz + quinta abierta A2 (110 Hz) / E3 (164.81 Hz) en piano de fieltro
 * con decaimiento orgánico a 1.35 s (techo conservador <= -1.5 dBTP).
 */
@Singleton
class SonicLogoPlayer @Inject constructor(
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + defaultDispatcher)
    private val playedThisSession = AtomicBoolean(false)

    fun playIfOptedIn(enabled: Boolean) {
        if (!enabled) return
        if (!playedThisSession.compareAndSet(false, true)) return

        scope.launch {
            runCatching { playSynthesizedSignature() }
        }
    }

    private fun playSynthesizedSignature() {
        val sampleRate = 44_100
        val durationSec = 1.35
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(totalSamples)

        val relayFreq = 1800.0
        val a2Freq = 110.0
        val e3Freq = 164.81

        for (i in 0 until totalSamples) {
            val t = i / sampleRate.toDouble()

            // Micro-relé inicial de 18 ms
            val relay = if (t < 0.022) {
                val env = exp(-t * 220.0) * (1.0 - exp(-t * 1500.0))
                sin(2.0 * PI * relayFreq * t) * env * 0.14
            } else {
                0.0
            }

            // Quinta abierta A2/E3 con armónicos suaves de fieltro iniciando en t = 0.03s
            val chordT = (t - 0.03).coerceAtLeast(0.0)
            val attack = 1.0 - exp(-chordT * 65.0)
            val decay = exp(-chordT * 2.45)
            val fadeOut = if (t > 1.15) ((1.35 - t) / 0.20).coerceIn(0.0, 1.0) else 1.0

            val fundamentalA2 = sin(2.0 * PI * a2Freq * chordT) * 0.55 +
                sin(2.0 * PI * (a2Freq * 2.0) * chordT) * 0.14
            val fifthE3 = sin(2.0 * PI * e3Freq * chordT) * 0.45 +
                sin(2.0 * PI * (e3Freq * 2.0) * chordT) * 0.10

            val sample = (relay + (fundamentalA2 + fifthE3) * attack * decay * fadeOut * 0.26)
                .coerceIn(-0.82, 0.82)
            pcm[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }

        val track = AudioTrack.Builder()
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
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()

        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(1400L)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
