import com.star4droid.template.nav.FlowField;
import com.star4droid.template.nav.NavAreas;
import com.star4droid.template.nav.NavGrid;

/** Headless checks of the shared flow field: every reachable start walks to the target around walls, islands are refused. */
public class FlowTest {
	static int fails, checks;

	static void check(boolean ok, String what) {
		checks++;
		if (!ok) {
			fails++;
			System.out.println("FAIL " + what);
		}
	}

	static boolean walk(NavGrid g, FlowField f, float x, float y, float tx, float ty, String name) {
		float[] d = new float[2];
		for (int i = 0; i < 4000; i++) {
			if (Math.hypot(tx - x, ty - y) < 3) return true;
			if (!f.dir(x, y, d)) { System.out.println(name + ": no direction at " + x + "," + y); return false; }
			x += d[0] * 2;
			y += d[1] * 2;
			if (!g.walkableAt(x, y)) { System.out.println(name + ": stepped into a wall at " + x + "," + y); return false; }
		}
		System.out.println(name + ": never arrived");
		return false;
	}

	public static void main(String[] a) {
		for (int shape = 0; shape < 2; shape++) {
			NavGrid g = new NavGrid(shape == 0 ? NavGrid.SQUARE : NavGrid.HEX, 0, 0, 400, 400, 20, 20);
			// a wall across the middle with one gap, and a closed room
			for (int c = 0; c < g.cols; c++) if (c != 15) g.setWall(g.index(c, 10), true);
			for (int c = 2; c <= 6; c++) { g.setWall(g.index(c, 2), true); g.setWall(g.index(c, 6), true); }
			for (int r = 2; r <= 6; r++) { g.setWall(g.index(2, r), true); g.setWall(g.index(6, r), true); }
			g.recomputeAll();
			float tx = 50, ty = 350;
			FlowField f = new FlowField(g, tx, ty);
			check(f.targetCell >= 0, "target cell");
			java.util.Random rnd = new java.util.Random(3);
			int walked = 0;
			for (int i = 0; i < 200; i++) {
				float x = rnd.nextFloat() * 400, y = rnd.nextFloat() * 400;
				if (!g.walkableAt(x, y) || !f.reachable(x, y)) continue;
				walked++;
				check(walk(g, f, x, y, tx, ty, "shape " + shape + " start " + i), "walk " + shape + "/" + i);
			}
			check(walked > 100, "enough starts (" + walked + ")");
			float inX = g.centerX(4, 4), inY = g.centerY(4, 4);
			check(g.walkableAt(inX, inY) && !f.reachable(inX, inY), "closed room is unreachable");
			float[] d = new float[2];
			check(!f.dir(inX, inY, d) && d[0] == 0 && d[1] == 0, "no direction out of a closed room");
			check(!f.dir(-50, -50, d), "outside the grid");
			check(f.distance(tx, ty) == 0, "distance at target");
			check(f.distance(g.centerX(1, 1), g.centerY(1, 1)) > 300, "path goes around the wall");
			check(!f.stale(), "fresh");
			g.setWall(g.index(15, 10), true);
			check(f.stale(), "stale after a wall change");
			FlowField cut = new FlowField(g, tx, ty);
			check(!cut.reachable(g.centerX(1, 1), g.centerY(1, 1)), "gap closed: other side unreachable");
			// target inside a wall: leads to the nearest walkable cell
			FlowField w = new FlowField(g, g.centerX(3, 10), g.centerY(3, 10));
			check(w.targetCell >= 0 && g.walkable(w.targetCell), "wall target snaps to a free cell");
		}
		// areas: a river (area 1) across the map with one bridge (area 0)
		NavGrid m = new NavGrid(NavGrid.SQUARE, 0, 0, 400, 400, 20, 20);
		NavAreas.setRect(m, 0, 180, 400, 220, 1);
		NavAreas.setRect(m, 300, 180, 320, 220, 0);
		int land = NavAreas.mask("0"), water = NavAreas.mask("1"), both = NavAreas.mask("0,1");
		check(NavAreas.mask("") == -1 && NavAreas.mask(null) == -1 && NavAreas.mask("x") == -1, "empty mask = everywhere");
		FlowField fl = new FlowField(m, 50, 350, land), fw = new FlowField(m, 50, 350, water), fb = new FlowField(m, 50, 350, both);
		float sx = 50, sy = 50;
		check(fl.reachable(sx, sy) && fb.reachable(sx, sy) && !fw.reachable(sx, sy), "land and amphibious reach, a boat on land does not");
		check(fl.distance(sx, sy) > fb.distance(sx, sy) + 100, "land goes round by the bridge, amphibious straight: " + fl.distance(sx, sy) + " / " + fb.distance(sx, sy));
		float[] d = new float[2];
		float x = sx, y = sy;
		boolean wet = false, arrived = false;
		for (int i = 0; i < 3000 && !arrived; i++) {
			if (!fl.dir(x, y, d)) break;
			x += d[0] * 2;
			y += d[1] * 2;
			if (!NavAreas.allowedAt(m, x, y, land)) wet = true;
			arrived = Math.hypot(50 - x, 350 - y) < 3;
		}
		check(arrived && !wet, "a land walker crosses only on the bridge (arrived " + arrived + ", wet " + wet + ")");
		check(NavAreas.area(m, fw.targetCell) == 1, "a boat sent to land stops at the nearest water cell");
		check(fw.reachable(100, 200) && fw.distance(100, 200) >= 0, "boat moves inside the river");
		FlowField old = new FlowField(m, 50, 350, land);
		NavAreas.setAt(m, 310, 190, 1);
		check(old.stale(), "changing an area makes maps stale");
		NavAreas.setRect(m, 300, 180, 320, 220, 1);
		check(!new FlowField(m, 50, 350, land).reachable(sx, sy), "bridge removed: land cannot cross");
		NavGrid big = new NavGrid(NavGrid.SQUARE, 0, 0, 2000, 2000, 10, 10);
		long t0 = System.nanoTime();
		for (int i = 0; i < 10; i++) new FlowField(big, 5, 5);
		System.out.println("field of 40000 cells: " + (System.nanoTime() - t0) / 10000000 + " ms");
		System.out.println(fails == 0 ? "FLOW OK (" + checks + " checks)" : "FAILED " + fails);
		System.exit(fails == 0 ? 0 : 1);
	}
}
