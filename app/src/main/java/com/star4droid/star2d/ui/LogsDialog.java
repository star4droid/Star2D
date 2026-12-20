package com.star4droid.star2d.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.logs.Logs;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The editor's Logs button: every log file as a list (newest first) with a filter row on top (All, Crash, Editor,
 * Build, Game, Old). A row shows the name, its kind, time and size, with Copy and Delete; tapping it opens the text.
 * The dialog has a fixed height and only the list scrolls, so the header and filters always stay visible.
 */
public final class LogsDialog {
	private LogsDialog() {}

	private static final String[] CATS = {"all", Logs.CRASH, Logs.EDITOR, Logs.BUILD, Logs.GAME, "old"};

	private static final class Item {
		final File file;
		final String cat, name;
		Item(File f, String cat, String name) { this.file = f; this.cat = cat; this.name = name; }
	}

	public static void show(Activity a) {
		LogsBadge.markSeen(a);
		Logs.cleanEmptyFolders();
		final List<Item> all = collect();
		final String[] filter = {"all"};

		Dialog d = new Dialog(a);
		d.requestWindowFeature(Window.FEATURE_NO_TITLE);
		LinearLayout root = Ui.column(a);
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(a, 16), Ui.BORDER, 1));
		root.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 8));

		LinearLayout head = Ui.row(a);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.setPadding(Ui.dp(a, 16), 0, Ui.dp(a, 6), 0);
		head.addView(Ui.smallIcon(a, R.drawable.ic_s2_logs, Ui.TEXT_2, 22));
		TextView title = Ui.text(a, Tr.t("ui_logs", "Logs"), 18, Ui.TEXT);
		title.setTypeface(Typeface.DEFAULT_BOLD);
		title.setPadding(Ui.dp(a, 10), 0, 0, 0);
		head.addView(title, Ui.weight(1));
		ImageView send = Ui.iconButton(a, R.drawable.ic_s2_send, Tr.t("logs_send", "Send the logs to the Star3D team"), null);
		send.setOnClickListener(v -> {
			if (all.isEmpty()) { Ui.toast(a, Tr.t("logs_empty", "No logs here.")); return; }
			Dialogs.confirm(a, Tr.t("logs_send", "Send the logs to the Star3D team"),
					Tr.t("logs_send_note", "All the logs listed here are sent, with your app version and phone model, to help fix the problems. Your projects are not sent."),
					Tr.t("crash_send", "Send"), () -> {
						send.setEnabled(false);
						send.setAlpha(0.4f);
						CrashReport.sendLogs(a, bundle(all), ok -> {
							send.setEnabled(true);
							send.setAlpha(1f);
							Snack.show(ok ? Tr.t("crash_sent", "Sent. Thank you!") : Tr.t("crash_sent_later", "No connection: it will be sent later."));
						});
					});
		});
		head.addView(send);
		head.addView(Ui.iconButton(a, R.drawable.ic_s2_close, Tr.t("close", "Close"), v -> d.dismiss()));
		root.addView(head, Ui.matchWrap());

		LinearLayout chips = Ui.row(a);
		chips.setPadding(Ui.dp(a, 12), Ui.dp(a, 6), Ui.dp(a, 12), Ui.dp(a, 8));
		HorizontalScrollView chipScroll = new HorizontalScrollView(a);
		chipScroll.setHorizontalScrollBarEnabled(false);
		chipScroll.addView(chips);
		root.addView(chipScroll, Ui.matchWrap());
		root.addView(Ui.divider(a));

		LinearLayout list = Ui.column(a);
		list.setPadding(Ui.dp(a, 8), Ui.dp(a, 4), Ui.dp(a, 8), Ui.dp(a, 4));
		ScrollView sv = new ScrollView(a);
		sv.addView(list);
		root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

		final Runnable[] refresh = new Runnable[1];
		refresh[0] = () -> {
			chips.removeAllViews();
			for (String cat : CATS) {
				int n = 0;
				for (Item it : all) if (cat.equals("all") || cat.equals(it.cat)) n++;
				boolean on = cat.equals(filter[0]);
				TextView chip = Ui.text(a, catLabel(cat) + "  " + n, 13, on ? Ui.ON_ACCENT : Ui.TEXT_2);
				chip.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
				chip.setGravity(Gravity.CENTER);
				chip.setPadding(Ui.dp(a, 14), 0, Ui.dp(a, 14), 0);
				chip.setBackground(on ? Ui.rounded(Ui.ACCENT, Ui.dp(a, 16), 0, 0) : Ui.rounded(0xFF262A30, Ui.dp(a, 16), Ui.BORDER, 1));
				chip.setOnClickListener(v -> { filter[0] = cat; refresh[0].run(); sv.scrollTo(0, 0); });
				LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 32));
				lp.setMarginEnd(Ui.dp(a, 6));
				chips.addView(chip, lp);
			}
			list.removeAllViews();
			int shown = 0;
			for (Item it : all) {
				if (!filter[0].equals("all") && !filter[0].equals(it.cat)) continue;
				list.addView(row(a, it, () -> { all.remove(it); refresh[0].run(); }), Ui.matchWrap());
				shown++;
			}
			if (shown == 0) {
				TextView empty = Ui.text(a, Tr.t("logs_empty", "No logs here."), 14, Ui.TEXT_3);
				empty.setGravity(Gravity.CENTER);
				empty.setPadding(0, Ui.dp(a, 40), 0, Ui.dp(a, 40));
				list.addView(empty, Ui.matchWrap());
			}
		};
		refresh[0].run();

		d.setContentView(root);
		Window w = d.getWindow();
		if (w != null) {
			android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
			w.setBackgroundDrawable(new ColorDrawable(0));
			w.setLayout(Math.min(dm.widthPixels - Ui.dp(a, 24), Ui.dp(a, 620)), (int) (dm.heightPixels * 0.86f));
		}
		d.show();
	}

	private static View row(Activity a, Item it, Runnable onDeleted) {
		LinearLayout r = Ui.row(a);
		r.setGravity(Gravity.CENTER_VERTICAL);
		r.setPadding(Ui.dp(a, 10), Ui.dp(a, 8), Ui.dp(a, 2), Ui.dp(a, 8));
		r.setBackground(Ui.ripple(0, Ui.dp(a, 8)));
		r.setMinimumHeight(Ui.dp(a, 54));
		int color = Logs.CRASH.equals(it.cat) ? 0xFFFF8A80 : Logs.BUILD.equals(it.cat) ? 0xFFFFB74D : Ui.TEXT_3;
		r.addView(Ui.smallIcon(a, Logs.CRASH.equals(it.cat) ? R.drawable.ic_s2_bug : R.drawable.ic_s2_logs, color, 20));
		LinearLayout texts = Ui.column(a);
		texts.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 6), 0);
		TextView name = Ui.text(a, it.name, 14, Ui.TEXT);
		name.setMaxLines(1);
		name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
		texts.addView(name);
		String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(it.file.lastModified()));
		TextView sub = Ui.text(a, catLabel(it.cat) + "   " + when + "   " + size(it.file.length()), 12, Ui.TEXT_3);
		sub.setMaxLines(1);
		texts.addView(sub);
		r.addView(texts, Ui.weight(1));
		ImageView copy = Ui.iconButton(a, R.drawable.ic_s2_copy, Tr.t("copy", "Copy"), v -> Dialogs.copy(a, Logs.read(it.file)));
		ImageView del = Ui.iconButton(a, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), v -> {
			Logs.delete(it.file);
			onDeleted.run();
			Ui.toast(a, Tr.t("logs_deleted", "Deleted"));
		});
		del.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFF8A80));
		r.addView(copy);
		r.addView(del);
		r.setOnClickListener(v -> Dialogs.longText(a, it.name, Logs.read(it.file)));
		return r;
	}

	private static List<Item> collect() {
		List<Item> out = new ArrayList<>();
		File root = Logs.root();
		walk(root, root, out, 0);
		Collections.sort(out, (x, y) -> Long.compare(y.file.lastModified(), x.file.lastModified()));
		return out;
	}

	private static void walk(File root, File dir, List<Item> out, int depth) {
		File[] fs = dir.listFiles();
		if (fs == null || depth > 6) return;
		for (File f : fs) {
			if (f.getName().startsWith(".")) continue;
			if (f.isDirectory()) { walk(root, f, out, depth + 1); continue; }
			String rel = f.getAbsolutePath().substring(root.getAbsolutePath().length() + 1);
			int slash = rel.indexOf('/');
			String cat = slash < 0 ? "old" : rel.substring(0, slash);
			boolean known = false;
			for (String c : CATS) if (c.equals(cat)) known = true;
			if (!known) cat = "old";
			String name = slash < 0 ? rel : rel.substring(slash + 1);
			if (name.endsWith(".txt")) name = name.substring(0, name.length() - 4);
			out.add(new Item(f, cat, name.replace("/", " / ")));
		}
	}

	/** All the logs in one text, newest first, each one cut to its last part (the report has a size limit). */
	private static String bundle(List<Item> items) {
		StringBuilder sb = new StringBuilder("Logs sent from the editor\n\n");
		SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
		for (Item it : items) {
			if (sb.length() > 56000) { sb.append("... (more logs not sent)\n"); break; }
			String t = Logs.read(it.file);
			if (t == null) t = "";
			if (t.length() > 8000) t = "...\n" + t.substring(t.length() - 8000);
			sb.append("===== ").append(catLabel(it.cat)).append(" / ").append(it.name).append("  (").append(f.format(new Date(it.file.lastModified()))).append(")\n");
			sb.append(t).append("\n\n");
		}
		return sb.toString();
	}

	private static String catLabel(String cat) {
		switch (cat) {
			case "all": return Tr.t("logs_all", "All");
			case Logs.CRASH: return Tr.t("logs_crash", "Crash");
			case Logs.EDITOR: return Tr.t("logs_editor", "Editor");
			case Logs.BUILD: return Tr.t("logs_build", "Build");
			case Logs.GAME: return Tr.t("logs_game", "Game");
			default: return Tr.t("logs_old", "Old");
		}
	}

	private static String size(long b) {
		if (b < 1024) return b + " B";
		if (b < 1024 * 1024) return String.format(Locale.US, "%.1f KB", b / 1024f);
		return String.format(Locale.US, "%.1f MB", b / (1024f * 1024f));
	}
}
