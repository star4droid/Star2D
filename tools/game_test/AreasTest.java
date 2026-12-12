import com.star4droid.template.nav.NavAreas;
import com.star4droid.template.nav.NavGrid;

/** Headless checks of the saved ground kinds of a Path grid (the "Areas" property). */
public class AreasTest {
	static int fails, checks;

	static void check(boolean ok, String what) {
		checks++;
		if (!ok) {
			fails++;
			System.out.println("FAIL " + what);
		}
	}

	public static void main(String[] a) {
		NavGrid g = new NavGrid(NavGrid.SQUARE, 0, 0, 400, 300, 10, 10); // 40 x 30
		check(NavAreas.encode(g).isEmpty(), "no areas = empty text");
		java.util.Random rnd = new java.util.Random(7);
		for (int i = 0; i < g.size(); i++) if (rnd.nextInt(3) == 0) NavAreas.set(g, i, rnd.nextInt(16));
		for (int i = 100; i < 260; i++) NavAreas.set(g, i, 12); // a long run of a two-digit area
		String text = NavAreas.encode(g);
		check(text.startsWith("a1:40,30:"), "header: " + text.substring(0, Math.min(12, text.length())));
		NavGrid h = new NavGrid(NavGrid.SQUARE, 0, 0, 400, 300, 10, 10);
		NavAreas.decode(h, text);
		boolean same = true;
		for (int i = 0; i < g.size(); i++) if (NavAreas.area(g, i) != NavAreas.area(h, i)) same = false;
		check(same, "round trip keeps every cell");
		check(NavAreas.encode(h).equals(text), "encoding again gives the same text");
		// another grid size: nearest cell
		NavGrid big = new NavGrid(NavGrid.SQUARE, 0, 0, 400, 300, 5, 5);
		NavGrid src = new NavGrid(NavGrid.SQUARE, 0, 0, 400, 300, 10, 10);
		NavAreas.setRect(src, 0, 0, 200, 300, 1);
		NavAreas.decode(big, NavAreas.encode(src));
		check(NavAreas.area(big, big.cellAt(50, 50)) == 1 && NavAreas.area(big, big.cellAt(350, 50)) == 0, "scaled onto a finer grid");
		// clearing and bad input
		long v = h.version;
		NavAreas.decode(h, "");
		boolean clear = true;
		for (int i = 0; i < h.size(); i++) if (NavAreas.area(h, i) != 0) clear = false;
		check(clear && h.version != v, "empty text clears and tells the walkers");
		NavAreas.decode(h, "a1:x,y:zz");
		NavAreas.decode(h, "a1:40,30:5");
		NavAreas.decode(h, "garbage");
		NavAreas.decode(null, text);
		check(true, "bad text does not throw");
		check(NavAreas.mask("0,2") == 5 && NavAreas.mask("") == -1, "mask");
		System.out.println(fails == 0 ? "AREAS OK (" + checks + " checks)" : fails + " FAILURES of " + checks);
		if (fails > 0) System.exit(1);
	}
}
