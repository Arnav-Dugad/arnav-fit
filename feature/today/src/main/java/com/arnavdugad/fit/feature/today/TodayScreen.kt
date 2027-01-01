package com.arnavdugad.fit.feature.today

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.arnavdugad.fit.core.data.Refresh
import com.arnavdugad.fit.core.designsystem.BarSpace
import com.arnavdugad.fit.core.designsystem.CardShape
import com.arnavdugad.fit.core.designsystem.EmptyState
import com.arnavdugad.fit.core.designsystem.FitMotion
import com.arnavdugad.fit.core.designsystem.MetricCard
import com.arnavdugad.fit.core.designsystem.MetricText
import com.arnavdugad.fit.core.designsystem.Notice
import com.arnavdugad.fit.core.designsystem.Quiet
import com.arnavdugad.fit.core.designsystem.RaceTrack
import com.arnavdugad.fit.core.designsystem.RankList
import com.arnavdugad.fit.core.designsystem.Reorder
import com.arnavdugad.fit.core.designsystem.RollingNumber
import com.arnavdugad.fit.core.designsystem.Standing
import com.arnavdugad.fit.core.designsystem.StatusVeil
import com.arnavdugad.fit.core.designsystem.StringRefresh
import com.arnavdugad.fit.core.designsystem.morph
import com.arnavdugad.fit.core.designsystem.usesMiles
import com.arnavdugad.fit.core.health.DailyReader
import com.arnavdugad.fit.core.model.Chase
import com.arnavdugad.fit.core.model.Metric
import com.arnavdugad.fit.core.model.MetricNow
import com.arnavdugad.fit.core.model.Today
import com.arnavdugad.fit.core.model.chase
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

private const val ME = 0
private const val STEPS_PER_MINUTE = 105
private val WIDE = 840.dp

@Composable
fun TodayScreen(model: TodayModel, scroll: ScrollState, onMetric: (Metric) -> Unit, notice: @Composable () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { model.watch() } }
    val allow = rememberAllow(model::refresh)
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.TopCenter) {
        StringRefresh(model.refreshing, model::refresh) {
            val now = state
            if (now != null) {
                BoxWithConstraints(Modifier.fillMaxSize(), Alignment.TopCenter) {
                    val wide = maxWidth >= WIDE
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = BarSpace),
                        Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.widthIn(max = 640.dp)) { notice() }
                        Content(now, model, wide, allow, onMetric)
                    }
                }
            }
        }
        StatusVeil()
    }
}

@Composable
private fun ColumnScope.Content(state: TodayState, model: TodayModel, wide: Boolean, allow: () -> Unit, onMetric: (Metric) -> Unit) {
    val today = state.today
    val resources = LocalResources.current
    val text = remember(resources, state.choices.miles) { MetricText(resources, usesMiles(state.choices.miles)) }
    val cards: @Composable ColumnScope.() -> Unit = { Cards(state, text, model::order, onMetric) }
    if (today.metrics.isEmpty()) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), Arrangement.spacedBy(16.dp)) { Nothing(model.access, allow, model::refresh) }
    } else if (wide) {
        Row(Modifier.widthIn(max = 1_200.dp), Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) { Race(today, text) }
            Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                Problem(model.access, allow, model::refresh)
                cards()
            }
        }
    } else {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
            Problem(model.access, allow, model::refresh)
            Race(today, text)
            cards()
        }
    }
}

/** There are numbers, but they may be old. */
@Composable
private fun Problem(access: Refresh?, allow: () -> Unit, retry: () -> Unit) = when (access) {
    Refresh.NotAllowed -> Notice(stringResource(R.string.today_lost_access), action = stringResource(R.string.today_allow), onAction = allow)
    Refresh.Failed -> Notice(stringResource(R.string.today_failed), action = stringResource(R.string.today_retry), onAction = retry)
    else -> Unit
}

/** No numbers at all, for four different reasons. */
@Composable
private fun Nothing(access: Refresh?, allow: () -> Unit, retry: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Text(stringResource(R.string.today), Modifier.padding(start = 4.dp).semantics { heading() }, ink, style = MaterialTheme.typography.headlineLarge)
    when (access) {
        null -> Unit
        Refresh.Missing -> Quiet(stringResource(R.string.today_missing), Modifier.padding(horizontal = 4.dp))
        Refresh.NotAllowed -> EmptyState(stringResource(R.string.today_why), stringResource(R.string.today_allow), allow)
        Refresh.Failed -> EmptyState(stringResource(R.string.today_failed_empty), stringResource(R.string.today_retry), retry)
        Refresh.Done -> EmptyState(stringResource(R.string.today_empty), stringResource(R.string.today_look_again), retry)
    }
}

@Composable
private fun Race(today: Today, text: MetricText) {
    val time = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val track = today.track
    var scrubbing by remember { mutableStateOf(false) }
    var before by remember { mutableStateOf(track) }
    // New steps do not jump in. You run on from the place where you just were.
    LaunchedEffect(track) {
        val isResting = !scrubbing && !time.isRunning && time.value > 0f
        if (before !== track && isResting) {
            val place = before.day.place(ME, 1f) * before.finish / track.finish
            time.snapTo(track.day.arrival(ME, place.toFloat()).coerceIn(0f, 1f))
        }
        before = track
        if (!scrubbing) time.animateTo(1f, FitMotion.fluid())
    }
    val at by remember(track) { derivedStateOf { time.value.coerceIn(0f, 1f) } }
    val racers = racers(track.rivals, today.date)
    val order = track.day.order(at)
    val clock = clock((at * track.now).roundToInt())
    val mine = text.amount(Metric.Steps, track.amount(ME, at))
    Column(Modifier.padding(start = 4.dp).semantics(mergeDescendants = true) {}) {
        Quiet(if (scrubbing) stringResource(R.string.today_at, clock) else stringResource(R.string.today))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RollingNumber(mine.number, Modifier.alignByBaseline(), color = MaterialTheme.colorScheme.onBackground)
            Quiet(mine.unit, Modifier.alignByBaseline())
        }
    }
    val rank = stringResource(R.string.track_summary, track.day.rank(ME, 1f) + 1, racers.size)
    RaceTrack(
        track.day, racers, ME, { time.value.coerceIn(0f, 1f) },
        summary = if (racers.size == 1) stringResource(R.string.track_alone) else rank,
        onScrub = { to ->
            scrubbing = to != null
            scope.launch { if (to == null) time.animateTo(1f, FitMotion.fluid()) else time.snapTo(to) }
        },
        modifier = Modifier.fillMaxWidth().height(300.dp),
    )
    Catch(track.chase(at), text, today)
    if (racers.size > 1) {
        RankList(order.map { Standing(it, racers[it], text.amount(Metric.Steps, track.amount(it, at)).number, it == ME) })
    }
}

/** One line naming the next one to catch, and what it takes. */
@Composable
private fun Catch(chase: Chase, text: MetricText, today: Today) = Column(Modifier.padding(horizontal = 4.dp), Arrangement.spacedBy(2.dp)) {
    val style = MaterialTheme.typography.titleLarge
    val ink = MaterialTheme.colorScheme.onBackground
    when (chase) {
        is Chase.Behind -> {
            val gap = ceil(chase.gap).coerceAtLeast(1.0)
            val minutes = ceil(gap / STEPS_PER_MINUTE).toInt()
            Text(stringResource(R.string.catch_behind, text.amount(Metric.Steps, gap).toString(), rivalInText(chase.rival, today.date)), color = ink, style = style)
            Quiet(pluralStringResource(R.plurals.catch_walk, minutes, minutes))
        }
        is Chase.Leading -> {
            Text(stringResource(R.string.catch_leading), color = ink, style = style)
            Quiet(stringResource(R.string.catch_lead, text.amount(Metric.Steps, chase.lead).toString(), rivalInText(chase.rival, today.date)))
        }
        Chase.Alone -> {
            Text(stringResource(R.string.catch_alone), color = ink, style = style)
            Quiet(stringResource(R.string.catch_alone_hint))
        }
    }
}

@Composable
private fun Cards(state: TodayState, text: MetricText, onOrder: (List<Metric>) -> Unit, onMetric: (Metric) -> Unit) {
    val now = state.today.metrics.associateBy(MetricNow::metric)
    val shown = state.choices.order.filter(now::containsKey)
    Reorder(
        shown,
        // Metrics without data keep a place too, so they return to the end and not to the middle.
        { onOrder(it + (state.choices.order - it.toSet())) },
        gap = 12.dp,
    ) { metric, modifier ->
        val value = now.getValue(metric)
        // Your steps are the big number above, so their card is about the goal.
        val goal = state.today.goal.amount.takeIf { metric == Metric.Steps }
        val amount = text.amount(metric, goal ?: value.total)
        MetricCard(
            if (goal != null) stringResource(R.string.goal) else text.name(metric), amount.number, amount.unit,
            progress = ((if (goal != null) value.total / goal else value.share) ?: 0.0).toFloat().coerceAtMost(1f),
            modifier = modifier.morph("metric-${metric.id}", CardShape),
            note = if (goal != null) goalNote(goal - value.total, state.today.streak.days, text) else trendNote(value.trend),
        ) { onMetric(metric) }
    }
}

@Composable
private fun goalNote(left: Double, days: Int, text: MetricText): String {
    val goal = if (left <= 0) stringResource(R.string.card_reached) else stringResource(R.string.card_left, text.amount(Metric.Steps, left).number)
    return if (days < 2) goal else stringResource(R.string.card_two, goal, pluralStringResource(R.plurals.streak, days, days))
}

@Composable
private fun trendNote(trend: Double?): String? {
    val percent = ((trend ?: return null) * 100).roundToInt()
    return when {
        percent == 0 -> stringResource(R.string.trend_same)
        percent > 0 -> stringResource(R.string.trend_more, abs(percent))
        else -> stringResource(R.string.trend_less, abs(percent))
    }
}

/**
 * Asks for every metric at once. Android stops asking after the second no, without a word, so a
 * request that returns with nothing opens Health Connect's own page.
 */
@Composable
fun rememberAllow(onDone: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        refused = DailyReader.permission(Metric.Steps) !in granted
        onDone()
    }
    return { if (refused) context.startActivity(HealthConnectClient.getHealthConnectManageDataIntent(context)) else ask.launch(DailyReader.permissions) }
}
