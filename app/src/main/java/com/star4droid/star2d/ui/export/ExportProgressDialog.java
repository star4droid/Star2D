package com.star4droid.star2d.ui.export;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Dialogs;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;
import java.util.Locale;

/**
 * The export's waiting dialog: the steps with their state (done, running, waiting), a progress bar with the elapsed
 * time and the last detail line. It ends as a result card: the APK's place and size with Install, or the error with
 * Copy. It cannot be closed while the export runs (the export cannot be stopped half way).
 */
public final class ExportProgressDialog {
	public static final String[][] STEPS = {
			{"export_p_compile", "Compiling the game..."},
			{"export_p_prepare", "Preparing the project..."},
			{"export_p_extract", "Extracting the template files..."},
			{"export_p_manifest", "Writing the manifest..."},
			{"export_p_build", "Building the APK..."},
			{"export_p_sign", "Signing..."},
			{"export_p_move", "Saving to the chosen place..."},
	};

	private final Context c;
	private final AlertDialog dialog;
	private final LinearLayout root, stepsBox, footer;
	private final TextView title, subtitle, detail, percent;
	private final ProgressBar bar;
	private final ImageView headIcon;
	private final ArrayList<ImageView> icons = new ArrayList<>();
	private final ArrayList<ProgressBar> spinners = new ArrayList<>();
	private final ArrayList<TextView> labels = new ArrayList<>();
	private int current = -1;
	private final long started = SystemClock.elapsedRealtime();
	private boolean finished;
	private final Runnable tick = new Runnable() {
		@Override public void run() {
			if (finished) return;
			paintPercent();
			root.postDelayed(this, 1000);
		}
	};

	public ExportProgressDialog(Context c, String gameName) {
		this.c = c;
		Tr.init(c);
		dialog = new AlertDialog.Builder(c).create();
		dialog.setCancelable(false);
		root = Ui.column(c);
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 18)));
		root.setPadding(Ui.dp(c, 20), Ui.dp(c, 18), Ui.dp(c, 20), Ui.dp(c, 14));

		LinearLayout head = Ui.row(c);
		head.setGravity(Gravity.CENTER_VERTICAL);
		headIcon = Ui.smallIcon(c, R.drawable.ic_s2_export, Ui.ACCENT, 26);
		FrameLayout iconBox = new FrameLayout(c);
		iconBox.setBackground(Ui.rounded(Ui.ACCENT_SOFT, Ui.dp(c, 14)));
		iconBox.addView(headIcon, new FrameLayout.LayoutParams(Ui.dp(c, 26), Ui.dp(c, 26), Gravity.CENTER));
		head.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(c, 46), Ui.dp(c, 46)));
		LinearLayout ht = Ui.column(c);
		ht.setPadding(Ui.dp(c, 14), 0, 0, 0);
		title = Ui.title(c, Tr.t("export_running", "Exporting"));
		subtitle = Ui.text(c, gameName == null ? "" : gameName, 13, Ui.TEXT_3);
		subtitle.setSingleLine(true);
		ht.addView(title);
		ht.addView(subtitle);
		head.addView(ht, Ui.weight(1));
		root.addView(head, Ui.matchWrap());

		// progress bar + percent / time
		bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
		bar.setMax(1000);
		bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
		bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF2A2F37));
		LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 8));
		bp.topMargin = Ui.dp(c, 16);
		root.addView(bar, bp);
		percent = Ui.text(c, "", 12, Ui.TEXT_3);
		percent.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 6));
		root.addView(percent, Ui.matchWrap());

		// steps
		stepsBox = Ui.column(c);
		for (String[] s : STEPS) {
			LinearLayout r = Ui.row(c);
			r.setGravity(Gravity.CENTER_VERTICAL);
			r.setPadding(0, Ui.dp(c, 5), 0, Ui.dp(c, 5));
			FrameLayout st = new FrameLayout(c);
			ImageView ic = new ImageView(c);
			ic.setImageResource(R.drawable.ic_s2_check);
			ic.setImageTintList(ColorStateList.valueOf(0xFF4CAF50));
			ic.setVisibility(View.INVISIBLE);
			ProgressBar sp = new ProgressBar(c);
			sp.setIndeterminateTintList(ColorStateList.valueOf(Ui.ACCENT));
			sp.setVisibility(View.GONE);
			View dot = new View(c);
			dot.setBackground(Ui.rounded(0xFF3A404A, Ui.dp(c, 4)));
			st.addView(dot, new FrameLayout.LayoutParams(Ui.dp(c, 8), Ui.dp(c, 8), Gravity.CENTER));
			st.addView(ic, new FrameLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18), Gravity.CENTER));
			st.addView(sp, new FrameLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18), Gravity.CENTER));
			r.addView(st, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
			TextView l = Ui.text(c, Tr.t(s[0], s[1]).replace("...", ""), 14, Ui.TEXT_3);
			l.setPadding(Ui.dp(c, 12), 0, 0, 0);
			r.addView(l, Ui.weight(1));
			icons.add(ic);
			spinners.add(sp);
			labels.add(l);
			stepsBox.addView(r, Ui.matchWrap());
		}
		root.addView(stepsBox, Ui.matchWrap());

		detail = Ui.text(c, "", 12, Ui.TEXT_3);
		detail.setSingleLine(true);
		detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
		detail.setPadding(0, Ui.dp(c, 10), 0, 0);
		root.addView(detail, Ui.matchWrap());

		footer = Ui.row(c);
		footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		footer.setVisibility(View.GONE);
		LinearLayout.LayoutParams fp = Ui.matchWrap();
		fp.topMargin = Ui.dp(c, 14);
		root.addView(footer, fp);

		ScrollView sv = new ScrollView(c); // short landscape screens: everything stays reachable
		sv.addView(root);
		dialog.setView(sv);
	}

	public void show() {
		dialog.show();
		Window w = dialog.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
			android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
			w.setLayout(Math.min(dm.widthPixels - Ui.dp(c, 32), Ui.dp(c, 460)), ViewGroup.LayoutParams.WRAP_CONTENT);
		}
		root.post(tick);
	}

	/** A progress message of the export: a step (its text is one of {@link #STEPS}) or a detail line. */
	public void progress(String status) {
		if (finished || status == null) return;
		for (int i = 0; i < STEPS.length; i++) {
			if (status.equals(Tr.t(STEPS[i][0], STEPS[i][1])) || (i == 1 && status.equals(Tr.t("export_p_merge", "Merging images into tilesets...")))) {
				if (i > current) setStep(i);
				if (i == 1 && !status.equals(Tr.t(STEPS[1][0], STEPS[1][1]))) detail.setText(status);
				return;
			}
		}
		detail.setText(status);
	}

	private void setStep(int i) {
		current = i;
		for (int k = 0; k < STEPS.length; k++) {
			boolean done = k < i, now = k == i;
			icons.get(k).setVisibility(done ? View.VISIBLE : View.INVISIBLE);
			spinners.get(k).setVisibility(now ? View.VISIBLE : View.GONE);
			labels.get(k).setTextColor(now ? Ui.TEXT : done ? Ui.TEXT_2 : Ui.TEXT_3);
			labels.get(k).setTypeface(now ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
		}
		detail.setText("");
		paintPercent();
	}

	private void paintPercent() {
		int p = current < 0 ? 0 : (int) (1000f * current / STEPS.length);
		bar.setProgress(finished ? 1000 : p);
		long s = (SystemClock.elapsedRealtime() - started) / 1000;
		percent.setText(String.format(Locale.ROOT, "%d%%   %d:%02d", (finished ? 1000 : p) / 10, s / 60, s % 60));
	}

	/** Done: where the APK is, its size, Install / Close. */
	public void success(String where, long bytes, Runnable install) {
		finished = true;
		for (int k = 0; k < STEPS.length; k++) {
			icons.get(k).setVisibility(View.VISIBLE);
			spinners.get(k).setVisibility(View.GONE);
			labels.get(k).setTextColor(Ui.TEXT_2);
			labels.get(k).setTypeface(Typeface.DEFAULT);
		}
		paintPercent();
		headIcon.setImageResource(R.drawable.ic_s2_check);
		headIcon.setImageTintList(ColorStateList.valueOf(0xFF4CAF50));
		((View) headIcon.getParent()).setBackground(Ui.rounded(0x334CAF50, Ui.dp(c, 14)));
		title.setText(Tr.t("export_ready", "Your game is ready"));
		String size = bytes > 0 ? String.format(Locale.ROOT, "%.1f MB", bytes / (1024f * 1024f)) : "";
		detail.setSingleLine(false);
		detail.setTextColor(Ui.TEXT_2);
		detail.setText((where == null ? "" : where) + (size.isEmpty() ? "" : "\n" + Tr.t("export_size", "Size") + ": " + size));
		buttons(Ui.button(c, 0, Tr.t("close", "Close"), false, v -> dialog.dismiss()),
				Ui.button(c, R.drawable.ic_s2_export, Tr.t("export_install", "Install"), true, v -> { dialog.dismiss(); if (install != null) install.run(); }));
	}

	/** Failed: the message in a scrolling box, Copy / Close. */
	public void error(final String message) {
		finished = true;
		headIcon.setImageResource(R.drawable.ic_s2_bug);
		headIcon.setImageTintList(ColorStateList.valueOf(0xFFFF8A80));
		((View) headIcon.getParent()).setBackground(Ui.rounded(0x33FF5252, Ui.dp(c, 14)));
		title.setText(Tr.t("export_failed", "The export stopped"));
		if (current >= 0) {
			spinners.get(current).setVisibility(View.GONE);
			icons.get(current).setImageResource(R.drawable.ic_s2_close);
			icons.get(current).setImageTintList(ColorStateList.valueOf(0xFFFF8A80));
			icons.get(current).setVisibility(View.VISIBLE);
		}
		bar.setProgressTintList(ColorStateList.valueOf(0xFFFF5252));
		percent.setVisibility(View.GONE);
		detail.setVisibility(View.GONE);
		TextView msg = Ui.text(c, message, 12.5f, Ui.TEXT_2);
		msg.setTextIsSelectable(true);
		msg.setPadding(Ui.dp(c, 10), Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 8));
		ScrollView box = new ScrollView(c);
		box.addView(msg);
		box.setBackground(Ui.rounded(0xFF15171B, Ui.dp(c, 10), Ui.BORDER, 1));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				Math.min(Ui.dp(c, 200), (int) (c.getResources().getDisplayMetrics().heightPixels * 0.3f)));
		lp.topMargin = Ui.dp(c, 12);
		root.addView(box, root.indexOfChild(footer), lp);
		buttons(Ui.button(c, R.drawable.ic_s2_copy, Tr.t("copy", "Copy"), false, v -> Dialogs.copy(c, message)),
				Ui.button(c, 0, Tr.t("close", "Close"), true, v -> dialog.dismiss()));
	}

	private void buttons(View a, View b) {
		footer.removeAllViews();
		footer.addView(a, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 42)));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 42));
		lp.setMarginStart(Ui.dp(c, 10));
		footer.addView(b, lp);
		footer.setVisibility(View.VISIBLE);
		dialog.setCancelable(true);
	}
}
