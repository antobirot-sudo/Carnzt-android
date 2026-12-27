package app.nival.assist

import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Period
import app.nival.data.SleepSession
import app.nival.data.Stats
import app.nival.data.WaterEntry
import app.nival.data.Workout
import app.nival.data.ms
import app.nival.data.Origin
import app.nival.data.waterText
import app.nival.ui.Model
import app.nival.ui.Sheet
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.abs

/** Réponse de l'assistant. [undo] annule ce qui vient d'être enregistré, [fix] ouvre l'écran pour corriger. */
class Reply(val text: String, val undo: (suspend () -> Unit)? = null, val fix: Sheet? = null, val open: (() -> Unit)? = null, val source: String = "Calculé sur le téléphone")

/** Exécute une demande comprise, uniquement avec les données locales. */
class Brain(private val m: Model) {
    private var last: (suspend () -> Unit)? = null

    fun read(text: String): Ask = m.data.value.let { d -> Parser.parse(text, d.sports.map { Named(it.id, it.name) }, d.exercises.map { it.id to it.name }, d.containers.map { Vessel(it.name, it.ml) }) }

    suspend fun answer(a: Ask): Reply {
        val d = m.data.value; val today = LocalDate.now(); val r = when (a) {
            is Ask.Water -> {
                val e = WaterEntry(at = System.currentTimeMillis(), ml = a.ml, container = a.container); val id = m.dao.put(e); m.pours++; val sum = m.repo.waterToday()
                Reply("${a.ml} ml ajoutés. ${waterText(sum)} notés aujourd’hui.", { m.dao.remove(e.copy(id = id)) }, Sheet.WaterForm(e.copy(id = id)))
            }
            is Ask.Night -> night(a, d, today)
            is Ask.Log -> {
                val s = d.sport(a.sportId); val end = System.currentTimeMillis(); val w = Workout(sportId = a.sportId, type = s?.type ?: "Séance", startedAt = end - a.minutes * 60_000L, endedAt = end, activeMs = a.minutes * 60_000L, distanceM = a.km?.times(1000), origin = Origin.DECLARED)
                val done = m.repo.saveWorkout(w); Reply("${s?.name ?: "Séance"} de ${F.dur(a.minutes)}${a.km?.let { ", ${F.km(it * 1000)} km" } ?: ""}, enregistrée comme terminée à l’instant.", { m.repo.removeWorkout(done) }, Sheet.WorkoutForm(a.sportId, done))
            }
            is Ask.Start -> { val s = d.sport(a.sportId); Reply("${s?.name} prête${a.minutes?.let { " pour ${F.dur(it)}" } ?: ""}. Glisse pour démarrer.", open = { if (s != null) { m.go { if (a.minutes != null) m.dao.put(s.copy(minutes = a.minutes.coerceIn(5, 360))) }; m.pickSport(s.id) }; m.sheets.clear(); m.tab = 0 }) }
            is Ask.Progress -> {
                val e = d.exercises.first { it.id == a.exerciseId }; val h = Stats.history(e.id, d.sets); val f = Stats.fortnight(e, d.sets)
                Reply(when { h.isEmpty() -> "Aucune série de ${e.name.lowercase()} enregistrée."; f != null -> "${e.name}, sur ${f.daysApart} jours : ${f.headline()}. ${f.sentence()}."; h.size == 1 -> "Une seule séance de ${e.name.lowercase()} : ${F.kg(h[0].topKg)} kg × ${h[0].topReps}. Il en faut une autre pour comparer."
                    else -> "${h.size} séances de ${e.name.lowercase()}. De ${F.kg(h.first().topKg)} kg × ${h.first().topReps} à ${F.kg(h.last().topKg)} kg × ${h.last().topReps}. Aucune paire comparable à 14 jours." }, fix = Sheet.ExerciseView(e.id))
            }
            is Ask.SleepAverage -> {
                val from = today.minusDays(a.days - 1L); val l = d.sleeps.filter { !it.nap && it.wakeAt != null && Stats.nightDate(it) in from..today }.mapNotNull { Stats.asleepMin(it) }
                Reply(if (l.isEmpty()) "Aucune nuit notée ${a.label}." else "${F.hm(l.average().toInt())} de sommeil en moyenne ${a.label}, sur ${l.size} ${if (l.size > 1) "nuits notées" else "nuit notée"}.")
            }
            Ask.WaterToday -> { val l = d.waterOn(today); Reply(if (l.isEmpty()) "Rien de noté aujourd’hui." else "${waterText(l.sumOf { it.ml })} notés aujourd’hui, en ${l.size} ${if (l.size > 1) "prises" else "prise"}.") }
            Ask.LastNight -> d.lastNight.let { n -> Reply(if (n == null) "Aucune nuit notée." else "${F.hm(Stats.asleepMin(n)!!)}, de ${F.clock(n.bedAt)} à ${F.clock(n.wakeAt!!)}, réveil ${F.relative(Stats.nightDate(n), today).lowercase()}.") }
            Ask.CompareWeeks, Ask.WeekSummary -> week(d, today, a == Ask.CompareWeeks)
            Ask.Undo -> last.let { u -> if (u == null) Reply("Rien à annuler dans cette conversation.") else { u(); last = null; Reply("C’est annulé.") } }
            Ask.Help -> Reply("Je sais noter de l’eau, une nuit ou une séance, et répondre sur tes nuits, ta semaine et tes exercices. Exemples : « Ajoute 250 ml d’eau », « J’ai dormi de 22 h à 6 h 30 », « Compare mes deux dernières semaines ».")
            is Ask.Unknown -> Reply(a.reason)
        }
        if (r.undo != null) last = r.undo
        return r
    }

    private suspend fun night(a: Ask.Night, d: Everything, today: LocalDate): Reply {
        // Le réveil le plus récent déjà passé.
        var w = today.atTime(a.wakeMin / 60, a.wakeMin % 60); if (w > LocalDateTime.now()) w = w.minusDays(1)
        val b = w.minusMinutes(((a.wakeMin - a.bedMin + 1440) % 1440).toLong())
        d.sleeps.firstOrNull { it.wakeAt != null && it.bedAt < w.ms() && it.wakeAt > b.ms() }?.let { return Reply("Il y a déjà un sommeil noté de ${F.clock(it.bedAt)} à ${F.clock(it.wakeAt!!)}. Corrige-le plutôt.", fix = Sheet.Night(it, it.nap)) }
        val s = SleepSession(bedAt = b.ms(), wakeAt = w.ms(), nap = a.nap); val id = m.dao.put(s); val done = s.copy(id = id)
        return Reply("${if (a.nap) "Sieste" else "Nuit"} de ${F.hm(Stats.asleepMin(done)!!)} notée, réveil ${F.relative(w.toLocalDate(), today).lowercase()} à ${F.clock(a.wakeMin)}.", { m.dao.remove(done) }, Sheet.Night(done, done.nap))
    }

    private fun week(d: Everything, today: LocalDate, compare: Boolean): Reply {
        val r = Stats.report(Period.WEEK, today, today, d.workouts, d.sleeps, d.waters, d.feelings); val out = mutableListOf<String>()
        fun d1(x: Int, u: (Int) -> String) = if (x == 0) "pareil" else (if (x > 0) "+" else "−") + u(abs(x))
        out += if (r.sessions == 0) "Aucune séance cette semaine." else "${r.sessions} ${if (r.sessions > 1) "séances" else "séance"}, ${F.dur(r.sportMin)}" + (if (compare && r.previousSportMin != null) " (${d1(r.sportMin - r.previousSportMin, F::dur)})" else "") + "."
        out += if (r.sleepAvg == null) "Pas de nuit notée." else "Sommeil : ${F.hm(r.sleepAvg)} en moyenne" + (if (compare && r.previousSleepAvg != null) " (${d1(r.sleepAvg - r.previousSleepAvg, F::dur)})" else "") + "."
        out += if (r.waterAvg == null) "Pas d’eau notée." else "Eau : ${waterText(r.waterAvg)} par jour noté" + (if (compare && r.previousWaterAvg != null) " (${d1(r.waterAvg - r.previousWaterAvg, F::ml)})" else "") + "."
        if (compare && r.previousSportMin == null && r.previousSleepAvg == null && r.previousWaterAvg == null) out += "Rien n’a été noté la semaine d’avant : pas de comparaison possible."
        return Reply(out.joinToString("\n"), open = { m.sheets.clear(); m.period = Period.WEEK; m.day = today; m.tab = 4 })
    }

    /** Ce qui part vers le relais : des moyennes, et seulement pour les domaines autorisés. */
    fun context(sport: Boolean, sleep: Boolean, water: Boolean): Map<String, String> {
        val d = m.data.value; val t = LocalDate.now(); val r = Stats.report(Period.MONTH, t, t, d.workouts, d.sleeps, d.waters, d.feelings); val out = linkedMapOf("periode" to "30 derniers jours", "age" to d.profile.age.toString())
        if (sport) { out["seances"] = r.sessions.toString(); out["minutes_sport"] = r.sportMin.toString(); out["activites"] = r.activities.joinToString { "${d.sport(it.sportId)?.name} ${it.minutes} min" } }
        if (sleep) { out["sommeil_moyen_min"] = r.sleepAvg?.toString() ?: "aucune donnée"; out["regularite_coucher_min"] = r.bedSpread?.toString() ?: "aucune donnée" }
        if (water) out["eau_moyenne_ml"] = r.waterAvg?.toString() ?: "aucune donnée"
        return out
    }
}
