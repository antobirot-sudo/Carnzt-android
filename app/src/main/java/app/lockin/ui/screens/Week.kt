package app.lockin.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import app.lockin.data.Block
import app.lockin.data.Category
import app.lockin.data.Photos
import app.lockin.data.Planner
import app.lockin.data.Status
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.data.long
import app.lockin.data.minutes
import app.lockin.data.weekdayShort
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.DateWheels
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.PhotoRow
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.TimeWheels
import app.lockin.ui.kit.Toggle
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.Wheel
import app.lockin.ui.kit.describe
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.selectedState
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
import kotlin.math.abs

private class Moment(val day: LocalDate, val block: Block?, val first: Boolean) {
    val key = "${day.toEpochDay()}:${block?.id ?: "vide"}"
}

private const val BEFORE = 28L
private const val AFTER = 56L
private val ROW = 82.dp

@Composable
fun WeekScreen(vm: AppVm, ui: Ui, onClose: () -> Unit) {
    val now by rememberNow()
    val today = now.toLocalDate()
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val calm = LocalReduce.current
    val moments = remember(ui.blocks, ui.slots, ui.customDays, ui.settings, today) {
        (-BEFORE..AFTER).flatMap { d ->
            val day = today.plusDays(d)
            val blocks = ui.day(day)
            if (blocks.isEmpty()) listOf(Moment(day, null, true)) else blocks.mapIndexed { i, b -> Moment(day, b, i == 0) }
        }
    }
    val nowIndex = remember(moments, now) {
        val m = now.minuteOfDay
        val day = moments.withIndex().filter { it.value.day == today }
        (day.lastOrNull { (it.value.block?.startMin ?: 0) <= m } ?: day.first()).index
    }
    val list = rememberLazyListState(nowIndex)
    val center by remember {
        derivedStateOf {
            val info = list.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: list.firstVisibleItemIndex
        }
    }
    val selected = moments.getOrNull(center) ?: moments[nowIndex]
    var returning by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Moment?>(null) }
    var edit by remember { mutableStateOf<Pair<LocalDate, Block?>?>(null) }
    val drift = rememberDrift()

    LaunchedEffect(list) {
        // Un cran par activité ; Haptics.notch se tait de lui-même quand le défilement est rapide.
        snapshotFlow { center }.distinctUntilChanged().drop(1).collect { if (!returning) haptics.notch() }
    }

    suspend fun go(index: Int) {
        val gap = index - center
        if (calm || abs(gap) > 14) list.scrollToItem((index - gap.coerceIn(-6, 6)).coerceIn(0, moments.lastIndex))
        if (calm) list.scrollToItem(index) else list.animateScrollToItem(index)
    }

    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { drawRect(C.Night) }) {
        val full = maxHeight
        Backdrop("asset:peaks", full * 0.48f, drift = { drift.floatValue + center * 0.12f }, mist = 0.4f, meltFrom = 0.25f, dim = 0.12f)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ic.LEFT, "Retour", onClick = onClose)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt("Ma semaine", T.Heading)
                    Txt(
                        selected.day.month.fr() + " " + selected.day.year + if (ui.settings.abWeeks) " · semaine " + Planner.weekLetter(selected.day, ui.settings) else "",
                        T.Small, color = C.Gold,
                    )
                }
                RoundButton(Ic.PLUS, "Ajouter une activité") { edit = selected.day to null }
            }
            Days(selected.day, today, Modifier.padding(horizontal = 12.dp)) { day ->
                scope.launch { moments.indexOfFirst { it.day == day }.takeIf { it >= 0 }?.let { go(it) } }
            }

            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val pad = (maxHeight - ROW) / 2
                // Halo et filet : fixes, c'est le temps qui défile derrière eux.
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(ROW + 6.dp).padding(start = 30.dp, end = 14.dp).glass(34.dp, 0.22f, 0.42f, 0.7f))
                LazyColumn(
                    Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.13f to Color.Black, 0.76f to Color.Black, 0.93f to Color.Transparent), blendMode = BlendMode.DstIn)
                    },
                    list, contentPadding = PaddingValues(vertical = pad), flingBehavior = rememberSnapFlingBehavior(list),
                ) {
                    itemsIndexed(moments, key = { _, m -> m.key }) { i, m ->
                        MomentRow(m, i, list, i == nowIndex) {
                            if (i == center) { if (m.block != null) open = m else edit = m.day to null }
                            else scope.launch { go(i) }
                        }
                    }
                }
                Spacer(Modifier.align(Alignment.CenterStart).width(44.dp).fillMaxHeight().drawBehind {
                    val x = 20.dp.toPx()
                    drawLine(Brush.verticalGradient(0f to Color.Transparent, 0.3f to C.Gold.copy(alpha = 0.35f), 0.5f to C.Glacier, 0.7f to C.Gold.copy(alpha = 0.35f), 0.9f to Color.Transparent), Offset(x, 0f), Offset(x, size.height), 1.2.dp.toPx())
                    drawCircle(C.Glacier.copy(alpha = 0.22f), 11.dp.toPx(), Offset(x, size.height / 2))
                    drawCircle(C.Glacier, 4.6.dp.toPx(), Offset(x, size.height / 2))
                })
                androidx.compose.animation.AnimatedVisibility(
                    abs(center - nowIndex) > 0, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 100.dp),
                    enter = fadeIn() + slideInVertically(spring(0.7f, 300f)) { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 },
                ) {
                    GlassButton("Revenir à maintenant", icon = Ic.BACK) {
                        scope.launch { returning = true; go(nowIndex); haptics.now(); returning = false }
                    }
                }
            }
        }
        open?.let { m -> m.block?.let { b -> BlockSheet(vm, ui, m.day, ui.day(m.day).firstOrNull { it.id == b.id } ?: b, now.minuteOfDay, m.day == today, { open = null }) { edit = m.day to b } } }
        edit?.let { (day, b) ->
            BlockEditor(ui, b, day, { edit = null }, onDelete = b?.let { { vm.go { vm.repo.editDay(day) { l -> l.filter { x -> x.id != b.id } } } } }) { picked, nb ->
                val target = picked ?: day
                vm.go {
                    if (target == day) vm.repo.editDay(day) { l -> if (b == null) l + nb else l.map { if (it.id == b.id) nb else it } }
                    else {
                        if (b != null) vm.repo.editDay(day) { l -> l.filter { it.id != b.id } }
                        vm.repo.editDay(target) { l -> l + nb.copy(id = 0, day = null, templateId = null) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Days(day: LocalDate, today: LocalDate, modifier: Modifier, onDay: (LocalDate) -> Unit) {
    val monday = Planner.monday(day)
    val at by animateFloatAsState((day.dayOfWeek.value - 1).toFloat(), spring(0.68f, 340f), label = "jour")
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Quietly(Ic.LEFT, "Semaine précédente") { onDay(monday.minusDays(7)) }
        BoxWithConstraints(Modifier.weight(1f).height(62.dp)) {
            val slot = maxWidth / 7
            Box(Modifier.graphicsLayer { translationX = slot.toPx() * at }.size(slot, 62.dp).padding(horizontal = 1.dp).glass(24.dp, 0.5f, 0.85f, 1.5f))
            Row(Modifier.fillMaxSize()) {
                for (i in 0L..6L) {
                    val d = monday.plusDays(i)
                    val press = rememberPress()
                    val on = d == day
                    Column(
                        Modifier.weight(1f).fillMaxHeight().squash(press, 0.05f).touch(press, tick = true) { onDay(d) }.selectedState(on),
                        Arrangement.Center, Alignment.CenterHorizontally,
                    ) {
                        Txt(d.weekdayShort(), T.Tiny, color = if (on) C.Glow else C.Mute, maxLines = 1)
                        Txt("${d.dayOfMonth}", T.Label, Modifier.padding(top = 2.dp), if (on) C.Ivory else C.Soft)
                        Box(Modifier.padding(top = 3.dp).size(4.dp).drawBehind { if (d == today) drawCircle(C.Glacier) })
                    }
                }
            }
        }
        Quietly(Ic.RIGHT, "Semaine suivante") { onDay(monday.plusDays(7)) }
    }
}

@Composable
private fun Quietly(icon: Ic, label: String, onClick: () -> Unit) {
    val press = rememberPress()
    Box(Modifier.size(30.dp, 56.dp).squash(press, 0.08f).touch(press, label = label, onClick = onClick).describe(label), Alignment.Center) { Icon(icon, 15.dp, C.Gold) }
}

@Composable
private fun MomentRow(m: Moment, index: Int, list: LazyListState, isNow: Boolean, onClick: () -> Unit) {
    val press = rememberPress()
    val b = m.block
    Box(
        Modifier.fillMaxWidth().height(ROW).graphicsLayer {
            val info = list.layoutInfo
            val it = info.visibleItemsInfo.firstOrNull { v -> v.index == index } ?: return@graphicsLayer
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            val d = abs(it.offset + it.size / 2f - mid) / it.size
            val near = (1f - d).coerceIn(0f, 1f)
            val k = 0.80f + 0.20f * near * near * (3 - 2 * near) - (d - 1f).coerceIn(0f, 3f) * 0.03f
            scaleX = k; scaleY = k
            alpha = (1f - (d - 0.15f).coerceAtLeast(0f) * 0.30f).coerceIn(0.16f, 1f)
            transformOrigin = TransformOrigin(0.06f, 0.5f)
        }.squash(press, 0.02f).touch(press, tick = false, onClick = onClick).padding(start = 44.dp, end = 28.dp),
        Alignment.CenterStart,
    ) {
        Column {
            if (m.first) Txt(m.day.long(), T.Tiny, Modifier.padding(bottom = 3.dp), C.Gold, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(15.dp)
                if (b == null) {
                    Box(Modifier.size(70.dp, 46.dp).glass(15.dp, 0.4f, 0.5f), Alignment.Center) { Icon(Ic.PLUS, 18.dp, C.Gold) }
                    Txt("Journée libre", T.Sub, Modifier.padding(start = 16.dp), C.Soft)
                } else {
                    Photo(b.photo ?: Photos.fallback(b.cat), Modifier.size(70.dp, 46.dp).clip(shape), dim = if (b.open) 0.05f else 0.5f)
                    Column(Modifier.padding(start = 16.dp).weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Txt(b.startMin.clock(), T.Small, color = if (isNow) C.Glacier else C.Gold)
                            Txt("  ·  " + b.durationMin.minutes(), T.Tiny, color = C.Mute)
                        }
                        Txt(b.title, T.Sub, color = if (b.open) C.Ivory else C.Mute, maxLines = 1)
                    }
                    if (b.status == Status.DONE) Icon(Ic.CHECK, 19.dp, C.Glacier)
                }
            }
        }
    }
}

@Composable
internal fun BlockSheet(vm: AppVm, ui: Ui, day: LocalDate, b: Block, minute: Int, isToday: Boolean, onDismiss: () -> Unit, onEdit: () -> Unit) = Sheet(b.title, onDismiss) { close ->
    var later by remember { mutableStateOf(false) }
    val t = ui.task(b)
    Txt("${day.long()} · ${b.startMin.clock()} à ${b.endMin.clock()}", T.Small, color = C.Gold)
    val text = if (t.title != b.title) "${t.title}. ${t.detail}" else t.detail
    if (text.isNotBlank()) Txt(text, T.Body, Modifier.padding(top = 8.dp), C.Soft)
    Spacer(Modifier.height(18.dp))
    if (isToday && !b.fixed && b.open) GoldButton("Commencer", icon = Ic.PLAY, trailing = lengthFor(t, ui.settings.sessionMin).minutes()) { vm.start(t, lengthFor(t, ui.settings.sessionMin)); close() }
    if (b.open) Line("C'est fait", icon = Ic.CHECK, onClick = { vm.setStatus(day, b, Status.DONE); close() })
    else Line("Remettre au programme", icon = Ic.BACK, onClick = { vm.setStatus(day, b, Status.TODO); close() })
    if (b.open) Line("Décaler ou reporter", icon = Ic.LATER, onClick = { later = !later })
    AnimatedVisibility(later) {
        Column(Modifier.padding(start = 36.dp)) {
            listOf(30, 60).forEach { d ->
                Line("+ ${d.minutes()}", value = (b.startMin + d).clock(), onClick = {
                    vm.go { vm.repo.editDay(day) { l -> l.firstOrNull { it.id == b.id }?.let { x -> Planner.postpone(l, x, d, if (isToday) minute else 0) } ?: l } }; close()
                })
            }
            Line("Le lendemain", value = b.startMin.clock(), onClick = { vm.moveTo(day, b, day.plusDays(1)); close() })
        }
    }
    Line("Modifier", icon = Ic.PENCIL, onClick = { close(); onEdit() })
    if (day.toEpochDay() in ui.customDays) Quiet("Revenir à la journée type", Modifier.padding(top = 8.dp), Ic.RESTORE) { vm.go { vm.repo.resetDay(day) }; close() }
}

/** Création et modification d'une activité, sur une date ou dans une journée type (`day` nul). */
@Composable
fun BlockEditor(ui: Ui, block: Block?, day: LocalDate?, onDismiss: () -> Unit, onDelete: (() -> Unit)? = null, onSave: (LocalDate?, Block) -> Unit) =
    Sheet(if (block == null) "Nouvelle activité" else "Modifier", onDismiss, full = true) { close ->
        var b by remember { mutableStateOf(block ?: Block(title = "", category = "PERSO", startMin = 18 * 60, durationMin = 45)) }
        var on by remember { mutableStateOf(day) }
        Field("Activité", b.title, hint = "Piscine", large = true) { b = b.copy(title = it) }
        Field("Détail", b.detail, hint = "Ce que tu feras en premier", lines = 2) { b = b.copy(detail = it) }
        FlowRow(Modifier.padding(vertical = 12.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Category.entries.forEach { c -> Choice(c.label, b.category == c.name, icon = c.icon()) { b = b.copy(category = c.name, goalId = ui.goals.firstOrNull { it.category == c.name }?.id) } }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Txt("Début", T.Small, color = C.Mute); TimeWheels(b.startMin) { b = b.copy(startMin = it) } }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("Minutes", T.Small, color = C.Mute)
                Wheel(96, (b.durationMin / 5 - 1).coerceIn(0, 95), Modifier.width(90.dp), label = { "${(it + 1) * 5}" }) { b = b.copy(durationMin = (it + 1) * 5) }
            }
        }
        if (on != null) {
            Txt("Date", T.Small, Modifier.padding(top = 10.dp), C.Mute)
            DateWheels(on!!.toEpochDay(), Modifier.fillMaxWidth()) { on = LocalDate.ofEpochDay(it) }
        }
        if (ui.goals.isNotEmpty()) {
            Txt("Reliée à un objectif", T.Small, Modifier.padding(top = 10.dp, bottom = 8.dp), C.Mute)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice("Aucun", b.goalId == null) { b = b.copy(goalId = null) }
                ui.goals.forEach { g -> Choice(g.cat.label, b.goalId == g.id, icon = g.cat.icon()) { b = b.copy(goalId = g.id) } }
            }
        }
        Spacer(Modifier.height(10.dp))
        Line("Horaire fixe", icon = Ic.CLOCK) { Toggle(b.fixed, "Horaire fixe") { b = b.copy(fixed = it) } }
        Txt("Une activité fixe n'est jamais déplacée quand tu réorganises ta journée.", T.Small, Modifier.padding(top = 6.dp, bottom = 14.dp), C.Mute)
        PhotoRow(b.photo, small = true) { b = b.copy(photo = it) }
        Spacer(Modifier.height(22.dp))
        GoldButton("Enregistrer", enabled = b.title.isNotBlank()) { onSave(on, b.copy(title = b.title.trim())); close() }
        if (onDelete != null) Quiet("Retirer cette activité", Modifier.padding(top = 6.dp), Ic.TRASH) { onDelete(); close() }
    }
