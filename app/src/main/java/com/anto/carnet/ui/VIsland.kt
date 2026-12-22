package com.anto.carnet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.anto.carnet.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val Amber = Color(0xFFF2A93B)
private val Espresso = Color(0xFF100D0A)

enum class FlashKind { DONE, DAY, NOTE, INFO }
data class Flash(val kind: FlashKind, val title: String, val sub: String = "", val action: String = "", val ms: Long = 2600, val at: Long = System.nanoTime(), val onAction: () -> Unit = {})

/** Tout ce que l'île doit savoir. Les écrans lui parlent, elle décide quoi montrer. */
object Isle {
    var flash by mutableStateOf<Flash?>(null)
    var remind by mutableStateOf(listOf<Task>())
    /** rappels passés sans réponse : gardent la petite pastille terracotta */
    var waiting by mutableStateOf(setOf<String>())
    var panel by mutableStateOf(false)
    /** place occupée en haut à droite, pour que les en-têtes s'écartent */
    var width by mutableStateOf(40.dp)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun say(f: Flash) { flash = f }
    fun demo() { scope.launch { delay(5000); remind = remind + Task(id = "demo", t = "Réviser l’anglais", f = "École", due = today(), time = "07:00") } }
}

/** Validation d'une tâche : l'animation joue, puis la tâche change vraiment d'état. Un second appui annule. */
object Finish {
    val pending = mutableStateMapOf<String, Boolean>()
    private val jobs = HashMap<String, Job>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun toggle(t: Task) {
        jobs.remove(t.id)?.let { it.cancel(); pending.remove(t.id); return }
        if (t.d) { Store.toggle(t.id); return }
        pending[t.id] = true
        jobs[t.id] = scope.launch { delay(500); jobs.remove(t.id); commit(t.id); pending.remove(t.id) }
    }

    fun commit(id: String) {
        val t = Store.state.tasks.firstOrNull { it.id == id } ?: return
        if (t.d) return
        val inDay = Store.day().list.any { it.id == id }
        Store.toggle(id)
        Isle.waiting = Isle.waiting - id
        val undo = { if (Store.state.tasks.firstOrNull { it.id == id }?.d == true) Store.toggle(id) }
        val day = Store.day()
        Isle.say(if (inDay && day.open.isEmpty()) Flash(FlashKind.DAY, "Journée terminée", "${day.list.size} sur ${day.list.size}", "Annuler", 4200, onAction = undo)
        else Flash(FlashKind.DONE, t.t, "Terminée", "Annuler", 3200, onAction = undo))
    }
}

private enum class VM { A, LIVE, FLASH, REMIND, ALARM, PANEL }
private data class VD(val w: Dp, val h: Dp, val r: Dp)

/**
 * L'île du mode vertical : un seul conteneur, toujours monté, qui change de géométrie.
 * Le contenu se fond à l'intérieur ; la forme, elle, n'est jamais remplacée.
 */
@Composable
fun VIsland(onSettings: () -> Unit, onNewTask: () -> Unit, onOpenTask: (Task) -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    LiveGuard()

    // rappels : on relit les échéances chaque seconde, chaque échéance ne sort qu'une fois
    LaunchedEffect(Unit) {
        TaskAlerts.load(ctx)
        while (true) {
            val l = generateSequence { TaskAlerts.due() }.take(12).toList()
            if (l.isNotEmpty()) Isle.remind = (Isle.remind + l).distinctBy { it.id }
            delay(1000 - System.currentTimeMillis() % 1000 + 20)
        }
    }
    val rem = Isle.remind
    LaunchedEffect(rem) {
        if (rem.isEmpty()) return@LaunchedEffect
        view.hap(Hap.LONG)
        delay(if (rem.any { it.p == 3 }) 7500 else 4600)
        Isle.waiting = Isle.waiting + rem.map { it.id }; Isle.remind = emptyList()
    }
    val fl = Isle.flash
    LaunchedEffect(fl?.at) { if (fl != null) { if (fl.kind == FlashKind.DAY) view.hap(Hap.CONFIRM); delay(fl.ms); if (Isle.flash?.at == fl.at) Isle.flash = null } }

    val tOn = Timer.active; val cOn = Chrono.active
    val focus = Store.state.focus?.takeIf { it.end > System.currentTimeMillis() && !tOn }
    val any = tOn || cOn || focus != null
    val waiting = Isle.waiting.any { id -> id == "demo" || Store.state.tasks.any { it.id == id && !it.d } }
    val mode = when {
        Timer.done -> VM.ALARM
        rem.isNotEmpty() -> VM.REMIND
        Isle.panel -> VM.PANEL
        fl != null -> VM.FLASH
        any || waiting -> VM.LIVE
        else -> VM.A
    }
    LaunchedEffect(mode) { if (mode == VM.ALARM || mode == VM.REMIND) Isle.panel = false }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val big = minOf(maxWidth - 32.dp, 380.dp)
        fun chars(ms: Long) = if (ms >= 3_600_000) 60.dp else if (ms >= 600_000) 44.dp else 35.dp
        fun dims(m: VM): VD = when (m) {
            VM.A -> VD(40.dp, 40.dp, 20.dp)
            VM.LIVE -> {
                var w = 0.dp
                if (tOn || focus != null) w += 26.dp + chars(if (tOn) Timer.remaining() else focus!!.end - System.currentTimeMillis())
                if (cOn) w += 26.dp + chars(Chrono.elapsed())
                if ((tOn || focus != null) && cOn) w += 21.dp
                if (waiting) w += if (any) 15.dp else 12.dp
                VD(maxOf(w + 24.dp, 40.dp), 40.dp, 20.dp)
            }
            VM.FLASH -> if (fl?.kind == FlashKind.DAY) VD(minOf(big, 316.dp), 72.dp, 36.dp) else VD(minOf(big, if (fl?.action.isNullOrEmpty()) 236.dp else 304.dp), 52.dp, 26.dp)
            VM.REMIND -> if (rem.size <= 1) VD(big, 138.dp, 36.dp) else VD(big, 66.dp + 44.dp * minOf(rem.size, 3) + (if (rem.size > 3) 22.dp else 0.dp), 36.dp)
            VM.ALARM -> VD(big, 86.dp, 40.dp)
            VM.PANEL -> VD(big, 322.dp, 38.dp)
        }
        // la géométrie suit le contenu avec un temps d'avance ou de retard : anticipation avant un rappel, fondu avant une fermeture
        var shape by remember { mutableStateOf(mode) }
        val squash = remember { Animatable(1f) }
        LaunchedEffect(mode) {
            if (mode == VM.REMIND || mode == VM.ALARM) {
                squash.animateTo(0.91f, tween(110, easing = Motion.micro)); shape = mode
                squash.animateTo(1f, spring(0.55f, 420f))
            } else {
                if (dims(mode).h < dims(shape).h) delay(65)
                shape = mode; squash.animateTo(1f, Motion.springSpec())
            }
        }
        val d = dims(shape)
        LaunchedEffect(d.w, shape) { Isle.width = if (shape == VM.A || shape == VM.LIVE) d.w else if (any || waiting) dims(VM.LIVE).w else 40.dp }
        val opening = shape == VM.PANEL || shape == VM.REMIND || shape == VM.ALARM
        val spec: AnimationSpec<Dp> = if (opening) Motion.expandSpec() else Motion.springSpec()
        val w = animateDpAsState(d.w, spec, label = "iw")
        val h = animateDpAsState(d.h, spec, label = "ih")
        val r = animateDpAsState(d.r, spec, label = "ir")
        val dark = mode != VM.A || shape != VM.A
        val bg by animateColorAsState(if (dark) Espresso else C.sheet, tween(200), label = "ibg")
        val scrim by animateFloatAsState(if (mode == VM.PANEL) 1f else 0f, Motion.standardSpec(), label = "iscrim")
        val veiled by remember { derivedStateOf { scrim > 0.01f } }

        // toucher l'extérieur referme le panneau
        if (veiled) Box(Modifier.fillMaxSize().graphicsLayer { alpha = scrim }.background(C.night.copy(alpha = 0.22f))
            .then(if (mode == VM.PANEL) Modifier.pointerInput(Unit) { detectTapGestures { Isle.panel = false } } else Modifier))
        BackHandler(mode == VM.PANEL) { Isle.panel = false }

        // glisser vers le haut : le panneau remonte sous le doigt, puis se referme ou revient
        val lift = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val spec2 = remember { Brush.linearGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = 0.14f)), Offset.Zero, Offset(700f, 420f)) }
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 14.dp, end = 16.dp)
            .graphicsLayer {
                scaleX = squash.value; scaleY = 1f - (1f - squash.value) * 0.6f; transformOrigin = TransformOrigin(1f, 0f)
                this.shape = RoundedCornerShape(minOf(r.value.toPx(), size.minDimension / 2f)); clip = true
                shadowElevation = if (dark) 12.dp.toPx() else 0f; ambientShadowColor = Color.Black.copy(alpha = 0.5f); spotShadowColor = Color.Black.copy(alpha = 0.5f)
            }
            .layout { m, _ ->
                val ww = w.value.roundToPx(); val hh = maxOf(40.dp.roundToPx(), h.value.roundToPx() + lift.value.toInt())
                val p = m.measure(Constraints.fixed(ww, hh)); layout(ww, hh) { p.place(0, 0) }
            }
            .drawWithContent {
                drawRect(bg); drawContent()
                val sw = (if (dark) 0.8.dp else 1.dp).toPx(); val c = CornerRadius(minOf(r.value.toPx(), size.minDimension / 2f) - sw / 2)
                val o = Offset(sw / 2, sw / 2); val z = Size(size.width - sw, size.height - sw)
                if (dark) drawRoundRect(spec2, o, z, c, style = Stroke(sw)) else drawRoundRect(C.line, o, z, c, style = Stroke(sw))
            }
            .then(if (mode == VM.PANEL || mode == VM.REMIND || mode == VM.FLASH) Modifier.pointerInput(mode) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        val close = lift.value < -46.dp.toPx()
                        if (close) { Isle.panel = false; if (mode == VM.REMIND) { Isle.waiting = Isle.waiting + rem.map { it.id }; Isle.remind = emptyList() }; Isle.flash = null }
                        scope.launch { lift.animateTo(0f, Motion.springSpec()) }
                    },
                    onDragCancel = { scope.launch { lift.animateTo(0f, Motion.springSpec()) } },
                ) { ch, dy -> ch.consume(); val f = if (dy > 0 && lift.value >= 0) 0.22f else 0.9f; scope.launch { lift.snapTo((lift.value + dy * f).coerceAtMost(26.dp.toPx())) } }
            } else Modifier)
            .pointerInput(mode) {
                detectTapGestures(
                    onLongPress = { if (mode == VM.A || mode == VM.LIVE) { view.hap(Hap.LONG); Isle.panel = true } },
                    onTap = { when (mode) { VM.A -> onSettings(); VM.LIVE -> { view.hap(Hap.TICK); Isle.panel = true }; else -> {} } },
                )
            }
            .semantics { contentDescription = "Île Carnet" }, contentAlignment = Alignment.TopEnd) {
            AnimatedContent(mode, transitionSpec = {
                val grow = targetState.ordinal > initialState.ordinal
                (fadeIn(tween(if (grow) 200 else 180, if (targetState == VM.REMIND || targetState == VM.ALARM) 190 else if (grow) 90 else 110)) togetherWith fadeOut(tween(90))).using(null)
            }, contentAlignment = Alignment.TopEnd, label = "isle") { m ->
                val k = dims(m)
                Box(Modifier.wrapContentSize(Alignment.TopEnd, unbounded = true).size(k.w, k.h), contentAlignment = Alignment.Center) {
                    when (m) {
                        VM.A -> T("A", 16.sp, serif = true, weight = FontWeight(600))
                        VM.LIVE -> LiveCompact(tOn, focus, cOn, waiting)
                        VM.FLASH -> remember { mutableStateOf(fl) }.also { if (fl != null) it.value = fl }.value?.let { FlashContent(it) }
                        VM.REMIND -> remember { mutableStateOf(rem) }.also { if (rem.isNotEmpty()) it.value = rem }.value.let { RemindContent(it, tOn, focus, cOn, onOpenTask) }
                        VM.ALARM -> AlarmContent()
                        VM.PANEL -> PanelContent(onSettings, onNewTask, onOpenTask)
                    }
                }
            }
        }
    }
}

/** Détecte la fin du minuteur, même quand la carte n'est pas à l'écran. */
@Composable
private fun LiveGuard() {
    val ctx = LocalContext.current
    LaunchedEffect(Timer.running, Timer.endAt) {
        if (!Timer.running) return@LaunchedEffect
        delay(Timer.remaining().coerceAtLeast(0) + 15)
        if (Timer.running && Timer.remaining() <= 0L) Timer.finish(ctx)
    }
    val f = Store.state.focus
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(f?.end) { if (f != null) { delay((f.end - System.currentTimeMillis()).coerceAtLeast(0) + 50); if (Store.state.focus?.end == f.end) { Store.stopFocus(ctx); Isle.say(Flash(FlashKind.INFO, "Focus terminé", "Bien joué")) }; tick++ } }
}

@Composable
fun WatchGlyph(color: Color, size: Dp, turn: Float, paused: Boolean = false) {
    val a by animateFloatAsState(turn, spring(0.6f, 500f), label = "hand")
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension; val sw = s * 0.1f
        val c = Offset(s / 2, s * 0.56f); val r = s * 0.38f
        drawCircle(color, r, c, style = Stroke(sw))
        drawLine(color, Offset(s * 0.4f, sw / 2), Offset(s * 0.6f, sw / 2), sw, StrokeCap.Round)
        drawLine(color, Offset(s / 2, sw / 2), Offset(s / 2, c.y - r), sw)
        if (paused) { drawLine(color, c + Offset(-s * .09f, -s * .11f), c + Offset(-s * .09f, s * .11f), sw, StrokeCap.Round); drawLine(color, c + Offset(s * .09f, -s * .11f), c + Offset(s * .09f, s * .11f), sw, StrokeCap.Round) }
        else { val t = Math.toRadians(a.toDouble() - 90); drawLine(color, c, c + Offset((Math.cos(t) * r * 0.62).toFloat(), (Math.sin(t) * r * 0.62).toFloat()), sw, StrokeCap.Round) }
    }
}

@Composable
private fun LiveCompact(t: Boolean, focus: Focus?, c: Boolean, waiting: Boolean, size: TextUnit = 15.sp) {
    val now by clockMs(200, Timer.running || Chrono.running || focus != null)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (waiting) { Box(Modifier.size(8.dp).clip(CircleShape).background(C.acc)); if (t || c || focus != null) Spacer(Modifier.width(7.dp)) }
        if (t || focus != null) {
            val left = if (t) Timer.remaining(now) else (focus!!.end - now).coerceAtLeast(0)
            val run = !t || Timer.running
            Ring(if (t) Timer.progress(now) else left.toFloat() / focus!!.dur, Amber, 18.dp, 2.6.dp, track = Amber.copy(alpha = 0.22f)) { if (!run) PauseGlyph(Amber, 7.dp) }
            Spacer(Modifier.width(7.dp))
            Rolling(Timer.fmt(left), size, Amber.copy(alpha = if (run) 1f else 0.6f), up = false)
        }
        if ((t || focus != null) && c) { Spacer(Modifier.width(10.dp)); Box(Modifier.size(1.dp, 14.dp).background(Color.White.copy(alpha = 0.16f))); Spacer(Modifier.width(10.dp)) }
        if (c) {
            val e = Chrono.elapsed(now)
            WatchGlyph(C.cream, 18.dp, (e / 1000) * 6f, !Chrono.running)
            Spacer(Modifier.width(7.dp))
            Rolling(Chrono.fmt(e), size, C.cream.copy(alpha = if (Chrono.running) 1f else 0.6f))
        }
    }
}

@Composable
private fun FlashContent(f: Flash) {
    val p = remember(f.at) { Animatable(0f) }
    LaunchedEffect(f.at) { delay(120); p.animateTo(1f, tween(if (f.kind == FlashKind.DAY) 900 else 420, easing = Motion.liquid)) }
    val day = f.kind == FlashKind.DAY
    Row(Modifier.fillMaxSize().padding(start = if (day) 16.dp else 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val col = when (f.kind) { FlashKind.DAY -> C.gold; FlashKind.DONE -> Color(0xFF7FA66B); FlashKind.NOTE -> C.cream; FlashKind.INFO -> Amber }
        Box(Modifier.size(if (day) 42.dp else 28.dp), contentAlignment = Alignment.Center) {
            if (day) Ring(p.value, col, 42.dp, 3.dp, track = col.copy(alpha = 0.16f))
            else Box(Modifier.fillMaxSize().clip(CircleShape).background(col.copy(alpha = 0.18f)))
            StrokeCheck({ if (day) ((p.value - 0.6f) / 0.4f) else p.value }, col, if (day) 20.dp else 15.dp)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            T(f.title, if (day) 19.sp else 14.sp, C.cream, FontWeight(if (day) 500 else 600), serif = day, maxLines = 1)
            if (f.sub.isNotEmpty()) T(f.sub, 12.sp, C.cream.copy(alpha = 0.62f), FontWeight(500), maxLines = 1)
        }
        if (f.action.isNotEmpty()) Box(Modifier.padding(start = 8.dp).height(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).press { f.onAction(); Isle.flash = null }.padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
            T(f.action, 13.sp, C.gold, FontWeight(600), maxLines = 1)
        }
    }
}

@Composable
private fun Pill(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(38.dp).clip(CircleShape).background(bg).press(onClick = onClick).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) { T(label, 14.sp, fg, FontWeight(600), maxLines = 1) }
}

private fun answered(id: String) { Isle.remind = Isle.remind.filter { it.id != id }; Isle.waiting = Isle.waiting - id }

@Composable
private fun RemindContent(l: List<Task>, t: Boolean, focus: Focus?, c: Boolean, onOpen: (Task) -> Unit) {
    val ctx = LocalContext.current
    // indication terracotta, puis l'heure, puis le titre qui monte en se précisant
    val dot = remember { Animatable(0f) }; val txt = remember { Animatable(0f) }
    LaunchedEffect(Unit) { delay(200); launch { dot.animateTo(1f, spring(0.5f, 420f)) }; delay(90); txt.animateTo(1f, tween(300, easing = Motion.standard)) }
    val rise = Modifier.graphicsLayer { alpha = txt.value; translationY = (1f - txt.value) * 9.dp.toPx() }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.graphicsLayer { scaleX = dot.value; scaleY = dot.value }.size(9.dp).clip(CircleShape).background(C.acc))
            Spacer(Modifier.width(9.dp))
            if (l.size == 1) Row(rise, verticalAlignment = Alignment.CenterVertically) {
                Rolling(l[0].time.ifBlank { "" }, 16.sp, C.gold)
                if (l[0].p == 3) T("  Important", 13.sp, Color(0xFFE98B6B), FontWeight(600), maxLines = 1)
            } else T("${l.size} tâches maintenant", 14.sp, C.gold, FontWeight(600), maxLines = 1, modifier = rise)
            Spacer(Modifier.weight(1f))
            if (t || c || focus != null) LiveCompact(t, focus, c, false, 13.sp)
        }
        if (l.size == 1) {
            val k = l[0]
            val sharp = (1f - txt.value) * 7f
            T(k.t, 22.sp, C.cream, FontWeight(500), serif = true, maxLines = 1, modifier = rise.then(if (sharp > 0.3f) Modifier.blur(sharp.dp) else Modifier).padding(top = 3.dp).fillMaxWidth().tap { if (k.id != "demo") { answered(k.id); onOpen(k) } })
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Pill("Commencer", C.acc, Color.White, Modifier.weight(1.25f).cascade(0, 330, 34)) { answered(k.id); if (k.id != "demo") Store.startFocus(ctx, k.id); Isle.say(Flash(FlashKind.INFO, "Focus lancé", "25 minutes")) }
                Pill("Terminé", Color.White.copy(alpha = 0.12f), C.cream, Modifier.weight(1f).cascade(1, 330, 34)) { answered(k.id); if (k.id == "demo") Isle.say(Flash(FlashKind.DONE, k.t, "Démonstration")) else Finish.commit(k.id) }
                Pill("+5 min", Color.White.copy(alpha = 0.12f), C.cream, Modifier.weight(0.9f).cascade(2, 330, 34)) { answered(k.id); if (k.id != "demo") TaskAlerts.snooze(k.id, 5); Isle.say(Flash(FlashKind.INFO, "Rappel dans 5 min")) }
            }
        } else {
            Spacer(Modifier.height(6.dp))
            l.take(3).forEachIndexed { i, k ->
                Row(Modifier.fillMaxWidth().height(44.dp).cascade(i, 280, 36), verticalAlignment = Alignment.CenterVertically) {
                    T(k.time, 14.sp, C.gold, FontWeight(500), serif = true, maxLines = 1, modifier = Modifier.width(46.dp))
                    T(k.t, 16.sp, C.cream, FontWeight(500), serif = true, maxLines = 1, modifier = Modifier.weight(1f).tap { if (k.id != "demo") { answered(k.id); onOpen(k) } })
                    Pill("Terminé", Color.White.copy(alpha = 0.12f), C.cream) { answered(k.id); if (k.id != "demo") Finish.commit(k.id) }
                }
            }
            if (l.size > 3) T("et ${l.size - 3} de plus", 12.sp, C.cream.copy(alpha = 0.6f), maxLines = 1)
        }
    }
}

@Composable
private fun AlarmContent() {
    val ctx = LocalContext.current
    val tr = rememberInfiniteTransition(label = "alarm")
    val g by tr.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
    Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring(1f, Amber.copy(alpha = g), 40.dp, 4.dp) { WatchGlyph(Amber, 18.dp, 0f) }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) { T("Terminé", 21.sp, C.cream, FontWeight(500), serif = true, maxLines = 1); T("Minuteur", 12.sp, Amber, FontWeight(600), maxLines = 1) }
        Pill("+1 min", Color.White.copy(alpha = 0.12f), C.cream) { Timer.silence(ctx); Timer.start(ctx, 60_000) }
        Spacer(Modifier.width(7.dp))
        Pill("OK", Amber, C.night) { Timer.silence(ctx) }
    }
}

@Composable
private fun RBtn(bg: Color, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(bg).semantics { contentDescription = label }.press(0.9f, onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun PanelContent(onSettings: () -> Unit, onNewTask: () -> Unit, onOpenTask: (Task) -> Unit) {
    val ctx = LocalContext.current
    val s = Store.state
    val now by clockMs(200, Timer.running || Chrono.running || s.focus != null)
    val soft = Color.White.copy(alpha = 0.1f)
    val swap: AnimatedContentTransitionScope<Boolean>.() -> ContentTransform = { (fadeIn(tween(200, 80)) + slideInVertically(Motion.standardSpec()) { it / 4 }) togetherWith fadeOut(tween(90)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp).cascade(0, 110), verticalAlignment = Alignment.CenterVertically) {
            T("En cours", 20.sp, C.cream, FontWeight(500), serif = true, modifier = Modifier.weight(1f).padding(start = 2.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(C.sheet).semantics { contentDescription = "Profil et réglages" }.press { Isle.panel = false; onSettings() }, contentAlignment = Alignment.Center) { T("A", 16.sp, serif = true, weight = FontWeight(600)) }
        }
        Box(Modifier.fillMaxWidth().height(62.dp).cascade(1, 110), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(Timer.active, transitionSpec = swap, label = "pt") { on ->
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Ring(if (on) Timer.progress(now) else 0f, Amber, 34.dp, 3.6.dp, track = Amber.copy(alpha = 0.22f))
                    Spacer(Modifier.width(12.dp))
                    if (on) {
                        Rolling(Timer.fmt(Timer.remaining(now)), 25.sp, Amber, up = false); Spacer(Modifier.weight(1f))
                        RBtn(Amber.copy(alpha = 0.2f), if (Timer.running) "Mettre le minuteur en pause" else "Reprendre le minuteur", { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }) { PlayPause(Timer.running, Amber, 16.dp) }
                        Spacer(Modifier.width(7.dp))
                        RBtn(soft, "Ajouter une minute", { Timer.add(ctx, 60_000) }) { T("+1", 14.sp, C.cream, FontWeight(600)) }
                        Spacer(Modifier.width(7.dp))
                        RBtn(soft, "Arrêter le minuteur", { Timer.stop(ctx) }) { CloseGlyph(C.cream, 12.dp) }
                    } else {
                        T("Minuteur", 15.sp, C.cream.copy(alpha = 0.75f), FontWeight(500), maxLines = 1, modifier = Modifier.weight(1f))
                        listOf(5, 10, 25).forEach { m -> Spacer(Modifier.width(6.dp)); Box(Modifier.height(38.dp).clip(CircleShape).background(soft).press { Timer.start(ctx, m * 60_000L) }.padding(horizontal = if (m == 25) 12.dp else 14.dp), contentAlignment = Alignment.Center) { T(if (m == 25) "25 min" else "$m", 13.sp, Amber, FontWeight(600), maxLines = 1) } }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(62.dp).cascade(2, 110), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(Chrono.active, transitionSpec = swap, label = "pc") { on ->
                val e = Chrono.elapsed(now)
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { WatchGlyph(C.cream, 27.dp, (e / 1000) * 6f, on && !Chrono.running) }
                    Spacer(Modifier.width(12.dp))
                    if (on) { Rolling(Chrono.fmt(e), 25.sp, C.cream); Spacer(Modifier.weight(1f)) }
                    else T("Chronomètre", 15.sp, C.cream.copy(alpha = 0.75f), FontWeight(500), maxLines = 1, modifier = Modifier.weight(1f))
                    RBtn(C.cream.copy(alpha = 0.16f), if (Chrono.running) "Mettre le chronomètre en pause" else "Lancer le chronomètre", { if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx) }) { PlayPause(Chrono.running, C.cream, 16.dp) }
                    if (on) { Spacer(Modifier.width(7.dp)); RBtn(soft, "Arrêter le chronomètre", { Chrono.reset(ctx) }) { CloseGlyph(C.cream, 12.dp) } }
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).cascade(3, 110).background(Color.White.copy(alpha = 0.09f)))
        val f = s.focus?.takeIf { it.end > System.currentTimeMillis() }
        val nx = f?.let { fo -> s.tasks.firstOrNull { it.id == fo.id } } ?: Store.day(s).next
        Row(Modifier.fillMaxWidth().height(66.dp).cascade(4, 110).tap { if (nx != null) { Isle.panel = false; onOpenTask(nx) } }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { if (nx != null) CheckDot(nx.d || Finish.pending[nx.id] == true, softC(Store.folder(nx.f).c), 24.dp) { Finish.toggle(nx) } }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T(if (f != null) "Focus · ${fmtLeft(f.end - now)}" else if (nx != null) "Tâche actuelle" else "Tâches", 12.sp, if (f != null) Amber else C.cream.copy(alpha = 0.6f), FontWeight(600), maxLines = 1)
                T(nx?.t ?: "Tout est fait.", 17.sp, C.cream, FontWeight(500), serif = true, maxLines = 1)
            }
            if (f != null) Pill("Arrêter", soft, C.cream) { Store.stopFocus(ctx) }
            else if (nx != null && nx.time.isNotBlank()) T(nx.time, 16.sp, C.gold, FontWeight(500), serif = true, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().height(46.dp).cascade(5, 110).clip(CircleShape).background(C.acc).press { Isle.panel = false; onNewTask() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Box(Modifier.rotate(45f)) { CloseGlyph(Color.White, 12.dp) }; Spacer(Modifier.width(9.dp)); T("Nouvelle tâche", 15.sp, Color.White, FontWeight(600), maxLines = 1)
        }
    }
}
