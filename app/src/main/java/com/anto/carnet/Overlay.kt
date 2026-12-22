package com.anto.carnet

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.PathInterpolator
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Capsule flottante, facultative : visible hors de Carnet tant qu'un compteur est en marche. */
object Overlay {
    private fun p(c: Context) = c.getSharedPreferences("overlay", Context.MODE_PRIVATE)
    fun enabled(c: Context) = p(c).getBoolean("on", false)
    fun setEnabled(c: Context, on: Boolean) { p(c).edit().putBoolean("on", on).apply(); if (!on) stop(c) }
    fun pos(c: Context) = p(c).getInt("x", -1) to p(c).getInt("y", -1)
    fun savePos(c: Context, x: Int, y: Int) = p(c).edit().putInt("x", x).putInt("y", y).apply()

    /** Appelé quand Carnet passe à l'arrière-plan. */
    fun leave(c: Context) {
        if (!enabled(c) || !Settings.canDrawOverlays(c) || !(Timer.running || Chrono.running)) return
        wanted = true
        h.postDelayed({ if (wanted) try { ContextCompat.startForegroundService(c.applicationContext, Intent(c.applicationContext, OverlayService::class.java)) } catch (_: Exception) {} }, 250)
    }
    /** vrai entre le départ de Carnet et son retour : un service demandé puis inutile s'arrête de lui-même */
    var wanted = false
    private val h = Handler(Looper.getMainLooper())
    fun stop(c: Context) { wanted = false; OverlayService.live?.stopSelf() }
    fun changed() { OverlayService.live?.changed() }
}

class OverlayService : Service() {
    companion object { var live: OverlayService? = null; const val HIDE = "hide"; const val PAUSE = "pause" }
    private var view: CapsuleView? = null
    private val wm by lazy { getSystemService(Context.WINDOW_SERVICE) as WindowManager }
    private lateinit var lp: WindowManager.LayoutParams
    private val h = Handler(Looper.getMainLooper())

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Store.ensure(this); Timer.load(this); Chrono.load(this)
        live = this
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("live", "Compteurs en cours", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        val n = note()
        if (Build.VERSION.SDK_INT >= 34) startForeground(44, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(44, n)
        show()
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            HIDE -> hideCapsule()
            PAUSE -> { if (Timer.active) { if (Timer.running) Timer.pause(this) else Timer.resume(this) } else if (Chrono.running) Chrono.pause(this) else Chrono.start(this) }
        }
        if (!Overlay.wanted || !Timer.active && !Chrono.active) stopSelf()
        return START_NOT_STICKY
    }

    /** Notification permanente : le temps y est compté par Android lui-même. */
    private fun note(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        fun act(a: String, r: Int) = PendingIntent.getService(this, r, Intent(this, OverlayService::class.java).setAction(a), PendingIntent.FLAG_IMMUTABLE)
        val t = Timer.active; val run = if (t) Timer.running else Chrono.running
        val b = NotificationCompat.Builder(this, "live").setSmallIcon(R.drawable.ic_stat).setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setContentTitle(if (t && Chrono.active) "Minuteur et chronomètre" else if (t) "Minuteur" else "Chronomètre")
            .setContentText(if (run) "En cours" else "En pause").setContentIntent(open).setColor(0xFFC8502C.toInt())
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, if (run) "Pause" else "Reprendre", act(PAUSE, 1))
        if (view != null) b.addAction(0, "Masquer la capsule", act(HIDE, 2))
        if (run) b.setUsesChronometer(true).setShowWhen(true).setWhen(if (t) Timer.endAt else System.currentTimeMillis() - Chrono.elapsed()).setChronometerCountDown(t) else b.setShowWhen(false)
        return b.build()
    }

    fun changed() = h.post {
        if (!Timer.active && !Chrono.active) { view?.leave { stopSelf() } ?: stopSelf(); return@post }
        getSystemService(NotificationManager::class.java).notify(44, note())
        view?.refresh()
    }

    private fun show() {
        if (view != null || !Settings.canDrawOverlays(this)) return
        val v = CapsuleView(this)
        lp = WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT)
        lp.gravity = Gravity.TOP or Gravity.LEFT
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        v.place(lp)
        try { wm.addView(v, lp); view = v; getSystemService(NotificationManager::class.java).notify(44, note()) } catch (_: Exception) {}
    }

    fun update() { view?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} } }

    fun hideCapsule() { view?.let { v -> v.leave { try { wm.removeView(v) } catch (_: Exception) {}; view = null; getSystemService(NotificationManager::class.java).notify(44, note()) } } }

    override fun onDestroy() { view?.let { try { wm.removeView(it) } catch (_: Exception) {} }; view = null; live = null; super.onDestroy() }
}

/**
 * Dessinée d'un bloc sur un seul Canvas : la même forme passe de la pastille au bord, à la capsule, puis au panneau.
 * La fenêtre n'est jamais plus grande que ce qui est visible au repos, pour ne pas voler de touches aux autres applis.
 */
@SuppressLint("ViewConstructor")
class CapsuleView(private val s: OverlayService) : View(s) {
    private enum class M { DOCK, MINI, OPEN }
    private val dp = resources.displayMetrics.density
    private fun d(x: Float) = x * dp
    private val num: Typeface = runCatching { ResourcesCompat.getFont(s, R.font.fraunces) }.getOrNull() ?: Typeface.SERIF
    private val txt: Typeface = runCatching { ResourcesCompat.getFont(s, R.font.dmsans) }.getOrNull() ?: Typeface.SANS_SERIF
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pn = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = num; fontVariationSettings = "'wght' 500, 'opsz' 60" }
    private val pt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = txt; fontVariationSettings = "'wght' 600"; textAlign = Paint.Align.CENTER }
    private val rf = RectF()
    private val path = Path()
    private val h = Handler(Looper.getMainLooper())
    private lateinit var lp: WindowManager.LayoutParams
    private var mode = M.MINI
    private var cx = 0f; private var cy = 0f          // ancre : bord collé + haut
    private var w = 0f; private var ht = 0f           // géométrie visible
    private var scale = 0f; private var open = 0f; private var dock = 0f
    private var left = false
    private var an: ValueAnimator? = null
    private val hits = ArrayList<Pair<RectF, () -> Unit>>()
    private val amber = 0xFFF2A93B.toInt(); private val ivory = 0xFFF4EFE7.toInt(); private val night = 0xF5100D0A.toInt()
    private val sw get() = resources.displayMetrics.widthPixels.toFloat()

    private val tick = object : Runnable { override fun run() {
        if (Timer.running && Timer.remaining() <= 0) { s.changed() }
        val on = (s.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive
        if (on) refresh()
        if (Timer.running || Chrono.running) h.postDelayed(this, if (on) 250 else 3000)
    } }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); h.post(tick); val (tw, th) = goal(); w = tw; ht = th; anim(420, 0f, 1f) { scale = it } }
    override fun onDetachedFromWindow() { h.removeCallbacksAndMessages(null); an?.cancel(); super.onDetachedFromWindow() }

    fun place(l: WindowManager.LayoutParams) {
        lp = l
        val (x, y) = Overlay.pos(s)
        left = x == 0; cy = if (y >= 0) y.toFloat() else d(44f)
        cx = if (x > 0) x.toFloat() else -1f
        val (tw, th) = goal(); w = tw; ht = th
        if (cx < 0) cx = if (left) d(8f) else sw - tw - d(8f)
        fit()
    }

    private fun timeW(t: String, size: Float): Float { pn.textSize = d(size); val dw = pn.measureText("0"); var x = 0f; for (c in t) x += if (c.isDigit()) dw else pn.measureText(c.toString()); return x }
    private fun tText() = Timer.fmt(Timer.remaining())
    private fun cText() = Chrono.fmt(Chrono.elapsed())
    private fun goal(): Pair<Float, Float> = when (mode) {
        M.DOCK -> d(34f) to d(46f)
        M.OPEN -> min(d(276f), sw - d(24f)) to d(16f + (if (Timer.active) 52f else 0f) + (if (Chrono.active) 52f else 0f) + 54f)
        M.MINI -> { var x = d(22f); if (Timer.active) x += d(22f) + timeW(tText(), 14.5f); if (Chrono.active) x += d(22f) + timeW(cText(), 14.5f); if (Timer.active && Chrono.active) x += d(17f); x to d(34f) }
    }

    fun refresh() {
        h.removeCallbacks(tick); if (Timer.running || Chrono.running) h.postDelayed(tick, 250)
        if (an?.isRunning != true && drag == 0) { val (tw, th) = goal(); if (abs(tw - w) > 1f || abs(th - ht) > 1f) morph(mode) }
        invalidate()
    }

    private fun anim(ms: Long, a: Float, b: Float, end: () -> Unit = {}, f: (Float) -> Unit) = ValueAnimator.ofFloat(a, b).apply {
        duration = ms; interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
        addUpdateListener { f(it.animatedValue as Float); invalidate() }
        addListener(object : android.animation.AnimatorListenerAdapter() { var off = false
            override fun onAnimationCancel(x: android.animation.Animator) { off = true }
            override fun onAnimationEnd(x: android.animation.Animator) { if (!off) end() } })
        start()
    }

    private fun morph(m: M) {
        val right = !left && cx + w > sw / 2
        val w0 = w; val h0 = ht; val o0 = open; val d0 = dock; val x0 = cx; val y0 = cy
        mode = m
        val (w1, h1) = goal()
        val x1 = when { m == M.DOCK -> if (left) 0f else sw - w1
            else -> (if (right) x0 + w0 - w1 else x0).coerceIn(d(8f), max(d(8f), sw - w1 - d(8f))) }
        an?.cancel()
        // la fenêtre prend d'abord la place nécessaire, puis se resserre une fois la forme posée
        winX = min(x0, x1); winW = max(x0 + w0, x1 + w1) - winX; winH = max(h0, h1); apply()
        an = anim(if (m == M.OPEN) 400 else 320, 0f, 1f, { fit() }) { t ->
            w = w0 + (w1 - w0) * t; ht = h0 + (h1 - h0) * t; cx = x0 + (x1 - x0) * t; cy = y0
            open = o0 + ((if (m == M.OPEN) 1f else 0f) - o0) * t; dock = d0 + ((if (m == M.DOCK) 1f else 0f) - d0) * t
        }
    }

    private var winX = 0f; private var winW = 1f; private var winH = 1f
    private fun fit() { winX = cx; winW = w; winH = ht; apply() }
    private fun apply() { lp.x = winX.toInt(); lp.y = cy.toInt(); lp.width = (winW + 1).toInt(); lp.height = (winH + 1).toInt(); if (isAttachedToWindow) s.update() }

    fun leave(end: () -> Unit) { an?.cancel(); an = anim(200, scale, 0f, end) { scale = it } }

    override fun onDraw(c: Canvas) {
        hits.clear()
        c.translate(cx - winX, 0f)
        c.scale(scale, scale, if (left) 0f else w, ht / 2)
        val r = min(ht / 2, d(17f) + d(13f) * open)
        rf.set(0f, 0f, w, ht)
        p.style = Paint.Style.FILL; p.color = night
        path.reset(); val inner = r * (1 - dock)
        path.addRoundRect(rf, if (left) floatArrayOf(inner, inner, r, r, r, r, inner, inner) else floatArrayOf(r, r, inner, inner, inner, inner, r, r), Path.Direction.CW)
        c.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d(0.8f); p.color = 0x30FFFFFF; c.drawPath(path, p)
        c.clipPath(path)
        if (dock > 0.01f) { val a = dock; if (Timer.active) ring(c, w / 2, ht / 2, d(9f), a) else watch(c, w / 2, ht / 2, d(9f), a) }
        val mini = (1f - open * 2.2f).coerceIn(0f, 1f) * (1f - dock)
        if (mini > 0.01f) drawMini(c, mini)
        val op = ((open - 0.35f) / 0.65f).coerceIn(0f, 1f)
        if (op > 0.01f) drawOpen(c, op)
    }

    private fun al(col: Int, a: Float) = (col and 0xFFFFFF) or (((col ushr 24) * a).toInt() shl 24)
    private fun time(c: Canvas, t: String, x0: Float, cyy: Float, size: Float, col: Int): Float {
        pn.textSize = d(size); pn.color = col; pn.textAlign = Paint.Align.CENTER
        val dw = pn.measureText("0"); val base = cyy - (pn.fontMetrics.ascent + pn.fontMetrics.descent) / 2; var x = x0
        for (ch in t) { val k = if (ch.isDigit()) dw else pn.measureText(ch.toString()); c.drawText(ch.toString(), x + k / 2, base, pn); x += k }
        return x
    }
    private fun ring(c: Canvas, x: Float, y: Float, r: Float, a: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.3f
        p.color = al(amber, 0.24f * a); c.drawCircle(x, y, r * 0.86f, p)
        p.color = al(amber, a); val q = r * 0.86f; c.drawArc(x - q, y - q, x + q, y + q, -90f, 360f * Timer.progress(), false, p)
        if (!Timer.running && Timer.active) bars(c, x, y, r * 0.42f, al(amber, a))
    }
    private fun watch(c: Canvas, x: Float, y: Float, r: Float, a: Float) {
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.22f; p.color = al(ivory, a)
        c.drawCircle(x, y + r * 0.12f, r * 0.78f, p); c.drawLine(x - r * 0.2f, y - r * 0.95f, x + r * 0.2f, y - r * 0.95f, p)
        if (!Chrono.running) bars(c, x, y + r * 0.12f, r * 0.36f, al(ivory, a))
        else { val t = Math.toRadians((Chrono.elapsed() / 1000 % 60) * 6.0 - 90); c.drawLine(x, y + r * 0.12f, x + (Math.cos(t) * r * 0.46f).toFloat(), y + r * 0.12f + (Math.sin(t) * r * 0.46f).toFloat(), p) }
    }
    private fun bars(c: Canvas, x: Float, y: Float, r: Float, col: Int) { p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = r * 0.5f; p.color = col; for (k in intArrayOf(-1, 1)) c.drawLine(x + k * r * 0.55f, y - r * 0.7f, x + k * r * 0.55f, y + r * 0.7f, p) }

    private fun drawMini(c: Canvas, a: Float) {
        val y = ht / 2 + (if (open > 0) 0f else 0f); var x = d(11f)
        if (Timer.active) { ring(c, x + d(8f), y, d(8f), a); x = time(c, tText(), x + d(22f), y, 14.5f, al(amber, a * if (Timer.running) 1f else 0.6f)) }
        if (Timer.active && Chrono.active) { p.style = Paint.Style.STROKE; p.strokeWidth = d(1f); p.color = al(0x33FFFFFF, a); c.drawLine(x + d(8f), y - d(7f), x + d(8f), y + d(7f), p); x += d(17f) }
        if (Chrono.active) { watch(c, x + d(8f), y, d(8f), a); time(c, cText(), x + d(22f), y, 14.5f, al(ivory, a * if (Chrono.running) 1f else 0.6f)) }
    }

    private fun btn(c: Canvas, x: Float, y: Float, r: Float, bg: Int, a: Float, f: () -> Unit) {
        p.style = Paint.Style.FILL; p.color = al(bg, a); c.drawCircle(x, y, r, p)
        val o = cx - winX; hits += RectF(x - r - d(3f) + o, y - r - d(3f), x + r + d(3f) + o, y + r + d(3f)) to f
    }
    private fun playPause(c: Canvas, x: Float, y: Float, run: Boolean, col: Int) {
        if (run) bars(c, x, y, d(8f), col) else { p.style = Paint.Style.FILL; p.color = col; path.reset(); path.moveTo(x - d(4f), y - d(6.5f)); path.lineTo(x + d(7f), y); path.lineTo(x - d(4f), y + d(6.5f)); path.close(); c.drawPath(path, p) }
    }
    private fun label(c: Canvas, t: String, x: Float, y: Float, size: Float, col: Int) { pt.textSize = d(size); pt.color = col; c.drawText(t, x, y - (pt.fontMetrics.ascent + pt.fontMetrics.descent) / 2, pt) }

    private fun drawOpen(c: Canvas, a: Float) {
        var y = d(8f) + d(26f) + (1 - a) * d(8f)
        val soft = 0x1FFFFFFF
        if (Timer.active) {
            ring(c, d(30f), y, d(13f), a); time(c, tText(), d(54f), y, 23f, al(amber, a))
            btn(c, w - d(74f), y, d(20f), 0x33F2A93B, a) { if (Timer.running) Timer.pause(s) else Timer.resume(s) }; playPause(c, w - d(74f), y, Timer.running, al(amber, a))
            btn(c, w - d(29f), y, d(20f), soft, a) { Timer.add(s, 60_000) }; label(c, "+1", w - d(29f), y, 13.5f, al(ivory, a)); y += d(52f)
        }
        if (Chrono.active) {
            watch(c, d(30f), y, d(13f), a); time(c, cText(), d(54f), y, 23f, al(ivory, a))
            btn(c, w - d(29f), y, d(20f), 0x2EF4EFE7, a) { if (Chrono.running) Chrono.pause(s) else Chrono.start(s) }; playPause(c, w - d(29f), y, Chrono.running, al(ivory, a)); y += d(52f)
        }
        y = ht - d(31f); val gap = d(8f); val x0 = d(12f); val bw = (w - x0 * 2 - gap) / 2; val o = cx - winX
        for (i in 0..1) {
            val x = x0 + i * (bw + gap); rf.set(x, y - d(19f), x + bw, y + d(19f))
            p.style = Paint.Style.FILL; p.color = al(if (i == 0) 0xFFC8502C.toInt() else soft, a); c.drawRoundRect(rf, d(19f), d(19f), p)
            label(c, if (i == 0) "Ouvrir Carnet" else "Masquer", x + bw / 2, y, 13f, al(if (i == 0) -1 else ivory, a))
            hits += RectF(rf).apply { offset(o, 0f) } to { if (i == 0) s.startActivity(Intent(s, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)) else s.hideCapsule() }
        }
    }

    private var drag = 0; private var dx = 0f; private var dy = 0f; private var ox = 0f; private var oy = 0f
    private val slop = ViewConfiguration.get(s).scaledTouchSlop

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_OUTSIDE -> if (mode == M.OPEN) morph(M.MINI)
            MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = cx; oy = cy; drag = 0 }
            MotionEvent.ACTION_MOVE -> {
                if (drag == 0 && mode != M.OPEN && (abs(e.rawX - dx) > slop || abs(e.rawY - dy) > slop)) { drag = 1; if (an?.isRunning == true) { an?.cancel() }; ox = cx }
                if (drag == 1) { cx = ox + e.rawX - dx; cy = (oy + e.rawY - dy).coerceIn(0f, resources.displayMetrics.heightPixels - ht); fit() }
            }
            MotionEvent.ACTION_UP -> {
                if (drag == 1) {
                    drag = 0; val mid = cx + w / 2
                    left = mid < sw / 2
                    val toEdge = cx < -d(10f) || cx + w > sw + d(10f)
                    morph(if (toEdge) M.DOCK else M.MINI)
                    if (toEdge) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    val fx = cx.coerceIn(d(8f), max(d(8f), sw - w - d(8f)))
                    Overlay.savePos(s, if (toEdge) (if (left) 0 else -1) else fx.toInt(), cy.toInt())
                } else {
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    when (mode) { M.DOCK -> morph(M.MINI); M.MINI -> morph(M.OPEN); M.OPEN -> { val hit = hits.firstOrNull { it.first.contains(e.x, e.y) }; if (hit != null) hit.second() else morph(M.MINI) } }
                }
            }
            MotionEvent.ACTION_CANCEL -> drag = 0
        }
        return true
    }
}
