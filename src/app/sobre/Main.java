package app.sobre;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class Main extends Activity {
    @Override protected void onResume() {
        super.onResume();
        // Aperçus visuels : aucun effet sur le compteur
        String preview = getIntent().getStringExtra("apercu");
        if ("explorer".equals(preview)) { setContentView(Screens.explore(this)); return; }
        if (preview != null) {
            Screens.Limit s = new Screens.Limit(this, null, null, null);
            s.update(false, "attente".equals(preview), 187);
            setContentView(s.view);
            return;
        }

        String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean on = enabled != null && enabled.contains(getPackageName() + "/");
        Day d = new Day(this);
        int left = Math.max(0, d.allowed() - d.used());

        LinearLayout l = Ui.column(this);
        Ui.text(this, l, "Sobre", 40, Ui.INK, Ui.italic(this));
        TextView status = Ui.text(this, l, on ? "●  Actif" : "●  Inactif", 13, on ? 0xFF4F7A52 : Ui.TERRA, Ui.sans(this, 600));
        status.setPadding(0, 0, 0, 0);
        Ring ring = new Ring(this);
        ring.set(left / (float) d.allowed(), String.valueOf((left + 59) / 60), "minutes restantes");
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
        setContentView(Ui.page(this, l));
    }
}
