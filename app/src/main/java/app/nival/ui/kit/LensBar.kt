package app.nival.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * La lentille : une tête tirée par sa cible, une queue tirée par la tête. L'écart entre les deux étire le verre, sa
 * vitesse l'amincit. Tout est intégré depuis l'état courant : on peut l'attraper ou la rediriger en plein vol.
 */
@Stable
class LensState(start: Int) {
    var head by mutableFloatStateOf(start.toFloat()); private set
    var tail by mutableFloatStateOf(start.toFloat()); private set
    var swell by mutableFloatStateOf(0f); private set
    var wave by mutableFloatStateOf(-1f); private set
    var target = start.toFloat(); private set
    var held by mutableStateOf(false)
    private var vh = 0f; private var vt = 0f; private var vs = 0f
    var running by mutableStateOf(false); private set

    /** Position lue par les pages pour apparaître progressivement. */
    val position get() = (head + tail) / 2

    fun aim(x: Float) { target = x; running = true }
    fun jump(x: Float) { target = x; head = x; tail = x; vh = 0f; vt = 0f; swell = 0f; vs = 0f; running = false }
    fun ripple() { wave = 0f; vs += 7f; running = true }

    private val rest get() = !held && wave < 0 && abs(target - head) < .0006f && abs(head - tail) < .0008f && abs(vh) < .01f && abs(vt) < .01f && abs(swell) < .002f && abs(vs) < .02f

    /** Rend faux au repos. */
    fun step(seconds: Float): Boolean {
        val dt = seconds.coerceIn(0f, .034f); val n = (dt / .002f).toInt().coerceAtLeast(1); val s = dt / n
        var h = head; var t = tail; var w = swell
        val kh = if (held) 1600f else 330f; val kt = if (held) 420f else 210f
        repeat(n) {
            vh += (kh * (target - h) - 2 * (if (held) 1f else .80f) * sqrt(kh) * vh) * s; h += vh * s
            vt += (kt * (h - t) - 2 * .92f * sqrt(kt) * vt) * s; t += vt * s
            vs += (520f * ((if (held) .09f else 0f) - w) - 2 * .32f * sqrt(520f) * vs) * s; w += vs * s
        }
        head = h; tail = t; swell = w
        if (wave >= 0) { wave += dt / .62f; if (wave >= 1f) wave = -1f }
        if (rest) { jump(target); return false }
        return true
    }

    suspend fun drive() = snapshotFlow { running }.collect { on ->
        if (!on) return@collect
        var last = withFrameNanos { it }; var go = true
        while (go) withFrameNanos { go = step((it - last) / 1e9f); last = it }
        running = false
    }
}

data class TabItem(val label: String, val icon: Ic)

val BarHeight = 80.dp

@Composable
fun LensBar(tabs: List<TabItem>, selected: Int, state: LensState, modifier: Modifier = Modifier, onAgain: () -> Unit, onSelect: (Int) -> Unit) {
    val h = LocalHaptics.current; val motion = LocalMotion.current; val tone = LocalTone.current; val back = LocalBackdrop.current
    val pick by rememberUpdatedState(onSelect); val again by rememberUpdatedState(onAgain); val current by rememberUpdatedState(selected)
    var over by remember { mutableIntStateOf(selected) }
    var where by remember { mutableStateOf(Offset.Zero) }
    val lens = rememberGraphicsLayer()
    val shader = remember { if (shadersAvailable) RuntimeShader(Shaders.BAR) else null }

    LaunchedEffect(selected) { over = selected; if (motion.reduced) state.jump(selected.toFloat()) else if (state.target != selected.toFloat()) state.aim(selected.toFloat()) }
    LaunchedEffect(state) { state.drive() }

    val veil = if (tone.dark) Color(0.36f, .20f, .30f, .40f) else Color(.93f, .94f, .985f, .40f)
    val tint = if (tone.dark) Color(.86f, .66f, .68f, .58f) else Color(.985f, .90f, .915f, .52f)

    Box(modifier.height(BarHeight).fillMaxWidth().onGloballyPositioned { where = it.positionInRoot() }) {
        Spacer(Modifier.fillMaxSize().drawBehind {
            val pad = 24.dp.toPx(); val inset = 3.5.dp.toPx(); val r0 = size.height / 2 - inset
            val slot = (size.width - 2 * inset) / tabs.size
            fun x(p: Float) = (inset + slot * (p + .5f)).coerceIn(inset + r0, size.width - inset - r0)
            val a = min(state.head, state.tail); val b = max(state.head, state.tail); val stretch = b - a
            val r = r0 * (1f - .15f * min(stretch, 1.6f) / 1.6f) * (1f + state.swell * .55f).coerceIn(.8f, 1.12f)
            val x0 = x(a); val x1 = x(b)
            if (shader != null && back != null && android.os.Build.VERSION.SDK_INT >= 33) {
                shader.setFloatUniform("size", size.width + 2 * pad, size.height + 2 * pad); shader.setFloatUniform("pad", pad); shader.setFloatUniform("px", density)
                shader.setFloatUniform("lens", pad + x0, pad + x1, pad + size.height / 2, r)
                shader.setFloatUniform("wave", pad + x(state.head), state.wave)
                shader.setFloatUniform("veil", veil.red, veil.green, veil.blue, veil.alpha); shader.setFloatUniform("tint", tint.red, tint.green, tint.blue, tint.alpha)
                shader.setFloatUniform("dark", if (tone.dark) 1f else 0f); shader.setFloatUniform("lift", if (state.held) 1f else 0f)
                drawGlass(lens, back, shader, where, pad, if (motion.light) 0f else 3.dp.toPx())
            } else {
                val c = CornerRadius(size.height / 2)
                drawRoundRect(Brush.verticalGradient(listOf(veil.copy(alpha = .78f), veil.copy(alpha = .66f))), cornerRadius = c); glassEdge(tone, size.height / 2)
                val top = size.height / 2 - r
                drawRoundRect(Brush.verticalGradient(listOf(tint.copy(alpha = .95f), tint.copy(alpha = .70f))), Offset(x0 - r, top), Size(x1 - x0 + 2 * r, 2 * r), CornerRadius(r))
                drawRoundRect(Color.White.copy(alpha = if (tone.dark) .35f else .85f), Offset(x0 - r, top), Size(x1 - x0 + 2 * r, 2 * r), CornerRadius(r), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        })
        Row(Modifier.fillMaxSize().padding(horizontal = 3.5.dp).pointerInput(tabs.size, motion.reduced) {
            awaitEachGesture {
                val down = awaitFirstDown(); val slot = size.width.toFloat() / tabs.size; val v = VelocityTracker()
                var travel = 0f; var drag = false; val grab = down.position.x / slot - .5f - state.head
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    v.addPosition(e.uptimeMillis, e.position); travel += e.positionChange().x
                    if (!drag && abs(travel) > viewConfiguration.touchSlop) { drag = true; state.held = true; h.select() }
                    if (drag) {
                        e.consume()
                        val keep = if (abs(grab) < .6f) grab * .3f else 0f
                        val p = (e.position.x / slot - .5f - keep).coerceIn(-.10f, tabs.size - .90f)
                        if (motion.reduced) state.jump(p) else state.aim(p)
                        val o = p.roundToInt().coerceIn(0, tabs.lastIndex); if (o != over) { over = o; h.tab() }
                    }
                    if (!e.pressed) {
                        if (drag) {
                            val speed = v.calculateVelocity().x / slot
                            val to = (e.position.x / slot - .5f + sign(speed) * min(abs(speed) * .06f, .5f)).roundToInt().coerceIn(0, tabs.lastIndex)
                            state.held = false; over = to; if (motion.reduced) state.jump(to.toFloat()) else state.aim(to.toFloat()); if (to != current) pick(to)
                        } else {
                            e.consume(); val to = (e.position.x / slot).toInt().coerceIn(0, tabs.lastIndex)
                            if (to == current) { h.ripple(); if (!motion.reduced) state.ripple(); again() } else { h.tab(); pick(to) }
                        }
                        break
                    }
                }
                if (state.held) { state.held = false; state.aim(current.toFloat()) }
            }
        }) {
            tabs.forEachIndexed { i, tab ->
                val on = i == over
                Column(
                    Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {
                        role = Role.Tab; this.selected = i == selected; contentDescription = tab.label
                        onClick { if (i == current) again() else pick(i); true }
                    }.graphicsLayer {
                        // Le verre qui passe grossit l'icône et la pousse devant lui.
                        val d = i - state.position; val near = (1f - abs(d)).coerceIn(0f, 1f)
                        val k = 1f + .07f * near + state.swell * .4f * near; scaleX = k; scaleY = k
                        translationX = (state.head - state.tail) * near * (1 - near) * 22.dp.toPx()
                        translationY = -1.2.dp.toPx() * near
                    },
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val idle = if (tone.dark) Color(0xFFF3E4E4) else C.Ink
                    val color = if (on) C.Deep else idle
                    Icon(tab.icon, 26.dp, color, stroke = if (on) 1.65f else 1.45f)
                    Spacer(Modifier.height(5.dp))
                    Txt(tab.label, T.Tiny.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium), color, maxLines = 1)
                }
            }
        }
    }
}
