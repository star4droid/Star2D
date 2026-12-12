package com.star4droid.star2d.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ProgressBar;

/**
 * Pull down to refresh, around any scrolling list (RecyclerView, ScrollView...). It only takes the touch when the list is
 * already at its top and the finger moves down; any other move (scrolling, sideways strips, taps) goes to the list as
 * usual, so scrolling never gets stuck. A round progress follows the finger and spins while refreshing.
 */
public class PullRefresh extends FrameLayout {
    private final View list;
    private final Runnable onRefresh;
    private final ProgressBar spinner;
    private final FrameLayout bubble;
    private final int slop, trigger, maxPull;
    private float downX, downY, lastY;
    private boolean pulling, refreshing;
    private float pull;

    public PullRefresh(Context c, View list, Runnable onRefresh) {
        super(c);
        this.list = list;
        this.onRefresh = onRefresh;
        addView(list, new LayoutParams(-1, -1));
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        trigger = Ui.dp(c, 72);
        maxPull = Ui.dp(c, 120);
        bubble = new FrameLayout(c);
        bubble.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(c, 20), Ui.BORDER, 1));
        bubble.setElevation(Ui.dp(c, 4));
        spinner = new ProgressBar(c);
        spinner.setIndeterminateTintList(ColorStateList.valueOf(0xFFF5A524));
        int p = Ui.dp(c, 8);
        bubble.addView(spinner, new LayoutParams(Ui.dp(c, 24), Ui.dp(c, 24), Gravity.CENTER));
        bubble.setPadding(p, p, p, p);
        LayoutParams bl = new LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        addView(bubble, bl);
        bubble.setTranslationY(-Ui.dp(c, 48));
        bubble.setAlpha(0f);
        bubble.setContentDescription(Tr.t("refresh", "Refresh"));
    }

    /** Ends the spinning (call when the new data arrived; safe to call any time). */
    public void done() {
        refreshing = false;
        bubble.animate().translationY(-Ui.dp(getContext(), 48)).alpha(0f).setDuration(180).start();
    }

    private boolean atTop() {
        return !list.canScrollVertically(-1);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (refreshing) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = lastY = e.getY();
                pulling = false;
                pull = 0;
                return false;
            case MotionEvent.ACTION_MOVE:
                float dy = e.getY() - downY, dx = Math.abs(e.getX() - downX);
                // only a downward pull at the very top, clearly more vertical than sideways
                if (!pulling && dy > slop && dy > dx * 1.5f && atTop()) {
                    pulling = true;
                    lastY = e.getY();
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
                return false;
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (!pulling) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE: {
                float dy = e.getY() - lastY;
                lastY = e.getY();
                pull = Math.max(0, Math.min(maxPull, pull + dy * 0.55f));
                bubble.setTranslationY(pull - Ui.dp(getContext(), 40));
                bubble.setAlpha(Math.min(1f, pull / trigger));
                bubble.setRotation(pull * 2f);
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                pulling = false;
                if (pull >= trigger && e.getActionMasked() == MotionEvent.ACTION_UP) {
                    refreshing = true;
                    bubble.animate().translationY(Ui.dp(getContext(), 14)).alpha(1f).rotation(0).setDuration(150).start();
                    announceForAccessibility(Tr.t("refresh", "Refresh"));
                    if (onRefresh != null) onRefresh.run();
                    // the screen may not call done(): stop after a moment anyway
                    postDelayed(this::done, 1600);
                } else done();
                return true;
        }
        return true;
    }
}
