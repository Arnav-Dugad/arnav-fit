package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A short list that is put in order by hand: hold an item and drag it. The others make room. With
 * TalkBack, each item has the actions "move up" and "move down" instead: [item] puts the modifier it
 * gets on the part that can be tapped.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun <T : Any> Reorder(items: List<T>, onOrder: (List<T>) -> Unit, gap: Dp, modifier: Modifier = Modifier, item: @Composable (T, Modifier) -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val space = with(LocalDensity.current) { gap.toPx() }
    val hand = remember(scope, haptics) { Hand<T>(scope, haptics) }
    hand.space = space
    val saved by rememberUpdatedState(items)
    val save by rememberUpdatedState(onOrder)
    val order = hand.moving ?: items
    val (up, down) = stringResource(R.string.move_up) to stringResource(R.string.move_down)
    LookaheadScope {
        Column(modifier, Arrangement.spacedBy(gap)) {
            order.forEachIndexed { i, one ->
                key(one) {
                    val mine = hand.held == one
                    Box(
                        Modifier
                            .zIndex(if (mine) 1f else 0f)
                            .then(if (mine) Modifier else Modifier.animateBounds(this@LookaheadScope, boundsTransform = { _, _ -> FitMotion.fluid() }))
                            .onSizeChanged { hand.heights[one] = it.height }
                            .pointerInput(one) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { hand.take(one, saved) },
                                    onDragEnd = { hand.drop(saved, save) },
                                    onDragCancel = { hand.drop(saved, save) },
                                ) { change, amount ->
                                    change.consume()
                                    hand.drag(amount.y)
                                }
                            }
                            .graphicsLayer {
                                if (mine) translationY = hand.shift.value
                                scaleX = if (mine) 1.02f else 1f
                                scaleY = scaleX
                            },
                    ) {
                        item(
                            one,
                            Modifier.semantics {
                                customActions = listOfNotNull(
                                    if (i > 0) CustomAccessibilityAction(up) { save(items.swapped(i, i - 1)); true } else null,
                                    if (i < items.lastIndex) CustomAccessibilityAction(down) { save(items.swapped(i, i + 1)); true } else null,
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

/** What the finger holds. While it is down its own order counts, and the saved one follows when it lifts. */
private class Hand<T : Any>(private val scope: CoroutineScope, private val haptics: Haptics) {
    var moving by mutableStateOf<List<T>?>(null)
        private set
    var held by mutableStateOf<T?>(null)
        private set
    val shift = Animatable(0f)
    val heights = mutableStateMapOf<T, Int>()
    var space = 0f

    fun take(one: T, order: List<T>) {
        moving = order
        held = one
        haptics.settle()
    }

    fun drag(by: Float) {
        val now = moving ?: return
        val at = now.indexOf(held)
        var offset = shift.value + by
        val to = if (offset > 0) at + 1 else at - 1
        val next = now.getOrNull(to)
        val step = (heights[next] ?: 0) + space
        if (next != null && abs(offset) > step / 2) {
            moving = now.toMutableList().apply { add(to, removeAt(at)) }
            offset -= if (offset > 0) step else -step
            haptics.tick()
        }
        scope.launch { shift.snapTo(offset) }
    }

    fun drop(saved: List<T>, save: (List<T>) -> Unit) {
        moving?.let { if (it != saved) save(it) }
        haptics.settle()
        scope.launch {
            shift.animateTo(0f, FitMotion.snappy())
            held = null
            moving = null
        }
    }
}

private fun <T> List<T>.swapped(from: Int, to: Int) = toMutableList().apply { add(to, removeAt(from)) }
