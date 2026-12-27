package app.nival.engine

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.nival.data.ImportResult
import app.nival.data.Origin
import app.nival.data.Repo
import app.nival.data.SleepSession
import app.nival.data.Workout
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Lecture seule de Health Connect (montre, bracelet, Samsung Health). Rien n'est lu sans accord explicite. */
class Health(private val context: Context) {
    val permissions = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
    )

    val available get() = runCatching { HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE }.getOrDefault(false)

    suspend fun granted(): Boolean = available && runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions().any { it in permissions } }.getOrDefault(false)

    suspend fun pull(repo: Repo): ImportResult {
        val c = HealthConnectClient.getOrCreate(context)
        val given = c.permissionController.getGrantedPermissions()
        val range = TimeRangeFilter.between(Instant.now().minus(30, ChronoUnit.DAYS), Instant.now())
        var added = 0; var skipped = 0
        fun count(id: Long) { if (id > 0) added++ else skipped++ }

        if (HealthPermission.getReadPermission(SleepSessionRecord::class) in given) {
            val mine = repo.dao.sleepsNow()
            c.readRecords(ReadRecordsRequest(SleepSessionRecord::class, range)).records.forEach { r ->
                val a = r.startTime.toEpochMilli(); val b = r.endTime.toEpochMilli()
                // Une nuit déjà notée à la main garde la priorité.
                if (mine.any { it.origin != Origin.IMPORTED && it.wakeAt != null && it.bedAt < b && it.wakeAt > a }) { skipped++; return@forEach }
                val awake = r.stages.filter { it.stage in setOf(SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED) }
                val stages = r.stages.mapNotNull { s ->
                    val k = when (s.stage) { SleepSessionRecord.STAGE_TYPE_DEEP -> "profond"; SleepSessionRecord.STAGE_TYPE_REM -> "paradoxal"; SleepSessionRecord.STAGE_TYPE_LIGHT -> "léger"; SleepSessionRecord.STAGE_TYPE_AWAKE, SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED -> "éveil"; else -> null }
                    k?.let { "${s.startTime.toEpochMilli()}-${s.endTime.toEpochMilli()}-$it" }
                }.joinToString(";")
                count(repo.dao.addNew(SleepSession(uid = "hc:" + r.metadata.id, bedAt = a, wakeAt = b, awakenings = awake.size.takeIf { r.stages.isNotEmpty() },
                    awakeMin = awake.sumOf { ChronoUnit.MINUTES.between(it.startTime, it.endTime) }.toInt(), nap = b - a < 3 * 3_600_000L, origin = Origin.IMPORTED, stages = stages)))
            }
        }
        if (HealthPermission.getReadPermission(ExerciseSessionRecord::class) in given) {
            val mine = repo.dao.workoutsNow()
            c.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, range)).records.forEach { r ->
                val a = r.startTime.toEpochMilli(); val b = r.endTime.toEpochMilli()
                if (mine.any { it.origin != Origin.IMPORTED && it.startedAt < b && it.endedAt > a }) { skipped++; return@forEach }
                val meters = if (HealthPermission.getReadPermission(DistanceRecord::class) in given) runCatching {
                    c.aggregate(AggregateRequest(setOf(DistanceRecord.DISTANCE_TOTAL), TimeRangeFilter.between(r.startTime, r.endTime)))[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                }.getOrNull() else null
                val sport = when (r.exerciseType) {
                    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "course"
                    ExerciseSessionRecord.EXERCISE_TYPE_BIKING, ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "velo"
                    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL, ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "natation"
                    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "muscu"
                    ExerciseSessionRecord.EXERCISE_TYPE_WALKING, ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "marche"
                    ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "escalade"
                    ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "boxe"
                    ExerciseSessionRecord.EXERCISE_TYPE_SKIING -> "ski"
                    ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING, ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "mobilite"
                    else -> "perso"
                }
                count(repo.dao.addNew(Workout(uid = "hc:" + r.metadata.id, sportId = sport, type = r.title ?: "Importée", startedAt = a, endedAt = b, activeMs = b - a, distanceM = meters?.takeIf { it > 0 }, distanceOrigin = Origin.IMPORTED, origin = Origin.IMPORTED)))
            }
            repo.rebuildRecords()
        }
        return ImportResult(added, skipped)
    }
}
