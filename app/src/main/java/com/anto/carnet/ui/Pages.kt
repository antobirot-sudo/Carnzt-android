package com.anto.carnet.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.*
import com.anto.carnet.*
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Les pages visitées restent montées (défilement et saisie conservés, aucun écran blanc) ; celles qui sont
 * cachées ne sont ni placées ni dessinées. L'ancienne page s'efface avant que la nouvelle devienne lisible.
 */
@Composable
fun PageHost(tab: Int, count: Int, page: @Composable (Int) -> Unit) {
    val seen = remember { mutableStateListOf(tab) }
    if (tab !in seen) SideEffect { seen.add(tab) }
    val al = remember { List(count) { Animatable(if (it == tab) 1f else 0f) } }
    val x = remember { List(count) { Animatable(0f) } }
    var last by remember { mutableIntStateOf(tab) }
    val dens = LocalDensity.current
    LaunchedEffect(tab) {
        if (last == tab && al[tab].value == 1f) return@LaunchedEffect
        val dir = if (tab > last) 1f else -1f
        last = tab
        val far = with(dens) { 34.dp.toPx() }; val near = with(dens) { 16.dp.toPx() }
        for (i in 0 until count) if (i != tab) {
            launch { al[i].animateTo(0f, tween((110 * al[i].value).roundToInt().coerceAtLeast(1), easing = LinearEasing)) }
            if (al[i].value > 0f) launch { x[i].animateTo(-dir * near, tween(260, easing = Motion.standard)) }
        }
        // si la page était encore en train de partir, elle revient d'où elle est
        if (al[tab].value < 0.05f) x[tab].snapTo(dir * far)
        launch { x[tab].animateTo(0f, tween(300, 20, Motion.standard)) }
        al[tab].animateTo(1f, tween(210, 80, Motion.standard))
    }
    Box(Modifier.fillMaxSize()) {
        for (i in 0 until count) if (i == tab || i in seen) key(i) {
            val shown by remember { derivedStateOf { al[i].value > 0.001f } }
            CompositionLocalProvider(LocalPageVisible provides (i == tab)) {
                Box(Modifier.fillMaxSize()
                    .layout { m, c -> val p = m.measure(c); layout(p.width, p.height) { if (shown || i == tab) p.placeWithLayer(0, 0, zIndex = if (i == tab) 1f else 0f) { this.alpha = al[i].value; translationX = x[i].value } } }) { page(i) }
            }
        }
    }
}

/** Grand titre devenu petit, collé en haut pendant le défilement. Laisse la place à l'île. */
@Composable
fun StickyTitle(a: String, b: String, show: Boolean) {
    val p by animateFloatAsState(if (show) 1f else 0f, tween(240, easing = Motion.standard), label = "sticky")
    val on by remember { derivedStateOf { p > 0.001f } }
    if (on) Box(Modifier.fillMaxWidth().graphicsLayer { alpha = p }
        .background(Brush.verticalGradient(0f to C.bg, 0.88f to C.bg, 1f to C.bg.copy(alpha = 0f))).statusBarsPadding().height(76.dp).padding(start = 22.dp, bottom = 8.dp), contentAlignment = Alignment.CenterStart) {
        androidx.compose.material3.Text(buildAnnotatedString { append(a); withStyle(SpanStyle(color = C.acc, fontStyle = FontStyle.Italic)) { append(b) } },
            fontFamily = Serif, fontWeight = FontWeight(500), fontSize = 23.sp, color = C.ink, maxLines = 1, modifier = Modifier.graphicsLayer { translationY = (1f - p) * 10.dp.toPx() })
    }
}

/** Marge basse des listes : barre système + navigation flottante + respiration. */
@Composable
fun bottomRoom(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 62.dp + 16.dp + 34.dp

// ————— Note qui s'ouvre depuis sa carte —————

@Stable
class NoteStage {
    var id by mutableStateOf<String?>(null)
    var closing by mutableStateOf(false)
    var from by mutableStateOf(Rect.Zero)
    var titleFrom by mutableStateOf(Offset.Zero)
    var titleTo by mutableStateOf(Offset.Unspecified)
    val p = Animatable(0f)
    val live get() = id != null
}

@Composable
fun NoteStageView(st: NoteStage, onGone: () -> Unit, content: @Composable (titleAlpha: () -> Float, bodyAlpha: () -> Float) -> Unit) {
    val id = st.id ?: return
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(id, st.closing) {
        if (st.closing) { st.p.animateTo(0f, spring(0.95f, 330f, 0.002f)); gone() } else st.p.animateTo(1f, Motion.expandSpec(0.001f))
    }
    val note = Store.state.notes.firstOrNull { it.id == id }
    val dens = LocalDensity.current
    fun ramp(a: Float, b: Float) = ((st.p.value - a) / (b - a)).coerceIn(0f, 1f)
    val hasCard = st.titleFrom != Offset.Zero
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        val shape = remember(st) { object : Shape {
            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                val p = st.p.value; val f = st.from
                val rad = with(density) { Motion.lerp(minOf(24.dp.toPx(), f.width / 2), 0f, p.coerceIn(0f, 1f)) }
                return Outline.Rounded(RoundRect(Motion.lerp(f.left, 0f, p), Motion.lerp(f.top, 0f, p), Motion.lerp(f.right, size.width, p), Motion.lerp(f.bottom, size.height, p), CornerRadius(rad)))
            }
        } }
        // lire p dans le bloc fait redécouper la couche à chaque image, sans remesurer la page
        Box(Modifier.fillMaxSize().graphicsLayer { clip = true; this.shape = if (st.p.value >= 0.999f) RectangleShape else object : Shape by shape {} }.background(C.bg)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - ramp(0f, 0.6f) }.background(C.sheet))
            if (note != null && hasCard) Box(Modifier.offset { IntOffset(st.from.left.roundToInt(), st.from.top.roundToInt()) }.width(with(dens) { st.from.width.toDp() }).graphicsLayer { alpha = 1f - ramp(0f, 0.28f) }) { NoteCard(note, {}) }
            content({ if (hasCard) ramp(0.62f, 0.86f) else ramp(0.3f, 0.7f) }, { ramp(0.35f, 0.9f) })
        }
        // le titre de la carte voyage jusqu'au titre de la page
        if (note != null && hasCard) {
            val w = with(dens) { (st.from.width.toDp() - 32.dp).coerceAtLeast(40.dp) }
            Box(Modifier.graphicsLayer {
                val p = st.p.value; val to = if (st.titleTo.isSpecified) st.titleTo else st.titleFrom
                val tx = Motion.lerp(st.titleFrom.x, to.x, p); val ty = Motion.lerp(st.titleFrom.y, to.y, p)
                val s = Motion.lerp(1f, 30f / 21f, p)
                translationX = tx; translationY = ty; scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f); alpha = 1f - ramp(0.62f, 0.86f)
            }.width(w)) { T(note.t.ifBlank { "Sans titre" }, 21.sp, serif = true, weight = FontWeight(500), lineHeight = 24.sp, maxLines = 3) }
        }
    }
}

// ————— Menu contextuel d'une note —————

data class NoteMenuAt(val id: String, val rect: Rect)

@Composable
fun NoteMenu(at: NoteMenuAt?, onClose: () -> Unit, onOpen: (String, Rect) -> Unit) {
    var keep by remember { mutableStateOf<NoteMenuAt?>(null) }
    if (at != null) keep = at
    val p by animateFloatAsState(if (at != null) 1f else 0f, if (at != null) Motion.expandSpec() else tween(150, easing = Motion.micro), label = "nm", finishedListener = { if (it == 0f) keep = null })
    val m = keep ?: return
    val n = Store.state.notes.firstOrNull { it.id == m.id }
    if (at != null) androidx.activity.compose.BackHandler { onClose() }
    if (n == null) return
    BoxWithConstraints(Modifier.fillMaxSize().then(if (at != null) Modifier.pointerInput(Unit) { detectTapGestures { onClose() } } else Modifier)) {
        val W = constraints.maxWidth.toFloat(); val H = constraints.maxHeight.toFloat()
        val d = LocalDensity.current
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = p.coerceIn(0f, 1f) }.background(C.night.copy(alpha = 0.34f)))
        with(d) {
            val mw = 268.dp.toPx(); val mh = 232.dp.toPx()
            val below = m.rect.bottom + mh + 90.dp.toPx() < H
            val my = if (below) m.rect.bottom + 10.dp.toPx() else (m.rect.top - mh - 10.dp.toPx()).coerceAtLeast(60.dp.toPx())
            val mx = m.rect.left.coerceAtMost(W - mw - 16.dp.toPx())
            val ox = ((m.rect.center.x - mx) / mw).coerceIn(0f, 1f)
            Box(Modifier.offset { IntOffset(m.rect.left.roundToInt(), m.rect.top.roundToInt()) }.width(m.rect.width.toDp()).graphicsLayer { val k = 1f + 0.025f * p; scaleX = k; scaleY = k }) { NoteCard(n, {}) }
            Column(Modifier.offset { IntOffset(mx.roundToInt(), my.roundToInt()) }.width(268.dp).graphicsLayer { val k = 0.7f + 0.3f * p; scaleX = k; scaleY = k; alpha = p.coerceIn(0f, 1f); transformOrigin = TransformOrigin(ox, if (below) 0f else 1f) }
                .shadow(16.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(C.sheet).pointerInput(Unit) { detectTapGestures { } }.padding(8.dp)) {
                @Composable fun line(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().height(46.dp).press(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) { T(label, 15.sp, weight = FontWeight(500), modifier = Modifier.weight(1f), maxLines = 1); icon() }
                line("Ouvrir", { onClose(); onOpen(n.id, m.rect) }) { T("→", 16.sp, C.muted) }
                line(if (n.pin) "Détacher" else "Épingler", { Store.upsertNote(n.copy(pin = !n.pin)); onClose() }) { Icon(Icons.Default.Star, null, tint = if (n.pin) C.acc else C.muted, modifier = Modifier.size(18.dp)) }
                Kicker("Dossier", modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) { Store.state.folders.forEach { f -> Chip(f.n, n.f == f.n, hex(f.c)) { Store.upsertNote(n.copy(f = f.n)) } } }
                Spacer(Modifier.height(8.dp))
                HoldToConfirm({ onClose(); Store.deleteNote(n.id); Isle.say(Flash(FlashKind.INFO, "Note supprimée", n.t.ifBlank { "Sans titre" }, "Annuler", 4200, onAction = { Store.upsertNote(n) })) }, { Isle.say(Flash(FlashKind.INFO, "Maintiens pour supprimer", ms = 1800)) },
                    Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(18.dp)).background(C.acc.copy(alpha = 0.1f))) { q ->
                    Box(Modifier.matchParentSize().graphicsLayer { scaleX = q(); transformOrigin = TransformOrigin(0f, 0.5f) }.background(C.acc))
                    Row(verticalAlignment = Alignment.CenterVertically) { val c = if (q() > 0.5f) Color.White else C.acc; Icon(Icons.Default.Delete, null, tint = c, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(8.dp)); T("Maintenir pour supprimer", 14.sp, c, FontWeight(600), maxLines = 1) }
                }
            }
        }
    }
}
