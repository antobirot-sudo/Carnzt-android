package app.sobre;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Set;

/** Règles des événements. Java pur, testable. Une entrée : "yyyy-MM-dd|nom". */
final class Plan {
    static final int PER_WEEK = 2;
    static final int END_HOUR = 6;   // le lendemain matin

    static String key(Calendar c) { return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime()); }

    static Calendar shift(Calendar c, int days) {
        Calendar d = (Calendar) c.clone();
        d.add(Calendar.DAY_OF_MONTH, days);
        return d;
    }
    static Calendar parse(String key) {
        String[] p = key.substring(0, 10).split("-");
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 12, 0);
        return c;
    }
    private static String monday(String key) {
        Calendar c = parse(key);
        c.add(Calendar.DAY_OF_MONTH, -((c.get(Calendar.DAY_OF_WEEK) + 5) % 7));
        return key(c);
    }
    static boolean has(Set<String> all, String day) {
        for (String e : all) if (e.startsWith(day)) return true;
        return false;
    }
    /** null si l'ajout est permis, sinon la raison. */
    static String refusal(Set<String> all, String day, String today) {
        if (day.compareTo(today) <= 0) return "Trop tard : un événement se programme la veille au plus tard.";
        if (has(all, day)) return "Ce jour est déjà programmé.";
        int n = 0;
        for (String e : all) if (monday(e).equals(monday(day))) n++;
        return n >= PER_WEEK ? "Déjà " + PER_WEEK + " événements cette semaine-là." : null;
    }
    static boolean active(Set<String> all, Calendar now) {
        return has(all, key(now))
                || (now.get(Calendar.HOUR_OF_DAY) < END_HOUR && has(all, key(shift(now, -1))));
    }
}
