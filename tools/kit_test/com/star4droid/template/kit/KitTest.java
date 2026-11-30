package com.star4droid.template.kit;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;

import java.util.ArrayList;

/** Headless checks of the general kit (no GL): tags, searches, lists and maps, signals, states, fixed step, random, commands, crowds. */
public class KitTest {
	static int fails;

	static void ok(boolean c, String what) {
		if (!c) { fails++; System.out.println("FAIL " + what); } else System.out.println("ok   " + what);
	}

	public static class Def {
		public String Tags = "";
	}

	static class It extends Actor implements PlayerItem {
		final Def def = new Def();
		boolean dead;

		It(String name, float x, float y, String tags) {
			setName(name);
			setPosition(x, y);
			def.Tags = tags;
		}

		public Actor getActor() { return this; }
		public com.badlogic.gdx.physics.box2d.Body getBody() { return null; }
		public Object getProperties() { return def; }
	}

	static final ArrayList<PlayerItem> ITEMS = new ArrayList<PlayerItem>();

	static It add(String name, float x, float y, String tags) {
		It i = new It(name, x, y, tags);
		ITEMS.add(i);
		return i;
	}

	/** Runs the scene for some seconds in frames of 1/60 s. */
	static void run(StageImp s, float seconds) {
		int n = Math.round(seconds * 60);
		for (int i = 0; i < n; i++) Kit.update(s, 1f / 60f, true);
	}

	public static void main(String[] a) throws Exception {
		Kit.source = new Kit.Source() {
			public ArrayList<PlayerItem> items(StageImp stage) { return new ArrayList<PlayerItem>(ITEMS); }
			public boolean alive(PlayerItem item) { return !((It) item).dead; }
		};
		String role = a.length > 0 ? a[0] : "";
		if (role.equals("phone")) { phone(a); return; }
		StageImp s = new StageImp();
		StageImp.only = s;
		Kit.attach(s); // what the engine does when a scene is created

		// ---- tags and searches
		It tower = add("tower", 0, 0, "blue, building");
		It e1 = add("e1", 100, 0, "red"), e2 = add("e2", 30, 40, "red,flying"), e3 = add("e3", -400, 0, "red"), coin = add("coin", 10, 0, "coin");
		ok(Kit.hasTag(e2, "flying") && Kit.hasTag(tower, "building") && !Kit.hasTag(e1, "flying"), "tags from the Tags property");
		ok(Kit.tagsOf(e2).equals("flying,red"), "tags as text: " + Kit.tagsOf(e2));
		ok(Kit.count("red") == 3 && Kit.count("") == 5 && Kit.count("nobody") == 0, "count by tag");
		ok(Kit.nearestTo(tower, "red", 0) == e2, "nearest of a tag (any distance)");
		ok(Kit.nearestTo(tower, "red", 45) == null && Kit.nearestTo(tower, "red", 50) == e2, "nearest within a range (50 reaches, 45 does not)");
		ok(Kit.nearest("red", -390, 5, 100, null) == e3, "nearest to a point");
		ok(Kit.nearest("red", 30, 40, 0, e2) == e1, "nearest leaves the excepted element out");
		Kit.addTag(coin, "red");
		ok(Kit.nearestTo(tower, "red", 0) == coin, "a tag added while playing is found at once");
		Kit.removeTag(coin, "red");
		ok(Kit.nearestTo(tower, "red", 0) == e2, "a removed tag is gone at once");
		KList c = Kit.inCircle("red", 0, 0, 120);
		ok(c.size() == 2 && c.get(0) == e2 && c.get(1) == e1, "in circle, closest first");
		ok(Kit.inRect("red", 50, 50, -500, -10).size() == 2, "in box (corners in any order)");
		ok(Kit.onLine("red", 0, 0, 200, 0, 5).size() == 1 && Kit.onLine("red", 0, 0, 200, 0, 60).size() == 2, "on a line with a width");
		e1.dead = true;
		ok(Kit.count("red") == 2 && Kit.nearest("red", 100, 0, 10, null) == null, "destroyed elements are never returned");
		e1.dead = false;

		// ---- many elements: a search must not look at all of them
		for (int i = 0; i < 2000; i++) add("u" + i, (i % 50) * 40, (i / 50) * 40 + 1000, "unit");
		Kit.update(s, 1f / 60f, true);
		long t0 = System.nanoTime();
		int found = 0;
		for (int i = 0; i < 2000; i++) if (Kit.nearest("unit", (i % 50) * 40 + 3, (i / 50) * 40 + 1003, 100, null) != null) found++;
		double ms = (System.nanoTime() - t0) / 1e6;
		System.out.println("     2000 searches among 2000 elements: " + String.format("%.1f", ms) + " ms");
		ok(found == 2000 && ms < 400, "every unit finds its neighbour, fast");

		// ---- crowds
		ITEMS.clear();
		for (int i = 0; i < 30; i++) add("m" + i, 500 + (i % 3), 500 + (i % 2), "mob");
		for (int k = 0; k < 200; k++) { Kit.keepApart("mob", 20, 0.5f); Kit.update(s, 1f / 60f, true); }
		float min = 1e9f;
		for (int i = 0; i < 30; i++) for (int j = i + 1; j < 30; j++) {
			float dx = ITEMS.get(i).getActor().getX() - ITEMS.get(j).getActor().getX(), dy = ITEMS.get(i).getActor().getY() - ITEMS.get(j).getActor().getY();
			min = Math.min(min, (float) Math.sqrt(dx * dx + dy * dy));
		}
		ok(min > 17, "30 elements on one spot end up apart (closest pair " + String.format("%.1f", min) + " of 20)");

		// ---- lists and maps
		KList l = Kit.list();
		Kit.listAdd(l, 5); Kit.listAdd(l, 2f); Kit.listAdd(l, "9"); Kit.listInsert(l, 1, 7);
		ok(Kit.listSize(l) == 4 && Kit.listNumber(l, 1) == 7 && Kit.listNumber(l, 4) == 9 && Kit.listNumber(l, 9) == 0, "list: add, insert, read (positions start at 1)");
		ok(Kit.listHas(l, 2) && Kit.listFind(l, 2.0) == 3 && !Kit.listHas(l, 3), "list: 2 and 2.0 are the same value");
		Kit.listSort(l, false);
		ok(Kit.listNumber(l, 1) == 2 && Kit.listText(l, 2).equals("5"), "list: sort");
		Kit.listRemove(l, 5); Kit.listRemoveAt(l, 1); Kit.listSet(l, 1, tower);
		ok(Kit.listSize(l) == 2 && Kit.listItem(l, 1) == tower && Kit.listItem(l, 2) == null, "list: remove, replace, elements");
		int turns = 0;
		for (Object o : Kit.copy(l)) { Kit.listClear(l); turns++; }
		ok(turns == 2 && Kit.listSize(l) == 0 && Kit.listSize("not a list") == 0 && Kit.listSize(null) == 0, "for each survives changes; a wrong value counts as an empty list");
		KMap m = Kit.map();
		Kit.mapPut(m, "gold", 100); Kit.mapAdd(m, "gold", -30); Kit.mapAdd(m, "wood", 5);
		ok(Kit.mapNumber(m, "gold") == 70 && Kit.mapNumber(m, "wood") == 5 && Kit.mapNumber(m, "stone") == 0 && Kit.mapHas(m, "wood") && Kit.mapNames(m).size() == 2, "map: put, change, read");
		ok(Kit.text(3f).equals("3") && Kit.text(2.5f).equals("2.5") && Kit.number("4.5") == 4.5f && Kit.number("x") == 0, "numbers and texts convert");

		// ---- signals and states
		s.log.clear();
		Kit.send("alarm", 3, null, null);
		Kit.send("hit", "hard", null, tower);
		ok(s.log.toString().equals("[signal alarm 3 -, signal hit hard tower]"), "signals reach the scene: " + s.log);
		s.log.clear();
		Kit.setState(tower, "idle"); Kit.setState(tower, "idle"); run(s, 0.5f); Kit.setState(tower, "shoot");
		ok(s.log.toString().equals("[state tower >idle, state tower idle>shoot]") && Kit.isState(tower, "shoot") && Kit.stateTime(tower) == 0, "states: the event runs only on a real change");
		run(s, 1f);
		ok(Math.abs(Kit.stateTime(tower) - 1f) < 0.02f, "seconds in a state");

		// ---- fixed step: the same count whatever the frame rate
		s.log.clear();
		Kit.setStepRate(30);
		for (int i = 0; i < 20; i++) Kit.update(s, 0.1f, true);    // 2 s at 10 frames per second
		int slow = Kit.step();
		for (int i = 0; i < 240; i++) Kit.update(s, 1f / 120f, true); // 2 s at 120 frames per second
		ok(Math.abs(slow - 60) <= 1 && Math.abs(Kit.step() - 120) <= 1, "30 steps per second at 10 fps and at 120 fps (" + slow + ", " + (Kit.step() - slow) + ")");

		// ---- random: a seed repeats, and stays inside its range
		Kit.seed(42);
		float r1 = Kit.random(0, 1); int i1 = Kit.randomInt(1, 6);
		Kit.seed(42);
		ok(Kit.random(0, 1) == r1 && Kit.randomInt(1, 6) == i1, "the same seed gives the same numbers");
		boolean in = true; int[] seen = new int[7];
		for (int i = 0; i < 6000; i++) { float v = Kit.random(-2, 3); int d = Kit.randomInt(1, 6); in &= v >= -2 && v < 3 && d >= 1 && d <= 6; seen[d]++; }
		boolean even = true;
		for (int d = 1; d <= 6; d++) even &= seen[d] > 850 && seen[d] < 1150;
		ok(in && even, "random numbers stay in range and are spread evenly");

		// ---- commands alone: they run "delay" steps later, in order
		s.log.clear();
		int at = Kit.step();
		Kit.command("move", "1,2"); Kit.command("stop", "");
		run(s, 0.5f);
		ArrayList<String> cmds = new ArrayList<String>();
		for (String x : s.log) if (x.startsWith("cmd")) cmds.add(x);
		ok(cmds.toString().equals("[cmd " + (at + 3) + " p1 move 1,2, cmd " + (at + 3) + " p1 stop ]"), "commands alone: " + cmds);

		System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
		System.exit(fails == 0 ? 0 : 1);
	}

	// ------------------------------------------------------------------ one phone of the network test (its own class loader)

	static StageImp stage;

	/** Called through reflection by KitNetTest: set up this "phone". */
	public static void phone(String[] a) {
		Kit.source = new Kit.Source() {
			public ArrayList<PlayerItem> items(StageImp st) { return new ArrayList<PlayerItem>(); }
			public boolean alive(PlayerItem item) { return true; }
		};
		stage = new StageImp();
		StageImp.only = stage;
		Kit.attach(stage);
		Kit.setStepRate(30);
	}

	public static void frame(float dt) { Kit.update(stage, dt, true); }
	public static void command(String name, String data) { Kit.command(name, data); }
	public static void deliver(String name, String data, int from) { Kit.netMessage(stage, name, data, from); }
	public static int step() { return Kit.step(); }
	public static float roll() { return Kit.random(0, 1000); }
	public static void check(float v) { Kit.checkSame(v); }
	public static String log() { StringBuilder b = new StringBuilder(); for (String x : stage.log) if (!x.startsWith("step")) b.append(x).append('\n'); return b.toString(); }
}
