package com.anto.dynamic

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private val BG = Color(0xFFF4EFE7); private val INK = Color(0xFF1C1A17); private val MUTED = Color(0xFF8A8378)
private val LINE = Color(0xFFE4DCCF); private val SHEET = Color(0xFFFAF7F1); private val ACC = Color(0xFFC8502C)
private val GOLD = Color(0xFFE9B872); private val NIGHT = Color(0xFF15120E)

class MainActivity : ComponentActivity() {
    private var refresh by mutableIntStateOf(0)
    private val calendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Isl.load(this)
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh++ })
        setContent { refresh.let { Screen(it) } }
    }

    private fun accessibilityOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(':').any { ComponentName.unflattenFromString(it)?.packageName == packageName }
    }
    private fun notifOn() = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
    private fun calendarOn() = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    private fun batteryOn() = (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)

    private fun open(i: Intent) = try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }

    @SuppressLint("BatteryLife")
    @Composable
    private fun Screen(@Suppress("UNUSED_PARAMETER") r: Int) {
        val steps = listOf(
            Step("1", "Paramètres restreints", "Samsung bloque l’accessibilité pour les applis installées hors Play Store. Ouvre « Infos sur l’appli », touche ⋮ en haut à droite, puis « Autoriser les paramètres restreints ». Si tu ne vois pas ⋮, passe à l’étape 2.", accessibilityOn(), "Infos sur l’appli") {
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            },
            Step("2", "Accessibilité", "Active « Dynamic » dans Accessibilité → Applis installées. C’est ce qui permet d’afficher l’île au-dessus de la barre d’état. Dynamic ne lit pas tes écrans.", accessibilityOn(), "Ouvrir l’accessibilité") {
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            Step("3", "Accès aux notifications", "Pour la musique (pochette, lecture, piste suivante) et les messages qui s’affichent dans l’île.", notifOn(), "Autoriser") {
                open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            Step("4", "Agenda", "Pour afficher ton prochain événement, 15 minutes avant.", calendarOn(), "Autoriser") { calendar.launch(Manifest.permission.READ_CALENDAR) },
            Step("5", "Batterie", "Pour que Samsung ne ferme pas l’île au bout de quelques heures.", batteryOn(), "Ne pas optimiser") {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            },
        )
        val done = steps.count { it.ok }

        Column(Modifier.fillMaxSize().background(BG).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(22.dp))
            Text(if (done == steps.size) "TOUT EST PRÊT" else "$done / ${steps.size} ÉTAPES", color = MUTED, fontSize = 12.sp, fontWeight = FontWeight(600), letterSpacing = 1.2.sp)
            Text(buildAnnotatedString { append("Ton île\n"); withStyle(SpanStyle(color = ACC, fontStyle = FontStyle.Italic)) { append("Dynamic") }; append(".") },
                fontFamily = FontFamily.Serif, fontSize = 42.sp, lineHeight = 44.sp, color = INK, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))

            // aperçu
            Box(Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(30.dp)).background(NIGHT), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.padding(top = 16.dp)) { Island(onTap = { if (Isl.toast == null) Isl.expanded = !Isl.expanded else Isl.toast = null }, onLong = {}) }
                Text(if (Isl.serviceOn) "L’île est active en haut de ton écran" else "Aperçu · active l’accessibilité pour l’afficher partout", color = Color(0xFFA39A8C), fontSize = 13.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("Tester une notification", INK, BG) { Isl.toast = ToastInfo(ToastInfo.Kind.TEST, "Dynamic", "Voilà à quoi ressemble une notification.", null, ACC, null) }
                Pill("Ouvrir / fermer", SHEET, INK) { Isl.toast = null; Isl.expanded = !Isl.expanded }
            }

            Section("Configuration")
            steps.forEach { StepCard(it) }

            Section("Ce que l’île affiche")
            Toggle("Musique", "Pochette, barres animées, contrôles", Isl.showMedia) { Isl.showMedia = it; Isl.save(this@MainActivity) }
            Toggle("Notifications", "Messages des autres applis, 4 secondes", Isl.showNotif) { Isl.showNotif = it; Isl.save(this@MainActivity) }
            Toggle("Charge", "Animation quand tu branches le téléphone", Isl.showCharge) { Isl.showCharge = it; Isl.save(this@MainActivity) }
            Toggle("Agenda", "15 minutes avant un événement", Isl.showAgenda) { Isl.showAgenda = it; Isl.save(this@MainActivity) }

            Section("Position et taille")
            Text("Cale l’île autour de ta caméra. Les changements s’appliquent en direct.", color = MUTED, fontSize = 14.sp)
            Slide("Gauche ↔ droite", Isl.offX, -120f..120f) { Isl.offX = it; Isl.save(this@MainActivity) }
            Slide("Haut ↕ bas", Isl.offY, -20f..60f) { Isl.offY = it; Isl.save(this@MainActivity) }
            Slide("Largeur", Isl.idleW, 40f..200f) { Isl.idleW = it; Isl.save(this@MainActivity) }
            Slide("Hauteur", Isl.idleH, 20f..48f) { Isl.idleH = it; Isl.save(this@MainActivity) }
            Spacer(Modifier.height(8.dp))
            Pill("Réinitialiser", SHEET, INK) { Isl.offX = 0f; Isl.offY = 0f; Isl.idleW = 96f; Isl.idleH = 32f; Isl.save(this@MainActivity) }
            Spacer(Modifier.height(40.dp))
        }
    }
}

private data class Step(val n: String, val title: String, val desc: String, val ok: Boolean, val action: String, val run: () -> Unit)

@Composable
private fun Section(t: String) = Column(Modifier.padding(top = 28.dp, bottom = 10.dp)) {
    Text(t, fontFamily = FontFamily.Serif, fontSize = 22.sp, color = INK)
    Spacer(Modifier.height(8.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(LINE))
}

@Composable
private fun Pill(label: String, bg: Color, fg: Color, onClick: () -> Unit) =
    Box(Modifier.height(40.dp).clip(CircleShape).background(bg).border(1.dp, LINE, CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight(600))
    }

@Composable
private fun StepCard(s: Step) = Row(Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SHEET).border(1.dp, LINE, RoundedCornerShape(20.dp)).padding(16.dp)) {
    Box(Modifier.size(30.dp).clip(CircleShape).background(if (s.ok) Color(0xFF30D158) else INK), contentAlignment = Alignment.Center) {
        if (s.ok) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) else Text(s.n, color = GOLD, fontWeight = FontWeight(700))
    }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
        Text(s.title, color = INK, fontSize = 16.sp, fontWeight = FontWeight(700))
        Text(s.desc, color = MUTED, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
        if (!s.ok) Pill(s.action, ACC, Color.White, s.run) else Text("Activé", color = Color(0xFF248A3D), fontSize = 13.sp, fontWeight = FontWeight(700))
    }
}

@Composable
private fun Toggle(t: String, d: String, v: Boolean, on: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(t, color = INK, fontSize = 16.sp, fontWeight = FontWeight(600)); Text(d, color = MUTED, fontSize = 13.sp) }
    Switch(v, on, colors = SwitchDefaults.colors(checkedTrackColor = ACC, checkedThumbColor = Color.White))
}

@Composable
private fun Slide(t: String, v: Float, range: ClosedFloatingPointRange<Float>, on: (Float) -> Unit) = Column(Modifier.padding(top = 10.dp)) {
    Row { Text(t, color = INK, fontSize = 15.sp, fontWeight = FontWeight(600), modifier = Modifier.weight(1f)); Text("${v.toInt()} dp", color = MUTED, fontSize = 13.sp) }
    Slider(v, on, valueRange = range, colors = SliderDefaults.colors(thumbColor = ACC, activeTrackColor = ACC, inactiveTrackColor = LINE))
}
