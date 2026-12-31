package app.sobre;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Anneau de temps : un grand chiffre et une courte légende au centre. */
final class Ring extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float part;
    private String big = "", small = "";

    Ring(Context c) { super(c); }

    void set(float part, String big, String small) {
        this.part = Math.max(0f, Math.min(1f, part));
        this.big = big; this.small = small;
        setContentDescription(big + " " + small);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float stroke = Ui.dp(getContext(), 14);
        float r = Math.min(w, h) / 2f - stroke;
        box.set(w / 2 - r, h / 2 - r, w / 2 + r, h / 2 + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Ui.TRACK);
        c.drawArc(box, 0, 360, false, p);
        p.setColor(Ui.TERRA);
        if (part > 0) c.drawArc(box, -90, 360 * part, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Ui.INK);
        p.setTypeface(Ui.serif(getContext()));
        p.setTextSize(r * (big.length() > 3 ? 0.55f : 0.78f));
        c.drawText(big, w / 2, h / 2 + r * 0.12f, p);
        p.setColor(Ui.SOFT);
        p.setTypeface(Ui.sans(getContext(), 500));
        p.setTextSize(r * 0.13f);
        c.drawText(small, w / 2, h / 2 + r * 0.42f, p);
    }
}
