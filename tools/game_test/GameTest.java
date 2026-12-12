import com.star4droid.template.game.SpatialGrid;
import com.star4droid.template.game.Tags;

import java.util.ArrayList;
import java.util.Random;

/** Headless checks of the game tools core: the spatial index against a brute-force scan, and tag masks. */
public class GameTest {
	static int fails;

	static void check(boolean ok, String what) {
		if (!ok) {
			fails++;
			System.out.println("FAIL " + what);
		}
	}

	public static void main(String[] a) {
		Random r = new Random(7);
		int n = 3000;
		float[] xs = new float[n], ys = new float[n];
		long[] ms = new long[n];
		Integer[] ids = new Integer[n];
		SpatialGrid g = new SpatialGrid(16);
		for (int i = 0; i < n; i++) {
			xs[i] = r.nextFloat() * 2000 - 1000;
			ys[i] = r.nextFloat() * 2000 - 1000;
			ms[i] = 1L << r.nextInt(3);
			ids[i] = i;
			g.add(ids[i], xs[i], ys[i], ms[i]);
		}
		check(g.size() == n, "size");
		ArrayList<Object> out = new ArrayList<Object>();
		for (int q = 0; q < 300; q++) {
			float x = r.nextFloat() * 2200 - 1100, y = r.nextFloat() * 2200 - 1100, rad = r.nextFloat() * 150;
			long mask = q % 4 == 0 ? 0 : 1L << (q % 3);
			out.clear();
			g.circle(x, y, rad, mask, out);
			int want = 0, best = -1;
			float bd = rad * rad;
			for (int i = 0; i < n; i++) {
				if (mask != 0 && (ms[i] & mask) == 0) continue;
				float d = (xs[i] - x) * (xs[i] - x) + (ys[i] - y) * (ys[i] - y);
				if (d <= rad * rad) want++;
				if (d <= bd) {
					bd = d;
					best = i;
				}
			}
			check(out.size() == want, "circle " + q + ": " + out.size() + " != " + want);
			Object near = g.nearest(x, y, rad, mask, null);
			float nd = near == null ? -1 : (xs[(Integer) near] - x) * (xs[(Integer) near] - x) + (ys[(Integer) near] - y) * (ys[(Integer) near] - y);
			check(best < 0 ? near == null : near != null && Math.abs(nd - bd) < 1e-3, "nearest " + q);
			out.clear();
			g.rect(x, y, x + rad, y - rad, mask, out);
			want = 0;
			for (int i = 0; i < n; i++)
				if ((mask == 0 || (ms[i] & mask) != 0) && xs[i] >= x && xs[i] <= x + rad && ys[i] >= y - rad && ys[i] <= y) want++;
			check(out.size() == want, "rect " + q);
		}
		check(g.nearest(0, 0, 500, 0, null) != null, "nearest any");
		// "everything": an area of billions of cells must answer at once (this froze the game on a phone)
		long tWide = System.currentTimeMillis();
		out.clear();
		g.rect(-1e9f, -1e9f, 1e9f, 1e9f, 0, out);
		check(out.size() == g.size(), "whole world rect returns everything: " + out.size() + " of " + g.size());
		out.clear();
		g.circle(0, 0, 1e9f, 0, out);
		check(out.size() == g.size(), "whole world circle");
		check(g.nearest(5e8f, 5e8f, 3e9f, 0, null) != null, "nearest from far away without a limit");
		out.clear();
		g.rect(-Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, 0, out);
		check(out.size() == g.size(), "largest float rect");
		SpatialGrid empty = new SpatialGrid(1f);
		check(empty.nearest(0, 0, 1e9f, 0, null) == null, "nearest in an empty index");
		check(System.currentTimeMillis() - tWide < 500, "huge areas are fast: " + (System.currentTimeMillis() - tWide) + " ms");
		g.clear();
		check(g.nearest(0, 0, 500, 0, null) == null && g.size() == 0, "clear");
		long e = Tags.mask("enemy"), b = Tags.mask("boss");
		check(e != 0 && b != 0 && e != b, "two tags");
		check(Tags.mask("enemy, boss") == (e | b), "comma list");
		check(Tags.mask("") == 0 && Tags.mask(null) == 0, "empty");
		check(Tags.mask("enemy") == e, "stable bit");
		long t0 = System.nanoTime();
		SpatialGrid big = new SpatialGrid(8);
		for (int rep = 0; rep < 60; rep++) {
			big.clear();
			for (int i = 0; i < n; i++) big.add(ids[i], xs[i], ys[i], ms[i]);
			for (int i = 0; i < 500; i++) big.nearest(xs[i], ys[i], 60, 1, ids[i]);
		}
		long ms1 = (System.nanoTime() - t0) / 1000000 / 60;
		System.out.println("rebuild 3000 + 500 nearest: " + ms1 + " ms per frame");
		System.out.println(fails == 0 ? "OK game tools" : "FAILED " + fails);
		System.exit(fails == 0 ? 0 : 1);
	}
}
