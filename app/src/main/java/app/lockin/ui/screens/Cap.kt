package app.lockin.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableIntStateOf
import app.lockin.data.Progress
import app.lockin.data.short
import app.lockin.ui.kit.BandDial
import app.lockin.ui.kit.HoldButton
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.Seal
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.rememberLife
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.minuteOfDay
import app.lockin.ui.rememberNow
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.fr
import app.lockin.data.full
import app.lockin.data.minutes
import app.lockin.data.withUnit
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.LiquidBar
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.Rolling
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Tab
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.task
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private enum class CapSheet { NONE, PROGRESS, EDIT, NEW, HISTORY, CHART, LAUNCH }

@Composable
fun CapScreen(vm: AppVm, ui: Ui, goalId: Long?, onGoal: (Long) -> Unit) {
    val goal = ui.goal(goalId) ?: ui.goals.firstOrNull()
    var sheet by remember { mutableStateOf(CapSheet.NONE) }
    var step by remember(goal?.id) { mutableStateOf<Int?>(null) }
    val scroll = rememberScrollState()
    val life = rememberLife(goal?.id to scroll.isScrollInProgress)
    val now by rememberNow()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (goal == null) {
            Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("Où veux-tu aller ?", T.Title)
                Txt("Chaque objectif aura sa montagne et son sentier.", T.Body, Modifier.padding(top = 8.dp, bottom = 24.dp), C.Soft)
                GoldButton("Créer un objectif", icon = Ic.PLUS) { sheet = CapSheet.NEW }
            }
        } else {
            val current = ui.current(goal)
            val history = ui.history(goal)
            val screen = maxHeight
            val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            // Bouton, prochaine action et cartes tiennent au-dessus de la barre ; la montagne prend tout le reste.
            val button = (screen - bottom - 84.dp - 248.dp).coerceAtLeast(top + 424.dp)
            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Mountain(
                    goal, current, now.minuteOfDay / 60f, { life.value }, { scroll.value.toFloat() }, top + 6.dp, step, { step = it?.takeIf { i -> i >= 0 } },
                    Modifier.fillMaxWidth().height(button + 84.dp),
                )
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 104.dp)) {
                    Column(Modifier.height(button)) {
                        GoalBar(ui.goals, goal, Modifier.padding(start = 16.dp, end = 16.dp, top = top + 6.dp)) { onGoal(it) }
                        AnimatedContent(goal, Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp), contentKey = { it.id }, transitionSpec = {
                            (fadeIn(tween(420, 220)) + slideInVertically(spring(0.9f, 160f)) { it / 4 }) togetherWith (fadeOut(tween(180)) + slideOutVertically(tween(240)) { -it / 6 })
                        }, label = "cible") { g ->
                            Column {
                                Txt(g.title, T.Sub, maxLines = 1)
                                Row(Modifier.padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val c = ui.current(g)
                                    if (c == null) Txt("À mesurer", T.Small, color = C.Glacier) else Rolling(c.fr(), T.Value, color = C.Glacier)
                                    ArrowText("  →  ${g.target.withUnit(g.unit)}", style = T.Value, end = false)
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Box(Modifier.padding(horizontal = 24.dp)) { this@Column.AnimatedVisibility(step != null) { step?.let { StepCard(goal, it, current, ui) } } }
                    }
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        HoldButton("Enregistrer", Modifier.padding(horizontal = 12.dp), holdMs = 1000, gold = true, icon = Ic.PLUS, height = 58.dp) { sheet = CapSheet.PROGRESS }
                        NextAction(goal, Modifier.padding(top = 12.dp)) { sheet = if (goal.nextAction.isBlank()) CapSheet.EDIT else CapSheet.LAUNCH }
                        Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(104.dp), Arrangement.spacedBy(10.dp)) {
                            GraphCard(goal, history, current, Modifier.weight(1f)) { sheet = CapSheet.CHART }
                            HistoryCard(goal, history, Modifier.weight(1.35f)) { sheet = CapSheet.HISTORY }
                        }

                        Column(Modifier.padding(horizontal = 6.dp)) {
                            Spacer(Modifier.height(34.dp))
                            Section("Pourquoi")
                            if (goal.motivation.isNotBlank()) Txt("« ${goal.motivation} »", T.Quote, Modifier.padding(top = 12.dp))
                            else Quiet("Écrire ce qui me motive", icon = Ic.HEART) { sheet = CapSheet.EDIT }
                            goal.deadline?.let { d ->
                                val date = LocalDate.ofEpochDay(d)
                                val left = ChronoUnit.DAYS.between(LocalDate.now(), date)
                                Txt("Échéance : " + date.full() + if (left > 0) ", dans $left jours." else ".", T.Small, Modifier.padding(top = 12.dp), C.Gold)
                            }
                            val spent = ui.sessions.filter { it.goalId == goal.id }.sumOf { it.actualMs } / 60_000
                            if (spent > 0) Txt("${spent.toInt().minutes()} de travail réel sur cet objectif.", T.Small, Modifier.padding(top = 12.dp), C.Soft)

                            val photos = history.mapNotNull { it.photo } + ui.memories.filter { it.goalId == goal.id }.map { it.photo }
                            if (photos.isNotEmpty()) {
                                Spacer(Modifier.height(28.dp))
                                Section("Sur le chemin")
                                Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                                    photos.forEach { Photo(it, Modifier.size(104.dp, 132.dp).clip(RoundedCornerShape(20.dp))) }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 18.dp), Arrangement.SpaceBetween) {
                                Quiet("Modifier l'objectif", icon = Ic.PENCIL) { sheet = CapSheet.EDIT }
                                Quiet("Nouvel objectif", icon = Ic.PLUS) { sheet = CapSheet.NEW }
                            }
                        }
                    }
                }
            }
        }
        val none = { sheet = CapSheet.NONE }
        when (sheet) {
            CapSheet.PROGRESS -> goal?.let { ProgressSheet(vm, it, ui.current(it), none) }
            CapSheet.EDIT -> goal?.let { GoalSheet(vm, it, none) }
            CapSheet.NEW -> GoalSheet(vm, null, none)
            CapSheet.HISTORY -> goal?.let { GoalHistorySheet(vm, it, ui.history(it), none) }
            CapSheet.CHART -> goal?.let { ChartSheet(it, ui.history(it), ui.current(it), { sheet = CapSheet.PROGRESS }) { if (sheet == CapSheet.CHART) none() } }
            CapSheet.LAUNCH -> goal?.let { LaunchSheet(vm, ui, it, none) }
            CapSheet.NONE -> {}
        }
    }
}

/** La prochaine action : un anneau à toucher, puis le choix du temps et le lancement. */
@Composable
private fun NextAction(goal: Goal, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress()
    Row(modifier.fillMaxWidth().height(54.dp).squash(press, 0.02f).touch(press, label = "Lancer la prochaine action", onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(50.dp).glass(25.dp, 0.35f, 0.55f, 1.4f), Alignment.Center) { Icon(if (goal.nextAction.isBlank()) Ic.PENCIL else Ic.PLAY, 19.dp, C.Glow) }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Txt("Prochaine action", T.Tiny, color = C.Gold)
            Txt(goal.nextAction.ifBlank { "À choisir" }, T.Value, maxLines = 1)
        }
        Icon(Ic.RIGHT, 15.dp, C.Gold)
    }
}

@Composable
private fun GraphCard(goal: Goal, history: List<Progress>, current: Double?, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress()
    Column(modifier.fillMaxHeight().squash(press, 0.04f).glass(28.dp, 0.3f, 0.62f).touch(press, label = "Ouvrir le suivi", onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt("Suivi", T.Tiny, color = C.Gold)
            Spacer(Modifier.weight(1f))
            if (current != null) Txt(current.fr(), T.Value, maxLines = 1)
        }
        Curve(goal, history, Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp))
    }
}

@Composable
private fun HistoryCard(goal: Goal, history: List<Progress>, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress()
    Column(modifier.fillMaxHeight().squash(press, 0.03f).glass(28.dp, 0.65f, 0.62f).touch(press, label = "Ouvrir l'historique", onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp)) {
        Txt("Historique", T.Tiny, color = C.Gold)
        Spacer(Modifier.weight(1f))
        if (history.isEmpty()) Txt("Ta première mesure s'écrira ici.", T.Small, color = C.Soft)
        history.take(2).forEachIndexed { i, p ->
            Row(Modifier.fillMaxWidth().padding(top = if (i == 0) 0.dp else 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(p.value.withUnit(goal.unit), T.Value, color = if (i == 0) C.Ivory else C.Soft, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Txt(Instant.ofEpochMilli(p.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().short(), T.Tiny, color = C.Mute, maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun LaunchSheet(vm: AppVm, ui: Ui, goal: Goal, onDismiss: () -> Unit) = Sheet("Prochaine action", onDismiss) { close ->
    val chrome = LocalChrome.current
    var minutes by remember { mutableIntStateOf(ui.settings.sessionMin) }
    Txt(goal.nextAction, T.Sub)
    if (goal.nextDetail.isNotBlank()) Txt(goal.nextDetail, T.Body, Modifier.padding(top = 2.dp), C.Soft)
    BandDial(minutes, Modifier.padding(top = 10.dp), 132.dp) { minutes = it }
    Spacer(Modifier.height(10.dp))
    HoldButton("Lancer l'activité", seal = Seal.LAUNCH, holdMs = 1500, gold = true, icon = Ic.PLAY, onDoneAt = { chrome.spark = it }) { vm.start(task(goal), minutes); close() }
}

/** Jusqu'à quatre objectifs, la même matière liquide que la navigation. Au-delà, une rangée qui défile. */
@Composable
private fun GoalBar(goals: List<Goal>, goal: Goal, modifier: Modifier, onGoal: (Long) -> Unit) {
    if (goals.size in 2..4) LiquidBar(goals.map { Tab(it.cat.label, it.cat.icon()) }, goals.indexOfFirst { it.id == goal.id }.coerceAtLeast(0), modifier.fillMaxWidth(), 66.dp) { onGoal(goals[it].id) }
    else if (goals.size > 4) Row(modifier.fillMaxWidth().height(66.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        goals.forEach { g -> Choice(g.cat.label, g.id == goal.id, icon = g.cat.icon()) { onGoal(g.id) } }
    } else Spacer(modifier.height(66.dp))
}

@Composable
private fun StepCard(goal: Goal, index: Int, current: Double?, ui: Ui) {
    val steps = remember(goal) { Planner.steps(goal) }
    val v = steps.getOrNull(index) ?: return
    val up = goal.target >= (goal.startValue ?: goal.target)
    val reached = current != null && if (up) current >= v else current <= v
    val at = ui.history(goal).lastOrNull { if (up) it.value >= v else it.value <= v }
    Column(Modifier.padding(bottom = 14.dp).fillMaxWidth().glass(26.dp, 0.25f, 0.86f).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Txt(v.withUnit(goal.unit), T.Sub)
        Txt(
            when {
                index == 0 && goal.startValue != null -> "Le point de départ."
                reached && at != null -> "Atteint le ${Instant.ofEpochMilli(at.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().full()}."
                reached -> "Déjà franchi."
                current == null -> "Le sommet. Ajoute une première mesure pour tracer le chemin."
                index == steps.lastIndex -> "Le sommet. Encore ${kotlin.math.abs(v - current).withUnit(goal.unit.takeIf { !it.startsWith("/") }.orEmpty())}."
                else -> "Encore ${kotlin.math.abs(v - current).withUnit(goal.unit.takeIf { !it.startsWith("/") }.orEmpty())} avant cette étape."
            }, T.Body, Modifier.padding(top = 2.dp), C.Soft,
        )
    }
}
