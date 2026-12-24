package app.lockin.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ArcDao {
    @Query("SELECT * FROM arc ORDER BY startDay") fun all(): Flow<List<Arc>>
    @Query("SELECT * FROM arc") suspend fun list(): List<Arc>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(a: Arc): Long
    @Delete suspend fun delete(a: Arc)
    @Query("DELETE FROM arc") suspend fun clear()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goal ORDER BY position, id") fun all(): Flow<List<Goal>>
    @Query("SELECT * FROM goal ORDER BY position, id") suspend fun list(): List<Goal>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(g: Goal): Long
    @Upsert suspend fun upsert(g: Goal)
    @Query("DELETE FROM goal WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM goal") suspend fun clear()

    @Query("SELECT * FROM progress ORDER BY createdAt") fun progress(): Flow<List<Progress>>
    @Query("SELECT * FROM progress") suspend fun progressList(): List<Progress>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addProgress(p: Progress): Long
    @Query("DELETE FROM progress WHERE id = :id") suspend fun deleteProgress(id: Long)
    @Query("DELETE FROM progress WHERE goalId = :goalId") suspend fun deleteProgressOf(goalId: Long)
    @Query("DELETE FROM progress") suspend fun clearProgress()
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM day_template ORDER BY id") fun templates(): Flow<List<DayTemplate>>
    @Query("SELECT * FROM day_template") suspend fun templateList(): List<DayTemplate>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putTemplate(t: DayTemplate): Long
    @Query("DELETE FROM day_template WHERE id = :id") suspend fun deleteTemplate(id: Long)
    @Query("DELETE FROM day_template") suspend fun clearTemplates()

    @Query("SELECT * FROM week_slot") fun slots(): Flow<List<WeekSlot>>
    @Query("SELECT * FROM week_slot") suspend fun slotList(): List<WeekSlot>
    @Upsert suspend fun putSlot(s: WeekSlot)
    @Query("DELETE FROM week_slot WHERE templateId = :id") suspend fun deleteSlotsOf(id: Long)
    @Query("DELETE FROM week_slot") suspend fun clearSlots()

    @Query("SELECT * FROM block ORDER BY startMin") fun blocks(): Flow<List<Block>>
    @Query("SELECT * FROM block ORDER BY startMin") suspend fun blockList(): List<Block>
    @Query("SELECT * FROM block WHERE day = :day ORDER BY startMin") suspend fun blocksOn(day: Long): List<Block>
    @Query("SELECT * FROM block WHERE templateId = :id ORDER BY startMin") suspend fun blocksOf(id: Long): List<Block>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBlock(b: Block): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBlocks(b: List<Block>): List<Long>
    @Query("DELETE FROM block WHERE id = :id") suspend fun deleteBlock(id: Long)
    @Query("DELETE FROM block WHERE templateId = :id") suspend fun deleteBlocksOf(id: Long)
    @Query("DELETE FROM block WHERE day = :day") suspend fun deleteBlocksOn(day: Long)
    @Query("UPDATE block SET goalId = NULL WHERE goalId = :goalId") suspend fun unlinkGoal(goalId: Long)
    @Query("DELETE FROM block") suspend fun clearBlocks()

    @Query("SELECT * FROM custom_day") fun customDays(): Flow<List<CustomDay>>
    @Query("SELECT * FROM custom_day") suspend fun customDayList(): List<CustomDay>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putCustomDay(d: CustomDay)
    @Query("DELETE FROM custom_day WHERE day = :day") suspend fun deleteCustomDay(day: Long)
    @Query("DELETE FROM custom_day") suspend fun clearCustomDays()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM session ORDER BY startedAt DESC") fun all(): Flow<List<Session>>
    @Query("SELECT * FROM session") suspend fun list(): List<Session>
    @Query("SELECT * FROM session WHERE id = :id") suspend fun byId(id: Long): Session?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(s: Session): Long
    @Query("DELETE FROM session WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM session") suspend fun clear()
}

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenge ORDER BY id") fun all(): Flow<List<Challenge>>
    @Query("SELECT * FROM challenge") suspend fun list(): List<Challenge>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(c: Challenge): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putAll(c: List<Challenge>)
    @Query("DELETE FROM challenge WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM challenge") suspend fun clear()

    @Query("SELECT * FROM week_challenge ORDER BY monday") fun weeks(): Flow<List<WeekChallenge>>
    @Query("SELECT * FROM week_challenge") suspend fun weekList(): List<WeekChallenge>
    @Upsert suspend fun putWeek(w: WeekChallenge)
    @Query("DELETE FROM week_challenge WHERE monday = :monday") suspend fun deleteWeek(monday: Long)
    @Query("DELETE FROM week_challenge WHERE challengeId = :id AND doneAt IS NULL") suspend fun deletePendingOf(id: Long)
    @Query("DELETE FROM week_challenge") suspend fun clearWeeks()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory ORDER BY day DESC, createdAt DESC") fun all(): Flow<List<Memory>>
    @Query("SELECT * FROM memory") suspend fun list(): List<Memory>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(m: Memory): Long
    @Query("DELETE FROM memory WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM memory") suspend fun clear()
}

@Database(
    entities = [
        Arc::class, Goal::class, Progress::class, DayTemplate::class, WeekSlot::class, Block::class,
        CustomDay::class, Session::class, Challenge::class, WeekChallenge::class, Memory::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class Db : RoomDatabase() {
    abstract fun arcs(): ArcDao
    abstract fun goals(): GoalDao
    abstract fun plan(): PlanDao
    abstract fun sessions(): SessionDao
    abstract fun challenges(): ChallengeDao
    abstract fun memories(): MemoryDao

    companion object {
        fun open(context: Context): Db =
            Room.databaseBuilder(context, Db::class.java, "lockin.db").build()
    }
}
