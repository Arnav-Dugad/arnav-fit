package com.arnavdugad.fit.core.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** A line in a ranking. [id] stays the same when the person moves. */
data class Standing(val id: Int, val racer: Racer, val score: String, val mine: Boolean)

/** [standings] in order, best first. When the order changes, rows spring past each other. */
@Composable
fun RankList(standings: List<Standing>, modifier: Modifier = Modifier) {
    val row = 60.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Box(modifier.fillMaxWidth().height(row * standings.size)) {
        standings.sortedBy { it.id }.forEach { standing ->
            key(standing.id) {
                val rank = standings.indexOf(standing)
                val y by animateDpAsState(row * rank, FitMotion.playful(), label = "rank")
                // You rise a little above the rest while you move.
                val lift by animateFloatAsState(if (standing.mine && y != row * rank) 1.03f else 1f, FitMotion.snappy(), label = "lift")
                RankRow(standing, rank, Modifier.offset(y = y).height(row).zIndex(if (standing.mine) 1f else 0f).scale(lift))
            }
        }
    }
}

@Composable
private fun RankRow(standing: Standing, rank: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(Squircle(20.dp))
            .then(if (standing.mine) Modifier.background(colors.surfaceContainerHigh) else Modifier)
            .padding(horizontal = 12.dp)
            .semantics(mergeDescendants = true) { collectionItemInfo = CollectionItemInfo(rank, 1, 0, 1) },
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        RollingNumber("${rank + 1}", Modifier.width(24.dp), style = RankStyle, color = if (standing.mine) colors.onSurface else colors.onSurfaceVariant)
        Avatar(standing.racer.name, standing.racer.ribbon, size = 36.dp, mark = standing.racer.mark)
        Text(
            standing.racer.name, Modifier.weight(1f), colors.onSurface,
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        RollingNumber(standing.score, style = RankStyle, color = colors.onSurface)
    }
}
