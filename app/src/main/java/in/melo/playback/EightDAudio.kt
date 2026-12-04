package `in`.melo.playback

import android.content.Context
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.playback.spatial.Binaural8DProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Keeps the 8D stage's small snapshot in step with the saved settings. The float DSP stage
 * reads one immutable snapshot per buffer, so the main thread never mutates state the playback
 * thread is using.
 */
internal object EightDAudioRuntime {
    private val state = MutableStateFlow(Binaural8DProcessor.Settings())

    /** What the engine is rendering with, for the pipeline report. */
    val settings: StateFlow<Binaural8DProcessor.Settings> = state.asStateFlow()

    @Volatile
    private var current = Binaural8DProcessor.Settings()

    internal fun currentSettings(): Binaural8DProcessor.Settings = current

    fun start(context: Context, scope: CoroutineScope) {
        val store = SettingsStore.get(context)
        publish(store.settings.value)
        scope.launch {
            store.settings.collect { settings -> publish(settings) }
        }
    }

    internal fun publish(settings: `in`.melo.data.preferences.AppSettings) {
        val value = Binaural8DProcessor.Settings(
            enabled = settings.eightDEnabled,
            intensity = settings.eightDIntensity,
            rotationSeconds = settings.eightDRotationSeconds,
            reverb = settings.eightDReverb,
        )
        current = value
        state.value = value
    }
}
