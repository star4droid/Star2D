package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g3d.Attribute;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;

import net.mgsx.gltf.data.GLTF;
import net.mgsx.gltf.data.material.GLTFMaterial;
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute;
import net.mgsx.gltf.scene3d.scene.SceneAsset;

/**
 * Surface looks beyond the base PBR material:
 * - clear coat: a thin glossy layer over the paint (cars, lacquered wood, plastic toys), from a model's KHR_materials_clearcoat
 *   or the element's Clearcoat / Clearcoat Roughness;
 * - glass: light passing through (KHR_materials_transmission, or the element's Transmission and IOR); drawn by World3D;
 * - screen reflections: how much of the picture a surface mirrors (Screen Reflection, 0..1), read by the screen pass;
 * - paint variants: the colors a model offers (KHR_materials_variants), chosen by name or number.
 * Only the PBR render mode shows clear coat, glass and screen reflections.
 */
public final class Surface3D {
	private Surface3D() {}

	// ------------------------------------------------------------------ material attributes

	/** factor 0..1, roughness 0..1 of the clear coat. */
	public static class Clearcoat extends Attribute {
		public static final String Alias = "s3Clearcoat";
		public static final long Type = register(Alias);
		public float factor, roughness;

		public Clearcoat(float factor, float roughness) {
			super(Type);
			this.factor = factor;
			this.roughness = roughness;
		}

		@Override
		public Attribute copy() {
			return new Clearcoat(factor, roughness);
		}

		@Override
		public int hashCode() {
			return 977 * super.hashCode() + Float.floatToIntBits(factor) * 31 + Float.floatToIntBits(roughness);
		}

		@Override
		public int compareTo(Attribute o) {
			if (type != o.type) return (int) (type - o.type);
			Clearcoat c = (Clearcoat) o;
			return factor != c.factor ? (factor < c.factor ? -1 : 1) : Float.compare(roughness, c.roughness);
		}
	}

	/** How much of the picture this surface mirrors (0..1), for the screen reflection pass. */
	public static class ScreenReflect extends Attribute {
		public static final String Alias = "s3ScreenReflect";
		public static final long Type = register(Alias);
		public float amount;

		public ScreenReflect(float amount) {
			super(Type);
			this.amount = amount;
		}

		@Override
		public Attribute copy() {
			return new ScreenReflect(amount);
		}

		@Override
		public int hashCode() {
			return 983 * super.hashCode() + Float.floatToIntBits(amount);
		}

		@Override
		public int compareTo(Attribute o) {
			if (type != o.type) return (int) (type - o.type);
			return Float.compare(amount, ((ScreenReflect) o).amount);
		}
	}

	// ------------------------------------------------------------------ what a model file says (read once per model)

	/** Per model: clear coat of each glTF material (by index), and the paint variants. */
	static final class ModelInfo {
		final ObjectMap<Integer, float[]> clearcoat = new ObjectMap<Integer, float[]>();
		/** names of the variants */
		final Array<String> variants = new Array<String>();
		/** variant -> (default material index -> material index) */
		final Array<ObjectMap<Integer, Integer>> variantMaps = new Array<ObjectMap<Integer, Integer>>();
		/** glTF material index -> libGDX material of the model (same order when the loader keeps them all) */
		final Array<Material> materials = new Array<Material>();
		final Array<GLTFMaterial> gltf = new Array<GLTFMaterial>();
		/** variant materials built from the file's values (index -> material), on the part's own material */
		final ObjectMap<String, Material> built = new ObjectMap<String, Material>();
		final ObjectMap<String, Integer> indexById = new ObjectMap<String, Integer>();
	}

	private static final ObjectMap<SceneAsset, ModelInfo> INFO = new ObjectMap<SceneAsset, ModelInfo>();

	static synchronized ModelInfo info(SceneAsset a) {
		if (a == null) return null;
		ModelInfo mi = INFO.get(a);
		if (mi != null) return mi;
		mi = new ModelInfo();
		INFO.put(a, mi);
		try {
			read(a, mi);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "model extras: " + t);
		}
		return mi;
	}

	private static void read(SceneAsset a, ModelInfo mi) {
		GLTF data = a.data;
		if (data == null || data.materials == null) return;
		// the model's materials in glTF order: the loader names them after the glTF material (or its index)
		Array<Material> mats = a.scene.model.materials;
		for (int i = 0; i < data.materials.size; i++) {
			GLTFMaterial gm = data.materials.get(i);
			Material found = null;
			if (gm.name != null) for (Material m : mats) if (gm.name.equals(m.id)) { found = m; break; }
			// a material no part uses (only a paint variant): the loader made none, it is built when chosen
			if (found == null && gm.name == null && i < mats.size) found = mats.get(i);
			mi.materials.add(found);
			mi.gltf.add(gm);
			if (found != null && found.id != null && !mi.indexById.containsKey(found.id)) mi.indexById.put(found.id, i);
			JsonValue ext = raw(gm.extensions);
			JsonValue cc = ext == null ? null : ext.get("KHR_materials_clearcoat");
			if (cc != null) mi.clearcoat.put(i, new float[]{cc.getFloat("clearcoatFactor", 0f), cc.getFloat("clearcoatRoughnessFactor", 0f)});
		}
		// paint variants
		JsonValue root = raw(data.extensions);
		JsonValue vars = root == null ? null : root.get("KHR_materials_variants");
		if (vars != null && vars.get("variants") != null) {
			for (JsonValue v = vars.get("variants").child; v != null; v = v.next) {
				mi.variants.add(v.getString("name", "Variant " + (mi.variants.size + 1)));
				mi.variantMaps.add(new ObjectMap<Integer, Integer>());
			}
			if (data.meshes != null)
				for (int m = 0; m < data.meshes.size; m++) {
					net.mgsx.gltf.data.geometry.GLTFMesh mesh = data.meshes.get(m);
					if (mesh.primitives == null) continue;
					for (net.mgsx.gltf.data.geometry.GLTFPrimitive p : mesh.primitives) {
						if (p.material == null) continue;
						JsonValue pe = raw(p.extensions);
						JsonValue pv = pe == null ? null : pe.get("KHR_materials_variants");
						if (pv == null || pv.get("mappings") == null) continue;
						for (JsonValue map = pv.get("mappings").child; map != null; map = map.next) {
							int mat = map.getInt("material", -1);
							JsonValue list = map.get("variants");
							if (mat < 0 || list == null) continue;
							for (JsonValue vi = list.child; vi != null; vi = vi.next) {
								int v = vi.asInt();
								if (v >= 0 && v < mi.variantMaps.size) mi.variantMaps.get(v).put(p.material, mat);
							}
						}
					}
				}
		}
	}

	/** The raw JSON behind a gdx-gltf extensions object (it keeps it in a private field). */
	private static JsonValue raw(Object extensions) {
		if (extensions == null) return null;
		try {
			java.lang.reflect.Field f = extensions.getClass().getDeclaredField("value");
			f.setAccessible(true);
			return (JsonValue) f.get(extensions);
		} catch (Throwable t) {
			return null;
		}
	}

	// ------------------------------------------------------------------ an element's model

	/** Names of the paint variants of a model ("" list when it has none). */
	public static Array<String> variants(String modelPath) {
		ModelInfo mi = info(Assets3D.model(modelPath));
		return mi == null ? new Array<String>() : mi.variants;
	}

	/** Index of a variant given by name (case ignored) or by number (1 = first); -1 = the model's own look. */
	static int variantIndex(ModelInfo mi, String v) {
		if (mi == null || v == null) return -1;
		v = v.trim();
		if (v.length() == 0) return -1;
		for (int i = 0; i < mi.variants.size; i++) if (mi.variants.get(i).equalsIgnoreCase(v)) return i;
		try {
			int n = Integer.parseInt(v);
			if (n >= 1 && n <= mi.variants.size) return n - 1;
		} catch (Exception ignored) {
		}
		return -1;
	}

	/**
	 * After the instance is made (and on a new variant): the model's clear coat, the chosen paint variant, then the element's own
	 * surface values (Clearcoat, Transmission, IOR, Screen Reflection; 0 = keep the model's).
	 */
	static void apply(Object3D o, SceneAsset a) {
		ModelInstance inst = o.instance;
		if (inst == null) return;
		ModelInfo mi = a == null ? null : info(a);
		if (mi != null && mi.materials.size > 0) {
			int variant = variantIndex(mi, o.def.Paint_Variant);
			ObjectMap<Material, Material> copies = new ObjectMap<Material, Material>();
			for (Node n : inst.nodes) applyNode(n, mi, variant, copies, inst);
		}
		applyOwn(o, inst);
	}

	private static void applyNode(Node n, ModelInfo mi, int variant, ObjectMap<Material, Material> copies, ModelInstance inst) {
		for (NodePart np : n.parts) {
			if (np.material == null) continue;
			// the material this part had in the file (kept on the part the first time)
			Integer orig = ORIGINAL.get(np);
			if (orig == null) {
				Integer idx = np.material.id == null ? null : mi.indexById.get(np.material.id);
				orig = idx == null ? -1 : idx;
				ORIGINAL.put(np, orig);
			}
			int want = orig;
			if (variant >= 0 && orig >= 0) {
				Integer to = mi.variantMaps.get(variant).get(orig);
				if (to != null) want = to;
			}
			Integer cur = np.material.id == null ? null : mi.indexById.get(np.material.id);
			Material wantMat = want >= 0 && want < mi.materials.size ? mi.materials.get(want) : null;
			if (wantMat == null && want >= 0 && want < mi.gltf.size && orig >= 0 && orig < mi.materials.size && mi.materials.get(orig) != null)
				wantMat = build(mi, want, orig);
			if (want >= 0 && (cur == null || cur != want) && wantMat != null) {
				Material src = wantMat;
				Material c = copies.get(src);
				if (c == null) {
					c = src.copy();
					copies.put(src, c);
					inst.materials.add(c);
				}
				np.material = c;
			}
			Integer now = np.material.id == null ? null : mi.indexById.get(np.material.id);
			float[] cc = now == null ? null : mi.clearcoat.get(now);
			if (cc != null && cc[0] > 0f) np.material.set(new Clearcoat(cc[0], cc[1]));
		}
		for (Node c : n.getChildren()) applyNode(c, mi, variant, copies, inst);
	}

	/**
	 * A variant material that no part uses by default (the loader skipped it): made from the part's own material with the
	 * file's color, metal and roughness; its own textures are kept only where the variant has one too.
	 */
	private static Material build(ModelInfo mi, int want, int orig) {
		String key = want + ":" + orig;
		Material m = mi.built.get(key);
		if (m != null) return m;
		GLTFMaterial gm = mi.gltf.get(want);
		m = mi.materials.get(orig).copy();
		m.id = gm.name != null ? gm.name : ("variant " + want);
		net.mgsx.gltf.data.material.GLTFpbrMetallicRoughness pbr = gm.pbrMetallicRoughness;
		float[] bc = pbr != null && pbr.baseColorFactor != null ? pbr.baseColorFactor : new float[]{1, 1, 1, 1};
		m.set(net.mgsx.gltf.scene3d.attributes.PBRColorAttribute.createBaseColorFactor(new com.badlogic.gdx.graphics.Color(bc[0], bc[1], bc[2], bc.length > 3 ? bc[3] : 1f)));
		m.set(PBRFloatAttribute.createMetallic(pbr != null ? pbr.metallicFactor : 1f));
		m.set(PBRFloatAttribute.createRoughness(pbr != null ? pbr.roughnessFactor : 1f));
		if (pbr == null || pbr.baseColorTexture == null) m.remove(net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute.BaseColorTexture);
		if (pbr == null || pbr.metallicRoughnessTexture == null) m.remove(net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute.MetallicRoughnessTexture);
		if (gm.normalTexture == null) m.remove(net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute.NormalTexture);
		if (gm.emissiveTexture == null) m.remove(net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute.EmissiveTexture);
		if (gm.emissiveFactor != null)
			m.set(new ColorAttribute(ColorAttribute.Emissive, gm.emissiveFactor[0], gm.emissiveFactor[1], gm.emissiveFactor[2], 1f));
		else m.remove(ColorAttribute.Emissive);
		m.remove(Clearcoat.Type);
		if (!mi.indexById.containsKey(m.id)) mi.indexById.put(m.id, want);
		mi.built.put(key, m);
		return m;
	}

	private static final java.util.WeakHashMap<NodePart, Integer> ORIGINAL = new java.util.WeakHashMap<NodePart, Integer>();

	/** The element's own values over every material (shapes and models). */
	static void applyOwn(Object3D o, ModelInstance inst) {
		Object3DDefView d = new Object3DDefView(o);
		for (Material m : inst.materials) {
			if (d.clearcoat > 0f) m.set(new Clearcoat(Math.min(1f, d.clearcoat), clamp01(d.clearcoatRoughness)));
			if (d.transmission > 0f) {
				m.set(PBRFloatAttribute.createTransmissionFactor(Math.min(1f, d.transmission)));
				m.set(PBRFloatAttribute.createIOR(Math.max(1f, d.ior)));
				// a little thickness: the background bends through round glass
				if (!m.has(net.mgsx.gltf.scene3d.attributes.PBRVolumeAttribute.Type))
					m.set(new net.mgsx.gltf.scene3d.attributes.PBRVolumeAttribute(0.4f, 0f, new com.badlogic.gdx.graphics.Color(1, 1, 1, 1)));
			}
			if (d.screenReflect > 0f) m.set(new ScreenReflect(Math.min(1f, d.screenReflect)));
			else m.remove(ScreenReflect.Type);
		}
	}

	private static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	/** Small view of the definition's surface values. */
	private static final class Object3DDefView {
		final float clearcoat, clearcoatRoughness, transmission, ior, screenReflect;

		Object3DDefView(Object3D o) {
			clearcoat = o.def.Clearcoat;
			clearcoatRoughness = o.def.Clearcoat_Roughness;
			transmission = o.def.Transmission;
			ior = o.def.IOR;
			screenReflect = o.def.Screen_Reflection;
		}
	}

	/** True when some material of the instance lets light through (drawn after the opaque picture is copied). */
	static boolean hasTransmission(ModelInstance inst) {
		if (inst == null) return false;
		for (Material m : inst.materials) if (m.has(PBRFloatAttribute.TransmissionFactor)) return true;
		return false;
	}
}
