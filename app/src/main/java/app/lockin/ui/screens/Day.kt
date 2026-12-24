package app.lockin.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lockin.data.Block
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.Photos
import app.lockin.data.Status
import app.lockin.data.arcDay
import app.lockin.data.capFirst
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.data.long
import app.lockin.data.minutes
import app.lockin.data.withUnit
import app.lockin.timer.Phase
import app.lockin.ui.AppVm
import app.lockin.ui.Task
import app.lockin.ui.Ui
import app.lockin.ui.kit.ArcDial
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Hairline
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.Wheel
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.minuteOfDay
import app.lockin.ui.rememberNow
import app.lockin.ui.task
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import java.time.LocalDate
import java.time.ZoneId

private enum class DaySheet { NONE, LENGTH, OTHER, LATER }

val DIAL = listOf(5, 10, 15, 20, 30)

@Composable
fun DayScreen(
    vm: AppVm, ui: Ui, onGoal: (Long) -> Unit, onWeek: () -> Unit, onRestart: () -> Unit, onSettings: () -> Unit, onTimer: () -> Unit, onHistory: () -> Unit,
) {
    val now by rememberNow()
    val today = now.toLocalDate()
    val minute = now.minuteOfDay
    val timer by vm.timer.state.collectAsStateWithLifecycle()
    val blocks = remember(ui, today) { ui.day(today) }
    val dayStart = remember(today) { today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val worked = remember(ui.sessions, dayStart) { ui.sessions.filter { it.startedAt >= dayStart }.sumOf { it.actualMs } }
    val state = remember(blocks, minute, worked) { Planner.now(blocks, minute, workedToday = worked >= 60_000L) }

    var chosen by remember(today) { mutableStateOf<Task?>(null) }
    val live = state.current?.takeIf { minute >= it.startMin && minute < it.endMin }
    val lead = remember(ui.goals) { ui.goals.firstOrNull { it.cat.work } ?: ui.goals.firstOrNull() }
    val focus: Task? = chosen ?: live?.let { ui.task(it) }
    var minutes by rememberSaveable(focus?.title) { mutableIntStateOf(focus?.let { lengthFor(it, ui.settings.sessionMin) } ?: ui.settings.sessionMin) }
    var sheet by remember { mutableStateOf(DaySheet.NONE) }
    val scroll = rememberScrollState()
    val drift = rememberDrift()
    val arc = ui.arc

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        Backdrop(
            arc?.photo ?: "asset:hero", full * 0.60f,
            drift = { drift.floatValue + scroll.value * 0.004f }, scroll = { -scroll.value.toFloat() }, meltFrom = 0.40f, mist = 0.36f,
        )
        Column(Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding().navigationBarsPadding().padding(bottom = 104.dp)) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).arrive(0)) {
                    Txt(today.long(), T.Label)
                    if (arc != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt(arc.name, T.Value, color = C.Gold)
                        Txt("   ·   ", T.Small, color = C.Mute)
                        Txt(arcDay(arc, today), T.Small, color = C.Soft)
                    }
                }
                RoundButton(Ic.TUNE, "Réglages", onClick = onSettings)
            }
            Spacer(Modifier.height((full * 0.012f).coerceAtLeast(6.dp)))
            Txt("Mes objectifs", T.Title, Modifier.padding(horizontal = 24.dp).arrive(1))
            Spacer(Modifier.height((full * 0.092f).coerceAtLeast(24.dp)))
            Column(Modifier.padding(horizontal = 24.dp)) {
                ui.goals.take(3).forEachIndexed { i, g -> GoalRow(g, ui.current(g), Modifier.arrive(2 + i)) { onGoal(g.id) } }
                if (ui.goals.isEmpty()) Txt("Ajoute un premier objectif dans Cap.", T.Body, Modifier.padding(vertical = 20.dp), C.Soft)
            }
            Spacer(Modifier.height(24.dp))

            Column(Modifier.padding(horizontal = 24.dp).arrive(5)) {
                val scene = when {
                    timer != null && timer?.phase != Phase.FINISHED -> "timer"
                    chosen != null -> "focus:" + chosen!!.title
                    state.late != null && (live == null || !live.cat.work) -> "late"
                    live != null -> "focus:" + live.id
                    state.current != null -> "free"
                    else -> "done"
                }
                AnimatedContent(
                    scene, transitionSpec = {
                        (fadeIn(tween(260, 90)) + slideInVertically(spring(0.85f, 260f)) { it / 7 }) togetherWith (fadeOut(tween(150)) + slideOutVertically(tween(180)) { -it / 12 })
                    }, label = "maintenant",
                ) { s ->
                    Column {
                        when {
                            s == "timer" -> {
                                Section("En cours")
                                Headline(timer?.label.orEmpty(), if (timer?.phase == Phase.PAUSED) "En pause. Tout t'attend là où tu l'as laissé." else "La séance continue, même écran éteint.")
                                GoldButton("Revenir à la séance", icon = Ic.CLOCK, onClick = onTimer)
                            }
                            s == "late" -> state.late?.let { late ->
                                Section("Reprendre")
                                Headline(remainder(minute), "${ui.task(late).title}, en tout petit.")
                                GoldButton("Reprendre", icon = Ic.PLAY, trailing = ui.settings.sessionMin.minutes(), onClick = onRestart)
                                Row {
                                    Quiet("Voir ma journée", icon = Ic.CALENDAR, onClick = onWeek)
                                    Spacer(Modifier.weight(1f))
                                    Quiet("Autre chose", icon = Ic.SWAP) { sheet = DaySheet.OTHER }
                                }
                            }
                            s.startsWith("focus") -> focus?.let { f ->
                                val b = f.block
                                Section("Maintenant", trailing = { if (b != null) Txt("  " + b.startMin.clock(), T.Small, color = C.Soft) })
                                val still = b?.fixed == true && chosen == null
                                Headline(f.title, f.detail.ifBlank { if (b != null) "Jusqu'à ${b.endMin.clock()}." else "" })
                                if (still) GlassButton("C'est fait", Modifier.fillMaxWidth(), Ic.CHECK) { vm.setStatus(today, b!!, Status.DONE) }
                                else GoldButton("Commencer", icon = Ic.PLAY, trailing = minutes.minutes()) { vm.start(f, minutes); chosen = null }
                                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                    if (!still) Quiet("Durée", icon = Ic.CLOCK) { sheet = DaySheet.LENGTH }
                                    Quiet("Autre", icon = Ic.SWAP) { sheet = DaySheet.OTHER }
                                    if (b != null && !still) Quiet("Reporter", icon = Ic.LATER) { sheet = DaySheet.LATER }
                                }
                            }
                            s == "free" -> state.current?.let { n ->
                                Section("Maintenant")
                                Headline("Temps libre", "${n.title} à ${n.startMin.clock()}. D'ici là, c'est à toi.")
                                if (lead != null) GoldButton("Prendre de l'avance", icon = Ic.PLAY, trailing = ui.settings.sessionMin.minutes()) { vm.start(task(lead), ui.settings.sessionMin) }
                                Quiet("Choisir autre chose", icon = Ic.SWAP) { sheet = DaySheet.OTHER }
                            }
                            else -> {
                                Section("Maintenant")
                                Headline("La journée est bouclée.", "Repose-toi. Demain est déjà prêt.")
                                GlassButton("Choisir une activité", Modifier.fillMaxWidth(), Ic.SWAP) { sheet = DaySheet.OTHER }
                            }
                        }
                    }
                }

                val next = if (live == null && state.late == null) state.next ?: state.current?.takeIf { it.startMin > minute } else state.next
                Spacer(Modifier.height(6.dp))
                Hairline(strength = 0.25f)
                NextRow(next, onWeek)
                if (worked >= 60_000L) Quiet("${(worked / 60_000L).toInt().minutes()} de séance aujourd'hui", icon = Ic.HISTORY, onClick = onHistory)
            }
        }

        when (sheet) {
            DaySheet.LENGTH -> LengthSheet(minutes, { sheet = DaySheet.NONE }) { minutes = it }
            DaySheet.OTHER -> OtherSheet(ui, blocks, minute, { sheet = DaySheet.NONE }) { chosen = it; minutes = lengthFor(it, ui.settings.sessionMin) }
            DaySheet.LATER -> focus?.block?.let { b -> LaterSheet(vm, blocks, b, today, minute) { sheet = DaySheet.NONE } }
            DaySheet.NONE -> {}
        }
    }
}

fun lengthFor(t: Task, base: Int) = if (t.category.work || t.block == null) base else t.block.durationMin

fun remainder(minute: Int) = when {
    minute < 12 * 60 -> "La matinée reste à toi."
    minute < 18 * 60 -> "L'après-midi reste à toi."
    else -> "La soirée reste à toi."
}

@Composable
private fun Headline(title: String, detail: String) {
    Txt(title, T.Heading, Modifier.padding(top = 8.dp), maxLines = 2)
    if (detail.isNotBlank()) Txt(detail, T.Body, Modifier.padding(top = 4.dp), C.Soft, maxLines = 2)
    Spacer(Modifier.height(16.dp))
}

/** Un objectif : son nom, son cap, et la distance réellement parcourue. */
@Composable
private fun GoalRow(g: Goal, current: Double?, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress()
    val f = Planner.fraction(g, current)
    val shown = remember(g.id) { Animatable(0f) }
    val calm = LocalReduce.current
    LaunchedEffect(f) { if (calm) shown.snapTo(f ?: 0f) else shown.animateTo(f ?: 0f, spring(0.9f, 40f)) }
    Column(modifier.squash(press, 0.02f).touch(press, label = "Ouvrir la progression", onClick = onClick)) {
        Row(Modifier.fillMaxWidth().height(49.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(g.cat.icon(), 23.dp, C.Glow)
            Spacer(Modifier.width(14.dp))
            Txt(g.cat.label, T.Label, maxLines = 1)
            Spacer(Modifier.width(12.dp))
            val value = if (current != null) "${current.fr()} → ${g.target.withUnit(g.unit)}" else g.title
            ArrowText(value, Modifier.weight(1f), if (current == null) T.Value.copy(fontSize = T.Value.fontSize * 0.86f) else T.Value)
            Spacer(Modifier.width(10.dp))
            Icon(Ic.RIGHT, 15.dp, C.Gold)
        }
        Spacer(
            Modifier.fillMaxWidth().height(3.dp).drawBehind {
                val y = size.height / 2
                drawLine(C.Gold.copy(alpha = 0.20f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                if (f != null) {
                    val x = size.width * shown.value.coerceIn(0f, 1f)
                    if (x > 1f) drawLine(Brush.horizontalGradient(listOf(C.Copper, C.Glow), 0f, x), Offset(0f, y), Offset(x, y), 1.6.dp.toPx(), StrokeCap.Round)
                    val c = Offset(x.coerceAtLeast(2.dp.toPx()), y)
                    drawCircle(C.Glacier.copy(alpha = 0.25f), 5.dp.toPx(), c)
                    drawCircle(C.Glacier, 2.dp.toPx(), c)
                }
            },
        )
    }
}

/** L'italique de titrage n'a pas de flèche : elle est prise dans l'autre police. */
@Composable
fun ArrowText(text: String, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = T.Value, end: Boolean = true) {
    val s = remember(text, style) {
        androidx.compose.ui.text.buildAnnotatedString {
            text.forEach { c ->
                if (c == '→') { pushStyle(androidx.compose.ui.text.SpanStyle(fontFamily = T.Body.fontFamily, color = C.Gold, fontSize = style.fontSize * 0.86f)); append(c); pop() } else append(c)
            }
        }
    }
    androidx.compose.foundation.text.BasicText(
        s, modifier, style.copy(textAlign = if (end) androidx.compose.ui.text.style.TextAlign.End else androidx.compose.ui.text.style.TextAlign.Start),
        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
    )
}

@Composable
private fun NextRow(next: Block?, onWeek: () -> Unit) {
    val press = rememberPress()
    Row(
        Modifier.fillMaxWidth().height(52.dp).squash(press, 0.02f).touch(press, label = "Ouvrir ma semaine", onClick = onWeek),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt("Ensuite", T.Small, color = C.Mute)
        Spacer(Modifier.weight(1f))
        if (next != null) {
            Photo(next.photo ?: Photos.fallback(next.cat), Modifier.size(38.dp, 28.dp).clip(RoundedCornerShape(9.dp)), dim = 0.1f)
            Spacer(Modifier.width(12.dp))
            Txt(next.title, T.Value, maxLines = 1)
            Spacer(Modifier.width(10.dp))
            Txt(next.startMin.clock(), T.Small, color = C.Gold)
        } else Txt("Ma semaine", T.Value)
        Spacer(Modifier.width(8.dp))
        Icon(Ic.RIGHT, 15.dp, C.Gold)
    }
}

/** Durée : la molette courbe, puis un réglage à la minute si besoin. */
@Composable
fun LengthSheet(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) = Sheet("Combien de temps ?", onDismiss) { close ->
    var value by remember { mutableIntStateOf(minutes) }
    DurationDial(value) { value = it }
    Spacer(Modifier.height(18.dp))
    GoldButton("Garder ${value.minutes()}") { onPick(value); close() }
}

@Composable
fun DurationDial(value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    val labels = remember { DIAL.map { "$it" } + "Autre" }
    var custom by rememberSaveable { mutableStateOf(value !in DIAL) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            app.lockin.ui.kit.Rolling("$value", T.Clock.copy(fontSize = T.Clock.fontSize * 0.86f, lineHeight = T.Clock.lineHeight * 0.86f))
            Txt(" min", T.Sub, Modifier.padding(bottom = 12.dp), C.Gold)
        }
        ArcDial(labels, height = 152.dp, index = if (custom) DIAL.size else DIAL.indexOf(value).coerceAtLeast(0)) { i ->
            custom = i == DIAL.size
            if (!custom) onChange(DIAL[i])
        }
        androidx.compose.animation.AnimatedVisibility(custom) {
            Wheel(180, (value - 1).coerceIn(0, 179), Modifier.width(120.dp).offset(y = (-14).dp), label = { "${it + 1}" }) { onChange(it + 1) }
        }
    }
}

@Composable
private fun OtherSheet(ui: Ui, blocks: List<Block>, minute: Int, onDismiss: () -> Unit, onPick: (Task) -> Unit) = Sheet("Autre chose", onDismiss) { close ->
    val open = blocks.filter { it.open && !it.fixed && it.endMin > 0 }.sortedBy { kotlin.math.abs(it.startMin - minute) }
    if (open.isNotEmpty()) Section("Prévu aujourd'hui")
    open.forEach { b -> Line(ui.task(b).title, icon = b.cat.icon(), value = b.startMin.clock(), onClick = { onPick(ui.task(b)); close() }) }
    Spacer(Modifier.height(22.dp))
    Section("Mes objectifs")
    ui.goals.forEach { g -> Line(task(g).title, icon = g.cat.icon(), value = g.cat.label, onClick = { onPick(task(g)); close() }) }
}

@Composable
fun LaterSheet(vm: AppVm, blocks: List<Block>, b: Block, day: LocalDate, minute: Int, onDismiss: () -> Unit) = Sheet("Reporter", onDismiss) { close ->
    Txt("${b.title.capFirst()} garde sa place, juste plus tard.", T.Body, Modifier.padding(bottom = 10.dp), C.Soft)
    val base = maxOf(b.startMin, minute)
    listOf(15, 30, 60).forEach { d ->
        if (base + d < 24 * 60) Line("Dans ${d.minutes()}", icon = Ic.CLOCK, value = (base + d).clock(), onClick = {
            vm.go { vm.repo.editDay(day) { l -> l.firstOrNull { it.id == b.id }?.let { t -> Planner.postpone(l, t, d, minute) } ?: l } }; close()
        })
    }
    Line("Demain, même heure", icon = Ic.LATER, value = b.startMin.clock(), onClick = { vm.moveTo(day, b, day.plusDays(1)); close() })
    Line("Pas aujourd'hui", icon = Ic.CLOSE, onClick = { vm.setStatus(day, b, Status.SKIPPED); close() })
    if (blocks.any { !it.open }) Txt("Ce qui est fait reste fait.", T.Small, Modifier.padding(top = 14.dp), C.Mute)
}
