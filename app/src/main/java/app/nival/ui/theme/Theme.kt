package app.nival.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.nival.R
import app.nival.ui.kit.Haptics

object C {
    val Deep = Color(0xFF650C29)
    val Bordeaux = Color(0xFF810E32)
    val Ruby = Color(0xFFA42649)
    val Glacier = Color(0xFFC8DDEF)
    val Mist = Color(0xFFE4ECF6)
    val Ivory = Color(0xFFFAF7F4)
    val Rose = Color(0xFFEAC9CA)
    val Ink = Color(0xFF161925)
    val Plum = Color(0xFF291326)
    val NightRed = Color(0xFF400F24)
    val Peach = Color(0xFFF5D4C0)
}

/** Teintes d'une scène : claire le jour, sombre la nuit. Les composants lisent ceci, jamais une couleur en dur. */
@Immutable
data class Tone(
    val dark: Boolean,
    val title: Color,
    val text: Color,
    val soft: Color,
    val accent: Color,
    val line: Color,
    val fill: Color,
    val rim: Color,
    val panel: Color,
)

val Light = Tone(false, C.Deep, C.Ink, Color(0xFF3F4660), C.Bordeaux, Color(0x33242A45), Color(0x73F6F8FD), Color(0xD9FFFFFF), Color(0xF2EDF1F9))
val Dark = Tone(true, C.Peach, Color(0xFFF7ECE8), Color(0xFFDCC3C6), Color(0xFFF2B9A6), Color(0x38F5D4C0), Color(0x2EF5D4DE), Color(0x66F5D4C0), Color(0xF52B1226))

private val Serif = FontFamily(Font(R.font.titre, FontWeight.Normal), Font(R.font.titre_fort, FontWeight.Medium))
private val Sans = FontFamily(
    Font(R.font.texte, FontWeight.Normal), Font(R.font.texte_moyen, FontWeight.Medium),
    Font(R.font.texte_fort, FontWeight.SemiBold), Font(R.font.texte_gras, FontWeight.Bold),
)
private val tight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
private fun serif(size: Int, line: Int = size, w: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Serif, fontWeight = w, fontSize = size.sp, lineHeight = (line * 1.08f).sp, letterSpacing = (-0.022).em, fontFeatureSettings = "lnum", platformStyle = PlatformTextStyle(includeFontPadding = false), lineHeightStyle = tight)
private fun sans(size: Double, w: FontWeight = FontWeight.Medium, line: Double = 1.35, space: Double = -0.005) =
    TextStyle(fontFamily = Sans, fontWeight = w, fontSize = size.sp, lineHeight = (size * line).sp, letterSpacing = space.em, platformStyle = PlatformTextStyle(includeFontPadding = false), lineHeightStyle = tight)

object T {
    val Title = serif(50)
    val Huge = serif(84)
    val Big = serif(62)
    val Head = serif(32)
    val Item = serif(25, w = FontWeight.Medium)
    val Num = serif(30, w = FontWeight.Medium).copy(fontFeatureSettings = "tnum,lnum")
    val Brand = sans(17.0, FontWeight.SemiBold, space = 0.42)
    val Action = sans(18.0)
    val Body = sans(16.0)
    val Label = sans(14.5)
    val Small = sans(13.0)
    val Tiny = sans(12.0)
    val Caps = sans(11.5, FontWeight.SemiBold, space = 0.14)
}

/** Réglages de mouvement et de qualité, lus partout. */
@Immutable
data class Motion(val reduced: Boolean = false, val light: Boolean = false) {
    /** Les boucles d'ambiance ne tournent que si elles sont voulues. */
    val ambient get() = !reduced && !light
}

val LocalTone = staticCompositionLocalOf { Light }
val LocalMotion = staticCompositionLocalOf { Motion() }
val LocalHaptics = staticCompositionLocalOf<Haptics> { error("haptique absente") }

@Composable
fun NivalTheme(tone: Tone, motion: Motion, haptics: Haptics, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(
        LocalTone provides tone, LocalMotion provides motion, LocalHaptics provides haptics,
        // Les compositions pleine page restent lisibles jusqu'à 130 %.
        LocalDensity provides Density(d.density, d.fontScale.coerceAtMost(1.3f)),
        content = content,
    )
}
