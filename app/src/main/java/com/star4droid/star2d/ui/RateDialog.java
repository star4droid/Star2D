package com.star4droid.star2d.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;

/**
 * "How do you rate Star3D?": asked once, when the user leaves a project after working in it for a while. Tapping any
 * number of stars thanks the user and opens the engine's page on Google Play to write the review there (every star
 * count goes to Play: nothing is filtered). "Later" closes it; it is not asked again either way.
 */
public final class RateDialog {
    private RateDialog() {}

    private static final String PREFS = "rate_dialog";
    /** Minimum time in the project before it can be asked (so it never comes right after opening one by mistake). */
    private static final long MIN_PROJECT_MS = 60_000L;
    private static long openedAt;

    public static void onProjectOpened() { openedAt = System.currentTimeMillis(); }

    private static SharedPreferences p(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    public static boolean asked(Context c) { return p(c).getBoolean("asked", false); }

    /** Called when a project is closed (no interstitial on screen): shows the dialog the one time it is due. */
    public static void onProjectClosed(Activity a) {
        if (asked(a) || openedAt == 0 || System.currentTimeMillis() - openedAt < MIN_PROJECT_MS) return;
        a.getWindow().getDecorView().postDelayed(() -> {
            if (!a.isFinishing() && !asked(a)) show(a);
        }, 450);
    }

    public static void show(Activity a) {
        Tr.init(a);
        p(a).edit().putBoolean("asked", true).apply();
        final Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = Ui.column(a);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(Ui.dp(a, 22), Ui.dp(a, 22), Ui.dp(a, 22), Ui.dp(a, 14));
        card.setBackground(Ui.rounded(0xFF1B1F27, Ui.dp(a, 22), 0xFF2E3644, Math.max(1, Ui.dp(a, 1))));

        // the app's own icon in a soft gold halo
        ImageView logo = new ImageView(a);
        logo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(Ui.dp(a, 72), Ui.dp(a, 72));
        logo.setBackground(Ui.rounded(0x22FFC94D, Ui.dp(a, 36)));
        logo.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
        card.addView(logo, llp);

        TextView title = Ui.text(a, Tr.t("rate_title", "How do you rate Star3D?"), 19, 0xFFFFFFFF);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 4));
        card.addView(title, Ui.matchWrap());
        TextView sub = Ui.text(a, Tr.t("rate_sub", "Your rating on Google Play helps other game makers find the engine, and helps me keep improving it."), 13.5f, Ui.TEXT_2);
        sub.setGravity(Gravity.CENTER);
        sub.setLineSpacing(0, 1.15f);
        card.addView(sub, Ui.matchWrap());

        final TextView note = Ui.text(a, Tr.t("rate_tap", "Tap a star"), 12.5f, Ui.TEXT_3);
        note.setGravity(Gravity.CENTER);

        LinearLayout stars = Ui.row(a);
        stars.setGravity(Gravity.CENTER);
        stars.setPadding(0, Ui.dp(a, 16), 0, Ui.dp(a, 6));
        // Arabic: the first star stays on the left like on Google Play
        stars.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        final ImageView[] s = new ImageView[5];
        final boolean[] done = {false};
        for (int i = 0; i < 5; i++) {
            final int n = i + 1;
            ImageView st = new ImageView(a);
            st.setImageResource(R.drawable.ic_s2_star_border);
            st.setColorFilter(0xFF7C8595);
            st.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4));
            st.setContentDescription(n + " / 5");
            st.setOnClickListener(v -> {
                if (done[0]) return;
                done[0] = true;
                for (int k = 0; k < 5; k++) {
                    final ImageView sk = s[k];
                    final boolean on = k < n;
                    sk.postDelayed(() -> {
                        sk.setImageResource(on ? R.drawable.ic_s2_star : R.drawable.ic_s2_star_border);
                        sk.setColorFilter(on ? 0xFFFFC94D : 0xFF7C8595);
                        if (on) {
                            sk.setScaleX(0.4f); sk.setScaleY(0.4f);
                            sk.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(new OvershootInterpolator(3.2f)).start();
                        }
                    }, k * 70L);
                }
                note.setTextColor(0xFFFFC94D);
                note.setText(Tr.t("rate_thanks", "Thank you! Opening Google Play..."));
                v.postDelayed(() -> {
                    d.dismiss();
                    openPlay(a);
                }, 5 * 70L + 650);
            });
            s[i] = st;
            stars.addView(st, new LinearLayout.LayoutParams(Ui.dp(a, 50), Ui.dp(a, 50)));
        }
        card.addView(stars, Ui.matchWrap());
        card.addView(note, Ui.matchWrap());

        TextView later = Ui.text(a, Tr.t("rate_later", "Later"), 14, Ui.TEXT_2);
        later.setGravity(Gravity.CENTER);
        later.setPadding(Ui.dp(a, 24), Ui.dp(a, 12), Ui.dp(a, 24), Ui.dp(a, 8));
        later.setOnClickListener(v -> d.dismiss());
        card.addView(later, Ui.matchWrap());

        d.setContentView(card);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(Math.min(Ui.dp(a, 360), (int) (a.getResources().getDisplayMetrics().widthPixels * 0.9f)), -2);
        }
        d.show();
        // the card pops in, then the stars twinkle once to invite a tap
        card.setScaleX(0.85f); card.setScaleY(0.85f); card.setAlpha(0f);
        card.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(260).setInterpolator(new OvershootInterpolator(1.6f)).start();
        for (int i = 0; i < 5; i++) {
            final ImageView st = s[i];
            st.postDelayed(() -> { if (!done[0]) st.animate().scaleX(1.2f).scaleY(1.2f).setDuration(140).withEndAction(() -> st.animate().scaleX(1f).scaleY(1f).setDuration(160).start()).start(); }, 420 + i * 90L);
        }
    }

    /** The Play Store app on the engine's page (the browser when Play is missing). */
    public static void openPlay(Activity a) {
        String pkg = a.getPackageName();
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
            i.setPackage("com.android.vending");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT | Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
            a.startActivity(i);
        } catch (Throwable t) {
            try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=" + pkg))); } catch (Throwable ignored) {}
        }
    }
}
