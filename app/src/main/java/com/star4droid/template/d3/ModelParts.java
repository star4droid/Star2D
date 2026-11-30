package com.star4droid.template.d3;

import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.ObjectMap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Edits of the nodes ("parts") of an imported model, kept in the element property "Model Parts" as a small JSON text:
 * {"Wheel_FL":{"p":[x,y,z],"r":[qx,qy,qz,qw],"s":[x,y,z],"hide":true,"del":true,"parent":"Body","name":"front left"}}
 * p / r / s replace the node's own position, rotation (a quaternion) and scale inside its parent node; "parent" moves the
 * node under another node ("" = top of the model); "hide" / "del" switch the node and everything below it off; "name" is
 * another name the node also answers to. The model file is never changed.
 *
 * The edits are applied once when the model is built (and again when the property changes in the editor), so a model
 * without edits costs nothing and a model with edits costs nothing per frame. A node that the playing animation moves
 * keeps following the animation: its p / r / s are used only while no clip drives it.
 */
public final class ModelParts {
	public static final class Part {
		public float[] p, r, s;
		public boolean hide, del;
		/** null = where the file puts it, "" = top of the model, else the id of the new parent node. */
		public String parent;
		public String name;

		public boolean isEmpty() {
			return p == null && r == null && s == null && !hide && !del && parent == null && (name == null || name.length() == 0);
		}
	}

	/** node id -> its edits, in the order they were made. */
	public final LinkedHashMap<String, Part> parts = new LinkedHashMap<String, Part>();

	public boolean isEmpty() {
		return parts.isEmpty();
	}

	public Part get(String id) {
		return parts.get(id);
	}

	/** The edits of a node, created when missing. */
	public Part edit(String id) {
		Part p = parts.get(id);
		if (p == null) {
			p = new Part();
			parts.put(id, p);
		}
		return p;
	}

	/** Drops the entries that no longer change anything. */
	public ModelParts prune() {
		ArrayList<String> dead = new ArrayList<String>();
		for (Map.Entry<String, Part> e : parts.entrySet()) if (e.getValue().isEmpty()) dead.add(e.getKey());
		for (String k : dead) parts.remove(k);
		return this;
	}

	/** Node id for a name typed by the user: the id itself, or the node that was given this name. null when unknown. */
	public String idOf(String name) {
		if (name == null) return null;
		for (Map.Entry<String, Part> e : parts.entrySet()) if (name.equals(e.getValue().name)) return e.getKey();
		return null;
	}

	/** The name shown for a node (its other name when it has one). */
	public String label(String id) {
		Part p = parts.get(id);
		return p != null && p.name != null && p.name.length() > 0 ? p.name : id;
	}

	// ------------------------------------------------------------------ text

	public static ModelParts parse(String text) {
		ModelParts out = new ModelParts();
		if (text == null) return out;
		text = text.trim();
		if (text.length() < 2 || text.charAt(0) != '{') return out;
		try {
			JsonValue root = new JsonReader().parse(text);
			for (JsonValue v = root.child; v != null; v = v.next) {
				if (v.name == null || !v.isObject()) continue;
				Part p = new Part();
				p.p = floats(v.get("p"), 3);
				p.r = floats(v.get("r"), 4);
				p.s = floats(v.get("s"), 3);
				p.hide = v.getBoolean("hide", false);
				p.del = v.getBoolean("del", false);
				JsonValue par = v.get("parent");
				p.parent = par == null || par.isNull() ? null : par.asString();
				JsonValue nm = v.get("name");
				p.name = nm == null || nm.isNull() ? null : nm.asString();
				if (!p.isEmpty()) out.parts.put(v.name, p);
			}
		} catch (Throwable t) {
			out.parts.clear(); // a broken text: the model shows as the file has it
		}
		return out;
	}

	private static float[] floats(JsonValue v, int n) {
		if (v == null || !v.isArray() || v.size != n) return null;
		float[] f = new float[n];
		int i = 0;
		for (JsonValue c = v.child; c != null && i < n; c = c.next) {
			float x = c.asFloat();
			if (Float.isNaN(x) || Float.isInfinite(x)) return null;
			f[i++] = x;
		}
		return f;
	}

	@Override
	public String toString() {
		prune();
		if (parts.isEmpty()) return "";
		StringBuilder sb = new StringBuilder("{");
		boolean first = true;
		for (Map.Entry<String, Part> e : parts.entrySet()) {
			if (!first) sb.append(',');
			first = false;
			quote(sb, e.getKey()).append(":{");
			Part p = e.getValue();
			boolean f = true;
			if (p.p != null) f = arr(sb, f, "p", p.p);
			if (p.r != null) f = arr(sb, f, "r", p.r);
			if (p.s != null) f = arr(sb, f, "s", p.s);
			if (p.hide) f = raw(sb, f, "hide", "true");
			if (p.del) f = raw(sb, f, "del", "true");
			if (p.parent != null) {
				if (!f) sb.append(',');
				f = false;
				sb.append("\"parent\":");
				quote(sb, p.parent);
			}
			if (p.name != null && p.name.length() > 0) {
				if (!f) sb.append(',');
				sb.append("\"name\":");
				quote(sb, p.name);
			}
			sb.append('}');
		}
		return sb.append('}').toString();
	}

	private static boolean arr(StringBuilder sb, boolean first, String key, float[] v) {
		if (!first) sb.append(',');
		sb.append('"').append(key).append("\":[");
		for (int i = 0; i < v.length; i++) {
			if (i > 0) sb.append(',');
			sb.append(num(v[i]));
		}
		sb.append(']');
		return false;
	}

	private static boolean raw(StringBuilder sb, boolean first, String key, String v) {
		if (!first) sb.append(',');
		sb.append('"').append(key).append("\":").append(v);
		return false;
	}

	/** Short text of a number (5 decimals are far below what the eye sees on a model). */
	static String num(float v) {
		if (v == (long) v) return String.valueOf((long) v);
		float r = Math.round(v * 100000f) / 100000f;
		if (r == (long) r) return String.valueOf((long) r);
		return String.valueOf(r);
	}

	private static StringBuilder quote(StringBuilder sb, String s) {
		sb.append('"');
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			if (c == '"' || c == '\\') sb.append('\\').append(c);
			else if (c == '\n') sb.append("\\n");
			else if (c == '\r') sb.append("\\r");
			else if (c == '\t') sb.append("\\t");
			else if (c < 0x20) sb.append(' ');
			else sb.append(c);
		}
		return sb.append('"');
	}

	// ------------------------------------------------------------------ the model as the file has it

	/** What the nodes of an instance looked like before any edit (taken once, right after the instance is made). */
	public static final class Snapshot {
		final Array<Node> all = new Array<Node>();
		final ObjectMap<Node, Node> parent = new ObjectMap<Node, Node>();
		final ObjectMap<Node, float[]> trs = new ObjectMap<Node, float[]>();
		final Array<Node> roots = new Array<Node>();
	}

	public static Snapshot snapshot(ModelInstance inst) {
		Snapshot s = new Snapshot();
		s.roots.addAll(inst.nodes);
		for (Node n : inst.nodes) collect(n, null, s);
		return s;
	}

	private static void collect(Node n, Node parent, Snapshot s) {
		s.all.add(n);
		if (parent != null) s.parent.put(n, parent);
		s.trs.put(n, new float[]{n.translation.x, n.translation.y, n.translation.z, n.rotation.x, n.rotation.y, n.rotation.z, n.rotation.w,
				n.scale.x, n.scale.y, n.scale.z});
		for (int i = 0; i < n.getChildCount(); i++) collect(n.getChild(i), n, s);
	}

	/** Puts every node back where the file has it (parent, position, rotation, scale, shown). */
	public static void restore(ModelInstance inst, Snapshot s) {
		for (Node n : s.all) {
			Node want = s.parent.get(n);
			if (n.getParent() != want || (want == null && !inst.nodes.contains(n, true))) place(inst, n, want);
			float[] t = s.trs.get(n);
			n.translation.set(t[0], t[1], t[2]);
			n.rotation.set(t[3], t[4], t[5], t[6]);
			n.scale.set(t[7], t[8], t[9]);
			for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = true;
		}
	}

	private static void place(ModelInstance inst, Node n, Node parent) {
		if (n.getParent() != null) n.detach();
		inst.nodes.removeValue(n, true);
		if (parent == null) inst.nodes.add(n);
		else parent.addChild(n);
	}

	private static boolean below(Node maybeChild, Node ancestor) {
		for (Node c = maybeChild; c != null; c = c.getParent()) if (c == ancestor) return true;
		return false;
	}

	/** Applies the edits to an instance whose nodes are as the file has them ({@link #restore} first when they are not). */
	public void apply(ModelInstance inst) {
		// parents first: positions are given inside the new parent
		for (Map.Entry<String, Part> e : parts.entrySet()) {
			Part p = e.getValue();
			if (p.parent == null) continue;
			Node n = inst.getNode(e.getKey(), true);
			if (n == null) continue;
			Node to = p.parent.length() == 0 ? null : inst.getNode(p.parent, true);
			if (p.parent.length() > 0 && to == null) continue;   // the parent is gone from the file: stay
			if (to != null && below(to, n)) continue;            // would make a loop
			if (n.getParent() == to && (to != null || inst.nodes.contains(n, true))) continue;
			place(inst, n, to);
		}
		for (Map.Entry<String, Part> e : parts.entrySet()) {
			Part p = e.getValue();
			Node n = inst.getNode(e.getKey(), true);
			if (n == null) continue;
			if (p.p != null) n.translation.set(p.p[0], p.p[1], p.p[2]);
			if (p.r != null) n.rotation.set(p.r[0], p.r[1], p.r[2], p.r[3]).nor();
			if (p.s != null) n.scale.set(p.s[0], p.s[1], p.s[2]);
			if (p.hide || p.del) show(n, false);
		}
		inst.calculateTransforms();
	}

	/** Shows / hides a node and everything below it. */
	public static void show(Node n, boolean on) {
		for (int i = 0; i < n.parts.size; i++) n.parts.get(i).enabled = on;
		for (int i = 0; i < n.getChildCount(); i++) show(n.getChild(i), on);
	}

	// ------------------------------------------------------------------ helpers for the editor

	/** Node ids of an instance as a tree walk: each entry is {id, depth}. Nodes without a name are skipped with their children kept. */
	public static ArrayList<String[]> tree(ModelInstance inst) {
		ArrayList<String[]> out = new ArrayList<String[]>();
		if (inst == null) return out;
		for (Node n : inst.nodes) walk(n, 0, out);
		return out;
	}

	private static void walk(Node n, int depth, ArrayList<String[]> out) {
		boolean named = n.id != null && n.id.length() > 0;
		if (named) out.add(new String[]{n.id, String.valueOf(depth)});
		for (int i = 0; i < n.getChildCount(); i++) walk(n.getChild(i), named ? depth + 1 : depth, out);
	}

	/**
	 * Position, rotation and scale a node needs inside {@code newParent} (null = top of the model) to stay exactly where it
	 * is now. Returns {px,py,pz, qx,qy,qz,qw, sx,sy,sz}.
	 */
	public static float[] keepPlace(Node n, Node newParent) {
		Matrix4 m = new Matrix4();
		if (newParent != null) m.set(newParent.globalTransform).inv();
		m.mul(n.globalTransform);
		Vector3 t = new Vector3(), s = new Vector3();
		Quaternion q = new Quaternion();
		m.getTranslation(t);
		m.getRotation(q, true);
		m.getScale(s);
		return new float[]{t.x, t.y, t.z, q.x, q.y, q.z, q.w, s.x, s.y, s.z};
	}
}
