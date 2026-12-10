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
import kotlin.math.roundToInt

/**
 * Procesador DSP EBU R128 propio (v7.0 §9.2):
 * - Cero LoudnessEnhancer.
 * - Soporta limpiamente tanto C.ENCODING_PCM_16BIT como C.ENCODING_PCM_FLOAT preservando
 *   exactamente el encoding de entrada sin forzar conversión a float.
 * - Cuando la normalización está apagada, en bypass (radio en vivo / USB Bit-Perfect)
 *   o con ganancia 0.0 dB (gainLinear == 1.0f), devuelve AudioFormat.NOT_SET para
 *   dejar pasar el audio 100% intacto sin tocar un solo byte.
 * - Techo de seguridad True-Peak a -1.0 dBTP (0.8912509 lineal) cuando aplica ganancia.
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

        val linearGain: Float
            get() {
                val db = effectiveGainDb
                return if (abs(db) < 0.001f) 1.0f else 10.0.pow(db.toDouble() / 20.0).toFloat()
            }

        val shouldBypassProcessing: Boolean
            get() = !isNormalizationActive || abs(linearGain - 1.0f) < 0.0001f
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
        if (config.shouldBypassProcessing) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            return
        }

        val config = configRef.get()
        if (config.shouldBypassProcessing) {
            val outBuffer = replaceOutputBuffer(remaining)
            outBuffer.put(inputBuffer)
            outBuffer.flip()
            return
        }

        val bytesPerSample = if (encoding == C.ENCODING_PCM_16BIT) 2 else 4
        val sampleCount = remaining / bytesPerSample
        if (sampleCount <= 0) return

        val linearGain = config.linearGain
        val byteLen = sampleCount * bytesPerSample
        val outBuffer = replaceOutputBuffer(byteLen)
        outBuffer.order(ByteOrder.LITTLE_ENDIAN)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        var position = inputBuffer.position()
        val endPosition = position + byteLen

        if (encoding == C.ENCODING_PCM_16BIT) {
            while (position < endPosition) {
                val rawSample = inputBuffer.getShort(position).toFloat() / 32768f
                val processed = applyGainAndTruePeakLimiter(rawSample, linearGain)
                    .coerceIn(-1.0f, 1.0f)
                val outShort = (processed * 32767f)
                    .roundToInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                outBuffer.putShort(outShort)
                position += 2
            }
        } else {
            while (position < endPosition) {
                val rawSample = inputBuffer.getFloat(position)
                val processed = applyGainAndTruePeakLimiter(rawSample, linearGain)
                    .coerceIn(-1.0f, 1.0f)
                outBuffer.putFloat(processed)
                position += 4
            }
        }

        inputBuffer.position(position)
        outBuffer.flip()
    }

    private fun applyGainAndTruePeakLimiter(rawSample: Float, linearGain: Float): Float {
        val gained = rawSample * linearGain
        val absPeak = abs(gained)
        val targetLimiter = if (absPeak > TRUE_PEAK_CEILING_LINEAR) {
            TRUE_PEAK_CEILING_LINEAR / absPeak
        } else {
            1.0f
        }
        limiterGain = if (targetLimiter <= limiterGain) {
            targetLimiter
        } else {
            min(targetLimiter, min(1.0f, limiterGain + LIMITER_RELEASE_COEFF))
        }
        val limited = gained * limiterGain
        return limited.coerceIn(-TRUE_PEAK_CEILING_LINEAR, TRUE_PEAK_CEILING_LINEAR)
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
