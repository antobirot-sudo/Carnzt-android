package com.anto.carnet.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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

@Composable
fun CheckDot(done: Boolean, color: Color, size: Dp = 26.dp, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        Modifier.size(size).clip(CircleShape).background(if (done) color else Color.Transparent).border(2.dp, color, CircleShape)
            .tap { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() },
        contentAlignment = Alignment.Center
    ) { if (done) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(size * 0.6f)) }
}

@Composable
fun TaskRow(t: Task, showWhen: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val c = softC(Store.folder(t.f).c)
    Column(Modifier.fillMaxWidth().tap(onOpen)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 13.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            CheckDot(t.d, c, onClick = onToggle)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                T(t.t, 16.sp, if (t.d) C.muted else C.ink, FontWeight(500), maxLines = 2)
                T(t.f + if (t.p == 3) " · prioritaire" else "", 13.sp, C.muted, FontWeight(500), maxLines = 1)
            }
            val w = if (showWhen) t.whenLabel() else t.time
            if (w.isNotBlank()) T(w, 16.sp, if (t.sec() == Sec.LATE && !t.d) C.acc else C.ink, FontWeight(500), serif = true, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
    }
}

@Composable
fun NoteCard(n: Note, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = softC(Store.folder(n.f).c)
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.sheet).border(1.dp, C.line, RoundedCornerShape(22.dp)).tap(onOpen)) {
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).background(c))
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Kicker(n.f, c, Modifier.weight(1f))
                if (n.pin) Box(Modifier.size(7.dp).clip(CircleShape).background(C.acc))
            }
            Spacer(Modifier.height(8.dp))
            T(n.t.ifBlank { "Sans titre" }, 21.sp, serif = true, weight = FontWeight(500), lineHeight = 24.sp, maxLines = 3)
            val ex = n.excerpt()
            if (ex.isNotBlank()) { Spacer(Modifier.height(6.dp)); T(ex, 14.sp, Color(0xFF5F5A52), maxLines = 5, lineHeight = 20.sp) }
            if (n.tags.isNotEmpty()) { Spacer(Modifier.height(10.dp)); T(n.tags.joinToString("  ") { "#$it" }, 11.sp, C.muted, FontWeight(600), maxLines = 1) }
        }
    }
}

@Composable
fun Chip(label: String, on: Boolean, dot: Color? = null, onClick: () -> Unit) {
    Row(
        Modifier.height(34.dp).clip(CircleShape).background(if (on) C.ink else Color.Transparent)
            .border(1.dp, if (on) C.ink else C.line, CircleShape).tap(onClick).padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) { Box(Modifier.size(8.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(7.dp)) }
        T(label, 14.sp, if (on) C.cream else C.ink, FontWeight(600), maxLines = 1)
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
        modifier.height(38.dp).clip(CircleShape).background(bg).then(if (border != null) Modifier.border(border, CircleShape) else Modifier).tap(onClick).padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) { if (icon != null) { icon(); Spacer(Modifier.width(6.dp)) }; T(label, 14.sp, fg, FontWeight(600), maxLines = 1) }
}

fun fmtLeft(ms: Long): String { val s = ((ms + 999) / 1000).coerceAtLeast(0); return "%02d:%02d".format(s / 60, s % 60) }
