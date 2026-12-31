package app.sobre;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int BG = Color.parseColor("#0E1524");
    static final int ICE = Color.parseColor("#BFD8FF");

    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(BG);
        l.setPadding(dp(c, 28), dp(c, 28), dp(c, 28), dp(c, 28));
        return l;
    }
    static TextView text(Context c, LinearLayout in, String s, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(c, 8), 0, dp(c, 8));
        in.addView(t);
        return t;
    }
    static Button button(Context c, LinearLayout in, String s, boolean main, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(main ? BG : ICE);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 28));
        if (main) g.setColor(ICE); else { g.setColor(BG); g.setStroke(dp(c, 1), ICE); }
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(c, 54));
        p.topMargin = dp(c, 14);
        in.addView(b, p);
        b.setOnClickListener(l);
        return b;
    }
}
