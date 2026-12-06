package `in`.melo.playback.audio

import `in`.melo.data.preferences.AppSettings
import `in`.melo.playback.EightDAudioRuntime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * The float end of the 8D switch on the precision sink's chain: off is the untouched block, on
 * changes it, and turning it off fades back to the block. The DSP tests prove what the renderer
 * does; this proves [EightDStage] honours the runtime snapshot inside [DspChain].
 */
class EightDStageTest {

    @After
    fun resetTheRuntime() {
        EightDAudioRuntime.publish(AppSettings())
    }

    @Test
    fun theRuntimePublishesEveryStageSetting() {
        EightDAudioRuntime.publish(
            AppSettings(
                eightDEnabled = true,
                eightDIntensity = 0.5f,
                eightDRotationSeconds = 12f,
                eightDReverb = 0.2f,
            ),
        )
        val expected = `in`.melo.playback.spatial.Binaural8DProcessor.Settings(
            enabled = true,
            intensity = 0.5f,
            rotationSeconds = 12f,
            reverb = 0.2f,
        )
        assertEquals(expected, EightDAudioRuntime.currentSettings())
        assertEquals(expected, EightDAudioRuntime.settings.value)
    }

    @Test
    fun aBlockPassesThroughUntouchedWhenTheStageIsOff() {
        EightDAudioRuntime.publish(AppSettings(eightDEnabled = false))
        val input = samples(4_096, seed = 5)
        val block = block(input)
        newStage(block).process(block)
        assertSamplesEqual(input, block.samples, block.sampleCount)
    }

    @Test
    fun aBlockChangesWhenTheStageIsOnAndReturnsToTheInputWhenItGoesOff() {
        EightDAudioRuntime.publish(
            AppSettings(
                eightDEnabled = true,
                eightDIntensity = 1f,
                eightDReverb = 1f,
                eightDRotationSeconds = 8f,
            ),
        )
        val stage = newStage(block(samples(4_096, seed = 7)))
        val input = samples(48_000, seed = 9)
        val on = block(input)
        stage.process(on)
        assertTrue("8D on should change the samples", maxDifference(input, on.samples, on.sampleCount) > 0.01f)

        EightDAudioRuntime.publish(AppSettings(eightDEnabled = false))
        val dry = samples(48_000 * 3, seed = 11)
        val afterOff = block(dry)
        stage.process(afterOff)
        // The stage reads the settings once per block, so the fade happens inside this one. After
        // 2.5 s neither the stage nor its reverb tail may be left.
        val from = 120_000 * CHANNELS
        for (i in from until dry.size) {
            assertEquals("sample $i", dry[i], afterOff.samples[i], 0.0001f)
        }
    }

    private fun newStage(block: AudioBlock): EightDStage = EightDStage().apply {
        configure(SAMPLE_RATE, block.channelCount)
    }

    private fun block(samples: FloatArray): AudioBlock =
        AudioBlock(channelCount = CHANNELS, capacityFrames = samples.size / CHANNELS).apply {
            samples.copyInto(this.samples)
            setFrameCount(samples.size / CHANNELS)
        }

    private fun samples(frames: Int, seed: Int): FloatArray {
        val random = Random(seed)
        return FloatArray(frames * CHANNELS) { random.nextFloat() * 2f - 1f }
    }

    private fun maxDifference(expected: FloatArray, actual: FloatArray, count: Int): Float {
        var largest = 0f
        for (i in 0 until count) largest = maxOf(largest, abs(expected[i] - actual[i]))
        return largest
    }

    private fun assertSamplesEqual(expected: FloatArray, actual: FloatArray, count: Int) {
        for (i in 0 until count) assertEquals("sample $i", expected[i], actual[i], 0f)
    }

    private companion object {
        const val CHANNELS = 2
        const val SAMPLE_RATE = 48_000
    }
}
