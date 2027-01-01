package com.arnavdugad.fit.core.designsystem

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val THROW = 900f

/**
 * A glass sheet that can be grabbed, thrown away or pushed down with the back gesture. It keeps the
 * speed of the finger, and can be caught again while it is still moving.
 */
@Composable
fun GlassSheet(open: Boolean, onClose: () -> Unit, title: String, behind: HazeState, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    var present by remember { mutableStateOf(open) }
    if (open) present = true
    if (!present) return
    val scope = rememberCoroutineScope()
    // 0 is open, 1 is fully below the edge.
    val down = remember { Animatable(1f) }
    var height by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(open) {
        down.animateTo(if (open) 0f else 1f, FitMotion.fluid())
        if (!open) present = false
    }
    PredictiveBackHandler(open) { back ->
        try {
            back.collect { down.snapTo(it.progress * 0.22f) }
            onClose()
        } catch (e: CancellationException) {
            scope.launch { down.animateTo(0f, FitMotion.snappy()) }
            throw e
        }
    }
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black, alpha = 0.42f * (1f - down.value).coerceIn(0f, 1f)) }
                .clickable(remember { MutableInteractionSource() }, null, onClickLabel = stringResource(R.string.close), onClick = onClose),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset(0, (down.value * height).roundToInt().coerceAtLeast(0)) }
                .onSizeChanged { height = it.height.toFloat() }
                .navigationBarsPadding()
                .padding(10.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .glass(behind, Squircle(40.dp))
                .semantics { paneTitle = title }
                .draggable(
                    rememberDraggableState { scope.launch { down.snapTo((down.value + it / height).coerceAtLeast(0f)) } },
                    Orientation.Vertical,
                    onDragStopped = { speed ->
                        if (speed > THROW || (down.value > 0.35f && speed > -THROW)) onClose() else down.animateTo(0f, FitMotion.fluid(), speed / height)
                    },
                )
                .padding(start = 22.dp, end = 22.dp, bottom = 22.dp, top = 12.dp),
            Arrangement.spacedBy(14.dp),
        ) {
            val handle = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(handle))
            content()
        }
    }
}
