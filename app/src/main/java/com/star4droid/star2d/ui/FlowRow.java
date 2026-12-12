package com.star4droid.star2d.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/**
 * Children in rows that wrap to the next line when there is no room (buttons, chips, link icons), each row centred
 * (or from the start). Nothing is squeezed or cut, whatever the screen width or the language.
 */
public class FlowRow extends ViewGroup {
    private final int hGap, vGap;
    private boolean center = true;

    public FlowRow(Context c, int hGapDp, int vGapDp) {
        super(c);
        hGap = Ui.dp(c, hGapDp);
        vGap = Ui.dp(c, vGapDp);
    }

    public FlowRow centered(boolean on) {
        center = on;
        requestLayout();
        return this;
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int maxW = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
        if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) maxW = Integer.MAX_VALUE / 2;
        int x = 0, y = 0, rowH = 0, widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View v = getChildAt(i);
            if (v.getVisibility() == GONE) continue;
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            int cw = lp != null && lp.width > 0 ? MeasureSpec.makeMeasureSpec(Math.min(lp.width, maxW), MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST);
            int ch = lp != null && lp.height > 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            v.measure(cw, ch);
            int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
            if (x > 0 && x + w > maxW) {
                y += rowH + vGap;
                x = 0;
                rowH = 0;
            }
            x += w + hGap;
            rowH = Math.max(rowH, h);
            widest = Math.max(widest, x - hGap);
        }
        int h = y + rowH + getPaddingTop() + getPaddingBottom();
        int w = MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec) : Math.min(widest, maxW) + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(w, resolveSize(h, hSpec));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int maxW = r - l - getPaddingLeft() - getPaddingRight();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int i = 0, y = getPaddingTop();
        int n = getChildCount();
        while (i < n) {
            // one row
            int start = i, w = 0, rowH = 0;
            while (i < n) {
                View v = getChildAt(i);
                if (v.getVisibility() == GONE) { i++; continue; }
                int cw = v.getMeasuredWidth();
                if (w > 0 && w + cw > maxW) break;
                w += cw + hGap;
                rowH = Math.max(rowH, v.getMeasuredHeight());
                i++;
            }
            w = Math.max(0, w - hGap);
            int x = center ? (maxW - w) / 2 : 0;
            for (int k = start; k < i; k++) {
                View v = getChildAt(k);
                if (v.getVisibility() == GONE) continue;
                int cw = v.getMeasuredWidth(), ch = v.getMeasuredHeight();
                int left = rtl ? getPaddingLeft() + maxW - x - cw : getPaddingLeft() + x;
                int top = y + (rowH - ch) / 2;
                v.layout(left, top, left + cw, top + ch);
                x += cw + hGap;
            }
            y += rowH + vGap;
        }
    }
}
