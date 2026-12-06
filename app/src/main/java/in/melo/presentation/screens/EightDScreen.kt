package `in`.melo.presentation.screens

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import `in`.melo.MeloModel
import `in`.melo.R
import `in`.melo.presentation.icons.MeloIcons
import kotlin.math.roundToInt

/**
 * 8D audio: how wide the orbit swings, how fast it turns, and how much room is mixed in.
 *
 * The page only writes settings. The renderer itself sits in the audio pipeline, so nothing here
 * touches the player, and a change is heard on the next buffer.
 */
@Composable
fun EightDScreen(model: MeloModel, navController: NavHostController) {
    val settings by model.ui.settings.collectAsStateWithLifecycle()
    val update = model.ui::updateSettings
    // A drag is one write: the slider keeps its own value until the finger lifts.
    var width by remember(settings.eightDIntensity) { mutableFloatStateOf(settings.eightDIntensity) }
    var reverb by remember(settings.eightDReverb) { mutableFloatStateOf(settings.eightDReverb) }
    val seconds = settings.eightDRotationSeconds.roundToInt()
    val speeds = remember { SPEEDS.associate { speed -> speed.toString() to "$speed s" } }

    SettingsScaffold(stringResource(R.string.eight_d_title), navController) {
        SettingsSection(title = null, footer = stringResource(R.string.eight_d_note)) {
            SwitchSettingItem(
                title = stringResource(R.string.eight_d_title),
                subtitle = stringResource(R.string.eight_d_switch_subtitle),
                checked = settings.eightDEnabled,
                onCheckedChange = { enabled -> update { it.copy(eightDEnabled = enabled) } },
                leadingIcon = { Icon(MeloIcons.SurroundSound, null, tint = MaterialTheme.colorScheme.secondary) },
            )
            SliderSettingsItem(
                label = stringResource(R.string.eight_d_width_title),
                value = width,
                valueRange = MIN_WIDTH..1f,
                steps = 12,
                onValueChange = { width = it },
                onValueChangeFinished = { update { it.copy(eightDIntensity = width) } },
                valueText = { "${(it * 100).roundToInt()}%" },
                enabled = settings.eightDEnabled,
            )
            SliderSettingsItem(
                label = stringResource(R.string.eight_d_reverb_title),
                value = reverb,
                valueRange = 0f..1f,
                steps = 9,
                onValueChange = { reverb = it },
                onValueChangeFinished = { update { it.copy(eightDReverb = reverb) } },
                valueText = { "${(it * 100).roundToInt()}%" },
                enabled = settings.eightDEnabled,
            )
            ThemeSelectorItem(
                label = stringResource(R.string.eight_d_speed_title),
                description = stringResource(R.string.eight_d_speed_note),
                options = speeds,
                selectedKey = seconds.toString(),
                onSelectionChanged = { key ->
                    key.toIntOrNull()?.let { speed -> update { it.copy(eightDRotationSeconds = speed.toFloat()) } }
                },
                leadingIcon = { Icon(MeloIcons.Radio, null, tint = MaterialTheme.colorScheme.secondary) },
            )
        }
    }
}

/** The narrowest swing the slider allows: enough movement to hear, not enough to disorient. */
private const val MIN_WIDTH = 0.35f

/** One turn, in seconds. Calm enough to follow, quick enough to notice. */
private val SPEEDS = listOf(5, 8, 12, 20)
