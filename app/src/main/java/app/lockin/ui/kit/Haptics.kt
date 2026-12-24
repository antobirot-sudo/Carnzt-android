package app.lockin.ui.kit

import android.content.Context
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_LOW_TICK
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.Vibrator
import android.os.VibratorManager
import app.lockin.data.HapticLevel

/**
 * Vocabulaire tactile unique de l'application. Selon le moteur du téléphone : primitives fines, sinon impulsions
 * à amplitude réglée, sinon effets système. L'attribut USAGE_TOUCH laisse Android appliquer les réglages de vibration.
 */
class Haptics(context: Context) {
    var level: HapticLevel = HapticLevel.SOFT

    private val v: Vibrator = context.getSystemService(VibratorManager::class.java).defaultVibrator
    private val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
    private val rich = v.areAllPrimitivesSupported(PRIMITIVE_CLICK, PRIMITIVE_TICK, PRIMITIVE_LOW_TICK, PRIMITIVE_QUICK_RISE)
    private val amplitude = v.hasAmplitudeControl()
    private var lastNotch = 0L

    private val gain get() = if (level == HapticLevel.CRISP) 1f else 0.55f

    private fun play(effect: VibrationEffect) {
        if (level != HapticLevel.OFF && v.hasVibrator()) v.vibrate(effect, attrs)
    }

    private fun compose(vararg notes: Triple<Int, Float, Int>): VibrationEffect {
        val c = VibrationEffect.startComposition()
        notes.forEach { (p, s, delay) -> c.addPrimitive(p, (s * gain).coerceIn(0.05f, 1f), delay) }
        return c.compose()
    }

    private fun wave(times: LongArray, amps: IntArray, fallback: Int): VibrationEffect =
        if (amplitude) VibrationEffect.createWaveform(times, IntArray(amps.size) { (amps[it] * gain).toInt().coerceIn(0, 255) }, -1)
        else VibrationEffect.createPredefined(fallback)

    /** Sélection simple. */
    fun select() = play(if (rich) compose(Triple(PRIMITIVE_TICK, 0.6f, 0)) else wave(longArrayOf(0, 8), intArrayOf(0, 110), VibrationEffect.EFFECT_TICK))

    /** Changement d'onglet : plus rond. */
    fun tab() = play(if (rich) compose(Triple(PRIMITIVE_LOW_TICK, 0.9f, 0)) else wave(longArrayOf(0, 12), intArrayOf(0, 90), VibrationEffect.EFFECT_TICK))

    /** Cran de molette. Muet quand les crans défilent trop vite. */
    fun notch() {
        val now = SystemClock.uptimeMillis()
        if (now - lastNotch < 45) return
        lastNotch = now
        play(if (rich) compose(Triple(PRIMITIVE_TICK, 0.45f, 0)) else wave(longArrayOf(0, 5), intArrayOf(0, 90), VibrationEffect.EFFECT_TICK))
    }

    /** Onde du second appui. */
    fun ripple() = play(
        if (rich) compose(Triple(PRIMITIVE_LOW_TICK, 0.8f, 0), Triple(PRIMITIVE_LOW_TICK, 0.45f, 70), Triple(PRIMITIVE_LOW_TICK, 0.2f, 80))
        else wave(longArrayOf(0, 10, 60, 8), intArrayOf(0, 100, 0, 50), VibrationEffect.EFFECT_TICK),
    )

    /** Retour à maintenant : deux impulsions. */
    fun now() = play(
        if (rich) compose(Triple(PRIMITIVE_CLICK, 0.6f, 0), Triple(PRIMITIVE_CLICK, 0.6f, 110))
        else wave(longArrayOf(0, 12, 100, 12), intArrayOf(0, 150, 0, 150), VibrationEffect.EFFECT_DOUBLE_CLICK),
    )

    /** Mi-course de l'appui prolongé. */
    fun half() = play(if (rich) compose(Triple(PRIMITIVE_TICK, 0.5f, 0)) else wave(longArrayOf(0, 8), intArrayOf(0, 100), VibrationEffect.EFFECT_TICK))

    /** Confirmation nette. */
    fun confirm() = play(if (rich) compose(Triple(PRIMITIVE_CLICK, 1f, 0)) else wave(longArrayOf(0, 26), intArrayOf(0, 230), VibrationEffect.EFFECT_CLICK))

    /** Défi terminé : une montée puis deux frappes. */
    fun victory() = play(
        if (rich) compose(Triple(PRIMITIVE_QUICK_RISE, 0.8f, 0), Triple(PRIMITIVE_CLICK, 1f, 40), Triple(PRIMITIVE_CLICK, 0.6f, 130))
        else wave(longArrayOf(0, 30, 50, 24, 90, 60), intArrayOf(0, 90, 0, 170, 0, 240), VibrationEffect.EFFECT_HEAVY_CLICK),
    )

    /** Progression : crans de plus en plus forts, le temps que la lumière monte. */
    fun climb() = play(
        if (rich) compose(
            Triple(PRIMITIVE_LOW_TICK, 0.25f, 0), Triple(PRIMITIVE_LOW_TICK, 0.4f, 150), Triple(PRIMITIVE_LOW_TICK, 0.6f, 140),
            Triple(PRIMITIVE_TICK, 0.8f, 130), Triple(PRIMITIVE_CLICK, 1f, 120),
        ) else wave(longArrayOf(0, 8, 150, 10, 140, 12, 130, 14, 120, 26), intArrayOf(0, 40, 0, 70, 0, 110, 0, 160, 0, 230), VibrationEffect.EFFECT_CLICK),
    )

    /** Montée d'un lancement : [f] va de 0 à 1. */
    fun charge(f: Float) {
        val s = 0.12f + 0.88f * f * f
        play(if (rich) compose(Triple(if (f < 0.55f) PRIMITIVE_LOW_TICK else PRIMITIVE_TICK, s, 0)) else wave(longArrayOf(0, 10 + (14 * f).toLong()), intArrayOf(0, (40 + 190 * f).toInt()), VibrationEffect.EFFECT_TICK))
    }

    /** BAM : le coup le plus fort de l'application, réservé au départ d'une activité. */
    fun bam() = play(
        if (rich && v.areAllPrimitivesSupported(PRIMITIVE_THUD)) {
            val c = VibrationEffect.startComposition()
            val g = if (level == HapticLevel.CRISP) 1f else 0.8f
            c.addPrimitive(PRIMITIVE_CLICK, g); c.addPrimitive(PRIMITIVE_THUD, g, 10); c.addPrimitive(PRIMITIVE_THUD, g * 0.45f, 90); c.compose()
        } else if (amplitude) VibrationEffect.createWaveform(longArrayOf(0, 75, 45, 130), intArrayOf(0, if (level == HapticLevel.CRISP) 255 else 215, 0, if (level == HapticLevel.CRISP) 130 else 90), -1)
        else VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK),
    )
}
