package com.anto.carnet.ui

import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Glisser l'île vers la gauche : toutes les notes. Toucher une note l'ouvre en grand ;
 * le bouton Claude la coupe en deux, la note à gauche, la conversation à droite.
 */

private val Gray2 = Color(0xFF8E8E93)
private val Gold = Color(0xFFE8B86B)

private fun ago(u: Long): String {
    val d = Instant.ofEpochMilli(u).atZone(ZoneId.systemDefault()).toLocalDate()
    val n = LocalDate.now()
    return when (d) { n -> "Aujourd’hui"; n.minusDays(1) -> "Hier"; else -> "${d.dayOfMonth} ${monthName(d)}" }
}

@Composable
private fun Pill(label: String, bg: Color, fg: Color, onClick: () -> Unit) =
    Row(Modifier.height(30.dp).clip(CircleShape).background(bg).tap(onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 12.sp, fg, FontWeight(700), maxLines = 1)
    }

@Composable
private fun CloseBtn(onClick: () -> Unit) =
    Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onClick), contentAlignment = Alignment.Center) { CloseGlyph(Color.White, 10.dp) }

// ——— Toutes les notes ———

@Composable
fun HubNotes(onOpen: (String) -> Unit, onClose: () -> Unit) {
    val notes = remember(Store.state.notes) { Store.state.notes.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }) }
    Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 16.dp, top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T("Notes", 17.sp, Color.White, FontWeight(600))
                T("${notes.size} note${if (notes.size > 1) "s" else ""}", 12.sp, Gray2, FontWeight(500))
            }
            CloseBtn(onClose)
        }
        Spacer(Modifier.height(10.dp))
        if (notes.isEmpty()) T("Aucune note pour l’instant.", 14.sp, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(top = 20.dp))
        LazyVerticalGrid(GridCells.Adaptive(170.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(notes, key = { it.id }) { n ->
                // apparition en cascade
                var shown by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { kotlinx.coroutines.delay((notes.indexOf(n).coerceAtMost(12) * 28).toLong()); shown = true }
                val a by animateFloatAsState(if (shown) 1f else 0f, tween(260), label = "a")
                val c = softC(Store.folder(n.f).c)
                Column(Modifier.height(124.dp).graphicsLayer { alpha = a; translationY = (1f - a) * 24f }.clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.07f)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)).tap { onOpen(n.id) }.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
                        Spacer(Modifier.width(6.dp))
                        T(n.f, 11.sp, Gray2, FontWeight(600), maxLines = 1, modifier = Modifier.weight(1f))
                        if (n.pin) Box(Modifier.size(6.dp).clip(CircleShape).background(Gold))
                    }
                    Spacer(Modifier.height(6.dp))
                    T(n.t.ifBlank { "Sans titre" }, 14.sp, Color.White, FontWeight(600), maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    T(n.excerpt(), 12.sp, Color.White.copy(alpha = 0.55f), maxLines = 3, lineHeight = 16.sp, modifier = Modifier.weight(1f))
                    T(ago(n.u), 10.sp, Gray2, FontWeight(600), maxLines = 1)
                }
            }
        }
    }
}

// ——— Une note, et Claude à côté ———

@Composable
fun HubNote(id: String, onBack: () -> Unit, onClose: () -> Unit) {
    val n = Store.state.notes.firstOrNull { it.id == id } ?: run { LaunchedEffect(Unit) { onBack() }; return }
    var split by remember(id) { mutableStateOf(false) }
    val sp by animateFloatAsState(if (split) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 240f), label = "split")
    val view = LocalView.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val total = maxWidth
        Row(Modifier.fillMaxSize()) {
            // la note
            Column(Modifier.width(total * (1f - 0.48f * sp)).fillMaxHeight().padding(start = 22.dp, end = 18.dp, top = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.height(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onBack).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        T("‹  Notes", 12.sp, Color.White, FontWeight(600))
                    }
                    Spacer(Modifier.weight(1f))
                    val cs by animateColorAsState2(if (split) Color.White.copy(alpha = 0.12f) else Gold)
                    Row(Modifier.height(30.dp).clip(CircleShape).background(cs).tap { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); split = !split }.padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(if (split) "Masquer Claude" else "✦  Claude", 12.sp, if (split) Color.White else Color.Black, FontWeight(700), maxLines = 1)
                    }
                    if (sp < 0.5f) { Spacer(Modifier.width(8.dp)); CloseBtn(onClose) }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(softC(Store.folder(n.f).c)))
                    Spacer(Modifier.width(7.dp))
                    T("${n.f} · ${ago(n.u)}", 12.sp, Gray2, FontWeight(600), maxLines = 1)
                }
                T(n.t.ifBlank { "Sans titre" }, 26.sp, Color.White, FontWeight(500), serif = true, maxLines = 2, lineHeight = 31.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 18.dp)) { NoteLines(n.x) }
            }
            // séparation + Claude
            if (sp > 0.01f) {
                Box(Modifier.padding(vertical = 18.dp).width(1.dp).fillMaxHeight().graphicsLayer { alpha = sp }.background(Color.White.copy(alpha = 0.1f)))
                Box(Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = ((sp - 0.35f) / 0.65f).coerceIn(0f, 1f); translationX = (1f - sp) * 60f }) {
                    ClaudePane(n, onClose)
                }
            }
        }
    }
}

@Composable
private fun animateColorAsState2(c: Color) = androidx.compose.animation.animateColorAsState(c, tween(250), label = "c")

/** Rendu simple du texte d'une note : titres, puces, cases, citations. */
@Composable
private fun NoteLines(x: String) {
    if (x.isBlank()) { T("Note vide.", 15.sp, Color.White.copy(alpha = 0.4f)); return }
    x.lines().forEach { l ->
        when {
            l.isBlank() -> Spacer(Modifier.height(8.dp))
            l.startsWith("# ") || l.startsWith("## ") || l.startsWith("### ") -> T(l.trimStart('#', ' '), 17.sp, Color.White, FontWeight(700), lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            Regex("^\\[ ?x?] ?").containsMatchIn(l) -> {
                val done = l.startsWith("[x")
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 3.dp).size(15.dp).clip(RoundedCornerShape(4.dp)).background(if (done) IslandGreen else Color.Transparent).border(1.5.dp, if (done) IslandGreen else Gray2, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                        if (done) CheckMark(Color.Black, 10.dp, 1f, 1.8.dp)
                    }
                    Spacer(Modifier.width(9.dp))
                    T(l.replace(Regex("^\\[ ?x?] ?"), ""), 15.sp, if (done) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.88f), lineHeight = 21.sp)
                }
            }
            Regex("^[-•*] ").containsMatchIn(l) -> Row(Modifier.padding(vertical = 2.dp)) {
                T("•", 15.sp, Gold, FontWeight(700)); Spacer(Modifier.width(9.dp))
                T(l.substring(2), 15.sp, Color.White.copy(alpha = 0.88f), lineHeight = 21.sp)
            }
            l.startsWith("> ") -> Row(Modifier.padding(vertical = 4.dp).height(IntrinsicSize.Min)) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(Gold.copy(alpha = 0.7f))); Spacer(Modifier.width(10.dp))
                T(l.substring(2), 15.sp, Color.White.copy(alpha = 0.7f), lineHeight = 21.sp)
            }
            else -> T(l.removePrefix("! ").removePrefix("= "), 15.sp, Color.White.copy(alpha = 0.88f), lineHeight = 21.sp, modifier = Modifier.padding(vertical = 1.dp))
        }
    }
}

// ——— Claude ———

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClaudePane(n: Note, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    val view = LocalView.current
    val msgs = remember(n.id) { mutableStateListOf<Ai.Msg>() }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(Ai.enabled(ctx)) }
    val list = rememberLazyListState()
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1, 10_000) }

    fun send(text: String) {
        val q = text.trim(); if (q.isEmpty() || busy) return
        msgs += Ai.Msg(true, q); draft = ""; err = ""; busy = true
        val history = msgs.toList()
        msgs += Ai.Msg(false, "")
        val idx = msgs.size - 1
        scope.launch {
            try { Ai.chat(ctx, n, history) { d -> scope.launch { msgs[idx] = msgs[idx].copy(text = msgs[idx].text + d) } } }
            catch (e: Exception) { err = e.message ?: "Erreur"; if (msgs.getOrNull(idx)?.text.isNullOrEmpty()) msgs.removeAt(idx) }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFD97757), Color(0xFFE8B86B)))), contentAlignment = Alignment.Center) { T("✦", 13.sp, Color.White, FontWeight(700)) }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                T("Claude", 15.sp, Color.White, FontWeight(600))
                T(if (busy) "écrit…" else "sur « ${n.t.ifBlank { "cette note" }} »", 11.sp, if (busy) Gold else Gray2, FontWeight(500), maxLines = 1)
            }
            CloseBtn(onClose)
        }
        if (!hasKey) {
            Spacer(Modifier.height(16.dp))
            T("Pour discuter ici, colle ta clé API Claude (console.anthropic.com). Elle reste sur ton téléphone ; l’usage est payé à la demande, à part de ton abonnement.", 13.sp, Color.White.copy(alpha = 0.7f), lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            var key by remember { mutableStateOf("") }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(14.dp)) {
                if (key.isEmpty()) T("sk-ant-…", 14.sp, Color.White.copy(alpha = 0.3f))
                BasicTextField(key, { key = it.trim() }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = Sans), cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Pill("Enregistrer", Gold, Color.Black) { Ai.setKey(ctx, key); hasKey = Ai.enabled(ctx) }
                Spacer(Modifier.width(8.dp))
                Pill("Ouvrir dans l’appli Claude", Color.White.copy(alpha = 0.12f), Color.White) {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Ma note « ${n.t} » :\n\n${n.x}")
                    runCatching { ctx.startActivity(Intent(send).setPackage("com.anthropic.claude").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { ctx.startActivity(Intent.createChooser(send, "Envoyer à Claude").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (msgs.isEmpty()) item {
                T("Demande ce que tu veux sur cette note.", 13.sp, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Résume-la", "Transforme en tâches", "Corrige les fautes", "Développe les idées", "Pose-moi des questions dessus").forEach { s ->
                        Pill(s, Color.White.copy(alpha = 0.1f), Color.White) { send(s) }
                    }
                }
            }
            itemsIndexed(msgs) { i, m ->
                AnimatedVisibility(true, enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 3 }) {
                    if (m.user) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(Gold.copy(alpha = 0.9f)).padding(horizontal = 13.dp, vertical = 9.dp)) {
                            T(m.text, 14.sp, Color.Black, FontWeight(500), lineHeight = 19.sp)
                        }
                    } else Column(Modifier.fillMaxWidth()) {
                        if (m.text.isEmpty()) TypingDots() else T(m.text, 14.sp, Color.White.copy(alpha = 0.92f), lineHeight = 20.sp)
                        if (m.text.isNotEmpty() && !(busy && i == msgs.size - 1)) Row(Modifier.padding(top = 6.dp)) {
                            Pill("Ajouter à la note", Color.White.copy(alpha = 0.1f), Color.White) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                Store.upsertNote(n.copy(x = n.x.trimEnd() + "\n\n" + m.text.trim(), u = System.currentTimeMillis()))
                            }
                            Spacer(Modifier.width(6.dp))
                            Pill("Copier", Color.White.copy(alpha = 0.1f), Color.White) { clip.setText(AnnotatedString(m.text)) }
                        }
                    }
                }
            }
            if (err.isNotEmpty()) item { T(err, 12.sp, Color(0xFFFF6B5E), FontWeight(600)) }
        }
        // saisie : champ + clavier compact
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 40.dp, max = 72.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 9.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) T("Écris à Claude…", 14.sp, Color.White.copy(alpha = 0.3f), maxLines = 1)
                else T(draft, 14.sp, Color.White, FontWeight(500), lineHeight = 19.sp, modifier = Modifier.verticalScroll(rememberScrollState(Int.MAX_VALUE)))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (draft.isNotBlank() && !busy) Gold else Color.White.copy(alpha = 0.1f)).tap { send(draft) }, contentAlignment = Alignment.Center) {
                T("↑", 18.sp, if (draft.isNotBlank() && !busy) Color.Black else Color.White.copy(alpha = 0.4f), FontWeight(700))
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniKeyboard(draft, { draft = it }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(450, delayMillis = i * 150), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(7.dp).graphicsLayer { alpha = a; translationY = (1f - a) * -4f }.clip(CircleShape).background(Gold))
        }
    }
}
