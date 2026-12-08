package com.star4droid.template.ads.admob;

import android.app.Activity;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAd;
import com.google.android.gms.ads.rewardedinterstitial.RewardedInterstitialAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import com.star4droid.template.ads.Ads;
import com.star4droid.template.ads.AdsBackend;
import com.star4droid.template.ads.AdsConfig;

import java.util.ArrayList;

/**
 * AdMob for {@link Ads}. This package goes into the separate ads dex of the template: an exported game only contains
 * it (and the AdMob SDK) when its project has ads on. Everything here runs on the UI thread.
 */
public class AdMobBackend implements AdsBackend {
	private AdsConfig cfg;
	private Ads.Events events;
	private boolean ready; // MobileAds initialized and allowed to request ads
	private final ArrayList<Runnable> pending = new ArrayList<>();

	private FrameLayout bannerBox;
	private AdView banner;
	private boolean bannerTop;
	private InterstitialAd interstitial;
	private RewardedAd rewarded;
	private RewardedInterstitialAd rewardedInterstitial;
	private AppOpenAd appOpen;
	private boolean loadingInterstitial, loadingRewarded, loadingRewardedInterstitial, loadingAppOpen, showingFullScreen;

	@Override
	public void init(final Activity activity, AdsConfig config, Ads.Events events) {
		this.cfg = config;
		this.events = events;
		RequestConfiguration.Builder rc = MobileAds.getRequestConfiguration().toBuilder();
		if (cfg.childDirected) rc.setTagForChildDirectedTreatment(RequestConfiguration.TAG_FOR_CHILD_DIRECTED_TREATMENT_TRUE);
		String rating = cfg.maxRating == null ? "" : cfg.maxRating.toUpperCase();
		if (rating.equals("G")) rc.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G);
		else if (rating.equals("PG")) rc.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG);
		else if (rating.equals("T")) rc.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T);
		else if (rating.equals("MA")) rc.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_MA);
		MobileAds.setRequestConfiguration(rc.build());

		if (!cfg.consent) { start(activity); return; }
		// consent first (GDPR / UMP); ads start when it is settled or when the form cannot be shown
		try {
			final ConsentInformation ci = UserMessagingPlatform.getConsentInformation(activity);
			ConsentRequestParameters params = new ConsentRequestParameters.Builder()
					.setTagForUnderAgeOfConsent(cfg.childDirected).build();
			ci.requestConsentInfoUpdate(activity, params,
					() -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, err -> {
						if (ci.canRequestAds()) start(activity);
						else if (err != null) fail("consent", err.getMessage());
					}),
					err -> start(activity)); // no answer from the server: ads still start (AdMob limits them itself)
			if (ci.canRequestAds()) start(activity);
		} catch (Throwable t) {
			start(activity);
		}
	}

	private boolean started;

	private void start(final Activity activity) {
		if (started) return;
		started = true;
		MobileAds.initialize(activity.getApplicationContext(), status -> {
			ready = true;
			ArrayList<Runnable> run = new ArrayList<>(pending);
			pending.clear();
			for (Runnable r : run) try { r.run(); } catch (Throwable ignored) {}
			// preload what the game is likely to show
			if (!cfg.interstitial.isEmpty()) loadInterstitial(activity);
			if (!cfg.rewarded.isEmpty()) loadRewarded(activity);
			if (cfg.appOpenOnResume && !cfg.appOpen.isEmpty()) loadAppOpen(activity);
		});
	}

	/** Runs now, or once ads are initialized. */
	private void whenReady(Runnable r) {
		if (ready) r.run();
		else pending.add(r);
	}

	private void fail(String kind, String error) {
		if (events != null) events.onFailed(kind, error == null ? "error" : error);
	}

	// ---------------------------------------------------------------- banner

	@Override
	public void showBanner(final Activity activity, final boolean top) {
		if (cfg.banner.isEmpty()) { fail("banner", "no banner unit"); return; }
		whenReady(() -> {
			if (banner != null && bannerTop == top) {
				bannerBox.setVisibility(View.VISIBLE);
				return;
			}
			removeBanner();
			bannerTop = top;
			bannerBox = new FrameLayout(activity);
			banner = new AdView(activity);
			banner.setAdUnitId(cfg.banner);
			DisplayMetrics dm = activity.getResources().getDisplayMetrics();
			int widthDp = (int) (dm.widthPixels / dm.density);
			banner.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, widthDp));
			bannerBox.addView(banner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
			// a strip at the top or bottom of the screen, over the game (android.R.id.content is a FrameLayout)
			activity.addContentView(bannerBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
					top ? Gravity.TOP : Gravity.BOTTOM));
			banner.setAdListener(new com.google.android.gms.ads.AdListener() {
				@Override public void onAdFailedToLoad(LoadAdError e) { fail("banner", e.getMessage()); }
				@Override public void onAdLoaded() { if (events != null) events.onLoaded("banner"); }
			});
			banner.loadAd(new AdRequest.Builder().build());
		});
	}

	@Override
	public void hideBanner(Activity activity) {
		if (bannerBox != null) bannerBox.setVisibility(View.GONE);
	}

	private void removeBanner() {
		if (banner != null) try { banner.destroy(); } catch (Throwable ignored) {}
		if (bannerBox != null && bannerBox.getParent() instanceof ViewGroup) ((ViewGroup) bannerBox.getParent()).removeView(bannerBox);
		banner = null;
		bannerBox = null;
	}

	// ---------------------------------------------------------------- full screen

	private FullScreenContentCallback closing(final String kind, final Runnable clear) {
		return new FullScreenContentCallback() {
			@Override public void onAdShowedFullScreenContent() { showingFullScreen = true; }

			@Override public void onAdDismissedFullScreenContent() {
				showingFullScreen = false;
				clear.run();
				if (events != null) events.onClosed(kind);
			}

			@Override public void onAdFailedToShowFullScreenContent(AdError e) {
				showingFullScreen = false;
				clear.run();
				fail(kind, e.getMessage());
			}
		};
	}

	@Override
	public void loadInterstitial(final Activity activity) {
		if (cfg.interstitial.isEmpty() || interstitial != null || loadingInterstitial) return;
		whenReady(() -> {
			loadingInterstitial = true;
			InterstitialAd.load(activity, cfg.interstitial, new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
				@Override public void onAdLoaded(InterstitialAd ad) {
					loadingInterstitial = false;
					interstitial = ad;
					ad.setFullScreenContentCallback(closing("interstitial", () -> interstitial = null));
				}

				@Override public void onAdFailedToLoad(LoadAdError e) {
					loadingInterstitial = false;
					fail("interstitialLoad", e.getMessage());
				}
			});
		});
	}

	@Override
	public boolean isInterstitialReady() {
		return interstitial != null;
	}

	@Override
	public void showInterstitial(Activity activity) {
		if (interstitial == null || showingFullScreen) { fail("interstitial", "not ready"); return; }
		interstitial.show(activity);
	}

	@Override
	public void loadRewarded(final Activity activity) {
		if (cfg.rewarded.isEmpty() || rewarded != null || loadingRewarded) return;
		whenReady(() -> {
			loadingRewarded = true;
			RewardedAd.load(activity, cfg.rewarded, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
				@Override public void onAdLoaded(RewardedAd ad) {
					loadingRewarded = false;
					rewarded = ad;
					ad.setFullScreenContentCallback(closing("rewarded", () -> rewarded = null));
				}

				@Override public void onAdFailedToLoad(LoadAdError e) {
					loadingRewarded = false;
					fail("rewardedLoad", e.getMessage());
				}
			});
		});
	}

	@Override
	public boolean isRewardedReady() {
		return rewarded != null;
	}

	@Override
	public void showRewarded(Activity activity) {
		if (rewarded == null || showingFullScreen) { fail("rewarded", "not ready"); return; }
		rewarded.show(activity, item -> {
			if (events != null) events.onReward("rewarded", item.getType(), item.getAmount());
		});
	}

	@Override
	public void loadRewardedInterstitial(final Activity activity) {
		if (cfg.rewardedInterstitial.isEmpty() || rewardedInterstitial != null || loadingRewardedInterstitial) return;
		whenReady(() -> {
			loadingRewardedInterstitial = true;
			RewardedInterstitialAd.load(activity, cfg.rewardedInterstitial, new AdRequest.Builder().build(), new RewardedInterstitialAdLoadCallback() {
				@Override public void onAdLoaded(RewardedInterstitialAd ad) {
					loadingRewardedInterstitial = false;
					rewardedInterstitial = ad;
					ad.setFullScreenContentCallback(closing("rewardedInterstitial", () -> rewardedInterstitial = null));
				}

				@Override public void onAdFailedToLoad(LoadAdError e) {
					loadingRewardedInterstitial = false;
					fail("rewardedInterstitialLoad", e.getMessage());
				}
			});
		});
	}

	@Override
	public boolean isRewardedInterstitialReady() {
		return rewardedInterstitial != null;
	}

	@Override
	public void showRewardedInterstitial(Activity activity) {
		if (rewardedInterstitial == null || showingFullScreen) { fail("rewardedInterstitial", "not ready"); return; }
		rewardedInterstitial.show(activity, item -> {
			if (events != null) events.onReward("rewardedInterstitial", item.getType(), item.getAmount());
		});
	}

	@Override
	public void loadAppOpen(final Activity activity) {
		if (cfg.appOpen.isEmpty() || appOpen != null || loadingAppOpen) return;
		whenReady(() -> {
			loadingAppOpen = true;
			AppOpenAd.load(activity, cfg.appOpen, new AdRequest.Builder().build(), new AppOpenAd.AppOpenAdLoadCallback() {
				@Override public void onAdLoaded(AppOpenAd ad) {
					loadingAppOpen = false;
					appOpen = ad;
					ad.setFullScreenContentCallback(closing("appOpen", () -> appOpen = null));
				}

				@Override public void onAdFailedToLoad(LoadAdError e) {
					loadingAppOpen = false;
					fail("appOpenLoad", e.getMessage());
				}
			});
		});
	}

	@Override
	public void showAppOpen(Activity activity) {
		if (appOpen == null) { loadAppOpen(activity); return; }
		if (showingFullScreen) return;
		appOpen.show(activity);
	}

	@Override
	public boolean showPrivacyOptions(Activity activity) {
		try {
			ConsentInformation ci = UserMessagingPlatform.getConsentInformation(activity);
			if (ci.getPrivacyOptionsRequirementStatus() != ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) return false;
			UserMessagingPlatform.showPrivacyOptionsForm(activity, err -> {
				if (err != null) fail("privacy", err.getMessage());
			});
			return true;
		} catch (Throwable t) {
			return false;
		}
	}

	@Override
	public void reset(Activity activity) {
		removeBanner();
		interstitial = null;
		rewarded = null;
		rewardedInterstitial = null;
		appOpen = null;
		pending.clear();
	}
}
