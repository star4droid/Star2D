package com.star4droid.star2d.ads;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.Locale;

/**
 * Before a project / game / blocks download from the store: a short wait while a rewarded ad loads, then the question
 * "Would you like to watch an ad?" (never forced). Watching to the end gives support points, shown before the download
 * goes on. No ad in time (offline, no fill) = the download starts as usual. Users without ads download at once.
 */
public final class DownloadAdGate {
    private static final long MIN_WAIT_MS = 1500, MAX_WAIT_MS = 4500, POLL_MS = 250;

    private final Activity a;
    private final Runnable download;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Dialog dlg;
    private final LinearLayout waitBox, askBox;
    private long started;
    private boolean finished;

    /** Runs {@code download} after the optional ad (right away when this user has no ads). */
    public static void run(Activity a, Runnable download) {
        boolean ads;
        try { ads = AdsManager.adsEnabled(a); } catch (Throwable t) { ads = false; }
        if (!ads || a.isFinishing()) { download.run(); return; }
        try {
            new DownloadAdGate(a, download).start();
        } catch (Throwable t) {
            download.run(); // never the reason a download fails
        }
    }

    private DownloadAdGate(Activity a, Runnable download) {
        this.a = a;
        this.download = download;
        Tr.init(a);
        dlg = new Dialog(a);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dlg.setCancelable(true);
        dlg.setCanceledOnTouchOutside(false);
        dlg.setOnCancelListener(d -> { finished = true; h.removeCallbacksAndMessages(null); }); // back = no download

        LinearLayout root = Ui.column(a);
        root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(a, 18), Ui.BORDER, Ui.dp(a, 1)));
        root.setPadding(Ui.dp(a, 22), Ui.dp(a, 22), Ui.dp(a, 22), Ui.dp(a, 16));

        // ---- state 1: a short wait
        waitBox = Ui.column(a);
        waitBox.setGravity(Gravity.CENTER_HORIZONTAL);
        waitBox.addView(new ProgressBar(a), new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 56)));
        TextView wt = Ui.text(a, Tr.t("dlad_wait", "Preparing the download..."), 15, Ui.TEXT);
        wt.setGravity(Gravity.CENTER);
        wt.setPadding(0, Ui.dp(a, 12), 0, Ui.dp(a, 4));
        waitBox.addView(wt, Ui.matchWrap());
        root.addView(waitBox, Ui.matchWrap());

        // ---- state 2: the question
        askBox = Ui.column(a);
        askBox.setGravity(Gravity.CENTER_HORIZONTAL);
        askBox.setVisibility(View.GONE);
        askBox.addView(Ui.smallIcon(a, R.drawable.ic_s2_gift, 0xFFFFC94D, 44));
        TextView at = Ui.title(a, Tr.t("dlad_title", "Would you like to watch an ad?"));
        at.setGravity(Gravity.CENTER);
        at.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 6));
        askBox.addView(at, Ui.matchWrap());
        TextView msg = Ui.text(a, Tr.t("dlad_msg", "I know you hate ads, sorry 🥲. But I won't force you."), 14, Ui.TEXT_2);
        msg.setGravity(Gravity.CENTER);
        msg.setLineSpacing(0, 1.2f);
        askBox.addView(msg, Ui.matchWrap());
        TextView reward = Ui.text(a, String.format(Locale.US, Tr.t("dlad_reward", "Reward: %d support points"), SupportPoints.PER_AD), 13, 0xFFFFC94D);
        reward.setGravity(Gravity.CENTER);
        reward.setPadding(0, Ui.dp(a, 8), 0, 0);
        askBox.addView(reward, Ui.matchWrap());
        TextView watch = button(String.format(Locale.US, Tr.t("dlad_watch", "Watch the ad  +%d"), SupportPoints.PER_AD), true);
        watch.setOnClickListener(v -> watch());
        TextView skip = button(Tr.t("dlad_skip", "Download without an ad"), false);
        skip.setOnClickListener(v -> finish());
        askBox.addView(watch, Ui.margins(Ui.matchWrap(), a, 0, 16, 0, 0));
        askBox.addView(skip, Ui.margins(Ui.matchWrap(), a, 0, 8, 0, 0));
        root.addView(askBox, Ui.matchWrap());

        dlg.setContentView(root);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            int width = Math.min(a.getResources().getDisplayMetrics().widthPixels - Ui.dp(a, 40), Ui.dp(a, 380));
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private TextView button(String s, boolean primary) {
        TextView b = Ui.text(a, s, 15, primary ? 0xFFFFFFFF : Ui.TEXT_2);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, Ui.dp(a, 13), 0, Ui.dp(a, 13));
        b.setBackground(primary ? Ui.ripple(Ui.ACCENT, Ui.dp(a, 12)) : Ui.rounded(Ui.SURFACE_2, Ui.dp(a, 12), Ui.BORDER, Ui.dp(a, 1)));
        return b;
    }

    private void start() {
        started = System.currentTimeMillis();
        AdsManager.loadRewarded(a, null);
        dlg.show();
        h.postDelayed(this::poll, POLL_MS);
    }

    private void poll() {
        if (finished) return;
        long t = System.currentTimeMillis() - started;
        boolean ready = AdsManager.rewardedReady();
        if (ready && t >= MIN_WAIT_MS) {
            waitBox.setVisibility(View.GONE);
            askBox.setVisibility(View.VISIBLE);
        } else if (t >= MAX_WAIT_MS) {
            finish(); // no ad: download as usual
        } else h.postDelayed(this::poll, POLL_MS);
    }

    private void watch() {
        if (finished) return;
        finished = true;
        h.removeCallbacksAndMessages(null);
        try { dlg.dismiss(); } catch (Throwable ignored) {}
        final boolean[] rewarded = {false};
        boolean shown = AdsManager.showRewardedForGame(a,
                () -> { rewarded[0] = true; SupportPoints.earn(a); },
                () -> a.runOnUiThread(() -> { if (rewarded[0]) thanks(); else download.run(); }));
        if (!shown) download.run();
    }

    /** The reward, then the download. */
    private void thanks() {
        if (a.isFinishing()) { download.run(); return; }
        try {
            androidx.appcompat.app.AlertDialog d = new androidx.appcompat.app.AlertDialog.Builder(a)
                    .setTitle(Tr.t("dlad_thanks_title", "Thank you!"))
                    .setMessage(String.format(Locale.US, Tr.t("dlad_thanks", "You got %1$d support points (you have %2$d now). Spend them from the Support points button in the editor."),
                            SupportPoints.PER_AD, SupportPoints.balance(a)))
                    .setPositiveButton(Tr.t("dlad_continue", "Continue the download"), null)
                    .create();
            d.setOnDismissListener(x -> download.run());
            d.show();
            Ui.fitDialog(d);
        } catch (Throwable t) {
            download.run();
        }
    }

    private void finish() {
        if (finished) return;
        finished = true;
        h.removeCallbacksAndMessages(null);
        try { dlg.dismiss(); } catch (Throwable ignored) {}
        download.run();
    }
}
