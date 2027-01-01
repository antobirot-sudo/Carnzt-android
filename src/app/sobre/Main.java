package app.sobre;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.DatePicker;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class Main extends Activity {
    private static final int HOME = 0, EVENTS = 1, STATS = 2;
    private int tab = HOME;

    @Override protected void onResume() {
        super.onResume();
        // Aperçus visuels avec des données d'exemple : rien n'est enregistré
        String preview = getIntent().getStringExtra("apercu");
        if ("explorer".equals(preview)) { setContentView(Screens.explore(this)); return; }
        if ("limite".equals(preview) || "attente".equals(preview)) {
            Screens.Limit s = new Screens.Limit(this, null, null, null);
            s.update(false, "attente".equals(preview), 187);
            setContentView(s.view);
            return;
        }
        if ("evenements".equals(preview)) tab = EVENTS;
        if ("stats".equals(preview)) tab = STATS;
        render();
    }

    @Override public void onBackPressed() {
        if (tab == HOME) super.onBackPressed();
        else { tab = HOME; render(); }
    }

    private void render() {
        String preview = getIntent().getStringExtra("apercu");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.CREAM);
        View page;
        if (tab == EVENTS) page = events(preview != null);
        else if (tab == STATS) page = Pages.stats(this, preview != null ? sample() : new Store(this).stats());
        else page = home();
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setBackground(Ui.round(this, Ui.CARD, 32));
        bar.setElevation(Ui.dp(this, 3));
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        pill(bar, "Événements", EVENTS);
        pill(bar, "Statistiques", STATS);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.setMargins(Ui.dp(this, 24), Ui.dp(this, 6), Ui.dp(this, 24), Ui.dp(this, 14));
        root.addView(bar, p);
        setContentView(root);
    }

    /** Toucher l'onglet ouvert ramène à l'accueil. */
    private void pill(LinearLayout bar, String label, final int to) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(14);
        t.setTypeface(Ui.sans(this, 600));
        t.setGravity(Gravity.CENTER);
        t.setTextColor(tab == to ? Ui.CARD : Ui.INK);
        if (tab == to) t.setBackground(Ui.round(this, Ui.TERRA, 26));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { tab = tab == to ? HOME : to; render(); }
        });
        bar.addView(t, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
    }

    private View events(boolean preview) {
        final Store store = new Store(this);
        List<String> list = store.upcoming();
        String today = Plan.key(Calendar.getInstance());
        if (preview) {
            list = new ArrayList<String>();
            list.add(Plan.key(Plan.shift(Calendar.getInstance(), 2)) + "|Soirée chez Léo");
        }
        return Pages.events(this, list, today, new Pages.Actions() {
            public void pickDate(final String name) {
                Calendar t = Plan.shift(Calendar.getInstance(), 1);
                DatePickerDialog d = new DatePickerDialog(Main.this, new DatePickerDialog.OnDateSetListener() {
                    public void onDateSet(DatePicker v, int y, int m, int day) {
                        Calendar c = Calendar.getInstance();
                        c.set(y, m, day);
                        String no = store.add(Plan.key(c), name);
                        if (no != null) Toast.makeText(Main.this, no, Toast.LENGTH_LONG).show();
                        render();
                    }
                }, t.get(Calendar.YEAR), t.get(Calendar.MONTH), t.get(Calendar.DAY_OF_MONTH));
                d.getDatePicker().setMinDate(t.getTimeInMillis() - 1000);
                d.show();
            }
            public void cancel(String entry) {
                store.cancel(entry);
                Toast.makeText(Main.this, "Événement annulé", Toast.LENGTH_SHORT).show();
                render();
            }
        });
    }

    private View home() {
        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean on = enabled != null && enabled.contains(getPackageName() + "/");
        Day d = new Day(this);
        boolean free = new Store(this).free();
        int left = Math.max(0, d.allowed() - d.used());

        LinearLayout l = Ui.column(this);
        Ui.text(this, l, "Sobre", 40, Ui.INK, Ui.italic(this));
        TextView status = Ui.text(this, l, on ? "●  Actif" : "●  Inactif", 13, on ? 0xFF4F7A52 : Ui.TERRA, Ui.sans(this, 600));
        status.setPadding(0, 0, 0, 0);
        Ring ring = new Ring(this);
        if (free) ring.set(1f, "Libre", "jour d'événement");
        else ring.set(left / (float) d.allowed(), String.valueOf((left + 59) / 60), "minutes restantes");
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, 236), Ui.dp(this, 236));
        p.topMargin = p.bottomMargin = Ui.dp(this, 16);
        l.addView(ring, p);
        Ui.card(this, l, "Reels, Shorts, Explorer", "Bloqués, appli et web. Un reel reçu en DM.");
        Ui.card(this, l, "30 min d'Instagram par jour", "Les messages ne comptent pas.");
        Ui.card(this, l, "Une rallonge de 5 min", "Après 5 min d'attente, une fois.");
        if (!on) Ui.button(this, l, "Activer Sobre", true, new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        Ui.button(this, l, "Copier le diagnostic", false, new View.OnClickListener() {
            public void onClick(View v) {
                String log = getSharedPreferences("diag", MODE_PRIVATE).getString("log", "vide");
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("sobre", log));
                Toast.makeText(Main.this, "Copié", Toast.LENGTH_SHORT).show();
            }
        });
        return Ui.page(this, l);
    }

    private static Store.Stats sample() {
        Store.Stats s = new Store.Stats();
        s.week = new int[] {42, 28, 30, 19, 35, 24, 12};
        s.days = new String[] {"S", "D", "L", "M", "M", "J", "V"};
        s.today = 12; s.streak = 3; s.blocksToday = 4; s.blocksWeek = 37;
        s.blocksTotal = 112; s.bonusWeek = 2; s.messagesWeek = 51; s.events = 1;
        return s;
    }
}
