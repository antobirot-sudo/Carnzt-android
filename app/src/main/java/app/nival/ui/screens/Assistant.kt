package app.nival.ui.screens

import android.Manifest
import android.content.Intent
import android.graphics.RuntimeShader
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.nival.assist.Ask
import app.nival.assist.Brain
import app.nival.assist.Relay
import app.nival.assist.Reply
import app.nival.data.Everything
import app.nival.data.UserPreferences
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.kit.Field
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Note
import app.nival.ui.kit.Round
import app.nival.ui.kit.Shaders
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Txt
import app.nival.ui.kit.ambientTime
import app.nival.ui.kit.pane
import app.nival.ui.kit.shadersAvailable
import app.nival.ui.kit.tap
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlinx.coroutines.launch

/** Sphère de verre vivante. [level] suit la voix quand le micro écoute. */
@Composable
fun OrbSphere(modifier: Modifier, level: Float = 0f, awake: Boolean = false) {
    val motion = LocalMotion.current; val time = ambientTime(motion.ambient, if (awake) 30 else 20); val l by animateFloatAsState(level, spring(.6f, 300f), label = "voix"); val shader = remember { if (shadersAvailable) RuntimeShader(Shaders.ORB) else null }; val brush = remember(shader) { shader?.let { ShaderBrush(it) } }
    Spacer(modifier.drawBehind {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(Color(0x3D5A1030), Color.Transparent), center + Offset(0f, r * .22f), r * 1.18f), r * 1.18f, center + Offset(0f, r * .22f))
        if (shader != null && brush != null && Build.VERSION.SDK_INT >= 33) { shader.setFloatUniform("size", size.width, size.height); shader.setFloatUniform("time", time.value + 3f); shader.setFloatUniform("level", l.coerceIn(0f, 1f)); shader.setFloatUniform("px", density); drawRect(brush) }
        else { drawCircle(Brush.linearGradient(listOf(Color(0xFFE2EAF6), Color(0xFFE9B4BC), Color(0xFF8A1238)))); drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center - Offset(r * .3f, r * .4f), r * .5f), r * .5f, center - Offset(r * .3f, r * .4f)) }
    })
}

@Composable
fun Orb(modifier: Modifier, onClick: () -> Unit) { Box(modifier.testTag("assistant").tap("Assistant", depth = .1f, onClick = onClick), Alignment.Center) { OrbSphere(Modifier.fillMaxSize(.72f)) } }

private class Turn(val mine: Boolean, val text: String, val reply: Reply? = null) { var open by mutableStateOf(reply?.undo != null) }

@Composable
fun AssistantSheet(m: Model, d: Everything, prefs: UserPreferences) {
    val tone = LocalTone.current; val brain = remember { Brain(m) }; val turns = remember { mutableStateListOf<Turn>() }; var text by remember { mutableStateOf("") }; var level by remember { mutableFloatStateOf(0f) }; var listening by remember { mutableStateOf(false) }; var busy by remember { mutableStateOf(false) }; var offer by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current; val ask = LocalAsk.current; val linked = Relay.valid(prefs.relayUrl)

    fun send(q: String) {
        val s = q.trim(); if (s.isEmpty() || busy) return; text = ""; offer = null; turns += Turn(true, s)
        m.go { val a = brain.read(s); val r = brain.answer(a); turns += Turn(false, r.text, r); m.haptics.select(); if (a is Ask.Unknown && linked) offer = s; app.nival.widget.refreshWidgets(m.app) }
    }
    fun relay(q: String) { offer = null; busy = true; m.go { val r = Relay.ask(prefs.relayUrl, q, brain.context(prefs.aiSport, prefs.aiSleep, prefs.aiWater)); busy = false; turns += Turn(false, r.getOrElse { it.message ?: "Le relais ne répond pas." }, Reply("", source = if (r.isSuccess) "Réponse de ton relais" else "Relais injoignable")) } }

    val voice = remember { arrayOfNulls<SpeechRecognizer>(1) }; val local = remember { Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }; val speech = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    DisposableEffect(Unit) { onDispose { voice[0]?.destroy() } }
    fun listen() {
        if (listening) { voice[0]?.stopListening(); return }
        ask(listOf(Manifest.permission.RECORD_AUDIO)) { g ->
            if (g.values.any { !it }) { m.say("Micro refusé : tu peux écrire ta demande."); return@ask }
            val r = voice[0] ?: (if (local && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)).also { voice[0] = it }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) { listening = true; m.haptics.select() }
                override fun onRmsChanged(db: Float) { level = ((db + 2f) / 12f).coerceIn(0f, 1f) }
                override fun onPartialResults(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { text = it } }
                override fun onResults(b: Bundle?) { listening = false; level = 0f; b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { send(it) } }
                override fun onError(e: Int) { listening = false; level = 0f; if (e != SpeechRecognizer.ERROR_CLIENT) m.say(if (e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) "Je n’ai rien entendu." else "La reconnaissance vocale n’est pas disponible.") }
                override fun onBeginningOfSpeech() {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() { level = 0f }
                override fun onEvent(t: Int, p: Bundle?) {}
            })
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
        }
    }

    // Après chaque échange, la zone de saisie revient en vue.
    val foot = remember { BringIntoViewRequester() }
    LaunchedEffect(turns.size, busy, offer) { if (turns.isNotEmpty()) { withFrameNanos { }; withFrameNanos { }; foot.bringIntoView() } }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OrbSphere(Modifier.size(if (turns.isEmpty()) 132.dp else 76.dp), if (busy) .6f else level, true); Gap(14.dp)
        if (turns.isEmpty()) { Txt(if (listening) "Je t’écoute" else "Que veux-tu noter ou savoir ?", T.Item, tone.title, align = androidx.compose.ui.text.style.TextAlign.Center); Gap(12.dp) }
        turns.takeLast(12).forEach { t ->
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalAlignment = if (t.mine) Alignment.End else Alignment.Start) {
                Box(Modifier.widthIn(max = 300.dp).pane(20.dp, if (t.mine) Color(0xF2810E32) else null, shadow = false).padding(horizontal = 16.dp, vertical = 12.dp)) { Txt(t.text, T.Body, if (t.mine) Color(0xFFFBEFEA) else tone.text) }
                val r = t.reply
                if (r != null) {
                    Txt(r.source, T.Tiny, tone.soft, Modifier.padding(start = 6.dp, top = 4.dp))
                    Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(8.dp)) {
                        if (t.open && r.undo != null) Soft("Annuler", icon = Ic.Undo, height = 44.dp) { t.open = false; m.go { r.undo.invoke(); turns += Turn(false, "C’est annulé.") } }
                        if (r.fix != null && (r.undo == null || t.open)) Soft(if (r.fix is Sheet.ExerciseView) "Voir" else "Corriger", icon = Ic.Pencil, height = 44.dp) { t.open = false; m.open(r.fix) }
                        if (r.open != null) Soft("Ouvrir", icon = Ic.Arrow, height = 44.dp) { r.open.invoke() }
                    }
                }
            }
        }
        offer?.let { q -> Soft("Demander à mon relais IA", Modifier.padding(vertical = 6.dp), Ic.Send) { relay(q) } }
        if (busy) Note("Le relais réfléchit…")
        if (turns.isEmpty()) listOf("Ajoute 250 ml d’eau", "J’ai dormi de 22 h à 6 h 30", "Fais le résumé de ma semaine", "Compare mes deux dernières semaines").forEach { s -> Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 48.dp).tap(s) { send(s) }.pane(24.dp, shadow = false).padding(horizontal = 18.dp, vertical = 13.dp)) { Txt("« $s »", T.Label) } }
        Gap(12.dp)
        Row(Modifier.fillMaxWidth().bringIntoViewRequester(foot), verticalAlignment = Alignment.Bottom) {
            Field(text, "Ta demande", Modifier.weight(1f).testTag("demande"), hint = "Écris ici", onDone = { send(text) }) { text = it.take(300) }; Spacer(Modifier.width(8.dp))
            if (text.isBlank() && speech) Round(Ic.Mic, if (listening) "Arrêter d’écouter" else "Parler", size = 52.dp, color = if (listening) tone.accent else tone.title) { listen() } else Round(Ic.Send, "Envoyer", Modifier.testTag("envoyer"), 52.dp) { send(text) }
        }
        Note((if (linked) "Compris sur le téléphone. Ton relais n’est appelé que si tu le demandes." else "Fonctionne sans Internet : l’assistant reconnaît des commandes précises, sans IA distante.") + if (speech && !local) " La voix est transcrite par le service Google du téléphone." else "", Modifier.padding(top = 12.dp))
    }
}
