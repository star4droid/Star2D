package com.star4droid.template;

import android.opengl.GLSurfaceView;
import android.view.SurfaceHolder;
import android.view.View;

/**
 * A change of the size of the game view (keyboard, rotation, a bar shown or hidden) makes Android's GLSurfaceView stop the
 * UI thread until the drawing thread ends a frame. While that thread builds a model, a terrain or a collision mesh this
 * takes seconds and the phone reports "app isn't responding". Here the wait happens on a thread of its own: the UI goes on,
 * the last picture stays until the frame of the new size is ready.
 */
public final class SmoothSurface implements SurfaceHolder.Callback2 {
	private final GLSurfaceView view;
	private final Object lock = new Object();
	private SurfaceHolder holder;
	private int format, width, height;
	private boolean pending, running;

	private SmoothSurface(GLSurfaceView view) {
		this.view = view;
	}

	/** Call once with the view made by libGDX, before it is shown. Any other view is left as it is. */
	public static void install(View v) {
		if (!(v instanceof GLSurfaceView)) return;
		GLSurfaceView gl = (GLSurfaceView) v;
		// the view listens to its own surface (added in its constructor): put this in between
		gl.getHolder().removeCallback(gl);
		gl.getHolder().addCallback(new SmoothSurface(gl));
	}

	@Override
	public void surfaceCreated(SurfaceHolder h) {
		view.surfaceCreated(h);
	}

	@Override
	public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {
		synchronized (lock) {
			holder = h;
			format = f;
			width = w;
			height = ht;
			pending = true;
			if (running) return; // the running thread takes the newest size next
			running = true;
		}
		Thread t = new Thread(new Runnable() {
			@Override
			public void run() {
				deliver();
			}
		}, "surface-size");
		t.setDaemon(true);
		t.start();
	}

	private void deliver() {
		while (true) {
			SurfaceHolder h;
			int f, w, ht;
			synchronized (lock) {
				if (!pending) {
					running = false;
					return;
				}
				pending = false;
				h = holder;
				f = format;
				w = width;
				ht = height;
			}
			try {
				view.surfaceChanged(h, f, w, ht);
			} catch (Throwable t) {
				android.util.Log.w("SmoothSurface", "size", t);
			}
		}
	}

	@Override
	public void surfaceDestroyed(SurfaceHolder h) {
		synchronized (lock) {
			pending = false;
		}
		view.surfaceDestroyed(h);
	}

	@Override
	public void surfaceRedrawNeeded(SurfaceHolder h) {
	}

	@Override
	public void surfaceRedrawNeededAsync(SurfaceHolder h, Runnable drawingFinished) {
		view.surfaceRedrawNeededAsync(h, drawingFinished);
	}
}
