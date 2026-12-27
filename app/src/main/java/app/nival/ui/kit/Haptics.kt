package app.nival.ui.kit

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Un seul vocabulaire tactile. Selon le moteur : primitives fines, impulsions à amplitude réglée, ou effets système.
 * Jamais de vibration à chaque seconde d'un chronomètre.
 */
class Haptics(context: Context) {
    @Volatile var enabled = true

    private val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
    private val rich = Build.VERSION.SDK_INT >= 31 && v.areAllPrimitivesSupported(Composition.PRIMITIVE_CLICK, Composition.PRIMITIVE_TICK, Composition.PRIMITIVE_LOW_TICK)
    private val amplitude = v.hasAmplitudeControl()
    private var lastNotch = 0L

    private fun play(e: VibrationEffect, alarm: Boolean = false) {
        if (!enabled || !v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 33) v.vibrate(e, VibrationAttributes.createForUsage(if (alarm) VibrationAttributes.USAGE_ALARM else VibrationAttributes.USAGE_TOUCH)) else v.vibrate(e)
    }

    private class Note(val primitive: Int, val scale: Float, val delay: Int = 0)

    private fun make(notes: List<Note>, times: LongArray, amps: IntArray, fallback: Int): VibrationEffect = when {
        rich -> VibrationEffect.startComposition().apply { notes.forEach { addPrimitive(it.primitive, it.scale, it.delay) } }.compose()
        amplitude -> VibrationEffect.createWaveform(times, amps, -1)
        else -> VibrationEffect.createPredefined(fallback)
    }

    fun select() = play(make(listOf(Note(Composition.PRIMITIVE_TICK, .40f)), longArrayOf(0, 8), intArrayOf(0, 70), VibrationEffect.EFFECT_TICK))
    fun tab() = play(make(listOf(Note(Composition.PRIMITIVE_LOW_TICK, .75f)), longArrayOf(0, 12), intArrayOf(0, 70), VibrationEffect.EFFECT_TICK))

    /** Cran de graduation, muet quand les crans défilent trop vite pour être distingués. */
    fun notch() {
        val now = SystemClock.uptimeMillis(); if (now - lastNotch < 40) return
        lastNotch = now
        play(make(listOf(Note(Composition.PRIMITIVE_TICK, .28f)), longArrayOf(0, 6), intArrayOf(0, 55), VibrationEffect.EFFECT_TICK))
    }

    fun ripple() = play(make(listOf(Note(Composition.PRIMITIVE_LOW_TICK, .6f), Note(Composition.PRIMITIVE_LOW_TICK, .25f, 70)), longArrayOf(0, 10, 60, 8), intArrayOf(0, 70, 0, 35), VibrationEffect.EFFECT_TICK))
    fun water() = play(make(listOf(Note(Composition.PRIMITIVE_LOW_TICK, .5f), Note(Composition.PRIMITIVE_LOW_TICK, .9f, 90)), longArrayOf(0, 10, 80, 18), intArrayOf(0, 45, 0, 95), VibrationEffect.EFFECT_CLICK))
    fun confirm() = play(make(listOf(Note(Composition.PRIMITIVE_CLICK, .8f)), longArrayOf(0, 24), intArrayOf(0, 190), VibrationEffect.EFFECT_CLICK))
    fun start() = play(make(listOf(Note(Composition.PRIMITIVE_CLICK, .7f), Note(Composition.PRIMITIVE_CLICK, 1f, 110)), longArrayOf(0, 20, 95, 32), intArrayOf(0, 150, 0, 240), VibrationEffect.EFFECT_DOUBLE_CLICK))
    fun error() = play(make(listOf(Note(Composition.PRIMITIVE_TICK, .8f), Note(Composition.PRIMITIVE_TICK, .8f, 60), Note(Composition.PRIMITIVE_LOW_TICK, 1f, 60)), longArrayOf(0, 12, 55, 12, 55, 28), intArrayOf(0, 140, 0, 140, 0, 90), VibrationEffect.EFFECT_DOUBLE_CLICK))

    /** Appui prolongé : [f] de 0 à 1, de plus en plus présent. */
    fun charge(f: Float) = play(make(listOf(Note(if (f < .6f) Composition.PRIMITIVE_LOW_TICK else Composition.PRIMITIVE_TICK, (.15f + .8f * f).coerceIn(0f, 1f))), longArrayOf(0, 10 + (12 * f).toLong()), intArrayOf(0, (35 + 150 * f).toInt()), VibrationEffect.EFFECT_TICK))

    /** Fin de repos : trois temps, reconnaissable dans une poche. */
    fun restOver() = play(if (amplitude) VibrationEffect.createWaveform(longArrayOf(0, 180, 110, 180, 110, 420), intArrayOf(0, 190, 0, 190, 0, 255), -1) else VibrationEffect.createWaveform(longArrayOf(0, 180, 110, 180, 110, 420), -1), alarm = true)
    fun phase(effort: Boolean) = play(if (effort) VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 260), -1) else VibrationEffect.createOneShot(320, VibrationEffect.DEFAULT_AMPLITUDE), alarm = true)
}
