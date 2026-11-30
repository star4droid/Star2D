package com.star4droid.star2d.editor.three;

import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.Hierarchy;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.TestApp;
import com.star4droid.star2d.editor.items.Editor3DItem;
import com.star4droid.star2d.editor.utils.EditorAction;
import com.star4droid.template.d3.ModelParts;

import java.util.ArrayList;

/**
 * The parts (nodes) of an imported model as the editor edits them: every change is written to the element's property
 * "Model Parts" (one undo step) and applied to the model right away; the model file itself is never touched.
 * Everything here runs on the GL thread. Methods that can fail return an error text, or null when they worked.
 */
public final class PartActions {
	private PartActions() {}

	public static final String KEY = "Model Parts";

	private static LibgdxEditor editor() {
		TestApp a = TestApp.getCurrentApp();
		return a == null ? null : a.getEditor();
	}

	/** The model element with this name, or null (not a 3D element, not a model, model not loaded). */
	public static Editor3DItem model(String owner) {
		LibgdxEditor ed = editor();
		if (ed == null || owner == null) return null;
		Actor a = ed.findActor(owner);
		if (!(a instanceof Editor3DItem)) return null;
		Editor3DItem it = (Editor3DItem) a;
		return isModel(it) ? it : null;
	}

	public static boolean isModel(Editor3DItem it) {
		return it != null && it.obj != null && it.obj.instance != null && it.getPropertySet() != null
				&& "MODEL".equalsIgnoreCase(it.getPropertySet().getString("Mesh"));
	}

	public static ModelParts edits(Editor3DItem it) {
		return ModelParts.parse(it.getPropertySet().getString(KEY));
	}

	public static Node node(Editor3DItem it, String part) {
		return it == null || it.obj == null || it.obj.instance == null || part == null ? null : it.obj.instance.getNode(part, true);
	}

	/** Writes the edits, shows them and records one undo step. */
	public static void commit(Editor3DItem it, ModelParts mp, String message) {
		LibgdxEditor ed = editor();
		PropertySet<String, Object> ps = it.getPropertySet();
		String old = ps.getString(KEY);
		String now = text(mp);
		if (now.equals(old)) return;
		ps.put(KEY, now);
		it.update();
		pushed(ed, it.getName(), message, now, old);
	}

	static String text(ModelParts mp) {
		return mp.toString();
	}

	static void pushed(LibgdxEditor ed, String name, String message, String now, String old) {
		try {
			EditorAction a = EditorAction.propertyChangedRaw(ed, name, message, KEY, now, old);
			if (a != null) a.updateEditorProperties().updateItemProperties();
		} catch (Throwable ignored) {
		}
		ed.getSaveState();
		ed.afterEdit3D();
		changed();
	}

	private static void changed() {
		try {
			if (TestApp.nativeHooks != null) TestApp.nativeHooks.onEditorChanged();
		} catch (Throwable ignored) {
		}
	}

	// ------------------------------------------------------------------ selection

	public static void select(String owner, String part) {
		LibgdxEditor ed = editor();
		Editor3DItem it = model(owner);
		if (ed == null || it == null || ed.get3D() == null) return;
		ed.selectActor(it);
		ed.get3D().selectPart(it, part);
		changed();
	}

	/** A whole element was chosen: no part stays selected. */
	public static void clear() {
		LibgdxEditor ed = editor();
		if (ed != null && ed.get3D() != null) ed.get3D().clearPart();
	}

	public static String selectedPart(Editor3DItem it) {
		LibgdxEditor ed = editor();
		if (ed == null || ed.get3D() == null) return null;
		return ed.get3D().partOf(it);
	}

	// ------------------------------------------------------------------ edits

	public static void toggleHide(String owner, String part) {
		Editor3DItem it = model(owner);
		if (it == null) return;
		ModelParts mp = edits(it);
		ModelParts.Part p = mp.edit(part);
		p.hide = !p.hide;
		commit(it, mp, "part visible");
	}

	public static void delete(String owner, String part) {
		Editor3DItem it = model(owner);
		if (it == null) return;
		ModelParts mp = edits(it);
		mp.edit(part).del = true;
		LibgdxEditor ed = editor();
		if (ed.get3D() != null && part.equals(ed.get3D().partOf(it))) ed.get3D().clearPart();
		commit(it, mp, "delete part");
	}

	/** The part goes back to what the file has (place, parent, shown, name). */
	public static void reset(String owner, String part) {
		Editor3DItem it = model(owner);
		if (it == null) return;
		ModelParts mp = edits(it);
		mp.parts.remove(part);
		commit(it, mp, "reset part");
	}

	/** Every part goes back to what the file has, deleted ones included. */
	public static void resetAll(String owner) {
		Editor3DItem it = model(owner);
		if (it == null) return;
		LibgdxEditor ed = editor();
		if (ed.get3D() != null) ed.get3D().clearPart();
		commit(it, new ModelParts(), "reset parts");
	}

	public static String rename(String owner, String part, String name) {
		Editor3DItem it = model(owner);
		if (it == null) return "No model";
		name = name == null ? "" : name.trim();
		if (name.indexOf('"') >= 0 || name.indexOf('\\') >= 0) return "A name can't contain \" or \\";
		ModelParts mp = edits(it);
		if (!name.isEmpty() && !name.equals(part)) {
			String other = mp.idOf(name);
			if ((other != null && !other.equals(part)) || it.obj.instance.getNode(name, true) != null) return "Another part already has this name";
		}
		mp.edit(part).name = name.isEmpty() || name.equals(part) ? null : name;
		commit(it, mp, "rename part");
		return null;
	}

	/** Parts this one may be moved under: every part that is not itself and not below it. Entries are {id, label}. */
	public static ArrayList<String[]> parentChoices(String owner, String part) {
		ArrayList<String[]> out = new ArrayList<>();
		Editor3DItem it = model(owner);
		Node self = node(it, part);
		if (self == null) return out;
		ModelParts mp = edits(it);
		for (String[] row : ModelParts.tree(it.obj.instance)) {
			Node n = it.obj.instance.getNode(row[0], true);
			boolean below = false;
			for (Node c = n; c != null; c = c.getParent()) if (c == self) { below = true; break; }
			ModelParts.Part e = mp.get(row[0]);
			if (below || (e != null && e.del)) continue;
			out.add(new String[]{row[0], mp.label(row[0])});
		}
		return out;
	}

	/** Moves a part under another part ("" = top of the model). It stays where it is on screen. */
	public static String setParent(String owner, String part, String newParent) {
		Editor3DItem it = model(owner);
		Node n = node(it, part);
		if (n == null) return "No such part";
		Node to = newParent == null || newParent.isEmpty() ? null : node(it, newParent);
		if (newParent != null && !newParent.isEmpty() && to == null) return "No such part";
		for (Node c = to; c != null; c = c.getParent()) if (c == n) return "A part can't go inside itself";
		if (n.getParent() == to) return null;
		float[] k;
		try {
			it.obj.instance.calculateTransforms();
			k = ModelParts.keepPlace(n, to);
		} catch (Throwable t) {
			return "This part can't be moved there (a size of 0)";
		}
		ModelParts mp = edits(it);
		ModelParts.Part p = mp.edit(part);
		p.parent = to == null ? "" : to.id;
		p.p = new float[]{k[0], k[1], k[2]};
		p.r = new float[]{k[3], k[4], k[5], k[6]};
		p.s = new float[]{k[7], k[8], k[9]};
		commit(it, mp, "move part");
		return null;
	}

	/**
	 * Makes the part an element of its own (same model file, only this node), exactly where the part is now and as a
	 * child of the model; the part is removed from the model. Returns the new element's name, or "!" + an error.
	 */
	public static String extract(String owner, String part) {
		LibgdxEditor ed = editor();
		Editor3DItem it = model(owner);
		Node n = node(it, part);
		if (ed == null || n == null) return "!No such part";
		try {
			it.obj.instance.calculateTransforms();
			Matrix4 m = new Matrix4(it.obj.instance.transform).mul(n.globalTransform);
			Vector3 t = new Vector3(), s = new Vector3();
			Quaternion q = new Quaternion();
			m.getTranslation(t);
			m.getRotation(q, true);
			m.getScale(s);
			PropertySet<String, Object> src = it.getPropertySet();
			PropertySet<String, Object> ps = new PropertySet<>();
			ps.putAll(src);
			String base = part.replaceAll("[^A-Za-z0-9_]", "_");
			if (base.isEmpty() || !Character.isLetter(base.charAt(0))) base = "Part" + base;
			String name = base;
			int k = 1;
			while (ed.findActor(name) != null) name = base + (++k);
			ps.put("name", name);
			ps.put("parent", it.getName());
			ps.put("Parent Node", "");
			ps.put("Model Node", n.id);
			ps.put(KEY, "");
			ps.put("Script", "");
			ps.put("pid", "");
			ps.put("pbase", "");
			ps.put("prefab", "");
			ps.put("lock", "false");
			ps.put("x", String.valueOf(t.x));
			ps.put("y", String.valueOf(t.y));
			ps.put("z", String.valueOf(t.z));
			ps.put("Rotation X", String.valueOf(q.getPitch()));
			ps.put("Rotation Y", String.valueOf(q.getYaw()));
			ps.put("Rotation Z", String.valueOf(q.getRoll()));
			ps.put("Scale X", String.valueOf(s.x));
			ps.put("Scale Y", String.valueOf(s.y));
			ps.put("Scale Z", String.valueOf(s.z));
			ps.put("Anchor X", "0");
			ps.put("Anchor Y", "0");
			ps.put("Anchor Z", "0");
			ps.put("Animation", "");
			if (ps.containsKey("behaviors")) ps.put("behaviors", "");
			if (ps.containsKey("scriptVars")) ps.put("scriptVars", "");
			if (ps.containsKey("Body")) ps.put("Body", "NONE");
			Editor3DItem made = new Editor3DItem(ed, "OBJ3D");
			made.setName(name);
			made.setProperties(ps);
			made.update();
			ArrayList<EditorAction> subs = new ArrayList<>();
			subs.add(EditorAction.itemAddedQuiet(ed, made));
			ModelParts mp = edits(it);
			mp.edit(part).del = true;
			String old = src.getString(KEY), now = text(mp);
			src.put(KEY, now);
			it.update();
			EditorAction change = EditorAction.propertyChangedQuiet(ed, it.getName(), "detach part", KEY, now, old);
			if (change != null) subs.add(change.updateItemProperties());
			Hierarchy.relink(ed);
			ed.pushUndoEvent(EditorAction.batch(ed, "detach part " + part, subs));
			ed.get3D().clearPart();
			ed.selectActor(made);
			ed.getSaveState();
			ed.afterEdit3D();
			Hierarchy.refreshLists(ed);
			changed();
			return name;
		} catch (Throwable t) {
			return "!" + t;
		}
	}

	/** 3D elements that may hang on a part of this model: not the model itself, not something it is inside of. */
	public static ArrayList<String> attachChoices(String owner) {
		ArrayList<String> out = new ArrayList<>();
		LibgdxEditor ed = editor();
		if (ed == null) return out;
		for (Actor a : ed.getActors()) {
			if (!(a instanceof Editor3DItem) || a.getName() == null || a.getName().equals(owner)) continue;
			if (!"OBJ3D".equals(((Editor3DItem) a).kind)) continue;
			if (Hierarchy.isSelfOrDescendant(ed, owner, a.getName())) continue;
			out.add(a.getName());
		}
		return out;
	}

	/** Makes {@code child} follow one part of the model (a sword in a hand). It keeps its place on screen. */
	public static String attach(String owner, String part, String child) {
		LibgdxEditor ed = editor();
		Editor3DItem it = model(owner);
		if (ed == null || it == null || node(it, part) == null) return "No such part";
		Actor c = ed.findActor(child);
		if (!(c instanceof Editor3DItem)) return "No element named '" + child + "'";
		PropertySet<String, Object> ps = ((Editor3DItem) c).getPropertySet();
		String err = Hierarchy.checkParent(ed, child, owner);
		if (err != null) return err;
		String oldParent = ps.getString("parent"), oldNode = ps.getString("Parent Node");
		ps.put("parent", owner);
		ps.put("Parent Node", part);
		Hierarchy.relink(ed);
		ArrayList<EditorAction> subs = new ArrayList<>();
		EditorAction a1 = EditorAction.propertyChangedQuiet(ed, child, "attach to part", "parent", owner, oldParent);
		EditorAction a2 = EditorAction.propertyChangedQuiet(ed, child, "attach to part", "Parent Node", part, oldNode);
		if (a1 != null) subs.add(a1.updateEditorProperties());
		if (a2 != null) subs.add(a2.updateEditorProperties().updateItemProperties());
		if (!subs.isEmpty()) ed.pushUndoEvent(EditorAction.batch(ed, "attach " + child + " to " + part, subs));
		ed.getSaveState();
		ed.afterEdit3D();
		Hierarchy.refreshLists(ed);
		changed();
		return null;
	}
}
