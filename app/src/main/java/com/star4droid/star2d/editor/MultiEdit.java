package com.star4droid.star2d.editor;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.items.Editor3DItem;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A property change made in the Properties panel while several elements are selected (select mode):
 * it is made on each selected element that has the property, as one undo step. GL thread.
 *
 * - Place, turn and size properties only go to elements of the same kind as the main one (2D or 3D: pixels and
 *   meters don't mix).
 * - A new parent is given to the picked elements whose own parent is not picked too (a picked child stays inside its
 *   picked parent); the element itself or one of its children can't become its parent: those are skipped.
 * - The name is never changed for several elements.
 */
public final class MultiEdit {
    private MultiEdit() {}

    public interface Work { String run() throws Exception; }

    /** Place / turn / size keys: same kind (2D or 3D) as the main element only. */
    private static final HashSet<String> POSE = new HashSet<>(java.util.Arrays.asList(
            "x", "y", "z", "rotation", "width", "height", "radius", "Collider Width", "Collider Height", "Collider Radius",
            "Rotation X", "Rotation Y", "Rotation Z", "Scale X", "Scale Y", "Scale Z", "Pivot", "Pivot X", "Pivot Y", "Pivot Z"));

    /** Never written to several elements at once. */
    private static final HashSet<String> SINGLE = new HashSet<>(java.util.Arrays.asList("name", "TYPE", "type", "pid", "prefab"));

    public static boolean is3D(Actor a) {
        return a instanceof Editor3DItem;
    }

    /** The selected elements a change of {@code field} goes to (the main one first). */
    public static List<Actor> targets(LibgdxEditor ed, String field) {
        ArrayList<Actor> out = new ArrayList<>();
        Actor main = ed.getSelectedActor();
        if (!ed.isMulti() || main == null) {
            if (main != null) out.add(main);
            return out;
        }
        if (field != null && SINGLE.contains(field)) {
            out.add(main);
            return out;
        }
        List<Actor> sel = ed.getMultiSelection();
        HashSet<String> picked = new HashSet<>();
        for (Actor a : sel) picked.add(a.getName());
        boolean main3D = is3D(main);
        ArrayList<Actor> ordered = new ArrayList<>();
        ordered.add(main);
        for (Actor a : sel) if (a != main) ordered.add(a);
        for (Actor a : ordered) {
            PropertySet<String, Object> ps = Hierarchy.props(a);
            if (ps == null) continue;
            if (field != null && !ps.containsKey(field)) continue;
            if (field != null && POSE.contains(field) && is3D(a) != main3D) continue;
            if ("parent".equals(field) && hasPickedAncestor(ed, ps, picked)) continue;
            out.add(a);
        }
        return out;
    }

    private static boolean hasPickedAncestor(LibgdxEditor ed, PropertySet<String, Object> ps, HashSet<String> picked) {
        String p = Hierarchy.parentOf(ps);
        int guard = 0;
        while (!p.isEmpty() && guard++ < 200) {
            if (picked.contains(p)) return true;
            Actor a = ed.findActor(p);
            PropertySet<String, Object> pp = a == null ? null : Hierarchy.props(a);
            if (pp == null) return false;
            p = Hierarchy.parentOf(pp);
        }
        return false;
    }

    /** Runs the change for every target (each is the selected element while its turn runs); returns the first error, or null. */
    public static String call(LibgdxEditor ed, String field, Work work) {
        if (!ed.isMulti()) {
            try { return work.run(); } catch (Exception e) { return String.valueOf(e.getMessage()); }
        }
        Actor main = ed.getSelectedActor();
        List<Actor> list = targets(ed, field);
        int mark = ed.undoMark();
        String err = null;
        int done = 0;
        try {
            for (Actor a : list) {
                ed.setSelectedQuiet(a);
                try {
                    String e = work.run();
                    if (e == null) done++;
                    else if (err == null) err = e;
                } catch (Exception e) {
                    if (err == null) err = String.valueOf(e.getMessage());
                }
            }
        } finally {
            ed.setSelectedQuiet(main);
            ed.joinUndo(mark, field == null ? "properties" : field);
        }
        // a parent refused for some (itself, or one of its children) while others moved: not an error
        return done > 0 && "parent".equals(field) ? null : err;
    }

    public static void run(LibgdxEditor ed, String field, Runnable work) {
        call(ed, field, () -> { work.run(); return null; });
    }

    /**
     * The values the panel shows for several elements: each property of the main element, with the value when every
     * target that has it agrees, else empty. Booleans keep the main element's value (a switch can't be empty).
     */
    public static LinkedHashMap<String, String> sharedValues(LibgdxEditor ed, LinkedHashMap<String, String> mainValues, Map<String, String> typeOf) {
        if (!ed.isMulti()) return mainValues;
        LinkedHashMap<String, String> out = new LinkedHashMap<>(mainValues);
        for (Map.Entry<String, String> e : mainValues.entrySet()) {
            String k = e.getKey();
            if (SINGLE.contains(k) || "boolean".equals(typeOf.get(k))) continue;
            String v = e.getValue();
            for (Actor a : targets(ed, k)) {
                PropertySet<String, Object> ps = Hierarchy.props(a);
                if (ps == null) continue;
                String o = String.valueOf(ps.get(k));
                if (!o.equals(v) && !sameNumber(o, v)) {
                    out.put(k, "");
                    break;
                }
            }
        }
        return out;
    }

    private static boolean sameNumber(String a, String b) {
        try { return Float.parseFloat(a) == Float.parseFloat(b); } catch (Exception e) { return false; }
    }

    /** Whether all the selected elements use the same events (the same Script, or the same element). */
    public static boolean sameScript(LibgdxEditor ed) {
        String first = null;
        for (Actor a : ed.getMultiSelection()) {
            PropertySet<String, Object> ps = Hierarchy.props(a);
            if (ps == null) continue;
            String s = ps.getString(ps.containsKey("Script") ? "Script" : "name");
            if (s.isEmpty()) s = ps.getString("name");
            if (!s.contains("/")) s = ed.getScene() + "/" + s;
            if (first == null) first = s;
            else if (!first.equals(s)) return false;
        }
        return true;
    }
}
