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
	private static final String PREFS = "star2d_crash_report", SEEN = "seen_mtime", IGNORED = "ignored", LAST_SCREEN = "last_screen", INSTALL = "install_id";
	/** The screen that was open when the app last stopped (read before this run overwrites it). */
	private static String prevScreen = "";

	/** From the Application: remembers the open screen, so a report says where the crash happened. */
	public static void install(android.app.Application app) {
		final SharedPreferences p = app.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
		prevScreen = p.getString(LAST_SCREEN, "");
		app.registerActivityLifecycleCallbacks(new android.app.Application.ActivityLifecycleCallbacks() {
			@Override public void onActivityResumed(Activity a) { p.edit().putString(LAST_SCREEN, a.getClass().getSimpleName()).apply(); }
			@Override public void onActivityCreated(Activity a, android.os.Bundle b) {}
			@Override public void onActivityStarted(Activity a) {}
			@Override public void onActivityPaused(Activity a) {}
			@Override public void onActivityStopped(Activity a) {}
			@Override public void onActivitySaveInstanceState(Activity a, android.os.Bundle b) {}
			@Override public void onActivityDestroyed(Activity a) {}
		});
		// reports that could not be sent (no internet) go now
		flushOutbox(app);
	}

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

	private static final class JsonObjectHolder { final com.google.gson.JsonObject o; JsonObjectHolder(com.google.gson.JsonObject o) { this.o = o; } }

	/** The error plus what helps to find it: time, app version, device, Android, language, screen, memory, last screen. */
	private static com.google.gson.JsonObject report(Activity a, File file, String text, String sig, String note) {
		com.google.gson.JsonObject o = new com.google.gson.JsonObject();
		o.addProperty("trace", text.length() > 58000 ? text.substring(0, 58000) : text);
		o.addProperty("signature", sig);
		try {
			android.content.pm.PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
			o.addProperty("app_version", pi.versionName);
			o.addProperty("version_code", (int) (android.os.Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode));
		} catch (Exception ignored) {}
		o.addProperty("device", (android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL).trim());
		o.addProperty("android", android.os.Build.VERSION.RELEASE + " (SDK " + android.os.Build.VERSION.SDK_INT + ")");
		o.addProperty("locale", java.util.Locale.getDefault().toLanguageTag() + " / app " + Tr.lang());
		android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
		o.addProperty("screen", dm.widthPixels + "x" + dm.heightPixels + " @" + dm.densityDpi + "dpi");
		try {
			android.app.ActivityManager am = (android.app.ActivityManager) a.getSystemService(android.content.Context.ACTIVITY_SERVICE);
			android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
			am.getMemoryInfo(mi);
			o.addProperty("memory", (mi.availMem >> 20) + " MB free / " + (mi.totalMem >> 20) + " MB");
		} catch (Exception ignored) {}
		if (!prevScreen.isEmpty()) o.addProperty("last_screen", prevScreen);
		if (!note.isEmpty()) o.addProperty("note", note);
		o.addProperty("crashed_at", file.lastModified());
		SharedPreferences p = a.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
		String id = p.getString(INSTALL, "");
		if (id.isEmpty()) { id = java.util.UUID.randomUUID().toString(); p.edit().putString(INSTALL, id).apply(); }
		o.addProperty("install_id", id); // a random id of this installation, to count devices (not linked to the phone)
		return o;
	}

	public interface Sent { void done(boolean ok); }

	/** The Logs window's Send: all logs as one report (with the same phone details as a crash). Kept and sent later when offline. */
	public static void sendLogs(Activity a, String text, Sent done) {
		final com.google.gson.JsonObject body;
		try {
			String sig = "logs-" + Integer.toHexString(text.hashCode()) + "-" + Long.toHexString(System.currentTimeMillis());
			body = report(a, com.star4droid.star2d.logs.Logs.root(), text, sig, "Logs sent from the editor's Logs window");
		} catch (Throwable t) {
			if (done != null) done.done(false);
			return;
		}
		final android.content.Context app = a.getApplicationContext();
		com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
			boolean ok = post(app, body);
			if (!ok) saveOutbox(app, body);
			a.runOnUiThread(() -> { if (done != null) done.done(ok); });
		});
	}

	private static boolean post(android.content.Context c, com.google.gson.JsonObject body) {
		try {
			com.star4droid.star2d.suda.Suda3D.sendCrash(c, body);
			return true;
		} catch (com.star4droid.star2d.suda.Suda3D.ApiException e) {
			return e.status >= 400 && e.status < 500 && e.status != 429; // refused for good (bad data): do not keep it
		} catch (Throwable t) {
			return false;
		}
	}

	private static File outbox(android.content.Context c) {
		File d = new File(c.getFilesDir(), "crash_outbox");
		d.mkdirs();
		return d;
	}

	private static void saveOutbox(android.content.Context c, com.google.gson.JsonObject body) {
		try {
			File[] old = outbox(c).listFiles();
			if (old != null && old.length >= 10) return; // keep at most 10 waiting reports
			java.nio.file.Files.write(new File(outbox(c), System.currentTimeMillis() + ".json").toPath(), body.toString().getBytes("UTF-8"));
		} catch (Throwable ignored) {}
	}

	private static void flushOutbox(android.content.Context app) {
		final android.content.Context c = app.getApplicationContext();
		com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
			File[] fs = outbox(c).listFiles();
			if (fs == null) return;
			for (File f : fs) {
				try {
					String t = new String(java.nio.file.Files.readAllBytes(f.toPath()), "UTF-8");
					if (post(c, com.google.gson.JsonParser.parseString(t).getAsJsonObject())) f.delete();
					else return; // still offline
				} catch (Throwable e) {
					f.delete();
				}
			}
		});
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

		TextView msg = Ui.text(a, Tr.t("crash_prev_msg2", "Send the error to the developer so it gets fixed. Only the error and the device details are sent, not your projects."), 14, Ui.TEXT_2);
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
		box.setContentDescription(Tr.t("crash_details", "Error details"));

		android.widget.EditText note = Ui.input(a, "", Tr.t("crash_note", "What were you doing? (optional)"));
		note.setMaxLines(3);
		note.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(900)});
		LinearLayout.LayoutParams nlp = Ui.matchWrap();
		nlp.topMargin = Ui.dp(a, 10);
		root.addView(note, nlp);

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
		LinearLayout send = Ui.button(a, R.drawable.ic_s2_send, Tr.t("crash_send", "Send"), true, null);
		send.setOnClickListener(v -> {
			send.setEnabled(false);
			send.setAlpha(0.5f);
			JsonObjectHolder body = new JsonObjectHolder(report(a, file, text, sig, note.getText().toString().trim()));
			final android.content.Context app = a.getApplicationContext();
			com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
				boolean ok = post(app, body.o);
				if (!ok) saveOutbox(app, body.o); // sent later, when there is internet
				a.runOnUiThread(() -> {
					Snack.show(ok ? Tr.t("crash_sent", "Sent. Thank you!") : Tr.t("crash_sent_later", "No connection: it will be sent later."));
					if (!a.isFinishing()) d.dismiss();
				});
			});
			markSeen(p, file);
		});
		btns.addView(ignore);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		clp.setMarginStart(Ui.dp(a, 10));
		btns.addView(copy, clp);
		LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
		slp.setMarginStart(Ui.dp(a, 10));
		btns.addView(send, slp);
		// narrow screen: the three buttons wrap instead of squeezing their text
		HorizontalScrollView bs = new HorizontalScrollView(a);
		bs.setHorizontalScrollBarEnabled(false);
		bs.setFillViewport(true);
		bs.addView(btns, new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
		root.addView(bs, Ui.matchWrap());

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
