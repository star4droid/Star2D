package com.star4droid.star2d.ads;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import com.star4droid.star2d.evo.BuildConfig;
import com.star4droid.star2d.suda.Suda3D;

/**
 * Ads, kept deliberately gentle (and inside AdMob policy):
 *  - one adaptive banner at the bottom of the projects screen, and one in the editor (top strip in portrait, side column on wide landscape screens; part of the layout, never over the canvas or the game),
 *  - one interstitial when the user CLOSES a project (a natural pause), at most once per 3 minutes, never in the first
 *    minute of a session. It is requested when a project is OPENED (the close is the next place it can show) and only
 *    then: requesting at app start and after every close left most loaded ads expired or never shown (AdMob: ~7,000
 *    loaded, 23% shown). A loaded ad older than 55 minutes is dropped (AdMob ads expire after an hour),
 *  - an optional rewarded video (Support page) = 1 hour without ads,
 *  - none of this for users who bought credits and still hold at least $1.
 * Consent (GDPR/UMP) is asked before the first ad request. Ids are Google TEST ids unless real ones are given at build time.
 */
public final class AdsManager {
    private static final String PREFS = "ads_state";
    private static final long INTERSTITIAL_GAP_MS = 3 * 60_000L, SESSION_GRACE_MS = 60_000L, REWARD_FREE_MS = 60 * 60_000L;
    private static final int MIN_CLOSES = 1;
    /** $1 = 100 credits */
    private static final double AD_FREE_CREDITS = 100;

    private static boolean consentDone, sdkStarted;
    private static volatile String lastError = "";
    private static InterstitialAd interstitial;
    private static long interstitialAt;
    private static boolean loadingInterstitial;
    /** AdMob full screen ads expire 1 hour after loading; one older than this is not shown (it would fail) but replaced. */
    private static final long AD_MAX_AGE_MS = 55 * 60_000L;
    private static RewardedAd rewarded;
    private static long rewardedAt;
    private static boolean loadingRewarded;
    private static AdView banner;
    private static final long sessionStart = System.currentTimeMillis();
    private static int closes;
    private static long lastInterstitial;

    private AdsManager() {}

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** Paid user with at least $1 left: no ads at all. Falls back below $1 (credits < 0 means unknown -> keep current rule: ads on). */
    public static boolean adFreeByPurchase(Context c) {
        try { return Suda3D.loggedIn(c) && Suda3D.paid(c) && Suda3D.credits(c) >= AD_FREE_CREDITS; } catch (Throwable t) { return false; }
    }
    public static boolean adFreeByReward(Context c) { return System.currentTimeMillis() < prefs(c).getLong("free_until", 0); }
    public static long rewardFreeUntil(Context c) { return prefs(c).getLong("free_until", 0); }
    public static boolean adsEnabled(Context c) { return BuildConfig.ADS_ENABLED && !adFreeByPurchase(c) && !adFreeByReward(c); }

    /** One readable line for the Support page: why ads are (not) showing. */
    public static String status(Context c) {
        StringBuilder b = new StringBuilder();
        b.append(BuildConfig.ADS_ENABLED ? "ads in build: yes" : "ads in build: NO (no AdMob ids in this build)");
        if (BuildConfig.ADS_ENABLED) {
            b.append(adFreeByPurchase(c) ? "\nad-free: balance is $1 or more" : "\nad-free by balance: no");
            b.append(adFreeByReward(c) ? "\nad-free: reward active" : "");
            b.append("\nSDK started: ").append(sdkStarted).append(", banner: ").append(banner == null ? "none" : banner.getVisibility() == View.VISIBLE ? "shown" : "loading/no fill");
            b.append("\neditor banner: ").append(editorBanner == null ? "none" : bannerLoaded ? "loaded" : "loading/no fill");
            if (!lastError.isEmpty()) b.append("\nlast error: ").append(lastError);
        }
        return b.toString();
    }

    /** Ask for consent (EEA/UK get the Google form), then start the SDK. Safe to call repeatedly. */
    public static void init(Activity a) {
        SupportPoints.sync(a); // points counted offline / before signing in go to the account
        if (consentDone || !BuildConfig.ADS_ENABLED) return;
        try {
            ConsentInformation ci = UserMessagingPlatform.getConsentInformation(a);
            ci.requestConsentInfoUpdate(a, new ConsentRequestParameters.Builder().build(),
                    () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(a, err -> startSdk(a, ci)),
                    err -> startSdk(a, ci));
            if (ci.canRequestAds()) startSdk(a, ci);
        } catch (Throwable t) { /* ads are optional; never break the app */ }
    }

    private static synchronized void startSdk(Activity a, ConsentInformation ci) {
        if (sdkStarted || !ci.canRequestAds()) return;
        sdkStarted = true; consentDone = true;
        Suda3D.IO.execute(() -> {
            try {
                MobileAds.initialize(a.getApplicationContext(), s -> a.runOnUiThread(() -> { preload(a); if (pendingHost != null) attachBanner(a, pendingHost); if (editorRoot != null) attachEditorBanner(a, editorRoot, editorContent); }));
            } catch (Throwable t) { sdkStarted = false; }
        });
    }

    /** Privacy options entry (required in EEA): true when the user can reopen the consent form. */
    public static boolean privacyOptionsRequired(Context c) {
        try { return UserMessagingPlatform.getConsentInformation(c).getPrivacyOptionsRequirementStatus() == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED; } catch (Throwable t) { return false; }
    }
    public static void showPrivacyOptions(Activity a) {
        try { UserMessagingPlatform.showPrivacyOptionsForm(a, err -> {}); } catch (Throwable ignored) {}
    }

    private static void preload(Activity a) {
        // nothing full screen at app start: the interstitial is asked for when a project opens (onProjectOpened)
        if (editorOpen && adsEnabled(a)) loadInterstitial(a);
    }

    /** The loaded interstitial, or null when there is none or it is too old to show. */
    private static InterstitialAd freshInterstitial() {
        if (interstitial != null && System.currentTimeMillis() - interstitialAt > AD_MAX_AGE_MS) interstitial = null;
        return interstitial;
    }

    private static void loadInterstitial(Context c) {
        if (!sdkStarted || freshInterstitial() != null || loadingInterstitial) return;
        loadingInterstitial = true;
        InterstitialAd.load(c, BuildConfig.ADMOB_INTERSTITIAL_ID, new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
            @Override public void onAdLoaded(InterstitialAd ad) { interstitial = ad; interstitialAt = System.currentTimeMillis(); loadingInterstitial = false; }
            @Override public void onAdFailedToLoad(LoadAdError e) { lastError = "interstitial " + e.getCode() + ": " + e.getMessage(); interstitial = null; loadingInterstitial = false; }
        });
    }

    // ---- banner (projects screen) ----
    private static FrameLayout pendingHost;

    /** Adds the adaptive banner at the bottom of {@code host}; {@code content} gets bottom margin equal to the banner height. */
    public static void attachBanner(Activity a, FrameLayout host) {
        pendingHost = host;
        if (!BuildConfig.ADS_ENABLED) { showNotice(a, host); return; }
        if (!sdkStarted || !adsEnabled(a)) { removeBanner(host); removeEditorBanner(); return; }
        if (banner != null && banner.getParent() == host) return;
        removeBanner(host);
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        int w = Math.max(320, (int) (host.getWidth() > 0 ? host.getWidth() / dm.density : dm.widthPixels / dm.density));
        AdView v = new AdView(a);
        v.setAdUnitId(BuildConfig.ADMOB_BANNER_ID);
        v.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a, w));
        v.setVisibility(View.GONE);
        v.setAdListener(new AdListener() {
            @Override public void onAdLoaded() {
                v.setVisibility(View.VISIBLE);
                int h = v.getAdSize() != null ? v.getAdSize().getHeightInPixels(a) : 0;
                padContent(host, h);
            }
            @Override public void onAdFailedToLoad(LoadAdError e) { lastError = "banner " + e.getCode() + ": " + e.getMessage(); padContent(host, 0); }
        });
        banner = v;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        host.addView(v, lp);
        v.loadAd(new AdRequest.Builder().build());
    }

    private static void padContent(FrameLayout host, int h) {
        for (int i = 0; i < host.getChildCount(); i++) {
            View c = host.getChildAt(i);
            if (c == banner || c == notice) continue;
            ViewGroup.LayoutParams lp = c.getLayoutParams();
            if (lp instanceof FrameLayout.LayoutParams) { ((FrameLayout.LayoutParams) lp).bottomMargin = h; c.setLayoutParams(lp); }
        }
    }

    // ---- "this build has no ads" notice: one slim line, dismissible, remembered per version ----
    private static View notice;

    private static void showNotice(Activity a, FrameLayout host) {
        if (notice != null && notice.getParent() == host) return;
        if (prefs(a).getInt("notice_closed_v", 0) == BuildConfig.VERSION_CODE) return;
        float d = a.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout row = new android.widget.LinearLayout(a);
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(0xEE1B2230);
        row.setPadding((int) (12 * d), (int) (4 * d), (int) (2 * d), (int) (4 * d));
        android.widget.TextView t = new android.widget.TextView(a);
        t.setText(com.star4droid.star2d.ui.Tr.t("ads_none_notice", "This version has no ads. Check for the latest version with ads to support the engine."));
        t.setTextColor(0xFFB0B6BF);
        t.setTextSize(11.5f);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(t, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        android.widget.TextView x = new android.widget.TextView(a);
        x.setText("\u00D7");
        x.setTextColor(0xFFB0B6BF);
        x.setTextSize(20);
        x.setGravity(Gravity.CENTER);
        x.setContentDescription(com.star4droid.star2d.ui.Tr.t("ads_hide", "Hide"));
        x.setOnClickListener(v -> {
            prefs(a).edit().putInt("notice_closed_v", BuildConfig.VERSION_CODE).apply();
            if (notice != null && notice.getParent() instanceof ViewGroup) ((ViewGroup) notice.getParent()).removeView(notice);
            notice = null;
            padContent(host, 0);
        });
        row.addView(x, new android.widget.LinearLayout.LayoutParams((int) (40 * d), (int) (36 * d)));
        notice = row;
        host.addView(row, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        row.post(() -> padContent(host, row.getHeight()));
    }

    public static void removeBanner(FrameLayout host) {
        if (banner != null) { try { if (banner.getParent() instanceof ViewGroup) ((ViewGroup) banner.getParent()).removeView(banner); banner.destroy(); } catch (Throwable ignored) {} banner = null; }
        padContent(host, 0);
    }

    /** Re-evaluate after the balance changed (bought credits -> remove; fell under $1 -> back). */
    public static void refresh(Activity a, FrameLayout host) {
        if (host == null) return;
        if (!BuildConfig.ADS_ENABLED || adsEnabled(a)) attachBanner(a, host); else removeBanner(host);
    }


    // ---- editor banner: top strip in portrait, side column in landscape (wide screens), in layout, never over the canvas ----
    private static AdView editorBanner;
    private static android.widget.LinearLayout editorRoot;
    private static View editorContent;
    private static FrameLayout editorBox;
    private static boolean editorOpen, bannerLoaded;
    /** True while a project is open in the editor (not the projects list). */
    public static boolean editorOpen() { return editorOpen; }

    /** root = vertical LinearLayout of editor.xml, content = its single child (the editor area). */
    public static void attachEditorBanner(Activity a, android.widget.LinearLayout root, View content) {
        editorRoot = root; editorContent = content;
        if (!BuildConfig.ADS_ENABLED || !sdkStarted || !adsEnabled(a)) { removeEditorBanner(); return; }
        boolean land = a.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        int wdp = (int) (dm.widthPixels / dm.density);
        boolean side = land && wdp >= 900;
        if (editorBanner != null && editorBox != null && editorBox.getParent() == root && (root.getOrientation() == android.widget.LinearLayout.HORIZONTAL) == side) return;
        removeEditorBanner();
        root.setOrientation(side ? android.widget.LinearLayout.HORIZONTAL : android.widget.LinearLayout.VERTICAL);
        ViewGroup.LayoutParams clp = content.getLayoutParams();
        if (clp instanceof android.widget.LinearLayout.LayoutParams) {
            android.widget.LinearLayout.LayoutParams l = (android.widget.LinearLayout.LayoutParams) clp;
            if (side) { l.width = 0; l.height = -1; } else { l.width = -1; l.height = 0; }
            l.weight = 1; content.setLayoutParams(l);
        }
        AdView v = new AdView(a);
        v.setAdUnitId(BuildConfig.ADMOB_BANNER_ID);
        v.setAdSize(side ? AdSize.MEDIUM_RECTANGLE : AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a, Math.max(320, wdp)));
        FrameLayout box = new FrameLayout(a);
        box.setBackgroundColor(0xFF10151D);
        box.setVisibility(View.GONE);
        box.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        v.setAdListener(new AdListener() {
            @Override public void onAdLoaded() { bannerLoaded = true; if (editorOpen) box.setVisibility(View.VISIBLE); }
            @Override public void onAdFailedToLoad(LoadAdError e) { lastError = "editor banner " + e.getCode() + ": " + e.getMessage(); box.setVisibility(View.GONE); }
        });
        editorBanner = v; editorBox = box;
        if (side) root.addView(box, new android.widget.LinearLayout.LayoutParams((int) (310 * dm.density), -1));
        else root.addView(box, 0, new android.widget.LinearLayout.LayoutParams(-1, -2));
        v.loadAd(new AdRequest.Builder().build());
    }

    /** Show the editor banner only while a project is open (the projects screen has its own). */
    public static void setEditorOpen(boolean open) {
        editorOpen = open;
        if (editorBox != null) editorBox.setVisibility(open && bannerLoaded ? View.VISIBLE : View.GONE);
    }

    public static void removeEditorBanner() {
        if (editorBox != null) { try { if (editorBox.getParent() instanceof ViewGroup) ((ViewGroup) editorBox.getParent()).removeView(editorBox); } catch (Throwable ignored) {} editorBox = null; }
        if (editorBanner != null) { try { editorBanner.destroy(); } catch (Throwable ignored) {} editorBanner = null; }
        bannerLoaded = false;
    }

    // ---- interstitial (after closing a project) ----

    /** A project was opened: ask for the interstitial its close may show (kept if one is still fresh). */
    public static void onProjectOpened(Activity a) {
        if (!adsEnabled(a) || !sdkStarted) return;
        loadInterstitial(a.getApplicationContext());
    }

    /** A project was closed; true when an interstitial is shown for it. */
    public static boolean onProjectClosed(Activity a) {
        closes++;
        if (!adsEnabled(a) || !sdkStarted) return false;
        long now = System.currentTimeMillis();
        // not allowed now: the loaded ad (if any) waits for the next close, nothing new is requested
        if (closes < MIN_CLOSES || now - sessionStart < SESSION_GRACE_MS || now - lastInterstitial < INTERSTITIAL_GAP_MS) return false;
        InterstitialAd ad = freshInterstitial();
        if (ad == null) return false; // the next project opened asks for one
        interstitial = null;
        lastInterstitial = now;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdFailedToShowFullScreenContent(AdError e) { lastError = "interstitial show: " + e.getMessage(); }
        });
        ad.show(a);
        return true;
    }

    // ---- export gate: one full screen (video) ad before an APK export, see ExportAdGate ----
    public static boolean interstitialReady() { return freshInterstitial() != null; }

    /** Starts the SDK if it is not running yet and asks for the full screen ad (no-op when one is ready or loading). */
    public static void requestInterstitial(Activity a) {
        try {
            if (!sdkStarted) init(a);
            loadInterstitial(a.getApplicationContext());
        } catch (Throwable ignored) {
        }
    }

    /** Shows the loaded full screen ad; {@code onClosed} runs once when it is closed or could not be shown. False = no ad ready. */
    public static boolean showInterstitialNow(Activity a, Runnable onClosed) {
        InterstitialAd ad = freshInterstitial();
        if (ad == null) return false;
        interstitial = null;
        lastInterstitial = System.currentTimeMillis();
        final boolean[] done = {false};
        final Runnable once = () -> { if (done[0]) return; done[0] = true; if (onClosed != null) onClosed.run(); }; // no new request here: the next project opened asks
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { once.run(); }
            @Override public void onAdFailedToShowFullScreenContent(AdError e) { lastError = "export ad: " + e.getMessage(); once.run(); }
        });
        try { ad.show(a); } catch (Throwable t) { once.run(); }
        return true;
    }

    // ---- rewarded (optional, Support page) ----
    public static boolean rewardedReady() { return freshRewarded() != null; }

    private static RewardedAd freshRewarded() {
        if (rewarded != null && System.currentTimeMillis() - rewardedAt > AD_MAX_AGE_MS) rewarded = null;
        return rewarded;
    }

    /**
     * Server-side verification: Google tells the SUDA3D server about every rewarded ad watched to the end, signed, with
     * this user's id. The server adds the support points from that call only, so a changed app cannot make points.
     */
    private static void applyVerification(Context c, RewardedAd ad) {
        try {
            long uid = com.star4droid.star2d.suda.Suda3D.loggedIn(c) ? com.star4droid.star2d.suda.Suda3D.userId(c) : 0;
            if (uid <= 0) return;
            ad.setServerSideVerificationOptions(new com.google.android.gms.ads.rewarded.ServerSideVerificationOptions.Builder()
                    .setUserId(Long.toString(uid)).setCustomData("sp").build());
        } catch (Throwable ignored) {}
    }

    public static void loadRewarded(Context c, Runnable onChange) {
        if (!sdkStarted || freshRewarded() != null || loadingRewarded) return;
        loadingRewarded = true;
        RewardedAd.load(c, BuildConfig.ADMOB_REWARDED_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override public void onAdLoaded(RewardedAd ad) { rewarded = ad; rewardedAt = System.currentTimeMillis(); loadingRewarded = false; if (onChange != null) onChange.run(); }
            @Override public void onAdFailedToLoad(LoadAdError e) { rewarded = null; loadingRewarded = false; if (onChange != null) onChange.run(); }
        });
    }

    /**
     * The engine's rewarded ad for a game tested in the editor (see PreviewRewards): the reward is the game's, not an
     * hour without ads. False when no ad is ready.
     */
    public static boolean showRewardedForGame(Activity a, Runnable onRewarded, Runnable onClosed) {
        RewardedAd ad = freshRewarded();
        if (ad == null) { loadRewarded(a, null); return false; }
        rewarded = null;
        applyVerification(a, ad);
        final boolean[] closed = {false};
        final Runnable close = () -> { if (closed[0]) return; closed[0] = true; loadRewarded(a, null); if (onClosed != null) onClosed.run(); };
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { close.run(); }
            @Override public void onAdFailedToShowFullScreenContent(AdError e) { lastError = "preview rewarded: " + e.getMessage(); close.run(); }
        });
        try {
            ad.show(a, item -> { if (onRewarded != null) onRewarded.run(); });
        } catch (Throwable t) {
            close.run();
        }
        return true;
    }

    /** Shows the rewarded video the user asked for; the reward is one hour without ads. */
    public static void showRewarded(Activity a, Runnable onRewarded, Runnable onChange) {
        RewardedAd ad = freshRewarded();
        if (ad == null) { loadRewarded(a, onChange); return; }
        rewarded = null;
        applyVerification(a, ad);
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { loadRewarded(a, onChange); if (onChange != null) onChange.run(); }
            @Override public void onAdFailedToShowFullScreenContent(AdError e) { loadRewarded(a, onChange); }
        });
        ad.show(a, item -> {
            long base = Math.max(System.currentTimeMillis(), prefs(a).getLong("free_until", 0));
            prefs(a).edit().putLong("free_until", base + REWARD_FREE_MS).apply();
            if (onRewarded != null) onRewarded.run();
        });
    }
}
