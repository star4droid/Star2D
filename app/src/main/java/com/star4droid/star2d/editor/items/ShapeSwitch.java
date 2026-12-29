package com.star4droid.star2d.editor.items;

import com.star4droid.star2d.Helpers.PropertySet;

/**
 * Box, circle and custom elements can be turned into each other (property Shape). The element keeps its place and size: a circle
 * of radius 40 becomes a box of 80 x 80 with a collider of the same size, and back.
 */
public final class ShapeSwitch {
    private ShapeSwitch() {}

    /** The element type of a shape name, or {@code type} itself for elements that are not one of the three. */
    public static String typeOf(String type, String shape) {
        if (!"BOX".equals(type) && !"CIRCLE".equals(type) && !"CUSTOM".equals(type)) return type;
        if ("Box".equals(shape)) return "BOX";
        if ("Circle".equals(shape)) return "CIRCLE";
        if ("Custom".equals(shape)) return "CUSTOM";
        return type;
    }

    /**
     * Makes the properties those of {@code type} ("BOX", "CIRCLE", "CUSTOM"). TYPE used to stay the old one: the game was built
     * with the old shape (a box made from a circle played as a circle with the default radius, whatever its width and height).
     */
    public static void to(PropertySet<String, Object> ps, String type) {
        if (type.equals(ps.getString("TYPE"))) return;
        if (type.equals("CIRCLE")) {
            if (!ps.containsKey("radius") && ps.containsKey("width")) {
                float w = ps.getFloat("width"), h = ps.getFloat("height"), r = Math.min(w, h) * 0.5f;
                put(ps, "radius", r);
                put(ps, "Collider Radius", ps.containsKey("Collider Width") ? Math.min(ps.getFloat("Collider Width"), ps.getFloat("Collider Height")) * 0.5f : r);
                // same center
                put(ps, "x", ps.getFloat("x") + w * 0.5f - r);
                put(ps, "y", ps.getFloat("y") + h * 0.5f - r);
            }
        } else {
            if (!ps.containsKey("width") && ps.containsKey("radius")) {
                float d = ps.getFloat("radius") * 2;
                put(ps, "width", d);
                put(ps, "height", d);
                if (ps.containsKey("Collider Radius")) {
                    put(ps, "Collider Width", ps.getFloat("Collider Radius") * 2);
                    put(ps, "Collider Height", ps.getFloat("Collider Radius") * 2);
                }
            }
            if (!ps.containsKey("Collider Width") && ps.containsKey("width")) {
                put(ps, "Collider Width", ps.getFloat("width"));
                put(ps, "Collider Height", ps.getFloat("height"));
            }
        }
        ps.put("TYPE", type);
    }

    private static void put(PropertySet<String, Object> ps, String key, float v) {
        ps.put(key, String.valueOf(v));
    }
}
