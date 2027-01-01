package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext

private object FullSpeed : MotionDurationScale {
    override val scaleFactor = 1f
}

/**
 * Runs a fade even when Android's animations are removed. Only for opacity: with animations off,
 * things may fade but must not move.
 */
internal suspend fun fading(block: suspend () -> Unit) = withContext(FullSpeed) { block() }

internal val Fade = spring<Float>(dampingRatio = 1f, stiffness = 420f)

/** Changes between screens of equal standing, and keeps each one's scroll position. */
@Composable
fun <T : Any> ScreenFade(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val kept = rememberSaveableStateHolder()
    val reduce = LocalReduceMotion.current
    Box(modifier) {
        key(target) {
            val shown = remember { Animatable(0f) }
            LaunchedEffect(Unit) { fading { shown.animateTo(1f, Fade) } }
            Box(
                Modifier.graphicsLayer {
                    alpha = shown.value.coerceIn(0f, 1f)
                    if (!reduce) translationY = (1f - shown.value) * 14.dp.toPx()
                },
            ) { kept.SaveableStateProvider(target) { content(target) } }
        }
    }
}
