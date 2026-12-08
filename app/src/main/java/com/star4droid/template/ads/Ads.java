package com.star4droid.template.ads;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.badlogic.gdx.Gdx;

import java.io.File;
import java.util.Scanner;

/**
 * Ads in the user's game (blocks of the "Ads" category and scripts): banner, interstitial, rewarded, rewarded
 * interstitial and app open ads.
 * <ul>
 * <li>Settings come from the project's ads.json ({@link AdsConfig}). With ads off, or without the ad network in the
 *     game (an export without ads), every call does nothing and the "ready" checks are false.</li>
 * <li>In the editor's preview every ad is one of Google's test ads.</li>
 * <li>Callbacks (reward, closed) run on the game thread, like the rest of the game code.</li>
 * <li>Interstitials keep a least interval between them (settings), so a game does not show them too often.</li>
 * </ul>
 */
public final class Ads {
	private Ads() {}

	/** Told by the backend; runs the game's callbacks. */
	public interface Events {
		void onClosed(String kind);

		void onReward(String kind, String type, int amount);

		void onFailed(String kind, String error);

		void onLoaded(String kind);
	}

	private static final String BACKEND = "com.star4droid.template.ads.admob.AdMobBackend";
	private static final Handler UI = new Handler(Looper.getMainLooper());

	private static Activity activity;
	private static String projectPath;
	private static boolean preview;
	private static AdsConfig config = new AdsConfig();
	private static AdsBackend backend;
	private static boolean initStarted, noBackend;
	private static long lastInterstitial;
	private static String lastError = "";
	private static String rewardType = "";
	private static int rewardAmount;

	private static Runnable onInterstitialClosed, onReward, onRewardClosed;

	// ---------------------------------------------------------------- set up (engine side)

	/** The activity ads are shown in (the game's, or the editor's in preview). */
	public static void setActivity(Activity a) {
		activity = a;
	}

	/** True in the editor: test ads only, no consent form. */
	public static void setPreview(boolean on) {
		preview = on;
	}

	/** The project of the running game: its ads.json is read again when it changes. */
	public static void setProject(String path) {
		if (path == null) return;
		if (path.equals(projectPath) && backend != null) return;
		projectPath = path;
		config = AdsConfig.parse(read(new File(path, AdsConfig.FILE)));
		// start the network early (consent form, preloading), so the first interstitial / rewarded is ready in time
		if (config.enabled && !preview) UI.post(Ads::usable);
	}

	/** The editor's preview ended: remove the banner, forget what was loaded, read the settings again next time. */
	public static void reset() {
		final AdsBackend b = backend;
		final Activity a = activity;
		backend = null;
		initStarted = false;
		projectPath = null;
		onInterstitialClosed = onReward = onRewardClosed = null;
		if (b != null && a != null) UI.post(() -> {
			try { b.reset(a); } catch (Throwable ignored) {}
		});
	}

	// ---------------------------------------------------------------- game API

	public static boolean isEnabled() {
		return config.enabled && !noBackend;
	}

	/** Ads were removed by the player (for example after a purchase): banner, interstitial and app open stop. */
	public static void setAdsRemoved(boolean removed) {
		SharedPreferences p = prefs();
		if (p != null) p.edit().putBoolean("removed", removed).apply();
		if (removed) hideBanner();
	}

	public static boolean adsRemoved() {
		SharedPreferences p = prefs();
		return p != null && p.getBoolean("removed", false);
	}

	public static void showBanner(final String position) {
		if (!usable() || adsRemoved()) return;
		final boolean top = position != null && position.trim().toLowerCase().startsWith("t");
		ui(() -> backend.showBanner(activity, top));
	}

	public static void hideBanner() {
		if (backend == null || activity == null) return;
		ui(() -> backend.hideBanner(activity));
	}

	public static void loadInterstitial() {
		if (!usable()) return;
		ui(() -> backend.loadInterstitial(activity));
	}

	public static boolean isInterstitialReady() {
		return backend != null && backend.isInterstitialReady();
	}

	public static void showInterstitial() {
		showInterstitial(null);
	}

	/**
	 * Shows the interstitial if one is loaded and the least interval has passed. {@code onClosed} runs after it closes,
	 * and also at once when no ad is shown, so the game always goes on.
	 */
	public static void showInterstitial(Runnable onClosed) {
		long now = System.currentTimeMillis();
		boolean tooSoon = config.interstitialInterval > 0 && lastInterstitial > 0 && now - lastInterstitial < config.interstitialInterval * 1000L;
		if (!usable() || adsRemoved() || tooSoon || !backend.isInterstitialReady()) {
			if (usable() && !backend.isInterstitialReady()) loadInterstitial();
			game(onClosed);
			return;
		}
		lastInterstitial = now;
		onInterstitialClosed = onClosed;
		fullScreenOpen = true;
		ui(() -> backend.showInterstitial(activity));
	}

	public static void loadRewarded() {
		if (!usable()) return;
		ui(() -> backend.loadRewarded(activity));
	}

	public static boolean isRewardedReady() {
		return backend != null && backend.isRewardedReady();
	}

	/**
	 * The editor's preview may offer one of the engine's own rewarded ads instead of the test ad (the user chooses
	 * in a dialog of the editor). Not used in exported games.
	 */
	public interface PreviewRewarded {
		/** True when the editor can offer its own ad now. */
		boolean available();

		/** UI thread. Exactly one of: onReward + onClosed, onClosed, or useTestAd. */
		void show(Runnable onReward, Runnable onClosed, Runnable useTestAd);
	}

	private static PreviewRewarded previewRewarded;

	public static void setPreviewRewarded(PreviewRewarded p) {
		previewRewarded = p;
	}

	/** {@code onReward} runs when the player earned the reward; {@code onClosed} when the ad closes or cannot show. */
	public static void showRewarded(final Runnable onReward, final Runnable onClosed) {
		final PreviewRewarded pr = previewRewarded;
		if (preview && config.enabled && pr != null && pr.available()) {
			UI.post(() -> {
				try {
					pr.show(() -> game(onReward), () -> game(onClosed), () -> showRewardedTest(onReward, onClosed));
				} catch (Throwable t) {
					showRewardedTest(onReward, onClosed);
				}
			});
			return;
		}
		showRewardedTest(onReward, onClosed);
	}

	private static void showRewardedTest(Runnable onReward, Runnable onClosed) {
		if (!usable() || !backend.isRewardedReady()) {
			if (usable()) loadRewarded();
			lastError = usable() ? "not ready" : lastError;
			game(onClosed);
			return;
		}
		Ads.onReward = onReward;
		onRewardClosed = onClosed;
		fullScreenOpen = true;
		ui(() -> backend.showRewarded(activity));
	}

	public static void showRewarded(Runnable onReward) {
		showRewarded(onReward, null);
	}

	/** Blocks: {@code onReward} when the reward was earned, else {@code onNoReward} (closed early, failed, not ready). */
	public static void showRewardedOr(Runnable onReward, Runnable onNoReward) {
		final boolean[] got = {false};
		showRewarded(() -> { got[0] = true; if (onReward != null) onReward.run(); }, () -> { if (!got[0] && onNoReward != null) onNoReward.run(); });
	}

	public static void showRewardedInterstitialOr(Runnable onReward, Runnable onNoReward) {
		final boolean[] got = {false};
		showRewardedInterstitial(() -> { got[0] = true; if (onReward != null) onReward.run(); }, () -> { if (!got[0] && onNoReward != null) onNoReward.run(); });
	}

	public static void loadRewardedInterstitial() {
		if (!usable()) return;
		ui(() -> backend.loadRewardedInterstitial(activity));
	}

	public static boolean isRewardedInterstitialReady() {
		return backend != null && backend.isRewardedInterstitialReady();
	}

	public static void showRewardedInterstitial(Runnable onReward, Runnable onClosed) {
		if (!usable() || !backend.isRewardedInterstitialReady()) {
			if (usable()) loadRewardedInterstitial();
			game(onClosed);
			return;
		}
		Ads.onReward = onReward;
		onRewardClosed = onClosed;
		fullScreenOpen = true;
		ui(() -> backend.showRewardedInterstitial(activity));
	}

	public static void showAppOpen() {
		if (!usable() || adsRemoved()) return;
		ui(() -> backend.showAppOpen(activity));
	}

	/** The consent privacy options (for a "Privacy" button in the game's settings); nothing when there are none. */
	public static void showPrivacyOptions() {
		if (!usable()) return;
		ui(() -> backend.showPrivacyOptions(activity));
	}

	public static String lastError() {
		return lastError;
	}

	public static String rewardType() {
		return rewardType;
	}

	public static int rewardAmount() {
		return rewardAmount;
	}

	/** Called by the game activity when it comes back to the front. */
	public static void onResume() {
		// not when the game only comes back from one of its own full screen ads (that also resumes the activity)
		if (fullScreenOpen || System.currentTimeMillis() - lastFullScreenClosed < 3000) return;
		if (config.enabled && config.appOpenOnResume && backend != null && !preview) showAppOpen();
	}

	private static volatile boolean fullScreenOpen;
	private static volatile long lastFullScreenClosed;

	// ---------------------------------------------------------------- inside

	private static final Events EVENTS = new Events() {
		@Override public void onClosed(String kind) {
			fullScreenOpen = false;
			lastFullScreenClosed = System.currentTimeMillis();
			Runnable r;
			if ("interstitial".equals(kind)) { r = onInterstitialClosed; onInterstitialClosed = null; if (backend != null) loadInterstitial(); }
			else if ("rewarded".equals(kind) || "rewardedInterstitial".equals(kind)) {
				r = onRewardClosed; onRewardClosed = null; onReward = null;
				if ("rewarded".equals(kind)) loadRewarded(); else loadRewardedInterstitial();
			} else {
				r = null;
				if ("appOpen".equals(kind) && config.appOpenOnResume) ui(() -> backend.loadAppOpen(activity)); // ready for the next return
			}
			game(r);
		}

		@Override public void onReward(String kind, String type, int amount) {
			rewardType = type == null ? "" : type;
			rewardAmount = amount;
			Runnable r = Ads.onReward;
			Ads.onReward = null;
			game(r);
		}

		@Override public void onFailed(String kind, String error) {
			lastError = kind + ": " + error;
			if (!kind.endsWith("Load")) fullScreenOpen = false;
			if ("interstitial".equals(kind)) { Runnable r = onInterstitialClosed; onInterstitialClosed = null; game(r); }
			if ("rewarded".equals(kind) || "rewardedInterstitial".equals(kind)) {
				Runnable r = onRewardClosed; onRewardClosed = null; onReward = null; game(r);
			}
		}

		@Override public void onLoaded(String kind) {
		}
	};

	/** Starts the backend the first time (true when ads can be used now or soon). */
	private static boolean usable() {
		if (!config.enabled || noBackend) return false;
		if (activity == null) {
			Activity a = findActivity();
			if (a == null) return false;
			activity = a;
		}
		if (backend == null) {
			if (android.os.Build.VERSION.SDK_INT < 24) { // AdMob needs Android 7
				noBackend = true;
				lastError = "ads need Android 7 or newer";
				return false;
			}
			try {
				backend = (AdsBackend) Class.forName(BACKEND).newInstance();
			} catch (Throwable t) {
				noBackend = true; // an export without the ad network: ads stay off
				lastError = "no ad network in this game";
				return false;
			}
		}
		if (!initStarted) {
			initStarted = true;
			final AdsConfig r = config.resolved(preview);
			final AdsBackend b = backend;
			final Activity a = activity;
			UI.post(() -> {
				try { b.init(a, r, EVENTS); } catch (Throwable t) { lastError = "init: " + t; }
			});
		}
		return true;
	}

	private static Activity findActivity() {
		try {
			Object app = Gdx.app;
			if (app instanceof Activity) return (Activity) app;
			if (app != null) {
				Object act = app.getClass().getMethod("getActivity").invoke(app);
				if (act instanceof Activity) return (Activity) act;
			}
		} catch (Throwable ignored) {
		}
		return null;
	}

	private static void ui(final Runnable r) {
		UI.post(() -> {
			try {
				if (backend != null && activity != null) r.run();
			} catch (Throwable t) {
				lastError = String.valueOf(t);
			}
		});
	}

	private static void game(final Runnable r) {
		if (r == null) return;
		try {
			if (Gdx.app != null) Gdx.app.postRunnable(r);
			else r.run();
		} catch (Throwable t) {
			lastError = String.valueOf(t);
		}
	}

	private static SharedPreferences prefs() {
		Activity a = activity != null ? activity : findActivity();
		return a == null ? null : a.getSharedPreferences("star3d_ads", Context.MODE_PRIVATE);
	}

	private static String read(File f) {
		if (!f.isFile()) return "";
		try (Scanner s = new Scanner(f, "UTF-8")) {
			s.useDelimiter("\\A");
			return s.hasNext() ? s.next() : "";
		} catch (Throwable t) {
			return "";
		}
	}
}
