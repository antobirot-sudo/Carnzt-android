package com.anto.dynamic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

enum class Mode { IDLE, MEDIA, EVENT, TOAST, EXPANDED }

private val GOLD = Color(0xFFE9B872)
private val GREEN = Color(0xFF30D158)
private val RED = Color(0xFFFF453A)
private val GRAY = Color(0xFF8E8E93)

@Composable
private fun L(text: String, size: TextUnit, color: Color = Color.White, w: Int = 600, modifier: Modifier = Modifier) =
    Text(text, modifier = modifier, color = color, fontSize = size, fontWeight = FontWeight(w), maxLines = 1, overflow = TextOverflow.Ellipsis)

fun currentMode(): Mode {
    val m = Isl.media
    return when {
        Isl.toast != null -> Mode.TOAST
        Isl.expanded -> Mode.EXPANDED
        m != null && m.playing && Isl.showMedia -> Mode.MEDIA
        Isl.soonEvent != null && Isl.showAgenda -> Mode.EVENT
        else -> Mode.IDLE
    }
}

fun minutesTo(t: LocalDateTime): Long = Duration.between(LocalDateTime.now(), t).toMinutes()

@Composable
fun Island(onTap: () -> Unit, onLong: () -> Unit) {
    val mode = currentMode()
    LaunchedEffect(Isl.toast?.id) { if (Isl.toast != null) { delay(3800); Isl.toast = null } }
    LaunchedEffect(Isl.expanded) { if (Isl.expanded) { delay(7000); Isl.expanded = false } }
    val hasMedia = Isl.media != null && Isl.showMedia
    val (tw, th) = when (mode) {
        Mode.IDLE -> Isl.idleW.dp to Isl.idleH.dp
        Mode.MEDIA, Mode.EVENT -> (Isl.idleW + 120f).dp to Isl.idleH.dp
        Mode.TOAST -> 340.dp to 68.dp
        Mode.EXPANDED -> 360.dp to (if (hasMedia) 176.dp else 150.dp)
    }
    val spec = spring<Dp>(dampingRatio = 0.68f, stiffness = 420f)
    val w by animateDpAsState(tw, spec, label = "w")
    val h by animateDpAsState(th, spec, label = "h")
    val r = if (mode == Mode.EXPANDED || mode == Mode.TOAST) minOf(h / 2, 40.dp) else h / 2

    Box(
        Modifier.size(w, h).clip(RoundedCornerShape(r)).background(Color.Black)
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) }
    ) {
        AnimatedContent(mode, transitionSpec = { (fadeIn(tween(220, 120)) + scaleIn(tween(320, 80), 0.9f)) togetherWith fadeOut(tween(90)) }, label = "c") { md ->
            when (md) {
                Mode.IDLE -> Box(Modifier.fillMaxSize())
                Mode.MEDIA -> MediaCompact()
                Mode.EVENT -> EventCompact()
                Mode.TOAST -> ToastView()
                Mode.EXPANDED -> if (hasMedia) MediaExpanded() else Summary()
            }
        }
    }
}

@Composable
private fun Art(size: Dp, radius: Dp) {
    val art = Isl.media?.art
    if (art != null) Image(art.asImageBitmap(), null, Modifier.size(size).clip(RoundedCornerShape(radius)), contentScale = ContentScale.Crop)
    else Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(Color(0xFF2C2C2E)), contentAlignment = Alignment.Center) { L("♪", (size.value * 0.5f).sp, GOLD) }
}

@Composable
private fun Bars(color: Color, playing: Boolean) {
    val t = rememberInfiniteTransition(label = "bars")
    val a by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
    val b by t.animateFloat(1f, 0.35f, infiniteRepeatable(tween(560, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    val c by t.animateFloat(0.45f, 0.95f, infiniteRepeatable(tween(350, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "c")
    Row(Modifier.height(16.dp), horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(a, b, c, b * 0.8f).forEach { v -> Box(Modifier.width(3.dp).fillMaxHeight(if (playing) v else 0.25f).clip(CircleShape).background(color)) }
    }
}

@Composable
private fun MediaCompact() = Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
    Art((Isl.idleH - 10f).dp, 6.dp)
    Spacer(Modifier.weight(1f))
    Bars(GREEN, Isl.media?.playing == true)
    Spacer(Modifier.width(6.dp))
}

@Composable
private fun EventCompact() {
    val e = Isl.soonEvent ?: return
    Isl.tick
    val m = minutesTo(e.start)
    Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.DateRange, null, tint = RED, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        L(e.title, 12.sp, Color.White, 600, Modifier.weight(1f))
        L(if (m <= 0) "maintenant" else "$m min", 12.sp, RED, 700)
    }
}

@Composable
private fun ToastView() {
    val t = Isl.toast ?: return
    Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        when (t.kind) {
            ToastInfo.Kind.CHARGE -> BatteryIcon(Isl.battery, 40.dp)
            else -> if (t.icon != null) Image(t.icon.asImageBitmap(), null, Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)))
                    else Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(t.color))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            L(t.title, 14.sp, Color.White, 700)
            if (t.text.isNotBlank()) L(t.text, 13.sp, Color(0xFFC7C7CC), 500)
        }
        if (t.kind == ToastInfo.Kind.CHARGE) L("${Isl.battery} %", 20.sp, GREEN, 700)
    }
}

@Composable
private fun BatteryIcon(level: Int, size: Dp) {
    val t = rememberInfiniteTransition(label = "batt")
    val glow by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "g")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size * 0.8f, size * 0.46f)) {
            val cw = this.size.width; val ch = this.size.height; val sw = 2.dp.toPx()
            drawRoundRect(Color.White.copy(alpha = 0.5f), style = androidx.compose.ui.graphics.drawscope.Stroke(sw), cornerRadius = androidx.compose.ui.geometry.CornerRadius(ch * 0.28f), size = androidx.compose.ui.geometry.Size(cw * 0.9f, ch))
            drawRoundRect(GREEN.copy(alpha = glow), topLeft = Offset(sw * 1.6f, sw * 1.6f), size = androidx.compose.ui.geometry.Size((cw * 0.9f - sw * 3.2f) * (level / 100f), ch - sw * 3.2f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(ch * 0.18f))
            drawRoundRect(Color.White.copy(alpha = 0.5f), topLeft = Offset(cw * 0.92f, ch * 0.3f), size = androidx.compose.ui.geometry.Size(cw * 0.07f, ch * 0.4f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f))
        }
    }
}

@Composable
private fun Ctrl(size: Dp, onClick: () -> Unit, content: @Composable () -> Unit) =
    Box(Modifier.size(size).clip(CircleShape).pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) }, contentAlignment = Alignment.Center) { content() }

@Composable
private fun MediaExpanded() {
    val m = Isl.media ?: return
    val ctl = Isl.controller
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Art(58.dp, 14.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                L(m.title.ifBlank { "Lecture en cours" }, 16.sp, Color.White, 700)
                L(m.artist, 14.sp, GRAY, 500)
            }
            Bars(GREEN, m.playing)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            Ctrl(48.dp, { try { ctl?.transportControls?.skipToPrevious() } catch (_: Exception) {} }) { SkipIcon(false) }
            Ctrl(56.dp, { try { if (m.playing) ctl?.transportControls?.pause() else ctl?.transportControls?.play() } catch (_: Exception) {} }) {
                if (m.playing) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { repeat(2) { Box(Modifier.size(6.dp, 24.dp).clip(RoundedCornerShape(2.dp)).background(Color.White)) } }
                else Icon(Icons.Default.PlayArrow, "Lecture", tint = Color.White, modifier = Modifier.size(38.dp))
            }
            Ctrl(48.dp, { try { ctl?.transportControls?.skipToNext() } catch (_: Exception) {} }) { SkipIcon(true) }
        }
    }
}

@Composable
private fun SkipIcon(next: Boolean) = Canvas(Modifier.size(26.dp, 20.dp)) {
    val w = size.width; val h = size.height
    fun tri(x0: Float, x1: Float) = Path().apply { moveTo(x0, 0f); lineTo(x1, h / 2); lineTo(x0, h); close() }
    if (next) { drawPath(tri(0f, w * 0.45f), Color.White); drawPath(tri(w * 0.42f, w * 0.87f), Color.White); drawRect(Color.White, Offset(w * 0.87f, 0f), androidx.compose.ui.geometry.Size(w * 0.13f, h)) }
    else { drawRect(Color.White, Offset(0f, 0f), androidx.compose.ui.geometry.Size(w * 0.13f, h)); drawPath(tri(w * 0.58f, w * 0.13f), Color.White); drawPath(tri(w, w * 0.55f), Color.White) }
}

@Composable
private fun Summary() {
    Isl.tick
    val now = LocalDateTime.now()
    val e = Isl.nextEvent
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            L("%02d:%02d".format(now.hour, now.minute), 30.sp, Color.White, 300)
            Spacer(Modifier.weight(1f))
            BatteryIcon(Isl.battery, 34.dp)
            L("${Isl.battery} %", 15.sp, if (Isl.charging) GREEN else Color.White, 700)
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val d = e?.start?.toLocalDate() ?: LocalDate.now()
            Column(Modifier.size(40.dp, 44.dp).clip(RoundedCornerShape(11.dp)).background(Color.White), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().background(RED).padding(vertical = 1.dp), contentAlignment = Alignment.Center) {
                    L(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.FRENCH).trimEnd('.').uppercase(), 8.sp, Color.White, 800)
                }
                L("${d.dayOfMonth}", 21.sp, Color(0xFF1C1C1E), 400)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                L(if (e == null) "Agenda" else whenLabel(e), 12.sp, GRAY, 600)
                L(e?.title ?: "Rien de prévu", 16.sp, Color.White, 600)
            }
            if (e != null && !e.allDay && e.start.isAfter(now)) {
                val m = minutesTo(e.start)
                L(if (m < 60) "$m min" else "${m / 60} h ${"%02d".format(m % 60)}", 16.sp, RED, 700)
            }
        }
    }
}

fun whenLabel(e: EvInfo): String {
    val d = e.start.toLocalDate()
    val day = when (d) { LocalDate.now() -> "Aujourd’hui"; LocalDate.now().plusDays(1) -> "Demain"; else -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH).replaceFirstChar { it.uppercase() } }
    return if (e.allDay) day else "$day · %02d:%02d".format(e.start.hour, e.start.minute)
}
