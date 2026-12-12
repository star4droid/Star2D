package com.star4droid.template.game;

import com.star4droid.template.Items.StageImp;

import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Runs game rules a fixed number of times per second whatever the frame rate (a simulation that behaves the same on a
 * fast and a slow phone). A slow frame runs several steps, at most {@link #maxStepsPerFrame}; the rest is dropped so a
 * stall never snowballs. {@link #alpha} is how far the picture is between two steps (0..1), for smooth drawing.
 */
public final class FixedStep {
	public static int maxStepsPerFrame = 5;

	private static final class Loop {
		float step, acc;
		long count;
		Runnable run;
	}

	private static final WeakHashMap<StageImp, ArrayList<Loop>> LOOPS = new WeakHashMap<StageImp, ArrayList<Loop>>();
	private static float lastAlpha;
	private static long lastCount;

	private FixedStep() {}

	/** Calls {@code run} {@code perSecond} times a second while the scene plays. Returns a handle for {@link #remove}. */
	public static synchronized Object add(StageImp scene, float perSecond, Runnable run) {
		if (scene == null || run == null) return null;
		Loop l = new Loop();
		l.step = 1f / Math.max(1f, perSecond);
		l.run = run;
		ArrayList<Loop> list = LOOPS.get(scene);
		if (list == null) LOOPS.put(scene, list = new ArrayList<Loop>());
		list.add(l);
		return l;
	}

	/** The same for the scene that is being built or played (blocks, OnCreate). */
	public static Object add(float perSecond, Runnable run) {
		return add(StageImp.active(), perSecond, run);
	}

	public static synchronized void remove(StageImp scene, Object handle) {
		ArrayList<Loop> list = LOOPS.get(scene);
		if (list != null) list.remove(handle);
	}

	/** Called by the scene once per frame. */
	public static void update(StageImp scene, float dt, boolean playing) {
		if (!playing) return;
		Object[] loops;
		synchronized (FixedStep.class) {
			ArrayList<Loop> list = LOOPS.get(scene);
			if (list == null || list.isEmpty()) return;
			loops = list.toArray();
		}
		for (int i = 0; i < loops.length; i++) {
			Loop l = (Loop) loops[i];
			l.acc += Math.max(0, dt);
			int n = 0;
			while (l.acc >= l.step && n < maxStepsPerFrame) {
				l.acc -= l.step;
				l.count++;
				n++;
				lastCount = l.count;
				l.run.run();
			}
			if (l.acc >= l.step) l.acc = 0; // stalled frame: drop the backlog
			lastAlpha = l.acc / l.step;
		}
	}

	/** 0..1: position of the current frame between the last step and the next one. */
	public static float alpha() {
		return lastAlpha;
	}

	/** Number of the step being run (1, 2, 3...). */
	public static long stepNumber() {
		return lastCount;
	}
}
