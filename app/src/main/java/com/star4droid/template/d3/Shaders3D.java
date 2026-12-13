package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.Shader;
import com.badlogic.gdx.graphics.g3d.shaders.DefaultShader;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.g3d.utils.RenderContext;

import net.mgsx.gltf.scene3d.shaders.PBRShaderConfig;
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider;

/**
 * Shader providers of the render modes. SIMPLE (default) = libGDX default shader (per-vertex light, fastest),
 * TOON = the same shader with banded light, UNLIT = no light, PBR = gdx-gltf physically based shader.
 * Water and project shaders (Object3D "Shader") are picked per renderable in every mode.
 */
public final class Shaders3D {
	public static final String SIMPLE = "SIMPLE", TOON = "TOON", PBR = "PBR", UNLIT = "UNLIT", SOFT = "SOFT";
	public static final String[] MODES = {SIMPLE, SOFT, TOON, PBR, UNLIT};

	/** Fog range of the scene being drawn (meters), read by every shader of this class. */
	static float fogNear = 30, fogFar = 120;
	/** Bones of the skinned (animated) models the shaders are built for; a bigger skeleton gets its own shader. */
	public static final int NUM_BONES = 40;
	/** Number of toon bands (2..6). */
	public static float toonBands = 3;

	private static String vertexSrc, fragmentSimple, fragmentToon, fragmentSoft;

	private Shaders3D() {
	}

	private static void sources() {
		if (vertexSrc != null) return;
		String v = DefaultShader.getDefaultVertexShader();
		// fog from a near/far range (the default shader fades to the camera's far plane only)
		v = v.replace("float fog = dot(flen, flen) * u_cameraPosition.w;\n        v_fog = min(fog, 1.0);",
				"float fd = length(flen);\n        v_fog = clamp((fd - u_fogRange.x) / max(u_fogRange.y - u_fogRange.x, 0.001), 0.0, 1.0);");
		v = v.replace("uniform vec4 u_cameraPosition;", "uniform vec4 u_cameraPosition;\nuniform vec2 u_fogRange;");
		// spot lights (flashlights, lamps): the default shader binds u_spotLights but its GLSL never uses them -> lit per pixel here
		v = v.replace("void main() {", "#if defined(lightingFlag) && defined(normalFlag)\nvarying vec3 v_spotPos;\n#endif\nvoid main() {");
		v = v.replace("gl_Position = u_projViewTrans * pos;", "gl_Position = u_projViewTrans * pos;\n\t#if defined(lightingFlag) && defined(normalFlag)\n\t\tv_spotPos = pos.xyz;\n\t#endif");
		v = shadowVertex(v);
		vertexSrc = v;
		String f = shadowFragment(spotFragment(DefaultShader.getDefaultFragmentShader()));
		fragmentSimple = f;
		String fn = "\nuniform float u_toonBands;\nvec3 toon(vec3 l){ float i = max(max(l.r, l.g), l.b); if (i <= 0.0) return l; float q = (floor(i * u_toonBands) + 0.5) / u_toonBands; return l * (min(q, 1.0) / i); }\n";
		String t = f.replace("void main()", fn + "void main()");
		t = t.replace("v_lightDiffuse)", "toon(v_lightDiffuse))").replace("* v_lightDiffuse", "* toon(v_lightDiffuse)");
		t = t.replace("(v_lightDiffuse +", "(toon(v_lightDiffuse) +");
		t = t.replace("* v_lightSpecular;", "* step(vec3(0.5), v_lightSpecular);").replace("= v_lightSpecular;", "= step(vec3(0.5), v_lightSpecular);");
		fragmentToon = t;
		// SOFT: a gentle wrap so the dark side is not black (friendly look, cheap)
		String sfn = "\nvec3 softL(vec3 l){ return l * 0.75 + vec3(0.18); }\n";
		String s = f.replace("void main()", sfn + "void main()");
		s = s.replace("v_lightDiffuse)", "softL(v_lightDiffuse))").replace("* v_lightDiffuse", "* softL(v_lightDiffuse)").replace("(v_lightDiffuse +", "(softL(v_lightDiffuse) +");
		fragmentSoft = s;
	}

	/** Shadow receiving parameters of the frame (set by World3D before drawing): world size of a shadow-map texel,
	 *  depth range of the shadow camera (m) and the direction of the light. */
	static float shadowTexel = 0.04f, shadowRange = 120f;
	static final com.badlogic.gdx.math.Vector3 shadowDir = new com.badlogic.gdx.math.Vector3(0, -1, 0);

	/**
	 * Shadow receiver (vertex side, always highp on GLES2): instead of libGDX's raw compare, the shadow-map lookup point is
	 * moved toward the light along the normal by about one texel ("normal offset", more at grazing angles) and the compared
	 * depth gets a slope-scaled bias (bigger where the surface is almost parallel to the light). This removes the striped
	 * "shadow acne" on big grounds / box faces (worst on phones whose fragment shaders compare in fp16) without the
	 * detaching ("peter panning") a big constant bias would cause.
	 */
	static String shadowVertex(String v) {
		String orig = "\t#ifdef shadowMapFlag\n\t\tvec4 spos = u_shadowMapProjViewTrans * pos;\n\t\tv_shadowMapUv.xyz = (spos.xyz / spos.w) * 0.5 + 0.5;\n\t\tv_shadowMapUv.z = min(v_shadowMapUv.z, 0.998);\n\t#endif //shadowMapFlag";
		String anchor = "\t\tv_normal = normal;\n\t#endif // normalFlag";
		if (!v.contains(orig) || !v.contains(anchor)) return v;
		v = v.replace(orig, "");
		v = v.replace("varying vec3 v_shadowMapUv;", "varying vec3 v_shadowMapUv;\nuniform vec4 u_shadowParams;\nuniform vec3 u_shadowDir;");
		String blk = "\n\t#ifdef shadowMapFlag\n"
				+ "\t\tvec3 sp = pos.xyz;\n"
				+ "\t\tfloat texel = u_shadowParams.x;\n"
				+ "\t\tfloat sb = u_shadowParams.z;\n"
				+ "\t\t#if defined(normalFlag)\n"
				+ "\t\t\tfloat ndl = dot(normal, -u_shadowDir);\n"
				// single sided planes / back faces: offset toward the light side
				+ "\t\t\tvec3 sn = ndl < 0.0 ? -normal : normal;\n"
				+ "\t\t\tfloat cosT = clamp(abs(ndl), 0.05, 1.0);\n"
				+ "\t\t\tfloat sinT = sqrt(1.0 - cosT * cosT);\n"
				+ "\t\t\tsp += sn * (texel * (0.5 + 1.5 * sinT));\n"
				+ "\t\t\tsb += texel * min(sinT / cosT, 6.0) * u_shadowParams.y;\n"
				+ "\t\t#else\n"
				+ "\t\t\tsb += texel * 2.0 * u_shadowParams.y;\n"
				+ "\t\t#endif\n"
				+ "\t\tvec4 spos = u_shadowMapProjViewTrans * vec4(sp, 1.0);\n"
				+ "\t\tv_shadowMapUv.xyz = (spos.xyz / spos.w) * 0.5 + 0.5;\n"
				+ "\t\tv_shadowMapUv.z = min(v_shadowMapUv.z - sb, 0.998);\n"
				+ "\t#endif //shadowMapFlag\n";
		return v.replace(anchor, anchor + blk);
	}

	/** Shadow receiver (fragment side): highp lookup + compare where the GPU has it (most phones), same RGBA unpacking as the
	 *  depth pass writes. */
	static String shadowFragment(String f) {
		int a = f.indexOf("varying vec3 v_shadowMapUv;"), b = f.indexOf("float getShadow()");
		if (a < 0 || b < 0) return f;
		String body = "#if defined(GL_ES) && defined(GL_FRAGMENT_PRECISION_HIGH)\n#define SHP highp\n#else\n#define SHP\n#endif\n"
				+ "varying SHP vec3 v_shadowMapUv;\n#define separateAmbientFlag\n"
				+ "float getShadowness(vec2 offset)\n{\n"
				+ "\tconst SHP vec4 bitShifts = vec4(1.0, 1.0 / 255.0, 1.0 / 65025.0, 1.0 / 16581375.0);\n"
				+ "\tSHP vec2 suv = v_shadowMapUv.xy + offset;\n"
				+ "\tSHP float stored = dot(texture2D(u_shadowTexture, suv), bitShifts);\n"
				+ SHADOW_EDGE
				+ "\treturn max(step(v_shadowMapUv.z, stored), sfade);\n}\n\n";
		return f.substring(0, a) + body + f.substring(b);
	}

	/**
	 * Outside the shadow map there is no shadow. Without this the lookup was clamped to the border texels of the map: every
	 * point beyond the shadow area compared its depth with a texel of the border, which lit and shadowed the ground in
	 * stripes one texel wide (and in big dark blocks farther away) that crawled while the camera moved. The shadow fades out
	 * over the last 8% of the map so its end is not a hard line.
	 */
	static final String SHADOW_EDGE = "\tSHP vec2 sedge = abs(suv - 0.5) * 2.0;\n"
			+ "\tfloat sfade = smoothstep(0.90, 0.98, max(sedge.x, sedge.y));\n";

	/** The same border rule for the PBR shader of gdx-gltf (its lookup is one line). */
	static String shadowEdgePbr(String f) {
		String orig = "return step(v_shadowMapUv.z, dot(texture2D(u_shadowTexture, v_shadowMapUv.xy + offset), bitShifts) + u_shadowBias);";
		if (f == null || !f.contains(orig)) return f;
		return f.replace(orig, "vec2 suv = v_shadowMapUv.xy + offset;\n"
				+ "    vec2 sedge = abs(suv - 0.5) * 2.0;\n"
				+ "    float sfade = smoothstep(0.90, 0.98, max(sedge.x, sedge.y));\n"
				+ "    return max(step(v_shadowMapUv.z, dot(texture2D(u_shadowTexture, suv), bitShifts) + u_shadowBias), sfade);");
	}

	/** Number of spot lights of the SIMPLE / SOFT / TOON shaders (= DefaultShader.Config.numSpotLights). */
	static final int NUM_SPOTS = 3;

	/** Adds per-pixel spot lights to the default fragment shader: color * intensity / (1 + d^2) like the point lights, a soft cone edge
	 *  (exponent from the softness), not darkened by the sun's shadow (a flashlight lights the inside of a house). */
	static String spotFragment(String f) {
		String decl = "\n#if defined(lightingFlag) && defined(normalFlag)\n#define spotFlag\n"
				+ "struct SpotLight { vec3 color; vec3 position; vec3 direction; float cutoffAngle; float exponent; };\n"
				+ "uniform SpotLight u_spotLights[" + NUM_SPOTS + "];\n"
				+ "varying vec3 v_spotPos;\n"
				+ "vec3 spotLighting(vec3 n) {\n"
				+ "\tvec3 sum = vec3(0.0);\n"
				+ "\tfor (int i = 0; i < " + NUM_SPOTS + "; i++) {\n"
				+ "\t\tvec3 dir = u_spotLights[i].direction;\n"
				+ "\t\tfloat dl = dot(dir, dir);\n"
				+ "\t\tvec3 c = u_spotLights[i].color;\n"
				+ "\t\tif (dl < 0.000001 || dot(c, c) <= 0.0) continue;\n"
				+ "\t\tvec3 L = u_spotLights[i].position - v_spotPos;\n"
				+ "\t\tfloat d2 = max(dot(L, L), 0.0001);\n"
				+ "\t\tL *= inversesqrt(d2);\n"
				+ "\t\tfloat cosA = dot(-L, dir * inversesqrt(dl));\n"
				+ "\t\tfloat cosOut = cos(radians(clamp(u_spotLights[i].cutoffAngle, 1.0, 89.0)));\n"
				+ "\t\tfloat t = clamp((cosA - cosOut) / max(1.0 - cosOut, 0.0001), 0.0, 1.0);\n"
				+ "\t\tfloat cone = pow(t, 1.0 / max(u_spotLights[i].exponent, 0.5));\n"
				+ "\t\tfloat ndl = clamp(dot(n, L), 0.0, 1.0) * 0.85 + 0.15;\n"
				+ "\t\tsum += c * (cone * ndl / (1.0 + d2));\n"
				+ "\t}\n"
				+ "\treturn sum;\n"
				+ "}\n#endif\n";
		f = f.replace("void main() {", decl + "void main() {");
		int mix = f.indexOf("gl_FragColor.rgb = mix(gl_FragColor.rgb, u_fogColor.rgb, v_fog);");
		int at = mix < 0 ? -1 : f.lastIndexOf("#ifdef fogFlag", mix);
		String add = "\t#ifdef spotFlag\n\t\tgl_FragColor.rgb += diffuse.rgb * spotLighting(normalize(v_normal));\n\t#endif\n\t";
		if (at > 0) f = f.substring(0, at) + add + f.substring(at);
		return f;
	}

	/** Default shader + fog range (+ toon / soft fragment). */
	public static class Lit extends DefaultShader {
		private final int uFog, uBands, uShadowP, uShadowD;

		public Lit(Renderable r, Config c) {
			super(r, c);
			uFog = register(new Uniform("u_fogRange"));
			uBands = register(new Uniform("u_toonBands"));
			uShadowP = register(new Uniform("u_shadowParams"));
			uShadowD = register(new Uniform("u_shadowDir"));
		}

		@Override
		public void begin(Camera camera, RenderContext context) {
			super.begin(camera, context);
			if (has(uFog)) set(uFog, fogNear, fogFar);
			if (has(uBands)) set(uBands, toonBands);
			if (has(uShadowP)) {
				float range = Math.max(shadowRange, 1f);
				// x: texel (m), y: 0..1 depth per meter, z: constant bias = 8 cm + 2 fp16 steps of the 0..1 depth
				program.setUniformf(loc(uShadowP), shadowTexel, 1f / range, 0.08f / range + 0.001f, 0f);
			}
			if (has(uShadowD)) set(uShadowD, shadowDir);
		}
	}

	public static DefaultShader.Config config(String mode, boolean pixel) {
		sources();
		DefaultShader.Config c = new DefaultShader.Config();
		c.numDirectionalLights = 2;
		c.numPointLights = pixel ? 6 : 4;
		c.numSpotLights = NUM_SPOTS;
		c.numBones = NUM_BONES;
		c.vertexShader = vertexSrc;
		c.fragmentShader = TOON.equals(mode) ? fragmentToon : (SOFT.equals(mode) ? fragmentSoft : fragmentSimple);
		return c;
	}

	/** Provider of SIMPLE / TOON / SOFT / UNLIT. */
	public static class Provider extends DefaultShaderProvider {
		final String mode;

		public Provider(String mode, boolean pixel) {
			super(config(mode, pixel));
			this.mode = mode;
		}

		@Override
		protected Shader createShader(Renderable r) {
			Shader special = special(r, mode);
			if (special != null) return special;
			DefaultShader.Config c = config;
			if (r.bones != null && r.bones.length > c.numBones) {
				// DefaultShader throws "too many bones" for a skeleton bigger than the config
				DefaultShader.Config big = config(mode, false);
				big.numPointLights = c.numPointLights;
				big.numBones = r.bones.length;
				c = big;
			}
			return new Lit(r, c);
		}
	}

	/** Small safety margin added to the stored depth (RGBA packing on GPUs without highp fragments). The real bias is the
	 *  slope-scaled + normal-offset one of the receiver (shadowVertex). */
	static final String SHADOW_BIAS = "0.0004";

	/** Shadow pass of SIMPLE / TOON / SOFT (the default depth config has 12 bones only). */
	public static class DepthProvider extends com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider {
		public DepthProvider() {
			super(depthConfig(NUM_BONES));
		}

		private static com.badlogic.gdx.graphics.g3d.shaders.DepthShader.Config depthConfig(int bones) {
			com.badlogic.gdx.graphics.g3d.shaders.DepthShader.Config c = new com.badlogic.gdx.graphics.g3d.shaders.DepthShader.Config();
			c.numBones = bones;
			// depth bias: libGDX's receiver compares with no bias at all, so lit surfaces shadowed themselves in stripes
			// ("shadow acne"). The stored depth is pushed away from the sun a little (0..1 over the shadow range).
			try {
				String f = com.badlogic.gdx.graphics.g3d.shaders.DepthShader.getDefaultFragmentShader();
				if (f != null && f.contains("HIGH float depth = v_depth;"))
					c.fragmentShader = f.replace("HIGH float depth = v_depth;", "HIGH float depth = min(v_depth + " + SHADOW_BIAS + ", 0.9995);");
			} catch (Throwable ignored) {
			}
			return c;
		}

		@Override
		protected Shader createShader(Renderable r) {
			if (r.bones != null && r.bones.length > config.numBones)
				return new com.badlogic.gdx.graphics.g3d.shaders.DepthShader(r, depthConfig(r.bones.length));
			return super.createShader(r);
		}
	}

	/** Provider of PBR (gdx-gltf). */
	public static class PbrProvider extends PBRShaderProvider {
		public PbrProvider(PBRShaderConfig c) {
			super(c);
		}

		@Override
		protected Shader createShader(Renderable r) {
			Shader special = special(r, PBR);
			if (special != null) return special;
			try {
				return super.createShader(r);
			} catch (RuntimeException e) {
				Gdx.app.error("Star2D-3D", "PBR shader: " + e.getMessage());
				throw e;
			}
		}

		@Override
		public String createPrefixBase(Renderable r, PBRShaderConfig c) {
			String p = super.createPrefixBase(r, c);
			if (r.material != null) {
				if (r.material.has(Surface3D.Clearcoat.Type)) p += "#define clearcoatFlag\n";
				if (r.material.has(Surface3D.ScreenReflect.Type)) p += "#define ssrMaskFlag\n";
			}
			if (softShadows) p += "#define softShadowFlag\n";
			if (contactShadows) p += "#define contactFlag\n";
			return p;
		}

		@Override
		protected net.mgsx.gltf.scene3d.shaders.PBRShader createShader(Renderable r, PBRShaderConfig c, String prefix) {
			return new SurfacePbrShader(r, c, prefix);
		}
	}

	/** Soft shadow edges (8 rotated samples instead of 4) on the PBR render mode; the graphics quality turns it off on LOW. */
	public static boolean softShadows = true;

	/** Soft dark ground under the nearest objects (cars, characters, props): x, z, radius, bottom y, up to 8 (World3D fills it). */
	public static boolean contactShadows = true;
	public static final float[] contacts = new float[32];
	public static int contactCount;

	/** GLSL: how much a surface at p with normal n is darkened by the contact shadows (1 = none). */
	public static final String CONTACT_GLSL = "uniform vec4 u_contacts[8];\nuniform float u_contactCount;\n"
			+ "float contactShade(vec3 p, vec3 n){ float k = 1.0; float up = clamp(n.y, 0.0, 1.0);"
			+ " for (int i = 0; i < 8; i++) { if (float(i) >= u_contactCount) break; vec4 c = u_contacts[i];"
			+ " float d = length(p.xz - c.xy) / c.z; float h = p.y - c.w;"
			+ " float a = (1.0 - smoothstep(0.35, 1.0, d)) * (1.0 - smoothstep(0.0, 0.45, abs(h))); k *= 1.0 - 0.55 * a * up; }"
			+ " return k; }\n";

	static void setContacts(com.badlogic.gdx.graphics.glutils.ShaderProgram sp) {
		int loc = sp.fetchUniformLocation("u_contacts", false);
		if (loc < 0) loc = sp.fetchUniformLocation("u_contacts[0]", false);
		if (loc >= 0) sp.setUniform4fv(loc, contacts, 0, 32);
		int c = sp.fetchUniformLocation("u_contactCount", false);
		if (c >= 0) sp.setUniformf(c, contactShadows ? contactCount : 0);
	}

	/** The PBR shader with the clear coat and screen reflection values of the material. */
	static final class SurfacePbrShader extends net.mgsx.gltf.scene3d.shaders.PBRShader {
		SurfacePbrShader(Renderable r, PBRShaderConfig c, String prefix) {
			super(r, c, prefix);
			register(new Uniform("u_clearcoat", Surface3D.Clearcoat.Type), new LocalSetter() {
				@Override
				public void set(com.badlogic.gdx.graphics.g3d.shaders.BaseShader s, int id, Renderable rr, com.badlogic.gdx.graphics.g3d.Attributes a) {
					Surface3D.Clearcoat cc = (Surface3D.Clearcoat) a.get(Surface3D.Clearcoat.Type);
					if (cc != null) s.set(id, cc.factor, cc.roughness);
				}
			});
			register(new Uniform("u_ssrAmount", Surface3D.ScreenReflect.Type), new LocalSetter() {
				@Override
				public void set(com.badlogic.gdx.graphics.g3d.shaders.BaseShader s, int id, Renderable rr, com.badlogic.gdx.graphics.g3d.Attributes a) {
					Surface3D.ScreenReflect sr = (Surface3D.ScreenReflect) a.get(Surface3D.ScreenReflect.Type);
					if (sr != null) s.set(id, sr.amount);
				}
			});
		}

		@Override
		public void begin(com.badlogic.gdx.graphics.Camera camera, com.badlogic.gdx.graphics.g3d.utils.RenderContext context) {
			super.begin(camera, context);
			setContacts(program);
		}
	}

	/**
	 * PBR additions: a clear coat layer (a second, sharper reflection over the paint, stronger at grazing angles), the screen
	 * reflection share written to the picture's alpha (read by the screen pass), and soft shadow edges.
	 */
	static String surfacePbr(String f) {
		if (f == null) return null;
		int main = f.lastIndexOf("void main() {");
		if (main < 0) return f;
		String decl = "#ifdef clearcoatFlag\nuniform vec2 u_clearcoat;\n#endif\n#ifdef ssrMaskFlag\nuniform float u_ssrAmount;\n#endif\n#ifdef contactFlag\n" + CONTACT_GLSL + "#endif\n";
		f = f.substring(0, main) + decl + f.substring(main);
		String color = "    vec3 color = ambientColor + f_diffuse + f_specular;";
		if (f.contains(color)) {
			f = f.replace(color, color + "\n#ifdef contactFlag\n    color *= contactShade(v_position, n);\n#endif\n#ifdef clearcoatFlag\n"
					+ "    {\n"
					+ "#if defined(tangentFlag) && defined(normalFlag)\n"
					+ "        vec3 cn = normalize(v_TBN[2]);\n"
					+ "#else\n"
					+ "        vec3 cn = n;\n"
					+ "#endif\n"
					+ "        float cNdV = clamp(abs(dot(cn, v)), 0.001, 1.0);\n"
					+ "        float cF = clamp(u_clearcoat.x, 0.0, 1.0) * (0.04 + 0.96 * pow(1.0 - cNdV, 5.0));\n"
					+ "        float cr = clamp(u_clearcoat.y, 0.02, 1.0);\n"
					+ "        vec3 cSpec = vec3(0.0);\n"
					+ "#ifdef USE_IBL\n"
					+ "        vec3 cDir = -normalize(reflect(v, cn));\n"
					+ "#ifdef ENV_ROTATION\n"
					+ "        cDir = u_envRotation * cDir;\n"
					+ "#endif\n"
					+ "#ifdef USE_TEX_LOD\n"
					+ "        cSpec = SRGBtoLINEAR(textureCubeLodEXT(u_SpecularEnvSampler, cDir, cr * u_mipmapScale)).rgb;\n"
					+ "#else\n"
					+ "        cSpec = SRGBtoLINEAR(textureCube(u_SpecularEnvSampler, cDir)).rgb;\n"
					+ "#endif\n"
					+ "#ifdef ambientLightFlag\n"
					+ "        cSpec *= u_ambientLight;\n"
					+ "#endif\n"
					+ "#endif\n"
					+ "#if (numDirectionalLights > 0)\n"
					+ "        {\n"
					+ "            vec3 cL = -normalize(u_dirLights[0].direction);\n"
					+ "            vec3 cH = normalize(cL + v);\n"
					+ "            float ca = cr * cr;\n"
					+ "            float cNdH = max(dot(cn, cH), 0.0);\n"
					+ "            float cd = cNdH * cNdH * (ca * ca - 1.0) + 1.0;\n"
					+ "            float cD = ca * ca / (3.14159 * cd * cd);\n"
					+ "            float sun = cD * max(dot(cn, cL), 0.0) * 0.25;\n"
					+ "#ifdef shadowMapFlag\n"
					+ "            sun *= shadows;\n"
					+ "#endif\n"
					+ "            cSpec += u_dirLights[0].color * min(sun, 40.0);\n"
					+ "        }\n"
					+ "#endif\n"
					+ "        color = color * (1.0 - cF) + cSpec * cF;\n"
					+ "    }\n"
					+ "#endif");
		}
		int alpha = f.lastIndexOf("out_FragColor.a = 1.0;");
		if (alpha > main) {
			int end = alpha + "out_FragColor.a = 1.0;".length();
			f = f.substring(0, end) + "\n#ifdef ssrMaskFlag\n\tout_FragColor.a = 1.0 - clamp(u_ssrAmount, 0.0, 1.0) * 0.5;\n#endif" + f.substring(end);
		}
		String pcf = "return (//getShadowness(vec2(0,0)) +";
		int s = f.indexOf(pcf);
		if (s >= 0) {
			int e = f.indexOf("* 0.25;", s);
			if (e > s) {
				String soft = "#ifdef softShadowFlag\n"
						+ "\tfloat sa = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 6.2831853;\n"
						+ "\tfloat sc = cos(sa), ss = sin(sa);\n"
						+ "\tvec2 sk = vec2(u_shadowPCFOffset * 1.8);\n"
						+ "\tfloat sum = 0.0;\n"
						+ "\tsum += getShadowness(vec2(sc * -0.94 - ss * -0.40, ss * -0.94 + sc * -0.40) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * 0.95 - ss * -0.77, ss * 0.95 + sc * -0.77) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * -0.09 - ss * -0.93, ss * -0.09 + sc * -0.93) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * 0.34 - ss * 0.29, ss * 0.34 + sc * 0.29) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * -0.92 - ss * 0.46, ss * -0.92 + sc * 0.46) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * -0.32 - ss * 0.96, ss * -0.32 + sc * 0.96) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * 0.54 - ss * 0.81, ss * 0.54 + sc * 0.81) * sk);\n"
						+ "\tsum += getShadowness(vec2(sc * 0.88 - ss * 0.10, ss * 0.88 + sc * 0.10) * sk);\n"
						+ "\treturn sum * 0.125;\n"
						+ "#else\n";
				f = f.substring(0, s) + soft + f.substring(s, e + 7) + "\n#endif" + f.substring(e + 7);
			}
		}
		return f;
	}

	public static PbrProvider pbr() {
		PBRShaderConfig c = PBRShaderProvider.createDefaultConfig();
		c.numDirectionalLights = 2;
		c.numPointLights = 4;
		c.numSpotLights = 2;
		c.numBones = NUM_BONES;
		try {
			c.fragmentShader = surfacePbr(shadowEdgePbr(c.fragmentShader != null ? c.fragmentShader : PBRShaderProvider.getDefaultFragmentShader()));
		} catch (Throwable ignored) {
		}
		return new PbrProvider(c);
	}

	/** Water and project shaders. */
	static Shader special(Renderable r, String mode) {
		if (r.material == null) return null;
		if (r.material.has(Terrain3D.TerrainAttribute.Type) && r.bones == null) {
			Shader s = Terrain3D.shader(r, mode);
			if (s != null) return s;
		}
		if (r.material.has(Foliage3D.FoliageAttribute.Type) && r.bones == null) {
			Shader s = Foliage3D.shader(r, mode);
			if (s != null) return s;
		}
		if (r.material.has(Water3D.WaterAttribute.Type)) {
			Water3D.WaterShader s = new Water3D.WaterShader(r);
			return s;
		}
		if (r.material.has(UserShader.Attr.Type) && r.bones == null) {
			// (skinned meshes keep the normal shader: UserShader has no skinning and refuses them in canRender)
			UserShader.Attr a = (UserShader.Attr) r.material.get(UserShader.Attr.Type);
			try {
				UserShader us = new UserShader(r, a.program);
				// compiled now: a broken shader falls back to the normal one instead of throwing inside ModelBatch
				return us.compile() ? us : null;
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "shader " + a.program.name + ": " + t);
				return null;
			}
		}
		if (r.material.has(Outline3D.Attr.Type)) return new Outline3D.OutlineShader(r);
		return null;
	}
}
