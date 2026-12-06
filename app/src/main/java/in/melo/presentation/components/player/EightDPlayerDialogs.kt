package `in`.melo.presentation.components.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import `in`.melo.R
import `in`.melo.ui.glass.MeloAlertDialog
import `in`.melo.ui.glass.MeloSlider
import kotlin.math.roundToInt

/**
 * The one-time explanation shown when 8D is first switched on from the player: the button turns
 * the effect on and off, and a long press opens the controls. Dismissing it with the box checked
 * means it never comes back; with the box cleared it waits for the next time 8D is switched on.
 */
@Composable
fun EightDIntroDialog(onDismiss: (dontShowAgain: Boolean) -> Unit) {
    var dontShowAgain by remember { mutableStateOf(true) }
    MeloAlertDialog(
        onDismissRequest = { onDismiss(dontShowAgain) },
        title = { Text(stringResource(R.string.eight_d_title)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.eight_d_tip_message))
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = dontShowAgain,
                            role = Role.Checkbox,
                            onValueChange = { dontShowAgain = it },
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = dontShowAgain,
                        onCheckedChange = null,
                    )
                    Text(
                        text = stringResource(R.string.eight_d_tip_dont_show),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(dontShowAgain) }) {
                Text(stringResource(R.string.eight_d_tip_understood))
            }
        },
    )
}

/**
 * The controls behind a long press on the player's 8D button, so the effect can be adjusted
 * without leaving the player. Each slider saves when it is released; dismissing also saves.
 */
@Composable
fun EightDCustomizeDialog(
    intensity: Float,
    reverb: Float,
    rotationSeconds: Float,
    onSave: (intensity: Float, reverb: Float, rotationSeconds: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var width by remember { mutableFloatStateOf(intensity) }
    var room by remember { mutableFloatStateOf(reverb) }
    var seconds by remember { mutableFloatStateOf(rotationSeconds) }

    fun save() = onSave(width, room, seconds)

    MeloAlertDialog(
        onDismissRequest = {
            save()
            onDismiss()
        },
        title = { Text(stringResource(R.string.eight_d_customize_title)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                SliderRow(
                    label = stringResource(R.string.eight_d_width_title),
                    valueText = "${(width * 100).roundToInt()}%",
                ) {
                    MeloSlider(
                        value = width,
                        onValueChange = { width = it },
                        modifier = Modifier.fillMaxWidth(),
                        valueRange = 0.35f..1f,
                        steps = 12,
                        onValueChangeFinished = { save() },
                    )
                }
                SliderRow(
                    label = stringResource(R.string.eight_d_reverb_title),
                    valueText = "${(room * 100).roundToInt()}%",
                ) {
                    MeloSlider(
                        value = room,
                        onValueChange = { room = it },
                        modifier = Modifier.fillMaxWidth(),
                        valueRange = 0f..1f,
                        steps = 9,
                        onValueChangeFinished = { save() },
                    )
                }
                SliderRow(
                    label = stringResource(R.string.eight_d_speed_title),
                    valueText = "${seconds.roundToInt()} s",
                ) {
                    MeloSlider(
                        value = seconds,
                        onValueChange = { seconds = it },
                        modifier = Modifier.fillMaxWidth(),
                        valueRange = 5f..20f,
                        steps = 14,
                        onValueChangeFinished = { save() },
                    )
                }
                Text(
                    text = stringResource(R.string.eight_d_customize_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalContentColor.current.copy(alpha = 0.7f),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    save()
                    onDismiss()
                },
            ) {
                Text(stringResource(R.string.eight_d_customize_done))
            }
        },
    )
}

@Composable
private fun SliderRow(
    label: String,
    valueText: String,
    slider: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = LocalContentColor.current,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalContentColor.current.copy(alpha = 0.7f),
            )
        }
        slider()
    }
}
