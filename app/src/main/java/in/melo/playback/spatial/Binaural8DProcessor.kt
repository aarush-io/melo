package `in`.melo.playback.spatial

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time binaural renderer for a slowly orbiting sound stage.
 *
 * The effect is not a plain auto-pan. It keeps the low end centred, folds the song into one source
 * and places that source on an orbit around a spherical head:
 *
 *  - a Woodworth interaural time difference, read with a four-point Lagrange interpolator;
 *  - a Brown-Duda one-pole/one-zero head-shadow filter for the near and far ears;
 *  - two short pinna reflections, which give the ear its direction-dependent colour;
 *  - a darkening of the rear half of the orbit, to reduce front/back confusion;
 *  - fixed early reflections and a feedback delay network for room externalisation, with an
 *    adjustable amount of tail;
 *  - a linked peak limiter, a soft safety clip and a DC blocker on the output.
 *
 * Folding the channels into one source is what makes the whole mix orbit as one image, the way a
 * classic 8D mix does. The stage is loudness-neutral on purpose: the source is normalised to the
 * same power in both ears at every angle, and the rear darkening is compensated, so a turn is
 * heard as movement and not as a swell and dip.
 *
 * Everything is plain Kotlin and allocation-free in [process], so the whole renderer can be
 * exercised by JVM tests without Android or Media3.
 *
 * Coordinates: 0 rad is in front, +pi/2 is to the right, +/-pi is behind.
 */
internal class Binaural8DProcessor {

    data class Settings(
        val enabled: Boolean = false,
        val intensity: Float = DEFAULT_INTENSITY,
        val rotationSeconds: Float = DEFAULT_ROTATION_SECONDS,
        /** How much of the room tail is mixed in: 0 leaves only the early reflections, 1 is lush. */
        val reverb: Float = DEFAULT_REVERB,
    ) {
        companion object {
            const val DEFAULT_INTENSITY = 0.75f
            const val DEFAULT_ROTATION_SECONDS = 8f
            const val DEFAULT_REVERB = 0.65f
        }
    }

    private companion object {
        const val HEAD_RADIUS_M = 0.0875
        const val SPEED_OF_SOUND_MPS = 343.0
        const val HEAD_SHADOW_BETA = (2.0 * SPEED_OF_SOUND_MPS / HEAD_RADIUS_M).toFloat()

        /** Control-rate parameters move every 32 frames (0.67 ms at 48 kHz), independent of buffers. */
        const val CONTROL_FRAMES = 32

        /** Both ears are delayed by this much before the ITD is split around it, keeping delays positive. */
        const val BASE_DELAY_SECONDS = 0.00055f
        const val MAX_DELAY_SECONDS = 0.00090f

        const val PINNA_FIRST_SECONDS = 0.000075f
        const val PINNA_SECOND_SECONDS = 0.000190f
        const val PINNA_FIRST_GAIN = 0.20f
        const val PINNA_SECOND_GAIN = -0.11f
        const val PINNA_NORMALISATION = 1f / (1f + PINNA_FIRST_GAIN + PINNA_SECOND_GAIN)

        /**
         * The whole song is folded into this one source and then placed on the orbit, the way a
         * classic 8D mix is made. The equal-power fold keeps uncorrelated content at the level of
         * one channel (a plain average would lose 3 dB there); centred content sits 3 dB up, which
         * the output headroom absorbs.
         */
        const val FOLD_GAIN = 0.70710677f

        const val BASS_CROSSOVER_HZ = 150f
        const val REAR_LOWPASS_HZ = 4500f
        const val EARLY_LOWPASS_HZ = 5200f
        const val REVERB_PRE_DELAY_SECONDS = 0.020f
        const val REVERB_RT60_SECONDS = 0.95f
        const val REVERB_DAMPING = 0.35f

        /** The reverb amount slider maps to this return gain, from no tail to a lush one. */
        const val REVERB_RETURN_GAIN = 0.30f
        const val REVERB_GAIN_MAX = 3f

        const val LIMIT_THRESHOLD = 0.94f
        const val OUTPUT_HEADROOM = 0.85f

        /** The source already carries constant power; this only leaves room for the room. */
        const val MONO_SOURCE_GAIN = 0.86f

        const val SMOOTHING_SECONDS = 0.25f
        const val PARAMETER_SMOOTHING_SECONDS = 0.20f
        const val LIMITER_ATTACK_SECONDS = 0.0015f
        const val LIMITER_RELEASE_SECONDS = 0.180f
    }

    private var sampleRate = 48_000
    private var inputChannels = 2
    private var configured = false

    private var target = Settings()
    private var manualAzimuthRadians: Float? = null

    private var currentIntensity = Settings.DEFAULT_INTENSITY
    private var currentRotationSeconds = Settings.DEFAULT_ROTATION_SECONDS
    private var currentReverb = Settings.DEFAULT_REVERB
    private var wet = 0f
    private var bypass = true
    private var phase = 0.0
    private var controlCountdown = 0

    /** Whether the stage is enabled or still fading back to dry, and so still needs buffers. */
    internal val isEngaged: Boolean get() = !bypass || wet > 0.0005f

    private var stageAngle = 0f
    private var depth = 0f
    private var rearMix = 0f
    private var reverbWet = 0f
    private var sourceGain = 0.8f

    private val source = SourceState()
    private val bassChannels = arrayOf(BassChannel(), BassChannel())

    private var rearLpL = OnePoleLowPass(0f)
    private var rearLpR = OnePoleLowPass(0f)
    /** How much of a one-pole low-passed copy correlates with the copy itself, for white noise. */
    private var rearCoherence = 0f
    private var rearEnergy = 1f
    private var rearGain = 1f
    private var earlyLp = OnePoleLowPass(0f)
    private var pinnaFirstSamples = 0f
    private var pinnaSecondSamples = 0f

    private var earlyBuffer = FloatArray(0)
    private var earlyMask = 0
    private var earlyWrite = 0
    private val earlyDelays = IntArray(4)
    private val earlyGains = FloatArray(4)
    private val earlyPanL = FloatArray(4)
    private val earlyPanR = FloatArray(4)

    private var preDelayBuffer = FloatArray(0)
    private var preDelayMask = 0
    private var preDelayWrite = 0
    private var preDelaySamples = 1

    private val fdnLengths = IntArray(8)
    private val fdnIndices = IntArray(8)
    private val fdnGains = FloatArray(8)
    private val fdnLowpass = FloatArray(8)
    private val fdnBuffers = Array(8) { FloatArray(0) }
    private val fdnMix = FloatArray(8)
    private val fdnRaw = FloatArray(8)

    private var wetSmoothing = 0f
    private var parameterSmoothing = 0f
    private var limiterAttack = 0f
    private var limiterRelease = 0f
    private var limiterEnvelope = 0f

    private val dcL = DcBlocker()
    private val dcR = DcBlocker()

    fun configure(sampleRate: Int, inputChannels: Int) {
        require(sampleRate > 0) { "sampleRate must be positive" }
        require(inputChannels in 1..2) { "only mono and stereo are supported" }
        this.sampleRate = sampleRate
        this.inputChannels = inputChannels
        this.pinnaFirstSamples = PINNA_FIRST_SECONDS * sampleRate
        this.pinnaSecondSamples = PINNA_SECOND_SECONDS * sampleRate

        var required = ((BASE_DELAY_SECONDS + MAX_DELAY_SECONDS + PINNA_SECOND_SECONDS) * sampleRate).roundToInt() + 8
        required = required.coerceAtLeast(16)
        var size = 1
        while (size < required) size = size shl 1
        source.configure(size)

        configureBass()
        configureEarly()
        configureReverb()
        val rearCoefficient = onePoleCoefficient(REAR_LOWPASS_HZ)
        rearLpL = OnePoleLowPass(rearCoefficient)
        rearLpR = OnePoleLowPass(rearCoefficient)
        // A one-pole low-pass keeps the correlation coefficient equal to its own first sample and
        // (1 - a) / (1 + a) of the power of white noise; both are used to keep the rear blend from
        // changing the loudness of the stage as it turns.
        rearCoherence = rearCoefficient
        rearEnergy = (1f - rearCoefficient) / (1f + rearCoefficient)

        wetSmoothing = controlSmoothingCoefficient(SMOOTHING_SECONDS)
        parameterSmoothing = controlSmoothingCoefficient(PARAMETER_SMOOTHING_SECONDS)
        limiterAttack = smoothingCoefficient(LIMITER_ATTACK_SECONDS)
        limiterRelease = smoothingCoefficient(LIMITER_RELEASE_SECONDS)

        currentIntensity = target.intensity.coerceIn(0f, 1f)
        currentRotationSeconds = target.rotationSeconds.coerceIn(3f, 30f)
        currentReverb = target.reverb.coerceIn(0f, 1f)
        configured = true
        reset()
        wet = if (target.enabled) 1f else 0f
        bypass = !target.enabled
        phase = 0.0
        stageAngle = 0f
        controlCountdown = 0
    }

    /** Clears the audio state after a seek or a format change. It keeps the on/off ramp where it is. */
    fun reset() {
        source.reset()
        bassChannels[0].reset()
        bassChannels[1].reset()
        rearLpL.reset()
        rearLpR.reset()
        earlyLp.reset()
        earlyBuffer.fill(0f)
        earlyWrite = 0
        preDelayBuffer.fill(0f)
        preDelayWrite = 0
        for (i in 0 until 8) {
            fdnBuffers[i].fill(0f)
            fdnIndices[i] = 0
            fdnLowpass[i] = 0f
            fdnMix[i] = 0f
            fdnRaw[i] = 0f
        }
        limiterEnvelope = 0f
        dcL.reset()
        dcR.reset()
        phase = 0.0
        stageAngle = 0f
        controlCountdown = 0
    }

    fun setSettings(settings: Settings) {
        val sane = settings.copy(
            intensity = settings.intensity.coerceIn(0f, 1f),
            rotationSeconds = settings.rotationSeconds.coerceIn(3f, 30f),
            reverb = settings.reverb.coerceIn(0f, 1f),
        )
        target = sane
    }

    /** Freezes the orbit at one angle. Used by tests to measure one direction at a time. */
    internal fun setManualAzimuthDegrees(degrees: Float?) {
        manualAzimuthRadians = degrees?.let { (it * PI / 180.0).toFloat() }
    }

    /** Skips the fade-in so a test can measure the steady-state renderer immediately. */
    internal fun primeForTest() {
        currentIntensity = target.intensity.coerceIn(0f, 1f)
        currentRotationSeconds = target.rotationSeconds.coerceIn(3f, 30f)
        currentReverb = target.reverb.coerceIn(0f, 1f)
        bypass = !target.enabled
        wet = if (target.enabled) 1f else 0f
        controlCountdown = 0
        updateControl()
    }

    /**
     * Renders [frames] interleaved-free stereo samples. When the input is mono, pass the same
     * array as [inputR] (or null) and the output is duplicated to both ears.
     */
    fun process(
        inputL: FloatArray,
        inputR: FloatArray?,
        outputL: FloatArray,
        outputR: FloatArray,
        frames: Int,
    ) {
        require(frames >= 0)
        if (!configured) {
            for (n in 0 until frames) {
                val l = inputL[n]
                val r = inputR?.get(n) ?: l
                outputL[n] = l
                outputR[n] = r
            }
            return
        }
        for (n in 0 until frames) {
            if (controlCountdown == 0) updateControl()
            controlCountdown++
            if (controlCountdown >= CONTROL_FRAMES) controlCountdown = 0

            val inL = inputL[n]
            val inR = inputR?.get(n) ?: inL
            if (bypass) {
                outputL[n] = inL
                outputR[n] = inR
                continue
            }

            val lowL = bassChannels[0].process(inL)
            val lowR = if (inputChannels == 1) lowL else bassChannels[1].process(inR)
            val highL = inL - lowL
            val highR = inR - lowR
            val bassMono = if (inputChannels == 1) lowL else (lowL + lowR) * 0.5f

            // One source for the whole song: the two channels are folded together, so the image
            // turns as one instead of the left and right halves pulling against each other.
            val highMono = if (inputChannels == 1) highL else (highL + highR) * FOLD_GAIN
            source.write(highMono)
            var directL = renderEar(source, 0)
            var directR = renderEar(source, 1)
            directL *= sourceGain
            directR *= sourceGain

            if (rearMix > 0.0001f) {
                val rearL = rearLpL.process(directL)
                val rearR = rearLpR.process(directR)
                directL = (directL + (rearL - directL) * rearMix) * rearGain
                directR = (directR + (rearR - directR) * rearMix) * rearGain
            }

            val roomSend = (directL + directR) * 0.5f
            earlyBuffer[earlyWrite] = earlyLp.process(roomSend)
            var earlyL = 0f
            var earlyR = 0f
            for (i in earlyDelays.indices) {
                val tap = earlyBuffer[(earlyWrite - earlyDelays[i]) and earlyMask]
                earlyL += tap * earlyGains[i] * earlyPanL[i]
                earlyR += tap * earlyGains[i] * earlyPanR[i]
            }
            earlyWrite = (earlyWrite + 1) and earlyMask

            preDelayBuffer[preDelayWrite] = roomSend
            val preDelayed = preDelayBuffer[(preDelayWrite - preDelaySamples) and preDelayMask]
            preDelayWrite = (preDelayWrite + 1) and preDelayMask
            val reverbIn = preDelayed * 0.65f

            for (i in 0 until 8) {
                val read = fdnBuffers[i][fdnIndices[i]]
                fdnRaw[i] = read
                val damped = fdnLowpass[i] + (read - fdnLowpass[i]) * REVERB_DAMPING
                fdnLowpass[i] = flushDenormal(damped)
                fdnMix[i] = damped * fdnGains[i]
            }
            hadamard8(fdnMix)
            var reverbL = 0f
            var reverbR = 0f
            for (i in 0 until 8) {
                val buffer = fdnBuffers[i]
                buffer[fdnIndices[i]] = fdnMix[i] + reverbIn
                fdnIndices[i]++
                if (fdnIndices[i] >= fdnLengths[i]) fdnIndices[i] = 0
                val value = fdnRaw[i]
                val signL = if (i and 1 == 0) 1f else -1f
                val signR = if ((i and 2) == 0) 1f else -1f
                reverbL += value * signL
                reverbR += value * signR
            }
            reverbL *= REVERB_RETURN_GAIN * reverbWet
            reverbR *= REVERB_RETURN_GAIN * reverbWet

            val spatialL = directL + earlyL + reverbL + bassMono
            val spatialR = directR + earlyR + reverbR + bassMono

            var outL = inL + (spatialL - inL) * wet
            var outR = inR + (spatialR - inR) * wet

            outL = dcL.process(outL) * OUTPUT_HEADROOM
            outR = dcR.process(outR) * OUTPUT_HEADROOM

            val peak = max(abs(outL), abs(outR))
            if (peak > limiterEnvelope) {
                limiterEnvelope += (peak - limiterEnvelope) * limiterAttack
            } else {
                limiterEnvelope += (peak - limiterEnvelope) * limiterRelease
            }
            limiterEnvelope = flushDenormal(limiterEnvelope)
            val limiterGain = if (limiterEnvelope > LIMIT_THRESHOLD) LIMIT_THRESHOLD / limiterEnvelope else 1f
            outputL[n] = softClip(outL * limiterGain)
            outputR[n] = softClip(outR * limiterGain)
        }
    }

    private fun updateControl() {
        val targetIntensity = target.intensity.coerceIn(0f, 1f)
        currentIntensity += (targetIntensity - currentIntensity) * parameterSmoothing
        currentIntensity = currentIntensity.coerceIn(0f, 1f)

        val targetRotation = target.rotationSeconds.coerceIn(3f, 30f)
        currentRotationSeconds += (targetRotation - currentRotationSeconds) * parameterSmoothing
        currentRotationSeconds = currentRotationSeconds.coerceIn(3f, 30f)

        val targetReverb = target.reverb.coerceIn(0f, 1f)
        currentReverb += (targetReverb - currentReverb) * parameterSmoothing
        currentReverb = currentReverb.coerceIn(0f, 1f)

        val wetTarget = if (target.enabled) 1f else 0f
        wet += (wetTarget - wet) * wetSmoothing
        if (!target.enabled && wet < 0.0005f) {
            wet = 0f
            bypass = true
        } else {
            bypass = false
        }

        val manual = manualAzimuthRadians
        if (manual != null) {
            phase = manual.toDouble()
        } else {
            val controlSeconds = CONTROL_FRAMES.toDouble() / sampleRate
            phase += 2.0 * PI * controlSeconds / currentRotationSeconds
            phase = wrapAngle(phase)
        }
        stageAngle = phase.toFloat()

        depth = 0.35f + 0.65f * currentIntensity
        sourceGain = MONO_SOURCE_GAIN

        val rear = max(0f, -cos(stageAngle)).let { it * it }
        rearMix = 0.52f * rear * depth
        val rearBlendEnergy = (1f - rearMix) * (1f - rearMix) +
            2f * rearMix * (1f - rearMix) * rearCoherence +
            rearMix * rearMix * rearEnergy
        rearGain = 1f / sqrt(rearBlendEnergy.coerceAtLeast(0.01f))
        reverbWet = (0.075f + 0.17f * currentIntensity) * (1f + 0.35f * rear) *
            (REVERB_GAIN_MAX * currentReverb)

        updateSource(source, stageAngle)
    }

    private fun updateSource(source: SourceState, angle: Float) {
        val sinAngle = sin(angle.toDouble()).toFloat()
        val leftAlpha = (1f - sinAngle * depth).coerceIn(0.05f, 1.95f)
        val rightAlpha = (1f + sinAngle * depth).coerceIn(0.05f, 1.95f)
        val itdSeconds = (itdSeconds(angle.toDouble()) * depth).toFloat()
        source.delayL = (BASE_DELAY_SECONDS + itdSeconds * 0.5f) * sampleRate
        source.delayR = (BASE_DELAY_SECONDS - itdSeconds * 0.5f) * sampleRate
        setHeadShadow(source, 0, leftAlpha)
        setHeadShadow(source, 1, rightAlpha)
        // The shadow filter passes the low end at unity and the top at about alpha, so a source
        // keeps the same power in both ears however far it turns; what changes is only the balance
        // between them. Without this the stage would swell on the sides and dip behind the head.
        val leftPower = 0.5f * (1f + leftAlpha * leftAlpha)
        val rightPower = 0.5f * (1f + rightAlpha * rightAlpha)
        source.outputGain = 1f / sqrt(0.5f * (leftPower + rightPower))
    }

    private fun setHeadShadow(source: SourceState, ear: Int, alpha: Float) {
        val k = 2f * sampleRate
        val beta = HEAD_SHADOW_BETA
        val denominator = k + beta
        source.b0[ear] = (alpha * k + beta) / denominator
        source.b1[ear] = (beta - alpha * k) / denominator
        source.a1[ear] = (beta - k) / denominator
    }

    private fun renderEar(source: SourceState, ear: Int): Float {
        val delay = if (ear == 0) source.delayL else source.delayR
        val direct = readFractional(source, delay)
        val pinnaFirst = readFractional(source, delay + pinnaFirstSamples)
        val pinnaSecond = readFractional(source, delay + pinnaSecondSamples)
        val pinna = (direct + PINNA_FIRST_GAIN * pinnaFirst + PINNA_SECOND_GAIN * pinnaSecond) * PINNA_NORMALISATION
        val filtered = source.b0[ear] * pinna + source.b1[ear] * source.x1[ear] - source.a1[ear] * source.y1[ear]
        source.x1[ear] = pinna
        source.y1[ear] = flushDenormal(filtered)
        return source.y1[ear] * source.outputGain
    }

    /**
     * Four-point Lagrange interpolation. [delaySamples] is in samples from the most recent sample;
     * it is clamped so the four-point stencil never reaches past the delay line.
     */
    private fun readFractional(source: SourceState, delaySamples: Float): Float {
        val delay = delaySamples.coerceAtLeast(1.5f)
        val integer = floor(delay).toInt()
        val fraction = delay - integer
        val u = -fraction
        val lm1 = -u * (u - 1f) * (u - 2f) / 6f
        val l0 = (u + 1f) * (u - 1f) * (u - 2f) * 0.5f
        val l1 = -(u + 1f) * u * (u - 2f) * 0.5f
        val l2 = (u + 1f) * u * (u - 1f) / 6f
        val index = source.writeIndex
        val buffer = source.buffer
        val mask = source.mask
        return lm1 * buffer[(index - integer - 1) and mask] +
            l0 * buffer[(index - integer) and mask] +
            l1 * buffer[(index - integer + 1) and mask] +
            l2 * buffer[(index - integer + 2) and mask]
    }

    private fun configureBass() {
        val coefficient = biquadLowPass(BASS_CROSSOVER_HZ, 0.70710677f)
        for (channel in bassChannels) channel.set(coefficient)
    }

    private fun configureEarly() {
        var required = (0.032f * sampleRate).roundToInt() + 8
        required = required.coerceAtLeast(16)
        var size = 1
        while (size < required) size = size shl 1
        earlyBuffer = FloatArray(size)
        earlyMask = size - 1
        earlyWrite = 0
        earlyLp = OnePoleLowPass(onePoleCoefficient(EARLY_LOWPASS_HZ))

        // Four taps in mirrored pairs, so a centred source stays centred; the two sides use
        // different delays so the pair does not collapse into one reflection.
        val delaysMs = floatArrayOf(7.3f, 8.9f, 16.3f, 19.1f)
        val gains = floatArrayOf(0.12f, -0.12f, 0.08f, -0.08f)
        val panDegrees = floatArrayOf(-50f, 50f, -130f, 130f)
        for (i in 0 until 4) {
            earlyDelays[i] = (delaysMs[i] / 1000f * sampleRate).roundToInt().coerceAtLeast(1)
            earlyGains[i] = gains[i]
            val pan = (panDegrees[i] * PI / 180.0).toFloat()
            val equalPower = (pan + PI.toFloat()) * 0.25f
            earlyPanL[i] = cos(equalPower)
            earlyPanR[i] = sin(equalPower)
        }
    }

    private fun configureReverb() {
        var preDelayRequired = (0.030f * sampleRate).roundToInt() + 8
        preDelayRequired = preDelayRequired.coerceAtLeast(16)
        var preDelaySize = 1
        while (preDelaySize < preDelayRequired) preDelaySize = preDelaySize shl 1
        preDelayBuffer = FloatArray(preDelaySize)
        preDelayMask = preDelaySize - 1
        preDelayWrite = 0
        preDelaySamples = (REVERB_PRE_DELAY_SECONDS * sampleRate).roundToInt().coerceAtLeast(1)

        val lengthsMs = floatArrayOf(22.3f, 26.9f, 31.1f, 35.9f, 40.1f, 44.9f, 49.9f, 54.7f)
        for (i in 0 until 8) {
            val length = (lengthsMs[i] / 1000f * sampleRate).roundToInt().coerceAtLeast(1)
            fdnLengths[i] = length
            fdnIndices[i] = 0
            fdnBuffers[i] = FloatArray(length)
            fdnLowpass[i] = 0f
            // -60 dB after REVERB_RT60_SECONDS, per line.
            fdnGains[i] = 10.0.pow(-3.0 * length / (sampleRate * REVERB_RT60_SECONDS)).toFloat()
        }
    }

    private fun biquadLowPass(frequency: Float, q: Float): Biquad.Coefficients {
        val w0 = 2.0 * PI * frequency / sampleRate
        val alpha = sin(w0) / (2.0 * q)
        val cosW0 = cos(w0)
        val a0 = 1.0 + alpha
        return Biquad.Coefficients(
            b0 = ((1.0 - cosW0) * 0.5 / a0).toFloat(),
            b1 = ((1.0 - cosW0) / a0).toFloat(),
            b2 = ((1.0 - cosW0) * 0.5 / a0).toFloat(),
            a1 = (-2.0 * cosW0 / a0).toFloat(),
            a2 = ((1.0 - alpha) / a0).toFloat(),
        )
    }

    private fun onePoleCoefficient(frequency: Float): Float =
        (1.0 - exp(-2.0 * PI * frequency / sampleRate)).toFloat()

    private fun smoothingCoefficient(seconds: Float): Float =
        (1.0 - exp(-1.0 / (seconds * sampleRate))).toFloat()

    /** The control parameters are updated once every [CONTROL_FRAMES] samples, not every sample. */
    private fun controlSmoothingCoefficient(seconds: Float): Float =
        (1.0 - exp(-CONTROL_FRAMES.toDouble() / (seconds * sampleRate))).toFloat()

    private fun itdSeconds(angle: Double): Double {
        val absolute = abs(angle)
        val tau = if (absolute <= PI / 2.0) {
            HEAD_RADIUS_M / SPEED_OF_SOUND_MPS * (absolute + sin(absolute))
        } else {
            HEAD_RADIUS_M / SPEED_OF_SOUND_MPS * (PI - absolute + sin(absolute))
        }
        return tau * sign(angle)
    }

    private fun hadamard8(values: FloatArray) {
        var step = 1
        while (step < 8) {
            var start = 0
            while (start < 8) {
                for (i in start until start + step) {
                    val a = values[i]
                    val b = values[i + step]
                    values[i] = a + b
                    values[i + step] = a - b
                }
                start += step * 2
            }
            step = step shl 1
        }
        for (i in 0 until 8) values[i] *= 0.35355338f
    }

    private fun wrapAngle(angle: Double): Double {
        var wrapped = angle
        while (wrapped > PI) wrapped -= 2.0 * PI
        while (wrapped < -PI) wrapped += 2.0 * PI
        return wrapped
    }

    private fun flushDenormal(value: Float): Float = if (abs(value) < 1e-12f) 0f else value

    /**
     * Last line of defence for the rare transient the limiter is too slow to catch. Below the
     * threshold it is transparent; above it the peak rounds off instead of squaring off at full
     * scale. Values stay under 0.999, so the 16-bit output never clips.
     */
    private fun softClip(value: Float): Float {
        val threshold = 0.92f
        val magnitude = abs(value)
        if (magnitude <= threshold) return value
        val excess = (magnitude - threshold) / (1f - threshold)
        val compressed = threshold + (0.999f - threshold) * tanh(excess)
        return if (value < 0f) -compressed else compressed
    }

    private class SourceState {
        var buffer = FloatArray(0)
        var mask = 0
        var writeIndex = 0
        var delayL = 0f
        var delayR = 0f
        var outputGain = 1f
        val b0 = FloatArray(2)
        val b1 = FloatArray(2)
        val a1 = FloatArray(2)
        val x1 = FloatArray(2)
        val y1 = FloatArray(2)

        fun configure(size: Int) {
            buffer = FloatArray(size)
            mask = size - 1
            reset()
        }

        fun write(sample: Float) {
            writeIndex = (writeIndex + 1) and mask
            buffer[writeIndex] = sample
        }

        fun reset() {
            buffer.fill(0f)
            writeIndex = 0
            delayL = 0f
            delayR = 0f
            outputGain = 1f
            b0.fill(0f)
            b1.fill(0f)
            a1.fill(0f)
            x1.fill(0f)
            y1.fill(0f)
        }
    }

    private class BassChannel {
        private val first = Biquad()
        private val second = Biquad()

        fun set(coefficients: Biquad.Coefficients) {
            first.set(coefficients)
            second.set(coefficients)
        }

        fun process(sample: Float): Float = second.process(first.process(sample))

        fun reset() {
            first.reset()
            second.reset()
        }
    }

    private class Biquad {
        data class Coefficients(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float)

        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private var z1 = 0f
        private var z2 = 0f

        fun set(coefficients: Coefficients) {
            b0 = coefficients.b0
            b1 = coefficients.b1
            b2 = coefficients.b2
            a1 = coefficients.a1
            a2 = coefficients.a2
        }

        fun process(sample: Float): Float {
            // Transposed direct form II: stable with continuous coefficient changes.
            val output = b0 * sample + z1
            z1 = b1 * sample - a1 * output + z2
            z2 = b2 * sample - a2 * output
            if (abs(z1) < 1e-12f) z1 = 0f
            if (abs(z2) < 1e-12f) z2 = 0f
            return output
        }

        fun reset() {
            z1 = 0f
            z2 = 0f
        }
    }

    private class OnePoleLowPass(private val coefficient: Float) {
        private var state = 0f

        fun process(sample: Float): Float {
            state += (sample - state) * coefficient
            if (abs(state) < 1e-12f) state = 0f
            return state
        }

        fun reset() {
            state = 0f
        }
    }

    private class DcBlocker {
        private var previousInput = 0f
        private var previousOutput = 0f

        fun process(sample: Float): Float {
            val output = sample - previousInput + 0.9995f * previousOutput
            previousInput = sample
            previousOutput = if (abs(output) < 1e-12f) 0f else output
            return previousOutput
        }

        fun reset() {
            previousInput = 0f
            previousOutput = 0f
        }
    }
}
