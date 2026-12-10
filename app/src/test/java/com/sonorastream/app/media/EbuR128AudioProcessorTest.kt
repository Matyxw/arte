package com.sonorastream.app.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

class EbuR128AudioProcessorTest {

    private val pcm16Format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
    private val pcmFloatFormat = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)

    @Test
    fun `returns NOT_SET and inactive when normalization mode is OFF or gain is zero dB`() {
        val processor = EbuR128AudioProcessor()

        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.OFF,
                isLiveStream = false,
                usbDirectActive = false,
                albumGainDb = -6.0f,
                trackGainDb = -6.0f
            )
        )
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(pcm16Format))
        assertFalse(processor.isActive)

        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.ALBUM,
                isLiveStream = false,
                usbDirectActive = false,
                albumGainDb = null,
                trackGainDb = null
            )
        )
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(pcm16Format))
        assertFalse(processor.isActive)
    }

    @Test
    fun `returns NOT_SET and inactive for live radio or USB direct bit-perfect`() {
        val processor = EbuR128AudioProcessor()

        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.CUT,
                isLiveStream = true,
                usbDirectActive = false,
                trackGainDb = -5.0f
            )
        )
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(pcm16Format))
        assertFalse(processor.isActive)

        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.CUT,
                isLiveStream = false,
                usbDirectActive = true,
                trackGainDb = -5.0f
            )
        )
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(pcm16Format))
        assertFalse(processor.isActive)
    }

    @Test
    fun `preserves PCM16 bytes identically when dynamically bypassed during queueInput`() {
        val processor = EbuR128AudioProcessor()
        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.CUT,
                trackGainDb = -6.0f
            )
        )
        val outFormat = processor.configure(pcm16Format)
        assertEquals(C.ENCODING_PCM_16BIT, outFormat.encoding)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertTrue(processor.isActive)

        // Toggle OFF mid-stream without flush
        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.OFF,
                trackGainDb = -6.0f
            )
        )

        val rawSamples = shortArrayOf(12000, -12000, 4500, -4500)
        val input = ByteBuffer.allocateDirect(rawSamples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        rawSamples.forEach { input.putShort(it) }
        input.flip()

        processor.queueInput(input)
        val output = processor.output
        assertEquals(rawSamples.size * 2, output.remaining())

        val outSamples = ShortArray(rawSamples.size) { output.short }
        assertArrayEquals(rawSamples, outSamples)
    }

    @Test
    fun `scales PCM16 audio cleanly without silencing when negative ReplayGain applied`() {
        val processor = EbuR128AudioProcessor()
        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.CUT,
                trackGainDb = -6.0206f // ~0.5 linear gain
            )
        )
        val outFormat = processor.configure(pcm16Format)
        assertEquals(C.ENCODING_PCM_16BIT, outFormat.encoding)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertTrue(processor.isActive)

        val rawSamples = shortArrayOf(20000, -20000, 10000, -10000)
        val input = ByteBuffer.allocateDirect(rawSamples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        rawSamples.forEach { input.putShort(it) }
        input.flip()

        processor.queueInput(input)
        val output = processor.output
        assertEquals(rawSamples.size * 2, output.remaining())

        val outSamples = ShortArray(rawSamples.size) { output.short }
        assertTrue("Scaled sample should be non-zero ~10000", outSamples[0] in 9950..10050)
        assertTrue("Scaled negative sample should be non-zero ~-10000", outSamples[1] in -10050..-9950)
        assertTrue("Scaled sample should be non-zero ~5000", outSamples[2] in 4950..5050)
    }

    @Test
    fun `scales PCM Float audio and applies -1 dBTP soft ceiling limiter`() {
        val processor = EbuR128AudioProcessor()
        processor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = EbuR128Mode.CUT,
                trackGainDb = 6.0f // ~2.0 linear gain
            )
        )
        val outFormat = processor.configure(pcmFloatFormat)
        assertEquals(C.ENCODING_PCM_FLOAT, outFormat.encoding)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertTrue(processor.isActive)

        val input = ByteBuffer.allocateDirect(4 * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putFloat(0.25f)
            putFloat(-0.25f)
            putFloat(0.8f)
            putFloat(-0.8f)
            flip()
        }

        processor.queueInput(input)
        val output = processor.output
        assertEquals(16, output.remaining())

        val s0 = output.float
        val s1 = output.float
        val s2 = output.float
        val s3 = output.float

        assertTrue("0.25 * ~2.0 should amplify near 0.5", abs(s0 - 0.5f) < 0.02f)
        assertTrue("-0.25 * ~2.0 should amplify near -0.5", abs(s1 + 0.5f) < 0.02f)
        assertTrue("True peak ceiling must keep sample <= 0.90", s2 <= 0.90f && s2 > 0.85f)
        assertTrue("True peak ceiling must keep negative sample >= -0.90", s3 >= -0.90f && s3 < -0.85f)
    }
}
