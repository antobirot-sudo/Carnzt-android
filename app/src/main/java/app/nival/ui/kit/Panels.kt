package app.nival.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlinx.coroutines.launch

/** Avancement d'un panneau : 0 fermé, 1 ouvert. La page derrière lit cette valeur pour se flouter. */
class PanelState { val open = Animatable(0f); var height by mutableFloatStateOf(1f); internal var pull by mutableFloatStateOf(0f)
    val visible get() = (open.value * (1f - (pull / height).coerceIn(0f, 1f))).coerceIn(0f, 1f) }

/**
 * Panneau qui monte du bas : une plaque de verre épaisse. On le referme en le tirant, par le voile ou par Retour.
 */
@Composable
fun Panel(state: PanelState, active: Boolean, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val tone = LocalTone.current; val motion = LocalMotion.current; val scope = rememberCoroutineScope(); val scroll = rememberScrollState(); val close by rememberUpdatedState(onClose)
    var leaving by remember { mutableStateOf(false) }
    fun leave() { if (leaving || !active) return; leaving = true; scope.launch { state.open.animateTo(0f, if (motion.reduced) tween(90) else spring(1f, 520f)); state.pull = 0f; close() } }
    fun settle(v: Float) { if (state.pull > state.height * .28f || v > 1400f) leave() else scope.launch { val a = Animatable(state.pull); a.animateTo(0f, spring(.8f, 420f)) { state.pull = value } } }
    LaunchedEffect(active) { if (!active) return@LaunchedEffect; leaving = false; state.pull = 0f; if (motion.reduced) state.open.snapTo(1f) else state.open.animateTo(1f, spring(.86f, 320f)) }
    BackHandler(active) { leave() }
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0 && state.pull > 0) { val d = maxOf(available.y, -state.pull); state.pull += d; return Offset(0f, d) }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0 && source == NestedScrollSource.UserInput) { state.pull += available.y; return available.copy(x = 0f) }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity { if (state.pull > 0) { settle(available.y); return available }; return Velocity.Zero }
        }
    }
    Box(Modifier.fillMaxSize().imePadding(), Alignment.BottomCenter) {
        Spacer(Modifier.fillMaxSize().graphicsLayer { alpha = state.visible }.drawBehind { drawRect(if (tone.dark) Color(0x80140711) else Color(0x4D2A2F4C)) }
            .semantics { contentDescription = "Fermer"; dismiss { leave(); true } }.tap(depth = 0f, haptic = false) { leave() })
        Column(
            Modifier.fillMaxWidth().padding(top = 44.dp).onSizeChanged { state.height = it.height.toFloat().coerceAtLeast(1f) }
                .graphicsLayer { translationY = size.height * (1f - state.open.value) + state.pull }
                .drawBehind {
                    val r = 34.dp.toPx(); val sz = Size(size.width, size.height + 80.dp.toPx())
                    drawRoundRect(tone.panel, size = sz, cornerRadius = CornerRadius(r))
                    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (tone.dark) .10f else .55f), Color.Transparent), endY = 120.dp.toPx()), size = sz, cornerRadius = CornerRadius(r))
                    drawRoundRect(Brush.verticalGradient(listOf(tone.rim, Color.Transparent), endY = 60.dp.toPx()), size = sz, cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
                }.clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)).nestedScroll(nested),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(); val v = VelocityTracker()
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                        v.addPosition(e.uptimeMillis, e.position); state.pull = (state.pull + e.positionChange().y).coerceAtLeast(0f); e.consume()
                        if (!e.pressed) break
                    }
                    settle(v.calculateVelocity().y)
                }
            }, Alignment.Center) { Spacer(Modifier.size(38.dp, 4.dp).drawBehind { drawRoundRect(tone.soft.copy(alpha = .35f), cornerRadius = CornerRadius(size.height)) }) }
            Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal = 24.dp).padding(bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()), content = content)
        }
    }
}

/** Vrai tant que le panneau est demandé ; faux pendant sa sortie, où son contenu ne doit plus changer. */
val LocalOpen = staticCompositionLocalOf { true }

/** Message bref avec retour en arrière possible. */
data class Toast(val text: String, val undo: (() -> Unit)? = null, val id: Long = System.nanoTime())

@Composable
fun ToastHost(toast: Toast?, modifier: Modifier = Modifier, onGone: (Toast) -> Unit) {
    var shown by remember { mutableStateOf<Toast?>(null) }; val p = remember { Animatable(0f) }; val gone by rememberUpdatedState(onGone); val motion = LocalMotion.current; val reach = androidx.compose.ui.platform.LocalAccessibilityManager.current
    LaunchedEffect(toast) {
        if (toast != null) { shown = toast; p.animateTo(1f, if (motion.reduced) tween(80) else spring(.72f, 380f)); val rest = if (toast.undo != null) 5200L else 2600L; kotlinx.coroutines.delay(reach?.calculateRecommendedTimeoutMillis(rest, containsText = true, containsControls = toast.undo != null) ?: rest); p.animateTo(0f, tween(180)); gone(toast) }
        else if (shown != null) { p.animateTo(0f, tween(140)); shown = null }
    }
    val t = shown ?: return; if (p.value <= .001f && toast == null) return
    Row(modifier.graphicsLayer { alpha = p.value.coerceIn(0f, 1f); translationY = (1 - p.value) * 30.dp.toPx(); val s = .94f + .06f * p.value; scaleX = s; scaleY = s }
        .heightIn(min = 48.dp).pane(24.dp, Color(0xF22B1226)).padding(start = 20.dp, end = if (t.undo != null) 6.dp else 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(t.text, T.Label, Color(0xFFFBEFEA), Modifier.weight(1f, false).padding(vertical = 12.dp), 2)
        if (t.undo != null) Box(Modifier.height(44.dp).tap("Annuler") { t.undo.invoke(); gone(t) }.padding(horizontal = 14.dp), Alignment.Center) { Txt("Annuler", T.Label, Color(0xFFF5C3B2)) }
    }
}
