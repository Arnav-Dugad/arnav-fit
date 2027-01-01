package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/** Where things can travel from one screen to the next. Empty outside navigation, such as in the gallery. */
@OptIn(ExperimentalSharedTransitionApi::class)
class MorphScope(internal val shared: SharedTransitionScope, internal val visible: AnimatedVisibilityScope)

val LocalMorph = staticCompositionLocalOf<MorphScope?> { null }

/** The same [key] on two screens becomes one container that grows from one place into the other. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.morph(key: String, shape: Shape): Modifier {
    val scope = LocalMorph.current ?: return this
    if (LocalReduceMotion.current) return this
    return with(scope.shared) {
        this@morph.sharedBounds(
            rememberSharedContentState(key), scope.visible,
            boundsTransform = { _, _ -> FitMotion.fluid() },
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}
