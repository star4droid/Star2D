package com.star4droid.template.game;

import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.d3.B3;
import com.star4droid.template.d3.Object3D;

import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Short-lived copies of a 3D element (an explosion, a hit spark, a muzzle flash, a marker) shown at a point for some
 * seconds. The copies are kept hidden and used again instead of being created and destroyed every time, so hundreds of
 * effects do not stutter. For elements without game state of their own (particles, pictures, lights of an effect).
 */
public final class Pool3D {
	private static final class Live {
		Object3D copy, template;
		float left;
	}

	private static final class Scene {
		final ArrayList<Live> live = new ArrayList<Live>();
		final WeakHashMap<Object3D, ArrayList<Object3D>> free = new WeakHashMap<Object3D, ArrayList<Object3D>>();
		int counter;
	}

	private static final WeakHashMap<StageImp, Scene> SCENES = new WeakHashMap<StageImp, Scene>();
	/** Most hidden copies kept per template; more than this are destroyed when they finish. */
	public static int maxKept = 64;

	private Pool3D() {}

	/** Shows a copy of the template at a point for some seconds (particles restart). Returns the copy, null on failure. */
	public static synchronized PlayerItem show(Object template, float x, float y, float z, float seconds) {
		if (!(template instanceof Object3D)) return null;
		Object3D t = (Object3D) template;
		if (t.isDestroyed()) return null;
		StageImp stage = StageImp.of(t);
		if (stage == null) stage = StageImp.active();
		if (stage == null) return null;
		Scene sc = SCENES.get(stage);
		if (sc == null) SCENES.put(stage, sc = new Scene());
		Object3D copy = null;
		ArrayList<Object3D> free = sc.free.get(t);
		while (free != null && !free.isEmpty() && copy == null) {
			Object3D c = free.remove(free.size() - 1);
			if (!c.isDestroyed()) copy = c;
		}
		try {
			if (copy == null) {
				PlayerItem made = B3.spawn(t, t.getName() + "_fx" + (++sc.counter), x, y, z);
				if (!(made instanceof Object3D)) return null;
				copy = (Object3D) made;
			} else {
				copy.setPosition3(x, y, z);
				B3.setVisible(copy, true);
			}
			copy.restartParticles();
		} catch (Throwable e) {
			return null;
		}
		Live l = new Live();
		l.copy = copy;
		l.template = t;
		l.left = Math.max(0.05f, seconds);
		sc.live.add(l);
		return copy;
	}

	/** Engine: once per frame. */
	public static synchronized void update(StageImp stage, float dt, boolean playing) {
		Scene sc = SCENES.get(stage);
		if (sc == null || sc.live.isEmpty() || !playing) return;
		for (int i = sc.live.size() - 1; i >= 0; i--) {
			Live l = sc.live.get(i);
			l.left -= dt;
			if (l.left > 0 && !l.copy.isDestroyed()) continue;
			sc.live.remove(i);
			if (l.copy.isDestroyed()) continue;
			try {
				ArrayList<Object3D> free = sc.free.get(l.template);
				if (free == null) sc.free.put(l.template, free = new ArrayList<Object3D>());
				if (free.size() >= maxKept || l.template.isDestroyed()) B3.destroy(l.copy);
				else {
					B3.setVisible(l.copy, false);
					free.add(l.copy);
				}
			} catch (Throwable ignored) {}
		}
	}

	/** Copies of the scene that are showing now. */
	public static synchronized int showing(StageImp stage) {
		Scene sc = SCENES.get(stage);
		return sc == null ? 0 : sc.live.size();
	}
}
