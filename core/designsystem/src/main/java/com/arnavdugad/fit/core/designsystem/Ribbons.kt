package com.arnavdugad.fit.core.designsystem

import androidx.compose.ui.graphics.Color

/** The two ends of a person's Ribbon. The only saturated colours on screen. */
data class RibbonColors(val start: Color, val end: Color)

/**
 * The twelve Ribbons. They were searched for, not picked by eye: RibbonsTest checks that any two
 * stay apart in both themes, also for the three kinds of colour blindness. Names are never shown
 * as the only difference between people; initials are always there too.
 */
enum class RibbonKind(private val dark: Pair<Oklch, Oklch>, private val light: Pair<Oklch, Oklch>) {
    Mint(
        Oklch(0.888f, 0.16f, 181f) to Oklch(0.72f, 0.198f, 140f),
        Oklch(0.6f, 0.115f, 178f) to Oklch(0.5f, 0.16f, 140f),
    ),
    Lime(
        Oklch(0.74f, 0.18f, 126f) to Oklch(0.92f, 0.19f, 109f),
        Oklch(0.5f, 0.13f, 131f) to Oklch(0.6f, 0.15f, 117f),
    ),
    Sun(
        Oklch(0.906f, 0.172f, 101f) to Oklch(0.86f, 0.15f, 78f),
        Oklch(0.64f, 0.132f, 98f) to Oklch(0.63f, 0.135f, 72f),
    ),
    Ember(
        Oklch(0.78f, 0.16f, 68f) to Oklch(0.67f, 0.213f, 30f),
        Oklch(0.58f, 0.15f, 52f) to Oklch(0.49f, 0.2f, 28f),
    ),
    Coral(
        Oklch(0.722f, 0.169f, 29f) to Oklch(0.9f, 0.06f, 350f),
        Oklch(0.56f, 0.2f, 27f) to Oklch(0.64f, 0.24f, 355f),
    ),
    Rose(
        Oklch(0.9f, 0.06f, 351f) to Oklch(0.66f, 0.2f, 333f),
        Oklch(0.64f, 0.23f, 351f) to Oklch(0.48f, 0.19f, 333f),
    ),
    Orchid(
        Oklch(0.678f, 0.17f, 340f) to Oklch(0.66f, 0.17f, 300f),
        Oklch(0.483f, 0.17f, 340f) to Oklch(0.47f, 0.17f, 300f),
    ),
    Violet(
        Oklch(0.833f, 0.1f, 304f) to Oklch(0.76f, 0.118f, 262f),
        Oklch(0.597f, 0.245f, 304f) to Oklch(0.543f, 0.248f, 262f),
    ),
    Cobalt(
        Oklch(0.66f, 0.18f, 264f) to Oklch(0.705f, 0.149f, 235f),
        Oklch(0.47f, 0.27f, 264f) to Oklch(0.503f, 0.104f, 235f),
    ),
    Sky(
        Oklch(0.66f, 0.133f, 232f) to Oklch(0.896f, 0.067f, 222f),
        Oklch(0.47f, 0.093f, 232f) to Oklch(0.635f, 0.117f, 222f),
    ),
    Lagoon(
        Oklch(0.896f, 0.087f, 212f) to Oklch(0.865f, 0.152f, 185f),
        Oklch(0.635f, 0.112f, 212f) to Oklch(0.62f, 0.107f, 185f),
    ),
    Pearl(
        Oklch(0.95f, 0.01f, 250f) to Oklch(0.74f, 0.02f, 76f),
        Oklch(0.58f, 0.01f, 250f) to Oklch(0.42f, 0.02f, 76f),
    ),
    ;

    fun colors(isDark: Boolean, wide: Boolean = false): RibbonColors {
        val (start, end) = if (isDark) dark else light
        return RibbonColors(start.color(wide), end.color(wide))
    }
}
