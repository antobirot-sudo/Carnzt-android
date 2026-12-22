package com.anto.carnet.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*

/** Ligne du haut : l'île occupe la droite, le texte s'écarte quand elle s'allonge. */
@Composable
fun Header(kicker: String) {
    val gap by animateDpAsState(Isle.width + 10.dp, Motion.springSpec(), label = "gap")
    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp).height(40.dp).padding(end = gap.coerceAtLeast(0.dp)), contentAlignment = Alignment.CenterStart) { Kicker(kicker) }
}

@Composable
fun BigTitle(a: String, b: String, dot: Boolean = true) {
    Text(buildAnnotatedString {
        append(a)
        withStyle(SpanStyle(color = C.acc, fontStyle = FontStyle.Italic)) { append(b) }
        if (dot) append(".")
    }, fontFamily = Serif, fontWeight = FontWeight(500), fontSize = 44.sp, lineHeight = 46.sp, color = C.ink, modifier = Modifier.padding(top = 6.dp, bottom = 20.dp))
}

@Composable
fun TodayScreen(list: LazyListState, evs: List<Ev>, onOpenTask: (Task?) -> Unit, onOpenNote: (String) -> Unit, onNotes: () -> Unit) {
    val s = Store.state
    val ctx = LocalContext.current
    val focusActive = s.focus != null && s.focus.end > System.currentTimeMillis()
    val now = rememberNow(if (focusActive && LocalPageVisible.current) 1000 else 30_000)
    val day = Store.day(s)
    val nx = day.next
    val ev = evs.firstOrNull()
    var quick by remember { mutableStateOf("") }
    val greet = when (now.hour) { in 0..4 -> "Bonne nuit,\n"; in 5..17 -> "Bonjour,\n"; else -> "Bonsoir,\n" }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), list, contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomRoom())) {
        item(key = "head") { Header(dateLong(now.toLocalDate())) }
        item(key = "title") { BigTitle(greet, "Anto") }
        item(key = "quick") {
            PillField(quick, { quick = it }, "Ajouter… « exo 18 demain 17h »", onDone = {
                val p = parseTask(quick, s.folders)
                if (p.t.isNotBlank()) Store.upsertTask(Task(t = p.t, f = p.f ?: s.folders.firstOrNull()?.n ?: "", due = p.due ?: today(), time = p.time ?: "", p = p.p ?: 2))
                quick = ""
            }) { Icon(Icons.Default.Add, null, tint = C.acc, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.height(12.dp))
        }
        item(key = "now") {
            val fc by animateColorAsState(nx?.let { softC(Store.folder(it.f).c) } ?: C.acc, tween(420), label = "fc")
            val inFocus = nx != null && focusActive && s.focus?.id == nx.id
            Box(Modifier.fillMaxWidth().press(0.985f) { onOpenTask(nx) }.clip(RoundedCornerShape(30.dp)).background(C.night)) {
                Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(fc.copy(alpha = 0.38f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(900f, 600f), radius = 520f)))
                Column(Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val prog = if (inFocus) ((s.focus!!.end - System.currentTimeMillis()).toFloat() / s.focus.dur) else if (day.list.isEmpty()) 1f else day.done.toFloat() / day.list.size
                        val pr by animateFloatAsState(prog, tween(620, easing = Motion.liquid), label = "prog")
                        Ring(pr, C.gold, 84.dp, 7.dp) {
                            if (inFocus) Rolling(fmtLeft(s.focus!!.end - System.currentTimeMillis()), 17.sp, C.cream, up = false)
                            else Rolling("${day.done}/${day.list.size}", 22.sp, C.cream)
                        }
                        Spacer(Modifier.width(18.dp))
                        AnimatedContent(nx?.id, Modifier.weight(1f), transitionSpec = { ((fadeIn(tween(240, 110)) + slideInVertically(Motion.standardSpec(60)) { it / 5 }) togetherWith fadeOut(tween(100))).using(SizeTransform(clip = false) { _, _ -> Motion.springSpec() }) }, contentAlignment = Alignment.CenterStart, label = "nx") { id ->
                            val t = remember(id, s.tasks) { s.tasks.firstOrNull { it.id == id } }
                            Column {
                                Kicker(if (t != null) "Maintenant · ${t.whenLabel().ifBlank { "sans date" }}" else "Journée", C.cream.copy(alpha = 0.68f))
                                T(t?.t ?: "Tout est fait.", 25.sp, C.cream, FontWeight(500), serif = true, lineHeight = 28.sp, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                    if (nx != null) Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Terminé", C.cream, C.ink, Modifier.weight(1f).height(46.dp), icon = { StrokeCheck({ 1f }, C.ink, 15.dp, 0.15f) }) { Finish.toggle(nx) }
                        Btn(if (inFocus) "Arrêter" else "Focus 25 min", C.cream.copy(alpha = 0.12f), C.cream, Modifier.weight(1f).height(46.dp), icon = { PlayPause(inFocus, C.cream, 13.dp) }) { if (inFocus) Store.stopFocus(ctx) else Store.startFocus(ctx, nx.id) }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        item(key = "tiles") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).height(132.dp).clip(RoundedCornerShape(26.dp)).background(C.sand).tap { if (!Ui.calendarGranted) Ui.requestCalendar() }.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row { Kicker("Agenda", modifier = Modifier.weight(1f)); Icon(Icons.Default.DateRange, null, tint = C.ink.copy(alpha = 0.5f), modifier = Modifier.size(18.dp)) }
                    Column {
                        T(ev?.title ?: if (Ui.calendarGranted) "Rien de prévu" else "Autoriser l’agenda", 20.sp, serif = true, weight = FontWeight(500), maxLines = 2, lineHeight = 22.sp)
                        if (ev != null) T(Agenda.whenLabel(ev), 13.sp, C.ink.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
                Column(Modifier.weight(1f).height(132.dp).press(0.97f, onClick = onNotes).clip(RoundedCornerShape(26.dp)).background(C.sage).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row { Kicker("Notes", modifier = Modifier.weight(1f)); Icon(Icons.Default.Edit, null, tint = C.ink.copy(alpha = 0.5f), modifier = Modifier.size(18.dp)) }
                    Rolling("${s.notes.size}", 46.sp, C.ink)
                }
            }
        }
        item(key = "hd") { SectionHead("Aujourd’hui", "${day.open.size} à faire") }
        if (day.list.isEmpty()) item(key = "none") { T("Rien aujourd’hui", 15.sp, C.muted, modifier = Modifier.padding(20.dp)) }
        // les tâches faites descendent sous les autres ; tout le monde glisse à sa nouvelle place
        items(day.list.sortedBy { it.d }, key = { it.id }) { t -> TaskRow(t, false, { Finish.toggle(t) }, { onOpenTask(t) }, Modifier.animateItem(tween(180), Motion.expandSpec(), tween(140))) }
        item(key = "timer") { Column(Modifier.animateItem(null, Motion.expandSpec(), null)) { Spacer(Modifier.height(18.dp)); TimerCard() } }
        item(key = "rh") { SectionHead("Récemment", "Tout voir", onNotes); Spacer(Modifier.height(10.dp)) }
        item(key = "recent") {
            val recent = s.notes.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }).take(4)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (col in 0..1) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    recent.filterIndexed { i, _ -> i % 2 == col }.forEach { n -> NoteCard(n, { onOpenNote(n.id) }, spot = "t:${n.id}") }
                }
            }
        }
    }
}
