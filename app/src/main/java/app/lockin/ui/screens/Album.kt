package app.lockin.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import app.lockin.data.Memory
import app.lockin.data.arcRange
import app.lockin.data.capFirst
import app.lockin.data.fr
import app.lockin.data.full
import app.lockin.data.long
import app.lockin.data.short
import app.lockin.ui.AppVm
import app.lockin.ui.Clock
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.Buttons
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.DateWheels
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.describe
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.kit.rememberPhotoSource
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalPhotos
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

private class Chapter(val key: String, val title: String, val sub: String, val items: List<Memory>)

@Composable
fun AlbumScreen(vm: AppVm, ui: Ui) {
    var byArc by rememberSaveable { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Memory?>(null) }
    var opened by remember { mutableStateOf<Long?>(null) }
    var flying by remember { mutableStateOf<Long?>(null) }
    var show by remember { mutableStateOf<Chapter?>(null) }
    val places = remember { mutableStateMapOf<Long, Rect>() }
    val list = rememberLazyListState()
    val drift = rememberDrift()
    val chapters = remember(ui.memories, ui.arcs, byArc) {
        if (byArc) {
            val inArc = ui.arcs.sortedByDescending { it.startDay }.map { a -> Chapter("a${a.id}", a.name, arcRange(a), ui.memories.filter { it.day in a.startDay..a.endDay }) }
            val out = ui.memories.filter { m -> ui.arcs.none { m.day in it.startDay..it.endDay } }
            (inArc + Chapter("hors", "Entre deux arcs", "", out)).filter { it.items.isNotEmpty() }
        } else ui.memories.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.day)) }.toSortedMap(reverseOrder()).map { (m, l) ->
            Chapter(m.toString(), m.month.fr().capFirst(), "${m.year} · ${l.size} ${if (l.size > 1) "souvenirs" else "souvenir"}", l)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        Backdrop("asset:journal", full * 0.44f, Modifier.graphicsLayer { alpha = if (list.firstVisibleItemIndex > 0) 0.18f else 1f - (list.firstVisibleItemScrollOffset / 900f).coerceAtMost(0.82f) }, drift = { drift.floatValue }, scroll = { if (list.firstVisibleItemIndex == 0) -list.firstVisibleItemScrollOffset.toFloat() else -list.layoutInfo.viewportSize.height.toFloat() * 0.3f }, mist = 0.3f, meltFrom = 0.22f, dim = 0.12f)
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 150.dp)) {
            item(key = "tête") {
                Column(Modifier.statusBarsPadding().padding(horizontal = 24.dp)) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).arrive(0)) {
                            Txt("Album", T.Title)
                            val year = Clock.now().year
                            val n = ui.memories.count { LocalDate.ofEpochDay(it.day).year == year }
                            Txt(if (n == 0) "Ce que tu as vraiment vécu." else "$n ${if (n > 1) "moments vécus" else "moment vécu"} en $year", T.Body, Modifier.padding(top = 2.dp), C.Soft)
                        }
                        RoundButton(Ic.PLUS, "Ajouter un souvenir", size = 54.dp) { adding = true }
                    }
                    Spacer(Modifier.height(full * 0.16f))
                    if (ui.memories.isNotEmpty()) Buttons(Modifier.arrive(1).padding(bottom = 8.dp)) {
                        Choice("Par mois", !byArc) { byArc = false }
                        Choice("Par arc", byArc) { byArc = true }
                    }
                }
            }
            if (ui.memories.isEmpty()) item(key = "vide") { EmptyAlbum { adding = true } }
            chapters.forEach { ch ->
                item(key = "t" + ch.key) {
                    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Txt(ch.title, T.Title)
                            if (ch.sub.isNotBlank()) Txt(ch.sub, T.Small, Modifier.padding(top = 2.dp), C.Gold)
                        }
                        Quiet("Revivre", icon = Ic.PLAY) { show = ch }
                    }
                }
                items(ch.items.chunked(4).mapIndexed { i, l -> i to l }, key = { ch.key + ":" + it.second.first().id }) { (i, l) ->
                    Spread(l, i, places, flying) { opened = it }
                }
            }
        }

        opened?.let { id ->
            Viewer(ui, chapters.flatMap { it.items }, id, places, { flying = it }, { editing = it }) { opened = null; flying = null }
        }
        show?.let { Slideshow(it.title, it.items.reversed()) { show = null } }
        if (adding) MemorySheet(vm, ui, null, { adding = false })
        editing?.let { m -> MemorySheet(vm, ui, m, { editing = null }, onDeleted = { opened = null; flying = null }) }
    }
}

/** Position d'un tirage sur la double page : x, y, largeur (relatifs à la largeur), proportion, angle. */
private class Print(val x: Float, val y: Float, val w: Float, val ratio: Float, val angle: Float, val z: Float = 0f)

private fun prints(n: Int, turn: Int): Pair<List<Print>, Float> = when (n) {
    1 -> listOf(Print(.05f, .02f, .90f, 1.22f, -0.8f)) to .84f
    2 -> if (turn % 2 == 0) listOf(Print(.0f, .0f, .60f, .80f, -1.6f), Print(.50f, .30f, .50f, .82f, 2.0f, 1f)) to .96f
    else listOf(Print(.40f, .0f, .60f, .80f, 1.4f), Print(.0f, .28f, .50f, .82f, -2.1f, 1f)) to .94f
    3 -> if (turn % 2 == 0) listOf(Print(.0f, .0f, .64f, .82f, -1.1f), Print(.60f, .05f, .40f, .84f, 2.4f, 1f), Print(.42f, .56f, .56f, 1.28f, -1.3f, 2f)) to 1.06f
    else listOf(Print(.36f, .0f, .64f, .82f, 1.2f), Print(.0f, .08f, .42f, .84f, -2.2f, 1f), Print(.04f, .60f, .56f, 1.28f, 1.4f, 2f)) to 1.10f
    else -> if (turn % 2 == 0) listOf(Print(.0f, .0f, .62f, .82f, -1.2f), Print(.58f, .06f, .42f, .86f, 2.0f, 1f), Print(.0f, .70f, .46f, .90f, 1.6f, 1f), Print(.38f, .60f, .62f, 1.20f, -1.4f, 2f)) to 1.26f
    else listOf(Print(.38f, .0f, .62f, .82f, 1.3f), Print(.0f, .05f, .43f, .86f, -1.9f, 1f), Print(.0f, .58f, .62f, 1.20f, 1.2f, 2f), Print(.55f, .70f, .45f, .90f, -1.8f, 1f)) to 1.28f
}

@Composable
private fun Spread(items: List<Memory>, turn: Int, places: MutableMap<Long, Rect>, flying: Long?, onOpen: (Long) -> Unit) {
    val (slots, ratio) = remember(items.size, turn) { prints(items.size, turn) }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        val w = maxWidth
        Box(Modifier.fillMaxWidth().height(w * ratio)) {
            items.forEachIndexed { i, m ->
                val s = slots[i]
                val press = rememberPress()
                DisposableEffect(m.id) { onDispose { places.remove(m.id) } }
                Box(
                    Modifier.zIndex(s.z).offset(w * s.x, w * s.y).size(w * s.w, w * s.w / s.ratio)
                        .graphicsLayer { rotationZ = s.angle; alpha = if (flying == m.id) 0f else 1f }.squash(press, 0.03f)
                        .shadow(14.dp, RoundedCornerShape(9.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .background(Brush.linearGradient(listOf(Color(0xFFF3E6D8), Color(0xFFD9C3B4))), RoundedCornerShape(9.dp))
                        .touch(press) { onOpen(m.id) }.describe(m.caption.ifBlank { "Photo du ${LocalDate.ofEpochDay(m.day).short()}" })
                        .padding(5.dp)
                        // Mesuré sur la photo elle-même : c'est d'ici qu'elle part et ici qu'elle revient.
                        .onGloballyPositioned { places[m.id] = Rect(it.positionInRoot(), it.size.toSize()) },
                ) {
                    Photo(m.photo, Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
                    if (m.caption.isNotBlank() && s.w >= 0.5f && s.z == slots.maxOf { it.z }) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)).drawBehind { drawRect(Brush.verticalGradient(0.62f to Color.Transparent, 1f to C.Night.copy(alpha = 0.75f))) }) {
                        Txt(m.caption, T.Value.copy(fontSize = T.Value.fontSize * 0.9f), Modifier.align(Alignment.BottomStart).padding(horizontal = 13.dp, vertical = 10.dp), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAlbum(onAdd: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        val w = maxWidth
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Trois cadres en attente, sans fausse photo dedans.
            Box(Modifier.fillMaxWidth().height(w * 0.62f)) {
                Box(Modifier.offset(w * .02f, w * .05f).size(w * .42f, w * .48f).graphicsLayer { rotationZ = -5f }.glass(14.dp, 0.3f, 0.55f))
                Box(Modifier.offset(w * .56f, w * .08f).size(w * .42f, w * .46f).graphicsLayer { rotationZ = 4.5f }.glass(14.dp, 0.7f, 0.55f))
                val press = rememberPress()
                Box(Modifier.offset(w * .27f, w * .02f).size(w * .46f, w * .56f).squash(press).glass(16.dp, 0.4f, 0.96f, 1.3f).touch(press, label = "Ajouter un souvenir", onClick = onAdd), Alignment.Center) {
                    app.lockin.ui.kit.Icon(Ic.CAMERA, 34.dp, C.Glow)
                }
            }
            Txt("Ta première page t'attend.", T.Heading, Modifier.padding(top = 18.dp), align = androidx.compose.ui.text.style.TextAlign.Center)
            Txt("Un café, un lever de soleil, une soirée entre amis. Une photo et une phrase suffisent.", T.Body, Modifier.padding(top = 8.dp, bottom = 22.dp, start = 12.dp, end = 12.dp), C.Soft, androidx.compose.ui.text.style.TextAlign.Center)
            GoldButton("Ajouter un souvenir", icon = Ic.PLUS, onClick = onAdd)
        }
    }
}

/** Plein écran. La photo quitte sa place exacte, puis y retourne ; on peut passer à la suivante entre-temps. */
@Composable
private fun Viewer(ui: Ui, all: List<Memory>, start: Long, places: Map<Long, Rect>, onFly: (Long?) -> Unit, onEdit: (Memory) -> Unit, onClosed: () -> Unit) {
    val scope = rememberCoroutineScope()
    val calm = LocalReduce.current
    val chrome = LocalChrome.current
    val pager = rememberPagerState(all.indexOfFirst { it.id == start }.coerceAtLeast(0)) { all.size }
    val m = all.getOrNull(pager.currentPage) ?: return
    val p = remember { Animatable(0f) }
    var settled by remember { mutableStateOf(false) }
    var pull by remember { mutableFloatStateOf(0f) }
    var root by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(Unit) { chrome.immersive = true; onDispose { chrome.immersive = false } }
    LaunchedEffect(m.id) { onFly(m.id) }
    LaunchedEffect(Unit) { if (calm) p.snapTo(1f) else p.animateTo(1f, spring(0.84f, 210f)); settled = true }
    val close: () -> Unit = {
        if (settled || p.value > 0.5f) {
            settled = false
            scope.launch { if (!calm) p.animateTo(0f, spring(0.90f, 260f, 0.002f)); onClosed() }
        }
    }
    BackHandler { close() }

    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { root = it.positionInRoot() }) {
        val screen = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        fun fit(x: Memory): Rect {
            val r = x.ratio.takeIf { it > 0f } ?: 1f
            val w = minOf(screen.width, screen.height * 0.80f * r)
            val h = w / r
            return Rect(Offset((screen.width - w) / 2, (screen.height - h) / 2 - screen.height * 0.03f), Size(w, h))
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = (p.value * (1f - (abs(pull) / 900f).coerceAtMost(0.6f))).coerceIn(0f, 1f) }.background(Color(0xFF0E0407)))

        if (!settled) {
            val from = places[m.id]?.translate(-root)
            Photo(
                m.photo,
                Modifier.layout { measurable, c ->
                    val end = fit(m).translate(0f, pull)
                    val r = lerp(from ?: Rect(end.center - Offset(end.width * .45f, end.height * .45f), end.size * 0.9f), end, p.value)
                    val placeable = measurable.measure(Constraints.fixed(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)))
                    layout(c.maxWidth, c.maxHeight) { placeable.place(r.left.roundToInt(), r.top.roundToInt()) }
                }.graphicsLayer { if (from == null) alpha = p.value.coerceIn(0f, 1f); shape = RoundedCornerShape((6 * (1 - p.value.coerceIn(0f, 1f))).dp); clip = true },
            )
        } else HorizontalPager(
            pager, Modifier.fillMaxSize().graphicsLayer { translationY = pull; val k = 1f - (abs(pull) / 5200f); scaleX = k; scaleY = k }.draggable(
                rememberDraggableState { pull += it }, Orientation.Vertical,
                onDragStopped = { v -> if (abs(pull) > 170f || abs(v) > 1800f) close() else Animatable(pull).animateTo(0f, spring(0.7f, 300f)) { pull = value } },
            ), beyondViewportPageCount = 1, key = { all[it].id },
        ) { i ->
            val x = all[i]
            val r = fit(x)
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }) {
                val d = androidx.compose.ui.platform.LocalDensity.current
                Photo(x.photo, with(d) { Modifier.offset(r.left.toDp(), r.top.toDp()).size(r.width.toDp(), r.height.toDp()) }, ContentScale.Fit)
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().graphicsLayer { alpha = ((p.value - 0.6f) / 0.4f).coerceIn(0f, 1f) * (1f - (abs(pull) / 300f).coerceAtMost(1f)) }
                .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE60E0407)))) }.navigationBarsPadding().padding(start = 26.dp, end = 14.dp, top = 60.dp, bottom = 20.dp),
        ) {
            AnimatedContent(m, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, contentKey = { it.id }, label = "légende") { x ->
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        if (x.caption.isNotBlank()) Txt(x.caption, T.Heading, maxLines = 3)
                        val link = ui.challenge(x.challengeId)?.title ?: ui.goal(x.goalId)?.cat?.label
                        Txt(LocalDate.ofEpochDay(x.day).full() + if (link != null) " · $link" else "", T.Small, Modifier.padding(top = 4.dp), C.Gold)
                    }
                    RoundButton(Ic.PENCIL, "Modifier le souvenir") { onEdit(x) }
                }
            }
        }
        Box(Modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp).graphicsLayer { alpha = p.value.coerceIn(0f, 1f) }) { RoundButton(Ic.CLOSE, "Fermer", onClick = close) }
    }
}

/** Diaporama : lents mouvements de caméra, fondus, légendes. Toucher met en pause. */
@Composable
private fun Slideshow(title: String, items: List<Memory>, onClose: () -> Unit) {
    val chrome = LocalChrome.current
    val calm = LocalReduce.current
    var i by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val t = remember { Animatable(0f) }
    DisposableEffect(Unit) { chrome.immersive = true; onDispose { chrome.immersive = false } }
    BackHandler { onClose() }
    LaunchedEffect(i, paused) {
        if (paused) return@LaunchedEffect
        t.animateTo(1f, tween(((1f - t.value) * 4800).toInt().coerceAtLeast(1), easing = LinearEasing))
        if (i < items.lastIndex) { t.snapTo(0f); i++ } else onClose()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0E0407)).pointerInput(Unit) { detectTapGestures { paused = !paused } }) {
        AnimatedContent(i, transitionSpec = { fadeIn(tween(1100)) togetherWith fadeOut(tween(1100)) }, label = "diaporama") { n ->
            val m = items[n]
            Box(Modifier.fillMaxSize()) {
                Photo(m.photo, Modifier.fillMaxSize().graphicsLayer {
                    if (!calm) {
                        val v = if (n == i) t.value else 1f
                        val s = if (n % 2 == 0) 1.04f + 0.10f * v else 1.14f - 0.10f * v
                        scaleX = s; scaleY = s
                        translationX = (if (n % 3 == 0) 1 else -1) * (v - 0.5f) * 26.dp.toPx()
                    }
                })
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD90E0407)))) }.navigationBarsPadding().padding(start = 28.dp, end = 28.dp, top = 90.dp, bottom = 40.dp)) {
                    if (m.caption.isNotBlank()) Txt(m.caption, T.Title, maxLines = 3)
                    Txt(LocalDate.ofEpochDay(m.day).long(), T.Small, Modifier.padding(top = 6.dp), C.Gold)
                }
            }
        }
        Column(Modifier.statusBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                items.indices.forEach { n ->
                    Box(Modifier.weight(1f).height(2.dp).drawBehind {
                        drawRect(C.Ivory.copy(alpha = 0.25f))
                        drawRect(C.Glow, size = Size(size.width * when { n < i -> 1f; n == i -> t.value; else -> 0f }, size.height))
                    })
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(title, T.Sub, Modifier.weight(1f))
                RoundButton(if (paused) Ic.PLAY else Ic.PAUSE, if (paused) "Reprendre" else "Pause") { paused = !paused }
                Spacer(Modifier.width(8.dp))
                RoundButton(Ic.CLOSE, "Fermer", onClick = onClose)
            }
        }
    }
}

@Composable
fun MemorySheet(
    vm: AppVm, ui: Ui, memory: Memory?, onDismiss: () -> Unit, goalId: Long? = null, challengeId: Long? = null, caption: String = "", onDeleted: () -> Unit = {}, onSaved: () -> Unit = {},
) = Sheet(if (memory == null) "Un souvenir" else "Modifier le souvenir", onDismiss, full = true) { close ->
    val haptics = LocalHaptics.current
    val photos = LocalPhotos.current
    var m by remember { mutableStateOf(memory ?: Memory(photo = "", caption = caption, day = Clock.now().toLocalDate().toEpochDay(), goalId = goalId, challengeId = challengeId, createdAt = 0)) }
    var sure by remember { mutableStateOf(false) }
    val source = rememberPhotoSource { s -> if (m.photo != memory?.photo) photos.delete(m.photo); m = m.copy(photo = s.ref, ratio = s.ratio) }
    if (m.photo.isNotBlank()) Box(Modifier.fillMaxWidth().height(250.dp), Alignment.Center) {
        Photo(m.photo, Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp)))
        Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) { RoundButton(Ic.SWAP, "Changer de photo") { source.pick() } }
    } else Buttons {
        GlassButton("Galerie", Modifier.weight(1f), Ic.IMAGE, height = 96.dp) { source.pick() }
        GlassButton("Appareil", Modifier.weight(1f), Ic.CAMERA, 0.7f, 96.dp) { source.take() }
    }
    Spacer(Modifier.height(12.dp))
    Field("Légende", m.caption, hint = "Ce que tu veux te rappeler", lines = 3) { m = m.copy(caption = it) }
    Txt("Date", T.Small, Modifier.padding(top = 8.dp), C.Mute)
    DateWheels(m.day, Modifier.fillMaxWidth()) { m = m.copy(day = it) }
    Txt("Relié à", T.Small, Modifier.padding(top = 8.dp, bottom = 8.dp), C.Mute)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice("Rien", m.goalId == null && m.challengeId == null) { m = m.copy(goalId = null, challengeId = null) }
        ui.goals.forEach { g -> Choice(g.cat.label, m.goalId == g.id, icon = g.cat.icon()) { m = m.copy(goalId = g.id, challengeId = null) } }
        val linked = (ui.weeks.map { it.challengeId } + listOfNotNull(m.challengeId)).distinct().takeLast(5).mapNotNull { ui.challenge(it) }
        linked.forEach { c -> Choice(c.title, m.challengeId == c.id, icon = Ic.FLAG) { m = m.copy(challengeId = c.id, goalId = null) } }
    }
    Spacer(Modifier.height(24.dp))
    GoldButton("Garder ce souvenir", icon = Ic.CHECK, enabled = m.photo.isNotBlank()) {
        haptics.confirm()
        val at = if (memory == null) System.currentTimeMillis() else m.createdAt
        vm.go { vm.repo.memories.put(m.copy(caption = m.caption.trim(), createdAt = at)); if (memory != null && memory.photo != m.photo) photos.delete(memory.photo); onSaved() }
        close()
    }
    if (memory != null) {
        if (!sure) Quiet("Supprimer", Modifier.padding(top = 6.dp), Ic.TRASH) { sure = true }
        else Quiet("Supprimer définitivement cette photo de l'album", Modifier.padding(top = 6.dp), Ic.TRASH, C.Glow) { vm.go { vm.repo.deleteMemory(memory) }; onDeleted(); close() }
    }
}
