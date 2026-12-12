package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;

import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Simple shapes drawn in the 3D world, all in one or two draw calls per frame: lines and beams that face the camera,
 * trails behind moving elements, and flat marks on the ground (rings, soft discs, rectangles) for selection circles,
 * range circles, blob shadows, scorch marks and placement ghosts. A shape lives for some seconds (fading out at the end),
 * for one frame (seconds 0) or stays on an element until it is removed.
 */
public final class Draw3D {
	private static final int LINE = 0, RING = 1, DISC = 2, RECT = 3, TRAIL = 4;
	private static final int MAX_VERTS = 16000;

	private static final class Shape {
		int id, type;
		float x, y, z, x2, y2, z2, a, b, yaw; // a, b: width / radius / size
		float life, maxLife; // maxLife < 0 = until removed, 0 = one frame
		boolean additive, drawnOnce;
		final Color color = new Color();
		Object3D on;
		float[] pts; // trail: x, y, z, age
		int count;
	}

	private static final class Layer {
		final float[] v = new float[MAX_VERTS * 4];
		final short[] idx = new short[MAX_VERTS * 3];
		int nv, ni;
		Mesh mesh;
	}

	private static final WeakHashMap<World3D, Draw3D> ALL = new WeakHashMap<World3D, Draw3D>();
	private static ShaderProgram shader;
	private static boolean shaderFailed;
	private static int nextId = 1;

	private final ArrayList<Shape> shapes = new ArrayList<Shape>();
	private final Layer[] layers = {new Layer(), new Layer()};
	private final Vector3 t1 = new Vector3(), t2 = new Vector3(), t3 = new Vector3();

	private Draw3D() {}

	private static synchronized Draw3D of(World3D w, boolean create) {
		if (w == null) return null;
		Draw3D d = ALL.get(w);
		if (d == null && create) ALL.put(w, d = new Draw3D());
		return d;
	}

	private static Shape add(int type, String hex, float seconds, boolean additive) {
		Draw3D d = of(B3.world(), true);
		Shape s = new Shape();
		s.type = type;
		s.maxLife = s.life = seconds;
		s.additive = additive;
		try {
			s.color.set(Color.valueOf(hex == null || hex.isEmpty() ? "#FFFFFF" : hex));
		} catch (Throwable e) {
			s.color.set(Color.WHITE);
		}
		synchronized (Draw3D.class) {
			s.id = nextId++;
			if (d != null) d.shapes.add(s);
		}
		return s;
	}

	/** A line between two points, always turned to the camera. seconds 0 = this frame only. additive = glowing (beams, lasers). */
	public static int line(float x1, float y1, float z1, float x2, float y2, float z2, float width, String hex, float seconds, boolean additive) {
		Shape s = add(LINE, hex, seconds, additive);
		s.x = x1; s.y = y1; s.z = z1; s.x2 = x2; s.y2 = y2; s.z2 = z2; s.a = width;
		return s.id;
	}

	/** A flat ring on the ground around a point (selection, range). */
	public static int ring(float x, float y, float z, float radius, float width, String hex, float seconds) {
		Shape s = add(RING, hex, seconds, false);
		s.x = x; s.y = y; s.z = z; s.a = radius; s.b = width;
		return s.id;
	}

	/** A soft round mark on the ground, strong in the middle and fading to the edge (blob shadow, scorch mark, glow). */
	public static int disc(float x, float y, float z, float radius, String hex, float seconds) {
		Shape s = add(DISC, hex, seconds, false);
		s.x = x; s.y = y; s.z = z; s.a = radius;
		return s.id;
	}

	/** A flat rectangle on the ground, turned by yaw degrees (placement ghost, zone). */
	public static int rect(float x, float y, float z, float width, float depth, float yaw, String hex, float seconds) {
		Shape s = add(RECT, hex, seconds, false);
		s.x = x; s.y = y; s.z = z; s.a = width; s.b = depth; s.yaw = yaw;
		return s.id;
	}

	/** A ring that follows an element until removed (a selected unit). */
	public static int ringOn(Object item, float radius, float width, String hex) {
		Object3D o = B3.o(item);
		if (o == null) return 0;
		Shape s = add(RING, hex, -1, false);
		s.on = o; s.a = radius; s.b = width;
		return s.id;
	}

	/** A soft disc that follows an element until removed (a cheap round shadow). */
	public static int discOn(Object item, float radius, String hex) {
		Object3D o = B3.o(item);
		if (o == null) return 0;
		Shape s = add(DISC, hex, -1, false);
		s.on = o; s.a = radius;
		return s.id;
	}

	/** A ribbon left behind a moving element: each piece fades away after {@code seconds}. */
	public static int trailOn(Object item, float width, String hex, float seconds, boolean additive) {
		Object3D o = B3.o(item);
		if (o == null) return 0;
		Shape s = add(TRAIL, hex, -1, additive);
		s.on = o; s.a = width; s.b = Math.max(0.05f, seconds);
		s.pts = new float[64 * 4];
		return s.id;
	}

	public static synchronized void remove(int id) {
		for (Draw3D d : ALL.values())
			for (int i = d.shapes.size() - 1; i >= 0; i--)
				if (d.shapes.get(i).id == id) d.shapes.remove(i);
	}

	/** Removes every shape that follows the element. */
	public static synchronized void clearOn(Object item) {
		Object3D o = B3.o(item);
		for (Draw3D d : ALL.values())
			for (int i = d.shapes.size() - 1; i >= 0; i--)
				if (d.shapes.get(i).on == o && o != null) d.shapes.remove(i);
	}

	public static synchronized void clearAll() {
		Draw3D d = of(B3.world(), false);
		if (d != null) d.shapes.clear();
	}

	// ------------------------------------------------------------------ engine

	/** Engine: after the particles of a camera view. {@code advance}: the main view (time moves once per frame). */
	static void renderAll(World3D w, Camera cam, boolean advance) {
		Draw3D d = of(w, false);
		if (d == null) return;
		synchronized (Draw3D.class) {
			if (d.shapes.isEmpty()) return;
			d.build(cam, advance ? Math.min(0.1f, Gdx.graphics.getDeltaTime()) : 0);
		}
		d.flush(cam);
	}

	private void build(Camera cam, float dt) {
		layers[0].nv = layers[0].ni = layers[1].nv = layers[1].ni = 0;
		for (int i = shapes.size() - 1; i >= 0; i--) {
			Shape s = shapes.get(i);
			if (s.on != null && s.on.isDestroyed() && s.type != TRAIL) {
				shapes.remove(i);
				continue;
			}
			float alpha = 1;
			if (s.maxLife > 0) {
				s.life -= dt;
				if (s.life <= 0) {
					shapes.remove(i);
					continue;
				}
				alpha = Math.min(1, s.life / Math.min(0.35f, s.maxLife)); // fade out at the end
			} else if (s.maxLife == 0) {
				if (s.drawnOnce && dt > 0) {
					shapes.remove(i);
					continue;
				}
				s.drawnOnce = true;
			}
			if (s.on != null && !s.on.isDestroyed()) {
				if (s.type != TRAIL && !s.on.isVisible()) continue;
				s.x = s.on.position.x;
				s.y = s.type == TRAIL ? s.on.position.y : bottomOf(s.on); // ground marks sit under the element
				s.z = s.on.position.z;
			}
			Layer L = layers[s.additive ? 1 : 0];
			float c = Color.toFloatBits(s.color.r, s.color.g, s.color.b, s.color.a * alpha), c0 = Color.toFloatBits(s.color.r, s.color.g, s.color.b, 0);
			switch (s.type) {
				case LINE: ribbon(L, cam, s.x, s.y, s.z, s.x2, s.y2, s.z2, s.a, s.a, c, c); break;
				case RING: ring(L, s.x, s.y + 0.03f, s.z, s.a, s.b, c); break;
				case DISC: disc(L, s.x, s.y + 0.02f, s.z, s.a, c, c0); break;
				case RECT: rect(L, s, c); break;
				default:
					if (!trail(L, cam, s, dt)) shapes.remove(i);
			}
		}
	}

	/** Lowest point of an element (its local bounds, scaled): where its feet touch the ground. */
	private static float bottomOf(Object3D o) {
		try {
			com.badlogic.gdx.math.collision.BoundingBox bb = o.localBounds();
			if (bb != null && bb.isValid()) return o.position.y + bb.min.y * Math.abs(o.scale.y);
		} catch (Throwable ignored) {}
		return o.position.y;
	}

	private static boolean room(Layer L, int verts, int indices) {
		return L.nv + verts <= MAX_VERTS && L.ni + indices <= L.idx.length;
	}

	private static int vert(Layer L, float x, float y, float z, float color) {
		int o = L.nv * 4;
		L.v[o] = x; L.v[o + 1] = y; L.v[o + 2] = z; L.v[o + 3] = color;
		return L.nv++;
	}

	private static void quad(Layer L, int a, int b, int c, int d) {
		L.idx[L.ni++] = (short) a; L.idx[L.ni++] = (short) b; L.idx[L.ni++] = (short) c;
		L.idx[L.ni++] = (short) a; L.idx[L.ni++] = (short) c; L.idx[L.ni++] = (short) d;
	}

	private void ribbon(Layer L, Camera cam, float x1, float y1, float z1, float x2, float y2, float z2, float w1, float w2, float c1, float c2) {
		if (!room(L, 4, 6)) return;
		t1.set(x2 - x1, y2 - y1, z2 - z1);
		t2.set(cam.position).sub((x1 + x2) * 0.5f, (y1 + y2) * 0.5f, (z1 + z2) * 0.5f);
		t3.set(t1).crs(t2);
		if (t3.len2() < 1e-10f) t3.set(0, 1, 0).crs(t1); // seen end-on
		if (t3.len2() < 1e-10f) return;
		t3.nor();
		float h1 = w1 * 0.5f, h2 = w2 * 0.5f;
		int a = vert(L, x1 - t3.x * h1, y1 - t3.y * h1, z1 - t3.z * h1, c1), b = vert(L, x1 + t3.x * h1, y1 + t3.y * h1, z1 + t3.z * h1, c1);
		int c = vert(L, x2 + t3.x * h2, y2 + t3.y * h2, z2 + t3.z * h2, c2), d = vert(L, x2 - t3.x * h2, y2 - t3.y * h2, z2 - t3.z * h2, c2);
		quad(L, a, b, c, d);
	}

	private static void ring(Layer L, float x, float y, float z, float r, float w, float color) {
		int n = MathUtils.clamp((int) (r * 6) + 16, 16, 64);
		if (!room(L, n * 2, n * 6)) return;
		float ri = Math.max(0, r - w * 0.5f), ro = r + w * 0.5f;
		int first = L.nv;
		for (int i = 0; i < n; i++) {
			float an = MathUtils.PI2 * i / n, cs = MathUtils.cos(an), sn = MathUtils.sin(an);
			vert(L, x + cs * ri, y, z + sn * ri, color);
			vert(L, x + cs * ro, y, z + sn * ro, color);
		}
		for (int i = 0; i < n; i++) {
			int a = first + i * 2, b = first + ((i + 1) % n) * 2;
			quad(L, a, a + 1, b + 1, b);
		}
	}

	private static void disc(Layer L, float x, float y, float z, float r, float center, float edge) {
		int n = MathUtils.clamp((int) (r * 4) + 12, 12, 40);
		if (!room(L, n + 1, n * 3)) return;
		int c = vert(L, x, y, z, center), first = L.nv;
		for (int i = 0; i < n; i++) {
			float an = MathUtils.PI2 * i / n;
			vert(L, x + MathUtils.cos(an) * r, y, z + MathUtils.sin(an) * r, edge);
		}
		for (int i = 0; i < n; i++) {
			L.idx[L.ni++] = (short) c;
			L.idx[L.ni++] = (short) (first + i);
			L.idx[L.ni++] = (short) (first + (i + 1) % n);
		}
	}

	private static void rect(Layer L, Shape s, float color) {
		if (!room(L, 4, 6)) return;
		float cs = MathUtils.cosDeg(s.yaw), sn = MathUtils.sinDeg(s.yaw), hw = s.a * 0.5f, hd = s.b * 0.5f, y = s.y + 0.025f;
		// local (lx, lz) -> world, turning around Y
		int a = vert(L, s.x + (-hw) * cs + (-hd) * sn, y, s.z - (-hw) * sn + (-hd) * cs, color);
		int b = vert(L, s.x + (hw) * cs + (-hd) * sn, y, s.z - (hw) * sn + (-hd) * cs, color);
		int c = vert(L, s.x + (hw) * cs + (hd) * sn, y, s.z - (hw) * sn + (hd) * cs, color);
		int d = vert(L, s.x + (-hw) * cs + (hd) * sn, y, s.z - (-hw) * sn + (hd) * cs, color);
		quad(L, a, b, c, d);
	}

	/** Adds the newest point, ages the others, draws the ribbon. False when the element is gone and nothing is left. */
	private boolean trail(Layer L, Camera cam, Shape s, float dt) {
		float[] p = s.pts;
		boolean alive = s.on != null && !s.on.isDestroyed();
		if (dt > 0) {
			int keep = 0;
			for (int i = 0; i < s.count; i++) { // drop the old points (they are stored oldest first)
				p[i * 4 + 3] += dt;
				if (p[i * 4 + 3] < s.b) {
					if (keep != i) System.arraycopy(p, i * 4, p, keep * 4, 4);
					keep++;
				}
			}
			s.count = keep;
			if (alive && s.on.isVisible()) {
				boolean far = s.count == 0;
				if (!far) {
					int l = (s.count - 1) * 4;
					float dx = p[l] - s.x, dy = p[l + 1] - s.y, dz = p[l + 2] - s.z, min = Math.max(0.02f, s.a * 0.4f);
					far = dx * dx + dy * dy + dz * dz > min * min;
				}
				if (far) {
					if (s.count == p.length / 4) { // full: forget the oldest
						System.arraycopy(p, 4, p, 0, p.length - 4);
						s.count--;
					}
					int o = s.count * 4;
					p[o] = s.x; p[o + 1] = s.y; p[o + 2] = s.z; p[o + 3] = 0;
					s.count++;
				}
			}
		}
		if (!alive && s.count < 2) return false;
		for (int i = 0; i + 1 <= s.count; i++) {
			boolean lastSeg = i + 1 == s.count;
			if (lastSeg && !alive) break;
			int o = i * 4;
			float nx = lastSeg ? s.x : p[o + 4], ny = lastSeg ? s.y : p[o + 5], nz = lastSeg ? s.z : p[o + 6], na = lastSeg ? 0 : p[o + 7];
			float k1 = 1 - p[o + 3] / s.b, k2 = 1 - na / s.b;
			ribbon(L, cam, p[o], p[o + 1], p[o + 2], nx, ny, nz, s.a * k1, s.a * k2,
					Color.toFloatBits(s.color.r, s.color.g, s.color.b, s.color.a * k1), Color.toFloatBits(s.color.r, s.color.g, s.color.b, s.color.a * k2));
		}
		return true;
	}

	private void flush(Camera cam) {
		if (layers[0].ni == 0 && layers[1].ni == 0) return;
		if (shader == null && !shaderFailed) {
			String vs = "attribute vec3 a_position;\nattribute vec4 a_color;\nuniform mat4 u_projView;\nvarying vec4 v_col;\n"
					+ "void main(){ v_col = a_color; v_col.a = v_col.a * (255.0 / 254.0); gl_Position = u_projView * vec4(a_position, 1.0); }";
			String fs = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec4 v_col;\nvoid main(){ gl_FragColor = v_col; }";
			ShaderProgram sp = new ShaderProgram(vs, fs);
			if (sp.isCompiled()) shader = sp;
			else {
				shaderFailed = true;
				Gdx.app.error("Star2D-3D", "draw shapes shader: " + sp.getLog());
				sp.dispose();
			}
		}
		if (shader == null) return;
		GL20 gl = Gdx.gl;
		gl.glEnable(GL20.GL_DEPTH_TEST);
		gl.glDepthFunc(GL20.GL_LEQUAL);
		gl.glDepthMask(false);
		gl.glDisable(GL20.GL_CULL_FACE);
		gl.glEnable(GL20.GL_BLEND);
		gl.glEnable(GL20.GL_POLYGON_OFFSET_FILL);
		gl.glPolygonOffset(-1f, -2f); // flat marks win over the ground they lie on
		shader.bind();
		shader.setUniformMatrix("u_projView", cam.combined);
		for (int i = 0; i < 2; i++) {
			Layer L = layers[i];
			if (L.ni == 0) continue;
			if (L.mesh == null) L.mesh = new Mesh(false, MAX_VERTS, L.idx.length, VertexAttribute.Position(), VertexAttribute.ColorPacked());
			L.mesh.setVertices(L.v, 0, L.nv * 4);
			L.mesh.setIndices(L.idx, 0, L.ni);
			gl.glBlendFunc(GL20.GL_SRC_ALPHA, i == 1 ? GL20.GL_ONE : GL20.GL_ONE_MINUS_SRC_ALPHA);
			L.mesh.render(shader, GL20.GL_TRIANGLES, 0, L.ni);
		}
		gl.glDisable(GL20.GL_POLYGON_OFFSET_FILL);
		gl.glDepthMask(true);
		gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
	}

	/** Engine: the world closed. */
	static synchronized void dispose(World3D w) {
		Draw3D d = ALL.remove(w);
		if (d == null) return;
		for (int i = 0; i < 2; i++)
			if (d.layers[i].mesh != null) {
				try { d.layers[i].mesh.dispose(); } catch (Throwable ignored) {}
				d.layers[i].mesh = null;
			}
	}
}
