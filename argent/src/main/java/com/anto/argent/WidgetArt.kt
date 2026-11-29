package com.anto.argent

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import org.json.JSONObject

/** Données envoyées par l'appli (voir pushWidget dans index.html). */
class WData(o: JSONObject) {
    val has = o.has("solde")
    val solde = o.optString("solde", "—")
    val delta = o.optString("delta", "")
    val mois = o.optString("mois", "")
    val res = o.optString("res", "")
    val neg = o.optBoolean("neg", false)
    val gain = o.optString("gain"); val dep = o.optString("dep"); val inv = o.optString("inv")
    val ser: FloatArray = o.optJSONArray("ser")?.let { a -> FloatArray(a.length()) { a.optDouble(it).toFloat() } } ?: floatArrayOf(0f, 0f)
    data class Ring(val k: String, val cur: String, val max: String, val p: Float, val c: Int)
    val rings: List<Ring> = o.optJSONArray("rings")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Ring(it.optString("k"), it.optString("cur"), it.optString("max"), it.optDouble("p").toFloat(), Color.parseColor(it.optString("c", "#FFFFFF"))) } }
        ?: listOf(Ring("Dépenses", "—", "—", 0f, 0xFFFF375F.toInt()), Ring("Invest.", "—", "—", 0f, 0xFF64D2FF.toInt()), Ring("Rembours.", "—", "—", 0f, 0xFF30D158.toInt()))
    data class Mo(val m: String, val g: Float, val d: Float, val i: Float, val r: Float)
    val mon: List<Mo> = o.optJSONArray("mon")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Mo(it.optString("m"), it.optDouble("g").toFloat(), it.optDouble("d").toFloat(), it.optDouble("i").toFloat(), it.optDouble("r").toFloat()) } } ?: emptyList()
    data class Mv(val n: String, val d: String, val v: String, val g: Boolean, val c: Int)
    val recent: List<Mv> = o.optJSONArray("recent")?.let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { Mv(it.optString("n"), it.optString("d"), it.optString("v"), it.optBoolean("g"), runCatching { Color.parseColor(it.optString("c")) }.getOrDefault(Color.GRAY)) } } ?: emptyList()

    companion object {
        fun load(c: Context) = WData(runCatching { JSONObject(c.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", null) ?: "{}") }.getOrDefault(JSONObject()))
    }
}

/** Dessine les widgets en image : dégradés, anneaux et courbes que les widgets Android ne savent pas tracer seuls. */
object Art {
    private val fonts = HashMap<Int, Typeface>()
    private fun tf(c: Context, w: Int): Typeface = fonts.getOrPut(w) {
        runCatching { Typeface.Builder(c.assets, "fonts/inter.ttf").setFontVariationSettings("'wght' $w").build() }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, if (w >= 600) Typeface.BOLD else Typeface.NORMAL)
    }

    private class Pen(val c: Context, val k: Float) {
        fun dp(v: Float) = v * k
        fun text(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, w: Int, align: Paint.Align = Paint.Align.LEFT, maxW: Float = 0f, track: Float = 0f) {
            val p = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = tf(c, w); textSize = dp(size); this.color = color; textAlign = align; letterSpacing = track
                if (Color.luminance(color) > .45f) setShadowLayer(dp(2.4f), 0f, dp(.8f), Color.argb(80, 0, 10, 30)) }
            val t = if (maxW > 0) TextUtils.ellipsize(s, p, dp(maxW), TextUtils.TruncateAt.END).toString() else s
            cv.drawText(t, x, y, p)
        }
        fun width(s: String, size: Float, w: Int, track: Float = 0f): Float =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf(c, w); textSize = dp(size); letterSpacing = track }.measureText(s)
        fun fit(s: String, start: Float, maxW: Float, w: Int, track: Float): Float { var z = start; while (z > 12f && width(s, z, w, track) > dp(maxW)) z -= 1f; return z }
    }

    private fun canvas(wDp: Float, hDp: Float, k: Float, radius: Float): Triple<Bitmap, Canvas, RectF> {
        val w = (wDp * k).toInt().coerceAtLeast(40); val h = (hDp * k).toInt().coerceAtLeast(40)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val r = RectF(0f, 0f, w.toFloat(), h.toFloat())
        return Triple(b, cv, r)
    }

    private fun a(c: Int, al: Int) = Color.argb(al, Color.red(c), Color.green(c), Color.blue(c))

    /** Corps de verre liquide : verre fumé translucide (le fond d'écran passe à travers), reflet du haut, éclat diagonal, ombre interne. */
    private fun glass(cv: Canvas, r: RectF, k: Float, tint: Int = 0, tintA: Int = 0, bg: Bitmap? = null) {
        if (bg != null) {
            // verre clair : le fond d'écran réfracté, plus vif, avec un voile léger pour la lisibilité
            cv.drawBitmap(bg, null, r, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.45f); postConcat(ColorMatrix(floatArrayOf(1.04f, 0f, 0f, 0f, 6f, 0f, 1.04f, 0f, 0f, 6f, 0f, 0f, 1.04f, 0f, 6f, 0f, 0f, 0f, 1f, 0f))) }) })
            cv.drawRect(r, Paint().apply { shader = LinearGradient(0f, 0f, 0f, r.height(), Color.argb(34, 10, 14, 26), Color.argb(70, 4, 6, 14), Shader.TileMode.CLAMP) })
        } else
        cv.drawRect(r, Paint().apply { shader = LinearGradient(0f, 0f, 0f, r.height(), Color.argb(84, 14, 18, 30), Color.argb(122, 6, 8, 16), Shader.TileMode.CLAMP) })
        if (tintA > 0) cv.drawRect(r, Paint().apply { shader = LinearGradient(0f, 0f, r.width(), r.height(), a(tint, tintA), a(tint, tintA / 3), Shader.TileMode.CLAMP) })
        cv.drawRect(0f, 0f, r.width(), r.height() * .5f, Paint().apply { shader = LinearGradient(0f, 0f, 0f, r.height() * .5f, Color.argb(54, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        glow(cv, r.width() * .16f, -r.height() * .05f, maxOf(r.width(), r.height()) * .7f, Color.WHITE, .13f)
        val sh = k * 26f
        cv.drawRect(0f, r.height() - sh, r.width(), r.height(), Paint().apply { shader = LinearGradient(0f, r.height() - sh, 0f, r.height(), Color.TRANSPARENT, Color.argb(54, 0, 0, 0), Shader.TileMode.CLAMP) })
    }

    /** Bord du verre : épaisseur réfractée (bande claire), liseré spéculaire en dégradé, puis découpe anticrénelée des coins. */
    private fun seal(b: Bitmap, cv: Canvas, r: RectF, k: Float, radius: Float): Bitmap {
        val rad = radius * k
        val i2 = k * 3.5f
        cv.drawRoundRect(RectF(i2, i2, r.width() - i2, r.height() - i2), rad - i2, rad - i2, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = k * 5f
            shader = LinearGradient(0f, 0f, r.width() * .4f, r.height(), Color.argb(40, 255, 255, 255), Color.argb(6, 255, 255, 255), Shader.TileMode.CLAMP) })
        val i1 = k * .9f
        cv.drawRoundRect(RectF(i1, i1, r.width() - i1, r.height() - i1), rad - i1, rad - i1, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = k * 1.4f
            shader = LinearGradient(0f, 0f, r.width(), r.height(), intArrayOf(Color.argb(240, 255, 255, 255), Color.argb(46, 255, 255, 255), Color.argb(18, 255, 255, 255), Color.argb(150, 255, 255, 255)), floatArrayOf(0f, .32f, .62f, 1f), Shader.TileMode.CLAMP) })
        val out = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW); fillType = Path.FillType.INVERSE_WINDING }
        cv.drawPath(out, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        return b
    }

    /** Petit panneau de verre intérieur (cartouche teinté). */
    private fun pane(cv: Canvas, rr: RectF, rad: Float, k: Float, cols: IntArray) {
        cv.drawRoundRect(rr, rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(rr.left, rr.top, rr.right, rr.bottom, cols, null, Shader.TileMode.CLAMP) })
        cv.save(); cv.clipPath(Path().apply { addRoundRect(rr, rad, rad, Path.Direction.CW) })
        cv.drawRect(rr.left, rr.top, rr.right, rr.top + rr.height() * .5f, Paint().apply { shader = LinearGradient(0f, rr.top, 0f, rr.top + rr.height() * .5f, Color.argb(60, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        cv.restore()
        cv.drawRoundRect(RectF(rr.left + k * .7f, rr.top + k * .7f, rr.right - k * .7f, rr.bottom - k * .7f), rad, rad, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = k * 1.1f
            shader = LinearGradient(rr.left, rr.top, rr.right, rr.bottom, intArrayOf(Color.argb(210, 255, 255, 255), Color.argb(30, 255, 255, 255), Color.argb(120, 255, 255, 255)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP) })
    }

    private fun glow(cv: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Float) {
        val c = Color.argb((alpha * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))
        cv.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(x, y, r, intArrayOf(c, Color.TRANSPARENT), null, Shader.TileMode.CLAMP) })
    }

    private fun sheen(cv: Canvas, r: RectF, frac: Float, a: Int) {
        cv.drawRect(r.left, r.top, r.right, r.top + r.height() * frac, Paint().apply { shader = LinearGradient(0f, r.top, 0f, r.top + r.height() * frac, Color.argb(a, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
    }

    private fun spark(cv: Canvas, ser: FloatArray, l: Float, t: Float, rr: Float, b: Float, stroke: Int, fillTop: Int, sw: Float) {
        if (ser.size < 2) return
        val mn = ser.min(); val mx = ser.max(); val span = (mx - mn).takeIf { it > 0f } ?: 1f
        val path = Path(); val n = ser.size
        for (i in 0 until n) {
            val x = l + (rr - l) * i / (n - 1); val y = b - (ser[i] - mn) / span * (b - t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val fill = Path(path).apply { lineTo(rr, b + sw * 6); lineTo(l, b + sw * 6); close() }
        cv.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, t, 0f, b + sw * 6, fillTop, Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        cv.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; color = stroke; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND })
        val lx = rr; val ly = b - (ser[n - 1] - mn) / span * (b - t)
        cv.drawCircle(lx, ly, sw * 2.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, Color.red(stroke), Color.green(stroke), Color.blue(stroke)) })
        cv.drawCircle(lx, ly, sw * 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stroke })
    }

    private fun darker(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

    private fun rings(cv: Canvas, cx: Float, cy: Float, outer: Float, list: List<WData.Ring>, sw: Float, gap: Float) {
        list.forEachIndexed { j, r ->
            val rad = outer - sw / 2 - j * (sw + gap)
            val box = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
            val base = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
            cv.drawArc(box, 0f, 360f, false, Paint(base).apply { color = Color.argb(56, Color.red(r.c), Color.green(r.c), Color.blue(r.c)) })
            val p = r.p.coerceAtLeast(0f)
            val sweep = (p.coerceAtMost(1f) * 360f).coerceAtLeast(1.5f)
            cv.drawArc(box, -90f, sweep, false, Paint(base).apply {
                shader = SweepGradient(cx, cy, intArrayOf(darker(r.c, .82f), r.c, r.c), floatArrayOf(0f, .5f, 1f)).also { s -> s.setLocalMatrix(Matrix().apply { setRotate(-92f, cx, cy) }) }
            })
            if (p > 1f) {
                val over = ((p - 1f).coerceAtMost(1f) * 360f)
                val end = -90f + over
                val ex = cx + rad * Math.cos(Math.toRadians(end.toDouble())).toFloat(); val ey = cy + rad * Math.sin(Math.toRadians(end.toDouble())).toFloat()
                cv.drawCircle(ex + sw * .12f, ey + sw * .18f, sw / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(110, 0, 0, 0) })
                cv.drawArc(box, -90f, over, false, Paint(base).apply { color = darker(r.c, .9f) })
            }
            val hl = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = sw * .16f; color = Color.argb(120, 255, 255, 255) }
            val hr = rad - sw * .24f
            cv.drawArc(RectF(cx - hr, cy - hr, cx + hr, cy + hr), -86f, (sweep - 8f).coerceAtLeast(.5f), false, hl)
            val tr = rad + sw * .3f
            cv.drawArc(RectF(cx - tr, cy - tr, cx + tr, cy + tr), 0f, 360f, false, Paint(hl).apply { strokeWidth = sw * .08f; color = Color.argb(34, 255, 255, 255) })
        }
    }

    private fun plus(cv: Canvas, pen: Pen, cx: Float, cy: Float, r: Float, bg: Int) {
        val solid = Color.alpha(bg) > 200
        val top = if (solid) Color.argb(235, minOf(255, Color.red(bg) + 90), minOf(255, Color.green(bg) + 90), 255) else Color.argb(110, 255, 255, 255)
        val bot = if (solid) Color.argb(220, Color.red(bg), Color.green(bg), Color.blue(bg)) else Color.argb(36, 255, 255, 255)
        cv.drawCircle(cx, cy + r * .12f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(50, 0, 10, 40) })
        cv.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx - r * .35f, cy - r * .45f, r * 1.5f, top, bot, Shader.TileMode.CLAMP) })
        cv.drawOval(RectF(cx - r * .62f, cy - r * .86f, cx + r * .3f, cy - r * .2f), Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = RadialGradient(cx - r * .16f, cy - r * .6f, r * .55f, Color.argb(170, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        cv.drawCircle(cx, cy, r - pen.dp(.6f), Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = pen.dp(1f)
            shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, intArrayOf(Color.argb(230, 255, 255, 255), Color.argb(30, 255, 255, 255), Color.argb(140, 255, 255, 255)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP) })
        val l = r * .42f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; strokeWidth = pen.dp(2.4f); strokeCap = Paint.Cap.ROUND }
        cv.drawLine(cx - l, cy, cx + l, cy, p); cv.drawLine(cx, cy - l, cx, cy + l, p)
    }

    /** Petit : le solde, sur un dégradé vif façon icône Apple Music (rouge si le mois est négatif, vert sinon). */
    fun small(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 24f)
        val pen = Pen(c, k)
        val cols = if (d.neg) intArrayOf(0xFFFF6C86.toInt(), 0xFFFA2D48.toInt(), 0xFFC8102E.toInt()) else intArrayOf(0xFF5BE38A.toInt(), 0xFF26B36B.toInt(), 0xFF138A72.toInt())
        glass(cv, r, k, cols[1], 70, bg)
        glow(cv, r.width() * .9f, r.height() * 1.05f, r.width() * .8f, cols[0], .35f)
        val pad = pen.dp(15f)
        pen.text(cv, "SOLDE", pad, pad + pen.dp(10f), 11f, Color.argb(210, 255, 255, 255), 700, track = .08f)
        plus(cv, pen, r.width() - pad - pen.dp(13f), pad + pen.dp(11f), pen.dp(14f), Color.argb(64, 255, 255, 255))
        val z = pen.fit(d.solde, 28f, wDp - 30f, 700, -.03f)
        pen.text(cv, d.solde, pad, pad + pen.dp(14f) + pen.dp(z), z, Color.WHITE, 700, track = -.03f)
        pen.text(cv, "${d.mois} ${d.res}", pad, pad + pen.dp(30f) + pen.dp(z), 12f, Color.argb(235, 255, 255, 255), 600, maxW = wDp - 30f)
        spark(cv, d.ser, 0f, r.height() * .62f, r.width(), r.height() - pen.dp(14f), Color.WHITE, Color.argb(90, 255, 255, 255), pen.dp(2.2f))
        return seal(b, cv, r, k, 24f)
    }

    /** Moyen : tes trois objectifs en anneaux, sur fond nuit avec des halos de couleur. */
    fun medium(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 24f)
        val pen = Pen(c, k)
        glass(cv, r, k, bg = bg)
        glow(cv, r.width() * .12f, r.height() * 1.0f, r.height() * 1.1f, d.rings[0].c, .22f)
        glow(cv, r.width() * .55f, -r.height() * .15f, r.height() * .9f, d.rings[1].c, .14f)
        glow(cv, r.width() * 1.0f, r.height() * .85f, r.height() * .9f, d.rings[2].c, .14f)
        val pad = pen.dp(16f)
        val outer = (r.height() - pad * 2) / 2f
        val cx = pad + outer; val cy = r.height() / 2f
        rings(cv, cx, cy, outer, d.rings, outer * .23f, pen.dp(2.5f))
        val x0 = cx + outer + pen.dp(18f); val colW = wDp - (x0 / k) - 16f
        val rowH = (r.height() - pad * 2) / 3f
        d.rings.forEachIndexed { j, ri ->
            val top = pad + rowH * j
            pen.text(cv, ri.k.uppercase(), x0, top + pen.dp(12f), 10.5f, ri.c, 700, track = .06f)
            pen.text(cv, "${(ri.p * 100).toInt()} %", r.width() - pad, top + pen.dp(12f), 11f, Color.argb(170, 255, 255, 255), 600, Paint.Align.RIGHT)
            val cur = ri.cur; val z = 17f
            pen.text(cv, cur, x0, top + pen.dp(31f), z, Color.WHITE, 700, maxW = colW * .6f, track = -.02f)
            pen.text(cv, " / ${ri.max}", x0 + pen.width(cur, z, 700, -.02f), top + pen.dp(31f), 12.5f, Color.argb(140, 255, 255, 255), 500, maxW = colW * .45f)
        }
        return seal(b, cv, r, k, 24f)
    }

    /** Grand : tableau de bord complet. */
    fun large(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 26f)
        val pen = Pen(c, k)
        glass(cv, r, k, bg = bg)
        val topH = r.height() * .5f
        val top = RectF(0f, 0f, r.width(), topH)
        val m6 = k * 7f
        pane(cv, RectF(m6, m6, r.width() - m6, topH), k * 19f, k, intArrayOf(Color.argb(150, 94, 92, 230), Color.argb(130, 10, 132, 255), Color.argb(120, 50, 173, 230)))
        val pad = pen.dp(18f)
        pen.text(cv, "SOLDE ACTUEL", pad, pad + pen.dp(10f), 11f, Color.argb(215, 255, 255, 255), 700, track = .08f)
        plus(cv, pen, r.width() - pad - pen.dp(15f), pad + pen.dp(13f), pen.dp(16f), Color.argb(64, 255, 255, 255))
        val z = pen.fit(d.solde, 36f, wDp - 90f, 700, -.035f)
        pen.text(cv, d.solde, pad, pad + pen.dp(16f) + pen.dp(z), z, Color.WHITE, 700, track = -.035f)
        if (d.delta.isNotEmpty()) {
            val ty = pad + pen.dp(28f) + pen.dp(z)
            val tw = pen.width(d.delta, 11.5f, 600) + pen.dp(18f)
            cv.drawRoundRect(RectF(pad, ty - pen.dp(14f), pad + tw, ty + pen.dp(6f)), pen.dp(10f), pen.dp(10f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) })
            pen.text(cv, d.delta, pad + pen.dp(9f), ty, 11.5f, Color.WHITE, 600)
        }
        spark(cv, d.ser, 0f, topH * .62f, r.width(), topH - pen.dp(10f), Color.WHITE, Color.argb(80, 255, 255, 255), pen.dp(2.4f))

        // anneaux miniatures
        val y1 = topH + pen.dp(16f)
        val cell = (r.width() - pad * 2) / 3f
        d.rings.forEachIndexed { j, ri ->
            val x = pad + cell * j
            val rr = pen.dp(15f)
            rings(cv, x + rr, y1 + rr, rr, listOf(ri), pen.dp(5f), 0f)
            pen.text(cv, ri.k, x + rr * 2 + pen.dp(8f), y1 + pen.dp(12f), 10.5f, ri.c, 700, maxW = cell / k - 40f)
            pen.text(cv, "${(ri.p * 100).toInt()} %", x + rr * 2 + pen.dp(8f), y1 + pen.dp(28f), 14f, Color.WHITE, 700)
        }
        val ySep = y1 + pen.dp(44f)
        cv.drawLine(pad, ySep, r.width() - pad, ySep, Paint().apply { color = Color.argb(40, 255, 255, 255); strokeWidth = pen.dp(.7f) })

        // derniers mouvements
        val avail = r.height() - ySep - pen.dp(10f)
        val n = d.recent.size.coerceAtMost(((avail) / pen.dp(36f)).toInt()).coerceAtLeast(0)
        val rowH = if (n > 0) avail / n else 0f
        d.recent.take(n).forEachIndexed { j, m ->
            val cyR = ySep + rowH * j + rowH / 2 + pen.dp(4f)
            val s = pen.dp(26f)
            cv.drawRoundRect(RectF(pad, cyR - s / 2, pad + s, cyR + s / 2), pen.dp(8f), pen.dp(8f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, Color.red(m.c), Color.green(m.c), Color.blue(m.c)) })
            pen.text(cv, m.n.take(1).uppercase(), pad + s / 2, cyR + pen.dp(4.5f), 13f, m.c, 700, Paint.Align.CENTER)
            val vw = pen.width(m.v, 13.5f, 600)
            pen.text(cv, m.v, r.width() - pad, cyR + pen.dp(5f), 13.5f, if (m.g) 0xFF30D158.toInt() else Color.WHITE, 600, Paint.Align.RIGHT)
            pen.text(cv, m.n, pad + s + pen.dp(10f), cyR - pen.dp(1f), 13.5f, Color.WHITE, 500, maxW = (r.width() - vw) / k - 90f)
            pen.text(cv, m.d, pad + s + pen.dp(10f), cyR + pen.dp(13f), 11f, Color.argb(140, 255, 255, 255), 500)
        }
        if (!d.has) pen.text(cv, "Ouvre Argent une fois pour remplir le widget", r.width() / 2, r.height() - pen.dp(30f), 12f, Color.argb(170, 255, 255, 255), 500, Paint.Align.CENTER)
        return seal(b, cv, r, k, 26f)
    }

    /** Petit, variante : les anneaux seuls, en grand, façon Activité. */
    fun ringsOnly(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 24f)
        val pen = Pen(c, k)
        glass(cv, r, k, bg = bg)
        glow(cv, r.width() / 2, r.height() * .42f, r.width() * .7f, d.rings[0].c, .14f)
        val outer = minOf(r.width(), r.height() - pen.dp(30f)) * .44f
        val cx = r.width() / 2; val cy = pen.dp(12f) + outer
        rings(cv, cx, cy, outer, d.rings, outer * .25f, pen.dp(2.5f))
        val y = r.height() - pen.dp(13f); val third = r.width() / 3
        d.rings.forEachIndexed { j, ri -> pen.text(cv, "${(ri.p * 100).toInt()}%", third * j + third / 2, y, 13f, ri.c, 700, Paint.Align.CENTER) }
        return seal(b, cv, r, k, 24f)
    }

    /** Moyen, variante claire : le mois en cours, net et lisible. */
    fun month(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 24f)
        val pen = Pen(c, k)
        glass(cv, r, k, 0xFF0A84FF.toInt(), 40, bg)
        val pad = pen.dp(16f)
        pen.text(cv, d.mois.uppercase(), pad, pad + pen.dp(10f), 11f, Color.argb(190, 255, 255, 255), 700, track = .08f)
        val col = if (d.neg) 0xFFFF6B6B.toInt() else 0xFF5EF08A.toInt()
        val z = pen.fit(d.res, 28f, wDp - 90f, 700, -.03f)
        pen.text(cv, d.res, pad, pad + pen.dp(14f) + pen.dp(z), z, col, 700, track = -.03f)
        plus(cv, pen, r.width() - pad - pen.dp(17f), pad + pen.dp(17f), pen.dp(18f), 0xFF007AFF.toInt())
        // barre empilée gains / dépenses / invest.
        val gN = d.gain.filter { it.isDigit() }.toFloatOrNull() ?: 0f
        val dN = d.dep.filter { it.isDigit() }.toFloatOrNull() ?: 0f
        val iN = d.inv.filter { it.isDigit() }.toFloatOrNull() ?: 0f
        val tot = (gN + dN + iN).takeIf { it > 0f } ?: 1f
        val by = r.height() * .56f; val bh = pen.dp(9f); var x = pad; val bw = r.width() - pad * 2
        cv.drawRoundRect(RectF(pad, by, pad + bw, by + bh), bh / 2, bh / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(46, 255, 255, 255) })
        cv.save(); cv.clipPath(Path().apply { addRoundRect(RectF(pad, by, pad + bw, by + bh), bh / 2, bh / 2, Path.Direction.CW) })
        listOf(gN to 0xFF34C759.toInt(), dN to 0xFFFF2D55.toInt(), iN to 0xFF32ADE6.toInt()).forEach { (v, cc) ->
            val w = bw * v / tot; cv.drawRect(x, by, x + w, by + bh, Paint().apply { color = cc }); x += w + if (w > 0) pen.dp(2f) else 0f
        }
        cv.restore()
        val ly = by + bh + pen.dp(20f); val third = bw / 3
        listOf(Triple("Gains", d.gain, 0xFF34C759.toInt()), Triple("Dépenses", d.dep, 0xFFFF2D55.toInt()), Triple("Invest.", d.inv, 0xFF32ADE6.toInt())).forEachIndexed { j, (l, v, cc) ->
            val lx = pad + third * j
            cv.drawCircle(lx + pen.dp(4f), ly - pen.dp(4f), pen.dp(4f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cc })
            pen.text(cv, l, lx + pen.dp(12f), ly, 11.5f, Color.argb(190, 255, 255, 255), 600)
            pen.text(cv, v, lx, ly + pen.dp(19f), 15f, Color.WHITE, 700)
        }
        return seal(b, cv, r, k, 24f)
    }

    /** Grand, variante : six mois en barres, façon Santé. */
    fun bars(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, bg: Bitmap? = null): Bitmap {
        val (b, cv, r) = canvas(wDp, hDp, k, 26f)
        val pen = Pen(c, k)
        glass(cv, r, k, bg = bg)
        glow(cv, r.width() * .9f, 0f, r.width() * .7f, 0xFF30D158.toInt(), .12f)
        glow(cv, 0f, r.height(), r.width() * .8f, 0xFFFF375F.toInt(), .12f)
        val pad = pen.dp(18f)
        pen.text(cv, "SIX DERNIERS MOIS", pad, pad + pen.dp(10f), 11f, Color.argb(160, 255, 255, 255), 700, track = .08f)
        plus(cv, pen, r.width() - pad - pen.dp(15f), pad + pen.dp(13f), pen.dp(16f), 0xFF0A84FF.toInt())
        pen.text(cv, d.solde, pad, pad + pen.dp(44f), 30f, Color.WHITE, 700, track = -.03f)
        pen.text(cv, "${d.mois} ${d.res}", pad, pad + pen.dp(64f), 12.5f, if (d.neg) 0xFFFF453A.toInt() else 0xFF30D158.toInt(), 600)
        val top = pad + pen.dp(86f); val bottom = r.height() - pad - pen.dp(64f)
        val ms = d.mon.ifEmpty { listOf(WData.Mo("", 0f, 0f, 0f, 0f)) }
        val mx = ms.maxOf { maxOf(it.g, it.d + it.i) }.takeIf { it > 0f } ?: 1f
        val mid = top + (bottom - top) * .55f
        val up = mid - top; val down = bottom - mid
        val slot = (r.width() - pad * 2) / ms.size; val bw = minOf(slot * .42f, pen.dp(22f))
        cv.drawLine(pad, mid, r.width() - pad, mid, Paint().apply { color = Color.argb(46, 255, 255, 255); strokeWidth = pen.dp(.8f) })
        ms.forEachIndexed { j, m ->
            val cx = pad + slot * j + slot / 2; val last = j == ms.size - 1; val a = if (last) 255 else 150
            val gh = up * m.g / mx; val dh = down * m.d / mx * (up / down).coerceAtMost(1.6f); val ih = down * m.i / mx * (up / down).coerceAtMost(1.6f)
            val rr = bw / 2.6f
            cv.drawRoundRect(RectF(cx - bw / 2, mid - gh.coerceAtLeast(pen.dp(2f)), cx + bw / 2, mid - pen.dp(1.5f)), rr, rr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(a, 48, 209, 88) })
            cv.drawRoundRect(RectF(cx - bw / 2, mid + pen.dp(1.5f), cx + bw / 2, mid + pen.dp(1.5f) + dh.coerceAtMost(down).coerceAtLeast(pen.dp(2f))), rr, rr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(a, 255, 55, 95) })
            if (ih > 1f) cv.drawRoundRect(RectF(cx - bw / 2, mid + pen.dp(3f) + dh, cx + bw / 2, (mid + pen.dp(3f) + dh + ih).coerceAtMost(bottom)), rr, rr, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(a, 100, 210, 255) })
            pen.text(cv, m.m, cx, bottom + pen.dp(16f), 11f, if (last) Color.WHITE else Color.argb(140, 255, 255, 255), if (last) 700 else 500, Paint.Align.CENTER)
            pen.text(cv, (if (m.r >= 0) "+" else "−") + kotlin.math.abs(m.r).toInt(), cx, top - pen.dp(4f), 10f, if (m.r >= 0) 0xFF30D158.toInt() else 0xFFFF453A.toInt(), 600, Paint.Align.CENTER)
        }
        val ly = r.height() - pad; val third = (r.width() - pad * 2) / 3
        listOf("Gains" to 0xFF30D158.toInt(), "Dépenses" to 0xFFFF375F.toInt(), "Invest." to 0xFF64D2FF.toInt()).forEachIndexed { j, (l, cc) ->
            val lx = pad + third * j
            cv.drawRoundRect(RectF(lx, ly - pen.dp(9f), lx + pen.dp(9f), ly), pen.dp(3f), pen.dp(3f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cc })
            pen.text(cv, l, lx + pen.dp(14f), ly, 11.5f, Color.argb(200, 255, 255, 255), 600)
        }
        return seal(b, cv, r, k, 26f)
    }
}
