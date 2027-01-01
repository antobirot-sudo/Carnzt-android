package app.sobre;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Sept jours en barres arrondies, avec la limite en pointillé discret. */
final class Bars extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] v;
    private final String[] names;

    Bars(Context c, int[] v, String[] names) { super(c); this.v = v; this.names = names; }

    @Override protected void onDraw(Canvas c) {
        Context x = getContext();
        float w = getWidth(), h = getHeight(), top = Ui.dp(x, 22), base = h - Ui.dp(x, 22);
        int limit = Rules.LIMIT / 60, max = limit;
        for (int n : v) max = Math.max(max, n);
        float y = base - (base - top) * limit / max;
        p.setColor(Ui.TRACK);
        for (float i = 0; i < w; i += Ui.dp(x, 9)) c.drawRect(i, y, i + Ui.dp(x, 4), y + Ui.dp(x, 1), p);
        float slot = w / 7, bar = Ui.dp(x, 18);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Ui.sans(x, 500));
        p.setTextSize(Ui.dp(x, 11));
        for (int i = 0; i < 7; i++) {
            float cx = slot * i + slot / 2;
            float up = Math.max(Ui.dp(x, 6), (base - top) * v[i] / max);
            p.setColor(v[i] == 0 ? Ui.TRACK : v[i] > limit ? Ui.INK : Ui.TERRA);
            c.drawRoundRect(new RectF(cx - bar / 2, base - up, cx + bar / 2, base), bar / 2, bar / 2, p);
            p.setColor(Ui.SOFT);
            c.drawText(names[i], cx, h - Ui.dp(x, 4), p);
            if (v[i] > 0) c.drawText(String.valueOf(v[i]), cx, base - up - Ui.dp(x, 6), p);
        }
    }
}
