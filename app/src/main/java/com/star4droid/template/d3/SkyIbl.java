package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Cubemap;
import com.badlogic.gdx.graphics.CubemapData;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.BufferUtils;

import java.nio.ByteBuffer;

/**
 * Lighting from the scene's sky picture (an equirectangular panorama, like the sky samples): the PBR render mode reads the
 * light around an element from it, so metal, paint and glass reflect the real sky of the scene and the ambient light takes
 * its colors (a sunset sky gives warm sides, a night sky dark reflections).
 * Built once per sky picture on the CPU (a quarter of a second on a phone): a sharp reflection cube with blurrier levels
 * for rougher surfaces, and a soft light cube from spherical harmonics.
 */
public final class SkyIbl {
	private SkyIbl() {}

	public static final class Result {
		public Cubemap diffuse, specular;
		public String key;
		/** Toward the brightest spot of the sky (the sun), and how much brighter than the average sky it is. */
		public final com.badlogic.gdx.math.Vector3 toSun = new com.badlogic.gdx.math.Vector3(0, 1, 0);
		public float sunStrength;

		public void dispose() {
			if (diffuse != null) diffuse.dispose();
			if (specular != null) specular.dispose();
			diffuse = specular = null;
		}
	}

	/** Turn of the panorama around the vertical axis so reflections line up with the drawn sky (degrees). */
	static float yawOffset = 0f;

	private static final int SPEC = 128, LEVELS = 8, DIFF = 16;

	/** Builds the lighting of a sky picture (project path like "/skies/x.jpg"); null when the picture can't be read. */
	public static Result build(String path) {
		FileHandle f = Assets3D.file(path, "images");
		if (f == null || !f.exists()) return null;
		Pixmap src;
		try {
			src = new Pixmap(f);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "sky lighting: " + t);
			return null;
		}
		try {
			// linear light, 512 x 256, then smaller copies for the rougher levels
			int w0 = 512, h0 = 256;
			float[][] pyr = new float[6][];
			int[] pw = new int[6], ph = new int[6];
			pyr[0] = toLinear(src, w0, h0);
			pw[0] = w0;
			ph[0] = h0;
			for (int i = 1; i < 6; i++) {
				pw[i] = pw[i - 1] / 2;
				ph[i] = ph[i - 1] / 2;
				pyr[i] = half(pyr[i - 1], pw[i - 1], ph[i - 1]);
			}
			Result r = new Result();
			r.specular = cube(specularLevels(pyr, pw, ph), SPEC, LEVELS, true);
			r.diffuse = cube(new byte[][][]{diffuse(pyr[4], pw[4], ph[4])}, DIFF, 1, false);
			r.key = path;
			findSun(pyr[3], pw[3], ph[3], r);
			return r;
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "sky lighting: " + t);
			return null;
		} finally {
			src.dispose();
		}
	}

	/** The brightest spot above the horizon, as a direction (the inverse of sample()). */
	private static void findSun(float[] img, int w, int h, Result r) {
		float best = -1, sum = 0;
		int bx = 0, by = 0, n = 0;
		for (int y = 0; y < h / 2; y++)
			for (int x = 0; x < w; x++) {
				int i = (y * w + x) * 3;
				float l = img[i] * 0.2126f + img[i + 1] * 0.7152f + img[i + 2] * 0.0722f;
				sum += l;
				n++;
				if (l > best) { best = l; bx = x; by = y; }
			}
		float u = (bx + 0.5f) / w, v = (by + 0.5f) / h;
		float phi = (float) ((u - 0.5) * 2 * Math.PI), theta = (float) (v * Math.PI);
		float sinT = (float) Math.sin(theta);
		float cx = sinT * (float) Math.sin(phi), cz = -sinT * (float) Math.cos(phi), dy = (float) Math.cos(theta);
		double yaw = Math.toRadians(yawOffset);
		// sample() turned (x, z) by +yaw before the lookup: turn back
		float dx = (float) (cx * Math.cos(yaw) + cz * Math.sin(yaw)), dz = (float) (-cx * Math.sin(yaw) + cz * Math.cos(yaw));
		r.toSun.set(dx, Math.max(0.02f, dy), dz).nor();
		r.sunStrength = n > 0 && sum > 0 ? best / (sum / n) : 0;
	}

	// ------------------------------------------------------------------ picture

	private static float lin(int c) {
		float v = c / 255f;
		return v <= 0.04045f ? v / 12.92f : (float) Math.pow((v + 0.055f) / 1.055f, 2.4f);
	}

	private static int srgb(float v) {
		v = Math.max(0f, v);
		float s = v <= 0.0031308f ? v * 12.92f : 1.055f * (float) Math.pow(v, 1f / 2.4f) - 0.055f;
		return Math.max(0, Math.min(255, Math.round(s * 255f)));
	}

	private static final float[] LUT = new float[256];

	static {
		for (int i = 0; i < 256; i++) LUT[i] = lin(i);
	}

	private static float[] toLinear(Pixmap p, int w, int h) {
		float[] out = new float[w * h * 3];
		int sw = p.getWidth(), sh = p.getHeight();
		for (int y = 0; y < h; y++) {
			int y0 = y * sh / h, y1 = Math.max(y0 + 1, (y + 1) * sh / h);
			for (int x = 0; x < w; x++) {
				int x0 = x * sw / w, x1 = Math.max(x0 + 1, (x + 1) * sw / w);
				float r = 0, g = 0, b = 0;
				int n = 0;
				// a few samples of the box (fast on 2048 wide pictures)
				int sx = Math.max(1, (x1 - x0) / 2), sy = Math.max(1, (y1 - y0) / 2);
				for (int yy = y0; yy < y1; yy += sy)
					for (int xx = x0; xx < x1; xx += sx) {
						int c = p.getPixel(xx, yy);
						r += LUT[(c >>> 24) & 255];
						g += LUT[(c >>> 16) & 255];
						b += LUT[(c >>> 8) & 255];
						n++;
					}
				int i = (y * w + x) * 3;
				out[i] = r / n;
				out[i + 1] = g / n;
				out[i + 2] = b / n;
			}
		}
		return out;
	}

	private static float[] half(float[] a, int w, int h) {
		int hw = w / 2, hh = h / 2;
		float[] o = new float[hw * hh * 3];
		for (int y = 0; y < hh; y++)
			for (int x = 0; x < hw; x++)
				for (int c = 0; c < 3; c++) {
					int i0 = ((2 * y) * w + 2 * x) * 3 + c, i1 = ((2 * y + 1) * w + 2 * x) * 3 + c;
					o[(y * hw + x) * 3 + c] = (a[i0] + a[i0 + 3] + a[i1] + a[i1 + 3]) * 0.25f;
				}
		return o;
	}

	/** Bilinear sample of a panorama in direction (x, y, z); out = rgb. */
	private static void sample(float[] img, int w, int h, float dx, float dy, float dz, float[] out) {
		double yaw = Math.toRadians(yawOffset);
		float cx = (float) (dx * Math.cos(yaw) - dz * Math.sin(yaw)), cz = (float) (dx * Math.sin(yaw) + dz * Math.cos(yaw));
		float u = (float) (0.5 + Math.atan2(cx, -cz) / (2 * Math.PI));
		float v = (float) (Math.acos(Math.max(-1f, Math.min(1f, dy))) / Math.PI);
		float fx = u * w - 0.5f, fy = v * h - 0.5f;
		int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy);
		float tx = fx - x0, ty = fy - y0;
		for (int c = 0; c < 3; c++) out[c] = 0;
		for (int j = 0; j < 2; j++)
			for (int i = 0; i < 2; i++) {
				int xx = ((x0 + i) % w + w) % w, yy = Math.max(0, Math.min(h - 1, y0 + j));
				float wgt = (i == 0 ? 1 - tx : tx) * (j == 0 ? 1 - ty : ty);
				int k = (yy * w + xx) * 3;
				out[0] += img[k] * wgt;
				out[1] += img[k + 1] * wgt;
				out[2] += img[k + 2] * wgt;
			}
	}

	/** Direction of texel (x, y) of a cube face (GL face order +X -X +Y -Y +Z -Z), normalized. */
	private static void faceDir(int face, int x, int y, int size, float[] d) {
		float sc = 2f * (x + 0.5f) / size - 1f, tc = 2f * (y + 0.5f) / size - 1f;
		float dx, dy, dz;
		switch (face) {
			case 0: dx = 1; dy = -tc; dz = -sc; break;
			case 1: dx = -1; dy = -tc; dz = sc; break;
			case 2: dx = sc; dy = 1; dz = tc; break;
			case 3: dx = sc; dy = -1; dz = -tc; break;
			case 4: dx = sc; dy = -tc; dz = 1; break;
			default: dx = -sc; dy = -tc; dz = -1; break;
		}
		float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		d[0] = dx / l;
		d[1] = dy / l;
		d[2] = dz / l;
	}

	// ------------------------------------------------------------------ reflections: one level per roughness

	private static byte[][][] specularLevels(float[][] pyr, int[] pw, int[] ph) {
		byte[][][] out = new byte[LEVELS][6][];
		float[] d = new float[3], s = new float[3], acc = new float[3];
		int samples = 24;
		float[][] hs = hammersley(samples);
		for (int lv = 0; lv < LEVELS; lv++) {
			int size = Math.max(1, SPEC >> lv);
			float rough = lv / (float) (LEVELS - 1);
			float a = rough * rough;
			// rougher levels read smaller panoramas (no sparkles from too few samples)
			int pl = Math.min(5, Math.round(rough * 5f));
			for (int f = 0; f < 6; f++) {
				byte[] face = new byte[size * size * 3];
				for (int y = 0; y < size; y++)
					for (int x = 0; x < size; x++) {
						faceDir(f, x, y, size, d);
						if (lv == 0) {
							sample(pyr[0], pw[0], ph[0], d[0], d[1], d[2], acc);
						} else {
							// GGX lobe around the direction (view = normal = reflection), weighted by N.L
							float tx, ty, tz, bx, by, bz;
							if (Math.abs(d[1]) < 0.999f) { tx = d[2]; ty = 0; tz = -d[0]; } else { tx = 1; ty = 0; tz = 0; }
							float tl = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
							tx /= tl; ty /= tl; tz /= tl;
							bx = d[1] * tz - d[2] * ty; by = d[2] * tx - d[0] * tz; bz = d[0] * ty - d[1] * tx;
							acc[0] = acc[1] = acc[2] = 0;
							float wsum = 0;
							for (int k = 0; k < samples; k++) {
								float phi = (float) (2 * Math.PI * hs[k][0]);
								float cosT = (float) Math.sqrt((1 - hs[k][1]) / (1 + (a * a - 1) * hs[k][1]));
								float sinT = (float) Math.sqrt(1 - cosT * cosT);
								float hx = sinT * (float) Math.cos(phi), hy = sinT * (float) Math.sin(phi), hz = cosT;
								float Hx = tx * hx + bx * hy + d[0] * hz, Hy = ty * hx + by * hy + d[1] * hz, Hz = tz * hx + bz * hy + d[2] * hz;
								float vh = d[0] * Hx + d[1] * Hy + d[2] * Hz;
								float Lx = 2 * vh * Hx - d[0], Ly = 2 * vh * Hy - d[1], Lz = 2 * vh * Hz - d[2];
								float nl = d[0] * Lx + d[1] * Ly + d[2] * Lz;
								if (nl <= 0) continue;
								sample(pyr[pl], pw[pl], ph[pl], Lx, Ly, Lz, s);
								acc[0] += s[0] * nl;
								acc[1] += s[1] * nl;
								acc[2] += s[2] * nl;
								wsum += nl;
							}
							if (wsum > 0) { acc[0] /= wsum; acc[1] /= wsum; acc[2] /= wsum; }
						}
						int i = (y * size + x) * 3;
						face[i] = (byte) srgb(acc[0]);
						face[i + 1] = (byte) srgb(acc[1]);
						face[i + 2] = (byte) srgb(acc[2]);
					}
				out[lv][f] = face;
			}
		}
		return out;
	}

	private static float[][] hammersley(int n) {
		float[][] o = new float[n][2];
		for (int i = 0; i < n; i++) {
			int b = i;
			b = (b << 16) | (b >>> 16);
			b = ((b & 0x55555555) << 1) | ((b & 0xAAAAAAAA) >>> 1);
			b = ((b & 0x33333333) << 2) | ((b & 0xCCCCCCCC) >>> 2);
			b = ((b & 0x0F0F0F0F) << 4) | ((b & 0xF0F0F0F0) >>> 4);
			b = ((b & 0x00FF00FF) << 8) | ((b & 0xFF00FF00) >>> 8);
			o[i][0] = i / (float) n;
			o[i][1] = (b & 0xFFFFFFFFL) / 4294967296f;
		}
		return o;
	}

	// ------------------------------------------------------------------ soft light: spherical harmonics of the panorama

	private static byte[][] diffuse(float[] img, int w, int h) {
		float[][] sh = new float[9][3];
		float wsum = 0;
		for (int y = 0; y < h; y++) {
			float theta = (float) Math.PI * (y + 0.5f) / h;
			float sinT = (float) Math.sin(theta);
			for (int x = 0; x < w; x++) {
				float phi = 2f * (float) Math.PI * ((x + 0.5f) / w - 0.5f);
				// the same mapping as sample(): u = 0.5 + atan2(x, -z) / 2pi
				float dx = sinT * (float) Math.sin(phi), dz = -sinT * (float) Math.cos(phi), dy = (float) Math.cos(theta);
				double yaw = Math.toRadians(-yawOffset);
				float rx = (float) (dx * Math.cos(yaw) - dz * Math.sin(yaw)), rz = (float) (dx * Math.sin(yaw) + dz * Math.cos(yaw));
				float[] b = basis(rx, dy, rz);
				int i = (y * w + x) * 3;
				for (int k = 0; k < 9; k++)
					for (int c = 0; c < 3; c++) sh[k][c] += img[i + c] * b[k] * sinT;
				wsum += sinT;
			}
		}
		float norm = 4f * (float) Math.PI / wsum;
		for (int k = 0; k < 9; k++) for (int c = 0; c < 3; c++) sh[k][c] *= norm;
		// irradiance / pi (convolution with the cosine lobe)
		float[] band = {(float) Math.PI, 2.094395f, 2.094395f, 2.094395f, 0.785398f, 0.785398f, 0.785398f, 0.785398f, 0.785398f};
		byte[][] faces = new byte[6][];
		float[] d = new float[3];
		for (int f = 0; f < 6; f++) {
			byte[] face = new byte[DIFF * DIFF * 3];
			for (int y = 0; y < DIFF; y++)
				for (int x = 0; x < DIFF; x++) {
					faceDir(f, x, y, DIFF, d);
					float[] b = basis(d[0], d[1], d[2]);
					int i = (y * DIFF + x) * 3;
					for (int c = 0; c < 3; c++) {
						float v = 0;
						for (int k = 0; k < 9; k++) v += sh[k][c] * band[k] * b[k];
						face[i + c] = (byte) srgb(v / (float) Math.PI);
					}
				}
			faces[f] = face;
		}
		return faces;
	}

	private static float[] basis(float x, float y, float z) {
		return new float[]{0.282095f, 0.488603f * y, 0.488603f * z, 0.488603f * x, 1.092548f * x * y, 1.092548f * y * z,
				0.315392f * (3 * z * z - 1), 1.092548f * x * z, 0.546274f * (x * x - y * y)};
	}

	// ------------------------------------------------------------------ upload

	private static Cubemap cube(final byte[][][] levels, final int size, final int count, final boolean mips) {
		CubemapData data = new CubemapData() {
			@Override
			public boolean isPrepared() {
				return true;
			}

			@Override
			public void prepare() {
			}

			@Override
			public void consumeCubemapData() {
				Gdx.gl.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 1);
				for (int lv = 0; lv < count; lv++) {
					int s = Math.max(1, size >> lv);
					for (int f = 0; f < 6; f++) {
						byte[] px = levels.length == 1 && count == 1 ? levels[0][f] : levels[lv][f];
						ByteBuffer buf = BufferUtils.newByteBuffer(px.length);
						buf.put(px);
						buf.flip();
						Gdx.gl.glTexImage2D(GL20.GL_TEXTURE_CUBE_MAP_POSITIVE_X + f, lv, GL20.GL_RGB, s, s, 0, GL20.GL_RGB, GL20.GL_UNSIGNED_BYTE, buf);
					}
				}
				Gdx.gl.glPixelStorei(GL20.GL_UNPACK_ALIGNMENT, 4);
			}

			@Override
			public int getWidth() {
				return size;
			}

			@Override
			public int getHeight() {
				return size;
			}

			@Override
			public boolean isManaged() {
				return false;
			}
		};
		Cubemap c = new Cubemap(data);
		c.setFilter(mips ? Texture.TextureFilter.MipMapLinearLinear : Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		c.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
		return c;
	}
}
