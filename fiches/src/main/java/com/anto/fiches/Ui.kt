package com.anto.fiches

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object K {
    val paper = Color(0xFFFFFDF6)
    val rule = Color(0xFFCFE0FF)
    val margin = Color(0xFFFF9AA8)
    val ink = Color(0xFF1B2A4A)
    val blue = Color(0xFF2F6BFF)
    val yellow = Color(0xFFFFD43B)
    val mint = Color(0xFF3DDC97)
    val pink = Color(0xFFFF7AB6)
    val violet = Color(0xFF8B5CF6)
    val muted = Color(0xFF6B7A99)
}

@OptIn(ExperimentalTextApi::class)
private fun vf(id: Int, w: Int) = Font(id, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val HandFont = FontFamily(vf(R.font.caveat, 500), vf(R.font.caveat, 700))
val RoundFont = FontFamily(vf(R.font.nunito, 500), vf(R.font.nunito, 700), vf(R.font.nunito, 800))

fun Modifier.paper(): Modifier = this.background(K.paper).drawBehind {
    val step = 28.dp.toPx()
    var y = step * 3
    while (y < size.height) { drawLine(K.rule, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()); y += step }
    drawLine(K.margin, Offset(30.dp.toPx(), 0f), Offset(30.dp.toPx(), size.height), 2.dp.toPx())
}

fun Modifier.sketch(bg: Color, r: Dp = 20.dp): Modifier =
    this.clip(RoundedCornerShape(r)).background(bg).border(2.5.dp, K.ink, RoundedCornerShape(r))

@Composable
fun Hand(t: String, size: Int, color: Color = K.ink, modifier: Modifier = Modifier, w: Int = 700, align: TextAlign? = null, line: Int = 0) =
    Text(t, modifier = modifier, color = color, fontFamily = HandFont, fontWeight = FontWeight(w), fontSize = size.sp, textAlign = align,
        lineHeight = if (line > 0) line.sp else (size * 1.08f).sp)

@Composable
fun Ui(t: String, size: Int, color: Color = K.ink, modifier: Modifier = Modifier, w: Int = 500, align: TextAlign? = null) =
    Text(t, modifier = modifier, color = color, fontFamily = RoundFont, fontWeight = FontWeight(w), fontSize = size.sp, textAlign = align, lineHeight = (size * 1.35f).sp)

@Composable
fun Pill(label: String, bg: Color, fg: Color = K.ink, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.height(46.dp).sketch(bg, 23.dp).clickable(onClick = onClick).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Ui(label, 15, fg, w = 800)
    }
