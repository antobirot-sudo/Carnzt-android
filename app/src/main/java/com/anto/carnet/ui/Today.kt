package com.anto.carnet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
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

@Composable
fun Header(kicker: String, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Kicker(kicker, modifier = Modifier.weight(1f))
        Box(Modifier.size(40.dp).clip(CircleShape).background(C.sheet).border(1.dp, C.line, CircleShape).tap(onSettings), contentAlignment = Alignment.Center) {
            T("A", 16.sp, serif = true, weight = FontWeight(600))
        }
    }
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
fun TodayScreen(evs: List<Ev>, onOpenTask: (Task?) -> Unit, onOpenNote: (String) -> Unit, onNotes: () -> Unit, onSettings: () -> Unit) {
    val s = Store.state
    val ctx = LocalContext.current
    val focusActive = s.focus != null && s.focus.end > System.currentTimeMillis()
    val now = rememberNow(if (focusActive) 1000 else 30_000)
    val day = Store.day(s)
    val nx = day.next
    val ev = evs.firstOrNull()
    var quick by remember { mutableStateOf("") }
    val greet = when (now.hour) { in 0..4 -> "Bonne nuit,\n"; in 5..17 -> "Bonjour,\n"; else -> "Bonsoir,\n" }

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 130.dp)) {
        item { Header(dateLong(now.toLocalDate()), onSettings) }
        item { BigTitle(greet, "Anto") }
        item {
            PillField(quick, { quick = it }, "Ajouter… « exo 18 demain 17h »", onDone = {
                val p = parseTask(quick, s.folders)
                if (p.t.isNotBlank()) Store.upsertTask(Task(t = p.t, f = p.f ?: s.folders.firstOrNull()?.n ?: "", due = p.due ?: today(), time = p.time ?: "", p = p.p ?: 2))
                quick = ""
            }) { Icon(Icons.Default.Add, null, tint = C.acc, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.height(12.dp))
        }
        item {
            val fc = nx?.let { softC(Store.folder(it.f).c) } ?: C.acc
            val inFocus = nx != null && focusActive && s.focus?.id == nx.id
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(C.night).tap { onOpenTask(nx) }) {
                Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(fc.copy(alpha = 0.45f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(900f, 600f), radius = 500f)))
                Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                    val prog = if (inFocus) ((s.focus!!.end - System.currentTimeMillis()).toFloat() / s.focus.dur) else if (day.list.isEmpty()) 1f else day.done.toFloat() / day.list.size
                    Ring(prog, C.gold, 88.dp, 7.dp) {
                        if (inFocus) T(fmtLeft(s.focus!!.end - System.currentTimeMillis()), 16.sp, C.cream, serif = true)
                        else T("${day.done}/${day.list.size}", 22.sp, C.cream, serif = true)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Kicker(if (nx != null) "Maintenant · ${nx.whenLabel().ifBlank { "sans date" }}" else "Journée", C.cream.copy(alpha = 0.6f))
                        T(nx?.t ?: "Tout est fait.", 25.sp, C.cream, FontWeight(500), serif = true, lineHeight = 28.sp, maxLines = 3, modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
                        if (nx != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Btn("Terminé", C.cream, C.ink, icon = { Icon(Icons.Default.Check, null, tint = C.ink, modifier = Modifier.size(15.dp)) }) { Store.toggle(nx.id) }
                            if (inFocus) Btn("Arrêter", C.cream.copy(alpha = 0.12f), C.cream) { Store.stopFocus(ctx) }
                            else Btn("Focus 25", C.cream.copy(alpha = 0.12f), C.cream, icon = { Icon(Icons.Default.PlayArrow, null, tint = C.cream, modifier = Modifier.size(15.dp)) }) { Store.startFocus(ctx, nx.id) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).height(132.dp).clip(RoundedCornerShape(26.dp)).background(C.sand).tap { if (!Ui.calendarGranted) Ui.requestCalendar() }.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row { Kicker("Agenda", modifier = Modifier.weight(1f)); Icon(Icons.Default.DateRange, null, tint = C.ink.copy(alpha = 0.5f), modifier = Modifier.size(18.dp)) }
                    Column {
                        T(ev?.title ?: if (Ui.calendarGranted) "Rien de prévu" else "Autoriser l’agenda", 20.sp, serif = true, weight = FontWeight(500), maxLines = 2, lineHeight = 22.sp)
                        if (ev != null) T(Agenda.whenLabel(ev), 13.sp, C.ink.copy(alpha = 0.7f), maxLines = 1)
                    }
                }
                Column(Modifier.weight(1f).height(132.dp).clip(RoundedCornerShape(26.dp)).background(C.sage).tap(onNotes).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row { Kicker("Notes", modifier = Modifier.weight(1f)); Icon(Icons.Default.Edit, null, tint = C.ink.copy(alpha = 0.5f), modifier = Modifier.size(18.dp)) }
                    T("${s.notes.size}", 46.sp, serif = true, weight = FontWeight(500))
                }
            }
        }
        item { SectionHead("Aujourd’hui", "${day.open.size} à faire") }
        if (day.list.isEmpty()) item { T("Rien aujourd’hui", 15.sp, C.muted, modifier = Modifier.padding(20.dp)) }
        items(day.list.size) { i -> val t = day.list[i]; TaskRow(t, false, { Store.toggle(t.id) }, { onOpenTask(t) }) }
        item { Spacer(Modifier.height(18.dp)); TimerCard() }
        item { SectionHead("Récemment", "Tout voir", onNotes) ; Spacer(Modifier.height(10.dp)) }
        item {
            val recent = s.notes.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }).take(4)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (col in 0..1) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    recent.filterIndexed { i, _ -> i % 2 == col }.forEach { n -> NoteCard(n, { onOpenNote(n.id) }) }
                }
            }
        }
    }
}
