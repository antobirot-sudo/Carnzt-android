package com.anto.carnet

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

val FR: Locale = Locale.FRENCH

data class Folder(val n: String, val c: String)

data class Task(
    val id: String = newId(),
    val t: String,
    val f: String,
    val due: String = "",
    val time: String = "",
    val p: Int = 2,
    val d: Boolean = false,
    val doneAt: Long = 0L,
)

data class Note(
    val id: String = newId(),
    val t: String = "",
    val f: String,
    val u: Long = System.currentTimeMillis(),
    val pin: Boolean = false,
    val tags: List<String> = emptyList(),
    val x: String = "",
)

data class Focus(val id: String, val end: Long, val dur: Long)

data class AppState(
    val at: Long = 0L,
    val folders: List<Folder> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val notes: List<Note> = emptyList(),
    val focus: Focus? = null,
)

fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(12)

/* ---------------- JSON (compatible avec Carnet web) ---------------- */

fun AppState.toJson(): String {
    val o = JSONObject()
    o.put("v", 1); o.put("at", at); o.put("style", "crea")
    o.put("folders", JSONArray().apply { folders.forEach { put(JSONObject().put("n", it.n).put("c", it.c)) } })
    o.put("tasks", JSONArray().apply {
        tasks.forEach {
            put(JSONObject().put("id", it.id).put("t", it.t).put("f", it.f).put("due", it.due).put("time", it.time)
                .put("p", it.p).put("d", if (it.d) 1 else 0).put("doneAt", it.doneAt))
        }
    })
    o.put("notes", JSONArray().apply {
        notes.forEach {
            put(JSONObject().put("id", it.id).put("t", it.t).put("f", it.f).put("u", it.u).put("pin", if (it.pin) 1 else 0)
                .put("tags", JSONArray(it.tags)).put("x", it.x))
        }
    })
    focus?.let { o.put("focus", JSONObject().put("id", it.id).put("end", it.end).put("dur", it.dur)) }
    return o.toString()
}

private fun JSONObject.bool(k: String): Boolean = when (val v = opt(k)) {
    is Boolean -> v
    is Number -> v.toInt() != 0
    is String -> v == "1" || v == "true"
    else -> false
}

private fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")

fun parseState(json: String): AppState? = try {
    val o = JSONObject(json)
    val fa = o.getJSONArray("folders"); val ta = o.getJSONArray("tasks"); val na = o.getJSONArray("notes")
    val folders = (0 until fa.length()).map { val f = fa.getJSONObject(it); Folder(f.str("n"), f.optString("c", "#9ca3af")) }
    val tasks = (0 until ta.length()).map {
        val t = ta.getJSONObject(it)
        Task(t.optString("id", newId()), t.str("t"), t.str("f"), t.str("due"), t.str("time"), t.optInt("p", 2), t.bool("d"), t.optLong("doneAt", 0L))
    }
    val notes = (0 until na.length()).map {
        val n = na.getJSONObject(it)
        val tg = n.optJSONArray("tags")
        Note(n.optString("id", newId()), n.str("t"), n.str("f"), n.optLong("u", System.currentTimeMillis()), n.bool("pin"),
            if (tg == null) emptyList() else (0 until tg.length()).map { i -> tg.optString(i) }, n.str("x"))
    }
    val fo = o.optJSONObject("focus")?.let { Focus(it.optString("id"), it.optLong("end"), it.optLong("dur", 25 * 60_000L)) }
    AppState(o.optLong("at", 0L), folders, tasks, notes, fo)
} catch (e: Exception) { null }

/* ---------------- catégories ---------------- */

val CATS = listOf(Folder("École", "#7c5cff"), Folder("Business", "#2f80ff"), Folder("Perso", "#ff4d8d"), Folder("Sport", "#22c55e"), Folder("Course", "#ff9f0a"))

fun mapCat(f: String): String {
    if (CATS.any { it.n == f }) return f
    val n = norm(f)
    val school = listOf("physique", "chimi", "math", "histoire", "geo", "francais", "anglais", "espagnol", "svt", "ses", "philo", "ecole", "lycee", "bac", "cours")
    return when {
        n.startsWith("course") || n.contains("running") || n == "run" -> "Course"
        school.any { n.contains(it) } -> "École"
        listOf("webario", "business", "client", "prospect", "ecom", "vinted", "boulot", "travail").any { n.contains(it) } -> "Business"
        listOf("sport", "muscu", "gym", "foot", "fitness").any { n.contains(it) } -> "Sport"
        else -> "Perso"
    }
}

fun AppState.withCats(): AppState =
    if (folders.map { it.n } == CATS.map { it.n }) this
    else copy(folders = CATS, tasks = tasks.map { it.copy(f = mapCat(it.f)) }, notes = notes.map { it.copy(f = mapCat(it.f)) })

/* ---------------- exemples ---------------- */

fun seedState(): AppState {
    val t0 = LocalDate.now(); val now = System.currentTimeMillis()
    return AppState(
        at = 0L,
        folders = CATS,
        tasks = listOf(
            Task(t = "Refaire l’exo 17", f = "École", due = t0.toString(), time = "17:30", p = 3),
            Task(t = "Relire le cours de vecteurs", f = "École", due = t0.toString(), time = "19:00"),
            Task(t = "Fiche Révolution française", f = "École", due = t0.plusDays(1).toString(), time = "18:00"),
            Task(t = "Préparer la tournée de prospection", f = "Business", due = t0.plusDays(2).toString(), p = 1),
        ),
        notes = listOf(
            Note(t = "Corps purs et mélanges", f = "École", u = now - 7_200_000, pin = true, tags = listOf("révision"),
                x = "## Définitions\nCorps pur : une seule espèce chimique\nMélange : plusieurs espèces chimiques\n## Formules\n= ρ = m / V\n! Toujours calculer le total avant les pourcentages"),
            Note(t = "Vecteurs", f = "École", u = now - 90_000_000, tags = listOf("cours"), x = "## À retenir\nVecteurs égaux : même direction, même sens, même longueur"),
            Note(t = "Idées de prospection", f = "Business", u = now - 180_000_000, x = "- restaurants du quartier sans site\n- coachs sur Instagram"),
        ),
    )
}

/* ---------------- dates ---------------- */

fun today(): String = LocalDate.now().toString()
fun tomorrow(): String = LocalDate.now().plusDays(1).toString()
fun cap1(s: String) = s.replaceFirstChar { if (it.isLowerCase()) it.titlecase(FR) else it.toString() }

fun dateLong(d: LocalDate = LocalDate.now()): String =
    cap1("${d.dayOfWeek.getDisplayName(TextStyle.FULL, FR)} ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, FR)}")

fun weekday(d: LocalDate = LocalDate.now()) = d.dayOfWeek.getDisplayName(TextStyle.FULL, FR)
fun weekdayShort(d: LocalDate = LocalDate.now()) = d.dayOfWeek.getDisplayName(TextStyle.SHORT, FR).trimEnd('.')
fun monthName(d: LocalDate = LocalDate.now()) = d.month.getDisplayName(TextStyle.FULL, FR)

fun hm(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

enum class Sec(val label: String) { LATE("En retard"), TODAY("Aujourd’hui"), TOMORROW("Demain"), LATER("Plus tard"), NONE("Sans date"), DONE("Terminées") }

fun Task.sec(): Sec {
    if (d) return Sec.DONE
    if (due.isBlank()) return Sec.NONE
    val k0 = today()
    return when {
        due < k0 -> Sec.LATE
        due == k0 -> Sec.TODAY
        due == tomorrow() -> Sec.TOMORROW
        else -> Sec.LATER
    }
}

fun Task.dateTime(): LocalDateTime? = try {
    if (due.isBlank()) null else LocalDateTime.of(LocalDate.parse(due), if (time.isBlank()) LocalTime.of(23, 59) else LocalTime.parse(time))
} catch (e: Exception) { null }

fun Task.whenLabel(): String {
    val s = sec()
    val base = when (s) {
        Sec.TODAY -> "Aujourd’hui"; Sec.TOMORROW -> "Demain"; Sec.LATE -> "En retard"
        else -> try { val d = LocalDate.parse(due); cap1("${weekdayShort(d)} ${d.dayOfMonth}") } catch (e: Exception) { "" }
    }
    return if (time.isNotBlank()) (if (s == Sec.TODAY) time else "$base $time") else base
}

fun untilLabel(target: LocalDateTime): String {
    val m = java.time.Duration.between(LocalDateTime.now(), target).toMinutes()
    if (m < 0) return "en cours"
    if (m < 60) return "dans $m min"
    val h = m / 60; val r = m % 60
    if (h < 24) return "dans $h h" + if (r > 0) " %02d".format(r) else ""
    val j = (h + 12) / 24
    return if (j == 1L) "demain" else "dans $j j"
}

fun relLabel(ts: Long): String {
    val m = (System.currentTimeMillis() - ts) / 60000
    if (m < 1) return "à l’instant"
    if (m < 60) return "il y a $m min"
    val h = m / 60
    if (h < 24) return "il y a $h h"
    val j = h / 24
    return if (j == 1L) "hier" else "il y a $j j"
}

fun norm(s: String): String = Normalizer.normalize(s.lowercase(FR), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/* ---------------- saisie naturelle ---------------- */

data class Parsed(val t: String, val due: String?, val time: String?, val p: Int?, val f: String?, val hits: List<String>)

private val WD = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")

fun parseTask(raw: String, folders: List<Folder>): Parsed {
    var s = " $raw "
    var due: String? = null; var time: String? = null; var p: Int? = null; var f: String? = null
    val hits = mutableListOf<String>()
    fun take(re: Regex): MatchResult? { val m = re.find(s) ?: return null; s = s.replaceRange(m.range, " "); return m }
    val io = RegexOption.IGNORE_CASE
    when {
        take(Regex("\\s(apr[eè]s[- ]demain)\\s", io)) != null -> { due = LocalDate.now().plusDays(2).toString(); hits += "Après-demain" }
        take(Regex("\\s(demain)\\s", io)) != null -> { due = tomorrow(); hits += "Demain" }
        take(Regex("\\s(aujourd['’]hui|auj|ce soir)\\s", io)) != null -> { due = today(); hits += "Aujourd’hui" }
        else -> {
            for ((i, w) in WD.withIndex()) {
                if (take(Regex("\\s($w)\\s", io)) != null) {
                    val d0 = LocalDate.now(); val k = ((i + 1) - d0.dayOfWeek.value + 7) % 7
                    due = d0.plusDays(k.toLong()).toString(); hits += cap1(w); break
                }
            }
        }
    }
    take(Regex("\\s(?:à\\s)?(\\d{1,2})\\s?[h:]\\s?(\\d{2})?\\s", io))?.let { m ->
        val h = m.groupValues[1].toInt()
        if (h < 24) { time = "%02d:%s".format(h, m.groupValues[2].ifBlank { "00" }); hits += time!!; if (due == null) due = today() }
    }
    if (take(Regex("\\s!+\\s?")) != null) { p = 3; hits += "Important" }
    Regex("\\s#([^\\s#]+)").find(s)?.let { m ->
        val w = norm(m.groupValues[1])
        folders.firstOrNull { norm(it.n).startsWith(w) }?.let { fo -> f = fo.n; s = s.replaceRange(m.range, " "); hits += fo.n }
    }
    val title = cap1(s.replace(Regex("\\s+"), " ").trim())
    return Parsed(title, due, time, p, f, hits)
}

fun Note.excerpt(): String = x.lines().map { it.replace(Regex("^(#{1,3} |[-•*] |\\[ ?x?] ?|! ?|> ?|= ?)"), "") }.filter { it.isNotBlank() }.joinToString(" · ")
