package app.lockin.ui.kit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.data.Category

/** Jeu d'icônes au trait, dessiné pour l'application sur une grille de 24. */
enum class Ic(internal val d: String, internal val weight: Float = 1.45f) {
    SUN("M16.2 12a4.2 4.2 0 1 1-8.4 0a4.2 4.2 0 1 1 8.4 0M12 2.6v2M12 19.4v2M2.6 12h2M19.4 12h2M5.35 5.35l1.4 1.4M17.25 17.25l1.4 1.4M5.35 18.65l1.4-1.4M17.25 6.75l1.4-1.4"),
    COMPASS("M21 12a9 9 0 1 1-18 0a9 9 0 1 1 18 0M15.9 8.1l-2.2 5.6-5.6 2.2 2.2-5.6zM12 12h.01"),
    FLAG("M5 21.2V3.8M5 4.6c3-1.7 5.4-1.1 7.6 0s4.2 1.3 6.6.2l-1.7 5 1.7 4.4c-2.4 1.1-4.5 1-6.7-.1s-4.500-1.700-7.500 0"),
    IMAGE("M6 4h12a2.600 2.600 0 0 1 2.600 2.600v10.800A2.600 2.600 0 0 1 18 20H6a2.600 2.600 0 0 1-2.600-2.600V6.600A2.600 2.600 0 0 1 6 4M3.800 16.800l4.600-4.900 3.600 3.700 3-3 5.300 5M16.900 8.600a1.300 1.300 0 1 1-2.600 0a1.300 1.300 0 1 1 2.600 0"),
    SCHOOL("M12 4.800L1.900 9.500 12 14.200l10.100-4.700zM5.700 11.500v5c0 1.500 2.800 2.900 6.300 2.900s6.300-1.400 6.300-2.900v-5M22.100 9.500v5"),
    BAG("M5.200 8.200h13.600l1 12.300H4.200zM8.400 10.700V7.200a3.600 3.600 0 0 1 7.200 0v3.500"),
    RUN("M16.700 4.300a1.700 1.700 0 1 1-3.400 0a1.700 1.700 0 1 1 3.400 0M6.800 10.600l3.300-2.900 3.900.8 2.200 3 3.300.9M12.600 8.300l-2 5.200 3.500 2.600.6 5.200M10.300 14l-1.400 3.300-4.700.8"),
    PEOPLE("M11.800 8.300a3.300 3.300 0 1 1-6.600 0a3.300 3.300 0 1 1 6.600 0M2.500 19.500c.2-3.700 2.400-5.900 6-5.900s5.800 2.200 6 5.900M15.200 5.300a3 3 0 0 1 0 5.900M17.300 14c2.500.6 4 2.500 4.200 5.500"),
    SPARK("M12 3.200c.8 5 3 7.400 8.200 8.800-5.200 1.400-7.400 3.800-8.200 8.800-.8-5-3-7.400-8.200-8.800 5.200-1.400 7.400-3.800 8.200-8.800z"),
    TENT("M12 4.500L2.800 20h18.400zM12 11.500L7.300 20M12 11.500L16.700 20M10.600 2.800L12 4.500l1.400-1.700"),
    MOON("M20 14.200A8.300 8.300 0 0 1 9.800 4a8.300 8.300 0 1 0 10.200 10.200z"),
    BOOK("M12 6.300C10 4.900 7.200 4.500 3.500 4.700v13.600c3.700-.2 6.500.2 8.500 1.600 2-1.400 4.800-1.800 8.500-1.600V4.700C16.800 4.500 14 4.900 12 6.300zM12 6.300v13.600"),
    PLAY("M7.500 4.700v14.600L19.200 12z"),
    PAUSE("M9 5.500v13M15 5.500v13", 1.7f),
    STOP("M8 7h8a1 1 0 0 1 1 1v8a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1z"),
    PENCIL("M4.300 19.700l1-4.200L16.200 4.600a2.100 2.100 0 0 1 3 0l.2.200a2.100 2.100 0 0 1 0 3L8.500 18.700zM14.300 6.500l3.200 3.200"),
    PLUS("M12 5.200v13.600M5.200 12h13.600", 1.6f),
    CHECK("M5 12.600l4.700 4.700L19.200 7", 1.8f),
    CLOSE("M6.200 6.200l11.600 11.600M17.800 6.200L6.200 17.800", 1.6f),
    RIGHT("M9.300 5.500l6.200 6.500-6.200 6.500", 1.6f),
    LEFT("M14.700 5.500L8.500 12l6.200 6.500", 1.6f),
    DOWN("M5.500 9.300l6.500 6.200 6.500-6.200", 1.6f),
    CALENDAR("M6 5.200h12a2.400 2.400 0 0 1 2.400 2.400v10A2.400 2.400 0 0 1 18 20H6a2.400 2.400 0 0 1-2.400-2.400v-10A2.400 2.400 0 0 1 6 5.200M3.600 10h16.800M8.200 3.200v4M15.800 3.200v4"),
    CLOCK("M20.800 12a8.800 8.800 0 1 1-17.600 0a8.800 8.800 0 1 1 17.600 0M12 7v5.300l3.500 2"),
    HISTORY("M3.600 12a8.400 8.400 0 1 0 2.700-6.200L3.600 8.200M3.600 4v4.200h4.200M12 7.600v4.700l3.200 1.900"),
    BACK("M4.200 11.500a8 8 0 1 1 1 5.500M4.200 5.800v5.700h5.700"),
    CAMERA("M4.500 7.500h3L9.100 5h5.800l1.600 2.500h3a1.900 1.900 0 0 1 1.900 1.900v8a1.900 1.900 0 0 1-1.900 1.900h-15a1.900 1.900 0 0 1-1.900-1.900v-8a1.900 1.900 0 0 1 1.900-1.900M15.600 13a3.600 3.600 0 1 1-7.200 0a3.600 3.600 0 1 1 7.200 0"),
    TRASH("M4.500 6.800h15M9.500 6.500V4.300h5v2.200M6.500 7l.9 13h9.200l.9-13M10.200 10.800v5.500M13.800 10.800v5.500"),
    TUNE("M4 7.500h8.500M17.500 7.500H20M4 16.500h2.500M11.500 16.500H20M17.500 7.500a2.500 2.500 0 1 1-5 0a2.500 2.500 0 1 1 5 0M11.500 16.500a2.500 2.500 0 1 1-5 0a2.500 2.500 0 1 1 5 0"),
    SWAP("M4 8.500h14.500M15 5l3.500 3.500L15 12M20 15.500H5.500M9 12l-3.500 3.500L9 19"),
    LATER("M4.500 6.500l6 5.500-6 5.500zM12.500 6.500l6 5.500-6 5.500zM20.500 6.500v11"),
    BELL("M6 16.500V11a6 6 0 0 1 12 0v5.500l1.700 1.700H4.300zM10 20.700c1 .9 3 .9 4 0"),
    VIBRATE("M8.500 4.500h7v15h-7zM4.800 8.500v7M2.200 10.200v3.600M19.200 8.500v7M21.800 10.200v3.600"),
    EXPAND("M9 4H4v5M15 4h5v5M9 20H4v-5M15 20h5v-5"),
    SHARE("M12 15.500V3.800M7.700 8L12 3.800 16.300 8M4.500 14.500v4.200a1.500 1.500 0 0 0 1.500 1.500h12a1.500 1.500 0 0 0 1.500-1.500v-4.200"),
    RESTORE("M12 3.800v11.700M7.700 11.300l4.300 4.200 4.300-4.200M4.500 14.500v4.200a1.500 1.500 0 0 0 1.500 1.500h12a1.500 1.500 0 0 0 1.500-1.500v-4.200"),
    HEART("M12 20C5.500 15.600 3 12.500 3 9a4.600 4.600 0 0 1 9-1.600A4.600 4.600 0 0 1 21 9c0 3.500-2.500 6.600-9 11z"),
    GRID("M4 4h6.500v6.500H4zM13.500 4H20v6.500h-6.500zM4 13.500h6.500V20H4zM13.500 13.500H20V20h-6.500z"),
}

fun Category.icon() = when (this) {
    Category.ECOLE -> Ic.SCHOOL
    Category.BOUTIQUE -> Ic.BAG
    Category.SPORT -> Ic.RUN
    Category.PERSO -> Ic.SPARK
    Category.AMIS -> Ic.PEOPLE
    Category.SCOUT -> Ic.TENT
    Category.REPOS -> Ic.MOON
    Category.COURS -> Ic.BOOK
}

@Composable
fun Icon(icon: Ic, size: Dp = 24.dp, color: Color, modifier: Modifier = Modifier) {
    val path = remember(icon) { PathParser().parsePathString(icon.d).toPath() }
    Canvas(modifier.size(size)) {
        val k = this.size.width / 24f
        scale(k, k, androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, color, style = Stroke(icon.weight, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

fun Modifier.describe(text: String) = semantics { contentDescription = text }
fun Modifier.selectedState(value: Boolean) = semantics { selected = value }
fun Modifier.silent() = clearAndSetSemantics { }
