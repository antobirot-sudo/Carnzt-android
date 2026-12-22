package com.anto.carnet.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.anto.carnet.R

object C {
    val bg = Color(0xFFF4EFE7)
    val ink = Color(0xFF1C1A17)
    val muted = Color(0xFF736B60)
    val line = Color(0xFFE4DCCF)
    val soft = Color(0xFFEBE4D8)
    val sheet = Color(0xFFFAF7F1)
    val acc = Color(0xFFC8502C)
    val gold = Color(0xFFE9B872)
    val sand = Color(0xFFE9DFCC)
    val sage = Color(0xFFD6DCCD)
    val night = Color(0xFF15120E)
    val cream = Color(0xFFF4EFE7)
    val red = Color(0xFFFF453A)
}

fun hex(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { Color(0xFF9CA3AF) }
fun softC(s: String): Color = lerp(hex(s), Color(0xFF8A8378), 0.25f)

@OptIn(ExperimentalTextApi::class)
private fun fr(id: Int, w: Int, italic: Boolean, opsz: Float) = Font(
    resId = id,
    weight = FontWeight(w),
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.Setting("opsz", opsz)),
)

@OptIn(ExperimentalTextApi::class)
private fun dm(w: Int) = Font(resId = R.font.dmsans, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Serif = FontFamily(
    fr(R.font.fraunces, 400, false, 144f),
    fr(R.font.fraunces, 500, false, 96f),
    fr(R.font.fraunces, 600, false, 72f),
    fr(R.font.fraunces_italic, 400, true, 144f),
    fr(R.font.fraunces_italic, 500, true, 96f),
)

val Sans = FontFamily(dm(400), dm(500), dm(600), dm(700))
