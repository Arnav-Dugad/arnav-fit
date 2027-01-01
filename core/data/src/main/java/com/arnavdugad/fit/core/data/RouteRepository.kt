package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.database.FixEntity
import com.arnavdugad.fit.core.database.RecordingDao
import com.arnavdugad.fit.core.database.SampleEntity
import com.arnavdugad.fit.core.model.Fix
import com.arnavdugad.fit.core.model.route.Climb
import com.arnavdugad.fit.core.model.route.Live
import com.arnavdugad.fit.core.model.route.LiveRoute
import com.arnavdugad.fit.core.model.route.Pressure
import com.arnavdugad.fit.core.model.route.Route
import com.arnavdugad.fit.core.model.route.Sport
import com.arnavdugad.fit.core.model.route.StepCount
import com.arnavdugad.fit.core.model.route.buildRoute
import com.arnavdugad.fit.core.model.route.climb
import com.arnavdugad.fit.core.model.route.heights
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

/** A recording, measured. It is worked out from the raw points each time, so a better engine also improves old routes. */
data class Recorded(
    val id: Long,
    val sport: Sport,
    val startedAt: Instant,
    val finished: Boolean,
    val route: Route,
    val climb: Climb,
    val barometer: Boolean,
    /** Null when the phone could not count steps. */
    val steps: Int?,
)

data class LiveRecording(val id: Long, val sport: Sport, val now: Live)

class RouteRepository @Inject constructor(private val dao: RecordingDao) {
    suspend fun recorded(id: Long): Recorded? = withContext(Dispatchers.Default) {
        val recording = dao.find(id) ?: return@withContext null
        val sport = Sport.of(recording.sport)
        val steps = dao.samples(id, SampleEntity.STEPS).map { StepCount(it.elapsedMs, it.value.toInt()) }
        val (fixes, barometer) = heights(
            dao.fixes(id).map(FixEntity::toFix),
            dao.samples(id, SampleEntity.PRESSURE).map { Pressure(it.elapsedMs, it.value) },
        )
        val route = buildRoute(fixes, sport.movement, if (sport.onFoot) steps else emptyList())
        Recorded(
            id, sport, Instant.ofEpochMilli(recording.startedAtMs), recording.endedElapsedMs != null,
            route, climb(route.points, barometer), barometer,
            steps = if (steps.isEmpty()) null else steps.last().steps - steps.first().steps,
        )
    }

    /**
     * The open recording while it happens, or null. It starts from the saved points, so a killed app
     * comes back to the same numbers.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun live(): Flow<LiveRecording?> = dao.latest()
        .map { recording -> recording?.takeIf { it.endedElapsedMs == null }?.let { it.id to Sport.of(it.sport) } }
        .distinctUntilChanged()
        .flatMapLatest { open -> if (open == null) flowOf(null) else live(open.first, open.second) }
        .flowOn(Dispatchers.Default)

    private fun live(id: Long, sport: Sport): Flow<LiveRecording> = flow {
        val route = LiveRoute(sport.movement)
        var until = Long.MIN_VALUE
        dao.fixCount(id).conflate().collect {
            val fresh = dao.fixesAfter(id, until)
            fresh.forEach { route.add(it.toFix()) }
            until = fresh.lastOrNull()?.elapsedMs ?: until
            emit(LiveRecording(id, sport, route.state))
        }
    }.distinctUntilChanged()
}

private fun FixEntity.toFix() = Fix(elapsedMs, latitude, longitude, accuracyM, screenOff, altitudeM, speedMps)
