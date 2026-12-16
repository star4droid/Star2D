package com.star4droid.star2d.ads;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Support points: every rewarded ad watched to the end gives {@link #PER_AD} points; the user spends them on small
 * conveniences (a day without ads, an export without the ad wait). No money value.
 * Kept on the phone; when signed in to SUDA3D the account's balance is the real one: the server adds points only for
 * ads Google confirms to it (AdMob server-side verification, see AdsManager.applyVerification), not for what the app
 * reports, so a changed app cannot make points. The app shows a watched ad's points right away and sends what it
 * spent; the next sync replaces the shown balance with the server's.
 */
public final class SupportPoints {
    private SupportPoints() {}

    public static final int PER_AD = 10;

    /** What the points buy: {id, cost}. Names and descriptions are in SupportPointsDialog. */
    public static final String DAY_NO_ADS = "day_no_ads", HOUR_NO_ADS = "hour_no_ads", EXPORT_PASS = "export_pass";
    public static final int COST_DAY = 100, COST_HOUR = 20, COST_EXPORT = 10;

    private static final String PREFS = "support_points";
    private static final CopyOnWriteArrayList<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static volatile boolean syncing;

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Current balance (account balance + changes not sent yet). */
    public static int balance(Context c) {
        SharedPreferences p = p(c);
        return Math.max(0, p.getInt("base", 0) + p.getInt("pe", 0) - p.getInt("ps", 0));
    }

    /** All rewarded ads watched on this phone. */
    public static int adsWatched(Context c) {
        return p(c).getInt("views_total", 0);
    }

    public static int exportPasses(Context c) {
        return p(c).getInt("export_passes", 0);
    }

    /** True when the balance lives on the SUDA3D account (signed in). */
    public static boolean onAccount(Context c) {
        try { return com.star4droid.star2d.suda.Suda3D.loggedIn(c); } catch (Throwable t) { return false; }
    }

    /** A rewarded ad was watched to the end. */
    public static synchronized void earn(Context c) {
        SharedPreferences p = p(c);
        p.edit().putInt("pe", p.getInt("pe", 0) + PER_AD).putInt("pv", p.getInt("pv", 0) + 1)
                .putInt("views_total", p.getInt("views_total", 0) + 1).apply();
        changed();
        // Google's confirmation reaches the server a few seconds after the ad closes: sync after it
        final Context app = c.getApplicationContext();
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> sync(app), 8000);
    }

    /** Spends points on an item; false when the balance is too low. */
    public static synchronized boolean buy(Context c, String item) {
        int cost = cost(item);
        if (cost <= 0 || balance(c) < cost) return false;
        SharedPreferences p = p(c);
        SharedPreferences.Editor e = p.edit().putInt("ps", p.getInt("ps", 0) + cost);
        e.apply();
        SharedPreferences ads = c.getSharedPreferences("ads", Context.MODE_PRIVATE);
        long base = Math.max(System.currentTimeMillis(), ads.getLong("free_until", 0));
        switch (item) {
            case DAY_NO_ADS: ads.edit().putLong("free_until", base + 24L * 3600_000L).apply(); break;
            case HOUR_NO_ADS: ads.edit().putLong("free_until", base + 3600_000L).apply(); break;
            case EXPORT_PASS: p.edit().putInt("export_passes", exportPasses(c) + 1).apply(); break;
        }
        changed();
        sync(c);
        return true;
    }

    public static int cost(String item) {
        switch (item) {
            case DAY_NO_ADS: return COST_DAY;
            case HOUR_NO_ADS: return COST_HOUR;
            case EXPORT_PASS: return COST_EXPORT;
            default: return 0;
        }
    }

    /** Uses one "export without the ad wait" pass, if there is one. */
    public static synchronized boolean useExportPass(Context c) {
        int n = exportPasses(c);
        if (n <= 0) return false;
        p(c).edit().putInt("export_passes", n - 1).apply();
        changed();
        return true;
    }

    /** The account's balance from GET /me (changes not sent yet stay on top of it). */
    public static void fromServer(Context c, int points) {
        p(c).edit().putInt("base", Math.max(0, points)).apply();
        changed();
    }

    /** Sends the waiting changes to the account (signed in only); quiet on errors, they are sent next time. */
    public static void sync(Context c) {
        if (!onAccount(c) || syncing) return;
        final Context app = c.getApplicationContext();
        final int pe, ps, pv;
        synchronized (SupportPoints.class) {
            SharedPreferences p = p(app);
            pe = p.getInt("pe", 0);
            ps = p.getInt("ps", 0);
            pv = p.getInt("pv", 0);
        }
        syncing = true;
        com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
            try {
                int total = com.star4droid.star2d.suda.Suda3D.syncAdPoints(app, pe, ps, pv);
                synchronized (SupportPoints.class) {
                    SharedPreferences p = p(app);
                    p.edit().putInt("base", Math.max(0, total))
                            .putInt("pe", Math.max(0, p.getInt("pe", 0) - pe))
                            .putInt("ps", Math.max(0, p.getInt("ps", 0) - ps))
                            .putInt("pv", Math.max(0, p.getInt("pv", 0) - pv)).apply();
                }
                changed();
            } catch (Throwable ignored) {
            } finally {
                syncing = false;
            }
        });
    }

    public static void addListener(Runnable r) { LISTENERS.addIfAbsent(r); }
    public static void removeListener(Runnable r) { LISTENERS.remove(r); }

    private static void changed() {
        for (Runnable r : LISTENERS) try { r.run(); } catch (Throwable ignored) {}
    }
}
