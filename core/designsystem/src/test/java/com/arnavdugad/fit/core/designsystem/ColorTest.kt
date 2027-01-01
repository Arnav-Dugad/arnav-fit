package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

class ColorTest {
    /** Full simulation of each kind of colour blindness, on linear light (Machado and others, 2009). */
    private val eyes = mapOf(
        "typical" to floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f),
        "red-blind" to floatArrayOf(.152286f, 1.052583f, -.204868f, .114503f, .786281f, .099216f, -.003882f, -.048116f, 1.051998f),
        "green-blind" to floatArrayOf(.367322f, .860646f, -.227968f, .280085f, .672501f, .047413f, -.011820f, .042940f, .968881f),
        "blue-blind" to floatArrayOf(1.255528f, -.076749f, -.178779f, -.078411f, .930809f, .147602f, .004733f, .691367f, .303900f),
    )

    @Test
    fun `any two ribbons stay apart for every kind of sight`() {
        for (dark in listOf(true, false)) for ((eye, matrix) in eyes) {
            for (a in RibbonKind.entries) for (b in RibbonKind.entries) {
                if (a >= b) continue
                val (x, y) = a.colors(dark) to b.colors(dark)
                val apart = sqrt((distance(x.start, y.start, matrix).pow(2) + distance(x.end, y.end, matrix).pow(2)) / 2)
                assertTrue("$a and $b are $apart apart, dark=$dark, $eye", apart >= 0.07f)
            }
        }
    }

    @Test
    fun `ribbons stand out from the background`() {
        for (kind in RibbonKind.entries) for ((dark, scheme) in listOf(true to Dark, false to Light)) {
            val colors = kind.colors(dark)
            for (color in listOf(colors.start, colors.end)) {
                val contrast = contrast(color, scheme.background)
                assertTrue("$kind has contrast $contrast, dark=$dark", contrast >= 3f)
            }
        }
    }

    @Test
    fun `text is easy to read`() {
        for (scheme in listOf(Dark, Light)) {
            for (ground in listOf(scheme.background, scheme.surfaceContainer, scheme.surfaceContainerHigh)) {
                assertTrue(contrast(scheme.onSurface, ground) >= 7f)
                assertTrue(contrast(scheme.onSurfaceVariant, ground) >= 4.5f)
            }
            assertTrue(contrast(scheme.onPrimary, scheme.primary) >= 7f)
            assertTrue(contrast(scheme.error, scheme.background) >= 4.5f)
        }
    }

    @Test
    fun `known colours convert exactly`() {
        assertEquals(1f, Oklch(1f, 0f, 0f).color().red, 0.002f)
        val red = Oklch(0.62796f, 0.25768f, 29.234f).color()
        assertEquals(1f, red.red, 0.01f)
        assertEquals(0f, red.green, 0.02f)
    }

    @Test
    fun `display p3 gives a stronger colour than sRGB can`() {
        val green = Oklch(0.85f, 0.36f, 145f)
        val wide = green.color(wide = true).convert(ColorSpaces.ExtendedSrgb)
        assertTrue(wide.red < 0f)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
        return (high + 0.05f) / (low + 0.05f)
    }

    private fun distance(a: Color, b: Color, eye: FloatArray): Float {
        val (x, y) = lab(a, eye) to lab(b, eye)
        return sqrt(x.indices.sumOf { (x[it] - y[it]).toDouble().pow(2) }).toFloat()
    }

    private fun lab(color: Color, eye: FloatArray): FloatArray {
        val c = color.convert(ColorSpaces.LinearSrgb)
        val (r, g, b) = List(3) { (eye[it * 3] * c.red + eye[it * 3 + 1] * c.green + eye[it * 3 + 2] * c.blue).coerceAtLeast(0f) }
        val l = cbrt(.4122214708f * r + .5363325363f * g + .0514459929f * b)
        val m = cbrt(.2119034982f * r + .6806995451f * g + .1073969566f * b)
        val s = cbrt(.0883024619f * r + .2817188376f * g + .6299787005f * b)
        return floatArrayOf(
            .2104542553f * l + .7936177850f * m - .0040720468f * s,
            1.9779984951f * l - 2.4285922050f * m + .4505937099f * s,
            .0259040371f * l + .7827717662f * m - .8086757660f * s,
        )
    }
}
