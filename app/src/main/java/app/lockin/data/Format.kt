package app.lockin.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val fr = Locale.FRENCH
private val dayLong = DateTimeFormatter.ofPattern("EEEE d MMMM", fr)
private val dayShort = DateTimeFormatter.ofPattern("d MMMM", fr)
private val dayYear = DateTimeFormatter.ofPattern("d MMMM yyyy", fr)
private val number = DecimalFormat("#,##0.##", DecimalFormatSymbols(fr).apply { groupingSeparator = '\u202F' })

fun Double.fr(): String = number.format(this)

fun String.capFirst() = replaceFirstChar { it.titlecase(fr) }

fun LocalDate.long() = format(dayLong).capFirst().replace(" 1 ", " 1er ")
fun LocalDate.short() = if (dayOfMonth == 1) "1er " + month.fr() else format(dayShort)
fun LocalDate.full() = if (dayOfMonth == 1) "1er " + month.fr() + " " + year else format(dayYear)
fun java.time.Month.fr(): String = getDisplayName(TextStyle.FULL, fr)
fun LocalDate.weekdayShort() = dayOfWeek.getDisplayName(TextStyle.SHORT, fr).trimEnd('.').capFirst()
fun java.time.DayOfWeek.fr() = getDisplayName(TextStyle.FULL, fr).capFirst()

/** 18 h, 18 h 20 */
fun Int.clock(): String {
    val m = Math.floorMod(this, 24 * 60)
    return if (m % 60 == 0) "${m / 60} h" else "${m / 60} h ${(m % 60).toString().padStart(2, '0')}"
}

fun Int.minutes(): String = when {
    this < 60 -> "$this min"
    this % 60 == 0 -> "${this / 60} h"
    else -> "${this / 60} h ${(this % 60).toString().padStart(2, '0')}"
}

fun Double.withUnit(unit: String): String = when {
    unit.isBlank() -> fr()
    unit.startsWith("/") -> fr() + unit
    else -> fr() + "\u202F" + unit
}

fun arcRange(a: Arc): String {
    val s = LocalDate.ofEpochDay(a.startDay)
    val e = LocalDate.ofEpochDay(a.endDay)
    return if (s.year == e.year) "${s.short()} — ${e.full()}" else "${s.full()} — ${e.full()}"
}

/** « Jour 13 sur 90 », ou ce qui précède et suit l'arc. */
fun arcDay(a: Arc, today: LocalDate): String {
    val t = today.toEpochDay()
    val total = a.endDay - a.startDay + 1
    return when {
        t < a.startDay -> (a.startDay - t).let { if (it == 1L) "Commence demain" else "Commence dans $it jours" }
        t > a.endDay -> "Arc terminé"
        else -> "${t - a.startDay + 1} / $total"
    }
}
