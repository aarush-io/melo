package `in`.melo.playback.spatial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.sin

class Binaural8DProcessorTest {

    @Test
    fun bypassIsBitExactForStereo() {
        val left = FloatArray(4096) { sin(it * 0.031f) * 0.7f }
        val right = FloatArray(4096) { sin(it * 0.017f + 1f) * 0.5f }
        val processor = processor(48_000, 2, intensity = 1f)
        processor.setSettings(Binaural8DProcessor.Settings(enabled = false))
        processor.primeForTest()

        val outL = FloatArray(left.size)
        val outR = FloatArray(right.size)
        processor.process(left, right, outL, outR, left.size)

        assertArrayEquals(left, outL)
        assertArrayEquals(right, outR)
    }

    @Test
    fun monoSourceAtTheCentreStaysBalanced() {
        // Broadband, so the test measures the balance rather than one room mode: the centre of the
        // stage must stay between the ears even though the room itself is not symmetric.
        val random = Random(3)
        val input = FloatArray(9_600) { (random.nextFloat() * 2f - 1f) * 0.5f }
        val (left, right) = renderMono(48_000, input, azimuthDegrees = 0f, intensity = 1f)
        val skip = 2_000
        val leftRms = rms(left, skip, input.size)
        val rightRms = rms(right, skip, input.size)
        val differenceDb = 20.0 * kotlin.math.log10(leftRms / rightRms)
        assertEquals("centre balance moved by $differenceDb dB", 0.0, differenceDb, 0.3)
    }

    @Test
    fun aSourceOnTheRightArrivesAtTheRightEarFirst() {
        val (left, right) = impulse(48_000, azimuthDegrees = 90f)
        val leftOnset = onset(left)
        val rightOnset = onset(right)
        assertTrue("right ear should lead: left=$leftOnset right=$rightOnset", rightOnset < leftOnset)
        val itdSamples = leftOnset - rightOnset
        assertTrue("ITD should be 20..40 samples at 48 kHz, was $itdSamples", itdSamples in 20..40)
    }

    @Test
    fun aSourceOnTheLeftArrivesAtTheLeftEarFirst() {
        val (left, right) = impulse(48_000, azimuthDegrees = -90f)
        val leftOnset = onset(left)
        val rightOnset = onset(right)
        assertTrue("left ear should lead: left=$leftOnset right=$rightOnset", leftOnset < rightOnset)
        val itdSamples = rightOnset - leftOnset
        assertTrue("ITD should be 20..40 samples at 48 kHz, was $itdSamples", itdSamples in 20..40)
    }

    @Test
    fun theNearEarIsLouderAtHighFrequency() {
        val input = FloatArray(48_000) { sin(2.0 * PI * 4_000.0 * it / 48_000.0).toFloat() * 0.4f }
        val (left, right) = renderMono(48_000, input, azimuthDegrees = 90f, intensity = 1f)
        val leftRms = rms(left, 4_000, input.size)
        val rightRms = rms(right, 4_000, input.size)
        val differenceDb = 20.0 * kotlin.math.log10(rightRms / leftRms)
        assertTrue("near ear should be at least 3 dB louder, was $differenceDb dB", differenceDb > 3.0)
    }

    @Test
    fun behindTheHeadTheTopEndIsDarkened() {
        // The level compensation keeps the stage equally loud everywhere, so the cue has to be
        // read as a spectral tilt: behind the head the top end drops relative to the low end.
        val front = tilt(azimuthDegrees = 0f)
        val rear = tilt(azimuthDegrees = 180f)
        assertTrue("the rear should lose at least 2 dB of tilt, front=$front dB rear=$rear dB", rear < front - 2.0)
    }

    @Test
    fun theWholeMixRidesTheStage() {
        // The two channels are folded into one source, so they travel together: centred in front,
        // clearly on the right ear a quarter turn later.
        val random = Random(17)
        val left = FloatArray(16_384) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val right = FloatArray(16_384) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val (frontL, frontR) = renderStereo(left, right, blockSize = 512, azimuthDegrees = 0f)
        val (rightL, rightR) = renderStereo(left, right, blockSize = 512, azimuthDegrees = 90f)
        val frontBalance = balanceDb(frontL, frontR)
        val rightBalance = balanceDb(rightL, rightR)
        assertTrue("in front the mix should stay centred: $frontBalance dB", abs(frontBalance) < 1.5)
        assertTrue("at the right ear it should sit right: $rightBalance dB", rightBalance > 3.0)
    }

    @Test
    fun theStageTurnsByItself() {
        // No manual angle: driven only by the clock, the image has to travel between the ears.
        // At 2 s of an 8 s turn it stands on the right ear; at 6 s it stands on the left one.
        val processor = processor(48_000, 2, intensity = 1f)
        val random = Random(29)
        val left = FloatArray(300_000) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val silence = FloatArray(left.size)
        val outL = FloatArray(left.size)
        val outR = FloatArray(left.size)
        processor.process(left, silence, outL, outR, left.size)
        val right = balanceDb(outL.copyOfRange(96_000, 104_000), outR.copyOfRange(96_000, 104_000))
        val leftEar = balanceDb(outL.copyOfRange(288_000, 296_000), outR.copyOfRange(288_000, 296_000))
        assertTrue("the balance should sit right at 2 s: $right dB", right > 1.5)
        assertTrue("the balance should sit left at 6 s: $leftEar dB", leftEar < -1.5)
        assertTrue("the balance should cross the head: $right dB then $leftEar dB", right - leftEar > 4.0)
    }

    @Test
    fun switchingOnFadesInWithoutAClick() {
        val processor = processor(48_000, 2, intensity = 1f)
        val random = Random(31)
        val left = FloatArray(24_000) { (random.nextFloat() * 2f - 1f) * 0.3f }
        val right = FloatArray(left.size) { (random.nextFloat() * 2f - 1f) * 0.3f }
        processor.setSettings(Binaural8DProcessor.Settings(enabled = false))
        processor.primeForTest()
        val outL = FloatArray(left.size)
        val outR = FloatArray(left.size)
        processor.process(left, right, outL, outR, left.size)
        // Switch on at a buffer boundary and look at the crossfade itself: it starts from the dry
        // signal, so the first samples must not step away from it.
        processor.setSettings(Binaural8DProcessor.Settings(enabled = true, intensity = 1f))
        val secondL = FloatArray(left.size)
        val secondR = FloatArray(left.size)
        processor.process(left, right, secondL, secondR, left.size)
        val rampFrames = 512
        val largestJump = maxOf(largestStep(secondL, rampFrames), largestStep(secondR, rampFrames))
        val largestInputJump = maxOf(largestStep(left, rampFrames), largestStep(right, rampFrames))
        assertTrue("output jumped by $largestJump, input by $largestInputJump", largestJump < largestInputJump * 1.4f)
    }

    @Test
    fun sampleRateKeepsTheItdInMilliseconds() {
        val itdAt44 = itdMilliseconds(44_100, 90f)
        val itdAt48 = itdMilliseconds(48_000, 90f)
        val itdAt96 = itdMilliseconds(96_000, 90f)
        assertTrue("44.1 kHz ITD $itdAt44 ms", abs(itdAt44 - 0.63) < 0.08)
        assertTrue("48 kHz ITD $itdAt48 ms", abs(itdAt48 - 0.63) < 0.08)
        assertTrue("96 kHz ITD $itdAt96 ms", abs(itdAt96 - 0.63) < 0.08)
        assertTrue("ITD should not depend on the sample rate", abs(itdAt44 - itdAt96) < 0.05)
    }

    @Test
    fun blockSizeDoesNotChangeTheOutput() {
        val random = Random(7)
        val left = FloatArray(16_384) { (random.nextFloat() * 2f - 1f) * 0.5f }
        val right = FloatArray(left.size) { (random.nextFloat() * 2f - 1f) * 0.5f }
        val first = renderStereo(left, right, blockSize = 64)
        val second = renderStereo(left, right, blockSize = 1_024)
        assertArrayEquals(first.first, second.first)
        assertArrayEquals(first.second, second.second)
    }

    @Test
    fun outputIsFiniteAndBoundedOnStressInput() {
        val random = Random(11)
        val left = FloatArray(48_000) { if (it % 97 == 0) 1f else (random.nextFloat() * 2f - 1f) }
        val right = FloatArray(48_000) { if (it % 89 == 0) -1f else (random.nextFloat() * 2f - 1f) }
        val (outL, outR) = renderStereo(left, right, blockSize = 512, intensity = 1f)
        for (i in outL.indices) {
            assertTrue("left sample $i is not finite", outL[i].isFinite())
            assertTrue("right sample $i is not finite", outR[i].isFinite())
            assertTrue("left sample $i clips: ${outL[i]}", abs(outL[i]) <= 1f)
            assertTrue("right sample $i clips: ${outR[i]}", abs(outR[i]) <= 1f)
        }
    }

    @Test
    fun silenceInSilenceOut() {
        val processor = processor(48_000, 2, intensity = 1f)
        val silence = FloatArray(8_192)
        processor.primeForTest()
        val outL = FloatArray(silence.size)
        val outR = FloatArray(silence.size)
        processor.process(silence, silence, outL, outR, silence.size)
        for (i in 0 until silence.size) {
            assertEquals(0f, outL[i], 1e-7f)
            assertEquals(0f, outR[i], 1e-7f)
        }
    }

    @Test
    fun resetClearsTheReverbTail() {
        val processor = processor(48_000, 1, intensity = 1f)
        val impulse = FloatArray(4_800).also { it[100] = 0.9f }
        val outL = FloatArray(impulse.size)
        val outR = FloatArray(impulse.size)
        processor.process(impulse, null, outL, outR, impulse.size)
        assertNotEquals(0f, outL.maxOrNull() ?: 0f)

        processor.reset()
        val silence = FloatArray(4_800)
        processor.process(silence, null, outL, outR, silence.size)
        assertEquals(0f, outL.maxOf { abs(it) }, 1e-7f)
        assertEquals(0f, outR.maxOf { abs(it) }, 1e-7f)
    }

    @Test
    fun theSwitchChangesTheSoundWhenItGoesOn() {
        val random = Random(43)
        val left = FloatArray(12_000) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val right = FloatArray(12_000) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val (outL, outR) = renderStereo(left, right, blockSize = 512, azimuthDegrees = 0f)
        val difference = maxOf(largestDifference(left, outL), largestDifference(right, outR))
        assertTrue("8D should change the samples, largest difference $difference", difference > 0.05f)
    }

    @Test
    fun theSwitchReturnsToTheDrySignalWhenItGoesOff() {
        val random = Random(47)
        val left = FloatArray(144_000) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val right = FloatArray(left.size) { (random.nextFloat() * 2f - 1f) * 0.4f }
        val processor = processor(48_000, 2, intensity = 1f, reverb = 1f)
        processor.primeForTest()
        val onL = FloatArray(left.size)
        val onR = FloatArray(right.size)
        processor.process(left, right, onL, onR, left.size)
        val changed = maxOf(largestDifference(left, onL), largestDifference(right, onR))
        assertTrue("the stage should be doing something, difference $changed", changed > 0.05f)

        processor.setSettings(Binaural8DProcessor.Settings(enabled = false, intensity = 1f, reverb = 1f))
        val offL = FloatArray(left.size)
        val offR = FloatArray(right.size)
        processor.process(left, right, offL, offR, left.size)
        // The fade takes about two seconds. After 2.5 s nothing of the stage, or of its tail,
        // may be left: the output has to be the input again, sample for sample.
        for (i in 120_000 until left.size) {
            assertEquals("left sample $i", left[i], offL[i], 1e-7f)
            assertEquals("right sample $i", right[i], offR[i], 1e-7f)
        }
    }

    @Test
    fun theReverbSliderChangesTheRoomTail() {
        val dry = reverbTail(0f)
        val default = reverbTail(Binaural8DProcessor.Settings.DEFAULT_REVERB)
        val wet = reverbTail(1f)
        assertTrue("without reverb the tail after 200 ms should be silent, was $dry", dry < 1e-5)
        assertTrue("the default should leave an audible room, was $default", default > 1e-4)
        assertTrue("full reverb should be wetter than the default: default=$default wet=$wet", wet > default * 1.3)
    }

    @Test
    fun energyStaysInRangeAcrossTheOrbit() {
        val random = Random(23)
        val left = FloatArray(24_000) { (random.nextFloat() * 2f - 1f) * 0.35f }
        val right = FloatArray(left.size) { (random.nextFloat() * 2f - 1f) * 0.35f }
        val inputRms = rms(left, 4_000, left.size)
        val results = mutableListOf<String>()
        for (azimuth in listOf(0f, 90f, 180f, 270f)) {
            val (outL, outR) = renderStereo(left, right, blockSize = 512, intensity = 1f, azimuthDegrees = azimuth)
            val spatialRms = sqrt(
                (rms(outL, 8_000, outL.size) * rms(outL, 8_000, outL.size) +
                    rms(outR, 8_000, outR.size) * rms(outR, 8_000, outR.size)) * 0.5,
            )
            val gainDb = 20.0 * kotlin.math.log10(spatialRms / inputRms)
            results += "azimuth=$azimuth gain=$gainDb dB"
            assertTrue("$results: expected -3..+2 dB", gainDb in -3.0..2.0)
        }
    }

    private fun processor(
        sampleRate: Int,
        channels: Int,
        intensity: Float,
        reverb: Float = Binaural8DProcessor.Settings.DEFAULT_REVERB,
    ): Binaural8DProcessor {
        val processor = Binaural8DProcessor()
        processor.setSettings(
            Binaural8DProcessor.Settings(
                enabled = true,
                intensity = intensity,
                rotationSeconds = 8f,
                reverb = reverb,
            ),
        )
        processor.configure(sampleRate, channels)
        return processor
    }

    private fun renderMono(
        sampleRate: Int,
        input: FloatArray,
        azimuthDegrees: Float,
        intensity: Float,
        reverb: Float = Binaural8DProcessor.Settings.DEFAULT_REVERB,
    ): Pair<FloatArray, FloatArray> {
        val processor = processor(sampleRate, 1, intensity, reverb)
        processor.setManualAzimuthDegrees(azimuthDegrees)
        processor.primeForTest()
        val outL = FloatArray(input.size)
        val outR = FloatArray(input.size)
        processor.process(input, null, outL, outR, input.size)
        return outL to outR
    }

    private fun renderStereo(
        left: FloatArray,
        right: FloatArray,
        blockSize: Int,
        intensity: Float = 0.85f,
        azimuthDegrees: Float? = null,
    ): Pair<FloatArray, FloatArray> {
        val processor = processor(48_000, 2, intensity)
        if (azimuthDegrees != null) processor.setManualAzimuthDegrees(azimuthDegrees)
        processor.primeForTest()
        val outL = FloatArray(left.size)
        val outR = FloatArray(right.size)
        var offset = 0
        while (offset < left.size) {
            val frames = minOf(blockSize, left.size - offset)
            val inL = if (offset == 0) left else left.copyOfRange(offset, offset + frames)
            val inR = if (offset == 0) right else right.copyOfRange(offset, offset + frames)
            val chunkL = FloatArray(frames)
            val chunkR = FloatArray(frames)
            processor.process(inL, inR, chunkL, chunkR, frames)
            chunkL.copyInto(outL, offset)
            chunkR.copyInto(outR, offset)
            offset += frames
        }
        return outL to outR
    }

    private fun impulse(sampleRate: Int, azimuthDegrees: Float): Pair<FloatArray, FloatArray> {
        val input = FloatArray(sampleRate / 10).also { it[200] = 1f }
        return renderMono(sampleRate, input, azimuthDegrees, intensity = 1f)
    }

    private fun onset(signal: FloatArray): Int {
        for (i in 150 until signal.size) if (abs(signal[i]) > 0.01f) return i
        return -1
    }

    private fun itdMilliseconds(sampleRate: Int, azimuthDegrees: Float): Double {
        val (left, right) = impulse(sampleRate, azimuthDegrees)
        return (onset(left) - onset(right)) * 1000.0 / sampleRate
    }

    private fun rms(signal: FloatArray, from: Int, to: Int): Double {
        var sum = 0.0
        for (i in from until to) sum += signal[i] * signal[i]
        return sqrt(sum / (to - from).coerceAtLeast(1))
    }

    private fun largestDifference(expected: FloatArray, actual: FloatArray): Float {
        var largest = 0f
        for (i in expected.indices) {
            val difference = abs(expected[i] - actual[i])
            if (difference > largest) largest = difference
        }
        return largest
    }

    /** Energy left 200 ms after an impulse: only the feedback delay network can still be ringing. */
    private fun reverbTail(reverb: Float): Double {
        val processor = processor(48_000, 1, intensity = 1f, reverb = reverb)
        val impulse = FloatArray(48_000).also { it[100] = 0.9f }
        val outL = FloatArray(impulse.size)
        val outR = FloatArray(impulse.size)
        processor.process(impulse, null, outL, outR, impulse.size)
        return rms(outL, 9_600, 24_000)
    }

    private fun sq(value: Double) = value * value

    /** High end against low end, in dB, for a mono source at [azimuthDegrees]. */
    private fun tilt(azimuthDegrees: Float): Double {
        val high = renderMono(48_000, tone(7_000.0), azimuthDegrees, intensity = 1f)
        val low = renderMono(48_000, tone(500.0), azimuthDegrees, intensity = 1f)
        val highRms = sqrt((sq(rms(high.first, 4_000, high.first.size)) + sq(rms(high.second, 4_000, high.second.size))) * 0.5)
        val lowRms = sqrt((sq(rms(low.first, 4_000, low.first.size)) + sq(rms(low.second, 4_000, low.second.size))) * 0.5)
        return 20.0 * kotlin.math.log10(highRms / lowRms)
    }

    private fun tone(frequency: Double): FloatArray =
        FloatArray(48_000) { sin(2.0 * PI * frequency * it / 48_000.0).toFloat() * 0.4f }

    /** Left to right, in dB. */
    private fun balanceDb(left: FloatArray, right: FloatArray): Double =
        20.0 * kotlin.math.log10(rms(right, 0, right.size) / rms(left, 0, left.size))

    private fun largestStep(signal: FloatArray, frames: Int): Float {
        var largest = 0f
        for (i in 1 until minOf(frames, signal.size)) {
            val step = abs(signal[i] - signal[i - 1])
            if (step > largest) largest = step
        }
        return largest
    }

    private fun assertArrayEquals(expected: FloatArray, actual: FloatArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals("sample $i", expected[i], actual[i], 1e-7f)
        }
    }
}
