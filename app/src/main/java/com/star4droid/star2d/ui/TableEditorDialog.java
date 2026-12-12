package com.star4droid.star2d.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.git.ui.FullPage;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Grid editor of a data table (data/NAME.csv, read in the game with the table blocks): the first line holds the column
 * names, the first column the name of each row. Tap a cell to change it; the file is saved after every change.
 */
public final class TableEditorDialog {
	/** Above this many cells the plain text editor is used instead (too many views for a phone). */
	public static final int MAX_CELLS = 4000;

	private final Activity a;
	private final File file;
	private final Runnable onChange;
	private final ArrayList<String> notes = new ArrayList<String>();
	/** rows.get(0) = the column names. Every row has the same number of cells. */
	private final ArrayList<ArrayList<String>> rows = new ArrayList<ArrayList<String>>();
	private LinearLayout grid;
	private TextView status;
	private FullPage page;

	private TableEditorDialog(Activity a, File file, Runnable onChange) {
		this.a = a;
		this.file = file;
		this.onChange = onChange;
	}

	/** True when the file is a table this editor can show (a .csv that is not too big). */
	public static boolean canOpen(File f) {
		if (f == null || !f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".csv") || f.length() > 300000) return false;
		try {
			ArrayList<ArrayList<String>> r = new ArrayList<ArrayList<String>>();
			parse(read(f), r, new ArrayList<String>());
			return r.isEmpty() || r.size() * r.get(0).size() <= MAX_CELLS;
		} catch (Exception e) {
			return false;
		}
	}

	public static void show(Activity a, File file, Runnable onChange) {
		TableEditorDialog d = new TableEditorDialog(a, file, onChange);
		try {
			parse(read(file), d.rows, d.notes);
		} catch (Exception e) {
			Ui.toast(a, e.toString());
			return;
		}
		if (d.rows.isEmpty()) {
			ArrayList<String> head = new ArrayList<String>();
			head.add("id");
			head.add("value");
			d.rows.add(head);
		}
		d.build();
	}

	/** A new table file with a starting shape. Returns false when it could not be written. */
	public static boolean create(File f) {
		return create(f, true);
	}

	/** sample: a small units table to start from; otherwise only the two first column names. */
	public static boolean create(File f, boolean sample) {
		try {
			File p = f.getParentFile();
			if (p != null) p.mkdirs();
			try (OutputStream o = new FileOutputStream(f)) {
				o.write((sample ? "id,hp,speed,cost\nsoldier,100,3,50\ntank,560,6.6,800\n" : "id,value\n").getBytes(StandardCharsets.UTF_8));
			}
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	// ------------------------------------------------------------------ file

	private static String read(File f) throws Exception {
		try (InputStream in = new FileInputStream(f)) {
			byte[] b = new byte[(int) f.length()];
			int n = 0;
			while (n < b.length) {
				int r = in.read(b, n, b.length - n);
				if (r <= 0) break;
				n += r;
			}
			String s = new String(b, 0, n, StandardCharsets.UTF_8);
			return s.startsWith("﻿") ? s.substring(1) : s;
		}
	}

	/** Same rules as the game's reader: commas, optional "quotes" (a doubled quote inside is one quote), # lines are notes. */
	static void parse(String csv, ArrayList<ArrayList<String>> out, ArrayList<String> notes) {
		ArrayList<String> cells = new ArrayList<String>();
		StringBuilder cur = new StringBuilder();
		boolean quoted = false, lineStart = true;
		int n = csv.length();
		for (int i = 0; i <= n; i++) {
			char ch = i < n ? csv.charAt(i) : '\n';
			if (quoted) {
				if (i >= n) quoted = false;
				else if (ch == '"') {
					if (i + 1 < n && csv.charAt(i + 1) == '"') {
						cur.append('"');
						i++;
					} else quoted = false;
					continue;
				} else {
					cur.append(ch);
					continue;
				}
			}
			if (lineStart && ch == '#') {
				int e = csv.indexOf('\n', i);
				if (e < 0) e = n;
				notes.add(csv.substring(i, e).replace("\r", ""));
				i = e;
				continue;
			}
			lineStart = false;
			if (ch == '"' && cur.toString().trim().isEmpty()) {
				quoted = true;
				cur.setLength(0);
			} else if (ch == ',') {
				cells.add(cur.toString().trim());
				cur.setLength(0);
			} else if (ch == '\n') {
				cells.add(cur.toString().trim());
				cur.setLength(0);
				boolean any = false;
				for (String c : cells) if (!c.isEmpty()) any = true;
				if (any) out.add(cells);
				cells = new ArrayList<String>();
				lineStart = true;
			} else if (ch != '\r') cur.append(ch);
		}
		int cols = 0;
		for (ArrayList<String> r : out) cols = Math.max(cols, r.size());
		for (ArrayList<String> r : out) while (r.size() < cols) r.add("");
	}

	private static String cell(String s) {
		if (s == null) return "";
		if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.startsWith("#") || !s.equals(s.trim())) return "\"" + s.replace("\"", "\"\"") + "\"";
		return s;
	}

	private String text() {
		StringBuilder sb = new StringBuilder();
		for (String note : notes) sb.append(note).append('\n');
		for (ArrayList<String> r : rows) {
			for (int i = 0; i < r.size(); i++) {
				if (i > 0) sb.append(',');
				sb.append(cell(r.get(i)));
			}
			sb.append('\n');
		}
		return sb.toString();
	}

	private void save() {
		try (OutputStream o = new FileOutputStream(file)) {
			o.write(text().getBytes(StandardCharsets.UTF_8));
			if (status != null) status.setText(summary());
		} catch (Exception e) {
			Ui.toast(a, e.toString());
		}
	}

	private String summary() {
		String warn = problems();
		return (rows.size() - 1) + " " + Tr.t("tbl_rows", "rows") + " · " + rows.get(0).size() + " " + Tr.t("tbl_columns", "columns") + " · " + Tr.t("tbl_saved", "saved")
				+ (warn.isEmpty() ? "" : "\n" + warn);
	}

	/** Mistakes the game would trip on: two rows or two columns with one name, a row without a name. */
	private String problems() {
		java.util.HashSet<String> seen = new java.util.HashSet<String>();
		for (int r = 1; r < rows.size(); r++) {
			String n = rows.get(r).get(0);
			if (n.isEmpty()) return Tr.t("tbl_warn_empty", "A row has no name (first column): the game cannot find it.");
			if (!seen.add(n)) return Tr.t("tbl_warn_row", "Two rows are named") + " \"" + n + "\"";
		}
		seen.clear();
		for (String c : rows.get(0)) if (!c.isEmpty() && !seen.add(c)) return Tr.t("tbl_warn_col", "Two columns are named") + " \"" + c + "\"";
		return "";
	}

	// ------------------------------------------------------------------ screen

	private int dp(float v) {
		return Ui.dp(a, v);
	}

	private void build() {
		page = new FullPage(a, file.getName());
		page.addAction(R.drawable.ic_s2_add, Tr.t("tbl_add_row", "Add row"), v -> addRow(rows.size()));
		page.addAction(R.drawable.ic_s2_view_grid, Tr.t("tbl_add_column", "Add column"), v -> addColumn(rows.get(0).size()));
		page.addAction(R.drawable.ic_s2_help, Tr.t("help", "Help"), v -> Dialogs.confirm(a, Tr.t("tbl_title", "Data table"),
				Tr.t("tbl_help", "The first line holds the column names and the first column the name of each row. In the game, read a cell with the blocks \"table ___ row ___ number of ___\" (Game tools) using the file name without .csv.\n\nA column named inherits lets a row take its empty cells from another row: write that row's name in it.\n\nTap a cell to change it. Tap a column name or the handle at the start of a row for more actions."),
				Tr.t("ok", "OK"), () -> {
				}));
		LinearLayout col = Ui.column(a);
		status = Ui.text(a, "", 12, Ui.TEXT_3);
		status.setPadding(dp(12), dp(6), dp(12), dp(6));
		col.addView(status, Ui.matchWrap());
		ScrollView sv = new ScrollView(a);
		HorizontalScrollView hs = new HorizontalScrollView(a);
		hs.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // columns keep their file order in every language
		grid = Ui.column(a);
		grid.setPadding(dp(8), dp(4), dp(8), dp(24));
		hs.addView(grid);
		sv.addView(hs);
		col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
		page.content(col);
		page.onClose(() -> {
			if (onChange != null) onChange.run();
		});
		fill();
		page.show();
	}

	private void fill() {
		grid.removeAllViews();
		for (int r = 0; r < rows.size(); r++) grid.addView(rowView(r));
		status.setText(summary());
	}

	private View rowView(final int r) {
		LinearLayout row = Ui.row(a);
		ArrayList<String> cells = rows.get(r);
		// handle: the row's actions (the header row has none)
		TextView handle = Ui.text(a, r == 0 ? "" : String.valueOf(r), 11, Ui.TEXT_3);
		handle.setGravity(Gravity.CENTER);
		handle.setBackground(Ui.rounded(Ui.SURFACE, 0, Ui.BORDER, dp(1)));
		if (r > 0) {
			handle.setContentDescription(Tr.t("tbl_row_actions", "Row actions"));
			handle.setOnClickListener(v -> rowMenu(r));
		}
		row.addView(handle, new LinearLayout.LayoutParams(dp(36), dp(40)));
		for (int c = 0; c < cells.size(); c++) {
			final int cc = c;
			TextView t = Ui.text(a, cells.get(c), 13, r == 0 ? Ui.ACCENT : Ui.TEXT);
			t.setSingleLine(true);
			t.setEllipsize(TextUtils.TruncateAt.END);
			t.setGravity(Gravity.CENTER_VERTICAL);
			t.setPadding(dp(8), 0, dp(8), 0);
			if (r == 0 || c == 0) t.setTypeface(Typeface.DEFAULT_BOLD);
			t.setBackground(Ui.rounded(r == 0 ? Ui.SURFACE_2 : (c == 0 ? Ui.SURFACE : Ui.BG), 0, Ui.BORDER, dp(1)));
			t.setOnClickListener(v -> {
				if (r == 0) columnMenu(cc);
				else edit(r, cc);
			});
			row.addView(t, new LinearLayout.LayoutParams(dp(c == 0 ? 124 : 104), dp(40)));
		}
		return row;
	}

	private void changed() {
		save();
		fill();
	}

	private void edit(final int r, final int c) {
		String label = r == 0 ? Tr.t("tbl_column_name", "Column name") : (c == 0 ? Tr.t("tbl_row_name", "Row name") : rows.get(r).get(0) + " · " + rows.get(0).get(c));
		Dialogs.input(a, label, null, rows.get(r).get(c), v -> {
			String s = v.trim();
			if ((r == 0 || c == 0) && s.isEmpty()) return Tr.t("ui_bad_char", "Not allowed");
			if (r == 0) for (int i = 0; i < rows.get(0).size(); i++) if (i != c && rows.get(0).get(i).equals(s)) return Tr.t("ui_name_used", "Name already used");
			if (r > 0 && c == 0) for (int i = 1; i < rows.size(); i++) if (i != r && rows.get(i).get(0).equals(s)) return Tr.t("ui_name_used", "Name already used");
			return null;
		}, v -> {
			rows.get(r).set(c, v.trim());
			changed();
		});
	}

	private void addRow(int at) {
		if (rows.size() * rows.get(0).size() >= MAX_CELLS) {
			Ui.toast(a, Tr.t("tbl_too_big", "This table is too big for the grid: edit it as text"));
			return;
		}
		ArrayList<String> r = new ArrayList<String>();
		for (int i = 0; i < rows.get(0).size(); i++) r.add("");
		String base = "row", name = base + rows.size();
		for (int k = rows.size(); taken(name); k++) name = base + k;
		r.set(0, name);
		rows.add(Math.max(1, Math.min(rows.size(), at)), r);
		changed();
	}

	private boolean taken(String name) {
		for (int i = 1; i < rows.size(); i++) if (rows.get(i).get(0).equals(name)) return true;
		return false;
	}

	private void addColumn(final int at) {
		Dialogs.input(a, Tr.t("tbl_add_column", "Add column"), Tr.t("tbl_column_name", "Column name"), "value", v -> {
			if (v.trim().isEmpty()) return Tr.t("ui_bad_char", "Not allowed");
			if (rows.get(0).contains(v.trim())) return Tr.t("ui_name_used", "Name already used");
			return null;
		}, v -> {
			int i = Math.max(1, Math.min(rows.get(0).size(), at));
			for (int r = 0; r < rows.size(); r++) rows.get(r).add(i, r == 0 ? v.trim() : "");
			changed();
		});
	}

	private void rowMenu(final int r) {
		List<String> items = new ArrayList<String>();
		items.add(Tr.t("tbl_row_above", "Insert row above"));
		items.add(Tr.t("tbl_row_below", "Insert row below"));
		items.add(Tr.t("tbl_row_copy", "Duplicate row"));
		items.add(Tr.t("tbl_row_up", "Move up"));
		items.add(Tr.t("tbl_row_down", "Move down"));
		items.add(Tr.t("tbl_row_delete", "Delete row"));
		Dialogs.choose(a, rows.get(r).get(0), items.toArray(new String[0]), i -> {
			if (i == 0) addRow(r);
			else if (i == 1) addRow(r + 1);
			else if (i == 2) {
				ArrayList<String> copy = new ArrayList<String>(rows.get(r));
				String name = copy.get(0) + "2";
				for (int k = 3; taken(name); k++) name = copy.get(0) + k;
				copy.set(0, name);
				rows.add(r + 1, copy);
				changed();
			} else if (i == 3 && r > 1) {
				rows.add(r - 1, rows.remove(r));
				changed();
			} else if (i == 4 && r < rows.size() - 1) {
				rows.add(r + 1, rows.remove(r));
				changed();
			} else if (i == 5) {
				Dialogs.confirm(a, Tr.t("tbl_row_delete", "Delete row"), rows.get(r).get(0), Tr.t("delete", "Delete"), () -> {
					rows.remove(r);
					changed();
				});
			}
		});
	}

	private void columnMenu(final int c) {
		List<String> items = new ArrayList<String>();
		items.add(Tr.t("rename", "Rename"));
		items.add(Tr.t("tbl_col_after", "Insert column after"));
		if (c > 0) {
			items.add(Tr.t("tbl_col_fill", "Fill the empty cells"));
			if (c > 1) items.add(Tr.t("tbl_col_left", "Move left"));
			if (c < rows.get(0).size() - 1) items.add(Tr.t("tbl_col_right", "Move right"));
			items.add(Tr.t("tbl_col_delete", "Delete column"));
		}
		final String[] arr = items.toArray(new String[0]);
		Dialogs.choose(a, rows.get(0).get(c), arr, i -> {
			String pick = arr[i];
			if (i == 0) edit(0, c);
			else if (i == 1) addColumn(c + 1);
			else if (pick.equals(Tr.t("tbl_col_fill", "Fill the empty cells"))) {
				Dialogs.input(a, pick, rows.get(0).get(c), "0", null, v -> {
					for (int r = 1; r < rows.size(); r++) if (rows.get(r).get(c).isEmpty()) rows.get(r).set(c, v.trim());
					changed();
				});
			} else if (pick.equals(Tr.t("tbl_col_left", "Move left"))) {
				for (ArrayList<String> r : rows) r.add(c - 1, r.remove(c));
				changed();
			} else if (pick.equals(Tr.t("tbl_col_right", "Move right"))) {
				for (ArrayList<String> r : rows) r.add(c + 1, r.remove(c));
				changed();
			} else if (pick.equals(Tr.t("tbl_col_delete", "Delete column"))) {
				Dialogs.confirm(a, pick, rows.get(0).get(c), Tr.t("delete", "Delete"), () -> {
					for (ArrayList<String> r : rows) r.remove(c);
					changed();
				});
			}
		});
	}
}
