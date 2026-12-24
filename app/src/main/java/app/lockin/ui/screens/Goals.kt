package app.lockin.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.Progress
import app.lockin.data.Seeds
import app.lockin.data.fr
import app.lockin.data.full
import app.lockin.data.withUnit
import app.lockin.ui.AppVm
import app.lockin.ui.kit.Buttons
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.DateWheels
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Hairline
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.PhotoRow
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Toggle
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.number
import app.lockin.ui.kit.rememberPhotoSource
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Formulaire d'objectif, partagé par la première ouverture et par Cap. */
@Composable
fun GoalForm(goal: Goal, chooseCategory: Boolean, onChange: (Goal) -> Unit) {
    var start by rememberSaveable(goal.category) { mutableStateOf(goal.startValue?.fr().orEmpty()) }
    var target by rememberSaveable(goal.category) { mutableStateOf(if (goal.target == 0.0) "" else goal.target.fr()) }
    if (chooseCategory) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.goals.forEach { c -> Choice(c.label, goal.category == c.name, icon = c.icon()) { onChange(goal.copy(category = c.name)) } }
    }
    Field("Objectif", goal.title, hint = "Courir 10 km en moins de 50 min") { onChange(goal.copy(title = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Field("Valeur actuelle", start, Modifier.weight(1f), hint = "à mesurer", number = true) { start = it; onChange(goal.copy(startValue = it.number())) }
        Field("Cible", target, Modifier.weight(1f), hint = "15", number = true) { target = it; onChange(goal.copy(target = it.number() ?: 0.0)) }
        Field("Unité", goal.unit, Modifier.weight(0.7f), hint = "/20") { onChange(goal.copy(unit = it.take(10))) }
    }
    Field("Étapes intermédiaires", goal.steps, hint = "14 ; 14,5") { onChange(goal.copy(steps = it)) }
    Field("Ce qui me motive", goal.motivation, hint = "Pourquoi ça compte vraiment", lines = 3) { onChange(goal.copy(motivation = it)) }
    Field("Prochaine action", goal.nextAction, hint = "Réviser le français") { onChange(goal.copy(nextAction = it)) }
    Field("Première étape concrète", goal.nextDetail, hint = "Retrouver les trois axes du commentaire", lines = 2) { onChange(goal.copy(nextDetail = it)) }
    Line("Échéance", icon = Ic.CALENDAR, value = goal.deadline?.let { LocalDate.ofEpochDay(it).full() } ?: "Aucune") {
        Toggle(goal.deadline != null, "Échéance") { onChange(goal.copy(deadline = if (it) LocalDate.now().plusMonths(3).toEpochDay() else null)) }
    }
    if (goal.deadline != null) DateWheels(goal.deadline, Modifier.fillMaxWidth()) { onChange(goal.copy(deadline = it)) }
    Spacer(Modifier.height(16.dp))
    Txt("Photographie", T.Small, color = C.Mute)
    PhotoRow(goal.photo, Modifier.padding(top = 10.dp)) { onChange(goal.copy(photo = it)) }
}

val Goal.valid get() = title.isNotBlank() && target != 0.0

@Composable
fun GoalSheet(vm: AppVm, goal: Goal?, onDismiss: () -> Unit) = Sheet(if (goal == null) "Nouvel objectif" else "Modifier l'objectif", onDismiss, full = true) { close ->
    var draft by remember { mutableStateOf(goal ?: Goal(category = "PERSO", title = "", target = 0.0)) }
    var sure by remember { mutableStateOf(false) }
    if (goal == null) {
        Txt("Partir d'un exemple", T.Small, color = C.Mute)
        FlowRow(Modifier.padding(top = 8.dp, bottom = 14.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Seeds.goals.forEach { g -> Choice(g.cat.label, false, icon = g.cat.icon()) { draft = g } }
        }
        Hairline()
        Spacer(Modifier.height(14.dp))
    }
    androidx.compose.runtime.key(if (goal == null) draft.category + draft.position else "x") { GoalForm(draft, true) { draft = it } }
    Spacer(Modifier.height(24.dp))
    GoldButton("Enregistrer", enabled = draft.valid) { vm.go { vm.repo.saveGoal(draft) }; close() }
    if (goal != null) {
        if (!sure) Quiet("Supprimer cet objectif", Modifier.padding(top = 6.dp), Ic.TRASH) { sure = true }
        else Column(Modifier.padding(top = 14.dp)) {
            Txt("Son historique sera effacé. Tes souvenirs restent dans l'album.", T.Body, color = C.Soft)
            Buttons(Modifier.padding(top = 10.dp)) {
                GlassButton("Garder", Modifier.weight(1f)) { sure = false }
                GlassButton("Supprimer", Modifier.weight(1f), Ic.TRASH) { vm.go { vm.repo.deleteGoal(goal) }; close() }
            }
        }
    }
}

@Composable
fun ProgressSheet(vm: AppVm, goal: Goal, current: Double?, onDismiss: () -> Unit) = Sheet("Ma progression", onDismiss) { close ->
    // Un compteur qui part de zéro (euros, sorties) s'alimente plus naturellement par ajout.
    val counter = goal.startValue == 0.0 && goal.target > 0
    var add by remember { mutableStateOf(counter) }
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<String?>(null) }
    val source = rememberPhotoSource { photo = it.ref }
    if (current != null) Txt("Aujourd'hui : ${current.withUnit(goal.unit)}", T.Value, color = C.Gold)
    else Txt("Ta première mesure servira de point de départ.", T.Body, color = C.Soft)
    if (counter) Buttons(Modifier.padding(top = 12.dp)) {
        Choice("Ajouter", add, Modifier.weight(1f)) { add = true }
        Choice("Nouveau total", !add, Modifier.weight(1f)) { add = false }
    }
    Field(if (add) "À ajouter" else "Nouvelle valeur", text, hint = if (add) "50" else current?.fr() ?: "0", number = true, suffix = goal.unit, large = true) { text = it }
    Field("Une note", note, hint = "Ce qui a changé", lines = 3) { note = it }
    Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        GlassButton("Photo", Modifier.weight(1f), Ic.IMAGE) { source.pick() }
        GlassButton("Appareil", Modifier.weight(1f), Ic.CAMERA, 0.7f) { source.take() }
        if (photo != null) Photo(photo, Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)))
    }
    Spacer(Modifier.height(20.dp))
    val typed = text.number()
    GoldButton("Enregistrer", icon = Ic.CHECK, enabled = typed != null) {
        val v = typed!! + if (add) current ?: 0.0 else 0.0
        vm.go { vm.repo.addProgress(goal, v, note.trim(), photo, System.currentTimeMillis()) }
        close()
    }
}

@Composable
fun GoalHistorySheet(vm: AppVm, goal: Goal, history: List<Progress>, onDismiss: () -> Unit) = Sheet("Historique", onDismiss) { _ ->
    if (history.isEmpty()) Txt("Rien pour l'instant. Chaque mesure ajoutée apparaîtra ici.", T.Body, color = C.Soft)
    if (history.size >= 2) { Curve(history.reversed().map { it.value }); Spacer(Modifier.height(16.dp)) }
    var asked by remember { mutableStateOf<Long?>(null) }
    history.forEach { p ->
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(p.value.withUnit(goal.unit), T.Sub)
                Txt(Instant.ofEpochMilli(p.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().full(), T.Small, color = C.Mute)
                if (p.note.isNotBlank()) Txt(p.note, T.Body, Modifier.padding(top = 3.dp), C.Soft)
            }
            if (p.photo != null) { Photo(p.photo, Modifier.size(54.dp).clip(RoundedCornerShape(16.dp))); Spacer(Modifier.width(8.dp)) }
            if (asked == p.id) Quiet("Effacer ?", color = C.Glow) { vm.go { vm.repo.goals.deleteProgress(p.id); vm.repo.photos.delete(p.photo) } }
            else RoundButton(Ic.TRASH, "Effacer cette mesure", size = 44.dp, tint = C.Mute) { asked = p.id }
        }
        Hairline(strength = 0.2f)
    }
}

/** Courbe des mesures, sans quadrillage : la forme suffit. */
@Composable
private fun Curve(values: List<Double>) = Canvas(Modifier.fillMaxWidth().height(96.dp).padding(vertical = 8.dp)) {
    val lo = values.min()
    val span = (values.max() - lo).takeIf { it > 0 } ?: 1.0
    val pts = values.mapIndexed { i, v -> Offset(size.width * i / values.lastIndex.toFloat(), (size.height * (1 - (v - lo) / span)).toFloat()) }
    val p = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1..pts.lastIndex) { val a = pts[i - 1]; val b = pts[i]; val m = (a.x + b.x) / 2; cubicTo(m, a.y, m, b.y, b.x, b.y) }
    }
    val area = Path().apply { addPath(p); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
    drawPath(area, Brush.verticalGradient(listOf(C.Gold.copy(alpha = 0.22f), Color.Transparent)))
    drawPath(p, Brush.horizontalGradient(listOf(C.Copper, C.Glow)), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(C.Glacier.copy(alpha = 0.25f), 9.dp.toPx(), pts.last())
    drawCircle(C.Glacier, 3.5.dp.toPx(), pts.last())
}

