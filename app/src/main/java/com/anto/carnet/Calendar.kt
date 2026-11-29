package com.anto.carnet

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

data class Cal(val id: Long, val name: String, val account: String, val owner: String, val color: Int)

data class Ev(val title: String, val start: LocalDateTime, val end: LocalDateTime, val allDay: Boolean)

object Agenda {
    fun granted(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private fun prefs(c: Context) = c.getSharedPreferences("agenda", Context.MODE_PRIVATE)

    /** Tous les agendas synchronisés sur le téléphone (les tiens, mais aussi ceux qu'on t'a partagés). */
    fun calendars(c: Context): List<Cal> {
        if (!granted(c)) return emptyList()
        val out = mutableListOf<Cal>()
        val proj = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.OWNER_ACCOUNT, CalendarContract.Calendars.CALENDAR_COLOR)
        try {
            c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI, proj, null, null, null)?.use { cur ->
                while (cur.moveToNext()) out += Cal(cur.getLong(0), cur.getString(1) ?: "Agenda", cur.getString(2) ?: "", cur.getString(3) ?: "", cur.getInt(4))
            }
        } catch (_: Exception) {}
        return out.sortedWith(compareBy({ !mine(it) }, { it.account }, { it.name }))
    }

    /** Un agenda est à toi quand son propriétaire est le compte lui-même ; un agenda partagé (celui de ton père, les jours fériés…) a une autre adresse comme propriétaire. */
    fun mine(k: Cal) = k.owner.isNotEmpty() && k.owner.equals(k.account, ignoreCase = true)

    /** Agendas affichés dans Carnet : ton choix, ou par défaut uniquement les tiens. */
    fun chosen(c: Context): Set<Long> {
        val saved = prefs(c).getString("ids", null)
        if (saved != null) return saved.split(",").mapNotNull { it.toLongOrNull() }.toSet()
        return calendars(c).filter { mine(it) }.map { it.id }.toSet()
    }

    fun setChosen(c: Context, ids: Set<Long>) = prefs(c).edit().putString("ids", ids.joinToString(",")).apply()

    /** Événements à venir sur 7 jours, triés. */
    fun upcoming(c: Context, days: Long = 7): List<Ev> {
        if (!granted(c)) return emptyList()
        val ids = chosen(c)
        if (ids.isEmpty()) return emptyList()
        val sel = CalendarContract.Instances.CALENDAR_ID + " IN (" + ids.joinToString(",") + ")"
        val now = System.currentTimeMillis()
        val startMs = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = now + days * 86_400_000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, startMs); android.content.ContentUris.appendId(it, endMs)
        }.build()
        val proj = arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.STATUS)
        val out = mutableListOf<Ev>()
        try {
            c.contentResolver.query(uri, proj, sel, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
                while (cur.moveToNext()) {
                    if (cur.getInt(4) == CalendarContract.Instances.STATUS_CANCELED) continue
                    val all = cur.getInt(3) == 1
                    val zone = if (all) ZoneOffset.UTC else ZoneId.systemDefault()
                    val st = LocalDateTime.ofInstant(Instant.ofEpochMilli(cur.getLong(1)), zone)
                    val en = LocalDateTime.ofInstant(Instant.ofEpochMilli(cur.getLong(2)), zone)
                    if (en.isBefore(LocalDateTime.now())) continue
                    out += Ev(cur.getString(0) ?: "Sans titre", st, en, all)
                }
            }
        } catch (_: Exception) {}
        return out.sortedBy { it.start }
    }

    fun whenLabel(e: Ev): String {
        val d = e.start.toLocalDate()
        val day = when (d) { LocalDate.now() -> "Aujourd’hui"; LocalDate.now().plusDays(1) -> "Demain"; else -> cap1("${weekdayShort(d)} ${d.dayOfMonth}") }
        return if (e.allDay) day else if (d == LocalDate.now()) hm(e.start.toLocalTime()) else "$day ${hm(e.start.toLocalTime())}"
    }
}
