package com.arnavdugad.fit.core.designsystem

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Frosted glass over whatever [behind] draws. Only for things that float: the bar, map controls,
 * sheets and the run panel. Never for cards in a list, and never more than three on screen.
 */
@Composable
fun Modifier.glass(behind: HazeState, shape: Shape): Modifier {
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val dark = LocalDark.current
    val style = remember(surface) {
        HazeBlurStyle {
            blurRadius(28.dp)
            backgroundColor(surface)
            colorEffects(listOf(HazeColorEffect.tint(surface.copy(alpha = 0.62f))))
        }
    }
    val line = MaterialTheme.colorScheme.outlineVariant
    // Light catches the top edge. Over white cards the lower edge has to be darker than the glass.
    val edge = remember(dark, line) {
        Brush.verticalGradient(if (dark) listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f)) else listOf(line.copy(alpha = 0.5f), line))
    }
    return this.clip(shape).hazeBlur(HazeInput.Sources(behind), style).border(1.dp, edge, shape)
}
