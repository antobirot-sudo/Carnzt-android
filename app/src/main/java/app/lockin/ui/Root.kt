package app.lockin.ui

import android.graphics.RuntimeShader
import android.provider.Settings.Global
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lockin.timer.Phase
import app.lockin.ui.kit.Chrome
import app.lockin.ui.kit.Haptics
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.LiquidBar
import app.lockin.ui.kit.LocalChrome
import app.lockin.ui.kit.LocalTilt
import app.lockin.ui.kit.Shaders
import app.lockin.ui.kit.rememberTilt
import app.lockin.ui.kit.OverlayHost
import app.lockin.ui.kit.Tab
import app.lockin.ui.kit.grain
import app.lockin.ui.screens.AlbumScreen
import app.lockin.ui.screens.CapScreen
import app.lockin.ui.screens.ChallengeScreen
import app.lockin.ui.screens.CheckIn
import app.lockin.ui.screens.DayScreen
import app.lockin.ui.screens.HistoryScreen
import app.lockin.ui.screens.MiniTimer
import app.lockin.ui.screens.Onboarding
import app.lockin.ui.screens.RestartScreen
import app.lockin.ui.screens.SettingsScreen
import app.lockin.ui.screens.TimerScreen
import app.lockin.ui.screens.WeekScreen
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalPhotos
import app.lockin.ui.theme.LocalReduce

val tabs = listOf(Tab("Jour", Ic.SUN), Tab("Cap", Ic.COMPASS), Tab("Défis", Ic.FLAG), Tab("Album", Ic.IMAGE))

enum class Over { NONE, WEEK, RESTART, SETTINGS, HISTORY }

@Composable
fun Root(vm: AppVm, target: String?, consumed: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = remember { Haptics(context) }
    val state = ui
    val systemCalm = remember { Global.getFloat(context.contentResolver, Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    SideEffect { state?.settings?.let { haptics.level = it.haptics } }

    CompositionLocalProvider(
        LocalHaptics provides haptics,
        LocalPhotos provides vm.repo.photos,
        LocalReduce provides (systemCalm || state?.settings?.reduceMotion == true),
        LocalChrome provides remember { Chrome() },
    ) { CompositionLocalProvider(LocalTilt provides rememberTilt()) {
        Box(Modifier.fillMaxSize().background(C.Night).semantics { testTagsAsResourceId = true }) {
            if (state != null) Crossfade(state.onboarded, animationSpec = tween(700), label = "entrée") { inside ->
                if (inside) Shell(vm, state, target, consumed) else Onboarding(vm)
            }
            OverlayHost()
            // Un seul grain pour toute l'image : photos, verre et nuit appartiennent à la même pellicule.
            Spacer(Modifier.fillMaxSize().grain())
        }
    } }
}

@Composable
private fun Shell(vm: AppVm, ui: Ui, target: String?, consumed: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var over by rememberSaveable { mutableStateOf(Over.NONE) }
    var timerOpen by rememberSaveable { mutableStateOf(false) }
    var goalId by rememberSaveable { mutableStateOf<Long?>(null) }
    val timer by vm.timer.state.collectAsStateWithLifecycle()
    val chrome = LocalChrome.current
    val holder = rememberSaveableStateHolder()

    LaunchedEffect(target) {
        when (target) {
            "timer" -> { timerOpen = true; consumed() }
            "day" -> { tab = 0; over = Over.NONE; consumed() }
        }
    }
    // Une séance qui démarre ou se termine amène à l'écran du minuteur.
    LaunchedEffect(timer?.startedAt, timer?.phase) {
        if (timer == null) timerOpen = false
        else if (timer?.phase == Phase.FINISHED) timerOpen = true
    }
    LaunchedEffect(timer?.startedAt) { if (timer != null && timer?.phase == Phase.RUNNING) { timerOpen = true; if (over == Over.RESTART) over = Over.NONE } }

    BackHandler(tab != 0 && over == Over.NONE && !timerOpen) { tab = 0 }
    BackHandler(over != Over.NONE && !timerOpen) { over = Over.NONE }

    Box(Modifier.fillMaxSize()) {
        val covered = timerOpen || over == Over.RESTART || over == Over.SETTINGS || over == Over.HISTORY
        val back by animateFloatAsState(if (covered) 1f else 0f, spring(0.95f, 240f), label = "profondeur")
        Box(Modifier.fillMaxSize().graphicsLayer { val k = 1f - 0.045f * back; scaleX = k; scaleY = k; alpha = 1f - 0.5f * back }) {
            Pages(tab) { page ->
                holder.SaveableStateProvider(page) {
                    when (page) {
                        0 -> DayScreen(vm, ui, onGoal = { goalId = it; tab = 1 }, onWeek = { over = Over.WEEK }, onRestart = { over = Over.RESTART },
                            onSettings = { over = Over.SETTINGS }, onTimer = { timerOpen = true }, onHistory = { over = Over.HISTORY }, onChallenge = { tab = 2 })
                        1 -> CapScreen(vm, ui, goalId) { goalId = it }
                        2 -> ChallengeScreen(vm, ui)
                        else -> AlbumScreen(vm, ui)
                    }
                }
            }
            Layer(over == Over.WEEK) { WeekScreen(vm, ui) { over = Over.NONE } }

            // La page s'éteint sous la barre : aucun texte ne passe derrière elle.
            Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(128.dp).background(Brush.verticalGradient(0f to C.Night.copy(alpha = 0f), 0.55f to C.Night.copy(alpha = 0.92f), 1f to C.Night)))

            val hidden = chrome.panels > 0 || chrome.immersive
            val away by animateFloatAsState(if (hidden) 1f else 0f, spring(0.86f, 300f), label = "barre")
            Box(
                Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = away * 140.dp.toPx(); alpha = 1f - away }
                    .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 12.dp).widthIn(max = 460.dp).fillMaxWidth(),
            ) {
                LiquidBar(tabs, tab, Modifier.fillMaxWidth()) { over = Over.NONE; tab = it }
            }
            val running = timer?.let { it.phase != Phase.FINISHED } == true
            AnimatedVisibility(
                running && !timerOpen && !hidden, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 94.dp),
                enter = slideInVertically(spring(0.7f, 300f)) { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut(),
            ) { timer?.let { MiniTimer(vm, it) { timerOpen = true } } }
        }

        Layer(over == Over.RESTART) { RestartScreen(vm, ui) { over = Over.NONE } }
        Layer(over == Over.SETTINGS) { SettingsScreen(vm, ui) { over = Over.NONE } }
        Layer(over == Over.HISTORY) { HistoryScreen(vm, ui) { over = Over.NONE } }
        // Lancement : l'onde part du bouton et découvre l'écran de l'activité sur son passage.
        val spark = chrome.spark
        val burn = remember { Animatable(1f) }
        val ready = rememberUpdatedState(timerOpen && timer != null)
        LaunchedEffect(spark) { 
            if (spark == null) return@LaunchedEffect
            burn.snapTo(0f)
            // L'éclat naît tout de suite sous le doigt ; l'onde s'ouvre dès que l'activité est réellement enregistrée.
            val armed = async { withTimeoutOrNull(4000) { snapshotFlow { ready.value }.first { it } } }
            burn.animateTo(0.016f, tween(90, easing = LinearEasing))
            armed.await()
            burn.animateTo(1f, tween(950, easing = LinearEasing))
            chrome.spark = null
        }
        Layer(timerOpen && timer != null, instant = spark != null) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                if (spark != null) {
                    val t = burn.value
                    val r = (1f - (1f - t) * (1f - t)) * kotlin.math.hypot(size.width, size.height) * 1.08f
                    clip = true
                    shape = GenericShape { _, _ -> addOval(Rect(spark, r)) }
                }
            }) { timer?.let { TimerScreen(vm, ui, it, onHistory = { timerOpen = false; over = Over.HISTORY }) { timerOpen = false } } }
        }
        if (spark != null) Spacer(Modifier.fillMaxSize().drawWithCache {
            val shader = RuntimeShader(Shaders.IGNITE)
            val brush = ShaderBrush(shader)
            shader.setFloatUniform("size", size.width, size.height)
            shader.setFloatUniform("at", spark.x, spark.y)
            shader.setFloatUniform("px", density)
            onDrawBehind { val t = burn.value; if (t < 1f) { shader.setFloatUniform("t", t); drawRect(brush, blendMode = BlendMode.Plus) } }
        })
        CheckIn(vm, ui, covered = timerOpen || over != Over.NONE)
    }
}

/** Un plan qui vient de devant : il monte et prend sa taille, celui du dessous recule. */
@Composable
private fun Layer(visible: Boolean, instant: Boolean = false, content: @Composable () -> Unit) {
    val calm = LocalReduce.current
    AnimatedVisibility(
        visible,
        enter = if (instant) EnterTransition.None else if (calm) fadeIn(tween(160)) else fadeIn(tween(260)) + scaleIn(spring(0.86f, 260f), 1.08f) + slideInVertically(spring(0.9f, 260f)) { it / 14 },
        exit = if (calm) fadeOut(tween(160)) else fadeOut(tween(240)) + scaleOut(spring(1f, 380f), 1.05f) + slideOutVertically(spring(1f, 380f)) { it / 18 },
    ) { content() }
}

/**
 * Passage d'un onglet à l'autre : la page qui part s'enfonce, celle qui arrive se rapproche, dans le sens du
 * déplacement de la goutte. Une seule page reste composée au repos.
 */
@Composable
private fun Pages(tab: Int, page: @Composable (Int) -> Unit) {
    var from by remember { mutableIntStateOf(tab) }
    var to by remember { mutableIntStateOf(tab) }
    val p = remember { Animatable(1f) }
    val calm = LocalReduce.current
    LaunchedEffect(tab) {
        if (tab == to) return@LaunchedEffect
        from = to
        to = tab
        p.snapTo(0f)
        if (calm) p.animateTo(1f, tween(140)) else p.animateTo(1f, spring(0.92f, 210f, 0.001f))
        from = to
    }
    val dir = if (to >= from) 1f else -1f
    // Une page garde la même clé, donc son état, qu'elle entre ou qu'elle sorte.
    for (i in listOf(from, to).distinct().sorted()) androidx.compose.runtime.key(i) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            val v = p.value
            if (from != to) {
                if (i == to) {
                    alpha = (v * 1.5f - 0.25f).coerceIn(0f, 1f)
                    if (!calm) { translationX = dir * (1f - v) * size.width * 0.16f; val k = 1.05f - 0.05f * v; scaleX = k; scaleY = k }
                } else {
                    alpha = (1f - v * 1.7f).coerceIn(0f, 1f)
                    if (!calm) { translationX = -dir * v * size.width * 0.09f; val k = 1f - 0.05f * v; scaleX = k; scaleY = k }
                }
            }
        }) { page(i) }
    }
}
