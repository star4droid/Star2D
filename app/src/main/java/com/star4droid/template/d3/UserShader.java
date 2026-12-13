package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Attribute;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix3;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.ObjectMap;

/**
 * Shaders written by the user (project folder shaders/NAME.glsl) or picked from the built-in list ("builtin:glow"...).
 *
 * A shader file only contains a function, the engine writes the rest:
 * <pre>
 * vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos) {
 *     return color * vec4(lambert(normal), 1.0);
 * }
 * // optional, moves the vertices:
 * vec3 displace(vec3 pos, vec3 normal) { return pos + normal * sin(u_time) * 0.05; }
 * </pre>
 * Ready to use: u_time, u_color (element Color), u_texture + hasTexture(), u_lightDir, u_lightColor, u_ambient, u_cameraPos,
 * lambert(normal). Element "Shader Params" ("speed=2;tint=#ff0000") become uniforms u_speed (float) and u_tint (vec4),
 * also changeable from blocks.
 */
public class UserShader implements Shader {
	/** Material attribute telling the providers to draw this renderable with a program. */
	public static class Attr extends Attribute {
		public static final String Alias = "s2dUserShader";
		public static final long Type = register(Alias);
		public final Program program;

		public Attr(Program p) {
			super(Type);
			program = p;
		}

		@Override
		public Attribute copy() {
			return new Attr(program);
		}

		@Override
		public int compareTo(Attribute o) {
			if (type != o.type) return type < o.type ? -1 : 1;
			return program.name.compareTo(((Attr) o).program.name);
		}
	}

	/** A compiled snippet + the values of one element. */
	public static class Program {
		public final String name, snippet;
		public final ObjectMap<String, float[]> params = new ObjectMap<String, float[]>();
		ShaderProgram compiled;
		String error;

		Program(String name, String snippet) {
			this.name = name;
			this.snippet = snippet;
		}

		public void setParam(String key, String value) {
			if (key == null || key.length() == 0) return;
			params.put(key.trim(), parseValue(value));
		}

		public void setParams(String all) {
			if (all == null) return;
			for (String part : all.split(";")) {
				int eq = part.indexOf('=');
				if (eq > 0) setParam(part.substring(0, eq), part.substring(eq + 1).trim());
			}
		}

		public String error() {
			return error;
		}
	}

	static float[] parseValue(String v) {
		if (v == null) return new float[]{0};
		v = v.trim();
		if (v.startsWith("#")) {
			try {
				Color c = Color.valueOf(v);
				return new float[]{c.r, c.g, c.b, c.a};
			} catch (Exception e) {
				return new float[]{1, 1, 1, 1};
			}
		}
		if (v.contains(",")) {
			String[] p = v.split(",");
			float[] out = new float[Math.min(4, p.length)];
			for (int i = 0; i < out.length; i++) {
				try {
					out[i] = Float.parseFloat(p[i].trim());
				} catch (Exception ignored) {
				}
			}
			return out;
		}
		try {
			return new float[]{Float.parseFloat(v)};
		} catch (Exception e) {
			return new float[]{0};
		}
	}

	// ------------------------------------------------------------------ values shared by every shader

	private static final ObjectMap<String, float[]> GLOBALS = new ObjectMap<String, float[]>();
	static Texture worldTexture;
	static Texture reflectTexture;
	static int targetW = 1, targetH = 1;
	static final float[] worldRect = {0, 0, 1, 1};

	/**
	 * A value every user shader can read: declare {@code uniform float u_NAME;} (or vec2 / vec3 / vec4) in the shader and
	 * set it once here (wind strength, time of day, danger level). An element's own Shader Params of the same name win.
	 */
	public static void setGlobal(String name, float... value) {
		if (name == null || value == null || value.length == 0 || value.length > 4) return;
		synchronized (GLOBALS) {
			GLOBALS.put(name.trim(), value.clone());
		}
	}

	/** A color as a global vec4 ("#RRGGBBAA"). */
	public static void setGlobalColor(String name, String hex) {
		Color c = Materials3D.color(hex, Color.WHITE);
		setGlobal(name, c.r, c.g, c.b, c.a);
	}

	/** The picture shaders read with worldTex(worldPos): it covers the ground from (x0, z0) to (x1, z1). null = none. */
	static void setWorldTexture(Texture t, float x0, float z0, float x1, float z1) {
		worldTexture = t;
		worldRect[0] = x0;
		worldRect[1] = z0;
		worldRect[2] = x1 == x0 ? x0 + 1 : x1;
		worldRect[3] = z1 == z0 ? z0 + 1 : z1;
	}

	// ------------------------------------------------------------------ built-in shaders

	public static final String[] BUILTINS = {"glow", "hologram", "dissolve", "wave", "rim", "toon", "gradient", "pulse", "xray", "flag", "lava", "ghost", "fogofwar", "teamcolor", "mirror"};

	public static String builtin(String n) {
		if ("mirror".equals(n)) // a level floor, wet street or calm water that shows the mirror image of the scene (Reflect3D), stronger at grazing angles
			// u_reflect strength 0..1, u_blur 0..1, u_streak 0..1 (long lights like wet asphalt), u_ripple 0..1 (moving water / rain), u_wet 0..1 (darker, wet ground)
			return "uniform float u_reflect;\nuniform float u_blur;\nuniform float u_streak;\nuniform float u_ripple;\nuniform float u_wet;\n"
					+ "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ vec3 base = color.rgb * lambert(normal) * (1.0 - 0.55 * clamp(u_wet, 0.0, 1.0)); if (u_hasReflect < 0.5 || normal.y < 0.5 || u_cameraPos.y < worldPos.y) return vec4(base, color.a);"
					+ " float k = u_reflect > 0.0 ? u_reflect : 0.5; vec3 v = normalize(u_cameraPos - worldPos); float fres = k * (0.3 + 0.7 * pow(1.0 - clamp(v.y, 0.0, 1.0), 3.0));"
					+ " vec2 s = gl_FragCoord.xy / u_target;"
					+ " vec2 w = vec2(sin(worldPos.x * 6.0 + worldPos.z * 2.3 + u_time * 2.1) + sin(worldPos.z * 9.0 - u_time * 3.3), cos(worldPos.z * 5.0 - worldPos.x * 1.7 + u_time * 1.6) + cos(worldPos.x * 11.0 + u_time * 2.7));"
					+ " s += w * u_ripple * 0.006;"
					+ " vec2 d = vec2(1.5 + u_blur * 4.0) / u_target; float ys = d.y * (1.0 + u_streak * 6.0);"
					+ " vec3 r = texture2D(u_reflectTex, s).rgb * 0.24 + (texture2D(u_reflectTex, s + vec2(d.x, 0.0)).rgb + texture2D(u_reflectTex, s - vec2(d.x, 0.0)).rgb) * 0.1"
					+ " + (texture2D(u_reflectTex, s + vec2(0.0, ys)).rgb + texture2D(u_reflectTex, s - vec2(0.0, ys)).rgb) * 0.14"
					+ " + (texture2D(u_reflectTex, s + vec2(0.0, ys * 2.2)).rgb + texture2D(u_reflectTex, s - vec2(0.0, ys * 2.2)).rgb) * 0.09"
					+ " + (texture2D(u_reflectTex, s + vec2(0.0, ys * 3.6)).rgb + texture2D(u_reflectTex, s - vec2(0.0, ys * 3.6)).rgb) * 0.05;"
					+ " r *= mix(1.0, shadow(worldPos), 0.3) * contactShade(worldPos, normal);"
					+ " return vec4(mix(base, r, clamp(fres, 0.0, 1.0)) + r * fres * 0.15 * clamp(u_wet, 0.0, 1.0), color.a); }";
		if ("fogofwar".equals(n)) // lit like the rest, darkened where the world picture (a paint canvas shown to shaders) covers the ground
			return "uniform float u_dark;\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float f = worldTex(worldPos).a; float k = u_dark > 0.0 ? u_dark : 0.85; return vec4(color.rgb * lambert(normal) * (1.0 - f * k), color.a); }";
		if ("teamcolor".equals(n)) // paints the team color where the picture is marked: its alpha below 1, or (opaque pictures) its pure-magenta areas
			return "uniform vec4 u_team;\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ vec3 t = u_team.a > 0.0 ? u_team.rgb : vec3(0.2, 0.45, 1.0); float m = 1.0 - color.a; float mg = clamp((min(color.r, color.b) - color.g) * 2.5, 0.0, 1.0); m = max(m, mg); float l = max(max(color.r, color.g), color.b); vec3 c = mix(color.rgb, t * (0.45 + 0.55 * l), m); return vec4(c * lambert(normal), 1.0); }";
		if ("glow".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float p = 0.6 + 0.4 * sin(u_time * 3.0); return vec4(color.rgb * lambert(normal) + color.rgb * p * 0.8, color.a); }";
		if ("hologram".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float l = step(0.5, fract(worldPos.y * 12.0 - u_time * 2.0)); vec3 v = normalize(u_cameraPos - worldPos); float rim = 1.0 - abs(dot(v, normal)); return vec4(vec3(0.3, 0.9, 1.0) * (0.4 + rim), 0.35 + 0.3 * l + rim * 0.4); }";
		if ("dissolve".equals(n))
			return "uniform float u_amount;\nfloat h(vec2 p){ return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float n = h(floor(uv * 40.0)); if (n < u_amount) discard; vec3 edge = n < u_amount + 0.05 ? vec3(1.0, 0.5, 0.1) : vec3(0.0); return vec4(color.rgb * lambert(normal) + edge, color.a); }";
		if ("wave".equals(n))
			return "vec3 displace(vec3 pos, vec3 normal){ return pos + normal * sin(pos.x * 4.0 + u_time * 3.0) * 0.06; }\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ return vec4(color.rgb * lambert(normal), color.a); }";
		if ("rim".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ vec3 v = normalize(u_cameraPos - worldPos); float rim = pow(1.0 - max(dot(v, normal), 0.0), 3.0); return vec4(color.rgb * lambert(normal) + vec3(rim), color.a); }";
		if ("toon".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float d = max(dot(normal, -u_lightDir), 0.0); d = d > 0.6 ? 1.0 : (d > 0.25 ? 0.6 : 0.3); return vec4(color.rgb * (u_ambient + u_lightColor * d), color.a); }";
		if ("gradient".equals(n))
			return "uniform vec4 u_top;\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ vec3 top = u_top.a > 0.0 ? u_top.rgb : vec3(1.0); return vec4(mix(color.rgb, top, clamp(uv.y, 0.0, 1.0)) * lambert(normal), color.a); }";
		if ("pulse".equals(n))
			return "vec3 displace(vec3 pos, vec3 normal){ return pos * (1.0 + 0.06 * sin(u_time * 6.0)); }\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ return vec4(color.rgb * lambert(normal), color.a); }";
		if ("xray".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ vec3 v = normalize(u_cameraPos - worldPos); float rim = 1.0 - abs(dot(v, normal)); return vec4(color.rgb * rim * 1.5, rim * 0.9); }";
		if ("flag".equals(n))
			return "vec3 displace(vec3 pos, vec3 normal){ float w = (pos.x + 0.5); return pos + vec3(0.0, 0.0, sin(pos.x * 6.0 + u_time * 4.0) * 0.08 * w); }\nvec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ return vec4(color.rgb * lambert(normal), color.a); }";
		if ("lava".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float t = u_time * 0.4; float v = sin(worldPos.x * 1.7 + t) + sin(worldPos.z * 2.3 - t * 1.3) + sin((worldPos.x + worldPos.z) * 1.1 + t * 0.7); v = v / 3.0 * 0.5 + 0.5; return vec4(mix(vec3(0.6, 0.05, 0.0), vec3(1.0, 0.75, 0.1), v), 1.0); }";
		if ("ghost".equals(n))
			return "vec4 effect(vec4 color, vec2 uv, vec3 normal, vec3 worldPos){ float a = 0.35 + 0.15 * sin(u_time * 2.0 + worldPos.y * 3.0); return vec4(color.rgb * lambert(normal) + 0.15, a); }";
		return null;
	}

	private static final ObjectMap<String, String> SNIPPETS = new ObjectMap<String, String>();

	/** Program of a shader name ("builtin:x" or a project file "shaders/x" / "x"). null = not found. */
	public static Program program(String name, String params) {
		if (name == null || name.trim().length() == 0) return null;
		name = name.trim();
		String src = SNIPPETS.get(name);
		if (src == null) {
			if (name.startsWith("builtin:")) src = builtin(name.substring(8));
			else {
				String n = name.endsWith(".glsl") ? name : name + ".glsl";
				FileHandle f = Assets3D.file(n.startsWith("shaders/") ? n.substring(8) : n, "shaders");
				if (f != null) src = f.readString("UTF-8");
			}
			if (src == null) return null;
			SNIPPETS.put(name, src);
		}
		Program p = new Program(name, src);
		p.setParams(params);
		return p;
	}

	/** Shader code given directly (blocks "set shader code"). */
	public static Program fromCode(String id, String code, String params) {
		SNIPPETS.put(id, code);
		Program p = new Program(id, code);
		p.setParams(params);
		return p;
	}

	public static void forget(String name) {
		SNIPPETS.remove(name);
	}

	static final String PRECISION = "#ifdef GL_ES\n#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n#endif\n";

	static String vertexSource(Program p, boolean tex) {
		boolean disp = p.snippet.contains("displace(");
		StringBuilder sb = new StringBuilder();
		sb.append("attribute vec3 a_position;\nattribute vec3 a_normal;\n");
		if (tex) sb.append("attribute vec2 a_texCoord0;\n");
		sb.append("uniform mat4 u_projViewTrans;\nuniform mat4 u_worldTrans;\nuniform mat3 u_normalMatrix;\nuniform float u_time;\nuniform vec4 u_uvTransform;\n");
		sb.append("varying vec2 v_uv;\nvarying vec3 v_normal;\nvarying vec3 v_worldPos;\n");
		if (disp) {
			// the user's displace() only sees the uniforms it declares + u_time
			sb.append(extractFunction(p.snippet, "displace")).append('\n');
		}
		sb.append("void main(){\n vec3 pos = a_position;\n");
		if (disp) sb.append(" pos = displace(pos, a_normal);\n");
		sb.append(" vec4 wp = u_worldTrans * vec4(pos, 1.0);\n v_worldPos = wp.xyz;\n v_normal = normalize(u_normalMatrix * a_normal);\n");
		// the element's texture tiling (Texture Repeat) and offset
		sb.append(tex ? " v_uv = u_uvTransform.xy + a_texCoord0 * u_uvTransform.zw;\n" : " v_uv = vec2(0.0);\n");
		sb.append(" gl_Position = u_projViewTrans * wp;\n}\n");
		return sb.toString();
	}

	static String fragmentSource(Program p) {
		StringBuilder sb = new StringBuilder();
		// highp when the GPU has it: u_time (and the uniforms of displace) are also in the vertex shader (highp there),
		// and a uniform declared in both shaders with two precisions makes the link fail on many phones
		sb.append(PRECISION);
		sb.append("uniform float u_time;\nuniform vec4 u_color;\nuniform sampler2D u_texture;\nuniform float u_hasTexture;\n");
		sb.append("uniform vec3 u_lightDir;\nuniform vec3 u_lightColor;\nuniform vec3 u_ambient;\nuniform vec3 u_cameraPos;\nuniform vec2 u_resolution;\n");
		sb.append("varying vec2 v_uv;\nvarying vec3 v_normal;\nvarying vec3 v_worldPos;\n");
		sb.append("bool hasTexture(){ return u_hasTexture > 0.5; }\n");
		// a picture laid over the ground of the whole scene (a paint canvas: fog of war, territory), read by world position
		sb.append("uniform sampler2D u_worldTex;\nuniform float u_hasWorldTex;\nuniform vec4 u_worldRect;\n");
		sb.append("vec4 worldTex(vec3 p){ if (u_hasWorldTex < 0.5) return vec4(0.0); vec2 q = (p.xz - u_worldRect.xy) / (u_worldRect.zw - u_worldRect.xy); return texture2D(u_worldTex, clamp(q, 0.0, 1.0)); }\n");
		// the mirror picture of the scene (Reflect3D) and the size of the picture being drawn, for screen-space lookups
		sb.append("uniform sampler2D u_reflectTex;\nuniform float u_hasReflect;\nuniform vec2 u_target;\n");
		sb.append("vec3 reflection(){ if (u_hasReflect < 0.5) return vec3(0.0); return texture2D(u_reflectTex, gl_FragCoord.xy / u_target).rgb; }\n");
		// the sun's shadow map (1 = lit, 0 = in shadow) and the soft dark ground under nearby objects
		sb.append("uniform sampler2D u_shadowTex;\nuniform mat4 u_shadowTrans;\nuniform float u_hasShadow;\nuniform float u_shadowTexel;\n");
		sb.append("float shadowDepth(vec2 q){ return dot(texture2D(u_shadowTex, q), vec4(1.0, 1.0 / 255.0, 1.0 / 65025.0, 1.0 / 16581375.0)); }\n");
		sb.append("float shadow(vec3 p){ if (u_hasShadow < 0.5) return 1.0; vec4 s = u_shadowTrans * vec4(p, 1.0); vec3 q = s.xyz / s.w * 0.5 + 0.5;"
				+ " if (q.x <= 0.0 || q.x >= 1.0 || q.y <= 0.0 || q.y >= 1.0 || q.z >= 1.0) return 1.0; float z = q.z - 0.002; float t = u_shadowTexel; float l = 0.0;"
				+ " l += step(z, shadowDepth(q.xy)); l += step(z, shadowDepth(q.xy + vec2(t, t))); l += step(z, shadowDepth(q.xy + vec2(-t, t)));"
				+ " l += step(z, shadowDepth(q.xy + vec2(t, -t))); l += step(z, shadowDepth(q.xy + vec2(-t, -t)));"
				// no hard line where the shadow picture ends: fades out near its edges
				+ " float e = smoothstep(0.0, 0.1, min(min(q.x, 1.0 - q.x), min(q.y, 1.0 - q.y))); return mix(1.0, l / 5.0, e); }\n");
		sb.append(Shaders3D.CONTACT_GLSL);
		sb.append("vec3 lambert(vec3 n){ vec3 nn = normalize(n); return u_ambient * contactShade(v_worldPos, nn) + u_lightColor * max(dot(nn, -u_lightDir), 0.0) * shadow(v_worldPos); }\n");
		for (ObjectMap.Entry<String, float[]> e : p.params) {
			String u = "u_" + e.key;
			if (p.snippet.contains("uniform") && p.snippet.matches("(?s).*uniform\\s+\\w+\\s+" + u + "\\s*;.*")) continue;
			int n = e.value.length;
			sb.append("uniform ").append(n == 1 ? "float" : (n == 2 ? "vec2" : (n == 3 ? "vec3" : "vec4"))).append(' ').append(u).append(";\n");
		}
		String body = p.snippet;
		if (body.contains("displace(")) body = removeFunction(body, "displace");
		sb.append(body).append('\n');
		sb.append("void main(){\n vec4 c = u_color;\n if (hasTexture()) c *= texture2D(u_texture, v_uv);\n gl_FragColor = effect(c, v_uv, normalize(v_normal), v_worldPos);\n}\n");
		return sb.toString();
	}

	/** Text of "type name(...) { ... }" (braces balanced), "" when missing. */
	static String extractFunction(String src, String name) {
		int i = src.indexOf(name + "(");
		if (i < 0) return "";
		int start = src.lastIndexOf('\n', i) + 1;
		int b = src.indexOf('{', i);
		if (b < 0) return "";
		int depth = 0;
		for (int k = b; k < src.length(); k++) {
			char ch = src.charAt(k);
			if (ch == '{') depth++;
			else if (ch == '}') {
				depth--;
				if (depth == 0) {
					// uniforms used by displace must be visible in the vertex shader too
					StringBuilder u = new StringBuilder();
					for (String line : src.split("\n")) if (line.trim().startsWith("uniform")) u.append(line.trim()).append('\n');
					return u + src.substring(start, k + 1);
				}
			}
		}
		return "";
	}

	static String removeFunction(String src, String name) {
		int i = src.indexOf(name + "(");
		if (i < 0) return src;
		int start = src.lastIndexOf('\n', i) + 1;
		int b = src.indexOf('{', i);
		int depth = 0;
		for (int k = b; k >= 0 && k < src.length(); k++) {
			char ch = src.charAt(k);
			if (ch == '{') depth++;
			else if (ch == '}') {
				depth--;
				if (depth == 0) return src.substring(0, start) + src.substring(k + 1);
			}
		}
		return src;
	}

	// ------------------------------------------------------------------ the shader

	final Program program;
	ShaderProgram sp;
	Camera camera;
	RenderContext context;
	private final Matrix3 normal = new Matrix3();
	private final boolean textured;

	public UserShader(Renderable r, Program p) {
		this.program = p;
		this.textured = r.meshPart.mesh.getVertexAttribute(VertexAttributes.Usage.TextureCoordinates) != null;
	}

	/** Compiles the program; false (and {@link Program#error}) when the code does not compile. */
	boolean compile() {
		if (sp != null) return true;
		ShaderProgram.pedantic = false;
		ShaderProgram p = new ShaderProgram(vertexSource(program, textured), fragmentSource(program));
		if (!p.isCompiled()) {
			program.error = p.getLog();
			Gdx.app.error("Star2D-3D", "shader " + program.name + ":\n" + p.getLog());
			p.dispose();
			return false;
		}
		program.error = null;
		sp = p;
		return true;
	}

	@Override
	public void init() {
		if (!compile()) throw new GdxRuntimeException("shader " + program.name + ": " + program.error);
	}

	@Override
	public int compareTo(Shader other) {
		return 0;
	}

	@Override
	public boolean canRender(Renderable r) {
		if (r.material == null || !r.material.has(Attr.Type)) return false;
		Attr a = (Attr) r.material.get(Attr.Type);
		boolean tex = r.meshPart.mesh.getVertexAttribute(VertexAttributes.Usage.TextureCoordinates) != null;
		return a.program.name.equals(program.name) && tex == textured && r.bones == null;
	}

	@Override
	public void begin(Camera camera, RenderContext context) {
		this.camera = camera;
		this.context = context;
		sp.bind();
		sp.setUniformMatrix("u_projViewTrans", camera.combined);
		sp.setUniformf("u_time", World3D.time);
		sp.setUniformf("u_cameraPos", camera.position);
		sp.setUniformf("u_resolution", Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
		World3D w = World3D.drawing;
		if (w != null) {
			sp.setUniformf("u_lightDir", w.sunDir);
			sp.setUniformf("u_lightColor", w.sunColor.r, w.sunColor.g, w.sunColor.b);
			sp.setUniformf("u_ambient", w.ambient.r, w.ambient.g, w.ambient.b);
		} else {
			sp.setUniformf("u_lightDir", -0.4f, -1f, -0.3f);
			sp.setUniformf("u_lightColor", 1f, 1f, 1f);
			sp.setUniformf("u_ambient", 0.4f, 0.4f, 0.4f);
		}
		Shaders3D.setContacts(sp);
		context.setDepthTest(GL20.GL_LEQUAL);
		context.setDepthMask(true);
	}

	@Override
	public void render(Renderable r) {
		Attr a = (Attr) r.material.get(Attr.Type);
		Program p = a.program;
		sp.setUniformMatrix("u_worldTrans", r.worldTransform);
		sp.setUniformMatrix("u_normalMatrix", normal.set(r.worldTransform).inv().transpose());
		ColorAttribute ca = (ColorAttribute) r.material.get(ColorAttribute.Diffuse);
		Color c = ca == null ? Color.WHITE : ca.color;
		sp.setUniformf("u_color", c.r, c.g, c.b, c.a);
		TextureAttribute ta = (TextureAttribute) r.material.get(TextureAttribute.Diffuse);
		if (ta != null && ta.textureDescription.texture != null) {
			Texture t = ta.textureDescription.texture;
			sp.setUniformi("u_texture", context.textureBinder.bind(t));
			sp.setUniformf("u_hasTexture", 1f);
			if (sp.fetchUniformLocation("u_uvTransform", false) >= 0)
				sp.setUniformf("u_uvTransform", ta.offsetU, ta.offsetV, ta.scaleU, ta.scaleV);
		} else sp.setUniformf("u_hasTexture", 0f);
		if (sp.fetchUniformLocation("u_hasShadow", false) >= 0) {
			net.mgsx.gltf.scene3d.lights.DirectionalShadowLight sl = r.environment != null && r.environment.shadowMap instanceof net.mgsx.gltf.scene3d.lights.DirectionalShadowLight
					? (net.mgsx.gltf.scene3d.lights.DirectionalShadowLight) r.environment.shadowMap : null;
			if (sl != null && sl.getDepthMap() != null && sl.getDepthMap().texture != null) {
				sp.setUniformi("u_shadowTex", context.textureBinder.bind(sl.getDepthMap()));
				sp.setUniformMatrix("u_shadowTrans", sl.getProjViewTrans());
				sp.setUniformf("u_shadowTexel", 1f / Math.max(1, sl.getDepthMap().texture.getWidth()));
				sp.setUniformf("u_hasShadow", 1f);
			} else sp.setUniformf("u_hasShadow", 0f);
		}
		Texture rt = reflectTexture;
		if (rt != null && sp.fetchUniformLocation("u_reflectTex", false) >= 0) {
			sp.setUniformi("u_reflectTex", context.textureBinder.bind(rt));
			sp.setUniformf("u_hasReflect", 1f);
			sp.setUniformf("u_target", Math.max(1, targetW), Math.max(1, targetH));
		} else if (sp.fetchUniformLocation("u_hasReflect", false) >= 0) sp.setUniformf("u_hasReflect", 0f);
		Texture wt = worldTexture;
		if (wt != null && sp.fetchUniformLocation("u_worldTex", false) >= 0) {
			sp.setUniformi("u_worldTex", context.textureBinder.bind(wt));
			sp.setUniformf("u_hasWorldTex", 1f);
			sp.setUniformf("u_worldRect", worldRect[0], worldRect[1], worldRect[2], worldRect[3]);
		} else if (sp.fetchUniformLocation("u_hasWorldTex", false) >= 0) sp.setUniformf("u_hasWorldTex", 0f);
		synchronized (GLOBALS) {
			for (ObjectMap.Entry<String, float[]> e : GLOBALS) {
				if (p.params.containsKey(e.key)) continue; // the element's own value wins
				int loc = sp.fetchUniformLocation("u_" + e.key, false);
				if (loc < 0) continue;
				float[] v = e.value;
				if (v.length == 1) sp.setUniformf(loc, v[0]);
				else if (v.length == 2) sp.setUniformf(loc, v[0], v[1]);
				else if (v.length == 3) sp.setUniformf(loc, v[0], v[1], v[2]);
				else sp.setUniformf(loc, v[0], v[1], v[2], v[3]);
			}
		}
		for (ObjectMap.Entry<String, float[]> e : p.params) {
			int loc = sp.fetchUniformLocation("u_" + e.key, false);
			if (loc < 0) continue;
			float[] v = e.value;
			if (v.length == 1) sp.setUniformf(loc, v[0]);
			else if (v.length == 2) sp.setUniformf(loc, v[0], v[1]);
			else if (v.length == 3) sp.setUniformf(loc, v[0], v[1], v[2]);
			else sp.setUniformf(loc, v[0], v[1], v[2], v[3]);
		}
		BlendingAttribute b = (BlendingAttribute) r.material.get(BlendingAttribute.Type);
		boolean blend = (b != null && b.blended) || c.a < 1f || p.snippet.contains("discard") || p.name.contains("holo") || p.name.contains("ghost") || p.name.contains("xray");
		if (blend) {
			context.setBlending(true, GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
			context.setDepthMask(!(p.name.contains("holo") || p.name.contains("ghost") || p.name.contains("xray")));
		} else {
			context.setBlending(false, GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
			context.setDepthMask(true);
		}
		context.setCullFace(GL20.GL_BACK);
		r.meshPart.render(sp);
	}

	@Override
	public void end() {
	}

	@Override
	public void dispose() {
		if (sp != null) sp.dispose();
	}
}
