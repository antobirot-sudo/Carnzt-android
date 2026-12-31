package app.sobre;

import android.accessibilityservice.AccessibilityService;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Guard extends AccessibilityService {
    private static final String IG = "com.instagram.android";
    private static final int NONE = 0, EXPLORE = 1, LIMIT = 2;

    private final Handler handler = new Handler();
    private Day day;
    private WindowManager wm;
    private View overlay;
    private int overlayKind = NONE;
    private Rect overlayRect = new Rect();
    private TextView waitText;
    private Button bonusButton;
    private boolean fromDm = false;   // dernier écran vu = messagerie
    private boolean inReel = false;
    private int reelIndex = -1;
    private long reelSince, lastBack, lastDump;

    private final Runnable clock = new Runnable() {
        public void run() {
            try { tick(); } catch (RuntimeException ignored) {}
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onServiceConnected() {
        day = new Day(this);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        handler.removeCallbacks(clock);
        handler.post(clock);
    }
    @Override public void onInterrupt() {}
    @Override public void onDestroy() { handler.removeCallbacks(clock); hide(); super.onDestroy(); }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (day == null) return;
        AccessibilityNodeInfo root = instagram();
        if (root == null) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_SCROLLED && inReel) swipe(e);
        check(root);
    }

    private AccessibilityNodeInfo instagram() {
        AccessibilityNodeInfo r = getRootInActiveWindow();
        if (is(r, IG)) return r;
        // Toucher notre écran de blocage le rend "actif" : on regarde alors dessous
        if (is(r, getPackageName())) {
            for (AccessibilityWindowInfo w : getWindows()) {
                if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo n = w.getRoot();
                return is(n, IG) ? n : null;
            }
        }
        return null;
    }
    private static boolean is(AccessibilityNodeInfo n, String pkg) {
        return n != null && n.getPackageName() != null && pkg.contentEquals(n.getPackageName());
    }

    private void tick() {
        AccessibilityNodeInfo root = instagram();
        boolean on = ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive();
        if (root == null || !on) { hide(); return; }
        if (!isDm(root) && !day.over()) day.tick();
        check(root);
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
        if (!dm && day.over()) { showLimit(); inReel = false; return; }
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
        LinearLayout l = Ui.column(this);
        Ui.text(this, l, "Pas d'Explorer.", 24, Ui.ICE);
        Ui.text(this, l, "Cherche ce que tu es venu chercher.", 16, 0xFFFFFFFF);
        overlayRect = r;
        show(l, EXPLORE, r);
    }

    private void showLimit() {
        if (overlayKind != LIMIT) {
            hide();
            LinearLayout l = Ui.column(this);
            Ui.text(this, l, "Temps écoulé.", 30, Ui.ICE);
            Ui.text(this, l, "Seuls les messages restent jusqu'à demain.", 16, 0xFFFFFFFF);
            waitText = Ui.text(this, l, "", 16, 0xFFFFFFFF);
            Ui.button(this, l, "Aller aux messages", true, new View.OnClickListener() {
                public void onClick(View v) { toMessages(); }
            });
            Ui.button(this, l, "Fermer Instagram", false, new View.OnClickListener() {
                public void onClick(View v) { hide(); performGlobalAction(GLOBAL_ACTION_HOME); }
            });
            bonusButton = Ui.button(this, l, "", false, new View.OnClickListener() {
                public void onClick(View v) {
                    if (!day.waiting()) day.startWait();
                    else if (day.waitLeft() == 0) { day.takeBonus(); hide(); return; }
                    refresh();
                }
            });
            show(l, LIMIT, null);
        }
        refresh();
    }

    private void refresh() {
        if (day.bonusTaken()) {
            waitText.setText("Ta rallonge du jour est utilisée.");
            bonusButton.setVisibility(View.GONE);
            return;
        }
        bonusButton.setVisibility(View.VISIBLE);
        if (!day.waiting()) {
            waitText.setText("Je te le déconseille : 5 minutes de plus ne t'apporteront rien.");
            bonusButton.setText("Demander +5 min (5 min d'attente)");
            bonusButton.setEnabled(true);
        } else if (day.waitLeft() > 0) {
            int s = day.waitLeft();
            waitText.setText("Je te le déconseille. Pose le téléphone, l'envie va passer.");
            bonusButton.setText(String.format("Attends %d:%02d", s / 60, s % 60));
            bonusButton.setEnabled(false);
        } else {
            waitText.setText("Dernière fois que je te le dis : tu ferais mieux de fermer.");
            bonusButton.setText("Prendre quand même +5 min");
            bonusButton.setEnabled(true);
        }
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
        String line = (isReel(root) ? "REEL " : isDm(root) ? "DM " : "AUTRE ") + ids;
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
