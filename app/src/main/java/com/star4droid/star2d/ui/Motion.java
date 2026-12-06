package com.star4droid.star2d.ui;

import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;

/**
 * Small, shared motion: buttons press in and spring back, dialogs and panels grow in, lists rise in one after the
 * other. Only transforms and alpha change, never sizes, so layouts (and the pictures of the docs) stay the same.
 * Respects the system "remove animations" setting.
 */
public final class Motion {
	private Motion() {}

	public static final PathInterpolator EMPHASIZED = new PathInterpolator(0.2f, 0f, 0f, 1f);
	private static final int TAG = 0x5a11e2c3;

	/** False when the user turned animations off in the system settings. */
	public static boolean enabled(View v) {
		try {
			return android.provider.Settings.Global.getFloat(v.getContext().getContentResolver(),
					android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f;
		} catch (Throwable t) {
			return true;
		}
	}

	/** Presses in (scale 0.94) while touched and springs back. Keeps any elevation animation of the view. */
	public static <T extends View> T press(T v) {
		return press(v, 0.94f);
	}

	public static <T extends View> T press(T v, float scale) {
		if (v == null) return null;
		StateListAnimator s = new StateListAnimator();
		s.addState(new int[]{android.R.attr.state_pressed, android.R.attr.state_enabled}, scaleTo(v, scale, 90, new DecelerateInterpolator()));
		s.addState(new int[]{}, scaleTo(v, 1f, 260, new OvershootInterpolator(2.2f)));
		v.setStateListAnimator(s);
		return v;
	}

	/** Scales to {@code target} from where it is; keeps a horizontal flip (RTL arrows), even one set later. */
	private static android.animation.ValueAnimator scaleTo(View v, float target, long ms, android.animation.TimeInterpolator in) {
		final android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
		final float[] from = {1f, 1f};
		a.addListener(new android.animation.AnimatorListenerAdapter() {
			@Override public void onAnimationStart(android.animation.Animator an) {
				from[0] = Math.abs(v.getScaleY());
				from[1] = v.getScaleX() < 0 ? -1f : 1f;
			}
		});
		a.addUpdateListener(an -> {
			float f = (float) an.getAnimatedValue();
			float sc = from[0] + (target - from[0]) * f;
			v.setScaleY(sc);
			v.setScaleX(sc * from[1]);
		});
		a.setDuration(ms);
		a.setInterpolator(in);
		return a;
	}

	/** Grows in from 94 % with a fade (dialogs, cards, sheets). Once per view. */
	public static void popIn(View v) {
		if (v == null || v.getTag(TAG) != null) return;
		v.setTag(TAG, Boolean.TRUE);
		if (!enabled(v)) return;
		v.setAlpha(0f);
		v.setScaleX(0.94f);
		v.setScaleY(0.94f);
		v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240).setInterpolator(EMPHASIZED).start();
	}

	/** Fades and rises in after {@code delayMs} (list rows, page content). */
	public static void rise(View v, long delayMs) {
		if (v == null || !enabled(v)) return;
		float d = 14 * v.getResources().getDisplayMetrics().density;
		v.setAlpha(0f);
		v.setTranslationY(d);
		v.animate().alpha(1f).translationY(0).setStartDelay(delayMs).setDuration(320).setInterpolator(EMPHASIZED).start();
	}

	/**
	 * For list adapters: an item rises in the first time its position is shown (scrolling back does not replay it).
	 * {@code last} holds the highest position animated so far; set it to -1 when the list is reloaded.
	 */
	public static void riseOnce(View v, int pos, int[] last) {
		if (v == null || pos <= last[0]) return;
		last[0] = pos;
		rise(v, pos < 8 ? 35L * pos : 0);
	}

	/** The children of a group rise in one after the other (at most the first {@code max}). */
	public static void stagger(ViewGroup g, int max) {
		if (g == null) return;
		int n = Math.min(max, g.getChildCount());
		for (int i = 0; i < n; i++) rise(g.getChildAt(i), 30L * i);
	}

	/** A short bounce to show something changed (a value set, a check ticked). */
	public static void pulse(View v) {
		if (v == null || !enabled(v)) return;
		v.animate().cancel();
		v.setScaleX(0.9f);
		v.setScaleY(0.9f);
		v.animate().scaleX(1f).scaleY(1f).setDuration(320).setInterpolator(new OvershootInterpolator(3f)).start();
	}

	/** Shakes sideways: a wrong or missing value. */
	public static void shake(View v) {
		if (v == null || !enabled(v)) return;
		float d = 8 * v.getResources().getDisplayMetrics().density;
		ObjectAnimator a = ObjectAnimator.ofFloat(v, View.TRANSLATION_X, 0, d, -d, d * 0.6f, -d * 0.6f, d * 0.3f, 0);
		a.setDuration(380);
		a.start();
	}
}
