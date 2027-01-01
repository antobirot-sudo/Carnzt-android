package app.sobre;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/** Pages Événements et Statistiques. */
final class Pages {
    interface Actions {
        void pickDate(String name);
        void cancel(String entry);
    }

    static View events(Context c, List<String> list, String today, final Actions a) {
        LinearLayout l = Ui.column(c);
        Ui.text(c, l, "Événements", 34, Ui.INK, Ui.italic(c));
        Ui.text(c, l, "Tout est débloqué ce jour-là, jusqu'à 6 h le lendemain.\nÀ programmer la veille au plus tard, 2 par semaine.", 13, Ui.SOFT, Ui.sans(c, 400));
        final EditText name = new EditText(c);
        name.setHint("Nom (ex. Soirée chez Léo)");
        name.setSingleLine(true);
        name.setTextSize(15);
        name.setTextColor(Ui.INK);
        name.setHintTextColor(Ui.SOFT);
        name.setTypeface(Ui.sans(c, 400));
        name.setBackground(Ui.round(c, Ui.CARD, 22));
        name.setPadding(Ui.dp(c, 18), Ui.dp(c, 15), Ui.dp(c, 18), Ui.dp(c, 15));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Ui.dp(c, 14);
        l.addView(name, p);
        Ui.button(c, l, "Choisir la date", true, new View.OnClickListener() {
            public void onClick(View v) {
                String n = name.getText().toString().replace("|", " ").trim();
                if (a != null) a.pickDate(n.length() == 0 ? "Soirée" : n);
            }
        });
        if (list.isEmpty()) Ui.text(c, l, "Rien de prévu.", 17, Ui.SOFT, Ui.italic(c));
        SimpleDateFormat nice = new SimpleDateFormat("EEEE d MMMM", Locale.FRANCE);
        for (final String e : list) {
            boolean later = e.substring(0, 10).compareTo(today) > 0;
            Ui.card(c, l, e.substring(11), nice.format(Plan.parse(e).getTime())
                    + (later ? "  ·  toucher pour annuler" : "  ·  en cours"));
            if (later) l.getChildAt(l.getChildCount() - 1).setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { if (a != null) a.cancel(e); }
            });
        }
        return Ui.page(c, l);
    }

    static View stats(Context c, Store.Stats s) {
        LinearLayout l = Ui.column(c);
        Ui.text(c, l, "Statistiques", 34, Ui.INK, Ui.italic(c));
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Ui.round(c, Ui.CARD, 22));
        box.setElevation(Ui.dp(c, 1));
        box.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 10));
        Ui.text(c, box, "Instagram, 7 derniers jours (min)", 13, Ui.SOFT, Ui.sans(c, 500));
        box.addView(new Bars(c, s.week, s.days), new LinearLayout.LayoutParams(-1, Ui.dp(c, 150)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Ui.dp(c, 12);
        l.addView(box, p);
        int sum = 0;
        for (int n : s.week) sum += n;
        row(c, l, String.valueOf(s.today), "min aujourd'hui", String.valueOf(sum / 7), "min par jour en moyenne");
        row(c, l, String.valueOf(s.streak), "jours d'affilée sous 30 min", String.valueOf(s.messagesWeek), "min de messages sur 7 jours");
        row(c, l, String.valueOf(s.blocksToday), "blocages aujourd'hui", String.valueOf(s.blocksWeek), "blocages sur 7 jours");
        row(c, l, String.valueOf(s.bonusWeek), "rallonges sur 7 jours", String.valueOf(s.events), "événements passés ou en cours");
        Ui.text(c, l, s.blocksTotal + " blocages depuis le début", 14, Ui.TERRA, Ui.italic(c));
        return Ui.page(c, l);
    }

    private static void row(Context c, LinearLayout in, String a, String at, String b, String bt) {
        LinearLayout r = new LinearLayout(c);
        tile(c, r, a, at, 0);
        tile(c, r, b, bt, Ui.dp(c, 10));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = Ui.dp(c, 10);
        in.addView(r, p);
    }
    private static void tile(Context c, LinearLayout row, String big, String small, int gap) {
        LinearLayout t = new LinearLayout(c);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(c, Ui.CARD, 22));
        t.setElevation(Ui.dp(c, 1));
        t.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 10));
        TextView n = Ui.text(c, t, big, 30, Ui.INK, Ui.serif(c));
        n.setPadding(0, 0, 0, 0);
        Ui.text(c, t, small, 12, Ui.SOFT, Ui.sans(c, 400)).setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.leftMargin = gap;
        row.addView(t, p);
    }
}
