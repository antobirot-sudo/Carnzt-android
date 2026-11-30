package com.anto.carnet.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import kotlinx.coroutines.launch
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

private enum class IM { Idle, Pill, Expand, Done, Peek, Notif, Over, Track, MusicX, Head, Success }

private data class Dims(val w: Dp, val h: Dp, val r: Dp)

/**
 * L'île du mode veille, en haut à droite, inspirée de l'iPhone Duo : un rond au repos, une bande verticale
 * qui descend quand un minuteur, un chrono ou un message est là, et un appui la fait éclore en grand panneau vertical.
 * Appui long : la vue d'ensemble (tâche, agenda).
 */
@Composable
private fun Island(open: Boolean, setOpen: (Boolean) -> Unit, nx: Task?, day: Store.Day, evs: List<Ev>, modifier: Modifier) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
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
    LaunchedEffect(Unit) { MusicHub.start(ctx) }
    val song = MusicHub.track
    var musicOpen by remember { mutableStateOf(false) }
    var trackPeek by remember { mutableStateOf(false) }
    LaunchedEffect(MusicHub.changedAt) {
        if (System.currentTimeMillis() - MusicHub.changedAt > 4000 || musicOpen) return@LaunchedEffect
        trackPeek = true; delay(3200); trackPeek = false
    }
    LaunchedEffect(musicOpen, MusicHub.playing) { if (musicOpen) { delay(12_000); musicOpen = false } }
    LaunchedEffect(song == null) { if (song == null) { musicOpen = false; trackPeek = false } }

    // l'univers de l'île : 0 rien, 1 nouvelle tâche, 2 liste des tâches ; flash = tâche tout juste ajoutée
    var hub by remember { mutableIntStateOf(0) }
    var flash by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler(hub != 0) { hub = 0 }
    fun submit() {
        val p = parseTask(draft, Store.state.folders)
        if (p.t.isBlank()) return
        Store.upsertTask(Task(t = p.t, f = p.f ?: Store.state.folders.firstOrNull()?.n ?: "", due = p.due ?: today(), time = p.time ?: "", p = p.p ?: 2))
        hub = 0; draft = ""
        scope.launch { delay(420); haptic.performHapticFeedback(HapticFeedbackType.LongPress); flash = p.t; delay(1900); flash = null }
    }

    val any = Timer.active || Chrono.active
    val both = Timer.active && Chrono.active
    val mode = when {
        open -> IM.Over
        Timer.done -> IM.Done
        flash != null -> IM.Success
        hub != 0 -> IM.Head
        phase == 1 && msg != null -> IM.Peek
        phase >= 2 && msg != null -> IM.Notif
        musicOpen && song != null -> IM.MusicX
        expand && any -> IM.Expand
        trackPeek && song != null -> IM.Track
        any || song != null -> IM.Pill
        else -> IM.Idle
    }
    val d = when (mode) {
        IM.Idle -> if (pressed) Dims(32.dp, 32.dp, 16.dp) else Dims(22.dp, 22.dp, 11.dp)
        IM.Pill -> {
            val base = when { both -> 172.dp; any -> 112.dp; else -> 0.dp }
            val hh = if (song != null) (if (any) base + 66.dp else 84.dp) else base
            Dims(if (pressed) 44.dp else 40.dp, if (pressed) hh + 8.dp else hh, 20.dp)
        }
        IM.Track -> Dims(232.dp, 70.dp, 35.dp)
        IM.Head -> Dims(44.dp, 44.dp, 22.dp)
        IM.Success -> Dims(250.dp, 54.dp, 27.dp)
        IM.MusicX -> Dims(268.dp, 240.dp, 38.dp)
        IM.Peek -> Dims(40.dp, 116.dp, 20.dp)
        IM.Expand -> Dims(200.dp, if (both) 236.dp else 200.dp, 36.dp)
        IM.Done -> Dims(200.dp, 196.dp, 36.dp)
        IM.Notif -> Dims(240.dp, if (phase == 3) 250.dp else 192.dp, 34.dp)
        IM.Over -> Dims(360.dp, 196.dp, 44.dp)
    }
    // tirer l'île vers le bas : elle s'étire comme un élastique, au-delà du seuil elle ouvre « Nouvelle tâche »
    var pull by remember { mutableFloatStateOf(0f) }
    val dens = LocalDensity.current
    val pullMax = with(dens) { 96.dp.toPx() }
    val pullDp = with(dens) { (pullMax * (1f - 1f / (1f + pull / pullMax))).toDp() }
    val pullP = (pull / pullMax).coerceIn(0f, 1f)
    var armed by remember { mutableStateOf(false) }
    val spr = spring<Dp>(dampingRatio = 0.72f, stiffness = 380f)
    val iwBase by animateDpAsState(d.w, spr, label = "w")
    val ihBase by animateDpAsState(d.h, spr, label = "h")
    val relax by animateDpAsState(if (pull > 0f) pullDp * 0.45f else 0.dp, if (pull > 0f) snap() else spring(dampingRatio = 0.55f, stiffness = 500f), label = "pull")
    val iw = maxOf(iwBase, if (pull > 0f) 22.dp + 22.dp * pullP else 0.dp)
    val ih = ihBase + relax
    val rad by animateDpAsState(d.r, spr, label = "r")
    val idle = mode == IM.Idle && pull == 0f
    val bg by animateColorAsState(if (idle) (if (pressed) Color(0xB3969AA0) else Color(0x8C78787E)) else Color.Black, label = "c")
    val pulse = rememberInfiniteTransition(label = "p")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "g")
    val tint = Color(song?.color ?: 0xFFFFFFFF.toInt())
    val musicy = mode == IM.MusicX || mode == IM.Track || (mode == IM.Pill && !any && song != null)
    val edgeCol by animateColorAsState(when {
        mode == IM.Done -> Orange.copy(alpha = 0.5f * glow)
        mode == IM.Success -> IslandGreen.copy(alpha = 0.55f)
        musicy && MusicHub.playing -> tint.copy(alpha = 0.32f)
        else -> Color.White.copy(alpha = 0.08f)
    }, tween(500), label = "e")
    val big = mode == IM.Expand || mode == IM.Done || mode == IM.Notif || mode == IM.Over || mode == IM.MusicX || mode == IM.Track || mode == IM.Success
    val pillMusicFrom = with(LocalDensity.current) { (ih - 72.dp).toPx() }

    // ——— panneau qui se détache de l'île ———
    val pTarget = when (hub) { 1 -> Dims(452.dp, 300.dp, 30.dp); 2 -> Dims(470.dp, 330.dp, 30.dp); else -> Dims(44.dp, 0.dp, 22.dp) }
    val pspr = spring<Dp>(dampingRatio = 0.78f, stiffness = 260f)
    val pw by animateDpAsState(pTarget.w, pspr, label = "pw")
    val ph by animateDpAsState(pTarget.h, if (hub != 0) pspr else spring(dampingRatio = 0.9f, stiffness = 420f), label = "ph")
    val headShift by animateDpAsState(if (hub != 0) 34.dp else 0.dp, pspr, label = "hs")
    val panelOn = ph > 2.dp
    val openFrac = if (pTarget.h > 0.dp) (ph / pTarget.h).coerceIn(0f, 1f) else (ph / 300.dp).coerceIn(0f, 1f)
    val contentA = ((openFrac - 0.55f) / 0.45f).coerceIn(0f, 1f)
    val gooOn = gooSupported() && (panelOn || pull > 0f || hub != 0)
    val goo = rememberGoo(with(dens) { 11.dp.toPx() })
    val gapTop = 12.dp; val gapEnd = 16.dp; val pad = 26.dp
    val headBox = maxOf(52.dp, ih); val panelGap = 6.dp

    Box(modifier.statusBarsPadding()) {
        // la matière : île + pont + panneau + goutte, dessinés ensemble puis fondus
        if (gooOn) androidx.compose.foundation.Canvas(Modifier.matchParentSize().graphicsLayer { renderEffect = goo }) {
            val right = size.width - gapEnd.toPx()
            val col = if (idle) bg.copy(alpha = 1f) else Color(0xFF050506)
            val hx = right - headShift.toPx() - iw.toPx(); val hy = gapTop.toPx()
            drawRoundRect(col, Offset(hx, hy), androidx.compose.ui.geometry.Size(iw.toPx(), ih.toPx()), androidx.compose.ui.geometry.CornerRadius(rad.toPx()))
            val cx = hx + iw.toPx() / 2
            if (pull > 0f && hub == 0) {
                val r = (5.dp + 13.dp * pullP).toPx()
                drawCircle(col, r, Offset(cx, hy + ih.toPx() + r * 0.6f + pull * 0.28f))
                drawRoundRect(col, Offset(cx - r * 0.45f, hy + ih.toPx() - 6.dp.toPx()), androidx.compose.ui.geometry.Size(r * 0.9f, pull * 0.28f + r), androidx.compose.ui.geometry.CornerRadius(r * 0.45f))
            }
            if (panelOn) {
                val pt = (gapTop + headBox + panelGap).toPx()
                drawRoundRect(col, Offset(right - pw.toPx(), pt), androidx.compose.ui.geometry.Size(pw.toPx(), ph.toPx()), androidx.compose.ui.geometry.CornerRadius(30.dp.toPx()))
                val nw = (8.dp + 14.dp * openFrac).toPx()
                drawRoundRect(col, Offset(cx - nw / 2, hy + ih.toPx() - 8.dp.toPx()), androidx.compose.ui.geometry.Size(nw, pt - hy - ih.toPx() + 22.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(nw / 2))
            }
        }
        Column(Modifier.padding(start = pad, top = gapTop, end = gapEnd, bottom = pad), horizontalAlignment = Alignment.End) {
            Box(Modifier.padding(end = headShift).sizeIn(minWidth = 52.dp, minHeight = 52.dp)
                .pointerInput(mode) {
                    detectVerticalDragGestures(
                        onDragStart = { pull = 0f; armed = false },
                        onDragEnd = { if (armed) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); setOpen(false); draft = ""; hub = 1 }; pull = 0f; armed = false },
                        onDragCancel = { pull = 0f; armed = false },
                    ) { ch, dy ->
                        if (mode == IM.MusicX || mode == IM.Over || mode == IM.Head || mode == IM.Success) return@detectVerticalDragGestures
                        ch.consume()
                        pull = (pull + dy).coerceAtLeast(0f)
                        val a = pull >= pullMax * 1.35f
                        if (a != armed) { armed = a; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    }
                }
                .pointerInput(mode, phase) {
                    detectTapGestures(
                        onPress = { if (mode == IM.Idle || mode == IM.Pill) { pressed = true; tryAwaitRelease(); pressed = false } },
                        onLongPress = { if (mode != IM.Over && mode != IM.Head) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); setOpen(true) } },
                        onTap = { off ->
                            when (mode) {
                                IM.Idle -> {}
                                IM.Pill -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (song != null && (!any || off.y > pillMusicFrom)) musicOpen = true else expand = true
                                }
                                IM.Track -> { trackPeek = false; musicOpen = true }
                                IM.MusicX -> musicOpen = false
                                IM.Expand -> expand = false
                                IM.Done -> Timer.silence(ctx)
                                IM.Peek -> phase = 3
                                IM.Notif -> phase = if (phase == 3) 0 else 3
                                IM.Over -> setOpen(false)
                                IM.Head -> hub = 0
                                IM.Success -> flash = null
                            }
                        },
                    )
                }, contentAlignment = Alignment.TopEnd) {
                Box(Modifier.size(iw, ih)
                    .graphicsLayer { val sc = if (mode == IM.Done) 1f + 0.02f * glow else 1f; scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(1f, 0f) }
                    .then(if (gooOn) Modifier else Modifier.shadow(if (big) 20.dp else 0.dp, RoundedCornerShape(rad), ambientColor = if (musicy) tint else if (mode == IM.Success) IslandGreen else Color.Black, spotColor = if (musicy) tint else if (mode == IM.Success) IslandGreen else Color.Black))
                    .clip(RoundedCornerShape(rad)).background(if (gooOn) Color.Transparent else bg)
                    .then(if (!idle && !gooOn) Modifier.border(1.dp, edgeCol, RoundedCornerShape(rad)) else Modifier), contentAlignment = Alignment.TopEnd) {
                    AnimatedContent(mode, transitionSpec = {
                        (fadeIn(tween(230, delayMillis = 100)) + scaleIn(tween(340, delayMillis = 70), initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f))) togetherWith fadeOut(tween(90))
                    }, contentAlignment = Alignment.TopEnd, label = "isl") { m ->
                        Box(Modifier.requiredSize(d.w, d.h)) {
                            when (m) {
                                IM.Idle -> {}
                                IM.Pill -> PillContent(now, both, song)
                                IM.Track -> song?.let { TrackPeek(it) }
                                IM.MusicX -> song?.let { MusicPanel(it) }
                                IM.Peek -> msg?.let { PeekContent(it) }
                                IM.Expand -> if (both) BothPanel(now) else if (Timer.active) TimerPanel(now) { expand = false } else ChronoPanel(now)
                                IM.Done -> DonePanel(glow) { Timer.silence(ctx) }
                                IM.Notif -> msg?.let { NotifPanel(it, phase == 3, onOpen = { runCatching { it.open?.send() }; phase = 0 }, onClose = { phase = 0 }) }
                                IM.Over -> IslandContent(nx, day, evs)
                                IM.Head -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (hub == 2) Ring(if (day.list.isEmpty()) 0f else day.done.toFloat() / day.list.size, IslandGreen, 20.dp, 2.5.dp, track = Color.White.copy(alpha = 0.15f))
                                    else T("+", 22.sp, C.gold, FontWeight(400))
                                }
                                IM.Success -> flash?.let { SuccessContent(it) }
                            }
                        }
                    }
                }
                // la goutte de la tirette : un « + » qui grossit et devient doré au seuil
                if (pull > 0f && hub == 0) {
                    val dropY = with(dens) { (ih.toPx() + (5.dp + 13.dp * pullP).toPx() * 0.6f + pull * 0.28f).toDp() }
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 12.dp - iw / 2, y = dropY - 12.dp).size(24.dp)
                        .graphicsLayer { alpha = pullP; val k = 0.5f + 0.5f * pullP + if (armed) 0.15f else 0f; scaleX = k; scaleY = k }
                        .clip(CircleShape).background(if (armed) C.gold else Color.Transparent), contentAlignment = Alignment.Center) {
                        T("+", 18.sp, if (armed) Color.Black else Color.White, FontWeight(500))
                    }
                }
            }
            if (panelOn) {
                Spacer(Modifier.height(panelGap))
                Box(Modifier.size(pw, ph).clip(RoundedCornerShape(30.dp)).background(if (gooOn) Color.Transparent else Color(0xFF050506))
                    .pointerInput(Unit) { detectTapGestures { } }) {
                    // verre : reflet doux en haut et liseré lumineux
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.085f), 0.25f to Color.White.copy(alpha = 0.02f), 1f to Color.Transparent)))
                    Box(Modifier.requiredSize(pTarget.w.coerceAtLeast(pw), pTarget.h.coerceAtLeast(ph)).align(Alignment.TopEnd).graphicsLayer { alpha = contentA; translationY = (1f - contentA) * 18f }) {
                        when (hub) {
                            1 -> HubCompose(draft, { draft = it }, day.open.size, onTasks = { hub = 2 }, onClose = { hub = 0 }, onSubmit = { submit() })
                            2 -> HubTasks(onNew = { draft = ""; hub = 1 }, onClose = { hub = 0 })
                        }
                    }
                }
            }
        }
        // liseré du verre sur le panneau, interrompu là où il se soude à l'île
        if (panelOn && openFrac > 0.3f) androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val right = size.width - gapEnd.toPx(); val pt = (gapTop + headBox + panelGap).toPx()
            val r = 30.dp.toPx(); val left = right - pw.toPx()
            val cx = right - headShift.toPx() - iw.toPx() / 2; val nw = 22.dp.toPx()
            val rim = Color.White.copy(alpha = 0.16f * openFrac); val sw = 1.dp.toPx()
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent, rim, rim), startX = left + r, endX = cx), Offset(left + r, pt + sw / 2), Offset(cx - nw, pt + sw / 2), sw)
            if (cx + nw < right - r) drawLine(rim, Offset(cx + nw, pt + sw / 2), Offset(right - r, pt + sw / 2), sw)
            drawArc(Brush.linearGradient(listOf(rim, Color.Transparent), Offset(left, pt), Offset(left + r, pt + r * 2)), 180f, 90f, false, Offset(left, pt), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
        }
    }
}

private val Tnum = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")

@Composable
private fun Num(s: String, col: Color, size: androidx.compose.ui.unit.TextUnit, w: Int = 600, modifier: Modifier = Modifier) =
    Text(s, color = col, fontSize = size, fontFamily = Sans, fontWeight = FontWeight(w), maxLines = 1, style = Tnum, modifier = modifier)

/** Bande verticale : l'anneau en haut, le temps dessous (minuteur puis chrono quand les deux tournent). */
@Composable
private fun PillContent(now: Long, both: Boolean, song: Track?) {
    @Composable fun one(p: Float, col: Color, s: String, run: Boolean) {
        Ring(p, col, 22.dp, 3.dp, track = col.copy(alpha = 0.2f)) { if (!run) PauseGlyph(col, 8.dp) }
        Spacer(Modifier.height(7.dp))
        Num(s, if (run) col else col.copy(alpha = 0.55f), if (s.length > 5) 9.sp else 12.sp, 600)
    }
    Column(Modifier.fillMaxSize().padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val el = Chrono.elapsed(now)
        if (Timer.active) one(Timer.progress(now), Orange, Timer.fmt(Timer.remaining(now)), Timer.running)
        if (both) { Spacer(Modifier.height(11.dp)); Box(Modifier.width(14.dp).height(1.dp).background(Color.White.copy(alpha = 0.12f))); Spacer(Modifier.height(11.dp)) }
        if (Chrono.active) one((el % 60_000) / 60_000f, ChronoC, Chrono.fmt(el), Chrono.running)
        if (song != null) {
            if (Timer.active || Chrono.active) { Spacer(Modifier.weight(1f)); Box(Modifier.width(14.dp).height(1.dp).background(Color.White.copy(alpha = 0.12f))); Spacer(Modifier.height(11.dp)) }
            Art(song, 26.dp, 8.dp)
            Spacer(Modifier.height(9.dp))
            Eq(Color(song.color), MusicHub.playing, 12.dp)
        }
    }
}

@Composable
private fun PeekContent(m: Msg) {
    Column(Modifier.fillMaxSize().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        MsgImage(m, 28.dp)
        Spacer(Modifier.height(10.dp))
        m.icon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(20.dp).clip(RoundedCornerShape(6.dp))) }
    }
}

@Composable
private fun RoundBtn(bg: Color, size: Dp = 46.dp, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.size(size).clip(CircleShape).background(bg).tap(onClick), contentAlignment = Alignment.Center, content = content)
}

// Panneaux dans l'esprit de la première île : fond noir, petit repère, grand chiffre fin, boutons ronds en bas.
private val Gray = Color(0xFF8E8E93)
private val BtnBg = Color(0xFF2C2C2E)

@Composable
private fun TimerPanel(now: Long, collapse: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(Timer.progress(now), Orange, 15.dp, 2.5.dp, track = Orange.copy(alpha = 0.22f))
            Spacer(Modifier.width(7.dp))
            T(if (Timer.running) "Minuteur" else "En pause", 13.sp, Orange, FontWeight(600), maxLines = 1)
        }
        Num(Timer.fmt(Timer.remaining(now)), Orange, 46.sp, 300, Modifier.padding(top = 4.dp))
        T("Fin à " + hm(java.time.LocalTime.now().plusSeconds(Timer.remaining(now) / 1000)), 12.sp, Gray, FontWeight(500), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundBtn(Orange.copy(alpha = 0.22f), 44.dp, { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }) {
                if (Timer.running) PauseGlyph(Orange, 17.dp) else Icon(Icons.Default.PlayArrow, null, tint = Orange, modifier = Modifier.size(24.dp))
            }
            RoundBtn(BtnBg, 44.dp, { Timer.add(ctx, 60_000) }) { T("+1", 13.sp, Color.White, FontWeight(700)) }
            RoundBtn(Color(0xFF3A3A3C), 44.dp, { Timer.stop(ctx); collapse() }) { CloseGlyph(Color.White, 14.dp) }
        }
    }
}

@Composable
private fun ChronoPanel(now: Long) {
    val ctx = LocalContext.current
    val el = Chrono.elapsed(now)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring((el % 60_000) / 60_000f, ChronoC, 15.dp, 2.5.dp, track = ChronoC.copy(alpha = 0.2f))
            Spacer(Modifier.width(7.dp))
            T(if (Chrono.running) "Chronomètre" else "En pause", 13.sp, ChronoC, FontWeight(600), maxLines = 1)
        }
        Num(Chrono.fmt(el, true), Color.White, if (el >= 3_600_000) 32.sp else 40.sp, 300, Modifier.padding(top = 4.dp))
        val last = Chrono.laps.lastOrNull()
        T(if (last != null) "Tour ${Chrono.laps.size} · ${Chrono.fmt(last, true)}" else " ", 12.sp, Gray, FontWeight(500), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RoundBtn(Color.White.copy(alpha = 0.14f), 44.dp, { if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx) }) {
                if (Chrono.running) PauseGlyph(Color.White, 17.dp) else Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            RoundBtn(BtnBg, 44.dp, { if (Chrono.running) Chrono.lap(ctx) else Chrono.reset(ctx) }) { T(if (Chrono.running) "Tour" else "Zéro", 11.sp, Color.White, FontWeight(700)) }
        }
    }
}

@Composable
private fun BothPanel(now: Long) {
    val ctx = LocalContext.current
    val el = Chrono.elapsed(now)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
        listOf(0, 1).forEach { i ->
            val col = if (i == 0) Orange else ChronoC
            val run = if (i == 0) Timer.running else Chrono.running
            if (i == 1) Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.08f)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    T(if (i == 0) "Minuteur" else "Chronomètre", 12.sp, col, FontWeight(600))
                    Num(if (i == 0) Timer.fmt(Timer.remaining(now)) else Chrono.fmt(el, true), if (i == 0) Orange else Color.White, 30.sp, 300)
                }
                RoundBtn(if (i == 0) Orange.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.14f), 40.dp, { if (i == 0) { if (run) Timer.pause(ctx) else Timer.resume(ctx) } else { if (run) Chrono.pause(ctx) else Chrono.start(ctx) } }) {
                    if (run) PauseGlyph(if (i == 0) Orange else Color.White, 15.dp) else Icon(Icons.Default.PlayArrow, null, tint = if (i == 0) Orange else Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun DonePanel(glow: Float, dismiss: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Ring(1f, Orange, 52.dp, 5.dp) { Num("0:00", Orange, 12.sp, 700) }
        Spacer(Modifier.height(12.dp))
        T("Minuteur", 13.sp, Gray, FontWeight(600))
        T("Terminé", 28.sp, Color.White, FontWeight(600), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().height(42.dp).clip(CircleShape).background(Orange).tap(dismiss), contentAlignment = Alignment.Center) { T("OK", 15.sp, Color.Black, FontWeight(700)) }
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
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                MsgImage(m, 40.dp)
                if (m.avatar != null && m.icon != null) androidx.compose.foundation.Image(m.icon.asImageBitmap(), null, Modifier.size(16.dp).align(Alignment.BottomEnd).clip(RoundedCornerShape(5.dp)).border(1.5.dp, Color.Black, RoundedCornerShape(5.dp)))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                T(m.title.ifBlank { m.app }, 15.sp, Color.White, FontWeight(600), maxLines = 1)
                T("${m.app} · maintenant", 11.sp, Gray, FontWeight(500), maxLines = 1)
            }
        }
        T(m.text, 13.sp, Color.White.copy(alpha = 0.86f), maxLines = if (pinned) 4 else 3, lineHeight = 18.sp, modifier = Modifier.padding(top = 10.dp))
        if (pinned) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).height(36.dp).clip(CircleShape).background(Color.White).tap(onOpen), contentAlignment = Alignment.Center) { T("Ouvrir", 13.sp, Color.Black, FontWeight(600), maxLines = 1) }
                Box(Modifier.weight(1f).height(36.dp).clip(CircleShape).background(BtnBg).tap(onClose), contentAlignment = Alignment.Center) { T("Fermer", 13.sp, Color.White, FontWeight(600)) }
            }
        }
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


// ——— Musique ———

@Composable
private fun Art(t: Track, size: Dp, r: Dp) {
    if (t.art != null) androidx.compose.foundation.Image(t.art.asImageBitmap(), null, Modifier.size(size).clip(RoundedCornerShape(r)), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
    else Box(Modifier.size(size).clip(RoundedCornerShape(r)).background(Color(0xFF2C2C2E)), contentAlignment = Alignment.Center) {
        t.appIcon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(size * 0.6f).clip(RoundedCornerShape(r / 2))) }
    }
}

/** Égaliseur : quatre barres qui dansent à des rythmes différents, figées et basses en pause. */
@Composable
private fun Eq(col: Color, playing: Boolean, h: Dp, bar: Dp = 3.dp) {
    val tr = rememberInfiniteTransition(label = "eq")
    val speeds = listOf(430, 610, 370, 520)
    Row(Modifier.height(h), horizontalArrangement = Arrangement.spacedBy(bar * 0.7f), verticalAlignment = Alignment.CenterVertically) {
        speeds.forEachIndexed { i, ms ->
            val v by tr.animateFloat(0.25f, 1f, infiniteRepeatable(tween(ms, delayMillis = i * 60), RepeatMode.Reverse), label = "b$i")
            val f by androidx.compose.animation.core.animateFloatAsState(if (playing) v else 0.22f, tween(if (playing) 60 else 300), label = "f$i")
            Box(Modifier.width(bar).fillMaxHeight(f).clip(CircleShape).background(col))
        }
    }
}

@Composable
private fun SkipGlyph(next: Boolean, col: Color, size: Dp) {
    androidx.compose.foundation.Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val path = androidx.compose.ui.graphics.Path()
        fun tri(x0: Float, x1: Float) { path.moveTo(x0, h * .18f); path.lineTo(x1, h * .5f); path.lineTo(x0, h * .82f); path.close() }
        if (next) { tri(w * .08f, w * .5f); tri(w * .46f, w * .88f) } else { tri(w * .92f, w * .5f); tri(w * .54f, w * .12f) }
        drawPath(path, col)
        val bx = if (next) w * .86f else w * .04f
        drawRoundRect(col, Offset(bx, h * .18f), androidx.compose.ui.geometry.Size(w * .1f, h * .64f), androidx.compose.ui.geometry.CornerRadius(w * .05f))
    }
}

private fun mmss(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

/** Aperçu quand le morceau change : pochette, titre, artiste, puis l'île se replie. */
@Composable
private fun TrackPeek(t: Track) {
    Row(Modifier.fillMaxSize().padding(start = 12.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(t, 46.dp, 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            T(t.title, 14.sp, Color.White, FontWeight(600), maxLines = 1)
            T(t.artist.ifBlank { t.app }, 12.sp, Gray, FontWeight(500), maxLines = 1)
        }
        Spacer(Modifier.width(10.dp))
        Eq(Color(t.color), MusicHub.playing, 16.dp)
    }
}

/** Grand panneau musique : la pochette teinte l'île, barre de lecture qu'on fait glisser, glisser la pochette change de morceau. */
@Composable
private fun MusicPanel(t: Track) {
    val haptic = LocalHapticFeedback.current
    val col = Color(t.color)
    var pos by remember { mutableLongStateOf(MusicHub.position()) }
    var drag by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(t.key) { while (true) { pos = MusicHub.position(); delay(250) } }
    val dur = t.duration
    val frac = drag ?: if (dur > 0) pos.toFloat() / dur else 0f
    val barH by animateDpAsState(if (drag != null) 8.dp else 4.dp, label = "bh")
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(col.copy(alpha = 0.30f), col.copy(alpha = 0.06f), Color.Transparent)))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            var dx by remember { mutableFloatStateOf(0f) }
            Row(Modifier.fillMaxWidth().pointerInput(t.key) {
                detectHorizontalDragGestures(
                    onDragEnd = { if (dx < -60f) MusicHub.next() else if (dx > 60f) MusicHub.prev(); if (kotlin.math.abs(dx) > 60f) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); dx = 0f },
                    onDragCancel = { dx = 0f },
                ) { _, d -> dx += d }
            }.graphicsLayer { translationX = dx * 0.35f; alpha = 1f - (kotlin.math.abs(dx) / 600f).coerceAtMost(0.4f) }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.tap { MusicHub.open() }) {
                    Art(t, 58.dp, 14.dp)
                    t.appIcon?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.size(18.dp).align(Alignment.BottomEnd).offset(4.dp, 4.dp).clip(RoundedCornerShape(5.dp)).border(1.5.dp, Color.Black, RoundedCornerShape(5.dp))) }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T(t.title, 16.sp, Color.White, FontWeight(600), maxLines = 1)
                    T(t.artist.ifBlank { t.app }, 13.sp, Color.White.copy(alpha = 0.6f), FontWeight(500), maxLines = 1)
                }
                Spacer(Modifier.width(8.dp))
                Eq(col, MusicHub.playing, 20.dp)
            }
            Spacer(Modifier.weight(1f))
            if (dur > 0) {
                BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp).pointerInput(t.key) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                        onDragEnd = { drag?.let { MusicHub.seek((it * dur).toLong()); pos = (it * dur).toLong() }; drag = null },
                        onDragCancel = { drag = null },
                    ) { ch, _ -> drag = (ch.position.x / size.width).coerceIn(0f, 1f) }
                }, contentAlignment = Alignment.CenterStart) {
                    Box(Modifier.fillMaxWidth().height(barH).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                        Box(Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(if (drag != null) Color.White else Color.White.copy(alpha = 0.85f)))
                    }
                }
                val shown = drag?.let { (it * dur).toLong() } ?: pos
                Row(Modifier.fillMaxWidth()) {
                    Num(mmss(shown), Color.White.copy(alpha = 0.55f), 11.sp, 600)
                    Spacer(Modifier.weight(1f))
                    Num("−" + mmss(dur - shown), Color.White.copy(alpha = 0.55f), 11.sp, 600)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).clip(CircleShape).tap { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); MusicHub.prev() }, contentAlignment = Alignment.Center) { SkipGlyph(false, Color.White, 26.dp) }
                Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).tap { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); MusicHub.toggle() }, contentAlignment = Alignment.Center) {
                    if (MusicHub.playing) PauseGlyph(Color.White, 22.dp) else Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Box(Modifier.size(48.dp).clip(CircleShape).tap { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); MusicHub.next() }, contentAlignment = Alignment.Center) { SkipGlyph(true, Color.White, 26.dp) }
            }
        }
    }
}
