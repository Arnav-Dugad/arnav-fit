package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * A colour by lightness, strength and hue, so that equal numbers look equally bright. Every colour
 * in the app starts here. A colour too strong for the screen loses strength, never hue.
 */
data class Oklch(val l: Float, val c: Float, val h: Float) {
    /** [wide] uses Display P3, which shows stronger colours on screens that have it. */
    fun color(wide: Boolean = false): Color {
        var strength = c
        var rgb = linear(strength, wide)
        while (strength > 0f && rgb.any { it < -EDGE || it > 1f + EDGE }) {
            strength -= STEP
            rgb = linear(strength.coerceAtLeast(0f), wide)
        }
        val (r, g, b) = rgb.map { encode(it.coerceIn(0f, 1f)) }
        return Color(r, g, b, 1f, if (wide) ColorSpaces.DisplayP3 else ColorSpaces.Srgb)
    }

    private fun linear(strength: Float, wide: Boolean): FloatArray {
        val hue = Math.toRadians(h.toDouble())
        val a = strength * cos(hue).toFloat()
        val b = strength * sin(hue).toFloat()
        val x = cube(l + 0.3963377774f * a + 0.2158037573f * b)
        val y = cube(l - 0.1055613458f * a - 0.0638541728f * b)
        val z = cube(l - 0.0894841775f * a - 1.2914855480f * b)
        val red = 4.0767416621f * x - 3.3077115913f * y + 0.2309699292f * z
        val green = -1.2684380046f * x + 2.6097574011f * y - 0.3413193965f * z
        val blue = -0.0041960863f * x - 0.7034186147f * y + 1.7076147010f * z
        if (!wide) return floatArrayOf(red, green, blue)
        return floatArrayOf(
            0.8224622f * red + 0.1775380f * green,
            0.0331942f * red + 0.9668058f * green,
            0.0170826f * red + 0.0723974f * green + 0.9105199f * blue,
        )
    }

    private companion object {
        const val EDGE = 0.0005f
        const val STEP = 0.004f
    }
}

private fun cube(value: Float) = value * value * value

private fun encode(value: Float) = if (value <= 0.0031308f) 12.92f * value else 1.055f * value.pow(1 / 2.4f) - 0.055f
