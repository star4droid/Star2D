package com.star4droid.template.kit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.nav.Nav;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.WeakHashMap;

/**
 * General building blocks for bigger games, for blocks and scripts: tags and fast searches by place, lists and maps,
 * signals between elements, a fixed step with repeatable random numbers, a named state per element, and "keep apart"
 * for crowds. Nothing here knows what a game is about: a "tag" is any word the user picks.
 * Units: editor pixels (y up) in 2D scenes, meters on the ground (x, z) in 3D scenes, like the Navigation blocks.
 *
 * <pre>
 * Kit.addTag(enemy, "red");
 * PlayerItem t = Kit.nearest("red", Kit.x(tower), Kit.y(tower), 300, tower);   // null when none is that close
 * KList near = Kit.inCircle("coin", 400, 300, 120);
 * Kit.send("alarm", "gate", null, guard);                                     // scene event "When a signal arrives"
 * </pre>
 */
public final class Kit {
	private Kit() {
	}

	private static final WeakHashMap<StageImp, KitWorld> WORLDS = new WeakHashMap<StageImp, KitWorld>();
	private static StageImp last;

	/** The kit state of a scene (created on first use). null only before any scene runs. */
	public static synchronized KitWorld world(StageImp stage) {
		if (stage == null) stage = last;
		if (stage == null) return null;
		KitWorld w = WORLDS.get(stage);
		if (w == null) {
			w = new KitWorld(stage);
			WORLDS.put(stage, w);
		}
		return w;
	}

	private static KitWorld worldOf(PlayerItem item) {
		StageImp s = item == null ? null : StageImp.of(item);
		return world(s);
	}

	/** Engine: a scene was created (touch gestures listen from here on). */
	public static void attach(StageImp stage) {
		last = stage;
		try {
			if (stage.multiplexer != null) stage.multiplexer.addProcessor(0, KitGestures.detector(stage));
		} catch (Throwable t) {
			log("gestures: " + t);
		}
	}

	/** Engine: once per frame from the running scene (after physics, before OnStep). */
	public static void update(StageImp stage, float dt, boolean playing) {
		last = stage;
		KitWorld w;
		synchronized (Kit.class) {
			w = WORLDS.get(stage);
		}
		if (w != null) w.update(dt, playing); // a scene that never used the kit costs nothing here
	}

	/** Engine: the scene closed. */
	public static synchronized void dispose(StageImp stage) {
		WORLDS.remove(stage);
		if (last == stage) last = null;
	}

	static void log(String m) {
		try {
			if (Gdx.app != null) Gdx.app.error("Star2D", m);
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ places

	/** Center of an element: x in px (2D) or meters (3D). */
	public static float x(PlayerItem item) {
		return item == null ? 0 : Nav.xOf(item);
	}

	/** Center of an element: y in px (2D); its z on the ground in 3D. */
	public static float y(PlayerItem item) {
		return item == null ? 0 : Nav.yOf(item);
	}

	// ------------------------------------------------------------------ tags

	/** Adds a tag (any word) to an element. An element can have many; the "Tags" property gives the ones it starts with. */
	public static void addTag(PlayerItem item, String tag) {
		KitWorld w = worldOf(item);
		if (w != null) w.tag(item, tag, true);
	}

	public static void removeTag(PlayerItem item, String tag) {
		KitWorld w = worldOf(item);
		if (w != null) w.tag(item, tag, false);
	}

	public static boolean hasTag(PlayerItem item, String tag) {
		KitWorld w = worldOf(item);
		return w != null && w.has(item, tag);
	}

	/** The tags of an element as text: "enemy,flying". */
	public static String tagsOf(PlayerItem item) {
		KitWorld w = worldOf(item);
		return w == null ? "" : w.tagsText(item);
	}

	// ------------------------------------------------------------------ searches

	/** Every element with the tag ("" = every element that has any tag). A new list each time. */
	public static KList withTag(String tag) {
		KitWorld w = world(null);
		return w == null ? new KList() : w.all(tag);
	}

	public static int count(String tag) {
		KitWorld w = world(null);
		return w == null ? 0 : w.count(tag);
	}

	/** The closest element with the tag to a point, not farther than range (0 = any distance). except is left out. null when none. */
	public static PlayerItem nearest(String tag, float x, float y, float range, PlayerItem except) {
		KitWorld w = world(null);
		return w == null ? null : w.nearest(tag, x, y, range, except);
	}

	/** The closest element with the tag to another element (never the element itself). */
	public static PlayerItem nearestTo(PlayerItem item, String tag, float range) {
		if (item == null) return null;
		KitWorld w = worldOf(item);
		return w == null ? null : w.nearest(tag, x(item), y(item), range, item);
	}

	/** Elements with the tag whose center is inside a circle, closest first. */
	public static KList inCircle(String tag, float x, float y, float radius) {
		KitWorld w = world(null);
		return w == null ? new KList() : w.circle(tag, x, y, radius);
	}

	public static int countInCircle(String tag, float x, float y, float radius) {
		KitWorld w = world(null);
		return w == null ? 0 : w.circle(tag, x, y, radius).size();
	}

	/** Elements with the tag whose center is inside a rectangle given by two opposite corners. */
	public static KList inRect(String tag, float x1, float y1, float x2, float y2) {
		KitWorld w = world(null);
		return w == null ? new KList() : w.rect(tag, x1, y1, x2, y2);
	}

	/** Elements with the tag that the straight line between two points passes within "width" of, from the first point on. */
	public static KList onLine(String tag, float x1, float y1, float x2, float y2, float width) {
		KitWorld w = world(null);
		return w == null ? new KList() : w.line(tag, x1, y1, x2, y2, width);
	}

	// ------------------------------------------------------------------ lists and maps

	public static KList list() {
		return new KList();
	}

	public static KMap map() {
		return new KMap();
	}

	public static void listAdd(Object list0, Object value) {
		KList list = asList(list0);
		if (list != null) list.add(value);
	}

	public static void listInsert(Object list0, float position, Object value) {
		KList list = asList(list0);
		if (list == null) return;
		int i = Math.max(0, Math.min(list.size(), Math.round(position) - 1));
		list.add(i, value);
	}

	public static void listRemove(Object list0, Object value) {
		KList list = asList(list0);
		if (list == null) return;
		int i = indexOf(list, value);
		if (i >= 0) list.remove(i);
	}

	public static void listRemoveAt(Object list0, float position) {
		KList list = asList(list0);
		if (list == null) return;
		int i = Math.round(position) - 1;
		if (i >= 0 && i < list.size()) list.remove(i);
	}

	public static void listSet(Object list0, float position, Object value) {
		KList list = asList(list0);
		if (list == null) return;
		int i = Math.round(position) - 1;
		if (i >= 0 && i < list.size()) list.set(i, value);
	}

	public static void listClear(Object list0) {
		KList list = asList(list0);
		if (list != null) list.clear();
	}

	public static int listSize(Object list0) {
		KList list = asList(list0);
		return list == null ? 0 : list.size();
	}

	public static Object listGet(Object list0, float position) {
		KList list = asList(list0);
		return list == null ? null : list.at(position);
	}

	/** The element at a position of a list (null when it is not an element or was destroyed). */
	public static PlayerItem listItem(Object list0, float position) {
		KList list = asList(list0);
		Object o = listGet(list, position);
		return o instanceof PlayerItem ? (PlayerItem) o : null;
	}

	public static float listNumber(Object list0, float position) {
		KList list = asList(list0);
		return number(listGet(list, position));
	}

	public static String listText(Object list0, float position) {
		KList list = asList(list0);
		return text(listGet(list, position));
	}

	public static boolean listHas(Object list0, Object value) {
		KList list = asList(list0);
		return list != null && indexOf(list, value) >= 0;
	}

	/** Position of a value in a list (1 = first), 0 when it is not there. */
	public static int listFind(Object list0, Object value) {
		KList list = asList(list0);
		return list == null ? 0 : indexOf(list, value) + 1;
	}

	private static int indexOf(KList list, Object value) {
		for (int i = 0; i < list.size(); i++) if (same(list.get(i), value)) return i;
		return -1;
	}

	/** Numbers compare by value (2 and 2.0 are the same), texts by text, elements by identity. */
	static boolean same(Object a, Object b) {
		if (a == b) return true;
		if (a == null || b == null) return false;
		if (a instanceof Number && b instanceof Number) return ((Number) a).doubleValue() == ((Number) b).doubleValue();
		if (a instanceof PlayerItem || b instanceof PlayerItem) return false;
		return a.equals(b) || String.valueOf(a).equals(String.valueOf(b));
	}

	/** Sorts numbers up (or texts by alphabet). */
	public static void listSort(Object list0, boolean descending) {
		KList list = asList(list0);
		if (list == null) return;
		Collections.sort(list, new Comparator<Object>() {
			@Override
			public int compare(Object a, Object b) {
				if (a instanceof Number && b instanceof Number) return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
				return text(a).compareTo(text(b));
			}
		});
		if (descending) Collections.reverse(list);
	}

	/** Sorts a list of elements by how far they are from a point, closest first. */
	public static void listSortByDistance(Object list0, final float x, final float y) {
		KList list = asList(list0);
		if (list == null) return;
		Collections.sort(list, new Comparator<Object>() {
			@Override
			public int compare(Object a, Object b) {
				return Float.compare(d2(a, x, y), d2(b, x, y));
			}
		});
	}

	private static float d2(Object o, float x, float y) {
		if (!(o instanceof PlayerItem)) return Float.MAX_VALUE;
		float dx = x((PlayerItem) o) - x, dy = y((PlayerItem) o) - y;
		return dx * dx + dy * dy;
	}

	public static void listShuffle(Object list0) {
		KList list = asList(list0);
		if (list == null) return;
		KitWorld w = world(null);
		for (int i = list.size() - 1; i > 0; i--) {
			int j = w == null ? (int) (Math.random() * (i + 1)) : w.randomInt(0, i);
			Object t = list.get(i);
			list.set(i, list.get(j));
			list.set(j, t);
		}
	}

	public static void mapPut(Object map0, String name, Object value) {
		KMap map = asMap(map0);
		if (map != null && name != null) map.put(name, value);
	}

	public static void mapAdd(Object map0, String name, float amount) {
		KMap map = asMap(map0);
		if (map != null && name != null) map.put(name, number(map.get(name)) + amount);
	}

	public static void mapRemove(Object map0, String name) {
		KMap map = asMap(map0);
		if (map != null) map.remove(name);
	}

	public static void mapClear(Object map0) {
		KMap map = asMap(map0);
		if (map != null) map.clear();
	}

	public static boolean mapHas(Object map0, String name) {
		KMap map = asMap(map0);
		return map != null && map.containsKey(name);
	}

	public static float mapNumber(Object map0, String name) {
		KMap map = asMap(map0);
		return map == null ? 0 : number(map.get(name));
	}

	public static String mapText(Object map0, String name) {
		KMap map = asMap(map0);
		return map == null ? "" : text(map.get(name));
	}

	public static PlayerItem mapItem(Object map0, String name) {
		KMap map = asMap(map0);
		Object o = map == null ? null : map.get(name);
		return o instanceof PlayerItem ? (PlayerItem) o : null;
	}

	public static int mapSize(Object map0) {
		KMap map = asMap(map0);
		return map == null ? 0 : map.size();
	}

	/** The names of a map as a list (to go through them with "for each"). */
	public static KList mapNames(Object map0) {
		KMap map = asMap(map0);
		KList l = new KList();
		if (map != null) l.addAll(map.keySet());
		return l;
	}

	/** Blocks hand over any value: only a real list / map is used, anything else counts as an empty one. */
	static KList asList(Object o) {
		return o instanceof KList ? (KList) o : null;
	}

	static KMap asMap(Object o) {
		return o instanceof KMap ? (KMap) o : null;
	}

	/** A copy of a list, safe to go through while the list itself changes ("for each"). Never null. */
	public static KList copy(Object list) {
		KList out = new KList();
		KList l = asList(list);
		if (l != null) out.addAll(l);
		return out;
	}

	public static float number(Object o) {
		if (o instanceof Number) return ((Number) o).floatValue();
		if (o instanceof Boolean) return ((Boolean) o) ? 1 : 0;
		if (o == null) return 0;
		try {
			return Float.parseFloat(String.valueOf(o).trim());
		} catch (Exception e) {
			return 0;
		}
	}

	public static String text(Object o) {
		if (o == null) return "";
		if (o instanceof PlayerItem) {
			String n = ((PlayerItem) o).getName();
			return n == null ? "" : n;
		}
		if (o instanceof Float || o instanceof Double) {
			double d = ((Number) o).doubleValue();
			if (d == Math.rint(d) && Math.abs(d) < 1e15) return String.valueOf((long) d);
		}
		return String.valueOf(o);
	}

	/** An element of a "for each" (or of a list / map), or null when the value is something else. */
	public static PlayerItem item(Object o) {
		return o instanceof PlayerItem ? (PlayerItem) o : null;
	}

	// ------------------------------------------------------------------ signals

	/**
	 * Tells the scene something happened: runs the scene event "When a signal arrives" with the name, the data, who sent
	 * it and who it is for (to = null: for everyone). Elements do not need to know each other, only the signal's name.
	 */
	public static void send(String name, Object data, PlayerItem from, PlayerItem to) {
		KitWorld w = to != null ? worldOf(to) : (from != null ? worldOf(from) : world(null));
		if (w != null) w.signal(name, text(data), from, to);
	}

	// ------------------------------------------------------------------ fixed step, random

	/** The scene event "Every fixed step" runs this many times per second from now on (0 = off), whatever the phone's speed. */
	public static void setStepRate(float perSecond) {
		KitWorld w = world(null);
		if (w != null) w.setRate(perSecond);
	}

	public static float stepRate() {
		KitWorld w = world(null);
		return w == null ? 0 : w.rate;
	}

	/** Number of the fixed step now (the first one is 1). */
	public static int step() {
		KitWorld w = world(null);
		return w == null ? 0 : w.tick;
	}

	/** Seconds one fixed step lasts (1 / rate). */
	public static float stepSeconds() {
		KitWorld w = world(null);
		return w == null || w.rate <= 0 ? 0 : 1f / w.rate;
	}

	/** Starts the scene's random numbers from a seed: the same seed gives the same numbers again (levels, replays, network play). */
	public static void seed(float seed) {
		KitWorld w = world(null);
		if (w != null) w.seed((long) seed);
	}

	/** A random number from min up to (not including) max, from the scene's seeded generator. */
	public static float random(float min, float max) {
		KitWorld w = world(null);
		return w == null ? min : w.random(min, max);
	}

	/** A random whole number from min to max (both included), from the scene's seeded generator. */
	public static int randomInt(float min, float max) {
		KitWorld w = world(null);
		return w == null ? Math.round(min) : w.randomInt(Math.round(min), Math.round(max));
	}

	/** True with the given chance in percent (30 = three times out of ten). */
	public static boolean chance(float percent) {
		return random(0, 100) < percent;
	}

	// ------------------------------------------------------------------ states

	/** Gives an element a named state ("idle", "walking"...). The scene event "When a state changes" runs when it changes. */
	public static void setState(PlayerItem item, String state) {
		KitWorld w = worldOf(item);
		if (w != null) w.state(item, state == null ? "" : state);
	}

	public static String stateOf(PlayerItem item) {
		KitWorld w = worldOf(item);
		return w == null ? "" : w.stateOf(item);
	}

	public static boolean isState(PlayerItem item, String state) {
		return stateOf(item).equals(state == null ? "" : state);
	}

	/** Seconds since the element entered its state. */
	public static float stateTime(PlayerItem item) {
		KitWorld w = worldOf(item);
		return w == null ? 0 : w.stateTime(item);
	}

	// ------------------------------------------------------------------ crowds

	/**
	 * Pushes the elements with the tag apart so that their centers stay at least "distance" from each other (call it every
	 * step). strength 0..1: 1 separates at once, 0.2 gently. Elements with a moving physics body are pushed by velocity.
	 */
	public static void keepApart(String tag, float distance, float strength) {
		KitWorld w = world(null);
		if (w != null) w.keepApart(tag, distance, strength);
	}

	// ------------------------------------------------------------------ commands (the same on every phone)

	/**
	 * Asks for something to happen on every phone in the same fixed step (scene event "When a command runs"). Alone on
	 * one phone it runs a few steps later too, so a game written with commands plays the same with or without a network.
	 * Needs a step rate (Set step rate).
	 */
	public static void command(String name, Object data) {
		KitWorld w = world(null);
		if (w != null) KitNet.command(w, name == null ? "" : name, text(data));
	}

	/** Steps a command waits before it runs everywhere (default 3; raise it on a slow network). */
	public static void setCommandDelay(float steps) {
		KitNet.delay = Math.max(1, Math.round(steps));
	}

	/**
	 * Compares a number that must be the same on every phone at this step (for example the sum of all positions). The host
	 * raises the scene event "When a phone is out of step" for a phone whose number differs.
	 */
	public static void checkSame(float value) {
		KitWorld w = world(null);
		if (w != null) KitNet.check(w, value);
	}

	/** Engine: a network message arrived; true when it was one of the kit's own (not shown to the game). */
	public static boolean netMessage(StageImp stage, String name, String data, int from) {
		if (name == null || name.length() == 0 || name.charAt(0) != KitNet.MARK) return false;
		KitWorld w = world(stage);
		if (w != null) KitNet.receive(w, name, data == null ? "" : data, from);
		return true;
	}

	// ------------------------------------------------------------------ touch gestures

	/** Where the last gesture was, in screen pixels (x from the left, y from the bottom). */
	public static float gestureScreenX() {
		return KitGestures.sx;
	}

	public static float gestureScreenY() {
		return KitGestures.sy;
	}

	/** How many fingers touch the screen now. */
	public static int fingers() {
		int n = 0;
		try {
			for (int i = 0; i < 10; i++) if (Gdx.input.isTouched(i)) n++;
		} catch (Throwable ignored) {
		}
		return n;
	}

	// ------------------------------------------------------------------ helpers shared with KitWorld

	/** Tests only: stands in for the stage's actor lists (a scene2d Stage needs OpenGL). */
	interface Source {
		ArrayList<PlayerItem> items(StageImp stage);

		boolean alive(PlayerItem item);
	}

	static Source source;

	static ArrayList<PlayerItem> items(StageImp stage) {
		if (source != null) return source.items(stage);
		ArrayList<PlayerItem> out = new ArrayList<PlayerItem>();
		try {
			if (stage.GameStage != null) for (Actor a : stage.GameStage.getActors()) if (a instanceof PlayerItem) out.add((PlayerItem) a);
			if (stage.UiStage != null && stage.UiStage != stage.GameStage) for (Actor a : stage.UiStage.getActors()) if (a instanceof PlayerItem) out.add((PlayerItem) a);
		} catch (Throwable ignored) {
		}
		return out;
	}

	static HashSet<String> parseTags(String text) {
		HashSet<String> out = new HashSet<String>();
		if (text == null) return out;
		for (String t : text.split("[,;]")) {
			t = t.trim();
			if (t.length() > 0) out.add(t);
		}
		return out;
	}

	static <K, V> V getOr(HashMap<K, V> m, K k, V def) {
		V v = m.get(k);
		return v == null ? def : v;
	}
}
