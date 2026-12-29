package com.star4droid.star2d.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.TestApp;
import com.star4droid.star2d.editor.items.EditorItem;
import com.star4droid.star2d.editor.ui.ControlLayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bridge from the Android UI thread to the LibGDX editor (GL thread).
 * UI code never touches actors directly: it posts work with {@link #gl} and gets
 * plain-data snapshots back on the UI thread with {@link #query}.
 */
public final class Bridge {
    private Bridge() {}

    public interface Work<T> { T run() throws Exception; }
    public interface Result<T> { void on(T value); }

    public static TestApp app() { return TestApp.getCurrentApp(); }

    public static LibgdxEditor editor() {
        TestApp a = app();
        return a == null ? null : a.getEditor();
    }

    public static ControlLayer controls() {
        TestApp a = app();
        return a == null ? null : a.getControlLayer();
    }

    public static boolean ready() {
        return Gdx.app != null && app() != null && editor() != null && controls() != null;
    }

    /** The project was closed (or is closing): work posted for its editor has nothing left to act on. */
    private static boolean closed() {
        return app() == null || editor() == null;
    }

    /** Run on the GL thread; errors are reported as a toast instead of crashing. Errors of work that ran after the project closed are dropped. */
    public static void gl(Runnable r) {
        if (Gdx.app == null) return;
        Gdx.app.postRunnable(() -> {
            try {
                if (app() != null) app().wake();
                r.run();
            } catch (Throwable t) {
                if (closed()) return;
                report(t);
            }
        });
    }

    /** Compute on the GL thread, deliver the result on the UI thread. */
    public static <T> void query(Work<T> work, Result<T> result) {
        if (Gdx.app == null) return;
        Gdx.app.postRunnable(() -> {
            T v;
            try {
                v = work.run();
            } catch (Throwable t) {
                if (!closed()) report(t);
                return;
            }
            final T value = v;
            Ui.ui(() -> result.on(value));
        });
    }

    private static void report(Throwable t) {
        try {
            com.star4droid.star2d.logs.Logs.editor("native_ui_errors", android.util.Log.getStackTraceString(t) + "\n----\n");
        } catch (Throwable ignored) {}
        if (com.star4droid.star2d.evo.star2dApp.getContext() != null)
            Ui.toast(com.star4droid.star2d.evo.star2dApp.getContext(), "Error: " + t);
    }

    // ---------------------------------------------------------------- snapshots (call on GL thread)

    /** Plain copy of a property set (all values as strings). */
    public static LinkedHashMap<String, String> snapshot(PropertySet<String, Object> ps) {
        LinkedHashMap<String, String> m = new LinkedHashMap<>();
        if (ps == null) return m;
        for (Map.Entry<String, Object> e : ps.entrySet())
            m.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
        return m;
    }

    /** One row of the elements list. */
    public static class ItemInfo {
        public String name, type, parent, image;
        /** Prefab instance marks: pid of this element within its prefab ("" = not part of one), prefab path on the instance root. */
        public String pid = "", prefab = "";
        public boolean visible, locked, selected, isLight;
        /** Select mode is on (the rows show a round check), and whether this element is picked. */
        public boolean pickMode, picked;
        public int depth;
        /** direct children, and whether a parent above is hidden / locked (then this one is too, visually) */
        public int children;
        public boolean ancHidden, ancLocked;
        public String scene = "";
        /**
         * Rows of a model's parts (its nodes): {@code part} is the node id (null on a normal element), {@code owner} the
         * model element and {@code label} the name shown. {@code name} is then owner + PART + id (unique in the list).
         */
        public String part, owner, label;
        /** A model element: how many parts it has at its top, and whether any part was edited. */
        public int parts;
        public boolean partsEdited;
    }

    /** Separates the model element's name from the part id in {@link ItemInfo#name} of a part row. */
    public static final String PART = "\u0001";

    /** Asked by {@link #items}: is this row open in the elements list? (parts of a closed model are not listed) */
    public interface OpenRows { boolean isOpen(String scene, String rowName); }
    public static OpenRows openRows;

    /** Elements in display order (roots then their children), on the GL thread. */
    public static ArrayList<ItemInfo> items() {
        ArrayList<ItemInfo> out = new ArrayList<>();
        LibgdxEditor ed = editor();
        if (ed == null) return out;
        Actor sel = ed.getSelectedActor();
        HashMap<String, PropertySet<String, Object>> byName = new HashMap<>();
        ArrayList<PropertySet<String, Object>> order = new ArrayList<>();
        HashMap<String, String> types = new HashMap<>();
        for (Actor a : ed.getActors()) {
            if (!(a instanceof EditorItem)) continue;
            PropertySet<String, Object> ps = PropertySet.getPropertySet(a);
            if (ps == null || !ps.containsKey("name")) continue;
            byName.put(ps.getString("name"), ps);
            order.add(ps);
            String t;
            try { t = ((EditorItem) a).getTypeName(); } catch (Throwable e) { t = a.getClass().getSimpleName(); }
            types.put(ps.getString("name"), t);
        }
        // sort by z like the editor does
        java.util.Collections.sort(order, (x, y) -> Float.compare(num(x.getString("z")), num(y.getString("z"))));
        for (PropertySet<String, Object> ps : order) {
            if (!ps.getString("parent").equals("") && byName.containsKey(ps.getString("parent"))) continue;
            addTree(ps, 0, order, types, sel, out, new java.util.HashSet<>(), false, false, ed.getScene());
        }
        return out;
    }

    private static void addTree(PropertySet<String, Object> ps, int depth, ArrayList<PropertySet<String, Object>> all,
                                HashMap<String, String> types, Actor sel, ArrayList<ItemInfo> out, java.util.HashSet<String> seen,
                                boolean ancHidden, boolean ancLocked, String scene) {
        String name = ps.getString("name");
        if (!seen.add(name)) return;
        ItemInfo i = new ItemInfo();
        i.name = name;
        i.type = types.get(name);
        i.parent = ps.getString("parent");
        i.image = ps.containsKey("image") ? ps.getString("image") : "";
        i.pid = ps.containsKey("pid") ? ps.getString("pid") : "";
        i.prefab = ps.containsKey("prefab") ? ps.getString("prefab") : "";
        i.visible = !"false".equals(ps.getString("Visible"));
        i.locked = "true".equals(ps.getString("lock"));
        i.selected = sel != null && name.equals(sel.getName());
        try {
            LibgdxEditor ed = editor();
            i.pickMode = ed != null && ed.isMultiMode();
            i.picked = i.pickMode && ed.isInMulti(name);
        } catch (Throwable ignored) {}
        i.isLight = i.type != null && i.type.toLowerCase().contains("light");
        i.depth = depth;
        i.ancHidden = ancHidden;
        i.ancLocked = ancLocked;
        i.scene = scene == null ? "" : scene;
        out.add(i);
        try { addParts(i, ps, out); } catch (Throwable ignored) {}
        for (PropertySet<String, Object> c : all)
            if (name.equals(c.getString("parent")) && !name.equals(c.getString("name"))) i.children++;
        for (PropertySet<String, Object> c : all)
            if (name.equals(c.getString("parent"))) addTree(c, depth + 1, all, types, sel, out, seen, ancHidden || !i.visible, ancLocked || i.locked, scene);
    }

    /** A model element: counts its parts and, while its row is open, lists them below it (deleted parts are left out). */
    private static void addParts(ItemInfo owner, PropertySet<String, Object> ps, ArrayList<ItemInfo> out) {
        if (!"OBJ3D".equals(ps.getString("TYPE")) || !"MODEL".equalsIgnoreCase(ps.getString("Mesh"))) return;
        Actor a = actor(owner.name);
        if (!(a instanceof com.star4droid.star2d.editor.items.Editor3DItem)) return;
        com.star4droid.star2d.editor.items.Editor3DItem it = (com.star4droid.star2d.editor.items.Editor3DItem) a;
        if (it.obj == null || it.obj.instance == null) return;
        com.star4droid.template.d3.ModelParts mp = com.star4droid.template.d3.ModelParts.parse(ps.getString(com.star4droid.star2d.editor.three.PartActions.KEY));
        owner.partsEdited = !mp.isEmpty();
        int top = 0;
        for (com.badlogic.gdx.graphics.g3d.model.Node n : it.obj.instance.nodes) top += countParts(n, mp);
        // a model that is a single node shows no parts (there is nothing to pick apart)
        if (top == 1 && it.obj.instance.nodes.size == 1 && it.obj.instance.nodes.get(0).getChildCount() == 0) top = 0;
        owner.parts = top;
        owner.children += top;
        if (top == 0 || openRows == null || !openRows.isOpen(owner.scene, owner.name)) return;
        String sel = com.star4droid.star2d.editor.three.PartActions.selectedPart(it);
        if (sel != null) owner.selected = false;
        for (com.badlogic.gdx.graphics.g3d.model.Node n : it.obj.instance.nodes) partRows(owner, owner.name, n, owner.depth + 1, mp, sel, out, !owner.visible || owner.ancHidden);
    }

    private static boolean deleted(com.badlogic.gdx.graphics.g3d.model.Node n, com.star4droid.template.d3.ModelParts mp) {
        com.star4droid.template.d3.ModelParts.Part p = n.id == null ? null : mp.get(n.id);
        return p != null && p.del;
    }

    private static boolean named(com.badlogic.gdx.graphics.g3d.model.Node n) {
        return n.id != null && !n.id.isEmpty();
    }

    /** Rows this node adds at the level it is listed on: itself, or (a node without a name) its children. */
    private static int countParts(com.badlogic.gdx.graphics.g3d.model.Node n, com.star4droid.template.d3.ModelParts mp) {
        if (deleted(n, mp)) return 0;
        if (named(n)) return 1;
        int c = 0;
        for (int k = 0; k < n.getChildCount(); k++) c += countParts(n.getChild(k), mp);
        return c;
    }

    private static void partRows(ItemInfo owner, String parentRow, com.badlogic.gdx.graphics.g3d.model.Node n, int depth,
                                 com.star4droid.template.d3.ModelParts mp, String sel, ArrayList<ItemInfo> out, boolean ancHidden) {
        if (deleted(n, mp)) return;
        if (!named(n)) {
            for (int k = 0; k < n.getChildCount(); k++) partRows(owner, parentRow, n.getChild(k), depth, mp, sel, out, ancHidden);
            return;
        }
        com.star4droid.template.d3.ModelParts.Part e = mp.get(n.id);
        ItemInfo i = new ItemInfo();
        i.part = n.id;
        i.owner = owner.name;
        i.label = mp.label(n.id);
        i.name = owner.name + PART + n.id;
        i.type = "Part";
        i.parent = parentRow;
        i.image = "";
        i.visible = e == null || !e.hide;
        i.ancHidden = ancHidden;
        i.selected = n.id.equals(sel);
        i.depth = depth;
        i.scene = owner.scene;
        i.partsEdited = e != null;
        for (int k = 0; k < n.getChildCount(); k++) i.children += countParts(n.getChild(k), mp);
        out.add(i);
        // children are listed only below an open row (a rig has hundreds of bones)
        if (i.children == 0 || openRows == null || !openRows.isOpen(i.scene, i.name)) return;
        for (int k = 0; k < n.getChildCount(); k++) partRows(owner, i.name, n.getChild(k), depth + 1, mp, sel, out, ancHidden || !i.visible);
    }

    public static float num(String s) {
        try { return Float.parseFloat(s); } catch (Exception e) { return 0; }
    }

    /** Find an editor item by name (GL thread). */
    public static Actor actor(String name) {
        LibgdxEditor ed = editor();
        if (ed == null) return null;
        for (Actor a : ed.getActors())
            if (a instanceof EditorItem && name.equals(a.getName())) return a;
        return null;
    }

    // ---------------------------------------------------------------- tutorial snapshots (GL thread)

    /** One element with all its properties and its rectangle on the GL view (pixels, y down). */
    public static class ElemState {
        public String name, type;
        public LinkedHashMap<String, String> props;
        public float l, t, r, b;
        public boolean selected;
    }

    public static ArrayList<ElemState> elements() {
        ArrayList<ElemState> out = new ArrayList<>();
        LibgdxEditor ed = editor();
        if (ed == null) return out;
        Actor sel = ed.getSelectedActor();
        for (Actor a : ed.getActors()) {
            if (!(a instanceof EditorItem)) continue;
            PropertySet<String, Object> ps = PropertySet.getPropertySet(a);
            if (ps == null || !ps.containsKey("name")) continue;
            ElemState e = new ElemState();
            e.name = ps.getString("name");
            try { e.type = ((EditorItem) a).getTypeName(); } catch (Throwable t) { e.type = a.getClass().getSimpleName(); }
            e.props = snapshot(ps);
            e.selected = a == sel;
            try {
                com.badlogic.gdx.math.Vector2 p0 = a.localToStageCoordinates(new com.badlogic.gdx.math.Vector2(0, 0));
                com.badlogic.gdx.math.Vector2 p1 = a.localToStageCoordinates(new com.badlogic.gdx.math.Vector2(a.getWidth(), a.getHeight()));
                ed.stageToScreenCoordinates(p0);
                ed.stageToScreenCoordinates(p1);
                e.l = Math.min(p0.x, p1.x);
                e.r = Math.max(p0.x, p1.x);
                e.t = Math.min(p0.y, p1.y);
                e.b = Math.max(p0.y, p1.y);
            } catch (Throwable ignored) {}
            out.add(e);
        }
        return out;
    }
}
