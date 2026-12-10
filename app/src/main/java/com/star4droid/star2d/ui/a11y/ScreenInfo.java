package com.star4droid.star2d.ui.a11y;

import android.app.Activity;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.star4droid.star2d.ui.Tr;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;

/** What the help bubble says about the screen: its name, what it is for, what is on it, and its buttons. */
final class ScreenInfo {
    private ScreenInfo() {}

    /** {simple class name, key, English name, English purpose} */
    private static final String[][] SCREENS = {
            {"MainActivity", "home", "Starting", "The app is starting."},
            {"EditorActivity", "editor", "Editor", "Your projects and the scene editor: the toolbar at the top, the panels (elements, properties, events, files) and the scene canvas."},
            {"BlockEditorActivity", "blocks", "Blocks editor", "The blocks of an event: the palette of blocks, and the script area where blocks are placed one under the other."},
            {"BlockEditorLandscapeActivity", "blocks", "Blocks editor", "The blocks of an event: the palette of blocks, and the script area where blocks are placed one under the other."},
            {"BlockCreatorActivity", "block_creator", "Block creator", "Make your own blocks: their name, inputs and code."},
            {"CodeEditorActivity", "code", "Code editor", "Write the code of a script."},
            {"CodeEditorLandscapeActivity", "code", "Code editor", "Write the code of a script."},
            {"CodeEditorPortraitActivity", "code", "Code editor", "Write the code of a script."},
            {"NajmaEditorActivity", "najma", "Najma code editor", "Write code in Najma, the Arabic programming language."},
            {"NajmaGuideActivity", "najma_guide", "Najma guide", "The guide of the Najma language."},
            {"WorldBuilderActivity", "world", "3D world builder", "Build a 3D world: place models, terrain and lights."},
            {"AnimationEditorActivity", "anim", "Animation editor", "Make animations from frames."},
            {"DocsActivity", "docs", "Documentation", "The engine's documentation and guides."},
            {"MarketActivity", "market", "Market", "Projects, games and blocks shared by others: a search field, filters and the list."},
            {"MarketDetailActivity", "market_item", "Market item", "Details of a shared project or game, with its download button."},
            {"MarketEditActivity", "market_upload", "Upload to the market", "Share a project, a game or blocks with others."},
            {"CommunityActivity", "community", "Community", "Posts of the community."},
            {"PostDetailActivity", "post", "Post", "A post and its comments."},
            {"ComposeActivity", "compose", "New post", "Write a post for the community."},
            {"NotificationsActivity", "notifications", "Notifications", "Your notifications."},
            {"ProfileActivity", "profile", "Profile", "A profile: name, picture, posts and games."},
            {"SupportActivity", "support", "Support", "Contact and support."},
            {"BuyCreditsActivity", "credits", "Buy credits", "Buy credits for the AI tools."},
            {"HistoryActivity", "history", "History", "Your past AI generations."},
            {"WorkspacesActivity", "workspaces", "Workspaces", "Your AI workspaces."},
            {"WorkspaceActivity", "workspace", "Workspace", "An AI workspace."},
            {"M2MActivity", "m2m", "Motion", "Make a 3D character move."},
            {"ModelViewerActivity", "model", "Model viewer", "Look at a 3D model."},
            {"Viewer3DActivity", "model", "Model viewer", "Look at a 3D model."},
            {"DebugActivity", "error", "Error", "An error happened."},
            {"DonateActivity", "donate", "Support the developer", "Ways to support the developer."},
    };

    private static String[] row(Activity a) {
        String n = a.getClass().getSimpleName();
        for (String[] r : SCREENS) if (r[0].equals(n)) return r;
        return null;
    }

    static String name(Activity a) {
        String[] r = row(a);
        if (r != null) return Tr.t("a11y_scr_" + r[1], r[2]);
        CharSequence t = a.getTitle();
        return t == null || t.length() == 0 ? a.getClass().getSimpleName().replace("Activity", "") : t.toString();
    }

    static String purpose(Activity a) {
        String[] r = row(a);
        return r == null ? "" : Tr.t("a11y_scrd_" + r[1], r[3]);
    }

    // ---------------------------------------------------------------- describe

    static String describe(Activity a) {
        View root = a.getWindow().getDecorView();
        int[] n = new int[6]; // buttons, fields, switches, sliders, lists, list items
        LinkedHashSet<String> heads = new LinkedHashSet<>();
        ArrayList<String> fields = new ArrayList<>();
        walk(root, n, heads, fields);
        StringBuilder b = new StringBuilder(name(a)).append(". ");
        String p = purpose(a);
        if (!p.isEmpty()) b.append(p).append(' ');
        b.append(Tr.t("a11y_on_screen", "On this screen:")).append(' ');
        ArrayList<String> parts = new ArrayList<>();
        if (!heads.isEmpty()) {
            ArrayList<String> hs = new ArrayList<>(heads);
            if (hs.size() > 8) hs = new ArrayList<>(hs.subList(0, 8));
            parts.add(String.format(Tr.t("a11y_n_sections", "%1$d sections (%2$s)"), heads.size(), android.text.TextUtils.join(", ", hs)));
        }
        if (n[0] > 0) parts.add(String.format(Tr.t("a11y_n_buttons", "%d buttons"), n[0]));
        if (n[1] > 0) parts.add(String.format(Tr.t("a11y_n_fields", "%1$d text fields (%2$s)"), n[1], android.text.TextUtils.join(", ", fields)));
        if (n[2] > 0) parts.add(String.format(Tr.t("a11y_n_switches", "%d switches"), n[2]));
        if (n[3] > 0) parts.add(String.format(Tr.t("a11y_n_sliders", "%d sliders"), n[3]));
        if (n[4] > 0) parts.add(String.format(Tr.t("a11y_n_lists", "%1$d lists with %2$d items"), n[4], n[5]));
        b.append(parts.isEmpty() ? Tr.t("a11y_nothing", "nothing to touch yet.") : android.text.TextUtils.join("; ", parts)).append('.');
        b.append(' ').append(Tr.t("a11y_tip_buttons", "Tip: Important buttons in the bubble lists them so you can press one directly."));
        return b.toString();
    }

    private static void walk(View v, int[] n, LinkedHashSet<String> heads, ArrayList<String> fields) {
        if (v.getVisibility() != View.VISIBLE || A11y.OWN.equals(v.getTag()) || !v.isShown()) return;
        if (ViewCompat.isAccessibilityHeading(v) && v instanceof TextView) {
            String t = ((TextView) v).getText().toString().trim();
            if (!t.isEmpty()) heads.add(cap(t));
        }
        if (v instanceof EditText) {
            n[1]++;
            CharSequence h = ((EditText) v).getHint();
            if (h != null && h.length() > 0 && fields.size() < 4) fields.add(h.toString());
            return;
        }
        if (v instanceof CompoundButton) { n[2]++; return; }
        if (v instanceof SeekBar) { n[3]++; return; }
        if (v instanceof RecyclerView) {
            n[4]++;
            RecyclerView.Adapter<?> ad = ((RecyclerView) v).getAdapter();
            n[5] += ad == null ? 0 : ad.getItemCount();
            return;
        }
        if (v instanceof ListView) { n[4]++; n[5] += ((ListView) v).getCount(); return; }
        if (v.isClickable() && !(v instanceof ViewGroup && hasClickableChild((ViewGroup) v))) n[0]++;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), n, heads, fields);
        }
    }

    private static boolean hasClickableChild(ViewGroup g) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            if (c.getVisibility() == View.VISIBLE && (c.isClickable() || c instanceof ViewGroup && hasClickableChild((ViewGroup) c))) return true;
        }
        return false;
    }

    /** Section labels are drawn in capitals: read them in normal case. */
    static String cap(String t) {
        if (!t.equals(t.toUpperCase())) return t;
        String l = t.toLowerCase();
        return l.isEmpty() ? l : Character.toUpperCase(l.charAt(0)) + l.substring(1);
    }

    // ---------------------------------------------------------------- controls of the screen

    static final class Target {
        final String label;
        final View view;
        final int y, x;
        Target(String label, View view, int y, int x) { this.label = label; this.view = view; this.y = y; this.x = x; }
    }

    /** Every touchable thing with a name, top to bottom, as the finger would meet them. */
    static ArrayList<Target> controls(Activity a) {
        ArrayList<Target> out = new ArrayList<>();
        collect(a.getWindow().getDecorView(), out);
        Collections.sort(out, (p, q) -> Math.abs(p.y - q.y) > 24 ? Integer.compare(p.y, q.y) : Integer.compare(p.x, q.x));
        return out;
    }

    private static void collect(View v, ArrayList<Target> out) {
        if (v.getVisibility() != View.VISIBLE || A11y.OWN.equals(v.getTag()) || !v.isShown() || out.size() > 200) return;
        if ((v.isClickable() || v instanceof EditText) && v.isEnabled()) {
            String l = label(v);
            Rect r = new Rect();
            if (!l.isEmpty() && v.getGlobalVisibleRect(r) && r.width() > 0 && r.height() > 0) {
                if (v instanceof CompoundButton) l += ", " + (((CompoundButton) v).isChecked() ? Tr.t("a11y_on", "on") : Tr.t("a11y_off", "off"));
                if (v instanceof EditText) l = Tr.t("a11y_field", "Text field") + ": " + l;
                out.add(new Target(l, v, r.top, r.left));
                if (!(v instanceof ViewGroup) || !hasClickableChild((ViewGroup) v)) return;
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }

    static String label(View v) {
        if (!A11y.empty(v.getContentDescription())) return v.getContentDescription().toString().trim();
        String t = A11y.textInside(v, 0);
        if (t.isEmpty() && android.os.Build.VERSION.SDK_INT >= 26 && !A11y.empty(v.getTooltipText())) t = v.getTooltipText().toString();
        if (t.length() > 80) t = t.substring(0, 80) + "…";
        return t;
    }
}
