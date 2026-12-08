package com.star4droid.star2d.ui.export;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;

import com.star4droid.star2d.Helpers.FileUtil;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Dialogs;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;
import com.star4droid.template.ads.AdsConfig;

import java.io.File;
import java.util.List;

/**
 * Ads of a project (ads.json): on / off, test mode, the AdMob app id and ad units, how often interstitials may show,
 * consent, children. Opened from the editor's Settings and from the export dialog. The list scrolls inside a fixed
 * height and the buttons stay at the bottom.
 */
public final class AdsSettingsDialog {
	private AdsSettingsDialog() {}

	public interface Done {
		void saved(AdsConfig cfg);
	}

	public static AdsConfig load(String project) {
		File f = new File(project, AdsConfig.FILE);
		return AdsConfig.parse(f.isFile() ? FileUtil.readFile(f.getAbsolutePath()) : "");
	}

	public static void save(String project, AdsConfig cfg) {
		FileUtil.writeFile(new File(project, AdsConfig.FILE).getAbsolutePath(), cfg.toJson());
	}

	/** One line for the export dialog. */
	public static String summary(AdsConfig cfg) {
		if (!cfg.enabled) return Tr.t("ads_off", "No ads");
		return cfg.testMode ? Tr.t("ads_on_test", "On: test ads (turn test mode off before publishing)")
				: Tr.t("ads_on_real", "On: real AdMob ads");
	}

	public static void show(final Context c, final String project, final Done done) {
		Tr.init(c);
		final AdsConfig cfg = load(project);
		final AlertDialog dialog = new AlertDialog.Builder(c).create();
		LinearLayout root = Ui.column(c);
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 16)));

		// ---- header
		LinearLayout head = Ui.column(c);
		head.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 6));
		LinearLayout tr = Ui.row(c);
		tr.setGravity(Gravity.CENTER_VERTICAL);
		tr.addView(Ui.smallIcon(c, R.drawable.ic_s2_market, Ui.ACCENT, 22));
		TextView title = Ui.title(c, Tr.t("ads_title", "Ads"));
		title.setPadding(Ui.dp(c, 10), 0, 0, 0);
		tr.addView(title, Ui.weight(1));
		head.addView(tr, Ui.matchWrap());
		TextView sub = Ui.text(c, Tr.t("ads_sub", "Show AdMob ads in this game. Blocks of the Ads category decide when; these settings are saved with the project."), 12.5f, Ui.TEXT_3);
		sub.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 4));
		head.addView(sub);
		root.addView(head, Ui.matchWrap());
		root.addView(Ui.divider(c));

		// ---- form (scrolls)
		final LinearLayout form = Ui.column(c);
		form.setPadding(Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 12));
		final SwitchCompat enabled = sw(c, form, Tr.t("ads_enable", "Show ads in this game"), null, cfg.enabled);
		final LinearLayout details = Ui.column(c);
		form.addView(details, Ui.matchWrap());

		final SwitchCompat test = sw(c, details, Tr.t("ads_test", "Test mode (Google's test ads)"),
				Tr.t("ads_test_hint", "Keep it on while you make the game: clicking your own real ads can close your AdMob account. The editor's preview always shows test ads."), cfg.testMode);

		label(c, details, Tr.t("ads_app_id", "AdMob app id"));
		final EditText appId = field(c, details, cfg.appId, "ca-app-pub-0000000000000000~0000000000");
		hint(c, details, Tr.t("ads_app_id_hint", "AdMob > Apps > your app > App settings. It has a ~ in the middle."));

		label(c, details, Tr.t("ads_units", "Ad units (leave empty the ones you do not use)"));
		final EditText banner = unit(c, details, Tr.t("ads_banner", "Banner"), cfg.banner);
		final EditText inter = unit(c, details, Tr.t("ads_interstitial", "Interstitial (full screen)"), cfg.interstitial);
		final EditText rewarded = unit(c, details, Tr.t("ads_rewarded", "Rewarded"), cfg.rewarded);
		final EditText rinter = unit(c, details, Tr.t("ads_rewarded_inter", "Rewarded interstitial"), cfg.rewardedInterstitial);
		final EditText appOpen = unit(c, details, Tr.t("ads_app_open", "App open"), cfg.appOpen);
		hint(c, details, Tr.t("ads_units_hint", "AdMob > Apps > your app > Ad units. An ad unit id has a / in the middle."));

		label(c, details, Tr.t("ads_interval", "Least seconds between two interstitials"));
		final EditText interval = field(c, details, String.valueOf(cfg.interstitialInterval), "60");
		interval.setInputType(InputType.TYPE_CLASS_NUMBER);
		final SwitchCompat openOnResume = sw(c, details, Tr.t("ads_open_resume", "App open ad when the player comes back to the game"), null, cfg.appOpenOnResume);
		final SwitchCompat consent = sw(c, details, Tr.t("ads_consent", "Ask for consent where the law needs it (Europe, UK)"),
				Tr.t("ads_consent_hint", "Google's consent form (UMP). Create the message once in AdMob > Privacy & messaging."), cfg.consent);
		final SwitchCompat kids = sw(c, details, Tr.t("ads_kids", "The game is made for children"),
				Tr.t("ads_kids_hint", "Only child-safe ads. Needed for games in Google Play's Families program."), cfg.childDirected);

		label(c, details, Tr.t("ads_rating", "Highest ad content rating"));
		final String[] ratings = {"", "G", "PG", "T", "MA"};
		final String[] ratingNames = {Tr.t("ads_rating_default", "AdMob's setting"), "G", "PG", "T", "MA"};
		final String[] rating = {cfg.maxRating};
		final TextView ratingView = Ui.text(c, ratingName(ratings, ratingNames, rating[0]), 14, Ui.TEXT);
		ratingView.setPadding(Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10));
		ratingView.setBackground(Ui.ripple(0xFF121417, Ui.dp(c, 8)));
		ratingView.setOnClickListener(v -> Dialogs.choose(c, Tr.t("ads_rating", "Highest ad content rating"), ratingNames, i -> {
			rating[0] = ratings[i];
			ratingView.setText(ratingNames[i]);
		}));
		details.addView(ratingView, Ui.matchWrap());

		TextView notes = Ui.text(c, Tr.t("ads_notes", "Before publishing: turn test mode off, then in Play Console answer \"Contains ads\" with Yes, and add app-ads.txt to your website (AdMob shows its line)."), 12.5f, Ui.TEXT_2);
		notes.setPadding(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 10));
		notes.setBackground(Ui.rounded(0xFF1C2330, Ui.dp(c, 10)));
		LinearLayout.LayoutParams np = Ui.matchWrap();
		np.topMargin = Ui.dp(c, 14);
		details.addView(notes, np);
		LinearLayout openAdmob = Ui.button(c, R.drawable.ic_s2_link, Tr.t("ads_open_admob", "Open AdMob"), false, v -> {
			try { c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://admob.google.com/"))); } catch (Throwable ignored) {}
		});
		LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 40));
		op.topMargin = Ui.dp(c, 10);
		details.addView(openAdmob, op);

		final TextView error = Ui.text(c, "", 12.5f, 0xFFFF8A80);
		error.setVisibility(View.GONE);
		error.setPadding(0, Ui.dp(c, 10), 0, 0);
		form.addView(error, Ui.matchWrap());

		Runnable paint = () -> {
			details.setAlpha(enabled.isChecked() ? 1f : 0.4f);
			setEnabledDeep(details, enabled.isChecked());
		};
		enabled.setOnCheckedChangeListener((b, on) -> paint.run());
		paint.run();

		ScrollView sv = new ScrollView(c);
		sv.addView(form);
		root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

		// ---- footer: always visible
		LinearLayout footer = Ui.row(c);
		footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		footer.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 12));
		footer.setBackgroundColor(Ui.SURFACE_2);
		LinearLayout cancel = Ui.button(c, 0, Tr.t("export_cancel", "Cancel"), false, v -> dialog.dismiss());
		LinearLayout ok = Ui.button(c, R.drawable.ic_s2_check, Tr.t("perm_save", "Save"), true, v -> {
			AdsConfig n = new AdsConfig();
			n.enabled = enabled.isChecked();
			n.testMode = test.isChecked();
			n.appId = appId.getText().toString().trim();
			n.banner = banner.getText().toString().trim();
			n.interstitial = inter.getText().toString().trim();
			n.rewarded = rewarded.getText().toString().trim();
			n.rewardedInterstitial = rinter.getText().toString().trim();
			n.appOpen = appOpen.getText().toString().trim();
			try { n.interstitialInterval = Math.max(0, Integer.parseInt(interval.getText().toString().trim())); } catch (Exception e) { n.interstitialInterval = 60; }
			n.appOpenOnResume = openOnResume.isChecked();
			n.consent = consent.isChecked();
			n.childDirected = kids.isChecked();
			n.maxRating = rating[0];
			List<String> problems = n.problems();
			if (!problems.isEmpty()) {
				error.setText(problemsText(problems));
				error.setVisibility(View.VISIBLE);
				sv.post(() -> sv.fullScroll(View.FOCUS_DOWN));
				return;
			}
			save(project, n);
			dialog.dismiss();
			if (done != null) done.saved(n);
		});
		LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 42));
		gp.setMarginStart(Ui.dp(c, 10));
		footer.addView(cancel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(c, 42)));
		footer.addView(ok, gp);
		root.addView(footer, Ui.matchWrap());

		dialog.setView(root);
		dialog.show();
		Window w = dialog.getWindow();
		if (w != null) {
			w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
			android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
			boolean land = Ui.isLandscape(c);
			int width = land ? Math.min(dm.widthPixels - Ui.dp(c, 48), Ui.dp(c, 600)) : dm.widthPixels - Ui.dp(c, 24);
			int height = Math.min(dm.heightPixels - Ui.dp(c, 40), Ui.dp(c, land ? 480 : 680));
			w.setLayout(width, height);
			w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
			ViewGroup.LayoutParams rp = root.getLayoutParams();
			if (rp != null) {
				rp.height = ViewGroup.LayoutParams.MATCH_PARENT;
				root.setLayoutParams(rp);
			}
		}
	}

	/** The problems of {@link AdsConfig#problems()} in words. */
	public static String problemsText(List<String> problems) {
		StringBuilder sb = new StringBuilder();
		for (String p : problems) {
			String t;
			switch (p) {
				case "appId": t = Tr.t("ads_err_app_id", "The app id is missing or wrong (ca-app-pub-…~…)."); break;
				case "testAppId": t = Tr.t("ads_err_test_app_id", "That is Google's test app id: put your own, or turn test mode on."); break;
				case "unit": t = Tr.t("ads_err_unit", "An ad unit id is wrong (ca-app-pub-…/…)."); break;
				case "testUnit": t = Tr.t("ads_err_test_unit", "An ad unit is one of Google's test units: put your own, or turn test mode on."); break;
				case "noUnits": t = Tr.t("ads_err_no_units", "Add at least one ad unit."); break;
				default: t = p;
			}
			if (sb.length() > 0) sb.append('\n');
			sb.append("• ").append(t);
		}
		return sb.toString();
	}

	private static String ratingName(String[] ratings, String[] names, String r) {
		for (int i = 0; i < ratings.length; i++) if (ratings[i].equalsIgnoreCase(r == null ? "" : r)) return names[i];
		return names[0];
	}

	private static void setEnabledDeep(View v, boolean on) {
		v.setEnabled(on);
		if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) setEnabledDeep(((ViewGroup) v).getChildAt(i), on);
	}

	private static SwitchCompat sw(Context c, LinearLayout parent, String text, String hint, boolean on) {
		SwitchCompat s = new SwitchCompat(c);
		s.setText(text);
		s.setTextColor(Ui.TEXT);
		s.setTextSize(14);
		s.setChecked(on);
		s.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 4));
		parent.addView(s, Ui.matchWrap());
		if (hint != null) hint(c, parent, hint);
		return s;
	}

	private static void label(Context c, LinearLayout parent, String text) {
		TextView t = Ui.text(c, text, 13, Ui.TEXT_2);
		t.setTypeface(Typeface.DEFAULT_BOLD);
		t.setPadding(0, Ui.dp(c, 14), 0, Ui.dp(c, 6));
		parent.addView(t, Ui.matchWrap());
	}

	private static void hint(Context c, LinearLayout parent, String text) {
		TextView t = Ui.text(c, text, 12, Ui.TEXT_3);
		t.setPadding(0, Ui.dp(c, 2), 0, Ui.dp(c, 4));
		parent.addView(t, Ui.matchWrap());
	}

	private static EditText field(Context c, LinearLayout parent, String value, String placeholder) {
		EditText e = Ui.input(c, value, placeholder);
		e.setSingleLine(true);
		e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
		parent.addView(e, Ui.matchWrap());
		return e;
	}

	private static EditText unit(Context c, LinearLayout parent, String name, String value) {
		TextView t = Ui.text(c, name, 12.5f, Ui.TEXT_2);
		t.setPadding(0, Ui.dp(c, 6), 0, Ui.dp(c, 4));
		parent.addView(t, Ui.matchWrap());
		return field(c, parent, value, "ca-app-pub-0000000000000000/0000000000");
	}
}
