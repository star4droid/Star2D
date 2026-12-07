package com.star4droid.star2d.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.logs.Logs;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

/**
 * After a crash, the next start of the app shows the error once: a short request to send it, the details in a
 * scrolling box, and Copy details / Ignore buttons that always stay on screen. Ignore hides that error for good
 * (the same error is not shown again, even when it happens again); Copy copies it and closes the dialog.
 */
public final class CrashReport {
	private CrashReport() {}

	private static boolean checked;
	private static final String PREFS = "star2d_crash_report", SEEN = "seen_mtime", IGNORED = "ignored";

	/** Called when the home screen is up; runs once per app process. */
	public static void checkOnStart(Activity a) {
		if (checked || a == null || a.isFinishing()) return;
		checked = true;
		try {
			SharedPreferences p = a.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
			File newest = newestCrash();
			if (newest == null) return;
			long seen = p.getLong(SEEN, 0);
			if (newest.lastModified() <= seen) return;
			String text = Logs.read(newest);
			String sig = signature(text);
			Set<String> ignored = p.getStringSet(IGNORED, new HashSet<>());
			if (text.trim().isEmpty() || ignored.contains(sig)) { markSeen(p, newest); return; }
			show(a, p, newest, text, sig);
		} catch (Throwable ignored) {
		}
	}

	private static File newestCrash() {
		File[] fs = new File(Logs.root(), Logs.CRASH).listFiles();
		File best = null;
		if (fs != null) for (File f : fs) {
			if (!f.isFile() || f.getName().startsWith(".")) continue;
			if (best == null || f.lastModified() > best.lastModified()) best = f;
		}
		return best;
	}

	/** The error without its time / version / device lines, so the same error has the same key every time. */
	static String signature(String text) {
		StringBuilder sb = new StringBuilder();
		int lines = 0;
		for (String l : text.split("\n")) {
			String t = l.trim();
			if (t.isEmpty() || t.startsWith("Time:") || t.startsWith("Star3D:") || t.startsWith("Device:") || t.startsWith("Thread:")
					|| t.startsWith("Memory:") || t.startsWith("Process:")) continue;
			// line numbers change between versions: keep the class and method only
			sb.append(t.replaceAll(":\\d+\\)", ")")).append('\n');
			if (++lines >= 8) break;
		}
		return Integer.toHexString(sb.toString().hashCode());
	}

	private static void markSeen(SharedPreferences p, File f) {
		p.edit().putLong(SEEN, Math.max(p.getLong(SEEN, 0), f.lastModified())).apply();
	}

	private static void show(Activity a, SharedPreferences p, File file, String text, String sig) {
		Dialog d = new Dialog(a);
		d.requestWindowFeature(Window.FEATURE_NO_TITLE);
		LinearLayout root = Ui.column(a);
		root.setPadding(Ui.dp(a, 20), Ui.dp(a, 18), Ui.dp(a, 20), Ui.dp(a, 14));
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(a, 16), Ui.BORDER, 1));

		LinearLayout head = Ui.row(a);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.addView(Ui.smallIcon(a, R.drawable.ic_s2_bug, 0xFFFF8A80, 24));
		TextView title = Ui.text(a, Tr.t("crash_prev_title", "An error happened last time"), 18, Ui.TEXT);
		title.setTypeface(Typeface.DEFAULT_BOLD);
		title.setPadding(Ui.dp(a, 10), 0, 0, 0);
		head.addView(title, Ui.weight(1));
		root.addView(head, Ui.matchWrap());

		TextView msg = Ui.text(a, Tr.t("crash_prev_msg", "Please send the error details to help us improve the engine."), 14, Ui.TEXT_2);
		msg.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 12));
		root.addView(msg, Ui.matchWrap());

		// the details scroll inside a box of fixed height, so the buttons below are never pushed off the screen
		String shown = text.length() > 8000 ? text.substring(0, 8000) + "\n…" : text;
		TextView det = Ui.text(a, shown, 11.5f, Ui.TEXT_2);
		det.setTypeface(Typeface.MONOSPACE);
		det.setTextIsSelectable(true);
		det.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 10), Ui.dp(a, 8));
		HorizontalScrollView hs = new HorizontalScrollView(a);
		hs.addView(det);
		ScrollView box = new ScrollView(a);
		box.addView(hs);
		box.setBackground(Ui.rounded(0xFF15171B, Ui.dp(a, 10), Ui.BORDER, 1));
		android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
		int boxH = Math.max(Ui.dp(a, 70), Math.min(Ui.dp(a, 260), (int) (dm.heightPixels * 0.30f)));
		root.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, boxH));

		LinearLayout btns = Ui.row(a);
		btns.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		btns.setPadding(0, Ui.dp(a, 14), 0, 0);
		LinearLayout ignore = Ui.button(a, 0, Tr.t("crash_ignore", "Ignore"), false, v -> {
			Set<String> ig = new HashSet<>(p.getStringSet(IGNORED, new HashSet<>()));
			ig.add(sig);
			p.edit().putStringSet(IGNORED, ig).apply();
			markSeen(p, file);
			d.dismiss();
		});
		LinearLayout copy = Ui.button(a, R.drawable.ic_s2_copy, Tr.t("crash_copy", "Copy details"), true, v -> {
			Dialogs.copy(a, text);
			markSeen(p, file);
			d.dismiss();
		});
		btns.addView(ignore);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		clp.setMarginStart(Ui.dp(a, 10));
		btns.addView(copy, clp);
		root.addView(btns, Ui.matchWrap());

		ScrollView outer = new ScrollView(a); // a very short screen: the whole card scrolls, the buttons stay reachable
		outer.addView(root);
		d.setContentView(outer);
		d.setCancelable(true);
		Window w = d.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new ColorDrawable(0));
			w.setLayout(Math.min(dm.widthPixels - Ui.dp(a, 32), Ui.dp(a, 520)), ViewGroup.LayoutParams.WRAP_CONTENT);
		}
		d.show();
	}
}
