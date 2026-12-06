package com.star4droid.star2d.ui.export;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.Helpers.ExportPermissions;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Picks the extra Android permissions of the exported game. A search field on top, the list with check boxes in the
 * middle (it scrolls), Cancel and Save always visible at the bottom. Chosen permissions come first the next time,
 * and they are saved in the project (permissions.txt) so the user picks them once.
 */
public class PermissionsDialog {

	public interface Done {
		void saved(List<String> perms);
	}

	public static void show(final Context c, final String project, final Done done) {
		Tr.init(c);
		final List<String> saved = ExportPermissions.load(project);
		final LinkedHashSet<String> chosen = new LinkedHashSet<>(saved);
		// order: chosen last time, then the ones every game has, then the rest of the list
		final LinkedHashMap<String, String> all = new LinkedHashMap<>();
		Map<String, String> known = new LinkedHashMap<>();
		for (String[] p : ExportPermissions.ALL) known.put(p[0], p[1]);
		for (String p : saved) all.put(p, known.containsKey(p) ? known.get(p) : Tr.t("perm_custom", "Custom permission"));
		for (String p : ExportPermissions.BUILT_IN) all.put(p, known.get(p));
		for (Map.Entry<String, String> e : known.entrySet()) if (!all.containsKey(e.getKey())) all.put(e.getKey(), e.getValue());

		final AlertDialog dialog = new AlertDialog.Builder(c).create();
		LinearLayout root = Ui.column(c);
		root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 16)));

		// ---- header + search
		LinearLayout head = Ui.column(c);
		head.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 8));
		LinearLayout tr = Ui.row(c);
		tr.setGravity(Gravity.CENTER_VERTICAL);
		tr.addView(Ui.smallIcon(c, R.drawable.ic_s2_shield, Ui.ACCENT, 22));
		TextView title = Ui.title(c, Tr.t("perm_title", "Permissions"));
		title.setPadding(Ui.dp(c, 10), 0, 0, 0);
		tr.addView(title, Ui.weight(1));
		final TextView count = Ui.text(c, "", 12.5f, Ui.TEXT_3);
		tr.addView(count);
		head.addView(tr, Ui.matchWrap());
		TextView sub = Ui.text(c, Tr.t("perm_sub", "Extra permissions the exported game asks for. They are saved with the project."), 12.5f, Ui.TEXT_3);
		sub.setPadding(0, Ui.dp(c, 4), 0, Ui.dp(c, 10));
		head.addView(sub);
		LinearLayout searchBox = Ui.row(c);
		searchBox.setGravity(Gravity.CENTER_VERTICAL);
		searchBox.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 6), 0);
		searchBox.setBackground(Ui.rounded(0xFF121417, Ui.dp(c, 10), Ui.BORDER, Ui.dp(c, 1)));
		searchBox.addView(Ui.smallIcon(c, R.drawable.ic_s2_search, Ui.TEXT_3, 18));
		final EditText search = new EditText(c);
		search.setHint(Tr.t("perm_search", "Search, or type a full permission name"));
		search.setHintTextColor(Ui.TEXT_3);
		search.setTextColor(Ui.TEXT);
		search.setTextSize(14);
		search.setSingleLine(true);
		search.setBackground(null);
		search.setPadding(Ui.dp(c, 8), Ui.dp(c, 10), Ui.dp(c, 4), Ui.dp(c, 10));
		searchBox.addView(search, Ui.weight(1));
		head.addView(searchBox, Ui.matchWrap());
		root.addView(head, Ui.matchWrap());

		// ---- list
		final ScrollView scroll = new ScrollView(c);
		final LinearLayout list = Ui.column(c);
		list.setPadding(Ui.dp(c, 10), Ui.dp(c, 2), Ui.dp(c, 10), Ui.dp(c, 8));
		scroll.addView(list);
		root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

		final Runnable[] fill = new Runnable[1];
		final Runnable recount = () -> count.setText(String.format(Locale.ROOT, Tr.t("perm_count", "%d chosen"), chosen.size()));
		fill[0] = () -> {
			list.removeAllViews();
			String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
			int shown = 0;
			for (Map.Entry<String, String> e : all.entrySet()) {
				String name = e.getKey(), desc = e.getValue() == null ? "" : e.getValue();
				if (!q.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(q) && !desc.toLowerCase(Locale.ROOT).contains(q)) continue;
				list.addView(row(c, name, desc, chosen, recount));
				shown++;
			}
			// a full name that is not in the list can be added as it is
			String typed = search.getText().toString().trim();
			if (ExportPermissions.valid(typed) && !all.containsKey(typed)) {
				LinearLayout add = Ui.button(c, R.drawable.ic_s2_add, String.format(Tr.t("perm_add", "Add %s"), typed), false, v -> {
					all.put(typed, Tr.t("perm_custom", "Custom permission"));
					chosen.add(typed);
					search.setText("");
					recount.run();
				});
				LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 42));
				lp.topMargin = Ui.dp(c, 6);
				list.addView(add, lp);
			} else if (shown == 0) {
				TextView none = Ui.text(c, Tr.t("perm_none", "No permission matches. Type a full name like android.permission.CAMERA to add it."), 13, Ui.TEXT_3);
				none.setPadding(Ui.dp(c, 6), Ui.dp(c, 16), Ui.dp(c, 6), Ui.dp(c, 16));
				list.addView(none);
			}
		};
		search.addTextChangedListener(new TextWatcher() {
			public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
			public void onTextChanged(CharSequence s, int a, int b, int d) {}
			public void afterTextChanged(Editable s) { fill[0].run(); }
		});
		fill[0].run();
		recount.run();

		// ---- footer: always visible under the list
		LinearLayout footer = Ui.row(c);
		footer.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
		footer.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 12));
		footer.setBackgroundColor(Ui.SURFACE_2);
		LinearLayout cancel = Ui.button(c, 0, Tr.t("export_cancel", "Cancel"), false, v -> dialog.dismiss());
		LinearLayout ok = Ui.button(c, R.drawable.ic_s2_check, Tr.t("perm_save", "Save"), true, v -> {
			List<String> out = new ArrayList<>(chosen);
			ExportPermissions.save(project, out);
			dialog.dismiss();
			if (done != null) done.saved(out);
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
			int width = land ? Math.min(dm.widthPixels - Ui.dp(c, 48), Ui.dp(c, 560)) : dm.widthPixels - Ui.dp(c, 24);
			// a fixed height: the list scrolls inside it and the buttons stay at the bottom, keyboard open or not
			int height = Math.min(dm.heightPixels - Ui.dp(c, 40), Ui.dp(c, land ? 460 : 640));
			w.setLayout(width, height);
			w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
			ViewGroup.LayoutParams rp = root.getLayoutParams();
			if (rp != null) {
				rp.height = ViewGroup.LayoutParams.MATCH_PARENT;
				root.setLayoutParams(rp);
			}
		}
	}

	private static View row(Context c, String name, String desc, LinkedHashSet<String> chosen, Runnable recount) {
		final boolean locked = ExportPermissions.builtIn(name);
		LinearLayout row = Ui.row(c);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 8), Ui.dp(c, 6));
		row.setBackground(Ui.ripple(0, Ui.dp(c, 10)));
		final CheckBox box = new CheckBox(c);
		box.setChecked(locked || chosen.contains(name));
		box.setEnabled(!locked);
		box.setButtonTintList(android.content.res.ColorStateList.valueOf(locked ? Ui.TEXT_3 : Ui.ACCENT));
		row.addView(box);
		LinearLayout tx = Ui.column(c);
		tx.setPadding(Ui.dp(c, 4), 0, 0, 0);
		String shortName = name.startsWith("android.permission.") ? name.substring("android.permission.".length()) : name;
		TextView a = Ui.text(c, shortName, 14, locked ? Ui.TEXT_2 : Ui.TEXT);
		a.setTypeface(Typeface.DEFAULT_BOLD);
		TextView b = Ui.text(c, locked ? desc + "  " + Tr.t("perm_always", "(every game has it)") : desc, 12, Ui.TEXT_3);
		tx.addView(a);
		tx.addView(b);
		row.addView(tx, Ui.weight(1));
		if (!locked) {
			View.OnClickListener toggle = v -> {
				if (v != box) box.toggle();
				if (box.isChecked()) chosen.add(name);
				else chosen.remove(name);
				recount.run();
			};
			row.setOnClickListener(toggle);
			box.setOnClickListener(toggle);
		}
		return row;
	}
}
