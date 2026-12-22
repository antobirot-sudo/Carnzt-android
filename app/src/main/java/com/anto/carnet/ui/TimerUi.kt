package com.anto.carnet.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.Chrono
import com.anto.carnet.Timer
import kotlinx.coroutines.delay

val Orange = Color(0xFFFF9F0A)
val ChronoC = Color(0xFFEDE7DC)

/** L'heure qui avance pendant que le minuteur tourne ; c'est aussi ici qu'on détecte la fin. */
@Composable
fun timerNow(): Long {
    val ctx = LocalContext.current
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Timer.running, Chrono.running) {
        while (Timer.running || Chrono.running) { t = System.currentTimeMillis(); if (Timer.running && Timer.remaining(t) <= 0L) Timer.finish(ctx); delay(if (Chrono.running) 100 else 200) }
        t = System.currentTimeMillis()
    }
    return t
}

@Composable
fun PauseGlyph(color: Color, size: Dp) {
    Row(Modifier.size(size), horizontalArrangement = Arrangement.spacedBy(size * 0.2f, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        repeat(2) { Box(Modifier.width(size * 0.24f).fillMaxHeight(0.8f).clip(RoundedCornerShape(size * 0.08f)).background(color)) }
    }
}

@Composable
fun CloseGlyph(color: Color, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.width(size).height(size * 0.16f).graphicsRotate(45f).clip(CircleShape).background(color))
        Box(Modifier.width(size).height(size * 0.16f).graphicsRotate(-45f).clip(CircleShape).background(color))
    }
}

private fun Modifier.graphicsRotate(d: Float): Modifier = this.then(Modifier.rotate(d))

/** Emplacement de bouton qui s'ouvre et se referme en largeur : ses voisins glissent au lieu de sauter. */
@Composable
private fun Slot(show: Boolean, content: @Composable () -> Unit) {
    AnimatedVisibility(show, enter = fadeIn(tween(200, 60)) + expandHorizontally(Motion.springSpec(), expandFrom = Alignment.Start), exit = fadeOut(tween(90)) + shrinkHorizontally(Motion.springSpec(), shrinkTowards = Alignment.Start)) {
        Row { Spacer(Modifier.width(8.dp)); content() }
    }
}

@Composable
private fun DotOn(show: Boolean, c: Color) {
    AnimatedVisibility(show, enter = scaleIn(spring(0.5f, 500f)) + fadeIn() + expandHorizontally(Motion.springSpec()), exit = scaleOut() + fadeOut() + shrinkHorizontally(Motion.springSpec())) {
        Box(Modifier.padding(end = 6.dp).size(6.dp).clip(CircleShape).background(c))
    }
}

@Composable
private fun StepBtn(s: String, label: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).press(0.92f, onClick = onClick).clip(CircleShape).background(C.cream.copy(alpha = 0.12f)).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { T(s, 22.sp, C.cream, FontWeight(500)) }
}

/** L'anneau et les chiffres : la seule partie de la carte qui se met à jour avec l'horloge. */
@Composable
private fun Dial(tab: Int, mins: Int, tint: Color) {
    val now by clockMs(if (tab == 1 && Chrono.running) 100 else 200)
    val timer = tab == 0
    val el = Chrono.elapsed(now)
    val prog = when { !timer -> (el % 60_000) / 60_000f; Timer.done -> 0f; Timer.active -> Timer.progress(now); else -> (mins / 60f).coerceAtMost(1f) }
    // changement d'onglet : l'anneau rejoint la nouvelle valeur ; ensuite il la suit exactement
    val ring = remember { Animatable(prog) }
    var ringTab by remember { mutableIntStateOf(tab) }
    LaunchedEffect(tab, prog) {
        if (ringTab != tab || kotlin.math.abs(ring.value - prog) > 0.04f && !(prog < 0.02f && ring.value > 0.97f)) { ring.animateTo(prog, tween(Motion.LIQUID, easing = Motion.liquid)); ringTab = tab }
        else ring.snapTo(prog)
    }
    val text = when { !timer -> Chrono.fmt(el, true); Timer.done -> "0:00"; Timer.active -> Timer.fmt(Timer.remaining(now)); else -> Timer.fmt(mins * 60_000L) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(ring.value, tint, 60.dp, 6.dp, track = tint.copy(alpha = 0.18f))
        Spacer(Modifier.width(16.dp))
        Rolling(text, if (text.length > 6) 34.sp else 40.sp, C.cream, up = !timer)
    }
}

/**
 * Une seule carte, un seul anneau, une seule rangée de chiffres : passer du minuteur au chronomètre
 * fait évoluer ces mêmes éléments, rien n'est remplacé.
 */
@Composable
fun TimerCard() {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(if (Chrono.active && !Timer.active) 1 else 0) }
    var mins by rememberSaveable { mutableIntStateOf(5) }
    val timer = tab == 0
    val tint by animateColorAsState(if (timer) Amber else ChronoC, tween(Motion.LIQUID, easing = Motion.liquid), label = "tint")
    val idle = timer && !Timer.active && !Timer.done
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(C.night).padding(16.dp)) {
        Box(Modifier.fillMaxWidth().clip(CircleShape).background(C.cream.copy(alpha = 0.08f)).padding(4.dp)) {
            WormBar(2, tab, { tab = it }, height = 42.dp, spec = { _, _ -> WormSpec.Fast }, label = { if (it == 0) "Minuteur" else "Chronomètre" }) { i, on ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DotOn(if (i == 0) Timer.active else Chrono.active, if (i == 0) (if (on) Color(0xFFC27A12) else Amber) else (if (on) C.night else ChronoC))
                    T(if (i == 0) "Minuteur" else "Chronomètre", 14.sp, if (on) C.night else C.cream.copy(alpha = 0.72f), FontWeight(600), maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Dial(tab, mins, tint)
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(idle, enter = fadeIn(tween(200, 80)) + scaleIn(Motion.springSpec(), 0.8f), exit = fadeOut(tween(90)) + scaleOut(tween(120), 0.85f)) {
                Row {
                    StepBtn("−", "Moins de minutes") { mins = (mins - if (mins > 10) 5 else 1).coerceAtLeast(1) }
                    Spacer(Modifier.width(8.dp))
                    StepBtn("+", "Plus de minutes") { mins = (mins + if (mins >= 10) 5 else 1).coerceAtMost(600) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        val run = if (timer) Timer.running else Chrono.running
        val act = if (timer) Timer.active else Chrono.active
        val lab = when { timer && Timer.done -> "OK"; run -> "Pause"; act -> "Reprendre"; else -> "Démarrer" }
        val soft = C.cream.copy(alpha = 0.12f)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.height(46.dp).press {
                if (timer) when { Timer.done -> Timer.silence(ctx); Timer.running -> Timer.pause(ctx); Timer.active -> Timer.resume(ctx); else -> Timer.start(ctx, mins * 60_000L) }
                else if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx)
            }.clip(CircleShape).background(tint).padding(start = 15.dp, end = 18.dp).semantics { contentDescription = lab }, verticalAlignment = Alignment.CenterVertically) {
                PlayPause(run, C.night, 16.dp)
                Spacer(Modifier.width(8.dp))
                AnimatedContent(lab, transitionSpec = { (fadeIn(tween(180, 70)) togetherWith fadeOut(tween(80))).using(SizeTransform(clip = false) { _, _ -> Motion.springSpec() }) }, label = "lab") { T(it, 15.sp, C.night, FontWeight(600), maxLines = 1) }
            }
            Slot(timer && Timer.active) { Btn("+1 min", soft, C.cream) { Timer.add(ctx, 60_000) } }
            Slot(!timer && Chrono.running) { Btn("Tour", soft, C.cream) { Chrono.lap(ctx) } }
            Slot(act) { Btn(if (timer) "Arrêter" else "Zéro", soft, C.cream) { if (timer) Timer.stop(ctx) else Chrono.reset(ctx) } }
        }
        AnimatedVisibility(idle, enter = fadeIn(tween(220, 80)) + expandVertically(Motion.springSpec()), exit = fadeOut(tween(100)) + shrinkVertically(Motion.springSpec())) {
            Row(Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 3, 5, 10, 15, 25, 45, 60).forEach { m ->
                    Box(Modifier.height(38.dp).press { Timer.start(ctx, m * 60_000L) }.clip(CircleShape).background(C.cream.copy(alpha = 0.1f)).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        T(if (m == 60) "1 h" else "$m min", 13.sp, C.cream, FontWeight(600), maxLines = 1)
                    }
                }
            }
        }
        AnimatedVisibility(!timer && Chrono.laps.isNotEmpty(), enter = fadeIn(tween(220, 80)) + expandVertically(Motion.springSpec()), exit = fadeOut(tween(100)) + shrinkVertically(Motion.springSpec())) {
            Column(Modifier.fillMaxWidth().padding(top = 12.dp).animateContentSize(Motion.springSpec())) {
                Chrono.laps.withIndex().toList().takeLast(3).reversed().forEach { (i, v) -> key(i) {
                    val prev = if (i == 0) 0L else Chrono.laps[i - 1]
                    Row(Modifier.padding(vertical = 4.dp).cascade(0, 0), verticalAlignment = Alignment.CenterVertically) {
                        T("Tour ${i + 1}", 14.sp, C.cream.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
                        Rolling("+" + Chrono.fmt(v - prev, true), 14.sp, ChronoC, weight = FontWeight(600), serif = false)
                        Spacer(Modifier.width(14.dp))
                        Rolling(Chrono.fmt(v, true), 14.sp, C.cream, weight = FontWeight(600), serif = false)
                    }
                } }
            }
        }
    }
}
