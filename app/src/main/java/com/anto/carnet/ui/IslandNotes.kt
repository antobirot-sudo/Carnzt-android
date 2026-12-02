package com.anto.carnet.ui

import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Glisser l'île vers la gauche : toutes les notes. Toucher une note l'ouvre en grand ;
 * le bouton Claude la coupe en deux, la note à gauche, la conversation à droite.
 */

private val Gray2 = Color(0xFF8E8E93)
private val Gold = Color(0xFFE8B86B)

private fun ago(u: Long): String {
    val d = Instant.ofEpochMilli(u).atZone(ZoneId.systemDefault()).toLocalDate()
    val n = LocalDate.now()
    return when (d) { n -> "Aujourd’hui"; n.minusDays(1) -> "Hier"; else -> "${d.dayOfMonth} ${monthName(d)}" }
}

@Composable
private fun Pill(label: String, bg: Color, fg: Color, onClick: () -> Unit) =
    Row(Modifier.height(30.dp).clip(CircleShape).background(bg).tap(onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 12.sp, fg, FontWeight(700), maxLines = 1)
    }

@Composable
private fun CloseBtn(onClick: () -> Unit) =
    Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onClick), contentAlignment = Alignment.Center) { CloseGlyph(Color.White, 10.dp) }

// ——— Barre latérale façon StandBy / Activités en direct ———
// Principes repris d'Apple : une grande heure fine, des tuiles aux coins concentriques, une couleur par activité
// (orange minuteur, crème chrono, couleur de la pochette pour la musique), une seule information forte par tuile.

private val Cap = TextStyle(letterSpacing = 0.9.sp)

@Composable
private fun Caption(t: String, c: Color) = androidx.compose.material3.Text(t.uppercase(), color = c, fontSize = 10.sp, fontWeight = FontWeight(700), fontFamily = Sans, style = Cap, maxLines = 1)

@Composable
private fun Tile(tint: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    var down by remember { mutableStateOf(false) }
    val k by animateFloatAsState(if (down) 0.97f else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "tk")
    Column(modifier.fillMaxWidth().graphicsLayer { scaleX = k; scaleY = k }.clip(RoundedCornerShape(22.dp))
        .background(Color.White.copy(alpha = 0.05f))
        .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.13f), Color.Transparent)))
        .border(0.8.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.02f))), RoundedCornerShape(22.dp))
        .then(if (onClick != null) Modifier.pointerInput(Unit) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { onClick() }) } else Modifier)
        .padding(14.dp), content = content)
}

@Composable
fun DuoSidebar(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val clock = rememberNow(1000)
    val now = timerNow()
    val song = MusicHub.track
    val day = Store.day(Store.state)
    Column(modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.reveal(0).padding(start = 4.dp, bottom = 6.dp)) {
            Caption(weekday(clock.toLocalDate()) + " ${clock.dayOfMonth}", Gold)
            androidx.compose.material3.Text(hm(clock.toLocalTime()), color = Color.White, fontSize = 54.sp, fontWeight = FontWeight(400), fontFamily = Sans,
                style = TextStyle(fontFeatureSettings = "tnum", letterSpacing = (-2.5).sp, lineHeight = 56.sp), maxLines = 1)
        }
        var i = 1
        if (Timer.active) Tile(Orange, Modifier.reveal(i++), onClick = { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(Timer.progress(now), Orange, 42.dp, 4.dp, track = Orange.copy(alpha = 0.18f)) {
                    if (Timer.running) PauseGlyph(Orange, 12.dp) else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, tint = Orange, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Caption(if (Timer.running) "Minuteur" else "En pause", Orange)
                    Tnum(Timer.fmt(Timer.remaining(now)), 24.sp)
                    T("fin " + hm(java.time.LocalTime.now().plusSeconds(Timer.remaining(now) / 1000)), 11.sp, Gray2, FontWeight(500), maxLines = 1)
                }
            }
        }
        if (Chrono.active) Tile(ChronoC, Modifier.reveal(i++), onClick = { if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx) }) {
            val el = Chrono.elapsed(now)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring((el % 60_000) / 60_000f, ChronoC, 42.dp, 4.dp, track = ChronoC.copy(alpha = 0.15f)) {
                    if (Chrono.running) PauseGlyph(ChronoC, 12.dp) else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, tint = ChronoC, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Caption(if (Chrono.running) "Chrono" else "Chrono · pause", ChronoC)
                    Tnum(Chrono.fmt(el), 24.sp)
                    T(if (Chrono.laps.isNotEmpty()) "${Chrono.laps.size} tour${if (Chrono.laps.size > 1) "s" else ""}" else "en cours", 11.sp, Gray2, FontWeight(500), maxLines = 1)
                }
            }
        }
        if (song != null) Tile(Color(song.color), Modifier.reveal(i++), onClick = { MusicHub.toggle() }) {
            var pos by remember { mutableLongStateOf(MusicHub.position()) }
            LaunchedEffect(song.key) { while (true) { pos = MusicHub.position(); kotlinx.coroutines.delay(500) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(Color(0xFF2C2C2E))) {
                    song.art?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Caption(if (MusicHub.playing) "En lecture" else "En pause", Color(song.color))
                    T(song.title, 13.sp, Color.White, FontWeight(600), maxLines = 1)
                    T(song.artist.ifBlank { song.app }, 11.sp, Gray2, FontWeight(500), maxLines = 1)
                }
            }
            if (song.duration > 0) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f))) {
                    Box(Modifier.fillMaxWidth((pos.toFloat() / song.duration).coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
                }
            }
        }
        Tile(IslandGreen, Modifier.reveal(i)) {
            val pr by animateFloatAsState(if (day.list.isEmpty()) 0f else day.done.toFloat() / day.list.size, label = "pr")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(pr, IslandGreen, 42.dp, 4.dp, track = IslandGreen.copy(alpha = 0.15f)) { T("${day.done}", 13.sp, Color.White, FontWeight(700)) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Caption("Aujourd’hui", IslandGreen)
                    T(if (day.list.isEmpty()) "Rien de prévu" else if (day.open.isEmpty()) "Tout est fait" else "${day.open.size} à faire", 15.sp, Color.White, FontWeight(600), maxLines = 1)
                    T("sur ${day.list.size} tâche${if (day.list.size > 1) "s" else ""}", 11.sp, Gray2, FontWeight(500), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Tnum(s: String, size: androidx.compose.ui.unit.TextUnit, c: Color = Color.White) = androidx.compose.material3.Text(s, color = c, fontSize = size, fontWeight = FontWeight(500),
    fontFamily = Sans, style = TextStyle(fontFeatureSettings = "tnum", letterSpacing = (-0.5).sp), maxLines = 1)

// ——— Toutes les notes ———

@Composable
fun HubNotes(onOpen: (String) -> Unit, onClose: () -> Unit) {
    val all = remember(Store.state.notes) { Store.state.notes.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }) }
    var folder by remember { mutableStateOf<String?>(null) }
    val notes = all.filter { folder == null || it.f == folder }
    val folders = remember(all) { all.map { it.f }.distinct() }
    Row(Modifier.fillMaxSize()) {
        DuoSidebar(Modifier.width(212.dp))
        Box(Modifier.padding(vertical = 18.dp).width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.08f)))
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 18.dp, end = 16.dp, top = 14.dp)) {
            Row(Modifier.reveal(0), verticalAlignment = Alignment.CenterVertically) {
                T("Notes", 28.sp, Color.White, FontWeight(500), serif = true)
                Spacer(Modifier.width(10.dp))
                T("${notes.size}", 14.sp, Gray2, FontWeight(600), modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.weight(1f))
                CloseBtn(onClose)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.reveal(1).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip2("Toutes", folder == null, Color.White) { folder = null }
                folders.forEach { f -> Chip2(f, folder == f, softC(Store.folder(f).c)) { folder = if (folder == f) null else f } }
            }
            Spacer(Modifier.height(12.dp))
            if (notes.isEmpty()) T("Aucune note ici.", 14.sp, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(top = 20.dp))
            val pinned = notes.filter { it.pin }; val rest = notes.filter { !it.pin }
            LazyVerticalGrid(GridCells.Adaptive(190.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pinned.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) { Section("ÉPINGLÉES") }
                    items(pinned, key = { it.id }) { n -> NoteCard2(n, pinned.indexOf(n)) { onOpen(n.id) } }
                    if (rest.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Section("RÉCENTES") }
                }
                items(rest, key = { it.id }) { n -> NoteCard2(n, pinned.size + rest.indexOf(n)) { onOpen(n.id) } }
            }
        }
    }
}

@Composable
private fun Section(t: String) = T(t, 11.sp, Gray2, FontWeight(700), modifier = Modifier.padding(top = 4.dp, start = 2.dp))

@Composable
private fun Chip2(label: String, on: Boolean, dot: Color, onClick: () -> Unit) {
    val bg by animateColorAsState2(if (on) Color.White else Color.White.copy(alpha = 0.08f))
    Row(Modifier.height(30.dp).clip(CircleShape).background(bg).tap(onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (label != "Toutes") { Box(Modifier.size(7.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(6.dp)) }
        T(label, 12.sp, if (on) Color.Black else Color.White, FontWeight(600), maxLines = 1)
    }
}

@Composable
private fun NoteCard2(n: Note, i: Int, onClick: () -> Unit) {
    val c = softC(Store.folder(n.f).c)
    var down by remember { mutableStateOf(false) }
    val k by animateFloatAsState(if (down) 0.96f else 1f, spring(dampingRatio = 0.5f, stiffness = 700f), label = "k")
    Column(Modifier.reveal(2 + i.coerceAtMost(10), 120L).height(138.dp).graphicsLayer { scaleX = k; scaleY = k }.clip(RoundedCornerShape(20.dp))
        .background(Color.White.copy(alpha = 0.06f))
        .background(Brush.radialGradient(listOf(c.copy(alpha = 0.28f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 0f), radius = 380f))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f))), RoundedCornerShape(20.dp))
        .pointerInput(n.id) { detectTapGestures(onPress = { down = true; tryAwaitRelease(); down = false }, onTap = { onClick() }) }
        .padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(c))
            Spacer(Modifier.width(6.dp))
            T(n.f, 11.sp, Color.White.copy(alpha = 0.6f), FontWeight(600), maxLines = 1, modifier = Modifier.weight(1f))
            T(ago(n.u), 10.sp, Gray2, FontWeight(600), maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        T(n.t.ifBlank { "Sans titre" }, 16.sp, Color.White, FontWeight(500), serif = true, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        T(n.excerpt(), 12.sp, Color.White.copy(alpha = 0.55f), maxLines = 3, lineHeight = 16.sp)
    }
}

// ——— Une note, et Claude à côté ———

@Composable
fun HubNote(id: String, onBack: () -> Unit, onClose: () -> Unit) {
    val n = Store.state.notes.firstOrNull { it.id == id } ?: run { LaunchedEffect(Unit) { onBack() }; return }
    var split by remember(id) { mutableStateOf(false) }
    val sp by animateFloatAsState(if (split) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 220f), label = "split")
    val view = LocalView.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sideW = 212.dp * (1f - sp)
        val rest = maxWidth - sideW
        var layerAt by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        Row(Modifier.fillMaxSize().onGloballyPositioned { layerAt = it.boundsInRoot().topLeft }.lensBackdrop { MiniLens.spec }) {
            if (sideW > 2.dp) {
                Box(Modifier.width(sideW).fillMaxHeight().graphicsLayer { alpha = 1f - sp }) { DuoSidebar(Modifier.requiredWidth(212.dp)) }
                Box(Modifier.padding(vertical = 18.dp).width(1.dp).fillMaxHeight().graphicsLayer { alpha = 1f - sp }.background(Color.White.copy(alpha = 0.08f)))
            }
            // la note
            Column(Modifier.width(rest * (1f - 0.5f * sp)).fillMaxHeight().padding(start = 22.dp, end = 18.dp, top = 14.dp)) {
                Row(Modifier.reveal(0), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.height(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onBack).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        T("‹  Notes", 12.sp, Color.White, FontWeight(600))
                    }
                    Spacer(Modifier.weight(1f))
                    val cs by animateColorAsState2(if (split) Color.White.copy(alpha = 0.12f) else Gold)
                    Row(Modifier.height(30.dp).clip(CircleShape).background(cs).tap { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); split = !split }.padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(if (split) "Masquer Claude" else "✦  Claude", 12.sp, if (split) Color.White else Color.Black, FontWeight(700), maxLines = 1)
                    }
                    if (sp < 0.5f) { Spacer(Modifier.width(8.dp)); CloseBtn(onClose) }
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.reveal(1), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(softC(Store.folder(n.f).c)))
                    Spacer(Modifier.width(7.dp))
                    T("${n.f} · ${ago(n.u)}", 12.sp, Gray2, FontWeight(600), maxLines = 1)
                }
                T(n.t.ifBlank { "Sans titre" }, 30.sp, Color.White, FontWeight(500), serif = true, maxLines = 2, lineHeight = 35.sp, modifier = Modifier.reveal(2).padding(top = 4.dp, bottom = 12.dp))
                Column(Modifier.reveal(3).weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 18.dp + 84.dp * sp)) { NoteLines(n.x) }
            }
            // séparation + Claude
            if (sp > 0.01f) {
                Box(Modifier.padding(vertical = 18.dp).width(1.dp).fillMaxHeight().graphicsLayer { alpha = sp }.background(Brush.verticalGradient(listOf(Color.Transparent, Gold.copy(alpha = 0.5f), Color.Transparent))))
                Box(Modifier.weight(1f).fillMaxHeight().graphicsLayer { alpha = ((sp - 0.35f) / 0.65f).coerceIn(0f, 1f); translationX = (1f - sp) * 80f }) {
                    ClaudePane(n, onClose)
                }
            }
        }
        // quand la barre latérale se replie, une petite île en verre liquide reprend l'heure et ce qui tourne
        if (sp > 0.4f) MiniIsland(((sp - 0.4f) / 0.6f).coerceIn(0f, 1f), layerAt, Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 16.dp))
        else LaunchedEffect(Unit) { MiniLens.spec = null }
        DisposableEffect(Unit) { onDispose { MiniLens.spec = null } }
    }
}

object MiniLens { var spec by mutableStateOf<LensSpec?>(null) }

@Composable
private fun MiniIsland(p: Float, layerAt: androidx.compose.ui.geometry.Offset, modifier: Modifier) {
    val ctx = LocalContext.current
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val clock = rememberNow(1000)
    val now = timerNow()
    val song = MusicHub.track
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open) { if (open) { kotlinx.coroutines.delay(6000); open = false } }
    val view = LocalView.current
    val glass = glassSupported()
    // couleur de ce qui tourne : liseré lumineux autour de l'île
    val accent = when { Timer.running -> Orange; Chrono.running -> ChronoC; song != null && MusicHub.playing -> Color(song.color); Timer.active -> Orange; Chrono.active -> ChronoC; else -> Gold }
    val ac by androidx.compose.animation.animateColorAsState(accent, tween(500), label = "ac")
    val pulse = rememberInfiniteTransition(label = "mp")
    val glow by pulse.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "mg")
    val shape = RoundedCornerShape(22.dp)
    Box(modifier.graphicsLayer { alpha = p; val k = 0.6f + 0.4f * p; scaleX = k; scaleY = k; translationY = (1f - p) * 30f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }
        .onGloballyPositioned { c ->
            val b = c.boundsInRoot().translate(-layerAt)
            with(dens) { MiniLens.spec = LensSpec(b, 22.dp.toPx().coerceAtMost(b.minDimension / 2f), 20.dp.toPx().coerceAtMost(b.minDimension / 2f), 13.dp.toPx(), 9.dp.toPx(), 0.58f) }
        }
        .clip(shape)
        .background(if (glass) Color.Transparent else Color(0xF00B0B0D))
        .background(Brush.verticalGradient(listOf(ac.copy(alpha = 0.16f), Color.Transparent)))
        .border(1.2.dp, Brush.linearGradient(listOf(ac.copy(alpha = 0.75f * glow), Color.White.copy(alpha = 0.10f), ac.copy(alpha = 0.25f))), shape)
        .pointerInput(Unit) { detectTapGestures { view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); open = !open } }
        .animateContentSize(spring(dampingRatio = 0.72f, stiffness = 260f))) {
        if (!open) Row(Modifier.height(66.dp).padding(start = 16.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                Tnum(hm(clock.toLocalTime()), 28.sp)
                Caption(weekday(clock.toLocalDate()) + " ${clock.dayOfMonth}", Gold)
            }
            val lives = listOfNotNull(if (Timer.active) 0 else null, if (Chrono.active) 1 else null, if (song != null) 2 else null)
            if (lives.isNotEmpty()) {
                Spacer(Modifier.width(14.dp))
                Box(Modifier.width(1.dp).height(36.dp).background(Color.White.copy(alpha = 0.14f)))
                Spacer(Modifier.width(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    lives.take(2).forEach { k ->
                        when (k) {
                            0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Ring(Timer.progress(now), Orange, 16.dp, 2.5.dp, track = Orange.copy(alpha = 0.25f)); Spacer(Modifier.width(7.dp))
                                Tnum(Timer.fmt(Timer.remaining(now)), 16.sp, Orange)
                            }
                            1 -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Ring((Chrono.elapsed(now) % 60_000) / 60_000f, ChronoC, 16.dp, 2.5.dp, track = ChronoC.copy(alpha = 0.2f)); Spacer(Modifier.width(7.dp))
                                Tnum(Chrono.fmt(Chrono.elapsed(now)), 16.sp, ChronoC)
                            }
                            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF2C2C2E))) {
                                    song?.art?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                                }
                                Spacer(Modifier.width(7.dp))
                                T(song?.title ?: "", 13.sp, Color.White, FontWeight(600), maxLines = 1, modifier = Modifier.widthIn(max = 110.dp))
                                Spacer(Modifier.width(7.dp))
                                Bars(Color(song?.color ?: 0xFFFFFFFF.toInt()), MusicHub.playing)
                            }
                        }
                    }
                }
            }
        } else Column(Modifier.width(270.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Tnum(hm(clock.toLocalTime()), 34.sp)
                Spacer(Modifier.width(8.dp))
                Caption(weekday(clock.toLocalDate()) + " ${clock.dayOfMonth}", Gold)
            }
            if (Timer.active) LiveRow(Orange, if (Timer.running) "Minuteur" else "En pause", Timer.fmt(Timer.remaining(now)), Timer.progress(now), Timer.running) { if (Timer.running) Timer.pause(ctx) else Timer.resume(ctx) }
            if (Chrono.active) LiveRow(ChronoC, "Chrono", Chrono.fmt(Chrono.elapsed(now)), (Chrono.elapsed(now) % 60_000) / 60_000f, Chrono.running) { if (Chrono.running) Chrono.pause(ctx) else Chrono.start(ctx) }
            if (song != null) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).tap { MusicHub.toggle() }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFF2C2C2E))) {
                    song.art?.let { androidx.compose.foundation.Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    T(song.title, 13.sp, Color.White, FontWeight(600), maxLines = 1)
                    T(song.artist.ifBlank { song.app }, 11.sp, Gray2, FontWeight(500), maxLines = 1)
                }
                Bars(Color(song.color), MusicHub.playing)
            }
            if (!Timer.active && !Chrono.active && song == null) T("Rien en cours", 12.sp, Gray2, FontWeight(500))
        }
    }
}

@Composable
private fun LiveRow(c: Color, label: String, value: String, prog: Float, running: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.copy(alpha = 0.1f)).tap(onClick).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Ring(prog, c, 28.dp, 3.dp, track = c.copy(alpha = 0.2f)) {
            if (running) PauseGlyph(c, 9.dp) else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.PlayArrow, null, tint = c, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(10.dp))
        Caption(label, c)
        Spacer(Modifier.weight(1f))
        Tnum(value, 17.sp)
    }
}

/** Trois barres dans la couleur de la pochette, qui dansent pendant la lecture. */
@Composable
private fun Bars(c: Color, playing: Boolean) {
    val t = rememberInfiniteTransition(label = "bars")
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(420, 560, 360).forEachIndexed { i, ms ->
            val v by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(ms, delayMillis = i * 70), RepeatMode.Reverse), label = "b$i")
            Box(Modifier.width(3.dp).fillMaxHeight(if (playing) v else 0.3f).clip(CircleShape).background(c))
        }
    }
}

@Composable
private fun animateColorAsState2(c: Color) = androidx.compose.animation.animateColorAsState(c, tween(250), label = "c")

/** Rendu simple du texte d'une note : titres, puces, cases, citations. */
@Composable
private fun NoteLines(x: String) {
    if (x.isBlank()) { T("Note vide.", 15.sp, Color.White.copy(alpha = 0.4f)); return }
    x.lines().forEach { l ->
        when {
            l.isBlank() -> Spacer(Modifier.height(8.dp))
            l.startsWith("# ") || l.startsWith("## ") || l.startsWith("### ") -> T(l.trimStart('#', ' '), 17.sp, Color.White, FontWeight(700), lineHeight = 23.sp, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
            Regex("^\\[ ?x?] ?").containsMatchIn(l) -> {
                val done = l.startsWith("[x")
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.padding(top = 3.dp).size(15.dp).clip(RoundedCornerShape(4.dp)).background(if (done) IslandGreen else Color.Transparent).border(1.5.dp, if (done) IslandGreen else Gray2, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                        if (done) CheckMark(Color.Black, 10.dp, 1f, 1.8.dp)
                    }
                    Spacer(Modifier.width(9.dp))
                    T(l.replace(Regex("^\\[ ?x?] ?"), ""), 15.sp, if (done) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.88f), lineHeight = 21.sp)
                }
            }
            Regex("^[-•*] ").containsMatchIn(l) -> Row(Modifier.padding(vertical = 2.dp)) {
                T("•", 15.sp, Gold, FontWeight(700)); Spacer(Modifier.width(9.dp))
                T(l.substring(2), 15.sp, Color.White.copy(alpha = 0.88f), lineHeight = 21.sp)
            }
            l.startsWith("> ") -> Row(Modifier.padding(vertical = 4.dp).height(IntrinsicSize.Min)) {
                Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(Gold.copy(alpha = 0.7f))); Spacer(Modifier.width(10.dp))
                T(l.substring(2), 15.sp, Color.White.copy(alpha = 0.7f), lineHeight = 21.sp)
            }
            else -> T(l.removePrefix("! ").removePrefix("= "), 15.sp, Color.White.copy(alpha = 0.88f), lineHeight = 21.sp, modifier = Modifier.padding(vertical = 1.dp))
        }
    }
}

// ——— Claude ———

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClaudePane(n: Note, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    val view = LocalView.current
    val msgs = remember(n.id) { mutableStateListOf<Ai.Msg>() }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(Ai.enabled(ctx)) }
    val list = rememberLazyListState()
    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1, 10_000) }

    fun send(text: String) {
        val q = text.trim(); if (q.isEmpty() || busy) return
        msgs += Ai.Msg(true, q); draft = ""; err = ""; busy = true
        val history = msgs.toList()
        msgs += Ai.Msg(false, "")
        val idx = msgs.size - 1
        scope.launch {
            try { Ai.chat(ctx, n, history) { d -> scope.launch { msgs[idx] = msgs[idx].copy(text = msgs[idx].text + d) } } }
            catch (e: Exception) { err = e.message ?: "Erreur"; if (msgs.getOrNull(idx)?.text.isNullOrEmpty()) msgs.removeAt(idx) }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFD97757), Color(0xFFE8B86B)))), contentAlignment = Alignment.Center) { T("✦", 13.sp, Color.White, FontWeight(700)) }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                T("Claude", 15.sp, Color.White, FontWeight(600))
                T(if (busy) "écrit…" else "sur « ${n.t.ifBlank { "cette note" }} »", 11.sp, if (busy) Gold else Gray2, FontWeight(500), maxLines = 1)
            }
        }
        if (!hasKey) {
            Spacer(Modifier.height(16.dp))
            T("Pour discuter ici, colle ta clé API Claude (console.anthropic.com). Elle reste sur ton téléphone ; l’usage est payé à la demande, à part de ton abonnement.", 13.sp, Color.White.copy(alpha = 0.7f), lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            var key by remember { mutableStateOf("") }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(14.dp)) {
                if (key.isEmpty()) T("sk-ant-…", 14.sp, Color.White.copy(alpha = 0.3f))
                BasicTextField(key, { key = it.trim() }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = Sans), cursorBrush = SolidColor(Gold), modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Row {
                Pill("Enregistrer", Gold, Color.Black) { Ai.setKey(ctx, key); hasKey = Ai.enabled(ctx) }
                Spacer(Modifier.width(8.dp))
                Pill("Ouvrir dans l’appli Claude", Color.White.copy(alpha = 0.12f), Color.White) {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Ma note « ${n.t} » :\n\n${n.x}")
                    runCatching { ctx.startActivity(Intent(send).setPackage("com.anthropic.claude").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { ctx.startActivity(Intent.createChooser(send, "Envoyer à Claude").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            return@Column
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (msgs.isEmpty()) item {
                T("Demande ce que tu veux sur cette note.", 13.sp, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Résume-la", "Transforme en tâches", "Corrige les fautes", "Développe les idées", "Pose-moi des questions dessus").forEach { s ->
                        Pill(s, Color.White.copy(alpha = 0.1f), Color.White) { send(s) }
                    }
                }
            }
            itemsIndexed(msgs) { i, m ->
                AnimatedVisibility(true, enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { it / 3 }) {
                    if (m.user) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Box(Modifier.widthIn(max = 280.dp).clip(RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)).background(Gold.copy(alpha = 0.9f)).padding(horizontal = 13.dp, vertical = 9.dp)) {
                            T(m.text, 14.sp, Color.Black, FontWeight(500), lineHeight = 19.sp)
                        }
                    } else Column(Modifier.fillMaxWidth()) {
                        if (m.text.isEmpty()) TypingDots() else T(m.text, 14.sp, Color.White.copy(alpha = 0.92f), lineHeight = 20.sp)
                        if (m.text.isNotEmpty() && !(busy && i == msgs.size - 1)) Row(Modifier.padding(top = 6.dp)) {
                            Pill("Ajouter à la note", Color.White.copy(alpha = 0.1f), Color.White) {
                                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                Store.upsertNote(n.copy(x = n.x.trimEnd() + "\n\n" + m.text.trim(), u = System.currentTimeMillis()))
                            }
                            Spacer(Modifier.width(6.dp))
                            Pill("Copier", Color.White.copy(alpha = 0.1f), Color.White) { clip.setText(AnnotatedString(m.text)) }
                        }
                    }
                }
            }
            if (err.isNotEmpty()) item { T(err, 12.sp, Color(0xFFFF6B5E), FontWeight(600)) }
        }
        // saisie : champ + clavier compact
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 40.dp, max = 72.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 12.dp, vertical = 9.dp), contentAlignment = Alignment.CenterStart) {
                if (draft.isEmpty()) T("Écris à Claude…", 14.sp, Color.White.copy(alpha = 0.3f), maxLines = 1)
                else T(draft, 14.sp, Color.White, FontWeight(500), lineHeight = 19.sp, modifier = Modifier.verticalScroll(rememberScrollState(Int.MAX_VALUE)))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(if (draft.isNotBlank() && !busy) Gold else Color.White.copy(alpha = 0.1f)).tap { send(draft) }, contentAlignment = Alignment.Center) {
                T("↑", 18.sp, if (draft.isNotBlank() && !busy) Color.Black else Color.White.copy(alpha = 0.4f), FontWeight(700))
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniKeyboard(draft, { draft = it }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun TypingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(450, delayMillis = i * 150), RepeatMode.Reverse), label = "d$i")
            Box(Modifier.size(7.dp).graphicsLayer { alpha = a; translationY = (1f - a) * -4f }.clip(CircleShape).background(Gold))
        }
    }
}
