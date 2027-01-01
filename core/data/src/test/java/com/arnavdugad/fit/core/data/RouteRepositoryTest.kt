package com.arnavdugad.fit.core.data

import com.arnavdugad.fit.core.database.FixEntity
import com.arnavdugad.fit.core.database.RecordingDao
import com.arnavdugad.fit.core.database.RecordingEntity
import com.arnavdugad.fit.core.database.SampleEntity
import com.arnavdugad.fit.core.model.route.Sport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val METRES_PER_DEGREE = 111_195.08

class RouteRepositoryTest {
    private val dao = FakeRecordings()
    private val routes = RouteRepository(dao)

    /** Straight north at 3 m/s, with 2.5 steps a second and a climb of 30 m. */
    private suspend fun run(id: Long, seconds: IntRange) {
        dao.add(
            seconds.map {
                FixEntity(id, it * 1_000L, 48.0 + it * 3 / METRES_PER_DEGREE, 10.0, 4f, null, 3f, mock = false, screenOff = true)
            },
        )
        seconds.filter { it % 5 == 0 }.forEach {
            dao.add(SampleEntity(id, SampleEntity.STEPS, it * 1_000L, 50_000 + it * 2.5))
            dao.add(SampleEntity(id, SampleEntity.PRESSURE, it * 1_000L, 915.0 - it * 3.27 / 600))
        }
    }

    private suspend fun start(sport: Sport) = dao.start(RecordingEntity(0, 1_800_000_000_000, 0, 1, 80, sport = sport.id))

    @Test
    fun `a recording is measured with everything the phone saved`() = runTest {
        val id = start(Sport.Run)
        run(id, 0..300)
        run(id, 400..600) // 100 seconds without GPS.
        dao.finish(id, 600_000, 78)
        val recorded = routes.recorded(id)!!
        assertEquals(Sport.Run, recorded.sport)
        assertTrue(recorded.finished)
        assertEquals(1_800.0, recorded.route.distanceM, 18.0)
        assertEquals(300.0, recorded.route.bridgedM, 15.0)
        assertEquals(1_500, recorded.steps)
        assertTrue(recorded.barometer)
        assertEquals(30.0, recorded.climb.upM, 2.0)
    }

    @Test
    fun `an old recording without sensors still works`() = runTest {
        val id = start(Sport.Walk)
        val recorded = routes.recorded(id)!!
        assertEquals(0.0, recorded.route.distanceM, 0.0)
        assertNull(recorded.steps)
        assertFalse(recorded.barometer)
        assertNull(routes.recorded(99))
    }

    @Test
    fun `live numbers are the same after the app was killed`() = runTest {
        assertNull(routes.live().first())
        val id = start(Sport.Run)
        run(id, 0..200)
        val before = routes.live().first { it != null && it.now.distanceM > 0 }!!
        assertEquals(600.0, before.now.distanceM, 12.0)
        // A new repository knows nothing but what is stored, like a new process.
        assertEquals(before, RouteRepository(dao).live().first { it != null && it.now.distanceM > 0 })
        run(id, 201..300)
        assertEquals(900.0, routes.live().first { it != null && it.now.distanceM > 0 }!!.now.distanceM, 18.0)
        dao.finish(id, 300_000, 79)
        assertNull(routes.live().first())
    }
}

private class FakeRecordings : RecordingDao {
    private val recordings = MutableStateFlow(emptyList<RecordingEntity>())
    private val fixes = MutableStateFlow(emptyList<FixEntity>())
    private val samples = mutableListOf<SampleEntity>()

    private fun change(id: Long, edit: (RecordingEntity) -> RecordingEntity) {
        recordings.value = recordings.value.map { if (it.id == id) edit(it) else it }
    }

    override suspend fun start(recording: RecordingEntity): Long {
        val id = recordings.value.size + 1L
        recordings.value += recording.copy(id = id)
        return id
    }

    override suspend fun add(fixes: List<FixEntity>) {
        this.fixes.value += fixes
    }

    override suspend fun add(sample: SampleEntity) {
        samples += sample
    }

    override suspend fun samples(id: Long, kind: String) = samples.filter { it.recordingId == id && it.kind == kind }
    override suspend fun finish(id: Long, elapsedMs: Long, battery: Int) = change(id) { it.copy(endedElapsedMs = elapsedMs, endBatteryPercent = battery) }
    override suspend fun countRestart(id: Long) = change(id) { it.copy(restarts = it.restarts + 1) }
    override suspend fun open() = recordings.value.lastOrNull { it.endedElapsedMs == null }
    override fun latest(): Flow<RecordingEntity?> = recordings.map { it.lastOrNull() }
    override suspend fun newest() = recordings.value.lastOrNull()
    override suspend fun fixes(id: Long) = fixesAfter(id, Long.MIN_VALUE)
    override suspend fun fixesAfter(id: Long, elapsedMs: Long) = fixes.value.filter { it.recordingId == id && it.elapsedMs > elapsedMs }
    override suspend fun find(id: Long) = recordings.value.find { it.id == id }
    override fun fixCount(id: Long): Flow<Int> = fixes.map { all -> all.count { it.recordingId == id } }
    override suspend fun lastFixAt(id: Long) = fixes(id).lastOrNull()?.elapsedMs
}
