package com.star4droid.template.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * A grid of buckets over a plane: answers "what is inside this circle / rectangle" and "what is nearest" without
 * looking at every object. Pure data (no engine classes), filled again whenever the objects moved.
 */
public final class SpatialGrid {
	private final float cell;
	private final HashMap<Long, int[]> buckets = new HashMap<Long, int[]>();
	private final ArrayList<Object> objs = new ArrayList<Object>();
	private float[] xs = new float[64], ys = new float[64];
	private long[] masks = new long[64];

	public SpatialGrid(float cellSize) {
		cell = Math.max(0.01f, cellSize);
	}

	public void clear() {
		buckets.clear();
		objs.clear();
	}

	public int size() {
		return objs.size();
	}

	private static long key(int cx, int cy) {
		return ((long) cx << 32) ^ (cy & 0xffffffffL);
	}

	private int c(float v) {
		return (int) Math.floor(v / cell);
	}

	public void add(Object o, float x, float y, long mask) {
		int i = objs.size();
		if (i == xs.length) {
			xs = java.util.Arrays.copyOf(xs, i * 2);
			ys = java.util.Arrays.copyOf(ys, i * 2);
			masks = java.util.Arrays.copyOf(masks, i * 2);
		}
		objs.add(o);
		xs[i] = x;
		ys[i] = y;
		masks[i] = mask;
		long k = key(c(x), c(y));
		int[] b = buckets.get(k);
		if (b == null) buckets.put(k, b = new int[5]);
		else if (b[0] == b.length - 1) buckets.put(k, b = java.util.Arrays.copyOf(b, b.length * 2));
		b[++b[0]] = i; // b[0] = count
	}

	/**
	 * True when the area covers more cells than there are objects (or more than an int can count): looking at every object
	 * is then cheaper than walking the cells, and a huge area ("everything") never walks billions of empty cells.
	 */
	private boolean wide(float ax, float ay, float bx, float by) {
		double w = Math.floor((double) bx / cell) - Math.floor((double) ax / cell) + 1, h = Math.floor((double) by / cell) - Math.floor((double) ay / cell) + 1;
		return !(w * h <= Math.max(16, objs.size())); // also true for NaN / infinite sizes
	}

	/** Everything with one of the mask's tags (0 = anything) whose point is inside the circle, appended to out. */
	public void circle(float x, float y, float r, long mask, List<Object> out) {
		float r2 = r * r;
		if (wide(x - r, y - r, x + r, y + r)) {
			for (int i = 0; i < objs.size(); i++) {
				if (mask != 0 && (masks[i] & mask) == 0) continue;
				float dx = xs[i] - x, dy = ys[i] - y;
				if (dx * dx + dy * dy <= r2) out.add(objs.get(i));
			}
			return;
		}
		int x0 = c(x - r), x1 = c(x + r), y0 = c(y - r), y1 = c(y + r);
		for (int cx = x0; cx <= x1; cx++)
			for (int cy = y0; cy <= y1; cy++) {
				int[] b = buckets.get(key(cx, cy));
				if (b == null) continue;
				for (int n = 1; n <= b[0]; n++) {
					int i = b[n];
					if (mask != 0 && (masks[i] & mask) == 0) continue;
					float dx = xs[i] - x, dy = ys[i] - y;
					if (dx * dx + dy * dy <= r2) out.add(objs.get(i));
				}
			}
	}

	public void rect(float x0, float y0, float x1, float y1, long mask, List<Object> out) {
		float ax = Math.min(x0, x1), bx = Math.max(x0, x1), ay = Math.min(y0, y1), by = Math.max(y0, y1);
		if (wide(ax, ay, bx, by)) {
			for (int i = 0; i < objs.size(); i++) {
				if (mask != 0 && (masks[i] & mask) == 0) continue;
				if (xs[i] >= ax && xs[i] <= bx && ys[i] >= ay && ys[i] <= by) out.add(objs.get(i));
			}
			return;
		}
		for (int cx = c(ax); cx <= c(bx); cx++)
			for (int cy = c(ay); cy <= c(by); cy++) {
				int[] b = buckets.get(key(cx, cy));
				if (b == null) continue;
				for (int n = 1; n <= b[0]; n++) {
					int i = b[n];
					if (mask != 0 && (masks[i] & mask) == 0) continue;
					if (xs[i] >= ax && xs[i] <= bx && ys[i] >= ay && ys[i] <= by) out.add(objs.get(i));
				}
			}
	}

	/** The closest object with one of the mask's tags within maxDist (not {@code skip}), or null. Rings of cells, nearest first. */
	public Object nearest(float x, float y, float maxDist, long mask, Object skip) {
		Object best = null;
		float bd = maxDist * maxDist;
		if (wide(x - maxDist, y - maxDist, x + maxDist, y + maxDist)) {
			for (int i = 0; i < objs.size(); i++) {
				Object o = objs.get(i);
				if (o == skip || (mask != 0 && (masks[i] & mask) == 0)) continue;
				float dx = xs[i] - x, dy = ys[i] - y, d = dx * dx + dy * dy;
				if (d <= bd) {
					bd = d;
					best = o;
				}
			}
			return best;
		}
		int cx0 = c(x), cy0 = c(y), rings = (int) Math.ceil(maxDist / cell) + 1;
		for (int ring = 0; ring <= rings; ring++) {
			// a hit closer than this ring's inner edge cannot be beaten by farther rings
			float inner = (ring - 1) * cell;
			if (best != null && inner > 0 && inner * inner > bd) break;
			for (int cx = cx0 - ring; cx <= cx0 + ring; cx++)
				for (int cy = cy0 - ring; cy <= cy0 + ring; cy++) {
					if (Math.max(Math.abs(cx - cx0), Math.abs(cy - cy0)) != ring) continue;
					int[] b = buckets.get(key(cx, cy));
					if (b == null) continue;
					for (int n = 1; n <= b[0]; n++) {
						int i = b[n];
						Object o = objs.get(i);
						if (o == skip || (mask != 0 && (masks[i] & mask) == 0)) continue;
						float dx = xs[i] - x, dy = ys[i] - y, d = dx * dx + dy * dy;
						if (d <= bd) {
							bd = d;
							best = o;
						}
					}
				}
		}
		return best;
	}
}
