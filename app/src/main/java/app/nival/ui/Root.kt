package app.nival.ui

import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nival.data.F
import app.nival.data.Quality
import app.nival.data.SportKind
import app.nival.data.UserPreferences
import app.nival.engine.Countdown
import app.nival.engine.Live
import app.nival.engine.Ticker
import app.nival.ui.kit.Backdrop
import app.nival.ui.kit.BarHeight
import app.nival.ui.kit.Brand
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.LensBar
import app.nival.ui.kit.LensState
import app.nival.ui.kit.LocalBackdrop
import app.nival.ui.kit.LocalOpen
import app.nival.ui.kit.Panel
import app.nival.ui.kit.PanelState
import app.nival.ui.kit.Round
import app.nival.ui.kit.TabItem
import app.nival.ui.kit.Title
import app.nival.ui.kit.ToastHost
import app.nival.ui.kit.Txt
import app.nival.ui.kit.ambientTime
import app.nival.ui.kit.backdrop
import app.nival.ui.kit.pane
import app.nival.ui.kit.rememberBackdrop
import app.nival.ui.kit.tap
import app.nival.ui.kit.tilt
import app.nival.ui.screens.DayPage
import app.nival.ui.screens.Onboarding
import app.nival.ui.screens.Orb
import app.nival.ui.screens.ReportPage
import app.nival.ui.screens.SessionScreen
import app.nival.ui.screens.SheetContent
import app.nival.ui.screens.SleepPage
import app.nival.ui.screens.SportPage
import app.nival.ui.screens.SummaryScreen
import app.nival.ui.screens.WaterPage
import app.nival.ui.theme.C
import app.nival.ui.theme.Dark
import app.nival.ui.theme.Light
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.Motion
import app.nival.ui.theme.NivalTheme
import app.nival.ui.theme.T
import app.nival.ui.theme.Tone
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

typealias Ask = (List<String>, (Map<String, Boolean>) -> Unit) -> Unit

val LocalAsk = staticCompositionLocalOf<Ask> { { _, _ -> } }

enum class Part { MORNING, DAY, EVENING, NIGHT;
    val dark get() = this == EVENING || this == NIGHT
    companion object { fun of(t: LocalTime) = when (t.hour) { in 5..10 -> MORNING; in 11..16 -> DAY; in 17..20 -> EVENING; else -> NIGHT } }
}

private val TABS = listOf(TabItem("Jour", Ic.Sun), TabItem("Sport", Ic.Run), TabItem("Sommeil", Ic.Moon), TabItem("Eau", Ic.Drop), TabItem("Bilan", Ic.Bars))

/** Heure locale, relue chaque minute. */
@Composable
fun minuteClock(): State<LocalTime> = produceState(LocalTime.now()) { while (true) { delay(60_000L - System.currentTimeMillis() % 60_000L + 20); value = LocalTime.now() } }

/** Temps écoulé d'une horloge de séance, rafraîchi pile à chaque seconde. */
@Composable
fun elapsed(m: Model, t: Ticker): State<Long> = produceState(t.at(m.engine.now()), t) { while (true) { val v = t.at(m.engine.now()); value = v; if (!t.running) return@produceState; delay(1000L - v % 1000L + 8) } }

@Composable
fun remaining(m: Model, t: Countdown): State<Long> = produceState(t.left(m.engine.now()), t) { while (true) { val v = t.left(m.engine.now()); value = v; if (!t.ticker.running || v <= 0) return@produceState; delay((v % 1000L).let { if (it == 0L) 1000L else it } + 8) } }

@Composable
fun App(m: Model, still: Boolean, ask: Ask) {
    val prefs by m.prefs.collectAsStateWithLifecycle(); val data by m.data.collectAsStateWithLifecycle(); val p = prefs ?: return
    if (!data.loaded) return
    val context = LocalContext.current
    val saver by produceState(false) { val pm = context.getSystemService(PowerManager::class.java); while (true) { value = pm.isPowerSaveMode; delay(20_000) } }
    val motion = remember(p, saver, still, m.heavy) { Motion(p.reduceMotion || still, p.quality == Quality.LIGHT || (p.quality == Quality.AUTO && (saver || m.heavy))) }
    CompositionLocalProvider(LocalAsk provides ask) {
        Box(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
            Crossfade(p.onboarded, animationSpec = tween(700), label = "accueil") { ready -> if (!ready) NivalTheme(Light, motion, m.haptics) { Bars(false); Box(Modifier.fillMaxSize()) { Onboarding(m, data); ToastHost(m.toast, Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp).padding(bottom = 130.dp)) { if (m.toast == it) m.toast = null } } } else Main(m, p, motion) }
        }
    }
}

@Composable
private fun Bars(dark: Boolean) {
    val view = LocalView.current; val a = LocalContext.current as? ComponentActivity ?: return
    SideEffect { WindowCompat.getInsetsController(a.window, view).run { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark } }
}

@Composable
private fun Main(m: Model, prefs: UserPreferences, motion: Motion) {
    val data by m.data.collectAsStateWithLifecycle(); val live by m.engine.live.collectAsStateWithLifecycle(); val timer by m.engine.timer.collectAsStateWithLifecycle()
    val clock by minuteClock(); val part = Part.of(clock); val ask = LocalAsk.current
    val lens = remember { LensState(m.tab) }; val back = rememberBackdrop(); val panel = remember { PanelState() }; val scope = rememberCoroutineScope()
    val scrolls = List(5) { rememberScrollState() }
    fun tone(i: Int): Tone = when (i) { 0 -> if (part.dark) Dark else Light; 2 -> Dark; else -> Light }

    LaunchedEffect(clock) { m.checkDay() }
    LaunchedEffect(m.launchFromWidget) {
        if (m.launchFromWidget) { m.launchFromWidget = false; data.sport(prefs.sportId)?.let { start(m, it.id, ask) } }
    }

    // Une page est composée à sa première visite, puis les autres en coulisse, une par une, une fois l'écran calme.
    val kept = remember { mutableStateListOf(m.tab) }
    LaunchedEffect(m.tab) { if (m.tab !in kept) kept += m.tab }
    LaunchedEffect(Unit) { delay(900); for (i in 0..4) { if (i !in kept) { kept += i; delay(220) } } }
    var from by remember { mutableIntStateOf(m.tab) }; var to by remember { mutableIntStateOf(m.tab) }
    LaunchedEffect(m.tab) { if (m.tab != to) { from = if (lens.held) from else lens.position.roundToInt().coerceIn(0, 4).let { if (it == m.tab) to else it }; to = m.tab } }

    /** Présence de chaque page selon la position de la lentille : on ne voit que le départ et l'arrivée. */
    fun presence(i: Int): Float {
        val x = lens.position
        if (lens.held || abs(x - lens.target) < 1f && lens.target.roundToInt() != to) { val a = floor(x); val f = (x - a).coerceIn(0f, 1f); return when (i) { a.toInt() -> 1f - f; ceil(x).toInt() -> f; else -> 0f } }
        if (from == to) return if (i == to) 1f else 0f
        val f = ((x - from) / (to - from)).coerceIn(0f, 1f)
        return when (i) { to -> f; from -> 1f - f; else -> 0f }
    }
    /** La page du dessus se fond sur l'autre, qui reste opaque : aucun creux de lumière pendant le passage. */
    val above by remember { derivedStateOf { val v = (0..4).filter { presence(it) > .001f }; if (to in v) to else v.maxOrNull() ?: to } }
    val dark by remember(part) { derivedStateOf { (0..4).filter { tone(it).dark }.sumOf { presence(it).toDouble() }.toFloat() } }
    val overlay = m.immersed && live != null || m.finished != null
    val calm = m.sheets.isNotEmpty() || overlay
    val barTone = if (dark > .5f) Dark else Light
    if (!overlay) Bars(barTone.dark)
    LaunchedEffect(live == null) { if (live == null) m.immersed = false }
    LaunchedEffect(live?.kind) { if (live != null && live!!.kind == SportKind.STRENGTH) m.immersed = false }

    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFFDDE5F2)) }) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            // Derrière un panneau, la page recule et se floute.
            val v = panel.visible; val s = 1f - .035f * v; scaleX = s; scaleY = s
            renderEffect = if (v > .02f && android.os.Build.VERSION.SDK_INT >= 31 && !motion.light) BlurEffect(18.dp.toPx() * v, 18.dp.toPx() * v) else null
        }) {
            Box(Modifier.fillMaxSize().backdrop(back)) {
                for (i in kept.sorted()) key(i) {
                    val near by remember { derivedStateOf { presence(i) > .001f } }; val on = near && !overlay
                    NivalTheme(tone(i), motion.copy(light = motion.light || !on || calm), m.haptics) {
                        // Les pages cachées gardent leur état mais ne sont ni dessinées ni animées.
                        Box(Modifier.fillMaxSize().zIndex(if (i == above) 1f else 0f).graphicsLayer {
                            val f = presence(i); alpha = if (f <= .001f) 0f else if (i == above) f else 1f
                            if (f <= .001f) translationX = size.width * 2
                        }) {
                            val scroll = scrolls[i]
                            CompositionLocalProvider(LocalPassage provides remember(motion) { Passage({ presence(i) }, { if (motion.reduced) 0f else (i - lens.position).coerceIn(-1f, 1f) }) }) { when (i) {
                                0 -> DayPage(m, data, prefs, live, part, scroll, on); 1 -> SportPage(m, data, prefs, live, scroll, on); 2 -> SleepPage(m, data, scroll, on)
                                3 -> WaterPage(m, data, scroll, on); else -> ReportPage(m, data, scroll, on)
                            } }
                        }
                    }
                }
            }
        }
        val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().coerceAtLeast(12.dp) + 4.dp
        NivalTheme(barTone, motion, m.haptics) {
            CompositionLocalProvider(LocalBackdrop provides back) {
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = bottom).graphicsLayer { val v = panel.visible; alpha = 1f - v; translationY = v * 40.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
                    MiniLive(m, live, timer)
                    LensBar(TABS, m.tab, lens, onAgain = { scope.launch { scrolls[m.tab].animateScrollTo(0, spring(1f, 220f)) } }) { m.tab = it }
                }
            }
        }
        AnimatedVisibility(m.immersed && live != null, enter = fadeIn(tween(260)) + scaleIn(tween(420), 1.06f), exit = fadeOut(tween(220)) + scaleOut(tween(260), .97f)) {
            val kept0 = remember { mutableStateOf(live) }; if (live != null) kept0.value = live
            kept0.value?.let { l -> NivalTheme(Light, motion, m.haptics) { Bars(false); SessionScreen(m, data, l, prefs) } }
        }
        AnimatedVisibility(m.finished != null, enter = fadeIn(tween(320)) + slideInVertically { it / 12 }, exit = fadeOut(tween(260))) {
            val w = remember { m.finished }; if (w != null) NivalTheme(Dark, motion, m.haptics) { Bars(true); SummaryScreen(m, data, w) }
        }
        // Le dernier panneau reste affiché le temps de sa sortie, quel que soit le bouton qui l'a fermé.
        val sheet = m.sheets.lastOrNull(); var held by remember { mutableStateOf<Sheet?>(null) }
        LaunchedEffect(sheet) { if (sheet != null) held = sheet else if (held != null) { panel.open.animateTo(0f, if (motion.reduced) tween(90) else spring(1f, 520f)); panel.pull = 0f; held = null } }
        NivalTheme(if (overlay && m.finished != null) Dark else if (overlay) Light else tone(m.tab), motion, m.haptics) {
            (sheet ?: held)?.let { s -> key(s) { Panel(panel, sheet != null, { m.close() }) { CompositionLocalProvider(LocalOpen provides (sheet != null)) { SheetContent(m, data, prefs, s) } } } }
            // Sur Jour, le message se range à gauche : le bouton d'eau reste libre pour un second verre.
            val day = sheet == null && !overlay && m.tab == 0
            ToastHost(m.toast, if (m.immersed || sheet != null) Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = if (sheet != null) 8.dp else 64.dp, start = 20.dp, end = 20.dp) else Modifier.align(if (day) Alignment.BottomStart else Alignment.BottomCenter).padding(horizontal = 20.dp).padding(bottom = bottom + if (sheet == null && !overlay) BarHeight + (if (day) 20.dp else 12.dp) else 12.dp).widthIn(max = if (day) 246.dp else 440.dp)) { if (m.toast == it) m.toast = null }
        }
    }
    BackHandler(m.sheets.isEmpty() && !overlay && m.tab != 0) { m.tab = 0 }
    BackHandler(m.immersed) { m.immersed = false }
}

/** Lance un sport : le chrono part tout de suite, le GPS le rejoint dès que l'autorisation est donnée. */
fun start(m: Model, sportId: String, ask: Ask) {
    val s = m.data.value.sport(sportId) ?: return
    m.begin(s)
    val wanted = buildList { if (s.gps) { add(android.Manifest.permission.ACCESS_FINE_LOCATION); add(android.Manifest.permission.ACCESS_COARSE_LOCATION) }; add(android.Manifest.permission.POST_NOTIFICATIONS) }
    ask(wanted) { got ->
        if (s.gps) { val ok = got[android.Manifest.permission.ACCESS_FINE_LOCATION] == true; m.engine.track(ok); if (!ok) m.say("Sans position précise, NIVAL compte le temps. Tu pourras noter la distance à la fin.") }
    }
}

/** Rappel discret d'une séance ou d'un repos en cours, au-dessus du menu. */
@Composable
private fun MiniLive(m: Model, live: Live?, timer: Countdown?) {
    // Jour montre déjà « Reprendre » avec le temps : la pastille n'y sert que pour un repos.
    val show = timer != null || live != null && m.tab != 0 && !(live.kind == SportKind.STRENGTH && m.tab == 1)
    AnimatedVisibility(show && !m.immersed, enter = fadeIn() + slideInVertically { it / 2 }, exit = fadeOut() + slideOutVertically { it / 2 }) {
        Row(Modifier.padding(bottom = 10.dp).height(46.dp).tap("Revenir à la séance") { if (timer != null) m.open(Sheet.Timer) else if (live?.kind == SportKind.STRENGTH) m.tab = 1 else m.immersed = true }
            .pane(23.dp, if (LocalTone.current.dark) Color(0xD9401A30) else Color(0xE6F6F3F8)).padding(horizontal = 18.dp), Arrangement.Center, Alignment.CenterVertically) {
            if (timer != null) { val left by remaining(m, timer); Icon(Ic.Timer, 20.dp, LocalTone.current.accent); Spacer(Modifier.width(10.dp)); Txt((if (timer.rest) "Repos " else "Minuteur ") + F.chrono(left + 999), T.Label.copy(fontFeatureSettings = "tnum")) }
            else if (live != null) { val t by elapsed(m, live.ticker); Icon(if (live.ticker.running) Ic.Play else Ic.Pause, 18.dp, LocalTone.current.accent); Spacer(Modifier.width(10.dp)); Txt("${live.sportName} ${F.chrono(t)}", T.Label.copy(fontFeatureSettings = "tnum")) }
        }
    }
}

/** Passage d'un onglet à l'autre : les paysages se fondent, les textes se relaient sans jamais se superposer. */
class Passage(val presence: () -> Float, val offset: () -> Float)
val LocalPassage = staticCompositionLocalOf { Passage({ 1f }, { 0f }) }

/** Ce que reçoit une scène de fond : défilement, horloge d'ambiance et inclinaison. */
class Air(val scroll: () -> Float, val time: () -> Float, val tilt: () -> Offset, val veil: () -> Float)

/**
 * Une page : un paysage fixe, une première vue qui remplit l'écran, puis la suite au défilement. Le paysage est gardé
 * dans son propre calque pour que le verre posé dessus puisse le dévier.
 */
@Composable
fun PageFrame(active: Boolean, scroll: ScrollState, scene: @Composable (Air) -> Unit, first: @Composable ColumnScope.(Air) -> Unit, more: @Composable ColumnScope.() -> Unit) {
    val motion = LocalMotion.current; val run = active && motion.ambient; val time = ambientTime(run); val lean = tilt(run); val back = rememberBackdrop(); val pass = LocalPassage.current
    val fog = if (LocalTone.current.dark) Color(0xFF2A1024) else Color(0xFFE6EBF5); val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(); val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().coerceAtLeast(12.dp) + BarHeight + 12.dp
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight; val air = remember { Air({ scroll.value.toFloat() }, { time.value }, { lean.value }, { (scroll.value / 900f).coerceIn(0f, .80f) }) }
        Box(Modifier.fillMaxSize().backdrop(back)) { scene(air) }
        CompositionLocalProvider(LocalBackdrop provides back) {
            Column(Modifier.fillMaxSize().graphicsLayer { val f = ((pass.presence() - .46f) / .5f).coerceIn(0f, 1f); alpha = f * f * (3f - 2f * f); translationX = pass.offset() * 44.dp.toPx() }.verticalScroll(scroll)) {
                // Sur un écran très court ou avec une grande police, la première vue s'allonge au lieu de se tasser.
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                Column(Modifier.fillMaxWidth().height(maxOf(full, 700.dp * maxOf(1f, scale))).padding(top = top, bottom = foot)) { first(air) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = foot + 28.dp)) { more() }
            }
            // L'heure et la batterie restent lisibles quand le contenu passe dessous.
            Spacer(Modifier.fillMaxWidth().height(top + 22.dp).graphicsLayer { alpha = (scroll.value / (72.dp.toPx())).coerceIn(0f, 1f) * pass.presence() }.background(Brush.verticalGradient(0f to fog, .55f to fog.copy(alpha = .88f), 1f to fog.copy(alpha = 0f))))
        }
    }
}

/** En-tête commun : NIVAL, la sphère de l'assistant, une action propre à la page, le titre. */
@Composable
fun Header(m: Model, title: String, sub: String?, icon: Ic, label: String, onSub: (() -> Unit)? = null, onIcon: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Brand(Modifier.weight(1f)); Orb(Modifier.size(44.dp)) { m.open(Sheet.Assistant) }; Spacer(Modifier.width(6.dp)); Round(icon, label, Modifier, 48.dp, 27.dp, plain = true, onClick = onIcon)
        }
        Title(title, Modifier.padding(top = 2.dp))
        if (sub != null) Txt(sub, T.Caps, LocalTone.current.text, Modifier.padding(top = 6.dp).then(if (onSub != null) Modifier.tap(onClick = onSub) else Modifier), 1, glow = true)
    }
}
