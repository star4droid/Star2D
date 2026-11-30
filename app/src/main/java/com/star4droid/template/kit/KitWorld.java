package com.star4droid.template.kit;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.d3.Object3D;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.WeakHashMap;

/** The kit state of one scene: tags and their place index, signals, the fixed step, random numbers, states. Engine side of {@link Kit}. */
public final class KitWorld {
	final StageImp stage;

	KitWorld(StageImp stage) {
		this.stage = stage;
		seed(0); // the same start on every phone until the game picks a seed
	}

	// ------------------------------------------------------------------ tags and the place index

	private final WeakHashMap<PlayerItem, HashSet<String>> tags = new WeakHashMap<PlayerItem, HashSet<String>>();

	static final class Entry {
		PlayerItem item;
		float x, y;
		HashSet<String> tags;
	}

	private final ArrayList<Entry> entries = new ArrayList<Entry>();
	private final HashMap<String, ArrayList<Entry>> byTag = new HashMap<String, ArrayList<Entry>>();
	private final HashMap<Long, ArrayList<Entry>> cells = new HashMap<Long, ArrayList<Entry>>();
	private int frame = 1, indexFrame = -1;
	private boolean dirty = true;
	private float cell = 128;

	private HashSet<String> tagsOf(PlayerItem item) {
		HashSet<String> t = tags.get(item);
		if (t == null) {
			String text = "";
			try {
				Object def = item.getProperties();
				if (def != null) {
					Object v = def.getClass().getField("Tags").get(def);
					if (v != null) text = v.toString();
				}
			} catch (Throwable ignored) {
			}
			t = Kit.parseTags(text);
			tags.put(item, t);
		}
		return t;
	}

	void tag(PlayerItem item, String tag, boolean add) {
		if (item == null || tag == null) return;
		tag = tag.trim();
		if (tag.length() == 0) return;
		HashSet<String> t = tagsOf(item);
		if (add ? t.add(tag) : t.remove(tag)) dirty = true;
	}

	boolean has(PlayerItem item, String tag) {
		return item != null && tag != null && tagsOf(item).contains(tag.trim());
	}

	String tagsText(PlayerItem item) {
		if (item == null) return "";
		ArrayList<String> l = new ArrayList<String>(tagsOf(item));
		Collections.sort(l);
		StringBuilder b = new StringBuilder();
		for (String s : l) b.append(b.length() == 0 ? "" : ",").append(s);
		return b.toString();
	}

	static boolean alive(PlayerItem it) {
		if (Kit.source != null) return Kit.source.alive(it);
		try {
			if (it instanceof Object3D) return !((Object3D) it).isDestroyed();
			return it.getActor().getStage() != null;
		} catch (Throwable t) {
			return false;
		}
	}

	private static long key(int cx, int cy) {
		return (((long) cx) << 32) ^ (cy & 0xffffffffL);
	}

	/** Places of the tagged elements, rebuilt at most once per frame (and after a tag changed). */
	private void index() {
		if (indexFrame == frame && !dirty) return;
		indexFrame = frame;
		dirty = false;
		entries.clear();
		byTag.clear();
		cells.clear();
		cell = stage.is3D() ? 4f : 128f;
		for (PlayerItem it : Kit.items(stage)) {
			HashSet<String> t = tagsOf(it);
			if (t.isEmpty() || !alive(it)) continue;
			Entry e = new Entry();
			e.item = it;
			e.tags = t;
			e.x = Kit.x(it);
			e.y = Kit.y(it);
			entries.add(e);
			for (String s : t) {
				ArrayList<Entry> l = byTag.get(s);
				if (l == null) {
					l = new ArrayList<Entry>();
					byTag.put(s, l);
				}
				l.add(e);
			}
			long k = key((int) Math.floor(e.x / cell), (int) Math.floor(e.y / cell));
			ArrayList<Entry> c = cells.get(k);
			if (c == null) {
				c = new ArrayList<Entry>();
				cells.put(k, c);
			}
			c.add(e);
		}
	}

	private ArrayList<Entry> tagged(String tag) {
		index();
		if (tag == null || tag.trim().length() == 0) return entries;
		ArrayList<Entry> l = byTag.get(tag.trim());
		return l == null ? new ArrayList<Entry>() : l;
	}

	private static boolean match(Entry e, String tag) {
		return tag == null || tag.length() == 0 || e.tags.contains(tag);
	}

	KList all(String tag) {
		KList out = new KList();
		for (Entry e : tagged(tag)) if (alive(e.item)) out.add(e.item);
		return out;
	}

	int count(String tag) {
		int n = 0;
		for (Entry e : tagged(tag)) if (alive(e.item)) n++;
		return n;
	}

	/** Entries whose cell touches the box (all tagged ones when the box is huge compared with what is in the scene). */
	private void near(float x1, float y1, float x2, float y2, String tag, ArrayList<Entry> out) {
		index();
		int cx1 = (int) Math.floor(x1 / cell), cx2 = (int) Math.floor(x2 / cell), cy1 = (int) Math.floor(y1 / cell), cy2 = (int) Math.floor(y2 / cell);
		long n = (long) (cx2 - cx1 + 1) * (cy2 - cy1 + 1);
		if (n > Math.max(64, cells.size())) {
			for (Entry e : tagged(tag)) if (e.x >= x1 && e.x <= x2 && e.y >= y1 && e.y <= y2) out.add(e);
			return;
		}
		for (int cx = cx1; cx <= cx2; cx++)
			for (int cy = cy1; cy <= cy2; cy++) {
				ArrayList<Entry> c = cells.get(key(cx, cy));
				if (c == null) continue;
				for (Entry e : c) if (match(e, tag)) out.add(e);
			}
	}

	private final ArrayList<Entry> scratch = new ArrayList<Entry>();

	PlayerItem nearest(String tag, float x, float y, float range, PlayerItem except) {
		tag = tag == null ? "" : tag.trim();
		ArrayList<Entry> pool;
		if (range > 0) {
			scratch.clear();
			near(x - range, y - range, x + range, y + range, tag, scratch);
			pool = scratch;
		} else pool = tagged(tag);
		float best = range > 0 ? range * range : Float.MAX_VALUE;
		PlayerItem found = null;
		for (Entry e : pool) {
			if (e.item == except) continue;
			float dx = e.x - x, dy = e.y - y, d = dx * dx + dy * dy;
			if (d <= best && alive(e.item)) {
				best = d;
				found = e.item;
			}
		}
		return found;
	}

	KList circle(String tag, final float x, final float y, float radius) {
		tag = tag == null ? "" : tag.trim();
		scratch.clear();
		near(x - radius, y - radius, x + radius, y + radius, tag, scratch);
		ArrayList<Entry> in = new ArrayList<Entry>();
		float r2 = radius * radius;
		for (Entry e : scratch) {
			float dx = e.x - x, dy = e.y - y;
			if (dx * dx + dy * dy <= r2 && alive(e.item)) in.add(e);
		}
		Collections.sort(in, new Comparator<Entry>() {
			@Override
			public int compare(Entry a, Entry b) {
				float da = (a.x - x) * (a.x - x) + (a.y - y) * (a.y - y), db = (b.x - x) * (b.x - x) + (b.y - y) * (b.y - y);
				return Float.compare(da, db);
			}
		});
		KList out = new KList();
		for (Entry e : in) out.add(e.item);
		return out;
	}

	KList rect(String tag, float x1, float y1, float x2, float y2) {
		tag = tag == null ? "" : tag.trim();
		float ax = Math.min(x1, x2), bx = Math.max(x1, x2), ay = Math.min(y1, y2), by = Math.max(y1, y2);
		scratch.clear();
		near(ax, ay, bx, by, tag, scratch);
		KList out = new KList();
		for (Entry e : scratch) if (e.x >= ax && e.x <= bx && e.y >= ay && e.y <= by && alive(e.item)) out.add(e.item);
		return out;
	}

	KList line(String tag, final float x1, final float y1, float x2, float y2, float width) {
		tag = tag == null ? "" : tag.trim();
		float w = Math.max(0, width);
		scratch.clear();
		near(Math.min(x1, x2) - w, Math.min(y1, y2) - w, Math.max(x1, x2) + w, Math.max(y1, y2) + w, tag, scratch);
		float vx = x2 - x1, vy = y2 - y1, len2 = vx * vx + vy * vy;
		ArrayList<Entry> in = new ArrayList<Entry>();
		for (Entry e : scratch) {
			float t = len2 <= 0 ? 0 : ((e.x - x1) * vx + (e.y - y1) * vy) / len2;
			t = Math.max(0, Math.min(1, t));
			float px = x1 + vx * t - e.x, py = y1 + vy * t - e.y;
			if (px * px + py * py <= w * w && alive(e.item)) in.add(e);
		}
		Collections.sort(in, new Comparator<Entry>() {
			@Override
			public int compare(Entry a, Entry b) {
				float da = (a.x - x1) * (a.x - x1) + (a.y - y1) * (a.y - y1), db = (b.x - x1) * (b.x - x1) + (b.y - y1) * (b.y - y1);
				return Float.compare(da, db);
			}
		});
		KList out = new KList();
		for (Entry e : in) out.add(e.item);
		return out;
	}

	// ------------------------------------------------------------------ crowds

	void keepApart(String tag, float distance, float strength) {
		if (distance <= 0) return;
		strength = Math.max(0, Math.min(1, strength));
		ArrayList<Entry> list = new ArrayList<Entry>(tagged(tag));
		int n = list.size();
		if (n < 2) return;
		float[] px = new float[n], py = new float[n];
		HashMap<Long, ArrayList<Integer>> grid = new HashMap<Long, ArrayList<Integer>>();
		for (int i = 0; i < n; i++) {
			Entry e = list.get(i);
			long k = key((int) Math.floor(e.x / distance), (int) Math.floor(e.y / distance));
			ArrayList<Integer> c = grid.get(k);
			if (c == null) {
				c = new ArrayList<Integer>();
				grid.put(k, c);
			}
			c.add(i);
		}
		float d2 = distance * distance;
		for (int i = 0; i < n; i++) {
			Entry a = list.get(i);
			int cx = (int) Math.floor(a.x / distance), cy = (int) Math.floor(a.y / distance);
			for (int ox = -1; ox <= 1; ox++)
				for (int oy = -1; oy <= 1; oy++) {
					ArrayList<Integer> c = grid.get(key(cx + ox, cy + oy));
					if (c == null) continue;
					for (int j : c) {
						if (j <= i) continue;
						Entry b = list.get(j);
						float dx = b.x - a.x, dy = b.y - a.y, dd = dx * dx + dy * dy;
						if (dd >= d2) continue;
						float d = (float) Math.sqrt(dd);
						if (d < 1e-4f) { // exactly on top of each other: a direction that depends only on their order
							dx = ((i * 31 + j * 17) % 7) - 3;
							dy = ((i * 13 + j * 29) % 5) - 2;
							if (dx == 0 && dy == 0) dx = 1;
							d = (float) Math.sqrt(dx * dx + dy * dy);
						}
						float push = (distance - Math.min(d, distance)) * 0.5f * strength;
						float ux = dx / d, uy = dy / d;
						px[i] -= ux * push;
						py[i] -= uy * push;
						px[j] += ux * push;
						py[j] += uy * push;
					}
				}
		}
		for (int i = 0; i < n; i++) {
			if (px[i] == 0 && py[i] == 0) continue;
			nudge(list.get(i), px[i], py[i]);
		}
		dirty = true; // the places moved: the next search reads them again
	}

	private void nudge(Entry e, float dx, float dy) {
		PlayerItem it = e.item;
		try {
			if (it instanceof Object3D) {
				((Object3D) it).move(dx, 0, dy);
				return;
			}
			Body b = null;
			try {
				b = it.getBody();
			} catch (Throwable ignored) {
			}
			if (b != null && b.getType() == BodyDef.BodyType.DynamicBody) {
				// a moving body is pushed by speed (so walls still stop it): world units are px * 0.25
				b.setLinearVelocity(b.getLinearVelocity().x + dx * 0.25f * 10f, b.getLinearVelocity().y + dy * 0.25f * 10f);
			} else if (b != null) {
				b.setTransform(b.getPosition().x + dx * 0.25f, b.getPosition().y + dy * 0.25f, b.getAngle());
			} else it.getActor().moveBy(dx, dy);
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ signals

	private int signalDepth;

	void signal(String name, String data, PlayerItem from, PlayerItem to) {
		if (signalDepth > 24) {
			Kit.log("signal \"" + name + "\": too many signals inside each other (a loop?)");
			return;
		}
		signalDepth++;
		try {
			stage.onSignal(name == null ? "" : name, data, from, to);
		} catch (RuntimeException e) {
			Kit.log("onSignal: " + e);
		} finally {
			signalDepth--;
		}
	}

	// ------------------------------------------------------------------ states

	private final WeakHashMap<PlayerItem, Object[]> states = new WeakHashMap<PlayerItem, Object[]>();
	float time;

	void state(PlayerItem item, String state) {
		if (item == null) return;
		Object[] s = states.get(item);
		String old = s == null ? "" : (String) s[0];
		if (old.equals(state)) return;
		states.put(item, new Object[]{state, time});
		try {
			stage.onStateChanged(item, state, old);
		} catch (RuntimeException e) {
			Kit.log("onStateChanged: " + e);
		}
	}

	String stateOf(PlayerItem item) {
		Object[] s = item == null ? null : states.get(item);
		return s == null ? "" : (String) s[0];
	}

	float stateTime(PlayerItem item) {
		Object[] s = item == null ? null : states.get(item);
		return s == null ? 0 : time - (Float) s[1];
	}

	// ------------------------------------------------------------------ random (the same numbers on every phone)

	long rngState, seed0;

	void seed(long seed) {
		seed0 = seed;
		rngState = seed * 0x9E3779B97F4A7C15L + 0x632BE59BD9B4E019L;
		if (rngState == 0) rngState = 1;
	}

	private long nextLong() {
		long x = rngState;
		x ^= x << 13;
		x ^= x >>> 7;
		x ^= x << 17;
		rngState = x;
		return x;
	}

	float random(float min, float max) {
		// 24 bits: exactly representable in a float on every device
		float u = ((nextLong() >>> 40) & 0xFFFFFF) / 16777216f;
		return min + (max - min) * u;
	}

	int randomInt(int min, int max) {
		if (max < min) {
			int t = min;
			min = max;
			max = t;
		}
		long span = (long) max - min + 1;
		long r = (nextLong() >>> 1) % span;
		return (int) (min + r);
	}

	// ------------------------------------------------------------------ fixed step

	float rate, acc;
	int tick;
	final ArrayList<String[]> commands = new ArrayList<String[]>();

	void setRate(float perSecond) {
		rate = perSecond <= 0 ? 0 : Math.min(240, perSecond);
		acc = 0;
	}

	void update(float dt, boolean playing) {
		frame++;
		if (!playing) return;
		time += dt;
		if (rate <= 0) return;
		KitNet.frame(this);
		acc += Math.min(dt, 0.25f);
		float step = 1f / rate;
		int done = 0;
		// a phone that fell behind the host catches up faster than real time
		int max = KitNet.behind(this) > 2 ? 12 : 5;
		while (done < max && (acc >= step || KitNet.behind(this) > 2)) {
			if (!KitNet.canStep(this)) {
				acc = Math.min(acc, step); // waiting for the host: do not pile up time
				break;
			}
			acc = Math.max(0, acc - step);
			tick++;
			done++;
			KitNet.step(this);
			runCommands();
			try {
				stage.onFixedStep(tick);
			} catch (RuntimeException e) {
				Kit.log("onFixedStep: " + e);
			}
		}
		if (done == max && acc > step * 2) acc = step; // a very slow frame: skip time rather than freeze
	}

	/** A command to run at a step. {tick, player, name, data, seq}. Kept in the order the host numbered them. */
	void schedule(int atTick, int player, String name, String data, int seq) {
		for (String[] c : commands) if (seq > 0 && c[4].equals(String.valueOf(seq))) return; // already here (backlog + live)
		commands.add(new String[]{String.valueOf(atTick), String.valueOf(player), name, data, String.valueOf(seq)});
	}

	private void runCommands() {
		if (commands.isEmpty()) return;
		ArrayList<String[]> due = new ArrayList<String[]>();
		for (int i = 0; i < commands.size(); i++) {
			String[] c = commands.get(i);
			if (Integer.parseInt(c[0]) <= tick) {
				due.add(c);
				commands.remove(i--);
			}
		}
		Collections.sort(due, new Comparator<String[]>() {
			@Override
			public int compare(String[] a, String[] b) {
				int t = Integer.parseInt(a[0]) - Integer.parseInt(b[0]);
				return t != 0 ? t : Integer.parseInt(a[4]) - Integer.parseInt(b[4]);
			}
		});
		for (String[] c : due) {
			try {
				stage.onCommand(c[2], c[3], Integer.parseInt(c[1]), tick);
			} catch (RuntimeException e) {
				Kit.log("onCommand: " + e);
			}
		}
	}
}
