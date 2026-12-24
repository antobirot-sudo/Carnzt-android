package app.lockin.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lockin.data.Block
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.Photos
import app.lockin.data.Planner
import app.lockin.data.Status
import app.lockin.data.arcDay
import app.lockin.data.capFirst
import app.lockin.data.clock
import app.lockin.data.long
import app.lockin.data.minutes
import app.lockin.data.withUnit
import app.lockin.timer.Phase
import app.lockin.ui.AppVm
import app.lockin.ui.Task
import app.lockin.ui.Ui
import app.lockin.ui.kit.BandDial
import app.lockin.ui.kit.Gauge
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.HoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.LocalTilt
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.Relief
import app.lockin.ui.kit.Seal
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.View
import app.lockin.ui.kit.Weather
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberLife
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.minuteOfDay
import app.lockin.ui.rememberNow
import app.lockin.ui.task
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

private enum class DaySheet { NONE, OTHER, BLOCK }

/** Ce que le bouton lancera : le choix du doigt, sinon le retard, le moment présent, la suite, puis l'objectif principal. */
private fun Ui.suggest(blocks: List<Block>, state: Planner.Now, minute: Int): Task? {
    fun ok(b: Block) = b.open && !b.fixed && b.cat != Category.COURS
    val block = state.late ?: blocks.firstOrNull { ok(it) && minute in it.startMin until it.endMin } ?: blocks.firstOrNull { ok(it) && it.startMin > minute }
    return block?.let { task(it) } ?: (goals.firstOrNull { it.cat.work } ?: goals.firstOrNull())?.let { task(it) }
}

@Composable
fun DayScreen(
    vm: AppVm, ui: Ui, onGoal: (Long) -> Unit, onWeek: () -> Unit, onRestart: () -> Unit, onSettings: () -> Unit, onTimer: () -> Unit, onHistory: () -> Unit,
    onChallenge: () -> Unit,
) {
    val now by rememberNow()
    val today = now.toLocalDate()
    val minute = now.minuteOfDay
    val chrome = LocalChrome.current
    val timer by vm.timer.state.collectAsStateWithLifecycle()
    val blocks = remember(ui, today) { ui.day(today) }
    val dayStart = remember(today) { today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val worked = remember(ui.sessions, dayStart) { ui.sessions.filter { it.startedAt >= dayStart }.sumOf { it.actualMs } }
    val state = remember(blocks, minute, worked) { Planner.now(blocks, minute, workedToday = worked >= 60_000L) }
    var chosen by remember(today) { mutableStateOf<Task?>(null) }
    val focus = chosen ?: remember(ui, blocks, state, minute) { ui.suggest(blocks, state, minute) }
    var minutes by rememberSaveable(focus?.title) { mutableIntStateOf(focus?.let { lengthFor(it, ui.settings.sessionMin) } ?: ui.settings.sessionMin) }
    var sheet by remember { mutableStateOf(DaySheet.NONE) }
    var tapped by remember { mutableStateOf<Block?>(null) }
    val scroll = rememberScrollState()
    val life = rememberLife(scroll.isScrollInProgress)
    val arc = ui.arc
    val week = ui.weeks.firstOrNull { it.monday == Planner.monday(today).toEpochDay() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        Relief(
            arc?.photo ?: "asset:hero", Modifier.fillMaxWidth().height(full * 0.50f).graphicsLayer { alpha = 1f - (scroll.value / 1400f).coerceAtMost(0.6f) },
            { life.value }, Weather(fog = 0.75f, dust = 0.9f), minute / 60f, melt = 0.46f,
        ) { View(zoom = 1.10f, top = -scroll.value * 0.35f) }
        // Un voile derrière les objectifs : la montagne reste, le texte se lit.
        Spacer(Modifier.fillMaxWidth().height(full * 0.50f).graphicsLayer { translationY = -scroll.value.toFloat() }.drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.22f to Color.Transparent, 0.36f to C.Night.copy(alpha = 0.46f), 1f to C.Night.copy(alpha = 0.20f)))
        })
        Column(Modifier.fillMaxSize().verticalScroll(scroll).statusBarsPadding().navigationBarsPadding().padding(bottom = 100.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 72.dp, top = 6.dp).height(68.dp).arrive(0)) {
                val hello = if (minute < 18 * 60) "Bonjour" else "Bonsoir"
                Txt(if (ui.settings.firstName.isBlank()) "$hello." else "$hello ${ui.settings.firstName}", T.Title, maxLines = 1)
                Txt(today.long() + (arc?.let { "  ·  " + arcDay(it, today) } ?: ""), T.Small, Modifier.padding(top = 3.dp), C.Soft, maxLines = 1)
            }
            Spacer(Modifier.height((full * 0.008f).coerceAtLeast(4.dp)))
            Column(Modifier.padding(horizontal = 24.dp)) {
                ui.goals.take(3).forEachIndexed { i, g -> GoalRow(g, ui.current(g), i, Modifier.arrive(1 + i)) { onGoal(g.id) } }
                if (ui.goals.isEmpty()) Txt("Ajoute un premier objectif dans Cap.", T.Body, Modifier.padding(vertical = 40.dp), C.Soft)
            }

            Column(Modifier.fillMaxWidth().padding(top = 3.dp).arrive(4), horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(timer != null && timer?.phase != Phase.FINISHED, transitionSpec = { fadeIn(tween(260, 90)) togetherWith fadeOut(tween(150)) }, label = "départ") { running ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (running) {
                            Txt("Activité lancée", T.Small, Modifier.padding(top = 26.dp), C.Gold)
                            Txt(timer?.label.orEmpty(), T.Heading, Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp), maxLines = 1)
                            Txt(if (timer?.phase == Phase.PAUSED) "En pause. Tout t'attend là où tu l'as laissé." else "Elle continue, même écran éteint.", T.Body, Modifier.padding(top = 4.dp, bottom = 34.dp), C.Soft)
                            GoldButton("Revenir à l'activité", Modifier.padding(horizontal = 32.dp), Ic.CLOCK, onClick = onTimer)
                        } else {
                            val press = rememberPress()
                            Column(Modifier.squash(press, 0.02f).touch(press, label = "Choisir autre chose") { sheet = DaySheet.OTHER }.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                AnimatedContent(focus?.title ?: "Une activité libre", transitionSpec = {
                                    (fadeIn(tween(220, 60)) + slideInVertically(spring(0.8f, 300f)) { it / 3 }) togetherWith (fadeOut(tween(110)) + slideOutVertically(tween(160)) { -it / 4 })
                                }, label = "activité") { Txt(it, T.Sub, maxLines = 1) }
                                Txt(if (state.late != null && chosen == null) remainder(minute) + " Combien de temps ?" else "Combien de temps as-tu ?", T.Small, Modifier.padding(top = 1.dp), C.Soft, maxLines = 1)
                            }
                            BandDial(minutes, Modifier, 118.dp) { minutes = it }
                            HoldButton(
                                "Lancer l'activité", Modifier.padding(horizontal = 32.dp), Seal.LAUNCH, 1500, gold = true, icon = Ic.PLAY, height = 56.dp,
                                onDoneAt = { chrome.spark = it },
                            ) {
                                val t = focus ?: Task("Activité libre", "", Category.PERSO, null, null, null)
                                vm.start(t, minutes); chosen = null
                            }
                        }
                    }
                }
            }

            Column(Modifier.padding(horizontal = 24.dp).arrive(5)) {
                Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt("MA JOURNÉE", T.Caps, color = C.Gold)
                    Spacer(Modifier.weight(1f))
                    if (state.late != null) Quiet("Réorganiser", icon = Ic.SWAP, onClick = onRestart) else Quiet("Ma semaine", icon = Ic.CALENDAR, onClick = onWeek)
                }
                if (blocks.isEmpty()) Txt("Journée libre.", T.Sub, Modifier.padding(vertical = 30.dp), C.Soft)
                else Rail(blocks, minute, onCenter = { b -> if (b.open && !b.fixed && b.cat != Category.COURS) { chosen = ui.task(b); minutes = lengthFor(ui.task(b), ui.settings.sessionMin) } }) { tapped = it; sheet = DaySheet.BLOCK }
                if (worked >= 60_000L) Quiet("${(worked / 60_000L).toInt().minutes()} de séance aujourd'hui", icon = Ic.HISTORY, onClick = onHistory)
            }
        }
        Island(ui.settings, ui.challenge(week?.challengeId), week, onChallenge, onSettings, onHistory, Modifier.graphicsLayer { translationY = -scroll.value.toFloat() })

        when (sheet) {
            DaySheet.OTHER -> OtherSheet(ui, blocks, minute, { sheet = DaySheet.NONE }) { chosen = it; minutes = lengthFor(it, ui.settings.sessionMin) }
            DaySheet.BLOCK -> tapped?.let { b -> BlockSheet(vm, ui, today, blocks.firstOrNull { it.id == b.id } ?: b, minute, true, { sheet = DaySheet.NONE }, onWeek) }
            DaySheet.NONE -> {}
        }
    }
}

/** La journée, trois moments à la fois : ce qui précède, maintenant, ce qui suit. La faire défiler choisit l'activité. */
@Composable
private fun Rail(blocks: List<Block>, minute: Int, onCenter: (Block) -> Unit, onOpen: (Block) -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val row = 45.dp
    val nowIndex = blocks.indexOfLast { it.startMin <= minute }.coerceAtLeast(0)
    val list = rememberLazyListState(nowIndex)
    val center by remember {
        derivedStateOf {
            val info = list.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: list.firstVisibleItemIndex
        }
    }
    val pick by rememberUpdatedState(onCenter)
    val all by rememberUpdatedState(blocks)
    LaunchedEffect(nowIndex) { if (!list.isScrollInProgress) list.scrollToItem(nowIndex) }
    LaunchedEffect(list) { snapshotFlow { center }.distinctUntilChanged().drop(1).collect { if (list.isScrollInProgress) { haptics.notch(); all.getOrNull(it)?.let(pick) } } }

    Box(Modifier.fillMaxWidth().height(row * 3)) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(row).padding(start = 26.dp).glass(22.dp, 0.25f, 0.42f, 0.8f))
        LazyColumn(
            Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.22f to Color.Black, 0.78f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            }, list, contentPadding = PaddingValues(vertical = row), flingBehavior = rememberSnapFlingBehavior(list),
        ) {
            itemsIndexed(blocks, key = { _, b -> b.id }) { i, b ->
                val press = rememberPress()
                Row(
                    Modifier.fillMaxWidth().height(row).graphicsLayer {
                        val info = list.layoutInfo
                        val it = info.visibleItemsInfo.firstOrNull { v -> v.index == i } ?: return@graphicsLayer
                        val d = (abs(it.offset + it.size / 2f - (info.viewportStartOffset + info.viewportEndOffset) / 2f) / it.size).coerceIn(0f, 1.6f)
                        val k = 1f - 0.04f * d
                        scaleX = k; scaleY = k; alpha = 1f - 0.36f * d
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }.squash(press, 0.02f).touch(press, tick = false) { if (i == center) onOpen(b) else scope.launch { list.animateScrollToItem(i) } }.padding(start = 42.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Photo(b.photo ?: Photos.fallback(b.cat), Modifier.size(46.dp, 32.dp).clip(RoundedCornerShape(12.dp)), dim = if (b.open) 0f else 0.5f)
                    Txt(b.title, T.Value.copy(fontSize = T.Value.fontSize * 1.06f), Modifier.weight(1f).padding(horizontal = 14.dp), if (b.open) C.Ivory else C.Mute, maxLines = 1)
                    if (b.status == Status.DONE) Icon(Ic.CHECK, 17.dp, C.Glacier) else Txt(b.startMin.clock(), T.Small, color = if (i == nowIndex) C.Glacier else C.Gold)
                }
            }
        }
        Spacer(Modifier.width(24.dp).fillMaxHeight().drawBehind {
            val x = 8.dp.toPx()
            drawLine(Brush.verticalGradient(listOf(Color.Transparent, C.Gold.copy(alpha = 0.5f), C.Glacier, C.Gold.copy(alpha = 0.5f), Color.Transparent)), Offset(x, 0f), Offset(x, size.height), 1.2.dp.toPx())
            for (y in listOf(1f / 6f, 5f / 6f)) drawCircle(C.Gold.copy(alpha = 0.7f), 2.6.dp.toPx(), Offset(x, size.height * y))
            drawCircle(C.Glacier.copy(alpha = 0.22f), 11.dp.toPx(), Offset(x, size.height / 2))
            drawCircle(C.Glacier, 5.dp.toPx(), Offset(x, size.height / 2))
        })
    }
}

fun lengthFor(t: Task, base: Int) = if (t.category.work || t.block == null) base else t.block.durationMin

fun remainder(minute: Int) = when {
    minute < 12 * 60 -> "La matinée reste à toi."
    minute < 18 * 60 -> "L'après-midi reste à toi."
    else -> "La soirée reste à toi."
}

/** Un objectif : son titre, sa jauge, l'image qui donne envie. */
@Composable
private fun GoalRow(g: Goal, current: Double?, index: Int, modifier: Modifier, onClick: () -> Unit) {
    val press = rememberPress()
    val f = Planner.fraction(g, current)
    val zoom = remember { Animatable(1.22f) }
    val calm = LocalReduce.current
    val tilt = LocalTilt.current
    LaunchedEffect(Unit) { if (calm) zoom.snapTo(1.12f) else zoom.animateTo(1.10f, tween(6000, easing = LinearOutSlowInEasing)) }
    Row(modifier.fillMaxWidth().height(63.dp).squash(press, 0.02f).touch(press, label = "Ouvrir la progression", onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(g.title, T.Value, maxLines = 1)
            Gauge(f, Modifier.padding(top = 5.dp), delayMs = 180L + index * 140L)
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                Txt(current?.withUnit(if (g.unit.startsWith("/")) "" else g.unit) ?: "À mesurer", T.Tiny, color = if (current == null) C.Glacier else C.Soft)
                Spacer(Modifier.weight(1f))
                Txt(g.target.withUnit(g.unit), T.Tiny, color = C.Gold)
            }
        }
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(19.dp))) {
            Photo(g.photo ?: Photos.vignette(g.cat), Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom.value; scaleY = zoom.value
                translationX = tilt.value.x * 5.dp.toPx(); translationY = tilt.value.y * 5.dp.toPx()
            })
            Spacer(Modifier.fillMaxSize().glass(19.dp, 0.3f, 0f, 1.3f))
        }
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

/** Durée : la même horloge que sur l'accueil. */
@Composable
fun LengthSheet(minutes: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) = Sheet("Combien de temps ?", onDismiss) { close ->
    var value by remember { mutableIntStateOf(minutes) }
    DurationDial(value) { value = it }
    Spacer(Modifier.height(18.dp))
    GoldButton("Garder ${value.minutes()}") { onPick(value); close() }
}

@Composable
fun DurationDial(value: Int, modifier: Modifier = Modifier, onChange: (Int) -> Unit) = BandDial(value, modifier, 132.dp, onValue = onChange)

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
