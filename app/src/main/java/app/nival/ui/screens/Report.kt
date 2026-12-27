package app.nival.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.nival.R
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Fortnight
import app.nival.data.Fr
import app.nival.data.Period
import app.nival.data.Report
import app.nival.data.Stats
import app.nival.ui.Header
import app.nival.ui.Model
import app.nival.ui.PageFrame
import app.nival.ui.Sheet
import app.nival.ui.kit.Bar
import app.nival.ui.kit.Bars
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Landscape
import app.nival.ui.kit.Line
import app.nival.ui.kit.Mini
import app.nival.ui.kit.MinuteSteps
import app.nival.ui.kit.MlSteps
import app.nival.ui.kit.Note
import app.nival.ui.kit.Point
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.Segments
import app.nival.ui.kit.Txt
import app.nival.ui.kit.pane
import app.nival.ui.kit.tap
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Écart avec la période précédente, en mots. Nul quand il n'y a rien à comparer. */
fun gap(now: Int, before: Int?, show: (Int) -> String): String? = before?.let { val x = now - it; if (x == 0) "Comme la période précédente" else "${if (x > 0) "+" else "−"}${show(abs(x))} par rapport à la période précédente" }

fun name(b: app.nival.data.Bucket) = if (b.span.days == 1) F.dayLong(b.span.from) else F.range(b.span.from, b.span.to)

@Composable
fun ReportPage(m: Model, d: Everything, scroll: ScrollState, active: Boolean) {
    val tone = LocalTone.current; val p = m.period; val day = m.day; val today = m.today
    // Les grandes périodes sont calculées hors du fil d'affichage.
    val r by produceState<Report?>(null, d, p, day, today) { value = withContext(Dispatchers.Default) { Stats.report(p, day, today, d.workouts, d.sleeps, d.waters, d.feelings) } }
    val steps by produceState<List<Fortnight>>(emptyList(), d.sets, d.exercises) { value = withContext(Dispatchers.Default) { d.exercises.mapNotNull { Stats.fortnight(it, d.sets) }.sortedByDescending { it.now.doneAt } } }
    val title = when (p) { Period.WEEK -> "Ma semaine"; Period.TWO -> "Deux semaines"; Period.MONTH -> "Trente jours"; Period.QUARTER -> "Trois mois"; Period.YEAR -> "Mon année" }
    fun move(k: Long) { val n = day.plusDays(k * p.days); m.day = if (n > today) today else n }

    PageFrame(active, scroll, scene = { air -> Landscape(R.drawable.bg_bilan, shift = { air.tilt().let { t -> Offset(t.x * -4f, t.y * -3f - air.scroll() * .28f) } }, veil = air.veil) }, first = {
        Header(m, title, null, Ic.Calendar, "Choisir une date") { m.open(Sheet.Calendar) }
        val x = r ?: return@PageFrame
        Row(Modifier.padding(horizontal = 12.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Round(Ic.Prev, "Période précédente", size = 40.dp, icon = 18.dp, plain = true) { move(-1) }
            Txt(F.range(x.span.from, x.span.to), T.Body, tone.text, maxLines = 1, glow = true)
            if (x.span.to < today) Round(Ic.Next, "Période suivante", size = 40.dp, icon = 18.dp, plain = true) { move(1) }
        }
        Segments(Period.entries.map { it.label.replace(" jours", " j") }, p.ordinal, Modifier.padding(horizontal = 20.dp), 42.dp) { m.period = Period.entries[it] }
        var reading by remember { mutableStateOf(false) }; val total by androidx.compose.animation.core.animateFloatAsState(if (reading) 0f else 1f, label = "total")
        Row(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp, bottom = 14.dp).height(46.dp).graphicsLayer { alpha = total }.pane(23.dp).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Ic.Run, 26.dp, tone.accent); Spacer(Modifier.width(12.dp)); Rolling(x.sessions.toString(), T.Item); Txt(if (x.sessions > 1) " séances" else " séance", T.Item, tone.title)
            if (x.sportMin > 0) Txt("  ·  ${F.dur(x.sportMin)}", T.Label, tone.text)
        }
        Bars(x.buckets.mapIndexed { i, b -> Point(b.label, x.sportByBucket[i]?.toDouble(), name(b)) }, MinuteSteps, { F.dur(it.toInt()) }, { F.dur(it.toInt()) }, Modifier.weight(1f).padding(horizontal = 20.dp), height = null, label = "Minutes de sport", missing = "Pas encore de séance") { reading = it }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 6.dp)) {
            if (x.activities.isEmpty()) Txt("Aucune séance sur cette période. Le repos fait partie de l’entraînement.", T.Label, tone.soft, Modifier.padding(vertical = 14.dp), glow = true)
            x.activities.take(3).forEachIndexed { i, a -> if (i > 0) Rule(); val s = d.sport(a.sportId); Act(Ic.of(s?.icon ?: "star"), s?.name ?: "Séance", F.dur(a.minutes)) }
        }
        steps.firstOrNull()?.let { Progress(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { m.open(Sheet.ExerciseView(it.exercise.id)) } }
        Gap(8.dp)
    }) {
        val x = r ?: return@PageFrame
        Section("Sport")
        Line("Durée totale", icon = Ic.Timer, detail = gap(x.sportMin, x.previousSportMin, F::dur) ?: "Première période : rien à comparer", value = F.dur(x.sportMin)); Rule()
        Line("Séances", icon = Ic.Run, detail = gap(x.sessions, x.previousSessions) { "$it" }, value = "${x.sessions}"); Rule()
        Line("Jours sans séance", icon = Ic.Leaf, detail = "Ils comptent dans la progression", value = "${x.restDays}")
        x.activities.forEach { a -> Rule(); val s = d.sport(a.sportId); Line(s?.name ?: "Séance", icon = Ic.of(s?.icon ?: "star"), detail = listOfNotNull("${a.sessions} ${if (a.sessions > 1) "séances" else "séance"}", a.distanceM?.let { "${F.km(it)} km" }, if (a.sportId == "velo") F.speed(a.activeWithDistance, a.distanceM)?.let { "$it km/h" } else F.pace(a.activeWithDistance, a.distanceM)?.takeIf { a.sportId != "natation" }?.let { "$it/km" }).joinToString(" · "), value = F.dur(a.minutes)) }
        if (d.profile.weekMinutesGoal > 0 && p == Period.WEEK) { Rule(); Line("Repère de la semaine", icon = Ic.Flag, detail = "Fixé par toi", value = "${x.sportMin} / ${d.profile.weekMinutesGoal} min") }

        if (steps.size > 1) { Section("Sur 14 jours"); steps.drop(1).forEach { Progress(it, Modifier.padding(vertical = 6.dp)) { m.open(Sheet.ExerciseView(it.exercise.id)) } } }
        else if (steps.isEmpty() && d.sets.isNotEmpty()) { Section("Sur 14 jours"); Note("La comparaison apparaît quand un même exercice a été fait à environ deux semaines d’écart, avec la même charge ou le même nombre de répétitions.") }

        Section("Sommeil"); Gap(14.dp)
        val range = Stats.sleepRange(d.profile.age)
        Bars(x.buckets.mapIndexed { i, b -> Point(b.label, x.sleepByBucket[i]?.toDouble(), name(b)) }, MinuteSteps, { "${(it / 60).toInt()} h" }, { F.hm(it.toInt()) }, band = range.first.toDouble()..range.last.toDouble(), goal = d.profile.sleepGoalMin.toDouble(), label = "Sommeil", missing = "Nuit non notée")
        if (x.sleepAvg == null) Note("Aucune nuit notée sur cette période.", Modifier.padding(top = 10.dp)) else {
            Line("Moyenne par nuit", icon = Ic.Moon, detail = gap(x.sleepAvg, x.previousSleepAvg, F::dur), value = F.hm(x.sleepAvg)); Rule()
            Line("Régularité du coucher", icon = Ic.Bars, detail = x.bedAvg?.let { "Autour de ${F.clock(it)}" }, value = x.bedSpread?.let { "± ${F.dur(it)}" } ?: "—"); Rule()
            Line("Énergie au réveil", icon = Ic.Heart, detail = "Ressentie, sur 5", value = x.energyAvg?.let { "%.1f".format(Fr, it) } ?: "—")
        }

        Section("Hydratation"); Gap(14.dp)
        Bars(x.buckets.mapIndexed { i, b -> Point(b.label, x.waterByBucket[i]?.toDouble(), name(b)) }, MlSteps, { F.litersShort(it.toInt()) }, { F.liters(it.toInt()) + " L" }, goal = d.profile.waterGoalMl.takeIf { it > 0 }?.toDouble(), label = "Eau notée", missing = "Rien de noté")
        if (x.waterAvg == null) Note("Aucun verre noté sur cette période.", Modifier.padding(top = 10.dp)) else {
            Line("Moyenne des jours notés", icon = Ic.Drop, detail = gap(x.waterAvg, x.previousWaterAvg) { F.ml(it) }, value = "${F.liters(x.waterAvg)} L"); Rule()
            Line("Jours notés", icon = Ic.Calendar, detail = "Un jour sans note n’est pas compté comme zéro", value = "${x.waterDays}")
            val peak = x.waterByHour.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }
            if (peak != null) { Rule(); Line("Heure où tu notes le plus", icon = Ic.Timer, value = "${peak.index} h – ${peak.index + 1} h") }
        }
        Gap(16.dp); Note("Mesuré : chrono et GPS. Déclaré : ce que tu saisis. Estimé : le sommeil déduit de tes horaires. Objectif : un repère que tu fixes, jamais une obligation.")
    }
}

@Composable
private fun Act(icon: Ic, name: String, value: String) {
    Row(Modifier.fillMaxWidth().height(46.dp), Arrangement.Start, Alignment.CenterVertically) { Icon(icon, 26.dp, LocalTone.current.accent); Spacer(Modifier.width(18.dp)); Txt(name, T.Body, modifier = Modifier.weight(1f), maxLines = 1, glow = true); Txt(value, T.Body, maxLines = 1, glow = true) }
}

/** « 30 kg · 8 → 10 reps » : deux séances comparables, à environ quatorze jours d'écart. */
@Composable
fun Progress(f: Fortnight, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tone = LocalTone.current
    Row(modifier.fillMaxWidth().height(108.dp).tap("${f.exercise.name}, sur ${f.daysApart} jours : ${f.headline()}", depth = .015f, onClick = onClick).pane(26.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Mini(if (f.exercise.art == "banc") "halteres" else f.exercise.art, Modifier.size(118.dp, 84.dp)); Spacer(Modifier.width(12.dp)); Bar(72.dp); Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt("Sur ${f.daysApart} jours", T.Small, tone.soft); Txt(f.exercise.name, T.Item.copy(fontSize = T.Action.fontSize * 1.18f), tone.title, maxLines = 1)
            Txt(f.headline(), T.Body, maxLines = 1); Txt(f.sentence(), T.Small, tone.soft, maxLines = 1)
        }
    }
}
