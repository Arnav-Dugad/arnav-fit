package com.arnavdugad.fit.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** "Ravi Kumar" becomes RK, "Mia" becomes M. Works by letter, so it is right in any script. */
fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    .let { parts -> if (parts.size > 1) listOf(parts.first(), parts.last()) else parts }
    .joinToString("") { String(Character.toChars(it.codePointAt(0))) }
    .uppercase()

/** A person, made from their Ribbon. The name is always beside it, so it is silent to TalkBack. */
@Composable
fun Avatar(name: String, ribbon: RibbonColors, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val letters = remember(name) { initials(name) }
    // Sized from the circle, not the font scale, so letters always fit inside.
    val text = with(LocalDensity.current) { (size * 0.38f).toSp() }
    Box(
        modifier.size(size).clip(CircleShape).background(Brush.linearGradient(listOf(ribbon.start, ribbon.end))).clearAndSetSemantics {},
        Alignment.Center,
    ) { Text(letters, color = onRibbon(LocalDark.current), style = InitialStyle.copy(fontSize = text, lineHeight = text)) }
}
