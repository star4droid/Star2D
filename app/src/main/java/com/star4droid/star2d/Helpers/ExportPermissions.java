package com.star4droid.star2d.Helpers;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Extra Android permissions a project asks for in its exported APK. Saved with the project (permissions.txt). Pure Java. */
public class ExportPermissions {
	public static final String FILE = "permissions.txt";

	/** Already in every exported game (java/manifest.xml): shown checked and locked. */
	public static final String[] BUILT_IN = {
		"android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE", "android.permission.ACCESS_WIFI_STATE",
		"android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE",
		"android.permission.ACCESS_MEDIA_LOCATION", "android.permission.VIBRATE"
	};

	/** {name, what it allows}. Common permissions a game may need. */
	public static final String[][] ALL = {
		{"android.permission.INTERNET", "Use the internet"},
		{"android.permission.ACCESS_NETWORK_STATE", "See if the phone is online"},
		{"android.permission.ACCESS_WIFI_STATE", "See Wi-Fi state"},
		{"android.permission.VIBRATE", "Vibrate the phone"},
		{"android.permission.READ_EXTERNAL_STORAGE", "Read shared storage (Android 12 and older)"},
		{"android.permission.WRITE_EXTERNAL_STORAGE", "Write shared storage (Android 9 and older)"},
		{"android.permission.ACCESS_MEDIA_LOCATION", "Read the location saved in photos"},
		{"android.permission.CHANGE_WIFI_MULTICAST_STATE", "Find other phones on the same Wi-Fi (local multiplayer)"},
		{"android.permission.CHANGE_WIFI_STATE", "Turn Wi-Fi on or off"},
		{"android.permission.CHANGE_NETWORK_STATE", "Change network connectivity"},
		{"android.permission.WAKE_LOCK", "Keep the phone awake"},
		{"android.permission.CAMERA", "Use the camera"},
		{"android.permission.RECORD_AUDIO", "Record audio with the microphone"},
		{"android.permission.MODIFY_AUDIO_SETTINGS", "Change audio settings"},
		{"android.permission.ACCESS_FINE_LOCATION", "Precise location (GPS)"},
		{"android.permission.ACCESS_COARSE_LOCATION", "Approximate location"},
		{"android.permission.ACCESS_BACKGROUND_LOCATION", "Location while the game is in the background"},
		{"android.permission.BLUETOOTH", "Connect to paired Bluetooth devices (Android 11 and older)"},
		{"android.permission.BLUETOOTH_ADMIN", "Find Bluetooth devices (Android 11 and older)"},
		{"android.permission.BLUETOOTH_CONNECT", "Connect to Bluetooth devices (Android 12+)"},
		{"android.permission.BLUETOOTH_SCAN", "Scan for Bluetooth devices (Android 12+)"},
		{"android.permission.BLUETOOTH_ADVERTISE", "Be visible to Bluetooth devices (Android 12+)"},
		{"android.permission.NEARBY_WIFI_DEVICES", "Find nearby Wi-Fi devices (Android 13+)"},
		{"android.permission.NFC", "Use NFC"},
		{"android.permission.POST_NOTIFICATIONS", "Show notifications (Android 13+)"},
		{"android.permission.SCHEDULE_EXACT_ALARM", "Exact alarms and reminders"},
		{"android.permission.USE_EXACT_ALARM", "Exact alarms (alarm and calendar apps)"},
		{"android.permission.RECEIVE_BOOT_COMPLETED", "Start when the phone turns on"},
		{"android.permission.FOREGROUND_SERVICE", "Run a foreground service"},
		{"android.permission.READ_MEDIA_IMAGES", "Read pictures (Android 13+)"},
		{"android.permission.READ_MEDIA_VIDEO", "Read videos (Android 13+)"},
		{"android.permission.READ_MEDIA_AUDIO", "Read music and audio (Android 13+)"},
		{"android.permission.READ_MEDIA_VISUAL_USER_SELECTED", "Read the photos the user picks (Android 14+)"},
		{"android.permission.MANAGE_EXTERNAL_STORAGE", "All files access (needs Google Play approval)"},
		{"android.permission.READ_CONTACTS", "Read contacts"},
		{"android.permission.WRITE_CONTACTS", "Change contacts"},
		{"android.permission.GET_ACCOUNTS", "List the accounts on the phone"},
		{"android.permission.READ_PHONE_STATE", "Read phone state"},
		{"android.permission.CALL_PHONE", "Make phone calls"},
		{"android.permission.SEND_SMS", "Send SMS"},
		{"android.permission.RECEIVE_SMS", "Receive SMS"},
		{"android.permission.READ_CALENDAR", "Read the calendar"},
		{"android.permission.WRITE_CALENDAR", "Change the calendar"},
		{"android.permission.BODY_SENSORS", "Body sensors (heart rate)"},
		{"android.permission.ACTIVITY_RECOGNITION", "Steps and physical activity"},
		{"android.permission.HIGH_SAMPLING_RATE_SENSORS", "Read motion sensors faster than 200 Hz"},
		{"android.permission.SYSTEM_ALERT_WINDOW", "Draw over other apps"},
		{"android.permission.REQUEST_INSTALL_PACKAGES", "Ask to install other APKs"},
		{"android.permission.SET_WALLPAPER", "Set the wallpaper"},
		{"android.permission.USE_BIOMETRIC", "Fingerprint or face unlock"},
		{"android.permission.ACCESS_NOTIFICATION_POLICY", "Do Not Disturb access"},
		{"android.permission.EXPAND_STATUS_BAR", "Expand the status bar"},
		{"android.permission.FLASHLIGHT", "Use the flashlight"},
		{"com.android.vending.BILLING", "Google Play in-app purchases"},
		{"com.google.android.gms.permission.AD_ID", "Advertising ID (ads, analytics)"},
	};

	public static boolean builtIn(String p) {
		for (String b : BUILT_IN) if (b.equals(p)) return true;
		return false;
	}

	/** A valid permission name: letters, digits, '_' and '.', at least one dot. */
	public static boolean valid(String p) {
		return p != null && p.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");
	}

	/** The permissions saved for the project (built-in ones excluded), in the order they were chosen. */
	public static List<String> load(String project) {
		LinkedHashSet<String> out = new LinkedHashSet<>();
		try {
			File f = new File(project, FILE);
			if (f.isFile()) {
				for (String line : FileUtil.readFile(f.getAbsolutePath()).split("\n")) {
					String p = line.trim();
					if (valid(p) && !builtIn(p)) out.add(p);
				}
			}
		} catch (Throwable ignored) {
		}
		return new ArrayList<>(out);
	}

	public static void save(String project, List<String> perms) {
		StringBuilder sb = new StringBuilder();
		for (String p : perms) if (valid(p) && !builtIn(p)) sb.append(p).append('\n');
		FileUtil.writeFile(new File(project, FILE).getAbsolutePath(), sb.toString());
	}

	/** The manifest with one uses-permission per new name (names already in it are skipped). */
	public static String addTo(String manifest, List<String> perms) {
		if (manifest == null || perms == null || perms.isEmpty()) return manifest;
		int i = manifest.indexOf("<uses-feature");
		if (i < 0) i = manifest.indexOf("<application");
		if (i < 0) return manifest;
		StringBuilder add = new StringBuilder();
		for (String p : perms) {
			if (!valid(p) || manifest.contains("\"" + p + "\"")) continue;
			add.append("<uses-permission\n        android:name=\"").append(p).append("\"/>\n    ");
		}
		return manifest.substring(0, i) + add + manifest.substring(i);
	}
}
