package com.star4droid.star2d.ads;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.star4droid.star2d.evo.BuildConfig;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.template.ads.Ads;

/**
 * While a game is tested in the editor, a rewarded ad of the game may be one of the engine's own (it earns for Star3D)
 * instead of Google's test ad. Only when the user picks "Watch to support" in this dialog, so the ad is always asked
 * for; at most one every few minutes; the reward of the game works the same. Banner, interstitial and app open ads
 * stay test ads. Exported games never use this: they show their own ads.
 */
public final class PreviewRewards implements Ads.PreviewRewarded {
	public static final String PREF = "preview_real_rewarded";
	private static final long GAP_MS = 4 * 60 * 1000L;

	private final Activity activity;
	private long last;

	public PreviewRewards(Activity a) {
		activity = a;
		if (enabled(a)) AdsManager.loadRewarded(a, null);
	}

	public static boolean enabled(Context c) {
		return c.getSharedPreferences("ads", Context.MODE_PRIVATE).getBoolean(PREF, true);
	}

	public static void setEnabled(Context c, boolean on) {
		c.getSharedPreferences("ads", Context.MODE_PRIVATE).edit().putBoolean(PREF, on).apply();
	}

	@Override
	public boolean available() {
		if (!BuildConfig.ADS_ENABLED || !enabled(activity)) return false;
		if (System.currentTimeMillis() - last < GAP_MS) return false;
		if (!AdsManager.rewardedReady()) {
			activity.runOnUiThread(() -> AdsManager.loadRewarded(activity, null));
			return false;
		}
		return true;
	}

	@Override
	public void show(final Runnable onReward, final Runnable onClosed, final Runnable useTestAd) {
		if (activity.isFinishing()) { useTestAd.run(); return; }
		final boolean[] answered = {false};
		androidx.appcompat.app.AlertDialog d = new androidx.appcompat.app.AlertDialog.Builder(activity)
				.setTitle(Tr.t("pr_title", "This game shows a rewarded ad"))
				.setMessage(Tr.t("pr_msg", "Watch a real ad to support Star3D (the reward in your game works the same), or see Google's test ad."))
				.setPositiveButton(Tr.t("pr_support", "Watch to support"), (x, w) -> {
					answered[0] = true;
					last = System.currentTimeMillis();
					if (!AdsManager.showRewardedForGame(activity, () -> { SupportPoints.earn(activity); if (onReward != null) onReward.run(); }, onClosed)) useTestAd.run();
				})
				.setNegativeButton(Tr.t("pr_test", "Test ad"), (x, w) -> { answered[0] = true; useTestAd.run(); })
				.create();
		d.setOnDismissListener(x -> { if (!answered[0]) onClosed.run(); }); // closed without a choice: no reward
		d.show();
	}
}
