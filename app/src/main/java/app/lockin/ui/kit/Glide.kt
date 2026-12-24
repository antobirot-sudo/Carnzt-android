package app.lockin.ui.kit

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Une valeur que le doigt déplace directement et que l'élan prolonge. Le glissement écrit tout de suite, sans passer
 * par une coroutine : aucun déplacement en attente ne peut annuler le calage qui suit le relâchement.
 */
@Stable
class Glide(start: Float) {
    var value by mutableFloatStateOf(start)
        private set
    private var job: Job? = null

    fun drag(delta: Float, min: Float, max: Float) {
        job?.cancel()
        value = (value + delta).coerceIn(min, max)
    }

    fun settle(scope: CoroutineScope, to: Float, spec: AnimationSpec<Float>, velocity: Float = 0f) {
        job?.cancel()
        job = scope.launch { Animatable(value).animateTo(to, spec, velocity) { this@Glide.value = value } }
    }
}

/** Où finit un élan : l'arrivée est connue d'avance, un seul mouvement y mène donc sans à-coup. */
fun landing(from: Float, velocity: Float, reach: Float, last: Int): Float =
    Math.round((from + velocity * reach).coerceIn(0f, last.toFloat())).toFloat()
