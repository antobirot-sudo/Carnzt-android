package app.nival.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

class Conv {
    @TypeConverter fun o(v: Origin) = v.name
    @TypeConverter fun o(v: String) = runCatching { Origin.valueOf(v) }.getOrDefault(Origin.DECLARED)
    @TypeConverter fun k(v: SportKind) = v.name
    @TypeConverter fun k2(v: String) = runCatching { SportKind.valueOf(v) }.getOrDefault(SportKind.FREE)
}

@Dao
interface NivalDao {
    @Query("SELECT * FROM UserProfile WHERE id = 1") fun profile(): Flow<UserProfile?>
    @Query("SELECT * FROM UserProfile WHERE id = 1") suspend fun profileNow(): UserProfile?
    @Upsert suspend fun put(v: UserProfile)

    @Query("SELECT * FROM Sport ORDER BY favorite DESC, position") fun sports(): Flow<List<Sport>>
    @Query("SELECT * FROM Sport ORDER BY position") suspend fun sportsNow(): List<Sport>
    @Upsert suspend fun put(v: Sport)
    @Upsert suspend fun putSports(v: List<Sport>)
    @Delete suspend fun remove(v: Sport)

    @Query("SELECT * FROM Workout ORDER BY startedAt DESC") fun workouts(): Flow<List<Workout>>
    @Query("SELECT * FROM Workout ORDER BY startedAt DESC") suspend fun workoutsNow(): List<Workout>
    @Query("SELECT * FROM Workout WHERE uid = :uid") suspend fun workout(uid: String): Workout?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(v: Workout): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNew(v: Workout): Long
    @Delete suspend fun remove(v: Workout)

    @Query("SELECT * FROM Exercise ORDER BY custom, id") fun exercises(): Flow<List<Exercise>>
    @Query("SELECT * FROM Exercise ORDER BY id") suspend fun exercisesNow(): List<Exercise>
    @Upsert suspend fun put(v: Exercise): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putExercises(v: List<Exercise>)
    @Delete suspend fun remove(v: Exercise)

    @Query("SELECT * FROM ExerciseSet ORDER BY doneAt") fun sets(): Flow<List<ExerciseSet>>
    @Query("SELECT * FROM ExerciseSet ORDER BY doneAt") suspend fun setsNow(): List<ExerciseSet>
    @Query("SELECT * FROM ExerciseSet WHERE workoutId = :id ORDER BY doneAt") suspend fun setsOf(id: Long): List<ExerciseSet>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putSets(v: List<ExerciseSet>)
    @Query("DELETE FROM ExerciseSet WHERE workoutId = :id") suspend fun clearSets(id: Long)

    @Query("SELECT * FROM WorkoutTemplate ORDER BY position, id") fun templates(): Flow<List<WorkoutTemplate>>
    @Query("SELECT * FROM WorkoutTemplate ORDER BY position, id") suspend fun templatesNow(): List<WorkoutTemplate>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(v: WorkoutTemplate): Long
    @Delete suspend fun remove(v: WorkoutTemplate)

    @Query("SELECT * FROM PersonalRecord ORDER BY at DESC") fun records(): Flow<List<PersonalRecord>>
    @Query("DELETE FROM PersonalRecord") suspend fun clearRecords()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putRecords(v: List<PersonalRecord>)

    @Insert suspend fun put(v: TimerSession): Long
    @Query("SELECT * FROM TimerSession ORDER BY startedAt") suspend fun timersNow(): List<TimerSession>

    @Query("SELECT * FROM SleepSession ORDER BY bedAt DESC") fun sleeps(): Flow<List<SleepSession>>
    @Query("SELECT * FROM SleepSession ORDER BY bedAt DESC") suspend fun sleepsNow(): List<SleepSession>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(v: SleepSession): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNew(v: SleepSession): Long
    @Delete suspend fun remove(v: SleepSession)

    @Query("SELECT * FROM WaterEntry ORDER BY at DESC") fun waters(): Flow<List<WaterEntry>>
    @Query("SELECT * FROM WaterEntry ORDER BY at DESC") suspend fun watersNow(): List<WaterEntry>
    @Query("SELECT MAX(at) FROM WaterEntry") suspend fun lastWater(): Long?
    @Query("SELECT COALESCE(SUM(ml), 0) FROM WaterEntry WHERE at >= :from AND at < :to") suspend fun waterBetween(from: Long, to: Long): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(v: WaterEntry): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNew(v: WaterEntry): Long
    @Delete suspend fun remove(v: WaterEntry)

    @Query("SELECT * FROM WaterContainer ORDER BY position, id") fun containers(): Flow<List<WaterContainer>>
    @Query("SELECT * FROM WaterContainer ORDER BY position, id") suspend fun containersNow(): List<WaterContainer>
    @Upsert suspend fun put(v: WaterContainer)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putContainers(v: List<WaterContainer>)
    @Delete suspend fun remove(v: WaterContainer)

    @Query("SELECT * FROM DailyFeeling") fun feelings(): Flow<List<DailyFeeling>>
    @Query("SELECT * FROM DailyFeeling") suspend fun feelingsNow(): List<DailyFeeling>
    @Upsert suspend fun put(v: DailyFeeling)

    @Query("SELECT * FROM Reminder") fun reminders(): Flow<List<Reminder>>
    @Query("SELECT * FROM Reminder") suspend fun remindersNow(): List<Reminder>
    @Upsert suspend fun put(v: Reminder)
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putReminders(v: List<Reminder>)

    @Insert suspend fun put(v: TrackPoint)
    @Insert suspend fun putPoints(v: List<TrackPoint>)
    @Query("SELECT * FROM TrackPoint WHERE workoutUid = :uid ORDER BY id") fun points(uid: String): Flow<List<TrackPoint>>
    @Query("SELECT * FROM TrackPoint ORDER BY id") suspend fun pointsNow(): List<TrackPoint>
    @Query("DELETE FROM TrackPoint WHERE workoutUid = :uid") suspend fun clearPoints(uid: String)

    @Insert suspend fun putLaps(v: List<Lap>)
    @Query("SELECT * FROM Lap WHERE workoutUid = :uid ORDER BY number") fun laps(uid: String): Flow<List<Lap>>
    @Query("SELECT * FROM Lap ORDER BY id") suspend fun lapsNow(): List<Lap>
    @Query("DELETE FROM Lap WHERE workoutUid = :uid") suspend fun clearLaps(uid: String)
}

@Database(
    entities = [
        UserProfile::class, Sport::class, Workout::class, Exercise::class, WorkoutTemplate::class, ExerciseSet::class,
        PersonalRecord::class, TimerSession::class, SleepSession::class, WaterEntry::class, WaterContainer::class,
        DailyFeeling::class, Reminder::class, TrackPoint::class, Lap::class,
    ],
    version = 1,
    exportSchema = true, // le schéma exporté sert de base aux migrations automatiques des versions suivantes
)
@TypeConverters(Conv::class)
abstract class NivalDb : RoomDatabase() {
    abstract fun dao(): NivalDao

    companion object {
        fun open(context: Context): NivalDb = Room.databaseBuilder(context, NivalDb::class.java, "nival.db").build()
    }
}
