package app.nival.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Json
import app.nival.data.SportKind
import app.nival.data.UserPreferences
import app.nival.data.WaterContainer
import app.nival.data.WaterEntry
import app.nival.data.date
import app.nival.data.ms
import app.nival.data.time
import app.nival.engine.Intervals
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.kit.Chip
import app.nival.ui.kit.Field
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Line
import app.nival.ui.kit.LocalOpen
import app.nival.ui.kit.Note
import app.nival.ui.kit.Primary
import app.nival.ui.kit.RestDial
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.TimeWheel
import app.nival.ui.kit.Title
import app.nival.ui.kit.Toggle
import app.nival.ui.kit.Txt
import app.nival.ui.kit.ambientTime
import app.nival.ui.kit.tap
import app.nival.ui.remaining
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString

@Composable
fun ColumnScope.SheetContent(m: Model, d: Everything, prefs: UserPreferences, s: Sheet) {
    when (s) {
        Sheet.Calendar -> CalendarSheet(m, d)
        Sheet.Plan -> PlanSheet(m, d, prefs)
        Sheet.Sports -> SportsSheet(m, d, prefs)
        is Sheet.SportForm -> SportForm(m, d, s.sport)
        is Sheet.WorkoutForm -> WorkoutForm(m, d, s.sportId, s.edit)
        is Sheet.WorkoutView -> WorkoutView(m, d, s.uid)
        Sheet.WaterOther -> WaterOther(m)
        is Sheet.WaterForm -> WaterForm(m, s.entry)
        Sheet.Vessels -> Vessels(m, d)
        is Sheet.Night -> NightForm(m, d, s)
        Sheet.SleepGoal -> SleepGoal(m, d)
        Sheet.Exercises -> ExercisesSheet(m, d)
        is Sheet.ExerciseForm -> ExerciseForm(m, d, s.edit)
        is Sheet.ExerciseView -> ExerciseView(m, d, s.id)
        Sheet.Programs -> ProgramsSheet(m, d, prefs)
        is Sheet.ProgramForm -> ProgramForm(m, d, s.edit)
        Sheet.Timer -> TimerSheet(m)
        Sheet.Fractions -> FractionsSheet(m, d, prefs)
        Sheet.Assistant -> AssistantSheet(m, d, prefs)
        Sheet.Settings -> SettingsSheet(m, d, prefs)
        Sheet.Privacy -> PrivacySheet(m, d, prefs)
    }
}

@Composable
fun Head(title: String, sub: String? = null) { Title(title, Modifier.padding(top = 4.dp), T.Head); if (sub != null) Note(sub, Modifier.padding(top = 4.dp)); Gap(16.dp) }

@Composable
fun Drop(label: String, onClick: () -> Unit) { Box(Modifier.fillMaxWidth().padding(top = 10.dp), Alignment.Center) { Row(Modifier.height(48.dp).tap(label, onClick = onClick).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) { val c = LocalTone.current.accent; Icon(Ic.Trash, 20.dp, c); Spacer(Modifier.width(10.dp)); Txt(label, T.Label, c) } } }

@Composable
fun Chips(options: List<String>, selected: String?, onPick: (String) -> Unit) { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), Arrangement.spacedBy(8.dp)) { options.forEach { Chip(it, it == selected) { onPick(it) } } } }

@Composable
fun Switch(title: String, on: Boolean, detail: String? = null, icon: Ic? = null, onChange: (Boolean) -> Unit) = Line(title, icon = icon, detail = detail) { Toggle(on, title, onChange) }

// Calendrier

@Composable
private fun CalendarSheet(m: Model, d: Everything) {
    val tone = LocalTone.current; val h = LocalHaptics.current; var month by remember { mutableStateOf(YearMonth.from(m.day)) }; val marks = remember(d.workouts, d.sleeps, d.waters) { m.marks(d) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Title(F.month(month.atDay(1)), Modifier.weight(1f), T.Head)
        Round(Ic.Prev, "Mois précédent", plain = true, icon = 20.dp) { month = month.minusMonths(1) }; Round(Ic.Next, "Mois suivant", plain = true, icon = 20.dp) { if (month < YearMonth.from(m.today)) month = month.plusMonths(1) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp)) { "LMMJVSD".forEach { Txt(it.toString(), T.Small, tone.soft, Modifier.weight(1f), align = TextAlign.Center) } }
    val lead = month.atDay(1).dayOfWeek.value - 1; val cells = lead + month.lengthOfMonth()
    for (row in 0 until (cells + 6) / 7) Row(Modifier.fillMaxWidth()) {
        for (c in 0..6) { val n = row * 7 + c - lead + 1; Box(Modifier.weight(1f).aspectRatio(.98f), Alignment.Center) { if (n in 1..month.lengthOfMonth()) {
            val day = month.atDay(n); val on = day == m.day; val future = day > m.today; val k = marks[day] ?: 0
            Box(Modifier.size(46.dp).tap("${F.dayLong(day)}${if (k and 1 != 0) ", sport" else ""}${if (k and 2 != 0) ", sommeil" else ""}${if (k and 4 != 0) ", eau" else ""}", !future, haptic = false) { h.tab(); m.day = day; m.close() }.drawBehind {
                if (on) { drawCircle(C.Bordeaux); drawCircle(Color.White.copy(alpha = .4f), size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.dp.toPx())) } else if (day == m.today) drawCircle(tone.accent, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.2.dp.toPx()))
                val dots = listOf(1, 2, 4).filter { k and it != 0 }
                dots.forEachIndexed { i, _ -> drawCircle(if (on) Color.White else tone.accent, 1.7.dp.toPx(), Offset(center.x + (i - (dots.size - 1) / 2f) * 6.dp.toPx(), size.height * .80f)) }
            }, Alignment.Center) { Txt("$n", T.Body, if (on) C.Ivory else if (future) tone.soft.copy(alpha = .4f) else tone.text) }
        } } }
    }
    Note("Un point par donnée du jour : sport, sommeil, eau.", Modifier.padding(top = 10.dp)); Gap(14.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Aujourd’hui", Modifier.weight(1f), Ic.Sun) { m.day = m.today; m.close() }; Soft("Réglages", Modifier.weight(1f), Ic.Tune) { m.open(Sheet.Settings) } }
}

// Minuteurs

@Composable
private fun TimerSheet(m: Model) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val motion = LocalMotion.current; val now by m.engine.timer.collectAsStateWithLifecycle(); val open = LocalOpen.current; val last = remember { arrayOf(now) }; if (open) last[0] = now; val timer = last[0]; val live by m.engine.live.collectAsStateWithLifecycle()
    var set by remember { mutableLongStateOf(90_000L) }; val t = timer; val running = t?.ticker?.running == true; val beat = ambientTime(running, if (motion.light) 4 else 24); var was by remember { mutableStateOf(false) }
    val sec = if (t != null) { val l by remaining(m, t); (l + 999) / 1000 } else set / 1000
    LaunchedEffect(t == null) { if (t != null) was = true else if (was) { was = false; if (live?.kind == SportKind.STRENGTH) { delay(650); m.close() } } }
    // Les cinq dernières secondes montent en présence, du souffle à la vibration nette.
    LaunchedEffect(sec, running) { if (running && sec in 1..5) h.charge((6 - sec) / 6f) }
    fun left(): Float { beat.value; val x = m.engine.timer.value ?: return if (t != null) 0f else set.toFloat(); return x.left(m.engine.now()).toFloat() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Title(if (t == null) "Minuteur" else if (t.rest) "Repos" else "Minuteur", Modifier.weight(1f), T.Head); if (t != null) Soft(if (t.rest) "Passer" else "Arrêter", height = 44.dp) { was = false; m.engine.stopTimer(); m.close() } }
    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), Alignment.Center) {
        val u = if (running && sec <= 5) (6 - sec) / 5f else 0f; val swell by androidx.compose.animation.core.animateFloatAsState(1f + .018f * u, androidx.compose.animation.core.spring(.4f, 500f), label = "fin")
        RestDial(::left, t?.totalMs ?: set, { u }, Modifier.fillMaxWidth(.88f).graphicsLayer { scaleX = swell; scaleY = swell }, onTurn = { delta -> if (m.engine.timer.value != null) m.engine.shiftTimer(delta) else set = (set + delta).coerceIn(5_000, 3_600_000) }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val s = sec.toInt(); Rolling("%d:%02d".format(s / 60, s % 60), T.Big.copy(fontFeatureSettings = "tnum,lnum"), up = false, color = { if (u > 0) C.Ruby else C.Ink })
                Txt(if (t == null) "tourne la couronne" else if (!running) "en pause" else if (t.rest) "de repos" else "restant", T.Small, Color(0xFF4A5070))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Soft("− 15 s", Modifier.weight(1f), height = 56.dp) { if (t != null) m.engine.shiftTimer(-15_000) else set = (set - 15_000).coerceAtLeast(5_000) }
        Round(if (running) Ic.Pause else Ic.Play, if (t == null) "Démarrer" else if (running) "Pause" else "Reprendre", Modifier.testTag("minuteur"), 72.dp, 32.dp, color = tone.accent) { if (t == null) { h.start(); m.engine.startTimer(set, false) } else m.engine.toggleTimer() }
        Soft("+ 15 s", Modifier.weight(1f), height = 56.dp) { if (t != null) m.engine.shiftTimer(15_000) else set = (set + 15_000).coerceAtMost(3_600_000) }
    }
    if (t == null) { Gap(8.dp); Chips(listOf("0:30", "1:00", "1:30", "2:00", "3:00", "5:00", "10:00"), "%d:%02d".format(set / 60000, set / 1000 % 60)) { val (a, b) = it.split(':').map(String::toInt); set = (a * 60 + b) * 1000L } }
    Note(if (t?.rest == true) "Reprends quand tu te sens prêt : quelques secondes de plus ne changent rien au résultat." else "Le minuteur continue écran verrouillé et te prévient à la fin.", Modifier.padding(top = 10.dp))
}

@Composable
private fun FractionsSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val ask = LocalAsk.current; var v by remember { mutableStateOf(runCatching { Json.decodeFromString<Intervals>(prefs.intervals) }.getOrDefault(Intervals())) }; val sport = d.sport(prefs.sportId)?.takeIf { it.kind != SportKind.STRENGTH } ?: d.sport("course") ?: d.sports.first()
    Head("Fractionné", "${sport.name} · ${F.dur((v.totalMs / 60_000).toInt())} au total")
    Chips(listOf("1 min / 1 min", "30 s / 30 s", "Rounds 3 min", "400 m"), null) { v = when (it) { "1 min / 1 min" -> Intervals(600, 60, 60, 8, 300); "30 s / 30 s" -> Intervals(600, 30, 30, 10, 300); "Rounds 3 min" -> Intervals(300, 180, 60, 5, 180); else -> Intervals(600, 90, 90, 6, 300) } }
    @Composable fun row(label: String, value: Int, step: Int, range: IntRange, set: (Int) -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Txt(label, T.Body, modifier = Modifier.weight(1f)); Stepper(F.chrono(value * 1000L), "", label.lowercase(), Modifier.width(186.dp), 54.dp, { set((value - step).coerceIn(range)) }) { set((value + step).coerceIn(range)) } } }
    row("Échauffement", v.warmSec, 30, 0..1800) { v = v.copy(warmSec = it) }; row("Effort", v.workSec, 5, 5..1800) { v = v.copy(workSec = it) }; row("Récupération", v.restSec, 5, 0..1800) { v = v.copy(restSec = it) }
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Txt("Répétitions", T.Body, modifier = Modifier.weight(1f)); Stepper("${v.rounds}", "", "les répétitions", Modifier.width(186.dp), 54.dp, { v = v.copy(rounds = (v.rounds - 1).coerceAtLeast(1)) }) { v = v.copy(rounds = (v.rounds + 1).coerceAtMost(40)) } }
    row("Retour au calme", v.coolSec, 30, 0..1800) { v = v.copy(coolSec = it) }
    if (v.warmSec < 180) Note("Moins de trois minutes d’échauffement : commence doucement les premières répétitions.", Modifier.padding(top = 6.dp))
    Gap(18.dp); Primary("Démarrer", icon = Ic.Arrow) { m.set { it.copy(intervals = Json.encodeToString(v)) }; m.haptics.start(); m.sheets.clear(); m.begin(sport, v); if (sport.gps) ask(listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION, android.Manifest.permission.POST_NOTIFICATIONS)) { g -> m.engine.track(g[android.Manifest.permission.ACCESS_FINE_LOCATION] == true) } }
}

// Eau

@Composable
private fun WaterOther(m: Model) {
    var ml by remember { mutableIntStateOf(200) }; val now = remember { LocalTime.now() }; var min by remember { mutableIntStateOf(now.hour * 60 + now.minute) }; var later by remember { mutableStateOf(false) }
    Head("Autre quantité"); Stepper("$ml", "ml", "la quantité", Modifier.fillMaxWidth(), 72.dp, { ml = (ml - 10).coerceAtLeast(10) }) { ml = (ml + 10).coerceAtMost(3000) }
    Chips(listOf("100", "200", "330", "400", "750", "1000"), "$ml") { ml = it.toInt() }
    Switch("Bu plus tôt", later, "Pour noter un oubli d’aujourd’hui") { later = it }
    if (later) Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeWheel(min, "Heure") { min = it } }
    Gap(14.dp)
    Primary("Ajouter $ml ml", icon = Ic.Drop) { val at = if (later) m.today.atTime(min / 60, min % 60).ms() else System.currentTimeMillis(); if (at > System.currentTimeMillis() + 60_000) { m.haptics.error(); m.say("Cette heure n’est pas encore passée.") } else { m.addWater(ml, "", at); m.close() } }
}

@Composable
private fun WaterForm(m: Model, e: WaterEntry) {
    var ml by remember { mutableIntStateOf(e.ml) }; val t = remember { e.at.time() }; var min by remember { mutableIntStateOf(t.hour * 60 + t.minute) }
    Head("Corriger", F.dayLong(e.at.date())); Stepper("$ml", "ml", "la quantité", Modifier.fillMaxWidth(), 72.dp, { ml = (ml - 10).coerceAtLeast(10) }) { ml = (ml + 10).coerceAtMost(3000) }
    Gap(12.dp); Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeWheel(min, "Heure") { min = it } }; Gap(12.dp)
    Primary("Enregistrer", icon = Ic.Check) { val at = e.at.date().atTime(min / 60, min % 60).ms(); if (at > System.currentTimeMillis() + 60_000) { m.haptics.error(); m.say("Cette heure n’est pas encore passée.") } else { m.updateWater(e.copy(ml = ml, at = at)); m.haptics.confirm(); m.close() } }
    Drop("Supprimer") { m.removeWater(e); m.close() }
}

@Composable
private fun Vessels(m: Model, d: Everything) {
    var edit by remember { mutableStateOf<WaterContainer?>(null) }
    Head("Eau", "Récipients, repère et rappels.")
    d.containers.forEach { c ->
        if (edit?.id == c.id) VesselForm(m, edit!!, d.containers.size > 1) { edit = null } else Line(c.name, icon = Ic.of(c.icon), value = "${c.ml} ml", chevron = true, onClick = { edit = c }); Rule()
    }
    if (edit?.id == 0L) VesselForm(m, edit!!, false) { edit = null } else if (d.containers.size < 5) Line("Ajouter un récipient", icon = Ic.Plus, onClick = { edit = WaterContainer(name = "", ml = 300, icon = "glass", position = d.containers.size) })
    Section("Repère personnel"); Note("Facultatif. Il trace une ligne sur le graphique, rien d’autre. Tes besoins varient avec la chaleur, l’effort et l’alimentation.")
    Gap(10.dp); val g = d.profile.waterGoalMl
    Stepper(if (g == 0) "Aucun" else F.liters(g), if (g == 0) "" else "L", "le repère", Modifier.fillMaxWidth(), 60.dp, { m.profile { p -> p.copy(waterGoalMl = if (p.waterGoalMl <= 1000) 0 else p.waterGoalMl - 100) } }) { m.profile { p -> p.copy(waterGoalMl = if (p.waterGoalMl == 0) 1000 else (p.waterGoalMl + 100).coerceAtMost(3000)) } }
    Section("Heures des rappels")
    d.reminders.filter { it.id.startsWith("eau") }.sortedBy { it.id }.forEach { r -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Txt(r.label, T.Body, modifier = Modifier.weight(1f)); TimeWheel(r.minute, r.label, step = 15) { v -> m.reminder(r.id) { r -> r.copy(minute = v) } } }; Rule() }
    Note("Un rappel se tait si tu as noté un verre dans les deux dernières heures.", Modifier.padding(top = 8.dp))
}

@Composable
private fun VesselForm(m: Model, c: WaterContainer, removable: Boolean, onDone: () -> Unit) {
    var name by remember { mutableStateOf(c.name) }; var ml by remember { mutableIntStateOf(c.ml) }; var icon by remember { mutableStateOf(c.icon) }
    Column(Modifier.padding(vertical = 12.dp)) {
        Field(name, "Nom", hint = "Gourde") { name = it.take(18) }; Gap(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("cup", "glass", "flask", "bottle").forEach { i -> Round(Ic.of(i), i, color = if (i == icon) LocalTone.current.accent else LocalTone.current.soft.copy(alpha = .5f)) { icon = i } } }
        Gap(10.dp); Stepper("$ml", "ml", "le volume", Modifier.fillMaxWidth(), 56.dp, { ml = (ml - 10).coerceAtLeast(20) }) { ml = (ml + 10).coerceAtMost(2000) }; Gap(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { if (removable) Soft("Supprimer", Modifier.weight(1f)) { m.go { m.dao.remove(c) }; m.vessel = 0; onDone() }; Soft("Enregistrer", Modifier.weight(1f), Ic.Check, name.isNotBlank()) { m.go { m.dao.put(c.copy(name = name.trim(), ml = ml, icon = icon)) }; onDone() } }
    }
}
