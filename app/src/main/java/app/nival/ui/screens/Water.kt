package app.nival.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Period
import app.nival.data.Stats
import app.nival.data.date
import app.nival.ui.Header
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.PageFrame
import app.nival.ui.Sheet
import app.nival.ui.kit.Bars
import app.nival.ui.kit.Flakes
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Line
import app.nival.ui.kit.MlSteps
import app.nival.ui.kit.Note
import app.nival.ui.kit.Point
import app.nival.ui.kit.Primary
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.Segments
import app.nival.ui.kit.Toggle
import app.nival.ui.kit.Txt
import app.nival.ui.kit.WaterScene
import app.nival.ui.minuteClock
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T

@Composable
fun WaterPage(m: Model, d: Everything, scroll: ScrollState, active: Boolean) {
    val tone = LocalTone.current; val today = m.today; val list = remember(d.waters, today) { d.waters.filter { it.at.date() == today } }; val ml = list.sumOf { it.ml }; val ask = LocalAsk.current; minuteClock().value
    val vessels = d.containers.sortedBy { it.ml }; val v = d.containers.getOrNull(m.vessel) ?: vessels.firstOrNull(); val at = vessels.indexOf(v)
    PageFrame(active, scroll, scene = { air -> WaterScene(ml, m.pours, air.time, shift = air.scroll, veil = air.veil); Flakes(air.time, count = 8) }, first = {
        Header(m, "Hydratation", null, Ic.Bell, "Rappels et récipients") { m.open(Sheet.Vessels) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterVertically) {
            Icon(Ic.Drop, 52.dp, tone.title, stroke = 1.15f); Spacer(Modifier.width(12.dp)); Rolling(F.liters(ml) + " L", T.Big)
        }
        val since = list.firstOrNull()?.let { System.currentTimeMillis() - it.at }
        Txt(
            when {
                list.isEmpty() -> "Rien de noté aujourd’hui"
                d.profile.waterGoalMl > 0 -> "Repère personnel : ${F.liters(d.profile.waterGoalMl)} L · dernier à ${F.clock(list.first().at)}"
                since != null && since < 60_000 -> "Dernier verre à l’instant"
                else -> "Dernier verre à ${F.clock(list.first().at)}"
            }, T.Label, tone.soft, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 18.dp), 1, glow = true)
        Segments(vessels.map { "${it.ml} ml" }, at, Modifier.padding(horizontal = 20.dp), pane = false, style = T.Body) { m.vessel = d.containers.indexOf(vessels[it]) }
        Gap(14.dp)
        Primary("Ajouter", Modifier.padding(horizontal = 24.dp)) { if (v != null) m.addWater(v.ml, v.name) }
        // Le message « Annuler » prend la place de ce bouton le temps qu'il est affiché.
        val clear by androidx.compose.animation.core.animateFloatAsState(if (m.toast == null) 1f else 0f, label = "place")
        Box(Modifier.fillMaxWidth().height(58.dp).graphicsLayer { alpha = clear }.padding(horizontal = 24.dp), Alignment.Center) { app.nival.ui.kit.Soft("Autre quantité", height = 44.dp, icon = Ic.Tune) { m.open(Sheet.WaterOther) } }
        Gap(10.dp)
    }) {
        Section("Aujourd’hui", action = if (list.isNotEmpty()) "Ajouter" else null) { m.open(Sheet.WaterOther) }
        if (list.isEmpty()) Note("Chaque verre noté apparaît ici avec son heure. Tu peux le corriger ou le supprimer.", Modifier.padding(vertical = 8.dp))
        list.forEach { e -> Line("${e.ml} ml", icon = Ic.of(d.containers.firstOrNull { it.name == e.container }?.icon ?: "glass"), detail = e.container.ifEmpty { "Quantité libre" }, value = F.clock(e.at), chevron = true, onClick = { m.open(Sheet.WaterForm(e)) }); Rule() }

        Section("Cette semaine")
        val r = remember(d.waters, today) { Stats.report(Period.WEEK, today, today, d.workouts, d.sleeps, d.waters, d.feelings) }
        Gap(18.dp)
        Bars(r.buckets.mapIndexed { i, b -> Point(b.label, r.waterByBucket[i]?.toDouble(), F.dayLong(b.span.from)) }, MlSteps, { F.litersShort(it.toInt()) }, { F.liters(it.toInt()) + " L" }, goal = d.profile.waterGoalMl.takeIf { it > 0 }?.toDouble(), label = "Eau notée par jour", missing = "Rien de noté")
        Note(when {
            r.waterAvg == null -> "Aucun verre noté cette semaine."
            r.previousWaterAvg == null -> "${F.liters(r.waterAvg)} L en moyenne sur ${r.waterDays} ${if (r.waterDays > 1) "jours notés" else "jour noté"}."
            else -> "${F.liters(r.waterAvg)} L en moyenne sur les jours notés, contre ${F.liters(r.previousWaterAvg)} L la semaine d’avant."
        }, Modifier.padding(top = 12.dp))

        Section("Rappels")
        d.reminders.filter { it.id.startsWith("eau") }.sortedBy { it.minute }.forEach { q ->
            Line(F.clock(q.minute), icon = Ic.Bell, detail = "Silencieux si un verre a été noté depuis ${q.quietHours} h") {
                Toggle(q.enabled, "Rappel de ${F.clock(q.minute)}") { on -> if (on) ask(listOf(android.Manifest.permission.POST_NOTIFICATIONS)) { g -> if (g.values.all { it }) m.reminder(q.id) { q -> q.copy(enabled = true) } else m.say("Sans notifications, le rappel ne peut pas s’afficher.") } else m.reminder(q.id) { q -> q.copy(enabled = false) } }
            }; Rule()
        }
        Line("Récipients, horaires et repère", icon = Ic.Tune, chevron = true, onClick = { m.open(Sheet.Vessels) })
        Gap(12.dp)
        Note("NIVAL additionne ce que tu notes. L’eau des aliments et tes besoins réels n’y figurent pas : la soif, la chaleur et l’effort comptent davantage qu’un chiffre. Inutile de te forcer.")
    }
}
