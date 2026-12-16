package com.star4droid.star2d.ads;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.Locale;

/**
 * A polite, optional "support Star3D" prompt after every 10 minutes of real work in an open project: counted only
 * while the editor is on screen with focus (not while a game preview, a dialog or another app is open). At most twice a
 * session; never for users without ads, during an ad-free hour, or when no rewarded video is ready. Watching gives
 * support points and an hour without ads (a rewarded ad must give a reward).
 */
public final class SupportReminder {
    private SupportReminder() {}

    private static final long EVERY_MS = 10 * 60_000L, TICK_MS = 30_000L;
    private static final int MAX_PER_SESSION = 2;

    private static final Handler H = new Handler(Looper.getMainLooper());
    private static Activity activity;
    private static long active;
    private static int shown;
    private static boolean running;

    private static final Runnable TICK = new Runnable() {
        @Override public void run() {
            Activity a = activity;
            if (a == null) { running = false; return; }
            try {
                if (AdsManager.editorOpen() && a.hasWindowFocus() && !a.isFinishing() && !playing()) active += TICK_MS;
                if (active >= EVERY_MS && shown < MAX_PER_SESSION) {
                    if (!AdsManager.adsEnabled(a)) active = 0; // ad-free: start counting again later
                    else if (!AdsManager.rewardedReady()) AdsManager.loadRewarded(a, null); // try again next tick
                    else if (!playing()) { active = 0; shown++; show(a); }
                }
            } catch (Throwable ignored) {}
            H.postDelayed(this, TICK_MS);
        }
    };

    /** A game preview is running: no time counted, no prompt. */
    private static boolean playing() {
        try {
            com.star4droid.star2d.editor.TestApp app = com.star4droid.star2d.ui.Bridge.app();
            return app != null && app.isPlaying();
        } catch (Throwable t) { return false; }
    }

    /** From the editor's onResume. */
    public static void resume(Activity a) {
        activity = a;
        if (running) return;
        running = true;
        H.postDelayed(TICK, TICK_MS);
    }

    /** From the editor's onPause: the time stops. */
    public static void pause(Activity a) {
        if (activity == a) activity = null;
        H.removeCallbacks(TICK);
        running = false;
    }

    static void show(Activity a) {
        Tr.init(a);
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 22), Ui.dp(a, 8), Ui.dp(a, 22), Ui.dp(a, 4));
        TextView msg = Ui.text(a, Tr.t("sr_msg", "Sorry to interrupt you.\nIf it were up to me, Star3D would have no ads at all, but ads are what keep it free and growing.\n\nWould you like to watch a short ad to support the engine? You can ignore this, but watching one means a lot to me. Thank you."), 14.5f, Ui.TEXT_2);
        msg.setLineSpacing(0, 1.25f);
        col.addView(msg, Ui.matchWrap());
        TextView reward = Ui.text(a, String.format(Locale.US, Tr.t("sr_reward", "You get %d support points and one hour without ads."), SupportPoints.PER_AD), 13, 0xFFFFC94D);
        reward.setTypeface(Typeface.DEFAULT_BOLD);
        reward.setGravity(Gravity.START);
        reward.setPadding(0, Ui.dp(a, 10), 0, 0);
        col.addView(reward, Ui.matchWrap());
        AlertDialog d = new AlertDialog.Builder(a)
                .setTitle(Tr.t("sr_title", "Support Star3D?"))
                .setView(col)
                .setPositiveButton(Tr.t("sr_watch", "Watch and support"), (x, w) -> AdsManager.showRewarded(a, () -> a.runOnUiThread(() -> {
                    SupportPoints.earn(a);
                    AdsManager.removeEditorBanner();
                    Ui.toast(a, String.format(Locale.US, Tr.t("sp_thanks", "Thank you! +%d points and no ads for 1 hour."), SupportPoints.PER_AD));
                }), null))
                .setNegativeButton(Tr.t("sr_later", "Not now"), null)
                .create();
        d.show();
        Ui.fitDialog(d);
    }
}
