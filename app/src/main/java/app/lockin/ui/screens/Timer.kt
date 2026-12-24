package app.lockin.ui.screens

import android.Manifest
import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.lockin.data.Category
import app.lockin.data.Session
import app.lockin.data.clock
import app.lockin.data.long
import app.lockin.data.minutes
import app.lockin.timer.Notifications
import app.lockin.timer.Phase
import app.lockin.timer.TimerState
import app.lockin.ui.AppVm
import app.lockin.ui.Task
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.Relief
import app.lockin.ui.kit.View
import app.lockin.ui.kit.Weather
import app.lockin.ui.kit.rememberLife
import app.lockin.ui.kit.Buttons
import app.lockin.ui.kit.GlassButton
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Hairline
import app.lockin.ui.kit.HoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.Rolling
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Section
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.describe
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.sin

/** Temps écoulé relu cinq fois par seconde, seulement quand l'écran est visible. */
@Composable
private fun rememberElapsed(vm: AppVm, s: TimerState): Long {
    var ms by remember(s.startedAt) { mutableLongStateOf(s.elapsedMs(vm.timer.now())) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(s, owner) {
        ms = s.elapsedMs(vm.timer.now())
        if (s.phase == Phase.RUNNING) owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = vm.timer.now()
                ms = s.elapsedMs(now)
                if (s.isOver(now)) { vm.timer.checkEnd(alert = true); break }
                delay(200)
            }
        }
    }
    return ms
}

private fun digits(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun TimerScreen(vm: AppVm, ui: Ui, s: TimerState, onHistory: () -> Unit, onMinimize: () -> Unit) {
    val elapsed = rememberElapsed(vm, s)
    val haptics = LocalHaptics.current
    val chrome = LocalChrome.current
    val view = LocalView.current
    val context = LocalContext.current
    var full by rememberSaveable { mutableStateOf(false) }
    var stop by remember { mutableStateOf(false) }
    val calm = LocalReduce.current

    // L'autorisation n'est demandée qu'au premier lancement d'une séance, quand elle a un sens.
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) Notifications.showTimer(context, s, vm.timer.now()) }
    LaunchedEffect(Unit) { if (!Notifications.allowed(context)) runCatching { ask.launch(Manifest.permission.POST_NOTIFICATIONS) } }

    DisposableEffect(full, s.phase) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        if (full && s.phase == Phase.RUNNING) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        chrome.immersive = true
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars?.show(WindowInsetsCompat.Type.systemBars())
            chrome.immersive = false
        }
    }
    LaunchedEffect(s.phase) { if (s.phase == Phase.FINISHED) full = false }
    BackHandler { if (full) full = false else if (s.phase != Phase.FINISHED) onMinimize() }

    val quiet by animateFloatAsState(if (full) 0f else 1f, tween(500), label = "commandes")
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(full) { detectTapGestures { if (full) full = false } },
    ) {
        val height = maxHeight
        val ring = min(maxWidth * 0.76f, height * 0.40f)
        // Le bureau de l'activité lancée : le faisceau, la poussière dans la lumière, le carnet qui attend.
        val life = rememberLife(s.phase to full, 60f)
        val cover = (height / (maxWidth * 1.5f)).coerceAtLeast(1.02f) * 1.04f
        val rise = with(LocalDensity.current) { (height - maxWidth * 1.5f).toPx() / 2 }
        Relief("asset:active", Modifier.fillMaxSize(), { life.value }, Weather(fog = 0f, dust = 1f), 13f, 1f) { View(Offset(0.42f, 0.5f), cover, rise) }
        Spacer(Modifier.fillMaxSize().drawBehind { drawRect(C.Night.copy(alpha = 0.42f * (1f - quiet))) })
        AnimatedContent(
            s.phase == Phase.FINISHED, transitionSpec = {
                if (calm) fadeIn(tween(160)) togetherWith fadeOut(tween(160))
                else (fadeIn(tween(500, 200)) + scaleIn(spring(0.85f, 160f), 0.94f)) togetherWith (fadeOut(tween(260)) + scaleOut(tween(400), 1.06f))
            }, label = "fin",
        ) { over ->
            if (over) Finished(vm, ui, s)
            else Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).graphicsLayer { alpha = quiet }, Arrangement.SpaceBetween) {
                    RoundButton(Ic.DOWN, "Réduire", onClick = onMinimize)
                    RoundButton(Ic.EXPAND, "Plein écran") { full = true }
                }
                Box(Modifier.fillMaxWidth().height(height * 0.13f), Alignment.Center) {
                    val fresh = remember { s.phase == Phase.RUNNING && elapsed < 4000 }
                    val glow = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { if (fresh) { glow.animateTo(1f, tween(500, 350)); delay(2600); glow.animateTo(0f, tween(900)) } }
                    if (fresh) Txt("Activité lancée", T.Sub, Modifier.graphicsLayer { alpha = glow.value; translationY = (1f - glow.value) * 12.dp.toPx() }, C.Glow)
                }
                Ring(ring, s, elapsed) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val shown = if (s.chrono) elapsed else (s.totalMs - elapsed + 999).coerceAtLeast(0) / 1000 * 1000
                        val long = shown >= 3_600_000
                        val k = (ring.value / 300f).coerceAtMost(1f) * if (long) 0.66f else 1f
                        Rolling(digits(shown), T.Clock.copy(fontSize = T.Clock.fontSize * k, lineHeight = T.Clock.lineHeight * k), up = s.chrono)
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.padding(horizontal = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                            Txt(if (s.phase == Phase.PAUSED) "En pause" else Category.of(s.category).label, T.Small)
                            Txt("   /   ", T.Small, color = C.Glacier)
                            Txt(if (s.chrono) "Libre" else (s.totalMs / 60_000).toInt().minutes(), T.Small)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Txt(s.label, T.Heading, Modifier.padding(horizontal = 32.dp), align = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 34.dp).graphicsLayer { alpha = quiet; translationY = (1 - quiet) * 40.dp.toPx() },
                    Arrangement.SpaceEvenly, Alignment.CenterVertically,
                ) {
                    Quiet("Arrêter", Modifier.width(112.dp), Ic.STOP) { if (!full) { vm.timer.pause(); stop = true } }
                    PlayPause(s.phase == Phase.RUNNING) { haptics.select(); vm.timer.toggle() }
                    if (s.chrono) Quiet("Terminer", Modifier.width(112.dp), Ic.CHECK) { vm.timer.finishNow() }
                    else Quiet("5 min", Modifier.width(112.dp), Ic.PLUS) { vm.timer.add(5) }
                }
            }
        }
        if (stop) Sheet("Arrêter la séance ?", { stop = false }) { close ->
            val done = (elapsed / 60_000).toInt()
            Txt(if (done > 0) "Le temps déjà fait (${done.minutes()}) reste dans ton historique." else "Rien n'est perdu, tu peux revenir quand tu veux.", T.Body, color = C.Soft)
            Spacer(Modifier.height(20.dp))
            GoldButton("Reprendre", icon = Ic.PLAY) { vm.timer.resume(); close() }
            Quiet("Arrêter maintenant", Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)) {
                if (elapsed >= 60_000) vm.timer.finishNow() else vm.timer.close(false)
                close()
            }
            Quiet("Voir mes séances", Modifier.align(Alignment.CenterHorizontally), Ic.HISTORY) { close(); onHistory() }
        }
    }
}

/** L'anneau : un filet presque invisible, la lumière qui avance, sa pointe glacier. */
@Composable
private fun Ring(size: androidx.compose.ui.unit.Dp, s: TimerState, elapsed: Long, content: @Composable () -> Unit) {
    val goal = if (s.chrono) (elapsed % 3_600_000) / 3_600_000f else (elapsed / s.totalMs.toFloat()).coerceIn(0f, 1f)
    val sweep = remember(s.startedAt) { Animatable(goal) }
    val birth = remember(s.startedAt) { Animatable(0f) }
    LaunchedEffect(s.startedAt) { birth.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    LaunchedEffect(goal) {
        // Glissement court entre deux relevés ; un vrai saut (+5 min) devient un mouvement.
        if (kotlin.math.abs(goal - sweep.value) < 0.02f) sweep.animateTo(goal, tween(200, easing = LinearEasing)) else sweep.animateTo(goal, spring(0.8f, 120f))
    }
    val lit by animateFloatAsState(if (s.phase == Phase.RUNNING) 1f else 0.35f, tween(500), label = "lumière")
    Box(
        Modifier.size(size).drawBehind {
            val r = this.size.minDimension / 2 - 8.dp.toPx()
            val c = center
            val box = Size(r * 2, r * 2)
            val tl = Offset(c.x - r, c.y - r)
            drawCircle(Brush.radialGradient(0f to C.Night.copy(alpha = 0.55f), 0.8f to C.Night.copy(alpha = 0.34f), 1f to Color.Transparent, center = c, radius = r * 1.05f), r * 1.05f, c)
            drawArc(C.Ivory.copy(alpha = 0.20f), -90f, 360f * birth.value, false, tl, box, style = Stroke(1.dp.toPx()))
            val deg = 360f * sweep.value * birth.value
            if (deg > 0.1f) rotate(-90f, c) {
                val f = (deg / 360f).coerceIn(0.002f, 1f)
                val fade = Brush.sweepGradient(0f to C.Gold.copy(alpha = 0.28f * lit), f * 0.6f to C.Gold.copy(alpha = 0.9f * lit), f to C.Glacier.copy(alpha = lit), 1f to C.Glacier.copy(alpha = if (f >= 1f) lit else 0f), center = c)
                drawArc(fade, 0f, deg, false, tl, box, style = Stroke(7.dp.toPx(), cap = StrokeCap.Butt), alpha = 0.13f)
                drawArc(fade, 0f, deg, false, tl, box, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Butt))
            }
            val a = Math.toRadians(deg - 90.0)
            val tip = Offset(c.x + (cos(a) * r).toFloat(), c.y + (sin(a) * r).toFloat())
            drawCircle(Brush.radialGradient(listOf(C.Glacier.copy(alpha = 0.55f * lit), Color.Transparent), tip, 15.dp.toPx()), 15.dp.toPx(), tip)
            drawCircle(Color(0xFFE8FCFF), 3.6.dp.toPx(), tip, alpha = 0.4f + 0.6f * lit)
        },
        Alignment.Center,
    ) { content() }
}

@Composable
private fun PlayPause(running: Boolean, onClick: () -> Unit) {
    val press = rememberPress()
    Box(Modifier.size(78.dp).squash(press, 0.07f).glass(39.dp, 0.35f, 0.62f, 1.3f).touch(press, label = if (running) "Pause" else "Reprendre", tick = false, onClick = onClick).describe(if (running) "Pause" else "Reprendre"), Alignment.Center) {
        AnimatedContent(running, transitionSpec = { (fadeIn() + scaleIn(spring(0.55f, 500f), 0.6f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.6f)) }, label = "lecture") {
            Icon(if (it) Ic.PAUSE else Ic.PLAY, 30.dp, C.Ivory)
        }
    }
}

@Composable
private fun Finished(vm: AppVm, ui: Ui, s: TimerState) {
    var memory by remember { mutableStateOf(false) }
    val real = (s.doneMs / 60_000).toInt().coerceAtLeast(1)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp).padding(bottom = 26.dp), verticalArrangement = Arrangement.Bottom) {
            Txt(real.minutes(), T.Clock, Modifier.arrive(0))
            Txt(if (s.doneMs >= s.plannedMs) "Séance tenue." else "C'est déjà ça de fait.", T.Hero, Modifier.arrive(1))
            Txt(s.label, T.Body, Modifier.padding(top = 6.dp, bottom = 26.dp).arrive(2), C.Soft)
            HoldButton("Maintenir pour valider", Modifier.arrive(3)) { vm.timer.close(validated = true) }
            Buttons(Modifier.padding(top = 12.dp).arrive(4)) {
                GlassButton("Prolonger", Modifier.weight(1f), Ic.PLUS) { vm.timer.extend(10) }
                GlassButton("Souvenir", Modifier.weight(1f), Ic.CAMERA, 0.7f) { memory = true }
            }
            Quiet("Fermer sans valider", Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)) { vm.timer.close(validated = false) }
        }
        if (memory) MemorySheet(vm, ui, null, { memory = false }, goalId = s.goalId, caption = s.label) { vm.timer.close(validated = true) }
    }
}

/** La séance réduite, posée au-dessus de la barre. */
@Composable
fun MiniTimer(vm: AppVm, s: TimerState, onOpen: () -> Unit) {
    val elapsed = rememberElapsed(vm, s)
    val press = rememberPress()
    Row(
        Modifier.squash(press).height(48.dp).glass(24.dp, 0.3f, 0.95f).touch(press, label = "Ouvrir le minuteur", onClick = onOpen).describe("Ouvrir le minuteur").padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).drawBehind { drawCircle(C.Glacier.copy(alpha = if (s.phase == Phase.RUNNING) 1f else 0.4f)) })
        Txt(digits(if (s.chrono) elapsed else (s.totalMs - elapsed + 999).coerceAtLeast(0) / 1000 * 1000), T.Label, Modifier.padding(horizontal = 12.dp))
        Txt(s.label, T.Value, Modifier.width(140.dp), C.Soft, maxLines = 1)
        Icon(Ic.RIGHT, 14.dp, C.Gold)
    }
}

/** Historique des séances, et départ d'un minuteur ou d'un chronomètre libre. */
@Composable
fun HistoryScreen(vm: AppVm, ui: Ui, onClose: () -> Unit) {
    var free by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<Long?>(null) }
    val zone = ZoneId.systemDefault()
    val days = remember(ui.sessions) { ui.sessions.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() } }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(C.Night) }) {
        Backdrop("asset:desk", 420.dp, mist = 0.1f, meltFrom = 0.1f, dim = 0.2f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(bottom = 30.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) { RoundButton(Ic.CLOSE, "Fermer", onClick = onClose) }
            Column(Modifier.padding(horizontal = 24.dp)) {
                Txt("Mes séances", T.Title, Modifier.padding(top = 30.dp).arrive(0))
                val week = ui.sessions.filter { it.startedAt > System.currentTimeMillis() - 7 * 86_400_000L }.sumOf { it.actualMs } / 60_000
                Txt(if (week > 0) "${week.toInt().minutes()} sur les sept derniers jours" else "Ta première séance apparaîtra ici.", T.Body, Modifier.padding(top = 4.dp, bottom = 20.dp).arrive(1), C.Soft)
                Buttons(Modifier.arrive(2)) {
                    GlassButton("Minuteur", Modifier.weight(1f), Ic.CLOCK) { free = true }
                    GlassButton("Chronomètre", Modifier.weight(1.15f), Ic.PLAY, 0.7f) { vm.start(Task("Séance libre", "", Category.PERSO, null, null, null), 60, chrono = true); onClose() }
                }
                days.forEach { (day, list) ->
                    Section(day.long(), Modifier.padding(top = 28.dp))
                    list.forEach { x -> SessionRow(x, asked == x.id, { asked = x.id }) { vm.go { vm.repo.sessions.delete(x.id) } } }
                }
            }
        }
        if (free) LengthSheet(ui.settings.sessionMin, { free = false }) { vm.start(Task("Séance libre", "", Category.PERSO, null, null, null), it); onClose() }
    }
}

@Composable
private fun SessionRow(s: Session, asked: Boolean, onAsk: () -> Unit, onDelete: () -> Unit) {
    val start = Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault())
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Category.of(s.category).icon(), 21.dp, C.Gold)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Txt(s.label, T.Label, maxLines = 1)
            Txt((start.hour * 60 + start.minute).clock() + if (!s.completed) " · écourtée" else "", T.Small, color = C.Mute)
        }
        Txt(if (s.actualMs < 60_000) "${s.actualMs / 1000} s" else (s.actualMs / 60_000).toInt().minutes(), T.Sub)
        if (asked) Quiet("Effacer ?", color = C.Glow, onClick = onDelete) else RoundButton(Ic.TRASH, "Effacer la séance", Modifier.padding(start = 8.dp), 42.dp, C.Mute, onAsk)
    }
    Hairline(strength = 0.18f)
}
