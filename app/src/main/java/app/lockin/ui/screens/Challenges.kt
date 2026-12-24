package app.lockin.ui.screens

import android.graphics.RuntimeShader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.lockin.data.Block
import app.lockin.data.Challenge
import app.lockin.data.Planner
import app.lockin.data.WeekChallenge
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.data.short
import app.lockin.ui.AppVm
import app.lockin.ui.Ui
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.CheckMark
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.HoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.PhotoRow
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Shaders
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.TimeWheels
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.rememberNow
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

private enum class DefiSheet { NONE, PLAN, LIBRARY, NEW, MEMORY }

@Composable
fun ChallengeScreen(vm: AppVm, ui: Ui) {
    val now by rememberNow()
    val monday = Planner.monday(now.toLocalDate())
    val week = ui.weeks.firstOrNull { it.monday == monday.toEpochDay() }
    val chosen = ui.challenge(week?.challengeId)
    val drift = rememberDrift()
    var sheet by remember { mutableStateOf(DefiSheet.NONE) }
    var editing by remember { mutableStateOf<Challenge?>(null) }
    var pick by remember { mutableStateOf<Long?>(null) }

    // Le paquet change chaque semaine ; ce qui a déjà été vécu passe à la fin.
    val ids = ui.challenges.map { it.id }
    val order = remember(ids, monday, week?.challengeId) {
        val seed = monday.toEpochDay() / 7
        val rest = ui.challenges.filter { it.id != week?.challengeId }.sortedWith(compareBy<Challenge> { it.doneCount }.thenBy { Math.floorMod(it.id * 7919 + seed * 104_729, 1009L) })
        (listOfNotNull(chosen) + rest).map { it.id }
    }
    val deck = order.mapNotNull { ui.challenge(it) }
    val page = remember(monday, week?.challengeId) { Animatable(0f) }
    val front by remember(deck.size, page) { derivedStateOf { page.value.roundToInt().coerceIn(0, (deck.size - 1).coerceAtLeast(0)) } }
    val card = deck.getOrNull(front)
    LaunchedEffect(pick, deck.size) { pick?.let { id -> deck.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { page.animateTo(it.toFloat(), spring(0.85f, 160f)) }; pick = null } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        if (Lab.backdrop) Backdrop(Lab.photo, full * 0.42f, drift = { drift.floatValue + page.value * 0.5f }, mist = Lab.mist, meltFrom = 0.18f, dim = Lab.dim)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(bottom = 100.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ic.GRID, "Bibliothèque de défis") { sheet = DefiSheet.LIBRARY }
                Column(Modifier.weight(1f).arrive(0), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt("Défi de la semaine", T.Heading, maxLines = 1)
                    val end = monday.plusDays(6)
                    Txt(if (monday.month == end.month) "${monday.dayOfMonth} — ${end.dayOfMonth} ${end.month.fr()}" else "${monday.short()} — ${end.short()}", T.Small, color = C.Gold)
                }
                RoundButton(Ic.PLUS, "Créer un défi") { editing = null; sheet = DefiSheet.NEW }
            }
            Spacer(Modifier.height(full * 0.02f))
            if (deck.isNotEmpty()) Deck(deck, page, front, full * 0.49f, Modifier.arrive(1)) { c, isFront ->
                CardFace(c, if (c.id == week?.challengeId) week else null, isFront)
            }
            Spacer(Modifier.height(14.dp))
            Txt(if (card?.id == week?.challengeId && week != null) (if (week.doneAt != null) "Vécu cette semaine" else "Ton défi") else card?.theme.orEmpty(), T.Small, color = C.Mute)
            Spacer(Modifier.height(12.dp))

            val mine = week != null && card?.id == week.challengeId
            val scene = when {
                card == null -> "vide"
                week?.doneAt != null && mine -> "fait"
                mine -> "mien"
                week?.doneAt != null -> "autre-fait"
                week != null -> "autre"
                else -> "libre"
            }
            AnimatedContent(scene, Modifier.padding(horizontal = 24.dp), transitionSpec = {
                (fadeIn(tween(240, 80)) + slideInVertically(spring(0.85f, 260f)) { it / 6 }) togetherWith fadeOut(tween(120))
            }, label = "actions") { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (s) {
                        "libre" -> {
                            GoldButton("Choisir ce défi", icon = Ic.FLAG) { card?.let { c -> vm.go { vm.repo.challenges.putWeek(WeekChallenge(monday.toEpochDay(), c.id)) } } }
                            Quiet("Parcourir la bibliothèque", icon = Ic.GRID) { sheet = DefiSheet.LIBRARY }
                        }
                        "autre" -> {
                            GoldButton("Prendre celui-ci à la place", icon = Ic.SWAP) { card?.let { c -> vm.go { vm.repo.challenges.putWeek(WeekChallenge(monday.toEpochDay(), c.id)) } } }
                            Quiet("Revenir à mon défi", icon = Ic.BACK) { pick = week?.challengeId }
                        }
                        "mien" -> {
                            HoldButton("Maintenir pour valider", celebrate = true) { week?.let { w -> vm.go { vm.repo.completeChallenge(w, System.currentTimeMillis()) } }; sheet = DefiSheet.MEMORY }
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceBetween) {
                                Quiet("Planifier", icon = Ic.CALENDAR) { sheet = DefiSheet.PLAN }
                                Quiet("Remplacer", icon = Ic.SWAP) { pick = deck.getOrNull(1)?.id }
                                Quiet("Reporter", icon = Ic.LATER) {
                                    week?.let { w ->
                                        vm.go {
                                            // Le défi passe à la semaine suivante, sauf si une place y est déjà prise.
                                            val next = monday.plusDays(7).toEpochDay()
                                            if (ui.weeks.none { it.monday == next }) vm.repo.challenges.putWeek(WeekChallenge(next, w.challengeId))
                                            vm.repo.challenges.deleteWeek(w.monday)
                                        }
                                    }
                                }
                            }
                        }
                        "fait" -> {
                            val kept = ui.memories.any { it.challengeId == week?.challengeId && it.day >= monday.toEpochDay() }
                            if (!kept) GoldButton("Ajouter à l'album", icon = Ic.IMAGE) { sheet = DefiSheet.MEMORY }
                            else Txt("Le souvenir est dans ton album.", T.Sub, Modifier.padding(vertical = 14.dp))
                            Txt("Prochain défi lundi.", T.Small, Modifier.padding(top = 10.dp), C.Mute)
                        }
                        "autre-fait" -> Txt("Une idée pour la semaine prochaine.", T.Sub, Modifier.padding(vertical = 14.dp), C.Soft)
                        else -> GoldButton("Créer un défi", icon = Ic.PLUS) { editing = null; sheet = DefiSheet.NEW }
                    }
                }
            }
        }

        when (sheet) {
            DefiSheet.PLAN -> week?.let { w -> PlanSheet(vm, w, chosen, monday) { sheet = DefiSheet.NONE } }
            DefiSheet.LIBRARY -> LibrarySheet(ui, { sheet = DefiSheet.NONE }, { editing = it; sheet = DefiSheet.NEW }) { pick = it }
            DefiSheet.NEW -> ChallengeEditor(vm, editing, { sheet = DefiSheet.NONE }) { pick = it }
            DefiSheet.MEMORY -> MemorySheet(vm, ui, null, { sheet = DefiSheet.NONE }, challengeId = week?.challengeId, caption = chosen?.title.orEmpty())
            DefiSheet.NONE -> {}
        }
    }
}

/** Interrupteurs de diagnostic, utilisés par les tests seulement. */
object Lab { var shadow = true; var perspective = true; var clip = true; var sheen = true; var backdrop = true; var photo = "asset:ridge"; var mist = 0.35f; var dim = 0.22f }

/** Un paquet de photos en profondeur. La carte de devant contourne la suivante au lieu de la traverser. */
@Composable
private fun Deck(cards: List<Challenge>, page: Animatable<Float, *>, front: Int, height: Dp, modifier: Modifier, face: @Composable (Challenge, Boolean) -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val calm = LocalReduce.current
    val last = cards.lastIndex.toFloat()
    var seen by remember { mutableIntStateOf(front) }
    LaunchedEffect(front) { if (front != seen) { seen = front; haptics.notch() } }
    val tilt = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val power = remember { Animatable(0f) }

    BoxWithConstraints(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        val w = maxWidth * 0.74f
        Box(
            Modifier.fillMaxSize()
                .draggable(
                    rememberDraggableState { d -> scope.launch { page.snapTo((page.value - d / (w.value * 2.4f)).coerceIn(-0.25f, last + 0.25f)) } },
                    Orientation.Horizontal,
                    onDragStopped = { v ->
                        val speed = -v / (w.value * 2.4f)
                        val aim = exponentialDecay<Float>(2.6f).calculateTargetValue(page.value, speed)
                        val to = aim.roundToInt().coerceIn(front - 1, front + 1).toFloat().coerceIn(0f, last)
                        page.animateTo(to, spring(0.72f, 190f), initialVelocity = speed.coerceIn(-9f, 9f))
                    },
                )
                // Observe le doigt sans le prendre : la carte s'incline même quand on fait défiler.
                .pointerInput(calm) {
                    if (calm) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun aim(p: Offset) = Offset(((p.x / size.width) * 2 - 1).coerceIn(-1f, 1f), ((p.y / size.height) * 2 - 1).coerceIn(-1f, 1f))
                        scope.launch { power.animateTo(1f, spring(0.9f, 300f)) }
                        scope.launch { tilt.animateTo(aim(down.position), spring(0.7f, 260f)) }
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            scope.launch { tilt.animateTo(aim(c.position), spring(0.8f, 500f)) }
                        }
                        scope.launch { power.animateTo(0f, spring(0.9f, 120f)) }
                        scope.launch { tilt.animateTo(Offset.Zero, spring(0.42f, 160f)) }
                    }
                },
            Alignment.Center,
        ) {
            for (i in (front - 1).coerceAtLeast(0)..(front + 1).coerceAtMost(cards.lastIndex)) androidx.compose.runtime.key(cards[i].id) {
                Box(
                    Modifier.zIndex(10f - abs(i - front)).size(w, height * 0.97f).graphicsLayer {
                        val rel = i - page.value
                        val a = abs(rel)
                        val side = sign(rel)
                        val pass = sin(a.coerceAtMost(1f) * PI).toFloat()
                        translationX = side * size.width * (0.155f * a.coerceAtMost(1f) + 0.06f * (a - 1f).coerceIn(0f, 1f) + 0.36f * pass)
                        val k = 1f - 0.115f * a.coerceAtMost(2f)
                        scaleX = k; scaleY = k
                        rotationZ = rel.coerceIn(-2f, 2f) * 2.2f
                        cameraDistance = 11f * density
                        val on = (1f - a).coerceIn(0f, 1f)
                        rotationY = if (!Lab.perspective) 0f else tilt.value.x * 9f * on - side * a.coerceAtMost(1f) * 15f
                        rotationX = if (!Lab.perspective) 0f else -tilt.value.y * 7f * on
                        alpha = (1f - (a - 1f).coerceAtLeast(0f) * 2f).coerceIn(0f, 1f)
                        shadowElevation = if (Lab.shadow) (26f - 9f * a).coerceAtLeast(0f) * density else 0f
                        shape = RoundedCornerShape(38.dp)
                        clip = Lab.clip
                        ambientShadowColor = Color.Black; spotShadowColor = Color.Black
                    },
                ) {
                    // La photo glisse à contresens du cadre : on regarde à travers.
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        val on = (1f - abs(i - page.value)).coerceIn(0f, 1f)
                        scaleX = 1.10f; scaleY = 1.10f
                        translationX = -tilt.value.x * 11.dp.toPx() * on - (i - page.value).coerceIn(-1f, 1f) * 14.dp.toPx()
                        translationY = -tilt.value.y * 9.dp.toPx() * on
                    }) { Photo(cards[i].photo, Modifier.fillMaxSize()) }
                    face(cards[i], i == front)
                    if (Lab.sheen) Spacer(Modifier.fillMaxSize().drawWithCache {
                        val shader = RuntimeShader(Shaders.SHEEN)
                        val brush = ShaderBrush(shader)
                        shader.setFloatUniform("size", size.width, size.height)
                        shader.setFloatUniform("radius", 38.dp.toPx())
                        shader.setFloatUniform("px", density)
                        onDrawBehind {
                            val shift = i - page.value
                            val t = tilt.value
                            shader.setFloatUniform("light", size.width * (0.42f + t.x * 0.5f - shift * 0.7f), size.height * (0.02f + (t.y + 1f) * 0.5f * power.value))
                            shader.setFloatUniform("power", power.value)
                            drawRect(brush)
                            if (abs(shift) > 0.01f) drawRect(C.Night.copy(alpha = (abs(shift) * 0.45f).coerceAtMost(0.6f)))
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun CardFace(c: Challenge, week: WeekChallenge?, front: Boolean) {
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(0f to C.Night.copy(alpha = 0.30f), 0.25f to Color.Transparent, 0.48f to Color.Transparent, 0.72f to C.Night.copy(alpha = 0.62f), 1f to C.Night.copy(alpha = 0.94f)))
        }.semantics { contentDescription = "${c.title}. ${c.detail}" },
    ) {
        if (week?.day != null && week.doneAt == null) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 20.dp).glass(18.dp, 0.4f, 0.72f).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.CALENDAR, 15.dp, C.Glow)
                Txt(LocalDate.ofEpochDay(week.day).dayOfWeek.fr() + (week.minute?.let { "  ·  " + it.clock() } ?: ""), T.Small, Modifier.padding(start = 9.dp))
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (week?.doneAt != null) Seal()
            Txt(c.title, T.Heading, align = TextAlign.Center, maxLines = 2)
            Txt(c.detail, T.Body, Modifier.padding(top = 6.dp).graphicsLayer { alpha = if (front) 1f else 0.6f }, C.Soft, TextAlign.Center, 3)
        }
    }
}

/** Sceau de validation : la coche se trace pendant que deux anneaux s'éloignent. */
@Composable
private fun Seal() {
    val p = remember { Animatable(0f) }
    val calm = LocalReduce.current
    LaunchedEffect(Unit) { if (calm) p.snapTo(1f) else p.animateTo(1f, tween(1100)) }
    Box(Modifier.padding(bottom = 14.dp).size(58.dp).drawBehind {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(C.Gold.copy(alpha = 0.55f), Color.Transparent), radius = r * 1.7f), r * 1.7f)
        for (k in 0..1) {
            val v = ((p.value - k * 0.18f) / 0.8f).coerceIn(0f, 1f)
            if (v < 1f) drawCircle(C.Glow.copy(alpha = (1 - v) * 0.7f), r * (1f + v * 1.3f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()))
        }
    }.glass(29.dp, 0.4f, 0.9f, 1.6f), Alignment.Center) { CheckMark((p.value * 2f - 0.3f).coerceIn(0f, 1f), color = C.Glow) }
}

@Composable
private fun PlanSheet(vm: AppVm, w: WeekChallenge, c: Challenge?, monday: LocalDate, onDismiss: () -> Unit) = Sheet("Quand ?", onDismiss) { close ->
    var day by remember { mutableStateOf(w.day ?: monday.plusDays(5).toEpochDay()) }
    var minute by remember { mutableIntStateOf(w.minute ?: (10 * 60)) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0L..6L) { val d = monday.plusDays(i); Choice("${d.dayOfWeek.fr()} ${d.dayOfMonth}", d.toEpochDay() == day) { day = d.toEpochDay() } }
    }
    Spacer(Modifier.height(14.dp))
    TimeWheels(minute, Modifier.fillMaxWidth()) { minute = it }
    Spacer(Modifier.height(18.dp))
    GoldButton("Planifier le défi", icon = Ic.CALENDAR) {
        vm.go {
            // L'ancien créneau quitte le planning avant que le nouveau s'y ajoute.
            if (c != null) {
                w.day?.let { old -> vm.repo.editDay(LocalDate.ofEpochDay(old)) { l -> l.filter { it.title != c.title } } }
                vm.repo.editDay(LocalDate.ofEpochDay(day)) { l -> (l + Block(title = c.title, detail = c.detail, category = "PERSO", startMin = minute, durationMin = 60, photo = c.photo)).sortedBy { it.startMin } }
            }
            vm.repo.challenges.putWeek(w.copy(day = day, minute = minute))
        }
        close()
    }
    Txt("Il apparaîtra aussi dans ta semaine.", T.Small, Modifier.padding(top = 12.dp), C.Mute)
}

@Composable
private fun LibrarySheet(ui: Ui, onDismiss: () -> Unit, onEdit: (Challenge) -> Unit, onPick: (Long) -> Unit) = Sheet("Bibliothèque", onDismiss, full = true) { close ->
    var theme by rememberSaveable { mutableStateOf<String?>(null) }
    val themes = ui.challenges.map { it.theme }.distinct()
    FlowRow(Modifier.padding(bottom = 18.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
        Choice("Tous", theme == null) { theme = null }
        themes.forEach { t -> Choice(t, theme == t) { theme = t } }
    }
    ui.challenges.filter { theme == null || it.theme == theme }.chunked(2).forEachIndexed { r, pair ->
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), Arrangement.spacedBy(12.dp)) {
            pair.forEachIndexed { k, c ->
                val press = rememberPress()
                // Hauteurs alternées : une planche-contact, pas un tableau.
                Box(Modifier.weight(1f).height(if ((r + k) % 2 == 0) 196.dp else 168.dp).squash(press).clip(RoundedCornerShape(26.dp)).touch(press) { onPick(c.id); close() }) {
                    Photo(c.photo, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.25f to Color.Transparent, 1f to C.Night.copy(alpha = 0.93f))) })
                    Txt(c.title, T.Value, Modifier.align(Alignment.BottomStart).padding(16.dp), maxLines = 2)
                    if (c.doneCount > 0) Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Ic.CHECK, 15.dp, C.Glacier); Txt(" vécu", T.Tiny) }
                    RoundButton(Ic.PENCIL, "Modifier ${c.title}", Modifier.align(Alignment.TopEnd).padding(6.dp), 40.dp) { onEdit(c); }
                }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChallengeEditor(vm: AppVm, c: Challenge?, onDismiss: () -> Unit, onSaved: (Long) -> Unit) = Sheet(if (c == null) "Mon défi" else "Modifier le défi", onDismiss, full = true) { close ->
    var d by remember { mutableStateOf(c ?: Challenge(title = "", detail = "", theme = "À moi", photo = "asset:dusk_wide", custom = true)) }
    Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(30.dp))) {
        Photo(d.photo, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.3f to Color.Transparent, 1f to C.Night.copy(alpha = 0.9f))) })
        Txt(d.title.ifBlank { "Un nouveau défi" }, T.Heading, Modifier.align(Alignment.BottomStart).padding(20.dp), maxLines = 1)
    }
    Spacer(Modifier.height(12.dp))
    Field("Titre", d.title, hint = "Travailler dans un nouveau café") { d = d.copy(title = it) }
    Field("En une phrase", d.detail, hint = "Ce que tu veux vivre", lines = 3) { d = d.copy(detail = it) }
    Field("Thème", d.theme) { d = d.copy(theme = it.take(18)) }
    PhotoRow(d.photo, Modifier.padding(top = 12.dp)) { d = d.copy(photo = it) }
    Spacer(Modifier.height(22.dp))
    GoldButton("Enregistrer", enabled = d.title.isNotBlank()) { vm.go { onSaved(vm.repo.challenges.put(d)) }; close() }
    if (c != null) Quiet("Retirer de la bibliothèque", Modifier.padding(top = 6.dp), Ic.TRASH) { vm.go { vm.repo.challenges.deletePendingOf(c.id); vm.repo.challenges.delete(c.id) }; close() }
}
