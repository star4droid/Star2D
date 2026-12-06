package com.star4droid.star2d.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.widget.ImageView;

import java.util.HashMap;

/**
 * The editor's icons from Fluent UI System Icons (MIT, Microsoft): for an engine drawable ic_s2_x the editor shows
 * fl_x when there is one. Color icons are shown as they are (no tint); the plain ones keep the usual tint.
 */
public final class EdIcons {
	private EdIcons() {}

	private static final String[] COLOR = {"add_circle", "ai", "code", "collections", "events", "folder", "git", "help", "layers",
			"light", "link", "logs", "palette", "properties", "scenes", "screen_rotation", "settings", "text", "timeline", "variables"};
	private static final HashMap<Integer, Integer> cache = new HashMap<>();
	private static final HashMap<Integer, Boolean> colorOf = new HashMap<>();

	/** The Fluent version of an engine icon, or the icon itself. */
	public static int map(Context c, int res) {
		if (res == 0) return 0;
		Integer hit = cache.get(res);
		if (hit != null) return hit;
		int out = res;
		boolean color = false;
		try {
			String name = c.getResources().getResourceEntryName(res);
			if (name.startsWith("ic_s2_")) {
				String key = name.substring(6);
				int fl = c.getResources().getIdentifier("fl_" + key, "drawable", c.getPackageName());
				if (fl != 0) {
					out = fl;
					for (String k : COLOR) if (k.equals(key)) { color = true; break; }
				}
			}
		} catch (Throwable ignored) {
		}
		cache.put(res, out);
		colorOf.put(out, color);
		return out;
	}

	public static boolean isColor(int mapped) {
		Boolean b = colorOf.get(mapped);
		return b != null && b;
	}

	/** Puts the editor icon on an image view: color icons untinted, the others tinted with {@code tint}. */
	public static void set(ImageView v, int res, int tint) {
		int m = map(v.getContext(), res);
		v.setImageResource(m);
		v.setImageTintList(isColor(m) ? null : ColorStateList.valueOf(tint));
	}

	/** An icon button of the editor (Ui.iconButton with the Fluent icon). */
	public static ImageView button(Context c, int res, String label, android.view.View.OnClickListener l) {
		int m = map(c, res);
		ImageView b = Ui.iconButton(c, m, label, l);
		if (isColor(m)) b.setImageTintList(null);
		return b;
	}
}
