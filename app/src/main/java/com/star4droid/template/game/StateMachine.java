package com.star4droid.template.game;

import java.util.ArrayList;
import java.util.HashMap;

/**
 * States for an element or a whole game ("seek", "go", "mine", "return"): one state is active, each has code for when
 * it starts, while it runs and when it ends. States may sit inside a parent state (the parent's code runs too), rules
 * move from one state to another by themselves, and "any state" rules work wherever the machine is. Pure logic, no
 * engine classes: call {@link #update} from OnStep or a fixed step.
 */
public class StateMachine {
	/** Code of a state; override what you need. */
	public static class State {
		public void enter() {}
		public void update(float dt) {}
		public void exit() {}
	}

	public interface Condition {
		boolean test();
	}

	public interface Listener {
		void changed(String from, String to);
	}

	private static final class Node {
		String name, parent;
		State code;
	}

	private static final class Rule {
		String from, to; // from null = any state
		Condition when;
		float after = -1; // seconds in the state, -1 = not a timer
		int priority;
	}

	private final HashMap<String, Node> nodes = new HashMap<String, Node>();
	private final ArrayList<Rule> rules = new ArrayList<Rule>();
	private String current, pending;
	private float time;
	private boolean running;
	private Listener listener;
	/** Protection against rules that bounce forever inside one update. */
	public int maxChangesPerUpdate = 8;

	public StateMachine add(String name, State code) {
		return add(name, null, code);
	}

	/** A state inside a parent state: the parent's enter / update / exit run around the child's. */
	public StateMachine add(String name, String parent, State code) {
		Node n = new Node();
		n.name = name;
		n.parent = parent;
		n.code = code == null ? new State() : code;
		nodes.put(name, n);
		return this;
	}

	/** Moves from one state (or a parent of the current one) to another when the condition is true. Higher priority first. */
	public StateMachine rule(String from, String to, int priority, Condition when) {
		Rule r = new Rule();
		r.from = from;
		r.to = to;
		r.when = when;
		r.priority = priority;
		insert(r);
		return this;
	}

	public StateMachine rule(String from, String to, Condition when) {
		return rule(from, to, 0, when);
	}

	/** A rule that works from every state. */
	public StateMachine anyRule(String to, int priority, Condition when) {
		return rule(null, to, priority, when);
	}

	/** Leaves a state after some seconds in it. */
	public StateMachine after(String from, float seconds, String to) {
		Rule r = new Rule();
		r.from = from;
		r.to = to;
		r.after = Math.max(0, seconds);
		insert(r);
		return this;
	}

	private void insert(Rule r) {
		int i = 0;
		while (i < rules.size() && rules.get(i).priority >= r.priority) i++;
		rules.add(i, r);
	}

	public StateMachine onChange(Listener l) {
		listener = l;
		return this;
	}

	public boolean has(String name) {
		return nodes.containsKey(name);
	}

	public String current() {
		return current;
	}

	/** True when the current state is this one or lies inside it. */
	public boolean is(String name) {
		for (String s = current; s != null; s = parentOf(s))
			if (s.equals(name)) return true;
		return false;
	}

	/** Seconds spent in the current state. */
	public float time() {
		return time;
	}

	private String parentOf(String s) {
		Node n = nodes.get(s);
		return n == null ? null : n.parent;
	}

	private ArrayList<String> chain(String s) { // root first
		ArrayList<String> c = new ArrayList<String>();
		for (int guard = 0; s != null && guard < 32; s = parentOf(s), guard++) c.add(0, s);
		return c;
	}

	/** Switches now (or, when called from inside state code, right after that code returns). Unknown names are ignored. */
	public void go(String name) {
		if (name == null || !nodes.containsKey(name)) return;
		if (running) {
			pending = name;
			return;
		}
		change(name);
	}

	private void change(String to) {
		String from = current;
		ArrayList<String> a = from == null ? new ArrayList<String>() : chain(from), b = chain(to);
		int common = 0;
		while (common < a.size() && common < b.size() && a.get(common).equals(b.get(common))) common++;
		if (from != null && from.equals(to)) common = a.size() - 1; // re-entering the same state restarts it
		running = true;
		try {
			for (int i = a.size() - 1; i >= common; i--) nodes.get(a.get(i)).code.exit();
			current = to;
			time = 0;
			for (int i = common; i < b.size(); i++) nodes.get(b.get(i)).code.enter();
		} finally {
			running = false;
		}
		if (listener != null) listener.changed(from, to);
		flush(0);
	}

	private void flush(int depth) {
		if (pending == null) return;
		String p = pending;
		pending = null;
		if (depth < maxChangesPerUpdate) change(p);
	}

	/** Runs the rules, then the code of the current state and of its parents (outermost first). */
	public void update(float dt) {
		if (current == null) return;
		time += dt;
		for (int n = 0; n < maxChangesPerUpdate; n++) {
			String next = null;
			for (int i = 0; i < rules.size() && next == null; i++) {
				Rule r = rules.get(i);
				if (r.to.equals(current) && r.from == null) continue; // an any-state rule does not restart its own target
				if (r.from != null && !is(r.from)) continue;
				if (!nodes.containsKey(r.to)) continue;
				if (r.after >= 0 ? time >= r.after : r.when != null && r.when.test()) next = r.to;
			}
			if (next == null) break;
			change(next);
		}
		ArrayList<String> c = chain(current);
		running = true;
		try {
			for (int i = 0; i < c.size(); i++) {
				nodes.get(c.get(i)).code.update(dt);
				if (pending != null) break;
			}
		} finally {
			running = false;
		}
		flush(0);
	}
}
