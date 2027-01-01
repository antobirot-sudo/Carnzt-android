package app.sobre;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Événements et historique, gardés sur le téléphone. */
final class Store {
    private final SharedPreferences p;
    Store(Context c) { p = c.getSharedPreferences("store", Context.MODE_PRIVATE); }

    Set<String> events() { return new HashSet<String>(p.getStringSet("events", new HashSet<String>())); }
    List<String> upcoming() {
        String from = Plan.key(Plan.shift(Calendar.getInstance(), -1));
        List<String> l = new ArrayList<String>();
        for (String e : events()) if (e.compareTo(from) >= 0) l.add(e);
        Collections.sort(l);
        return l;
    }
    boolean free() { return Plan.active(events(), Calendar.getInstance()); }

    String add(String day, String name) {
        Set<String> all = events();
        String no = Plan.refusal(all, day, Plan.key(Calendar.getInstance()));
        if (no != null) return no;
        all.add(day + "|" + name);
        p.edit().putStringSet("events", all).apply();
        return null;
    }
    /** Seuls les événements à venir s'annulent. */
    void cancel(String entry) {
        if (entry.substring(0, 10).compareTo(Plan.key(Calendar.getInstance())) <= 0) return;
        Set<String> all = events();
        all.remove(entry);
        p.edit().putStringSet("events", all).apply();
    }

    // Historique : "ig", "dm" (secondes), "block", "bonus" (compteurs), "on" (jour suivi)
    int get(String day, String what) { return p.getInt(day + ":" + what, 0); }
    void add(String what) {
        String k = Plan.key(Calendar.getInstance()) + ":" + what;
        p.edit().putInt(k, p.getInt(k, 0) + 1).apply();
    }
    void seen() {
        String k = Plan.key(Calendar.getInstance()) + ":on";
        if (p.getInt(k, 0) == 0) p.edit().putInt(k, 1).apply();
    }

    Stats stats() {
        Stats s = new Stats();
        Calendar today = Calendar.getInstance();
        Set<String> ev = events();
        String[] names = {"D", "L", "M", "M", "J", "V", "S"};
        for (int i = 0; i < 7; i++) {
            Calendar d = Plan.shift(today, i - 6);
            s.week[i] = get(Plan.key(d), "ig") / 60;
            s.days[i] = names[d.get(Calendar.DAY_OF_WEEK) - 1];
            s.blocksWeek += get(Plan.key(d), "block");
            s.bonusWeek += get(Plan.key(d), "bonus");
            s.messagesWeek += get(Plan.key(d), "dm") / 60;
        }
        s.today = get(Plan.key(today), "ig") / 60;
        s.blocksToday = get(Plan.key(today), "block");
        for (String k : p.getAll().keySet()) if (k.endsWith(":block")) s.blocksTotal += p.getInt(k, 0);
        for (String e : ev) if (e.compareTo(Plan.key(today)) <= 0) s.events++;
        // Jours terminés d'affilée sous la limite ; les jours d'événement ne comptent pas
        for (int i = 1; i < 2000; i++) {
            String d = Plan.key(Plan.shift(today, -i));
            if (Plan.has(ev, d)) continue;
            if (get(d, "on") == 0 || get(d, "ig") > Rules.LIMIT) break;
            s.streak++;
        }
        return s;
    }

    static final class Stats {
        int[] week = new int[7];
        String[] days = new String[7];
        int today, streak, blocksToday, blocksWeek, blocksTotal, bonusWeek, messagesWeek, events;
    }
}
