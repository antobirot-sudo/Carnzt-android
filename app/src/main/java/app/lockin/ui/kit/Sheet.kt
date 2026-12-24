package app.lockin.ui.kit

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.T
import kotlinx.coroutines.launch

/** Ce que les écrans disent à la structure : la barre s'efface quand un volet est ouvert. */
@Stable
class Chrome {
    var panels by mutableIntStateOf(0)
    var immersive by mutableStateOf(false)
    val layers = mutableStateListOf<Overlay>()

    /** Point de départ de l'onde quand une activité est lancée. */
    var spark by mutableStateOf<Offset?>(null)

    /** Demande de faire le point tout de suite, sans attendre l'échéance. */
    var review by mutableStateOf(false)
}

/** Un contenu dessiné au-dessus de toute l'application, quel que soit l'écran qui le demande. */
@Stable
class Overlay(content: @Composable () -> Unit) {
    var content by mutableStateOf(content)
}

@Composable
fun OverlayHost() {
    LocalChrome.current.layers.forEach { layer -> key(layer) { layer.content() } }
}

val LocalChrome = staticCompositionLocalOf { Chrome() }

/** Volet bas. Se tire vers le bas, se ferme avec retour ou en touchant le fond. */
@Composable
fun Sheet(title: String, onDismiss: () -> Unit, full: Boolean = false, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val chrome = LocalChrome.current
    val body: @Composable () -> Unit = { SheetBody(title, onDismiss, full, content) }
    val layer = remember { Overlay(body) }
    SideEffect { layer.content = body }
    DisposableEffect(layer) { chrome.layers.add(layer); onDispose { chrome.layers.remove(layer) } }
}

@Composable
private fun SheetBody(title: String, onDismiss: () -> Unit, full: Boolean, content: @Composable ColumnScope.(close: () -> Unit) -> Unit) {
    val chrome = LocalChrome.current
    val scope = rememberCoroutineScope()
    val shown = remember { Animatable(0f) }
    var height by remember { mutableFloatStateOf(2000f) }
    var pull by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    DisposableEffect(Unit) { chrome.panels++; onDispose { chrome.panels-- } }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(0.84f, 260f)) }
    val close: () -> Unit = {
        if (!leaving) {
            leaving = true
            focus.clearFocus()
            scope.launch { shown.animateTo(0f, spring(1f, 420f)); onDismiss() }
        }
    }
    BackHandler { close() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) }
                .background(Brush.verticalGradient(listOf(Color(0x990D0306), Color(0xE60D0306))))
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Column(
            Modifier.fillMaxWidth().then(if (full) Modifier.fillMaxHeight(0.93f) else Modifier).imePadding()
                .onSizeChanged { height = it.height.toFloat() }
                .graphicsLayer { translationY = (1f - shown.value) * height + pull }
                .glass(36.dp, 0.32f, 0.985f)
                .pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }
                .semantics { paneTitle = title },
        ) {
            Box(
                Modifier.fillMaxWidth().height(34.dp).draggable(
                    rememberDraggableState { pull = (pull + it).coerceAtLeast(-18f) }, Orientation.Vertical,
                    onDragStopped = { v ->
                        if (pull > 130f || v > 1400f) close()
                        else scope.launch { Animatable(pull).animateTo(0f, spring(0.6f, 420f)) { pull = value } }
                    },
                ),
                Alignment.Center,
            ) { Box(Modifier.size(42.dp, 4.dp).clip(CircleShape).background(C.Gold.copy(alpha = 0.5f))) }
            Column(
                (if (full) Modifier.weight(1f) else Modifier.weight(1f, fill = false)).verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 22.dp),
            ) {
                Txt(title, T.Heading, Modifier.padding(bottom = 18.dp))
                content(close)
            }
        }
    }
}

/** Champ de saisie : une ligne de lumière plutôt qu'une boîte. */
@Composable
fun Field(
    label: String, value: String, modifier: Modifier = Modifier, hint: String = "", number: Boolean = false, lines: Int = 1,
    suffix: String = "", large: Boolean = false, onChange: (String) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val style = if (large) T.Heading else T.Label
    Column(modifier.padding(vertical = 8.dp)) {
        Txt(label, T.Small, color = if (focused) C.Gold else C.Mute)
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp).drawBehind {
                val y = size.height
                drawLine(
                    Brush.horizontalGradient(
                        if (focused) listOf(C.Glow, C.Gold, C.Glacier.copy(alpha = 0.7f)) else listOf(C.Gold.copy(alpha = 0.5f), C.Gold.copy(alpha = 0.18f)),
                    ), Offset(0f, y), Offset(size.width, y), (if (focused) 1.6f else 1f).dp.toPx(),
                )
            }.padding(bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value, { if (it.length <= 240) onChange(if (number) it.filter { c -> c.isDigit() || c == ',' || c == '.' } else it) },
                Modifier.weight(1f).onFocusChanged { focused = it.isFocused }.semantics { contentDescription = label },
                textStyle = style, cursorBrush = SolidColor(C.Glacier), singleLine = lines == 1, maxLines = lines,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text,
                    imeAction = if (lines == 1) ImeAction.Done else ImeAction.Default,
                ),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                decorationBox = { inner -> Box { if (value.isEmpty() && hint.isNotEmpty()) Txt(hint, style, color = C.Mute.copy(alpha = 0.4f), maxLines = 1); inner() } },
            )
            if (suffix.isNotBlank()) Txt(suffix, T.Value, color = C.Gold)
        }
    }
}

fun String.number(): Double? = replace(',', '.').replace("\u202F", "").replace(" ", "").toDoubleOrNull()

/** Interrupteur : la même goutte que dans la barre, en plus petit. */
@Composable
fun Toggle(on: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val haptics = LocalHaptics.current
    val x = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) { x.animateTo(if (on) 1f else 0f, spring(0.58f, 420f)) }
    Box(
        Modifier.size(58.dp, 48.dp).pointerInput(on) { detectTapGestures { haptics.select(); onChange(!on) } }
            .semantics { role = Role.Switch; contentDescription = label; stateDescription = if (on) "Activé" else "Désactivé"; onClick { onChange(!on); true } }
            .drawBehind {
                val h = 32.dp.toPx()
                val top = (size.height - h) / 2
                val v = x.value
                val r = androidx.compose.ui.geometry.CornerRadius(h / 2)
                drawRoundRect(androidx.compose.ui.graphics.lerp(C.Night, C.Copper, v.coerceIn(0f, 1f)), Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, h), r)
                drawRoundRect(C.Gold.copy(alpha = 0.4f), Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, h), r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                val k = h / 2 - 4.dp.toPx()
                val stretch = 1f + 0.5f * (1f - kotlin.math.abs(v - 0.5f) * 2f).coerceIn(0f, 1f)
                val cx = h / 2 + (size.width - h) * v
                drawOval(
                    Brush.verticalGradient(listOf(C.Glow, androidx.compose.ui.graphics.lerp(C.Rose, C.Gold, v.coerceIn(0f, 1f))), top, top + h),
                    Offset(cx - k * stretch, size.height / 2 - k / kotlin.math.sqrt(stretch)), androidx.compose.ui.geometry.Size(2 * k * stretch, 2 * k / kotlin.math.sqrt(stretch)),
                )
            },
    )
}

/** Ligne de réglage. */
@Composable
fun Line(
    label: String, modifier: Modifier = Modifier, icon: Ic? = null, value: String? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
) {
    val press = rememberPress()
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().squash(press, 0.02f).then(if (onClick != null) Modifier.touch(press, onClick = onClick) else Modifier).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) { Icon(icon, 22.dp, C.Gold); Spacer(Modifier.width(14.dp)) }
            Txt(label, T.Label, Modifier.weight(1f).padding(vertical = 8.dp), maxLines = 2)
            if (value != null) Txt(value, T.Value, Modifier.padding(start = 12.dp), color = C.Soft, maxLines = 1)
            trailing?.invoke()
            if (onClick != null && trailing == null) { Spacer(Modifier.width(8.dp)); Icon(Ic.RIGHT, 16.dp, C.Gold) }
        }
        Hairline(strength = 0.22f)
    }
}

@Composable
fun Buttons(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { content() }
