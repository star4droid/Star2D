package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.star4droid.star2d.ads.AdsManager;
import com.star4droid.star2d.evo.BuildConfig;
import com.star4droid.star2d.evo.R;

import java.util.Locale;

/**
 * The "No ads" button of the editor's top bar: one short video = one hour without ads (AdsManager's rewarded video),
 * or another way to support the engine. Shown only in builds with ads, to users without a paid balance.
 */
public final class NoAdsDialog {
    private NoAdsDialog() {}

    static final int ON = 0xFF81C784, OFF = 0xFFFFB74D;

    /** The top bar button, or null when ads cannot show for this user. */
    public static ImageView button(Activity a) {
        if (!BuildConfig.ADS_ENABLED || AdsManager.adFreeByPurchase(a)) return null;
        ImageView b = Ui.iconButton(a, R.drawable.ic_s2_no_ads, Tr.t("noads_title", "No ads"), null);
        b.setOnClickListener(v -> show(a, () -> tint(a, b)));
        tint(a, b);
        return b;
    }

    static void tint(Activity a, ImageView b) {
        b.setImageTintList(ColorStateList.valueOf(AdsManager.adFreeByReward(a) ? ON : OFF));
    }

    public static void show(Activity a, Runnable changed) {
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 20), Ui.dp(a, 4), Ui.dp(a, 20), Ui.dp(a, 4));
        TextView sub = Ui.text(a, Tr.t("noads_sub", "Watch one short video and use the editor without ads for one hour. It also helps fund Star3D."), 13.5f, Ui.TEXT_2);
        col.addView(sub, Ui.matchWrap());
        TextView state = Ui.text(a, "", 13, Ui.ACCENT);
        state.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 2));
        col.addView(state, Ui.matchWrap());
        TextView watch = Ui.text(a, "", 15, 0xFFFFFFFF);
        watch.setTypeface(Typeface.DEFAULT_BOLD);
        watch.setGravity(Gravity.CENTER);
        watch.setBackground(Ui.ripple(Ui.ACCENT, Ui.dp(a, 12)));
        col.addView(watch, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(a, 48)), a, 0, 10, 0, 4));
        TextView other = Ui.text(a, Tr.t("noads_other", "Other ways to support (no ads with a balance of $1 or more)"), 13, Ui.ACCENT);
        other.setGravity(Gravity.CENTER);
        other.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 6));
        col.addView(other, Ui.matchWrap());

        final Runnable[] update = new Runnable[1];
        update[0] = () -> a.runOnUiThread(() -> {
            long until = AdsManager.rewardFreeUntil(a), now = System.currentTimeMillis();
            boolean ready = AdsManager.rewardedReady();
            state.setText(until > now
                    ? String.format(Locale.US, Tr.t("ads_free_left", "No ads for %d more min"), Math.max(1, (until - now) / 60000))
                    : Tr.t("noads_state_on", "Ads are on"));
            watch.setText(ready ? (until > now ? Tr.t("noads_more", "Watch another (+1 hour)") : Tr.t("ads_reward_btn", "Watch video")) : Tr.t("ads_reward_loading", "Loading video..."));
            watch.setAlpha(ready ? 1f : 0.6f);
            if (changed != null) changed.run();
        });
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(Tr.t("noads_title", "No ads"))
                .setView(col)
                .setNegativeButton(Tr.t("close", "Close"), null)
                .create();
        watch.setOnClickListener(v -> {
            if (!AdsManager.rewardedReady()) {
                AdsManager.loadRewarded(a, update[0]);
                Ui.toast(a, Tr.t("ads_reward_loading", "Loading video..."));
                return;
            }
            AdsManager.showRewarded(a, () -> a.runOnUiThread(() -> {
                AdsManager.removeEditorBanner();
                Ui.toast(a, Tr.t("ads_thanks", "Thank you! No ads for 1 hour."));
                update[0].run();
            }), update[0]);
        });
        other.setOnClickListener(v -> {
            d.dismiss();
            a.startActivity(new Intent(a, com.star4droid.star2d.Activities.DonateActivity.class));
        });
        d.show();
        Ui.fitDialog(d);
        AdsManager.init(a);
        AdsManager.loadRewarded(a, update[0]);
        update[0].run();
    }
}
