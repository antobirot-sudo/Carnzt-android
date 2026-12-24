package app.lockin.ui.screens

import android.graphics.RuntimeShader
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.lockin.data.Challenge
import app.lockin.data.Settings
import app.lockin.data.WeekChallenge
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.LocalTilt
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.Shaders
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.describe
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class Shape { SEED, BANNER, PANEL }

/** Dernier rappel montré : la capsule ne se déploie pas à chaque aller-retour d'onglet, seulement à chaque venue. */
internal var lastNudge = 0L

/**
 * La capsule A. Au repos, l'initiale. À chaque ouverture de l'app, elle s'étire pour rappeler le défi de la semaine, puis
 * se retire. Touchée, elle devient un panneau. Elle vit dans la page, sous la barre d'état : rien autour de la caméra.
 */
@Composable
fun Island(settings: Settings, challenge: Challenge?, week: WeekChallenge?, onChallenge: () -> Unit, onSettings: () -> Unit, onSessions: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    val calm = LocalReduce.current
    val chrome = LocalChrome.current
    val tilt = LocalTilt.current
    var state by rememberSaveable { mutableStateOf(Shape.SEED) }
    var visit by remember { mutableStateOf(0) }
    val wide = remember { Animatable(0f) }
    val tall = remember { Animatable(0f) }
    val panel = remember { Animatable(0f) }
    val done = week?.doneAt != null

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { visit++ }
    LaunchedEffect(visit) {
        val now = System.currentTimeMillis()
        if (state == Shape.SEED && now - lastNudge > 3 * 60_000L) {
            delay(1100)
            // Un volet est déjà ouvert : le rappel attend la prochaine venue.
            if (chrome.panels > 0 || state != Shape.SEED) return@LaunchedEffect
            lastNudge = now
            state = Shape.BANNER
            haptics.ripple()
            delay(4200)
            if (state == Shape.BANNER) state = Shape.SEED
        }
    }
    LaunchedEffect(state) {
        val w = if (state == Shape.SEED) 0f else 1f
        val p = if (state == Shape.PANEL) 1f else 0f
        if (calm) { wide.snapTo(w); tall.snapTo(p); panel.snapTo(p); return@LaunchedEffect }
        // La largeur part d'abord, la hauteur suit : la matière coule au lieu de zoomer.
        launch { if (w == 0f) delay(90); wide.animateTo(w, spring(if (w == 1f) 0.66f else 0.80f, if (w == 1f) 210f else 260f)) }
        launch { if (p == 1f) delay(70); tall.animateTo(p, spring(0.70f, 190f)) }
        launch { if (p == 1f) delay(170); panel.animateTo(p, spring(1f, if (p == 1f) 220f else 900f)) }
    }
    BackHandler(state == Shape.PANEL) { state = Shape.SEED }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val full = maxWidth
        if (state == Shape.PANEL) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { state = Shape.SEED } })
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = tall.value.coerceIn(0f, 1f) * 0.72f }.drawBehind { if (tall.value > 0.01f) drawRect(C.Night) })
        val seedW = 46.dp
        val seedH = 62.dp
        val panelH = 372.dp
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().fillMaxWidth().height(panelH + 40.dp)) {
            Spacer(Modifier.fillMaxSize().drawWithCache {
                val shader = RuntimeShader(Shaders.ISLAND)
                val brush = ShaderBrush(shader)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("px", density)
                val right = size.width - 14.dp.toPx()
                val top = 8.dp.toPx()
                val sw = seedW.toPx() / 2
                val sh = seedH.toPx() / 2
                onDrawBehind {
                    val w = wide.value
                    val t = tall.value
                    val bw = lerp(sw, (size.width - 28.dp.toPx()) / 2, w)
                    val bh = lerp(sh, panelH.toPx() / 2, t.coerceAtLeast(-0.03f))
                    shader.setFloatUniform("seed", right - sw, top + sh, sw * (1f - 0.10f * w), sh * (1f - 0.06f * w))
                    shader.setFloatUniform("body", right - bw, top + bh, bw, bh)
                    shader.setFloatUniform("radii", sw * 0.98f, lerp(sw * 0.98f, 34.dp.toPx(), t.coerceIn(0f, 1f)).coerceAtMost(minOf(bw, bh)))
                    val moving = (w * (1f - w) * 4f).coerceIn(0f, 1f)
                    shader.setFloatUniform("neck", 30.dp.toPx() * moving)
                    shader.setFloatUniform("shine", lerp(0.90f, 0.42f, w.coerceIn(0f, 1f)) + tilt.value.x * 0.3f)
                    drawRect(brush)
                }
            })
            // Le bandeau.
            Row(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 14.dp).width(full - 28.dp).height(seedH)
                    .graphicsLayer { alpha = ((wide.value - 0.62f) / 0.38f).coerceIn(0f, 1f) * (1f - panel.value.coerceIn(0f, 1f)); translationX = (1f - wide.value) * 40.dp.toPx() }
                    .padding(start = 9.dp, end = 60.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (wide.value > 0.05f) {
                    Photo(challenge?.photo ?: "asset:dusk_wide", Modifier.size(45.dp).clip(RoundedCornerShape(16.dp)))
                    Column(Modifier.padding(start = 12.dp)) {
                        Txt(if (done) "Défi vécu cette semaine" else "Défi de la semaine", T.Tiny, color = C.Gold, maxLines = 1)
                        Txt(challenge?.title ?: "Choisis ton défi", T.Value, maxLines = 1)
                    }
                }
            }
            // Le panneau.
            if (panel.value > 0.01f) Column(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 14.dp).width(full - 28.dp).height(panelH)
                    .graphicsLayer { alpha = panel.value.coerceIn(0f, 1f); translationY = (1f - panel.value) * -18.dp.toPx() }.pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                Row(Modifier.padding(end = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Photo(challenge?.photo ?: "asset:dusk_wide", Modifier.size(74.dp).clip(RoundedCornerShape(24.dp)))
                    Column(Modifier.padding(start = 16.dp)) {
                        Txt(if (done) "Vécu cette semaine" else "Défi de la semaine", T.Small, color = C.Gold, maxLines = 1)
                        Txt(challenge?.title ?: "Rien de choisi", T.Sub, Modifier.padding(top = 2.dp), maxLines = 2)
                    }
                }
                Txt(challenge?.detail ?: "Une expérience par semaine suffit à changer une saison.", T.Body, Modifier.padding(top = 14.dp), C.Soft, maxLines = 2)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ic.CALENDAR, 15.dp, C.Glacier)
                    Txt(week?.day?.let { LocalDate.ofEpochDay(it).dayOfWeek.fr() + (week.minute?.let { m -> " · " + m.clock() } ?: "") } ?: "Pas encore planifié", T.Small, Modifier.padding(start = 9.dp), C.Soft)
                }
                GlassButton(if (challenge == null) "Choisir mon défi" else "Ouvrir le défi", Modifier.fillMaxWidth().padding(top = 14.dp), Ic.FLAG) { state = Shape.SEED; onChallenge() }
                Spacer(Modifier.weight(1f))
                Line("Réglages", icon = Ic.TUNE, onClick = { state = Shape.SEED; onSettings() })
                Line("Mes séances", icon = Ic.HISTORY, onClick = { state = Shape.SEED; onSessions() })
            }
            // L'initiale garde sa place : c'est elle qu'on touche, pour ouvrir comme pour fermer.
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 14.dp).size(if (state == Shape.BANNER) full - 28.dp else seedW, seedH)
                    .pointerInput(Unit) { detectTapGestures { haptics.tab(); state = if (state == Shape.PANEL) Shape.SEED else Shape.PANEL } }.describe("Mon espace"),
                Alignment.CenterEnd,
            ) {
                Box(Modifier.size(seedW, seedH), Alignment.Center) {
                    if (state == Shape.PANEL) Icon(Ic.CLOSE, 18.dp, C.Glow)
                    else Txt(settings.firstName.take(1).uppercase().ifBlank { "L" }, T.Heading.copy(fontSize = T.Heading.fontSize * 0.88f), color = C.Glow)
                    if (challenge != null && !done && state == Shape.SEED) Box(Modifier.align(Alignment.BottomCenter).offset(y = (-9).dp).size(5.dp).drawBehind { drawCircle(C.Glacier.copy(alpha = 0.3f), size.width); drawCircle(C.Glacier) })
                }
            }
        }
    }
}

