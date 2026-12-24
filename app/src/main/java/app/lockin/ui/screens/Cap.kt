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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.fr
import app.lockin.data.full
import app.lockin.data.minutes
import app.lockin.data.withUnit
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.LiquidBar
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.Rolling
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Tab
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.task
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private enum class CapSheet { NONE, PROGRESS, EDIT, NEW, HISTORY }

@Composable
fun CapScreen(vm: AppVm, ui: Ui, goalId: Long?, onGoal: (Long) -> Unit, onWeek: () -> Unit) {
    val goal = ui.goal(goalId) ?: ui.goals.firstOrNull()
    var sheet by remember { mutableStateOf(CapSheet.NONE) }
    var step by remember(goal?.id) { mutableStateOf<Int?>(null) }
    val scroll = rememberScrollState()
    val drift = rememberDrift(goal?.id)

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
            val width = maxWidth
            val land = landOf(goal.cat)
            val screen = maxHeight
            val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            // La montagne remplit la largeur ; son sommet reste sous les chiffres.
            val mountain = (width * land.aspect).coerceAtLeast(maxHeight * 0.78f)
            Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Mountain(
                    goal, current, { drift.floatValue }, { scroll.value.toFloat() }, step, { step = it?.takeIf { i -> i >= 0 } },
                    Modifier.fillMaxWidth().height(mountain).offset(y = 60.dp + top),
                )
                Column(Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding().padding(bottom = 108.dp)) {
                    GoalBar(ui.goals, goal, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)) { onGoal(it) }
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Txt("Objectif", T.Sub, color = C.Gold)
                            AnimatedContent(goal, contentKey = { it.id }, transitionSpec = {
                                (fadeIn(tween(420, 220)) + slideInVertically(spring(0.9f, 160f)) { it / 4 }) togetherWith (fadeOut(tween(180)) + slideOutVertically(tween(240)) { -it / 6 })
                            }, label = "cible") { g ->
                                Column {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        Txt(g.target.fr(), T.Hero.copy(fontSize = T.Hero.fontSize * 1.1f, lineHeight = T.Hero.lineHeight * 1.1f))
                                        if (g.unit.startsWith("/")) {
                                            Txt(" / ", T.Hero, color = C.Glacier); Txt(g.unit.drop(1), T.Hero.copy(fontSize = T.Hero.fontSize * 1.1f, lineHeight = T.Hero.lineHeight * 1.1f))
                                        } else if (g.unit.isNotBlank()) Txt(" " + g.unit, T.Heading, Modifier.padding(bottom = 5.dp), C.Gold)
                                    }
                                    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val c = ui.current(g)
                                        Txt(if (c == null) "À mesurer" else "Actuellement", T.Small, color = C.Soft)
                                        Spacer(Modifier.width(12.dp))
                                        if (c != null) Rolling(c.fr(), T.Sub)
                                    }
                                }
                            }
                        }
                        RoundButton(Ic.CALENDAR, "Ma semaine", onClick = onWeek)
                        Spacer(Modifier.width(8.dp))
                        RoundButton(Ic.PLUS, "Nouvel objectif") { sheet = CapSheet.NEW }
                    }
                    // Le bouton se pose toujours juste au-dessus de la barre, quelle que soit la hauteur de l'écran.
                    Spacer(Modifier.height((screen - bottom - 178.dp - top - 206.dp).coerceAtLeast(300.dp)))

                    Column(Modifier.padding(horizontal = 24.dp)) {
                        AnimatedVisibility(step != null) { step?.let { StepCard(goal, it, current, ui) } }
                        GoldButton("Ajouter une progression", icon = Ic.PLUS) { sheet = CapSheet.PROGRESS }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
                            Quiet("Historique", icon = Ic.HISTORY) { sheet = CapSheet.HISTORY }
                            Quiet("Modifier", icon = Ic.PENCIL) { sheet = CapSheet.EDIT }
                        }

                        Spacer(Modifier.height(20.dp))
                        Txt(goal.title, T.Heading)
                        goal.deadline?.let { d ->
                            val date = LocalDate.ofEpochDay(d)
                            val left = ChronoUnit.DAYS.between(LocalDate.now(), date)
                            Txt(date.full() + if (left > 0) " · dans $left jours" else "", T.Small, Modifier.padding(top = 6.dp), C.Gold)
                        }
                        Spacer(Modifier.height(28.dp))
                        Section("Pourquoi")
                        if (goal.motivation.isNotBlank()) Txt("« ${goal.motivation} »", T.Quote, Modifier.padding(top = 12.dp))
                        else Quiet("Écrire ce qui me motive", icon = Ic.HEART) { sheet = CapSheet.EDIT }

                        Spacer(Modifier.height(28.dp))
                        Section("Prochaine action")
                        if (goal.nextAction.isNotBlank()) {
                            Txt(goal.nextAction, T.Sub, Modifier.padding(top = 12.dp))
                            if (goal.nextDetail.isNotBlank()) Txt(goal.nextDetail, T.Body, Modifier.padding(top = 2.dp), C.Soft)
                            GlassButton("Commencer · ${ui.settings.sessionMin.minutes()}", Modifier.padding(top = 14.dp), Ic.PLAY) { vm.start(task(goal), ui.settings.sessionMin) }
                        } else Quiet("Choisir la prochaine action", icon = Ic.PENCIL) { sheet = CapSheet.EDIT }

                        val time = ui.sessions.filter { it.goalId == goal.id }.sumOf { it.actualMs } / 60_000
                        if (time > 0) Txt("${time.toInt().minutes()} de travail réel sur cet objectif.", T.Small, Modifier.padding(top = 16.dp), C.Mute)

                        val photos = history.mapNotNull { it.photo } + ui.memories.filter { it.goalId == goal.id }.map { it.photo }
                        if (photos.isNotEmpty()) {
                            Spacer(Modifier.height(28.dp))
                            Section("Sur le chemin")
                            Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                                photos.forEach { Photo(it, Modifier.size(104.dp, 132.dp).clip(RoundedCornerShape(20.dp))) }
                            }
                        }
                    }
                }
            }
        }
        when (sheet) {
            CapSheet.PROGRESS -> goal?.let { ProgressSheet(vm, it, ui.current(it)) { sheet = CapSheet.NONE } }
            CapSheet.EDIT -> goal?.let { GoalSheet(vm, it) { sheet = CapSheet.NONE } }
            CapSheet.NEW -> GoalSheet(vm, null) { sheet = CapSheet.NONE }
            CapSheet.HISTORY -> goal?.let { GoalHistorySheet(vm, it, ui.history(it)) { sheet = CapSheet.NONE } }
            CapSheet.NONE -> {}
        }
    }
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
