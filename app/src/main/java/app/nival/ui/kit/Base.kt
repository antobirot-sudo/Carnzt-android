package app.nival.ui.kit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import app.nival.ui.theme.Tone
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun Txt(text: String, style: TextStyle, color: Color = LocalTone.current.text, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, align: TextAlign? = null, glow: Boolean = false) {
    val tone = LocalTone.current
    var s = style.copy(color = color)
    if (align != null) s = s.copy(textAlign = align)
    if (glow) s = s.copy(shadow = glowOf(tone))
    BasicText(text, modifier, s, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Halo discret : le texte posé sur un paysage reste lisible sans plaque derrière lui. */
fun glowOf(tone: Tone) = if (tone.dark) Shadow(Color(0xB3220A1C), Offset.Zero, 16f) else Shadow(Color(0xCCF3F6FC), Offset.Zero, 20f)

fun inkOf(tone: Tone): Brush = if (tone.dark) Brush.verticalGradient(listOf(Color(0xFFFCE6D6), Color(0xFFEFC0AE))) else Brush.verticalGradient(listOf(Color(0xFF8A1238), Color(0xFF560822)))

/** Titre éditorial italique. */
@Composable
fun Title(text: String, modifier: Modifier = Modifier, style: TextStyle = T.Title, maxLines: Int = 1) {
    val tone = LocalTone.current
    BasicText(text, modifier.semantics { heading() }, style.copy(brush = inkOf(tone)), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Brand(modifier: Modifier = Modifier) = Txt("NIVAL", T.Brand, LocalTone.current.title, modifier, 1)

/** Compteur dont seuls les chiffres qui changent roulent. */
@Composable
fun Rolling(text: String, style: TextStyle, modifier: Modifier = Modifier, color: (Int) -> Color? = { null }, up: Boolean = true) {
    val tone = LocalTone.current; val motion = LocalMotion.current; val ink = remember(tone) { inkOf(tone) }
    Row(modifier.clearAndSetSemantics { contentDescription = text }) {
        text.forEachIndexed { i, c ->
            // Compté depuis la droite : « 9,75 » → « 10,00 » garde les unités alignées.
            key(text.length - i) {
                val col = color(i)
                // Une ombre sous un texte en dégradé prendrait la teinte du dégradé : seul le texte uni a un halo.
                val s = if (col != null) style.copy(color = col, shadow = glowOf(tone)) else style.copy(brush = ink)
                if (motion.reduced || !c.isDigit()) BasicText(c.toString(), style = s, maxLines = 1, softWrap = false)
                else AnimatedContent(c, transitionSpec = {
                    val d = if (up) 1 else -1
                    (slideInVertically(spring(.82f, 420f)) { it * d * 45 / 100 } + fadeIn(tween(160, 40)) togetherWith slideOutVertically(tween(180)) { -it * d * 45 / 100 } + fadeOut(tween(110))) using SizeTransform(false)
                }, label = "chiffre") { BasicText(it.toString(), style = s, maxLines = 1, softWrap = false) }
            }
        }
    }
}

@Composable
fun Rule(modifier: Modifier = Modifier) { val c = LocalTone.current.line; Spacer(modifier.fillMaxWidth().height(1.dp).drawBehind { drawRect(c) }) }

@Composable
fun Bar(height: Dp = 26.dp, modifier: Modifier = Modifier) { val c = LocalTone.current.line; Spacer(modifier.width(1.dp).height(height).drawBehind { drawRect(c) }) }

@Composable fun Gap(h: Dp) = Spacer(Modifier.height(h))
@Composable fun RowScope.Push() = Spacer(Modifier.weight(1f))

/** Bouton rond de verre, 48 dp minimum au toucher. */
@Composable
fun Round(ic: Ic, label: String, modifier: Modifier = Modifier, size: Dp = 48.dp, icon: Dp = 24.dp, plain: Boolean = false, color: Color = LocalTone.current.title, onClick: () -> Unit) {
    Box(modifier.size(size).tap(label, depth = .08f, onClick = onClick).then(if (plain) Modifier else Modifier.pane(size / 2)), Alignment.Center) { Icon(ic, icon, color) }
}

/** Action principale : bordeaux opaque. */
@Composable
fun Primary(text: String, modifier: Modifier = Modifier, icon: Ic? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val p = remember { Animatable(0f) }
    Row(
        modifier.fillMaxWidth().height(60.dp).graphicsLayer { alpha = if (enabled) 1f else .45f }.tap(text, enabled, press = p, onClick = onClick).bordeaux { p.value },
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, 24.dp, C.Ivory, stroke = 1.7f); Spacer(Modifier.width(14.dp)) }
        Txt(text, T.Action, C.Ivory, maxLines = 1)
    }
}

/** Action secondaire en verre. */
@Composable
fun Soft(text: String, modifier: Modifier = Modifier, icon: Ic? = null, enabled: Boolean = true, color: Color = LocalTone.current.title, height: Dp = 48.dp, onClick: () -> Unit) {
    Row(modifier.height(height).graphicsLayer { alpha = if (enabled) 1f else .45f }.tap(text, enabled, onClick = onClick).pane(height / 2, if (LocalTone.current.dark) Color(0xA84A2740) else null).padding(horizontal = 18.dp), Arrangement.Center, Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, 20.dp, color); Spacer(Modifier.width(10.dp)) }
        Txt(text, T.Label, color, maxLines = 1)
    }
}

/** Ligne de liste : icône, texte, valeur, sans carte. */
@Composable
fun Line(
    title: String, modifier: Modifier = Modifier, icon: Ic? = null, detail: String? = null, value: String? = null, chevron: Boolean = false,
    onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val tone = LocalTone.current
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).then(if (onClick != null) Modifier.tap(depth = .012f, onClick = onClick) else Modifier).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, 26.dp, tone.title); Spacer(Modifier.width(16.dp)) }
        Column(Modifier.weight(1f)) {
            Txt(title, T.Body)
            if (detail != null) Txt(detail, T.Small, tone.soft)
        }
        if (value != null) { Spacer(Modifier.width(12.dp)); Txt(value, T.Body, tone.text, maxLines = 1) }
        if (trailing != null) { Spacer(Modifier.width(12.dp)); trailing() }
        if (chevron) { Spacer(Modifier.width(8.dp)); Icon(Ic.Next, 18.dp, tone.soft) }
    }
}

@Composable
fun Section(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(top = 28.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Title(title, Modifier.weight(1f), T.Item)
        if (action != null) Box(Modifier.heightIn(min = 44.dp).tap(action, onClick = onAction).padding(horizontal = 6.dp), Alignment.Center) { Txt(action, T.Label, LocalTone.current.accent) }
    }
}

@Composable fun Note(text: String, modifier: Modifier = Modifier) = Txt(text, T.Small, LocalTone.current.soft, modifier)

/**
 * Choix unique : une lentille glisse sous l'option retenue. [scroll] laisse chaque option prendre sa largeur.
 */
@Composable
fun Segments(options: List<String>, selected: Int, modifier: Modifier = Modifier, height: Dp = 48.dp, pane: Boolean = true, style: TextStyle = T.Label, onSelect: (Int) -> Unit) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val motion = LocalMotion.current
    val x = remember { Animatable(selected.toFloat()) }
    LaunchedEffect(selected) { if (motion.reduced) x.snapTo(selected.toFloat()) else x.animateTo(selected.toFloat(), spring(.78f, 420f)) }
    Row(modifier.fillMaxWidth().height(height).then(if (pane) Modifier.pane(height / 2) else Modifier).drawBehind {
        if (selected < 0) return@drawBehind
        val w = size.width / options.size; val m = 4.dp.toPx(); val r = (size.height - 2 * m) / 2
        val stretch = (abs(x.velocity) * .010f).coerceAtMost(.16f) * w
        val left = x.value * w + m - stretch; val c = CornerRadius(r)
        val sz = Size(w - 2 * m + 2 * stretch, size.height - 2 * m)
        for (i in 1..3) drawRoundRect(Color(0xFF5A1030).copy(alpha = if (tone.dark) .10f else .035f), Offset(left - i, m + i * 1.4f), Size(sz.width + 2 * i, sz.height + i), c)
        drawRoundRect(if (tone.dark) Brush.verticalGradient(listOf(Color(0xCCF7D9CC), Color(0xB3E7B3AA))) else Brush.verticalGradient(listOf(Color(0xE6FFFAFB), Color(0xD9F5DBDF))), Offset(left, m), sz, c)
        drawRoundRect(Color.White.copy(alpha = if (tone.dark) .45f else .95f), Offset(left, m), sz, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }) {
        options.forEachIndexed { i, o ->
            Box(Modifier.weight(1f).fillMaxHeight().semantics { this.selected = i == selected }.tap(o, haptic = false) { if (i != selected) { h.tab(); onSelect(i) } }, Alignment.Center) {
                Txt(o, style, if (i == selected) C.Deep else tone.text, maxLines = 1)
            }
        }
    }
}

/** Interrupteur de verre. */
@Composable
fun Toggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val h = LocalHaptics.current; val tone = LocalTone.current
    val p by animateFloatAsState(if (on) 1f else 0f, spring(.7f, 500f), label = "interrupteur")
    Box(Modifier.size(56.dp, 44.dp).semantics { role = Role.Switch; toggleableState = ToggleableState(on); contentDescription = label }.tap(haptic = false) { h.confirm(); onChange(!on) }, Alignment.Center) {
        Spacer(Modifier.size(52.dp, 32.dp).drawBehind {
            val r = size.height / 2; val track = lerp(tone.soft.copy(alpha = .28f), C.Bordeaux, p.coerceIn(0f, 1f))
            drawRoundRect(track, cornerRadius = CornerRadius(r)); glassEdge(tone, r, .8f)
            val k = r - 3.dp.toPx(); val cx = r + (size.width - 2 * r) * p
            drawCircle(Color.Black.copy(alpha = .16f), k, Offset(cx, r + 1.5.dp.toPx())); drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1E6EA)), 0f, size.height), k, Offset(cx, r))
        })
    }
}

/** « − 30 kg + » : appui bref, ou prolongé pour accélérer. */
@Composable
fun Stepper(value: String, unit: String, label: String, modifier: Modifier = Modifier, height: Dp = 60.dp, onMinus: () -> Unit, tight: Boolean = false, onPlus: () -> Unit) {
    val tone = LocalTone.current
    Row(modifier.height(height).pane(height / 2).semantics { stateDescription = "$label $value $unit" }.padding(horizontal = 5.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        val key = height - if (tight) 20.dp else 14.dp
        StepKey(Ic.Minus, "Diminuer $label", key, onMinus)
        if (tight) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Rolling(value, T.Num.copy(fontSize = 25.sp, lineHeight = 27.sp), color = { tone.text }); Txt(unit, T.Tiny.copy(lineHeight = 13.sp), tone.soft, maxLines = 1)
        } else Row(Modifier.weight(1f), Arrangement.Center, Alignment.Bottom) {
            Rolling(value, T.Num, color = { tone.text }); if (unit.isNotEmpty()) Txt(" $unit", T.Item.copy(fontSize = T.Label.fontSize), tone.text, Modifier.padding(bottom = 4.dp), 1)
        }
        StepKey(Ic.Plus, "Augmenter $label", key, onPlus)
    }
}

@Composable
private fun StepKey(ic: Ic, label: String, size: Dp, onClick: () -> Unit) {
    val tone = LocalTone.current
    Box(Modifier.size(size + 4.dp).tap(label, depth = .10f, repeat = true, onClick = onClick), Alignment.Center) {
        Spacer(Modifier.size(size).drawBehind {
            drawCircle(if (tone.dark) Color(0x24FFFFFF) else Color(0x8CFFFFFF)); drawCircle(tone.rim.copy(alpha = .7f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        })
        Icon(ic, 20.dp, tone.accent, stroke = 1.8f)
    }
}

/** Champ de saisie : une ligne, un libellé, un trait. */
@Composable
fun Field(value: String, label: String, modifier: Modifier = Modifier, hint: String = "", number: Boolean = false, single: Boolean = true, error: String? = null, onDone: (() -> Unit)? = null, onChange: (String) -> Unit) {
    val tone = LocalTone.current; val focus = LocalFocusManager.current
    Column(modifier) {
        Txt(label, T.Small, tone.soft); Gap(6.dp)
        BasicTextField(
            value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label },
            textStyle = T.Body.copy(color = tone.text), singleLine = single, cursorBrush = SolidColor(tone.accent),
            keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text, imeAction = if (single) ImeAction.Done else ImeAction.Default),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onDone?.invoke() }),
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 52.dp).pane(18.dp, shadow = false).padding(horizontal = 16.dp, vertical = 14.dp), Alignment.CenterStart) {
                    if (value.isEmpty()) Txt(hint, T.Body, tone.soft.copy(alpha = .7f), maxLines = 1); inner()
                }
            },
        )
        if (error != null) Txt(error, T.Small, if (tone.dark) Color(0xFFFFB4A8) else Color(0xFFA3123A), Modifier.padding(top = 6.dp))
    }
}

/** Échelle de 1 à [count] : on touche ou on glisse, un cran par valeur. */
@Composable
fun Scale(value: Int?, count: Int, label: String, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val act by rememberUpdatedState(onChange); val now by rememberUpdatedState(value)
    Row(
        modifier.fillMaxWidth().height(48.dp).semantics { contentDescription = "$label, ${value ?: "non renseigné"} sur $count"; onClick("Augmenter") { act(((now ?: 0) % count) + 1); true } }
            .pointerInput(count) {
                awaitEachGesture {
                    val d = awaitFirstDown(); var last = -1
                    fun set(x: Float) { val v = (x / size.width * count).toInt().coerceIn(0, count - 1) + 1; if (v != last) { last = v; if (v != now) { h.notch(); act(v) } } }
                    var moved = 0f; var vertical = 0f
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                        if (e.isConsumed) break
                        moved += e.positionChange().x; vertical += e.positionChange().y
                        if (abs(vertical) > viewConfiguration.touchSlop && abs(vertical) > abs(moved)) break
                        if (abs(moved) > viewConfiguration.touchSlop) { e.consume(); set(e.position.x) }
                        if (!e.pressed) { e.consume(); set(e.position.x); break }
                    }
                }
            },
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
    ) {
        for (i in 1..count) {
            val f by animateFloatAsState(if (value != null && i <= value) 1f else 0f, spring(.7f, 420f), label = "cran")
            Spacer(Modifier.weight(1f).height(14.dp).drawBehind {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(tone.soft.copy(alpha = .18f), cornerRadius = r)
                if (f > .01f) drawRoundRect(if (tone.dark) Brush.verticalGradient(listOf(Color(0xFFFFE3D8), Color(0xFFE79C93))) else Brush.verticalGradient(listOf(C.Ruby, C.Bordeaux)), alpha = f.coerceIn(0f, 1f), cornerRadius = r)
                drawRoundRect(tone.rim.copy(alpha = tone.rim.alpha * .6f), cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            })
        }
    }
}

/** Heure réglable au doigt : glisser verticalement sur les heures ou les minutes. */
@Composable
fun TimeWheel(minutes: Int, label: String, modifier: Modifier = Modifier, step: Int = 5, onChange: (Int) -> Unit) {
    val m = ((minutes % 1440) + 1440) % 1440
    Row(modifier.semantics { contentDescription = "$label ${"%02d:%02d".format(m / 60, m % 60)}" }, verticalAlignment = Alignment.CenterVertically) {
        Drum(m / 60, 24, 1, "$label, heures") { onChange(it * 60 + m % 60) }
        Txt(":", T.Head, LocalTone.current.title, Modifier.padding(horizontal = 4.dp))
        Drum(m % 60 / step, 60 / step, step, "$label, minutes") { onChange(m / 60 * 60 + it * step) }
    }
}

/** Tambour : la valeur suit le doigt, un cran tous les 30 dp. */
@Composable
fun Drum(index: Int, count: Int, unit: Int, label: String, format: (Int) -> String = { "%02d".format(it) }, width: Dp = 64.dp, onChange: (Int) -> Unit) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val act by rememberUpdatedState(onChange); val now by rememberUpdatedState(index)
    val off = remember { Animatable(0f) }
    var drag by remember { mutableStateOf(0f) }
    LaunchedEffect(drag == 0f) { if (drag == 0f) off.animateTo(0f, spring(.75f, 500f)) }
    Box(Modifier.width(width).height(118.dp).semantics { stateDescription = format(index * unit); onClick("Augmenter $label") { act((now + 1) % count); true } }.pointerInput(count) {
        awaitEachGesture {
            val d = awaitFirstDown(); d.consume(); val cell = 38.dp.toPx(); var sum = 0f; var base = 0
            while (true) {
                val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                sum += e.positionChange().y; e.consume()
                val k = (-(sum) / cell).roundToInt()
                if (k != base) { act(((now + (k - base)) % count + count) % count); base = k; h.notch() }
                drag = sum + base * cell + .001f
                if (!e.pressed) { drag = 0f; break }
            }
            drag = 0f
        }
    }, Alignment.Center) {
        for (o in -1..1) {
            val v = ((index + o) % count + count) % count
            Txt(format(v * unit), T.Head.copy(fontFeatureSettings = "tnum,lnum"), if (o == 0) tone.title else tone.soft.copy(alpha = .38f), Modifier.graphicsLayer {
                val y = o * 38.dp.toPx() + if (drag != 0f) drag else off.value; translationY = y
                val s = 1f - (abs(y) / size.height.coerceAtLeast(1f)).coerceAtMost(1f) * .26f; scaleX = s; scaleY = s
            }, 1)
        }
    }
}

/** Choix court, sélectionné ou non. */
@Composable
fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val tone = LocalTone.current
    Box(Modifier.height(44.dp).semantics { selected = on }.tap(text, onClick = onClick).then(if (on) Modifier.bordeaux(22.dp) else Modifier.pane(22.dp, shadow = false)).padding(horizontal = 16.dp), Alignment.Center) { Txt(text, T.Label, if (on) C.Ivory else tone.text, maxLines = 1) }
}
