package com.star4droid.star2d.evo;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.app.Application;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Process;
import android.util.Log;
import com.github.anrwatchdog.ANRError;
import com.github.anrwatchdog.ANRWatchDog;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.elevation.SurfaceColors;
import com.star4droid.star2d.DebugActivity;
import com.star4droid.star2d.Helpers.EngineSettings;
import com.star4droid.star2d.Helpers.FileUtil;
import com.star4droid.star2d.Utils;

public class star2dApp extends Application implements androidx.work.Configuration.Provider {
	/** WorkManager (used by AdMob) opens its database when it is first needed: at every start it delayed the app (ANR on slow phones). */
	@androidx.annotation.NonNull
	@Override
	public androidx.work.Configuration getWorkManagerConfiguration() {
		return new androidx.work.Configuration.Builder().build();
	}

	private static Thread.UncaughtExceptionHandler uncaughtExceptionHandler;
	private static Context mApplicationContext;
	public static Context getContext() {
		return mApplicationContext;
	}
	public static Thread.UncaughtExceptionHandler getUncaughtExceptionHandler(){
		return uncaughtExceptionHandler;
	}
	public void onCreate() {
		com.star4droid.star2d.logs.Logs.init(this);
		// reading the last exit reasons (and their trace files) is slow on some phones: not on the startup thread (ANR)
		final android.content.Context app = this;
		new Thread(() -> com.star4droid.star2d.logs.Logs.recordLastExit(app), "last-exit").start();
		// freezes are written to logs/editor/freezes.txt only (no message is shown)
		com.star4droid.star2d.logs.FreezeWatch.start(this);
		EngineSettings.init(this);
		com.star4droid.star2d.ui.Theme.init(this);
		Utils.setLanguage(this);
		com.star4droid.star2d.ui.Snack.install(this);
		com.star4droid.star2d.ui.tutorial.Tutorial.install(this);
		com.star4droid.star2d.ui.CrashReport.install(this);
		com.star4droid.star2d.ui.a11y.A11y.install(this);
		com.star4droid.star2d.ui.FocusGuard.install(this);
		
		new com.github.anrwatchdog.ANRWatchDog(7000).setANRListener(new ANRWatchDog.ANRListener() {
    		@Override
    		public void onAppNotResponding(ANRError error) {
        		// record it only: killing the app here closed it silently (lost work) whenever the UI was busy for a few seconds
				// a UI thread that waits for messages is idle, not stuck: the system froze the app in the background and the watchdog woke up late
				if (uiThreadIdle(error)) return;
				com.star4droid.star2d.logs.Logs.editorError("not_responding", "The UI thread did not respond for 7 seconds", error);
				//ExceptionHandler.saveException(error, new CrashManager());
    		}
		}).start();
		mApplicationContext = this.getApplicationContext();
		if(uncaughtExceptionHandler==null)
			uncaughtExceptionHandler = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler(){
			
			public void uncaughtException(Thread thread, Throwable throwable) {
				final Intent intent = new Intent(mApplicationContext, DebugActivity.class);
				intent.putExtra("error", Log.getStackTraceString(throwable));
				intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
				//PendingIntent pendingIntent = PendingIntent.getActivity(getApplicationContext(), 11111, intent, PendingIntent.FLAG_ONE_SHOT);
				com.star4droid.star2d.logs.Logs.crash(thread, throwable);
				//AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
				//am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, 1000, pendingIntent);
				new Handler(Looper.getMainLooper()).postDelayed(()->mApplicationContext.startActivity(intent),1500);
				//Process.killProcess(Process.myPid());
				//System.exit(1);
				//Logger.initialize(this);
				star2dApp.uncaughtExceptionHandler.uncaughtException(thread, throwable);
			}
		});
        
           
		super.onCreate();
		// SUDA3D: re-send Google Play purchases the server has not confirmed yet (it credits + consumes them)
		try { com.star4droid.star2d.suda.SudaBilling.recover(this); } catch (Throwable ignored) {}
	}

	/** True when the UI thread of the report (or right now) is waiting in the message queue. */
	static boolean uiThreadIdle(Throwable error) {
		try {
			Throwable main = error == null ? null : error.getCause();
			StackTraceElement[] st = main != null && main.getStackTrace().length > 0 ? main.getStackTrace()
					: android.os.Looper.getMainLooper().getThread().getStackTrace();
			for (int i = 0; i < st.length && i < 3; i++)
				if ("nativePollOnce".equals(st[i].getMethodName())) return true;
		} catch (Throwable ignored) {}
		return false;
	}
}
