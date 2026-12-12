package com.star4droid.template.nav;

/**
 * One map of "which way to the target" for a whole group: computed once from the target outwards (Dijkstra over the
 * grid's walkable cells and costs), then every walker reads the direction of its own cell. Hundreds of units going to
 * the same place cost one search instead of one each. Pure data, no engine classes.
 */
public final class FlowField {
	public final NavGrid grid;
	public final float targetX, targetY;
	/** Cell the field leads to (the nearest walkable cell to the target), -1 when the grid has none. */
	public final int targetCell;
	private final float[] dist;
	private final int version;
	private static final float INF = Float.MAX_VALUE;

	/** Areas the walkers of this map may use (bits, see {@link NavAreas#mask}); -1 = all. */
	public final int areas;
	private final byte[] areaOf;

	public FlowField(NavGrid g, float tx, float ty) {
		this(g, tx, ty, -1);
	}

	public FlowField(NavGrid g, float tx, float ty, int areaMask) {
		areas = areaMask;
		areaOf = areaMask == -1 ? null : NavAreas.of(g, false);
		grid = g;
		targetX = tx;
		targetY = ty;
		version = g.version;
		int n = g.size();
		dist = new float[n];
		java.util.Arrays.fill(dist, INF);
		int t = g.cellAt(tx, ty);
		if (t < 0 || !g.walkable(t)) t = g.nearestWalkable(tx, ty, Math.max(g.cols, g.rows));
		if (t >= 0 && !NavAreas.allowed(areaOf, t, areas)) { // the target is on ground these walkers cannot use: the closest cell they can
			int best = -1;
			float bd = INF;
			for (int i = 0; i < n; i++) {
				if (!g.walkable(i) || !NavAreas.allowed(areaOf, i, areas)) continue;
				float dx = g.centerX(i % g.cols, i / g.cols) - tx, dy = g.centerY(i % g.cols, i / g.cols) - ty, d = dx * dx + dy * dy;
				if (d < bd) {
					bd = d;
					best = i;
				}
			}
			t = best;
		}
		targetCell = t;
		if (t < 0) return;
		// binary heap of cell indices ordered by dist
		int[] heap = new int[n + 1], where = new int[n];
		int size = 0;
		int[] nb = new int[8];
		dist[t] = 0;
		heap[++size] = t;
		where[t] = size;
		while (size > 0) {
			int cur = heap[1];
			int last = heap[size--];
			where[cur] = 0;
			if (size > 0) {
				int i = 1;
				for (;;) {
					int l = i * 2, r = l + 1, m = i;
					float dm = dist[last];
					if (l <= size && dist[heap[l]] < dm) { m = l; dm = dist[heap[l]]; }
					if (r <= size && dist[heap[r]] < dm) m = r;
					if (m == i) break;
					heap[i] = heap[m];
					where[heap[i]] = i;
					i = m;
				}
				heap[i] = last;
				where[last] = i;
			}
			float cx = g.centerX(cur % g.cols, cur / g.cols), cy = g.centerY(cur % g.cols, cur / g.cols);
			int k = g.neighbours(cur, nb);
			for (int j = 0; j < k; j++) {
				int o = nb[j];
				if (!NavAreas.allowed(areaOf, o, areas) || cutsForbidden(cur, o)) continue;
				float ox = g.centerX(o % g.cols, o / g.cols) - cx, oy = g.centerY(o % g.cols, o / g.cols) - cy;
				// entering the current cell from the neighbour costs the current cell's weight
				float nd = dist[cur] + (float) Math.sqrt(ox * ox + oy * oy) * Math.max(1, g.costOf(cur));
				if (nd < dist[o]) {
					dist[o] = nd;
					int i = where[o];
					if (i == 0) i = ++size;
					while (i > 1 && dist[heap[i / 2]] > nd) {
						heap[i] = heap[i / 2];
						where[heap[i]] = i;
						i /= 2;
					}
					heap[i] = o;
					where[o] = i;
				}
			}
		}
	}

	/** A diagonal step on a square grid passes the corners of two other cells: both must be ground these walkers may use. */
	private boolean cutsForbidden(int from, int to) {
		if (areaOf == null || grid.shape != NavGrid.SQUARE) return false;
		int c1 = from % grid.cols, r1 = from / grid.cols, c2 = to % grid.cols, r2 = to / grid.cols;
		if (c1 == c2 || r1 == r2) return false;
		return !NavAreas.allowed(areaOf, grid.index(c2, r1), areas) || !NavAreas.allowed(areaOf, grid.index(c1, r2), areas);
	}

	private boolean leavesAreas(float x, float y, float gx, float gy) {
		if (areaOf == null) return false;
		for (int i = 1; i <= 3; i++) {
			int cell = grid.cellAt(x + (gx - x) * i * 0.25f, y + (gy - y) * i * 0.25f);
			if (cell >= 0 && !NavAreas.allowed(areaOf, cell, areas)) return true;
		}
		return false;
	}

	/** True when the grid changed since this field was computed (walls, obstacles): make a new one. */
	public boolean stale() {
		return grid.version != version;
	}

	/** Walking distance from a point to the target (grid units), or -1 when it cannot be reached. */
	public float distance(float x, float y) {
		int c = grid.cellAt(x, y);
		return c < 0 || dist[c] == INF ? -1 : dist[c];
	}

	public boolean reachable(float x, float y) {
		return distance(x, y) >= 0;
	}

	/**
	 * Unit direction to walk from a point. False when the point is outside the grid, in a wall with no walkable cell
	 * beside it, or cut off from the target (out is then 0, 0). In the target cell it points at the target itself.
	 */
	public boolean dir(float x, float y, float[] out) {
		out[0] = out[1] = 0;
		int c = grid.cellAt(x, y);
		if (c < 0 || targetCell < 0) return false;
		float gx, gy;
		if (c == targetCell) {
			gx = targetX;
			gy = targetY;
			if (grid.cellAt(gx, gy) != c || !grid.walkableAt(gx, gy)) {
				gx = grid.centerX(c % grid.cols, c / grid.cols);
				gy = grid.centerY(c % grid.cols, c / grid.cols);
			}
		} else {
			int best = -1;
			float bd = dist[c];
			int[] nb = new int[8];
			int k = grid.neighbours(c, nb);
			for (int j = 0; j < k; j++)
				if (dist[nb[j]] < bd && NavAreas.allowed(areaOf, nb[j], areas) && !cutsForbidden(c, nb[j])) {
					bd = dist[nb[j]];
					best = nb[j];
				}
			if (best < 0) {
				if (dist[c] != INF) return false;
				// standing in a wall or an island: head for the nearest cell that does reach the target
				int w = grid.nearestWalkable(x, y, 3);
				if (w < 0 || dist[w] == INF || w == c) return false;
				best = w;
			}
			gx = grid.centerX(best % grid.cols, best / grid.cols);
			gy = grid.centerY(best % grid.cols, best / grid.cols);
		}
		// from a corner of the cell the straight line to the next center may clip a wall (or ground of another kind): go through the own center first
		if (grid.walkable(c) && (!grid.lineWalkable(x, y, gx, gy) || leavesAreas(x, y, gx, gy))) {
			float mx = grid.centerX(c % grid.cols, c / grid.cols), my = grid.centerY(c % grid.cols, c / grid.cols);
			float ex = mx - x, ey = my - y;
			if (ex * ex + ey * ey > 1e-4f * grid.cellW * grid.cellW) {
				gx = mx;
				gy = my;
			}
		}
		float dx = gx - x, dy = gy - y, l = (float) Math.sqrt(dx * dx + dy * dy);
		if (l < 1e-5f) return c != targetCell;
		out[0] = dx / l;
		out[1] = dy / l;
		return true;
	}
}
