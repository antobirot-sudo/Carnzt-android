package app.lockin.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lockin.data.Block
import app.lockin.data.Planner
import app.lockin.data.clock
import app.lockin.data.minutes
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Hairline
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.minuteOfDay
import app.lockin.ui.rememberNow
import app.lockin.ui.task
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import java.time.LocalDate

/** Reprise : une journée mal partie n'est pas perdue. On choisit un temps réaliste, l'action s'y adapte. */
@Composable
fun RestartScreen(vm: AppVm, ui: Ui, onClose: () -> Unit) {
    val now by rememberNow()
    val today = now.toLocalDate()
    val minute = now.minuteOfDay
    val blocks = remember(ui, today) { ui.day(today) }
    // L'action reste celle de l'ouverture, même si le planning bouge pendant qu'on choisit.
    val action = remember { Planner.now(blocks, minute, false).let { it.late ?: it.current } }
    val task = action?.let { ui.task(it) } ?: ui.goals.firstOrNull()?.let { task(it) }
    var minutes by rememberSaveable { mutableIntStateOf(ui.settings.sessionMin) }
    var later by remember { mutableStateOf(false) }
    var replan by remember { mutableStateOf(false) }
    val drift = rememberDrift()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        Backdrop("asset:desk", full, drift = { drift.floatValue }, mist = 0.14f, meltFrom = 0.22f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) { RoundButton(Ic.CLOSE, "Fermer", onClick = onClose) }
            Spacer(Modifier.height(full * 0.10f))
            Column(Modifier.padding(horizontal = 28.dp)) {
                Txt("Il est ${minute.clock()}", T.Small, Modifier.arrive(0), C.Gold)
                Txt(remainder(minute), T.Hero, Modifier.padding(top = 6.dp).arrive(1))
                Txt("De combien de temps as-tu envie, là, maintenant ?", T.Body, Modifier.padding(top = 10.dp).arrive(2), C.Soft)
            }
            Spacer(Modifier.height(full * 0.03f))
            DurationDial(minutes, Modifier.arrive(3)) { minutes = it }
            if (task != null) Column(Modifier.padding(horizontal = 28.dp).arrive(4), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(task.title, T.Heading, align = TextAlign.Center, maxLines = 2)
                AnimatedContent(
                    Planner.adapt(task.category, task.detail, minutes), transitionSpec = { fadeIn(tween(240, 60)) togetherWith fadeOut(tween(120)) }, label = "action",
                ) { Txt(it, T.Body, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp), C.Soft, TextAlign.Center) }
                GoldButton("Commencer", icon = Ic.PLAY, trailing = minutes.minutes()) { vm.start(task, minutes) }
                Spacer(Modifier.height(10.dp))
                if (action != null) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                    GlassButton("Décaler", Modifier.weight(1f), Ic.LATER) { later = true }
                    GlassButton("Réorganiser", Modifier.weight(1.25f), Ic.SWAP, 0.7f) { replan = true }
                }
            }
        }
        if (later && action != null) LaterSheet(vm, blocks, action, today, minute) { later = false }
        if (replan && action != null) ReplanSheet(vm, ui, blocks, action, minutes, minute, today, { replan = false }) { vm.start(ui.task(action), minutes) }
    }
}

/** Aperçu avant de toucher au planning : rien ne change tant que l'ordre n'est pas validé. */
@Composable
private fun ReplanSheet(
    vm: AppVm, ui: Ui, blocks: List<Block>, action: Block, minutes: Int, minute: Int, today: LocalDate, onDismiss: () -> Unit, onStart: () -> Unit,
) = Sheet("La suite, autrement", onDismiss) { close ->
    val plan = remember { Planner.replan(blocks, action, minute, minutes, ui.settings.bedtime) }
    plan.kept.filter { it.open && it.endMin > minute }.forEachIndexed { i, b ->
        PlanRow(b.startMin.clock(), if (b.id == action.id) ui.task(b).title else b.title, b.durationMin.minutes(), b, b.id == action.id, Modifier.arrive(i))
    }
    if (plan.tomorrow.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Section("Demain")
        plan.tomorrow.forEach { PlanRow("", it.title, it.durationMin.minutes(), it, false, Modifier.graphicsLayer { alpha = 0.7f }) }
    }
    Spacer(Modifier.height(22.dp))
    GoldButton("Valider et commencer", icon = Ic.CHECK) {
        vm.go {
            vm.repo.editDay(today) { plan.kept }
            if (plan.tomorrow.isNotEmpty()) vm.repo.editDay(today.plusDays(1)) { l -> l + plan.tomorrow.map { it.copy(id = 0, day = null, templateId = null) } }
            // L'activité a pu changer d'identifiant en étant copiée sur la date du jour.
            val pinned = vm.repo.resolved(today).firstOrNull { it.title == action.title && it.startMin == minute }
            if (pinned != null) vm.start(ui.task(pinned), minutes) else onStart()
        }
        close()
    }
}

@Composable
private fun PlanRow(time: String, title: String, length: String, b: Block, hot: Boolean, modifier: Modifier = Modifier) = Column(modifier) {
    Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(66.dp)) { Txt(time, T.Small, color = if (hot) C.Glacier else C.Mute) }
        Icon(b.cat.icon(), 19.dp, C.Gold)
        Spacer(Modifier.width(12.dp))
        Txt(title, if (hot) T.Sub else T.Label, Modifier.weight(1f), maxLines = 1)
        Txt(length, T.Small, color = C.Soft)
    }
    Hairline(strength = 0.2f)
}
