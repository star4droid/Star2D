package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.star4droid.star2d.ads.AdsManager;
import com.star4droid.star2d.ads.SupportPoints;
import com.star4droid.star2d.evo.BuildConfig;
import com.star4droid.star2d.evo.R;

import java.util.Locale;

/**
 * The "Support points" window (the no-ads button of the editor's top bar): the points balance, "Watch an ad" (+10 points
 * and one hour without ads) and what the points buy. Shown only in builds with ads, to users without a paid balance.
 */
public final class NoAdsDialog {
    private NoAdsDialog() {}

    static final int ON = 0xFF81C784, OFF = 0xFFFFB74D, GOLD = 0xFFFFC94D;

    /** The top bar button, or null when ads cannot show for this user. */
    public static ImageView button(Activity a) {
        if (!BuildConfig.ADS_ENABLED || AdsManager.adFreeByPurchase(a)) return null;
        ImageView b = Ui.iconButton(a, R.drawable.ic_s2_no_ads, Tr.t("sp_title", "Support points"), null);
        b.setOnClickListener(v -> show(a, () -> tint(a, b)));
        tint(a, b);
        return b;
    }

    /**
     * A gold pill with a star and the points balance (live), for the home header and the editor top bar: the points are
     * seen at a glance and one tap opens this dialog. A small pulse when the balance grows. Null when ads cannot show.
     */
    public static View pill(Activity a, boolean compact) {
        if (!BuildConfig.ADS_ENABLED || AdsManager.adFreeByPurchase(a)) return null;
        Tr.init(a);
        LinearLayout p = Ui.row(a);
        p.setGravity(Gravity.CENTER_VERTICAL);
        int ph = Ui.dp(a, compact ? 8 : 11);
        p.setPadding(ph, 0, ph + Ui.dp(a, 2), 0);
        p.setBackground(Ui.rounded(0xFF2A2412, Ui.dp(a, 20), 0xAAFFC94D, Math.max(1, Ui.dp(a, 1))));
        p.addView(Ui.smallIcon(a, R.drawable.ic_s2_star, GOLD, compact ? 16 : 18));
        TextView n = Ui.text(a, "0", compact ? 13 : 14.5f, GOLD);
        n.setTypeface(Typeface.DEFAULT_BOLD);
        n.setPadding(Ui.dp(a, 5), 0, 0, 0);
        p.addView(n);
        p.setContentDescription(Tr.t("sp_title", "Support points"));
        p.setClickable(true);
        final int[] last = {-1};
        final Runnable upd = () -> a.runOnUiThread(() -> {
            int b = SupportPoints.balance(a);
            n.setText(String.valueOf(b));
            if (last[0] >= 0 && b > last[0]) {
                p.animate().cancel();
                p.setScaleX(1.18f); p.setScaleY(1.18f);
                p.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
            }
            last[0] = b;
        });
        p.setOnClickListener(v -> show(a, upd));
        try { com.star4droid.star2d.ui.Motion.press(p, 0.9f); } catch (Throwable ignored) {}
        p.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { SupportPoints.addListener(upd); upd.run(); }
            @Override public void onViewDetachedFromWindow(View v) { SupportPoints.removeListener(upd); }
        });
        upd.run();
        return p;
    }

    static void tint(Activity a, ImageView b) {
        b.setImageTintList(ColorStateList.valueOf(AdsManager.adFreeByReward(a) ? ON : OFF));
    }

    public static void show(Activity a, Runnable changed) {
        Tr.init(a);
        SupportPoints.sync(a);
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 18), Ui.dp(a, 6), Ui.dp(a, 18), Ui.dp(a, 6));

        // ---- balance card
        LinearLayout card = Ui.column(a);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 14));
        card.setBackground(Ui.rounded(0xFF2A2412, Ui.dp(a, 16), 0x66FFC94D, Ui.dp(a, 1)));
        LinearLayout num = Ui.row(a);
        num.setGravity(Gravity.CENTER);
        num.addView(Ui.smallIcon(a, R.drawable.ic_s2_star, GOLD, 30));
        TextView points = Ui.text(a, "0", 34, GOLD);
        points.setTypeface(Typeface.DEFAULT_BOLD);
        points.setPadding(Ui.dp(a, 8), 0, 0, 0);
        num.addView(points);
        card.addView(num);
        TextView unit = Ui.text(a, Tr.t("sp_points", "support points"), 13, Ui.TEXT_2);
        unit.setGravity(Gravity.CENTER);
        card.addView(unit);
        TextView where = Ui.text(a, "", 11.5f, Ui.TEXT_3);
        where.setGravity(Gravity.CENTER);
        where.setPadding(0, Ui.dp(a, 6), 0, 0);
        card.addView(where, Ui.matchWrap());
        col.addView(card, Ui.matchWrap());

        TextView sub = Ui.text(a, String.format(Locale.US, Tr.t("sp_sub", "Each ad you watch gives you %d points and one hour without ads, and helps keep Star3D free."), SupportPoints.PER_AD), 13.5f, Ui.TEXT_2);
        sub.setLineSpacing(0, 1.15f);
        sub.setPadding(0, Ui.dp(a, 12), 0, 0);
        col.addView(sub, Ui.matchWrap());
        TextView state = Ui.text(a, "", 13, Ui.ACCENT);
        state.setPadding(0, Ui.dp(a, 6), 0, Ui.dp(a, 2));
        col.addView(state, Ui.matchWrap());

        TextView watch = Ui.text(a, "", 15, 0xFFFFFFFF);
        watch.setTypeface(Typeface.DEFAULT_BOLD);
        watch.setGravity(Gravity.CENTER);
        watch.setBackground(Ui.ripple(Ui.ACCENT, Ui.dp(a, 12)));
        col.addView(watch, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(a, 48)), a, 0, 8, 0, 4));

        // ---- what the points buy
        col.addView(Ui.sectionLabel(a, Tr.t("sp_use", "Use your points")));
        final TextView[] costBtns = new TextView[3];
        String[][] items = {
                {SupportPoints.DAY_NO_ADS, Tr.t("sp_day", "A day without ads"), Tr.t("sp_day_d", "24 hours with no ads in the editor.")},
                {SupportPoints.HOUR_NO_ADS, Tr.t("sp_hour", "An hour without ads"), Tr.t("sp_hour_d", "Without watching a video now.")},
                {SupportPoints.EXPORT_PASS, Tr.t("sp_export", "Export without the ad wait"), Tr.t("sp_export_d", "Your next APK export starts right away.")},
        };
        int[] icons = {R.drawable.ic_s2_no_ads, R.drawable.ic_s2_timer, R.drawable.ic_s2_export};
        final Runnable[] update = new Runnable[1];
        for (int i = 0; i < items.length; i++) {
            final String id = items[i][0];
            LinearLayout row = Ui.row(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
            row.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(a, 12), Ui.BORDER, Ui.dp(a, 1)));
            row.addView(Ui.smallIcon(a, icons[i], Ui.TEXT_2, 22));
            LinearLayout tx = Ui.column(a);
            tx.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 8), 0);
            TextView t = Ui.text(a, items[i][1], 14.5f, Ui.TEXT);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            tx.addView(t);
            tx.addView(Ui.text(a, items[i][2], 12, Ui.TEXT_3));
            row.addView(tx, Ui.weight(1));
            TextView cost = Ui.text(a, String.valueOf(SupportPoints.cost(id)), 14, 0xFF1A1A1A);
            cost.setTypeface(Typeface.DEFAULT_BOLD);
            cost.setGravity(Gravity.CENTER);
            cost.setCompoundDrawablePadding(Ui.dp(a, 4));
            cost.setPadding(Ui.dp(a, 12), Ui.dp(a, 7), Ui.dp(a, 12), Ui.dp(a, 7));
            cost.setOnClickListener(v -> {
                if (SupportPoints.buy(a, id)) {
                    if (!SupportPoints.EXPORT_PASS.equals(id)) AdsManager.removeEditorBanner();
                    Ui.toast(a, Tr.t("sp_bought", "Done, enjoy!"));
                } else {
                    Ui.toast(a, String.format(Locale.US, Tr.t("sp_need", "You need %d more points: watch an ad to get them."),
                            SupportPoints.cost(id) - SupportPoints.balance(a)));
                }
                update[0].run();
            });
            costBtns[i] = cost;
            row.addView(cost);
            col.addView(row, Ui.margins(Ui.matchWrap(), a, 0, 6, 0, 0));
        }

        TextView other = Ui.text(a, Tr.t("noads_other", "Other ways to support (no ads with a balance of $1 or more)"), 13, Ui.ACCENT);
        other.setGravity(Gravity.CENTER);
        other.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 6));
        col.addView(other, Ui.matchWrap());

        update[0] = () -> a.runOnUiThread(() -> {
            int bal = SupportPoints.balance(a);
            points.setText(String.valueOf(bal));
            boolean acc = SupportPoints.onAccount(a);
            String w = acc ? Tr.t("sp_on_account", "Saved on your SUDA3D account") : Tr.t("sp_on_phone", "Saved on this phone. Sign in to SUDA3D to keep them on your account.");
            int passes = SupportPoints.exportPasses(a);
            if (passes > 0) w += "\n" + String.format(Locale.US, Tr.t("sp_passes", "Exports without the ad wait: %d"), passes);
            where.setText(w);
            long until = AdsManager.rewardFreeUntil(a), now = System.currentTimeMillis();
            boolean ready = AdsManager.rewardedReady();
            state.setText(until > now
                    ? String.format(Locale.US, Tr.t("ads_free_left", "No ads for %d more min"), Math.max(1, (until - now) / 60000))
                    : Tr.t("noads_state_on", "Ads are on"));
            watch.setText(ready ? String.format(Locale.US, Tr.t("sp_watch", "Watch an ad  +%d"), SupportPoints.PER_AD) : Tr.t("ads_reward_loading", "Loading video..."));
            watch.setAlpha(ready ? 1f : 0.6f);
            for (int i = 0; i < costBtns.length; i++) {
                boolean can = bal >= SupportPoints.cost(items[i][0]);
                costBtns[i].setBackground(Ui.ripple(can ? GOLD : 0xFF5A5448, Ui.dp(a, 20)));
                costBtns[i].setTextColor(can ? 0xFF1A1A1A : 0xFFBDB6A6);
            }
            if (changed != null) changed.run();
        });

        ScrollView sv = new ScrollView(a);
        sv.addView(col);
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(Tr.t("sp_title", "Support points"))
                .setView(sv)
                .setNegativeButton(Tr.t("close", "Close"), null)
                .create();
        watch.setOnClickListener(v -> {
            if (!AdsManager.rewardedReady()) {
                AdsManager.loadRewarded(a, update[0]);
                Ui.toast(a, Tr.t("ads_reward_loading", "Loading video..."));
                return;
            }
            AdsManager.showRewarded(a, () -> a.runOnUiThread(() -> {
                SupportPoints.earn(a);
                AdsManager.removeEditorBanner();
                Ui.toast(a, String.format(Locale.US, Tr.t("sp_thanks", "Thank you! +%d points and no ads for 1 hour."), SupportPoints.PER_AD));
                update[0].run();
            }), update[0]);
        });
        other.setOnClickListener(v -> {
            d.dismiss();
            a.startActivity(new Intent(a, com.star4droid.star2d.Activities.DonateActivity.class));
        });
        SupportPoints.addListener(update[0]);
        d.setOnDismissListener(x -> SupportPoints.removeListener(update[0]));
        d.show();
        Ui.fitDialog(d);
        AdsManager.init(a);
        AdsManager.loadRewarded(a, update[0]);
        update[0].run();
    }
}
