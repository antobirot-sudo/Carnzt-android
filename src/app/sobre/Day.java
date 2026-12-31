package app.sobre;

import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Compteur du jour. */
final class Day {
    private final SharedPreferences p;
    Day(Context c) { p = c.getSharedPreferences("day", Context.MODE_PRIVATE); }

    private void roll() {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        if (!today.equals(p.getString("date", ""))) p.edit().clear().putString("date", today).apply();
    }
    int used() { roll(); return p.getInt("used", 0); }
    void tick() { int u = used(); p.edit().putInt("used", u + 1).apply(); }
    boolean bonusTaken() { roll(); return p.getBoolean("bonus", false); }
    int allowed() { return Rules.LIMIT + (bonusTaken() ? Rules.BONUS : 0); }
    boolean over() { return used() >= allowed(); }
    void startWait() { roll(); if (p.getLong("wait", 0) == 0) p.edit().putLong("wait", System.currentTimeMillis()).apply(); }
    boolean waiting() { roll(); return p.getLong("wait", 0) != 0; }
    int waitLeft() {
        long s = (System.currentTimeMillis() - p.getLong("wait", 0)) / 1000;
        return (int) Math.max(0, Rules.WAIT - s);
    }
    void takeBonus() {
        if (waiting() && waitLeft() == 0 && !bonusTaken()) p.edit().putBoolean("bonus", true).apply();
    }
}
