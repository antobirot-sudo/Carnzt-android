package com.anto.fiches

import android.Manifest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File

sealed class Scr { data object Home : Scr(); data class Deck(val id: String) : Scr(); data class Review(val deck: String?) : Scr() }
enum class Dlg { None, NewDeck, AddCard, Paste, Photo, Settings }

object Launch { var review by mutableIntStateOf(0) }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.load(this)
        Reminder.schedule(this)
        if (intent?.getBooleanExtra("review", false) == true) Launch.review++
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = K.blue)) { App() } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("review", false)) Launch.review++
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    var scr by remember { mutableStateOf<Scr>(Scr.Home) }
    var dlg by remember { mutableStateOf(Dlg.None) }
    var targetDeck by remember { mutableStateOf(Store.decks.firstOrNull()?.id ?: "") }
    var pastePrefill by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Launch.review) { if (Launch.review > 0 && Store.due().isNotEmpty()) scr = Scr.Review(null) }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) { if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }

    val photoUri = remember {
        val dir = File(ctx.cacheDir, "photos").apply { mkdirs() }
        FileProvider.getUriForFile(ctx, ctx.packageName + ".files", File(dir, "page.jpg"))
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (!ok) return@rememberLauncherForActivityResult
        if (Claude.enabled(ctx)) {
            busy = true
            scope.launch {
                runCatching { Claude.cardsFromPhoto(ctx, photoUri) }
                    .onSuccess { list -> busy = false; pastePrefill = list.joinToString("\n") { "${it.first} :: ${it.second}" }; dlg = Dlg.Paste }
                    .onFailure { e -> busy = false; Toast.makeText(ctx, e.message ?: "Erreur", Toast.LENGTH_LONG).show() }
            }
        } else {
            Claude.share(ctx, photoUri)
            Toast.makeText(ctx, "Consigne copiée. Colle la réponse de Claude dans « Coller ».", Toast.LENGTH_LONG).show()
            pastePrefill = ""; dlg = Dlg.Paste
        }
    }

    when (val s = scr) {
        is Scr.Home -> Home(
            onReview = { scr = Scr.Review(null) }, onDeck = { scr = Scr.Deck(it) },
            onAction = { a -> if (Store.decks.none { it.id == targetDeck }) targetDeck = Store.decks.firstOrNull()?.id ?: ""; if (a == Dlg.Photo && Store.decks.isNotEmpty()) dlg = Dlg.Photo else if (a != Dlg.Photo) { pastePrefill = ""; dlg = a } else dlg = Dlg.NewDeck }
        )
        is Scr.Deck -> { BackHandler { scr = Scr.Home }; DeckScreen(s.id, onBack = { scr = Scr.Home }, onReview = { scr = Scr.Review(s.id) }, onAdd = { targetDeck = s.id; dlg = Dlg.AddCard }, onPaste = { targetDeck = s.id; pastePrefill = ""; dlg = Dlg.Paste }) }
        is Scr.Review -> { BackHandler { scr = Scr.Home }; ReviewScreen(s.deck) { scr = Scr.Home } }
    }

    when (dlg) {
        Dlg.NewDeck -> TextDialog("Nouveau paquet", "Nom (ex. SVT · Génétique)", "Créer", onDismiss = { dlg = Dlg.None }) { name -> targetDeck = Store.addDeck(name); dlg = Dlg.None }
        Dlg.AddCard -> AddCardDialog(targetDeck, onDeck = { targetDeck = it }, onDismiss = { dlg = Dlg.None })
        Dlg.Paste -> PasteDialog(targetDeck, pastePrefill, onDeck = { targetDeck = it }, onDismiss = { dlg = Dlg.None })
        Dlg.Photo -> Sheet("Photo → fiches", onDismiss = { dlg = Dlg.None }) {
            Ui(if (Claude.enabled(ctx)) "Prends une page de cours en photo : Claude en tire les fiches tout seul." else "Prends une page en photo : elle part dans l’appli Claude avec la consigne. Copie sa réponse, puis colle-la ici.", 15)
            Ui("Paquet", 12, K.muted, w = 800, modifier = Modifier.padding(top = 14.dp))
            DeckChips(targetDeck) { targetDeck = it }
            Spacer(Modifier.height(16.dp))
            Pill("Prendre la photo", K.blue, Color.White, Modifier.fillMaxWidth()) { dlg = Dlg.None; camera.launch(photoUri) }
        }
        Dlg.Settings -> SettingsDialog { dlg = Dlg.None }
        Dlg.None -> {}
    }

    if (busy) Dialog(onDismissRequest = {}) {
        Column(Modifier.sketch(Color.White, 24.dp).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = K.blue)
            Hand("Claude lit ta page…", 28, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun Home(onReview: () -> Unit, onDeck: (String) -> Unit, onAction: (Dlg) -> Unit) {
    val due = Store.due().size
    val streak = Store.shownStreak()
    LazyColumn(Modifier.fillMaxSize().paper(), contentPadding = WindowInsets.systemBars.asPaddingValues()) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 44.dp, end = 16.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Ui("FICHES", 11, K.blue, w = 800)
                    Hand("Mes révisions", 44)
                }
                Box(Modifier.graphicsLayer { rotationZ = 4f }.sketch(K.yellow, 16.dp).padding(horizontal = 12.dp, vertical = 6.dp)) { Ui("🔥 $streak", 16, w = 800) }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(42.dp).sketch(Color.White, 21.dp).clickable { onAction(Dlg.Settings) }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Settings, "Réglages", tint = K.ink) }
            }
        }
        item {
            Column(Modifier.padding(start = 44.dp, end = 16.dp, top = 18.dp).fillMaxWidth().graphicsLayer { rotationZ = -1f }
                .sketch(if (due > 0) K.blue else K.mint, 24.dp).padding(20.dp)) {
                val fg = if (due > 0) Color.White else K.ink
                Ui(if (due > 0) "AUJOURD’HUI" else "BRAVO", 11, fg.copy(alpha = .8f), w = 800)
                Hand(if (due > 0) "$due carte${if (due > 1) "s" else ""} à revoir" else "Tout est à jour", 40, fg)
                Ui(if (due > 0) "Environ ${(due * 8 / 60).coerceAtLeast(1)} min. ${if (streak > 0 && !Store.doneToday()) "Garde ta série de $streak jours." else ""}" else "Reviens demain, ou ajoute des cartes.", 14, fg.copy(alpha = .85f), w = 700)
                if (due > 0) { Spacer(Modifier.height(14.dp)); Pill("Réviser", Color.White, K.ink) { onReview() } }
            }
        }
        item {
            Row(Modifier.padding(start = 44.dp, top = 18.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("📷 Photo → fiches", K.pink) { onAction(Dlg.Photo) }
                Pill("+ Carte", Color.White) { onAction(Dlg.AddCard) }
                Pill("Coller", Color.White) { onAction(Dlg.Paste) }
                Pill("+ Paquet", Color.White) { onAction(Dlg.NewDeck) }
                Spacer(Modifier.width(8.dp))
            }
        }
        item { Hand("Paquets", 32, modifier = Modifier.padding(start = 44.dp, top = 22.dp, bottom = 4.dp)) }
        items(Store.decks, key = { it.id }) { d ->
            val n = Store.cards.count { it.deck == d.id }; val dd = Store.due(d.id).size
            val bg = Color(d.color); val fg = if (d.color == DECK_COLORS[0] || d.color == DECK_COLORS[4]) Color.White else K.ink
            Column(Modifier.padding(start = 44.dp, end = 16.dp, top = 10.dp).fillMaxWidth().graphicsLayer { rotationZ = if (Store.decks.indexOf(d) % 2 == 0) .8f else -.8f }
                .sketch(bg, 20.dp).clickable { onDeck(d.id) }.padding(16.dp)) {
                Hand(d.name, 30, fg)
                Ui("$n carte${if (n > 1) "s" else ""} · ${if (dd > 0) "$dd à revoir" else "à jour"}", 13, fg.copy(alpha = .85f), w = 800)
            }
        }
        if (Store.decks.isEmpty()) item { Ui("Crée ton premier paquet avec « + Paquet ».", 15, K.muted, modifier = Modifier.padding(start = 44.dp, top = 12.dp)) }
        item { Spacer(Modifier.height(40.dp)) }
    }
}

@Composable
private fun DeckScreen(id: String, onBack: () -> Unit, onReview: () -> Unit, onAdd: () -> Unit, onPaste: () -> Unit) {
    val d = Store.deck(id) ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val list = Store.cards.filter { it.deck == id }
    var confirm by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().paper(), contentPadding = WindowInsets.systemBars.asPaddingValues()) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 40.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).sketch(Color.White, 21.dp).clickable { onBack() }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.ArrowBack, "Retour", tint = K.ink) }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(42.dp).sketch(Color.White, 21.dp).clickable { confirm = true }, contentAlignment = Alignment.Center) { Icon(Icons.Filled.Delete, "Supprimer le paquet", tint = K.ink) }
            }
            Hand(d.name, 40, modifier = Modifier.padding(start = 44.dp, end = 16.dp, top = 12.dp))
            Row(Modifier.padding(start = 44.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (Store.due(id).isNotEmpty()) Pill("Réviser", K.blue, Color.White) { onReview() }
                Pill("+ Carte", Color.White) { onAdd() }
                Pill("Coller", Color.White) { onPaste() }
            }
        }
        items(list, key = { it.id }) { c ->
            Row(Modifier.padding(start = 44.dp, end = 16.dp, top = 10.dp).fillMaxWidth().sketch(Color.White, 16.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Ui(c.q, 15, w = 800)
                    Ui(c.a, 14, K.muted, w = 500)
                    Ui(if (c.due <= Store.today()) "À revoir" else "Dans ${c.due - Store.today()} j", 11, if (c.due <= Store.today()) K.blue else K.muted, w = 800, modifier = Modifier.padding(top = 4.dp))
                }
                IconButton(onClick = { Store.deleteCard(c.id) }) { Icon(Icons.Filled.Delete, "Supprimer", tint = K.muted) }
            }
        }
        item { Spacer(Modifier.height(40.dp)) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        confirmButton = { TextButton({ confirm = false; Store.deleteDeck(id); onBack() }) { Text("Supprimer") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Annuler") } },
        title = { Text("Supprimer « ${d.name} » ?") }, text = { Text("Les ${list.size} cartes du paquet seront effacées.") })
}

@Composable
fun Sheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().sketch(K.paper, 26.dp).padding(20.dp)) {
            Hand(title, 34)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
fun DeckChips(sel: String, onSel: (String) -> Unit) {
    Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Store.decks.forEach { d ->
            val on = d.id == sel
            Box(Modifier.sketch(if (on) Color(d.color) else Color.White, 14.dp).clickable { onSel(d.id) }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Ui(d.name, 13, if (on && (d.color == DECK_COLORS[0] || d.color == DECK_COLORS[4])) Color.White else K.ink, w = 800)
            }
        }
    }
}

@Composable
private fun field(value: String, onChange: (String) -> Unit, label: String, lines: Int = 1) = OutlinedTextField(
    value, onChange, label = { Text(label) }, minLines = lines, maxLines = if (lines > 1) 10 else 3,
    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = K.blue, unfocusedBorderColor = K.ink.copy(alpha = .4f), focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
)

@Composable
private fun TextDialog(title: String, label: String, action: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    Sheet(title, onDismiss) {
        field(t, { t = it }, label)
        Spacer(Modifier.height(14.dp))
        Pill(action, K.blue, Color.White, Modifier.fillMaxWidth()) { onOk(t) }
    }
}

@Composable
private fun AddCardDialog(deck: String, onDeck: (String) -> Unit, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }; var a by remember { mutableStateOf("") }; var added by remember { mutableIntStateOf(0) }
    Sheet("Nouvelle carte", onDismiss) {
        DeckChips(deck, onDeck)
        field(q, { q = it }, "Question"); field(a, { a = it }, "Réponse")
        if (added > 0) Ui("$added carte${if (added > 1) "s" else ""} ajoutée${if (added > 1) "s" else ""}", 13, K.blue, w = 800, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Ajouter et suivante", K.blue, Color.White, Modifier.weight(1f)) { if (q.isNotBlank() && a.isNotBlank() && deck.isNotEmpty()) { Store.addCards(deck, listOf(q to a)); q = ""; a = ""; added++ } }
            Pill("Fini", Color.White) { onDismiss() }
        }
    }
}

@Composable
private fun PasteDialog(deck: String, prefill: String, onDeck: (String) -> Unit, onDismiss: () -> Unit) {
    var t by remember { mutableStateOf(prefill) }
    val parsed = Store.parse(t)
    Sheet("Coller des cartes", onDismiss) {
        Ui("Une carte par ligne : question :: réponse", 14, K.muted)
        DeckChips(deck, onDeck)
        field(t, { t = it }, "Colle ici", lines = 5)
        Ui(if (parsed.isEmpty()) "Aucune carte reconnue pour l’instant" else "${parsed.size} carte${if (parsed.size > 1) "s" else ""} prête${if (parsed.size > 1) "s" else ""}", 13, if (parsed.isEmpty()) K.muted else K.blue, w = 800, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(14.dp))
        Pill("Ajouter au paquet", if (parsed.isEmpty() || deck.isEmpty()) Color.White else K.blue, if (parsed.isEmpty() || deck.isEmpty()) K.muted else Color.White, Modifier.fillMaxWidth()) {
            if (parsed.isNotEmpty() && deck.isNotEmpty()) { Store.addCards(deck, parsed); onDismiss() }
        }
    }
}

@Composable
private fun SettingsDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var k by remember { mutableStateOf(Claude.key(ctx)) }
    Sheet("Réglages", onDismiss) {
        Ui("Clé API Claude (facultative). Avec une clé, « Photo → fiches » crée les cartes tout seul. Sans clé, la photo part dans l’appli Claude.", 14)
        field(k, { k = it.trim() }, "sk-ant-…")
        Ui("Rappel chaque jour vers 18 h 30 s’il reste des cartes.", 13, K.muted, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(14.dp))
        Pill("Enregistrer", K.blue, Color.White, Modifier.fillMaxWidth()) { Claude.setKey(ctx, k); onDismiss() }
    }
}

@Suppress("unused") private val keepUri: Uri? = null
@Suppress("unused") private val keepIcon = Icons.Filled.Add
