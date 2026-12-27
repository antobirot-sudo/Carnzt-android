package app.nival.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.nival.R
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Quality
import app.nival.data.Sport
import app.nival.data.Stats
import app.nival.ui.LocalAsk
import app.nival.ui.Model
import app.nival.ui.kit.Field
import app.nival.ui.kit.Flakes
import app.nival.ui.kit.Gap
import app.nival.ui.kit.Ic
import app.nival.ui.kit.Icon
import app.nival.ui.kit.Landscape
import app.nival.ui.kit.Mini
import app.nival.ui.kit.Note
import app.nival.ui.kit.Primary
import app.nival.ui.kit.Rolling
import app.nival.ui.kit.Round
import app.nival.ui.kit.Rule
import app.nival.ui.kit.SleepRing
import app.nival.ui.kit.Soft
import app.nival.ui.kit.Stepper
import app.nival.ui.kit.Title
import app.nival.ui.kit.Txt
import app.nival.ui.kit.ambientTime
import app.nival.ui.kit.tap
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Premier lancement : un seul paysage, traversé pas à pas. Chaque étape peut être passée, tout se change ensuite dans
 * les réglages, et aucune autorisation n'est demandée sans un geste.
 */
@Composable
fun Onboarding(m: Model, d: Everything) {
    var step by rememberSaveable { mutableIntStateOf(0) }; val motion = LocalMotion.current; val time = ambientTime(motion.ambient)
    val walk by animateFloatAsState(step.toFloat(), if (motion.reduced) tween(200) else spring(1f, 60f), label = "marche"); val fog = remember { Animatable(if (motion.reduced) .15f else 1f) }; val open = remember { Animatable(0f) }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (fog.value > .9f) { delay(150); fog.animateTo(.10f, tween(2600)) } }
    fun leave() { if (open.isRunning || open.value > 0f) return; m.haptics.start(); scope.launch { launch { open.animateTo(1f, tween(if (motion.reduced) 250 else 900)) }; delay(if (motion.reduced) 150 else 620); m.set { it.copy(onboarded = true) } } }
    fun next() { m.haptics.tab(); if (step < 5) step++ else leave() }
    BackHandler(step > 0) { step-- }

    Box(Modifier.fillMaxSize()) {
        // Les étapes avancent dans la vallée : le décor grandit et la brume s'ouvre à la fin.
        Box(Modifier.fillMaxSize().graphicsLayer { val z = 1f + walk * .018f + open.value * .22f; scaleX = z; scaleY = z; translationY = -walk * 7.dp.toPx() }) {
            Landscape(R.drawable.bg_matin, veil = { (fog.value + (walk.coerceIn(0f, 1f)) * .42f).coerceAtMost(1f) * (1f - open.value) }, mist = { time.value })
            Flakes({ time.value })
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().graphicsLayer { alpha = 1f - open.value * 1.4f }) {
            if (step > 0) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                Round(Ic.Prev, "Étape précédente", plain = true, icon = 20.dp) { step-- }; Steps(step, Modifier.weight(1f)); Soft("Passer", height = 44.dp) { leave() }
            }
            AnimatedContent(step, Modifier.weight(1f).fillMaxWidth(), transitionSpec = {
                val s = if (targetState > initialState) 1 else -1
                if (motion.reduced) fadeIn(tween(160)) togetherWith fadeOut(tween(160)) else (fadeIn(tween(360, 90)) + slideInHorizontally(spring(1f, 260f)) { s * it / 5 }) togetherWith (fadeOut(tween(180)) + slideOutHorizontally(spring(1f, 260f)) { -s * it / 6 })
            }, label = "étape") { s ->
                Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) { when (s) { 0 -> Welcome { next() }; 1 -> Who(m, d); 2 -> Favorites(m, d); 3 -> Hours(m, d); 4 -> Cups(m, d); else -> Feel(m) } }
            }
            if (step > 0) Primary(if (step == 5) "Entrer dans NIVAL" else "Continuer", Modifier.padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 20.dp).testTag("continuer"), Ic.Arrow) { next() }
        }
    }
}

@Composable
private fun Steps(step: Int, modifier: Modifier) {
    val at by animateFloatAsState(step.toFloat(), spring(.8f, 300f), label = "pas"); val tone = LocalTone.current
    Spacer(modifier.height(6.dp).drawBehind {
        val w = 22.dp.toPx(); val g = 7.dp.toPx(); val x0 = (size.width - 5 * w - 4 * g) / 2; val h = 3.dp.toPx(); val r = CornerRadius(h / 2)
        for (i in 0..4) { drawRoundRect(tone.line, Offset(x0 + i * (w + g), 0f), Size(w, h), r); val f = (at - i).coerceIn(0f, 1f); if (f > 0) drawRoundRect(tone.accent, Offset(x0 + i * (w + g), 0f), Size(w * f, h), r) }
    })
}

@Composable
private fun ColumnScope.Welcome(onStart: () -> Unit) {
    val motion = LocalMotion.current; val t = remember { Animatable(if (motion.reduced) 1f else 0f) }; val style = T.Brand.copy(fontSize = 38.sp, letterSpacing = 0.em)
    LaunchedEffect(Unit) { if (t.value < 1f) { delay(700); t.animateTo(1f, tween(2100, easing = LinearEasing)) } }
    Spacer(Modifier.weight(.62f))
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, Arrangement.SpaceEvenly) {
        "NIVAL".forEachIndexed { i, c -> Txt(c.toString(), style, C.Deep, Modifier.graphicsLayer { val f = ((t.value - i * .10f) / .42f).coerceIn(0f, 1f); val e = 1f - (1f - f) * (1f - f) * (1f - f); alpha = e; translationY = (1f - e) * 22.dp.toPx() }) }
    }
    Gap(18.dp)
    Txt("Sport, sommeil, eau.\nLe calme d’un sommet, dans la poche.", T.Body, LocalTone.current.soft, Modifier.fillMaxWidth().graphicsLayer { alpha = ((t.value - .62f) / .3f).coerceIn(0f, 1f) }, align = TextAlign.Center, glow = true)
    Spacer(Modifier.weight(1f))
    Primary("Commencer", Modifier.padding(bottom = 12.dp).testTag("commencer").graphicsLayer { val f = ((t.value - .74f) / .26f).coerceIn(0f, 1f); alpha = f; translationY = (1f - f) * 16.dp.toPx() }, Ic.Arrow, onClick = onStart)
    Txt("Tes données restent sur ce téléphone.", T.Small, LocalTone.current.soft, Modifier.fillMaxWidth().padding(bottom = 24.dp).graphicsLayer { alpha = ((t.value - .8f) / .2f).coerceIn(0f, 1f) }, align = TextAlign.Center)
}

@Composable
private fun Top(title: String, text: String) { Gap(12.dp); Title(title, maxLines = 2, style = T.Title.copy(fontSize = 42.sp, lineHeight = 46.sp)); Txt(text, T.Body, LocalTone.current.soft, Modifier.padding(top = 8.dp), glow = true); Gap(24.dp) }

@Composable
private fun Who(m: Model, d: Everything) {
    val p = d.profile; var name by remember { mutableStateOf(p.name) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Top("Faisons\nconnaissance", "Le prénom est facultatif. L’âge choisit les bons repères de sommeil.")
        Field(name, "Prénom", Modifier.testTag("prenom"), hint = "Facultatif") { name = it.take(24); m.profile { p -> p.copy(name = it.take(24).trim()) } }; Gap(18.dp)
        Stepper("${p.age}", "ans", "l’âge", Modifier.fillMaxWidth(), 72.dp, { m.profile { p -> p.copy(age = (p.age - 1).coerceAtLeast(8)) } }) { m.profile { p -> p.copy(age = (p.age + 1).coerceAtMost(99)) } }
        val r = Stats.sleepRange(p.age); Note("Repère à cet âge : ${r.first / 60} à ${r.last / 60} h de sommeil par 24 heures.", Modifier.padding(top = 10.dp, bottom = 20.dp))
    }
}

@Composable
private fun Favorites(m: Model, d: Everything) {
    val fav = d.sports.filter { it.favorite }.sortedBy { it.position }; val haptics = m.haptics
    fun pick(s: Sport) {
        if (s.favorite) { if (fav.size > 1) { haptics.select(); m.sport(s.id) { s -> s.copy(favorite = false) }; if (fav.first().id == s.id) m.pickSport(fav[1].id) } else haptics.error() }
        else if (fav.size >= 3) { haptics.error(); m.say("Trois favoris ici. Tu pourras en ajouter dans Mes sports.") }
        else { haptics.select(); m.sport(s.id) { s -> s.copy(favorite = true) } }
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Top("Tes sports", "Choisis-en jusqu’à trois. Ils défilent sur l’écran Jour.")
        d.sports.filter { !it.custom }.sortedBy { it.position }.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { row.forEach { s -> SportTile(s, Modifier.weight(1f)) { pick(s) } } }; Gap(8.dp)
        }
    }
}

@Composable
private fun SportTile(s: Sport, modifier: Modifier, onClick: () -> Unit) {
    val on by animateFloatAsState(if (s.favorite) 1f else 0f, spring(.62f, 340f), label = "favori"); val tone = LocalTone.current
    Column(modifier.semantics { selected = s.favorite; role = Role.Checkbox }.tap(s.name, haptic = false, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(96.dp)) {
            Mini(s.art, Modifier.fillMaxSize().padding(horizontal = 4.dp).graphicsLayer { val z = .86f + .14f * on; scaleX = z; scaleY = z; translationY = -5.dp.toPx() * on; alpha = .62f + .38f * on })
            Box(Modifier.align(Alignment.TopEnd).size(26.dp).graphicsLayer { alpha = on; scaleX = on; scaleY = on }.drawBehind { drawCircle(C.Bordeaux) }, Alignment.Center) { Icon(Ic.Check, 16.dp, C.Ivory, stroke = 2.2f) }
        }
        Txt(s.name, T.Label, if (s.favorite) tone.title else tone.soft, Modifier.padding(top = 4.dp, bottom = 6.dp), 1)
    }
}

@Composable
private fun Hours(m: Model, d: Everything) {
    val p = d.profile; val span = (p.usualWakeMin - p.usualBedMin + 1440) % 1440; val r = Stats.sleepRange(p.age)
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Top("Tes nuits", "Tourne les deux poignées sur ton coucher et ton réveil habituels.")
        SleepRing(p.usualBedMin, p.usualWakeMin, Modifier.fillMaxWidth().padding(horizontal = 14.dp), onChange = { a, b -> m.profile { p -> p.copy(usualBedMin = a, usualWakeMin = b) } }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Rolling(F.hm(span), T.Head); Txt("${F.clock(p.usualBedMin)}  →  ${F.clock(p.usualWakeMin)}", T.Label) }
        }
        Note(if (span < r.first) "C’est moins que le repère de ton âge, ${r.first / 60} à ${r.last / 60} h. NIVAL te le montrera sans te juger." else "Dans la plage de ton âge, ${r.first / 60} à ${r.last / 60} h.", Modifier.padding(top = 12.dp, bottom = 16.dp))
    }
}

@Composable
private fun Cups(m: Model, d: Everything) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Top("Ton eau", "Ajuste tes récipients. Un appui suffira pour noter un verre.")
        d.containers.sortedBy { it.position }.forEach { c ->
            Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ic.of(c.icon), 30.dp, LocalTone.current.accent); Spacer(Modifier.width(16.dp)); Txt(c.name, T.Body, modifier = Modifier.weight(1f), maxLines = 1)
                Stepper("${c.ml}", "ml", c.name.lowercase(), Modifier.width(188.dp), 54.dp, { m.vessel(c.id) { c -> c.copy(ml = (c.ml - 10).coerceAtLeast(20)) } }) { m.vessel(c.id) { c -> c.copy(ml = (c.ml + 10).coerceAtMost(2000)) } }
            }; Rule()
        }
        Note("Pas d’objectif imposé : la soif reste le meilleur guide. Tu peux ajouter un repère dans les réglages.", Modifier.padding(top = 14.dp, bottom = 16.dp))
    }
}

@Composable
private fun Feel(m: Model) {
    val prefs = m.prefs.value ?: return; val ask = LocalAsk.current; var on by remember { mutableStateOf(prefs) }; var notify by remember { mutableStateOf<Boolean?>(null) }
    fun set(c: app.nival.data.UserPreferences) { on = c; m.set { it.copy(haptics = c.haptics, reduceMotion = c.reduceMotion, quality = c.quality) } }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Top("À ta main", "Les sensations se règlent maintenant ou plus tard.")
        Switch("Vibrations", on.haptics, "Crans fins, jamais à chaque seconde", Ic.Bell) { set(on.copy(haptics = it)); if (it) m.haptics.confirm() }; Rule()
        Switch("Animations réduites", on.reduceMotion, "Fondus courts, décor immobile", Ic.Leaf) { set(on.copy(reduceMotion = it)) }; Rule()
        Switch("Économie d’énergie", on.quality == Quality.LIGHT, "Verre et paysages simplifiés", Ic.Moon) { set(on.copy(quality = if (it) Quality.LIGHT else Quality.AUTO)) }; Rule()
        Switch("Notifications", notify == true, if (notify == false) "Refusées. Tu peux changer d’avis dans Android." else "Fin de repos, écran verrouillé", Ic.Timer) { if (it) ask(listOf(Manifest.permission.POST_NOTIFICATIONS)) { g -> notify = g.values.all { v -> v } } else notify = null }
        Note("La position et le micro seront demandés seulement au moment où tu t’en sers.", Modifier.padding(top = 14.dp, bottom = 16.dp))
    }
}
