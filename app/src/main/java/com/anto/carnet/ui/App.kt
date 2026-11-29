package com.anto.carnet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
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

@Composable
fun CarnetApp() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetTask by remember { mutableStateOf<Task?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var folderFilter by rememberSaveable { mutableStateOf("") }
    val evs = rememberEvents()
    val ctx = LocalContext.current
    var newVersion by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { val l = Updater.latest(); if (l != null && l > Updater.current(ctx)) newVersion = l }

    fun newNote() { val n = Note(f = folderFilter.ifBlank { Store.state.folders.firstOrNull()?.n ?: "Perso" }); Store.upsertNote(n); editId = n.id }
    fun openTask(t: Task?) { sheetTask = t; sheetOpen = true }

    BackHandler(editId != null) { editId = null }
    BackHandler(editId == null && tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.radialGradient(listOf(C.gold.copy(alpha = 0.18f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(2000f, 0f), radius = 1400f)))
        Crossfade(tab, animationSpec = tween(250), label = "tab") { t ->
            when (t) {
                0 -> TodayScreen(evs, onOpenTask = ::openTask, onOpenNote = { editId = it }, onNotes = { tab = 1 }, onSettings = { settings = true })
                1 -> NotesScreen(folderFilter, { folderFilter = it }, onOpenNote = { editId = it }, onSettings = { settings = true })
                else -> TasksScreen(onOpenTask = ::openTask, onSettings = { settings = true })
            }
        }
        BottomBar(tab, { tab = it }, onFab = { if (tab == 1) newNote() else openTask(null) }, Modifier.align(Alignment.BottomCenter))
        AnimatedVisibility(editId != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            val id = editId
            if (id != null) EditorScreen(id, onClose = { editId = null })
        }
        AnimatedVisibility(newVersion != null && editId == null, Modifier.align(Alignment.TopCenter), enter = slideInVertically { -it } + fadeIn(), exit = fadeOut()) {
            Row(Modifier.statusBarsPadding().padding(12.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(C.ink).tap { Updater.download(ctx) }.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Nouvelle version disponible", 14.sp, C.cream, FontWeight(600), maxLines = 1)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.clip(CircleShape).background(C.gold).padding(horizontal = 14.dp, vertical = 8.dp)) { T("Mettre à jour", 13.sp, C.ink, FontWeight(700), maxLines = 1) }
            }
        }
        if (sheetOpen) TaskSheet(sheetTask, folderFilter, onDismiss = { sheetOpen = false })
        if (settings) SettingsSheet(onDismiss = { settings = false })
    }
}

@Composable
fun BottomBar(tab: Int, onTab: (Int) -> Unit, onFab: () -> Unit, modifier: Modifier = Modifier) {
    val items = listOf<Pair<String, ImageVector>>("Aujourd’hui" to Icons.Default.Home, "Notes" to Icons.Default.Edit, "Tâches" to Icons.Default.CheckCircle)
    val w = 84.dp
    val x by animateDpAsState(w * tab, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "blob")
    Row(modifier.navigationBarsPadding().padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.shadow(18.dp, CircleShape).clip(CircleShape).background(C.ink).padding(5.dp)) {
            Box(Modifier.offset(x = x).size(w, 52.dp).clip(CircleShape).background(C.cream))
            Row {
                items.forEachIndexed { i, (label, icon) ->
                    val on = i == tab
                    Column(Modifier.size(w, 52.dp).tap { onTab(i) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icon, label, tint = if (on) C.ink else C.muted, modifier = Modifier.size(22.dp))
                        T(label, 11.sp, if (on) C.ink else C.muted, FontWeight(600), maxLines = 1)
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(62.dp).shadow(18.dp, CircleShape).clip(CircleShape).background(C.acc).tap(onFab), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, "Ajouter", tint = Color.White, modifier = Modifier.size(28.dp))
        }
    }
}
