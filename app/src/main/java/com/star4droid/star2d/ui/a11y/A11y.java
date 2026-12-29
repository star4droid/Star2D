package com.star4droid.star2d.ui.a11y;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * Help for blind and low-vision users (TalkBack). Nothing here changes how the app looks or works for anyone else:
 * the screen fixes and the help bubble only run while TalkBack (touch exploration) is on; headings, roles and labels
 * are invisible extras that only screen readers use.
 */
public final class A11y {
    private A11y() {}

    static final String PREFS = "star2d_a11y";
    static final String K_PROMPTED = "prompted", K_BUBBLE = "bubble", K_ANNOUNCE = "announce_screens", K_VIBRATE = "vibrate",
            K_BIG = "big_bubble", K_BX = "bx", K_BY = "by";
    /** Marks views of the bubble itself, so they are never listed as buttons of the screen. */
    static final String OWN = "a11y_own";

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static WeakReference<Activity> current = new WeakReference<>(null);
    private static final ArrayList<String> recent = new ArrayList<>();

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** TalkBack (or another touch-exploring screen reader) is on. */
    public static boolean on(Context c) {
        try {
            AccessibilityManager am = (AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
            return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean bubbleEnabled(Context c) { return prefs(c).getBoolean(K_BUBBLE, false); }

    public static void setBubble(Context c, boolean on) {
        prefs(c).edit().putBoolean(K_BUBBLE, on).putBoolean(K_PROMPTED, true).apply();
        Activity a = current.get();
        if (a != null) {
            if (on) AssistBubble.attach(a);
            else AssistBubble.detach(a);
        }
    }

    public static Activity activity() { return current.get(); }

    // ---------------------------------------------------------------- small helpers (safe for everyone)

    /** Speaks a text now (only screen readers hear it) and keeps it for "What just happened?". */
    public static void announce(Context c, CharSequence text) {
        if (text == null || text.length() == 0) return;
        log(text.toString());
        Activity a = current.get();
        View v = a != null ? a.getWindow().getDecorView() : null;
        if (v != null && on(c)) v.announceForAccessibility(text);
    }

    /** Remembers a message the app showed (snack bars, results), for the bubble's "What just happened?". */
    public static synchronized void log(String text) {
        if (text == null || text.trim().isEmpty()) return;
        String t = new SimpleDateFormat("HH:mm", Locale.US).format(new Date()) + "  " + text.trim();
        recent.add(0, t);
        while (recent.size() > 20) recent.remove(recent.size() - 1);
    }

    static synchronized ArrayList<String> recent() { return new ArrayList<>(recent); }

    public static void heading(View v) {
        ViewCompat.setAccessibilityHeading(v, true);
    }

    /** What the view is said to be ("Button", "Switch"...), without changing it. */
    public static void role(View v, final String className) {
        if (ViewCompat.hasAccessibilityDelegate(v)) return;
        ViewCompat.setAccessibilityDelegate(v, new AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(className);
            }
        });
    }

    public static void button(View v) { role(v, "android.widget.Button"); }

    /** An extra action in TalkBack's actions menu (for things done with a long press or a drag). */
    public static void action(View v, String label, Runnable r) {
        ViewCompat.addAccessibilityAction(v, label, (view, args) -> { r.run(); return true; });
    }

    // ---------------------------------------------------------------- install

    public static void install(Application app) {
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityResumed(Activity a) {
                current = new WeakReference<>(a);
                if (!on(a)) return;
                watch(a);
                if (bubbleEnabled(a)) {
                    AssistBubble.attach(a);
                    if (prefs(a).getBoolean(K_ANNOUNCE, true)) H.postDelayed(() -> {
                        if (current.get() == a && !a.isFinishing()) announce(a, ScreenInfo.name(a));
                    }, 700);
                } else if (!prefs(a).getBoolean(K_PROMPTED, false) && !(a instanceof com.star4droid.star2d.MainActivity)) {
                    H.postDelayed(() -> { if (current.get() == a && !a.isFinishing()) prompt(a); }, 1200);
                }
            }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) { if (current.get() == a) current = new WeakReference<>(null); }
        });
    }

    /** Asked once, the first time the app opens with TalkBack on. */
    static void prompt(Activity a) {
        SharedPreferences p = prefs(a);
        if (p.getBoolean(K_PROMPTED, false)) return;
        p.edit().putBoolean(K_PROMPTED, true).apply();
        try {
            new androidx.appcompat.app.AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a))
                    .setTitle(com.star4droid.star2d.ui.Tr.t("a11y_prompt_title", "TalkBack"))
                    .setMessage(com.star4droid.star2d.ui.Tr.t("a11y_prompt", "We noticed TalkBack is on on your phone. Do you want to turn on the help and navigation bubble?"))
                    .setPositiveButton(com.star4droid.star2d.ui.Tr.t("a11y_yes", "Yes, turn it on"), (d, w) -> {
                        setBubble(a, true);
                        announce(a, com.star4droid.star2d.ui.Tr.t("a11y_bubble_on", "The help bubble is on. It stays on every screen. Double-tap it to open its actions."));
                    })
                    .setNegativeButton(com.star4droid.star2d.ui.Tr.t("a11y_no", "No"), (d, w) ->
                            announce(a, com.star4droid.star2d.ui.Tr.t("a11y_later", "You can turn it on later in Settings, Help bubble.")))
                    .show();
        } catch (Throwable ignored) {}
    }

    // ---------------------------------------------------------------- screen fixes (TalkBack only)

    private static final int TAG_WATCHED = com.star4droid.star2d.evo.R.id.a11y_watched;

    /** Fixes the screen's views for TalkBack after each layout change (a short pause groups many changes). */
    private static void watch(Activity a) {
        View root = a.getWindow().getDecorView();
        if (root.getTag(TAG_WATCHED) != null) {
            fix(root);
            return;
        }
        final Runnable[] pending = {null};
        ViewTreeObserver.OnGlobalLayoutListener l = () -> {
            if (!on(a)) return;
            if (pending[0] != null) H.removeCallbacks(pending[0]);
            pending[0] = () -> fix(root);
            H.postDelayed(pending[0], 350);
        };
        root.getViewTreeObserver().addOnGlobalLayoutListener(l);
        root.setTag(TAG_WATCHED, l);
        fix(root);
    }

    /**
     * Touchable views without a name get one (their tooltip, or the text inside them), clickable pictures are read
     * as buttons, and text fields without a hint are named by the text next to them.
     */
    static void fix(View v) {
        if (v.getVisibility() != View.VISIBLE || OWN.equals(v.getTag())) return;
        if ((v.isClickable() || v.isLongClickable()) && empty(v.getContentDescription()) && !(v instanceof TextView)) {
            String inner = textInside(v, 0);
            CharSequence tip = android.os.Build.VERSION.SDK_INT >= 26 ? v.getTooltipText() : null;
            if (inner.isEmpty() && !empty(tip)) v.setContentDescription(tip);
        }
        if (v instanceof ImageView && v.isClickable()) button(v);
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            if (empty(e.getHint()) && empty(e.getContentDescription()) && v.getParent() instanceof ViewGroup) {
                ViewGroup p = (ViewGroup) v.getParent();
                int i = p.indexOfChild(v);
                if (i > 0 && p.getChildAt(i - 1) instanceof TextView && !(p.getChildAt(i - 1) instanceof EditText))
                    p.getChildAt(i - 1).setLabelFor(v.getId() == View.NO_ID ? assignId(v) : v.getId());
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) fix(g.getChildAt(i));
        }
    }

    private static int assignId(View v) {
        int id = View.generateViewId();
        v.setId(id);
        return id;
    }

    static boolean empty(CharSequence s) { return s == null || s.toString().trim().isEmpty(); }

    /** The words a view shows (its own text, or its children's), for naming it. */
    static String textInside(View v, int depth) {
        if (v.getVisibility() != View.VISIBLE || depth > 6) return "";
        if (!empty(v.getContentDescription()) && depth > 0) return v.getContentDescription().toString().trim();
        if (v instanceof EditText) {
            EditText e = (EditText) v;
            return !empty(e.getText()) ? e.getText().toString() : e.getHint() == null ? "" : e.getHint().toString();
        }
        if (v instanceof TextView) return ((TextView) v).getText().toString().trim();
        if (v instanceof ViewGroup) {
            StringBuilder b = new StringBuilder();
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount() && b.length() < 160; i++) {
                String t = textInside(g.getChildAt(i), depth + 1);
                if (!t.isEmpty()) { if (b.length() > 0) b.append(", "); b.append(t); }
            }
            return b.toString();
        }
        return "";
    }
}
