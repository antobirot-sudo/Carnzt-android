package app.lockin.ui.kit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.lockin.R
import app.lockin.data.Photos
import app.lockin.data.Seeds
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalPhotos
import app.lockin.ui.theme.LocalReduce
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun Photo(ref: String?, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, alignment: Alignment = Alignment.Center, dim: Float = 0f, onRatio: ((Float) -> Unit)? = null) {
    val photos = LocalPhotos.current
    val context = LocalContext.current
    val request = remember(ref) { ImageRequest.Builder(context).data(photos.model(ref)).crossfade(180).build() }
    AsyncImage(
        request, null, modifier, contentScale = scale, alignment = alignment,
        colorFilter = if (dim > 0f) ColorFilter.tint(Color.Black.copy(alpha = dim), BlendMode.SrcAtop) else null,
        onSuccess = { s -> onRatio?.invoke(s.painter.intrinsicSize.let { it.width / it.height }) },
    )
}

/** Grain photographique : une petite tuile claire et sombre, en simple transparence (aucune relecture de l'image par le GPU). */
@Composable
fun Modifier.grain(strength: Float = 0.10f): Modifier {
    val tile = ImageBitmap.imageResource(R.drawable.tx_grain)
    val brush = remember(tile) { ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)) }
    return drawBehind { drawRect(brush, alpha = strength) }
}

/**
 * Temps de dérive de la brume, en secondes. Elle se déplace à l'arrivée sur l'écran et quand [wake] change, puis
 * ralentit et s'arrête : aucune animation permanente.
 */
@Composable
fun rememberDrift(wake: Any? = Unit, seconds: Float = 16f): MutableFloatState {
    val drift = rememberSaveable { mutableFloatStateOf(0f) }
    if (!LocalReduce.current) LaunchedEffect(wake) {
        var last = withFrameNanos { it }
        var life = seconds
        while (life > 0f) withFrameNanos { t ->
            val dt = ((t - last) / 1e9f).coerceAtMost(0.05f)
            last = t
            life -= dt
            drift.floatValue += dt * (life / 5f).coerceIn(0f, 1f)
        }
    }
    return drift
}

/** Une nappe de brume : texture raccordable, deux profondeurs, vitesses différentes. */
@Composable
fun Mist(drift: () -> Float, modifier: Modifier = Modifier, color: Color = Color(0xFFD9A79C), density: Float = 0.5f, speed: Float = 1f) {
    val tile = ImageBitmap.imageResource(R.drawable.tx_mist)
    Box(modifier.drawWithCache {
        val s = size.height * 1.15f / tile.height
        val shader = ImageShader(tile, TileMode.Repeated, TileMode.Clamp)
        val matrix = android.graphics.Matrix()
        val brush = ShaderBrush(shader)
        val filter = ColorFilter.tint(color)
        onDrawBehind {
            val shift = drift() * 9.dp.toPx() * speed
            matrix.setScale(s * 1.5f, s)
            matrix.postTranslate(-shift, -size.height * 0.06f)
            shader.setLocalMatrix(matrix)
            drawRect(brush, alpha = density, colorFilter = filter)
        }
    })
}

/** Dégradé de fondu entre la photo et la nuit, sans bande visible. */
fun Modifier.melt(from: Float, to: Float = 1f, color: Color = C.Night) = drawBehind {
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent, from to Color.Transparent,
            from + (to - from) * 0.35f to color.copy(alpha = 0.35f), from + (to - from) * 0.68f to color.copy(alpha = 0.80f), to to color,
        ),
    )
}

/** Chiffres qui roulent un par un. */
@Composable
fun Rolling(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = style.color, up: Boolean = true) {
    if (LocalReduce.current) { Txt(text, style, modifier, color); return }
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = text }, horizontalArrangement = Arrangement.Center) {
        text.forEachIndexed { i, c ->
            AnimatedContent(
                c, transitionSpec = {
                    val d = if (up) 1 else -1
                    (slideInVertically(spring(0.8f, 380f)) { (it * 0.42f * d).toInt() } + fadeIn(spring(1f, 500f)))
                        .togetherWith(slideOutVertically(spring(1f, 500f)) { (-it * 0.42f * d).toInt() } + fadeOut(spring(1f, 900f)))
                },
                label = "chiffre$i", modifier = Modifier.silent(),
            ) { Txt(it.toString(), style, color = color) }
        }
    }
}

/** Prend une photo ou en choisit une, la copie dans l'app et rend sa référence. */
@Composable
fun rememberPhotoSource(onPhoto: (Photos.Stored) -> Unit): PhotoSource {
    val context = LocalContext.current
    val photos = LocalPhotos.current
    val scope = rememberCoroutineScope()
    val result by rememberUpdatedState(onPhoto)
    val shot = remember { File(context.cacheDir, "camera").apply { mkdirs() }.let { File(it, "shot.jpg") } }
    val uri = remember { FileProvider.getUriForFile(context, "app.lockin.files", shot) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) scope.launch { photos.import(u)?.let(result) }
    }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) scope.launch { photos.import(uri)?.let(result); shot.delete() }
    }
    return remember {
        PhotoSource(
            pick = { runCatching { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } },
            take = { runCatching { take.launch(uri) } },
        )
    }
}

class PhotoSource(val pick: () -> Unit, val take: () -> Unit)

/** Choix d'une ambiance : photos intégrées, ou la tienne. */
@Composable
fun PhotoRow(selected: String?, modifier: Modifier = Modifier, height: Dp = 92.dp, small: Boolean = false, onSelect: (String) -> Unit) {
    val source = rememberPhotoSource { onSelect(it.ref) }
    var own by remember { mutableStateOf(selected?.takeIf { it.startsWith("file:") }) }
    LaunchedEffect(selected) { if (selected?.startsWith("file:") == true) own = selected }
    LazyRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        item {
            val press = rememberPress()
            Centered(Modifier.size(height * 0.78f, height).squash(press).glass(18.dp).touch(press, label = "Choisir une photo") { source.pick() }.describe("Choisir une de mes photos")) {
                Icon(Ic.PLUS, 24.dp, C.Glow)
            }
        }
        items(listOfNotNull(own) + ((if (small) Seeds.vignettes else emptyList()) + Seeds.ambiances).map { "asset:$it" }, key = { it }) { ref ->
            val press = rememberPress()
            val on = ref == selected
            Box(Modifier.squash(press).size(height * 0.78f, height).clip(RoundedCornerShape(18.dp)).touch(press) { onSelect(ref) }.selectedState(on).describe("Photo d'ambiance")) {
                Photo(ref, Modifier.fillMaxSize(), dim = if (on) 0f else 0.28f)
                if (on) Box(Modifier.fillMaxSize().glass(18.dp, 0.5f, 0f, 1.6f)) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(7.dp).drawBehind { drawCircle(C.Glacier) })
                }
            }
        }
    }
}

/** Fond fixe d'un écran : photo, brume, fondu, grain. [scroll] déplace les plans à des vitesses différentes. */
@Composable
fun Backdrop(
    photo: String?, height: Dp, modifier: Modifier = Modifier, drift: () -> Float = { 0f }, scroll: () -> Float = { 0f }, mist: Float = 0.42f, meltFrom: Float = 0.45f, dim: Float = 0f,
) {
    val zoom = remember { Animatable(1.07f) }
    val reduce = LocalReduce.current
    LaunchedEffect(photo) { if (reduce) zoom.snapTo(1f) else { zoom.snapTo(1.07f); zoom.animateTo(1f, spring(1f, 22f)) } }
    Box(modifier.fillMaxWidth().height(height).clipToBounds()) {
        Photo(photo, Modifier.fillMaxSize().graphicsLayer {
            translationY = scroll() * 0.42f
            scaleX = zoom.value; scaleY = zoom.value
        }, dim = dim)
        if (mist > 0f) {
            Mist(drift, Modifier.fillMaxSize().graphicsLayer { translationY = scroll() * 0.26f }, density = mist, speed = 1f)
        }
        Spacer(Modifier.fillMaxSize().melt(meltFrom, 0.95f))
    }
}

@Composable
fun StillImage(id: Int, modifier: Modifier) = Image(androidx.compose.ui.res.painterResource(id), null, modifier)

