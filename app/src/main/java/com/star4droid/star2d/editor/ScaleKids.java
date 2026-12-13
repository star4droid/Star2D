package com.star4droid.star2d.editor;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.items.EditorItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Scales 2D elements together, keeping where each sits:
 * - in a group's space (the group is resized: what is inside grows or shrinks with it), or
 * - around a point of the world (several selected elements scaled at once).
 * Take the start with {@link #ofGroup} / {@link #around} before the change, then call {@link #apply} with the factors.
 */
public final class ScaleKids {
    private static final String[] SIZE = {"width", "height", "radius", "Collider Width", "Collider Height", "Collider Radius"};

    private final Actor frame;
    private final float cx, cy;
    private final ArrayList<Actor> kids = new ArrayList<>();
    /** per element: center x, y (in the frame or the world), turned a quarter against the frame (sizes swap), then the SIZE values (NaN = none) */
    private final ArrayList<float[]> start = new ArrayList<>();

    private ScaleKids(Actor frame, float cx, float cy) {
        this.frame = frame;
        this.cx = cx;
        this.cy = cy;
    }

    private static float f(PropertySet<String, Object> ps, String k) {
        if (!ps.containsKey(k)) return Float.NaN;
        try { return Float.parseFloat(String.valueOf(ps.get(k))); } catch (Exception e) { return Float.NaN; }
    }

    private void add(Actor a, float frameRotation) {
        PropertySet<String, Object> ps = Hierarchy.props(a);
        if (ps == null || !(a instanceof EditorItem)) return;
        Vector2 c = new Vector2(a.getX() + a.getWidth() * 0.5f, a.getY() + a.getHeight() * 0.5f);
        if (frame != null) frame.stageToLocalCoordinates(c);
        float rel = f(ps, "rotation");
        if (Float.isNaN(rel)) rel = 0;
        rel -= frameRotation;
        float s = Math.abs((float) Math.sin(Math.toRadians(rel)));
        float[] v = new float[3 + SIZE.length];
        v[0] = c.x;
        v[1] = c.y;
        v[2] = s > 0.7071f ? 1 : 0;
        for (int i = 0; i < SIZE.length; i++) v[3 + i] = f(ps, SIZE[i]);
        kids.add(a);
        start.add(v);
    }

    /** What is inside the group (all levels), in the group's own space. */
    public static ScaleKids ofGroup(LibgdxEditor ed, Actor group) {
        ScaleKids s = new ScaleKids(group, 0, 0);
        PropertySet<String, Object> gp = Hierarchy.props(group);
        float gr = gp == null ? 0 : f(gp, "rotation");
        if (Float.isNaN(gr)) gr = 0;
        for (Actor a : Hierarchy.descendantsOf(ed, group.getName())) {
            if (a instanceof com.star4droid.star2d.editor.items.Editor3DItem) continue;
            s.add(a, gr);
        }
        return s;
    }

    /** These elements, around the middle of their bounds (world axes). */
    public static ScaleKids around(List<Actor> list) {
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (Actor a : list) {
            minX = Math.min(minX, a.getX());
            minY = Math.min(minY, a.getY());
            maxX = Math.max(maxX, a.getX() + a.getWidth());
            maxY = Math.max(maxY, a.getY() + a.getHeight());
        }
        ScaleKids s = new ScaleKids(null, list.isEmpty() ? 0 : (minX + maxX) * 0.5f, list.isEmpty() ? 0 : (minY + maxY) * 0.5f);
        for (Actor a : list) s.add(a, 0);
        return s;
    }

    public boolean isEmpty() {
        return kids.isEmpty();
    }

    public List<Actor> elements() {
        return kids;
    }

    /** Factors from the start (1 = start size). The group must already have its new size (its space is read now). */
    public void apply(float sx, float sy) {
        sx = Math.max(0.01f, sx);
        sy = Math.max(0.01f, sy);
        Vector2 p = new Vector2();
        for (int i = 0; i < kids.size(); i++) {
            Actor a = kids.get(i);
            PropertySet<String, Object> ps = Hierarchy.props(a);
            if (ps == null) continue;
            float[] v = start.get(i);
            boolean swap = v[2] > 0.5f;
            float kx = swap ? sy : sx, ky = swap ? sx : sy;
            // sizes first: the element's width / height decide where its corner goes
            for (int k = 0; k < SIZE.length; k++) {
                float old = v[3 + k];
                if (Float.isNaN(old)) continue;
                String key = SIZE[k];
                float val = key.endsWith("idth") ? old * kx : key.endsWith("eight") ? old * ky : old * (kx + ky) * 0.5f;
                ps.put(key, Math.max(0.5f, val));
            }
            ((EditorItem) a).update();
            if (frame != null) {
                p.set(v[0] * sx, v[1] * sy);
                frame.localToStageCoordinates(p);
            } else {
                p.set(cx + (v[0] - cx) * sx, cy + (v[1] - cy) * sy);
            }
            ps.put("x", p.x - a.getWidth() * 0.5f);
            ps.put("y", p.y - a.getHeight() * 0.5f);
            ((EditorItem) a).update();
        }
    }
}
