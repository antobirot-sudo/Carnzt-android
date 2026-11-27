package com.anto.mur

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val GOLD = Color(0xFFE9B872)
private val SAND = Color(0xFFF4EFE7)
private val MUTED = Color(0xFFB7AEA2)

private data class Goal(val img: Int, val label: String, val big: String, val unit: String, val sub: String, val progress: Float?, val accent: Color)

private fun goals(): List<Goal> {
    val left = (Mur.iphoneTarget - Mur.iphoneSaved).coerceAtLeast(0f)
    val reste = (Mur.DETTE - Mur.rembourse).coerceAtLeast(0f)
    val d = Mur.daysToSummer()
    return listOf(
        Goal(R.drawable.mur_summer, "Summer 2K27", d.toString(), "jours", "avant l'été. Chaque soirée compte.", 1f - d / 296f, Color(0xFFFFB36B)),
        Goal(R.drawable.mur_iphone, "iPhone 18 Pro", euros(Mur.iphoneSaved), "/ " + euros(Mur.iphoneTarget),
            if (left > 0) "Encore ${euros(left)}. Pas une vidéo de plus." else "Objectif atteint. Va le chercher.",
            if (Mur.iphoneTarget > 0) Mur.iphoneSaved / Mur.iphoneTarget else 0f, GOLD),
        Goal(R.drawable.mur_dette, "Remboursement", euros(Mur.rembourse), "/ " + euros(Mur.DETTE),
            if (reste > 0) "Il reste ${euros(reste)}. Chaque heure de travail t'en rapproche." else "Tout est remboursé. Bravo.",
            Mur.rembourse / Mur.DETTE, Color(0xFFFF9A62)),
        Goal(R.drawable.mur_focus, "Focus", "Respire.", "", "Ferme l'appli. Ta journée t'attend.", null, Color(0xFFC8E07A)),
    )
}

@Composable
fun Wall(appLabel: String, minutes: Int, onBack: () -> Unit, onOpen: () -> Unit, buzz: () -> Unit) {
    val list = remember { goals() }
    val start = remember { Mur.goal % list.size }
    val pager = rememberPagerState(initialPage = start) { list.size }
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    var opened by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(pager, Modifier.fillMaxSize()) { i ->
            val g = list[i]
            Box(Modifier.fillMaxSize()) {
                Image(painterResource(g.img), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = .78f), .38f to Color.Black.copy(alpha = .18f), .62f to Color.Black.copy(alpha = .25f), 1f to Color.Black.copy(alpha = .9f))))
                Column(Modifier.fillMaxSize().padding(horizontal = 26.dp).padding(top = 150.dp)) {
                    Text2(g.label.uppercase(), 13, MUTED, FontWeight.SemiBold, letter = 1.6f)
                    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 12.dp)) {
                        Text2(g.big, if (g.unit.isEmpty()) 64 else 68, SAND, FontWeight.Bold, letter = -2f)
                        if (g.unit.isNotEmpty()) Text2("  " + g.unit, 20, SAND.copy(alpha = .7f), FontWeight.Medium, modifier = Modifier.padding(bottom = 12.dp))
                    }
                    g.progress?.let { p ->
                        Box(Modifier.padding(top = 18.dp).fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = .18f))) {
                            Box(Modifier.fillMaxWidth(p.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(g.accent))
                        }
                    }
                    Text2(g.sub, 17, SAND.copy(alpha = .86f), FontWeight.Normal, modifier = Modifier.padding(top = 16.dp), line = 24)
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 64.dp, start = 22.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text2("$appLabel est en pause", 15, SAND, FontWeight.SemiBold)
                Text2("jusqu'à ${"%02d".format(Mur.endH)}:00", 13, MUTED, FontWeight.Normal)
            }
            if (minutes >= 0) Box(Modifier.clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = .45f)).border(1.dp, Color.White.copy(alpha = .15f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text2(duree(minutes) + " aujourd'hui", 13, Color(0xFFFF9A62), FontWeight.SemiBold)
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 18.dp)) {
                repeat(list.size) { i ->
                    val on = pager.currentPage == i
                    Box(Modifier.height(6.dp).width(if (on) 20.dp else 6.dp).clip(CircleShape).background(if (on) GOLD else Color.White.copy(alpha = .3f)))
                }
            }
            Box(Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(SAND).clickable { onBack() }, contentAlignment = Alignment.Center) {
                Text2("Retour", 17, Color(0xFF1C1A17), FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(Color.White.copy(alpha = .1f))
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            if (opened) return@detectTapGestures
                            val job = scope.launch {
                                hold.animateTo(1f, tween(((1f - hold.value) * 3000).toInt().coerceAtLeast(1), easing = LinearEasing))
                                opened = true; buzz(); onOpen()
                            }
                            tryAwaitRelease()
                            if (!opened) { job.cancel(); scope.launch { hold.animateTo(0f, tween(250)) } }
                        })
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().fillMaxWidth(hold.value).background(Color(0xFF6B3A22).copy(alpha = .85f)))
                Text2(if (hold.value > 0f && !opened) "Tu es sûr ?" else "Maintiens 3 s pour ouvrir $appLabel", 13, SAND.copy(alpha = .75f), FontWeight.Medium)
            }
        }
    }
}

@Composable
fun Text2(t: String, size: Int, color: Color, weight: FontWeight, modifier: Modifier = Modifier, letter: Float = 0f, line: Int = 0) {
    androidx.compose.material3.Text(
        t, modifier = modifier, color = color, fontSize = size.sp, fontWeight = weight,
        letterSpacing = letter.sp, lineHeight = if (line > 0) line.sp else androidx.compose.ui.unit.TextUnit.Unspecified
    )
}

@Suppress("unused")
private val noRipple = MutableInteractionSource()
