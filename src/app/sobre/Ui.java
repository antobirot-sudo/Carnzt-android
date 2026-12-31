package app.sobre;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Identité : crème, terracotta, Fraunces et Inter, cartes arrondies. */
final class Ui {
    static final int CREAM = Color.parseColor("#F5EFE6");
    static final int CARD = Color.parseColor("#FFFCF7");
    static final int INK = Color.parseColor("#2A211D");
    static final int SOFT = Color.parseColor("#85756A");
    static final int TERRA = Color.parseColor("#C4603F");
    static final int TRACK = Color.parseColor("#EADFD1");

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static Typeface font(Context c, String name, int weight) {
        // Typeface.Builder (API 26) appelé par réflexion : le SDK de compilation est plus ancien
        try {
            Class<?> k = Class.forName("android.graphics.Typeface$Builder");
            Object o = k.getConstructor(android.content.res.AssetManager.class, String.class)
                    .newInstance(c.getAssets(), name + ".ttf");
            k.getMethod("setFontVariationSettings", String.class).invoke(o, "'wght' " + weight);
            Typeface t = (Typeface) k.getMethod("build").invoke(o);
            return t != null ? t : Typeface.DEFAULT;
        } catch (Exception e) { return Typeface.DEFAULT; }
    }
    static Typeface serif(Context c) { return font(c, "fraunces", 400); }
    static Typeface italic(Context c) { return font(c, "fraunces_italic", 400); }
    static Typeface sans(Context c, int w) { return font(c, "inter", w); }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(c, 24), dp(c, 24), dp(c, 24), dp(c, 24));
        return l;
    }
    /** Page crème centrée, qui défile si l'écran est petit. */
    static ScrollView page(Context c, LinearLayout content) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.setBackgroundColor(CREAM);
        content.setGravity(Gravity.CENTER);
        s.addView(content, new ScrollView.LayoutParams(-1, -1));
        content.setAlpha(0f);
        content.setTranslationY(dp(c, 14));
        content.animate().alpha(1f).translationY(0).setDuration(450).start();
        return s;
    }
    static TextView text(Context c, LinearLayout in, CharSequence s, float sp, int color, Typeface f) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(c, 6), 0, dp(c, 6));
        in.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }
    static GradientDrawable round(Context c, int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(c, radius));
        return g;
    }
    static void card(Context c, LinearLayout in, String title, String sub) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setBackground(round(c, CARD, 22));
        box.setElevation(dp(c, 1));
        box.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14));
        View dot = new View(c);
        dot.setBackground(round(c, TERRA, 5));
        box.addView(dot, new LinearLayout.LayoutParams(dp(c, 10), dp(c, 10)));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(c, 14), 0, 0, 0);
        text(c, words, title, 15, INK, sans(c, 600)).setGravity(Gravity.START);
        text(c, words, sub, 13, SOFT, sans(c, 400)).setGravity(Gravity.START);
        for (int i = 0; i < words.getChildCount(); i++) words.getChildAt(i).setPadding(0, 0, 0, 0);
        box.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(c, 10);
        in.addView(box, p);
    }
    static Button button(Context c, LinearLayout in, String s, boolean main, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(15);
        b.setTypeface(sans(c, 600));
        b.setStateListAnimator(null);
        b.setTextColor(main ? CARD : INK);
        GradientDrawable g = round(c, main ? TERRA : CREAM, 28);
        if (!main) g.setStroke(dp(c, 1), TRACK);
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(c, 54));
        p.topMargin = dp(c, 12);
        in.addView(b, p);
        b.setOnClickListener(l);
        return b;
    }
}
