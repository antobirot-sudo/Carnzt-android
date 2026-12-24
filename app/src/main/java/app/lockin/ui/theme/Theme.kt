package app.lockin.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.lockin.R
import app.lockin.data.Photos
import app.lockin.ui.kit.Haptics

/** Bordeaux profond, or rosé, ivoire, et le glacier en ponctuation. */
object C {
    val Night = Color(0xFF1A060C)
    val Deep = Color(0xFF240A12)
    val Wine = Color(0xFF38111C)
    val Plum = Color(0xFF52202D)
    val Rose = Color(0xFFC08A7D)
    val Gold = Color(0xFFE3AE92)
    val Glow = Color(0xFFFFDCC2)
    val Copper = Color(0xFF8A4F3F)
    val Ivory = Color(0xFFF6EADC)
    val Soft = Color(0xCCF0DDD0)
    val Mute = Color(0x99E8CFC4)
    val Faint = Color(0x40E8C3B2)
    val Glacier = Color(0xFFBDEFF3)
    val Ink = Color(0xFF2A0D12)
}

private val serif = FontFamily(Font(R.font.serif_light, FontWeight.Light), Font(R.font.serif_regular, FontWeight.Normal))
private val sans = FontFamily(
    Font(R.font.sans_regular, FontWeight.Normal), Font(R.font.sans_medium, FontWeight.Medium),
    Font(R.font.sans_semibold, FontWeight.SemiBold), Font(R.font.sans_bold, FontWeight.Bold),
)
private val digits = FontFamily(Font(R.font.digits_thin, FontWeight.Thin), Font(R.font.digits_light, FontWeight.ExtraLight))

/**
 * Deux voix : une italique de titrage (Newsreader Display, celle que montrent les planches) et Manrope pour tout ce qui
 * se lit ou se touche. Les minuteurs ont leur propre graisse 100, à chasse fixe.
 */
object T {
    private val plain = PlatformTextStyle(includeFontPadding = false)
    private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
    private fun s(size: Float, line: Float, weight: FontWeight, spacing: Float = 0f) = TextStyle(
        fontFamily = serif, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em,
        platformStyle = plain, lineHeightStyle = trim, color = C.Ivory,
    )
    private fun m(size: Float, line: Float, weight: FontWeight, spacing: Float = 0f) = TextStyle(
        fontFamily = sans, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing.em,
        platformStyle = plain, lineHeightStyle = trim, color = C.Ivory, fontFeatureSettings = "tnum",
    )

    val Hero = s(50f, 54f, FontWeight.Light, -0.02f)
    val Title = s(40f, 44f, FontWeight.Light, -0.015f)
    val Heading = s(31f, 36f, FontWeight.Light, -0.01f)
    val Sub = s(23f, 28f, FontWeight.Normal, -0.005f)
    val Value = s(18f, 24f, FontWeight.Normal)
    val Quote = s(20f, 29f, FontWeight.Normal)

    val Body = m(15f, 22f, FontWeight.Normal)
    val Label = m(16f, 22f, FontWeight.Medium)
    val Button = m(17f, 22f, FontWeight.SemiBold)
    val Small = m(13f, 18f, FontWeight.Medium)
    val Tiny = m(11.5f, 15f, FontWeight.Medium)
    val Caps = m(12f, 16f, FontWeight.SemiBold, 0.2f)

    val Clock = TextStyle(
        fontFamily = digits, fontWeight = FontWeight.Thin, fontSize = 82.sp, lineHeight = 90.sp, letterSpacing = (-0.03).em,
        platformStyle = plain, color = C.Ivory, fontFeatureSettings = "tnum",
    )
    val Digits = Clock.copy(fontWeight = FontWeight.ExtraLight, fontSize = 34.sp, lineHeight = 40.sp)
}

val LocalHaptics = staticCompositionLocalOf<Haptics> { error("haptique absente") }
val LocalPhotos = staticCompositionLocalOf<Photos> { error("photos absentes") }
val LocalReduce = compositionLocalOf { false }
