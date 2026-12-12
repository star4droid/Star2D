package com.star4droid.template.game;

import com.star4droid.template.Items.StageImp;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Data tables of the game: files data/NAME.csv of the project (first line = column names, first column = the name of
 * each row). One line per unit / item / level instead of values spread over many elements:
 * <pre>
 * id,hp,speed,cost,inherits
 * tank,560,6.6,800,
 * heavyTank,1500,4.2,2200,tank
 * </pre>
 * A row with the column {@code inherits} takes its empty cells from the row named there. Files are read again when they
 * change (while testing from the editor).
 */
public final class Tables {
	/** One parsed table. */
	public static final class Table {
		public final ArrayList<String> columns = new ArrayList<String>(), rowNames = new ArrayList<String>();
		final HashMap<String, String[]> rows = new HashMap<String, String[]>();

		public String get(String row, String column) {
			int c = columns.indexOf(column == null ? "" : column.trim());
			if (c < 0 || row == null) return "";
			int inh = columns.indexOf("inherits");
			String r = row.trim();
			for (int guard = 0; guard < 16; guard++) { // follow "inherits", never forever
				String[] cells = rows.get(r);
				if (cells == null) return "";
				if (c < cells.length && !cells[c].isEmpty()) return cells[c];
				if (inh < 0 || inh >= cells.length || cells[inh].isEmpty() || c == inh) return "";
				r = cells[inh];
			}
			return "";
		}

		public boolean hasRow(String row) {
			return row != null && rows.containsKey(row.trim());
		}
	}

	private static final class Cached {
		Table table;
		long stamp;
	}

	private static final HashMap<String, Cached> CACHE = new HashMap<String, Cached>();
	private static final Table EMPTY = new Table();

	private Tables() {}

	/** Parses CSV text: commas, optional "quotes" (a doubled quote inside is one quote), lines starting with # are notes. */
	public static Table parse(String csv) {
		Table t = new Table();
		if (csv == null) return t;
		if (csv.startsWith("﻿")) csv = csv.substring(1);
		ArrayList<String> cells = new ArrayList<String>();
		StringBuilder cur = new StringBuilder();
		boolean quoted = false, any = false, wasQuoted = false;
		int n = csv.length();
		for (int i = 0; i <= n; i++) {
			char ch = i < n ? csv.charAt(i) : '\n';
			if (quoted) {
				if (ch == '"') {
					if (i + 1 < n && csv.charAt(i + 1) == '"') {
						cur.append('"');
						i++;
					} else quoted = false;
				} else if (i < n) cur.append(ch);
				else quoted = false; // the text ended inside quotes: close them and finish the line below
				if (i < n) continue;
			}
			if (ch == '"' && cur.toString().trim().isEmpty()) {
				quoted = true;
				wasQuoted = true;
				cur.setLength(0);
				any = true;
			} else if (ch == ',') {
				cells.add(wasQuoted ? cur.toString() : cur.toString().trim());
				cur.setLength(0);
				wasQuoted = false;
				any = true;
			} else if (ch == '\n' || ch == '\r') {
				if (any || cur.toString().trim().length() > 0) {
					cells.add(wasQuoted ? cur.toString() : cur.toString().trim());
					addLine(t, cells);
				}
				cells.clear();
				cur.setLength(0);
				any = false;
				wasQuoted = false;
			} else {
				if (!wasQuoted) cur.append(ch);
			}
		}
		return t;
	}

	private static void addLine(Table t, List<String> cells) {
		if (cells.isEmpty() || cells.get(0).startsWith("#")) return;
		if (t.columns.isEmpty()) {
			t.columns.addAll(cells);
			return;
		}
		String name = cells.get(0);
		if (name.isEmpty() || t.rows.containsKey(name)) return;
		t.rowNames.add(name);
		t.rows.put(name, cells.toArray(new String[0]));
	}

	/** The table data/NAME.csv of the running project (an empty table when the file is missing). */
	public static synchronized Table table(String name) {
		if (name == null) return EMPTY;
		String n = name.trim();
		if (n.endsWith(".csv")) n = n.substring(0, n.length() - 4);
		StageImp s = StageImp.active();
		if (s == null || s.project == null || n.isEmpty()) return EMPTY;
		File f = new File(s.project.getPath() + "/data/" + n + ".csv");
		String key = f.getPath();
		long stamp = f.isFile() ? f.lastModified() + f.length() : -1;
		Cached c = CACHE.get(key);
		if (c != null && c.stamp == stamp) return c.table;
		c = new Cached();
		c.stamp = stamp;
		c.table = EMPTY;
		if (stamp >= 0) {
			try {
				java.io.FileInputStream in = new java.io.FileInputStream(f);
				try {
					java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
					byte[] buf = new byte[8192];
					int r;
					while ((r = in.read(buf)) > 0) o.write(buf, 0, r);
					c.table = parse(new String(o.toByteArray(), "UTF-8"));
				} finally {
					in.close();
				}
			} catch (Throwable t) {
				com.star4droid.template.Utils.GameLog.write("tables", n + ": " + t);
			}
		}
		CACHE.put(key, c);
		return c.table;
	}

	/** Text of a cell ("" when the table, row or column does not exist). */
	public static String text(String table, String row, String column) {
		return table(table).get(row, column);
	}

	/** Number of a cell (0 when it is empty or not a number). */
	public static float number(String table, String row, String column) {
		try {
			return Float.parseFloat(text(table, row, column).trim());
		} catch (Exception e) {
			return 0;
		}
	}

	public static boolean hasRow(String table, String row) {
		return table(table).hasRow(row);
	}

	/** Names of the rows, in file order. */
	public static List<String> rows(String table) {
		return new ArrayList<String>(table(table).rowNames);
	}

	public static int rowCount(String table) {
		return table(table).rowNames.size();
	}

	/** Name of the n-th row (from 0), "" outside the table. */
	public static String rowAt(String table, int index) {
		ArrayList<String> r = table(table).rowNames;
		return index >= 0 && index < r.size() ? r.get(index) : "";
	}
}
