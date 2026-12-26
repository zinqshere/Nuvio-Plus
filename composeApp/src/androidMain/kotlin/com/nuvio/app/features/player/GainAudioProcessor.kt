@file:androidx.annotation.OptIn(UnstableApi::class)

package com.nuvio.app.features.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Returns the effective linear gain from the Audio Modal's dB amplification and the player's
 * 100%..200% gesture boost. Taking the maximum keeps the gesture boost continuous from 1x..2x
 * when amplification is 0 dB without unexpectedly stacking above upstream's +10 dB ceiling.
 */
internal fun combinedLinearGain(gainDb: Int, linearBoost: Float): Float {
    val modalGain = audioAmplificationGain(gainDb).toFloat()
    val safeBoost = if (linearBoost.isFinite()) linearBoost.coerceIn(1f, MAX_VOLUME_BOOST_FRACTION) else 1f
    return maxOf(modalGain, safeBoost)
}

/**
 * Boosts 16-bit and float PCM by the effective gain from [gainDbProvider] and [linearBoostProvider],
 * ramping smoothly across gain changes and catching overs with [PeakLimiter] instead of hard
 * clipping. It stays active for PCM even at unity gain, where it only copies, so a new gain
 * applies to the next buffer without reconfiguring the audio sink. Encoded passthrough audio is
 * left alone.
 */
internal class GainAudioProcessor(
    private val gainDbProvider: () -> Int,
    private val linearBoostProvider: () -> Float = { 1f },
) : BaseAudioProcessor() {

    private var currentScale = 1f
    private var targetScale = 1f
    private var scaleStep = 0f
    private var rampRemainingFrames = 0
    private var rampFrames = DEFAULT_RAMP_FRAMES
    private var configuredSampleRate = 0
    private var needsGainSnap = true
    private val limiter = PeakLimiter()
    private var frameScratch = FloatArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT,
            C.ENCODING_PCM_FLOAT -> {
                AndroidPlayerVolumeBoost.isPassthroughAudioActive = false
                inputAudioFormat
            }
            else -> {
                AndroidPlayerVolumeBoost.isPassthroughAudioActive =
                    inputAudioFormat.encoding != androidx.media3.common.Format.NO_VALUE
                AudioProcessor.AudioFormat.NOT_SET
            }
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        configureFor(inputAudioFormat.sampleRate)
        val nextTarget = combinedLinearGain(gainDbProvider(), linearBoostProvider())
        updateTargetScale(nextTarget)

        val outputBuffer = replaceOutputBuffer(inputBuffer.remaining())
        val channelCount = inputAudioFormat.channelCount
        if (channelCount <= 0) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        if (currentScale == 1f && targetScale == 1f && rampRemainingFrames == 0) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        outputBuffer.order(inputBuffer.order())
        if (frameScratch.size != channelCount) {
            frameScratch = FloatArray(channelCount)
        }
        processFrames(inputBuffer, outputBuffer, channelCount, inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT)
        outputBuffer.flip()
    }

    override fun onFlush() {
        limiter.reset()
        rampRemainingFrames = 0
        scaleStep = 0f
        needsGainSnap = true
    }

    override fun onReset() {
        limiter.reset()
        currentScale = 1f
        targetScale = 1f
        scaleStep = 0f
        rampRemainingFrames = 0
        rampFrames = DEFAULT_RAMP_FRAMES
        configuredSampleRate = 0
        needsGainSnap = true
        frameScratch = FloatArray(0)
    }

    private fun configureFor(sampleRate: Int) {
        if (sampleRate == configuredSampleRate) return
        val rate = if (sampleRate > 0) sampleRate.toFloat() else DEFAULT_SAMPLE_RATE
        rampFrames = (RAMP_MS * rate / 1000f).roundToInt().coerceAtLeast(1)
        limiter.configure(sampleRate)
        configuredSampleRate = sampleRate
    }

    private fun updateTargetScale(nextTarget: Float) {
        if (needsGainSnap) {
            targetScale = nextTarget
            currentScale = nextTarget
            scaleStep = 0f
            rampRemainingFrames = 0
            needsGainSnap = false
            if (nextTarget == 1f) limiter.reset()
            return
        }

        if (abs(nextTarget - targetScale) <= GAIN_EPSILON) return

        targetScale = nextTarget
        val delta = targetScale - currentScale
        if (abs(delta) <= GAIN_EPSILON) {
            currentScale = targetScale
            scaleStep = 0f
            rampRemainingFrames = 0
            if (currentScale == 1f) limiter.reset()
        } else {
            scaleStep = delta / rampFrames
            rampRemainingFrames = rampFrames
        }
    }

    private fun processFrames(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        channelCount: Int,
        isFloat: Boolean,
    ) {
        val frameBytes = channelCount * if (isFloat) 4 else 2
        val frame = frameScratch

        while (inputBuffer.remaining() >= frameBytes) {
            if (rampRemainingFrames > 0) {
                currentScale += scaleStep
                rampRemainingFrames--
                if (rampRemainingFrames == 0) {
                    currentScale = targetScale
                    scaleStep = 0f
                    if (currentScale == 1f) limiter.reset()
                }
            }

            var peak = 0f
            for (channel in 0 until channelCount) {
                var sample = if (isFloat) inputBuffer.float else inputBuffer.short / PCM16_SCALE
                if (!sample.isFinite()) sample = 0f
                frame[channel] = sample
                peak = max(peak, abs(sample))
            }

            val gain = currentScale * limiter.gainFor(peak * currentScale)
            for (channel in 0 until channelCount) {
                val processed = (frame[channel] * gain).coerceIn(-1f, 1f)
                if (isFloat) {
                    outputBuffer.putFloat(processed)
                } else {
                    outputBuffer.putShort(
                        (processed * PCM16_SCALE)
                            .roundToInt()
                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            .toShort(),
                    )
                }
            }
        }

        if (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer)
        }
    }

    private companion object {
        const val PCM16_SCALE = 32768f
        const val DEFAULT_SAMPLE_RATE = 48000f
        const val RAMP_MS = 5f
        const val DEFAULT_RAMP_FRAMES = 240
        const val GAIN_EPSILON = 0.0005f
    }
}
