package com.star4droid.template.ads;

import android.app.Activity;

/**
 * What an ad network does for {@link Ads}. The AdMob one (com.star4droid.template.ads.admob.AdMobBackend) lives in a
 * separate dex that an exported game only gets when ads are on, so nothing outside it may name it: {@link Ads} loads it
 * by its class name.
 */
public interface AdsBackend {
	/** Units already resolved (test units in preview or test mode). Called once, on the UI thread. */
	void init(Activity activity, AdsConfig config, Ads.Events events);

	void showBanner(Activity activity, boolean top);

	void hideBanner(Activity activity);

	void loadInterstitial(Activity activity);

	boolean isInterstitialReady();

	void showInterstitial(Activity activity);

	void loadRewarded(Activity activity);

	boolean isRewardedReady();

	void showRewarded(Activity activity);

	void loadRewardedInterstitial(Activity activity);

	boolean isRewardedInterstitialReady();

	void showRewardedInterstitial(Activity activity);

	void loadAppOpen(Activity activity);

	void showAppOpen(Activity activity);

	/** The privacy options form of the consent (GDPR); false when there is none for this user. */
	boolean showPrivacyOptions(Activity activity);

	/** Removes the banner and forgets loaded ads (the editor's preview ended). */
	void reset(Activity activity);
}
