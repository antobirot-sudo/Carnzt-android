package com.anto.carnet.ui

import androidx.compose.animation.AnimatedVisibility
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
        Island(open, { open = it }, nx, day, evs, Modifier.align(Alignment.TopEnd))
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

private enum class IM { Idle, Timer, TimerX, Done, Peek, Notif, Over }

/**
 * L'île du mode veille, inspirée de la Dynamic Island de l'iPhone :
 * — minuteur en cours : pilule avec l'anneau orange et le compte à rebours ; un appui l'ouvre en grand (pause, +1 min, arrêt) ;
 * — fin du minuteur : l'île s'ouvre et pulse en orange ;
 * — message reçu (Discord, WhatsApp…) : l'île s'étire avec l'icône, puis s'ouvre sur le message ; un appui le garde ouvert pour le lire ou l'ouvrir ;
 * — appui long : la vue d'ensemble (tâche, agenda).
 */
@Composable
private fun Island(open: Boolean, setOpen: (Boolean) -> Unit, nx: Task?, day: Store.Day, evs: List<Ev>, modifier: Modifier) {
    val ctx = LocalContext.current
    var pressed by remember { mutableStateOf(false) }
    var timerX by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val now = timerNow()
    val msg = NotifHub.last
    var phase by remember { mutableIntStateOf(0) } // 0 rien, 1 aperçu, 2 ouvert, 3 gardé ouvert
    LaunchedEffect(msg?.key) {
        if (msg == null || System.currentTimeMillis() - msg.at > 15_000) return@LaunchedEffect
        setOpen(false); timerX = false
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        phase = 1; delay(900); phase = 2; delay(6500); if (phase == 2) phase = 0
    }
    LaunchedEffect(open) { if (open) { delay(9000); setOpen(false) } }
    LaunchedEffect(timerX) { if (timerX) { delay(8000); timerX = false } }
    LaunchedEffect(Timer.done) { if (Timer.done) { setOpen(false); timerX = false; phase = 0 } }

    val mode = when {
        open -> IM.Over
        Timer.done -> IM.Done
        phase == 1 && msg != null -> IM.Peek
        phase >= 2 && msg != null -> IM.Notif
        timerX && Timer.active -> IM.TimerX
        Timer.active -> IM.Timer
        else -> IM.Idle
    }
    val (tw, th, tr) = when (mode) {
        IM.Idle -> Triple(if (pressed) 32.dp else 22.dp, if (pressed) 32.dp else 22.dp, 16.dp)
        IM.Timer -> Triple(if (pressed) 152.dp else 144.dp, if (pressed) 40.dp else 36.dp, 20.dp)
        IM.Peek -> Triple(236.dp, 40.dp, 20.dp)
        IM.TimerX -> Triple(360.dp, 148.dp, 44.dp)
        IM.Done -> Triple(360.dp, 128.dp, 44.dp)
        IM.Notif -> Triple(360.dp, if (phase == 3) 196.dp else 136.dp, 40.dp)
        IM.Over -> Triple(360.dp, 196.dp, 44.dp)
    }
    val spr = spring<Dp>(dampingRatio = 0.7f, stiffness = 380f)
    val iw by animateDpAsState(tw, spr, label = "w")
    val ih by animateDpAsState(th, spr, label = "h")
    val rad by animateDpAsState(tr, spr, label = "r")
    val idle = mode == IM.Idle
    val bg by animateColorAsState(if (idle) (if (pressed) Color(0xB3969AA0) else Color(0x8C78787E)) else Color.Black, label = "c")
    val pulse = rememberInfiniteTransition(label = "p")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "g")
    val sc = if (mode == IM.Done) 1f + 0.025f * glow else 1f

    Box(modifier.statusBarsPadding().padding(top = 12.dp, end = 16.dp).sizeIn(minWidth = 52.dp, minHeight = 52.dp)
        .pointerInput(mode, phase) {
            detectTapGestures(
                onPress = { if (mode == IM.Idle || mode == IM.Timer) { pressed = true; tryAwaitRelease(); pressed = false } },
                onLongPress = { if (mode != IM.Over) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); setOpen(true) } },
                onTap = {
                    when (mode) {
                        IM.Timer -> { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); timerX = true }
                        IM.TimerX -> timerX = false
                        IM.Done -> Timer.silence(ctx)
                        IM.Peek -> phase = 3
                        IM.Notif -> phase = if (phase == 3) 0 else 3
                        IM.Over -> setOpen(false)
                        IM.Idle -> {}
                    }
                },
            )
        }, contentAlignment = Alignment.TopEnd) {
        Box(Modifier.size(iw, ih).graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(1f, 0f) }
            .shadow(if (idle || mode == IM.Timer || mode == IM.Peek) 0.dp else 24.dp, RoundedCornerShape(rad), ambientColor = if (mode == IM.Done) Orange else Color.Black, spotColor = if (mode == IM.Done) Orange else Color.Black)
            .clip(RoundedCornerShape(rad)).background(bg)
            .then(if (!idle) Modifier.border(1.dp, (if (mode == IM.Done) Orange.copy(alpha = 0.5f * glow) else Color.White.copy(alpha = 0.08f)), RoundedCornerShape(rad)) else Modifier)) {
            AnimatedContent(mode, transitionSpec = {
                (fadeIn(tween(220, delayMillis = 90)) + scaleIn(tween(320, delayMillis = 60), initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f))) togetherWith fadeOut(tween(90))
            }, label = "isl") { m ->
                when (m) {
                    IM.Idle -> Box(Modifier)
                    IM.Timer -> TimerCompact(now)
                    IM.TimerX -> TimerExpanded(now) { timerX = false }
                    IM.Done -> TimerDone { Timer.silence(ctx) }
                    IM.Peek -> msg?.let { NotifPeek(it) } ?: Box(Modifier)
                    IM.Notif -> msg?.let { NotifOpen(it, phase == 3, onOpen = { runCatching { it.open?.send() }; phase = 0 }, onClose = { phase = 0 }) } ?: Box(Modifier)
                    IM.Over -> IslandContent(nx, day, evs)
                }
            }
        }
    }
}

@Composable
private fun TimerCompact(now: Long) {
    Row(Modifier.requiredSize(144.dp, 36.dp).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring(Timer.progress(now), Orange, 22.dp, 3.5.dp, track = Orange.copy(alpha = 0.22f)) { if (!Timer.running) PauseGlyph(Orange, 8.dp) }
        Spacer(Modifier.weight(1f))
        Text(Timer.fmt(Timer.remaining(now)), color = if (Timer.running) Orange else Orange.copy(alpha = 0.6f), fontSize = 17.sp, fontFamily = Sans, fontWeight = FontWeight(600), maxLines = 1,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"))
    }
}

@Composable
private fun RoundBtn(bg: Color, size: Dp = 52.dp, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(bg).tap(onClick), contentAlignment = Alignment.Center, content = content)
}

@Composable
private fun TimerExpanded(now: Long, collapse: () -> Unit) {
    val ctx = LocalContext.current
    Row(Modifier.requiredSize(360.dp, 148.dp).padding(horizontal = 22.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(Timer.progress(now), Orange, 16.dp, 2.5.dp, track = Orange.copy(alpha = 0.22f))
                Spacer(Modifier.width(7.dp))
                T(if (Timer.running) "Minuteur" else "Minuteur · en pause", 13.sp, Orange, FontWeight(600), maxLines = 1)
            }
            Text(Timer.fmt(Timer.remaining(now)), color = Orange, fontSize = 52.sp, lineHeight = 56.sp, fontFamily = Sans, fontWeight = FontWeight(300), maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 2.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundBtn(Orange.copy(alpha = 0.22f), onClick = { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }) {
                    if (Timer.running) PauseGlyph(Orange, 20.dp) else androidx.compose.material3.Icon(Icons.Default.PlayArrow, null, tint = Orange, modifier = Modifier.size(28.dp))
                }
                RoundBtn(Color(0xFF3A3A3C), onClick = { Timer.stop(ctx); collapse() }) { CloseGlyph(Color.White, 18.dp) }
            }
            Box(Modifier.clip(CircleShape).background(Color(0xFF2C2C2E)).tap { Timer.add(ctx, 60_000) }.padding(horizontal = 14.dp, vertical = 6.dp)) { T("+1 min", 13.sp, Color.White, FontWeight(600), maxLines = 1) }
        }
    }
}

@Composable
private fun TimerDone(dismiss: () -> Unit) {
    Row(Modifier.requiredSize(360.dp, 128.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring(1f, Orange, 56.dp, 6.dp) { T("0:00", 13.sp, Orange, FontWeight(700)) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            T("Minuteur", 13.sp, Color(0xFF8E8E93), FontWeight(600))
            T("Terminé", 30.sp, Color.White, FontWeight(600), maxLines = 1)
        }
        RoundBtn(Orange, 58.dp, onClick = dismiss) { T("OK", 17.sp, Color.Black, FontWeight(700)) }
    }
}

@Composable
private fun MsgImage(m: Msg, size: Dp) {
    val b = m.avatar ?: m.icon
    if (b != null) androidx.compose.foundation.Image(b.asImageBitmap(), null, Modifier.size(size).clip(CircleShape), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else Box(Modifier.size(size).clip(CircleShape).background(Color(0xFF5865F2)), contentAlignment = Alignment.Center) { T(m.app.take(1), 14.sp, Color.White, FontWeight(700)) }
}

@Composable
private fun NotifPeek(m: Msg) {
    Row(Modifier.requiredSize(236.dp, 40.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        MsgImage(m, 26.dp)
        Spacer(Modifier.width(10.dp))
        T(m.title.ifBlank { m.app }, 14.sp, Color.White, FontWeight(600), maxLines = 1, modifier = Modifier.weight(1f))
        m.icon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(20.dp).clip(RoundedCornerShape(6.dp))) }
    }
}

@Composable
private fun NotifOpen(m: Msg, pinned: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    Column(Modifier.requiredSize(360.dp, if (pinned) 196.dp else 136.dp).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                MsgImage(m, 44.dp)
                if (m.avatar != null && m.icon != null) androidx.compose.foundation.Image(m.icon.asImageBitmap(), null, Modifier.size(18.dp).align(Alignment.BottomEnd).clip(RoundedCornerShape(5.dp)).border(1.5.dp, Color.Black, RoundedCornerShape(5.dp)))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(m.title.ifBlank { m.app }, 16.sp, Color.White, FontWeight(600), maxLines = 1)
                T("${m.app} · maintenant", 12.sp, Color(0xFF8E8E93), FontWeight(500), maxLines = 1)
            }
        }
        T(m.text, 14.sp, Color.White.copy(alpha = 0.88f), maxLines = if (pinned) 3 else 2, lineHeight = 19.sp, modifier = Modifier.padding(top = 10.dp))
        if (pinned) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).height(38.dp).clip(CircleShape).background(Color.White).tap(onOpen), contentAlignment = Alignment.Center) { T("Ouvrir dans ${m.app}", 14.sp, Color.Black, FontWeight(600), maxLines = 1) }
                Box(Modifier.width(92.dp).height(38.dp).clip(CircleShape).background(Color(0xFF2C2C2E)).tap(onClose), contentAlignment = Alignment.Center) { T("Fermer", 14.sp, Color.White, FontWeight(600)) }
            }
        }
    }
}

@Composable
private fun IslandContent(nx: Task?, day: Store.Day, evs: List<Ev>) {
    val now = LocalDateTime.now()
    val fc = nx?.let { hex(Store.folder(it.f).c) } ?: Color(0xFF3A3A3C)
    val ev = evs.firstOrNull(); val ev2 = evs.getOrNull(1)
    val gray = Color(0xFF8E8E93)
    Column(Modifier.width(360.dp).padding(horizontal = 20.dp, vertical = 16.dp)) {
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
