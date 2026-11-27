package com.anto.mur

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private val BG = Color(0xFF100D0A); private val CARD = Color(0xFF1B1713); private val LINE = Color(0xFF2B251F)
private val SAND = Color(0xFFF4EFE7); private val MUTED = Color(0xFF9C9387); private val GOLD = Color(0xFFE9B872); private val ORANGE = Color(0xFFFF9A62)

class MainActivity : ComponentActivity() {
    private var tick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Mur.load(this)
        lifecycle.addObserver(LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ })
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = GOLD)) { Screen(tick) } }
    }

    private fun open(i: Intent) = runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { startActivity(Intent(Settings.ACTION_SETTINGS)) }

    @SuppressLint("BatteryLife")
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Screen(@Suppress("UNUSED_PARAMETER") t: Int) {
        val ctx = this
        var preview by remember { mutableStateOf(false) }
        val acc = Mur.accessibilityOn(ctx)
        val usage = Mur.usageGranted(ctx)
        val battery = (getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        fun save() = Mur.save(ctx)

        Column(Modifier.fillMaxSize().background(BG).verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(24.dp))
            Text2(if (acc) "MUR ACTIF" else "MUR EN PAUSE", 12, if (acc) Color(0xFF7BD88F) else ORANGE, FontWeight.SemiBold, letter = 1.4f)
            Text2("Ton mur", 40, SAND, FontWeight.Bold, letter = -1.5f, modifier = Modifier.padding(top = 4.dp))
            Text2("Quand tu ouvres une appli freinée pendant tes heures de travail, tu tombes sur tes objectifs avant le fil.", 15, MUTED, FontWeight.Normal, line = 21, modifier = Modifier.padding(top = 6.dp))

            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(SAND).clickable { preview = true }, contentAlignment = Alignment.Center) {
                Text2("Voir mon mur", 16, Color(0xFF1C1A17), FontWeight.SemiBold)
            }

            Section("Configuration")
            Step("1", "Paramètres restreints", "Samsung bloque l’accessibilité des applis installées hors Play Store. Infos sur l’appli → ⋮ en haut à droite → « Autoriser les paramètres restreints ».", acc, "Infos sur l’appli") {
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
            Step("2", "Accessibilité", "Active « Mur » dans Accessibilité → Applis installées. Mur voit seulement quelle appli s’ouvre, jamais ce qu’il y a dedans.", acc, "Ouvrir") {
                open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            Step("3", "Temps d’écran (facultatif)", "Pour afficher combien de temps tu as passé sur ces applis aujourd’hui.", usage, "Autoriser") {
                open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }
            Step("4", "Batterie", "Pour que Samsung ne coupe pas Mur.", battery, "Ne pas optimiser") {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }

            Section("Tes objectifs")
            Text2("Summer 2K27 : ${Mur.daysToSummer()} jours avant le 21 juin 2027, calculé tout seul.", 14, MUTED, FontWeight.Normal, line = 20)
            Money("Mis de côté pour l’iPhone 18 Pro", Mur.iphoneSaved) { Mur.iphoneSaved = it; save() }
            Money("Prix visé pour l’iPhone", Mur.iphoneTarget) { Mur.iphoneTarget = it; save() }
            Money("Déjà remboursé (sur 3 500 €)", Mur.rembourse) { Mur.rembourse = it.coerceAtMost(Mur.DETTE); save() }

            Section("Heures de travail")
            Text2("Le mur s’allume de ${"%02d".format(Mur.startH)}:00 à ${"%02d".format(Mur.endH)}:00.", 15, SAND, FontWeight.Medium)
            RangeSlider(
                value = Mur.startH.toFloat()..Mur.endH.toFloat(),
                onValueChange = { r -> Mur.startH = r.start.toInt(); Mur.endH = r.endInclusive.toInt().coerceAtLeast(Mur.startH + 1) },
                onValueChangeFinished = { save() },
                valueRange = 0f..24f, steps = 23,
                colors = SliderDefaults.colors(thumbColor = GOLD, activeTrackColor = GOLD, inactiveTrackColor = LINE, activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent)
            )

            Section("Applis freinées")
            Mur.APPS.forEach { a ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text2(a.label, 16, SAND, FontWeight.Medium, modifier = Modifier.weight(1f))
                    Switch(a.id in Mur.blocked, { on -> Mur.blocked = if (on) Mur.blocked + a.id else Mur.blocked - a.id; save() },
                        colors = SwitchDefaults.colors(checkedTrackColor = GOLD, checkedThumbColor = BG, uncheckedTrackColor = LINE))
                }
            }
            Text2("Après 3 secondes d’appui, l’appli s’ouvre pour 10 minutes, puis le mur revient.", 13, MUTED, FontWeight.Normal, line = 19, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(48.dp))
        }

        if (preview) {
            BackHandler { preview = false }
            Wall("TikTok", Mur.minutesToday(ctx), onBack = { preview = false }, onOpen = { preview = false }, buzz = {})
        }
    }
}

@Composable
private fun Section(t: String) = Column(Modifier.padding(top = 30.dp, bottom = 10.dp)) {
    Text2(t, 22, SAND, FontWeight.Bold, letter = -.5f)
    Spacer(Modifier.height(8.dp)); Box(Modifier.fillMaxWidth().height(1.dp).background(LINE))
}

@Composable
private fun Step(n: String, title: String, desc: String, ok: Boolean, action: String, run: () -> Unit) {
    Row(Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CARD).border(1.dp, LINE, RoundedCornerShape(20.dp)).padding(16.dp)) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(if (ok) Color(0xFF2F8F4E) else Color(0xFF2B251F)), contentAlignment = Alignment.Center) {
            Text2(if (ok) "✓" else n, 14, if (ok) Color.White else GOLD, FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text2(title, 16, SAND, FontWeight.SemiBold)
            Text2(desc, 13, MUTED, FontWeight.Normal, line = 18, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
            if (!ok) Box(Modifier.height(38.dp).clip(CircleShape).background(GOLD).clickable { run() }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text2(action, 14, Color(0xFF1C1A17), FontWeight.SemiBold)
            } else Text2("C’est fait", 13, Color(0xFF7BD88F), FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Money(label: String, value: Float, onChange: (Float) -> Unit) {
    var txt by remember { mutableStateOf(if (value == 0f) "" else Math.round(value).toString()) }
    OutlinedTextField(
        value = txt,
        onValueChange = { s -> val c = s.filter { it.isDigit() }.take(6); txt = c; onChange(c.toFloatOrNull() ?: 0f) },
        label = { androidx.compose.material3.Text(label) },
        suffix = { androidx.compose.material3.Text("€") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GOLD, unfocusedBorderColor = LINE, focusedTextColor = SAND, unfocusedTextColor = SAND, focusedLabelColor = GOLD, unfocusedLabelColor = MUTED, cursorColor = GOLD)
    )
}
