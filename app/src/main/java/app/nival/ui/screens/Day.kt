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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.nival.R
import app.nival.data.DailyFeeling
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Sport
import app.nival.data.SportKind
import app.nival.data.Stats
import app.nival.data.UserPreferences
import app.nival.engine.Live
import app.nival.ui.LocalAsk
import app.nival.ui.Header
import app.nival.ui.Model
import app.nival.ui.PageFrame
import app.nival.ui.Part
import app.nival.ui.Sheet
import app.nival.ui.elapsed
import app.nival.ui.kit.Bar
import app.nival.ui.kit.Flakes
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.LakeScene
import app.nival.ui.kit.Landscape
import app.nival.ui.kit.Line
import app.nival.ui.kit.Note
import app.nival.ui.kit.Primary
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Scale
import app.nival.ui.kit.Section
import app.nival.ui.kit.SlideToStart
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stage
import app.nival.ui.kit.Toggle
import app.nival.ui.kit.Txt
import app.nival.ui.kit.tap
import app.nival.ui.start
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T

/** Sports proposés d'un balayage : les favoris, et toujours celui qui est choisi. */
fun rail(d: Everything, current: String): List<Sport> = d.sports.filter { it.favorite || it.id == current }.ifEmpty { d.sports }

@Composable
fun DayPage(m: Model, d: Everything, prefs: UserPreferences, live: Live?, part: Part, scroll: ScrollState, active: Boolean) {
    val today = m.today; val day = m.day; val here = day == today; val ask = LocalAsk.current
    val list = remember(d.sports, prefs.sportId) { rail(d, prefs.sportId) }; val i = list.indexOfFirst { it.id == prefs.sportId }.coerceAtLeast(0); val sport = list.getOrNull(i) ?: return
    val title = if (!here) (if (day == today.minusDays(1)) "Hier" else if (day > today) "À venir" else "Ce jour-là") else when (part) { Part.MORNING -> "Ce matin"; Part.DAY -> "Cet après-midi".takeIf { java.time.LocalTime.now().hour >= 12 } ?: "Aujourd’hui"; else -> "Ce soir" }
    val night = d.nightOf(day); val water = remember(d.waters, day) { d.waterOn(day).sumOf { it.ml } }; val hasWater = remember(d.waters, day) { d.waterOn(day).isNotEmpty() }; val ink = LocalTone.current.text

    PageFrame(active, scroll, scene = { air ->
        when (part) {
            Part.NIGHT -> LakeScene(air.time, shift = air.scroll, veil = air.veil)
            else -> Landscape(when (part) { Part.MORNING -> R.drawable.bg_matin; Part.DAY -> R.drawable.bg_jour; else -> R.drawable.bg_soir }, shift = { air.tilt().let { t -> androidx.compose.ui.geometry.Offset(t.x * -5f, t.y * -4f - air.scroll() * .28f) } }, veil = air.veil,
                fog = if (part.dark) Color(0xFF3A1230) else Color(0xFFE6EBF5), mist = if (part.dark) null else air.time)
        }
        if (part != Part.EVENING) Flakes(air.time, count = if (part == Part.NIGHT) 7 else 16)
    }, first = { air ->
        Header(m, title, F.dayLong(day).uppercase(), Ic.Calendar, "Calendrier", onSub = { m.open(Sheet.Calendar) }) { m.open(Sheet.Calendar) }
        Stage(list, i, air.time, air.tilt, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 14.dp), part.dark) { m.pickSport(list[it].id) }
        Dots(list.size, i, Modifier.align(Alignment.CenterHorizontally))
        PlanRow(sport, Modifier.padding(horizontal = 24.dp)) { m.open(Sheet.Plan) }
        Box(Modifier.padding(horizontal = 20.dp)) {
            if (live != null) { val t by elapsed(m, live.ticker); Primary("Reprendre · ${F.chrono(t)}", icon = Ic.Arrow) { if (live.kind == SportKind.STRENGTH) m.tab = 1 else m.immersed = true } }
            else SlideToStart("Glisser pour démarrer", simple = prefs.tapToStart) { start(m, sport.id, ask) }
        }
        Row(Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 24.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Row(Modifier.height(48.dp).tap("Dernière nuit : ${night?.let { Stats.asleepMin(it) }?.let(F::hm) ?: "aucune donnée"}") { m.tab = 2 }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Moon, 24.dp, LocalTone.current.accent); Spacer(Modifier.width(12.dp)); Rolling(night?.let { Stats.asleepMin(it) }?.let(F::hm) ?: "—", T.Item.copy(fontSize = T.Action.fontSize * 1.12f), color = { ink })
            }
            Bar(26.dp)
            Row(Modifier.height(48.dp).tap("Eau bue : ${if (hasWater) F.liters(water) + " L" else "aucune donnée"}") { m.tab = 3 }, verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Drop, 24.dp, LocalTone.current.accent); Spacer(Modifier.width(10.dp)); Rolling(if (hasWater) F.liters(water) + " L" else "—", T.Item.copy(fontSize = T.Action.fontSize * 1.12f), color = { ink })
            }
            val v = d.containers.getOrNull(m.vessel) ?: d.containers.firstOrNull()
            Round(Ic.Plus, "Ajouter ${v?.ml ?: 250} ml d’eau", size = 48.dp, icon = 22.dp, color = LocalTone.current.accent) { m.addWater(v?.ml ?: 250, v?.name ?: "Verre") }
        }
    }) {
        val feel = d.feelings.firstOrNull { it.day == day.toString() } ?: DailyFeeling(day.toString())
        if (!here) { Gap(12.dp); Soft("Revenir à aujourd’hui", icon = Ic.Undo) { m.day = today } }
        Section(if (here) "Ma journée" else F.day(day).replaceFirstChar { it.uppercase() })
        val sessions = d.workoutsOn(day)
        if (sessions.isEmpty() && night == null && !hasWater) Note(if (here) "Rien de noté pour l’instant. Un verre d’eau suffit pour commencer." else "Aucune donnée enregistrée ce jour-là.", Modifier.padding(vertical = 10.dp))
        night?.let { n -> Line("Nuit", icon = Ic.Moon, detail = "${F.clock(n.bedAt)} – ${F.clock(n.wakeAt!!)} · ${n.origin.label.lowercase()}", value = Stats.asleepMin(n)?.let(F::hm), onClick = { m.open(Sheet.Night(n, n.nap)) }); Rule() }
        sessions.forEach { w -> val s = d.sport(w.sportId); Line(s?.name ?: "Séance", icon = Ic.of(s?.icon ?: "star"), detail = w.type + (w.distanceM?.let { " · ${F.km(it)} km" } ?: ""), value = F.dur(Stats.minutes(w)), onClick = { m.open(Sheet.WorkoutView(w.uid)) }); Rule() }
        if (hasWater) { val l = d.waterOn(day); Line("Eau", icon = Ic.Drop, detail = "${l.size} ${if (l.size > 1) "prises" else "prise"} · déclaré", value = "${F.liters(water)} L", onClick = { m.tab = 3 }); Rule() }

        if (day <= today) {
            Section("Comment je me sens")
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Énergie", T.Body); Txt(feel.energy?.let { ENERGY[it - 1] } ?: "Non renseigné", T.Label, LocalTone.current.soft) }
            Scale(feel.energy, 5, "Énergie") { v -> m.feel(feel.day) { feel -> feel.copy(energy = v) } }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Courbatures", T.Body); Txt(feel.soreness?.let { SORE[it - 1] } ?: "Non renseigné", T.Label, LocalTone.current.soft) }
            Scale(feel.soreness, 5, "Courbatures") { v -> m.feel(feel.day) { feel -> feel.copy(soreness = v) } }
            if ((feel.soreness ?: 0) >= 4) Note("Courbatures fortes : repos ou mobilité douce aujourd’hui. Une douleur vive ou localisée mérite l’avis d’un adulte ou d’un médecin.", Modifier.padding(bottom = 8.dp))
            Line("Jour de repos", icon = Ic.Leaf, detail = "Le corps progresse pendant la récupération") { Toggle(feel.rest, "Jour de repos") { v -> m.feel(feel.day) { feel -> feel.copy(rest = v) } } }
        }
        if (here) { Rule(); val bed = feel.bedPlanMin ?: d.profile.usualBedMin; Line("Coucher prévu", icon = Ic.Moon, detail = "Pour ${F.dur(((d.profile.usualWakeMin - bed) + 1440) % 1440)} au lit, réveil à ${F.clock(d.profile.usualWakeMin)}", value = F.clock(bed), chevron = true, onClick = { m.open(Sheet.SleepGoal) }) }
    }
}

val ENERGY = listOf("Épuisé", "Fatigué", "Correct", "En forme", "Plein d’énergie")
val SORE = listOf("Aucune", "Légères", "Présentes", "Fortes", "Très fortes")

@Composable
fun Dots(n: Int, at: Int, modifier: Modifier = Modifier) {
    if (n < 2) { Spacer(modifier.height(5.dp)); return }
    val c = LocalTone.current.accent
    Row(modifier, Arrangement.spacedBy(6.dp)) { repeat(n) { i -> Spacer(Modifier.size(if (i == at) 14.dp else 5.dp, 5.dp).drawBehind { drawRoundRect(c.copy(alpha = if (i == at) .85f else .28f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height)) }) } }
}

/** « Endurance | 40 min » : la séance prévue, modifiable d'un appui. */
@Composable
fun PlanRow(s: Sport, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val tone = LocalTone.current
    Row(modifier.fillMaxWidth().height(64.dp).tap("${s.name}, ${s.type}, ${F.dur(s.minutes)}. Modifier la séance", depth = .02f, onClick = onClick), Arrangement.Center, Alignment.CenterVertically) {
        Icon(Ic.of(s.icon), 32.dp, tone.accent, stroke = 1.6f); Spacer(Modifier.width(14.dp))
        Txt(s.type, T.Item, tone.text, Modifier.weight(1f, false), 1, glow = true)
        Spacer(Modifier.width(20.dp)); Bar(28.dp); Spacer(Modifier.width(20.dp))
        Txt(F.dur(s.minutes), T.Item.copy(fontSize = T.Item.fontSize * 1.08f), tone.text, maxLines = 1, glow = true)
    }
}
