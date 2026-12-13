package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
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
		String f = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n"
				+ "varying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform sampler2D u_bloomTex;\nuniform float u_bloomAmt;\nuniform float u_time;\nuniform float u_amount;\nuniform vec2 u_resolution;\nuniform vec4 u_look;\n"
				+ "uniform sampler2D u_depth;\nuniform sampler2D u_blurTex;\nuniform sampler2D u_shaftTex;\n"
				+ "uniform vec4 u_dof;\n" // amount, focus distance (0 = what is in the middle), near, far
				+ "uniform vec4 u_sun;\n" // sun on screen (uv), on screen 0..1, lens flare amount
				+ "uniform vec3 u_sunColor;\nuniform float u_shafts;\nuniform vec2 u_hdr;\n" // hdr on, exposure
				+ "float linZ(float d){ float z = d * 2.0 - 1.0; return 2.0 * u_dof.z * u_dof.w / (u_dof.w + u_dof.z - z * (u_dof.w - u_dof.z)); }\n"
				+ b + "\nvoid main(){ vec4 c = post(texture2D(u_texture, v_uv), v_uv); vec3 k = c.rgb;"
				// depth of field: far from the focus, the blurred picture
				+ " if (u_dof.x > 0.0) { float z = linZ(texture2D(u_depth, v_uv).r); float fz = u_dof.y > 0.0 ? u_dof.y : linZ(texture2D(u_depth, vec2(0.5)).r);"
				+ " float coc = clamp(abs(z - fz) / max(fz * 0.6, 0.5), 0.0, 1.0) * u_dof.x; k = mix(k, texture2D(u_blurTex, v_uv).rgb, coc); }"
				+ " vec3 g = texture2D(u_bloomTex, v_uv).rgb * u_bloomAmt; k = k + g - k * g * 0.35;" // glow, a little softer where it is already bright
				// light shafts from the sun through gaps
				+ " if (u_shafts > 0.0) k += texture2D(u_shaftTex, v_uv).rgb * u_sunColor * u_shafts;"
				// lens flare: ghosts of the bright parts mirrored through the middle, a halo and a glare at the sun
				+ " if (u_sun.w > 0.0 && u_sun.z > 0.0) { vec2 suv = u_sun.xy; float vis = 0.0;"
				+ " for (int i = 0; i < 5; i++) { vec2 o = vec2(float(i) - 2.0, mod(float(i) * 3.0, 5.0) - 2.0) * 0.004; vis += step(0.99999, texture2D(u_depth, clamp(suv + o, 0.0, 1.0)).r); }"
				+ " vis *= 0.2 * u_sun.z * u_sun.w; vec2 asp = vec2(u_resolution.x / u_resolution.y, 1.0);"
				// ghosts: soft discs on the line from the sun through the middle of the screen
				+ " vec2 axis = vec2(0.5) - suv; vec3 fl = vec3(0.0);"
				+ " fl += vec3(0.25, 0.45, 1.0) * smoothstep(0.06, 0.0, length((v_uv - (suv + axis * 0.55)) * asp)) * 0.35;"
				+ " fl += vec3(1.0, 0.55, 0.25) * smoothstep(0.035, 0.0, length((v_uv - (suv + axis * 0.95)) * asp)) * 0.45;"
				+ " fl += vec3(0.4, 1.0, 0.5) * smoothstep(0.10, 0.02, length((v_uv - (suv + axis * 1.35)) * asp)) * 0.18;"
				+ " fl += vec3(0.7, 0.4, 1.0) * smoothstep(0.05, 0.0, length((v_uv - (suv + axis * 1.8)) * asp)) * 0.3;"
				+ " float ring = length((v_uv - vec2(0.5)) * asp); fl += vec3(0.9, 0.7, 1.0) * smoothstep(0.03, 0.0, abs(ring - 0.42)) * 0.08;"
				+ " float dsun = length((v_uv - suv) * asp); float glare = exp(-dsun * 22.0) * 0.9 + exp(-dsun * 6.0) * 0.08;"
				+ " vec2 sd = (v_uv - suv) * asp; float star = exp(-abs(sd.x) * 220.0) * exp(-abs(sd.y) * 14.0) + exp(-abs(sd.y) * 220.0) * exp(-abs(sd.x) * 14.0);"
				+ " k += (fl + u_sunColor * (glare + star * 0.25)) * vis; }"
				// HDR: exposure and a filmic tone curve (bright light keeps its color instead of turning white)
				+ " if (u_hdr.x > 0.5) { vec3 lin = pow(max(k, 0.0), vec3(2.2)) * u_hdr.y; lin = (lin * (2.51 * lin + 0.03)) / (lin * (2.43 * lin + 0.59) + 0.14); k = pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2)); }"
				+ " else if (u_hdr.y != 1.0) k *= u_hdr.y;"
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

	private Target3D bA, bB;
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

	private void pass(Texture src, Target3D dst, ShaderProgram p, int bw, int bh) {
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
			if (bA == null || bA.getWidth() != bw || bA.getHeight() != bh || bA.requestedHdr != hdrPicture) {
				if (bA != null) bA.dispose();
				if (bB != null) bB.dispose();
				bA = null;
				bB = null;
				bA = fbo(null, bw, bh);
				bB = fbo(null, bw, bh);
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

	// ------------------------------------------------------------------ realistic camera: settings of the scene

	/** HDR picture (light brighter than white, then a film curve) and its exposure. */
	public static boolean hdr = false;
	public static float exposure = 1f;
	/** Strength of the screen reflections (elements with Screen Reflection), 0 = off. */
	public static float screenReflections = 1f;
	/** Height fog: density (0 = off), height where it is thick, how fast it thins upwards, color mix. */
	public static float fogDensity = 0f, fogHeight = 0f, fogFalloff = 0.15f;
	/** Light shafts from the sun, depth of field (0..1) and its focus distance (m, 0 = what is in the middle), camera motion blur,
	 *  lens flare (0..1). */
	public static float lightShafts = 0f, depthOfField = 0f, focusDistance = 0f, motionBlur = 0f, lensFlare = 0f;

	public static void resetCamera() {
		hdr = false;
		exposure = 1f;
		screenReflections = 1f;
		fogDensity = 0f;
		fogHeight = 0f;
		fogFalloff = 0.15f;
		lightShafts = depthOfField = focusDistance = motionBlur = lensFlare = 0f;
	}

	/** Effects that read the depth of the picture. */
	public static boolean needsDepth(boolean anyScreenReflection) {
		return (anyScreenReflection && screenReflections > 0f) || fogDensity > 0f || lightShafts > 0f || depthOfField > 0f || motionBlur > 0f || lensFlare > 0f;
	}

	/** What World3D gives for one picture: its depth, the camera matrices, the sun. */
	public Texture depth;
	public final com.badlogic.gdx.math.Matrix4 proj = new com.badlogic.gdx.math.Matrix4(), invProj = new com.badlogic.gdx.math.Matrix4(),
			invView = new com.badlogic.gdx.math.Matrix4(), prevViewProj = new com.badlogic.gdx.math.Matrix4();
	public final com.badlogic.gdx.math.Vector3 sunView = new com.badlogic.gdx.math.Vector3();
	public final com.badlogic.gdx.graphics.Color sunColor = new com.badlogic.gdx.graphics.Color(), fogColor = new com.badlogic.gdx.graphics.Color();
	public float sunU, sunV, sunOn, near = 0.1f, far = 100f;
	public boolean ssrInPicture, hdrPicture;

	private Target3D sceneOut, dA, dB, sA;
	private ShaderProgram sceneProg, shaftProg;
	private boolean sceneFailed;

	private static final String HP = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n";

	/** Screen reflections, camera motion blur and height fog, on the whole picture (reads its depth). */
	private static final String SCENE = HP + "varying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform sampler2D u_depth;\n"
			+ "uniform mat4 u_invProj;\nuniform mat4 u_proj;\nuniform mat4 u_invView;\nuniform mat4 u_prevViewProj;\nuniform vec2 u_texel;\n"
			+ "uniform float u_ssr;\nuniform float u_mb;\nuniform vec4 u_fog;\nuniform vec3 u_fogColor;\nuniform vec3 u_sunView;\nuniform vec3 u_sunColor;\n"
			+ "vec3 viewPos(vec2 uv){ float d = texture2D(u_depth, uv).r; vec4 p = u_invProj * vec4(uv * 2.0 - 1.0, d * 2.0 - 1.0, 1.0); return p.xyz / p.w; }\n"
			+ "void main(){\n"
			+ " vec4 c = texture2D(u_texture, v_uv); float d = texture2D(u_depth, v_uv).r; bool sky = d >= 0.99999; vec3 P = viewPos(v_uv); vec3 col = c.rgb;\n"
			+ " if (u_mb > 0.0) { vec3 wp = (u_invView * vec4(sky ? normalize(P) * 1000.0 : P, 1.0)).xyz; vec4 pp = u_prevViewProj * vec4(wp, 1.0);\n"
			+ "  vec2 prev = pp.xy / pp.w * 0.5 + 0.5; vec2 vel = (v_uv - prev) * u_mb; float len = length(vel);\n"
			+ "  if (len > 0.0008 && pp.w > 0.0) { vel *= min(1.0, 0.05 / len); vec3 acc = col; for (int i = 1; i < 8; i++) acc += texture2D(u_texture, v_uv - vel * (float(i) / 7.0)).rgb; col = acc / 8.0; } }\n"
			+ " float m = (1.0 - c.a) * 2.0 * u_ssr;\n"
			+ " if (m > 0.01 && !sky) {\n"
			+ "  vec3 px = viewPos(v_uv + vec2(u_texel.x, 0.0)) - P; vec3 px2 = P - viewPos(v_uv - vec2(u_texel.x, 0.0)); if (abs(px2.z) < abs(px.z)) px = px2;\n"
			+ "  vec3 py = viewPos(v_uv + vec2(0.0, u_texel.y)) - P; vec3 py2 = P - viewPos(v_uv - vec2(0.0, u_texel.y)); if (abs(py2.z) < abs(py.z)) py = py2;\n"
			+ "  vec3 N = normalize(cross(px, py)); vec3 V = normalize(P); if (dot(N, V) > 0.0) N = -N; vec3 R = reflect(V, N);\n"
			+ "  if (R.z < 0.4) { float st = max(0.04, -P.z * 0.015); vec3 Q = P; vec2 hit = vec2(-1.0);\n"
			+ "   for (int i = 0; i < 28; i++) { Q += R * st; st *= 1.12; vec4 s = u_proj * vec4(Q, 1.0); vec2 su = s.xy / s.w * 0.5 + 0.5;\n"
			+ "    if (su.x < 0.0 || su.x > 1.0 || su.y < 0.0 || su.y > 1.0 || s.w <= 0.0) break;\n"
			+ "    float sz = viewPos(su).z; if (sz > Q.z && sz - Q.z < st * 3.0 + 0.15) { hit = su; break; } }\n"
			+ "   if (hit.x >= 0.0) { vec2 e = smoothstep(0.0, 0.1, hit) * (1.0 - smoothstep(0.9, 1.0, hit)); float f = e.x * e.y * (1.0 - clamp(R.z * 2.5, 0.0, 1.0));\n"
			+ "    float fres = 0.35 + 0.65 * pow(1.0 - max(dot(-V, N), 0.0), 3.0); col = mix(col, texture2D(u_texture, hit).rgb, clamp(m * f * fres, 0.0, 1.0)); } } }\n"
			+ " if (u_fog.x > 0.0) { vec3 vd = normalize(P); float dist = sky ? 600.0 : length(P); vec3 wd = (u_invView * vec4(vd, 0.0)).xyz; float camY = u_invView[3].y;\n"
			+ "  float fall = max(u_fog.z, 0.001); float k = clamp(-wd.y * fall * dist, -60.0, 60.0);\n"
			+ "  float am = u_fog.x * exp(-fall * (camY - u_fog.y)) * (abs(k) > 0.0001 ? (1.0 - exp(k)) / (wd.y * fall) : dist);\n"
			+ "  float f = 1.0 - exp(-max(am, 0.0)); float sa = pow(max(dot(vd, u_sunView), 0.0), 10.0);\n"
			+ "  col = mix(col, u_fogColor + u_sunColor * sa * 0.7, clamp(f * u_fog.w, 0.0, 1.0)); }\n"
			+ " gl_FragColor = vec4(col, 1.0);\n}";

	/** Light shafts: the bright sky streaked toward the sun (a quarter of the picture). */
	private static final String SHAFT = HP + "varying vec2 v_uv;\nuniform sampler2D u_texture;\nuniform sampler2D u_depth;\nuniform vec2 u_sunUV;\n"
			+ "void main(){ vec2 delta = (v_uv - u_sunUV) * (0.85 / 28.0); vec2 uv = v_uv; float ill = 1.0; vec3 acc = vec3(0.0);\n"
			+ " for (int i = 0; i < 28; i++) { uv -= delta; vec2 cu = clamp(uv, 0.0, 1.0); float sky = step(0.99999, texture2D(u_depth, cu).r);\n"
			+ "  vec3 c = texture2D(u_texture, cu).rgb; float l = max(c.r, max(c.g, c.b)); acc += c * smoothstep(0.82, 1.0, l) * sky * ill; ill *= 0.95; }\n"
			+ " float near = smoothstep(0.9, 0.0, length(v_uv - u_sunUV));\n"
			+ " gl_FragColor = vec4(acc * 0.05 * near, 1.0); }";

	private Target3D fbo(Target3D old, int w, int h) {
		if (old != null && old.getWidth() == w && old.getHeight() == h && old.requestedHdr == hdrPicture) return old;
		if (old != null) old.dispose();
		return Target3D.create(w, h, hdrPicture, false, false);
	}
	private void quad(Target3D dst, Texture src, ShaderProgram p, int w, int h, Runnable uniforms) {
		dst.begin();
		batch.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
		batch.setShader(p);
		batch.disableBlending();
		batch.begin();
		uniforms.run();
		batch.draw(src, 0, 0, w, h, 0, 0, 1, 1);
		batch.end();
		batch.enableBlending();
		dst.end();
	}

	private void bindDepth(ShaderProgram p, int unit) {
		depth.bind(unit);
		Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
		p.setUniformi("u_depth", unit);
	}

	/** The scene pass (reflections, motion blur, fog); returns the picture to go on with. */
	private Texture scenePass(final Texture t, final int w, final int h) {
		boolean ssr = ssrInPicture && screenReflections > 0f;
		if (depth == null || sceneFailed || !(ssr || motionBlur > 0f || fogDensity > 0f)) return t;
		try {
			if (sceneProg == null) sceneProg = compile(SCENE, "scene pass");
			if (sceneProg == null) {
				sceneFailed = true;
				return t;
			}
			sceneOut = fbo(sceneOut, w, h);
			final float ssrAmt = ssr ? Math.min(1f, screenReflections) : 0f;
			quad(sceneOut, t, sceneProg, w, h, new Runnable() {
				@Override
				public void run() {
					ShaderProgram p = sceneProg;
					bindDepth(p, 2);
					p.setUniformMatrix("u_invProj", invProj);
					p.setUniformMatrix("u_proj", proj);
					p.setUniformMatrix("u_invView", invView);
					p.setUniformMatrix("u_prevViewProj", prevViewProj);
					p.setUniformf("u_texel", 1f / w, 1f / h);
					p.setUniformf("u_ssr", ssrAmt);
					p.setUniformf("u_mb", Math.min(1f, motionBlur));
					p.setUniformf("u_fog", fogDensity * 0.02f, fogHeight, fogFalloff, fogDensity > 0 ? 1f : 0f);
					p.setUniformf("u_fogColor", fogColor.r, fogColor.g, fogColor.b);
					p.setUniformf("u_sunView", sunView);
					p.setUniformf("u_sunColor", sunColor.r, sunColor.g, sunColor.b);
				}
			});
			return sceneOut.getColorBufferTexture();
		} catch (Throwable e) {
			Gdx.app.error("Star2D-3D", "scene pass: " + e);
			sceneFailed = true;
			return t;
		}
	}

	/** The picture blurred at a quarter size (depth of field). */
	private Texture blurred(Texture t, int w, int h) {
		if (blurProg == null) blurProg = compile(BLUR, "blur");
		if (blurProg == null) return null;
		int bw = Math.max(16, w / 4), bh = Math.max(16, h / 4);
		dA = fbo(dA, bw, bh);
		dB = fbo(dB, bw, bh);
		batch.setShader(null);
		dA.begin();
		batch.getProjectionMatrix().setToOrtho2D(0, 0, bw, bh);
		batch.disableBlending();
		batch.begin();
		batch.draw(t, 0, 0, bw, bh, 0, 0, 1, 1);
		batch.end();
		dA.end();
		for (int i = 0; i < 2; i++) {
			blurH = (1.5f + i) / bw;
			blurV = 0f;
			pass(dA.getColorBufferTexture(), dB, blurProg, bw, bh);
			blurH = 0f;
			blurV = (1.5f + i) / bh;
			pass(dB.getColorBufferTexture(), dA, blurProg, bw, bh);
		}
		batch.enableBlending();
		return dA.getColorBufferTexture();
	}

	private Texture shafts(final Texture t, int w, int h) {
		if (shaftProg == null) shaftProg = compile(SHAFT, "light shafts");
		if (shaftProg == null) return null;
		final int sw = Math.max(16, w / 4), sh = Math.max(16, h / 4);
		sA = fbo(sA, sw, sh);
		quad(sA, t, shaftProg, sw, sh, new Runnable() {
			@Override
			public void run() {
				bindDepth(shaftProg, 2);
				shaftProg.setUniformf("u_sunUV", sunU, sunV);
			}
		});
		return sA.getColorBufferTexture();
	}

	public void draw(Texture t, String effect, String params, int w, int h) {
		if (effect == null) effect = "NONE";
		boolean useDepth = depth != null;
		t = scenePass(t, w, h);
		Texture blur = useDepth && depthOfField > 0f ? blurred(t, w, h) : null;
		Texture shaft = useDepth && lightShafts > 0f && sunOn > 0f ? shafts(t, w, h) : null;
		boolean flare = useDepth && lensFlare > 0f && sunOn > 0f;
		Texture glow = bloomOn() || flare ? bloomPass(t, w, h) : null;
		ShaderProgram p = program(effect);
		batch.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
		batch.setShader(p);
		batch.disableBlending();
		batch.begin();
		if (p != null) {
			p.setUniformf("u_time", World3D.time);
			p.setUniformf("u_amount", amount);
			p.setUniformf("u_resolution", w, h);
			p.setUniformf("u_look", contrast, saturation, warmth, filmic);
			(glow != null ? glow : t).bind(1);
			(depth != null ? depth : t).bind(2);
			(blur != null ? blur : t).bind(3);
			(shaft != null ? shaft : t).bind(4);
			Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0);
			p.setUniformi("u_bloomTex", 1);
			p.setUniformi("u_depth", 2);
			p.setUniformi("u_blurTex", 3);
			p.setUniformi("u_shaftTex", 4);
			p.setUniformf("u_bloomAmt", glow != null && bloomOn() ? Math.min(3f, bloom) * 1.4f : 0f);
			p.setUniformf("u_dof", blur != null ? Math.min(1f, depthOfField) : 0f, focusDistance, near, far);
			p.setUniformf("u_sun", sunU, sunV, sunOn, flare ? Math.min(1f, lensFlare) : 0f);
			p.setUniformf("u_sunColor", sunColor.r, sunColor.g, sunColor.b);
			p.setUniformf("u_shafts", shaft != null ? lightShafts * 0.8f : 0f);
			p.setUniformf("u_hdr", hdrPicture ? 1f : 0f, exposure);
		}
		batch.draw(t, 0, 0, w, h, 0, 0, 1, 1);
		batch.end();
		batch.enableBlending();
		batch.setShader(null);
	}

	@Override
	public void dispose() {
		batch.dispose();
		if (bA != null) bA.dispose();
		if (bB != null) bB.dispose();
		if (screenCopy != null) screenCopy.dispose();
		for (Target3D f : new Target3D[]{sceneOut, dA, dB, sA}) if (f != null) f.dispose();
		if (sceneProg != null) sceneProg.dispose();
		if (shaftProg != null) shaftProg.dispose();
		if (brightProg != null) brightProg.dispose();
		if (blurProg != null) blurProg.dispose();
		for (ShaderProgram p : programs.values()) if (p != null) p.dispose();
		programs.clear();
	}
}
