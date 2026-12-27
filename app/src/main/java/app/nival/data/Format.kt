package app.nival.data

import kotlinx.serialization.json.Json as KJson
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

val Json = KJson { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

val Fr: Locale = Locale.FRANCE
const val DAY_MS = 86_400_000L

fun Long.date(zone: ZoneId = ZoneId.systemDefault()): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()
fun Long.time(zone: ZoneId = ZoneId.systemDefault()): LocalTime = Instant.ofEpochMilli(this).atZone(zone).toLocalTime()
fun Long.dateTime(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()
fun LocalDate.startMs(zone: ZoneId = ZoneId.systemDefault()): Long = atStartOfDay(zone).toInstant().toEpochMilli()
fun LocalDateTime.ms(zone: ZoneId = ZoneId.systemDefault()): Long = atZone(zone).toInstant().toEpochMilli()

/** Mise en forme française unique pour toute l'application. */
object F {
    /** « 1 série », « 3 séries ». */
    fun many(n: Int, word: String) = "$n $word${if (n > 1) "s" else ""}"
    private const val NB = "\u202F"

    fun hm(minutes: Int): String {
        val h = minutes / 60; val m = minutes % 60
        return "$h$NB" + "h$NB" + "%02d".format(m)
    }

    /** 75 → « 1 h 15 », 45 → « 45 min ». */
    fun dur(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60}${NB}h"
        else -> hm(minutes)
    }

    fun clock(minuteOfDay: Int): String { val m = ((minuteOfDay % 1440) + 1440) % 1440; return "%02d:%02d".format(m / 60, m % 60) }
    fun clock(ms: Long): String = ms.time().let { "%02d:%02d".format(it.hour, it.minute) }

    /** 31:00 ou 1:02:09. */
    fun chrono(ms: Long): String {
        val s = (ms.coerceAtLeast(0)) / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
    }

    fun liters(ml: Int): String = "%.2f".format(Fr, ml / 1000.0)
    /** Graduation : « 0 », « 0,5 L », « 1,25 L ». */
    fun litersShort(ml: Int): String = if (ml == 0) "0" else "%.2f".format(Fr, ml / 1000.0).trimEnd('0').trimEnd(',') + " L"
    fun ml(ml: Int): String = "$ml ml"
    fun km(m: Double): String = "%.2f".format(Fr, floor(m / 10.0 + 1e-6) / 100.0)
    fun kg(v: Double): String = if (abs(v - v.roundToInt()) < 0.01) v.roundToInt().toString() else "%.1f".format(Fr, v)

    /** Allure en minutes par kilomètre, ou nul si la distance ne permet pas de conclure. */
    fun pace(ms: Long, m: Double?): String? {
        if (m == null || m < 50 || ms <= 0) return null
        val s = (ms / 1000.0 / (m / 1000.0)).roundToLong()
        if (s > 3599) return null
        return "%d′%02d″".format(s / 60, s % 60)
    }

    fun speed(ms: Long, m: Double?): String? = if (m == null || m < 50 || ms <= 0) null else "%.1f".format(Fr, m / 1000.0 / (ms / 3_600_000.0))

    private val short = DateTimeFormatter.ofPattern("EEE d MMM", Fr)
    private val long = DateTimeFormatter.ofPattern("EEEE d MMMM", Fr)
    private val month = DateTimeFormatter.ofPattern("MMMM yyyy", Fr)
    private val dm = DateTimeFormatter.ofPattern("d MMM", Fr)
    fun day(d: LocalDate): String = short.format(d)
    fun dayLong(d: LocalDate): String = long.format(d).replaceFirstChar { it.uppercase() }
    fun month(d: LocalDate): String = month.format(d).replaceFirstChar { it.uppercase() }
    fun dayMonth(d: LocalDate): String = dm.format(d)
    fun range(a: LocalDate, b: LocalDate): String =
        if (a.month == b.month && a.year == b.year) "${a.dayOfMonth} – ${dm.format(b)}" else "${dm.format(a)} – ${dm.format(b)}"

    fun relative(d: LocalDate, today: LocalDate): String = when (d) {
        today -> "Aujourd’hui"
        today.minusDays(1) -> "Hier"
        else -> day(d).replaceFirstChar { it.uppercase() }
    }
}

/** « 750 ml » en dessous du litre, « 1,25 L » au-delà. */
fun waterText(ml: Int): String = if (ml < 1000) F.ml(ml) else F.liters(ml) + " L"
