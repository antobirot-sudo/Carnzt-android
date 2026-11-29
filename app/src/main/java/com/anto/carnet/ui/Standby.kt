package com.anto.carnet.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

private fun dayPos(h: Float) = ((h - 6f) / 18f).coerceIn(0f, 1f)
private fun LocalDateTime.hours() = hour + minute / 60f

@Composable
fun Standby() {
    val now = rememberNow(1000)
    val evs = rememberEvents()
    val s = Store.state
    val day = Store.day(s)
    val nx = day.next
    val ev = evs.firstOrNull()
    var open by remember { mutableStateOf(false) }
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().background(C.night).pointerInput(Unit) { detectTapGestures { open = false } }) {
        val h = maxHeight; val w = maxWidth
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(C.gold.copy(alpha = 0.16f), Color.Transparent), center = Offset(0f, with(density) { h.toPx() }), radius = with(density) { w.toPx() * 0.6f })))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(C.acc.copy(alpha = 0.12f), Color.Transparent), center = Offset(with(density) { w.toPx() }, 0f), radius = with(density) { w.toPx() * 0.45f })))

        Row(Modifier.fillMaxSize().padding(start = w * 0.07f, end = w * 0.08f, top = h * 0.06f, bottom = h * 0.18f), verticalAlignment = Alignment.CenterVertically) {
            val fs = with(density) { (h * 0.56f).toSp() }
            Text(buildAnnotatedString {
                append("%02d".format(now.hour))
                withStyle(SpanStyle(color = C.acc)) { append(":") }
                withStyle(SpanStyle(color = C.gold, fontStyle = FontStyle.Italic)) { append("%02d".format(now.minute)) }
            }, fontFamily = Serif, fontWeight = FontWeight(400), fontSize = fs, lineHeight = fs, color = C.cream, maxLines = 1, softWrap = false)
            Spacer(Modifier.width(w * 0.045f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(h * 0.03f)) {
                Column {
                    T(weekday(now.toLocalDate()), with(density) { (h * 0.095f).toSp() }, C.cream, FontWeight(500), serif = true, italic = true, maxLines = 1)
                    Kicker("${now.dayOfMonth} ${monthName(now.toLocalDate())}", Color(0xFFA39A8C), Modifier.padding(top = 4.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.cream.copy(alpha = 0.15f)))
                Column {
                    Kicker("Maintenant", Color(0xFFA39A8C))
                    T(nx?.t ?: "Rien à faire", 22.sp, C.cream, FontWeight(500), serif = true, maxLines = 2, lineHeight = 26.sp, modifier = Modifier.padding(top = 4.dp))
                    if (nx != null && nx.time.isNotBlank()) T("${nx.time} · ${nx.f}", 13.sp, C.gold, FontWeight(600), maxLines = 1)
                }
                if (ev != null) Column {
                    Kicker("Agenda", Color(0xFFA39A8C))
                    T(ev.title, 22.sp, C.cream, FontWeight(500), serif = true, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                    T(Agenda.whenLabel(ev), 13.sp, Color(0xFFFF6B5E), FontWeight(600), maxLines = 1)
                }
            }
        }

        DayLine(now, day.list, evs, Modifier.align(Alignment.BottomStart).padding(start = w * 0.07f, end = w * 0.08f, bottom = h * 0.05f))
        Island(open, { open = it }, nx, day, evs, Modifier.fillMaxSize())
    }
}

@Composable
private fun DayLine(now: LocalDateTime, tasks: List<Task>, evs: List<Ev>, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().height(52.dp)) {
        val lw = maxWidth
        val y = 26.dp
        fun x(p: Float): Dp = lw * p
        Box(Modifier.offset(y = y).fillMaxWidth().height(1.dp).background(C.cream.copy(alpha = 0.14f)))
        Box(Modifier.offset(y = y).width(x(dayPos(now.hours()))).height(1.dp).background(C.gold))
        evs.filter { !it.allDay && it.start.toLocalDate() == LocalDate.now() }.forEach { e ->
            val a = dayPos(e.start.hours()); val b = if (e.end.toLocalDate() == LocalDate.now()) dayPos(e.end.hours()) else 1f
            Box(Modifier.offset(x = x(a), y = y - 1.dp).width(x(b) - x(a)).height(3.dp).clip(RoundedCornerShape(3.dp)).background(C.red.copy(alpha = 0.35f)))
            Box(Modifier.offset(x = x(a) - 7.dp, y = y - 7.dp).size(14.dp).shadow(8.dp, CircleShape, ambientColor = C.red, spotColor = C.red).clip(CircleShape).background(if (e.end.isBefore(now)) Color(0xFF6B2A24) else C.red))
            Text("${e.title.take(18)} · ${hm(e.start.toLocalTime())}", modifier = Modifier.offset(x = x(a) - 70.dp, y = 0.dp).width(140.dp), textAlign = TextAlign.Center,
                color = Color(0xFFFF8A80), fontSize = 11.sp, fontFamily = Sans, fontWeight = FontWeight(600), maxLines = 1)
        }
        tasks.filter { it.time.isNotBlank() }.forEach { t ->
            val p = try { dayPos(t.time.substring(0, 2).toFloat() + t.time.substring(3, 5).toFloat() / 60f) } catch (e: Exception) { return@forEach }
            Box(Modifier.offset(x = x(p) - 4.dp, y = y - 4.dp).size(8.dp).clip(CircleShape).background(if (t.d) Color(0xFF4A443B) else softC(Store.folder(t.f).c)))
        }
        Box(Modifier.offset(x = x(dayPos(now.hours())) - 5.dp, y = y - 5.dp).size(10.dp).shadow(10.dp, CircleShape, ambientColor = C.gold, spotColor = C.gold).clip(CircleShape).background(C.gold))
        listOf(6, 12, 18, 24).forEach { hh ->
            Text("${hh}h", modifier = Modifier.offset(x = x(dayPos(hh.toFloat())) - 20.dp, y = y + 8.dp).width(40.dp), textAlign = TextAlign.Center, color = Color(0xFF6F675B), fontSize = 10.sp, fontFamily = Sans, fontWeight = FontWeight(600))
        }
    }
}

private enum class IM { Idle, Spine, Expand, Done, Peek, Notif, Over }

private data class Dims(val w: Dp, val h: Dp, val r: Dp)

/**
 * L'île du mode veille, verticale et calée sur la caméra (en paysage, la caméra est sur le côté).
 * Une « colonne » noire entoure la caméra : au-dessus et au-dessous, l'état du minuteur et du chrono.
 * Un appui fait éclore un panneau depuis la colonne (minuteur, chrono, message reçu) ; appui long : la vue d'ensemble.
 */
@Composable
private fun Island(open: Boolean, setOpen: (Boolean) -> Unit, nx: Task?, day: Store.Day, evs: List<Ev>, modifier: Modifier) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val dens = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    var cam by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(Unit) {
        repeat(30) {
            val r = view.rootWindowInsets?.displayCutout?.boundingRects?.firstOrNull()
            if (r != null) { cam = Offset(r.exactCenterX(), r.exactCenterY()); return@LaunchedEffect }
            delay(100)
        }
    }
    var pressed by remember { mutableStateOf(false) }
    var expand by remember { mutableStateOf(false) }
    val now = timerNow()
    val msg = NotifHub.last
    var phase by remember { mutableIntStateOf(0) } // 0 rien, 1 aperçu, 2 ouvert, 3 gardé ouvert
    LaunchedEffect(msg?.key) {
        if (msg == null || System.currentTimeMillis() - msg.at > 15_000) return@LaunchedEffect
        setOpen(false); expand = false
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        phase = 1; delay(950); phase = 2; delay(7000); if (phase == 2) phase = 0
    }
    LaunchedEffect(open) { if (open) { delay(9000); setOpen(false) } }
    LaunchedEffect(expand) { if (expand) { delay(10_000); expand = false } }
    LaunchedEffect(Timer.done) { if (Timer.done) { setOpen(false); expand = false; phase = 0 } }

    val any = Timer.active || Chrono.active
    val both = Timer.active && Chrono.active
    val mode = when {
        open -> IM.Over
        Timer.done -> IM.Done
        phase == 1 && msg != null -> IM.Peek
        phase >= 2 && msg != null -> IM.Notif
        expand && any -> IM.Expand
        any -> IM.Spine
        else -> IM.Idle
    }
    val d = when (mode) {
        IM.Idle -> if (pressed) Dims(42.dp, 42.dp, 21.dp) else Dims(34.dp, 34.dp, 17.dp)
        IM.Spine -> Dims(44.dp, if (pressed) 164.dp else 152.dp, 22.dp)
        IM.Peek -> Dims(44.dp, 180.dp, 22.dp)
        IM.Expand -> Dims(250.dp, if (both) 300.dp else 276.dp, 34.dp)
        IM.Done -> Dims(250.dp, 236.dp, 34.dp)
        IM.Notif -> Dims(290.dp, if (phase == 3) 300.dp else 240.dp, 34.dp)
        IM.Over -> Dims(380.dp, 220.dp, 34.dp)
    }
    val spr = spring<Dp>(dampingRatio = 0.72f, stiffness = 360f)
    val iw by animateDpAsState(d.w, spr, label = "w")
    val ih by animateDpAsState(d.h, spr, label = "h")
    val rad by animateDpAsState(d.r, spr, label = "r")
    val pulse = rememberInfiniteTransition(label = "p")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "g")
    val accents = buildList { if (Timer.active || Timer.done) add(Orange); if (Chrono.active) add(Cyan); if (mode == IM.Peek || mode == IM.Notif) add(Color(0xFF8E7CFF)) }
    val edge = when {
        mode == IM.Idle -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.06f)))
        accents.size >= 2 -> Brush.linearGradient(accents.map { it.copy(alpha = 0.7f) })
        accents.size == 1 -> Brush.linearGradient(listOf(accents[0].copy(alpha = if (mode == IM.Done) glow else 0.6f), accents[0].copy(alpha = 0.12f), accents[0].copy(alpha = 0.45f)))
        else -> Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.04f)))
    }
    val shadowCol = accents.firstOrNull() ?: Color.Black

    BoxWithConstraints(modifier.fillMaxSize()) {
        val W = maxWidth; val H = maxHeight
        val c = cam?.let { with(dens) { Offset(it.x.toDp().value, it.y.toDp().value) } } ?: Offset(26f, H.value / 2)
        val cx = c.x.dp; val cy = c.y.dp
        val right = cx > W / 2
        val half = minOf(iw / 2, 22.dp)
        val left = if (!right) cx - half else cx + half - iw
        val top = (cy - ih / 2).coerceIn(8.dp, (H - ih - 8.dp).coerceAtLeast(8.dp))
        val camIn = cy - top
        Box(Modifier.offset(left, top).size(iw, ih)
            .shadow(if (mode == IM.Idle || mode == IM.Spine || mode == IM.Peek) 0.dp else 26.dp, RoundedCornerShape(rad), ambientColor = shadowCol, spotColor = shadowCol)
            .clip(RoundedCornerShape(rad)).background(Color.Black).border(1.2.dp, edge, RoundedCornerShape(rad))
            .pointerInput(mode, phase) {
                detectTapGestures(
                    onPress = { if (mode == IM.Idle || mode == IM.Spine) { pressed = true; tryAwaitRelease(); pressed = false } },
                    onLongPress = { if (mode != IM.Over) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); setOpen(true) } },
                    onTap = {
                        when (mode) {
                            IM.Idle -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); setOpen(true) }
                            IM.Spine -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); expand = true }
                            IM.Expand -> expand = false
                            IM.Done -> Timer.silence(ctx)
                            IM.Peek -> phase = 3
                            IM.Notif -> phase = if (phase == 3) 0 else 3
                            IM.Over -> setOpen(false)
                        }
                    },
                )
            }) {
            // la colonne autour de la caméra
            if (mode != IM.Idle) Box(Modifier.width(44.dp).fillMaxHeight().align(if (right) Alignment.TopEnd else Alignment.TopStart)) {
                Box(Modifier.offset(y = camIn - 22.dp - 56.dp).size(44.dp, 52.dp), contentAlignment = Alignment.Center) { SpineSlot(mode, true, now, msg) }
                Box(Modifier.offset(y = camIn + 24.dp).size(44.dp, 52.dp), contentAlignment = Alignment.Center) { SpineSlot(mode, false, now, msg) }
            }
            // le panneau qui éclot à côté
            val pw = d.w - 44.dp
            if (pw > 0.dp) Box(Modifier.fillMaxHeight().width(iw - 44.dp).align(if (right) Alignment.TopStart else Alignment.TopEnd).clipToBounds(), contentAlignment = if (right) Alignment.CenterEnd else Alignment.CenterStart) {
                AnimatedContent(mode, transitionSpec = {
                    (fadeIn(tween(240, delayMillis = 110)) + scaleIn(tween(340, delayMillis = 80), initialScale = 0.9f, transformOrigin = TransformOrigin(if (right) 1f else 0f, 0.5f))) togetherWith fadeOut(tween(90))
                }, label = "isl") { m ->
                    Box(Modifier.requiredSize(pw, d.h), contentAlignment = Alignment.Center) {
                        when (m) {
                            IM.Expand -> if (both) BothPanel(now) else if (Timer.active) TimerPanel(now) { expand = false } else ChronoPanel(now)
                            IM.Done -> DonePanel(glow) { Timer.silence(ctx) }
                            IM.Notif -> msg?.let { NotifPanel(it, phase == 3, onOpen = { runCatching { it.open?.send() }; phase = 0 }, onClose = { phase = 0 }) }
                            IM.Over -> IslandContent(nx, day, evs, pw)
                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

/** Ce qui s'affiche au-dessus (top) et au-dessous de la caméra. */
@Composable
private fun SpineSlot(mode: IM, top: Boolean, now: Long, msg: Msg?) {
    val tnum = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
    @Composable fun time(s: String, col: Color) = Text(s, color = col, fontSize = if (s.length > 5) 10.sp else 12.sp, fontFamily = Sans, fontWeight = FontWeight(700), maxLines = 1, style = tnum)
    when {
        mode == IM.Peek && msg != null -> if (top) MsgImage(msg, 32.dp) else msg.icon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))) }
        mode == IM.Done -> if (top) Ring(1f, Orange, 26.dp, 3.5.dp) else time("0:00", Orange)
        Timer.active && Chrono.active -> {
            val el = Chrono.elapsed(now)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                if (top) { Ring(Timer.progress(now), Orange, 18.dp, 2.5.dp, track = Orange.copy(alpha = 0.22f)); time(Timer.fmt(Timer.remaining(now)), Orange) }
                else { time(Chrono.fmt(el), Cyan); Ring((el % 60_000) / 60_000f, Cyan, 18.dp, 2.5.dp, track = Cyan.copy(alpha = 0.22f)) }
            }
        }
        Timer.active -> if (top) Ring(Timer.progress(now), Orange, 26.dp, 3.5.dp, track = Orange.copy(alpha = 0.22f)) { if (!Timer.running) PauseGlyph(Orange, 9.dp) }
            else time(Timer.fmt(Timer.remaining(now)), if (Timer.running) Orange else Orange.copy(alpha = 0.6f))
        Chrono.active -> { val el = Chrono.elapsed(now)
            if (top) Ring((el % 60_000) / 60_000f, Cyan, 26.dp, 3.5.dp, track = Cyan.copy(alpha = 0.22f)) { if (!Chrono.running) PauseGlyph(Cyan, 9.dp) }
            else time(Chrono.fmt(el), if (Chrono.running) Cyan else Cyan.copy(alpha = 0.6f)) }
        else -> if (top) Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) else {}
    }
}

@Composable
private fun RoundBtn(bg: Color, size: Dp = 50.dp, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(bg).tap(onClick), contentAlignment = Alignment.Center, content = content)
}

private val Tnum = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun TimerPanel(now: Long, collapse: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(if (Timer.running) "Minuteur" else "Minuteur · pause", 13.sp, Orange, FontWeight(600), maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Ring(Timer.progress(now), Orange, 136.dp, 9.dp, track = Orange.copy(alpha = 0.16f)) {
            Text(Timer.fmt(Timer.remaining(now)), color = Color.White, fontSize = 30.sp, fontFamily = Sans, fontWeight = FontWeight(300), maxLines = 1, style = Tnum)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RoundBtn(Color(0xFF2C2C2E), 46.dp, { Timer.add(ctx, 60_000) }) { T("+1", 14.sp, Color.White, FontWeight(700)) }
            RoundBtn(Orange.copy(alpha = 0.24f), 46.dp, { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }) {
                if (Timer.running) PauseGlyph(Orange, 18.dp) else Icon(Icons.Default.PlayArrow, null, tint = Orange, modifier = Modifier.size(26.dp))
            }
            RoundBtn(Color(0xFF2C2C2E), 46.dp, { Timer.stop(ctx); collapse() }) { CloseGlyph(Color.White, 15.dp) }
        }
    }
}

@Composable
private fun ChronoPanel(now: Long) {
    val ctx = LocalContext.current
    val el = Chrono.elapsed(now)
    Column(Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        T(if (Chrono.running) "Chronomètre" else "Chrono · pause", 13.sp, Cyan, FontWeight(600), maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Ring((el % 60_000) / 60_000f, Cyan, 136.dp, 9.dp, track = Cyan.copy(alpha = 0.16f)) {
            Text(Chrono.fmt(el, true), color = Color.White, fontSize = if (el >= 3_600_000) 24.sp else 28.sp, fontFamily = Sans, fontWeight = FontWeight(300), maxLines = 1, style = Tnum)
        }
        val lastLap = Chrono.laps.lastOrNull()
        T(if (lastLap != null) "Tour ${Chrono.laps.size} · ${Chrono.fmt(lastLap, true)}" else " ", 12.sp, Color(0xFF8E8E93), FontWeight(600), maxLines = 1, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoundBtn(Color(0xFF2C2C2E), 46.dp, { if (Chrono.running) Chrono.lap(ctx) else Chrono.reset(ctx) }) { T(if (Chrono.running) "Tour" else "Zéro", 12.sp, Color.White, FontWeight(700)) }
            RoundBtn(Cyan.copy(alpha = 0.24f), 46.dp, { if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx) }) {
                if (Chrono.running) PauseGlyph(Cyan, 18.dp) else Icon(Icons.Default.PlayArrow, null, tint = Cyan, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun BothPanel(now: Long) {
    val ctx = LocalContext.current
    val el = Chrono.elapsed(now)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(0, 1).forEach { i ->
            val col = if (i == 0) Orange else Cyan
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(col.copy(alpha = 0.1f)).padding(14.dp)) {
                T(if (i == 0) "Minuteur" else "Chronomètre", 12.sp, col, FontWeight(600))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (i == 0) Timer.fmt(Timer.remaining(now)) else Chrono.fmt(el, true), color = Color.White, fontSize = 28.sp, fontFamily = Sans, fontWeight = FontWeight(300), maxLines = 1, style = Tnum, modifier = Modifier.weight(1f))
                    val run = if (i == 0) Timer.running else Chrono.running
                    RoundBtn(col.copy(alpha = 0.24f), 40.dp, { if (i == 0) { if (run) Timer.pause(ctx) else Timer.resume(ctx) } else { if (run) Chrono.pause(ctx) else Chrono.start(ctx) } }) {
                        if (run) PauseGlyph(col, 15.dp) else Icon(Icons.Default.PlayArrow, null, tint = col, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DonePanel(glow: Float, dismiss: () -> Unit) {
    Column(Modifier.padding(vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(118.dp).graphicsLayer { scaleX = 1f + 0.06f * glow; scaleY = 1f + 0.06f * glow; alpha = 0.35f * glow }.clip(CircleShape).background(Orange))
            Ring(1f, Orange, 104.dp, 8.dp) { Text("0:00", color = Color.White, fontSize = 24.sp, fontFamily = Sans, fontWeight = FontWeight(400), style = Tnum) }
        }
        Spacer(Modifier.height(10.dp))
        T("Minuteur terminé", 16.sp, Color.White, FontWeight(600), maxLines = 1)
        Spacer(Modifier.height(10.dp))
        Box(Modifier.width(120.dp).height(40.dp).clip(CircleShape).background(Orange).tap(dismiss), contentAlignment = Alignment.Center) { T("OK", 15.sp, Color.Black, FontWeight(700)) }
    }
}

@Composable
private fun MsgImage(m: Msg, size: Dp) {
    val b = m.avatar ?: m.icon
    if (b != null) androidx.compose.foundation.Image(b.asImageBitmap(), null, Modifier.size(size).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF5865F2)), contentAlignment = Alignment.Center) { T(m.app.take(1), 14.sp, Color.White, FontWeight(700)) }
}

@Composable
private fun NotifPanel(m: Msg, pinned: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 20.dp)) {
        Box {
            MsgImage(m, 52.dp)
            if (m.avatar != null && m.icon != null) androidx.compose.foundation.Image(m.icon.asImageBitmap(), null, Modifier.size(20.dp).align(Alignment.BottomEnd).clip(RoundedCornerShape(6.dp)).border(1.5.dp, Color.Black, RoundedCornerShape(6.dp)))
        }
        Spacer(Modifier.height(10.dp))
        T(m.title.ifBlank { m.app }, 17.sp, Color.White, FontWeight(600), maxLines = 2, lineHeight = 21.sp)
        T("${m.app} · maintenant", 12.sp, Color(0xFF8E8E93), FontWeight(500), maxLines = 1)
        T(m.text, 14.sp, Color.White.copy(alpha = 0.88f), maxLines = if (pinned) 4 else 3, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.weight(1f))
        if (pinned) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(40.dp).clip(CircleShape).background(Color.White).tap(onOpen), contentAlignment = Alignment.Center) { T("Ouvrir", 14.sp, Color.Black, FontWeight(600), maxLines = 1) }
            Box(Modifier.weight(1f).height(40.dp).clip(CircleShape).background(Color(0xFF2C2C2E)).tap(onClose), contentAlignment = Alignment.Center) { T("Fermer", 14.sp, Color.White, FontWeight(600)) }
        } else T("Touche pour lire", 12.sp, Color(0xFF8E7CFF), FontWeight(600))
    }
}

@Composable
private fun IslandContent(nx: Task?, day: Store.Day, evs: List<Ev>, width: Dp = 360.dp) {
    val now = LocalDateTime.now()
    val fc = nx?.let { hex(Store.folder(it.f).c) } ?: Color(0xFF3A3A3C)
    val ev = evs.firstOrNull(); val ev2 = evs.getOrNull(1)
    val gray = Color(0xFF8E8E93)
    Column(Modifier.width(width).padding(horizontal = 20.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(if (day.list.isEmpty()) 0f else day.done.toFloat() / day.list.size, fc, 36.dp, 4.dp, Color(0xFF2C2C2E)) { Box(Modifier.size(10.dp).clip(CircleShape).background(fc)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T("Tâche${nx?.let { " · " + it.f } ?: ""} · ${day.done}/${day.list.size}", 12.sp, gray, FontWeight(600), maxLines = 1)
                T(nx?.t ?: "Tout est fait", 16.sp, Color.White, FontWeight(600), maxLines = 1)
            }
            val dt = nx?.dateTime()
            T(if (nx != null && dt != null && nx.time.isNotBlank() && nx.sec() == Sec.TODAY) untilLabel(dt) else nx?.whenLabel() ?: "", 13.sp, C.gold, FontWeight(700), maxLines = 1)
        }
        Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val d = ev?.start?.toLocalDate() ?: LocalDate.now()
            Column(Modifier.size(44.dp, 48.dp).clip(RoundedCornerShape(12.dp)).background(Color.White), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().background(C.red).padding(vertical = 2.dp), contentAlignment = Alignment.Center) { T(weekdayShort(d).uppercase(), 9.sp, Color.White, FontWeight(700), maxLines = 1) }
                T("${d.dayOfMonth}", 24.sp, Color(0xFF1C1C1E), FontWeight(400), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (ev != null) {
                    val live = !ev.start.isAfter(now)
                    val dayLbl = when (d) { LocalDate.now() -> if (ev.start.hour >= 18) "Ce soir" else "Aujourd’hui"; LocalDate.now().plusDays(1) -> "Demain"; else -> cap1(weekday(d)) }
                    T(dayLbl + if (live) " · en cours" else "", 12.sp, if (live) Color(0xFFFF6B5E) else gray, FontWeight(600), maxLines = 1)
                    T(ev.title, 16.sp, Color.White, FontWeight(600), maxLines = 1)
                    T(if (ev.allDay) "Toute la journée" else "${hm(ev.start.toLocalTime())} – ${hm(ev.end.toLocalTime())}", 13.sp, Color(0xFFA1A1A6), maxLines = 1)
                } else {
                    T("Agenda", 12.sp, gray, FontWeight(600))
                    T(if (Ui.calendarGranted) "Rien de prévu" else "Agenda non autorisé", 16.sp, Color.White, FontWeight(600), maxLines = 1)
                }
            }
            if (ev != null && !ev.allDay && ev.start.isAfter(now)) Column(horizontalAlignment = Alignment.End) {
                T(untilLabel(ev.start).removePrefix("dans "), 20.sp, Color(0xFFFF6B5E), FontWeight(700), maxLines = 1)
                T("restant", 11.sp, gray, FontWeight(600))
            }
        }
        if (ev != null && !ev.allDay && ev.start.toLocalDate() == LocalDate.now()) {
            val startDay = now.toLocalDate().atTime(6, 0)
            val total = java.time.Duration.between(startDay, ev.start).toMinutes().coerceAtLeast(1)
            val done = java.time.Duration.between(startDay, now).toMinutes().coerceIn(0, total)
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(Color(0xFF2C2C2E))) {
                Box(Modifier.fillMaxWidth(done.toFloat() / total).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(C.gold, C.red))))
            }
        }
        if (ev2 != null) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(C.red)); Spacer(Modifier.width(7.dp))
            T("Puis  ${ev2.title} · ${Agenda.whenLabel(ev2)}", 12.sp, gray, maxLines = 1)
        }
    }
}
