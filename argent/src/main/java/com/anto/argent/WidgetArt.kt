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
 * Widgets sobres : une carte sombre unie, un filet fin, de la typographie et trois couleurs de données.
 * Aucun effet, aucun fond d'écran : lisibles partout, rapides à dessiner.
 */
object Art {
    private val fonts = HashMap<Int, Typeface>()
    private fun tf(c: Context, w: Int): Typeface = fonts.getOrPut(w) {
        runCatching { Typeface.createFromAsset(c.assets, if (w >= 600) "fonts/inter-700.otf" else "fonts/inter-500.otf") }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, if (w >= 600) Typeface.BOLD else Typeface.NORMAL)
    }
    private const val AA = Paint.ANTI_ALIAS_FLAG
    private const val BG = 0xFF111215.toInt(); private const val FG = 0xFFF5F5F7.toInt(); private const val SUB = 0xFF8E8E93.toInt()
    private const val LINE = 0x1FFFFFFF; private const val GREEN = 0xFF30D158.toInt(); private const val RED = 0xFFFF453A.toInt()
    private fun a(c: Int, al: Int) = Color.argb(al.coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))

    private class Pen(val c: Context, val k: Float) {
        fun dp(v: Float) = v * k
        fun text(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, w: Int, align: Paint.Align = Paint.Align.LEFT, maxW: Float = 0f, track: Float = 0f) {
            val p = TextPaint(AA or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = tf(c, w); textSize = dp(size); this.color = color; textAlign = align; letterSpacing = track }
            val t = if (maxW > 0) TextUtils.ellipsize(s, p, dp(maxW), TextUtils.TruncateAt.END).toString() else s
            cv.drawText(t, x, y, p)
        }
        fun width(s: String, size: Float, w: Int, track: Float = 0f): Float = TextPaint(AA).apply { typeface = tf(c, w); textSize = dp(size); letterSpacing = track }.measureText(s)
        fun fit(s: String, start: Float, maxW: Float, w: Int, track: Float): Float { var z = start; while (z > 12f && width(s, z, w, track) > dp(maxW)) z -= 1f; return z }
    }

    private class Card(wDp: Float, hDp: Float, val k: Float, radius: Float = 24f) {
        val W = (wDp * k).toInt().coerceAtLeast(40); val H = (hDp * k).toInt().coerceAtLeast(40)
        val bmp: Bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp)
        init {
            val rr = radius * k
            cv.drawRoundRect(RectF(0f, 0f, W.toFloat(), H.toFloat()), rr, rr, Paint(AA).apply { color = BG })
            cv.drawRoundRect(RectF(.5f * k, .5f * k, W - .5f * k, H - .5f * k), rr, rr, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = k; color = LINE })
        }
    }

    private fun pct(p: Float) = "${(p * 100).toInt()} %"
    private fun hair(cv: Canvas, x1: Float, x2: Float, y: Float, k: Float) = cv.drawLine(x1, y, x2, y, Paint().apply { color = 0x1AFFFFFF; strokeWidth = k })

    private fun curve(ser: FloatArray, l: Float, t: Float, r: Float, b: Float): Path {
        val n = ser.size.coerceAtLeast(2); val v = if (ser.size >= 2) ser else floatArrayOf(0f, 0f)
        val mn = v.min(); val mx = v.max(); val sp = (mx - mn).takeIf { it > 0f } ?: 1f
        val xs = FloatArray(n) { l + (r - l) * it / (n - 1) }; val ys = FloatArray(n) { b - (v[it] - mn) / sp * (b - t) }
        return Path().apply { moveTo(xs[0], ys[0]); for (i in 1 until n) { val m = (xs[i - 1] + xs[i]) / 2; cubicTo(m, ys[i - 1], m, ys[i], xs[i], ys[i]) } }
    }

    private fun spark(cv: Canvas, ser: FloatArray, l: Float, t: Float, r: Float, b: Float, col: Int, k: Float) {
        val p = curve(ser, l, t, r, b)
        cv.drawPath(Path(p).apply { lineTo(r, b + 6 * k); lineTo(l, b + 6 * k); close() }, Paint(AA).apply { shader = LinearGradient(0f, t, 0f, b + 6 * k, a(col, 46), a(col, 0), Shader.TileMode.CLAMP) })
        cv.drawPath(p, Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = 2f * k; color = col; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
    }

    private fun rings(cv: Canvas, cx: Float, cy: Float, outer: Float, list: List<WData.Ring>, sw: Float, gap: Float) {
        list.forEachIndexed { j, r ->
            val rad = outer - sw / 2 - j * (sw + gap); if (rad <= sw) return@forEachIndexed
            val box = RectF(cx - rad, cy - rad, cx + rad, cy + rad)
            val base = Paint(AA).apply { style = Paint.Style.STROKE; strokeWidth = sw; strokeCap = Paint.Cap.ROUND }
            cv.drawArc(box, 0f, 360f, false, Paint(base).apply { color = a(r.c, 52) })
            cv.drawArc(box, -90f, (r.p.coerceIn(0f, 1f) * 360f).coerceAtLeast(1.5f), false, Paint(base).apply { color = r.c })
        }
    }

    /** Bouton « + » : un cercle au filet fin, un plus. Zone de toucher gérée par la mise en page (54 dp, en haut à droite). */
    private fun plus(cv: Canvas, cx: Float, cy: Float, k: Float) {
        cv.drawCircle(cx, cy, 14 * k, Paint(AA).apply { color = 0x14FFFFFF })
        val p = Paint(AA).apply { color = FG; strokeWidth = 1.8f * k; strokeCap = Paint.Cap.ROUND }
        cv.drawLine(cx - 5 * k, cy, cx + 5 * k, cy, p); cv.drawLine(cx, cy - 5 * k, cx, cy + 5 * k, p)
    }

    private fun resCol(d: WData) = if (d.neg) RED else GREEN

    /** Petit : solde, résultat du mois, courbe discrète. */
    fun small(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Card(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat(); val pad = 16 * k
        pen.text(f.cv, "Solde", pad, pad + 11 * k, 13f, SUB, 500)
        plus(f.cv, W - pad - 6 * k, pad + 6 * k, k)
        spark(f.cv, d.ser, pad, H * .36f, W - pad, H * .54f, resCol(d), k)
        val z = pen.fit(d.solde, 28f, (W - pad * 2) / k, 700, -.03f)
        pen.text(f.cv, d.solde, pad, H - pad - 22 * k, z, FG, 700, track = -.03f)
        pen.text(f.cv, "${d.mois} ${d.res}".trim(), pad, H - pad - 2 * k, 12f, resCol(d), 600, maxW = (W - pad * 2) / k)
        return f.bmp
    }

    /** Objectifs : trois anneaux nets et leurs montants. (Gardé aussi pour l'ancien widget « Anneaux ».) */
    fun medium(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Card(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat(); val pad = 16 * k
        val outer = (H - pad * 2) / 2f
        rings(f.cv, pad + outer, H / 2, outer, d.rings, outer * .2f, outer * .06f)
        val x0 = pad + outer * 2 + 22 * k; val x1 = W - pad
        val rowH = (H - pad * 2) / 3f
        d.rings.forEachIndexed { j, ri ->
            val top = pad + rowH * j; val mid = top + rowH / 2
            f.cv.drawCircle(x0 + 3.5f * k, mid - 6 * k, 3.5f * k, Paint(AA).apply { color = ri.c })
            pen.text(f.cv, ri.k, x0 + 14 * k, mid - 2 * k, 12.5f, SUB, 500, maxW = (x1 - x0) / k * .55f)
            pen.text(f.cv, pct(ri.p), x1, mid - 2 * k, 12.5f, FG, 700, Paint.Align.RIGHT)
            pen.text(f.cv, ri.cur, x0 + 14 * k, mid + 15 * k, 15f, FG, 700, maxW = (x1 - x0) / k * .5f, track = -.01f)
            pen.text(f.cv, " / ${ri.max}", x0 + 14 * k + pen.width(ri.cur, 15f, 700, -.01f), mid + 15 * k, 12f, SUB, 500, maxW = (x1 - x0) / k * .4f)
            if (j < 2) hair(f.cv, x0, x1, top + rowH, k)
        }
        return f.bmp
    }

    /** Tableau de bord : solde, courbe, objectifs, derniers mouvements. */
    fun large(c: Context, d: WData, wDp: Float, hDp: Float, k: Float, wall: Bitmap? = null): Bitmap {
        val f = Card(wDp, hDp, k); val pen = Pen(c, k); val W = f.W.toFloat(); val H = f.H.toFloat(); val pad = 18 * k
        pen.text(f.cv, "Solde actuel", pad, pad + 11 * k, 13f, SUB, 500)
        plus(f.cv, W - pad - 6 * k, pad + 6 * k, k)
        val z = pen.fit(d.solde, 36f, (W - pad * 2) / k, 700, -.035f)
        pen.text(f.cv, d.solde, pad, pad + 20 * k + z * k, z, FG, 700, track = -.035f)
        val y1 = pad + 26 * k + z * k
        if (d.delta.isNotEmpty()) pen.text(f.cv, d.delta, pad, y1 + 8 * k, 12f, resCol(d), 600, maxW = (W - pad * 2) / k)
        val sTop = y1 + 22 * k; val sBot = sTop + maxOf(28 * k, H * .12f)
        spark(f.cv, d.ser, pad, sTop, W - pad, sBot, resCol(d), k)
        var y = sBot + 18 * k
        hair(f.cv, pad, W - pad, y, k)
        // objectifs : trois colonnes, un trait de progression
        val cell = (W - pad * 2) / 3f
        d.rings.forEachIndexed { j, ri ->
            val x = pad + cell * j; val bw = cell - 12 * k
            pen.text(f.cv, ri.k, x, y + 22 * k, 11.5f, SUB, 500, maxW = bw / k)
            pen.text(f.cv, pct(ri.p), x, y + 44 * k, 18f, FG, 700, track = -.02f)
            f.cv.drawRoundRect(RectF(x, y + 54 * k, x + bw, y + 58 * k), 2 * k, 2 * k, Paint(AA).apply { color = a(ri.c, 52) })
            f.cv.drawRoundRect(RectF(x, y + 54 * k, x + bw * ri.p.coerceIn(.02f, 1f), y + 58 * k), 2 * k, 2 * k, Paint(AA).apply { color = ri.c })
        }
        y += 72 * k
        hair(f.cv, pad, W - pad, y, k)
        val rows = ((H - y - pad + 4 * k) / (40 * k)).toInt().coerceAtMost(d.recent.size)
        if (rows > 0) {
            val rh = (H - y - pad + 4 * k) / rows
            d.recent.take(rows).forEachIndexed { j, mv ->
                val top = y + rh * j; val mid = top + rh / 2
                val vw = pen.width(mv.v, 13.5f, 600)
                pen.text(f.cv, mv.n, pad, mid - 1 * k, 13.5f, FG, 500, maxW = (W - pad * 2 - vw) / k - 12f)
                pen.text(f.cv, mv.d, pad, mid + 14 * k, 11f, SUB, 500)
                pen.text(f.cv, mv.v, W - pad, mid + 5 * k, 13.5f, if (mv.g) GREEN else FG, 600, Paint.Align.RIGHT)
            }
        } else if (!d.has) pen.text(f.cv, "Ouvre Argent une fois pour remplir le widget", W / 2, H - pad - 8 * k, 12f, SUB, 500, Paint.Align.CENTER)
        return f.bmp
    }
}
