package com.star4droid.template.kit;

import com.star4droid.template.net.Net;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * Commands over the local network: every phone runs the same commands in the same fixed step. The host numbers the
 * steps: each step it tells the others its step number and the commands that will run "delay" steps later; the others
 * never step past the host, so every command is on every phone before its step comes. A phone that joins the scene late
 * asks the host for everything said so far. Uses the reliable, ordered messages of {@link Net}; their names start with a
 * mark the game never sees.
 */
final class KitNet {
	private KitNet() {
	}

	static final char MARK = '\u0001';
	private static final String BEAT = MARK + "kt", ASK = MARK + "kq", READY = MARK + "kr", BACKLOG = MARK + "kb", HASH = MARK + "kh", OUT = MARK + "ko";
	private static final String F = "\u0003", R = "\u0002";

	static int delay = 3;

	// host
	private static int seq;
	private static final ArrayList<String> history = new ArrayList<String>(), fresh = new ArrayList<String>();
	private static final HashMap<Integer, String> hostHashes = new HashMap<Integer, String>();
	// client
	private static int hostTick;
	private static boolean ready, asked;
	private static Object session; // the world the state above belongs to

	static boolean active() {
		try {
			return Net.isOnline();
		} catch (Throwable t) {
			return false;
		}
	}

	private static void reset(KitWorld w) {
		if (session == w) return;
		session = w;
		seq = 0;
		history.clear();
		fresh.clear();
		hostHashes.clear();
		hostTick = 0;
		ready = false;
		asked = false;
	}

	/** Once per frame: a phone that is not the host asks for what was said before it opened the scene. */
	static void frame(KitWorld w) {
		if (!active()) return;
		reset(w);
		if (!Net.isHost() && !asked) {
			asked = true;
			Net.sendToHost(READY, "");
		}
	}

	/** Steps this phone is behind the host (0 for the host, or alone). */
	static int behind(KitWorld w) {
		if (!active() || Net.isHost() || session != w) return 0;
		return ready ? Math.max(0, hostTick - w.tick) : 0;
	}

	static boolean canStep(KitWorld w) {
		if (!active() || Net.isHost()) return true;
		return session == w && ready && w.tick < hostTick;
	}

	/** After the step number grew, before its commands run: the host tells the others. */
	static void step(KitWorld w) {
		if (!active() || !Net.isHost()) return;
		reset(w);
		StringBuilder b = new StringBuilder().append(w.tick);
		for (String c : fresh) b.append(R).append(c);
		fresh.clear();
		Net.sendToAll(BEAT, b.toString());
	}

	static void command(KitWorld w, String name, String data) {
		name = clean(name);
		data = clean(data);
		if (!active()) {
			w.schedule(w.tick + delay, 1, name, data, 0);
			return;
		}
		reset(w);
		if (Net.isHost()) stamp(w, Net.myId(), name, data);
		else Net.sendToHost(ASK, name + F + data);
	}

	private static String clean(String s) {
		return s == null ? "" : s.replace(F, " ").replace(R, " ");
	}

	private static void stamp(KitWorld w, int player, String name, String data) {
		int at = w.tick + delay;
		seq++;
		String c = at + F + player + F + name + F + data + F + seq;
		history.add(c);
		fresh.add(c);
		w.schedule(at, player, name, data, seq);
	}

	private static void take(KitWorld w, String c) {
		String[] p = c.split(F, -1);
		if (p.length < 5) return;
		try {
			w.schedule(Integer.parseInt(p[0]), Integer.parseInt(p[1]), p[2], p[3], Integer.parseInt(p[4]));
		} catch (NumberFormatException ignored) {
		}
	}

	static void check(KitWorld w, float value) {
		if (!active()) return;
		reset(w);
		String v = Integer.toHexString(Float.floatToIntBits(value));
		if (Net.isHost()) {
			hostHashes.put(w.tick, v);
			if (hostHashes.size() > 900) hostHashes.remove(w.tick - 900);
		} else Net.sendToHost(HASH, w.tick + F + v);
	}

	static void receive(KitWorld w, String name, String data, int from) {
		reset(w);
		if (name.equals(BEAT)) {
			if (Net.isHost()) return;
			String[] parts = data.split(R, -1);
			try {
				hostTick = Math.max(hostTick, Integer.parseInt(parts[0]));
			} catch (NumberFormatException e) {
				return;
			}
			for (int i = 1; i < parts.length; i++) take(w, parts[i]);
		} else if (name.equals(ASK)) {
			if (!Net.isHost()) return;
			String[] p = data.split(F, -1);
			stamp(w, from, p[0], p.length > 1 ? p[1] : "");
		} else if (name.equals(READY)) {
			if (!Net.isHost()) return;
			StringBuilder b = new StringBuilder().append(w.tick).append(F).append(w.rate).append(F).append(w.seed0);
			for (String c : history) b.append(R).append(c);
			Net.sendTo(from, BACKLOG, b.toString());
		} else if (name.equals(BACKLOG)) {
			if (Net.isHost()) return;
			String[] parts = data.split(R, -1);
			String[] head = parts[0].split(F, -1);
			try {
				hostTick = Math.max(hostTick, Integer.parseInt(head[0]));
				float rate = Float.parseFloat(head[1]);
				if (rate > 0 && w.rate != rate) w.setRate(rate);
				// a scene that has not stepped yet starts its random numbers where the host started them
				if (w.tick == 0) w.seed(Long.parseLong(head[2]));
			} catch (RuntimeException e) {
				return;
			}
			for (int i = 1; i < parts.length; i++) take(w, parts[i]);
			ready = true;
		} else if (name.equals(HASH)) {
			if (!Net.isHost()) return;
			String[] p = data.split(F, -1);
			try {
				int t = Integer.parseInt(p[0]);
				String mine = hostHashes.get(t);
				if (mine != null && !mine.equals(p[1])) {
					Net.sendTo(from, OUT, String.valueOf(t));
					try {
						w.stage.onOutOfStep(from, t);
					} catch (RuntimeException e) {
						Kit.log("onOutOfStep: " + e);
					}
				}
			} catch (RuntimeException ignored) {
			}
		} else if (name.equals(OUT)) {
			try {
				w.stage.onOutOfStep(Net.myId(), Integer.parseInt(data));
			} catch (RuntimeException e) {
				Kit.log("onOutOfStep: " + e);
			}
		}
	}
}
