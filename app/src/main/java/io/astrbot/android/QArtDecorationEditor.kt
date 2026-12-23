package io.astrbot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
internal fun QArtDecorationEditorDialog(
    initial: List<CardDecorationSpec>,
    onDismiss: () -> Unit,
    onApply: (List<CardDecorationSpec>) -> Unit,
) {
    val decorations = remember(initial) {
        mutableStateListOf<CardDecorationSpec>().apply { addAll(initial) }
    }
    fun toggle(art: CardArtwork) {
        val index = decorations.indexOfFirst { it.art == art }
        if (index >= 0) {
            decorations.removeAt(index)
        } else {
            val slot = decorations.size
            decorations.add(CardDecorationSpec(
                art = art,
                size = 0.28f,
                x = 0.05f + (slot % 3) * 0.30f,
                y = 0.08f + (slot / 3) * 0.36f,
            ))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppText.get(R.string.personalization_card_decor_editor_title)) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(AppText.get(R.string.personalization_card_decor_editor_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                DecorationEditorPreview(decorations)
                Text(AppText.get(R.string.personalization_card_decor_editor_choose),
                    style = MaterialTheme.typography.labelMedium)
                CardArtwork.entries.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { art ->
                            val selected = decorations.any { it.art == art }
                            Surface(Modifier.weight(1f).clickable { toggle(art) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant)) {
                                Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Image(painterResource(art.drawableRes), contentDescription = AppText.get(art.labelRes),
                                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)),
                                        contentScale = ContentScale.Crop)
                                    Text((if (selected) "✓ " else "") + AppText.get(art.labelRes),
                                        style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                if (decorations.isNotEmpty()) {
                    Text(AppText.get(R.string.personalization_card_decor_editor_selected),
                        style = MaterialTheme.typography.labelMedium)
                    decorations.forEachIndexed { index, spec ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(painterResource(spec.art.drawableRes), contentDescription = null,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop)
                                Text(AppText.get(spec.art.labelRes), Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge)
                                TextButton(onClick = { decorations.removeAt(index) }) {
                                    Text(AppText.get(R.string.personalization_card_remove))
                                }
                            }
                            Text(AppText.get(R.string.personalization_card_size, (spec.size * 100).roundToInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Slider(value = spec.size, onValueChange = { value ->
                                if (index in decorations.indices) {
                                    decorations[index] = decorations[index].copy(size = value)
                                }
                            }, valueRange = 0.1f..0.8f)
                            Text(AppText.get(R.string.personalization_card_rotation, spec.rotation.roundToInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Slider(value = spec.rotation, onValueChange = { value ->
                                if (index in decorations.indices) {
                                    decorations[index] = decorations[index].copy(rotation = value)
                                }
                            }, valueRange = 0f..360f)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(decorations.toList()) }) {
                Text(AppText.get(R.string.personalization_card_decor_editor_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(AppText.get(R.string.ui_cancel)) }
        },
    )
}

@Composable
private fun DecorationEditorPreview(decorations: SnapshotStateList<CardDecorationSpec>) {
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(RoundedCornerShape(20.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
        .padding(4.dp)) {
        val density = LocalDensity.current.density
        val previewWidth = maxWidth
        val previewHeight = maxHeight
        decorations.forEachIndexed { index, spec ->
            Image(
                painter = painterResource(spec.art.drawableRes),
                contentDescription = AppText.get(spec.art.labelRes),
                modifier = Modifier
                    .offset(x = previewWidth * spec.x, y = previewHeight * spec.y)
                    .size(previewWidth * spec.size)
                    .graphicsLayer { rotationZ = spec.rotation }
                    .pointerInput(index, spec.art) {
                        detectTransformGestures { _, pan, zoom, rotation ->
                            val current = decorations.getOrNull(index) ?: return@detectTransformGestures
                            val dx = pan.x / density / previewWidth.value
                            val dy = pan.y / density / previewHeight.value
                            val nextRotation = (current.rotation + rotation).mod(360f)
                            decorations[index] = current.copy(
                                size = (current.size * zoom).coerceIn(0.1f, 0.8f),
                                x = (current.x + dx).coerceIn(-0.2f, 1f),
                                y = (current.y + dy).coerceIn(-0.2f, 1f),
                                rotation = if (nextRotation.isNaN()) current.rotation else nextRotation,
                            )
                        }
                    },
                contentScale = ContentScale.Crop,
            )
        }
    }
}
