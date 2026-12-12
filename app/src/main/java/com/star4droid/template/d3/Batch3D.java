package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.game.ItemList;
import com.star4droid.template.game.Query;

import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Draws many copies of one model in very few draw calls (the copies are merged into one mesh every frame, which works
 * on every phone). For crowds of the same unit, trees, props, bullets: hundreds of copies cost about as much as a few
 * separate elements. The copies take the scene's sun, ambient light and fog, a tint each, and stand upright (they turn
 * around Y only). A model moved by bones is drawn in the pose its template has in this frame: all the copies of one
 * batch share that pose (one walking template for the walkers, one idle template for those who stand).
 */
public final class Batch3D {
	private static final int FLOATS = 10, MAX_VERTS = 30000; // per draw call
	private static final WeakHashMap<World3D, ArrayList<Batch3D>> ALL = new WeakHashMap<World3D, ArrayList<Batch3D>>();
	private static ShaderProgram shader;
	private static boolean shaderFailed;
	private static Texture white;
	private static Mesh mesh;
	private static float[] buf;

	private final Object3D template;
	// captured geometry, one entry per triangle corner: x y z nx ny nz u v, and the packed base color (alpha = uses the texture)
	private float[] geo;
	private float[] colors;
	private int corners;
	private Texture texture;
	// copies: x y z yaw scale tint(packed)
	private float[] inst = new float[6 * 64];
	private int count;
	private String followTag;
	private final WeakHashMap<Object3D, Float> tints = new WeakHashMap<Object3D, Float>();

	/** A part of the model moved by bones: its corners are computed again every frame from the template's current pose. */
	private static final class Skin {
		int start, count;
		Matrix4[] bones;
		float[] raw; // x y z nx ny nz per corner, before the bones
		int[] bi;
		float[] bw; // 4 per corner
	}

	private final ArrayList<Skin> skins = new ArrayList<Skin>();
	private int capturing;

	private Batch3D(Object3D template) {
		this.template = template;
	}

	/** The batch that draws copies of this element's model (made on first use). */
	public static synchronized Batch3D of(Object template) {
		Object3D t = B3.o(template);
		World3D w = B3.world();
		if (t == null || w == null) return null;
		ArrayList<Batch3D> list = ALL.get(w);
		if (list == null) ALL.put(w, list = new ArrayList<Batch3D>());
		for (int i = 0; i < list.size(); i++)
			if (list.get(i).template == t) return list.get(i);
		Batch3D b = new Batch3D(t);
		list.add(b);
		return b;
	}

	/** Forgets the copies added by hand. */
	public synchronized Batch3D clear() {
		count = 0;
		return this;
	}

	/** Adds a copy: place, heading in degrees, size (1 = like the template) and a tint ("#FFFFFF" = none). It stays until {@link #clear}. */
	public synchronized Batch3D add(float x, float y, float z, float yaw, float scale, String tintHex) {
		push(x, y, z, yaw, scale, packed(tintHex));
		return this;
	}

	private void push(float x, float y, float z, float yaw, float scale, float tint) {
		if (count * 6 == inst.length) inst = java.util.Arrays.copyOf(inst, inst.length * 2);
		int o = count++ * 6;
		inst[o] = x; inst[o + 1] = y; inst[o + 2] = z; inst[o + 3] = yaw; inst[o + 4] = scale; inst[o + 5] = tint;
	}

	private static float packed(String hex) {
		try {
			Color c = Color.valueOf(hex == null || hex.isEmpty() ? "#FFFFFF" : hex);
			return Color.toFloatBits(c.r, c.g, c.b, 1f);
		} catch (Throwable t) {
			return Color.WHITE.toFloatBits();
		}
	}

	/**
	 * Draws every living 3D element that carries the tag as a copy of the template, at its own place, heading and size,
	 * every frame. Hide those elements (Visible off) so they are not drawn twice: their scripts, behaviors and
	 * movement keep working. Empty tag = stop following.
	 */
	public synchronized Batch3D follow(String tag) {
		followTag = tag == null || tag.trim().isEmpty() ? null : tag.trim();
		return this;
	}

	/** Tint of one followed element (team color). */
	public synchronized Batch3D setTint(Object item, String hex) {
		Object3D o = B3.o(item);
		if (o != null) tints.put(o, packed(hex));
		return this;
	}

	/** Number of copies drawn in the last frame. */
	public int size() {
		return count;
	}

	// ------------------------------------------------------------------ geometry of the template

	private boolean capture() {
		if (geo != null) return corners > 0;
		geo = new float[0];
		if (template.instance == null) return false;
		try {
			template.instance.calculateTransforms();
			ArrayList<float[]> g = new ArrayList<float[]>(), c = new ArrayList<float[]>();
			skins.clear();
			capturing = 0;
			for (Node n : template.instance.nodes) collect(n, g, c);
			int total = 0;
			for (int i = 0; i < g.size(); i++) total += g.get(i).length / 8;
			float[] all = new float[total * 8], cols = new float[total];
			int o = 0, oc = 0;
			for (int i = 0; i < g.size(); i++) {
				System.arraycopy(g.get(i), 0, all, o, g.get(i).length);
				o += g.get(i).length;
				System.arraycopy(c.get(i), 0, cols, oc, c.get(i).length);
				oc += c.get(i).length;
			}
			geo = all;
			colors = cols;
			corners = total;
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "batch: cannot read the model of " + template.getName() + ": " + t);
			corners = 0;
		}
		return corners > 0;
	}

	private void collect(Node n, ArrayList<float[]> g, ArrayList<float[]> c) {
		for (NodePart p : n.parts) {
			if (!p.enabled || p.meshPart == null || p.meshPart.primitiveType != GL20.GL_TRIANGLES) continue;
			MeshPart mp = p.meshPart;
			Mesh m = mp.mesh;
			VertexAttribute pa = m.getVertexAttribute(VertexAttributes.Usage.Position), na = m.getVertexAttribute(VertexAttributes.Usage.Normal),
					ua = m.getVertexAttribute(VertexAttributes.Usage.TextureCoordinates);
			if (pa == null) continue;
			int stride = m.getVertexSize() / 4;
			float[] v = new float[m.getNumVertices() * stride];
			m.getVertices(v);
			short[] idx = null;
			if (m.getNumIndices() > 0) {
				idx = new short[m.getNumIndices()];
				m.getIndices(idx);
			}
			Material mat = p.material;
			Color base = new Color(Color.WHITE);
			Texture tex = null;
			if (mat != null) {
				ColorAttribute d = (ColorAttribute) mat.get(ColorAttribute.Diffuse);
				if (d != null) base.set(d.color);
				TextureAttribute t = (TextureAttribute) mat.get(TextureAttribute.Diffuse);
				if (t != null && t.textureDescription != null) tex = t.textureDescription.texture;
			}
			if (tex != null && texture == null) texture = tex;
			boolean textured = tex != null && tex == texture && ua != null;
			float col = Color.toFloatBits(base.r, base.g, base.b, textured ? 1f : 0f);
			Matrix4 tr = n.globalTransform;
			Vector3 pos = new Vector3(), nor = new Vector3();
			float[] out = new float[mp.size * 8], oc = new float[mp.size];
			int po = pa.offset / 4, no = na == null ? -1 : na.offset / 4, uo = ua == null ? -1 : ua.offset / 4;
			float sx = Math.abs(template.scale.x), sy = Math.abs(template.scale.y), sz = Math.abs(template.scale.z);
			// bone weights: pairs (bone index, weight), up to 4 used
			int[] wo = new int[4];
			int wn = 0;
			if (p.bones != null && p.bones.length > 0)
				for (VertexAttribute va : m.getVertexAttributes())
					if (va.usage == VertexAttributes.Usage.BoneWeight && wn < 4) wo[wn++] = va.offset / 4;
			Skin skin = null;
			if (wn > 0) {
				skin = new Skin();
				skin.start = capturing;
				skin.count = mp.size;
				skin.bones = p.bones;
				skin.raw = new float[mp.size * 6];
				skin.bi = new int[mp.size * 4];
				skin.bw = new float[mp.size * 4];
				skins.add(skin);
			}
			capturing += mp.size;
			for (int i = 0; i < mp.size; i++) {
				int vi = idx != null ? idx[mp.offset + i] & 0xFFFF : mp.offset + i;
				int b = vi * stride;
				pos.set(v[b + po], v[b + po + 1], v[b + po + 2]).mul(tr);
				if (no >= 0) nor.set(v[b + no], v[b + no + 1], v[b + no + 2]).rot(tr).nor();
				else nor.set(0, 1, 0);
				if (skin != null) {
					int ro = i * 6;
					skin.raw[ro] = v[b + po]; skin.raw[ro + 1] = v[b + po + 1]; skin.raw[ro + 2] = v[b + po + 2];
					skin.raw[ro + 3] = no >= 0 ? v[b + no] : 0; skin.raw[ro + 4] = no >= 0 ? v[b + no + 1] : 1; skin.raw[ro + 5] = no >= 0 ? v[b + no + 2] : 0;
					for (int k = 0; k < wn; k++) {
						int bidx = (int) v[b + wo[k]];
						skin.bi[i * 4 + k] = bidx >= 0 && bidx < p.bones.length ? bidx : 0;
						skin.bw[i * 4 + k] = v[b + wo[k] + 1];
					}
				}
				int o = i * 8;
				out[o] = pos.x * sx; out[o + 1] = pos.y * sy; out[o + 2] = pos.z * sz;
				out[o + 3] = nor.x; out[o + 4] = nor.y; out[o + 5] = nor.z;
				out[o + 6] = uo >= 0 ? v[b + uo] : 0;
				out[o + 7] = uo >= 0 ? v[b + uo + 1] : 0;
				oc[i] = col;
			}
			g.add(out);
			c.add(oc);
		}
		for (Node ch : n.getChildren()) collect(ch, g, c);
	}

	/** Moves the corners of the boned parts to the template's pose of this frame (all copies share it). */
	private void reskin() {
		if (skins.isEmpty()) return;
		float sx = Math.abs(template.scale.x), sy = Math.abs(template.scale.y), sz = Math.abs(template.scale.z);
		for (int si = 0; si < skins.size(); si++) {
			Skin k = skins.get(si);
			Matrix4[] bones = k.bones;
			if (bones == null) continue;
			for (int i = 0; i < k.count; i++) {
				int ro = i * 6, wo = i * 4, go = (k.start + i) * 8;
				float x = k.raw[ro], y = k.raw[ro + 1], z = k.raw[ro + 2], nx = k.raw[ro + 3], ny = k.raw[ro + 4], nz = k.raw[ro + 5];
				float ox = 0, oy = 0, oz = 0, onx = 0, ony = 0, onz = 0, wsum = 0;
				for (int j = 0; j < 4; j++) {
					float w = k.bw[wo + j];
					if (w <= 0) continue;
					Matrix4 bm = bones[k.bi[wo + j]];
					if (bm == null) continue;
					float[] mv = bm.val;
					ox += w * (mv[Matrix4.M00] * x + mv[Matrix4.M01] * y + mv[Matrix4.M02] * z + mv[Matrix4.M03]);
					oy += w * (mv[Matrix4.M10] * x + mv[Matrix4.M11] * y + mv[Matrix4.M12] * z + mv[Matrix4.M13]);
					oz += w * (mv[Matrix4.M20] * x + mv[Matrix4.M21] * y + mv[Matrix4.M22] * z + mv[Matrix4.M23]);
					onx += w * (mv[Matrix4.M00] * nx + mv[Matrix4.M01] * ny + mv[Matrix4.M02] * nz);
					ony += w * (mv[Matrix4.M10] * nx + mv[Matrix4.M11] * ny + mv[Matrix4.M12] * nz);
					onz += w * (mv[Matrix4.M20] * nx + mv[Matrix4.M21] * ny + mv[Matrix4.M22] * nz);
					wsum += w;
				}
				if (wsum <= 0) continue; // no bone: keeps the captured place
				float nl = (float) Math.sqrt(onx * onx + ony * ony + onz * onz);
				if (nl < 1e-6f) nl = 1;
				geo[go] = ox / wsum * sx; geo[go + 1] = oy / wsum * sy; geo[go + 2] = oz / wsum * sz;
				geo[go + 3] = onx / nl; geo[go + 4] = ony / nl; geo[go + 5] = onz / nl;
			}
		}
	}

	// ------------------------------------------------------------------ engine

	/** Engine: after the solid elements of a camera view, before particles. */
	static void renderAll(World3D w, Camera cam) {
		ArrayList<Batch3D> list;
		synchronized (Batch3D.class) {
			list = ALL.get(w);
			if (list == null || list.isEmpty()) return;
			list = new ArrayList<Batch3D>(list);
		}
		boolean begun = false;
		for (int i = 0; i < list.size(); i++) {
			Batch3D b = list.get(i);
			synchronized (b) {
				if (b.template.isDestroyed()) continue;
				if (b.followTag != null) b.gather();
				if (b.count == 0 || !b.capture()) continue;
				b.reskin();
				if (!begun) {
					if (!begin(w, cam)) return;
					begun = true;
				}
				b.draw(cam);
			}
		}
		if (begun) {
			Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
			Gdx.gl.glEnable(GL20.GL_BLEND);
		}
	}

	private void gather() {
		count = 0;
		ItemList items = Query.withTag(followTag);
		float ts = Math.abs(template.scale.x) < 1e-5f ? 1 : Math.abs(template.scale.x);
		float whiteBits = Color.WHITE.toFloatBits();
		for (int i = 0; i < items.size(); i++) {
			PlayerItem it = items.get(i);
			if (!(it instanceof Object3D) || it == template) continue;
			Object3D o = (Object3D) it;
			if (!o.isVisible()) continue; // hidden elements stay hidden
			o.batchedFrame = Gdx.graphics.getFrameId(); // the scene stops drawing it itself
			Float tint = tints.get(o);
			push(o.position.x, o.position.y, o.position.z, o.getYaw3(), Math.abs(o.scale.x) / ts, tint == null ? whiteBits : tint);
		}
	}

	private static boolean begin(World3D w, Camera cam) {
		if (shader == null && !shaderFailed) {
			String vs = "attribute vec3 a_position;\nattribute vec3 a_normal;\nattribute vec4 a_color;\nattribute vec4 a_tint;\nattribute vec2 a_texCoord0;\n"
					+ "uniform mat4 u_projView;\nuniform vec3 u_lightDir;\nuniform vec3 u_sun;\nuniform vec3 u_ambient;\nuniform vec3 u_camPos;\nuniform vec3 u_fog;\n"
					+ "varying vec3 v_col;\nvarying vec2 v_uv;\nvarying float v_mix;\nvarying float v_fog;\n"
					+ "void main(){\n float nd = max(dot(normalize(a_normal), -u_lightDir), 0.0);\n v_col = a_color.rgb * a_tint.rgb * (u_ambient + u_sun * nd);\n"
					+ " v_mix = step(0.5, a_color.a);\n v_uv = a_texCoord0;\n"
					+ " v_fog = u_fog.x * clamp((distance(a_position, u_camPos) - u_fog.y) / max(0.001, u_fog.z - u_fog.y), 0.0, 1.0);\n"
					+ " gl_Position = u_projView * vec4(a_position, 1.0);\n}";
			String fs = "#ifdef GL_ES\nprecision mediump float;\n#endif\nuniform sampler2D u_tex;\nuniform vec3 u_fogColor;\n"
					+ "varying vec3 v_col;\nvarying vec2 v_uv;\nvarying float v_mix;\nvarying float v_fog;\n"
					+ "void main(){\n vec3 c = v_col * mix(vec3(1.0), texture2D(u_tex, v_uv).rgb, v_mix);\n gl_FragColor = vec4(mix(c, u_fogColor, v_fog), 1.0);\n}";
			ShaderProgram sp = new ShaderProgram(vs, fs);
			if (sp.isCompiled()) shader = sp;
			else {
				shaderFailed = true;
				Gdx.app.error("Star2D-3D", "batch shader: " + sp.getLog());
				sp.dispose();
			}
		}
		if (shader == null) return false;
		if (mesh == null) {
			mesh = new Mesh(false, MAX_VERTS, 0, VertexAttribute.Position(), VertexAttribute.Normal(), VertexAttribute.ColorPacked(),
					new VertexAttribute(VertexAttributes.Usage.ColorPacked, 4, "a_tint"), VertexAttribute.TexCoords(0));
			buf = new float[MAX_VERTS * FLOATS];
		}
		if (white == null) {
			Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
			pm.setColor(Color.WHITE);
			pm.fill();
			white = new Texture(pm);
			pm.dispose();
		}
		GL20 gl = Gdx.gl;
		gl.glEnable(GL20.GL_DEPTH_TEST);
		gl.glDepthFunc(GL20.GL_LEQUAL);
		gl.glDepthMask(true);
		gl.glDisable(GL20.GL_BLEND);
		gl.glEnable(GL20.GL_CULL_FACE);
		gl.glCullFace(GL20.GL_BACK);
		shader.bind();
		shader.setUniformMatrix("u_projView", cam.combined);
		shader.setUniformf("u_lightDir", w.sunDir.x, w.sunDir.y, w.sunDir.z);
		// the same light values the user shaders get
		if (w.sunEnabled) shader.setUniformf("u_sun", w.sunColor.r, w.sunColor.g, w.sunColor.b);
		else shader.setUniformf("u_sun", 0f, 0f, 0f);
		shader.setUniformf("u_ambient", w.ambient.r, w.ambient.g, w.ambient.b);
		shader.setUniformf("u_camPos", cam.position.x, cam.position.y, cam.position.z);
		shader.setUniformf("u_fog", w.fogEnabled ? 1f : 0f, w.fogNear, w.fogFar);
		shader.setUniformf("u_fogColor", w.fogColor.r, w.fogColor.g, w.fogColor.b);
		shader.setUniformi("u_tex", 0);
		return true;
	}

	private void draw(Camera cam) {
		(texture != null ? texture : white).bind(0);
		int n = 0; // vertices in buf
		float far2 = cam.far * cam.far;
		for (int k = 0; k < count; k++) {
			int io = k * 6;
			float ix = inst[io], iy = inst[io + 1], iz = inst[io + 2], sc = inst[io + 4], tint = inst[io + 5];
			float dx = ix - cam.position.x, dy = iy - cam.position.y, dz = iz - cam.position.z;
			if (dx * dx + dy * dy + dz * dz > far2) continue; // beyond the view distance
			float cs = MathUtils.cosDeg(inst[io + 3]), sn = MathUtils.sinDeg(inst[io + 3]);
			if (n + corners > MAX_VERTS) {
				flush(n);
				n = 0;
				if (corners > MAX_VERTS) return; // one copy alone is too big for a batch
			}
			int o = n * FLOATS;
			for (int i = 0; i < corners; i++, o += FLOATS) {
				int g = i * 8;
				float px = geo[g], py = geo[g + 1], pz = geo[g + 2], nx = geo[g + 3], nz = geo[g + 5];
				buf[o] = (px * cs + pz * sn) * sc + ix;
				buf[o + 1] = py * sc + iy;
				buf[o + 2] = (-px * sn + pz * cs) * sc + iz;
				buf[o + 3] = nx * cs + nz * sn;
				buf[o + 4] = geo[g + 4];
				buf[o + 5] = -nx * sn + nz * cs;
				buf[o + 6] = colors[i];
				buf[o + 7] = tint;
				buf[o + 8] = geo[g + 6];
				buf[o + 9] = geo[g + 7];
			}
			n += corners;
		}
		flush(n);
	}

	private static void flush(int verts) {
		if (verts <= 0) return;
		mesh.setVertices(buf, 0, verts * FLOATS);
		mesh.render(shader, GL20.GL_TRIANGLES, 0, verts);
	}

	/** Engine: the world closed. */
	static synchronized void dispose(World3D w) {
		ALL.remove(w);
	}
}
