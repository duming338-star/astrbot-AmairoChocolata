package io.astrbot.android

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.pow

internal fun hsvColor(hue: Float, saturation: Float, value: Float): Color {
    val normalizedHue = ((hue % 360f) + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(
        normalizedHue, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))))
}

internal fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv
}

internal fun contrastOnColor(color: Color): Color {
    fun channel(value: Float): Double {
        val c = value.toDouble()
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    val luminance = 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    return if (luminance > 0.45) Color(0xFF101010) else Color.White
}
