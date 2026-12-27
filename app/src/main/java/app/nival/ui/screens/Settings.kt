package app.nival.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import app.nival.assist.Relay
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Quality
import app.nival.data.UserPreferences
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.kit.Field
import app.nival.ui.kit.Gap
import app.nival.ui.kit.HoldButton
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Line
import app.nival.ui.kit.Note
import app.nival.ui.kit.Rule
import app.nival.ui.kit.Section
import app.nival.ui.kit.Segments
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.TimeWheel
import app.nival.ui.kit.Txt
import app.nival.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun SettingsSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val p = d.profile; var name by remember { mutableStateOf(p.name) }; val ask = LocalAsk.current
    Head("Réglages"); Field(name, "Prénom", hint = "Facultatif") { name = it.take(24); m.profile { p -> p.copy(name = it.take(24).trim()) } }; Gap(10.dp)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Txt("Âge", T.Body, modifier = Modifier.weight(1f)); Stepper("${p.age}", "ans", "l’âge", Modifier.width(186.dp), 54.dp, { m.profile { p -> p.copy(age = (p.age - 1).coerceAtLeast(8)) } }) { m.profile { p -> p.copy(age = (p.age + 1).coerceAtMost(99)) } } }
    Note("Il sert seulement à choisir les bons repères de sommeil.", Modifier.padding(top = 4.dp))

    Section("Sensations")
    Switch("Vibrations", prefs.haptics, icon = Ic.Bell) { v -> m.set { it.copy(haptics = v) } }; Rule()
    Switch("Animations réduites", prefs.reduceMotion, "Fondus courts, décor immobile", Ic.Leaf) { v -> m.set { it.copy(reduceMotion = v) } }; Rule()
    Switch("Démarrer d’un appui", prefs.tapToStart, "Remplace le geste « glisser pour démarrer »", Ic.Arrow) { v -> m.set { it.copy(tapToStart = v) } }; Rule()
    Switch("Écran allumé en séance", prefs.keepScreenOn, icon = Ic.Sun) { v -> m.set { it.copy(keepScreenOn = v) } }
    Gap(8.dp); Txt("Qualité visuelle", T.Body); Gap(8.dp); Segments(listOf("Auto", "Élevée", "Économie"), prefs.quality.ordinal) { i -> m.set { it.copy(quality = Quality.entries[i]) } }
    Note(if (prefs.quality == Quality.AUTO && m.heavy) "Le verre est allégé en ce moment : ce téléphone affichait les images en retard." else "Auto allège le verre en économie de batterie, ou si les images prennent du retard.", Modifier.padding(top = 8.dp))
    Note("Auto passe en économie quand Android active l’économiseur de batterie.", Modifier.padding(top = 6.dp))

    Section("Repère de sport"); Stepper(if (p.weekMinutesGoal == 0) "Aucun" else "${p.weekMinutesGoal}", if (p.weekMinutesGoal == 0) "" else "min par semaine", "le repère", Modifier.fillMaxWidth(), 60.dp, { m.profile { p -> p.copy(weekMinutesGoal = (p.weekMinutesGoal - 30).coerceAtLeast(0)) } }) { m.profile { p -> p.copy(weekMinutesGoal = (p.weekMinutesGoal + 30).coerceAtMost(840)) } }
    Note("L’OMS recommande aux 5 à 17 ans une moyenne de 60 minutes par jour d’activité modérée à soutenue, trajets et jeux compris.", Modifier.padding(top = 6.dp))
    d.reminders.firstOrNull { it.id == "sport" }?.let { r ->
        Section("Rappel de séance"); Switch("Séance prévue", r.enabled, "À ${F.clock(r.minute)}, les jours choisis", Ic.Bell) { on -> if (on) ask(listOf(Manifest.permission.POST_NOTIFICATIONS)) { g -> if (g.values.all { it }) m.reminder(r.id) { r -> r.copy(enabled = true) } else m.say("Sans notifications, le rappel ne peut pas s’afficher.") } else m.reminder(r.id) { r -> r.copy(enabled = false) } }
        if (r.enabled) { Row(verticalAlignment = Alignment.CenterVertically) { Txt("Heure", T.Body, modifier = Modifier.weight(1f)); TimeWheel(r.minute, "Rappel de séance", step = 15) { v -> m.reminder(r.id) { r -> r.copy(minute = v) } } }
            Row(Modifier.fillMaxWidth(), androidx.compose.foundation.layout.Arrangement.SpaceBetween) { "LMMJVSD".forEachIndexed { i, c -> app.nival.ui.kit.Chip(c.toString(), r.days shr i and 1 == 1) { m.reminder(r.id) { r -> r.copy(days = r.days xor (1 shl i)) } } } } }
    }
    Section("Le reste")
    Line("Mes horaires de sommeil", icon = Ic.Moon, chevron = true, onClick = { m.open(Sheet.SleepGoal) }); Rule(); Line("Eau, récipients et rappels", icon = Ic.Drop, chevron = true, onClick = { m.open(Sheet.Vessels) }); Rule(); Line("Mes sports", icon = Ic.Run, chevron = true, onClick = { m.open(Sheet.Sports) }); Rule()
    Line("Données et confidentialité", icon = Ic.Shield, detail = "Sauvegarde, Health Connect, autorisations, assistant", chevron = true, onClick = { m.open(Sheet.Privacy) })
    val c = LocalContext.current; Note("NIVAL ${remember { runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull() ?: "" }}", Modifier.padding(top = 18.dp))
}

@Composable
fun PrivacySheet(m: Model, d: Everything, prefs: UserPreferences) {
    val c = LocalContext.current; val stamp = remember { LocalDate.now().toString() }; val health = m.app.health; var linked by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var url by remember { mutableStateOf(prefs.relayUrl) }
    LaunchedEffect(Unit) { linked = health.granted() }
    suspend fun write(u: Uri, text: suspend () -> String) = runCatching { val s = text(); withContext(Dispatchers.IO) { c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(s.toByteArray()) } } }.fold({ m.haptics.confirm(); m.say("Fichier enregistré") }, { m.haptics.error(); m.say("Impossible d’écrire ce fichier.") })
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u -> if (u != null) m.go { write(u) { m.app.backup.json() } } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u -> if (u != null) m.go { write(u) { m.app.backup.csv() } } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) m.go {
        runCatching { val t = withContext(Dispatchers.IO) { c.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() } }; m.app.backup.merge(t) }
            .fold({ r -> m.haptics.confirm(); m.say("${r.added} éléments ajoutés, ${r.skipped} déjà présents") }, { e -> m.haptics.error(); m.say(if (e is IllegalArgumentException && e !is kotlinx.serialization.SerializationException) e.message ?: "Fichier refusé" else "Ce fichier n’est pas une sauvegarde NIVAL.") })
    } }
    fun import() { busy = true; m.go { runCatching { health.pull(m.repo) }.fold({ r -> m.say("${r.added} éléments importés, ${r.skipped} ignorés (déjà notés)") }, { m.say("Health Connect n’a pas répondu.") }); busy = false } }
    val consent = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { got -> linked = got.isNotEmpty(); if (got.isNotEmpty()) import() else m.say("Aucun accès donné. Rien n’a été lu.") }

    Head("Mes données", "Tout reste sur ce téléphone. NIVAL n’a ni compte, ni serveur, ni mesure d’audience.")
    Line("Sauvegarder tout", icon = Ic.Share, detail = "Fichier JSON, à garder où tu veux", onClick = { json.launch("nival-$stamp.json") }); Rule()
    Line("Exporter en tableau", icon = Ic.Bars, detail = "CSV pour Excel ou Sheets", onClick = { csv.launch("nival-$stamp.csv") }); Rule()
    Line("Restaurer ou fusionner", icon = Ic.Import, detail = "Les doublons sont écartés, rien n’est écrasé", onClick = { pick.launch(arrayOf("application/json", "text/*", "application/octet-stream")) })

    Section("Health Connect")
    if (!health.available) Note("Absent ou à mettre à jour sur ce téléphone. Il permet de lire le sommeil et les séances d’une montre ou de Samsung Health.")
    else Line(if (linked) "Importer maintenant" else "Relier Health Connect", icon = Ic.Heart, detail = if (busy) "Lecture en cours…" else if (linked) "Sommeil et séances des 30 derniers jours, en lecture seule" else "Lecture seule, après ton accord", onClick = { if (busy) Unit else if (linked) import() else consent.launch(health.permissions) })

    Section("Autorisations")
    fun has(x: String) = ContextCompat.checkSelfPermission(c, x) == android.content.pm.PackageManager.PERMISSION_GRANTED
    Line("Position", icon = Ic.Pin, detail = "Pendant une séance avec GPS, jamais en dehors", value = if (has(Manifest.permission.ACCESS_FINE_LOCATION)) "Oui" else "Non"); Rule()
    Line("Notifications", icon = Ic.Bell, detail = "Fin de repos et rappels choisis", value = if (android.os.Build.VERSION.SDK_INT < 33 || has(Manifest.permission.POST_NOTIFICATIONS)) "Oui" else "Non"); Rule()
    Line("Micro", icon = Ic.Mic, detail = "Seulement quand tu touches le micro de l’assistant", value = if (has(Manifest.permission.RECORD_AUDIO)) "Oui" else "Non"); Rule()
    Line("Changer dans Android", icon = Ic.Tune, chevron = true, onClick = { c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))) })

    Section("Assistant")
    Note("L’assistant fonctionne sans Internet, avec des commandes reconnues sur le téléphone. Une vraie IA demande un relais : un petit serveur à toi qui garde la clé. Aucune clé n’est stockée ici.")
    Gap(10.dp); Field(url, "Adresse du relais (facultatif)", hint = "https://", error = if (url.isNotBlank() && !Relay.valid(url)) "L’adresse doit commencer par https://" else null) { u -> url = u.trim(); if (u.isBlank() || Relay.valid(u.trim())) m.set { it.copy(relayUrl = u.trim()) } }
    if (Relay.valid(prefs.relayUrl)) { Note("Ce que le relais peut recevoir, sous forme de moyennes sur 30 jours :", Modifier.padding(top = 10.dp)); Switch("Sport", prefs.aiSport) { v -> m.set { it.copy(aiSport = v) } }; Switch("Sommeil", prefs.aiSleep) { v -> m.set { it.copy(aiSleep = v) } }; Switch("Eau", prefs.aiWater) { v -> m.set { it.copy(aiWater = v) } } }

    Section("Tout effacer"); Note("Supprime séances, nuits, eau et réglages de ce téléphone. Fais d’abord une sauvegarde si tu veux les retrouver."); Gap(12.dp)
    HoldButton("Maintenir pour tout effacer", millis = 1800, icon = Ic.Trash) { m.go { m.engine.discard(); m.repo.wipe(); m.app.prefs.update { UserPreferences() }; m.sheets.clear(); m.tab = 0; app.nival.widget.refreshWidgets(m.app) } }
}
