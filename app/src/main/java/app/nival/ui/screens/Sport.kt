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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.nival.R
import app.nival.data.Everything
import app.nival.data.Exercise
import app.nival.data.F
import app.nival.data.PlanItem
import app.nival.data.Sport
import app.nival.data.SportKind
import app.nival.data.Stats
import app.nival.data.UserPreferences
import app.nival.data.date
import app.nival.engine.Live
import app.nival.ui.Air
import app.nival.ui.Header
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.PageFrame
import app.nival.ui.Sheet
import app.nival.ui.elapsed
import app.nival.ui.kit.Bar
import app.nival.ui.kit.Flakes
import app.nival.ui.kit.Gap
import app.nival.ui.kit.HoldButton
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Landscape
import app.nival.ui.kit.Line
import app.nival.ui.kit.Mini
import app.nival.ui.kit.Note
import app.nival.ui.kit.Primary
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.SlideToStart
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stage
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.Txt
import app.nival.ui.kit.pane
import app.nival.ui.kit.tap
import app.nival.ui.start
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T

@Composable
fun SportPage(m: Model, d: Everything, prefs: UserPreferences, live: Live?, scroll: ScrollState, active: Boolean) {
    val lifting = live?.takeIf { it.kind == SportKind.STRENGTH }; val sport = d.sport(lifting?.sportId ?: prefs.sportId) ?: d.sports.firstOrNull() ?: return
    PageFrame(active, scroll, scene = { air ->
        Landscape(if (sport.kind == SportKind.STRENGTH) R.drawable.bg_sport else R.drawable.bg_matin, shift = { air.tilt().let { t -> Offset(t.x * -5f, t.y * -4f - air.scroll() * .28f) } }, veil = air.veil, mist = if (sport.kind == SportKind.STRENGTH) null else air.time)
        Flakes(air.time, count = 9)
    }, first = { air ->
        Header(m, "Ma séance", null, Ic.of(sport.icon), "Choisir un sport") { m.open(Sheet.Sports) }
        if (sport.kind == SportKind.STRENGTH) Strength(m, d, sport, lifting, air) else {
            val list = remember(d.sports, sport.id) { rail(d, sport.id) }; val i = list.indexOfFirst { it.id == sport.id }.coerceAtLeast(0); val ask = LocalAsk.current
            Txt(lastOf(m, d, sport), T.Label, LocalTone.current.soft, Modifier.padding(horizontal = 24.dp).padding(top = 6.dp), 2, glow = true)
            Stage(list, i, air.time, air.tilt, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp)) { m.pickSport(list[it].id) }
            Dots(list.size, i, Modifier.align(Alignment.CenterHorizontally))
            PlanRow(sport, Modifier.padding(horizontal = 24.dp)) { m.open(Sheet.Plan) }
            Box(Modifier.padding(horizontal = 20.dp)) { if (live != null) Primary("Reprendre la séance", icon = Ic.Arrow) { m.immersed = true } else SlideToStart("Glisser pour démarrer", simple = prefs.tapToStart) { start(m, sport.id, ask) } }
            Row(Modifier.fillMaxWidth().height(70.dp).padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Soft("Fractionné", Modifier.weight(1f), Ic.Timer) { m.open(Sheet.Fractions) }; Soft("Noter", Modifier.weight(1f), Ic.Pencil) { m.open(Sheet.WorkoutForm(sport.id)) }
            }
        }
    }) { SportMore(m, d, sport, live) }
}

private fun lastOf(m: Model, d: Everything, s: Sport): String {
    val w = d.workouts.firstOrNull { it.sportId == s.id } ?: return "${s.name} · première séance"
    return "Dernière : ${F.relative(w.startedAt.date(), m.today).lowercase()} · ${F.dur(Stats.minutes(w))}" + (w.distanceM?.let { " · ${F.km(it)} km" } ?: "")
}

/** L'exercice, sa série, sa charge : valider prend un appui. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.Strength(m: Model, d: Everything, sport: Sport, live: Live?, air: Air) {
    val tone = LocalTone.current; val h = LocalHaptics.current
    val template = d.templates.firstOrNull { it.id == live?.templateId } ?: d.templates.firstOrNull { it.name == sport.type } ?: d.templates.firstOrNull()
    val plan = live?.plan ?: remember(template, d.exercises) { m.plan(template) }; var idle by remember(template?.id) { mutableStateOf(0) }
    val at = (live?.index ?: idle).coerceIn(0, (plan.size - 1).coerceAtLeast(0)); val item = plan.getOrNull(at); val ex = d.exercises.firstOrNull { it.id == item?.exerciseId }
    if (item == null || ex == null) {
        Spacer(Modifier.weight(1f)); Txt("Ce programme est vide.", T.Body, modifier = Modifier.align(Alignment.CenterHorizontally)); Gap(12.dp)
        Primary("Choisir des exercices", Modifier.padding(horizontal = 24.dp)) { if (template != null) m.open(Sheet.ProgramForm(template)) else m.open(Sheet.Programs) }; Spacer(Modifier.weight(1f)); return
    }
    fun move(k: Int) { val n = ((at + k) % plan.size + plan.size) % plan.size; h.tab(); if (live != null) m.engine.goTo(n) else idle = n }
    val done = live?.doneFor(ex.id) ?: 0; val over = done >= item.sets; val all = live != null && plan.all { live.doneFor(it.exerciseId) >= it.sets }
    // Valeurs proposées : la série précédente, sinon la dernière fois, sinon le programme. Jamais une hausse.
    val prior = live?.sets?.lastOrNull { it.exerciseId == ex.id }; val past = m.lastSet(ex.id)
    var kg by remember(ex.id, live?.uid) { mutableStateOf(prior?.weightKg ?: past?.weightKg ?: item.weightKg) }; var reps by remember(ex.id, live?.uid) { mutableStateOf(prior?.reps ?: past?.reps ?: item.reps) }

    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        if (live == null) Txt("${template?.name ?: ""} · ${F.many(plan.size, "exercice")}", T.Label, tone.text, Modifier.tap("Choisir un programme") { m.open(Sheet.Programs) }.padding(vertical = 8.dp), 1, glow = true)
        else {
            val t by elapsed(m, live.ticker); Txt("${live.type} · ${F.chrono(t)}", T.Label.copy(fontFeatureSettings = "tnum"), tone.soft, Modifier.weight(1f), 1, glow = true)
            Round(if (live.ticker.running) Ic.Pause else Ic.Play, if (live.ticker.running) "Mettre en pause" else "Reprendre", size = 40.dp, icon = 20.dp) { if (live.ticker.running) m.engine.pause() else m.engine.resume() }
        }
    }
    // Le même décor pour tous, l'objet change avec l'exercice.
    val stage = remember(plan, d.exercises) { plan.map { p -> val e = d.exercises.first { it.id == p.exerciseId }; Sport(e.name + p.exerciseId, e.name, SportKind.STRENGTH, "dumbbell", if (e.art == "banc") "halteres" else e.art, 0) } }
    Stage(stage, at, air.time, air.tilt, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp)) { val n = it; if (live != null) m.engine.goTo(n) else idle = n }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Round(Ic.Prev, "Exercice précédent", plain = true, icon = 20.dp, color = tone.accent) { move(-1) }
        Txt(ex.name, T.Item.copy(fontSize = T.Item.fontSize * 1.12f), tone.text, Modifier.weight(1f).tap("${ex.name}, voir l’historique", depth = .02f) { m.open(Sheet.ExerciseView(ex.id)) }, 1, androidx.compose.ui.text.style.TextAlign.Center, glow = true)
        Round(Ic.Next, "Exercice suivant", plain = true, icon = 20.dp, color = tone.accent) { move(1) }
    }
    Row(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp).testTag("serie"), verticalAlignment = Alignment.CenterVertically) {
        if (over) Txt("${item.sets} séries faites", T.Body, glow = true) else { Txt("Série ", T.Body, glow = true); Txt("${done + 1}", T.Item, tone.accent, Modifier.padding(horizontal = 3.dp)); Txt(" sur ${item.sets}", T.Body, glow = true) }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Stepper(F.kg(kg), if (ex.bodyweight) "kg lest" else "kg", "la charge", Modifier.weight(1f), tight = true, onMinus = { kg = (kg - ex.stepKg).coerceAtLeast(0.0) }) { kg = (kg + ex.stepKg).coerceAtMost(400.0) }
        Spacer(Modifier.width(9.dp)); Bar(34.dp); Spacer(Modifier.width(9.dp))
        val seconds = ex.name == "Gainage"
        Stepper("$reps", if (seconds) "s" else "reps", if (seconds) "la durée" else "les répétitions", Modifier.weight(1f), tight = true, onMinus = { reps = (reps - if (seconds) 5 else 1).coerceAtLeast(1) }) { reps = (reps + if (seconds) 5 else 1).coerceAtMost(999) }
    }
    Gap(14.dp)
    Box(Modifier.padding(horizontal = 24.dp)) {
        if (all) HoldButton("Maintenir pour terminer", icon = Ic.Flag) { m.finish() }
        else Primary(if (over) "Exercice suivant" else "Valider la série", Modifier.testTag("valider"), if (over) Ic.Arrow else Ic.Check) {
            if (over) { val n = plan.indices.firstOrNull { (live?.doneFor(plan[it].exerciseId) ?: 0) < plan[it].sets } ?: 0; m.engine.goTo(n) }
            else {
                if (live == null) { m.begin(sport, template = template); m.engine.goTo(at) }
                m.validate(item, reps, kg)
                val l = m.engine.live.value; if (l != null && l.doneFor(ex.id) >= item.sets) { val n = (1 until plan.size).map { (at + it) % plan.size }.firstOrNull { l.doneFor(plan[it].exerciseId) < plan[it].sets }; if (n != null) m.engine.goTo(n) }
                m.open(Sheet.Timer)
            }
        }
    }
    Gap(12.dp)
}

@Composable
private fun SportMore(m: Model, d: Everything, sport: Sport, live: Live?) {
    val tone = LocalTone.current
    if (live != null && live.kind == SportKind.STRENGTH) {
        Section("Séries validées", action = if (live.sets.isNotEmpty()) "Annuler la dernière" else null) { m.engine.undoSet(); m.say("Dernière série retirée") }
        if (live.sets.isEmpty()) Note("Aucune pour l’instant.")
        live.sets.asReversed().take(12).forEach { s -> val e = d.exercises.firstOrNull { it.id == s.exerciseId }; Line(e?.name ?: "Exercice", detail = F.clock(s.at), value = setText(e, s.reps, s.weightKg)); Rule() }
        Gap(16.dp); HoldButton("Maintenir pour terminer", icon = Ic.Flag) { m.finish() }
    }
    if (sport.kind == SportKind.STRENGTH) {
        Section("Programmes", action = "Gérer") { m.open(Sheet.Programs) }
        d.templates.take(4).forEach { t -> val n = remember(t, d.exercises) { m.plan(t) }; Line(t.name, icon = if (t.name == sport.type) Ic.Check else Ic.Dumbbell, detail = n.take(3).joinToString { p -> d.exercises.first { it.id == p.exerciseId }.name } + if (n.size > 3) "…" else "", value = "${n.size}", onClick = { if (live == null) m.saveSport(sport.copy(type = t.name)) else m.say("Termine la séance en cours pour changer de programme.") }); Rule() }
        Section("Exercices", action = "Tous") { m.open(Sheet.Exercises) }
        val used = remember(d.sets, d.exercises) { d.sets.asReversed().map { it.exerciseId }.distinct().mapNotNull { id -> d.exercises.firstOrNull { it.id == id } }.ifEmpty { d.exercises }.take(4) }
        used.forEach { e -> ExerciseLine(m, d, e); Rule() }
    }
    Section("Outils")
    Line("Minuteur", icon = Ic.Timer, detail = "Cadran réglable au doigt", chevron = true, onClick = { m.open(Sheet.Timer) }); Rule()
    Line("Fractionné", icon = Ic.Bars, detail = "Échauffement, efforts, récupérations, retour au calme", chevron = true, onClick = { m.open(Sheet.Fractions) }); Rule()
    Line("Noter une séance passée", icon = Ic.Pencil, chevron = true, onClick = { m.open(Sheet.WorkoutForm(sport.id)) }); Rule()
    Line("Réglages de ${sport.name}", icon = Ic.Tune, detail = "Type, durée, GPS, champs", chevron = true, onClick = { m.open(Sheet.Plan) })

    val best = d.records.filter { it.scope == "sport:${sport.id}" }
    if (best.isNotEmpty()) { Section("Record personnel"); best.forEach { r -> Line("Plus longue distance", icon = Ic.Medal, detail = F.relative(r.at.date(), m.today), value = r.detail) } }
    if (sport.kind == SportKind.CLIMB) Grades(d, sport)

    Section("Historique")
    val list = remember(d.workouts, sport.id) { d.workouts.filter { it.sportId == sport.id } }; var more by remember(sport.id) { mutableStateOf(false) }
    if (list.isEmpty()) Note("Tes séances de ${sport.name.lowercase()} apparaîtront ici.")
    list.take(if (more) 100 else 5).forEach { w -> Line(w.type, icon = Ic.of(sport.icon), detail = F.relative(w.startedAt.date(), m.today) + (w.distanceM?.let { " · ${F.km(it)} km" } ?: ""), value = F.dur(Stats.minutes(w)), chevron = true, onClick = { m.open(Sheet.WorkoutView(w.uid)) }); Rule() }
    if (list.size > 5) Box(Modifier.fillMaxWidth().padding(top = 12.dp), Alignment.Center) { Soft(if (more) "Réduire" else "Tout afficher") { more = !more } }
    Gap(16.dp); Note("Une douleur vive, un vertige ou une gêne à respirer ? Arrête la séance et parles-en à un adulte. Les jours de repos font partie du programme.")
}

fun setText(e: Exercise?, reps: Int, kg: Double): String = if (e?.bodyweight == true && kg == 0.0) (if (e.name == "Gainage") "$reps s" else "$reps reps") else "${F.kg(kg)} kg × $reps"

@Composable
fun ExerciseLine(m: Model, d: Everything, e: Exercise, onClick: () -> Unit = { m.open(Sheet.ExerciseView(e.id)) }) {
    val last = remember(d.sets, e.id) { d.sets.lastOrNull { it.exerciseId == e.id } }
    Row(Modifier.fillMaxWidth().height(68.dp).tap(e.name, depth = .012f, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Mini(e.art, Modifier.size(60.dp, 52.dp)); Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { Txt(e.name, T.Body, maxLines = 1); Txt(e.muscle, T.Small, LocalTone.current.soft, maxLines = 1) }
        Txt(last?.let { setText(e, it.reps, it.weightKg) } ?: "—", T.Label, LocalTone.current.soft, maxLines = 1); Spacer(Modifier.width(8.dp)); Icon(Ic.Next, 18.dp, LocalTone.current.soft)
    }
}

/** Voies et blocs réussis, par cotation. */
@Composable
private fun Grades(d: Everything, s: Sport) {
    val sent = remember(d.workouts) { d.workouts.filter { it.sportId == s.id }.flatMap { extraOf(it).climbs }.filter { it.sent }.groupingBy { it.style + " " + it.grade }.eachCount().toList().sortedByDescending { it.first } }
    if (sent.isEmpty()) return
    Section("Cotations réussies"); sent.take(6).forEach { (g, n) -> Line(g, icon = Ic.Climb, value = "$n"); Rule() }
}
