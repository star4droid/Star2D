package com.star4droid.star2d.ui;

import android.content.Context;
import android.graphics.Color;

/**
 * The theme color of the editor (Settings > Theme color). It drives Ui.ACCENT and its shades, so buttons, selections,
 * switches, progress bars and highlights follow it. Saved in the engine settings ("theme_accent").
 */
public final class Theme {
	private Theme() {}

	public static final String PREF = "theme_accent";

	/** {name key, default name, main, darker} */
	public static final Object[][] ACCENTS = {
		{"theme_blue", "Blue", 0xFF2196F3, 0xFF1565C0},
		{"theme_cyan", "Cyan", 0xFF06B6D4, 0xFF0E7490},
		{"theme_teal", "Teal", 0xFF14B8A6, 0xFF0F766E},
		{"theme_green", "Green", 0xFF22C55E, 0xFF15803D},
		{"theme_amber", "Amber", 0xFFF59E0B, 0xFFB45309},
		{"theme_orange", "Orange", 0xFFFB8501, 0xFFC2410C},
		{"theme_red", "Red", 0xFFEF4444, 0xFFB91C1C},
		{"theme_pink", "Pink", 0xFFEC4899, 0xFFBE185D},
		{"theme_purple", "Purple", 0xFF8B5CF6, 0xFF6D28D9},
		{"theme_indigo", "Indigo", 0xFF6366F1, 0xFF4338CA},
	};

	private static int index = 0;
	/** Set when the color changed from the settings: the rebuilt screen opens its settings again. */
	public static boolean reopenSettings;

	public static void init(Context c) {
		try {
			index = clamp(Ui.prefs(c).getInt(PREF, 0));
		} catch (Throwable t) {
			index = 0;
		}
		apply(index);
	}

	public static int index() { return index; }

	public static void set(Context c, int i) {
		index = clamp(i);
		Ui.prefs(c).edit().putInt(PREF, index).apply();
		apply(index);
	}

	public static int color(int i) { return (Integer) ACCENTS[clamp(i)][2]; }

	public static String name(int i) { return Tr.t((String) ACCENTS[clamp(i)][0], (String) ACCENTS[clamp(i)][1]); }

	private static int clamp(int i) { return i < 0 || i >= ACCENTS.length ? 0 : i; }

	private static void apply(int i) {
		int main = (Integer) ACCENTS[i][2], dark = (Integer) ACCENTS[i][3];
		Ui.ACCENT = main;
		Ui.ACCENT_DARK = dark;
		Ui.ACCENT_SOFT = (main & 0x00FFFFFF) | 0x33000000;
		Ui.ACCENT_GLOW = (main & 0x00FFFFFF) | 0x66000000;
		Ui.ACCENT_TEXT = lighten(main, 0.35f);
		// light accents (amber, green, cyan) get dark text on them so the label stays readable
		Ui.ON_ACCENT = luminance(main) > 0.55f ? 0xFF14161A : Color.WHITE;
	}

	static float luminance(int c) {
		float r = Color.red(c) / 255f, g = Color.green(c) / 255f, b = Color.blue(c) / 255f;
		return 0.2126f * r + 0.7152f * g + 0.0722f * b;
	}

	/** Mixes the color toward white (0 = same, 1 = white). */
	public static int lighten(int c, float f) {
		int r = Color.red(c), g = Color.green(c), b = Color.blue(c);
		return Color.argb(Color.alpha(c), (int) (r + (255 - r) * f), (int) (g + (255 - g) * f), (int) (b + (255 - b) * f));
	}
}
