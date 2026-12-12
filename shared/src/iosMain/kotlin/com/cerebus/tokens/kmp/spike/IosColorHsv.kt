package com.cerebus.tokens.kmp.spike

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

internal data class IosColorHsv(
    val hue: Float,
    val saturation: Float,
    val brightness: Float,
    val alpha: Float,
) {
    fun toArgb() = Color.hsv(hue, saturation, brightness, alpha).toArgb()

    fun atWheelPoint(point: Offset, size: Size): IosColorHsv {
        val radius = size.minDimension / WHEEL_DIAMETER_DIVISOR
        if (radius <= ZERO) return this
        val relative = point - wheelCenter(size)
        val degrees = atan2(relative.y, relative.x) * HALF_TURN_DEGREES / PI.toFloat()
        return copy(
            hue = (degrees + FULL_TURN_DEGREES) % FULL_TURN_DEGREES,
            saturation = (hypot(relative.x, relative.y) / radius).coerceIn(ZERO, ONE),
        )
    }

    fun markerPosition(size: Size): Offset {
        val radians = hue * PI.toFloat() / HALF_TURN_DEGREES
        val distance = saturation * size.minDimension / WHEEL_DIAMETER_DIVISOR
        return wheelCenter(size) + Offset(cos(radians) * distance, sin(radians) * distance)
    }

    companion object {
        fun fromArgb(argb: Int): IosColorHsv {
            val color = Color(argb)
            val red = color.red
            val green = color.green
            val blue = color.blue
            val max = maxOf(red, green, blue)
            val delta = max - minOf(red, green, blue)
            val hue = when {
                delta == ZERO -> ZERO
                max == red -> ((green - blue) / delta) % HUE_SECTOR_COUNT
                max == green -> (blue - red) / delta + GREEN_SECTOR_OFFSET
                else -> (red - green) / delta + BLUE_SECTOR_OFFSET
            } * HUE_SECTOR_DEGREES
            return IosColorHsv(
                hue = if (hue < ZERO) hue + FULL_TURN_DEGREES else hue,
                saturation = if (max == ZERO) ZERO else delta / max,
                brightness = max,
                alpha = color.alpha,
            )
        }
    }
}

private fun wheelCenter(size: Size) = Offset(size.width / WHEEL_DIAMETER_DIVISOR, size.height / WHEEL_DIAMETER_DIVISOR)

internal const val WHEEL_DIAMETER_DIVISOR = 2f
private const val ZERO = 0f
private const val ONE = 1f
private const val HUE_SECTOR_COUNT = 6f
private const val HUE_SECTOR_DEGREES = 60f
private const val GREEN_SECTOR_OFFSET = 2f
private const val BLUE_SECTOR_OFFSET = 4f
private const val HALF_TURN_DEGREES = 180f
private const val FULL_TURN_DEGREES = 360f
