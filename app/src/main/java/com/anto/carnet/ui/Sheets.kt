package com.anto.carnet.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskSheet(open: Boolean, task: Task?, defaultFolder: String, onDismiss: () -> Unit, onGone: () -> Unit, quick: Boolean = false) {
    val s = Store.state
    val view = androidx.compose.ui.platform.LocalView.current
    var title by remember { mutableStateOf(task?.t ?: "") }
    var folder by remember { mutableStateOf(task?.f ?: defaultFolder.ifBlank { s.folders.firstOrNull()?.n ?: "" }) }
    var due by remember { mutableStateOf(task?.due ?: today()) }
    var time by remember { mutableStateOf(task?.time ?: "") }
    var prio by remember { mutableIntStateOf(task?.p ?: 2) }
    // une heure seule ne change pas le jour choisi dans la bande : seul un jour écrit (« demain »…) l'emporte
    val parsed = remember(title) { parseTask(title, s.folders).let { p -> if (p.time != null && p.due == today() && "Aujourd’hui" !in p.hits) p.copy(due = null) else p } }
    var full by remember { mutableStateOf(!quick) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { if (quick) { kotlinx.coroutines.delay(250); runCatching { focus.requestFocus() } } }
    val timeOk = time.isBlank() || Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(time)

    fun save() {
        val p = parsed
        if (p.t.isBlank() || !timeOk) return
        val t = (task ?: Task(t = "", f = "")).copy(t = p.t, f = p.f ?: folder, due = p.due ?: due, time = p.time ?: time.let { if (it.length == 4) "0$it" else it }, p = p.p ?: prio)
        Store.upsertTask(t); onDismiss()
    }

    LiquidSheet(open, onDismiss, onGone) {
        Column {
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (task == null) "Nouvelle tâche" else "Modifier la tâche", 22.sp, serif = true, weight = FontWeight(500), modifier = Modifier.weight(1f))
                Box(Modifier.size(40.dp).press(onClick = onDismiss).clip(CircleShape).background(C.soft), contentAlignment = Alignment.Center) { CloseGlyph(C.ink, 12.dp) }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(C.soft).padding(14.dp)) {
                    Field(title, { title = it }, "Ex : exo 18 demain 17h ! #maths", Modifier.fillMaxWidth().focusRequester(focus), onDone = { save() })
                }
                if (!full) {
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(50.dp).clip(CircleShape).background(if (parsed.t.isNotBlank()) C.acc else C.soft).tap { save() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, "Valider", tint = if (parsed.t.isNotBlank()) Color.White else C.muted)
                    }
                }
            }
            if (parsed.hits.isNotEmpty()) T(parsed.hits.joinToString("  ·  "), 12.sp, C.acc, FontWeight(700), modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            if (!full) {
                T("${dueLabel(parsed.due ?: due)} · ${parsed.f ?: folder.ifBlank { "sans dossier" }}  —  Plus d’options", 13.sp, C.muted, FontWeight(600), modifier = Modifier.padding(top = 12.dp, start = 4.dp).tap { full = true })
                return@Column
            }
            Lbl("Dossier")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                s.folders.forEach { f -> Chip(f.n, folder == f.n, hex(f.c)) { folder = f.n } }
            }
            val ctx = LocalContext.current
            val shownDue = parsed.due ?: due
            Row(verticalAlignment = Alignment.CenterVertically) {
                Lbl("Quand")
                Spacer(Modifier.weight(1f))
                T(dueLabel(shownDue), 13.sp, C.acc, FontWeight(700), modifier = Modifier.padding(top = 10.dp, end = 4.dp))
            }
            DayStrip(shownDue, onPick = { due = it }, onCustom = {
                val d0 = runCatching { java.time.LocalDate.parse(due) }.getOrDefault(java.time.LocalDate.now())
                android.app.DatePickerDialog(ctx, { _, y, m, dd -> due = java.time.LocalDate.of(y, m + 1, dd).toString() }, d0.year, d0.monthValue - 1, d0.dayOfMonth)
                    .apply { datePicker.firstDayOfWeek = java.util.Calendar.MONDAY }.show()
            })
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.width(92.dp)) {
                    Lbl("Heure")
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.soft).border(1.dp, if (timeOk) Color.Transparent else C.acc, RoundedCornerShape(14.dp)).padding(14.dp)) {
                        Field(time, { time = it.filter { c -> c.isDigit() || c == ':' }.take(5) }, "17:30", Modifier.fillMaxWidth(), onDone = { save() })
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Lbl("Priorité")
                    Box(Modifier.clip(CircleShape).background(C.soft).padding(4.dp)) {
                        val names = listOf("Basse", "Normale", "Haute")
                        WormBar(3, prio - 1, { prio = it + 1 }, height = 42.dp, pill = if (prio == 3) C.acc else C.ink, spec = { _, _ -> WormSpec.Fast }, label = { "Priorité " + names[it] }) { i, on -> T(names[i], 14.sp, if (on) C.cream else C.ink, FontWeight(600), maxLines = 1) }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (task != null) {
                    HoldToConfirm({ Store.deleteTask(task.id); onDismiss(); Isle.say(Flash(FlashKind.INFO, "Tâche supprimée", task.t, "Annuler", 4200, onAction = { Store.upsertTask(task) })) }, { Isle.say(Flash(FlashKind.INFO, "Maintiens pour supprimer", ms = 1800)) }) { p ->
                        Ring(p(), C.acc, 50.dp, 3.dp, track = C.line)
                        Icon(Icons.Default.Delete, "Supprimer, maintenir pour confirmer", tint = C.acc)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Btn(if (task == null) "Ajouter" else "Enregistrer", C.acc, Color.White, Modifier.weight(1f).height(50.dp)) { save() }
            }
        }
    }
}

/** « Aujourd’hui », « Demain », sinon « mardi 9 décembre ». */
fun dueLabel(due: String): String {
    if (due.isBlank()) return "Sans date"
    val d = runCatching { java.time.LocalDate.parse(due) }.getOrNull() ?: return ""
    val n = java.time.LocalDate.now()
    return when (d) {
        n -> "Aujourd’hui"; n.plusDays(1) -> "Demain"; n.plusDays(2) -> "Après-demain"
        else -> cap1(weekday(d)) + " ${d.dayOfMonth} ${monthName(d)}" + if (d.year != n.year) " ${d.year}" else ""
    }
}

/** Les deux semaines à venir en pastilles (jour + numéro), puis « Autre date » (calendrier) et « Sans date ». */
@Composable
private fun DayStrip(due: String, onPick: (String) -> Unit, onCustom: () -> Unit) {
    val n = java.time.LocalDate.now()
    val days = (0..13).map { n.plusDays(it.toLong()) }
    val custom = due.isNotBlank() && days.none { it.toString() == due }
    val st = rememberScrollState()
    val spots = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    val cur = when { due.isBlank() -> 15; custom -> 14; else -> days.indexOfFirst { it.toString() == due } }
    val worm = remember { WormState() }
    val reduced = reducedMotion()
    val spot = spots[cur]
    LaunchedEffect(spot) { if (spot != null) worm.go(spot.left, spot.right, WormSpec.Fast, reduced) }
    fun Modifier.spot(i: Int) = this.onGloballyPositioned { val p = it.positionInParent(); val r = androidx.compose.ui.geometry.Rect(p, it.size.toSize()); if (spots[i] != r) spots[i] = r }
    Row(Modifier.horizontalScroll(st).drawBehind {
        if (worm.r > worm.l) { val h = size.height * worm.sy; drawRoundRect(C.ink, androidx.compose.ui.geometry.Offset(worm.l, (size.height - h) / 2), androidx.compose.ui.geometry.Size(worm.r - worm.l, h), androidx.compose.ui.geometry.CornerRadius(18.dp.toPx())) }
    }, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        days.forEachIndexed { i, d ->
            val on = i == cur
            val we = d.dayOfWeek.value >= 6
            val fg by animateColorAsState(if (on) C.cream else C.ink, Motion.standardSpec(), label = "dfg")
            val sub by animateColorAsState(if (on) C.cream.copy(alpha = 0.75f) else if (we) C.acc else C.muted, Motion.standardSpec(), label = "dsub")
            Column(Modifier.width(48.dp).height(66.dp).spot(i).press { onPick(d.toString()) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                T(when (i) { 0 -> "Auj."; 1 -> "Dem."; else -> cap1(weekdayShort(d)) }, 12.sp, sub, FontWeight(600), maxLines = 1)
                T("${d.dayOfMonth}", 20.sp, fg, FontWeight(500), serif = true, maxLines = 1)
                Box(Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape).background(if (d.dayOfMonth == 1 || i == 0) (if (on) C.gold else C.acc) else Color.Transparent))
            }
        }
        val cf by animateColorAsState(if (custom) C.cream else C.ink, Motion.standardSpec(), label = "cfg")
        Column(Modifier.height(66.dp).spot(14).press(onClick = onCustom).padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(Icons.Default.DateRange, null, tint = cf, modifier = Modifier.size(18.dp))
            T(if (custom) runCatching { val d = java.time.LocalDate.parse(due); "${d.dayOfMonth}/${d.monthValue}" }.getOrDefault("Autre") else "Autre", 12.sp, cf, FontWeight(600), maxLines = 1, modifier = Modifier.padding(top = 3.dp))
        }
        val nf by animateColorAsState(if (due.isBlank()) C.cream else C.ink, Motion.standardSpec(), label = "nfg")
        Column(Modifier.height(66.dp).spot(15).press { onPick("") }.padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            T("—", 18.sp, nf, FontWeight(500))
            T("Sans date", 12.sp, nf, FontWeight(600), maxLines = 1)
        }
    }
    // si la date choisie est loin dans la bande, on la fait défiler à l’écran
    LaunchedEffect(Unit) { val i = days.indexOfFirst { it.toString() == due }; if (i > 3) st.scrollTo((i - 2) * 160) }
}

@Composable
private fun Lbl(t: String) = Kicker(t, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 2.dp))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var paste by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = C.sheet) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding()) {
            T("Réglages", 22.sp, serif = true, weight = FontWeight(500))
            Lbl("Mode veille")
            T("Tourne le téléphone à l’horizontale : l’horloge s’affiche en plein écran. Maintiens le petit rond en haut à droite pour voir ta prochaine tâche et ton agenda.", 14.sp, C.muted, lineHeight = 20.sp)
            Lbl("Île Carnet")
            T("En haut à droite, le rond A devient une capsule quand un compteur tourne ou qu’une tâche arrive à l’heure. Touche-la pour l’ouvrir ; maintiens le A pour l’ouvrir à vide.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Btn("Tester un rappel dans 5 s", C.ink, C.cream) { Isle.demo(); onDismiss() }
            Lbl("Capsule au-dessus des autres applis")
            var over by remember { mutableStateOf(Overlay.enabled(ctx)) }
            var allowed by remember { mutableStateOf(android.provider.Settings.canDrawOverlays(ctx)) }
            LaunchedEffect(Unit) { while (true) { allowed = android.provider.Settings.canDrawOverlays(ctx); kotlinx.coroutines.delay(700) } }
            T("Quand tu quittes Carnet avec un minuteur ou un chronomètre en marche, une petite capsule reste visible. Touche-la pour les commandes, déplace-la, ou pousse-la contre un bord pour la réduire.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            if (over && !allowed) {
                Btn("Autoriser l’affichage par-dessus", C.acc, Color.White) { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName))) } }
                Spacer(Modifier.height(6.dp))
                T("Si l’interrupteur est grisé : infos de l’appli › ⋮ › Autoriser les paramètres restreints.", 13.sp, C.muted, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
            }
            Btn(if (over) (if (allowed) "Activée · toucher pour couper" else "Annuler") else "Activer la capsule flottante", if (over) C.soft else C.ink, if (over) C.ink else C.cream) { over = !over; Overlay.setEnabled(ctx, over) }
            Lbl("Agenda")
            if (Ui.calendarGranted) {
                T("Choisis les agendas affichés. Par défaut, seuls les tiens : les agendas partagés avec toi (famille, jours fériés…) sont masqués.", 14.sp, C.muted, lineHeight = 20.sp)
                Spacer(Modifier.height(8.dp))
                val cals = remember { Agenda.calendars(ctx) }
                var sel by remember { mutableStateOf(Agenda.chosen(ctx)) }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.soft)) {
                    cals.forEach { k ->
                        val on = k.id in sel
                        Row(Modifier.fillMaxWidth().tap {
                            sel = if (on) sel - k.id else sel + k.id
                            Agenda.setChosen(ctx, sel); Ui.agendaV++
                            Store.refreshWidgets()
                        }.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(k.color or (0xFF shl 24))))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                T(k.name, 15.sp, maxLines = 1)
                                T(if (Agenda.mine(k)) k.account else "Partagé · ${k.owner}", 12.sp, C.muted, maxLines = 1)
                            }
                            Box(Modifier.size(24.dp).clip(CircleShape).background(if (on) C.ink else Color.Transparent).border(1.5.dp, if (on) C.ink else C.muted, CircleShape), contentAlignment = Alignment.Center) {
                                if (on) T("✓", 13.sp, C.cream, FontWeight(700))
                            }
                        }
                    }
                    if (cals.isEmpty()) T("Aucun agenda trouvé sur le téléphone.", 14.sp, C.muted, modifier = Modifier.padding(14.dp))
                }
            }
            else Btn("Autoriser l’accès à l’agenda", C.ink, C.cream) { Ui.requestCalendar() }
            Lbl("Île du mode veille")
            T("En mode horizontal, l’île affiche ton minuteur et les messages reçus (Discord, WhatsApp, SMS…). Pour les messages, Android doit autoriser Carnet à lire les notifications. Rien n’est gardé ni envoyé ailleurs.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            if (NotifHub.enabled(ctx)) T("Messages sur l’île : activés.", 15.sp)
            else {
                // va directement sur l'interrupteur de Carnet (Android 11+), sinon sur la liste
                Btn("Activer les messages sur l’île", C.ink, C.cream) {
                    val cn = android.content.ComponentName(ctx, NotifListener::class.java).flattenToString()
                    runCatching { ctx.startActivity(android.content.Intent("android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS").putExtra("android.provider.extra.NOTIFICATION_LISTENER_COMPONENT_NAME", cn).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                }
                Spacer(Modifier.height(8.dp))
                T("Interrupteur grisé ? Débloque d’abord : ⋮ en haut à droite › Autoriser les paramètres restreints, puis reviens ici.", 12.sp, C.muted, lineHeight = 17.sp)
                Spacer(Modifier.height(6.dp))
                Btn("Débloquer (infos de l’appli)", C.soft, C.ink) {
                    runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            Lbl("Mac")
            var mcode by remember { mutableStateOf(MacLink.code(ctx)) }
            T(when (MacLink.status) {
                "ok" -> "Connecté à ${MacLink.macName.ifBlank { "ton Mac" }} : tâches, notes, musique, minuteur et chrono suivent sur l’ordinateur. Les messages restent sur le téléphone."
                "refuse" -> "Le Mac refuse ce code. Vérifie le code affiché sur le Mac (clic droit sur l’île › Lier le téléphone)."
                "cherche" -> "Recherche du Mac sur le Wi-Fi… Ouvre l’appli Carnet sur le Mac, sur le même réseau."
                else -> "Ouvre Carnet sur ton Mac, fais un clic droit sur la petite île › Lier le téléphone, et tape ici le code à 6 chiffres."
            }, 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.soft).padding(14.dp)) {
                Field(mcode, { mcode = it.filter { ch -> ch.isDigit() }.take(6) }, "Code du Mac (6 chiffres)", Modifier.fillMaxWidth(), onDone = { MacLink.setCode(ctx, mcode); MacLink.start(ctx); toast("Code enregistré") }, style = TextStyle(fontFamily = Sans, fontSize = 16.sp, color = C.ink, letterSpacing = 3.sp))
            }
            Spacer(Modifier.height(8.dp))
            Btn("Lier le Mac", C.ink, C.cream) { MacLink.setCode(ctx, mcode); MacLink.start(ctx); toast("Code enregistré") }
            Lbl("Claude (facultatif)")
            var key by remember { mutableStateOf(Ai.key(ctx)) }
            T(if (Ai.enabled(ctx)) "Clé enregistrée : Embellir, Ranger et « Modifier avec Claude » passent par Claude, directement dans l’appli." else "Sans clé, Embellir et Ranger fonctionnent en automatique, et « Claude » ouvre l’appli Claude. Avec une clé API (console.anthropic.com, payée à l’usage, séparée de ton abonnement), tout se fait ici.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.soft).padding(14.dp)) {
                Field(key, { key = it.trim() }, "sk-ant-…", Modifier.fillMaxWidth(), onDone = { Ai.setKey(ctx, key); toast(if (Ai.enabled(ctx)) "Clé enregistrée" else "Clé retirée") }, style = TextStyle(fontFamily = Sans, fontSize = 13.sp, color = C.ink))
            }
            Spacer(Modifier.height(8.dp))
            Btn("Enregistrer la clé", C.ink, C.cream) { Ai.setKey(ctx, key); toast(if (Ai.enabled(ctx)) "Clé enregistrée" else "Clé retirée") }
            Lbl("Widgets")
            T("Appui long sur l’écran d’accueil → Widgets → Carnet. Six modèles : Aujourd’hui, Prochaine tâche, Minuteur, Chronomètre, Notes et Focus.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf("Aujourd’hui" to com.anto.carnet.widget.MediumWidgetReceiver::class.java, "Prochaine tâche" to com.anto.carnet.widget.SmallWidgetReceiver::class.java, "Minuteur" to com.anto.carnet.widget.TimerWidgetReceiver::class.java,
                    "Chronomètre" to com.anto.carnet.widget.ChronoWidgetReceiver::class.java, "Notes" to com.anto.carnet.widget.NotesWidgetReceiver::class.java, "Focus" to com.anto.carnet.widget.FocusWidgetReceiver::class.java).forEach { (n, k) ->
                    Btn("+ $n", C.soft, C.ink) { if (!Ui.pinWidget(ctx, k)) toast("Ton écran d’accueil ne permet pas l’ajout direct : appui long › Widgets") }
                }
            }
            Lbl("Importer depuis Carnet (web)")
            T("Dans Carnet web : Réglages → Exporter. Colle le texte ici. Cela remplace les données actuelles.", 14.sp, C.muted, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().heightIn(min = 90.dp).clip(RoundedCornerShape(14.dp)).background(C.soft).padding(12.dp)) {
                Field(paste, { paste = it }, "Colle ici…", Modifier.fillMaxWidth(), style = TextStyle(fontFamily = Sans, fontSize = 12.sp, color = C.ink))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("Importer", C.acc, Color.White) {
                    if (Store.import(paste.trim())) { toast("Importé : ${Store.state.notes.size} notes, ${Store.state.tasks.size} tâches"); paste = "" } else toast("Texte non reconnu")
                }
                Btn("Copier mes données", C.bg, C.ink, border = androidx.compose.foundation.BorderStroke(1.dp, C.line)) {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Carnet", Store.state.toJson())); toast("Copié")
                }
            }
            Lbl("Version")
            var check by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            T("Carnet 1.0.${Updater.current(ctx)}" + if (check.isNotEmpty()) " · $check" else "", 15.sp)
            Spacer(Modifier.height(8.dp))
            Btn("Vérifier les mises à jour", C.bg, C.ink, border = androidx.compose.foundation.BorderStroke(1.dp, C.line)) {
                check = "vérification…"
                scope.launch {
                    val l = Updater.latest()
                    check = when { l == null -> "impossible de vérifier"; l > Updater.current(ctx) -> "nouvelle version 1.0.$l"; else -> "à jour" }
                    if (l != null && l > Updater.current(ctx)) Updater.download(ctx)
                }
            }
            Lbl("Données")
            Btn(if (confirmReset) "Touche encore pour confirmer" else "Repartir des exemples", C.bg, C.acc, border = androidx.compose.foundation.BorderStroke(1.dp, C.line)) {
                if (confirmReset) { Store.reset(); confirmReset = false; toast("Exemples restaurés") } else confirmReset = true
            }
        }
    }
}
