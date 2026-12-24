package app.lockin.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.lockin.BuildInfo
import app.lockin.data.Arc
import app.lockin.data.Block
import app.lockin.data.DayTemplate
import app.lockin.data.HapticLevel
import app.lockin.data.Planner
import app.lockin.data.WeekSlot
import app.lockin.data.arcRange
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.data.minutes
import app.lockin.timer.Notifications
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.Buttons
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.DateWheels
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.PhotoRow
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.TimeWheels
import app.lockin.ui.kit.Toggle
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.icon
import app.lockin.ui.theme.C
import app.lockin.widget.TimerWidget
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.T
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate

val MOMENTS = listOf("MATIN" to "Matin", "MIDI" to "Midi", "APREM" to "Après-midi", "SOIR" to "Soir")

private sealed interface Panel {
    data object None : Panel
    data class Time(val title: String, val value: Int, val set: (Int) -> Unit) : Panel
    data object Length : Panel
    data class EditArc(val arc: Arc?) : Panel
    data class Template(val id: Long) : Panel
    data class Slot(val week: String, val day: Int) : Panel
    data object Restore : Panel
}

@Composable
fun SettingsScreen(vm: AppVm, ui: Ui, onClose: () -> Unit) {
    val s = ui.settings
    val haptics = LocalHaptics.current
    val chrome = LocalChrome.current
    var manual by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var panel by remember { mutableStateOf<Panel>(Panel.None) }
    var name by remember { mutableStateOf(s.firstName) }
    var message by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(message) { if (message != null) { delay(5000); message = null } }
    LaunchedEffect(name) { if (name != s.firstName) { delay(400); vm.settings { it.copy(firstName = name.trim()) } } }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        if (u != null) vm.export(u) { ok -> message = if (ok) "Sauvegarde enregistrée." else "La sauvegarde n'a pas pu être écrite." }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) vm.restore(u) { ok -> message = if (ok) "Tout est restauré." else "Ce fichier n'est pas une sauvegarde Lock-in. Rien n'a changé." }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        vm.settings { it.copy(reminders = ok) }
        if (!ok) message = "Android bloque les notifications de Lock-in. Tu peux les autoriser dans les réglages du téléphone."
    }

    Box(Modifier.fillMaxSize().drawBehind { drawRect(C.Night) }) {
        Backdrop("asset:window", 400.dp, mist = 0.12f, meltFrom = 0.1f, dim = 0.15f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(bottom = 40.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) { RoundButton(Ic.CLOSE, "Fermer", onClick = onClose) }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Txt(if (s.firstName.isBlank()) "Mon espace" else "L'espace ${if (s.firstName.first().lowercaseChar() in "aeiouyhéèêàâîïôûAEIOUYH") "d'" else "de "}${s.firstName}", T.Title, Modifier.padding(top = 26.dp, bottom = 10.dp).arrive(0))
                Field("Prénom", name) { name = it }

                Head("Mes arcs")
                ui.arcs.sortedByDescending { it.startDay }.forEach { a ->
                    Line(a.name, icon = if (a.id == ui.arc?.id) Ic.SUN else Ic.MOON, value = if (a.id == ui.arc?.id) "actif" else null, onClick = { panel = Panel.EditArc(a) })
                }
                Quiet("Préparer un nouvel arc", icon = Ic.PLUS) { panel = Panel.EditArc(null) }

                Head("Mon rythme")
                Line("Réveil en semaine", icon = Ic.SUN, value = s.wakeWeek.clock(), onClick = { panel = Panel.Time("Réveil en semaine", s.wakeWeek) { v -> vm.settings { it.copy(wakeWeek = v) } } })
                Line("Réveil le week-end", icon = Ic.SUN, value = s.wakeWeekend.clock(), onClick = { panel = Panel.Time("Réveil le week-end", s.wakeWeekend) { v -> vm.settings { it.copy(wakeWeekend = v) } } })
                Line("Début des cours", icon = Ic.BOOK, value = s.courseStart.clock(), onClick = { panel = Panel.Time("Début des cours", s.courseStart) { v -> vm.settings { it.copy(courseStart = v) } } })
                Line("Fin des cours", icon = Ic.BOOK, value = s.courseEnd.clock(), onClick = { panel = Panel.Time("Fin des cours", s.courseEnd) { v -> vm.settings { it.copy(courseEnd = v) } } })
                Line("Heure du coucher", icon = Ic.MOON, value = s.bedtime.clock(), onClick = { panel = Panel.Time("Heure du coucher", s.bedtime) { v -> vm.settings { it.copy(bedtime = v) } } })
                Line("Durée d'une séance", icon = Ic.CLOCK, value = s.sessionMin.minutes(), onClick = { panel = Panel.Length })
                Txt("Le coucher limite ce que « Réorganiser » place le soir. Les horaires des activités se règlent dans les journées types.", T.Small, Modifier.padding(top = 10.dp), C.Mute)

                Head("Journées types")
                Line("Alterner semaines A et B", icon = Ic.SWAP) { Toggle(s.abWeeks, "Semaines A et B") { on -> vm.settings { it.copy(abWeeks = on) } } }
                val letter = Planner.weekLetter(LocalDate.now(), s)
                AnimatedVisibility(s.abWeeks) {
                    Buttons(Modifier.padding(vertical = 12.dp)) {
                        Txt("Cette semaine", T.Body, Modifier.weight(1f), C.Soft)
                        listOf("A", "B").forEach { w ->
                            Choice(w, letter == w) { if (letter != w) vm.settings { it.copy(weekARef = Planner.monday(LocalDate.now()).toEpochDay() + if (w == "A") 0 else 7) } }
                        }
                    }
                }
                (if (s.abWeeks) listOf("A", "B") else listOf("A")).forEach { w ->
                    if (s.abWeeks) Txt("Semaine $w", T.Sub, Modifier.padding(top = 16.dp, bottom = 4.dp), C.Gold)
                    DayOfWeek.entries.forEach { d ->
                        val id = ui.slots.firstOrNull { it.week == w && it.weekday == d.value }?.templateId
                        Line(d.fr(), value = ui.templates.firstOrNull { it.id == id }?.name ?: "Libre", onClick = { panel = Panel.Slot(w, d.value) })
                    }
                }

                Head("Sensations")
                Txt("Vibrations", T.Small, Modifier.padding(bottom = 10.dp), C.Mute)
                Buttons { HapticLevel.entries.forEach { l -> Choice(l.label, s.haptics == l, Modifier.weight(if (l == HapticLevel.OFF) 1.25f else 1f)) { haptics.level = l; haptics.confirm(); vm.settings { it.copy(haptics = l) } } } }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
                    Quiet("Cran", icon = Ic.VIBRATE) { haptics.notch() }
                    Quiet("Onde", icon = Ic.VIBRATE) { haptics.ripple() }
                    Quiet("Victoire", icon = Ic.VIBRATE) { haptics.victory() }
                }
                Line("Réduire les animations", icon = Ic.SPARK) { Toggle(s.reduceMotion, "Réduire les animations") { on -> vm.settings { it.copy(reduceMotion = on) } } }

                Head("Écran d'accueil")
                Txt("L'horloge et le lancement, sans ouvrir l'app.", T.Small, Modifier.padding(bottom = 4.dp), C.Mute)
                Line("Ajouter le widget minuteur", icon = Ic.CLOCK, onClick = { if (!TimerWidget.pin(context)) manual = true })
                if (manual) Txt("Ton écran d'accueil ne permet pas l'ajout direct. Appuie longuement sur un espace vide, puis Widgets, puis Lock-in.", T.Small, Modifier.padding(vertical = 6.dp), C.Gold)

                Head("Le point")
                Txt("À l'ouverture, Lock-in demande où en est chaque objectif.", T.Small, Modifier.padding(bottom = 10.dp), C.Mute)
                Buttons { listOf(3 to "3 jours", 7 to "7 jours", 0 to "Jamais").forEach { (n, t) -> Choice(t, s.checkEvery == n, Modifier.weight(1f)) { vm.settings { it.copy(checkEvery = n) } } } }
                Line("Faire le point maintenant", icon = Ic.COMPASS, onClick = { chrome.review = true })

                Head("Rappels")
                Line("Me prévenir au début d'une activité", icon = Ic.BELL) {
                    Toggle(s.reminders, "Rappels") { on ->
                        if (on && !Notifications.allowed(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.settings { it.copy(reminders = on) }
                    }
                }

                Head("Mes données")
                Txt("Tout reste sur ton téléphone. La sauvegarde est un fichier que tu gardes où tu veux, photos comprises.", T.Body, Modifier.padding(bottom = 6.dp), C.Soft)
                Line("Enregistrer une sauvegarde", icon = Ic.SHARE, onClick = { save.launch("lock-in-${LocalDate.now()}.zip") })
                Line("Restaurer une sauvegarde", icon = Ic.RESTORE, onClick = { panel = Panel.Restore })
                Txt("Lock-in ${BuildInfo.version(context)}", T.Tiny, Modifier.padding(top = 28.dp), C.Mute)
            }
        }
        message?.let { Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp)) { GlassButton(it, height = 58.dp) { message = null } } }

        val none = { panel = Panel.None }
        when (val p = panel) {
            Panel.None -> {}
            is Panel.Time -> TimeSheet(p.title, p.value, none, p.set)
            Panel.Length -> LengthSheet(s.sessionMin, none) { v -> vm.settings { it.copy(sessionMin = v) } }
            is Panel.EditArc -> ArcSheet(vm, ui, p.arc, none)
            is Panel.Template -> TemplateSheet(vm, ui, p.id, none)
            is Panel.Slot -> SlotSheet(vm, ui, p.week, p.day, none) { panel = Panel.Template(it) }
            Panel.Restore -> Sheet("Restaurer ?", none) { close ->
                Txt("Les données actuelles seront remplacées par celles du fichier.", T.Body, color = C.Soft)
                Spacer(Modifier.height(20.dp))
                GoldButton("Choisir le fichier", icon = Ic.RESTORE) { open.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")); close() }
            }
        }
    }
}

@Composable
private fun Head(text: String) = Section(text, Modifier.padding(top = 36.dp, bottom = 12.dp))

@Composable
fun TimeSheet(title: String, value: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) = Sheet(title, onDismiss) { close ->
    var v by remember { mutableIntStateOf(value) }
    TimeWheels(v, Modifier.fillMaxWidth()) { v = it }
    Spacer(Modifier.height(20.dp))
    GoldButton("Garder ${v.clock()}") { onPick(v); close() }
}

@Composable
private fun ArcSheet(vm: AppVm, ui: Ui, arc: Arc?, onDismiss: () -> Unit) = Sheet(if (arc == null) "Nouvel arc" else arc.name, onDismiss, full = true) { close ->
    var a by remember {
        val from = (ui.arcs.maxOfOrNull { it.endDay } ?: (LocalDate.now().toEpochDay() - 1)) + 1
        mutableStateOf(arc ?: Arc(name = "", startDay = from, endDay = from + 89, photo = "asset:hero"))
    }
    ArcForm(a) { a = it }
    Spacer(Modifier.height(24.dp))
    GoldButton("Enregistrer", enabled = a.name.isNotBlank() && a.endDay > a.startDay) {
        vm.go { val id = vm.repo.arcs.put(a.copy(name = a.name.trim())); if (arc == null && ui.arcs.isEmpty()) vm.repo.prefs.update { it.copy(activeArcId = id) } }; close()
    }
    if (arc != null && arc.id != ui.arc?.id) {
        GlassButton("Entrer dans cet arc", Modifier.fillMaxWidth().padding(top = 12.dp), Ic.SUN) { vm.settings { it.copy(activeArcId = arc.id) }; close() }
        Quiet("Supprimer cet arc", Modifier.padding(top = 6.dp), Ic.TRASH) { vm.go { vm.repo.arcs.delete(arc) }; close() }
    }
}

@Composable
fun ArcForm(a: Arc, onChange: (Arc) -> Unit) {
    Field("Nom", a.name, hint = "Kaizen Arc", large = true) { onChange(a.copy(name = it.take(28))) }
    Txt("Du", T.Small, Modifier.padding(top = 10.dp), C.Mute)
    DateWheels(a.startDay, Modifier.fillMaxWidth()) { onChange(a.copy(startDay = it, endDay = maxOf(a.endDay, it + 1))) }
    Txt("Au", T.Small, Modifier.padding(top = 6.dp), C.Mute)
    DateWheels(a.endDay, Modifier.fillMaxWidth()) { onChange(a.copy(endDay = it)) }
    Txt(if (a.endDay > a.startDay) arcRange(a) + " · ${a.endDay - a.startDay + 1} jours" else "La fin doit venir après le début.", T.Small, Modifier.padding(vertical = 10.dp), C.Gold)
    PhotoRow(a.photo) { onChange(a.copy(photo = it)) }
}

@Composable
private fun SlotSheet(vm: AppVm, ui: Ui, week: String, day: Int, onDismiss: () -> Unit, onOpen: (Long) -> Unit) = Sheet(DayOfWeek.of(day).fr() + if (ui.settings.abWeeks) " · $week" else "", onDismiss) { close ->
    val current = ui.slots.firstOrNull { it.week == week && it.weekday == day }?.templateId
    Txt("Journée type suivie", T.Small, Modifier.padding(bottom = 10.dp), C.Mute)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ui.templates.forEach { t -> Choice(t.name, t.id == current) { vm.go { vm.repo.plan.putSlot(WeekSlot(week, day, t.id)) } } }
    }
    Spacer(Modifier.height(20.dp))
    if (current != null) GoldButton("Ouvrir cette journée", icon = Ic.PENCIL) { close(); onOpen(current) }
    Buttons(Modifier.padding(top = 12.dp)) {
        if (current != null) GlassButton("Dupliquer", Modifier.weight(1f), Ic.PLUS) {
            vm.go { val n = ui.templates.firstOrNull { it.id == current }?.name.orEmpty(); val id = vm.repo.copyTemplate(current, "$n bis"); vm.repo.plan.putSlot(WeekSlot(week, day, id)) }; close()
        }
        GlassButton("Vierge", Modifier.weight(1f), Ic.PLUS, 0.7f) {
            vm.go { val id = vm.repo.plan.putTemplate(DayTemplate(name = "Journée ${ui.templates.size + 1}")); vm.repo.plan.putSlot(WeekSlot(week, day, id)) }; close()
        }
    }
}

@Composable
private fun TemplateSheet(vm: AppVm, ui: Ui, id: Long, onDismiss: () -> Unit) {
    val t = ui.templates.firstOrNull { it.id == id } ?: return onDismiss()
    var editing by remember { mutableStateOf<Block?>(null) }
    var adding by remember { mutableStateOf(false) }
    Sheet("Journée type", onDismiss, full = true) { close ->
        var name by remember { mutableStateOf(t.name) }
        LaunchedEffect(name) { if (name.isNotBlank() && name != t.name) { delay(400); vm.repo.plan.putTemplate(t.copy(name = name.trim())) } }
        Field("Nom", name) { name = it }
        ui.blocks.filter { it.templateId == id }.sortedBy { it.startMin }.forEach { b ->
            Line(b.title, icon = b.cat.icon(), value = b.startMin.clock() + " · " + b.durationMin.minutes(), onClick = { editing = b })
        }
        Spacer(Modifier.height(18.dp))
        GoldButton("Ajouter une activité", icon = Ic.PLUS) { adding = true }
        if (ui.slots.none { it.templateId == id }) Quiet("Supprimer cette journée type", Modifier.padding(top = 6.dp), Ic.TRASH) { vm.go { vm.repo.deleteTemplate(id) }; close() }
        Txt("Les dates que tu as déjà ajustées à la main gardent leur version.", T.Small, Modifier.padding(top = 12.dp), C.Mute)
    }
    val b = editing
    if (adding || b != null) BlockEditor(ui, b, null, { adding = false; editing = null }, onDelete = b?.let { { vm.go { vm.repo.plan.deleteBlock(it.id) } } }) { _, nb ->
        vm.go { vm.repo.plan.putBlock(nb.copy(templateId = id, day = null)) }
    }
}
