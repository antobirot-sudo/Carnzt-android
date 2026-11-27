package com.anto.carnet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*

@Composable
fun EditorScreen(id: String, onClose: () -> Unit) {
    val note = Store.state.notes.firstOrNull { it.id == id } ?: run { LaunchedEffect(Unit) { onClose() }; return }
    var title by remember(id) { mutableStateOf(note.t) }
    var body by remember(id) { mutableStateOf(TextFieldValue(note.x)) }
    var folder by remember(id) { mutableStateOf(note.f) }
    var pin by remember(id) { mutableStateOf(note.pin) }
    var pretty by remember(id) { mutableStateOf<Pretty?>(null) }
    var prettyMode by remember(id) { mutableStateOf(false) }
    var claudeSheet by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(prettyMode, pretty) {
        if (prettyMode && pretty == null) {
            val n = note.copy(t = title, x = body.text, f = folder)
            pretty = (if (Ai.enabled(ctx)) try { Ai.pretty(ctx, n) } catch (e: Exception) { null } else null) ?: localPretty(n)
        }
    }

    fun persist() { Store.upsertNote(note.copy(t = title, x = body.text, f = folder, pin = pin, u = System.currentTimeMillis())) }
    fun close() {
        if (title.isBlank() && body.text.isBlank()) Store.deleteNote(id) else persist()
        onClose()
    }
    androidx.activity.compose.BackHandler { close() }

    fun insert(tok: String) {
        val v = body.text; val p = body.selection.start.coerceIn(0, v.length)
        body = if (tok == " : ") {
            TextFieldValue(v.substring(0, p) + tok + v.substring(p), TextRange(p + tok.length))
        } else {
            val ls = v.lastIndexOf('\n', (p - 1).coerceAtLeast(0)).let { if (p == 0 || it < 0) 0 else it + 1 }
            TextFieldValue(v.substring(0, ls) + tok + v.substring(ls), TextRange(p + tok.length))
        }
        persist()
    }

    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(CircleShape).tap { close() }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.KeyboardArrowLeft, null, tint = C.ink); T("Retour", 15.sp, weight = FontWeight(600))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(40.dp).clip(CircleShape).background(C.ink).tap { if (prettyMode) prettyMode = false else { pretty = null; prettyMode = true } }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                T(if (prettyMode) "Modifier" else "✦ Embellir", 14.sp, C.cream, FontWeight(600), maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.height(40.dp).clip(CircleShape).background(C.acc).tap { persist(); claudeSheet = true }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                T("Claude", 14.sp, Color.White, FontWeight(600), maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (pin) C.acc else C.sheet).border(1.dp, if (pin) C.acc else C.line, CircleShape).tap { pin = !pin; persist() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Star, "Épingler", tint = if (pin) Color.White else C.ink, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.sheet).border(1.dp, C.line, CircleShape).tap { Store.deleteNote(id); onClose() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Delete, "Supprimer", tint = C.ink, modifier = Modifier.size(19.dp))
            }
        }
        if (prettyMode) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 6.dp)) {
            val p = pretty
            if (p == null) Row(Modifier.padding(vertical = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), color = C.acc, strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp))
                T(if (Ai.enabled(ctx)) "Claude met ta note en page…" else "Mise en page…", 15.sp, C.muted)
            } else PrettyView(p, note.copy(f = folder)) { pretty = null }
            Spacer(Modifier.height(40.dp))
        } else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            BasicTextField(title, { title = it; persist() }, textStyle = TextStyle(fontFamily = Serif, fontWeight = FontWeight(500), fontSize = 30.sp, color = C.ink, lineHeight = 34.sp),
                cursorBrush = SolidColor(C.acc), modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner -> Box { if (title.isEmpty()) T("Titre", 30.sp, C.muted, serif = true); inner() } })
            T("${relLabel(note.u)} · ${body.text.split(Regex("\\s+")).count { it.isNotBlank() }} mots", 13.sp, C.muted, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Store.state.folders.forEach { f -> Chip(f.n, folder == f.n, hex(f.c)) { folder = f.n; persist() } }
            }
            Spacer(Modifier.height(14.dp))
            BasicTextField(body, { body = it; persist() }, textStyle = TextStyle(fontFamily = Sans, fontSize = 17.sp, color = C.ink, lineHeight = 28.sp),
                cursorBrush = SolidColor(C.acc), modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp),
                decorationBox = { inner -> Box { if (body.text.isEmpty()) T("Écris ici.\n## intertitre · - liste · [] à faire · ! à retenir · Mot : définition · = formule", 16.sp, C.muted, lineHeight = 26.sp); inner() } })
            Spacer(Modifier.height(40.dp))
        }
        if (!prettyMode) Row(Modifier.fillMaxWidth().background(C.bg).horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 10.dp).navigationBarsPadding(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("## " to "Titre", "- " to "• Liste", "[] " to "☐ À faire", "! " to "★ À retenir", " : " to "Définition", "= " to "Formule").forEach { (k, l) ->
                Box(Modifier.height(38.dp).clip(RoundedCornerShape(11.dp)).background(C.sheet).border(1.dp, C.line, RoundedCornerShape(11.dp)).tap { insert(k) }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    T(l, 14.sp, weight = FontWeight(600), maxLines = 1)
                }
            }
        }
    }
    if (claudeSheet) ClaudeEditSheet(note.copy(t = title, x = body.text, f = folder), onApply = { txt -> body = TextFieldValue(txt); pretty = null; prettyMode = false; persist(); claudeSheet = false }, onDismiss = { claudeSheet = false })
}
