package com.star4droid.star2d.logs;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.Map;

/**
 * A quiet freeze monitor: when the app's main thread does not answer for {@link #LIMIT_MS}, what it is doing (and what
 * the other busy threads are doing) is written to logs/editor/freezes.txt, to find the freezes Google Play reports
 * without any engine line. It never opens a window or a message; the same freeze is written at most once a day, and
 * nothing is written while a debugger is attached.
 */
public final class FreezeWatch {
	private FreezeWatch() {}

	private static final long LIMIT_MS = 5000, CHECK_MS = 1000, SAME_AGAIN_MS = 24L * 3600 * 1000;
	private static final String PREFS = "star2d_freezes";
	private static volatile boolean started;
	private static volatile long answered;

	public static synchronized void start(Context c) {
		if (started) return;
		started = true;
		final Context app = c.getApplicationContext();
		final Handler main = new Handler(Looper.getMainLooper());
		// uptime: a phone asleep is not a freeze
		final Runnable ping = () -> answered = android.os.SystemClock.uptimeMillis();
		answered = android.os.SystemClock.uptimeMillis();
		Thread t = new Thread(() -> {
			boolean reported = false;
			while (true) {
				try { Thread.sleep(CHECK_MS); } catch (InterruptedException e) { return; }
				main.post(ping);
				long late = android.os.SystemClock.uptimeMillis() - answered;
				if (late < LIMIT_MS) { reported = false; continue; }
				if (reported || android.os.Debug.isDebuggerConnected()) continue;
				reported = true; // once per freeze
				try { record(app, late); } catch (Throwable ignored) {}
			}
		}, "freeze-watch");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		t.start();
	}

	private static void record(Context app, long late) {
		Thread mainThread = Looper.getMainLooper().getThread();
		StackTraceElement[] st = mainThread.getStackTrace();
		StringBuilder sig = new StringBuilder();
		for (int i = 0; i < Math.min(8, st.length); i++) sig.append(st[i].getClassName()).append('.').append(st[i].getMethodName()).append(';');
		String key = Integer.toHexString(sig.toString().hashCode());
		SharedPreferences p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
		long now = System.currentTimeMillis();
		if (now - p.getLong(key, 0) < SAME_AGAIN_MS) return;
		p.edit().putLong(key, now).apply();

		StringBuilder sb = new StringBuilder();
		sb.append("The app did not answer for ").append(late / 1000).append(" s (").append(mainThread.getState()).append(")\n");
		sb.append("main thread:\n");
		for (int i = 0; i < Math.min(40, st.length); i++) sb.append("  at ").append(st[i]).append('\n');
		// the threads the main thread may be waiting for (ours and libGDX's), not the idle system ones
		int shown = 0;
		for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
			Thread th = e.getKey();
			if (th == mainThread || th == Thread.currentThread()) continue;
			StackTraceElement[] s = e.getValue();
			if (s.length == 0 || !interesting(s)) continue;
			if (++shown > 6) break;
			sb.append("\nthread \"").append(th.getName()).append("\" (").append(th.getState()).append("):\n");
			for (int i = 0; i < Math.min(20, s.length); i++) sb.append("  at ").append(s[i]).append('\n');
		}
		Logs.write(Logs.EDITOR, "freezes", sb.toString());
	}

	private static boolean interesting(StackTraceElement[] s) {
		for (StackTraceElement e : s) {
			String c = e.getClassName();
			if (c.startsWith("com.star4droid") || c.startsWith("com.badlogic") || c.startsWith("Game.")) return true;
		}
		return false;
	}
}
