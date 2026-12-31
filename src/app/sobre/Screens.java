package app.sobre;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Écrans de blocage, partagés par le service et l'aperçu. */
final class Screens {
    static View explore(Context c) {
        LinearLayout l = Ui.column(c);
        Ui.text(c, l, "Pas d'Explorer.", 34, Ui.INK, Ui.italic(c));
        Ui.text(c, l, "Cherche ce que tu es venu chercher.", 15, Ui.SOFT, Ui.sans(c, 400));
        return Ui.page(c, l);
    }

    static final class Limit {
        final View view;
        private final Ring ring;
        private final TextView advice;
        private final Button bonus;

        Limit(Context c, View.OnClickListener messages, View.OnClickListener close, View.OnClickListener more) {
            LinearLayout l = Ui.column(c);
            Ui.text(c, l, "C'est fini\npour aujourd'hui.", 34, Ui.INK, Ui.serif(c));
            ring = new Ring(c);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(c, 210), Ui.dp(c, 210));
            p.topMargin = p.bottomMargin = Ui.dp(c, 14);
            l.addView(ring, p);
            advice = Ui.text(c, l, "", 17, Ui.TERRA, Ui.italic(c));
            Ui.button(c, l, "Aller aux messages", true, messages);
            Ui.button(c, l, "Fermer Instagram", false, close);
            bonus = Ui.button(c, l, "", false, more);
            view = Ui.page(c, l);
        }

        void update(boolean taken, boolean waiting, int left) {
            if (taken) {
                ring.set(0, "0", "minute restante");
                advice.setText("Ta rallonge du jour est utilisée.");
                bonus.setVisibility(View.GONE);
                return;
            }
            bonus.setVisibility(View.VISIBLE);
            bonus.setAlpha(1f);
            if (!waiting) {
                ring.set(0, "0", "minute restante");
                advice.setText("Je te déconseille d'en rajouter.");
                bonus.setText("Demander +5 min (5 min d'attente)");
                bonus.setEnabled(true);
            } else if (left > 0) {
                ring.set(1f - left / (float) Rules.WAIT, String.format("%d:%02d", left / 60, left % 60), "d'attente");
                advice.setText("Pose le téléphone, l'envie va passer.");
                bonus.setText("Patiente…");
                bonus.setEnabled(false);
                bonus.setAlpha(0.5f);
            } else {
                ring.set(1f, "+5", "minutes disponibles");
                advice.setText("Tu ferais mieux de fermer.");
                bonus.setText("Prendre quand même +5 min");
                bonus.setEnabled(true);
            }
        }
    }
}
