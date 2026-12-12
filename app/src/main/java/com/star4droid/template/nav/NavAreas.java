package com.star4droid.template.nav;

import java.util.WeakHashMap;

/**
 * Kinds of ground on a Path grid: every cell has an area number 0..15 (0 = ordinary ground; you decide what the others
 * mean: 1 water, 2 road, 3 mud...). A walker may be limited to some areas (a boat: water only; a hover craft: ground and
 * water), so the same grid serves land, sea and amphibious units. Walls stay walls for everybody.
 */
public final class NavAreas {
	public static final int MAX = 15;
	private static final WeakHashMap<NavGrid, byte[]> AREAS = new WeakHashMap<NavGrid, byte[]>();

	private NavAreas() {}

	static synchronized byte[] of(NavGrid g, boolean create) {
		byte[] a = AREAS.get(g);
		if (a == null && create) AREAS.put(g, a = new byte[g.size()]);
		return a;
	}

	/** Area of a cell (0 when none was set). */
	public static int area(NavGrid g, int cell) {
		byte[] a = of(g, false);
		return a == null || cell < 0 || cell >= a.length ? 0 : a[cell];
	}

	public static void set(NavGrid g, int cell, int area) {
		if (g == null || cell < 0 || cell >= g.size()) return;
		byte v = (byte) Math.max(0, Math.min(MAX, area));
		byte[] a = of(g, true);
		if (a[cell] == v) return;
		a[cell] = v;
		g.version++; // walkers and shared maps look again
	}

	/** Sets the area of the cell under a point (the units of the grid). */
	public static void setAt(Object grid, float x, float y, int area) {
		NavGrid g = Nav.grid(grid);
		if (g != null) set(g, g.cellAt(x, y), area);
	}

	/** Sets the area of every cell whose center is inside the rectangle. */
	public static void setRect(Object grid, float x1, float y1, float x2, float y2, int area) {
		NavGrid g = Nav.grid(grid);
		if (g == null) return;
		float ax = Math.min(x1, x2), bx = Math.max(x1, x2), ay = Math.min(y1, y2), by = Math.max(y1, y2);
		for (int r = 0; r < g.rows; r++)
			for (int c = 0; c < g.cols; c++) {
				float cx = g.centerX(c, r), cy = g.centerY(c, r);
				if (cx >= ax && cx <= bx && cy >= ay && cy <= by) set(g, g.index(c, r), area);
			}
	}

	/** 3D: gives an area to every cell whose ground (a terrain element) is lower than a height: the water of a map in one call. */
	public static void markBelowHeight(Object grid, Object terrain, float height, int area) {
		NavGrid g = Nav.grid(grid);
		if (g == null) return;
		for (int r = 0; r < g.rows; r++)
			for (int c = 0; c < g.cols; c++) {
				float h;
				try {
					h = com.star4droid.template.d3.B3.groundHeight(terrain, g.centerX(c, r), g.centerY(c, r));
				} catch (Throwable t) {
					return;
				}
				if (h < height) set(g, g.index(c, r), area);
			}
	}

	/** Colors of the areas 1..15 in the editor (r, g, b each). */
	public static final float[] COLORS = {0.16f, 0.55f, 0.95f, 0.62f, 0.62f, 0.66f, 0.55f, 0.38f, 0.2f, 0.25f, 0.75f, 0.35f, 0.95f, 0.85f, 0.3f, 0.75f, 0.4f, 0.9f,
			0.2f, 0.8f, 0.8f, 0.95f, 0.5f, 0.7f, 0.5f, 0.6f, 0.2f, 0.9f, 0.9f, 0.95f, 0.4f, 0.3f, 0.7f, 0.85f, 0.65f, 0.45f, 0.3f, 0.5f, 0.45f, 0.7f, 0.2f, 0.3f, 0.6f, 0.75f, 0.6f};

	/** The painted areas as text: "a1:cols,rows:" then runs "count + letter" (A = area 0 ... P = area 15). Empty text = no areas. */
	public static String encode(NavGrid g) {
		byte[] a = of(g, false);
		if (a == null) return "";
		StringBuilder sb = new StringBuilder("a1:").append(g.cols).append(',').append(g.rows).append(':');
		boolean any = false;
		int run = -1, count = 0;
		for (int i = 0; i < a.length; i++) {
			if (a[i] != 0) any = true;
			if (a[i] == run) count++;
			else {
				if (count > 0) sb.append(count).append((char) ('A' + run));
				run = a[i];
				count = 1;
			}
		}
		if (count > 0) sb.append(count).append((char) ('A' + run));
		return any ? sb.toString() : "";
	}

	/** Reads text made by {@link #encode}; areas painted on a grid of another size are scaled onto this one (nearest cell). */
	public static void decode(NavGrid g, String s) {
		if (g == null) return;
		byte[] old = of(g, false);
		if (s == null || !s.startsWith("a1:")) {
			if (old != null) {
				java.util.Arrays.fill(old, (byte) 0);
				g.version++;
			}
			return;
		}
		try {
			int c1 = s.indexOf(':', 3);
			String[] dims = s.substring(3, c1).split(",");
			int sc = Integer.parseInt(dims[0].trim()), sr = Integer.parseInt(dims[1].trim());
			if (sc <= 0 || sr <= 0) return;
			byte[] src = new byte[sc * sr];
			int p = c1 + 1, idx = 0;
			while (p < s.length() && idx < src.length) {
				int q = p;
				while (q < s.length() && Character.isDigit(s.charAt(q))) q++;
				if (q >= s.length()) break;
				int count = q > p ? Integer.parseInt(s.substring(p, q)) : 1;
				int v = s.charAt(q) - 'A';
				if (v < 0 || v > MAX) break;
				for (int k = 0; k < count && idx < src.length; k++) src[idx++] = (byte) v;
				p = q + 1;
			}
			byte[] a = of(g, true);
			for (int r = 0; r < g.rows; r++)
				for (int c = 0; c < g.cols; c++) {
					int ssc = sc == g.cols ? c : Math.min(sc - 1, (int) ((c + 0.5f) * sc / g.cols));
					int ssr = sr == g.rows ? r : Math.min(sr - 1, (int) ((r + 0.5f) * sr / g.rows));
					a[g.index(c, r)] = src[ssr * sc + ssc];
				}
			g.version++;
		} catch (Exception ignored) {
		}
	}

	/** Bit mask of a list of areas "0,2" (empty text = every area). */
	public static int mask(String areas) {
		if (areas == null || areas.trim().isEmpty()) return -1;
		int m = 0;
		for (String s : areas.split(",")) {
			try {
				int a = Integer.parseInt(s.trim());
				if (a >= 0 && a <= MAX) m |= 1 << a;
			} catch (Exception ignored) {}
		}
		return m == 0 ? -1 : m;
	}

	static boolean allowed(byte[] areas, int cell, int mask) {
		return mask == -1 || areas == null || (mask & (1 << areas[cell])) != 0;
	}

	/** True when a walker limited to the mask may stand on the point. */
	public static boolean allowedAt(NavGrid g, float x, float y, int mask) {
		int c = g.cellAt(x, y);
		return c >= 0 && g.walkable(c) && allowed(of(g, false), c, mask);
	}
}
