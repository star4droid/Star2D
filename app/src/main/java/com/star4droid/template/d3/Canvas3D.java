package com.star4droid.template.d3;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;

import java.util.HashMap;

/**
 * A picture the game paints while it runs and shows on a 3D element: fog of war over a map (a dark sheet with holes
 * around your units), a territory or heat map, paint on a floor. Painting is done in memory; the picture is sent to the
 * screen once per frame, and only when something changed.
 */
public final class Canvas3D {
	private static final HashMap<String, Canvas3D> ALL = new HashMap<String, Canvas3D>();

	public final String name;
	public final int width, height;
	private Pixmap pix;
	private Texture tex;
	private boolean dirty = true;
	// world rectangle shown by the picture (x / z of two opposite corners)
	private float wx0 = 0, wz0 = 0, wx1 = 1, wz1 = 1;
	private final Color tmp = new Color();

	private Canvas3D(String name, int w, int h) {
		this.name = name;
		width = w;
		height = h;
		pix = new Pixmap(w, h, Pixmap.Format.RGBA8888);
		pix.setBlending(Pixmap.Blending.None); // colors replace what is there, alpha included (holes can be cut)
	}

	/** The canvas of that name, made on first use (size in pixels, 16..1024; 128 is plenty for fog of war). */
	public static synchronized Canvas3D get(String name, int width, int height) {
		String n = name == null ? "" : name;
		Canvas3D c = ALL.get(n);
		if (c == null || c.pix == null) {
			int w = Math.max(16, Math.min(1024, width)), h = Math.max(16, Math.min(1024, height));
			ALL.put(n, c = new Canvas3D(n, w, h));
		}
		return c;
	}

	public static synchronized Canvas3D get(String name) {
		Canvas3D c = ALL.get(name == null ? "" : name);
		return c != null ? c : get(name, 128, 128);
	}

	private int color(String hex) {
		try {
			tmp.set(Color.valueOf(hex == null || hex.isEmpty() ? "#00000000" : hex));
		} catch (Throwable t) {
			tmp.set(0, 0, 0, 0);
		}
		return Color.rgba8888(tmp);
	}

	/** Says which part of the world the picture covers: the ground point of its first corner and of the opposite one. */
	public Canvas3D map(float x0, float z0, float x1, float z1) {
		wx0 = x0;
		wz0 = z0;
		wx1 = x1 == x0 ? x0 + 1 : x1;
		wz1 = z1 == z0 ? z0 + 1 : z1;
		return this;
	}

	private float px(float x) {
		return (x - wx0) / (wx1 - wx0) * width;
	}

	private float pz(float z) {
		return (z - wz0) / (wz1 - wz0) * height;
	}

	/** Paints the whole picture with one color ("#000000CC" = dark and a little see-through, "#00000000" = clear). */
	public Canvas3D fill(String hex) {
		if (pix == null) return this;
		pix.setColor(color(hex));
		pix.fill();
		dirty = true;
		return this;
	}

	/** A filled circle around a ground point (world units, see {@link #map}). */
	public Canvas3D circle(float x, float z, float radius, String hex) {
		if (pix == null) return this;
		float rx = Math.abs(radius / (wx1 - wx0) * width), rz = Math.abs(radius / (wz1 - wz0) * height);
		int cx = Math.round(px(x)), cy = Math.round(pz(z)), r = Math.max(1, Math.round((rx + rz) * 0.5f));
		if (cx + r < 0 || cy + r < 0 || cx - r >= width || cy - r >= height) return this;
		pix.setColor(color(hex));
		pix.fillCircle(cx, cy, r);
		dirty = true;
		return this;
	}

	/** A circle whose color fades from the middle to nothing at the edge: soft holes in fog (cut with a clear color). */
	public Canvas3D softCircle(float x, float z, float radius, String hex) {
		if (pix == null) return this;
		int c = color(hex);
		float rx = Math.abs(radius / (wx1 - wx0) * width), rz = Math.abs(radius / (wz1 - wz0) * height), r = Math.max(1, (rx + rz) * 0.5f);
		float cx = px(x), cy = pz(z);
		int x0 = Math.max(0, (int) (cx - r)), x1 = Math.min(width - 1, (int) (cx + r)), y0 = Math.max(0, (int) (cy - r)), y1 = Math.min(height - 1, (int) (cy + r));
		int cr = (c >>> 24) & 0xff, cg = (c >>> 16) & 0xff, cb = (c >>> 8) & 0xff, ca = c & 0xff;
		for (int yy = y0; yy <= y1; yy++)
			for (int xx = x0; xx <= x1; xx++) {
				float d = (float) Math.sqrt((xx - cx) * (xx - cx) + (yy - cy) * (yy - cy)) / r;
				if (d >= 1) continue;
				float k = d < 0.6f ? 1 : 1 - (d - 0.6f) / 0.4f; // full inside, a soft rim
				int o = pix.getPixel(xx, yy);
				int nr = (int) (((o >>> 24) & 0xff) + (cr - ((o >>> 24) & 0xff)) * k), ng = (int) (((o >>> 16) & 0xff) + (cg - ((o >>> 16) & 0xff)) * k);
				int nb = (int) (((o >>> 8) & 0xff) + (cb - ((o >>> 8) & 0xff)) * k), na = (int) ((o & 0xff) + (ca - (o & 0xff)) * k);
				pix.drawPixel(xx, yy, (nr << 24) | (ng << 16) | (nb << 8) | na);
			}
		dirty = true;
		return this;
	}

	/** A filled rectangle between two ground points. */
	public Canvas3D rect(float x0, float z0, float x1, float z1, String hex) {
		if (pix == null) return this;
		int ax = Math.round(Math.min(px(x0), px(x1))), ay = Math.round(Math.min(pz(z0), pz(z1)));
		int w = Math.max(1, Math.round(Math.abs(px(x1) - px(x0)))), h = Math.max(1, Math.round(Math.abs(pz(z1) - pz(z0))));
		pix.setColor(color(hex));
		pix.fillRectangle(ax, ay, w, h);
		dirty = true;
		return this;
	}

	/** Alpha (0..1) of the picture at a ground point: is this place still covered by the fog? */
	public float alphaAt(float x, float z) {
		if (pix == null) return 0;
		int ix = (int) px(x), iy = (int) pz(z);
		if (ix < 0 || iy < 0 || ix >= width || iy >= height) return 0;
		return (pix.getPixel(ix, iy) & 0xff) / 255f;
	}

	private Texture texture() {
		if (tex == null && pix != null) {
			tex = new Texture(pix);
			tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
			dirty = false;
		}
		return tex;
	}

	/** Shows the picture on a 3D element (a PLANE over the map), see-through where the picture is. Call again after changing the element's look. */
	public Canvas3D showOn(Object item) {
		Object3D o = B3.o(item);
		Texture t = texture();
		if (o == null || o.instance == null || t == null) return this;
		for (Material m : o.instance.materials) {
			m.set(TextureAttribute.createDiffuse(t));
			m.set(new BlendingAttribute(true, 1f));
		}
		return this;
	}

	/**
	 * Lets every user shader read this picture by world position (worldTex(worldPos) in shader code; the built-in shader
	 * "builtin:fogofwar" darkens what it covers). Give that shader to the ground and to what stands on it: no sheet over
	 * the map is needed. Only one canvas at a time.
	 */
	public Canvas3D showToShaders() {
		UserShader.setWorldTexture(texture(), wx0, wz0, wx1, wz1);
		return this;
	}

	/** Engine: before a frame is drawn, sends the changed pictures to the screen memory. */
	static synchronized void upload() {
		if (ALL.isEmpty()) return;
		for (Canvas3D c : ALL.values())
			if (c.dirty && c.tex != null && c.pix != null) {
				c.tex.draw(c.pix, 0, 0);
				c.dirty = false;
			}
	}

	/** Engine: the 3D world closed. */
	static synchronized void disposeAll() {
		UserShader.setWorldTexture(null, 0, 0, 1, 1);
		for (Canvas3D c : ALL.values()) {
			try {
				if (c.tex != null) c.tex.dispose();
				if (c.pix != null) c.pix.dispose();
			} catch (Throwable ignored) {}
			c.tex = null;
			c.pix = null;
		}
		ALL.clear();
	}
}
