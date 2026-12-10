package com.star4droid.star2d.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.tutorial.Tut;

/**
 * The editor's dock: panels open as tabs (like Unity) docked next to the canvas, never over it.
 * Portrait: under the canvas and the tools bar, resizable with the grip on top.
 * Landscape: at the side of the canvas (right, or left for Arabic), resizable with the grip on its inner edge.
 * The header holds the tabs (tap to switch, ✕ to close), "+" to open another panel, minimize (only the tabs stay)
 * and maximize (the dock takes the whole work area). The shell places the dock (see EditorShell.build) and is told
 * when its size or mode changes, so the canvas always fits the space left.
 */
public class PanelHost extends LinearLayout {

    /** A screen shown inside the host. */
    public interface Panel {
        String title();
        int icon();
        /** Build (or return cached) content. */
        View view(Context c);
        /** Optional extra header buttons. */
        default View[] headerActions(Context c) { return new View[0]; }
        default void onShown() {}
        default void onHidden() {}
    }

    private final View grip;
    private final LinearLayout head;
    private final android.widget.HorizontalScrollView tabsScroll;
    private final LinearLayout tabsRow;
    private final LinearLayout sideTabs;
    private final android.widget.ScrollView sideScroll;
    private final ImageView addBtn, minBtn, maxBtn;
    private final LinearLayout sub;
    private final TextView subTitle;
    private final LinearLayout actions;
    private final FrameLayout body;
    private final java.util.ArrayList<Panel> tabs = new java.util.ArrayList<>();
    private Panel current;
    private boolean min, max;
    /** Shown alone when no tab is open: a large "+ Add tab" button in the middle of the bar. */
    private final LinearLayout emptyBar, emptyPill;
    private float sizePort = -1f, sizeLand = -1f; // remembered dock size (fraction of the screen)
    private Runnable onVisibilityChanged, onLayoutChanged;
    private java.util.List<Panel> navPanels = new java.util.ArrayList<>();
    private java.util.function.Consumer<Panel> navGo;
    /** Panels that close by themselves when they are done (the add-element sheet). */
    private final java.util.HashSet<Panel> transientPanels = new java.util.HashSet<>();

    public PanelHost(Context c) {
        super(c);
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.SURFACE);
        setClickable(true);
        setVisibility(GONE);

        grip = new View(c) {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas cv) {
                boolean land = Ui.isLandscape(getContext());
                p.setColor(isPressed() ? Ui.ACCENT : 0xB3777E8A);
                float w = getWidth(), h = getHeight(), a = Ui.dp(getContext(), 38) / 2f, t = Ui.dp(getContext(), 2);
                if (land) cv.drawRoundRect(w / 2 - t, h / 2 - a, w / 2 + t, h / 2 + a, t, t, p);
                else cv.drawRoundRect(w / 2 - a, h / 2 - t, w / 2 + a, h / 2 + t, t, t, p);
            }
        };
        grip.setBackgroundColor(0xFF1B1E22);
        grip.setContentDescription(Tr.t("ui_dock_resize", "Drag to resize"));
        attachResize(grip);

        head = Ui.row(c);
        head.setGravity(Gravity.BOTTOM);
        head.setBackgroundColor(0xFF15171B);
        head.setPadding(Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 4), 0);
        tabsScroll = new android.widget.HorizontalScrollView(c);
        tabsScroll.setHorizontalScrollBarEnabled(false);
        tabsRow = Ui.row(c);
        tabsRow.setGravity(Gravity.BOTTOM);
        tabsScroll.addView(tabsRow);
        head.addView(tabsScroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addBtn = headBtn(c, R.drawable.ic_s2_add, Tr.t("ui_dock_add", "Open a panel"), v -> addMenu(v));
        addBtn.setBackground(dashed(c));
        Tut.tag(addBtn, "dock:add");
        minBtn = headBtn(c, R.drawable.fl_chevron_down, Tr.t("ui_minimize", "Minimize"), v -> setMin(!min));
        maxBtn = headBtn(c, R.drawable.ic_s2_fit, Tr.t("ui_expand", "Expand"), v -> setMax(!max));
        head.addView(addBtn);
        head.addView(minBtn);
        head.addView(maxBtn);

        // minimized in landscape: a narrow column of tab icons
        sideScroll = new android.widget.ScrollView(c);
        sideScroll.setVerticalScrollBarEnabled(false);
        sideTabs = Ui.column(c);
        sideTabs.setGravity(Gravity.CENTER_HORIZONTAL);
        sideTabs.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        sideScroll.addView(sideTabs);
        sideScroll.setBackgroundColor(0xFF15171B);

        sub = Ui.row(c);
        sub.setGravity(Gravity.CENTER_VERTICAL);
        sub.setMinimumHeight(Ui.dp(c, 36));
        sub.setPadding(Ui.dp(c, 12), Ui.dp(c, 2), Ui.dp(c, 4), Ui.dp(c, 2));
        subTitle = Ui.text(c, "", 12, Ui.TEXT_3);
        subTitle.setMaxLines(1);
        subTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sub.addView(subTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        actions = Ui.row(c);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        sub.addView(actions);

        body = new FrameLayout(c);

        emptyBar = new LinearLayout(c);
        emptyBar.setGravity(Gravity.CENTER);
        emptyBar.setBackgroundColor(0xFF15171B);
        emptyPill = Ui.row(c);
        emptyPill.setGravity(Gravity.CENTER);
        emptyPill.setPadding(Ui.dp(c, 18), 0, Ui.dp(c, 22), 0);
        emptyPill.setMinimumHeight(Ui.dp(c, 44));
        emptyPill.setBackground(dashed(c));
        emptyPill.setClickable(true);
        ImageView plus = new ImageView(c);
        EdIcons.set(plus, R.drawable.ic_s2_add, Ui.ACCENT);
        emptyPill.addView(plus, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        TextView addTv = Ui.text(c, Tr.t("ui_add_tab", "Add tab"), 15, Ui.TEXT);
        addTv.setTypeface(Typeface.DEFAULT_BOLD);
        addTv.setPadding(Ui.dp(c, 10), 0, 0, 0);
        emptyPill.addView(addTv);
        emptyPill.setContentDescription(Tr.t("ui_dock_add", "Open a panel"));
        emptyPill.setOnClickListener(v -> addMenu(v));
        Motion.press(emptyPill, 0.95f);
        emptyBar.addView(emptyPill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 44)));
        relayoutChildren();
    }

    private static void detach(View v) {
        if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    private ImageView headBtn(Context c, int icon, String label, View.OnClickListener l) {
        ImageView b = EdIcons.button(c, icon, label, l);
        int s = Ui.dp(c, 32);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMargins(Ui.dp(c, 2), 0, Ui.dp(c, 2), Ui.dp(c, 2));
        b.setLayoutParams(lp);
        b.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
        return b;
    }

    private static android.graphics.drawable.Drawable dashed(Context c) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setCornerRadius(Ui.dp(c, 7));
        d.setStroke(Math.max(1, Ui.dp(c, 1)), 0xFF3D4550, Ui.dp(c, 3), Ui.dp(c, 2));
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(Ui.ACCENT_SOFT), d, null);
    }

    /** Puts the parts in place for the orientation and the mode (normal / minimized / maximized). */
    private void relayoutChildren() {
        Context c = getContext();
        boolean land = Ui.isLandscape(c);
        removeAllViews();
        // in landscape the parts sit in an inner column: take every part out of whatever holds it now
        for (View part : new View[]{grip, head, sub, body, sideScroll, emptyBar}) detach(part);
        setOrientation(land ? HORIZONTAL : VERTICAL);
        boolean empty = tabs.isEmpty();
        minBtn.setVisibility(VISIBLE);
        maxBtn.setVisibility(VISIBLE);
        if (empty) {
            // no tab: only "+ Add tab", centered and easy to reach; the normal bar comes back with the first tab
            if (emptyBar.getParent() instanceof ViewGroup) ((ViewGroup) emptyBar.getParent()).removeView(emptyBar);
            emptyBar.setOrientation(land ? VERTICAL : HORIZONTAL);
            emptyPill.setOrientation(land ? VERTICAL : HORIZONTAL);
            emptyPill.setPadding(Ui.dp(c, land ? 10 : 18), Ui.dp(c, land ? 12 : 0), Ui.dp(c, land ? 10 : 22), Ui.dp(c, land ? 12 : 0));
            View tv = emptyPill.getChildAt(1);
            tv.setPadding(land ? 0 : Ui.dp(c, 10), land ? Ui.dp(c, 6) : 0, 0, 0);
            ((TextView) tv).setGravity(Gravity.CENTER);
            emptyPill.setLayoutParams(new LinearLayout.LayoutParams(land ? Ui.dp(c, 80) : ViewGroup.LayoutParams.WRAP_CONTENT, land ? ViewGroup.LayoutParams.WRAP_CONTENT : Ui.dp(c, 44)));
            addView(emptyBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        if (land) {
            // grip on the inner edge (toward the canvas)
            LinearLayout col = Ui.column(c);
            if (min) {
                col.addView(sideScroll, new LinearLayout.LayoutParams(Ui.dp(c, 46), ViewGroup.LayoutParams.MATCH_PARENT));
                fillSideTabs();
            } else {
                col.addView(head, Ui.matchWrap());
                col.addView(sub, Ui.matchWrap());
                col.addView(Ui.divider(c));
                col.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            }
            if (!max && !empty) addView(grip, new LinearLayout.LayoutParams(Ui.dp(c, 12), ViewGroup.LayoutParams.MATCH_PARENT));
            addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        } else {
            if (!max && !empty) addView(grip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 12)));
            addView(head, Ui.matchWrap());
            if (!min) {
                addView(sub, Ui.matchWrap());
                addView(Ui.divider(c));
                addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            }
        }
        EdIcons.set(minBtn, min ? R.drawable.fl_chevron_up : R.drawable.fl_chevron_down, Ui.TEXT_2);
        minBtn.setRotation(land ? -90 : 0);
        EdIcons.set(maxBtn, max ? R.drawable.fl_minimize : R.drawable.ic_s2_fit, Ui.TEXT_2);
        minBtn.setContentDescription(min ? Tr.t("ui_restore", "Restore") : Tr.t("ui_minimize", "Minimize"));
        maxBtn.setContentDescription(max ? Tr.t("ui_restore", "Restore") : Tr.t("ui_expand", "Expand"));
    }

    // ---------------------------------------------------------------- layout given to the shell

    /** Layout params of the dock for the shell's work area (a column in portrait, a row in landscape). */
    public LinearLayout.LayoutParams dockParams() {
        Context c = getContext();
        boolean land = Ui.isLandscape(c);
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        if (tabs.isEmpty()) return land ? new LinearLayout.LayoutParams(Ui.dp(c, 96), ViewGroup.LayoutParams.MATCH_PARENT)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 68));
        if (max) return land ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        if (land) {
            if (min) return new LinearLayout.LayoutParams(Ui.dp(c, 46) + (tabs.isEmpty() ? 0 : Ui.dp(c, 12)), ViewGroup.LayoutParams.MATCH_PARENT);
            int w = (int) (dm.widthPixels * (sizeLand > 0 ? sizeLand : 0.4f));
            w = Math.max(Ui.dp(c, 220), Math.min(dm.widthPixels - Ui.dp(c, 160), w));
            return new LinearLayout.LayoutParams(w, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        if (min) return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        int h = (int) (dm.heightPixels * (sizePort > 0 ? sizePort : 0.38f));
        h = Math.max(Ui.dp(c, 150), Math.min(dm.heightPixels - Ui.dp(c, 230), h));
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h);
    }

    public boolean isMaximized() { return max && getVisibility() == VISIBLE; }

    /** The shell re-places the dock and the canvas when this runs (size, minimize, maximize, tabs opened or all closed). */
    public void setOnLayoutChanged(Runnable r) { onLayoutChanged = r; }

    private void layoutChanged() {
        relayoutChildren();
        if (onLayoutChanged != null) onLayoutChanged.run();
        else if (getParent() != null) setLayoutParams(dockParams());
    }

    private void setMin(boolean m) {
        min = m;
        if (m) max = false;
        layoutChanged();
    }

    private void setMax(boolean m) {
        max = m;
        if (m) min = false;
        layoutChanged();
    }

    // ---------------------------------------------------------------- panels and tabs

    /** The panels listed under "+" and what to do when one is picked. */
    public void setNavigator(java.util.List<Panel> panels, java.util.function.Consumer<Panel> go) {
        this.navPanels = panels;
        this.navGo = go;
    }

    /** A panel that closes its tab when it is done (hide()), like the add-element sheet. */
    public void setTransient(Panel p) { transientPanels.add(p); }

    /** Opens these panels as tabs (the first one selected) without other changes; used for the default dock. */
    public void openTabs(Panel... ps) {
        boolean wasEmpty = tabs.isEmpty();
        for (Panel p : ps) if (p != null && !tabs.contains(p)) tabs.add(p);
        if (current == null && ps.length > 0) select(ps[0], false);
        refreshTabs();
        if (wasEmpty && !tabs.isEmpty()) { min = false; layoutChanged(); }
        if (getVisibility() != VISIBLE) { setVisibility(VISIBLE); layoutChanged(); }
    }

    private void addMenu(View anchor) {
        IconMenu m = new IconMenu(getContext());
        for (Panel p : navPanels) {
            int ic = EdIcons.map(getContext(), p.icon() == 0 ? R.drawable.ic_s2_info : p.icon());
            m.add(ic, EdIcons.isColor(ic) ? 0 : Ui.TEXT_2, p.title() + (tabs.contains(p) ? "  ✓" : ""), () -> {
                if (navGo != null) navGo.accept(p); else show(p);
            });
            String key = p.getClass().getSimpleName().replace("Panel", "").toLowerCase();
            m.tagLast("dockmenu:" + key);
        }
        m.show(anchor);
    }

    public void setOnVisibilityChanged(Runnable r) {
        this.onVisibilityChanged = r;
    }

    public boolean isShowing(Panel p) {
        return getVisibility() == VISIBLE && !min && current == p;
    }

    public Panel current() {
        return getVisibility() == VISIBLE && !min ? current : null;
    }

    /** Show the panel, or close it if it is the one showing (toggle). */
    public void toggle(Panel p) {
        if (isShowing(p)) {
            if (transientPanels.contains(p)) close(p);
            else setMin(true);
        } else show(p);
    }

    public void show(Panel p) {
        if (p == null) return;
        boolean wasHidden = getVisibility() != VISIBLE || min || tabs.isEmpty(); // empty: the "Add tab" bar becomes the dock
        if (!tabs.contains(p)) tabs.add(p);
        min = false;
        select(p, true);
        refreshTabs();
        if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
        if (wasHidden) layoutChanged();
        if (onVisibilityChanged != null) onVisibilityChanged.run();
    }

    private void select(Panel p, boolean animate) {
        Context c = getContext();
        if (current != null && current != p) current.onHidden();
        boolean changed = current != p;
        current = p;
        subTitle.setText(p.title());
        actions.removeAllViews();
        for (View a : p.headerActions(c)) actions.addView(a);
        body.removeAllViews();
        View v = p.view(c);
        if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        body.addView(v, Ui.match());
        if (animate && changed) {
            // the new tab's content fades and rises in; its rows follow one after the other
            v.setAlpha(0f);
            v.setTranslationY(Ui.dp(c, 6));
            v.animate().alpha(1f).translationY(0).setDuration(160).setInterpolator(Motion.EMPHASIZED).start();
            ViewGroup rows = rowsOf(v, 0);
            if (rows != null) Motion.stagger(rows, 8);
        }
        p.onShown();
    }

    /** Closes a tab; the dock goes away with the last one. */
    public void close(Panel p) {
        int i = tabs.indexOf(p);
        if (i < 0) return;
        tabs.remove(i);
        if (p == current) {
            p.onHidden();
            current = null;
            body.removeAllViews();
            if (!tabs.isEmpty()) select(tabs.get(Math.max(0, i - 1)), true);
        }
        refreshTabs();
        if (tabs.isEmpty()) {
            // no tabs left: the dock shrinks to its bar, so "+" is always there to open a panel again
            max = false;
            min = false;
            layoutChanged();
        }
        if (onVisibilityChanged != null) onVisibilityChanged.run();
    }

    /**
     * Gets the current panel out of the way. The canvas is never under the dock, so only the add-element sheet
     * closes; a maximized dock goes back to its size so the canvas shows again.
     */
    public void hide() {
        if (getVisibility() != VISIBLE) return;
        if (current != null && transientPanels.contains(current)) { close(current); return; }
        if (max) setMax(false);
    }

    private void refreshTabs() {
        Context c = getContext();
        tabsRow.removeAllViews();
        for (Panel p : tabs) tabsRow.addView(tabChip(c, p));
        // tutorial targets: an open tab, or "+" for a panel that is not open yet
        for (Panel p : navPanels) {
            String key = "rail:" + p.getClass().getSimpleName().replace("Panel", "").toLowerCase();
            if (!tabs.contains(p)) Tut.tag(tabs.isEmpty() ? emptyPill : addBtn, key);
        }
        if (min && Ui.isLandscape(c)) fillSideTabs();
        // keep the selected tab in view
        post(() -> {
            for (int i = 0; i < tabsRow.getChildCount(); i++)
                if (tabs.get(i) == current) {
                    View t = tabsRow.getChildAt(i);
                    tabsScroll.smoothScrollTo(Math.max(0, t.getLeft() - Ui.dp(c, 24)), 0);
                }
        });
    }

    private View tabChip(Context c, Panel p) {
        boolean on = p == current;
        LinearLayout t = Ui.row(c);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(c, 9), 0, Ui.dp(c, 3), 0);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        float r = Ui.dp(c, 7);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        bg.setColor(on ? Ui.SURFACE : 0xFF1D2025);
        bg.setStroke(Math.max(1, Ui.dp(c, 1)), on ? Ui.BORDER : 0xFF2C3138);
        android.graphics.drawable.Drawable bgd = bg;
        if (on) {
            // a line of the theme color on top of the selected tab
            android.graphics.drawable.GradientDrawable line = new android.graphics.drawable.GradientDrawable();
            line.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
            line.setColor(Ui.ACCENT);
            android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{line, bg});
            ld.setLayerInset(1, 0, Ui.dp(c, 2), 0, 0);
            bgd = ld;
        }
        t.setBackground(bgd);
        ImageView ic = new ImageView(c);
        EdIcons.set(ic, p.icon() == 0 ? R.drawable.ic_s2_info : p.icon(), on ? Ui.TEXT : Ui.TEXT_2);
        t.addView(ic, new LinearLayout.LayoutParams(Ui.dp(c, 16), Ui.dp(c, 16)));
        TextView tv = Ui.text(c, p.title(), 12.5f, on ? Ui.TEXT : Ui.TEXT_2);
        tv.setMaxLines(1);
        tv.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 2), 0);
        t.addView(tv);
        ImageView x = new ImageView(c);
        EdIcons.set(x, R.drawable.ic_s2_close, Ui.TEXT_3);
        x.setPadding(Ui.dp(c, 5), Ui.dp(c, 5), Ui.dp(c, 5), Ui.dp(c, 5));
        x.setBackground(Ui.ripple(0, Ui.dp(c, 5)));
        x.setContentDescription(Tr.t("close", "Close") + " " + p.title());
        x.setOnClickListener(v -> close(p));
        if (on) Tut.tag(x, "panel:close");
        t.addView(x, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        t.setOnClickListener(v -> {
            if (p != current) { if (navGo != null) navGo.accept(p); else show(p); }
            else if (min) setMin(false);
        });
        t.setOnLongClickListener(v -> { Ui.toast(c, p.title()); return true; });
        // TalkBack: read as a tab, "selected" for the open one (no change to how it looks)
        androidx.core.view.ViewCompat.setAccessibilityDelegate(t, new androidx.core.view.AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, androidx.core.view.accessibility.AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setRoleDescription(Tr.t("a11y_tab", "tab"));
                info.setSelected(on);
            }
        });
        Tut.tag(t, "rail:" + p.getClass().getSimpleName().replace("Panel", "").toLowerCase());
        Motion.press(t, 0.96f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 32));
        lp.setMargins(0, 0, Ui.dp(c, 3), 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void fillSideTabs() {
        Context c = getContext();
        sideTabs.removeAllViews();
        ImageView restore = EdIcons.button(c, R.drawable.fl_chevron_up, Tr.t("ui_restore", "Restore"), v -> setMin(false));
        restore.setRotation(-90);
        if (!tabs.isEmpty()) sideTabs.addView(restore);
        for (Panel p : tabs) {
            ImageView b = EdIcons.button(c, p.icon() == 0 ? R.drawable.ic_s2_info : p.icon(), p.title(), v -> show(p));
            b.setSelected(p == current);
            Tut.tag(b, "rail:" + p.getClass().getSimpleName().replace("Panel", "").toLowerCase());
            sideTabs.addView(b);
        }
        sideTabs.addView(EdIcons.button(c, R.drawable.ic_s2_add, Tr.t("ui_dock_add", "Open a panel"), v -> addMenu(v)));
    }

    /** The first group with several children under single-child wrappers (scroll views, frames). */
    private static ViewGroup rowsOf(View v, int depth) {
        if (!(v instanceof ViewGroup) || depth > 3) return null;
        ViewGroup g = (ViewGroup) v;
        if (g.getChildCount() > 1) return g instanceof android.widget.LinearLayout ? g : null;
        return g.getChildCount() == 1 ? rowsOf(g.getChildAt(0), depth + 1) : null;
    }

    /** Rebuilds the header buttons of the current panel (a panel with tabs changes them per tab). */
    public void refreshHeader() {
        if (current == null) return;
        actions.removeAllViews();
        for (View a : current.headerActions(getContext())) actions.addView(a);
    }

    /** Re-run layout (e.g. after rotation or icon-size change). */
    public void refreshLayout() {
        relayoutChildren();
        refreshTabs();
    }

    /** Drag the grip to resize the dock (up / toward the canvas makes it bigger). */
    @SuppressLint("ClickableViewAccessibility")
    private void attachResize(View g) {
        g.setOnTouchListener(new OnTouchListener() {
            float start; int startSize;
            @Override public boolean onTouch(View v, MotionEvent e) {
                Context c = getContext();
                boolean land = Ui.isLandscape(c);
                android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
                int screen = land ? dm.widthPixels : dm.heightPixels;
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        start = land ? e.getRawX() : e.getRawY();
                        startSize = land ? getWidth() : getHeight();
                        v.setPressed(true);
                        v.invalidate();
                        if (min || max) { min = false; max = false; relayoutChildren(); }
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float d = (land ? e.getRawX() : e.getRawY()) - start;
                        if (land) d = -d; // the dock is on the right: dragging left makes it wider
                        if (!land) d = -d;
                        int size = (int) (startSize + d);
                        if (land) sizeLand = size / (float) screen;
                        else sizePort = size / (float) screen;
                        if (onLayoutChanged != null) onLayoutChanged.run();
                        else setLayoutParams(dockParams());
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.setPressed(false);
                        v.invalidate();
                        // dragged almost closed: minimize
                        if (!land && getHeight() <= Ui.dp(c, 152) && d(e, start, land) < -Ui.dp(c, 40)) setMin(true);
                        return true;
                }
                return false;
            }
        });
    }

    private static float d(MotionEvent e, float start, boolean land) {
        return -((land ? e.getRawX() : e.getRawY()) - start);
    }

    // ---------------------------------------------------------------- small helpers for panels

    /** A titled row used in list panels: icon, title, subtitle, trailing views. */
    public static LinearLayout listRow(Context c, int icon, int iconColor, String title, String subtitle, View... trailing) {
        LinearLayout row = Ui.row(c);
        row.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 6), Ui.dp(c, 8));
        row.setMinimumHeight(Ui.dp(c, 52));
        row.setBackground(Ui.ripple(0, Ui.dp(c, 8)));
        if (icon != 0) {
            ImageView i = Ui.smallIcon(c, icon, iconColor, 22);
            row.addView(i);
        }
        LinearLayout texts = Ui.column(c);
        texts.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 6), 0);
        TextView t = Ui.text(c, title, 15, Ui.TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMaxLines(1);
        texts.addView(t);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = Ui.text(c, subtitle, 12, Ui.TEXT_3);
            s.setMaxLines(2);
            texts.addView(s);
        }
        row.addView(texts, Ui.weight(1));
        for (View v : trailing) row.addView(v);
        return row;
    }
}
