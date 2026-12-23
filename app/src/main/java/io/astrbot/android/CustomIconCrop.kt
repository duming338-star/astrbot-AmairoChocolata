package io.astrbot.android

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun CustomIconCropDialog(source: Bitmap, onDismiss: () -> Unit, onApply: (Bitmap) -> Unit) {
    var zoom by remember(source) { mutableFloatStateOf(1f) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    var viewport by remember(source) { mutableStateOf(IntSize.Zero) }
    val image = remember(source) { source.asImageBitmap() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(AppText.get(R.string.personalization_custom_icon_crop_title),
                    style = MaterialTheme.typography.titleLarge)
                Text(AppText.get(R.string.personalization_custom_icon_crop_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val side = if (maxWidth < maxHeight) maxWidth else maxHeight
                    Box(Modifier.size(side).clip(RoundedCornerShape(28.dp)).background(Color.Black)) {
                        Canvas(Modifier.fillMaxSize().onSizeChanged { viewport = it }.pointerInput(source) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                val nextZoom = (zoom * zoomChange).coerceIn(1f, 6f)
                                val nextOffset = clampIconOffset(source, viewport, nextZoom,
                                    Offset(offset.x + pan.x, offset.y + pan.y))
                                zoom = nextZoom
                                offset = nextOffset
                            }
                        }) {
                            val base = max(size.width / source.width.toFloat(), size.height / source.height.toFloat())
                            val scale = base * zoom
                            val left = (size.width - source.width * scale) / 2f + offset.x
                            val top = (size.height - source.height * scale) / 2f + offset.y
                            clipRect {
                                drawImage(
                                    image = image,
                                    srcOffset = IntOffset.Zero,
                                    srcSize = IntSize(image.width, image.height),
                                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                    dstSize = IntSize((source.width * scale).roundToInt(), (source.height * scale).roundToInt()),
                                    filterQuality = FilterQuality.High,
                                )
                            }
                            val gridColor = Color.White.copy(alpha = .34f)
                            val gridWidth = 1.dp.toPx()
                            for (index in 1..2) {
                                val x = size.width * index / 3f
                                val y = size.height * index / 3f
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = gridWidth)
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = gridWidth)
                            }
                            drawRect(Color.White.copy(alpha = .7f), style = Stroke(width = 2.dp.toPx()))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ManagerActionButton(AppText.get(R.string.personalization_custom_icon_reset), {
                        zoom = 1f
                        offset = Offset.Zero
                    }, Modifier.weight(1f), ActionTone.NEUTRAL)
                    ManagerActionButton(AppText.get(R.string.personalization_custom_icon_cancel), onDismiss,
                        Modifier.weight(1f), ActionTone.NEUTRAL)
                }
                ManagerActionButton(AppText.get(R.string.personalization_custom_icon_apply), {
                    cropIcon(source, viewport, zoom, offset)?.let(onApply)
                }, Modifier.fillMaxWidth(), ActionTone.START, enabled = viewport.width > 0 && viewport.height > 0)
            }
        }
    }
}

private fun clampIconOffset(source: Bitmap, viewport: IntSize, zoom: Float, offset: Offset): Offset {
    if (viewport.width <= 0 || viewport.height <= 0) return offset
    val base = max(viewport.width / source.width.toFloat(), viewport.height / source.height.toFloat())
    val scale = base * zoom
    val maxX = ((source.width * scale - viewport.width) / 2f).coerceAtLeast(0f)
    val maxY = ((source.height * scale - viewport.height) / 2f).coerceAtLeast(0f)
    return Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
}

private fun cropIcon(source: Bitmap, viewport: IntSize, zoom: Float, offset: Offset): Bitmap? = runCatching {
    if (viewport.width <= 0 || viewport.height <= 0) return@runCatching null
    val base = max(viewport.width / source.width.toFloat(), viewport.height / source.height.toFloat())
    val scale = base * zoom
    val left = (viewport.width - source.width * scale) / 2f + offset.x
    val top = (viewport.height - source.height * scale) / 2f + offset.y
    val side = (min(viewport.width, viewport.height) / scale)
        .coerceIn(1f, min(source.width, source.height).toFloat())
    val sourceX = (-left / scale).coerceIn(0f, source.width - side)
    val sourceY = (-top / scale).coerceIn(0f, source.height - side)
    val x = sourceX.roundToInt().coerceIn(0, source.width - 1)
    val y = sourceY.roundToInt().coerceIn(0, source.height - 1)
    val size = side.roundToInt().coerceAtMost(min(source.width - x, source.height - y)).coerceAtLeast(1)
    val cropped = Bitmap.createBitmap(source, x, y, size, size)
    val result = Bitmap.createScaledBitmap(cropped, 512, 512, true)
    if (result !== cropped) cropped.recycle()
    result
}.getOrNull()
