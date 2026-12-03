package com.sonorastream.app.media.dsp

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sonorastream.app.domain.model.EbuR128Mode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Procesador DSP EBU R128 propio en PCM flotante de 32 bits (v7.0 §9.2):
 * - Cero LoudnessEnhancer.
 * - Techo de seguridad True-Peak a -1.0 dBTP (0.8912509 lineal).
 * - Soporta ganancia por Álbum / por Corte desde metadatos reales cuando están disponibles,
 *   o protección de techo -1.0 dBTP cuando no hay etiqueta ReplayGain explícita.
 * - Bypass transparente automático en radios en vivo y en Modo Directo USB.
 */
@Singleton
@UnstableApi
class EbuR128AudioProcessor @Inject constructor() : BaseAudioProcessor() {

    data class DspConfig(
        val mode: EbuR128Mode = EbuR128Mode.ALBUM,
        val isLiveStream: Boolean = false,
        val usbDirectActive: Boolean = false,
        val albumGainDb: Float? = null,
        val trackGainDb: Float? = null
    ) {
        val isHardBypassed: Boolean
            get() = isLiveStream || usbDirectActive

        val isNormalizationActive: Boolean
            get() = !isHardBypassed && mode != EbuR128Mode.OFF

        val effectiveGainDb: Float
            get() {
                if (isHardBypassed || mode == EbuR128Mode.OFF) return 0f
                val targetGain = when (mode) {
                    EbuR128Mode.ALBUM -> albumGainDb ?: trackGainDb
                    EbuR128Mode.CUT -> trackGainDb ?: albumGainDb
                    EbuR128Mode.OFF -> 0f
                }
                return targetGain?.coerceIn(-12f, 6f) ?: 0f
            }
    }

    private val configRef = AtomicReference(DspConfig())
    private var limiterGain = 1.0f

    fun updateConfig(config: DspConfig) {
        configRef.set(config)
    }

    fun currentConfig(): DspConfig = configRef.get()

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        val config = configRef.get()
        // Bypass absoluto en Modo Directo USB o radios en vivo: cero conversión PCM
        if (config.isHardBypassed) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT -> AudioProcessor.AudioFormat(
                inputAudioFormat.sampleRate,
                inputAudioFormat.channelCount,
                C.ENCODING_PCM_FLOAT
            )
            else -> throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val format = inputAudioFormat
        val encoding = format.encoding
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT,
            C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }

        val sampleCount = remaining / bytesPerSample
        if (sampleCount <= 0) return

        val config = configRef.get()
        val applyNormalization = config.isNormalizationActive
        val linearGain = if (applyNormalization) {
            10.0.pow(config.effectiveGainDb.toDouble() / 20.0).toFloat()
        } else {
            1.0f
        }

        val outBuffer = replaceOutputBuffer(sampleCount * 4)
        outBuffer.order(ByteOrder.nativeOrder())

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        var position = inputBuffer.position()
        val limit = inputBuffer.limit()

        while (position + bytesPerSample <= limit) {
            val rawSample = when (encoding) {
                C.ENCODING_PCM_16BIT -> {
                    val s = inputBuffer.getShort(position)
                    s.toFloat() / 32768f
                }
                C.ENCODING_PCM_24BIT -> {
                    val b0 = inputBuffer.get(position).toInt() and 0xFF
                    val b1 = inputBuffer.get(position + 1).toInt() and 0xFF
                    val b2 = inputBuffer.get(position + 2).toInt()
                    val combined = (b2 shl 16) or (b1 shl 8) or b0
                    combined.toFloat() / 8388608f
                }
                C.ENCODING_PCM_32BIT -> {
                    val i = inputBuffer.getInt(position)
                    i.toFloat() / 2147483648f
                }
                C.ENCODING_PCM_FLOAT -> {
                    inputBuffer.getFloat(position)
                }
                else -> 0f
            }

            val processed = if (applyNormalization) {
                val gained = rawSample * linearGain
                val absPeak = abs(gained)
                val targetLimiter = if (absPeak > TRUE_PEAK_CEILING_LINEAR) {
                    TRUE_PEAK_CEILING_LINEAR / absPeak
                } else {
                    1.0f
                }
                limiterGain = if (targetLimiter < limiterGain) {
                    targetLimiter
                } else {
                    min(1.0f, limiterGain + LIMITER_RELEASE_COEFF)
                }
                val limited = gained * limiterGain
                if (abs(limited) > TRUE_PEAK_CEILING_LINEAR) {
                    TRUE_PEAK_CEILING_LINEAR * tanh((limited / TRUE_PEAK_CEILING_LINEAR).toDouble()).toFloat()
                } else {
                    limited
                }
            } else {
                rawSample
            }

            outBuffer.putFloat(processed)
            position += bytesPerSample
        }

        inputBuffer.position(position)
        outBuffer.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        limiterGain = 1.0f
    }

    override fun onReset() {
        limiterGain = 1.0f
    }

    companion object {
        // -1.0 dBTP = 10^(-1 / 20)
        private const val TRUE_PEAK_CEILING_LINEAR = 0.8912509f
        private const val LIMITER_RELEASE_COEFF = 0.0005f
    }
}
