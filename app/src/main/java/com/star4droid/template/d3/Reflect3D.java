package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;

import java.util.WeakHashMap;

/**
 * A real mirror image on one flat, level surface (a polished floor, a calm lake, a wet street): the scene is drawn a
 * second time, upside down under the surface, into a small picture that the surface's shader ("builtin:mirror") blends in.
 * Costs about half a frame more, so it is off unless the game asks for it and the graphics quality allows it.
 */
public final class Reflect3D {
	private static final WeakHashMap<World3D, Reflect3D> ALL = new WeakHashMap<World3D, Reflect3D>();
	/** Size of the mirror picture compared with the screen (0.25..1). */
	public static float scale = 0.5f;
	/** Draws the mirror picture every second frame only (half the cost; fine unless the camera moves very fast). */
	public static boolean everyOtherFrame = false;
	/** Set false to switch every reflection off (a low graphics setting of the game). */
	public static boolean allowed = true;

	private Object3D floor;
	private FrameBuffer fbo;
	private boolean failed, busy;
	private final PerspectiveCamera cam = new PerspectiveCamera();
	private final Matrix4 flip = new Matrix4();
	private long frame;

	private Reflect3D() {}

	/** Makes this element (a level PLANE, a floor, calm water) the mirror of the scene. Give it the shader builtin:mirror. null = off. */
	public static synchronized void set(Object item) {
		World3D w = B3.world();
		if (w == null) return;
		Object3D o = item == null ? null : B3.o(item);
		Reflect3D r = ALL.get(w);
		if (o == null) {
			if (r != null) r.floor = null;
			UserShader.reflectTexture = null;
			return;
		}
		if (r == null) ALL.put(w, r = new Reflect3D());
		r.floor = o;
	}

	/** Engine: at the start of the main picture. */
	static void capture(World3D w, Camera main, int width, int height) {
		Reflect3D r;
		synchronized (Reflect3D.class) {
			r = ALL.get(w);
		}
		if (r == null || r.busy) return;
		if (r.floor == null || r.floor.isDestroyed() || !r.floor.isVisible() || !allowed || r.failed || !(main instanceof PerspectiveCamera)) {
			UserShader.reflectTexture = null;
			return;
		}
		r.frame++;
		if (everyOtherFrame && (r.frame & 1) == 1 && r.fbo != null) return; // keep the last picture
		int rw = Math.max(64, (int) (width * Math.max(0.25f, Math.min(1f, scale)))), rh = Math.max(64, (int) (height * Math.max(0.25f, Math.min(1f, scale))));
		try {
			if (r.fbo == null || r.fbo.getWidth() != rw || r.fbo.getHeight() != rh) {
				if (r.fbo != null) r.fbo.dispose();
				r.fbo = new FrameBuffer(Pixmap.Format.RGBA8888, rw, rh, true);
				r.fbo.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
			}
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "reflection buffer: " + t);
			r.failed = true;
			r.fbo = null;
			UserShader.reflectTexture = null;
			return;
		}
		PerspectiveCamera m = (PerspectiveCamera) main, c = r.cam;
		float planeY = r.floor.position.y;
		c.fieldOfView = m.fieldOfView;
		c.viewportWidth = m.viewportWidth;
		c.viewportHeight = m.viewportHeight;
		c.near = m.near;
		c.far = m.far;
		c.position.set(m.position);
		c.direction.set(m.direction);
		c.up.set(m.up);
		c.update();
		// the same camera looking at the world mirrored in the surface: what lies on the surface keeps its place on screen
		r.flip.idt().translate(0, planeY, 0).scale(1, -1, 1).translate(0, -planeY, 0);
		c.view.mul(r.flip);
		c.combined.set(c.projection).mul(c.view);
		c.invProjectionView.set(c.combined).inv();
		c.frustum.update(c.invProjectionView);
		c.position.y = 2 * planeY - m.position.y; // for fog and view distance
		boolean shown = r.floor.isVisible();
		r.busy = true;
		boolean begun = false;
		try {
			r.floor.setVisible(false); // the mirror does not show itself
			UserShader.reflectTexture = null; // never read the picture being drawn
			r.fbo.begin();
			begun = true;
			Gdx.gl.glFrontFace(GL20.GL_CW); // a mirrored world turns its triangles the other way
			w.render(c, rw, rh, false);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "reflection: " + t);
			r.failed = true;
		} finally {
			Gdx.gl.glFrontFace(GL20.GL_CCW);
			if (begun) r.fbo.end();
			r.floor.setVisible(shown);
			r.busy = false;
		}
		UserShader.reflectTexture = r.failed ? null : r.fbo.getColorBufferTexture();
	}

	/** Engine: the world closed. */
	static synchronized void dispose(World3D w) {
		Reflect3D r = ALL.remove(w);
		if (r != null && r.fbo != null) {
			try { r.fbo.dispose(); } catch (Throwable ignored) {}
		}
		UserShader.reflectTexture = null;
	}
}
