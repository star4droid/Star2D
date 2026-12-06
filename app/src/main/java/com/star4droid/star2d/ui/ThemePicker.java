package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** "Theme color" card for the settings: a row of round swatches; the chosen one has a ring and a check. */
public final class ThemePicker {
	private ThemePicker() {}

	public static View card(final Activity a) {
		Context c = a;
		LinearLayout card = Ui.column(c);
		card.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 16));
		card.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 16), Ui.BORDER, Ui.dp(c, 1)));
		TextView head = Ui.text(c, Tr.t("theme_title", "Theme color"), 15, Ui.TEXT);
		head.setTypeface(Typeface.DEFAULT_BOLD);
		card.addView(head);
		final TextView sub = Ui.text(c, "", 12.5f, Ui.TEXT_3);
		sub.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 12));
		card.addView(sub);
		final Runnable paintSub = () -> sub.setText(String.format(Tr.t("theme_sub", "Buttons, selections and highlights use it. Now: %s"), Theme.name(Theme.index())));
		paintSub.run();

		// two rows of five, so the swatches never get squeezed on a narrow phone
		int per = 5;
		final View[] dots = new View[Theme.ACCENTS.length];
		for (int r = 0; r * per < Theme.ACCENTS.length; r++) {
			LinearLayout row = Ui.row(c);
			row.setGravity(Gravity.CENTER_VERTICAL);
			for (int k = 0; k < per; k++) {
				int i = r * per + k;
				if (i >= Theme.ACCENTS.length) {
					row.addView(new View(c), Ui.weight(1));
					continue;
				}
				FrameLayout cell = new FrameLayout(c);
				View dot = swatch(c, i, i == Theme.index());
				dots[i] = dot;
				cell.addView(dot, new FrameLayout.LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42), Gravity.CENTER));
				final int idx = i;
				dot.setContentDescription(Theme.name(i));
				dot.setOnClickListener(v -> {
					if (idx == Theme.index()) return;
					Theme.set(a, idx);
					for (int j = 0; j < dots.length; j++) mark(c, dots[j], j, j == idx);
					Motion.pulse(v);
					paintSub.run();
					// every screen is built with the colors: rebuild this one, the others pick it up when they open
					v.postDelayed(() -> {
						Theme.reopenSettings = true;
						a.recreate();
					}, 380);
				});
				row.addView(cell, new LinearLayout.LayoutParams(0, Ui.dp(c, 54), 1f));
			}
			card.addView(row, Ui.matchWrap());
		}
		return card;
	}

	private static View swatch(Context c, int i, boolean on) {
		FrameLayout f = new FrameLayout(c);
		ImageView check = new ImageView(c);
		check.setImageResource(com.star4droid.star2d.evo.R.drawable.ic_s2_check);
		f.addView(check, new FrameLayout.LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20), Gravity.CENTER));
		f.setClickable(true);
		Motion.press(f, 0.85f);
		mark(c, f, i, on);
		return f;
	}

	private static void mark(Context c, View v, int i, boolean on) {
		int col = Theme.color(i);
		GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.lighten(col, 0.15f), col});
		d.setShape(GradientDrawable.OVAL);
		if (on) d.setStroke(Ui.dp(c, 3), Color.WHITE);
		v.setBackground(d);
		ImageView check = (ImageView) ((FrameLayout) v).getChildAt(0);
		check.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
		check.setColorFilter(Theme.luminance(col) > 0.55f ? 0xFF14161A : Color.WHITE);
	}
}
