package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Screen effects of a 3D scene (drawn on the 3D picture, under the 2D HUD): VIGNETTE, NIGHT_VISION, GRAYSCALE, SEPIA,
 * HORROR, CHROMATIC, PIXELATE, BLOOM_LITE, UNDERWATER, DREAM, or CUSTOM:code where code is
 * {@code vec4 post(vec4 color, vec2 uv)} (u_time, u_texture, u_resolution, u_amount available).
 */
public class PostFx3D implements Disposable {
	public static final String[] EFFECTS = {"NONE", "VIGNETTE", "NIGHT_VISION", "GRAYSCALE", "SEPIA", "HORROR", "CHROMATIC", "PIXELATE", "BLOOM_LITE", "UNDERWATER", "DREAM"};

	private final SpriteBatch batch = new SpriteBatch(1);
	private final ObjectMap<String, ShaderProgram> programs = new ObjectMap<String, ShaderProgram>();
	/** Strength 0..1 of the effect (blocks). */
	public static float amount = 1f;
	/** Color look of the whole 3D picture, on top of any effect: contrast, saturation (1 = unchanged), warmth -1 cold .. 1 warm, filmic 0..1 (soft highlights). */
	public static float contrast = 1f, saturation = 1f, warmth = 0f, filmic = 0f;

	/**
	 * Glow around bright things (neon signs, lamps, lit windows, the sun on metal), with any effect:
	 * bloom = strength (0 = off, 1 = normal, up to 3), bloomThreshold = how bright a pixel must be to glow (0..1),
	 * bloomRadius = how far the glow spreads (0.5..3).
	 */
	public static float bloom = 0f, bloomThreshold = 0.7f, bloomRadius = 1f;

	public static boolean bloomOn() {
		return bloom > 0.001f;
	}

	public static void resetBloom() {
		bloom = 0f;
		bloomThreshold = 0.7f;
		bloomRadius = 1f;
	}

	/** True when the picture needs the color pass even with no effect chosen. */
	public static boolean grading() {
		return Math.abs(contrast - 1f) > 0.005f || Math.abs(saturation - 1f) > 0.005f || Math.abs(warmth) > 0.005f || filmic > 0.005f;
	}

	public static void resetLook() {
		contrast = 1f;
		saturation = 1f;
		warmth = 0f;
		filmic = 0f;
	}

	static final String V = "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\nvarying vec2 v_uv;\nvoid main(){ v_uv = a_texCoord0; gl_Position = u_projTrans * a_position; }";

	static String body(String effect) {
		if ("VIGNETTE".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ float d = distance(uv, vec2(0.5)); return vec4(c.rgb * mix(1.0, smoothstep(0.85, 0.3, d), u_amount), 1.0); }";
		if ("NIGHT_VISION".equals(effect))
			return "float h(vec2 p){ return fract(sin(dot(p, vec2(12.9898, 78.233)) + u_time) * 43758.5453); }\nvec4 post(vec4 c, vec2 uv){ float l = dot(c.rgb, vec3(0.3, 0.59, 0.11)) * 1.8 + h(uv * u_resolution) * 0.12; float v = smoothstep(0.75, 0.25, distance(uv, vec2(0.5))); vec3 g = vec3(0.15, 1.0, 0.25) * l * v; return vec4(mix(c.rgb, g, u_amount), 1.0); }";
		if ("GRAYSCALE".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ float l = dot(c.rgb, vec3(0.3, 0.59, 0.11)); return vec4(mix(c.rgb, vec3(l), u_amount), 1.0); }";
		if ("SEPIA".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ vec3 s = vec3(dot(c.rgb, vec3(0.393, 0.769, 0.189)), dot(c.rgb, vec3(0.349, 0.686, 0.168)), dot(c.rgb, vec3(0.272, 0.534, 0.131))); return vec4(mix(c.rgb, s, u_amount), 1.0); }";
		if ("HORROR".equals(effect))
			return "float h(vec2 p){ return fract(sin(dot(p, vec2(12.9898, 78.233)) + floor(u_time * 24.0)) * 43758.5453); }\nvec4 post(vec4 c, vec2 uv){ float l = dot(c.rgb, vec3(0.3, 0.59, 0.11)); vec3 d = mix(c.rgb, vec3(l) * vec3(0.9, 0.95, 1.05), 0.55 * u_amount); float v = smoothstep(0.9, 0.25, distance(uv, vec2(0.5))); float n = (h(uv * u_resolution) - 0.5) * 0.09 * u_amount; float f = 1.0 - 0.04 * u_amount * step(0.97, fract(sin(floor(u_time * 9.0)) * 43758.5)); return vec4((d * mix(1.0, v, u_amount) + n) * f, 1.0); }";
		if ("CHROMATIC".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ vec2 o = (uv - 0.5) * 0.008 * u_amount; return vec4(texture2D(u_texture, uv + o).r, c.g, texture2D(u_texture, uv - o).b, 1.0); }";
		if ("PIXELATE".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ float px = mix(1.0, 6.0, u_amount); vec2 s = px / u_resolution; return vec4(texture2D(u_texture, (floor(uv / s) + 0.5) * s).rgb, 1.0); }";
		if ("BLOOM_LITE".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ vec2 s = 2.5 / u_resolution; vec3 b = vec3(0.0); for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) { vec3 t = texture2D(u_texture, uv + vec2(float(i), float(j)) * s).rgb; b += max(t - 0.7, 0.0); } return vec4(c.rgb + b / 25.0 * 2.5 * u_amount, 1.0); }";
		if ("UNDERWATER".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ vec2 w = uv + vec2(sin(uv.y * 20.0 + u_time * 2.0), cos(uv.x * 18.0 + u_time * 1.7)) * 0.004 * u_amount; vec3 t = texture2D(u_texture, w).rgb; return vec4(mix(t, t * vec3(0.4, 0.75, 1.0) + vec3(0.0, 0.05, 0.1), u_amount), 1.0); }";
		if ("DREAM".equals(effect))
			return "vec4 post(vec4 c, vec2 uv){ vec2 s = 3.0 / u_resolution; vec3 b = (texture2D(u_texture, uv + s).rgb + texture2D(u_texture, uv - s).rgb + texture2D(u_texture, uv + vec2(s.x, -s.y)).rgb + texture2D(u_texture, uv - vec2(s.x, -s.y)).rgb) * 0.25; return vec4(mix(c.rgb, max(c.rgb, b) * 1.1 + 0.03, u_amount), 1.0); }";
		return "vec4 post(vec4 c, vec2 uv){ return c; }";
	}

	private ShaderProgram program(String effect) {
		ShaderProgram p = programs.get(effect);
		if (p != null) return p;
		String b = effect.startsWith("CUSTOM:") ? effect.substring(7) : body(effect);
		String f = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform sampler2D u_bloomTex;\nuniform float u_bloomAmt;\nuniform float u_time;\nuniform float u_amount;\nuniform vec2 u_resolution;\nuniform vec4 u_look;\n"
				+ b + "\nvoid main(){ vec4 c = post(texture2D(u_texture, v_uv), v_uv); vec3 k = c.rgb;"
				+ " vec3 g = texture2D(u_bloomTex, v_uv).rgb * u_bloomAmt; k = k + g - k * g * 0.35;" // glow, a little softer where it is already bright
				+ " k = mix(k, k * (2.51 * k + 0.03) / (k * (2.43 * k + 0.59) + 0.14), u_look.w);" // filmic curve
				+ " k *= vec3(1.0 + 0.12 * u_look.z, 1.0, 1.0 - 0.12 * u_look.z);" // warm / cold
				+ " float l = dot(k, vec3(0.3, 0.59, 0.11)); k = mix(vec3(l), k, u_look.y);" // saturation
				+ " k = (k - 0.5) * u_look.x + 0.5;" // contrast
				+ " gl_FragColor = vec4(clamp(k, 0.0, 1.0), c.a); }";
		ShaderProgram.pedantic = false;
		p = new ShaderProgram(V, f);
		if (!p.isCompiled()) {
			Gdx.app.error("Star2D-3D", "post effect " + effect + ": " + p.getLog());
			p.dispose();
			p = null;
			if (!"NONE".equals(effect)) return program("NONE");
		}
		programs.put(effect, p);
		return p;
	}

	// ------------------------------------------------------------------ bloom: bright parts, blurred at a quarter size

	private FrameBuffer bA, bB;
	private ShaderProgram brightProg, blurProg;
	private boolean bloomFailed;

	private static final String BRIGHT = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform vec2 u_texel;\nuniform float u_th;\n"
			+ "vec3 pick(vec2 uv){ vec3 c = texture2D(u_texture, uv).rgb; float l = max(c.r, max(c.g, c.b)); return c * smoothstep(u_th, u_th + 0.2, l); }\n"
			+ "void main(){ vec2 o = u_texel; gl_FragColor = vec4((pick(v_uv + vec2(-o.x, -o.y)) + pick(v_uv + vec2(o.x, -o.y)) + pick(v_uv + vec2(-o.x, o.y)) + pick(v_uv + vec2(o.x, o.y))) * 0.25, 1.0); }";

	private static final String BLUR = "#ifdef GL_ES\nprecision mediump float;\n#endif\nvarying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform vec2 u_dir;\n"
			+ "void main(){ vec3 c = texture2D(u_texture, v_uv).rgb * 0.227027;"
			+ " c += (texture2D(u_texture, v_uv + u_dir * 1.3846).rgb + texture2D(u_texture, v_uv - u_dir * 1.3846).rgb) * 0.3162162;"
			+ " c += (texture2D(u_texture, v_uv + u_dir * 3.2308).rgb + texture2D(u_texture, v_uv - u_dir * 3.2308).rgb) * 0.0702703;"
			+ " gl_FragColor = vec4(c, 1.0); }";

	private static ShaderProgram compile(String frag, String what) {
		ShaderProgram.pedantic = false;
		ShaderProgram p = new ShaderProgram(V, frag);
		if (!p.isCompiled()) {
			Gdx.app.error("Star2D-3D", what + ": " + p.getLog());
			p.dispose();
			return null;
		}
		return p;
	}

	private void pass(Texture src, FrameBuffer dst, ShaderProgram p, int bw, int bh) {
		dst.begin();
		Gdx.gl.glClearColor(0, 0, 0, 1);
		Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
		batch.getProjectionMatrix().setToOrtho2D(0, 0, bw, bh);
		batch.setShader(p);
		batch.begin();
		if (p == brightProg) {
			p.setUniformf("u_texel", 1f / Math.max(1, src.getWidth()), 1f / Math.max(1, src.getHeight()));
			p.setUniformf("u_th", Math.max(0f, Math.min(0.98f, bloomThreshold)));
		} else p.setUniformf("u_dir", blurH, blurV);
		batch.draw(src, 0, 0, bw, bh, 0, 0, 1, 1);
		batch.end();
		dst.end();
	}

	/** The blurred bright parts of the picture (a quarter of its size), or null when bloom can't run here. */
	private Texture bloomPass(Texture src, int w, int h) {
		if (bloomFailed) return null;
		int bw = Math.max(16, w / 4), bh = Math.max(16, h / 4);
		try {
			if (brightProg == null) brightProg = compile(BRIGHT, "bloom bright");
			if (blurProg == null) blurProg = compile(BLUR, "bloom blur");
			if (brightProg == null || blurProg == null) {
				bloomFailed = true;
				return null;
			}
			if (bA == null || bA.getWidth() != bw || bA.getHeight() != bh) {
				if (bA != null) bA.dispose();
				if (bB != null) bB.dispose();
				bA = new FrameBuffer(Pixmap.Format.RGB888, bw, bh, false);
				bB = new FrameBuffer(Pixmap.Format.RGB888, bw, bh, false);
				bA.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
				bB.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
			}
			batch.disableBlending();
			pass(src, bA, brightProg, bw, bh);
			float r = Math.max(0.5f, Math.min(3f, bloomRadius));
			int rounds = r > 2f ? 3 : (r > 1.2f ? 2 : 1);
			float spread = r / rounds + 0.5f;
			for (int i = 0; i < rounds; i++) {
				float s = spread * (1f + i * 0.75f);
				blurH = s / bw;
				blurV = 0f;
				pass(bA.getColorBufferTexture(), bB, blurProg, bw, bh);
				blurH = 0f;
				blurV = s / bh;
				pass(bB.getColorBufferTexture(), bA, blurProg, bw, bh);
			}
			return bA.getColorBufferTexture();
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "bloom: " + t);
			bloomFailed = true;
			return null;
		} finally {
			batch.enableBlending();
			batch.setShader(null);
		}
	}

	private float blurH, blurV;
	private Texture screenCopy;

	/** Editor: the glow of what is on the screen now, added over it (the screen and its depth stay as they are). */
	public void glowOver(int w, int h) {
		if (!bloomOn() || bloomFailed) return;
		if (screenCopy == null || screenCopy.getWidth() != w || screenCopy.getHeight() != h) {
			if (screenCopy != null) screenCopy.dispose();
			screenCopy = new Texture(w, h, Pixmap.Format.RGB888);
			screenCopy.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		}
		screenCopy.bind();
		Gdx.gl.glCopyTexSubImage2D(GL20.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
		Texture glow = bloomPass(screenCopy, w, h);
		if (glow == null) return;
		Gdx.gl.glViewport(0, 0, w, h);
		Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
		batch.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
		batch.setShader(null);
		batch.enableBlending();
		batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
		batch.begin();
		float a = Math.min(3f, bloom) * 1.4f;
		while (a > 0.01f) {
			float k = Math.min(1f, a);
			batch.setColor(k, k, k, 1f);
			batch.draw(glow, 0, 0, w, h, 0, 0, 1, 1);
			a -= k;
		}
		batch.end();
		batch.setColor(1, 1, 1, 1);
		batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
	}

	public void draw(Texture t, String effect, String params, int w, int h) {
		if (effect == null) effect = "NONE";
		Texture glow = bloomOn() ? bloomPass(t, w, h) : null;
		ShaderProgram p = program(effect);
		batch.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
		batch.setShader(p);
		batch.begin();
		if (p != null) {
			p.setUniformf("u_time", World3D.time);
			p.setUniformf("u_amount", amount);
			p.setUniformf("u_resolution", w, h);
			p.setUniformf("u_look", contrast, saturation, warmth, filmic);
			(glow != null ? glow : t).bind(1);
			Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
			p.setUniformi("u_bloomTex", 1);
			p.setUniformf("u_bloomAmt", glow != null ? Math.min(3f, bloom) * 1.4f : 0f);
		}
		batch.draw(t, 0, 0, w, h, 0, 0, 1, 1);
		batch.end();
		batch.setShader(null);
	}

	@Override
	public void dispose() {
		batch.dispose();
		if (bA != null) bA.dispose();
		if (bB != null) bB.dispose();
		if (screenCopy != null) screenCopy.dispose();
		if (brightProg != null) brightProg.dispose();
		if (blurProg != null) blurProg.dispose();
		for (ShaderProgram p : programs.values()) if (p != null) p.dispose();
		programs.clear();
	}
}
