package com.star4droid.star2d.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;

/** Popup menu with an icon per item (Android PopupMenu hides icons). */
public final class IconMenu {
    private final Context c;
    private final ArrayList<Object[]> items = new ArrayList<>();

    public IconMenu(Context c) {
        this.c = c;
    }

    public IconMenu add(int icon, int color, String label, Runnable action) {
        items.add(new Object[]{icon, color, label, action, null});
        return this;
    }

    /** Tutorial tag for the last added item. */
    public IconMenu tagLast(String tag) {
        if (!items.isEmpty() && items.get(items.size() - 1) != null) items.get(items.size() - 1)[4] = tag;
        return this;
    }

    public IconMenu add(int icon, String label, Runnable action) {
        return add(icon, Ui.TEXT_2, label, action);
    }

    /** A thin separator line. */
    public IconMenu divider() {
        items.add(null);
        return this;
    }

    /**
     * Shows the menu under the anchor, or above it when there is not enough room below (an item low on the
     * screen, under the dock): the side with more room is used, so the menu is not squeezed into a strip.
     */
    public void show(View anchor) {
        PopupWindow pw = build();
        View v = pw.getContentView();
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int m = Ui.dp(c, 8), gap = Ui.dp(c, 4);
        v.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels - 2 * m, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        android.graphics.Rect vis = new android.graphics.Rect();
        anchor.getWindowVisibleDisplayFrame(vis);
        int top = vis.top > 0 ? vis.top : 0, bottom = vis.bottom > 0 ? vis.bottom : dm.heightPixels;
        int below = bottom - (loc[1] + anchor.getHeight()) - gap - m;
        int above = loc[1] - top - gap - m;
        if (h <= below || below >= above) {
            if (h > below) pw.setHeight(Math.max(Ui.dp(c, 120), below));
            pw.showAsDropDown(anchor, 0, gap, Gravity.START);
        } else {
            int hh = Math.min(h, above);
            pw.setHeight(hh);
            int x = Math.max(m, Math.min(loc[0], dm.widthPixels - w - m));
            pw.showAtLocation(anchor, Gravity.NO_GRAVITY, x, loc[1] - gap - hh);
        }
        Motion.popIn(v);
    }

    /** Show at a screen position (kept inside the screen). */
    public void showAt(View parent, float rawX, float rawY) {
        PopupWindow pw = build();
        View v = pw.getContentView();
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        v.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec((int) (dm.heightPixels * 0.7f), View.MeasureSpec.AT_MOST));
        int w = v.getMeasuredWidth(), h = pw.getHeight() > 0 ? pw.getHeight() : v.getMeasuredHeight();
        int m = Ui.dp(c, 8);
        int x = (int) Math.max(m, Math.min(rawX, dm.widthPixels - w - m));
        int y = (int) rawY + Ui.dp(c, 12);
        if (y + h > dm.heightPixels - m) y = Math.max(m, (int) rawY - h - Ui.dp(c, 12));
        pw.showAtLocation(parent, Gravity.NO_GRAVITY, x, y);
    }

    private PopupWindow build() {
        LinearLayout col = Ui.column(c);
        col.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
        PopupWindow[] pw = new PopupWindow[1];
        for (Object[] it : items) {
            if (it == null) {
                View d = Ui.divider(c);
                col.addView(d, Ui.margins(new LinearLayout.LayoutParams(-1, Math.max(1, Ui.dp(c, 0.7f))), c, 10, 4, 10, 4));
                continue;
            }
            LinearLayout row = Ui.row(c);
            row.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 20), Ui.dp(c, 10));
            row.setBackground(Ui.ripple(0, 0));
            if ((Integer) it[0] != 0) {
                ImageView iv = Ui.smallIcon(c, (Integer) it[0], (Integer) it[1], 20);
                if ((Integer) it[1] == 0) iv.setImageTintList(null); // color 0: a color icon, shown as it is (a 0 tint hid it)
                row.addView(iv);
            } else {
                row.addView(new View(c), new LinearLayout.LayoutParams(Ui.dp(c, 20), 1));
            }
            if (it[4] != null) com.star4droid.star2d.ui.tutorial.Tut.tag(row, (String) it[4]);
            TextView t = Ui.text(c, (String) it[2], 14.5f, Ui.TEXT);
            t.setPadding(Ui.dp(c, 14), 0, 0, 0);
            row.addView(t);
            Runnable r = (Runnable) it[3];
            row.setOnClickListener(v -> {
                pw[0].dismiss();
                if (r != null) r.run();
            });
            col.addView(row, Ui.matchWrap());
        }
        ScrollView sv = new ScrollView(c);
        sv.addView(col);
        sv.setBackground(Ui.rounded(0xFF262A30, Ui.dp(c, 12), Ui.BORDER, 1));
        sv.setElevation(Ui.dp(c, 12));
        pw[0] = new PopupWindow(sv, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
        pw[0].setBackgroundDrawable(new ColorDrawable(0));
        pw[0].setOutsideTouchable(true);
        pw[0].setElevation(Ui.dp(c, 12));
        int maxH = (int) (c.getResources().getDisplayMetrics().heightPixels * 0.7f);
        sv.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST));
        if (sv.getMeasuredHeight() >= maxH) pw[0].setHeight(maxH);
        return pw[0];
    }
}
