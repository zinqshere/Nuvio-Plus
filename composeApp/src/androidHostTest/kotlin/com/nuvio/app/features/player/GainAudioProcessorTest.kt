package com.nuvio.app.features.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GainAudioProcessorTest {

    @Test
    fun combinedLinearGainUsesMaxOfModalDbAndGestureBoost() {
        assertEquals(1f, combinedLinearGain(0, 1f), 0.0001f)
        assertEquals(1f, combinedLinearGain(0, 0.4f), 0.0001f)
        assertEquals(1.5f, combinedLinearGain(0, 1.5f), 0.0001f)
        assertEquals(2f, combinedLinearGain(0, 2f), 0.0001f)
        assertEquals(2f, combinedLinearGain(0, 5f), 0.0001f)
        assertEquals(1f, combinedLinearGain(0, Float.NaN), 0.0001f)

        // Modal +8 dB (~2.512x) is not overwritten or exceeded by a 1.5x gesture boost.
        val eightDb = audioAmplificationGain(8).toFloat()
        assertEquals(eightDb, combinedLinearGain(8, 1.5f), 0.0001f)

        // Modal +3 dB (~1.413x) yields to a stronger 2.0x gesture boost.
        assertEquals(2f, combinedLinearGain(3, 2f), 0.0001f)
    }

    @Test
    fun linearGainToMpvVolumeInvertsMpvCubicCurve() {
        assertEquals(100.0, linearGainToMpvVolume(1.0), 0.001)
        assertEquals(125.992, linearGainToMpvVolume(2.0), 0.01)
        assertEquals(146.780, linearGainToMpvVolume(audioAmplificationGain(10)), 0.01)
        assertEquals(100.0, linearGainToMpvVolume(Double.NaN), 0.001)
        assertEquals(100.0, linearGainToMpvVolume(-1.0), 0.001)
    }

    @Test
    fun unityGainCopiesFloatPcmUnchanged() {
        val processor = activeProcessor(FLOAT_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { 1f })
        assertTrue(processor.isActive)
        val input = sine(amplitude = 0.2f, seconds = 0.1f)
        assertContentEquals(input, processFloat(processor, input))
    }

    @Test
    fun continuousBoostScalesQuietFloatPcmAccurately() {
        listOf(1.25f, 1.5f, 2f).forEach { boost ->
            val processor = activeProcessor(FLOAT_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { boost })
            val input = sine(amplitude = 0.1f, seconds = 0.1f)
            val output = processFloat(processor, input)
            assertEquals(input.size, output.size)
            for (i in input.indices) {
                assertEquals(input[i] * boost, output[i], 0.0005f, "boost=$boost index=$i")
            }
        }
    }

    @Test
    fun continuousBoostScalesQuietPcm16Accurately() {
        val processor = activeProcessor(PCM16_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { 1.5f })
        val input = ShortArray(480 * CHANNELS) { index ->
            val frame = index / CHANNELS
            (3000.0 * sin(2.0 * PI * 440.0 * frame / SAMPLE_RATE)).toInt().toShort()
        }
        val output = processPcm16(processor, input)
        assertEquals(input.size, output.size)
        for (i in input.indices) {
            assertEquals(input[i] * 1.5f, output[i].toFloat(), 2f, "index=$i")
        }
    }

    @Test
    fun fullScaleToneAt200PercentIsLimitedInsteadOfHardClipped() {
        val processor = activeProcessor(FLOAT_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { 2f })
        val input = sine(amplitude = 1f, seconds = 0.2f)
        val output = processFloat(processor, input)
        val peak = output.maxOf { abs(it) }
        assertTrue(peak <= 0.891f + 0.002f, "expected peak under limiter ceiling, got $peak")
    }

    @Test
    fun encodedAudioIsLeftToPassthrough() {
        val processor = GainAudioProcessor(gainDbProvider = { 0 }, linearBoostProvider = { 2f })
        processor.configure(AudioProcessor.AudioFormat(SAMPLE_RATE, CHANNELS, C.ENCODING_AC3))
        processor.flush()
        assertFalse(processor.isActive)
    }

    @Test
    fun gainChangesRampSmoothlyWithoutStepping() {
        var boost = 1f
        val processor = activeProcessor(FLOAT_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { boost })
        val constant = FloatArray(512 * CHANNELS) { 0.1f }
        val first = processFloat(processor, constant)
        assertEquals(0.1f, first.last(), 0.0001f)

        boost = 2f
        val ramped = processFloat(processor, constant)
        // First sample should barely move from 0.1f (5 ms ramp at 48 kHz = 240 frames).
        assertTrue(ramped.first() < 0.11f, "expected gradual ramp start, got ${ramped.first()}")
        // After 512 frames (> 240 ramp frames), gain should have settled at 0.2f.
        assertEquals(0.2f, ramped.last(), 0.001f)
    }

    @Test
    fun flushSnapsToCurrentTargetGain() {
        var boost = 1f
        val processor = activeProcessor(FLOAT_STEREO, gainDbProvider = { 0 }, linearBoostProvider = { boost })
        val constant = FloatArray(128 * CHANNELS) { 0.1f }
        processFloat(processor, constant)

        boost = 2f
        processor.flush()
        val afterFlush = processFloat(processor, constant)
        assertEquals(0.2f, afterFlush.first(), 0.001f)
    }

    private fun activeProcessor(
        format: AudioProcessor.AudioFormat,
        gainDbProvider: () -> Int,
        linearBoostProvider: () -> Float,
    ): GainAudioProcessor = GainAudioProcessor(gainDbProvider, linearBoostProvider).apply {
        configure(format)
        flush()
    }

    private fun processFloat(processor: GainAudioProcessor, samples: FloatArray): FloatArray {
        val input = ByteBuffer.allocateDirect(samples.size * 4).order(ByteOrder.nativeOrder())
        samples.forEach(input::putFloat)
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        val out = FloatArray(output.remaining() / 4)
        for (i in out.indices) out[i] = output.float
        return out
    }

    private fun processPcm16(processor: GainAudioProcessor, samples: ShortArray): ShortArray {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach(input::putShort)
        input.flip()
        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        val out = ShortArray(output.remaining() / 2)
        for (i in out.indices) out[i] = output.short
        return out
    }

    private fun sine(amplitude: Float, seconds: Float): FloatArray {
        val frames = (SAMPLE_RATE * seconds).toInt()
        return FloatArray(frames * CHANNELS) { index ->
            val frame = index / CHANNELS
            amplitude * sin(2.0 * PI * 440.0 * frame / SAMPLE_RATE).toFloat()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 48000
        const val CHANNELS = 2
        val FLOAT_STEREO = AudioProcessor.AudioFormat(SAMPLE_RATE, CHANNELS, C.ENCODING_PCM_FLOAT)
        val PCM16_STEREO = AudioProcessor.AudioFormat(SAMPLE_RATE, CHANNELS, C.ENCODING_PCM_16BIT)
    }
}
