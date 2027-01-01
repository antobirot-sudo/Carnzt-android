package app.sobre;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Guard extends AccessibilityService {
    private static final String IG = "com.instagram.android";
    private static final String YT = "com.google.android.youtube";
    /** Navigateurs surveillés : paquet et identifiant de la barre d'adresse. */
    private static final String[][] BROWSERS = {
        {"com.android.chrome", "url_bar"},
        {"com.sec.android.app.sbrowser", "location_bar_edit_text"},
        {"com.brave.browser", "url_bar"},
        {"com.microsoft.emmx", "url_bar"},
        {"org.mozilla.firefox", "mozac_browser_toolbar_url_view"},
    };
    private static final int NONE = 0, EXPLORE = 1, LIMIT = 2;

    private final Handler handler = new Handler();
    private Day day;
    private Store store;
    private WindowManager wm;
    private View overlay;
    private int overlayKind = NONE;
    private Rect overlayRect = new Rect();
    private Screens.Limit limit;
    private boolean fromDm = false;   // dernier écran vu = messagerie
    private boolean inReel = false;
    private int reelIndex = -1;
    private long reelSince, lastBack, lastDump;
    private String limitFor = "";      // appli visée par l'écran de limite
    private String webPackage = "";    // dernier navigateur lu
    private int webKind = Web.OTHER;

    private final Runnable clock = new Runnable() {
        public void run() {
            try { tick(); } catch (RuntimeException ignored) {}
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onServiceConnected() {
        day = new Day(this);
        store = new Store(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        handler.removeCallbacks(clock);
        handler.post(clock);
    }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { handler.removeCallbacks(clock); hide(); super.onDestroy(); }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (day == null) return;
        AccessibilityNodeInfo root = watched();
        if (root == null) return;
        if (is(root, IG) && e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED && inReel) swipe(e);
        route(root);
    }

    private void route(AccessibilityNodeInfo root) {
        if (store.free()) {   // jour d'événement : rien n'est bloqué
            hide();
            inReel = false;
            if (!is(root, IG) && !is(root, YT)) readBar(root);
            return;
        }
        if (is(root, IG)) check(root);
        else {
            inReel = false;
            if (is(root, YT)) youtube(root); else web(root);
        }
    }

    private static String[] browser(CharSequence pkg) {
        for (String[] b : BROWSERS) if (b[0].contentEquals(pkg)) return b;
        return null;
    }
    private static boolean isWatched(AccessibilityNodeInfo n) {
        if (n == null || n.getPackageName() == null) return false;
        CharSequence p = n.getPackageName();
        return IG.contentEquals(p) || YT.contentEquals(p) || browser(p) != null;
    }

    /** L'écran d'une appli surveillée, ou null. */
    private AccessibilityNodeInfo watched() {
        AccessibilityNodeInfo r = getRootInActiveWindow();
        if (isWatched(r)) return r;
        // Toucher notre écran de blocage le rend "actif" : on regarde alors dessous
        if (is(r, getPackageName())) {
            for (AccessibilityWindowInfo w : getWindows()) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo n = w.getRoot();
                return isWatched(n) ? n : null;
            }
        }
        return null;
    }
    private AccessibilityNodeInfo instagram() {
        AccessibilityNodeInfo r = watched();
        return r != null && is(r, IG) ? r : null;
    }
    private static boolean is(AccessibilityNodeInfo n, String pkg) {
        return n != null && n.getPackageName() != null && pkg.contentEquals(n.getPackageName());
    }

    private void tick() {
        store.seen();
        AccessibilityNodeInfo root = watched();
        boolean on = ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive();
        if (root == null || !on) { hide(); return; }
        route(root);
        // Le temps compte sur Instagram (appli et web), hors messages
        boolean counts = is(root, IG) ? !isDm(root)
                : webPackage.contentEquals(root.getPackageName()) && webKind == Web.INSTAGRAM;
        if (is(root, IG) && !counts) store.add("dm");
        if (counts) store.add("ig");
        if (counts && !store.free() && !day.over()) day.tick();
    }

    /** YouTube : le lecteur de Shorts renvoie en arrière. */
    private void youtube(AccessibilityNodeInfo root) {
        hide();
        dump(root);
        for (String id : new String[] {"reel_recycler", "reel_player_page_container", "reel_watch_player"}) {
            List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(YT + ":id/" + id);
            if (l == null) continue;
            for (AccessibilityNodeInfo n : l) if (n.isVisibleToUser()) { goBack("shorts"); return; }
        }
    }

    /** Lit l'adresse : 1 lue, 0 barre masquée (dernier état gardé), -1 inconnue ou en cours de saisie. */
    private int readBar(AccessibilityNodeInfo root) {
        String pkg = root.getPackageName().toString();
        String[] b = browser(pkg);
        if (b == null) return -1;
        List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + b[1]);
        AccessibilityNodeInfo bar = l == null || l.isEmpty() ? null : l.get(0);
        if (bar != null && bar.isFocused()) return -1;
        if (bar != null && bar.getText() != null) {
            webPackage = pkg;
            webKind = Web.kind(bar.getText().toString());
            return 1;
        }
        return pkg.equals(webPackage) ? 0 : -1;
    }

    /** Navigateur : Shorts, Reels et Explorer en version web, et limite Instagram. */
    private void web(AccessibilityNodeInfo root) {
        int read = readBar(root);
        if (read < 0) { hide(); return; }
        if (webKind == Web.BLOCKED) {
            hide();
            if (read == 1) goBack("web");
        } else if (webKind == Web.INSTAGRAM && day.over()) showLimit(root.getPackageName().toString());
        else hide();
    }

    private void goBack(String why) {
        long now = SystemClock.uptimeMillis();
        if (now - lastBack < 900) return;
        lastBack = now;
        Log.i("Sobre", "bloque " + why);
        store.add("block");
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    private void open(String pkg, String url) {
        hide();
        webKind = Web.OTHER;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) { performGlobalAction(GLOBAL_ACTION_HOME); }
    }

    private AccessibilityNodeInfo find(AccessibilityNodeInfo root, String... ids) {
        for (String id : ids) {
            List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByViewId(IG + ":id/" + id);
            if (l == null) continue;
            for (AccessibilityNodeInfo n : l) if (n.isVisibleToUser()) return n;
        }
        return null;
    }
    private boolean selected(AccessibilityNodeInfo n) {
        if (n == null) return false;
        if (n.isSelected()) return true;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo c = n.getChild(i);
            if (c != null && c.isSelected()) return true;
        }
        return false;
    }
    private boolean isReel(AccessibilityNodeInfo root) {
        return find(root, "clips_viewer_view_pager", "clips_viewer_video_layout") != null;
    }
    private boolean isDm(AccessibilityNodeInfo root) {
        if (isReel(root)) return false;
        return find(root, "row_thread_composer_edittext", "direct_thread_header", "message_list",
                "inbox_refreshable_thread_list_recyclerview", "direct_inbox_action_bar") != null
                || selected(find(root, "direct_tab"));
    }

    private void check(AccessibilityNodeInfo root) {
        dump(root);
        boolean reel = isReel(root);
        boolean dm = isDm(root);
        if (dm) fromDm = true;
        else if (!reel && (selected(find(root, "feed_tab")) || selected(find(root, "search_tab"))
                || selected(find(root, "profile_tab")))) fromDm = false;

        // Limite du jour : seule la messagerie reste
        if (!dm && day.over()) { showLimit(IG); inReel = false; return; }
        if (overlayKind == LIMIT) hide();

        if (reel) {
            boolean tab = selected(find(root, "clips_tab"));
            if (tab || !fromDm) { inReel = false; back(root); return; }
            if (!inReel) { inReel = true; reelIndex = -1; reelSince = SystemClock.uptimeMillis(); }
        } else inReel = false;

        explore(root);
    }

    /** Reel reçu en message : un seul, le swipe renvoie en arrière. */
    private void swipe(AccessibilityEvent e) {
        CharSequence cls = e.getClassName();
        if (cls == null || !cls.toString().contains("ViewPager")) return;
        int index = e.getFromIndex();
        if (index < 0) return;
        if (reelIndex < 0 || SystemClock.uptimeMillis() - reelSince < 700) { reelIndex = index; return; }
        if (index != reelIndex) { inReel = false; back(instagram()); }
    }

    private void back(AccessibilityNodeInfo root) {
        long now = SystemClock.uptimeMillis();
        if (now - lastBack < 900) return;
        lastBack = now;
        store.add("block");
        // Depuis l'onglet Reels, on revient à l'accueil ; sinon, retour
        if (root != null && selected(find(root, "clips_tab"))) {
            AccessibilityNodeInfo home = find(root, "feed_tab");
            if (home != null && home.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return;
        }
        performGlobalAction(GLOBAL_ACTION_BACK);
    }

    /** Masque la grille Explorer, la barre de recherche reste accessible. */
    private void explore(AccessibilityNodeInfo root) {
        AccessibilityNodeInfo tab = find(root, "search_tab");
        AccessibilityNodeInfo bar = find(root, "action_bar_search_edit_text");
        AccessibilityNodeInfo bottom = find(root, "tab_bar");
        if (tab == null || bar == null || bottom == null || !selected(tab) || bar.isFocused()) {
            if (overlayKind == EXPLORE) hide();
            return;
        }
        Rect a = new Rect(), b = new Rect();
        bar.getBoundsInScreen(a);
        bottom.getBoundsInScreen(b);
        Rect r = new Rect(0, a.bottom + Ui.dp(this, 12), getResources().getDisplayMetrics().widthPixels, b.top);
        if (r.height() <= 0 || (overlayKind == EXPLORE && r.equals(overlayRect))) return;
        hide();
        if (overlayKind != EXPLORE) store.add("block");
        overlayRect = r;
        show(Screens.explore(this), EXPLORE, r);
    }

    private void showLimit(final String pkg) {
        if (overlayKind != LIMIT || !pkg.equals(limitFor)) {
            hide();
            limitFor = pkg;
            final boolean app = IG.equals(pkg);
            limit = new Screens.Limit(this, new View.OnClickListener() {
                public void onClick(View v) {
                    if (app) toMessages(); else open(pkg, "https://www.instagram.com/direct/inbox/");
                }
            }, new View.OnClickListener() {
                public void onClick(View v) {
                    if (app) { hide(); performGlobalAction(GLOBAL_ACTION_HOME); }
                    else open(pkg, "https://www.google.com/");
                }
            }, new View.OnClickListener() {
                public void onClick(View v) {
                    if (!day.waiting()) day.startWait();
                    else if (day.waitLeft() == 0) { day.takeBonus(); store.add("bonus"); hide(); return; }
                    refresh();
                }
            });
            show(limit.view, LIMIT, null);
        }
        refresh();
    }

    private void refresh() {
        limit.update(day.bonusTaken(), day.waiting(), day.waitLeft());
    }

    private void toMessages() {
        AccessibilityNodeInfo root = instagram();
        if (root == null) return;
        AccessibilityNodeInfo n = find(root, "direct_tab", "action_bar_inbox_button");
        if (n == null) { performGlobalAction(GLOBAL_ACTION_BACK); return; }
        while (n != null && !n.isClickable()) n = n.getParent();
        if (n != null) n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }

    private void show(View v, int kind, Rect r) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                -1, r == null ? -1 : r.height(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.OPAQUE);
        p.gravity = Gravity.TOP;
        p.y = r == null ? 0 : r.top;
        wm.addView(v, p);
        overlay = v;
        overlayKind = kind;
    }
    private void hide() {
        if (overlay != null) wm.removeView(overlay);
        overlay = null;
        overlayKind = NONE;
    }

    /** Garde les identifiants d'écran (jamais le texte) pour corriger la détection. */
    private void dump(AccessibilityNodeInfo root) {
        long now = SystemClock.uptimeMillis();
        if (now - lastDump < 3000) return;
        lastDump = now;
        Set<String> ids = new LinkedHashSet<String>();
        walk(root, ids, 0);
        String line = root.getPackageName() + " " + (isReel(root) ? "REEL " : isDm(root) ? "DM " : "AUTRE ") + ids;
        android.content.SharedPreferences p = getSharedPreferences("diag", MODE_PRIVATE);
        String all = line + "\n\n" + p.getString("log", "");
        p.edit().putString("log", all.substring(0, Math.min(all.length(), 12000))).apply();
    }
    private void walk(AccessibilityNodeInfo n, Set<String> out, int depth) {
        if (n == null || depth > 30 || out.size() > 80) return;
        String id = n.getViewIdResourceName();
        if (id != null && n.isVisibleToUser()) out.add(id.substring(id.indexOf('/') + 1) + (n.isSelected() ? "*" : ""));
        for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), out, depth + 1);
    }
}
