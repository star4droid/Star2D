package com.star4droid.template.ads;

import org.json.JSONObject;

/**
 * The ads settings of a project (file ads.json in the project folder, written by the editor's Ads settings).
 * In the editor's preview, and in an exported game whose test mode is on, every unit is one of Google's test units:
 * real units must never be clicked by their own developer.
 */
public class AdsConfig {
	public static final String FILE = "ads.json";

	// Google's official test units (they work with any app id)
	public static final String TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713";
	public static final String TEST_BANNER = "ca-app-pub-3940256099942544/9214589741";
	public static final String TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712";
	public static final String TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917";
	public static final String TEST_REWARDED_INTERSTITIAL = "ca-app-pub-3940256099942544/5354046379";
	public static final String TEST_APP_OPEN = "ca-app-pub-3940256099942544/9257395921";

	public boolean enabled;
	public String network = "admob";
	public String appId = "";
	public String banner = "", interstitial = "", rewarded = "", rewardedInterstitial = "", appOpen = "";
	public boolean testMode = true;
	/** Show the consent form (GDPR / UMP) when the user's region needs it. */
	public boolean consent = true;
	/** The game is made for children (Families policy): child-directed ads only. */
	public boolean childDirected;
	/** G, PG, T or MA (empty = AdMob's default). */
	public String maxRating = "";
	/** Least seconds between two interstitials (0 = no limit). */
	public int interstitialInterval = 60;
	/** Show an app open ad when the player comes back to the game. */
	public boolean appOpenOnResume;

	public static AdsConfig parse(String json) {
		AdsConfig c = new AdsConfig();
		if (json == null || json.trim().isEmpty()) return c;
		try {
			JSONObject o = new JSONObject(json);
			c.enabled = o.optBoolean("enabled", false);
			c.network = o.optString("network", "admob");
			c.appId = o.optString("appId", "").trim();
			c.banner = o.optString("banner", "").trim();
			c.interstitial = o.optString("interstitial", "").trim();
			c.rewarded = o.optString("rewarded", "").trim();
			c.rewardedInterstitial = o.optString("rewardedInterstitial", "").trim();
			c.appOpen = o.optString("appOpen", "").trim();
			c.testMode = o.optBoolean("testMode", true);
			c.consent = o.optBoolean("consent", true);
			c.childDirected = o.optBoolean("childDirected", false);
			c.maxRating = o.optString("maxRating", "").trim();
			c.interstitialInterval = Math.max(0, o.optInt("interstitialInterval", 60));
			c.appOpenOnResume = o.optBoolean("appOpenOnResume", false);
		} catch (Throwable ignored) {
		}
		return c;
	}

	public String toJson() {
		try {
			JSONObject o = new JSONObject();
			o.put("enabled", enabled);
			o.put("network", network);
			o.put("appId", appId);
			o.put("banner", banner);
			o.put("interstitial", interstitial);
			o.put("rewarded", rewarded);
			o.put("rewardedInterstitial", rewardedInterstitial);
			o.put("appOpen", appOpen);
			o.put("testMode", testMode);
			o.put("consent", consent);
			o.put("childDirected", childDirected);
			o.put("maxRating", maxRating);
			o.put("interstitialInterval", interstitialInterval);
			o.put("appOpenOnResume", appOpenOnResume);
			return o.toString(2);
		} catch (Throwable t) {
			return "{}";
		}
	}

	/** A copy whose units are Google's test units (preview, test mode, or a unit left empty). */
	public AdsConfig resolved(boolean preview) {
		AdsConfig r = parse(toJson());
		boolean test = preview || testMode;
		r.banner = pick(test, banner, TEST_BANNER);
		r.interstitial = pick(test, interstitial, TEST_INTERSTITIAL);
		r.rewarded = pick(test, rewarded, TEST_REWARDED);
		r.rewardedInterstitial = pick(test, rewardedInterstitial, TEST_REWARDED_INTERSTITIAL);
		r.appOpen = pick(test, appOpen, TEST_APP_OPEN);
		if (preview) { // the editor has its own consent and settings: the preview must not change them
			r.consent = false;
			r.childDirected = false;
			r.maxRating = "";
		}
		return r;
	}

	private static String pick(boolean test, String real, String testUnit) {
		if (test) return testUnit;
		return real == null || real.isEmpty() ? "" : real;
	}

	/** Problems that should stop or warn an export (empty = fine). */
	public java.util.List<String> problems() {
		java.util.ArrayList<String> p = new java.util.ArrayList<>();
		if (!enabled) return p;
		if (!testMode) {
			if (!appId.matches("ca-app-pub-\\d{10,20}~\\d{6,14}")) p.add("appId");
			if (appId.equals(TEST_APP_ID)) p.add("testAppId");
			for (String u : new String[]{banner, interstitial, rewarded, rewardedInterstitial, appOpen})
				if (!u.isEmpty() && !u.matches("ca-app-pub-\\d{10,20}/\\d{6,14}")) { p.add("unit"); break; }
			for (String u : new String[]{banner, interstitial, rewarded, rewardedInterstitial, appOpen})
				if (u.startsWith("ca-app-pub-3940256099942544/")) { p.add("testUnit"); break; }
			if (banner.isEmpty() && interstitial.isEmpty() && rewarded.isEmpty() && rewardedInterstitial.isEmpty() && appOpen.isEmpty()) p.add("noUnits");
		}
		return p;
	}
}
