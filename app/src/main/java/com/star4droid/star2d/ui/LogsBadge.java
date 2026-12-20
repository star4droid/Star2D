package com.star4droid.star2d.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import com.star4droid.star2d.logs.Logs;

import java.io.File;

/**
 * The red number on the editor's Logs button: how many logs (crash, editor, build, game) there are now. It shows
 * only after a log was added or changed since the Logs window was last opened, and opening the window hides it.
 * The folder is checked every few seconds on a background thread, only while the button is on screen.
 */
public final class LogsBadge {
	private LogsBadge() {}

	private static final String PREFS = "star2d_logs", SEEN = "badge_seen";
	private static final long EVERY_MS = 4000;

	/** Wraps the Logs button with its badge; add the returned view where the button was. */
	public static View wrap(Context c, ImageView button) {
		final FrameLayout box = new FrameLayout(c);
		ViewGroup.LayoutParams blp = button.getLayoutParams();
		int size = blp != null ? blp.width : Ui.dp(c, 40);
		box.setLayoutParams(new android.widget.LinearLayout.LayoutParams(size, size));
		box.addView(button, new FrameLayout.LayoutParams(size, size));
		final TextView badge = Ui.text(c, "", 10, 0xFFFFFFFF);
		badge.setTypeface(Typeface.DEFAULT_BOLD);
		badge.setGravity(Gravity.CENTER);
		int h = Ui.dp(c, 16);
		badge.setMinWidth(h);
		badge.setPadding(Ui.dp(c, 4), 0, Ui.dp(c, 4), 0);
		badge.setBackground(Ui.rounded(0xFFE53935, h / 2, 0, 0));
		badge.setVisibility(View.GONE);
		badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, h, Gravity.TOP | Gravity.END);
		lp.topMargin = Ui.dp(c, 2);
		lp.setMarginEnd(Ui.dp(c, 2));
		box.addView(badge, lp);
		final Context app = c.getApplicationContext();
		final Runnable[] tick = new Runnable[1];
		tick[0] = () -> {
			if (!box.isAttachedToWindow()) return;
			com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
				final int[] r = scan(app);
				box.post(() -> {
					if (r[1] == 1 && r[0] > 0) {
						badge.setText(r[0] > 99 ? "99+" : String.valueOf(r[0]));
						badge.setVisibility(View.VISIBLE);
						button.setContentDescription(Tr.t("ui_logs", "Logs") + " (" + r[0] + ")");
					} else {
						badge.setVisibility(View.GONE);
						button.setContentDescription(Tr.t("ui_logs", "Logs"));
					}
					box.postDelayed(tick[0], EVERY_MS);
				});
			});
		};
		box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
			@Override public void onViewAttachedToWindow(View v) { box.removeCallbacks(tick[0]); box.post(tick[0]); }
			@Override public void onViewDetachedFromWindow(View v) { box.removeCallbacks(tick[0]); }
		});
		badgeView = new java.lang.ref.WeakReference<>(badge);
		return box;
	}

	private static java.lang.ref.WeakReference<TextView> badgeView;

	/** The Logs window was opened: hide the badge until a new log comes. */
	public static void markSeen(Context c) {
		prefs(c).edit().putLong(SEEN, System.currentTimeMillis()).apply();
		TextView b = badgeView == null ? null : badgeView.get();
		if (b != null) b.setVisibility(View.GONE);
	}

	/** {count of logs, 1 when one is newer than the last look} */
	static int[] scan(Context c) {
		long seen = prefs(c).getLong(SEEN, 0);
		int[] out = {0, 0};
		try { walk(Logs.root(), 0, seen, out); } catch (Throwable ignored) {}
		return out;
	}

	private static void walk(File dir, int depth, long seen, int[] out) {
		File[] fs = dir == null ? null : dir.listFiles();
		if (fs == null || depth > 6) return;
		for (File f : fs) {
			String n = f.getName();
			if (n.startsWith(".")) continue;
			if (f.isDirectory()) {
				if (depth == 0 && !(Logs.CRASH.equals(n) || Logs.EDITOR.equals(n) || Logs.BUILD.equals(n) || Logs.GAME.equals(n))) continue;
				walk(f, depth + 1, seen, out);
				continue;
			}
			if (depth == 0 || f.length() == 0) continue; // loose files at the top are old logs
			out[0]++;
			if (f.lastModified() > seen) out[1] = 1;
		}
	}

	private static SharedPreferences prefs(Context c) {
		return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}
}
