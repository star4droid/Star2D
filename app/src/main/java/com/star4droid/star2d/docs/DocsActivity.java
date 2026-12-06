package com.star4droid.star2d.docs;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

/**
 * The Star3D documentation inside the engine. The site is a git clone of github.com/star4droid/Star3D-Docs in the
 * app's folder (see {@link DocsRepo}), shown offline in a WebView. The refresh button checks GitHub for a newer version
 * and downloads it. Extra "page": a route of the site to open, such as "blocks" or "ref-events".
 */
public class DocsActivity extends Activity {
	private static final int BAR = 0xFF1B1E23;

	private WebView web;
	private LinearLayout setup, banner;
	private TextView setupTitle, setupText, status, bannerText;
	private ProgressBar progress;
	private View downloadBtn;
	private ImageView refreshBtn;
	private boolean busy;

	public static void open(Context c, String page) {
		Intent i = new Intent(c, DocsActivity.class);
		if (page != null) i.putExtra("page", page);
		if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		c.startActivity(i);
	}

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		Tr.init(this);
		LinearLayout root = Ui.column(this);
		root.setBackgroundColor(Ui.BG);
		root.addView(topBar(), Ui.matchWrap());
		banner = updateBanner();
		root.addView(banner, Ui.matchWrap());
		FrameLayout body = new FrameLayout(this);
		web = makeWeb();
		body.addView(web, new FrameLayout.LayoutParams(-1, -1));
		setup = setupCard();
		body.addView(setup, new FrameLayout.LayoutParams(-1, -1));
		root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
		setContentView(root);
		Ui.insets(this, BAR);
		if (DocsRepo.installed(this)) {
			show(getIntent().getStringExtra("page"));
			check(false);
		} else {
			showSetup(null);
		}
	}

	// ------------------------------------------------------------------ views

	private View topBar() {
		LinearLayout bar = Ui.row(this);
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setBackgroundColor(BAR);
		bar.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
		bar.addView(Ui.iconButton(this, R.drawable.ic_s2_arrow_back, Tr.t("back", "Back"), v -> onBackPressed()));
		ImageView book = Ui.smallIcon(this, R.drawable.ic_s2_book, 0xFF64B5F6, 22);
		LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22));
		bl.setMarginStart(Ui.dp(this, 4));
		bar.addView(book, bl);
		TextView t = Ui.title(this, Tr.t("docs_title", "Documentation"));
		t.setPadding(Ui.dp(this, 10), 0, 0, 0);
		t.setSingleLine(true);
		bar.addView(t, Ui.weight(1));
		bar.addView(Ui.iconButton(this, R.drawable.ic_s2_home, Tr.t("docs_home", "Docs home"), v -> {
			if (DocsRepo.installed(this)) show(null);
		}));
		refreshBtn = Ui.iconButton(this, R.drawable.ic_s2_refresh, Tr.t("docs_check", "Check for updates"), v -> check(true));
		bar.addView(refreshBtn);
		return bar;
	}

	private LinearLayout updateBanner() {
		LinearLayout b = Ui.row(this);
		b.setGravity(Gravity.CENTER_VERTICAL);
		b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
		b.setBackgroundColor(0xFF15324D);
		b.addView(Ui.smallIcon(this, R.drawable.ic_s2_download, 0xFF90CAF9, 20));
		bannerText = Ui.text(this, Tr.t("docs_update_ready", "A newer version of the documentation is available."), 13, Ui.TEXT);
		bannerText.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 8), 0);
		b.addView(bannerText, Ui.weight(1));
		LinearLayout go = Ui.button(this, 0, Tr.t("docs_update", "Update"), true, v -> download());
		b.addView(go, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36)));
		b.addView(Ui.iconButton(this, R.drawable.ic_s2_close, Tr.t("close", "Close"), v -> b.setVisibility(View.GONE)));
		b.setVisibility(View.GONE);
		return b;
	}

	private LinearLayout setupCard() {
		LinearLayout wrap = Ui.column(this);
		wrap.setGravity(Gravity.CENTER);
		wrap.setBackgroundColor(Ui.BG);
		wrap.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
		LinearLayout card = Ui.column(this);
		card.setGravity(Gravity.CENTER_HORIZONTAL);
		card.setPadding(Ui.dp(this, 22), Ui.dp(this, 24), Ui.dp(this, 22), Ui.dp(this, 20));
		card.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(this, 18), Ui.BORDER, Ui.dp(this, 1)));
		FrameLayout circle = new FrameLayout(this);
		circle.setBackground(Ui.rounded(0x2264B5F6, Ui.dp(this, 36)));
		ImageView ic = Ui.smallIcon(this, R.drawable.ic_s2_book, 0xFF64B5F6, 36);
		circle.addView(ic, new FrameLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36), Gravity.CENTER));
		card.addView(circle, new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 72)));
		setupTitle = Ui.title(this, Tr.t("docs_setup_title", "Star3D documentation"));
		setupTitle.setGravity(Gravity.CENTER);
		setupTitle.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 6));
		card.addView(setupTitle);
		setupText = Ui.text(this, Tr.t("docs_setup_text", "Guides for the whole editor and the full API reference, with pictures and interactive examples. Download it once (about 10 MB) and read it offline; the refresh button gets new versions."), 13.5f, Ui.TEXT_2);
		setupText.setGravity(Gravity.CENTER);
		setupText.setLineSpacing(0, 1.15f);
		card.addView(setupText);
		downloadBtn = Ui.button(this, R.drawable.ic_s2_download, Tr.t("docs_download", "Download the documentation"), true, v -> download());
		LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
		dl.topMargin = Ui.dp(this, 18);
		card.addView(downloadBtn, dl);
		progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
		progress.setMax(100);
		progress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
		progress.setVisibility(View.GONE);
		LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, Ui.dp(this, 8));
		pl.topMargin = Ui.dp(this, 18);
		card.addView(progress, pl);
		status = Ui.text(this, "", 12.5f, Ui.TEXT_3);
		status.setGravity(Gravity.CENTER);
		status.setPadding(0, Ui.dp(this, 8), 0, 0);
		card.addView(status);
		LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Math.min(Ui.dp(this, 460), getResources().getDisplayMetrics().widthPixels - Ui.dp(this, 32)), ViewGroup.LayoutParams.WRAP_CONTENT);
		wrap.addView(card, cl);
		return wrap;
	}

	@SuppressLint("SetJavaScriptEnabled")
	private WebView makeWeb() {
		WebView w = new WebView(this);
		w.setBackgroundColor(Ui.BG);
		WebSettings s = w.getSettings();
		s.setJavaScriptEnabled(true);
		s.setDomStorageEnabled(true);
		s.setAllowFileAccess(true);
		s.setAllowContentAccess(false);
		s.setBuiltInZoomControls(false);
		s.setTextZoom(100);
		w.setWebViewClient(new WebViewClient() {
			@Override
			public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
				Uri u = req.getUrl();
				if ("file".equals(u.getScheme())) return false;
				// other sites open in the browser
				try {
					startActivity(new Intent(Intent.ACTION_VIEW, u));
				} catch (Throwable ignored) {
				}
				return true;
			}

			@Override
			public void onPageStarted(WebView view, String url, Bitmap favicon) {
				view.setAlpha(0.6f);
			}

			@Override
			public void onPageFinished(WebView view, String url) {
				view.animate().alpha(1f).setDuration(180).start();
			}
		});
		return w;
	}

	// ------------------------------------------------------------------ actions

	private void show(String page) {
		setup.setVisibility(View.GONE);
		String url = Uri.fromFile(DocsRepo.index(this)).toString() + (page == null || page.isEmpty() ? "#/home" : "#/" + page);
		web.loadUrl(url);
	}

	private void showSetup(String message) {
		setup.setVisibility(View.VISIBLE);
		setup.setAlpha(0f);
		setup.animate().alpha(1f).setDuration(200).start();
		if (message != null) status.setText(message);
	}

	/** Asks GitHub if there is a newer version. loud: the user pressed the button (tell the result). */
	private void check(boolean loud) {
		if (busy) return;
		if (!DocsRepo.installed(this)) {
			download();
			return;
		}
		if (loud) spin(true);
		new Thread(() -> {
			boolean newer = false;
			String err = null;
			try {
				newer = DocsRepo.updateAvailable(this);
			} catch (Throwable t) {
				err = t.getMessage();
			}
			final boolean n = newer;
			final String e = err;
			runOnUiThread(() -> {
				if (isFinishing()) return;
				spin(false);
				if (n) {
					banner.setVisibility(View.VISIBLE);
					banner.setAlpha(0f);
					banner.animate().alpha(1f).setDuration(200).start();
				} else if (loud) {
					Toast.makeText(this, e != null ? Tr.t("docs_offline", "Could not reach GitHub. Check the internet and try again.")
							: Tr.t("docs_newest", "You have the newest documentation."), Toast.LENGTH_SHORT).show();
				}
			});
		}).start();
	}

	private void download() {
		if (busy) return;
		busy = true;
		final boolean first = !DocsRepo.installed(this);
		banner.setVisibility(View.GONE);
		if (first) {
			showSetup(Tr.t("docs_connecting", "Connecting to GitHub..."));
			downloadBtn.setVisibility(View.GONE);
			progress.setVisibility(View.VISIBLE);
			progress.setIndeterminate(true);
		} else {
			spin(true);
			Toast.makeText(this, Tr.t("docs_updating", "Updating the documentation..."), Toast.LENGTH_SHORT).show();
		}
		new Thread(() -> {
			String err = null;
			try {
				DocsRepo.download(this, (task, pct) -> runOnUiThread(() -> {
					if (!first) return;
					status.setText(task);
					progress.setIndeterminate(pct < 0);
					if (pct >= 0) progress.setProgress(pct);
				}));
			} catch (Throwable t) {
				err = t.getMessage() == null ? t.toString() : t.getMessage();
			}
			final String e = err;
			runOnUiThread(() -> {
				busy = false;
				spin(false);
				if (isFinishing()) return;
				if (e == null) {
					if (!first) Toast.makeText(this, Tr.t("docs_updated", "Documentation updated."), Toast.LENGTH_SHORT).show();
					show(first ? getIntent().getStringExtra("page") : currentRoute());
				} else if (first) {
					progress.setVisibility(View.GONE);
					downloadBtn.setVisibility(View.VISIBLE);
					status.setText(Tr.t("docs_failed", "Download failed. Check the internet and try again.") + "\n" + e);
				} else {
					Toast.makeText(this, Tr.t("docs_failed", "Download failed. Check the internet and try again."), Toast.LENGTH_LONG).show();
				}
			});
		}).start();
	}

	/** The page open now ("blocks/anchor"), to stay on it after an update. */
	private String currentRoute() {
		String u = web.getUrl();
		if (u == null) return null;
		int i = u.indexOf("#/");
		return i < 0 ? null : u.substring(i + 2);
	}

	private void spin(boolean on) {
		if (refreshBtn == null) return;
		refreshBtn.animate().cancel();
		if (on) {
			refreshBtn.animate().rotationBy(360f * 40).setDuration(40_000).setInterpolator(new android.view.animation.LinearInterpolator()).start();
		} else {
			refreshBtn.animate().rotation(0).setDuration(200).start();
		}
	}

	@Override
	public void onBackPressed() {
		if (web != null && setup.getVisibility() != View.VISIBLE && web.canGoBack()) web.goBack();
		else super.onBackPressed();
	}

	@Override
	protected void onDestroy() {
		if (web != null) web.destroy();
		super.onDestroy();
	}
}
