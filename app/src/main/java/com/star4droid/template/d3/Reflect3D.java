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
	/** The floor came from its shader (auto), not from a block: it stops when the shader is changed. */
	private boolean autoFloor;
	private FrameBuffer fbo;
	private boolean failed, busy;
	private final PerspectiveCamera cam = new PerspectiveCamera();
	private final PerspectiveCamera cullCam = new PerspectiveCamera();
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
		r.autoFloor = false;
	}

	/**
	 * Engine: an element got (on = true) or lost the shader builtin:mirror. The first such element of the world becomes
	 * its mirror without any block, in the game and in the editor.
	 */
	static synchronized void auto(Object3D o, boolean on) {
		World3D w = o == null ? null : o.world;
		if (w == null) return;
		Reflect3D r = ALL.get(w);
		if (on) {
			if (r == null) ALL.put(w, r = new Reflect3D());
			if (r.floor == null || r.floor == o || r.floor.isDestroyed() || !w.objects.contains(r.floor, true) || (r.autoFloor && !"builtin:mirror".equals(r.floor.def.Shader))) {
				r.floor = o;
				r.autoFloor = true;
			}
		} else if (r != null && r.floor == o) {
			r.floor = null;
		}
	}

	/** Engine: at the start of the main picture. */
	static void capture(World3D w, Camera main, int width, int height) {
		Reflect3D r;
		synchronized (Reflect3D.class) {
			r = ALL.get(w);
		}
		if (r == null || r.busy) return;
		if (r.floor != null && (!w.objects.contains(r.floor, true) || (r.autoFloor && !"builtin:mirror".equals(r.floor.def.Shader)))) r.floor = null; // removed, or no longer a mirror
		if (r.floor == null) {
			// another element with the mirror shader takes over
			for (Object3D o : w.objects)
				if (!o.isDestroyed() && "builtin:mirror".equals(o.def.Shader)) { r.floor = o; r.autoFloor = true; break; }
		}
		if (r.floor == null || r.floor.isDestroyed() || !r.floor.isVisible() || !allowed || r.failed || !(main instanceof PerspectiveCamera)) {
			UserShader.reflectTexture = null;
			return;
		}
		r.frame++;
		if (everyOtherFrame && (r.frame & 1) == 1 && r.fbo != null) return; // keep the last picture
		// the picture's size follows the graphics quality (LOW: small and every other frame)
		String lv = Quality3D.level;
		float q = Quality3D.LOW.equals(lv) ? 0.6f : (Quality3D.HIGH.equals(lv) ? 1.2f : (Quality3D.ULTRA.equals(lv) ? 1.5f : 0.9f));
		float sc = Math.max(0.25f, Math.min(1f, scale * q));
		if (Quality3D.LOW.equals(lv) && (r.frame & 1) == 1 && r.fbo != null) return;
		int rw = Math.max(64, (int) (width * sc)), rh = Math.max(64, (int) (height * sc));
		try {
			if (r.fbo == null || com.badlogic.gdx.graphics.glutils.SafeFrameBuffers.isBroken(r.fbo) || r.fbo.getWidth() != rw || r.fbo.getHeight() != rh) {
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
		if (m.position.y <= planeY + 0.001f) {
			// the camera is under the surface: only its underside is seen, no mirror picture to draw
			UserShader.reflectTexture = null;
			return;
		}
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
		// culling: a mirrored matrix turns the frustum's planes inside out (every element was culled, the mirror showed
		// only the sky). The camera standing at the mirrored place, looking the mirrored way, sees the same space.
		PerspectiveCamera k = r.cullCam;
		k.fieldOfView = m.fieldOfView;
		k.viewportWidth = m.viewportWidth;
		k.viewportHeight = m.viewportHeight;
		k.near = m.near;
		k.far = m.far;
		k.position.set(m.position.x, 2 * planeY - m.position.y, m.position.z);
		k.direction.set(m.direction.x, -m.direction.y, m.direction.z);
		k.up.set(m.up.x, -m.up.y, m.up.z);
		k.update();
		for (int i = 0; i < c.frustum.planes.length; i++) c.frustum.planes[i].set(k.frustum.planes[i]);
		for (int i = 0; i < c.frustum.planePoints.length; i++) c.frustum.planePoints[i].set(k.frustum.planePoints[i]);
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
