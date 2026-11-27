package com.anto.fiches

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun ReviewScreen(deckId: String?, onClose: () -> Unit) {
    val queue = remember { mutableStateListOf<Card>().apply { addAll(Store.due(deckId).shuffled()) } }
    val total = remember { queue.size }
    val retried = remember { mutableSetOf<String>() }
    var ok by remember { mutableIntStateOf(0) }
    var ko by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(queue.isEmpty()) }
    val title = deckId?.let { Store.deck(it)?.name } ?: "Toutes les cartes"
    val haptic = LocalHapticFeedback.current

    fun answer(card: Card, known: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (card.id !in retried) { Store.grade(card, known); if (known) ok++ else ko++ }
        queue.removeAt(0)
        if (!known && card.id !in retried) { retried += card.id; queue.add(card) }
        if (queue.isEmpty()) { Store.finishSession(); done = true }
    }

    Column(Modifier.fillMaxSize().paper().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 44.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Ui(title.uppercase(), 11, K.blue, w = 800)
                Hand(if (done) "Fini !" else "${(total - queue.size + 1).coerceAtMost(total)} / $total", 30)
            }
            Box(Modifier.size(44.dp).sketch(Color.White, 22.dp).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, "Fermer", tint = K.ink)
            }
        }
        Box(Modifier.padding(start = 44.dp, end = 16.dp, top = 10.dp).fillMaxWidth().height(8.dp).sketch(Color.White, 4.dp)) {
            val p = if (total == 0) 1f else (total - queue.size).toFloat() / total
            Box(Modifier.fillMaxHeight().fillMaxWidth(p.coerceIn(0f, 1f)).background(K.blue))
        }

        Box(Modifier.weight(1f).fillMaxWidth().padding(start = 40.dp, end = 20.dp, top = 24.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            if (done) EndCard(ok, ko, onClose)
            else {
                queue.take(3).asReversed().forEachIndexed { idx, c ->
                    val depth = queue.take(3).size - 1 - idx
                    key(c.id + "-" + (total - queue.size)) {
                        if (depth == 0) SwipeCard(c, onAnswer = { k -> answer(c, k) })
                        else StaticCard(c, depth)
                    }
                }
            }
        }

        if (!done) Row(Modifier.fillMaxWidth().padding(bottom = 26.dp, start = 30.dp), horizontalArrangement = Arrangement.spacedBy(40.dp, Alignment.CenterHorizontally)) {
            Round(K.pink, Icons.Filled.Refresh, "À revoir") { queue.firstOrNull()?.let { answer(it, false) } }
            Round(K.mint, Icons.Filled.Check, "Je savais") { queue.firstOrNull()?.let { answer(it, true) } }
        }
    }
}

@Composable
private fun Round(bg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(64.dp).sketch(bg, 32.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) { Icon(icon, label, tint = K.ink, modifier = Modifier.size(30.dp)) }
        Ui(label, 12, K.ink, w = 800, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun colorOf(c: Card) = Color(Store.deck(c.deck)?.color ?: DECK_COLORS[0])
private fun inkOn(bg: Color) = if (bg == Color(DECK_COLORS[0]) || bg == Color(DECK_COLORS[4])) Color.White else K.ink

@Composable
private fun StaticCard(c: Card, depth: Int) {
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = depth * 14.dp.toPx(); scaleX = 1f - depth * .05f; scaleY = 1f - depth * .05f; rotationZ = if (depth % 2 == 1) 3f else -3f }
        .sketch(colorOf(c), 24.dp))
}

@Composable
private fun SwipeCard(c: Card, onAnswer: (Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    val dx = remember { Animatable(0f) }
    val flip = remember { Animatable(0f) }
    val w = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val bg = colorOf(c)
    fun fling(right: Boolean) = scope.launch { dx.animateTo(if (right) w * 1.3f else -w * 1.3f, tween(260)); onAnswer(right) }

    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { translationX = dx.value; rotationZ = dx.value / w * 18f }
            .pointerInput(c.id) {
                detectDragGestures(
                    onDragEnd = { if (abs(dx.value) > w * .28f) fling(dx.value > 0) else scope.launch { dx.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) } },
                    onDragCancel = { scope.launch { dx.animateTo(0f, spring()) } },
                    onDrag = { ch, d -> ch.consume(); scope.launch { dx.snapTo(dx.value + d.x) } }
                )
            }
            .pointerInput(c.id) { detectTapGestures { scope.launch { flip.animateTo(if (flip.value < .5f) 1f else 0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) } } }
    ) {
        val back = flip.value > .5f
        Box(Modifier.fillMaxSize().graphicsLayer { rotationY = flip.value * 180f; cameraDistance = 14f * density }
            .then(if (back) Modifier.graphicsLayer { rotationY = 180f } else Modifier)
            .sketch(if (back) Color.White else bg, 24.dp).padding(22.dp)) {
            val fg = if (back) K.ink else inkOn(bg)
            Column(Modifier.fillMaxSize()) {
                Ui(if (back) "RÉPONSE" else "QUESTION", 11, fg.copy(alpha = .7f), w = 800)
                Spacer(Modifier.weight(1f))
                if (back) Box(Modifier.background(K.yellow.copy(alpha = .55f)).padding(horizontal = 4.dp)) { Hand(c.a, 34, K.ink, line = 38) }
                else Hand(c.q, 40, fg, line = 42)
                Spacer(Modifier.weight(1f))
                Ui(if (back) "Glisse : à droite si tu savais, à gauche pour la revoir" else "Touche pour retourner", 12, fg.copy(alpha = .65f), w = 700, align = TextAlign.Start)
            }
        }
        val a = (abs(dx.value) / (w * .28f)).coerceIn(0f, 1f)
        if (a > 0.05f) {
            val right = dx.value > 0
            Box(Modifier.align(if (right) Alignment.TopStart else Alignment.TopEnd).padding(18.dp).graphicsLayer { alpha = a; rotationZ = if (right) -10f else 10f }
                .sketch(if (right) K.mint else K.pink, 12.dp).padding(horizontal = 12.dp, vertical = 4.dp)) {
                Hand(if (right) "Je savais" else "À revoir", 26)
            }
        }
    }
}

@Composable
private fun EndCard(ok: Int, ko: Int, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().graphicsLayer { rotationZ = -2f }.sketch(K.yellow, 24.dp).padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Hand("🏆", 54)
        Hand("Série de ${Store.shownStreak()} jour${if (Store.shownStreak() > 1) "s" else ""}", 40, align = TextAlign.Center)
        Ui("$ok sues · $ko reviendront plus tôt", 15, K.ink, w = 700, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(18.dp))
        Pill("Retour", K.ink, Color.White) { onClose() }
    }
}

@Suppress("unused")
private val keep = CircleShape
