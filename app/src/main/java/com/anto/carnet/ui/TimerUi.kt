package com.anto.carnet.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.Timer
import kotlinx.coroutines.delay

val Orange = Color(0xFFFF9F0A)

/** L'heure qui avance pendant que le minuteur tourne ; c'est aussi ici qu'on détecte la fin. */
@Composable
fun timerNow(): Long {
    val ctx = LocalContext.current
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Timer.running) {
        while (Timer.running) { t = System.currentTimeMillis(); if (Timer.remaining(t) <= 0L) Timer.finish(ctx); delay(200) }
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

@Composable
fun TimerCard() {
    val ctx = LocalContext.current
    val now = timerNow()
    var mins by rememberSaveable { mutableIntStateOf(5) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(C.night).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker("Minuteur", C.cream.copy(alpha = 0.6f), Modifier.weight(1f))
            if (Timer.active) T(if (Timer.running) "en cours" else "en pause", 12.sp, Orange, FontWeight(600))
        }
        Spacer(Modifier.height(10.dp))
        when {
            Timer.done -> Row(verticalAlignment = Alignment.CenterVertically) {
                T("Terminé", 34.sp, Orange, serif = true, modifier = Modifier.weight(1f))
                Btn("OK", Orange, C.night) { Timer.silence(ctx) }
            }
            Timer.active -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(Timer.progress(now), Orange, 64.dp, 6.dp, track = Orange.copy(alpha = 0.18f))
                    Spacer(Modifier.width(16.dp))
                    T(Timer.fmt(Timer.remaining(now)), 40.sp, C.cream, serif = true, maxLines = 1, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(if (Timer.running) "Pause" else "Reprendre", Orange, C.night) { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }
                    Btn("+1 min", C.cream.copy(alpha = 0.12f), C.cream) { Timer.add(ctx, 60_000) }
                    Btn("Arrêter", C.cream.copy(alpha = 0.12f), C.cream) { Timer.stop(ctx) }
                }
                Spacer(Modifier.height(10.dp))
                T("Tourne le téléphone à l’horizontale : le minuteur passe sur l’île.", 12.sp, C.cream.copy(alpha = 0.45f))
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    T("$mins min", 40.sp, C.cream, serif = true, maxLines = 1, modifier = Modifier.weight(1f))
                    Box(Modifier.size(44.dp).clip(CircleShape).background(C.cream.copy(alpha = 0.12f)).tap { mins = (mins - if (mins > 10) 5 else 1).coerceAtLeast(1) }, contentAlignment = Alignment.Center) { T("−", 22.sp, C.cream, FontWeight(500)) }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(44.dp).clip(CircleShape).background(C.cream.copy(alpha = 0.12f)).tap { mins = (mins + if (mins >= 10) 5 else 1).coerceAtMost(600) }, contentAlignment = Alignment.Center) { T("+", 22.sp, C.cream, FontWeight(500)) }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(52.dp).clip(CircleShape).background(Orange).tap { Timer.start(ctx, mins * 60_000L) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, "Lancer", tint = C.night, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 3, 5, 10, 15, 25, 45, 60).forEach { m ->
                        Box(Modifier.clip(CircleShape).background(C.cream.copy(alpha = 0.1f)).tap { Timer.start(ctx, m * 60_000L) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            T(if (m == 60) "1 h" else "$m min", 13.sp, C.cream, FontWeight(600), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
