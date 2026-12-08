package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Files panel > Import > From another project: the projects (with their picture), then the files and folders of the
 * chosen one. Round checks pick files and whole folders, also across folders; the list scrolls inside a fixed height
 * so the Import button stays visible. Copying runs on a background thread with a progress bar (the editor keeps
 * running smoothly); names that exist already get a number.
 */
public final class ImportFromProjectDialog {
	private final Activity a;
	private final File projectsDir, current, target;
	private final Runnable done;
	private final AlertDialog dialog;
	private final LinkedHashSet<File> picked = new LinkedHashSet<>();
	private final LinearLayout list, footer, progressBox;
	private final ScrollView scroll;
	private final TextView title, path, count;
	private final ImageView back;
	private final LinearLayout importBtn;
	private File browsing; // null = the list of projects
	private File browsingProject;
	private final Handler ui = new Handler(Looper.getMainLooper());
	private final ExecutorService thumbs = Executors.newSingleThreadExecutor();
	private final LruCache<String, Bitmap> cache = new LruCache<>(64);
	private volatile boolean stop;

	public static void show(Activity a, File currentProject, File targetDir, Runnable done) {
		new ImportFromProjectDialog(a, currentProject, targetDir, done).dialog.show();
	}

	private ImportFromProjectDialog(Activity a, File currentProject, File targetDir, Runnable done) {
		this.a = a;
		this.current = currentProject;
		this.target = targetDir;
		this.done = done;
		this.projectsDir = currentProject.getParentFile() != null ? currentProject.getParentFile() : new File(a.getFilesDir(), "projects");
		Tr.init(a);
		dialog = new AlertDialog.Builder(a).create();

		LinearLayout root = Ui.column(a);
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(a, 16)));

		// ---- header: back, title, where we are
		LinearLayout head = Ui.row(a);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.setPadding(Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 8));
		back = Ui.iconButton(a, R.drawable.fl_arrow_back, Tr.t("back", "Back"), v -> up());
		head.addView(back);
		LinearLayout ht = Ui.column(a);
		ht.setPadding(Ui.dp(a, 6), 0, 0, 0);
		title = Ui.title(a, Tr.t("imp_title", "Import from another project"));
		path = Ui.text(a, "", 12.5f, Ui.TEXT_3);
		path.setSingleLine(true);
		path.setEllipsize(TextUtils.TruncateAt.START);
		ht.addView(title);
		ht.addView(path);
		head.addView(ht, Ui.weight(1));
		root.addView(head, Ui.matchWrap());
		root.addView(Ui.divider(a));

		// ---- list (the only part that scrolls)
		list = Ui.column(a);
		list.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
		scroll = new ScrollView(a);
		scroll.addView(list);
		FrameLayout middle = new FrameLayout(a);
		middle.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		progressBox = Ui.column(a);
		progressBox.setGravity(Gravity.CENTER);
		progressBox.setPadding(Ui.dp(a, 24), 0, Ui.dp(a, 24), 0);
		progressBox.setVisibility(View.GONE);
		middle.addView(progressBox, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		root.addView(middle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

		// ---- footer: always visible
		footer = Ui.row(a);
		footer.setGravity(Gravity.CENTER_VERTICAL);
		footer.setPadding(Ui.dp(a, 14), Ui.dp(a, 10), Ui.dp(a, 14), Ui.dp(a, 12));
		footer.setBackgroundColor(Ui.SURFACE_2);
		count = Ui.text(a, "", 13, Ui.TEXT_2);
		count.setOnClickListener(v -> { if (!picked.isEmpty()) { picked.clear(); render(); } });
		footer.addView(count, Ui.weight(1));
		LinearLayout cancel = Ui.button(a, 0, Tr.t("export_cancel", "Cancel"), false, v -> { stop = true; dialog.dismiss(); });
		importBtn = Ui.button(a, R.drawable.flm_arrow_import, Tr.t("import", "Import"), true, v -> startCopy());
		footer.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 42)));
		LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(a, 42));
		ip.setMarginStart(Ui.dp(a, 10));
		footer.addView(importBtn, ip);
		root.addView(footer, Ui.matchWrap());

		dialog.setView(root);
		dialog.setOnShowListener(x -> {
			Window w = dialog.getWindow();
			if (w == null) return;
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
			android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
			boolean land = Ui.isLandscape(a);
			int width = land ? Math.min(dm.widthPixels - Ui.dp(a, 48), Ui.dp(a, 620)) : dm.widthPixels - Ui.dp(a, 24);
			int height = Math.min(dm.heightPixels - Ui.dp(a, 40), Ui.dp(a, land ? 480 : 660));
			w.setLayout(width, height);
			ViewGroup.LayoutParams rp = root.getLayoutParams();
			if (rp != null) { rp.height = ViewGroup.LayoutParams.MATCH_PARENT; root.setLayoutParams(rp); }
		});
		dialog.setOnDismissListener(x -> { stop = true; thumbs.shutdownNow(); });
		// Back goes up a folder first
		dialog.setOnKeyListener((d, key, ev) -> {
			if (key == android.view.KeyEvent.KEYCODE_BACK && ev.getAction() == android.view.KeyEvent.ACTION_UP && browsing != null && progressBox.getVisibility() != View.VISIBLE) {
				up();
				return true;
			}
			return false;
		});
		render();
	}

	// ---------------------------------------------------------------- browsing

	private void up() {
		if (browsing == null) { dialog.dismiss(); return; }
		browsing = browsing.equals(browsingProject) ? null : browsing.getParentFile();
		if (browsing == null) browsingProject = null;
		render();
		scroll.scrollTo(0, 0);
	}

	private void open(File dir) {
		browsing = dir;
		render();
		scroll.scrollTo(0, 0);
	}

	private void render() {
		list.removeAllViews();
		back.setImageResource(browsing == null ? R.drawable.ic_s2_close : R.drawable.fl_arrow_back);
		if (browsing == null) {
			path.setText(Tr.t("imp_choose_project", "Choose a project"));
			File[] ps = projectsDir.listFiles(f -> f.isDirectory() && !f.getName().startsWith(".") && !f.equals(current));
			ArrayList<File> all = ps == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(ps));
			all.sort((x, y) -> Long.compare(y.lastModified(), x.lastModified()));
			if (all.isEmpty()) empty(Tr.t("imp_no_projects", "There is no other project yet."));
			for (File p : all) list.addView(projectRow(p), Ui.matchWrap());
		} else {
			String rel = browsing.getAbsolutePath().substring(browsingProject.getParentFile().getAbsolutePath().length() + 1);
			path.setText(rel.replace('/', ' ').replace("  ", " ").isEmpty() ? browsingProject.getName() : rel.replace("/", "  /  "));
			File[] fs = browsing.listFiles(f -> !f.getName().startsWith(".") && !(f.isDirectory() && browsing.equals(browsingProject) && (f.getName().equals("dex") || f.getName().equals("build") || f.getName().equals("log"))));
			ArrayList<File> all = fs == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(fs));
			all.sort((x, y) -> x.isDirectory() != y.isDirectory() ? (x.isDirectory() ? -1 : 1) : x.getName().compareToIgnoreCase(y.getName()));
			if (all.isEmpty()) empty(Tr.t("ui_empty_folder_short", "This folder is empty."));
			for (File f : all) list.addView(fileRow(f), Ui.matchWrap());
		}
		paintFooter();
	}

	private void empty(String text) {
		TextView t = Ui.text(a, text, 14, Ui.TEXT_3);
		t.setGravity(Gravity.CENTER);
		t.setPadding(0, Ui.dp(a, 40), 0, Ui.dp(a, 40));
		list.addView(t, Ui.matchWrap());
	}

	private View projectRow(File p) {
		LinearLayout r = row();
		FrameLayout pic = new FrameLayout(a);
		pic.setBackground(Ui.rounded(0xFF2A2F37, Ui.dp(a, 10)));
		pic.setClipToOutline(true);
		ImageView iv = new ImageView(a);
		iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
		File prev = com.star4droid.star2d.Helpers.ProjectPreview.file(p);
		if (prev.isFile()) {
			iv.setImageResource(0);
			loadThumb(prev, iv, Ui.dp(a, 56));
			pic.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		} else {
			ImageView ic = Ui.smallIcon(a, R.drawable.ic_s2_folder_open, 0xFF64B5F6, 24);
			pic.addView(ic, new FrameLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24), Gravity.CENTER));
		}
		r.addView(pic, new LinearLayout.LayoutParams(Ui.dp(a, 56), Ui.dp(a, 42)));
		r.addView(texts(p.getName(), new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(new Date(p.lastModified()))), Ui.weight(1));
		ImageView chev = Ui.smallIcon(a, R.drawable.ic_s2_chevron_right, Ui.TEXT_3, 20);
		r.addView(chev);
		r.setOnClickListener(v -> { browsingProject = p; open(p); });
		return r;
	}

	private View fileRow(final File f) {
		LinearLayout r = row();
		FrameLayout ic = new FrameLayout(a);
		ic.setBackground(Ui.rounded(0xFF22262C, Ui.dp(a, 10)));
		ic.setClipToOutline(true);
		boolean image = !f.isDirectory() && FilePickerDialog.isImage(f.getName().toLowerCase(Locale.ROOT));
		if (image) {
			ImageView iv = new ImageView(a);
			iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
			loadThumb(f, iv, Ui.dp(a, 42));
			ic.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
		} else {
			ic.addView(Ui.smallIcon(a, com.star4droid.star2d.ui.panels.FilesPanel.iconOf(f), com.star4droid.star2d.ui.panels.FilesPanel.colorOf(f), 22),
					new FrameLayout.LayoutParams(Ui.dp(a, 22), Ui.dp(a, 22), Gravity.CENTER));
		}
		r.addView(ic, new LinearLayout.LayoutParams(Ui.dp(a, 42), Ui.dp(a, 42)));
		String sub;
		if (f.isDirectory()) {
			String[] n = f.list();
			sub = String.format(Locale.ROOT, Tr.t("imp_items", "%d items"), n == null ? 0 : n.length);
		} else sub = size(f.length());
		r.addView(texts(f.getName(), sub), Ui.weight(1));

		// the round check: picks the file or the whole folder
		final boolean implied = coveredByPickedFolder(f);
		final ImageView check = new ImageView(a);
		check.setPadding(Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8), Ui.dp(a, 8));
		paintCheck(check, picked.contains(f) || implied, implied);
		check.setBackground(Ui.ripple(0, Ui.dp(a, 20)));
		check.setOnClickListener(v -> toggle(f, check));
		r.addView(check, new LinearLayout.LayoutParams(Ui.dp(a, 44), Ui.dp(a, 44)));
		r.setOnClickListener(v -> {
			if (f.isDirectory()) open(f);
			else toggle(f, check);
		});
		return r;
	}

	private void toggle(File f, ImageView check) {
		if (coveredByPickedFolder(f)) { Ui.toast(a, Tr.t("imp_in_folder", "Its folder is picked already")); return; }
		if (!picked.remove(f)) {
			picked.add(f);
			// a picked folder covers what was picked inside it
			if (f.isDirectory()) picked.removeIf(o -> !o.equals(f) && o.getAbsolutePath().startsWith(f.getAbsolutePath() + "/"));
		}
		paintCheck(check, picked.contains(f), false);
		check.animate().cancel();
		check.setScaleX(0.8f);
		check.setScaleY(0.8f);
		check.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
		paintFooter();
	}

	private boolean coveredByPickedFolder(File f) {
		String p = f.getAbsolutePath();
		for (File o : picked) if (o.isDirectory() && p.startsWith(o.getAbsolutePath() + "/")) return true;
		return false;
	}

	private void paintCheck(ImageView v, boolean on, boolean implied) {
		v.setImageResource(on ? R.drawable.flm_checkmark_circle_filled : R.drawable.flm_circle);
		v.setImageTintList(ColorStateList.valueOf(on ? Ui.ACCENT : Ui.TEXT_3));
		v.setAlpha(implied ? 0.5f : 1f);
	}

	private void paintFooter() {
		int n = picked.size();
		count.setText(n == 0 ? Tr.t("imp_pick_hint", "Pick files or folders") : String.format(Locale.ROOT, Tr.t("imp_n_picked", "%d picked (tap to clear)"), n));
		importBtn.setEnabled(n > 0);
		importBtn.setAlpha(n > 0 ? 1f : 0.45f);
	}

	private LinearLayout row() {
		LinearLayout r = Ui.row(a);
		r.setGravity(Gravity.CENTER_VERTICAL);
		r.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 4), Ui.dp(a, 6));
		r.setMinimumHeight(Ui.dp(a, 58));
		r.setBackground(Ui.ripple(0, Ui.dp(a, 10)));
		return r;
	}

	private View texts(String name, String sub) {
		LinearLayout t = Ui.column(a);
		t.setPadding(Ui.dp(a, 12), 0, Ui.dp(a, 6), 0);
		TextView n = Ui.text(a, name, 14.5f, Ui.TEXT);
		n.setTypeface(Typeface.DEFAULT_BOLD);
		n.setSingleLine(true);
		n.setEllipsize(TextUtils.TruncateAt.MIDDLE);
		TextView s = Ui.text(a, sub, 12, Ui.TEXT_3);
		s.setSingleLine(true);
		t.addView(n);
		t.addView(s);
		return t;
	}

	private void loadThumb(final File f, final ImageView iv, final int px) {
		final String key = f.getAbsolutePath() + ":" + f.lastModified();
		Bitmap b = cache.get(key);
		if (b != null) { iv.setImageBitmap(b); return; }
		iv.setTag(key);
		try {
			thumbs.execute(() -> {
				try {
					BitmapFactory.Options o = new BitmapFactory.Options();
					o.inJustDecodeBounds = true;
					BitmapFactory.decodeFile(f.getAbsolutePath(), o);
					int s = 1;
					while (o.outWidth / (s * 2) >= px && o.outHeight / (s * 2) >= px) s *= 2;
					o = new BitmapFactory.Options();
					o.inSampleSize = s;
					final Bitmap bm = BitmapFactory.decodeFile(f.getAbsolutePath(), o);
					if (bm == null) return;
					cache.put(key, bm);
					ui.post(() -> { if (key.equals(iv.getTag())) iv.setImageBitmap(bm); });
				} catch (Throwable ignored) {
				}
			});
		} catch (Throwable ignored) {
		}
	}

	// ---------------------------------------------------------------- copying

	private void startCopy() {
		if (picked.isEmpty()) return;
		final ArrayList<File> items = new ArrayList<>(picked);
		scroll.setVisibility(View.INVISIBLE);
		progressBox.removeAllViews();
		progressBox.setVisibility(View.VISIBLE);
		back.setEnabled(false);
		back.setAlpha(0.4f);
		importBtn.setVisibility(View.GONE);
		final TextView head = Ui.title(a, Tr.t("imp_copying", "Importing..."));
		head.setGravity(Gravity.CENTER);
		final ProgressBar bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
		bar.setMax(1000);
		bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
		bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF2A2F37));
		final TextView info = Ui.text(a, "", 12.5f, Ui.TEXT_3);
		info.setGravity(Gravity.CENTER);
		info.setSingleLine(true);
		info.setEllipsize(TextUtils.TruncateAt.MIDDLE);
		progressBox.addView(head, Ui.matchWrap());
		LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(a, 8));
		bp.topMargin = Ui.dp(a, 16);
		progressBox.addView(bar, bp);
		LinearLayout.LayoutParams tp = Ui.matchWrap();
		tp.topMargin = Ui.dp(a, 10);
		progressBox.addView(info, tp);
		count.setText("");

		new Thread(() -> {
			android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND); // the editor keeps its frame rate
			long total = 0;
			int files = 0;
			for (File f : items) { long[] s = measure(f); total += s[0]; files += (int) s[1]; }
			final long totalBytes = Math.max(1, total);
			final int totalFiles = files;
			final long[] doneBytes = {0};
			final int[] doneFiles = {0};
			final long[] lastPost = {0};
			String error = null;
			byte[] buf = new byte[64 * 1024];
			try {
				for (File f : items) {
					if (stop) break;
					File dest = free(new File(target, f.getName()));
					copy(f, dest, buf, (name, n, fileDone) -> {
						doneBytes[0] += n;
						if (fileDone) doneFiles[0]++;
						long now = System.currentTimeMillis();
						if (now - lastPost[0] > 80 || fileDone && doneFiles[0] == totalFiles) {
							lastPost[0] = now;
							final int p = (int) (1000 * doneBytes[0] / totalBytes);
							final String line = String.format(Locale.ROOT, "%d / %d   %s", doneFiles[0], totalFiles, name);
							ui.post(() -> { bar.setProgress(p); info.setText(line); });
						}
					});
				}
			} catch (Throwable t) {
				error = String.valueOf(t.getMessage() == null ? t : t.getMessage());
			}
			final String err = error;
			final int copied = doneFiles[0];
			ui.post(() -> {
				if (!dialog.isShowing()) { if (done != null) done.run(); return; }
				if (err != null) {
					head.setText(Tr.t("imp_failed", "The import stopped"));
					info.setSingleLine(false);
					info.setText(err);
					if (done != null) done.run();
					return;
				}
				bar.setProgress(1000);
				Ui.toast(a, String.format(Locale.ROOT, Tr.t("imp_done", "%d file(s) imported"), copied));
				dialog.dismiss();
				if (done != null) done.run();
			});
		}, "import-from-project").start();
	}

	private interface Progress {
		void on(String name, long bytes, boolean fileDone);
	}

	private void copy(File from, File to, byte[] buf, Progress p) throws Exception {
		if (stop) return;
		if (from.isDirectory()) {
			if (!to.mkdirs() && !to.isDirectory()) throw new java.io.IOException("cannot create " + to.getName());
			File[] kids = from.listFiles();
			if (kids != null) for (File k : kids) copy(k, new File(to, k.getName()), buf, p);
			return;
		}
		try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
			int r;
			while ((r = in.read(buf)) > 0) {
				if (stop) break;
				out.write(buf, 0, r);
				p.on(from.getName(), r, false);
			}
		}
		to.setLastModified(from.lastModified());
		p.on(from.getName(), 0, true);
	}

	/** {bytes, files} of a file or folder. */
	private static long[] measure(File f) {
		if (!f.isDirectory()) return new long[]{f.length(), 1};
		long b = 0, n = 0;
		File[] kids = f.listFiles();
		if (kids != null) for (File k : kids) { long[] s = measure(k); b += s[0]; n += s[1]; }
		return new long[]{b, n};
	}

	/** name, name 2, name 3... (before the extension for files). */
	private static File free(File f) {
		if (!f.exists()) return f;
		String n = f.getName();
		int dot = f.isDirectory() ? -1 : n.lastIndexOf('.');
		String base = dot > 0 ? n.substring(0, dot) : n, ext = dot > 0 ? n.substring(dot) : "";
		for (int i = 2; ; i++) {
			File c = new File(f.getParentFile(), base + " " + i + ext);
			if (!c.exists()) return c;
		}
	}

	private static String size(long b) {
		if (b < 1024) return b + " B";
		if (b < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", b / 1024f);
		return String.format(Locale.ROOT, "%.1f MB", b / (1024f * 1024f));
	}
}
