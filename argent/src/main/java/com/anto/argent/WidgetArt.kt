package com.anto.argent

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import org.json.JSONArray
import org.json.JSONObject

/** Données envoyées par l'appli (voir pushWidget dans app.js). */
class WData(o: JSONObject, val priv: Boolean, forced: String) {
    data class Goal(val id: String, val n: String, val cur: String, val max: String, val p: Float, val cap: Boolean)
    val solde: String = o.optString("solde", "—")
    // anciennes données (avant NOX) : la liste s'appelait « rings »
    val goals: List<Goal> = (o.optJSONArray("goals") ?: JSONArray()).let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { Goal(it.optString("id"), it.optString("n"), it.optString("cur"), it.optString("max"), it.optDouble("p", 0.0).toFloat(), it.optBoolean("cap")) }
    }.ifEmpty {
        (o.optJSONArray("rings") ?: JSONArray()).let { a ->
            (0 until a.length()).map { i -> a.getJSONObject(i).let { Goal(listOf("d", "i", "r").getOrElse(i) { "x" }, it.optString("k"), it.optString("cur"), it.optString("max"), it.optDouble("p", 0.0).toFloat(), i == 0) } }
        }
    }
    val goal: Goal = goals.firstOrNull { it.id == forced.ifEmpty { o.optString("wg", "i") } } ?: goals.getOrNull(1) ?: Goal("i", "Investi", "—", "—", 0f, false)

    companion object {
        fun load(c: Context): WData {
            val s = c.getSharedPreferences("widget", Context.MODE_PRIVATE)
            val o = runCatching { JSONObject(s.getString("data", "{}") ?: "{}") }.getOrDefault(JSONObject())
            return WData(o, s.getBoolean("priv", o.optBoolean("priv")), "")
        }
    }
}

object Art {
    private val faces = HashMap<String, Typeface>()
    private fun face(c: Context, file: String, w: Int, extra: String = ""): Typeface = faces.getOrPut("$file$w$extra") {
        runCatching { Typeface.Builder(c.assets, "fonts/$file").setFontVariationSettings("'wght' $w$extra").build() }.getOrNull() ?: Typeface.DEFAULT
    }
    private fun inter(c: Context, w: Int) = face(c, "inter.ttf", w)
    private fun bodoni(c: Context) = face(c, "bodoni.ttf", 500, ", 'opsz' 18")
    private fun tp(t: Typeface, size: Float, col: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = t; textSize = size; color = col }
    private fun fit(p: TextPaint, s: String, max: Float) { val w = p.measureText(s); if (w > max && w > 0) p.textSize = p.textSize * max / w }

    /** Fond : image recadrée pour remplir, coins arrondis, liseré de verre. */
    private fun base(c: Context, w: Float, h: Float, k: Float, res: Int, rim: Int): Pair<Bitmap, Canvas> {
        val b = Bitmap.createBitmap((w * k).toInt().coerceIn(1, 1000), (h * k).toInt().coerceIn(1, 1000), Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); cv.scale(b.width / w, b.height / h)
        val r = 26f; val box = RectF(0f, 0f, w, h)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val img = BitmapFactory.decodeResource(c.resources, res)
        if (img != null) {
            val s = maxOf(w / img.width, h / img.height)
            p.shader = BitmapShader(img, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setScale(s, s); postTranslate((w - img.width * s) / 2, (h - img.height * s) / 2) }) }
        } else p.color = 0xFF07101C.toInt()
        cv.drawRoundRect(box, r, r, p)
        val l = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1f; shader = LinearGradient(0f, 0f, w * .5f, h, rim, (rim and 0xFFFFFF) or 0x18000000, Shader.TileMode.CLAMP) }
        cv.drawRoundRect(RectF(.5f, .5f, w - .5f, h - .5f), r - .5f, r - .5f, l)
        return b to cv
    }

    private fun stroke(col: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; color = col; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    fun solde(c: Context, d: WData, w: Float, h: Float, k: Float): Bitmap {
        val (b, cv) = base(c, w, h, k, R.drawable.w_solde, 0x70C8E2F6)
        val u = minOf(w, h) / 170f
        cv.drawText("Solde", 15 * u, 28 * u, tp(inter(c, 600), 15 * u, 0xFFF5F9FC.toInt()))
        // œil : masque ou montre le montant sans ouvrir l'appli
        val ex = w - 24 * u; val ey = 23 * u; val s = stroke(0xFFF5F9FC.toInt(), 1.5f * u)
        val eye = Path().apply { moveTo(ex - 9 * u, ey); quadTo(ex, ey - 10.5f * u, ex + 9 * u, ey); quadTo(ex, ey + 10.5f * u, ex - 9 * u, ey); close() }
        cv.drawPath(eye, s); cv.drawCircle(ex, ey, 2.7f * u, s)
        if (d.priv) cv.drawLine(ex - 7.5f * u, ey + 7 * u, ex + 7.5f * u, ey - 7 * u, stroke(0xFFF5F9FC.toInt(), 1.7f * u))
        val t = if (d.priv) "•••• €" else d.solde
        val p = tp(bodoni(c), 27 * u, 0xFFF5F9FC.toInt()); p.setShadowLayer(8 * u, 0f, u, 0x8802101E.toInt()); fit(p, t, w * .60f)
        cv.drawText(t, 14 * u, h * .435f, p)
        return b
    }

    fun objectif(c: Context, d: WData, w: Float, h: Float, k: Float): Bitmap {
        val (b, cv) = base(c, w, h, k, R.drawable.w_obj, 0xB0FFFFFF.toInt())
        val u = minOf(w, h) / 170f; val cx = w / 2; val cy = h * .505f; val r = 44 * u; val g = d.goal
        val ink = 0xFF0B1F3C.toInt()
        val t = tp(inter(c, 600), 15 * u, ink).apply { textAlign = Paint.Align.CENTER }
        val title = if (g.cap) g.n + " · plafond" else g.n
        fit(t, title, w - 28 * u); cv.drawText(title, cx, 26 * u, t)
        cv.drawCircle(cx, cy, r, stroke(0xFFD3E2F8.toInt(), 8.5f * u))
        val p = g.p.coerceIn(0f, 1f)
        if (p > .004f) cv.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * p, false, stroke(0, 8.5f * u).apply {
            color = Color.BLACK; shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFF0B45B8.toInt(), 0xFF3F86EE.toInt(), Shader.TileMode.CLAMP) })
        val pc = Math.round(g.p * 100).toString() + " %"
        val n = tp(bodoni(c), 27 * u, ink).apply { textAlign = Paint.Align.CENTER }; fit(n, pc, r * 1.62f)
        cv.drawText(pc, cx, cy + n.textSize * .33f, n)
        val sub = if (d.priv) "•••• € sur •••• €" else g.cur + " sur " + g.max
        val q = tp(inter(c, 600), 12.5f * u, 0xFF2B4566.toInt()).apply { textAlign = Paint.Align.CENTER }; fit(q, sub, w - 26 * u)
        cv.drawText(sub, cx, h - 15 * u, q)
        return b
    }

    fun ajouter(c: Context, w: Float, h: Float, k: Float): Bitmap {
        val (b, cv) = base(c, w, h, k, R.drawable.w_add, 0x80C8E2F6.toInt())
        val u = minOf(w, h) / 170f
        cv.drawText("Ajouter", 15 * u, 28 * u, tp(inter(c, 600), 15 * u, 0xFFF5F9FC.toInt()))
        BitmapFactory.decodeResource(c.resources, R.drawable.nox_logo)?.let {
            val lw = 40 * u; val lh = lw * it.height / it.width
            cv.drawBitmap(it, null, RectF(w - 15 * u - lw, 13 * u, w - 15 * u, 13 * u + lh), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        // mêmes zones que les trois boutons posés par-dessus (w_add.xml : titre 42/170, puis trois tiers)
        val top = h * 42f / 170f; val rh = (h - top - 8 * u) / 3
        listOf("Dépense", "Gain", "Investir").forEachIndexed { i, s ->
            val cy = top + rh * (i + .5f); val cx = 31 * u; val r = minOf(16.5f * u, rh * .43f)
            val disc = Paint(Paint.ANTI_ALIAS_FLAG)
            if (i == 1) disc.shader = RadialGradient(cx - r * .3f, cy - r * .5f, r * 1.7f, 0xFFC4E4FB.toInt(), 0xFF4A93D0.toInt(), Shader.TileMode.CLAMP) else disc.color = 0x2E8CB4D7
            cv.drawCircle(cx, cy, r, disc); cv.drawCircle(cx, cy, r - .5f, stroke(0x59C8E2F6, 1f))
            val a = 6f * u; val l = stroke(Color.WHITE, 1.9f * u)
            when (i) {
                0 -> cv.drawLine(cx - a, cy, cx + a, cy, l)
                1 -> { cv.drawLine(cx - a, cy, cx + a, cy, l); cv.drawLine(cx, cy - a, cx, cy + a, l) }
                else -> cv.drawPath(Path().apply { moveTo(cx - 7 * u, cy + 4 * u); lineTo(cx - 2.6f * u, cy - .6f * u); lineTo(cx + .8f * u, cy + 2.6f * u); lineTo(cx + 6.6f * u, cy - 4 * u); moveTo(cx + 2.4f * u, cy - 4.4f * u); lineTo(cx + 6.8f * u, cy - 4.4f * u); lineTo(cx + 6.8f * u, cy) }, l)
            }
            val p = tp(inter(c, 500), 14.5f * u, 0xFFF5F9FC.toInt())
            cv.drawText(TextUtils.ellipsize(s, p, w - 74 * u, TextUtils.TruncateAt.END).toString(), 60 * u, cy + 5.2f * u, p)
            if (i < 2) cv.drawLine(60 * u, top + rh * (i + 1), w - 15 * u, top + rh * (i + 1), stroke(0x30C8E2F6, .8f))
        }
        return b
    }
}
