package com.arnavdugad.fit.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arnavdugad.fit.core.designsystem.FitIcons
import com.arnavdugad.fit.core.designsystem.GlassSheet
import com.arnavdugad.fit.core.designsystem.MainButton
import com.arnavdugad.fit.core.designsystem.MetricStyle
import com.arnavdugad.fit.core.designsystem.MetricText
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.RoundButton
import com.arnavdugad.fit.core.designsystem.SoftButton
import com.arnavdugad.fit.core.designsystem.SolidCard
import com.arnavdugad.fit.core.model.Metric
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

@Composable
internal fun GoalCard(model: TodayModel, text: MetricText, onChange: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val goal = state?.today?.goal ?: return
    SolidCard {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Quiet(stringResource(R.string.goal))
                RollingNumber(text.amount(Metric.Steps, goal.amount).number, style = MetricStyle, color = MaterialTheme.colorScheme.onSurface)
                Quiet(stringResource(if (goal.chosen) R.string.goal_chosen else R.string.goal_suggested))
            }
            SoftButton(stringResource(R.string.goal_change), onChange)
        }
    }
}

/** More and less in steps of 500. It is saved on the way out, so there is nothing to confirm. */
@Composable
internal fun GoalSheet(open: Boolean, onClose: () -> Unit, model: TodayModel, text: MetricText, behind: HazeState) {
    val state by model.state.collectAsStateWithLifecycle()
    val now = state?.today?.goal?.amount ?: return
    val scope = rememberCoroutineScope()
    var goal by remember(open) { mutableDoubleStateOf(now) }
    fun close() {
        if (goal != now) scope.launch { model.settings.goal(Metric.Steps, goal) }
        onClose()
    }
    GlassSheet(open, ::close, stringResource(R.string.goal), behind) {
        Text(stringResource(R.string.goal), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            RoundButton(FitIcons.Minus, stringResource(R.string.goal_less), { goal -= Metric.Steps.goalStep }, enabled = goal > LEAST)
            RollingNumber(
                text.amount(Metric.Steps, goal).number, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                MaterialTheme.typography.headlineLarge.merge(MetricStyle), MaterialTheme.colorScheme.onSurface,
            )
            RoundButton(FitIcons.Plus, stringResource(R.string.goal_more), { goal += Metric.Steps.goalStep }, enabled = goal < MOST)
        }
        Quiet(stringResource(R.string.goal_why))
        MainButton(stringResource(R.string.goal_done), ::close)
    }
}

private const val LEAST = 1_000.0
private const val MOST = 50_000.0
