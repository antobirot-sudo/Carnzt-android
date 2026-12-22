package com.anto.carnet.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*

fun Modifier.tap(onClick: () -> Unit): Modifier = this.clickable(interactionSource = MutableInteractionSource(), indication = null, onClick = onClick)

@Composable
fun T(text: String, size: TextUnit = 16.sp, color: Color = C.ink, weight: FontWeight = FontWeight(400), serif: Boolean = false, italic: Boolean = false,
      maxLines: Int = Int.MAX_VALUE, modifier: Modifier = Modifier, spacing: TextUnit = TextUnit.Unspecified, lineHeight: TextUnit = TextUnit.Unspecified) {
    Text(text, modifier = modifier, color = color, fontSize = size, fontWeight = weight, fontFamily = if (serif) Serif else Sans,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        letterSpacing = spacing, lineHeight = lineHeight)
}

@Composable
fun Kicker(text: String, color: Color = C.muted, modifier: Modifier = Modifier) =
    T(text.uppercase(), 12.sp, color, FontWeight(600), spacing = 1.2.sp, modifier = modifier, maxLines = 1)

@Composable
fun SectionHead(title: String, right: String = "", onRight: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.Bottom) {
            T(title, 22.sp, serif = true, weight = FontWeight(500), modifier = Modifier.weight(1f))
            if (right.isNotEmpty()) T(right, 13.sp, if (onRight != null) C.acc else C.muted, FontWeight(600), modifier = if (onRight != null) Modifier.tap(onRight) else Modifier)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

/** Coche dessinée d'un trait, de 0 à 1. */
@Composable
fun StrokeCheck(progress: () -> Float, color: Color, size: Dp, stroke: Float = 0.13f) {
    val full = remember { Path() }; val part = remember { Path() }; val pm = remember { PathMeasure() }
    Canvas(Modifier.size(size)) {
        val p = progress().coerceIn(0f, 1f); if (p <= 0f) return@Canvas
        val w = this.size.width
        full.reset(); full.moveTo(w * .18f, w * .53f); full.lineTo(w * .41f, w * .75f); full.lineTo(w * .83f, w * .27f)
        pm.setPath(full, false); part.reset(); pm.getSegment(0f, pm.length * p, part, true)
        drawPath(part, color, style = Stroke(w * stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Case ronde : elle se comprime, se remplit de la couleur du dossier, puis la coche se dessine. */
@Composable
fun CheckDot(done: Boolean, color: Color, size: Dp = 26.dp, onClick: () -> Unit) {
    val view = LocalView.current
    val p by animateFloatAsState(if (done) 1f else 0f, tween(if (done) 460 else 220, easing = LinearOutSlowInEasing), label = "check")
    Box(Modifier.size(size + 18.dp).semantics { role = Role.Checkbox; toggleableState = if (done) ToggleableState.On else ToggleableState.Off }
        .press(0.9f) { view.hap(if (done) Hap.TICK else Hap.CONFIRM); onClick() }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).graphicsLayer { val k = 1f - 0.13f * kotlin.math.sin(Math.PI * (p * 1.7f).coerceAtMost(1f)).toFloat(); scaleX = k; scaleY = k }) {
            val r = this.size.minDimension / 2f; val sw = 2.dp.toPx()
            val fill = (p / 0.55f).coerceIn(0f, 1f)
            if (fill > 0f) drawCircle(color, (r - sw / 2) * Motion.standard.transform(fill))
            drawCircle(color, r - sw / 2, style = Stroke(sw))
        }
        StrokeCheck({ (p - 0.42f) / 0.58f }, Color.White, size * 0.62f, 0.14f)
    }
}

/** Texte qui se barre de gauche à droite, ligne après ligne. */
@Composable
fun StrikeText(text: String, struck: Boolean, size: TextUnit, color: Color = C.ink, maxLines: Int = 2, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(if (struck) 1f else 0f, tween(if (struck) 420 else 200, if (struck) 90 else 0, Motion.liquid), label = "strike")
    val col by animateColorAsState(if (struck) C.muted else color, tween(320, if (struck) 160 else 0), label = "strikeC")
    var lay by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(text, color = col, fontSize = size, fontWeight = FontWeight(500), fontFamily = Sans, maxLines = maxLines, overflow = TextOverflow.Ellipsis, onTextLayout = { lay = it },
        modifier = modifier.drawWithContent {
            drawContent()
            val l = lay ?: return@drawWithContent
            if (p <= 0f) return@drawWithContent
            val total = (0 until l.lineCount).sumOf { (l.getLineRight(it) - l.getLineLeft(it)).toDouble() }.toFloat()
            var left = total * p
            for (i in 0 until l.lineCount) {
                val a = l.getLineLeft(i); val w = l.getLineRight(i) - a; val n = minOf(w, left); if (n <= 0f) break
                val y = (l.getLineTop(i) + l.getLineBottom(i)) / 2f + 1.dp.toPx()
                drawLine(C.muted, Offset(a, y), Offset(a + n, y), 1.4.dp.toPx(), StrokeCap.Round); left -= n
            }
        })
}

@Composable
fun TaskRow(t: Task, showWhen: Boolean, onToggle: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = softC(Store.folder(t.f).c)
    val done = t.d || Finish.pending[t.id] == true
    val wait = t.id in Isle.waiting && !done
    Column(modifier.fillMaxWidth().press(0.985f, onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            CheckDot(done, c, onClick = onToggle)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f).padding(vertical = 7.dp)) {
                StrikeText(t.t, done, 16.sp)
                T(t.f + if (t.p == 3) " · prioritaire" else "", 13.sp, C.muted, FontWeight(500), maxLines = 1)
            }
            if (wait) { Box(Modifier.size(7.dp).clip(CircleShape).background(C.acc)); Spacer(Modifier.width(7.dp)) }
            val w = if (showWhen) t.whenLabel() else t.time
            if (w.isNotBlank()) T(w, 16.sp, if (t.sec() == Sec.LATE && !t.d) C.acc else if (done) C.muted else C.ink, FontWeight(500), serif = true, maxLines = 1, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

/** Où se trouve chaque carte à l'écran : la note s'ouvre depuis là et y retourne. */
object CardSpots {
    class Spot(var card: Rect, var title: Offset)
    val map = HashMap<String, Spot>()
}

@Composable
fun NoteCard(n: Note, onOpen: () -> Unit, modifier: Modifier = Modifier, spot: String = "", onLong: (() -> Unit)? = null) {
    val c = softC(Store.folder(n.f).c)
    if (spot.isNotEmpty()) DisposableEffect(spot) { onDispose { CardSpots.map.remove(spot) } }
    fun at(): CardSpots.Spot = CardSpots.map.getOrPut(spot) { CardSpots.Spot(Rect.Zero, Offset.Zero) }
    Box(modifier.fillMaxWidth().then(if (spot.isEmpty()) Modifier else Modifier.onGloballyPositioned { at().card = Rect(it.positionInRoot(), it.size.toSize()) })
        .press(0.97f, onLong, onOpen).clip(RoundedCornerShape(22.dp)).background(C.sheet).border(1.dp, C.line, RoundedCornerShape(22.dp))) {
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(c))
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Kicker(n.f, c, Modifier.weight(1f))
                if (n.pin) Box(Modifier.size(7.dp).clip(CircleShape).background(C.acc))
            }
            Spacer(Modifier.height(8.dp))
            T(n.t.ifBlank { "Sans titre" }, 21.sp, serif = true, weight = FontWeight(500), lineHeight = 24.sp, maxLines = 3, modifier = if (spot.isEmpty()) Modifier else Modifier.onGloballyPositioned { at().title = it.positionInRoot() })
            val ex = n.excerpt()
            if (ex.isNotBlank()) { Spacer(Modifier.height(6.dp)); T(ex, 14.sp, Color(0xFF5F5A52), maxLines = 5, lineHeight = 20.sp) }
            if (n.tags.isNotEmpty()) { Spacer(Modifier.height(10.dp)); T(n.tags.joinToString("  ") { "#$it" }, 11.sp, C.muted, FontWeight(600), maxLines = 1) }
        }
    }
}

@Composable
fun Chip(label: String, on: Boolean, dot: Color? = null, onClick: () -> Unit) {
    val bg by animateColorAsState(if (on) C.ink else C.ink.copy(alpha = 0f), Motion.standardSpec(), label = "chb")
    val fg by animateColorAsState(if (on) C.cream else C.ink, Motion.standardSpec(), label = "chf")
    val ds by animateDpAsState(if (on) 10.dp else 8.dp, Motion.springSpec(), label = "chd")
    Row(
        Modifier.height(38.dp).press(onClick = onClick).clip(CircleShape).background(bg)
            .border(1.dp, if (on) C.ink else C.line, CircleShape).padding(horizontal = 14.dp).semantics { selected = on },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) { Box(Modifier.size(10.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(ds).clip(CircleShape).background(dot)) }; Spacer(Modifier.width(6.dp)) }
        T(label, 14.sp, fg, FontWeight(600), maxLines = 1)
    }
}

@Composable
fun Ring(progress: Float, color: Color, size: Dp, stroke: Dp, track: Color = color.copy(alpha = 0.18f), content: @Composable BoxScope.() -> Unit = {}) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx(); val d = this.size.minDimension - sw
            val tl = Offset(sw / 2, sw / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(sw))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier, onDone: (() -> Unit)? = null, style: TextStyle = TextStyle(fontFamily = Sans, fontSize = 16.sp, color = C.ink)) {
    BasicTextField(
        value = value, onValueChange = onChange, modifier = modifier, textStyle = style, cursorBrush = SolidColor(C.acc), singleLine = onDone != null,
        keyboardOptions = KeyboardOptions(imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, style = style.copy(color = C.muted)); inner() } }
    )
}

@Composable
fun PillField(value: String, onChange: (String) -> Unit, hint: String, onDone: () -> Unit, leading: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(CircleShape).background(C.sheet).border(1.dp, C.line, CircleShape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) { leading(); Spacer(Modifier.width(10.dp)); Field(value, onChange, hint, Modifier.weight(1f), onDone) }
}

@Composable
fun Btn(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier, border: BorderStroke? = null, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        modifier.height(40.dp).press(onClick = onClick).clip(CircleShape).background(bg).then(if (border != null) Modifier.border(border, CircleShape) else Modifier).padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) { if (icon != null) { icon(); Spacer(Modifier.width(6.dp)) }; T(label, 14.sp, fg, FontWeight(600), maxLines = 1) }
}

fun fmtLeft(ms: Long): String { val s = ((ms + 999) / 1000).coerceAtLeast(0); return "%02d:%02d".format(s / 60, s % 60) }
