package app.nival.ui.screens

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Origin
import app.nival.data.Period
import app.nival.data.SleepSession
import app.nival.data.Stats
import app.nival.ui.Header
import app.nival.ui.Model
import app.nival.ui.PageFrame
import app.nival.ui.Sheet
import app.nival.ui.kit.Bar
import app.nival.ui.kit.Bars
import app.nival.ui.kit.Flakes
import app.nival.ui.kit.Gap
import app.nival.ui.kit.HoldButton
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.LakeScene
import app.nival.ui.kit.Line
import app.nival.ui.kit.MinuteSteps
import app.nival.ui.kit.NightBar
import app.nival.ui.kit.Note
import app.nival.ui.kit.Point
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.Segments
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Txt
import app.nival.ui.kit.tap
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlinx.coroutines.delay
import kotlin.math.abs

val QUALITY = listOf("Très agitée", "Agitée", "Moyenne", "Bonne", "Excellente")

@Composable
fun SleepPage(m: Model, d: Everything, scroll: ScrollState, active: Boolean) {
    val tone = LocalTone.current; val open = d.openNight; val night = d.nightOf(m.day) ?: d.lastNight.takeIf { m.day == m.today }
    PageFrame(active, scroll, scene = { air -> LakeScene(air.time, shift = air.scroll, veil = air.veil); Flakes(air.time, count = 5) }, first = {
        val sub = when { open != null -> if (open.nap) "SIESTE EN COURS" else "NUIT EN COURS"; night == null -> null; else -> F.relative(Stats.nightDate(night), m.today).uppercase() }
        Header(m, if (open?.nap == true) "Ma sieste" else "Ma nuit", sub, Ic.Tune, "Objectif et horaires") { m.open(Sheet.SleepGoal) }
        Spacer(Modifier.weight(1f))
        if (open != null) Running(m, open) else Night(m, night)
        Gap(18.dp)
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(12.dp)) {
            if (open == null) { Soft("Commencer la nuit", Modifier.weight(1f), Ic.Moon, height = 54.dp) { m.startNight() }; Soft("Sieste", icon = Ic.Leaf, height = 54.dp) { m.startNight(true) } }
            else HoldButton("Maintenir au réveil", icon = Ic.Sunrise, warm = true) { m.endNight(open) }
        }
        Gap(14.dp)
    }) { SleepMore(m, d) }
}

@Composable
private fun Night(m: Model, n: SleepSession?) {
    val tone = LocalTone.current; val min = n?.let { Stats.asleepMin(it) }
    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
        Icon(Ic.Moon, 46.dp, tone.title, stroke = 1.2f); Spacer(Modifier.width(14.dp)); Rolling(min?.let(F::hm) ?: "—", T.Big)
    }
    if (n == null || min == null) {
        Txt("Aucune nuit enregistrée", T.Body, tone.soft, Modifier.fillMaxWidth().padding(top = 6.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
        Box(Modifier.fillMaxWidth().padding(top = 14.dp), Alignment.Center) { Soft("Noter une nuit passée", icon = Ic.Pencil) { m.open(Sheet.Night()) } }
        return
    }
    val inBed = Stats.inBedMin(n) ?: min
    Txt(if (inBed != min) "dormi, sur ${F.dur(inBed)} au lit · ${n.origin.label.lowercase()}" else "au lit · ${n.origin.label.lowercase()}", T.Small, tone.soft, Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
    Column(Modifier.padding(horizontal = 26.dp)) {
        NightBar(n.bedAt, n.wakeAt!!, n.asleepAt, n.awakeMin, n.stages)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) { Txt(F.clock(n.bedAt), T.Body); Txt(F.clock(n.wakeAt), T.Body) }
        if (n.stages.isNotEmpty()) Txt("Phases mesurées par ton appareil", T.Tiny, tone.soft, Modifier.padding(top = 4.dp))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 12.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        Column(Modifier.tap("Qualité de la nuit") { m.open(Sheet.Night(n, n.nap)) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Ic.Sunrise, 28.dp, tone.title); Gap(6.dp); Txt(n.quality?.let { QUALITY[it - 1] } ?: "Au réveil", T.Label) }
        Bar(48.dp)
        Column(Modifier.tap("Énergie au réveil") { m.open(Sheet.Night(n, n.nap)) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Ic.Heart, 28.dp, tone.title); Gap(6.dp); Txt(n.energy?.let { ENERGY[it - 1] } ?: "Énergie", T.Label) }
        Round(Ic.Pencil, "Corriger cette nuit", plain = true) { m.open(Sheet.Night(n, n.nap)) }
    }
}

@Composable
private fun Running(m: Model, n: SleepSession) {
    val tone = LocalTone.current
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(20_000); value = System.currentTimeMillis() } }
    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) { Icon(Ic.Moon, 46.dp, tone.title, stroke = 1.2f); Spacer(Modifier.width(14.dp)); Rolling(F.hm(((now - n.bedAt) / 60_000).toInt()), T.Big) }
    Txt("Au lit depuis ${F.clock(n.bedAt)}. Tu peux fermer l’app : seule l’heure est retenue.", T.Label, tone.soft, Modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 8.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) { Soft("Corriger l’heure", icon = Ic.Pencil, height = 44.dp) { m.open(Sheet.Night(n, n.nap)) }; Soft("Annuler", icon = Ic.Undo, height = 44.dp) { m.removeNight(n) } }
}

@Composable
private fun SleepMore(m: Model, d: Everything) {
    val tone = LocalTone.current; val spans = listOf(Period.WEEK, Period.TWO, Period.MONTH, Period.QUARTER); var i by remember { mutableStateOf(0) }; val p = spans[i]
    val r = remember(d.sleeps, d.feelings, p, m.today) { Stats.report(p, m.today, m.today, d.workouts, d.sleeps, d.waters, d.feelings) }; val range = Stats.sleepRange(d.profile.age)
    Section("Mes nuits"); Segments(listOf("7 j", "14 j", "30 j", "90 j"), i) { i = it }; Gap(40.dp)
    Bars(r.buckets.mapIndexed { k, b -> Point(b.label, r.sleepByBucket[k]?.toDouble(), if (b.span.days == 1) F.dayLong(b.span.from) else F.range(b.span.from, b.span.to)) }, MinuteSteps, { "${(it / 60).toInt()} h" }, { F.hm(it.toInt()) },
        band = range.first.toDouble()..range.last.toDouble(), goal = d.profile.sleepGoalMin.toDouble(), label = "Sommeil par nuit", missing = "Nuit non notée")
    Txt("Zone claire : repère de ${range.first / 60} à ${range.last / 60} h à ton âge. Pointillé : ton objectif.", T.Tiny, tone.soft, Modifier.padding(top = 8.dp, bottom = 8.dp))
    if (r.sleepAvg == null) Note("Aucune nuit notée sur cette période.") else {
        Line("Sommeil moyen", icon = Ic.Moon, detail = r.previousSleepAvg?.let { q -> val x = r.sleepAvg - q; if (abs(x) < 5) "Stable par rapport à la période précédente" else "${if (x > 0) "+" else "−"}${F.dur(abs(x))} par rapport à la période précédente" } ?: "Pas encore de période à comparer", value = F.hm(r.sleepAvg)); Rule()
        r.inBedAvg?.let { Line("Temps au lit", icon = Ic.Timer, value = F.hm(it)); Rule() }
        r.bedAvg?.let { Line("Coucher habituel", icon = Ic.Moon, value = F.clock(it)); Rule() }
        r.wakeAvg?.let { Line("Réveil habituel", icon = Ic.Sunrise, value = F.clock(it)); Rule() }
        Line("Régularité", icon = Ic.Bars, detail = if (r.bedSpread == null) "Il faut au moins trois nuits" else if (r.bedSpread <= 30) "Horaires réguliers" else "Des horaires plus stables aident à mieux récupérer", value = r.bedSpread?.let { "± ${F.dur(it)}" } ?: "—")
    }
    Section("Historique", action = "Ajouter") { m.open(Sheet.Night()) }
    var more by remember { mutableStateOf(false) }; val all = d.sleeps.filter { it.wakeAt != null }
    if (all.isEmpty()) Note("Commence une nuit ce soir, ou note celle d’hier. Une heure de coucher et une heure de réveil suffisent.")
    all.take(if (more) 90 else 5).forEach { s ->
        Line(F.relative(Stats.nightDate(s), m.today), icon = if (s.nap) Ic.Leaf else Ic.Moon, detail = "${if (s.nap) "Sieste · " else ""}${F.clock(s.bedAt)} – ${F.clock(s.wakeAt!!)}${if (s.origin == Origin.IMPORTED) " · importé" else ""}", value = F.hm(Stats.asleepMin(s) ?: 0), chevron = true, onClick = { m.open(Sheet.Night(s, s.nap)) }); Rule()
    }
    if (all.size > 5) Box(Modifier.fillMaxWidth().padding(top = 12.dp), Alignment.Center) { Soft(if (more) "Réduire" else "Tout afficher") { more = !more } }
    Section("Repères")
    Note("De 13 à 18 ans, l’American Academy of Sleep Medicine recommande 8 à 10 heures de sommeil par 24 heures, de façon régulière. Après une nuit courte, le bon réflexe est de se coucher plus tôt, sans rogner davantage. NIVAL ne pose aucun diagnostic : si tu dors mal depuis plusieurs semaines, parles-en à un adulte ou à un médecin.")
}
