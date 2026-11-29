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

/**
 * Widgets « verre liquide ». Chaque widget est une scène lumineuse (ou ton vrai fond d'écran) sur laquelle
 * flottent des plaques de verre qui la réfractent exactement comme le menu de l'appli :
 * bord bombé (profil squircle), lumière déviée au ras du bord, dispersion rouge/vert/bleu, dépoli léger.
 */
object Art {
    private val fonts = HashMap<Int, Typeface>()
    private fun tf(c: Context, w: Int): Typeface = fonts.getOrPut(w) {
        runCatching { Typeface.Builder(c.assets, "fonts/inter.ttf").setFontVariationSettings("'wght' $w").build() }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, if (w >= 600) Typeface.BOLD else Typeface.NORMAL)
    }
    private const val AA = Paint.ANTI_ALIAS_FLAG
    private const val MINT = 0xFF5AF0D6.toInt(); private const val BLUE = 0xFF0A84FF.toInt(); private const val VIOLET = 0xFF7B61FF.toInt()
    private const val GREEN = 0xFF30D158.toInt(); private const val PINK = 0xFFFF375F.toInt(); private const val CYAN = 0xFF64D2FF.toInt()
    private fun a(c: Int, al: Int) = Color.argb(al.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    private class Pen(val c: Context, val k: Float) {
        fun dp(v: Float) = v * k
        fun text(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, w: Int, align: Paint.Align = Paint.Align.LEFT, maxW: Float = 0f, track: Float = 0f) {
            val p = TextPaint(AA or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = tf(c, w); textSize = dp(size); this.color = color; textAlign = align; letterSpacing = track
                if (Color.luminance(color) > .4f) setShadowLayer(dp(2.4f), 0f, dp(.8f), Color.argb(90, 0, 8, 28)) }
            val t = if (maxW > 0) TextUtils.ellipsize(s, p, dp(maxW), TextUtils.TruncateAt.END).toString() else s
            cv.drawText(t, x, y, p)
        }
        fun width(s: String, size: Float, w: Int, track: Float = 0f): Float = TextPaint(AA).apply { typeface = tf(c, w); textSize = dp(size); letterSpacing = track }.measureText(s)
        fun fit(s: String, start: Float, maxW: Float, w: Int, track: Float): Float { var z = start; while (z > 11f && width(s, z, w, track) > dp(maxW)) z -= 1f; return z }
    }

    /** La scène qui sera vue à travers le verre. */
    private class Scene(val W: Int, val H: Int) {
        val bmp: Bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp)
        var frost = IntArray(0)
        fun freeze() {
            val s = Bitmap.createScaledBitmap(bmp, maxOf(2, (W / 1.7f).toInt()), maxOf(2, (H / 1.7f).toInt()), true)
            val f = Bitmap.createScaledBitmap(s, W, H, true)
            frost = IntArray(W * H); f.getPixels(frost, 0, W, 0, 0, W, H)
        }
    }

    // ——— la scène ———
    private fun aurora(s: Scene, k: Float, wall: Bitmap?, blobs: List<Triple<Float, Float, Int>>) {
        val cv = s.cv; val W = s.W.toFloat(); val H = s.H.toFloat()
        if (wall != null) { cv.drawBitmap(wall, null, RectF(0f, 0f, W, H), Paint(Paint.FILTER_BITMAP_FLAG)); cv.drawColor(Color.argb(46, 0, 4, 16)); return }
        cv.drawRect(0f, 0f, W, H, Paint().apply { shader = LinearGradient(0f, 0f, W * .4f, H, 0xFF0B1434.toInt(), 0xFF06122C.toInt(), Shader.TileMode.CLAMP) })
        val big = maxOf(W, H)
        blobs.forEach { (x, y, col) -> cv.drawCircle(x * W, y * H, big * .62f, Paint(AA).apply { shader = RadialGradient(x * W, y * H, big * .62f, intArrayOf(a(col, 210), a(col, 70), a(col, 0)), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP) }) }
        // fines lignes de lumière : c'est sur elles qu'on voit le verre courber
        val lp = Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = k * 1.2f; color = Color.argb(30, 255, 255, 255) }
        for (i in 0..7) { val y = H * (i / 7f); cv.drawPath(Path().apply { moveTo(-10f, y + H * .08f); cubicTo(W * .3f, y - H * .1f, W * .66f, y + H * .16f, W + 10f, y) }, lp) }
    }

    private fun curve(ser: FloatArray, l: Float, t: Float, r: Float, b: Float): Path {
        val n = ser.size.coerceAtLeast(2); val v = if (ser.size >= 2) ser else floatArrayOf(0f, 0f)
        val mn = v.min(); val mx = v.max(); val sp = (mx - mn).takeIf { it > 0f } ?: 1f
        val xs = FloatArray(n) { l + (r - l) * it / (n - 1) }; val ys = FloatArray(n) { b - (v[it] - mn) / sp * (b - t) }
        return Path().apply { moveTo(xs[0], ys[0]); for (i in 1 until n) { val m = (xs[i - 1] + xs[i]) / 2; cubicTo(m, ys[i - 1], m, ys[i], xs[i], ys[i]) } }
    }

    private fun glowLine(cv: Canvas, p: Path, w: Float, c1: Int, c2: Int, l: Float, r: Float, fillTo: Float = -1f) {
        if (fillTo > 0) cv.drawPath(Path(p).apply { lineTo(r, fillTo); lineTo(l, fillTo); close() }, Paint(AA).apply { shader = LinearGradient(0f, 0f, 0f, fillTo, a(c1, 90), a(c1, 0), Shader.TileMode.CLAMP) })
        cv.drawPath(p, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = w * 2.4f; color = a(c1, 150); strokeCap = Paint.Cap.ROUND; maskFilter = BlurMaskFilter(w * 2.2f, BlurMaskFilter.Blur.NORMAL) })
        cv.drawPath(p, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; shader = LinearGradient(l, 0f, r, 0f, c1, c2, Shader.TileMode.CLAMP) })
    }

    private fun rings(cv: Canvas, cx: Float, cy: Float, outer: Float, list: List<WData.Ring>, sw: Float, gap: Float, glow: Boolean) {
        list.forEachIndexed { j, r ->
            val rad = outer - sw / 2 - j * (sw + gap); val box = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
            val base = Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
            cv.drawArc(box, 0f, 360f, false, Paint(base).apply { color = a(r.c, 60) })
            val sweep = (r.p.coerceIn(0f, 1f) * 360f).coerceAtLeast(1.5f)
            if (glow) cv.drawArc(box, -90f, sweep, false, Paint(base).apply { color = a(r.c, 170); maskFilter = BlurMaskFilter(sw * .9f, BlurMaskFilter.Blur.NORMAL) })
            cv.drawArc(box, -90f, sweep, false, Paint(base).apply { color = r.c })
            if (r.p > 1f) cv.drawArc(box, -90f, ((r.p - 1f).coerceAtMost(1f) * 360f), false, Paint(base).apply { color = Color.rgb((Color.red(r.c) * .85f).toInt(), (Color.green(r.c) * .85f).toInt(), (Color.blue(r.c) * .85f).toInt()) })
            val hr = rad - sw * .24f
            cv.drawArc(RectF(cx - hr, cy - hr, cx + hr, cy + hr), -86f, (sweep - 8f).coerceAtLeast(.5f), false, Paint(AA).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = sw * .16f; color = Color.argb(120, 255, 255, 255) })
        }
    }

    // ——— le verre ———
    private fun slope(x0: Float): Float { val x = maxOf(x0, .04f); return Math.pow(1 - Math.pow((1 - x).toDouble(), 4.0), -.75).toFloat() * Math.pow((1 - x).toDouble(), 3.0).toFloat() }
    private val S0 = slope(.04f)

    /** Une plaque de verre posée sur la scène, à l'endroit rr : réfraction + reflets + liseré. */
    private fun pane(out: Canvas, s: Scene, rr: RectF, rad: Float, k: Float, tint: Int = 0, tintA: Int = 0, mag: Float = 0f, veil: Int = 34) {
        val x0 = rr.left.toInt().coerceAtLeast(0); val y0 = rr.top.toInt().coerceAtLeast(0)
        val x1 = Math.ceil(rr.right.toDouble()).toInt().coerceAtMost(s.W); val y1 = Math.ceil(rr.bottom.toDouble()).toInt().coerceAtMost(s.H)
        val pw = x1 - x0; val ph = y1 - y0; if (pw < 6 || ph < 6) return
        val r = minOf(rad, minOf(pw, ph) / 2f); val bz = minOf(24f * k, minOf(pw, ph) / 2f); val S = 19f * k
        val W = s.W; val H = s.H; val f = s.frost; val px = IntArray(pw * ph); val hw = pw / 2f; val hh = ph / 2f
        fun samp(fx0: Float, fy0: Float, sh: Int): Int {
            val fx = fx0.coerceIn(0f, W - 1f); val fy = fy0.coerceIn(0f, H - 1f)
            val xa = fx.toInt(); val ya = fy.toInt(); val xb = minOf(xa + 1, W - 1); val yb = minOf(ya + 1, H - 1); val ax = fx - xa; val ay = fy - ya
            val t = ((f[ya * W + xa] shr sh) and 255) * (1 - ax) + ((f[ya * W + xb] shr sh) and 255) * ax
            val b = ((f[yb * W + xa] shr sh) and 255) * (1 - ax) + ((f[yb * W + xb] shr sh) and 255) * ax
            return (t * (1 - ay) + b * ay).toInt()
        }
        for (j in 0 until ph) {
            val py = j + .5f - hh
            for (i in 0 until pw) {
                val pxx = i + .5f - hw
                val qx = Math.abs(pxx) - (hw - r); val qy = Math.abs(py) - (hh - r); val ox = maxOf(qx, 0f); val oy = maxOf(qy, 0f)
                val ins = -(Math.hypot(ox.toDouble(), oy.toDouble()).toFloat() + minOf(maxOf(qx, qy), 0f) - r)
                if (ins < -1.5f) continue
                val gx = x0 + i; val gy = y0 + j
                var dx = 0f; var dy = 0f
                if (ins < bz) {
                    var nx: Float; var ny: Float
                    if (qx > 0f && qy > 0f) { val l = Math.hypot(ox.toDouble(), oy.toDouble()).toFloat().takeIf { it > 0f } ?: 1f; nx = ox / l; ny = oy / l } else if (qx > qy) { nx = 1f; ny = 0f } else { nx = 0f; ny = 1f }
                    if (pxx < 0) nx = -nx; if (py < 0) ny = -ny
                    val m = slope(maxOf(ins, 0f) / bz) / S0 * S; dx = -nx * m; dy = -ny * m
                }
                if (mag > 0f) { dx -= pxx * mag; dy -= py * mag }
                px[j * pw + i] = if (dx == 0f && dy == 0f) f[gy * W + gx] or (0xFF shl 24)
                    else Color.argb(255, samp(gx + dx, gy + dy, 16), samp(gx + dx * .9f, gy + dy * .9f, 8), samp(gx + dx * .8f, gy + dy * .8f, 0))
            }
        }
        val pb = Bitmap.createBitmap(px, pw, ph, Bitmap.Config.ARGB_8888)
        // ombre portée douce
        out.drawRoundRect(RectF(rr.left, rr.top + 3 * k, rr.right, rr.bottom + 4 * k), r, r, Paint(AA).apply { color = Color.argb(90, 0, 6, 24); maskFilter = BlurMaskFilter(9 * k, BlurMaskFilter.Blur.NORMAL) })
        // corps du verre
        val shd = BitmapShader(pb, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setTranslate(x0.toFloat(), y0.toFloat()) }) }
        out.drawRoundRect(rr, r, r, Paint(AA or Paint.FILTER_BITMAP_FLAG).apply { shader = shd
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.4f); postConcat(ColorMatrix(floatArrayOf(1.05f, 0f, 0f, 0f, 8f, 0f, 1.05f, 0f, 0f, 8f, 0f, 0f, 1.05f, 0f, 8f, 0f, 0f, 0f, 1f, 0f))) }) })
        out.save(); out.clipPath(Path().apply { addRoundRect(rr, r, r, Path.Direction.CW) })
        out.drawRect(rr, Paint().apply { color = Color.argb(veil, 8, 12, 26) })
        if (tintA > 0) out.drawRect(rr, Paint().apply { shader = LinearGradient(rr.left, rr.top, rr.right, rr.bottom, a(tint, tintA), a(tint, tintA / 3), Shader.TileMode.CLAMP) })
        out.drawRect(rr.left, rr.top, rr.right, rr.top + rr.height() * .5f, Paint().apply { shader = LinearGradient(0f, rr.top, 0f, rr.top + rr.height() * .5f, Color.argb(48, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        out.drawRect(rr.left, rr.bottom - rr.height() * .35f, rr.right, rr.bottom, Paint().apply { shader = LinearGradient(0f, rr.bottom - rr.height() * .35f, 0f, rr.bottom, Color.TRANSPARENT, Color.argb(40, 0, 0, 0), Shader.TileMode.CLAMP) })
        out.restore()
        val i2 = 2.6f * k
        out.drawRoundRect(RectF(rr.left + i2, rr.top + i2, rr.right - i2, rr.bottom - i2), maxOf(r - i2, 0f), maxOf(r - i2, 0f), Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = 3.4f * k; color = Color.argb(26, 255, 255, 255) })
        val i1 = .7f * k
        out.drawRoundRect(RectF(rr.left + i1, rr.top + i1, rr.right - i1, rr.bottom - i1), r - i1, r - i1, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = 1.3f * k
            shader = LinearGradient(rr.left, rr.top, rr.right, rr.bottom, intArrayOf(Color.argb(245, 255, 255, 255), Color.argb(40, 255, 255, 255), Color.argb(14, 255, 255, 255), Color.argb(160, 255, 255, 255)), floatArrayOf(0f, .34f, .62f, 1f), Shader.TileMode.CLAMP) })
    }

    /** Bouton + : une goutte de verre qui grossit ce qu'il y a dessous. */
    private fun bubble(out: Canvas, s: Scene, cx: Float, cy: Float, r: Float, k: Float, tint: Int = BLUE) {
        pane(out, s, RectF(cx - r, cy - r, cx + r, cy + r), r, k, tint, 120, .22f, 10)
        out.drawOval(RectF(cx - r * .6f, cy - r * .86f, cx + r * .3f, cy - r * .22f), Paint(AA).apply { shader = RadialGradient(cx - r * .15f, cy - r * .6f, r * .55f, Color.argb(150, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        val l = r * .4f; val p = Paint(AA).apply { color = Color.WHITE; strokeWidth = 2.4f * k; strokeCap = Paint.Cap.ROUND; setShadowLayer(2 * k, 0f, .6f * k, Color.argb(80, 0, 10, 40)) }
        out.drawLine(cx - l, cy, cx + l, cy, p); out.drawLine(cx, cy - l, cx, cy + l, p)
    }

    /** Finition du widget : liseré extérieur et coins découpés proprement. */
    private fun seal(b: Bitmap, cv: Canvas, k: Float, radius: Float): Bitmap {
        val r = RectF(0f, 0f, b.width.toFloat(), b.height.toFloat()); val rad = radius * k; val i1 = .8f * k
        cv.drawRoundRect(RectF(i1, i1, r.right - i1, r.bottom - i1), rad - i1, rad - i1, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * k
            shader = LinearGradient(0f, 0f, r.right, r.bottom, intArrayOf(Color.argb(200, 255, 255, 255), Color.argb(40, 255, 255, 255), Color.argb(14, 255, 255, 255), Color.argb(120, 255, 255, 255)), floatArrayOf(0f, .32f, .62f, 1f), Shader.TileMode.CLAMP) })
        cv.drawPath(Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW); fillType = Path.FillType.INVERSE_WINDING }, Paint(AA).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        return b
    }

    private class Frame(wDp: Float, hDp: Float, val k: Float) {
        val W = (wDp * k).toInt().coerceAtLeast(40); val H = (hDp * k).toInt().coerceAtLeast(40)
        val s = Scene(W, H); val out: Bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val cv = Canvas(out)
        fun show() { s.freeze(); cv.drawBitmap(s.bmp, 0f, 0f, null) }
    }

    private val WHITE70 = Color.argb(180, 255, 255, 255)
    private fun pct(p: Float) = "${(p * 100).toInt()} %"

    /** Petit : la courbe du solde brille dans le fond, le montant est gravé dans une plaque de verre. */
    fun small(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        val acc = if (d.neg) PINK else GREEN
        aurora(f.s, k, wall, listOf(Triple(.05f, 0f, VIOLET), Triple(1f, 1f, acc), Triple(.2f, 1.1f, BLUE)))
        glowLine(f.s.cv, curve(d.ser, -4 * k, H * .2f, W + 4 * k, H * .56f), 3.2f * k, MINT, Color.WHITE, 0f, W, H)
        f.show()
        val pad = 14 * k
        pen.text(f.cv, "SOLDE", pad, pad + 10 * k, 11f, WHITE70, 700, track = .1f)
        bubble(f.cv, f.s, W - pad - 13 * k, pad + 12 * k, 14 * k, k)
        val pr = RectF(8 * k, H * .5f, W - 8 * k, H - 8 * k)
        pane(f.cv, f.s, pr, 18 * k, k)
        val z = pen.fit(d.solde, 27f, (pr.width() / k) - 24f, 700, -.03f)
        pen.text(f.cv, d.solde, pr.left + 12 * k, pr.top + pr.height() * .5f + 2 * k, z, Color.WHITE, 700, track = -.03f)
        pen.text(f.cv, "${d.mois} ${d.res}", pr.left + 12 * k, pr.bottom - 12 * k, 11.5f, if (d.neg) 0xFFFF9AAE.toInt() else 0xFF8CF5B0.toInt(), 600, maxW = pr.width() / k - 24f)
        return seal(f.out, f.cv, k, 24f)
    }

    /** Petit : les anneaux brillent, une pastille de verre passe dessus avec les pourcentages. */
    fun ringsOnly(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        aurora(f.s, k, wall, listOf(Triple(.1f, .1f, d.rings[0].c), Triple(.95f, .3f, d.rings[1].c), Triple(.5f, 1.1f, d.rings[2].c)))
        val outer = minOf(W, H) * .37f
        rings(f.s.cv, W / 2, H * .43f, outer, d.rings, outer * .25f, 2.5f * k, true)
        f.show()
        val pr = RectF(10 * k, H - 46 * k, W - 10 * k, H - 10 * k)
        pane(f.cv, f.s, pr, pr.height() / 2, k)
        val third = pr.width() / 3
        d.rings.forEachIndexed { j, ri -> pen.text(f.cv, "${(ri.p * 100).toInt()}%", pr.left + third * j + third / 2, pr.centerY() + 5 * k, 14f, ri.c, 700, Paint.Align.CENTER) }
        return seal(f.out, f.cv, k, 24f)
    }

    /** Moyen : anneaux dans le fond, plaque de verre avec les trois objectifs. */
    fun medium(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        aurora(f.s, k, wall, listOf(Triple(.05f, .9f, d.rings[0].c), Triple(.5f, -.1f, d.rings[1].c), Triple(1f, .9f, d.rings[2].c)))
        val pad = 15 * k; val outer = (H - pad * 2) / 2f
        rings(f.s.cv, pad + outer, H / 2, outer, d.rings, outer * .24f, 2.5f * k, true)
        f.show()
        val pr = RectF(pad + outer * 1.72f, 9 * k, W - 9 * k, H - 9 * k)
        pane(f.cv, f.s, pr, 20 * k, k)
        val rowH = (pr.height() - 16 * k) / 3f; val x0 = pr.left + 14 * k; val colW = pr.width() / k - 28f
        d.rings.forEachIndexed { j, ri ->
            val top = pr.top + 8 * k + rowH * j
            pen.text(f.cv, ri.k.uppercase(), x0, top + 13 * k, 10.5f, ri.c, 700, maxW = colW * .62f, track = .06f)
            pen.text(f.cv, pct(ri.p), pr.right - 14 * k, top + 13 * k, 11f, WHITE70, 600, Paint.Align.RIGHT)
            pen.text(f.cv, ri.cur, x0, top + 32 * k, 17f, Color.WHITE, 700, maxW = colW * .55f, track = -.02f)
            pen.text(f.cv, " / ${ri.max}", x0 + pen.width(ri.cur, 17f, 700, -.02f), top + 32 * k, 12.5f, Color.argb(150, 255, 255, 255), 500, maxW = colW * .45f)
        }
        return seal(f.out, f.cv, k, 24f)
    }

    /** Moyen : bandes de couleur gains / dépenses / invest. dans le fond, le résultat du mois sur le verre. */
    fun month(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        val res = if (d.neg) PINK else GREEN
        aurora(f.s, k, wall, listOf(Triple(.9f, .1f, BLUE), Triple(.1f, 1f, res)))
        val num = { s: String -> s.replace(Regex("[^0-9,]"), "").replace(',', '.').toFloatOrNull() ?: 0f }
        val vals = listOf(num(d.gain) to GREEN, num(d.dep) to PINK, num(d.inv) to CYAN)
        val tot = vals.sumOf { it.first.toDouble() }.toFloat().takeIf { it > 0f } ?: 1f
        // bandes diagonales proportionnelles, larges et lumineuses
        f.s.cv.save(); f.s.cv.rotate(-16f, W / 2, H / 2)
        var x = W * .30f; val span = W * .9f
        vals.forEach { (v, col) ->
            val w = span * v / tot
            if (w > 1f) { f.s.cv.drawRect(x, -H, x + w, H * 2, Paint(AA).apply { shader = LinearGradient(x, 0f, x + w, 0f, a(col, 235), a(col, 150), Shader.TileMode.CLAMP) })
                f.s.cv.drawRect(x, -H, x + 2 * k, H * 2, Paint().apply { color = Color.argb(90, 255, 255, 255) }) }
            x += w
        }
        f.s.cv.restore()
        f.show()
        val pr = RectF(9 * k, 9 * k, W * .6f, H - 9 * k)
        pane(f.cv, f.s, pr, 20 * k, k, veil = 70)
        val x0 = pr.left + 14 * k
        pen.text(f.cv, d.mois.uppercase(), x0, pr.top + 20 * k, 11f, WHITE70, 700, track = .1f)
        val z = pen.fit(d.res, 28f, pr.width() / k - 28f, 700, -.03f)
        pen.text(f.cv, d.res, x0, pr.top + 22 * k + z * k, z, if (d.neg) 0xFFFF8A9E.toInt() else 0xFF7CF2A2.toInt(), 700, track = -.03f)
        val ly = pr.top + 30 * k + z * k
        listOf(Triple("Gains", d.gain, GREEN), Triple("Dépenses", d.dep, PINK), Triple("Invest.", d.inv, CYAN)).forEachIndexed { j, (l, v, col) ->
            val y = ly + 18 * k * (j + 1) - 4 * k
            if (y > pr.bottom - 6 * k) return@forEachIndexed
            f.cv.drawCircle(x0 + 4 * k, y - 4 * k, 4 * k, Paint(AA).apply { color = col })
            pen.text(f.cv, l, x0 + 13 * k, y, 12f, WHITE70, 600)
            pen.text(f.cv, v, pr.right - 14 * k, y, 12.5f, Color.WHITE, 700, Paint.Align.RIGHT)
        }
        bubble(f.cv, f.s, W - 25 * k, 25 * k, 15 * k, k)
        return seal(f.out, f.cv, k, 24f)
    }

    /** Grand : la courbe du solde traverse le fond, trois plaques de verre empilées. */
    fun large(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        aurora(f.s, k, wall, listOf(Triple(0f, 0f, VIOLET), Triple(1f, .25f, BLUE), Triple(.3f, .62f, MINT), Triple(1f, 1f, VIOLET)))
        glowLine(f.s.cv, curve(d.ser, -4 * k, H * .06f, W + 4 * k, H * .46f), 3.6f * k, MINT, Color.WHITE, 0f, W, H * .62f)
        f.show()
        val m = 10 * k
        pen.text(f.cv, "SOLDE ACTUEL", m + 6 * k, 24 * k, 11f, WHITE70, 700, track = .1f)
        bubble(f.cv, f.s, W - m - 16 * k, m + 16 * k, 16 * k, k)
        val p1 = RectF(m, 40 * k, W * .74f, 40 * k + 84 * k)
        pane(f.cv, f.s, p1, 20 * k, k)
        val z = pen.fit(d.solde, 32f, p1.width() / k - 28f, 700, -.035f)
        pen.text(f.cv, d.solde, p1.left + 14 * k, p1.top + 8 * k + z * k, z, Color.WHITE, 700, track = -.035f)
        if (d.delta.isNotEmpty()) pen.text(f.cv, d.delta, p1.left + 14 * k, p1.bottom - 14 * k, 11.5f, WHITE70, 600, maxW = p1.width() / k - 28f)
        val ry = H * .52f
        val p2 = RectF(m, ry, W - m, ry + 52 * k)
        pane(f.cv, f.s, p2, p2.height() / 2, k)
        val cell = (p2.width() - 16 * k) / 3f
        d.rings.forEachIndexed { j, ri ->
            val x = p2.left + 8 * k + cell * j; val rr = 14 * k; val cy = p2.centerY()
            rings(f.cv, x + 8 * k + rr, cy, rr, listOf(ri), 4.6f * k, 0f, false)
            pen.text(f.cv, ri.k, x + 16 * k + rr * 2, cy - 3 * k, 10.5f, ri.c, 700, maxW = cell / k - 46f)
            pen.text(f.cv, pct(ri.p), x + 16 * k + rr * 2, cy + 13 * k, 13.5f, Color.WHITE, 700)
        }
        val p3 = RectF(m, p2.bottom + 8 * k, W - m, H - m)
        if (p3.height() > 40 * k) {
            pane(f.cv, f.s, p3, 20 * k, k, veil = 60)
            val n = d.recent.size.coerceAtMost(((p3.height() - 12 * k) / (36 * k)).toInt())
            val rowH = if (n > 0) (p3.height() - 12 * k) / n else 0f
            d.recent.take(n).forEachIndexed { j, mv ->
                val cy = p3.top + 6 * k + rowH * j + rowH / 2; val sz = 13 * k
                f.cv.drawCircle(p3.left + 14 * k + sz, cy, sz, Paint(AA).apply { color = a(mv.c, 80) })
                f.cv.drawCircle(p3.left + 14 * k + sz, cy, sz - .5f * k, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = k; color = Color.argb(90, 255, 255, 255) })
                pen.text(f.cv, mv.n.take(1).uppercase(), p3.left + 14 * k + sz, cy + 4.5f * k, 12.5f, mv.c, 700, Paint.Align.CENTER)
                val vw = pen.width(mv.v, 13.5f, 600)
                pen.text(f.cv, mv.n, p3.left + 22 * k + sz * 2, cy - 1 * k, 13.5f, Color.WHITE, 500, maxW = (p3.width() - vw) / k - 80f)
                pen.text(f.cv, mv.d, p3.left + 22 * k + sz * 2, cy + 13 * k, 11f, Color.argb(150, 255, 255, 255), 500)
                pen.text(f.cv, mv.v, p3.right - 14 * k, cy + 5 * k, 13.5f, if (mv.g) 0xFF7CF2A2.toInt() else Color.WHITE, 600, Paint.Align.RIGHT)
            }
            if (!d.has) pen.text(f.cv, "Ouvre Argent une fois pour remplir le widget", p3.centerX(), p3.centerY(), 12f, WHITE70, 500, Paint.Align.CENTER)
        }
        return seal(f.out, f.cv, k, 26f)
    }

    /** Grand : six mois en barres lumineuses dans le fond, le verre par-dessus. */
    fun bars(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Frame(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat()
        aurora(f.s, k, wall, listOf(Triple(.9f, .1f, GREEN), Triple(.05f, .9f, PINK), Triple(.6f, .6f, BLUE)))
        val ms = d.mon.ifEmpty { listOf(WData.Mo("", 0f, 0f, 0f, 0f)) }
        val pad = 16 * k; val top = H * .28f; val bottom = H - 60 * k; val mid = top + (bottom - top) * .56f
        val up = mid - top; val down = bottom - mid
        val mx = ms.maxOf { maxOf(it.g, it.d + it.i) }.takeIf { it > 0f } ?: 1f
        val slot = (W - pad * 2) / ms.size; val bw = minOf(slot * .5f, 26 * k); val rr = bw / 2.4f
        val cv = f.s.cv
        cv.drawLine(pad, mid, W - pad, mid, Paint().apply { color = Color.argb(50, 255, 255, 255); strokeWidth = k })
        ms.forEachIndexed { j, mo ->
            val cx = pad + slot * j + slot / 2; val al = if (j == ms.size - 1) 255 else 190
            val gh = (up * mo.g / mx).coerceAtLeast(2 * k); val dh = (down * (mo.d + mo.i) / mx * 1.3f).coerceIn(2 * k, down + 40 * k)
            listOf(RectF(cx - bw / 2, mid - gh, cx + bw / 2, mid - 2 * k) to GREEN, RectF(cx - bw / 2, mid + 2 * k, cx + bw / 2, mid + dh) to PINK).forEach { (rc, col) ->
                cv.drawRoundRect(rc, rr, rr, Paint(AA).apply { color = a(col, 140); maskFilter = BlurMaskFilter(bw * .5f, BlurMaskFilter.Blur.NORMAL) })
                cv.drawRoundRect(rc, rr, rr, Paint(AA).apply { shader = LinearGradient(rc.left, 0f, rc.right, 0f, a(col, al), a(col, al * 3 / 4), Shader.TileMode.CLAMP) })
                cv.drawRoundRect(RectF(rc.left + bw * .18f, rc.top + 3 * k, rc.left + bw * .32f, rc.bottom - 3 * k), bw * .1f, bw * .1f, Paint(AA).apply { color = Color.argb(80, 255, 255, 255) })
            }
        }
        f.show()
        ms.forEachIndexed { j, mo -> val last = j == ms.size - 1; pen.text(f.cv, mo.m, pad + slot * j + slot / 2, H - 48 * k, 11f, if (last) Color.WHITE else WHITE70, if (last) 700 else 500, Paint.Align.CENTER) }
        val p1 = RectF(10 * k, 10 * k, W - 10 * k, 10 * k + 78 * k)
        pane(f.cv, f.s, p1, 22 * k, k)
        pen.text(f.cv, "SIX DERNIERS MOIS", p1.left + 14 * k, p1.top + 20 * k, 11f, WHITE70, 700, track = .1f)
        pen.text(f.cv, d.solde, p1.left + 14 * k, p1.top + 50 * k, 26f, Color.WHITE, 700, track = -.03f)
        pen.text(f.cv, "${d.mois} ${d.res}", p1.left + 14 * k, p1.bottom - 10 * k, 11.5f, if (d.neg) 0xFFFF8A9E.toInt() else 0xFF7CF2A2.toInt(), 600)
        bubble(f.cv, f.s, p1.right - 26 * k, p1.centerY(), 16 * k, k)
        val p2 = RectF(10 * k, H - 38 * k, W - 10 * k, H - 10 * k)
        pane(f.cv, f.s, p2, p2.height() / 2, k)
        val third = (p2.width() - 24 * k) / 3
        listOf("Gains" to GREEN, "Dépenses" to PINK, "Invest." to CYAN).forEachIndexed { j, (l, col) ->
            val lx = p2.left + 14 * k + third * j
            f.cv.drawCircle(lx + 4 * k, p2.centerY(), 4 * k, Paint(AA).apply { color = col })
            pen.text(f.cv, l, lx + 13 * k, p2.centerY() + 4 * k, 11.5f, Color.WHITE, 600)
        }
        return seal(f.out, f.cv, k, 26f)
    }
}
