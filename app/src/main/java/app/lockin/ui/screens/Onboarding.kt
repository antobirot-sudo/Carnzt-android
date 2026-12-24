package app.lockin.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.lockin.R
import app.lockin.data.Arc
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.HapticLevel
import app.lockin.data.Seeds
import app.lockin.data.Settings
import app.lockin.data.arcRange
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.data.minutes
import app.lockin.data.withUnit
import app.lockin.timer.Notifications
import app.lockin.ui.AppVm
import app.lockin.ui.kit.Backdrop
import app.lockin.ui.kit.Buttons
import app.lockin.ui.kit.Choice
import app.lockin.ui.kit.Field
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Hairline
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Icon
import app.lockin.ui.kit.Line
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.PhotoRow
import app.lockin.ui.kit.Quiet
import app.lockin.ui.kit.RoundButton
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.StillImage
import app.lockin.ui.kit.Toggle
import app.lockin.ui.kit.Txt
import app.lockin.ui.kit.arrive
import app.lockin.ui.kit.glass
import app.lockin.ui.kit.icon
import app.lockin.ui.kit.rememberDrift
import app.lockin.ui.kit.rememberPress
import app.lockin.ui.kit.squash
import app.lockin.ui.kit.touch
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import java.time.LocalDate

private val scenes = listOf("asset:welcome", "asset:hero", "asset:journal", "asset:window")

@Composable
fun Onboarding(vm: AppVm) {
    var step by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(Settings()) }
    var arc by remember { mutableStateOf(Arc(name = "Kaizen Arc", startDay = LocalDate.of(2027, 1, 1).toEpochDay(), endDay = LocalDate.of(2027, 3, 31).toEpochDay(), photo = "asset:hero")) }
    val goals = remember { mutableStateMapOf<Category, Goal>().apply { Seeds.goals.take(3).forEach { put(it.cat, it) } } }
    val haptics = LocalHaptics.current
    val calm = LocalReduce.current
    val drift = rememberDrift(step)
    var leaving by remember { mutableStateOf(false) }
    BackHandler(step > 0) { step-- }

    fun next() {
        haptics.tab()
        if (step < 3) step++
        else if (!leaving) {
            leaving = true
            haptics.climb()
            vm.go { vm.repo.onboard(settings.copy(firstName = settings.firstName.trim()), arc, Category.goals.mapNotNull { goals[it] }) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = maxHeight
        // Le décor change par la profondeur : on traverse une image pour arriver dans la suivante.
        AnimatedContent(step, transitionSpec = {
            if (calm) fadeIn(tween(200)) togetherWith fadeOut(tween(200))
            else {
                val ahead = targetState > initialState
                (fadeIn(tween(900, 120, FastOutSlowInEasing)) + scaleIn(tween(1300, easing = FastOutSlowInEasing), if (ahead) 0.90f else 1.14f)) togetherWith
                    (fadeOut(tween(700)) + scaleOut(tween(1100, easing = FastOutSlowInEasing), if (ahead) 1.28f else 0.88f))
            }
        }, label = "décor") { s ->
            Backdrop(if (s == 1) arc.photo else scenes[s], if (s == 0) full else full * 0.52f, drift = { drift.floatValue }, mist = if (s == 0) 0.28f else 0.32f, meltFrom = if (s == 0) 0.52f else 0.18f)
        }

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Box(Modifier.weight(1f)) {
                AnimatedContent(step, transitionSpec = {
                    if (calm) fadeIn(tween(160)) togetherWith fadeOut(tween(160))
                    else {
                        val d = if (targetState > initialState) 1 else -1
                        (fadeIn(tween(420, 200)) + slideInHorizontally(spring(0.88f, 150f)) { d * it / 5 }) togetherWith (fadeOut(tween(200)) + slideOutHorizontally(tween(380)) { -d * it / 8 })
                    }
                }, label = "étape") { s ->
                    when (s) {
                        0 -> Welcome(settings.firstName, full) { settings = settings.copy(firstName = it) }
                        1 -> FirstArc(arc, goals.keys.toSet(), { arc = it }) { c -> if (c in goals) goals.remove(c) else Seeds.goals.firstOrNull { it.cat == c }?.let { goals[c] = it } }
                        2 -> Goals(goals) { goals[it.cat] = it }
                        else -> Rhythm(settings) { settings = it }
                    }
                }
            }
            // Le contenu s'éteint avant le bouton au lieu d'être coupé.
            Spacer(Modifier.fillMaxWidth().height(0.dp).drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Transparent, C.Night), -30.dp.toPx(), 0f), Offset(0f, -30.dp.toPx()), Size(size.width, 30.dp.toPx())) })
            val ready = when (step) { 0 -> settings.firstName.isNotBlank(); 1 -> arc.name.isNotBlank() && arc.endDay > arc.startDay && goals.isNotEmpty(); 2 -> goals.values.all { it.valid }; else -> true }
            Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldButton(listOf("Personnaliser", "Continuer", "Continuer", "Entrer dans Lock-in")[step], enabled = ready && !leaving) { next() }
                Dots(step, Modifier.padding(vertical = 18.dp))
            }
        }
        if (step > 0) Box(Modifier.statusBarsPadding().padding(horizontal = 14.dp, vertical = 6.dp)) { RoundButton(Ic.LEFT, "Étape précédente") { step-- } }
    }
}

/** Repères d'étape : le point actif s'étire d'une position à l'autre. */
@Composable
private fun Dots(step: Int, modifier: Modifier) {
    val a = remember { Animatable(0f) }
    val b = remember { Animatable(0f) }
    LaunchedEffect(step) { a.animateTo(step.toFloat(), spring(0.8f, 500f)) }
    LaunchedEffect(step) { b.animateTo(step.toFloat(), spring(0.9f, 160f)) }
    Spacer(modifier.size(96.dp, 8.dp).drawBehind {
        val gap = (size.width - 8.dp.toPx()) / 3
        val r = 3.dp.toPx()
        for (i in 0..3) drawCircle(C.Ivory.copy(alpha = 0.28f), r, Offset(4.dp.toPx() + gap * i, size.height / 2))
        val x0 = minOf(a.value, b.value) * gap
        val x1 = maxOf(a.value, b.value) * gap
        drawRoundRect(C.Glow, Offset(x0 + 4.dp.toPx() - r * 1.25f, size.height / 2 - r * 1.25f), Size(x1 - x0 + r * 2.5f, r * 2.5f), androidx.compose.ui.geometry.CornerRadius(r * 1.25f))
    })
}

@Composable
private fun Welcome(name: String, full: androidx.compose.ui.unit.Dp, onName: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(full * 0.02f))
        StillImage(R.drawable.ic_fg, Modifier.size(112.dp).arrive(0))
        Txt("Lock-in", T.Label.copy(letterSpacing = T.Caps.letterSpacing), Modifier.arrive(1))
        Spacer(Modifier.height(full * 0.03f))
        Txt("Bienvenue.", T.Hero.copy(fontSize = T.Hero.fontSize * 1.12f, lineHeight = T.Hero.lineHeight * 1.12f), Modifier.arrive(2), align = TextAlign.Center)
        Txt("Un endroit pour s'y mettre,\net se souvenir du chemin.", T.Body.copy(fontSize = T.Label.fontSize), Modifier.padding(top = 10.dp).arrive(3), C.Soft, TextAlign.Center)
        Spacer(Modifier.height(full * 0.27f))
        Field("Ton prénom", name, Modifier.fillMaxWidth().arrive(5), hint = "Prénom", large = true) { onName(it.take(24)) }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun Heading(title: String, sub: String) {
    Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(title, T.Title, Modifier.arrive(0), align = TextAlign.Center)
        Txt(sub, T.Body, Modifier.padding(top = 6.dp, start = 20.dp, end = 20.dp).arrive(1), C.Soft, TextAlign.Center)
    }
}

@Composable
private fun FirstArc(arc: Arc, chosen: Set<Category>, onArc: (Arc) -> Unit, onToggle: (Category) -> Unit) {
    var edit by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Heading("Ton premier arc", "Une période, un nom, une direction.")
            val press = rememberPress()
            Box(Modifier.fillMaxWidth().height(196.dp).arrive(2).squash(press, 0.02f).clip(RoundedCornerShape(36.dp)).touch(press, label = "Modifier l'arc") { edit = true }) {
                Photo(arc.photo, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.04f; scaleY = 1.04f })
                Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(0.2f to Color.Transparent, 1f to C.Night.copy(alpha = 0.88f))) }.glass(36.dp, 0.3f, 0f, 1.2f))
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Txt(arc.name.ifBlank { "Donne-lui un nom" }, T.Title, maxLines = 1)
                    Txt(arcRange(arc), T.Small, Modifier.padding(top = 4.dp), C.Glow)
                }
                Box(Modifier.align(Alignment.TopEnd).padding(16.dp)) { Icon(Ic.PENCIL, 19.dp, C.Glow) }
            }
            PhotoRow(arc.photo, Modifier.padding(top = 14.dp).arrive(3), 74.dp) { onArc(arc.copy(photo = it)) }
            Txt("Tes priorités", T.Sub, Modifier.padding(top = 22.dp, bottom = 12.dp).arrive(4))
            FlowRow(Modifier.arrive(5), Arrangement.spacedBy(9.dp), Arrangement.spacedBy(9.dp)) {
                Category.goals.forEach { c -> Choice(c.label, c in chosen, icon = c.icon()) { onToggle(c) } }
            }
            Spacer(Modifier.height(20.dp))
        }
        if (edit) Sheet("Mon arc", { edit = false }, full = true) { close -> ArcForm(arc, onArc); Spacer(Modifier.height(20.dp)); GoldButton("C'est bon") { close() } }
    }
}

@Composable
private fun Goals(goals: Map<Category, Goal>, onChange: (Goal) -> Unit) {
    var edit by remember { mutableStateOf<Goal?>(null) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Heading("Mes objectifs", "Touche chaque ligne pour y mettre tes vrais chiffres.")
            Spacer(Modifier.height(70.dp))
            Category.goals.mapNotNull { goals[it] }.forEachIndexed { i, g ->
                val press = rememberPress()
                Column(Modifier.arrive(2 + i).squash(press, 0.02f).touch(press, label = "Modifier") { edit = g }) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(g.cat.icon(), 26.dp, C.Glow)
                        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Txt(g.title, T.Sub.copy(fontSize = T.Sub.fontSize * 0.9f), maxLines = 2)
                            ArrowText(
                                when {
                                    !g.valid -> "Cible à renseigner"
                                    g.startValue == null -> "Cible ${g.target.withUnit(g.unit)} · départ à renseigner"
                                    else -> "${g.startValue.fr()} → ${g.target.withUnit(g.unit)}"
                                }, Modifier.padding(top = 3.dp), T.Small.copy(color = if (g.valid) C.Gold else C.Glacier), end = false,
                            )
                        }
                        Icon(Ic.PENCIL, 18.dp, C.Gold)
                    }
                    Hairline(strength = 0.3f)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        edit?.let { g ->
            Sheet(g.cat.label, { edit = null }, full = true) { close ->
                var d by remember { mutableStateOf(g) }
                GoalForm(d, false) { d = it }
                Spacer(Modifier.height(24.dp))
                GoldButton("Garder", enabled = d.valid) { onChange(d); close() }
            }
        }
    }
}

@Composable
private fun Rhythm(s: Settings, onChange: (Settings) -> Unit) {
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    val now by androidx.compose.runtime.rememberUpdatedState(s)
    var time by remember { mutableStateOf<Triple<String, Int, (Int) -> Unit>?>(null) }
    var length by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> onChange(now.copy(reminders = ok)) }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Heading("Ton rythme", "De quoi préparer tes premières journées.")
            Spacer(Modifier.height(40.dp))
            Column(Modifier.arrive(2)) {
                Line("Réveil", icon = Ic.SUN, value = s.wakeWeek.clock(), onClick = { time = Triple("Réveil en semaine", s.wakeWeek) { onChange(now.copy(wakeWeek = it)) } })
                Line("Réveil le week-end", icon = Ic.SUN, value = s.wakeWeekend.clock(), onClick = { time = Triple("Réveil le week-end", s.wakeWeekend) { onChange(now.copy(wakeWeekend = it)) } })
                Line("Début des cours", icon = Ic.BOOK, value = s.courseStart.clock(), onClick = { time = Triple("Début des cours", s.courseStart) { onChange(now.copy(courseStart = it)) } })
                Line("Fin des cours", icon = Ic.BOOK, value = s.courseEnd.clock(), onClick = { time = Triple("Fin des cours", s.courseEnd) { onChange(now.copy(courseEnd = it)) } })
                Line("Coucher", icon = Ic.MOON, value = s.bedtime.clock(), onClick = { time = Triple("Coucher", s.bedtime) { onChange(now.copy(bedtime = it)) } })
                Line("Durée d'une séance", icon = Ic.CLOCK, value = s.sessionMin.minutes(), onClick = { length = true })
                Line("Mes journées types", icon = Ic.CALENDAR, value = "7 jours", onClick = { days = true })
                Line("Rappels", icon = Ic.BELL) {
                    Toggle(s.reminders, "Rappels") { on -> if (on && !Notifications.allowed(context)) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else onChange(s.copy(reminders = on)) }
                }
            }
            Txt("Je travaille le mieux", T.Small, Modifier.padding(top = 20.dp, bottom = 10.dp), C.Mute)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MOMENTS.forEach { (k, l) -> Choice(l, k in s.focusMoments) { onChange(s.copy(focusMoments = if (k in s.focusMoments) s.focusMoments - k else s.focusMoments + k)) } }
            }
            Txt("Vibrations", T.Small, Modifier.padding(top = 20.dp, bottom = 10.dp), C.Mute)
            Buttons { HapticLevel.entries.forEach { l -> Choice(l.label, s.haptics == l, Modifier.weight(if (l == HapticLevel.OFF) 1.25f else 1f)) { haptics.level = l; haptics.confirm(); onChange(s.copy(haptics = l)) } } }
            Quiet("Tester la vibration", Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp, bottom = 12.dp), Ic.VIBRATE) { haptics.victory() }
        }
        time?.let { (title, v, set) -> TimeSheet(title, v, { time = null }, set) }
        if (length) LengthSheet(s.sessionMin, { length = false }) { onChange(now.copy(sessionMin = it)) }
        if (days) Sheet("Mes journées types", { days = false }, full = true) { close ->
            Txt("Préparées d'après tes habitudes. Chaque activité se modifie ensuite depuis Ma semaine ou les réglages.", T.Body, Modifier.padding(bottom = 10.dp), C.Soft)
            remember(s) { Seeds.week(s) }.forEach { (name, blocks) ->
                Txt(name, T.Sub, Modifier.padding(top = 16.dp), C.Gold)
                blocks.forEach { b -> Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Txt(b.startMin.clock(), T.Small, Modifier.width(74.dp), C.Mute); Txt(b.title, T.Body, Modifier.weight(1f)) } }
            }
            Spacer(Modifier.height(20.dp))
            GoldButton("Parfait") { close() }
        }
    }
}
