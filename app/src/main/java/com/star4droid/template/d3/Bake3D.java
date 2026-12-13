package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectMap;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.WeakHashMap;

/**
 * Baked lighting: the editor works out once, for every corner (vertex) of the scenery that never moves (Static Object),
 * how much sky it sees (ambient occlusion: dark corners, the ground under a table) and whether the sun reaches it (soft
 * shadows that cost nothing while playing). The result is saved in the project ("lighting/scene.bake") and drawn as a
 * light level on each corner. Moving elements keep the live shadows.
 */
public final class Bake3D {
	private Bake3D() {
	}

	static final int MAGIC = 0x53334B42; // "S3KB"
	public static final int MAX_VERTICES = 400000;

	/** Light levels of one scene: element name -> one byte (0..255) per corner of each of its meshes, in drawing order. */
	static final class Data {
		final ObjectMap<String, Array<byte[]>> levels = new ObjectMap<String, Array<byte[]>>();
		/** Per element, per mesh: how many pieces each triangle edge was cut into (simple shapes get more corners). */
		final ObjectMap<String, IntArray> splits = new ObjectMap<String, IntArray>();
	}

	private static final ObjectMap<String, Data> CACHE = new ObjectMap<String, Data>();
	private static final WeakHashMap<Object3D, Object> APPLIED = new WeakHashMap<Object3D, Object>();
	/** Meshes with the light levels added, per element (freed with the element's instance). */
	private static final WeakHashMap<Object3D, Array<Mesh>> OWN = new WeakHashMap<Object3D, Array<Mesh>>();

	public static String fileName(String scene) {
		return "/" + scene + ".bake";
	}

	static Data load(String scene) {
		if (scene == null || scene.length() == 0) return null;
		String key = (Assets3D.projectPath == null ? "" : Assets3D.projectPath) + "|" + scene;
		if (CACHE.containsKey(key)) return CACHE.get(key);
		Data d = null;
		FileHandle f = Assets3D.file(fileName(scene), "lighting");
		if (f != null && f.exists()) {
			try {
				d = read(f.readBytes());
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "baked lighting " + scene + ": " + t);
			}
		}
		CACHE.put(key, d);
		return d;
	}

	/** Forget the read files (a new bake, another project). */
	public static void forget() {
		CACHE.clear();
	}

	static Data read(byte[] b) throws java.io.IOException {
		DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(b));
		if (in.readInt() != MAGIC) throw new java.io.IOException("not a bake file");
		in.readInt(); // version
		int n = in.readInt();
		Data d = new Data();
		for (int i = 0; i < n; i++) {
			String name = in.readUTF();
			int meshes = in.readInt();
			Array<byte[]> a = new Array<byte[]>();
			IntArray k = new IntArray();
			for (int m = 0; m < meshes; m++) {
				k.add(in.readInt());
				byte[] v = new byte[in.readInt()];
				in.readFully(v);
				a.add(v);
			}
			d.levels.put(name, a);
			d.splits.put(name, k);
		}
		return d;
	}

	static byte[] write(Data d) throws java.io.IOException {
		ByteArrayOutputStream bo = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bo);
		out.writeInt(MAGIC);
		out.writeInt(1);
		out.writeInt(d.levels.size);
		for (ObjectMap.Entry<String, Array<byte[]>> e : d.levels) {
			out.writeUTF(e.key);
			out.writeInt(e.value.size);
			IntArray k = d.splits.get(e.key);
			for (int m = 0; m < e.value.size; m++) {
				byte[] v = e.value.get(m);
				out.writeInt(k == null ? 1 : k.get(m));
				out.writeInt(v.length);
				out.write(v);
			}
		}
		out.flush();
		return bo.toByteArray();
	}

	// ------------------------------------------------------------------ meshes of an element

	/** The distinct meshes an element draws, in a fixed order (the order of its nodes). */
	static Array<Mesh> meshes(Object3D o) {
		Array<Mesh> out = new Array<Mesh>();
		if (o.instance == null) return out;
		for (Node n : o.instance.nodes) collect(n, out);
		return out;
	}

	private static void collect(Node n, Array<Mesh> out) {
		for (NodePart p : n.parts) if (p.enabled && p.meshPart != null && p.meshPart.mesh != null && !out.contains(p.meshPart.mesh, true)) out.add(p.meshPart.mesh);
		for (Node c : n.getChildren()) collect(c, out);
	}

	static boolean bakeable(Object3D o) {
		if (o.instance == null || o.water != null || o.terrain != null || !o.isVisible()) return false;
		if (!o.def.Static_Object && !"STATIC".equalsIgnoreCase(o.def.Body)) return false;
		if (SkinBounds.skinned(o.instance)) return false;
		if (o.def.Shader != null && o.def.Shader.length() > 0) return false; // own shaders do not read the light levels
		return true;
	}

	// ------------------------------------------------------------------ applying (runtime and editor)

	/** Gives the elements of the world their baked light (once per element and look). */
	static void apply(World3D w, Array<Object3D> objects, String scene, boolean on) {
		Data d = on ? load(scene) : null;
		for (int i = 0; i < objects.size; i++) {
			Object3D o = objects.get(i);
			if (o.instance == null) continue;
			Object done = APPLIED.get(o);
			if (done == o.instance) continue;
			APPLIED.put(o, o.instance);
			Array<byte[]> lv = d == null ? null : d.levels.get(o.getName());
			if (lv == null) {
				if (OWN.containsKey(o)) restore(o);
				continue;
			}
			try {
				applyTo(o, lv, d.splits.get(o.getName()));
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "baked lighting of " + o.getName() + ": " + t);
			}
		}
	}

	/** Forget which elements got their light (after a new bake: they are given the new one). */
	static void reapply() {
		APPLIED.clear();
	}

	/** Baked copy -> the model's own mesh. */
	private static final WeakHashMap<Mesh, Mesh> ORIGINAL = new WeakHashMap<Mesh, Mesh>();
	private static final WeakHashMap<Mesh, Integer> SPLIT = new WeakHashMap<Mesh, Integer>();

	/** Puts the model's own meshes back (no baked light) and frees the copies. */
	static void restore(Object3D o) {
		Array<Mesh> own = OWN.remove(o);
		if (own == null || o.instance == null) return;
		ObjectMap<Mesh, Mesh> swap = new ObjectMap<Mesh, Mesh>();
		for (Mesh m : own) {
			Mesh orig = ORIGINAL.get(m);
			if (orig != null) swap.put(m, orig);
		}
		for (Node n : o.instance.nodes) replace(n, swap);
		for (Mesh m : own) m.dispose();
	}

	private static void applyTo(Object3D o, Array<byte[]> lv, IntArray ks) {
		restore(o);
		Array<Mesh> ms = meshes(o);
		if (ms.size != lv.size) return; // the model changed since the bake
		for (int i = 0; i < ms.size; i++) {
			int k = ks == null ? 1 : ks.get(i);
			int want = k > 1 ? triCorners(ms.get(i)) * k * k : ms.get(i).getNumVertices();
			if (want != lv.get(i).length) return;
		}
		Array<Mesh> made = new Array<Mesh>();
		ObjectMap<Mesh, Mesh> swap = new ObjectMap<Mesh, Mesh>();
		ObjectMap<Mesh, Integer> splitOf = new ObjectMap<Mesh, Integer>();
		for (int i = 0; i < ms.size; i++) {
			Mesh m = ms.get(i);
			int k = ks == null ? 1 : ks.get(i);
			Mesh lit = withLight(m, lv.get(i), k);
			splitOf.put(lit, k);
			if (lit == null) return;
			swap.put(m, lit);
			made.add(lit);
			ORIGINAL.put(lit, m);
			SPLIT.put(lit, k);
		}
		for (Node n : o.instance.nodes) replace(n, swap, splitOf);
		OWN.put(o, made);
	}

	/** Corners drawn as separate triangles: the index count (or the vertex count without indices). */
	static int triCorners(Mesh m) {
		return m.getNumIndices() > 0 ? m.getNumIndices() : m.getNumVertices();
	}

	/** How many pieces to cut each edge of a simple mesh into, so the light has enough corners (about one per 35 cm). */
	static int splitFor(Mesh m, Matrix4 world) {
		int corners = triCorners(m);
		if (corners > 6000) return 1; // a detailed model has its own corners
		BoundingBox bb = m.calculateBoundingBox();
		Vector3 d = bb.getDimensions(new Vector3());
		Vector3 sc = world.getScale(new Vector3());
		float size = Math.max(Math.abs(d.x * sc.x), Math.max(Math.abs(d.y * sc.y), Math.abs(d.z * sc.z)));
		int k = MathUtils.clamp(MathUtils.ceil(size / 0.35f), 1, 32);
		while (k > 1 && corners * k * k > 60000) k--;
		return k;
	}

	/** Every triangle cut into k*k smaller ones (all values blended), as separate corners without indices. */
	static float[] subdivide(Mesh m, int k) {
		int stride = m.getVertexSize() / 4, nv = m.getNumVertices();
		float[] v = new float[nv * stride];
		m.getVertices(v);
		int ni = m.getNumIndices();
		short[] idx = null;
		if (ni > 0) {
			idx = new short[ni];
			m.getIndices(idx);
		}
		int corners = ni > 0 ? ni : nv;
		float[] out = new float[corners * k * k * stride];
		int w = 0;
		float[] a = new float[stride], b = new float[stride], c = new float[stride];
		for (int t = 0; t + 2 < corners; t += 3) {
			int ia = idx != null ? idx[t] & 0xFFFF : t, ib = idx != null ? idx[t + 1] & 0xFFFF : t + 1, ic = idx != null ? idx[t + 2] & 0xFFFF : t + 2;
			System.arraycopy(v, ia * stride, a, 0, stride);
			System.arraycopy(v, ib * stride, b, 0, stride);
			System.arraycopy(v, ic * stride, c, 0, stride);
			for (int i = 0; i < k; i++)
				for (int j = 0; j < k - i; j++) {
					w = put(out, w, a, b, c, i, j, k, stride);
					w = put(out, w, a, b, c, i + 1, j, k, stride);
					w = put(out, w, a, b, c, i, j + 1, k, stride);
					if (i + j < k - 1) {
						w = put(out, w, a, b, c, i + 1, j, k, stride);
						w = put(out, w, a, b, c, i + 1, j + 1, k, stride);
						w = put(out, w, a, b, c, i, j + 1, k, stride);
					}
				}
		}
		return out;
	}

	private static int put(float[] out, int w, float[] a, float[] b, float[] c, int i, int j, int k, int stride) {
		float u = i / (float) k, v = j / (float) k, s = 1f - u - v;
		for (int q = 0; q < stride; q++) out[w + q] = a[q] * s + b[q] * u + c[q] * v;
		return w + stride;
	}

	private static void replace(Node n, ObjectMap<Mesh, Mesh> swap) {
		replace(n, swap, null);
	}

	/** splitOf: the new mesh -> its cut (the part's range grows k*k times; 1/k*k when going back to the model's mesh). */
	private static void replace(Node n, ObjectMap<Mesh, Mesh> swap, ObjectMap<Mesh, Integer> splitOf) {
		for (NodePart p : n.parts) {
			if (p.meshPart == null) continue;
			Mesh from = p.meshPart.mesh;
			Mesh m = swap.get(from);
			if (m != null) {
				// the instance's own part (the model's part is shared by every copy of the model)
				com.badlogic.gdx.graphics.g3d.model.MeshPart mp = new com.badlogic.gdx.graphics.g3d.model.MeshPart(p.meshPart);
				Integer k = splitOf != null ? splitOf.get(m) : SPLIT.get(from);
				if (k != null && k > 1) {
					if (splitOf != null) {
						mp.offset *= k * k;
						mp.size *= k * k;
					} else {
						mp.offset /= k * k;
						mp.size /= k * k;
					}
				}
				mp.mesh = m;
				mp.update();
				p.meshPart = mp;
			}
		}
		for (Node c : n.getChildren()) replace(c, swap, splitOf);
	}

	/** A copy of the mesh with a light level per corner (a vertex color, read by every lit render mode). */
	static Mesh withLight(Mesh m, byte[] lv, int k) {
		VertexAttributes va = m.getVertexAttributes();
		if (k > 1) {
			// the cut copy: separate corners, no indices
			float[] src = subdivide(m, k);
			int stride = va.vertexSize / 4, n = src.length / stride;
			VertexAttribute col = va.findByUsage(VertexAttributes.Usage.ColorUnpacked);
			if (col != null) {
				int off = col.offset / 4;
				for (int i = 0; i < n; i++) {
					float l = (lv[i] & 0xFF) / 255f;
					src[i * stride + off] *= l;
					src[i * stride + off + 1] *= l;
					src[i * stride + off + 2] *= l;
				}
				Mesh out = new Mesh(true, n, 0, va);
				out.setVertices(src);
				return out;
			}
			if (va.findByUsage(VertexAttributes.Usage.ColorPacked) != null) return null;
			VertexAttribute[] attrs = new VertexAttribute[va.size() + 1];
			for (int i = 0; i < va.size(); i++) attrs[i] = va.get(i);
			attrs[va.size()] = VertexAttribute.ColorUnpacked();
			int ns = stride + 4;
			float[] dst = new float[n * ns];
			for (int i = 0; i < n; i++) {
				System.arraycopy(src, i * stride, dst, i * ns, stride);
				float l = (lv[i] & 0xFF) / 255f;
				dst[i * ns + stride] = l;
				dst[i * ns + stride + 1] = l;
				dst[i * ns + stride + 2] = l;
				dst[i * ns + stride + 3] = 1f;
			}
			Mesh out = new Mesh(true, n, 0, attrs);
			out.setVertices(dst);
			return out;
		}
		if (va.findByUsage(VertexAttributes.Usage.ColorUnpacked) != null || va.findByUsage(VertexAttributes.Usage.ColorPacked) != null) {
			// it has colors already: multiply them
			Mesh c = m.copy(true);
			int stride = va.vertexSize / 4;
			VertexAttribute col = va.findByUsage(VertexAttributes.Usage.ColorUnpacked);
			if (col == null) return null;
			int off = col.offset / 4;
			float[] v = new float[c.getNumVertices() * stride];
			c.getVertices(v);
			for (int i = 0; i < c.getNumVertices(); i++) {
				float l = (lv[i] & 0xFF) / 255f;
				v[i * stride + off] *= l;
				v[i * stride + off + 1] *= l;
				v[i * stride + off + 2] *= l;
			}
			c.setVertices(v);
			return c;
		}
		VertexAttribute[] attrs = new VertexAttribute[va.size() + 1];
		for (int i = 0; i < va.size(); i++) attrs[i] = va.get(i);
		attrs[va.size()] = VertexAttribute.ColorUnpacked();
		int n = m.getNumVertices(), stride = va.vertexSize / 4, ns = stride + 4;
		float[] src = new float[n * stride];
		m.getVertices(src);
		float[] dst = new float[n * ns];
		for (int i = 0; i < n; i++) {
			System.arraycopy(src, i * stride, dst, i * ns, stride);
			float l = (lv[i] & 0xFF) / 255f;
			dst[i * ns + stride] = l;
			dst[i * ns + stride + 1] = l;
			dst[i * ns + stride + 2] = l;
			dst[i * ns + stride + 3] = 1f;
		}
		int ni = m.getNumIndices();
		Mesh out = new Mesh(true, n, ni, attrs);
		out.setVertices(dst);
		if (ni > 0) {
			short[] idx = new short[ni];
			m.getIndices(idx);
			out.setIndices(idx);
		}
		return out;
	}

	// ------------------------------------------------------------------ baking (editor)

	/** Progress 0..1 of a running bake, -1 = none. */
	public static volatile float progress = -1f;

	public interface Done {
		/** ok, a line for the user (how many elements, or why it failed). */
		void done(boolean ok, String message);
	}

	/**
	 * Works out the light of the scenery and writes "lighting/scene.bake" of the project. Reads the meshes on this
	 * thread (call on the GL thread), traces the rays on a background thread, then calls done on the GL thread.
	 */
	public static void bake(final World3D w, final String scene, final float aoDistance, final Done done) {
		if (progress >= 0f) {
			done.done(false, "busy");
			return;
		}
		final Scene s = new Scene();
		final Array<Object3D> receivers = new Array<Object3D>();
		for (Object3D o : w.objects) {
			if (!bakeable(o)) continue;
			o.sync();
			restore(o); // measured on the model's own meshes, not on an older baked copy
			APPLIED.remove(o);
			receivers.add(o);
		}
		// occluders: the same scenery (moving elements change: they keep live shadows)
		int verts = 0;
		for (Object3D o : receivers) {
			s.addTriangles(o);
			for (Mesh m : originalMeshes(o)) verts += m.getNumVertices();
		}
		if (receivers.size == 0) {
			done.done(false, "none");
			return;
		}
		if (verts > MAX_VERTICES) {
			done.done(false, "too_big");
			return;
		}
		// the corners to light: world position + normal, read now (meshes belong to the GL thread)
		final Array<String> names = new Array<String>();
		final Array<Array<float[]>> corners = new Array<Array<float[]>>();
		final Array<IntArray> splits = new Array<IntArray>();
		for (Object3D o : receivers) {
			names.add(o.getName());
			IntArray ks = new IntArray();
			corners.add(s.corners(o, ks));
			splits.add(ks);
		}
		final Vector3 toSun = new Vector3(w.sunDir).scl(-1).nor();
		final boolean sunOn = w.sunEnabled && toSun.y > 0.02f;
		final float sunI = sunOn ? w.sunIntensity : 0f, ambI = Math.max(0.05f, w.ambientIntensity * 0.6f);
		progress = 0f;
		new Thread(new Runnable() {
			@Override
			public void run() {
				final Data d = new Data();
				String err = null;
				try {
					s.build();
					int total = 0, doneV = 0;
					for (Array<float[]> c : corners) for (float[] a : c) total += a.length / 6;
					for (int i = 0; i < names.size; i++) {
						Array<byte[]> lv = new Array<byte[]>();
						for (float[] a : corners.get(i)) {
							int n = a.length / 6;
							byte[] b = new byte[n];
							for (int k = 0; k < n; k++) {
								b[k] = (byte) Math.round(255f * s.light(a, k * 6, toSun, sunI, ambI, aoDistance));
								if ((++doneV & 255) == 0) progress = doneV / (float) Math.max(1, total);
							}
							lv.add(b);
						}
						d.levels.put(names.get(i), lv);
						d.splits.put(names.get(i), splits.get(i));
					}
					java.io.File f = new java.io.File(Assets3D.projectPath + "/lighting" + fileName(scene));
					f.getParentFile().mkdirs();
					java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
					try {
						fo.write(write(d));
					} finally {
						fo.close();
					}
				} catch (Throwable t) {
					err = String.valueOf(t);
				}
				final String e = err;
				Gdx.app.postRunnable(new Runnable() {
					@Override
					public void run() {
						progress = -1f;
						if (e == null) {
							// the elements are given the new light at the next frame
							forget();
							reapply();
						}
						done.done(e == null, e == null ? String.valueOf(names.size) : e);
					}
				});
			}
		}, "star3d-bake").start();
	}

	/** Deletes the baked light of the scene (the scenery is lit live again). */
	public static void clear(World3D w, String scene) {
		new java.io.File(Assets3D.projectPath + "/lighting" + fileName(scene)).delete();
		forget();
		for (Object3D o : w.objects) restore(o);
		reapply();
	}

	/** The element's meshes as the model has them (before any baked copy). */
	private static Array<Mesh> originalMeshes(Object3D o) {
		return meshes(o);
	}

	static Mesh original(Mesh m) {
		Mesh o = ORIGINAL.get(m);
		return o == null ? m : o;
	}

	/** The scenery's triangles in a grid of cells, for rays. */
	static final class Scene {
		final FloatArray tri = new FloatArray(); // 9 floats per triangle
		float minX, minY, minZ, cell;
		int nx, ny, nz;
		IntArray[] cells;
		int[] stamp;
		int ray;
		private final Matrix4 m = new Matrix4();
		private final Matrix3 nm = new Matrix3();
		private final Vector3 a = new Vector3(), b = new Vector3();

		/** Every drawn triangle of the element, in world meters. */
		void addTriangles(Object3D o) {
			for (Node n : o.instance.nodes) addNode(o, n);
		}

		private void addNode(Object3D o, Node n) {
			for (NodePart p : n.parts) {
				if (!p.enabled || p.meshPart == null || p.meshPart.primitiveType != GL20.GL_TRIANGLES) continue;
				Mesh mesh = p.meshPart.mesh;
				m.set(o.instance.transform).mul(n.globalTransform);
				int stride = mesh.getVertexSize() / 4;
				int posOff = mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset / 4;
				float[] v = new float[mesh.getNumVertices() * stride];
				mesh.getVertices(v);
				int off = p.meshPart.offset, size = p.meshPart.size;
				short[] idx = null;
				if (mesh.getNumIndices() > 0) {
					idx = new short[mesh.getNumIndices()];
					mesh.getIndices(idx);
				}
				for (int i = off; i + 2 < off + size; i += 3)
					for (int k = 0; k < 3; k++) {
						int vi = idx != null ? (idx[i + k] & 0xFFFF) : i + k;
						a.set(v[vi * stride + posOff], v[vi * stride + posOff + 1], v[vi * stride + posOff + 2]).mul(m);
						tri.add(a.x, a.y, a.z);
					}
			}
			for (Node c : n.getChildren()) addNode(o, c);
		}

		/** Position (3) + normal (3) in world space of every corner of each mesh of the element. */
		Array<float[]> corners(Object3D o, IntArray splits) {
			Array<float[]> out = new Array<float[]>();
			Array<Mesh> ms = meshes(o);
			for (Mesh mesh : ms) {
				// the node that draws this mesh first gives its matrix
				Node owner = ownerOf(o, mesh);
				m.set(o.instance.transform);
				if (owner != null) m.mul(owner.globalTransform);
				nm.set(m).inv().transpose();
				int k = splitFor(mesh, m);
				splits.add(k);
				int stride = mesh.getVertexSize() / 4;
				float[] v;
				if (k > 1) v = subdivide(mesh, k);
				else {
					v = new float[mesh.getNumVertices() * stride];
					mesh.getVertices(v);
				}
				int n = v.length / stride;
				int posOff = mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset / 4;
				VertexAttribute na = mesh.getVertexAttribute(VertexAttributes.Usage.Normal);
				float[] c = new float[n * 6];
				for (int i = 0; i < n; i++) {
					a.set(v[i * stride + posOff], v[i * stride + posOff + 1], v[i * stride + posOff + 2]).mul(m);
					if (na != null) b.set(v[i * stride + na.offset / 4], v[i * stride + na.offset / 4 + 1], v[i * stride + na.offset / 4 + 2]).mul(nm).nor();
					else b.set(0, 1, 0);
					c[i * 6] = a.x;
					c[i * 6 + 1] = a.y;
					c[i * 6 + 2] = a.z;
					c[i * 6 + 3] = b.x;
					c[i * 6 + 4] = b.y;
					c[i * 6 + 5] = b.z;
				}
				out.add(c);
			}
			return out;
		}

		private static Node ownerOf(Object3D o, Mesh mesh) {
			for (Node n : o.instance.nodes) {
				Node f = find(n, mesh);
				if (f != null) return f;
			}
			return null;
		}

		private static Node find(Node n, Mesh mesh) {
			for (NodePart p : n.parts) if (p.meshPart != null && p.meshPart.mesh == mesh) return n;
			for (Node c : n.getChildren()) {
				Node f = find(c, mesh);
				if (f != null) return f;
			}
			return null;
		}

		/** Puts the triangles in cells (about 48 cells along the longest side). */
		void build() {
			int nt = tri.size / 9;
			float mx = Float.MAX_VALUE, my = mx, mz = mx, Mx = -mx, My = -mx, Mz = -mx;
			float[] t = tri.items;
			for (int i = 0; i < nt * 9; i += 3) {
				mx = Math.min(mx, t[i]);
				my = Math.min(my, t[i + 1]);
				mz = Math.min(mz, t[i + 2]);
				Mx = Math.max(Mx, t[i]);
				My = Math.max(My, t[i + 1]);
				Mz = Math.max(Mz, t[i + 2]);
			}
			float span = Math.max(Mx - mx, Math.max(My - my, Mz - mz));
			cell = Math.max(0.05f, span / 48f);
			minX = mx - cell * 0.5f;
			minY = my - cell * 0.5f;
			minZ = mz - cell * 0.5f;
			nx = Math.max(1, (int) ((Mx - minX) / cell) + 2);
			ny = Math.max(1, (int) ((My - minY) / cell) + 2);
			nz = Math.max(1, (int) ((Mz - minZ) / cell) + 2);
			cells = new IntArray[nx * ny * nz];
			for (int i = 0; i < nt; i++) {
				int o = i * 9;
				float x0 = Math.min(t[o], Math.min(t[o + 3], t[o + 6])), x1 = Math.max(t[o], Math.max(t[o + 3], t[o + 6]));
				float y0 = Math.min(t[o + 1], Math.min(t[o + 4], t[o + 7])), y1 = Math.max(t[o + 1], Math.max(t[o + 4], t[o + 7]));
				float z0 = Math.min(t[o + 2], Math.min(t[o + 5], t[o + 8])), z1 = Math.max(t[o + 2], Math.max(t[o + 5], t[o + 8]));
				int ax = cx(x0), bx = cx(x1), ay = cy(y0), by = cy(y1), az = cz(z0), bz = cz(z1);
				for (int x = ax; x <= bx; x++)
					for (int y = ay; y <= by; y++)
						for (int z = az; z <= bz; z++) {
							int c = (x * ny + y) * nz + z;
							if (cells[c] == null) cells[c] = new IntArray(4);
							cells[c].add(i);
						}
			}
			stamp = new int[nt];
		}

		private int cx(float x) {
			return MathUtils.clamp((int) ((x - minX) / cell), 0, nx - 1);
		}

		private int cy(float y) {
			return MathUtils.clamp((int) ((y - minY) / cell), 0, ny - 1);
		}

		private int cz(float z) {
			return MathUtils.clamp((int) ((z - minZ) / cell), 0, nz - 1);
		}

		private static final float[] SUN_JITTER = {0f, 0f, 0f, 0.025f, 0.01f, -0.02f, -0.02f, -0.01f, 0.025f};

		/** Light level 0..1 of a corner: sky seen (ambient occlusion) and sun reached, mixed the way the live light mixes them. */
		float light(float[] c, int o, Vector3 toSun, float sunI, float ambI, float aoDist) {
			float px = c[o], py = c[o + 1], pz = c[o + 2], nx0 = c[o + 3], ny0 = c[o + 4], nz0 = c[o + 5];
			float ox = px + nx0 * 0.01f, oy = py + ny0 * 0.01f, oz = pz + nz0 * 0.01f;
			// ambient occlusion: 12 rays over the half sphere above the surface (more along the normal)
			float tx, ty, tz;
			if (Math.abs(nx0) < 0.9f) {
				tx = 0;
				ty = -nz0;
				tz = ny0;
			} else {
				tx = nz0;
				ty = 0;
				tz = -nx0;
			}
			float tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
			tx /= tl;
			ty /= tl;
			tz /= tl;
			float bx = ny0 * tz - nz0 * ty, by = nz0 * tx - nx0 * tz, bz = nx0 * ty - ny0 * tx;
			// the same 20 directions for every corner (a spiral over the half sphere): smooth shading without noise
			int hits = 0, rays = 20;
			for (int i = 0; i < rays; i++) {
				float u = (i + 0.5f) / rays, ang = i * 2.39996323f;
				float r = (float) Math.sqrt(u), h = (float) Math.sqrt(1f - u);
				float dx = tx * r * MathUtils.cos(ang) + bx * r * MathUtils.sin(ang) + nx0 * h;
				float dy = ty * r * MathUtils.cos(ang) + by * r * MathUtils.sin(ang) + ny0 * h;
				float dz = tz * r * MathUtils.cos(ang) + bz * r * MathUtils.sin(ang) + nz0 * h;
				if (hit(ox, oy, oz, dx, dy, dz, aoDist)) hits++;
			}
			float ao = 1f - 0.85f * hits / (float) rays;
			// sun: 3 rays toward a small sun disc (soft edges)
			float nl = Math.max(0f, nx0 * toSun.x + ny0 * toSun.y + nz0 * toSun.z);
			float sunVis = 1f;
			if (sunI > 0f && nl > 0f) {
				int lit = 0;
				for (int i = 0; i < 3; i++) {
					float jx = SUN_JITTER[i * 3], jy = SUN_JITTER[i * 3 + 1], jz = SUN_JITTER[i * 3 + 2];
					if (!hit(ox, oy, oz, toSun.x + jx, toSun.y + jy, toSun.z + jz, 500f)) lit++;
				}
				sunVis = lit / 3f;
			}
			float live = ambI + sunI * nl;
			float baked = ambI * ao + sunI * nl * sunVis;
			return MathUtils.clamp(baked / Math.max(0.0001f, live), 0.05f, 1f);
		}

		/** True when the ray from o along d meets a triangle closer than max. */
		boolean hit(float ox, float oy, float oz, float dx, float dy, float dz, float max) {
			float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
			dx /= len;
			dy /= len;
			dz /= len;
			ray++;
			// enter the grid
			float t0 = 0f, t1 = max;
			float[] lo = {minX, minY, minZ}, hi = {minX + nx * cell, minY + ny * cell, minZ + nz * cell}, oo = {ox, oy, oz}, dd = {dx, dy, dz};
			for (int k = 0; k < 3; k++) {
				if (Math.abs(dd[k]) < 1e-8f) {
					if (oo[k] < lo[k] || oo[k] > hi[k]) return false;
					continue;
				}
				float ta = (lo[k] - oo[k]) / dd[k], tb = (hi[k] - oo[k]) / dd[k];
				if (ta > tb) {
					float s = ta;
					ta = tb;
					tb = s;
				}
				t0 = Math.max(t0, ta);
				t1 = Math.min(t1, tb);
				if (t0 > t1) return false;
			}
			float sx = ox + dx * t0, sy = oy + dy * t0, sz = oz + dz * t0;
			int x = cx(sx), y = cy(sy), z = cz(sz);
			int stepX = dx > 0 ? 1 : -1, stepY = dy > 0 ? 1 : -1, stepZ = dz > 0 ? 1 : -1;
			float tdx = dx == 0 ? Float.MAX_VALUE : Math.abs(cell / dx), tdy = dy == 0 ? Float.MAX_VALUE : Math.abs(cell / dy), tdz = dz == 0 ? Float.MAX_VALUE : Math.abs(cell / dz);
			float tmx = dx == 0 ? Float.MAX_VALUE : t0 + ((minX + (x + (dx > 0 ? 1 : 0)) * cell) - sx) / dx;
			float tmy = dy == 0 ? Float.MAX_VALUE : t0 + ((minY + (y + (dy > 0 ? 1 : 0)) * cell) - sy) / dy;
			float tmz = dz == 0 ? Float.MAX_VALUE : t0 + ((minZ + (z + (dz > 0 ? 1 : 0)) * cell) - sz) / dz;
			float[] t = tri.items;
			while (true) {
				IntArray list = cells[(x * ny + y) * nz + z];
				if (list != null)
					for (int i = 0; i < list.size; i++) {
						int ti = list.items[i];
						if (stamp[ti] == ray) continue;
						stamp[ti] = ray;
						if (triangle(t, ti * 9, ox, oy, oz, dx, dy, dz, max)) return true;
					}
				float next = Math.min(tmx, Math.min(tmy, tmz));
				if (next > t1) return false;
				if (tmx <= tmy && tmx <= tmz) {
					x += stepX;
					tmx += tdx;
					if (x < 0 || x >= nx) return false;
				} else if (tmy <= tmz) {
					y += stepY;
					tmy += tdy;
					if (y < 0 || y >= ny) return false;
				} else {
					z += stepZ;
					tmz += tdz;
					if (z < 0 || z >= nz) return false;
				}
			}
		}

		/** Ray / triangle (Moller-Trumbore), both sides. */
		private static boolean triangle(float[] t, int o, float ox, float oy, float oz, float dx, float dy, float dz, float max) {
			float e1x = t[o + 3] - t[o], e1y = t[o + 4] - t[o + 1], e1z = t[o + 5] - t[o + 2];
			float e2x = t[o + 6] - t[o], e2y = t[o + 7] - t[o + 1], e2z = t[o + 8] - t[o + 2];
			float px = dy * e2z - dz * e2y, py = dz * e2x - dx * e2z, pz = dx * e2y - dy * e2x;
			float det = e1x * px + e1y * py + e1z * pz;
			if (Math.abs(det) < 1e-9f) return false;
			float inv = 1f / det;
			float sx = ox - t[o], sy = oy - t[o + 1], sz = oz - t[o + 2];
			float u = (sx * px + sy * py + sz * pz) * inv;
			if (u < 0f || u > 1f) return false;
			float qx = sy * e1z - sz * e1y, qy = sz * e1x - sx * e1z, qz = sx * e1y - sy * e1x;
			float v = (dx * qx + dy * qy + dz * qz) * inv;
			if (v < 0f || u + v > 1f) return false;
			float d = (e2x * qx + e2y * qy + e2z * qz) * inv;
			return d > 0.002f && d < max;
		}
	}
}
