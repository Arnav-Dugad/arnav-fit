package com.arnavdugad.fit.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The two ends of a person's Ribbon. The only saturated colours on screen. */
data class RibbonColors(val start: Color, val end: Color)

val LocalRibbon = staticCompositionLocalOf { RibbonColors(Color(0xFF00C6A7), Color(0xFF8FE36B)) }

// Working neutrals for the foundations build. Phase 1 replaces these with the OKLCH token set.
private val Dark = darkColorScheme(
    primary = Color(0xFFE9F0F7),
    onPrimary = Color(0xFF0B1118),
    background = Color(0xFF0A0F16),
    onBackground = Color(0xFFE9F0F7),
    surface = Color(0xFF0A0F16),
    onSurface = Color(0xFFE9F0F7),
    onSurfaceVariant = Color(0xFF9DACBC),
    surfaceContainer = Color(0xFF131B25),
    surfaceContainerHigh = Color(0xFF1C2632),
    outlineVariant = Color(0xFF2A3645),
    error = Color(0xFFFFB4A9),
)
private val Light = lightColorScheme(
    primary = Color(0xFF101923),
    onPrimary = Color(0xFFF6F9FC),
    background = Color(0xFFF3F6FA),
    onBackground = Color(0xFF101923),
    surface = Color(0xFFF3F6FA),
    onSurface = Color(0xFF101923),
    onSurfaceVariant = Color(0xFF526172),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE6ECF3),
    outlineVariant = Color(0xFFD5DEE8),
    error = Color(0xFFB3261E),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FitTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val ribbon = if (dark) RibbonColors(Color(0xFF00C6A7), Color(0xFF8FE36B)) else RibbonColors(Color(0xFF009E8A), Color(0xFF5DB52F))
    CompositionLocalProvider(LocalRibbon provides ribbon) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) Dark else Light,
            motionScheme = MotionScheme.expressive(),
            typography = FitTypography,
            content = content,
        )
    }
}
