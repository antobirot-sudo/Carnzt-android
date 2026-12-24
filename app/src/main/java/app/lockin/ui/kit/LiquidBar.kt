package app.lockin.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * La physique de la goutte. Une tête tirée vers la destination, une traîne tirée par la tête, une masse qui passe de
 * l'une à l'autre et une oscillation de surface. Tout est intégré depuis l'état courant : changer d'avis en plein
 * mouvement ne provoque donc aucun saut. Unité de position : l'onglet.
 */
class Drop(start: Float) {
    var head = start; private set
    var tail = start; private set
    var mass = 1f; private set
    var wobble = 0f; private set
    var speed = 0f; private set
    private var tailSpeed = 0f
    private var wobbleSpeed = 0f
    var target = start; private set
    var held = false
    var wave = -1f; private set
    var waveAt = start; private set

    val separation get() = abs(head - tail)

    fun aim(to: Float) {
        // Compression avant le départ.
        if (!held && abs(to - target) > 0.4f) wobbleSpeed -= 4.2f
        target = to
    }

    fun ripple() {
        wave = 0f
        waveAt = head
        wobbleSpeed -= 5f
    }

    fun jump(to: Float) { target = to; head = to; tail = to; speed = 0f; tailSpeed = 0f; mass = 1f; wobble = 0f; wobbleSpeed = 0f }

    val resting
        get() = !held && wave < 0f && abs(target - head) < 0.0008f && abs(speed) < 0.012f && separation < 0.002f &&
            abs(wobble) < 0.002f && abs(wobbleSpeed) < 0.03f

    fun step(seconds: Float) {
        val dt = seconds.coerceIn(0f, 0.034f)
        val n = (dt / 0.002f).toInt().coerceAtLeast(1)
        val s = dt / n
        val stiff = if (held) 1500f else 1500f
        repeat(n) {
            speed += (stiff * (target - head) - 2f * 0.80f * sqrt(stiff) * speed) * s
            head += speed * s
            // La traîne s'attarde tant qu'elle porte la matière, puis rattrape la tête.
            val pullBack = if (held) 700f else TAIL * (0.30f + 1.15f * mass)
            tailSpeed += (pullBack * (head - tail) - 2f * 0.94f * sqrt(pullBack) * tailSpeed) * s
            tail += tailSpeed * s

            // La masse reste derrière tant que la tête a du chemin, puis la rejoint.
            val left = if ((target - head) * speed > 0f) abs(target - head) else 0f
            val goal = 1f - left / (left + 0.30f * separation + 0.02f)
            mass += (goal - mass) * (1f - exp(-s / if (goal < mass) 0.010f else 0.075f))

            val stretch = min(abs(speed) * 0.018f, 0.16f)
            wobbleSpeed += (WOBBLE * (stretch - wobble) - 2f * 0.26f * sqrt(WOBBLE) * wobbleSpeed) * s
            wobble += wobbleSpeed * s
        }
        if (wave >= 0f) { wave += dt / 0.62f; if (wave >= 1f) wave = -1f }
        if (resting) { head = target; tail = target; speed = 0f; tailSpeed = 0f; mass = 1f; wobble = 0f; wobbleSpeed = 0f }
    }

    /** Rayon relatif de la tête : elle part petite, arrive pleine. */
    val headSize get() = 0.66f + 0.34f * sqrt(mass.coerceIn(0f, 1f))
    val tailSize get() = sqrt((1f - mass).coerceIn(0f, 1f)) * 0.97f + 0.10f * (separation * 3f).coerceIn(0f, 1f)

    private companion object {
        const val TAIL = 430f
        const val WOBBLE = 1050f
    }
}

data class Tab(val label: String, val icon: Ic)

private val PAD = 22.dp
private val INSET = 5.dp

@Composable
fun LiquidBar(
    tabs: List<Tab>,
    selected: Int,
    modifier: Modifier = Modifier,
    height: Dp = 74.dp,
    onAgain: () -> Unit = {},
    onSelect: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val reduce = LocalReduce.current
    val drop = remember(tabs.size) { Drop(selected.toFloat()) }
    var frame by remember { mutableLongStateOf(0L) }
    var running by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val again by rememberUpdatedState(onAgain)
    var hover by remember { mutableIntStateOf(selected) }

    LaunchedEffect(selected, tabs.size) {
        hover = selected
        if (reduce) drop.jump(selected.toFloat()) else drop.aim(selected.toFloat())
        frame++; running = true
    }
    // La boucle ne vit que pendant le mouvement : au repos, la barre ne coûte rien.
    LaunchedEffect(drop) {
        snapshotFlow { running }.collect { on ->
            if (!on) return@collect
            var last = withFrameNanos { it }
            while (!drop.resting) {
                withFrameNanos { t -> drop.step((t - last) / 1e9f); last = t; frame = t }
            }
            running = false
        }
    }

    Box(modifier.height(height)) {
        Spacer(
            Modifier.fillMaxSize().drawWithCache {
                val shader = RuntimeShader(Shaders.LIQUID)
                val brush = ShaderBrush(shader)
                val pad = PAD.toPx()
                val area = Size(size.width + 2 * pad, size.height + 2 * pad)
                val inset = INSET.toPx()
                val ry = size.height / 2 - inset
                val slot = (size.width - 2 * inset) / tabs.size
                val rx = min(slot * 0.49f, ry * 1.42f)
                shader.setFloatUniform("size", area.width, area.height)
                shader.setFloatUniform("pad", pad)
                shader.setFloatUniform("px", density)
                val bound = pad + inset + rx * 0.93f
                fun x(p: Float) = (pad + inset + slot * (p + 0.5f)).coerceIn(bound, area.width - bound)
                onDrawBehind {
                    frame // abonne le dessin, et lui seul, à l'animation
                    val h = drop.headSize
                    val t = drop.tailSize
                    val w = drop.wobble
                    val cy = area.height / 2
                    val apart = (drop.separation * slot / (rx * 0.9f)).coerceIn(0f, 1f)
                    val gap = drop.separation
                    // Entre voisins la place manque : les deux masses se resserrent pour laisser voir le pont.
                    val slim = 1f - (0.36f - 0.23f * (gap - 0.6f).coerceIn(0f, 1f)) * apart
                    shader.setFloatUniform("head", x(drop.head), cy, rx * h * (1 + w) * slim, ry * h * (1 - 0.6f * w))
                    shader.setFloatUniform("tail", x(drop.tail), cy, rx * t * 0.94f * slim, ry * t * 0.94f)
                    shader.setFloatUniform("neck", (17f + 15f * (gap - 0.6f).coerceIn(0f, 1f)).dp.toPx() * apart * apart * (3 - 2 * apart))
                    shader.setFloatUniform("bridge", ry * 0.40f * apart * t.coerceAtMost(1f) / (1f + 0.75f * gap * gap))
                    shader.setFloatUniform("wave", x(drop.waveAt), drop.wave.coerceAtLeast(0f))
                    shader.setFloatUniform("flow", drop.speed * 0.12f)
                    translate(-pad, -pad) { drawRect(brush, Offset.Zero, area) }
                }
            },
        )
        Row(
            Modifier.fillMaxSize().padding(horizontal = INSET).pointerInput(tabs.size, reduce) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val slot = size.width.toFloat() / tabs.size
                    val tracker = VelocityTracker()
                    var travel = 0f
                    var dragging = false
                    fun at(x: Float) = (x / slot - 0.5f)
                    val grab = at(down.position.x) - drop.head
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(e.uptimeMillis, e.position)
                        travel += e.positionChange().x
                        if (!dragging && abs(travel) > viewConfiguration.touchSlop) { dragging = true; drop.held = true; running = true }
                        if (dragging) {
                            e.consume()
                            // Attrapée loin de la goutte, elle rejoint le doigt au lieu de garder l'écart.
                            val offset = if (abs(grab) < 0.6f) grab * 0.25f else 0f
                            val p = (at(e.position.x) - offset).coerceIn(-0.12f, tabs.size - 0.88f)
                            if (reduce) drop.jump(p) else drop.aim(p)
                            running = true
                            val over = p.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (over != hover) { hover = over; haptics.notch() }
                        }
                        if (!e.pressed) {
                            if (dragging) {
                                val v = tracker.calculateVelocity().x / slot
                                val to = (at(e.position.x) + sign(v) * min(abs(v) * 0.06f, 0.5f)).roundToInt().coerceIn(0, tabs.lastIndex)
                                drop.held = false
                                drop.aim(to.toFloat()); hover = to; running = true
                                if (to != current) { haptics.tab(); select(to) }
                            } else if (!e.isConsumed && abs(e.position.y - size.height / 2f) < size.height) {
                                e.consume()
                                val to = (e.position.x / slot).toInt().coerceIn(0, tabs.lastIndex)
                                if (to == current) {
                                    haptics.ripple()
                                    if (!reduce) { drop.ripple(); running = true }
                                    again()
                                } else { haptics.tab(); select(to) }
                            }
                            break
                        }
                    }
                    if (drop.held) { drop.held = false; drop.aim(current.toFloat()); running = true }
                }
            },
        ) {
            tabs.forEachIndexed { i, tab ->
                val on = i == hover
                Column(
                    Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) {
                        role = Role.Tab
                        this.selected = i == selected
                        onClick(tab.label) { if (i == current) again() else select(i); true }
                    },
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, 24.dp, if (on) C.Glow else C.Ivory.copy(alpha = 0.82f))
                    Spacer(Modifier.height(5.dp))
                    Txt(tab.label, if (on) T.Tiny.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) else T.Tiny,
                        color = if (on) C.Ivory else C.Ivory.copy(alpha = 0.78f), maxLines = 1)
                }
            }
        }
    }
}
