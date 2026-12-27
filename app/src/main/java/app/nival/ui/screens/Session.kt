package app.nival.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nival.R
import app.nival.data.Climb
import app.nival.data.Everything
import app.nival.data.Extra
import app.nival.data.F
import app.nival.data.Json
import app.nival.data.SportKind
import app.nival.data.Stats
import app.nival.data.SwimSet
import app.nival.data.TrackPoint
import app.nival.data.UserPreferences
import app.nival.data.Workout
import app.nival.engine.Live
import app.nival.engine.PhaseKind
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.elapsed
import app.nival.ui.kit.Bar
import app.nival.ui.kit.Field
import app.nival.ui.kit.Gap
import app.nival.ui.kit.HoldButton
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.LakeScene
import app.nival.ui.kit.Landscape
import app.nival.ui.kit.Mini
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Scale
import app.nival.ui.kit.Segments
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.Title
import app.nival.ui.kit.TrackScene
import app.nival.ui.kit.Txt
import app.nival.ui.kit.ambientTime
import app.nival.ui.kit.pane
import app.nival.ui.kit.tap
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlin.math.cos
import kotlin.math.max

fun extraOf(w: Workout): Extra = runCatching { Json.decodeFromString<Extra>(w.extra) }.getOrDefault(Extra())

val STROKES = listOf("Crawl", "Brasse", "Dos", "Papillon")
val BLOC = listOf("3", "4", "5", "5+", "6A", "6A+", "6B", "6B+", "6C", "6C+", "7A", "7A+", "7B", "7B+", "7C", "8A")
val VOIE = listOf("3", "4", "4+", "5a", "5b", "5c", "6a", "6a+", "6b", "6b+", "6c", "6c+", "7a", "7a+", "7b", "7c", "8a")

/** La séance en cours, plein écran. */
@Composable
fun SessionScreen(m: Model, d: Everything, l: Live, prefs: UserPreferences) {
    val tone = LocalTone.current; val motion = LocalMotion.current; val h = LocalHaptics.current; val t by elapsed(m, l.ticker); val running = l.ticker.running
    var locked by remember { mutableStateOf(false) }; var map by remember { mutableStateOf(false) }
    val plan = l.intervals; val phase = plan?.at(t); val total = l.plannedMs
    val view = LocalView.current
    DisposableEffect(prefs.keepScreenOn, running) { view.keepScreenOn = prefs.keepScreenOn && running; onDispose { view.keepScreenOn = false } }
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(l.laps.size) { if (l.laps.isNotEmpty()) { pulse.snapTo(1f); pulse.animateTo(0f, tween(900)) } }
    // Changement de phase : l'écran prend une autre lumière, l'appareil vibre (le service s'en charge aussi verrouillé).
    val veil by animateColorAsState(when (phase?.kind) { PhaseKind.WORK -> Color(0x66E58AA0); PhaseKind.REST -> Color(0x73BFD9EF); PhaseKind.WARMUP, PhaseKind.COOL -> Color(0x4DF5D4C0); else -> Color.Transparent }, tween(700), label = "phase")

    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFFDDE5F2)) }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } }) {
        val track = l.kind == SportKind.DISTANCE || l.kind == SportKind.SKI || plan != null
        if (track) TrackScene({ if (total > 0) t / total.toFloat() else (t % 3_600_000L) / 3_600_000f }, { pulse.value })
        else Landscape(if (l.kind == SportKind.SWIM) R.drawable.bg_eau else R.drawable.bg_bilan)
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(veil) })
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                Round(Ic.Down, "Réduire la séance", plain = true, size = 44.dp) { m.immersed = false }
                Icon(Ic.of(d.sport(l.sportId)?.icon ?: "star"), 28.dp, tone.title); Spacer(Modifier.width(12.dp)); Txt(phase?.kind?.label ?: l.type, T.Item, tone.text, Modifier.weight(1f), 1, glow = true)
                Round(Ic.Lock, "Verrouiller l’écran") { h.confirm(); locked = true }
            }
            Spacer(Modifier.weight(if (track) 1.12f else .3f))
            if (!track) Mini(d.sport(l.sportId)?.art ?: "chrono", Modifier.fillMaxWidth().height(150.dp))
            if (plan != null && phase != null) {
                val left = if (phase.kind == PhaseKind.OVER) 0 else phase.startMs + phase.lengthMs - t
                if (phase.kind == PhaseKind.OVER) Txt("Fractionné terminé, le chrono continue", T.Label, tone.soft, glow = true)
                else Txt(if (phase.round > 0) "${phase.round} sur ${plan.rounds}" else "Total ${F.chrono(t)}", T.Body, glow = true)
                Chrono(if (phase.kind == PhaseKind.OVER) t else left + 999, running)
            } else { Chrono(t, running); if (total > 0) Txt("sur ${F.dur((total / 60_000).toInt())}", T.Body, glow = true) }
            Gap(10.dp)
            when (l.kind) {
                SportKind.DISTANCE, SportKind.SKI -> Distance(m, l, t, total)
                SportKind.SWIM -> Swim(m, l, t); SportKind.CLIMB -> Climbing(m, l); else -> Rounds(m, l, t, total)
            }
            Spacer(Modifier.weight(.36f))
            AnimatedVisibility(!running) { HoldButton("Maintenir pour terminer", Modifier.padding(horizontal = 24.dp).padding(bottom = 16.dp).testTag("terminer"), 800, Ic.Flag) { m.finish() } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                Round(Ic.Flag, "Noter un tour", size = 66.dp, icon = 28.dp) { h.confirm(); m.engine.lap(); m.say("Tour ${l.laps.size + 1} · ${F.chrono(t - (l.laps.lastOrNull()?.activeMs ?: 0))}") }
                val big by animateFloatAsState(if (running) 1f else 1.05f, label = "pause")
                Box(Modifier.size(98.dp).graphicsLayer { scaleX = big; scaleY = big }.testTag("pause").tap(if (running) "Mettre en pause" else "Reprendre", depth = .06f, haptic = false) { h.confirm(); if (running) m.engine.pause() else m.engine.resume() }.drawBehind {
                    val c = center; val r = size.width / 2
                    for (i in 1..6) drawCircle(Color(0xFF4A0720).copy(alpha = .035f), r + i * 2.dp.toPx(), c + Offset(0f, i * 2.dp.toPx()))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFB02A50), Color(0xFF7A0D30), Color(0xFF540822)), Offset(c.x, c.y - r * .55f), r * 1.7f), r)
                    drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = .45f), Color.Transparent), 0f, r * .95f), Offset(c.x - r * .62f, r * .07f), Size(r * 1.24f, r * .72f))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xCCFFD9DC), Color(0x33FFB9C2), Color(0x99FFC9CE))), r - .8.dp.toPx(), style = Stroke(1.6.dp.toPx()))
                }, Alignment.Center) { Icon(if (running) Ic.Pause else Ic.Play, 40.dp, C.Ivory, stroke = 3.2f) }
                if (l.kind == SportKind.DISTANCE || l.kind == SportKind.SKI) Round(Ic.Pin, "Voir le tracé", size = 66.dp, icon = 28.dp) { map = !map }
                else Round(Ic.Timer, "Lancer un minuteur", size = 66.dp, icon = 28.dp) { m.open(Sheet.Timer) }
            }
        }
        AnimatedVisibility(map, enter = fadeIn(), exit = fadeOut()) { MapPanel(m, l.uid, l.gps) { map = false } }
        AnimatedVisibility(locked, enter = fadeIn(), exit = fadeOut()) { Lock(F.chrono(t)) { locked = false } }
    }
}

/** Grand chrono : chaque chiffre roule seul, les deux-points respirent, la teinte glisse de l'encre au bordeaux. */
@Composable
fun Chrono(ms: Long, running: Boolean, modifier: Modifier = Modifier) {
    val text = F.chrono(ms); val motion = LocalMotion.current; val time = ambientTime(running && motion.ambient); val style = if (text.length > 5) T.Big else T.Huge
    Row(modifier.testTag("chrono").semantics(mergeDescendants = true) { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
        text.split(':').let { parts -> parts.forEachIndexed { i, p ->
            if (i > 0) Txt(":", style, lerp(C.Ink, C.Bordeaux, .5f), Modifier.graphicsLayer { alpha = if (running) .72f + .28f * cos(time.value * 3.14f) else .55f })
            val k = if (parts.size < 2) 1f else i / (parts.size - 1f); Rolling(p, style.copy(fontFeatureSettings = "tnum,lnum"), color = { lerp(C.Ink, C.Bordeaux, k * .85f + .1f) })
        } }
    }
}

@Composable
private fun Figure(value: String, unit: String, label: String) {
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value $unit" }, verticalAlignment = Alignment.Bottom) { Txt(value, T.Head, maxLines = 1, glow = true); Txt(" $unit", T.Action, modifier = Modifier.padding(bottom = 4.dp), maxLines = 1, glow = true) }
}

@Composable
private fun Distance(m: Model, l: Live, t: Long, total: Long) {
    val tone = LocalTone.current; val far = l.distance
    if (l.kind == SportKind.SKI) Stepper("${l.extra.runs ?: 0}", if ((l.extra.runs ?: 0) > 1) "descentes" else "descente", "les descentes", Modifier.padding(horizontal = 60.dp).fillMaxWidth(), onMinus = { m.engine.note { it.copy(runs = ((it.runs ?: 0) - 1).coerceAtLeast(0)) } }) { m.engine.note { it.copy(runs = (it.runs ?: 0) + 1) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        Figure(if (l.gps) F.km(l.distanceM) else "—", "km", "Distance"); Bar(38.dp)
        if (l.sportId == "velo" || l.kind == SportKind.SKI) Figure(F.speed(t, far) ?: "—", "km/h", "Vitesse moyenne") else Figure(F.pace(t, far) ?: "—", "/km", "Allure moyenne")
    }
    Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(52.dp).pane(26.dp).padding(horizontal = 20.dp), Arrangement.Center, Alignment.CenterVertically) {
        when {
            !l.gps -> Txt("GPS coupé · distance à noter à la fin", T.Label, tone.soft, maxLines = 1)
            far == null -> Txt("Recherche du signal GPS…", T.Label, tone.soft, maxLines = 1)
            l.laps.isNotEmpty() -> { val a = l.laps.last(); val b = l.laps.getOrNull(l.laps.size - 2); Txt("Tour ${l.laps.size}", T.Label); Spacer(Modifier.width(14.dp)); Txt(F.chrono(a.activeMs - (b?.activeMs ?: 0)), T.Item, tone.accent); if (l.ascentM >= 1) Txt("   D+ ${l.ascentM.toInt()} m", T.Label, tone.soft) }
            total > t -> { Txt("Temps restant", T.Body); Spacer(Modifier.width(16.dp)); Txt(F.chrono(total - t), T.Item, tone.accent) }
            else -> Txt("Durée prévue atteinte", T.Label, tone.accent)
        }
    }
}

@Composable
private fun Swim(m: Model, l: Live, t: Long) {
    val x = l.extra; val pool = x.poolM ?: 25; val last = x.series.lastOrNull(); val stroke = last?.stroke ?: STROKES[0]; val tone = LocalTone.current
    fun edit(f: (List<SwimSet>) -> List<SwimSet>) = m.engine.note { it.copy(poolM = it.poolM ?: 25, series = f(it.series.ifEmpty { listOf(SwimSet(0, STROKES[0])) })) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) { Figure("${x.lengths * pool}", "m", "Distance"); Bar(38.dp); Figure("${x.lengths}", if (x.lengths > 1) "longueurs" else "longueur", "Longueurs") }
    Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(10.dp)) {
        Segments(STROKES, STROKES.indexOf(stroke), height = 44.dp, style = T.Small) { i -> edit { s -> if (s.last().lengths == 0) s.dropLast(1) + s.last().copy(stroke = STROKES[i]) else s + SwimSet(0, STROKES[i]) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper("${last?.lengths ?: 0}", "long.", "les longueurs", Modifier.weight(1.3f), onMinus = { edit { s -> s.dropLast(1) + s.last().copy(lengths = (s.last().lengths - 1).coerceAtLeast(0)) } }) { edit { s -> s.dropLast(1) + s.last().copy(lengths = s.last().lengths + 1) } }
            Soft("Bassin $pool m", Modifier.weight(1f), height = 60.dp) { m.engine.note { it.copy(poolM = if (pool == 25) 50 else 25) } }
        }
        Soft(if (x.series.size > 1) "Série ${x.series.size} · nouvelle série" else "Nouvelle série et repos", Modifier.fillMaxWidth(), Ic.Plus) { edit { s -> if (s.last().lengths == 0) s else s + SwimSet(0, stroke) }; m.engine.startTimer(30_000, true); m.open(Sheet.Timer) }
    }
}

@Composable
private fun Climbing(m: Model, l: Live) {
    var bloc by remember { mutableStateOf(l.type != "Voie") }; val list = if (bloc) BLOC else VOIE; var g by remember(bloc) { mutableIntStateOf(3) }; var tries by remember { mutableIntStateOf(1) }; val tone = LocalTone.current; val h = LocalHaptics.current
    fun note(sent: Boolean) { h.confirm(); m.engine.note { it.copy(climbs = it.climbs + Climb(list[g], if (bloc) "Bloc" else "Voie", tries, sent)) }; tries = 1 }
    Column(Modifier.padding(horizontal = 24.dp), Arrangement.spacedBy(10.dp)) {
        Segments(listOf("Bloc", "Voie"), if (bloc) 0 else 1, height = 44.dp) { bloc = it == 0 }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper(list[g], "", "la cotation", Modifier.weight(1f), onMinus = { g = (g - 1).coerceAtLeast(0) }) { g = (g + 1).coerceAtMost(list.lastIndex) }
            Stepper("$tries", if (tries > 1) "essais" else "essai", "les essais", Modifier.weight(1f), onMinus = { tries = (tries - 1).coerceAtLeast(1) }) { tries++ }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Soft("Réussi", Modifier.weight(1f), Ic.Check) { note(true) }; Soft("Pas encore", Modifier.weight(1f)) { note(false) } }
        val c = l.extra.climbs; if (c.isNotEmpty()) Txt("${c.count { it.sent }} réussis sur ${c.size} · dernier : ${c.last().grade}", T.Label, tone.soft, Modifier.align(Alignment.CenterHorizontally), glow = true)
    }
}

@Composable
private fun Rounds(m: Model, l: Live, t: Long, total: Long) {
    val tone = LocalTone.current
    if (l.kind == SportKind.ROUNDS) Stepper("${l.extra.rounds ?: 0}", if ((l.extra.rounds ?: 0) > 1) "rounds" else "round", "les rounds", Modifier.padding(horizontal = 60.dp).fillMaxWidth(), onMinus = { m.engine.note { it.copy(rounds = ((it.rounds ?: 0) - 1).coerceAtLeast(0)) } }) { m.engine.note { it.copy(rounds = (it.rounds ?: 0) + 1) } }
    Gap(12.dp)
    Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(52.dp).pane(26.dp).padding(horizontal = 20.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (total > t) { Txt("Temps restant", T.Body); Spacer(Modifier.width(16.dp)); Txt(F.chrono(total - t), T.Item, tone.accent) } else Txt(if (total > 0) "Durée prévue atteinte" else "Séance libre", T.Label, tone.accent)
    }
}

/** Écran verrouillé contre les appuis involontaires : seul un maintien le libère. */
@Composable
private fun Lock(time: String, onOpen: () -> Unit) {
    Column(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFA240A1B)) }.pointerInput(Unit) { awaitEachGesture { awaitFirstDown().consume(); while (true) { val e = awaitPointerEvent(); e.changes.forEach { it.consume() }; if (e.changes.none { it.pressed }) break } } }.statusBarsPadding().navigationBarsPadding().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Ic.Lock, 34.dp, C.Peach); Gap(18.dp); Txt(time, T.Huge.copy(fontFeatureSettings = "tnum,lnum"), C.Peach); Gap(8.dp); Txt("Écran verrouillé, la séance continue", T.Label, Color(0xFFDCC3C6)); Gap(40.dp)
        HoldButton("Maintenir pour déverrouiller", warm = true, onDone = onOpen)
    }
}

@Composable
private fun MapPanel(m: Model, uid: String, gps: Boolean, onClose: () -> Unit) {
    val pts by remember(uid) { m.dao.points(uid) }.collectAsStateWithLifecycle(emptyList())
    Box(Modifier.fillMaxSize().tap(depth = 0f, haptic = false, onClick = onClose).drawBehind { drawRect(Color(0x66313B5A)) }, Alignment.Center) {
        Column(Modifier.padding(24.dp).fillMaxWidth().pane(30.dp, Color(0xFFF2F4FA)).background(Color(0xFFF2F4FA), androidx.compose.foundation.shape.RoundedCornerShape(30.dp)).padding(20.dp)) {
            Title("Mon tracé", style = T.Item); Gap(10.dp)
            if (pts.size < 2) Txt(if (gps) "Le tracé se dessine dès les premiers mètres captés." else "Le GPS est coupé pour cette séance.", T.Label, LocalTone.current.soft, Modifier.padding(vertical = 40.dp)) else Route(pts, Modifier.fillMaxWidth().height(320.dp))
            Txt("Tracé seul, sans fond de carte : aucune position ne quitte le téléphone.", T.Tiny, LocalTone.current.soft)
        }
    }
}

/** Trace GPS dessinée à l'échelle, sans carte en ligne. */
@Composable
fun Route(pts: List<TrackPoint>, modifier: Modifier = Modifier) {
    val tone = LocalTone.current
    Spacer(modifier.semantics { contentDescription = "Tracé du parcours, ${pts.size} points" }.drawWithCache {
        val k = cos(Math.toRadians(pts.first().lat)); val xs = pts.map { it.lon * k }; val ys = pts.map { -it.lat }
        val x0 = xs.min(); val y0 = ys.min(); val s = max(xs.max() - x0, ys.max() - y0).coerceAtLeast(1e-5); val pad = 16.dp.toPx(); val z = (minOf(size.width, size.height) - 2 * pad) / s
        val ox = (size.width - (xs.max() - x0) * z) / 2; val oy = (size.height - (ys.max() - y0) * z) / 2
        fun at(i: Int) = Offset(((xs[i] - x0) * z + ox).toFloat(), ((ys[i] - y0) * z + oy).toFloat())
        val p = Path(); pts.indices.forEach { i -> val o = at(i); if (i == 0 || pts[i].segment != pts[i - 1].segment) p.moveTo(o.x, o.y) else p.lineTo(o.x, o.y) }
        onDrawBehind {
            for (i in 1..5) { drawLine(tone.line.copy(alpha = .10f), Offset(0f, size.height * i / 6), Offset(size.width, size.height * i / 6), 1f); drawLine(tone.line.copy(alpha = .10f), Offset(size.width * i / 6, 0f), Offset(size.width * i / 6, size.height), 1f) }
            drawPath(p, Color.White, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)); drawPath(p, Brush.linearGradient(listOf(C.Ruby, C.Deep)), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color.White, 6.dp.toPx(), at(0)); drawCircle(C.Ruby, 4.dp.toPx(), at(0)); val e = at(pts.lastIndex); drawCircle(Color.White, 8.dp.toPx(), e); drawCircle(C.Deep, 6.dp.toPx(), e)
        }
    })
}

/** Après la séance : un ressenti, un verre d'eau, l'heure du coucher. Puis on maintient pour ranger. */
@Composable
fun SummaryScreen(m: Model, d: Everything, first: Workout) {
    val tone = LocalTone.current; val motion = LocalMotion.current; val time = ambientTime(motion.ambient); val w = d.workouts.firstOrNull { it.uid == first.uid } ?: first; val sport = d.sport(w.sportId)
    var effort by remember { mutableStateOf(w.effort) }; var km by remember { mutableStateOf("") }; val asks = sport?.kind == SportKind.DISTANCE && w.distanceM == null
    val water = d.waterOn(m.today).sumOf { it.ml }; val v = d.containers.getOrNull(m.vessel) ?: d.containers.firstOrNull(); val feel = d.feelings.firstOrNull { it.day == m.today.toString() }; val sets = d.sets.count { it.workoutId == w.id }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitEachGesture { awaitFirstDown(false) } }) {
        LakeScene({ time.value }, veil = { .18f })
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Gap(16.dp); app.nival.ui.kit.Brand(); Gap(10.dp); Title("Bien joué"); Gap(150.dp)
            Row(Modifier.fillMaxWidth().heightIn(min = 84.dp).pane(26.dp).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(50.dp).pane(25.dp), Alignment.Center) { Icon(Ic.Check, 26.dp, C.Ivory, stroke = 2f) }; Spacer(Modifier.width(18.dp))
                Column { Txt("${sport?.name ?: "Séance"} · ${w.type}", T.Action, maxLines = 1); Txt(listOfNotNull(w.distanceM?.let { "${F.km(it)} km" }, F.dur(Stats.minutes(w)), sets.takeIf { it > 0 }?.let { F.many(it, "série") }, F.pace(w.activeMs, w.distanceM)?.takeIf { sport?.kind == SportKind.DISTANCE && w.sportId != "velo" }?.let { "$it/km" }).joinToString(" · "), T.Label, tone.soft) }
            }
            if (asks) { Gap(18.dp); Field(km, "Distance parcourue (facultatif)", hint = "6,2 km", number = true) { km = it } }
            Gap(26.dp); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Effort ressenti", T.Action); Txt(effort?.let { "$it/10" } ?: "—", T.Action) }
            Scale(effort, 10, "Effort ressenti") { effort = it }; Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Txt("Facile", T.Small, tone.soft); Txt("Difficile", T.Small, tone.soft) }
            if ((effort ?: 0) >= 9) Txt("Effort très élevé : prévois du repos demain. Une douleur qui persiste mérite l’avis d’un adulte ou d’un médecin.", T.Small, tone.soft, Modifier.padding(top = 10.dp))
            Gap(24.dp)
            Row(Modifier.fillMaxWidth().height(64.dp).pane(32.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.Drop, 26.dp, tone.title); Spacer(Modifier.width(14.dp)); Txt("Eau", T.Action, modifier = Modifier.weight(1f)); Rolling(F.liters(water) + " L", T.Action, color = { tone.text }); Spacer(Modifier.width(14.dp))
                Box(Modifier.height(48.dp).tap("Ajouter ${v?.ml ?: 250} ml") { m.addWater(v?.ml ?: 250, v?.name ?: "Verre") }.pane(24.dp, Color(0xE6F5CFC6)).padding(horizontal = 18.dp), Alignment.Center) { Txt("+ ${v?.ml ?: 250} ml", T.Action, C.Deep) }
            }
            Gap(8.dp)
            Row(Modifier.fillMaxWidth().height(64.dp).tap("Coucher prévu") { m.open(Sheet.SleepGoal) }.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Ic.Moon, 26.dp, tone.title); Spacer(Modifier.width(14.dp)); Txt("Coucher prévu", T.Action, modifier = Modifier.weight(1f)); Txt(F.clock(feel?.bedPlanMin ?: d.profile.usualBedMin), T.Action); Spacer(Modifier.width(12.dp)); Icon(Ic.Pencil, 20.dp, tone.title) }
            Gap(20.dp)
            HoldButton("Maintenir pour valider", Modifier.testTag("ranger"), 800, warm = true) {
                val far = km.replace(',', '.').toDoubleOrNull()?.takeIf { it in .05..500.0 }
                m.saveWorkout(w.copy(effort = effort, distanceM = w.distanceM ?: far?.times(1000))); m.finished = null
            }
            Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), Alignment.Center) { Txt("Supprimer cette séance", T.Label, tone.soft, Modifier.tap { m.finished = null; m.removeWorkout(w) }.padding(12.dp)) }
        }
    }
}
