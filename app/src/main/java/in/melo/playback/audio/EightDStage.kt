/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback.audio

import `in`.melo.playback.EightDAudioRuntime
import `in`.melo.playback.spatial.Binaural8DProcessor
import kotlin.math.max

/**
 * The 8D stage on [DspChain]'s Float32 path.
 *
 * [PrecisionAudioSink] owns decoder PCM before Media3's own processors can run, so 8D belongs in
 * the same chain as the transition filters and loudness: every linear PCM source then reaches it,
 * whether the AudioTrack opens on float or 16-bit. Stereo only; a mono or multichannel block is
 * left untouched rather than folded to an output format the sink did not ask for.
 */
internal class EightDStage {
    private val core = Binaural8DProcessor()
    private var inputLeft = FloatArray(0)
    private var inputRight = FloatArray(0)
    private var outputLeft = FloatArray(0)
    private var outputRight = FloatArray(0)

    fun configure(sampleRate: Int, channelCount: Int) {
        core.setSettings(EightDAudioRuntime.currentSettings())
        core.configure(sampleRate, channelCount.coerceIn(1, DEFAULT_CHANNELS))
    }

    fun process(block: AudioBlock) {
        if (block.channelCount != DEFAULT_CHANNELS || block.frameCount == 0) return
        val settings = EightDAudioRuntime.currentSettings()
        core.setSettings(settings)
        // The core keeps rendering while it fades back to dry, so only an idle off state skips it.
        if (!settings.enabled && !core.isEngaged) return

        val frames = block.frameCount
        ensureScratch(frames)
        val samples = block.samples
        for (frame in 0 until frames) {
            val offset = frame * DEFAULT_CHANNELS
            inputLeft[frame] = samples[offset]
            inputRight[frame] = samples[offset + 1]
        }

        core.process(inputLeft, inputRight, outputLeft, outputRight, frames)

        for (frame in 0 until frames) {
            val offset = frame * DEFAULT_CHANNELS
            samples[offset] = outputLeft[frame]
            samples[offset + 1] = outputRight[frame]
        }
    }

    fun flush() = core.reset()

    fun reset() = core.reset()

    private fun ensureScratch(frames: Int) {
        if (inputLeft.size >= frames) return
        val capacity = max(frames, max(1024, inputLeft.size * 2))
        inputLeft = FloatArray(capacity)
        inputRight = FloatArray(capacity)
        outputLeft = FloatArray(capacity)
        outputRight = FloatArray(capacity)
    }

    private companion object {
        const val DEFAULT_CHANNELS = 2
    }
}
