package io.astrbot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

@Composable
internal fun AccentColorPickerDialog(initialColor: Color, onDismiss: () -> Unit, onApply: (Color) -> Unit) {
    val initialHsv = remember(initialColor) { colorToHsv(initialColor) }
    var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initialColor) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.25f)) }
    val color = hsvColor(hue, saturation, value)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppText.get(R.string.personalization_custom_accent_title)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(color))
                    Column {
                        Text(AppText.get(R.string.personalization_custom_accent_preview),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("#%06X".format(color.toArgb() and 0xFFFFFF),
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text(AppText.get(R.string.personalization_custom_accent_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(AppText.get(R.string.personalization_custom_accent_hue),
                    style = MaterialTheme.typography.labelMedium)
                Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(
                    Brush.horizontalGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan,
                        Color.Blue, Color.Magenta, Color.Red))))
                Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
                Text(AppText.get(R.string.personalization_custom_accent_saturation),
                    style = MaterialTheme.typography.labelMedium)
                Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..1f)
                Text(AppText.get(R.string.personalization_custom_accent_brightness),
                    style = MaterialTheme.typography.labelMedium)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0.25f..1f)
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(color) }) {
                Text(AppText.get(R.string.personalization_custom_accent_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(AppText.get(R.string.personalization_custom_accent_cancel))
            }
        },
    )
}
