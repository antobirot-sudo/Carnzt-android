package com.anto.carnet.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.launch

/* ---------------- vue embellie ---------------- */

@Composable
fun PrettyView(p: Pretty, n: Note, onRedo: () -> Unit) {
    val fc = softC(Store.folder(n.f).c)
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.clip(CircleShape).background(C.soft).padding(horizontal = 10.dp, vertical = 5.dp)) {
            T(if (p.byAi) "✦ Mis en page par Claude" else "✦ Mise en page automatique", 12.sp, C.muted, FontWeight(700))
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(C.night)) {
            Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(fc.copy(alpha = 0.5f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(900f, 500f), radius = 600f)))
            Column(Modifier.padding(24.dp)) {
                Kicker(n.f, C.gold)
                T(p.title, 32.sp, C.cream, FontWeight(500), serif = true, lineHeight = 34.sp, modifier = Modifier.padding(top = 8.dp))
                if (p.subtitle.isNotBlank()) T(p.subtitle, 15.sp, C.cream.copy(alpha = 0.8f), lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        p.blocks.forEach { b ->
            when (b.type) {
                "h" -> T(b.text, 21.sp, serif = true, weight = FontWeight(500), modifier = Modifier.padding(top = 22.dp, bottom = 6.dp))
                "p" -> T(b.text, 16.sp, lineHeight = 24.sp, modifier = Modifier.padding(vertical = 5.dp))
                "def" -> Column(Modifier.padding(vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.sheet).border(1.dp, C.line, RoundedCornerShape(18.dp)).padding(14.dp)) {
                    Kicker(b.term, C.acc); Spacer(Modifier.height(3.dp)); T(b.text, 16.sp, lineHeight = 23.sp)
                }
                "key" -> Column(Modifier.padding(vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFF2E6C8)).border(1.dp, Color(0xFFE2CF9C), RoundedCornerShape(18.dp)).padding(14.dp)) {
                    Kicker("À retenir", C.ink.copy(alpha = 0.6f)); Spacer(Modifier.height(3.dp)); T(b.text, 16.sp, weight = FontWeight(500), lineHeight = 23.sp)
                }
                "formula" -> Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.soft).padding(16.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(b.text, fontFamily = FontFamily.Monospace, fontSize = 19.sp, color = C.ink, textAlign = TextAlign.Center)
                }
                "quote" -> Row(Modifier.padding(vertical = 8.dp).height(IntrinsicSize.Min)) {
                    Box(Modifier.width(4.dp).fillMaxHeight().background(C.acc)); Spacer(Modifier.width(12.dp)); T(b.text, 16.sp, italic = true, serif = true)
                }
                "list" -> Column(Modifier.padding(vertical = 4.dp)) { b.items.forEach { Row(Modifier.padding(vertical = 3.dp)) { T("•", 16.sp, C.acc, FontWeight(700)); Spacer(Modifier.width(10.dp)); T(it, 16.sp, lineHeight = 23.sp) } } }
                "todo" -> Column(Modifier.padding(vertical = 4.dp)) { b.items.forEach { Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(18.dp).clip(RoundedCornerShape(6.dp)).border(2.dp, C.acc, RoundedCornerShape(6.dp))); Spacer(Modifier.width(10.dp)); T(it, 16.sp) } } }
            }
        }
        Spacer(Modifier.height(18.dp))
        Btn("Refaire la mise en page", C.sheet, C.ink, border = androidx.compose.foundation.BorderStroke(1.dp, C.line), onClick = onRedo)
    }
}

/* ---------------- Modifier avec Claude ---------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeEditSheet(n: Note, onApply: (String) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var instruction by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    val presets = listOf("Corrige les fautes", "Rends-la plus claire", "Fais une fiche de révision", "Résume en 5 points", "Ajoute des exemples", "Transforme en liste de tâches")
    val ai = Ai.enabled(ctx)

    fun run() {
        if (instruction.isBlank()) return
        if (ai) {
            busy = true; error = ""
            scope.launch {
                try { result = Ai.edit(ctx, n, instruction) } catch (e: Exception) { error = e.message ?: "Erreur" }
                busy = false
            }
        } else {
            val text = Ai.editPromptForApp(n, instruction)
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            val claude = Intent(send).setPackage("com.anthropic.claude")
            try { ctx.startActivity(claude) } catch (e: Exception) { ctx.startActivity(Intent.createChooser(send, "Envoyer à Claude")) }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = C.sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 26.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
            T("Modifier avec Claude", 22.sp, serif = true, weight = FontWeight(500))
            T(if (ai) "Claude réécrit ta note ici, tu valides avant." else "Sans clé API : ta note s’ouvre dans l’appli Claude. Copie sa réponse, puis reviens et touche « Coller la réponse ».", 14.sp, C.muted, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
            if (result == null) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) { presets.forEach { p -> Chip(p, instruction == p) { instruction = p } } }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().heightIn(min = 70.dp).clip(RoundedCornerShape(14.dp)).background(C.soft).padding(14.dp)) {
                    Field(instruction, { instruction = it }, "Ou écris ta consigne : « ajoute un schéma en texte »…", Modifier.fillMaxWidth())
                }
                if (error.isNotEmpty()) T(error, 13.sp, C.acc, FontWeight(600), modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(14.dp))
                if (busy) Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), color = C.acc, strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp)); T("Claude réécrit ta note…", 15.sp, C.muted) }
                else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(if (ai) "✦ Lancer" else "✦ Ouvrir dans Claude", C.ink, C.cream, Modifier.weight(1f).height(48.dp)) { run() }
                    if (!ai) Btn("Coller la réponse", C.acc, Color.White, Modifier.weight(1f).height(48.dp)) {
                        val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim()
                        if (clip.isNullOrBlank()) Toast.makeText(ctx, "Rien à coller : copie d’abord la réponse de Claude", Toast.LENGTH_SHORT).show() else result = clip.removePrefix("```").removeSuffix("```").trim()
                    }
                }
            } else {
                Spacer(Modifier.height(14.dp))
                Kicker("Nouvelle version")
                Box(Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(max = 380.dp).clip(RoundedCornerShape(16.dp)).background(C.bg).border(1.dp, C.line, RoundedCornerShape(16.dp)).verticalScroll(rememberScrollState()).padding(14.dp)) {
                    T(result!!, 15.sp, lineHeight = 22.sp)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("Annuler", C.bg, C.ink, Modifier.weight(1f).height(48.dp), border = androidx.compose.foundation.BorderStroke(1.dp, C.line)) { result = null }
                    Btn("Ajouter à la fin", C.sand, C.ink, Modifier.weight(1f).height(48.dp)) { onApply(n.x.trimEnd() + "\n\n" + result!!) }
                    Btn("Remplacer", C.acc, Color.White, Modifier.weight(1f).height(48.dp)) { onApply(result!!) }
                }
            }
        }
    }
}

/* ---------------- Ranger mes notes ---------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var res by remember { mutableStateOf<OrgResult?>(null) }
    val mv = remember { mutableStateListOf<Int>() }; val tg = remember { mutableStateListOf<Int>() }; val mg = remember { mutableStateListOf<Int>() }
    LaunchedEffect(Unit) {
        val s = Store.state
        val r = (if (Ai.enabled(ctx)) try { Ai.organize(ctx, s) } catch (e: Exception) { null } else null) ?: localOrganize(s)
        mv.addAll(r.moves.indices); tg.addAll(r.tags.indices); mg.addAll(r.merges.indices); res = r
    }
    fun title(id: String) = Store.state.notes.firstOrNull { it.id == id }?.t ?: ""

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = C.sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 26.dp).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            T("Ranger mes notes", 22.sp, serif = true, weight = FontWeight(500))
            val r = res
            if (r == null) {
                Row(Modifier.padding(vertical = 30.dp), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(22.dp), color = C.acc, strokeWidth = 2.5.dp); Spacer(Modifier.width(12.dp)); T("Analyse de tes ${Store.state.notes.size} notes…", 15.sp, C.muted) }
            } else {
                Box(Modifier.padding(top = 8.dp).clip(CircleShape).background(C.soft).padding(horizontal = 10.dp, vertical = 5.dp)) { T(if (r.byAi) "✦ Suggestions de Claude" else "✦ Suggestions automatiques", 12.sp, C.muted, FontWeight(700)) }
                if (r.moves.isEmpty() && r.tags.isEmpty() && r.merges.isEmpty()) T("Tout est déjà bien rangé.", 15.sp, C.muted, modifier = Modifier.padding(vertical = 24.dp))
                @Composable fun Line(on: Boolean, toggle: () -> Unit, a: String, b: String) {
                    Row(Modifier.fillMaxWidth().tap(toggle).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(on, { toggle() }, colors = CheckboxDefaults.colors(checkedColor = C.acc))
                        Column(Modifier.weight(1f)) { T(a, 15.sp, weight = FontWeight(600), maxLines = 2); T(b, 13.sp, C.muted, maxLines = 2) }
                    }
                }
                r.moves.forEachIndexed { i, m -> Line(i in mv, { if (i in mv) mv.remove(i) else mv.add(i) }, "Ranger « ${title(m.id)} »", "→ ${m.folder} · ${m.why}") }
                r.merges.forEachIndexed { i, m -> Line(i in mg, { if (i in mg) mg.remove(i) else mg.add(i) }, "Fusionner « ${title(m.a)} » et « ${title(m.b)} »", m.why) }
                r.tags.forEachIndexed { i, t -> Line(i in tg, { if (i in tg) tg.remove(i) else tg.add(i) }, "Étiqueter « ${title(t.id)} »", t.tags.joinToString("  ") { "#$it" }) }
                if (r.moves.isNotEmpty() || r.tags.isNotEmpty() || r.merges.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Btn("Appliquer la sélection", C.acc, Color.White, Modifier.fillMaxWidth().height(50.dp)) {
                        val n = Store.applyOrganize(r, mv.toSet(), tg.toSet(), mg.toSet())
                        Toast.makeText(ctx, "$n changement${if (n > 1) "s" else ""} appliqué${if (n > 1) "s" else ""}", Toast.LENGTH_SHORT).show(); onDismiss()
                    }
                }
            }
        }
    }
}
