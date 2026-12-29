package com.star4droid.star2d.ui.a11y;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;

/**
 * The help and navigation bubble for TalkBack users. It is added on top of every screen of the app (to the window's
 * own view: no "draw over other apps" permission, no change to the screens), and opens a list of helpers, each with
 * a short explanation that TalkBack reads with its name.
 */
final class AssistBubble {
    private AssistBubble() {}

    static void attach(Activity a) {
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewById(R.id.a11y_bubble);
        if (old != null) { old.bringToFront(); return; }
        SharedPreferences p = A11y.prefs(a);
        int size = Ui.dp(a, p.getBoolean(A11y.K_BIG, false) ? 72 : 58);
        FrameLayout b = new FrameLayout(a);
        b.setId(R.id.a11y_bubble);
        b.setTag(A11y.OWN);
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x55FFFFFF),
                Ui.rounded(Ui.ACCENT, size / 2, 0xCCFFFFFF, Ui.dp(a, 2)), null));
        b.setElevation(Ui.dp(a, 16));
        ImageView ic = new ImageView(a);
        ic.setImageResource(R.drawable.flm_accessibility_filled);
        ic.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        ic.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        b.addView(ic, new FrameLayout.LayoutParams(size / 2, size / 2, Gravity.CENTER));
        b.setContentDescription(Tr.t("a11y_bubble_desc", "Help and navigation bubble. Double-tap to open its helpers."));
        A11y.button(b);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> menu(a));
        drag(a, b, size);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size, Gravity.TOP | Gravity.START);
        decor.addView(b, lp);
        b.post(() -> place(a, b, size));
    }

    static void detach(Activity a) {
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View old = decor.findViewById(R.id.a11y_bubble);
        if (old != null) decor.removeView(old);
    }

    /** Same place on every screen: kept as a fraction of the screen (default: lower end corner). */
    private static void place(Activity a, View b, int size) {
        View decor = a.getWindow().getDecorView();
        int w = decor.getWidth(), h = decor.getHeight();
        if (w <= 0 || h <= 0) return;
        SharedPreferences p = A11y.prefs(a);
        boolean rtl = Ui.isRtl(a);
        float fx = p.getFloat(A11y.K_BX, rtl ? 0.04f : 0.96f), fy = p.getFloat(A11y.K_BY, 0.78f);
        int m = Ui.dp(a, 12);
        b.setX(clamp(fx * w - size / 2f, m, w - size - m));
        b.setY(clamp(fy * h - size / 2f, Ui.dp(a, 48), h - size - Ui.dp(a, 56)));
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    @SuppressLint("ClickableViewAccessibility")
    private static void drag(Activity a, View b, int size) {
        final float[] st = new float[4];
        final boolean[] moved = {false};
        b.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    st[0] = e.getRawX(); st[1] = e.getRawY(); st[2] = v.getX(); st[3] = v.getY();
                    moved[0] = false;
                    return false; // let the click / ripple work
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - st[0], dy = e.getRawY() - st[1];
                    if (!moved[0] && Math.hypot(dx, dy) < Ui.dp(a, 10)) return false;
                    moved[0] = true;
                    v.setPressed(false);
                    View d = a.getWindow().getDecorView();
                    v.setX(clamp(st[2] + dx, 0, d.getWidth() - size));
                    v.setY(clamp(st[3] + dy, 0, d.getHeight() - size));
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (moved[0]) {
                        View d = a.getWindow().getDecorView();
                        A11y.prefs(a).edit().putFloat(A11y.K_BX, (v.getX() + size / 2f) / d.getWidth())
                                .putFloat(A11y.K_BY, (v.getY() + size / 2f) / d.getHeight()).apply();
                        return true;
                    }
                    return false;
                default:
                    return false;
            }
        });
    }

    // ---------------------------------------------------------------- the helpers

    private interface Act { void run(Activity a); }

    private static void menu(Activity a) {
        Object[][] items = {
                {R.drawable.flm_eye, Tr.t("a11y_a_describe", "Describe this screen"), Tr.t("a11y_ad_describe", "Says which screen this is, what it is for and what is on it."), (Act) AssistBubble::describe},
                {R.drawable.flm_location, Tr.t("a11y_a_where", "Where am I?"), Tr.t("a11y_ad_where", "The screen, and in the editor the project, the scene and the selected element."), (Act) AssistBubble::where},
                {R.drawable.flm_text_bullet_list_square, Tr.t("a11y_a_buttons", "Important buttons"), Tr.t("a11y_ad_buttons", "All the buttons of this screen in one list: choose one to press it."), (Act) AssistBubble::buttons},
                {R.drawable.flm_arrow_left, Tr.t("a11y_a_back", "Go back"), Tr.t("a11y_ad_back", "Goes back to the previous screen."), (Act) AssistBubble::back},
                {R.drawable.flm_search, Tr.t("a11y_a_search", "Find something"), Tr.t("a11y_ad_search", "Type a word to find a button or a field on this screen, or a place in the app."), (Act) AssistBubble::search},
                {R.drawable.flm_sparkle, Tr.t("a11y_a_ai", "Ask the assistant"), Tr.t("a11y_ad_ai", "Opens the AI assistant: ask how to do something, it answers in steps and can do it for you."), (Act) AssistBubble::assistant},
                {R.drawable.flm_history, Tr.t("a11y_a_recent", "What just happened?"), Tr.t("a11y_ad_recent", "Reads again the last messages of the app: saved, errors, results."), (Act) AssistBubble::recentList},
                {R.drawable.flm_games_filled, Tr.t("a11y_a_game", "Game state"), Tr.t("a11y_ad_game", "While a game runs: the texts on screen, where the elements are and the variables."), (Act) AssistBubble::game},
                {R.drawable.flm_settings, Tr.t("a11y_a_settings", "Bubble settings"), Tr.t("a11y_ad_settings", "Screen names, vibration, bubble size, or turn the bubble off."), (Act) AssistBubble::settings},
        };
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 8));
        AlertDialog d = new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(Tr.t("a11y_menu_title", "Help and navigation")).setNegativeButton(Tr.t("close", "Close"), null).create();
        for (Object[] it : items) {
            LinearLayout r = Ui.row(a);
            r.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
            r.setMinimumHeight(Ui.dp(a, 60));
            r.setBackground(Ui.ripple(0, Ui.dp(a, 10)));
            FrameLayout disc = new FrameLayout(a);
            disc.setBackground(Ui.rounded((Ui.ACCENT & 0x00FFFFFF) | 0x33000000, Ui.dp(a, 20)));
            ImageView ic = new ImageView(a);
            ic.setImageResource((Integer) it[0]);
            ic.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            disc.addView(ic, new FrameLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22), Gravity.CENTER));
            r.addView(disc, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 40)));
            LinearLayout tx = Ui.column(a);
            tx.setPadding(Ui.dp(a, 12), 0, 0, 0);
            TextView t = Ui.text(a, (String) it[1], 15, Ui.TEXT);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            tx.addView(t);
            tx.addView(Ui.text(a, (String) it[2], 12.5f, Ui.TEXT_3));
            r.addView(tx, Ui.weight(1));
            r.setContentDescription(it[1] + ". " + it[2]);
            A11y.button(r);
            Act act = (Act) it[3];
            r.setOnClickListener(v -> {
                d.dismiss();
                if (A11y.prefs(a).getBoolean(A11y.K_VIBRATE, true)) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                v.postDelayed(() -> { if (!a.isFinishing()) act.run(a); }, 250);
            });
            col.addView(r, Ui.matchWrap());
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(col);
        d.setView(sv);
        d.show();
    }

    /** Says the text now and shows it, so it can be read again word by word. */
    private static void say(Activity a, String title, String text) {
        A11y.log(text);
        TextView t = Ui.text(a, text, 15, Ui.TEXT);
        t.setPadding(Ui.dp(a, 22), Ui.dp(a, 8), Ui.dp(a, 22), Ui.dp(a, 8));
        t.setLineSpacing(0, 1.15f);
        t.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(a);
        sv.addView(t);
        new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(title).setView(sv).setPositiveButton(Tr.t("close", "Close"), null).show();
        t.postDelayed(() -> t.announceForAccessibility(text), 400);
    }

    private static void describe(Activity a) {
        say(a, Tr.t("a11y_a_describe", "Describe this screen"), ScreenInfo.describe(a));
    }

    private static void where(Activity a) {
        String screen = ScreenInfo.name(a);
        if (a instanceof com.star4droid.star2d.EditorActivity && com.star4droid.star2d.ui.Bridge.ready()) {
            com.star4droid.star2d.ui.Bridge.query(() -> {
                com.star4droid.star2d.editor.LibgdxEditor ed = com.star4droid.star2d.ui.Bridge.editor();
                if (ed == null || ed.getProject() == null) return null;
                String sel = ed.getSelectedActor() == null ? "" : ed.getSelectedActor().getName();
                return new String[]{ed.getProject().getName(), ed.getScene(), sel};
            }, r -> {
                StringBuilder b = new StringBuilder(screen);
                if (r != null) {
                    b.append(". ").append(Tr.t("a11y_project", "Project")).append(": ").append(r[0]);
                    b.append(". ").append(Tr.t("a11y_scene", "Scene")).append(": ").append(r[1]);
                    b.append(". ").append(r[2].isEmpty() ? Tr.t("a11y_no_sel", "No element is selected") : Tr.t("a11y_selected", "Selected element") + ": " + r[2]).append('.');
                } else b.append(". ").append(Tr.t("a11y_no_project", "No project is open: this is the projects list.")).append(' ');
                say(a, Tr.t("a11y_a_where", "Where am I?"), b.toString());
            });
            return;
        }
        String p = ScreenInfo.purpose(a);
        say(a, Tr.t("a11y_a_where", "Where am I?"), screen + (p.isEmpty() ? "" : ". " + p));
    }

    private static void buttons(Activity a) {
        ArrayList<ScreenInfo.Target> ts = ScreenInfo.controls(a);
        if (ts.isEmpty()) { say(a, Tr.t("a11y_a_buttons", "Important buttons"), Tr.t("a11y_no_buttons", "There are no buttons on this screen right now.")); return; }
        String[] labels = new String[ts.size()];
        for (int i = 0; i < ts.size(); i++) labels[i] = ts.get(i).label;
        new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(Tr.t("a11y_a_buttons", "Important buttons") + " (" + ts.size() + ")")
                .setItems(labels, (d, i) -> use(a, ts.get(i), true))
                .setNegativeButton(Tr.t("close", "Close"), null).show();
    }

    /** Presses a button of the screen (or puts the cursor in a text field); {@code press} false: only moves TalkBack to it. */
    private static void use(Activity a, ScreenInfo.Target t, boolean press) {
        View v = t.view;
        v.postDelayed(() -> {
            if (!v.isAttachedToWindow()) return;
            if (v instanceof EditText || !press) {
                v.requestFocus();
                v.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                if (!press) A11y.announce(a, Tr.t("a11y_found", "Found") + ": " + t.label + ". " + Tr.t("a11y_found_tip", "Double-tap to use it."));
            } else {
                A11y.announce(a, Tr.t("a11y_pressed", "Pressed") + ": " + t.label);
                v.performClick();
            }
        }, 300);
    }

    private static void back(Activity a) {
        if (a instanceof androidx.activity.ComponentActivity) ((androidx.activity.ComponentActivity) a).getOnBackPressedDispatcher().onBackPressed();
        else a.onBackPressed();
    }

    /** Places of the app that can be opened from any screen. {label, class} */
    private static Object[][] places() {
        return new Object[][]{
                {Tr.t("a11y_scr_market", "Market"), com.star4droid.star2d.suda.MarketActivity.class},
                {Tr.t("a11y_scr_community", "Community"), com.star4droid.star2d.suda.CommunityActivity.class},
                {Tr.t("a11y_scr_notifications", "Notifications"), com.star4droid.star2d.suda.NotificationsActivity.class},
                {Tr.t("a11y_scr_docs", "Documentation"), com.star4droid.star2d.docs.DocsActivity.class},
        };
    }

    private static void search(Activity a) {
        ArrayList<ScreenInfo.Target> ts = ScreenInfo.controls(a);
        Object[][] places = places();
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 18), Ui.dp(a, 6), Ui.dp(a, 18), 0);
        EditText q = Ui.input(a, "", Tr.t("a11y_search_hint", "Word to find, for example: save"));
        col.addView(q, Ui.matchWrap());
        TextView count = Ui.text(a, "", 12.5f, Ui.TEXT_3);
        count.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 4));
        count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        col.addView(count);
        LinearLayout list = Ui.column(a);
        ScrollView sv = new ScrollView(a);
        sv.addView(list);
        col.addView(sv, new LinearLayout.LayoutParams(-1, Ui.dp(a, 280)));
        AlertDialog d = new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(Tr.t("a11y_a_search", "Find something")).setView(col).setNegativeButton(Tr.t("close", "Close"), null).create();
        Runnable fill = () -> {
            list.removeAllViews();
            String w = q.getText().toString().trim().toLowerCase();
            int n = 0;
            for (ScreenInfo.Target t : ts) {
                if (!w.isEmpty() && !t.label.toLowerCase().contains(w)) continue;
                if (n++ >= 40) break;
                list.addView(resultRow(a, t.label, v -> { d.dismiss(); use(a, t, false); }));
            }
            for (Object[] p : places) {
                String l = (String) p[0];
                if (!w.isEmpty() && !l.toLowerCase().contains(w)) continue;
                n++;
                list.addView(resultRow(a, Tr.t("a11y_open", "Open") + ": " + l, v -> { d.dismiss(); a.startActivity(new Intent(a, (Class<?>) p[1])); }));
            }
            count.setText(String.format(Tr.t("a11y_results", "%d results"), n));
        };
        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) {}
            @Override public void onTextChanged(CharSequence s, int x, int y, int z) {}
            @Override public void afterTextChanged(Editable s) { fill.run(); }
        });
        fill.run();
        d.show();
    }

    private static View resultRow(Activity a, String label, View.OnClickListener l) {
        TextView t = Ui.text(a, label, 15, Ui.TEXT);
        t.setPadding(Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12));
        t.setMinHeight(Ui.dp(a, 48));
        t.setBackground(Ui.ripple(0, Ui.dp(a, 8)));
        t.setOnClickListener(l);
        A11y.button(t);
        return t;
    }

    private static void assistant(Activity a) {
        com.star4droid.star2d.ui.EditorShell sh = com.star4droid.star2d.ui.EditorShell.current;
        if (a instanceof com.star4droid.star2d.EditorActivity && sh != null) {
            try {
                sh.showAiApi();
                A11y.announce(a, Tr.t("a11y_ai_open", "The assistant is open. Write your question in its field and send it."));
                return;
            } catch (Throwable ignored) {}
        }
        say(a, Tr.t("a11y_a_ai", "Ask the assistant"), Tr.t("a11y_ai_where", "The AI assistant is in the editor. Go back to the editor, open a project, then open the bubble and choose Ask the assistant."));
    }

    private static void recentList(Activity a) {
        ArrayList<String> r = A11y.recent();
        if (r.isEmpty()) { say(a, Tr.t("a11y_a_recent", "What just happened?"), Tr.t("a11y_recent_none", "Nothing has happened yet.")); return; }
        new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(Tr.t("a11y_a_recent", "What just happened?"))
                .setItems(r.toArray(new String[0]), null)
                .setNegativeButton(Tr.t("close", "Close"), null).show();
    }

    private static void game(Activity a) {
        com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
            String s;
            try { s = com.star4droid.star2d.remote.GameSpeech.state(); } catch (Throwable t) { s = null; }
            final String text = s != null ? s : Tr.t("a11y_game_none", "No game is running. In the editor press Play to start the game, then ask again.");
            a.runOnUiThread(() -> { if (!a.isFinishing()) say(a, Tr.t("a11y_a_game", "Game state"), text); });
        });
    }

    private static void settings(Activity a) {
        SharedPreferences p = A11y.prefs(a);
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 20), Ui.dp(a, 6), Ui.dp(a, 20), 0);
        col.addView(sw(a, p, A11y.K_ANNOUNCE, true, Tr.t("a11y_s_announce", "Say the name of each screen when it opens")));
        col.addView(sw(a, p, A11y.K_VIBRATE, true, Tr.t("a11y_s_vibrate", "Vibrate when a helper is chosen")));
        SwitchCompat big = sw(a, p, A11y.K_BIG, false, Tr.t("a11y_s_big", "Bigger bubble"));
        big.setOnCheckedChangeListener((b, v) -> { p.edit().putBoolean(A11y.K_BIG, v).apply(); detach(a); attach(a); });
        col.addView(big);
        LinearLayout reset = Ui.button(a, 0, Tr.t("a11y_s_reset", "Put the bubble back in its corner"), false, v -> {
            p.edit().remove(A11y.K_BX).remove(A11y.K_BY).apply();
            detach(a);
            attach(a);
            A11y.announce(a, Tr.t("a11y_s_reset_done", "The bubble is back in the lower corner."));
        });
        col.addView(reset, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(a, 48)), a, 0, 8, 0, 0));
        LinearLayout off = Ui.button(a, 0, Tr.t("a11y_s_off", "Turn the bubble off"), false, v -> {
            A11y.setBubble(a, false);
            A11y.announce(a, Tr.t("a11y_s_off_done", "The bubble is off. To turn it on again: Settings, Help bubble."));
        });
        col.addView(off, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(a, 48)), a, 0, 8, 0, 8));
        ScrollView sv = new ScrollView(a);
        sv.addView(col);
        new AlertDialog.Builder(com.star4droid.star2d.ui.Ui.themed(a)).setTitle(Tr.t("a11y_a_settings", "Bubble settings")).setView(sv).setPositiveButton(Tr.t("close", "Close"), null).show();
    }

    private static SwitchCompat sw(Activity a, SharedPreferences p, String key, boolean def, String label) {
        SwitchCompat s = new SwitchCompat(a);
        s.setText(label);
        s.setTextColor(Ui.TEXT);
        s.setTextSize(15);
        s.setMinHeight(Ui.dp(a, 52));
        s.setChecked(p.getBoolean(key, def));
        s.setOnCheckedChangeListener((b, v) -> p.edit().putBoolean(key, v).apply());
        return s;
    }
}
