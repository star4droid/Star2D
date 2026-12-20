package com.badlogic.gdx.graphics.glutils;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.LifecycleListener;
import com.badlogic.gdx.utils.Array;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * When the app comes back from the background, Android gives it a new drawing surface and libGDX rebuilds every frame
 * buffer at once (GLFrameBuffer.invalidateAllFrameBuffers). On some GPUs one of them can't be rebuilt ("incomplete
 * attachment") and the whole app closed. Here the frame buffers are taken out of that list when the app pauses and
 * rebuilt one by one after it resumes: one that fails is marked broken (see {@link #isBroken}) instead of closing the app.
 * In its own libGDX package because the list is only visible from there.
 */
public final class SafeFrameBuffers {
	private SafeFrameBuffers() {}

	private static final Map<Application, Boolean> installed = new WeakHashMap<>();
	private static final Map<Application, Array<GLFrameBuffer>> parked = new WeakHashMap<>();
	private static final Set<GLFrameBuffer> broken = Collections.newSetFromMap(new WeakHashMap<GLFrameBuffer, Boolean>());

	/** Call once from create() of each libGDX application (calling it again does nothing). */
	public static synchronized void install() {
		final Application app = Gdx.app;
		if (app == null || installed.containsKey(app)) return;
		installed.put(app, Boolean.TRUE);
		app.addLifecycleListener(new LifecycleListener() {
			@Override public void pause() { park(app); }
			@Override public void resume() { rebuild(app); }
			@Override public void dispose() {
				synchronized (SafeFrameBuffers.class) { parked.remove(app); installed.remove(app); }
			}
		});
	}

	/** True when this frame buffer could not be rebuilt after a resume: make a new one (or draw without it). */
	public static synchronized boolean isBroken(GLFrameBuffer<?> fb) {
		return fb != null && broken.contains(fb);
	}

	static synchronized void park(Application app) {
		try {
			Array<GLFrameBuffer> list = GLFrameBuffer.buffers.remove(app);
			if (list == null || list.size == 0) return;
			Array<GLFrameBuffer> p = parked.get(app);
			if (p == null) parked.put(app, list);
			else p.addAll(list);
		} catch (Throwable t) {
			log("park: " + t);
		}
	}

	static synchronized void rebuild(Application app) {
		Array<GLFrameBuffer> list = parked.remove(app);
		if (list == null || Gdx.gl20 == null) return;
		for (int i = 0; i < list.size; i++) {
			GLFrameBuffer fb = list.get(i);
			try {
				if (Gdx.gl20.glIsFramebuffer(fb.getFramebufferHandle())) {
					// the drawing context was kept during the pause: the buffer still works, only list it again
					Array<GLFrameBuffer> l = GLFrameBuffer.buffers.get(app);
					if (l == null) { l = new Array<>(); GLFrameBuffer.buffers.put(app, l); }
					l.add(fb);
					continue;
				}
				fb.build(); // puts it back in libGDX's list
				broken.remove(fb);
			} catch (Throwable t) {
				// keep it out of the list: the next resume won't try (and fail) again; the owner sees isBroken()
				broken.add(fb);
				log("could not rebuild a frame buffer " + fb.getWidth() + "x" + fb.getHeight() + ": " + t.getMessage());
			}
		}
		Array<GLFrameBuffer> now = GLFrameBuffer.buffers.get(app);
		if (now != null) { // one entry each
			Array<GLFrameBuffer> once = new Array<>(now.size);
			for (int i = 0; i < now.size; i++) if (!once.contains(now.get(i), true)) once.add(now.get(i));
			GLFrameBuffer.buffers.put(app, once);
		}
	}

	private static void log(String msg) {
		try { if (Gdx.app != null) Gdx.app.error("Star2D-FBO", msg); } catch (Throwable ignored) {}
	}
}
