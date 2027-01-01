package com.arnavdugad.fit.core.designsystem

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalRibbon = staticCompositionLocalOf { RibbonKind.Mint.colors(isDark = true) }
val LocalDark = staticCompositionLocalOf { true }

/** True when the person asked Android to remove animations. Movement then becomes a cross-fade. */
val LocalReduceMotion = staticCompositionLocalOf { false }

private const val INK = 255f

internal val Dark: ColorScheme = darkColorScheme(
    primary = Oklch(0.955f, 0.010f, INK).color(),
    onPrimary = Oklch(0.170f, 0.018f, INK).color(),
    background = Oklch(0.160f, 0.018f, INK).color(),
    onBackground = Oklch(0.955f, 0.010f, INK).color(),
    surface = Oklch(0.160f, 0.018f, INK).color(),
    onSurface = Oklch(0.955f, 0.010f, INK).color(),
    onSurfaceVariant = Oklch(0.735f, 0.026f, INK).color(),
    surfaceContainer = Oklch(0.212f, 0.021f, INK).color(),
    surfaceContainerHigh = Oklch(0.268f, 0.024f, INK).color(),
    outlineVariant = Oklch(0.330f, 0.027f, INK).color(),
    error = Oklch(0.800f, 0.110f, 25f).color(),
)
internal val Light: ColorScheme = lightColorScheme(
    primary = Oklch(0.215f, 0.022f, INK).color(),
    onPrimary = Oklch(0.985f, 0.004f, INK).color(),
    background = Oklch(0.970f, 0.006f, INK).color(),
    onBackground = Oklch(0.215f, 0.022f, INK).color(),
    surface = Oklch(0.970f, 0.006f, INK).color(),
    onSurface = Oklch(0.215f, 0.022f, INK).color(),
    onSurfaceVariant = Oklch(0.480f, 0.030f, INK).color(),
    surfaceContainer = Oklch(1f, 0f, INK).color(),
    surfaceContainerHigh = Oklch(0.935f, 0.010f, INK).color(),
    outlineVariant = Oklch(0.890f, 0.014f, INK).color(),
    error = Oklch(0.520f, 0.190f, 27f).color(),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FitTheme(
    dark: Boolean = isSystemInDarkTheme(),
    ribbon: RibbonKind = RibbonKind.Mint,
    wide: Boolean = false,
    reduceMotion: Boolean = animationsRemoved(),
    content: @Composable () -> Unit,
) {
    val colors = remember(dark, ribbon, wide) { ribbon.colors(dark, wide) }
    CompositionLocalProvider(LocalRibbon provides colors, LocalDark provides dark, LocalReduceMotion provides reduceMotion) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) Dark else Light,
            motionScheme = FitMotion,
            typography = FitTypography,
            content = content,
        )
    }
}

@Composable
private fun animationsRemoved(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun read() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var removed by remember { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val watcher = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                removed = read()
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, watcher)
        onDispose { resolver.unregisterContentObserver(watcher) }
    }
    return removed
}
