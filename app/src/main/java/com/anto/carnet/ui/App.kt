package com.anto.carnet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

object Ui {
    var calendarGranted by mutableStateOf(false)
    var agendaV by mutableStateOf(0)
    var requestCalendar: () -> Unit = {}
    fun pinWidget(c: android.content.Context, k: Class<*>): Boolean {
        val m = android.appwidget.AppWidgetManager.getInstance(c)
        return m.isRequestPinAppWidgetSupported && m.requestPinAppWidget(android.content.ComponentName(c, k), null, null)
    }
}

@Composable
fun rememberNow(periodMs: Long): LocalDateTime {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(periodMs) { while (true) { now = LocalDateTime.now(); delay(periodMs) } }
    return now
}

@Composable
fun rememberEvents(): List<Ev> {
    val ctx = LocalContext.current
    val now = rememberNow(60_000)
    var evs by remember { mutableStateOf(emptyList<Ev>()) }
    LaunchedEffect(Ui.calendarGranted, Ui.agendaV, now.minute / 5) { evs = withContext(Dispatchers.IO) { Agenda.upcoming(ctx) } }
    return evs
}

/** Demandes venues de l'extérieur (widgets, capsule flottante). */
object Go {
    var what by mutableStateOf("")
    var id by mutableStateOf("")
    fun to(w: String, i: String = "") { id = i; what = w }
}

@Composable
fun CarnetApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var savedNote by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetTask by remember { mutableStateOf<Task?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var sheetLive by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var fab by remember { mutableStateOf(false) }
    var folderFilter by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf<NoteMenuAt?>(null) }
    val evs = rememberEvents()
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var root by remember { mutableStateOf(IntSize.Zero) }
    var fabAt by remember { mutableStateOf(Rect.Zero) }
    var newVersion by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { val l = Updater.latest(); if (l != null && l > Updater.current(ctx)) newVersion = l }

    // la note ouverte garde son point de départ ; au retour d'une rotation elle est déjà en plein écran
    val stage = remember { NoteStage().also { st -> savedNote?.let { st.id = it } } }
    fun openNote(id: String, from: String) {
        val sp = CardSpots.map["$from:$id"]
        stage.from = sp?.card ?: fabAt; stage.titleFrom = sp?.title ?: Offset.Zero
        stage.closing = false; stage.id = id; savedNote = id
    }
    fun closeNote() {
        val id = stage.id ?: return
        if (stage.closing) return
        val sp = CardSpots.map[(if (tab == 1) "n:" else "t:") + id]
        if (sp != null && sp.card.top < root.height && sp.card.bottom > 0) { stage.from = sp.card; stage.titleFrom = sp.title }
        else if (stage.from == Rect.Zero || sp == null) { stage.titleFrom = Offset.Zero; val w = root.width; val h = root.height; stage.from = Rect(w * 0.2f, h * 0.4f, w * 0.8f, h * 0.6f) }
        stage.closing = true; savedNote = null
    }
    fun newNote() { val n = Note(f = folderFilter.ifBlank { Store.state.folders.firstOrNull()?.n ?: "Perso" }); Store.upsertNote(n); stage.titleFrom = Offset.Zero; openNote(n.id, "new") }
    fun openTask(t: Task?) { sheetTask = t; sheetOpen = true; sheetLive = true }

    LaunchedEffect(Go.what) {
        when (Go.what) {
            "" -> return@LaunchedEffect
            "task" -> openTask(null)
            "note" -> newNote()
            "open" -> { tab = 1; openNote(Go.id, "n") }
            "notes" -> tab = 1
            "tasks" -> tab = 2
            "today" -> tab = 0
            "island" -> Isle.panel = true
        }
        Go.what = ""
    }

    // la barre se fait plus discrète quand on descend longtemps, et revient dès qu'on remonte
    var slim by remember { mutableStateOf(false) }
    val scrollWatch = remember { object : NestedScrollConnection {
        var acc = 0f
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (consumed.y != 0f) { acc = if ((consumed.y < 0) == (acc < 0)) acc + consumed.y else consumed.y; if (acc < -420f) slim = true else if (acc > 50f) slim = false }
            return Offset.Zero
        }
    } }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(tab, stage.id, fab, Isle.panel) { focus.clearFocus(true) }
    LaunchedEffect(tab) { slim = false }

    val todayS = rememberLazyListState(); val notesS = rememberLazyStaggeredGridState(); val tasksS = rememberLazyListState()
    val near = with(LocalDensity.current) { 22.dp.toPx() }
    // le titre compact prend le relais juste avant que le grand n'atteigne l'île
    val stuck by remember { derivedStateOf { when (tab) { 0 -> todayS.firstVisibleItemIndex > 1 || todayS.firstVisibleItemIndex == 1 && todayS.firstVisibleItemScrollOffset > near
        1 -> notesS.firstVisibleItemIndex > 0 || notesS.firstVisibleItemScrollOffset > near
        else -> tasksS.firstVisibleItemIndex > 0 || tasksS.firstVisibleItemScrollOffset > near } } }

    BackHandler(tab != 0) { tab = 0 }
    BackHandler(fab) { fab = false }

    // focusable : le focus par défaut se pose ici, jamais sur un champ de texte (donc pas de clavier surprise)
    Box(Modifier.fillMaxSize().focusable().background(C.bg).onSizeChanged { root = it }) {
        Box(Modifier.fillMaxSize().graphicsLayer { val p = stage.p.value.coerceIn(0f, 1f); val k = 1f - 0.025f * p; scaleX = k; scaleY = k; alpha = 1f - 0.45f * p }) {
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(C.gold.copy(alpha = 0.18f), Color.Transparent), center = Offset(2000f, 0f), radius = 1400f)))
            Box(Modifier.fillMaxSize().nestedScroll(scrollWatch)) {
                PageHost(tab, 3) { t ->
                    when (t) {
                        0 -> TodayScreen(todayS, evs, onOpenTask = ::openTask, onOpenNote = { openNote(it, "t") }, onNotes = { tab = 1 })
                        1 -> NotesScreen(notesS, folderFilter, { folderFilter = it }, onOpenNote = { openNote(it, "n") }, onMenu = { id -> CardSpots.map["n:$id"]?.let { view.hap(Hap.LONG); menu = NoteMenuAt(id, it.card) } })
                        else -> TasksScreen(tasksS, onOpenTask = ::openTask)
                    }
                }
            }
            val ti = remember { mutableIntStateOf(tab) }; if (stuck) ti.intValue = tab
            when (ti.intValue) { 0 -> StickyTitle("Aujourd’", "hui", stuck && tab == 0); 1 -> StickyTitle("Mes ", "notes", stuck && tab == 1); else -> StickyTitle("Mes ", "tâches", stuck && tab == 2) }
        }
        AnimatedVisibility(newVersion != null && !stage.live && !fab, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(Motion.springSpec()) { it } + fadeIn(), exit = fadeOut()) {
            Row(Modifier.navigationBarsPadding().padding(bottom = 92.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(C.ink).tap { Updater.download(ctx) }.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Nouvelle version", 14.sp, C.cream, FontWeight(600), maxLines = 1)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.clip(CircleShape).background(C.gold).padding(horizontal = 14.dp, vertical = 8.dp)) { T("Mettre à jour", 13.sp, C.ink, FontWeight(700), maxLines = 1) }
            }
        }
        FabMenu(fab, fabAt, root, { fab = false }, listOf(
            FabAct("Nouvelle tâche", { StrokeCheck({ 1f }, C.acc, 17.dp) }) { openTask(null) },
            FabAct("Nouvelle note", { Icon(Icons.Default.Edit, null, tint = C.acc, modifier = Modifier.size(17.dp)) }) { newNote() },
            FabAct("Minuteur", { Ring(0.7f, C.acc, 17.dp, 2.4.dp) }) { Isle.panel = true },
            FabAct("Chronomètre", { WatchGlyph(C.acc, 19.dp, 40f) }) { if (!Chrono.running) Chrono.start(ctx) else Isle.panel = true },
        ))
        BottomBar(tab, { tab = it; fab = false }, fab, slim && !fab, { fabAt = it }, onFab = { view.hap(Hap.TICK); fab = !fab }, onFabLong = { view.hap(Hap.LONG); fab = false; if (tab == 1) newNote() else openTask(null) },
            Modifier.align(Alignment.BottomCenter).graphicsLayer { val p = stage.p.value.coerceIn(0f, 1f); translationY = p * 140.dp.toPx(); alpha = 1f - p })
        NoteMenu(menu, { menu = null }, { id, _ -> openNote(id, "n") })
        NoteStageView(stage, onGone = { stage.id = null; stage.closing = false; stage.titleTo = Offset.Unspecified }) { ta, ba ->
            stage.id?.let { EditorScreen(it, stage.closing, ta, ba, { pos -> stage.titleTo = pos }, onClose = { closeNote() }) }
        }
        if (sheetLive) TaskSheet(sheetOpen, sheetTask, folderFilter, onDismiss = { sheetOpen = false }, onGone = { sheetLive = false })
        VIsland(onSettings = { settings = true }, onNewTask = { openTask(null) }, onOpenTask = { t -> openTask(Store.state.tasks.firstOrNull { it.id == t.id } ?: return@VIsland) })
        if (settings) SettingsSheet(onDismiss = { settings = false })
    }
}

class FabAct(val label: String, val icon: @Composable () -> Unit, val run: () -> Unit)

/** Le menu sort du bouton + : même point d'origine, actions l'une après l'autre, du bas vers le haut. */
@Composable
private fun FabMenu(open: Boolean, at: Rect, root: IntSize, onClose: () -> Unit, acts: List<FabAct>) {
    val p = remember { acts.map { Animatable(0f) } }
    val veil by animateFloatAsState(if (open) 1f else 0f, Motion.standardSpec(), label = "veil")
    LaunchedEffect(open) {
        acts.indices.forEach { i -> val k = acts.size - 1 - i
            launch { if (open) { delay(30L * k); p[i].animateTo(1f, Motion.expandSpec()) } else { delay(14L * i); p[i].animateTo(0f, tween(140, easing = Motion.micro)) } } }
    }
    val seen by remember { derivedStateOf { veil > 0.004f } }
    if (!seen && !open) return
    Box(Modifier.fillMaxSize().then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { onClose() } } else Modifier)) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = veil }.background(C.bg.copy(alpha = 0.78f)))
        val d = LocalDensity.current
        Column(Modifier.align(Alignment.BottomEnd).padding(end = with(d) { (root.width - at.right).coerceAtLeast(0f).toDp() }, bottom = with(d) { (root.height - at.top).coerceAtLeast(0f).toDp() } + 14.dp),
            horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            acts.forEachIndexed { i, a ->
                Row(Modifier.graphicsLayer { val v = p[i].value; val k = 0.4f + 0.6f * v; scaleX = k; scaleY = k; alpha = v.coerceIn(0f, 1f); translationY = (1f - v) * (acts.size - i) * 26.dp.toPx(); transformOrigin = TransformOrigin(1f - (31.dp.toPx() / size.width).coerceIn(0f, 1f), 1f) }
                    .press { if (open) { onClose(); a.run() } }.shadow(8.dp, CircleShape).clip(CircleShape).background(C.sheet).height(52.dp).padding(start = 20.dp, end = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(a.label, 16.sp, weight = FontWeight(600), maxLines = 1); Spacer(Modifier.width(14.dp))
                    Box(Modifier.size(36.dp).clip(CircleShape).background(C.acc.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) { a.icon() }
                }
            }
        }
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit, fabOpen: Boolean, slim: Boolean, onFabAt: (Rect) -> Unit, onFab: () -> Unit, onFabLong: () -> Unit, modifier: Modifier = Modifier) {
    val items = listOf<Pair<String, ImageVector>>("Aujourd’hui" to Icons.Default.Home, "Notes" to Icons.Default.Edit, "Tâches" to Icons.Default.CheckCircle)
    val k by animateFloatAsState(if (slim) 1f else 0f, Motion.springSpec(), label = "slim")
    val rot by animateFloatAsState(if (fabOpen) 135f else 0f, Motion.expandSpec(), label = "plus")
    val fabBg by animateColorAsState(if (fabOpen) C.ink else C.acc, Motion.standardSpec(), label = "fabBg")
    Row(modifier.navigationBarsPadding().padding(bottom = 16.dp).graphicsLayer { val s = 1f - 0.12f * k; scaleX = s; scaleY = s; translationY = 8.dp.toPx() * k; transformOrigin = TransformOrigin(0.5f, 1f) }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.shadow(12.dp, CircleShape).clip(CircleShape).background(C.ink).padding(5.dp)) {
            WormBar(3, tab, onTab, itemWidth = 84.dp, height = 52.dp, label = { items[it].first }) { i, on ->
                val pop by animateFloatAsState(if (tab == i) 1f else 0f, spring(0.45f, 380f), label = "pop")
                val c = if (on) C.ink else Color(0xFFA79F92)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(items[i].second, null, tint = c, modifier = Modifier.size(22.dp).graphicsLayer { val s = 1f + 0.09f * pop; scaleX = s; scaleY = s; translationY = -1.dp.toPx() * pop })
                    T(items[i].first, 11.sp, c, FontWeight(600), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.onGloballyPositioned { onFabAt(Rect(it.positionInRoot(), it.size.toSize())) }.press(0.92f, onFabLong, onFab).size(62.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(fabBg).semantics { contentDescription = if (fabOpen) "Fermer le menu" else "Ajouter" }, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(28.dp).graphicsLayer { rotationZ = rot })
        }
    }
}
