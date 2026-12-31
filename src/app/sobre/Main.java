package app.sobre;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

public class Main extends Activity {
    @Override protected void onResume() {
        super.onResume();
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        boolean on = s != null && s.contains(getPackageName() + "/");
        Day d = new Day(this);
        LinearLayout l = Ui.column(this);
        Ui.text(this, l, "Sobre", 34, Ui.ICE);
        Ui.text(this, l, on ? "Actif" : "Inactif : active-moi", 18, 0xFFFFFFFF);
        Ui.text(this, l, (d.used() / 60) + " / " + (d.allowed() / 60) + " min aujourd'hui", 24, 0xFFFFFFFF);
        Ui.text(this, l, "Sans Reels ni Explorer. 30 min par jour, une rallonge de 5 min.\nRègles fixes.", 14, Ui.ICE);
        if (!on) Ui.button(this, l, "Ouvrir l'accessibilité", true, new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        Ui.button(this, l, "Copier le diagnostic", false, new View.OnClickListener() {
            public void onClick(View v) {
                String log = getSharedPreferences("diag", MODE_PRIVATE).getString("log", "vide");
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("sobre", log));
                Toast.makeText(Main.this, "Copié", Toast.LENGTH_SHORT).show();
            }
        });
        setContentView(l);
    }
}
