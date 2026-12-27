package app.nival.ui.screens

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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nival.data.Climb
import app.nival.data.Everything
import app.nival.data.Exercise
import app.nival.data.Extra
import app.nival.data.F
import app.nival.data.Json
import app.nival.data.Origin
import app.nival.data.PlanItem
import app.nival.data.SleepSession
import app.nival.data.Sport
import app.nival.data.SportKind
import app.nival.data.Stats
import app.nival.data.SwimSet
import app.nival.data.UserPreferences
import app.nival.data.Workout
import app.nival.data.WorkoutTemplate
import app.nival.data.date
import app.nival.data.ms
import app.nival.data.time
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.kit.Art
import app.nival.ui.kit.Bars
import app.nival.ui.kit.Field
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Line
import app.nival.ui.kit.Mini
import app.nival.ui.kit.Note
import app.nival.ui.kit.PlainSteps
import app.nival.ui.kit.Point
import app.nival.ui.kit.Primary
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Scale
import app.nival.ui.kit.Section
import app.nival.ui.kit.Segments
import app.nival.ui.kit.SleepRing
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.TimeWheel
import app.nival.ui.kit.Title
import app.nival.ui.kit.Txt
import app.nival.ui.kit.tap
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlinx.serialization.encodeToString
import java.time.LocalDate

@Composable
fun DayPicker(day: LocalDate, today: LocalDate, onChange: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Round(Ic.Prev, "Jour précédent", icon = 18.dp) { onChange(day.minusDays(1)) }; Txt(F.relative(day, today), T.Item, LocalTone.current.title, Modifier.weight(1f), 1, TextAlign.Center); Round(Ic.Next, "Jour suivant", icon = 18.dp) { if (day < today) onChange(day.plusDays(1)) } }
}

// Séances

private val TYPES = mapOf(
    "course" to listOf("Endurance", "Footing", "Seuil", "Sortie longue", "Côtes"), "velo" to listOf("Sortie", "Endurance", "VTT", "Home-trainer"), "natation" to listOf("Technique", "Endurance", "Vitesse", "Mer ou lac"),
    "escalade" to listOf("Bloc", "Voie", "Falaise"), "boxe" to listOf("Technique", "Sac", "Corde", "Assaut léger"), "ski" to listOf("Piste", "Fond", "Freestyle", "Randonnée"), "marche" to listOf("Promenade", "Randonnée", "Marche rapide"), "mobilite" to listOf("Étirements", "Yoga", "Souplesse", "Récupération"),
)

@Composable
fun PlanSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val s = d.sport(prefs.sportId) ?: return
    Head(s.name, "La séance proposée au démarrage.")
    if (s.kind == SportKind.STRENGTH) { Txt("Programme", T.Small, LocalTone.current.soft); Chips(d.templates.map { it.name }, s.type) { m.sport(s.id) { s -> s.copy(type = it) } } }
    else { var t by remember(s.id) { mutableStateOf(s.type) }; Field(t, "Type de séance", hint = "Endurance") { v -> t = v.take(24); if (v.isNotBlank()) m.sport(s.id) { s -> s.copy(type = v.take(24).trim()) } }; Chips(TYPES[s.id] ?: listOf("Séance libre"), s.type) { t = it; m.sport(s.id) { s -> s.copy(type = it) } } }
    Gap(8.dp); Txt("Durée prévue", T.Small, LocalTone.current.soft); Gap(6.dp)
    Stepper(F.dur(s.minutes), "", "la durée", Modifier.fillMaxWidth(), 68.dp, { m.sport(s.id) { s -> s.copy(minutes = (s.minutes - 5).coerceAtLeast(5)) } }) { m.sport(s.id) { s -> s.copy(minutes = (s.minutes + 5).coerceAtMost(360)) } }
    if (s.minutes > 120) Note("Plus de deux heures : prévois des pauses, à boire et de quoi manger.", Modifier.padding(top = 6.dp))
    if (s.kind == SportKind.DISTANCE || s.kind == SportKind.SKI) {
        Switch("Mesurer avec le GPS", s.gps, "Distance, allure, dénivelé et tracé. La position reste sur le téléphone.", Ic.Pin) { m.sport(s.id) { s -> s.copy(gps = it) } }
        if (s.gps) { Rule(); Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { Txt("Tour automatique", T.Body, modifier = Modifier.weight(1f)); Stepper(if (prefs.autoLapM == 0) "Non" else F.km(prefs.autoLapM.toDouble()).trimEnd('0').trimEnd(','), if (prefs.autoLapM == 0) "" else "km", "le tour", Modifier.width(186.dp), 54.dp, { m.set { it.copy(autoLapM = (it.autoLapM - 500).coerceAtLeast(0)) } }) { m.set { it.copy(autoLapM = (it.autoLapM + 500).coerceAtMost(10_000)) } } } }
    }
    Gap(16.dp); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Changer de sport", Modifier.weight(1f), Ic.Run) { m.open(Sheet.Sports) }; Soft("Modifier", Modifier.weight(1f), Ic.Pencil) { m.open(Sheet.SportForm(s)) } }
}

@Composable
fun SportsSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val tone = LocalTone.current; Head("Mes sports", "Les favoris défilent sur l’écran Jour.")
    d.sports.sortedBy { it.position }.forEach { s ->
        Row(Modifier.fillMaxWidth().height(70.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).height(70.dp).tap(s.name, depth = .012f) { m.pickSport(s.id); m.close() }, verticalAlignment = Alignment.CenterVertically) { Mini(s.art, Modifier.size(64.dp, 56.dp)); Spacer(Modifier.width(14.dp)); Column(Modifier.weight(1f)) { Txt(s.name, T.Body, maxLines = 1); Txt("${s.type} · ${F.dur(s.minutes)}", T.Small, tone.soft, maxLines = 1) }; if (s.id == prefs.sportId) Icon(Ic.Check, 22.dp, tone.accent, stroke = 2f) }
            Round(Ic.Heart, if (s.favorite) "Retirer des favoris" else "Ajouter aux favoris", plain = !s.favorite, size = 44.dp, icon = 22.dp, color = if (s.favorite) tone.accent else tone.soft.copy(alpha = .5f)) { m.sport(s.id) { s -> s.copy(favorite = !s.favorite) } }
        }; Rule()
    }
    Line("Créer un sport", icon = Ic.Plus, detail = "Nom, objet et champs au choix", onClick = { m.open(Sheet.SportForm(null)) })
}

@Composable
fun SportForm(m: Model, d: Everything, e: Sport?) {
    var name by remember { mutableStateOf(e?.name ?: "") }; var art by remember { mutableStateOf(e?.art ?: "chrono") }; var fields by remember { mutableStateOf(e?.fields?.replace("|", ", ") ?: "") }; var gps by remember { mutableStateOf(e?.gps ?: false) }; val custom = e == null || e.custom
    Head(if (e == null) "Nouveau sport" else "Modifier ${e.name.lowercase()}"); Field(name, "Nom", hint = "Handball") { name = it.take(20) }
    Gap(12.dp); Txt("Objet affiché", T.Small, LocalTone.current.soft); Chips(Art.names.map { it.second }, Art.names.firstOrNull { it.first == art }?.second) { p -> art = Art.names.first { it.second == p }.first }
    Mini(art, Modifier.fillMaxWidth().height(120.dp)); Gap(8.dp)
    Field(fields, "Champs à noter, séparés par des virgules", hint = "Poste, buts, adversaire") { fields = it.take(120) }
    if (custom) Switch("Mesurer avec le GPS", gps, "Pour les sports en extérieur", Ic.Pin) { gps = it }
    Gap(16.dp)
    Primary("Enregistrer", icon = Ic.Check, enabled = name.isNotBlank()) {
        val f = fields.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6).joinToString("|"); val kind = if (!custom) e!!.kind else if (gps) SportKind.DISTANCE else SportKind.FREE
        val s = (e ?: Sport("s" + System.currentTimeMillis().toString(36), "", SportKind.FREE, "star", art, d.sports.size, true, custom = true)).copy(name = name.trim(), art = art, fields = f, gps = if (custom) gps else e!!.gps, kind = kind)
        m.saveSport(s); m.pickSport(s.id); m.haptics.confirm(); m.close()
    }
    if (e != null && custom) Drop("Supprimer ce sport") { if (d.workouts.any { it.sportId == e.id }) m.say("Des séances utilisent ce sport : supprime-les d’abord.") else { m.go { m.dao.remove(e) }; m.pickSport("course"); m.sheets.clear() } }
}

@Composable
fun WorkoutForm(m: Model, d: Everything, sportId: String, e: Workout?) {
    var sid by remember { mutableStateOf(sportId) }; val s = d.sport(sid) ?: return; val x = remember { e?.let(::extraOf) ?: Extra() }
    var type by remember { mutableStateOf(e?.type ?: s.type) }; var day by remember { mutableStateOf(e?.startedAt?.date() ?: m.day) }; val t0 = e?.startedAt?.time(); var at by remember { mutableIntStateOf(t0?.let { it.hour * 60 + it.minute } ?: if (day == m.today) java.time.LocalTime.now().let { n -> ((n.hour * 60 + n.minute - s.minutes) / 5 * 5).coerceAtLeast(0) } else 17 * 60) }
    var min by remember { mutableIntStateOf(e?.let { Stats.minutes(it) } ?: s.minutes) }; var km by remember { mutableStateOf(e?.distanceM?.takeIf { s.kind != SportKind.SWIM }?.let { "%.2f".format(app.nival.data.Fr, it / 1000) } ?: "") }; var effort by remember { mutableStateOf(e?.effort) }; var notes by remember { mutableStateOf(e?.notes ?: "") }
    var pool by remember { mutableIntStateOf(x.poolM ?: 25) }; var lengths by remember { mutableIntStateOf(x.lengths) }; var stroke by remember { mutableStateOf(x.series.firstOrNull()?.stroke ?: STROKES[0]) }; var rounds by remember { mutableIntStateOf(x.rounds ?: 0) }; var runs by remember { mutableIntStateOf(x.runs ?: 0) }; var place by remember { mutableStateOf(x.place ?: "") }
    val climbs = remember { mutableStateListOf<Climb>().apply { addAll(x.climbs) } }; val free = remember { mutableStateMapOf<String, String>().apply { putAll(x.fields) } }
    Head(if (e == null) "Noter une séance" else "Corriger la séance"); if (e == null) Chips(d.sports.sortedBy { it.position }.map { it.name }, s.name) { p -> d.sports.first { it.name == p }.let { sid = it.id; type = it.type; min = it.minutes } }
    DayPicker(day, m.today) { day = it }; Gap(6.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Txt("Début", T.Body, modifier = Modifier.weight(1f)); TimeWheel(at, "Début") { at = it } }
    Stepper(F.dur(min), "", "la durée", Modifier.fillMaxWidth(), 64.dp, { min = (min - if (min > 10) 5 else 1).coerceAtLeast(1) }) { min = (min + 5).coerceAtMost(1440) }; Gap(12.dp)
    Field(type, "Type", hint = "Endurance") { type = it.take(30) }; Gap(10.dp)
    when (s.kind) {
        SportKind.DISTANCE, SportKind.SKI -> { Field(km, "Distance en km (facultatif)", hint = "6,20", number = true, error = if (km.isNotBlank() && km.replace(',', '.').toDoubleOrNull().let { it == null || it !in .0..999.0 }) "Écris un nombre, par exemple 6,2." else null) { km = it }
            km.replace(',', '.').toDoubleOrNull()?.let { v -> (if (s.id == "velo") F.speed(min * 60_000L, v * 1000)?.let { "$it km/h" } else F.pace(min * 60_000L, v * 1000)?.let { "$it/km" })?.let { Note("Soit $it en moyenne.", Modifier.padding(top = 6.dp)) } }
            if (s.kind == SportKind.SKI) { Gap(10.dp); Stepper("$runs", "descentes", "les descentes", Modifier.fillMaxWidth(), 60.dp, { runs = (runs - 1).coerceAtLeast(0) }) { runs++ } } }
        SportKind.SWIM -> { Segments(listOf("Bassin 25 m", "Bassin 50 m"), if (pool == 50) 1 else 0) { pool = if (it == 1) 50 else 25 }; Gap(10.dp); Segments(STROKES, STROKES.indexOf(stroke), style = T.Small) { stroke = STROKES[it] }; Gap(10.dp); Stepper("$lengths", "longueurs", "les longueurs", Modifier.fillMaxWidth(), 60.dp, { lengths = (lengths - 1).coerceAtLeast(0) }) { lengths++ }; Note("Distance calculée : ${lengths * pool} m", Modifier.padding(top = 6.dp)) }
        SportKind.CLIMB -> ClimbEditor(climbs, place) { place = it }
        SportKind.ROUNDS -> Stepper("$rounds", "rounds", "les rounds", Modifier.fillMaxWidth(), 60.dp, { rounds = (rounds - 1).coerceAtLeast(0) }) { rounds++ }
        else -> {}
    }
    s.fields.split('|').filter { it.isNotBlank() }.forEach { f -> Gap(10.dp); Field(free[f] ?: "", f) { free[f] = it.take(60) } }
    Gap(14.dp); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Effort ressenti", T.Body); Txt(effort?.let { "$it/10" } ?: "—", T.Body) }; Scale(effort, 10, "Effort ressenti") { effort = it }
    Field(notes, "Notes", hint = "Sensations, lieu, météo", single = false) { notes = it.take(500) }; Gap(18.dp)
    Primary("Enregistrer", icon = Ic.Check) {
        val start = day.atTime(at / 60, at % 60).ms(); val end = start + min * 60_000L
        if (end > System.currentTimeMillis() + 120_000) { m.haptics.error(); m.say("Cette séance finirait dans le futur : vérifie l’heure et la durée."); return@Primary }
        val meters = if (s.kind == SportKind.SWIM) (lengths * pool).toDouble().takeIf { it > 0 } else km.replace(',', '.').toDoubleOrNull()?.takeIf { it in .01..999.0 }?.times(1000)
        val extra = x.copy(poolM = if (s.kind == SportKind.SWIM) pool else x.poolM, series = if (s.kind == SportKind.SWIM && lengths != x.lengths) listOf(SwimSet(lengths, stroke)) else x.series, climbs = climbs.toList(), place = place.ifBlank { null }, rounds = rounds.takeIf { it > 0 }, runs = runs.takeIf { it > 0 }, fields = free.filterValues { it.isNotBlank() })
        val same = e != null && e.startedAt == start && Stats.minutes(e) == min; val w = (e ?: Workout(sportId = sid, type = type, startedAt = start, endedAt = end, activeMs = min * 60_000L, origin = Origin.DECLARED))
        m.saveWorkout(w.copy(sportId = sid, type = type.ifBlank { s.type }, startedAt = start, endedAt = if (same) w.endedAt else end, activeMs = if (same) w.activeMs else min * 60_000L, distanceM = if (meters != null && e?.distanceM != null && kotlin.math.abs(meters - e.distanceM) < 10) e.distanceM else meters, distanceOrigin = if (e != null && e.distanceM == meters) e.distanceOrigin else Origin.DECLARED, effort = effort, notes = notes.trim(), extra = Json.encodeToString(extra)))
        m.say("Séance enregistrée"); m.close()
    }
}

@Composable
private fun ClimbEditor(list: MutableList<Climb>, place: String, onPlace: (String) -> Unit) {
    var bloc by remember { mutableStateOf(true) }; val g = if (bloc) BLOC else VOIE; var i by remember(bloc) { mutableIntStateOf(3) }; var n by remember { mutableIntStateOf(1) }
    Field(place, "Salle ou site", hint = "Nom de la salle", onChange = onPlace); Gap(10.dp); Segments(listOf("Bloc", "Voie"), if (bloc) 0 else 1) { bloc = it == 0 }; Gap(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Stepper(g[i], "", "la cotation", Modifier.weight(1f), 56.dp, { i = (i - 1).coerceAtLeast(0) }) { i = (i + 1).coerceAtMost(g.lastIndex) }; Stepper("$n", if (n > 1) "essais" else "essai", "les essais", Modifier.weight(1f), 56.dp, { n = (n - 1).coerceAtLeast(1) }) { n++ } }; Gap(10.dp)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Réussi", Modifier.weight(1f), Ic.Check) { list += Climb(g[i], if (bloc) "Bloc" else "Voie", n, true); n = 1 }; Soft("Pas encore", Modifier.weight(1f)) { list += Climb(g[i], if (bloc) "Bloc" else "Voie", n, false); n = 1 } }
    list.forEachIndexed { k, c -> Line("${c.style} ${c.grade}", detail = "${c.attempts} ${if (c.attempts > 1) "essais" else "essai"} · ${if (c.sent) "réussi" else "pas encore"}") { Round(Ic.Trash, "Retirer", plain = true, size = 44.dp, icon = 18.dp) { list.removeAt(k) } }; Rule() }
}

@Composable
fun WorkoutView(m: Model, d: Everything, uid: String) {
    val w = d.workouts.firstOrNull { it.uid == uid } ?: return; val s = d.sport(w.sportId); val x = remember(w) { extraOf(w) }; val tone = LocalTone.current
    val laps by remember(uid) { m.dao.laps(uid) }.collectAsStateWithLifecycle(emptyList()); val pts by remember(uid) { m.dao.points(uid) }.collectAsStateWithLifecycle(emptyList()); val sets = remember(d.sets, w.id) { d.sets.filter { it.workoutId == w.id } }
    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Title(w.type, style = T.Head); Note("${s?.name ?: "Séance"} · ${F.dayLong(w.startedAt.date())}, ${F.clock(w.startedAt)}") }; Mini(s?.art ?: "chrono", Modifier.size(96.dp, 76.dp)) }
    Gap(12.dp); Line("Temps actif", icon = Ic.Timer, detail = w.origin.label, value = F.chrono(w.activeMs))
    val pause = w.endedAt - w.startedAt - w.activeMs; if (pause > 60_000) { Rule(); Line("Pauses", icon = Ic.Pause, value = F.dur((pause / 60_000).toInt())) }
    w.distanceM?.let { Rule(); Line("Distance", icon = Ic.Pin, detail = w.distanceOrigin.label, value = if (s?.kind == SportKind.SWIM) "${it.toInt()} m" else "${F.km(it)} km"); if (s?.kind != SportKind.SWIM) (if (w.sportId == "velo" || s?.kind == SportKind.SKI) F.speed(w.activeMs, it)?.let { v -> "$v km/h" } else F.pace(w.activeMs, it)?.let { v -> "$v/km" })?.let { v -> Rule(); Line(if ("/km" in v) "Allure moyenne" else "Vitesse moyenne", icon = Ic.Run, value = v) } }
    w.ascentM?.takeIf { it >= 1 }?.let { Rule(); Line("Dénivelé positif", icon = Ic.Climb, detail = "Estimé par le GPS", value = "${it.toInt()} m") }
    w.effort?.let { Rule(); Line("Effort ressenti", icon = Ic.Heart, detail = "Déclaré", value = "$it/10") }
    x.runs?.let { Rule(); Line("Descentes", icon = Ic.Ski, value = "$it") }; x.rounds?.let { Rule(); Line("Rounds", icon = Ic.Box, value = "$it") }; x.place?.let { Rule(); Line("Lieu", icon = Ic.Pin, value = it) }; x.fields.forEach { (k, v) -> Rule(); Line(k, value = v) }
    x.series.filter { it.lengths > 0 }.forEachIndexed { i, q -> Rule(); Line("Série ${i + 1}", icon = Ic.Swim, detail = q.stroke, value = "${q.lengths} × ${x.poolM ?: 25} m") }; x.climbs.forEach { c -> Rule(); Line("${c.style} ${c.grade}", icon = Ic.Climb, detail = "${c.attempts} ${if (c.attempts > 1) "essais" else "essai"}", value = if (c.sent) "Réussi" else "Pas encore") }
    if (sets.isNotEmpty()) { Section("Séries"); sets.groupBy { it.exerciseId }.forEach { (id, l) -> val e = d.exercises.firstOrNull { it.id == id }; Line(e?.name ?: "Exercice supprimé", detail = l.joinToString("  ") { setText(e, it.reps, it.weightKg) }); Rule() } }
    if (pts.size > 1) { Section("Tracé"); Route(pts, Modifier.fillMaxWidth().height(240.dp)); Note("Sans fond de carte : la position reste sur le téléphone.") }
    if (laps.isNotEmpty()) { Section("Tours"); laps.forEachIndexed { i, l -> val a = laps.getOrNull(i - 1); val ms = l.activeMs - (a?.activeMs ?: 0); val far = l.distanceM?.minus(a?.distanceM ?: 0.0); Line("Tour ${l.number}", detail = far?.let { "${F.km(it)} km" + (F.pace(ms, it)?.let { p -> " · $p/km" } ?: "") }, value = F.chrono(ms)); Rule() } }
    if (w.notes.isNotBlank()) { Section("Notes"); Txt(w.notes, T.Body, tone.text) }
    Gap(18.dp); Soft("Corriger", Modifier.fillMaxWidth(), Ic.Pencil) { m.open(Sheet.WorkoutForm(w.sportId, w)) }; Drop("Supprimer") { m.removeWorkout(w); m.close() }
}

// Sommeil

@Composable
fun NightForm(m: Model, d: Everything, s: Sheet.Night) {
    val e = s.edit; val p = d.profile; val tone = LocalTone.current
    if (e != null && e.wakeAt == null) {
        val t = remember { e.bedAt.time() }; var v by remember { mutableIntStateOf(t.hour * 60 + t.minute) }; Head("Heure du coucher"); Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeWheel(v, "Coucher") { v = it } }; Gap(14.dp)
        Primary("Enregistrer", icon = Ic.Check) { val now = System.currentTimeMillis(); var at = m.today.atTime(v / 60, v % 60).ms(); if (at > now) at = m.today.minusDays(1).atTime(v / 60, v % 60).ms(); if (now - at > 16 * 3_600_000L) { m.haptics.error(); m.say("Plus de 16 heures au lit : vérifie l’heure.") } else { m.saveNight(e.copy(bedAt = at)); m.close() } }
        Drop("Annuler cette nuit") { m.removeNight(e); m.close() }; return
    }
    val nap = s.nap; var day by remember { mutableStateOf(e?.let { Stats.nightDate(it) } ?: m.day) }
    var bed by remember { mutableIntStateOf(e?.bedAt?.time()?.let { it.hour * 60 + it.minute } ?: if (nap) 14 * 60 else p.usualBedMin) }; var wake by remember { mutableIntStateOf(e?.wakeAt?.time()?.let { it.hour * 60 + it.minute } ?: if (nap) 14 * 60 + 20 else p.usualWakeMin) }
    var fall by remember { mutableIntStateOf(e?.asleepAt?.let { ((it - e.bedAt) / 60_000).toInt() } ?: 0) }; var ups by remember { mutableStateOf(e?.awakenings) }; var awake by remember { mutableIntStateOf(e?.awakeMin ?: 0) }; var q by remember { mutableStateOf(e?.quality) }; var en by remember { mutableStateOf(e?.energy) }; var notes by remember { mutableStateOf(e?.notes ?: "") }; var touched by remember { mutableStateOf(false) }
    val span = (wake - bed + 1440) % 1440; val slept = (span - fall - awake).coerceAtLeast(0)
    Head(if (s.waking) "Bonjour" else if (nap) "Sieste" else if (e == null) "Noter une nuit" else "Corriger la nuit", if (s.waking) "Vérifie les heures, puis dis comment tu te sens." else null)
    DayPicker(day, m.today) { day = it }
    SleepRing(bed, wake, Modifier.fillMaxWidth().padding(horizontal = 14.dp), onChange = { a, b -> bed = a; wake = b; touched = true }) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Rolling(F.hm(slept), T.Head); Txt(if (slept != span) "dormi, sur ${F.dur(span)} au lit" else "au lit", T.Tiny, tone.soft); Gap(8.dp); Txt("${F.clock(bed)}  →  ${F.clock(wake)}", T.Label) }
    }
    Gap(6.dp); Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Txt("Coucher", T.Small, tone.soft); TimeWheel(bed, "Coucher", step = 1) { bed = it; touched = true } }; Column(horizontalAlignment = Alignment.CenterHorizontally) { Txt("Réveil", T.Small, tone.soft); TimeWheel(wake, "Réveil", step = 1) { wake = it; touched = true } } }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Qualité", T.Body); Txt(q?.let { QUALITY[it - 1] } ?: "Non renseignée", T.Label, tone.soft) }; Scale(q, 5, "Qualité") { q = it }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Énergie au réveil", T.Body); Txt(en?.let { ENERGY[it - 1] } ?: "Non renseignée", T.Label, tone.soft) }; Scale(en, 5, "Énergie") { en = it }
    if (!nap) {
        @Composable fun row(t: String, v: String, u: String, a: () -> Unit, b: () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Txt(t, T.Body, modifier = Modifier.weight(1f)); Stepper(v, u, t.lowercase(), Modifier.width(176.dp), 52.dp, a, onPlus = b) }
        row("Endormissement", "$fall", "min", { fall = (fall - 5).coerceAtLeast(0) }) { fall = (fall + 5).coerceAtMost(180) }
        row("Réveils", ups?.toString() ?: "—", "", { ups = ups?.let { if (it == 0) null else it - 1 } }) { ups = (ups ?: -1) + 1 }
        row("Temps éveillé", "$awake", "min", { awake = (awake - 5).coerceAtLeast(0) }) { awake = (awake + 5).coerceAtMost(300) }
    }
    Gap(8.dp); Field(notes, "Notes", hint = "Rêves, bruit, chaleur", single = false) { notes = it.take(300) }; Gap(16.dp)
    Primary("Enregistrer", icon = Ic.Check) {
        val w = day.atTime(wake / 60, wake % 60).ms(); val b = (if (bed > wake) day.minusDays(1) else day).atTime(bed / 60, bed % 60).ms()
        // Sans correction des heures, les secondes d'origine sont conservées.
        val keep = e != null && !touched && Stats.nightDate(e) == day; val from = if (keep) e!!.bedAt else b; val to = if (keep) e!!.wakeAt!! else w
        val clash = d.sleeps.firstOrNull { it.id != (e?.id ?: 0L) && it.wakeAt != null && it.bedAt < to && it.wakeAt > from }
        when {
            to > System.currentTimeMillis() + 60_000 -> { m.haptics.error(); m.say("Le réveil est dans le futur : vérifie la date.") }
            span > 960 || span < 5 && !keep -> { m.haptics.error(); m.say("Cette durée ne semble pas possible : vérifie les heures.") }
            clash != null -> { m.haptics.error(); m.say("Cette plage en recouvre une autre : ${F.clock(clash.bedAt)} – ${F.clock(clash.wakeAt!!)}.") }
            else -> { m.saveNight((e ?: SleepSession(bedAt = from, nap = nap)).copy(bedAt = from, wakeAt = to, asleepAt = if (fall > 0) from + fall * 60_000L else null, awakenings = ups, awakeMin = awake, quality = q, energy = en, notes = notes.trim())); m.close() }
        }
    }
    if (e != null) Drop("Supprimer") { m.removeNight(e); m.close() }
}

@Composable
fun SleepGoal(m: Model, d: Everything) {
    val p = d.profile; val r = Stats.sleepRange(p.age); val ask = LocalAsk.current; val feel = d.feelings.firstOrNull { it.day == m.today.toString() } ?: app.nival.data.DailyFeeling(m.today.toString()); val rem = d.reminders.firstOrNull { it.id == "coucher" }
    Head("Mes horaires", "Coucher et réveil habituels. Ils servent de point de départ, sans rien imposer.")
    SleepRing(p.usualBedMin, p.usualWakeMin, Modifier.fillMaxWidth().padding(horizontal = 14.dp), onChange = { a, b -> m.profile { p -> p.copy(usualBedMin = a, usualWakeMin = b) } }) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Rolling(F.hm((p.usualWakeMin - p.usualBedMin + 1440) % 1440), T.Head); Txt("${F.clock(p.usualBedMin)}  →  ${F.clock(p.usualWakeMin)}", T.Label) } }
    if ((p.usualWakeMin - p.usualBedMin + 1440) % 1440 < r.first) Note("Cela fait moins que le repère de ton âge, ${r.first / 60} à ${r.last / 60} h.", Modifier.padding(top = 6.dp))
    Section("Ce soir"); Row(verticalAlignment = Alignment.CenterVertically) { Txt("Coucher prévu", T.Body, modifier = Modifier.weight(1f)); TimeWheel(feel.bedPlanMin ?: p.usualBedMin, "Coucher prévu") { v -> m.feel(feel.day) { feel -> feel.copy(bedPlanMin = v) } } }
    Section("Objectif de sommeil"); Stepper(F.hm(p.sleepGoalMin), "", "l’objectif", Modifier.fillMaxWidth(), 64.dp, { m.profile { p -> p.copy(sleepGoalMin = (p.sleepGoalMin - 15).coerceAtLeast(r.first)) } }) { m.profile { p -> p.copy(sleepGoalMin = (p.sleepGoalMin + 15).coerceAtMost(r.last)) } }
    Note("Repère à ton âge : ${r.first / 60} à ${r.last / 60} h (American Academy of Sleep Medicine). L’objectif reste dans cette plage.", Modifier.padding(top = 8.dp))
    if (rem != null) { Section("Rappel du soir"); Switch("Préparer la nuit", rem.enabled, "À ${F.clock(rem.minute)}", Ic.Bell) { on -> if (on) ask(listOf(android.Manifest.permission.POST_NOTIFICATIONS)) { g -> if (g.values.all { it }) m.reminder(rem.id) { rem -> rem.copy(enabled = true) } else m.say("Sans notifications, le rappel ne peut pas s’afficher.") } else m.reminder(rem.id) { rem -> rem.copy(enabled = false) } }; if (rem.enabled) Box(Modifier.fillMaxWidth(), Alignment.Center) { TimeWheel(rem.minute, "Rappel") { v -> m.reminder(rem.id) { rem -> rem.copy(minute = v) } } } }
}

// Musculation

@Composable
fun ExercisesSheet(m: Model, d: Everything) {
    var q by remember { mutableStateOf("") }; var mus by remember { mutableStateOf<String?>(null) }; val groups = remember(d.exercises) { listOf("Tous") + d.exercises.map { it.muscle }.distinct() }
    Head("Exercices"); Field(q, "Rechercher", hint = "Tractions") { q = it }; Chips(groups, mus ?: "Tous") { mus = if (it == "Tous") null else it }
    val key = app.nival.assist.Parser.plain(q); val list = d.exercises.filter { (mus == null || it.muscle == mus) && (key.isEmpty() || key in app.nival.assist.Parser.plain(it.name + " " + it.muscle)) }
    if (list.isEmpty()) Note("Aucun exercice ne correspond.", Modifier.padding(vertical = 16.dp)); list.forEach { ExerciseLine(m, d, it); Rule() }
    Line("Créer un exercice", icon = Ic.Plus, onClick = { m.open(Sheet.ExerciseForm()) })
}

@Composable
fun ExerciseForm(m: Model, d: Everything, e: Exercise?) {
    var x by remember { mutableStateOf(e ?: Exercise(name = "", muscle = "Autre", art = "halteres", custom = true)) }; val taken = d.exercises.any { it.id != x.id && it.name.equals(x.name.trim(), true) }
    @Composable fun row(t: String, v: String, u: String, a: () -> Unit, b: () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Txt(t, T.Body, modifier = Modifier.weight(1f)); Stepper(v, u, t.lowercase(), Modifier.width(190.dp), 54.dp, a, onPlus = b) }
    Head(if (e == null) "Nouvel exercice" else "Modifier l’exercice"); Field(x.name, "Nom", hint = "Développé incliné", error = if (taken) "Cet exercice existe déjà." else null) { x = x.copy(name = it.take(32)) }
    Chips(listOf("Pectoraux", "Dos", "Épaules", "Bras", "Jambes", "Chaîne postérieure", "Abdominaux", "Autre"), x.muscle) { x = x.copy(muscle = it) }
    Chips(Art.names.map { it.second }, Art.names.firstOrNull { it.first == x.art }?.second) { p -> x = x.copy(art = Art.names.first { it.second == p }.first) }; Mini(x.art, Modifier.fillMaxWidth().height(110.dp))
    row("Séries", "${x.sets}", "", { x = x.copy(sets = (x.sets - 1).coerceAtLeast(1)) }) { x = x.copy(sets = (x.sets + 1).coerceAtMost(12)) }; row("Répétitions", "${x.reps}", "", { x = x.copy(reps = (x.reps - 1).coerceAtLeast(1)) }) { x = x.copy(reps = (x.reps + 1).coerceAtMost(200)) }
    row("Charge", F.kg(x.weightKg), "kg", { x = x.copy(weightKg = (x.weightKg - x.stepKg).coerceAtLeast(0.0)) }) { x = x.copy(weightKg = (x.weightKg + x.stepKg).coerceAtMost(400.0)) }; row("Pas de charge", F.kg(x.stepKg), "kg", { x = x.copy(stepKg = (x.stepKg - .5).coerceAtLeast(.5)) }) { x = x.copy(stepKg = (x.stepKg + .5).coerceAtMost(20.0)) }
    row("Repos", F.chrono(x.restSec * 1000L), "", { x = x.copy(restSec = (x.restSec - 15).coerceAtLeast(0)) }) { x = x.copy(restSec = (x.restSec + 15).coerceAtMost(600)) }; Switch("Poids du corps", x.bodyweight, "La charge devient un lest facultatif") { x = x.copy(bodyweight = it) }
    Field(x.notes, "Notes", hint = "Prise, réglage du banc", single = false) { x = x.copy(notes = it.take(300)) }; Gap(16.dp)
    Primary("Enregistrer", icon = Ic.Check, enabled = x.name.isNotBlank() && !taken) { m.go { m.dao.put(x.copy(name = x.name.trim())) }; m.haptics.confirm(); m.close() }
    if (e != null) Drop("Supprimer") { if (d.sets.any { it.exerciseId == e.id }) m.say("Des séries utilisent cet exercice : il est conservé.") else { m.go { m.dao.remove(e) }; m.sheets.clear() } }
}

@Composable
fun ExerciseView(m: Model, d: Everything, id: Long) {
    val e = d.exercises.firstOrNull { it.id == id } ?: return; val h = remember(d.sets, id) { Stats.history(id, d.sets) }; val f = remember(d.sets, id) { Stats.fortnight(e, d.sets) }; var k by remember { mutableIntStateOf(if (e.bodyweight) 1 else 0) }; val tone = LocalTone.current
    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Title(e.name, style = T.Head, maxLines = 2); Note("${e.muscle} · repos ${F.chrono(e.restSec * 1000L)}") }; Mini(e.art, Modifier.size(100.dp, 80.dp)) }
    if (e.notes.isNotBlank()) Note(e.notes, Modifier.padding(top = 8.dp)); Gap(14.dp)
    if (h.isEmpty()) Note("Aucune série enregistrée. Elles apparaîtront après ta première séance.") else {
        Segments(listOf("Charge", "Répétitions", "Volume"), k) { k = it }; Gap(40.dp); val last = h.takeLast(20)
        Bars(last.map { x -> Point("${x.date.dayOfMonth}/${x.date.monthValue}", when (k) { 0 -> x.topKg; 1 -> x.topReps.toDouble(); else -> x.volume }, F.dayLong(x.date)) }, PlainSteps, { F.kg(it) }, { v -> when (k) { 0 -> "${F.kg(v)} kg"; 1 -> "${v.toInt()} reps"; else -> "${F.kg(v)} kg" } }, curve = true, label = "Progression")
        Note(when (k) { 0 -> "Meilleure charge de chaque séance."; 1 -> "Répétitions à la meilleure charge."; else -> "Volume : charge × répétitions, additionné sur la séance." }, Modifier.padding(top = 8.dp)); if (f != null) { Gap(10.dp); Progress(f) {} }
        d.records.firstOrNull { it.scope == "ex:$id" }?.let { r -> Line("Record", icon = Ic.Medal, detail = F.relative(r.at.date(), m.today), value = r.detail); Rule() }
        val recent = h.count { it.date > m.today.minusDays(28) }; Line("Régularité", icon = Ic.Calendar, detail = "Sur les quatre dernières semaines", value = "$recent ${if (recent > 1) "séances" else "séance"}"); Rule()
        Section("Séances"); h.asReversed().take(10).forEach { x -> Line(F.relative(x.date, m.today), detail = F.many(x.sets, "série"), value = setText(e, x.topReps, x.topKg)); Rule() }
        Note("NIVAL montre ce que tu as fait et ne conseille jamais d’augmenter la charge. La technique et l’absence de douleur passent d’abord.", Modifier.padding(top = 10.dp))
    }
    Gap(16.dp); Soft("Modifier l’exercice", Modifier.fillMaxWidth(), Ic.Pencil, color = tone.title) { m.open(Sheet.ExerciseForm(e)) }
}

@Composable
fun ProgramsSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val s = d.sports.firstOrNull { it.kind == SportKind.STRENGTH }; Head("Programmes")
    d.templates.forEach { t -> val n = m.plan(t).size; Row(verticalAlignment = Alignment.CenterVertically) { Line(t.name, Modifier.weight(1f), if (t.name == s?.type) Ic.Check else Ic.Dumbbell, "$n exercices", onClick = { if (s != null && m.engine.live.value == null) { m.sport(s.id) { s -> s.copy(type = t.name) }; m.close() } else m.say("Termine la séance en cours pour changer de programme.") }); Round(Ic.Pencil, "Modifier ${t.name}", plain = true, size = 44.dp, icon = 20.dp) { m.open(Sheet.ProgramForm(t)) } }; Rule() }
    Line("Créer un programme", icon = Ic.Plus, onClick = { m.open(Sheet.ProgramForm()) })
}

@Composable
fun ProgramForm(m: Model, d: Everything, e: WorkoutTemplate?) {
    var name by remember { mutableStateOf(e?.name ?: "") }; val items = remember { mutableStateListOf<PlanItem>().apply { addAll(m.plan(e)) } }; var open by remember { mutableIntStateOf(-1) }; var adding by remember { mutableStateOf(e == null) }; val taken = d.templates.any { it.id != e?.id && it.name.equals(name.trim(), true) }
    Head(if (e == null) "Nouveau programme" else "Modifier le programme"); Field(name, "Nom", hint = "Haut du corps", error = if (taken) "Ce nom est déjà pris." else null) { name = it.take(24) }; Gap(10.dp)
    items.forEachIndexed { i, p ->
        val x = d.exercises.firstOrNull { it.id == p.exerciseId } ?: return@forEachIndexed
        Line(x.name, detail = "${p.sets} × ${p.reps}${if (p.weightKg > 0) " · ${F.kg(p.weightKg)} kg" else ""} · repos ${F.chrono(p.restSec * 1000L)}", chevron = open != i, onClick = { open = if (open == i) -1 else i })
        if (open == i) Column(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Stepper("${p.sets}", if (p.sets > 1) "séries" else "série", "les séries", Modifier.weight(1f), 54.dp, { items[i] = p.copy(sets = (p.sets - 1).coerceAtLeast(1)) }) { items[i] = p.copy(sets = (p.sets + 1).coerceAtMost(12)) }; Stepper("${p.reps}", "reps", "les répétitions", Modifier.weight(1f), 54.dp, { items[i] = p.copy(reps = (p.reps - 1).coerceAtLeast(1)) }) { items[i] = p.copy(reps = p.reps + 1) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Stepper(F.kg(p.weightKg), "kg", "la charge", Modifier.weight(1f), 54.dp, { items[i] = p.copy(weightKg = (p.weightKg - x.stepKg).coerceAtLeast(0.0)) }) { items[i] = p.copy(weightKg = p.weightKg + x.stepKg) }; Stepper(F.chrono(p.restSec * 1000L), "", "le repos", Modifier.weight(1f), 54.dp, { items[i] = p.copy(restSec = (p.restSec - 15).coerceAtLeast(0)) }) { items[i] = p.copy(restSec = (p.restSec + 15).coerceAtMost(600)) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Soft("Monter", Modifier.weight(1f), enabled = i > 0) { items.add(i - 1, items.removeAt(i)); open = i - 1 }; Soft("Descendre", Modifier.weight(1f), enabled = i < items.lastIndex) { items.add(i + 1, items.removeAt(i)); open = i + 1 }; Soft("Retirer", Modifier.weight(1f)) { items.removeAt(i); open = -1 } }
        }; Rule()
    }
    Line("Ajouter un exercice", icon = Ic.Plus, onClick = { adding = !adding }); if (adding) d.exercises.filter { x -> items.none { it.exerciseId == x.id } }.forEach { x -> ExerciseLine(m, d, x) { items += PlanItem(x.id, x.sets, x.reps, x.weightKg, x.restSec); m.haptics.select() }; Rule() }
    Gap(16.dp); Primary("Enregistrer", icon = Ic.Check, enabled = name.isNotBlank() && !taken && items.isNotEmpty()) {
        val s = d.sports.firstOrNull { it.kind == SportKind.STRENGTH }; if (e != null && s != null && s.type == e.name) m.sport(s.id) { s -> s.copy(type = name.trim()) }; m.saveTemplate((e ?: WorkoutTemplate(name = "", position = d.templates.size + 1)).copy(name = name.trim()), items.toList()); m.haptics.confirm(); m.close()
    }
    if (e != null && d.templates.size > 1) Drop("Supprimer ce programme") { m.go { m.dao.remove(e) }; m.say("Programme supprimé") { m.go { m.dao.put(e) } }; m.close() }
}
