package com.arnavdugad.fit.core.database

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.ColumnInfo
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Upsert
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import javax.inject.Singleton

/** A recording. It is open until [endedElapsedMs] is set, so a killed app can find it again. */
@Entity(tableName = "recording")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val startedElapsedMs: Long,
    /** Elapsed time restarts at boot, so times are only comparable within one boot. */
    val bootCount: Int,
    val startBatteryPercent: Int,
    val endedElapsedMs: Long? = null,
    val endBatteryPercent: Int? = null,
    /** How often the service came back after the system stopped it. */
    @ColumnInfo(defaultValue = "0") val restarts: Int = 0,
    @ColumnInfo(defaultValue = "walk") val sport: String = "walk",
)

@Entity(
    tableName = "fix",
    primaryKeys = ["recordingId", "elapsedMs"],
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class FixEntity(
    val recordingId: Long,
    val elapsedMs: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyM: Float,
    val altitudeM: Double?,
    val speedMps: Float?,
    val mock: Boolean,
    val screenOff: Boolean,
)

/** What a sensor said during a recording: the step count since boot, or the air pressure. */
@Entity(
    tableName = "sample",
    primaryKeys = ["recordingId", "kind", "elapsedMs"],
    foreignKeys = [
        ForeignKey(
            entity = RecordingEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordingId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SampleEntity(val recordingId: Long, val kind: String, val elapsedMs: Long, val value: Double) {
    companion object {
        const val STEPS = "steps"
        const val PRESSURE = "pressure"
    }
}

@Dao
interface RecordingDao {
    @Insert
    suspend fun start(recording: RecordingEntity): Long

    /** The same fix can be delivered twice; the second copy is ignored. */
    @Insert(onConflict = androidx.room3.OnConflictStrategy.IGNORE)
    suspend fun add(fixes: List<FixEntity>)

    @Insert(onConflict = androidx.room3.OnConflictStrategy.IGNORE)
    suspend fun add(sample: SampleEntity)

    @Query("SELECT * FROM sample WHERE recordingId = :id AND kind = :kind ORDER BY elapsedMs")
    suspend fun samples(id: Long, kind: String): List<SampleEntity>

    @Query("UPDATE recording SET endedElapsedMs = :elapsedMs, endBatteryPercent = :battery WHERE id = :id")
    suspend fun finish(id: Long, elapsedMs: Long, battery: Int)

    @Query("UPDATE recording SET restarts = restarts + 1 WHERE id = :id")
    suspend fun countRestart(id: Long)

    @Query("SELECT * FROM recording WHERE endedElapsedMs IS NULL ORDER BY id DESC LIMIT 1")
    suspend fun open(): RecordingEntity?

    @Query("SELECT * FROM recording ORDER BY id DESC LIMIT 1")
    fun latest(): Flow<RecordingEntity?>

    @Query("SELECT * FROM recording ORDER BY id DESC LIMIT 1")
    suspend fun newest(): RecordingEntity?

    @Query("SELECT * FROM fix WHERE recordingId = :id ORDER BY elapsedMs")
    suspend fun fixes(id: Long): List<FixEntity>

    @Query("SELECT * FROM fix WHERE recordingId = :id AND elapsedMs > :elapsedMs ORDER BY elapsedMs")
    suspend fun fixesAfter(id: Long, elapsedMs: Long): List<FixEntity>

    @Query("SELECT * FROM recording WHERE id = :id")
    suspend fun find(id: Long): RecordingEntity?

    @Query("SELECT COUNT(*) FROM fix WHERE recordingId = :id")
    fun fixCount(id: Long): Flow<Int>

    @Query("SELECT MAX(elapsedMs) FROM fix WHERE recordingId = :id")
    suspend fun lastFixAt(id: Long): Long?
}

/** One metric on one day, as last read from Health Connect. It can always be read again. */
@Entity(tableName = "day", primaryKeys = ["metric", "date"])
data class DayEntity(
    val metric: String,
    /** Days since 1970, which sorts and compares without parsing. */
    val date: Long,
    val total: Double,
    /** The running total at the end of each quarter hour, rounded and separated by commas. */
    val reached: String,
    val readAtMs: Long,
)

@Dao
interface DayDao {
    @Upsert
    suspend fun save(days: List<DayEntity>)

    @Query("SELECT * FROM day WHERE metric = :metric AND date >= :from ORDER BY date")
    fun since(metric: String, from: Long): Flow<List<DayEntity>>

    /** When each stored day was read, to know which ones are final. */
    @Query("SELECT date, readAtMs FROM day WHERE metric = :metric AND date >= :from")
    suspend fun readTimes(metric: String, from: Long): List<DayReadTime>

    @Query("DELETE FROM day")
    suspend fun clear()
}

data class DayReadTime(val date: Long, val readAtMs: Long)

@Database(
    entities = [RecordingEntity::class, FixEntity::class, SampleEntity::class, DayEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class FitDatabase : RoomDatabase() {
    abstract fun recordings(): RecordingDao
    abstract fun days(): DayDao
}

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): FitDatabase =
        Room.databaseBuilder(context, FitDatabase::class.java, "fit.db").build()

    @Provides
    fun recordings(database: FitDatabase): RecordingDao = database.recordings()

    @Provides
    fun days(database: FitDatabase): DayDao = database.days()
}
