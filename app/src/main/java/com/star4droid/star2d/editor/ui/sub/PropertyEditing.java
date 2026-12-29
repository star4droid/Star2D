package com.star4droid.star2d.editor.ui.sub;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.TestApp;
import com.star4droid.star2d.editor.items.EditorItem;
import com.star4droid.star2d.editor.utils.EditorAction;
import com.star4droid.template.Utils.Utils;

/**
 * The "commit a property value" logic for every property type, shared by the LibGDX
 * {@link EditorField} and the native Android properties panel so both behave identically
 * (same undo entries, same item refresh calls).
 * All methods must run on the GL thread and act on the editor's selected actor.
 * Methods returning String return null on success or an error message.
 */
public final class PropertyEditing {
    private PropertyEditing() {}

    private static PropertySet<String, Object> ps(LibgdxEditor editor) {
        return PropertySet.getPropertySet(editor.getSelectedActor());
    }

    /** type "script": value from the body-script selector ("name" or "scene/name"). */
    public static void applyScript(TestApp app, String field, String script) {
        try {
            if (script.startsWith("/") && script.length() > 1)
                script = script.substring(1);
            LibgdxEditor editor = app.getEditor();
            PropertySet<String, Object> ps = ps(editor);
            String old = ps.getString(field);
            ps.put(field, script);
            editor.getSaveState();
            EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, script}, new String[]{field, old});
        } catch (Exception ignored) {}
    }

    /** type "body": single body name, or "(a)(b)" for Collision. */
    public static String applyBody(TestApp app, String field, String value) {
        try {
            LibgdxEditor editor = app.getEditor();
            if (field.equals("parent")) {
                if (com.star4droid.star2d.prefab.PrefabSession.isTemp(editor)) {
                    if (com.star4droid.star2d.prefab.PrefabSession.isRoot(editor.getSelectedActor()) || value.equals(""))
                        return com.star4droid.star2d.ui.Tr.t("prefab_parent_locked", "Everything in a prefab stays under its root");
                }
                // the world position stays; self and cycles are refused; one undo step
                String err = com.star4droid.star2d.editor.Hierarchy.setParent(editor, editor.getSelectedActor().getName(), value, true);
                if (err != null) return err;
                editor.getSaveState();
                return null;
            }
            PropertySet<String, Object> ps = ps(editor);
            String old = ps.getString(field);
            ps.put(field, value);
            editor.getSaveState();
            if (field.equals("parent") && app.getControlLayer() != null)
                app.getControlLayer().getBodiesList().update(true);
            EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, value}, new String[]{field, old});
        } catch (Exception ignored) {}
        return null;
    }

    /** type "file" (file / font / map), for a path relative to the picker root (starts with "/"). Not for TTF/OTF fonts. */
    public static void applyFile(TestApp app, String field, String path) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> propertySet = ps(editor);
        String old = propertySet.getString(field);
        String stored = field.equals("font") ? path : path.replace("/", Utils.seperator);
        propertySet.put(field, stored);
        ((EditorItem) editor.getSelectedActor()).setProperties(propertySet);
        editor.getSaveState();
        EditorAction a = EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, stored}, new String[]{field, old});
        if (a != null) a.setItemProperties(); // null when the value did not change
    }

    /** Root folder and extensions used by the "file" type picker for this field. */
    public static String fileRoot(LibgdxEditor editor, String field) {
        if (field.equals("animation")) return editor.getProject().get("anims");
        return field.equals("font") ? editor.getProject().getPath()
                : (field.toLowerCase().equals("map") ? editor.getProject().getImagesPath() : editor.getProject().get("files"));
    }

    public static String[] fileExtensions(String field) {
        if (field.equals("animation")) return new String[0];
        return field.equals("font") ? new String[]{"s2df", "ttf", "otf"}
                : (field.toLowerCase().equals("map") ? new String[]{"tmx"} : new String[]{"p", "particle"});
    }

    /** TTF/OTF font: opens the (LibGDX) bitmap font creator, then stores the generated s2df font. */
    public static void applyTtfFont(TestApp app, String field, FileHandle fhandle, String path) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> propertySet = ps(editor);
        String old = propertySet.getString(field);
        app.getFileBrowser().getBitmapFontEditor().setData(fhandle.parent(), null).setOnSave((name, p) -> {
            name = (path.contains("/") ? path.substring(0, path.lastIndexOf("/")) : "") + "/" + name;
            while (name.contains("//")) name = name.replace("//", "/");
            propertySet.put(field, name);
            ((EditorItem) (editor.getSelectedActor())).setProperties(propertySet);
            editor.getSaveState();
            EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, name}, new String[]{field, old}).setItemProperties();
        }).setTTF("/" + fhandle.name()).show(app.getUiStage());
    }

    /**
     * Opens the Bitmap Font Editor for a "font" property and sets the saved font on the element.
     * fileAbs null: a new font in dirAbs (relDir = that folder from the project root, "" for the root).
     * fileAbs set: edits that .s2df (the element keeps it and shows the changes). onSet runs with the new value
     * (GL thread).
     */
    public static void openFontEditor(TestApp app, String field, String dirAbs, String relDir, String fileAbs, java.util.function.Consumer<String> onSet) {
        LibgdxEditor editor = app.getEditor();
        if (editor.getSelectedActor() == null) return;
        final String itemName = editor.getSelectedActor().getName();
        PropertySet<String, Object> propertySet = ps(editor);
        final String old = propertySet.getString(field);
        FileHandle file = fileAbs == null ? null : Gdx.files.absolute(fileAbs);
        FileHandle dir = file != null ? file.parent() : Gdx.files.absolute(dirAbs);
        if (file == null && !dir.exists()) dir.mkdirs();
        String rd = relDir == null ? "" : relDir;
        if (file != null && old.contains("/")) rd = old.substring(0, old.lastIndexOf('/'));
        final String folder = rd;
        app.getFileBrowser().getBitmapFontEditor().setData(dir, file).setOnSave((name, p) -> {
            String value = "/" + folder + "/" + name;
            while (value.contains("//")) value = value.replace("//", "/");
            Actor a = editor.findActor(itemName);
            if (a instanceof EditorItem) {
                PropertySet<String, Object> cur = PropertySet.getPropertySet(a);
                cur.put(field, value);
                ((EditorItem) a).setProperties(cur);
                editor.getSaveState();
                EditorAction.propertiesChanged(editor, itemName, field, new String[]{field, value}, new String[]{field, old}).setItemProperties();
            }
            if (onSet != null) onSet.accept(value);
        }).show(app.getUiStage());
    }

    /** type "color": hex like "#FFFFFFFF" (LibGDX Color.toString style is also accepted). */
    public static void applyColor(TestApp app, String field, String value) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> p = ps(editor);
        String old = p.getString(field);
        p.put(field, value);
        ((EditorItem) (editor.getSelectedActor())).setProperties(p);
        editor.updateProperties();
        editor.getSaveState();
        EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, value}, new String[]{field, old}).updateEditorProperties().setItemProperties();
    }

    /** type "float". */
    /**
     * Shows a value while a drag handle moves (properties panel), with no undo step: the item (and what is inside it,
     * for x / y / rotation) follows live. When the finger lifts the panel puts the start value back with this, then
     * calls {@link #applyFloat} once, so the whole drag is one undo step.
     */
    public static void previewFloat(TestApp app, String field, float f) {
        try {
            LibgdxEditor editor = app.getEditor();
            if (editor.getSelectedActor() == null) return;
            PropertySet<String, Object> propertySet = ps(editor);
            float oldF = 0;
            try { oldF = Float.parseFloat(propertySet.getString(field)); } catch (Exception ignored) {}
            float d = f - oldF;
            if (d == 0) return;
            propertySet.put(field, f);
            if (field.equals("x") || field.equals("y") || field.equals("rotation")) {
                java.util.ArrayList<com.badlogic.gdx.scenes.scene2d.Actor> kids = com.star4droid.star2d.editor.Hierarchy.descendantsOf(editor, editor.getSelectedActor().getName());
                if (!kids.isEmpty()) {
                    if (field.equals("x")) com.star4droid.star2d.editor.Hierarchy.move(kids, d, 0);
                    else if (field.equals("y")) com.star4droid.star2d.editor.Hierarchy.move(kids, 0, d);
                    else {
                        com.badlogic.gdx.scenes.scene2d.Actor sel = editor.getSelectedActor();
                        com.star4droid.star2d.editor.Hierarchy.rotate(kids, sel.getX() + sel.getWidth() * 0.5f, sel.getY() + sel.getHeight() * 0.5f, d);
                    }
                }
            }
            ((EditorItem) editor.getSelectedActor()).update();
        } catch (Exception ignored) {
        }
    }

    public static void applyFloat(TestApp app, String field, float f) {
        try {
            LibgdxEditor editor = app.getEditor();
            PropertySet<String, Object> propertySet = ps(editor);
            String old = propertySet.getString(field);
            // x / y / rotation of an element move (rotate) everything inside it too, as one undo step
            java.util.ArrayList<com.badlogic.gdx.scenes.scene2d.Actor> kids = null;
            java.util.ArrayList<String[]> kidsBefore = null;
            if (field.equals("x") || field.equals("y") || field.equals("rotation")) {
                kids = com.star4droid.star2d.editor.Hierarchy.descendantsOf(editor, editor.getSelectedActor().getName());
                if (kids.isEmpty()) kids = null;
                else kidsBefore = com.star4droid.star2d.editor.Hierarchy.snapshot(kids);
            }
            // the width / height of a group: what is inside scales with it
            com.star4droid.star2d.editor.ScaleKids groupKids = null;
            java.util.ArrayList<String[]> groupBefore = null;
            float gw0 = 0, gh0 = 0;
            if ((field.equals("width") || field.equals("height")) && editor.getSelectedActor() instanceof com.star4droid.star2d.editor.items.EditorGroupItem) {
                gw0 = propertySet.getFloat("width");
                gh0 = propertySet.getFloat("height");
                groupKids = com.star4droid.star2d.editor.ScaleKids.ofGroup(editor, editor.getSelectedActor());
                if (groupKids.isEmpty() || gw0 <= 0 || gh0 <= 0) groupKids = null;
                else groupBefore = com.star4droid.star2d.editor.Hierarchy.snapshot(groupKids.elements());
            }
            propertySet.put(field, f);
            if (kids != null) {
                float oldF = 0;
                try { oldF = Float.parseFloat(old); } catch (Exception ignored) {}
                float d = f - oldF;
                if (field.equals("x")) com.star4droid.star2d.editor.Hierarchy.move(kids, d, 0);
                else if (field.equals("y")) com.star4droid.star2d.editor.Hierarchy.move(kids, 0, d);
                else {
                    com.badlogic.gdx.scenes.scene2d.Actor sel = editor.getSelectedActor();
                    com.star4droid.star2d.editor.Hierarchy.rotate(kids, sel.getX() + sel.getWidth() * 0.5f, sel.getY() + sel.getHeight() * 0.5f, d);
                }
            }
            Array<String> oldValues = new Array<>(), newValues = new Array<>();
            newValues.add(field);
            newValues.add(String.valueOf(f));
            oldValues.add(field);
            oldValues.add(old);
            String[][] mirrors = {{"radius", "Collider Radius"}, {"width", "Collider Width"}, {"height", "Collider Height"}};
            for (String[] m : mirrors) {
                if (field.equals(m[0]) && propertySet.containsKey(m[1])) {
                    oldValues.add(m[1]);
                    oldValues.add(propertySet.getString(m[1]));
                    propertySet.put(m[1], f);
                    newValues.add(m[1]);
                    newValues.add(String.valueOf(f));
                }
            }
            String[] oldArray = new String[oldValues.size], newArray = new String[newValues.size];
            for (int i = 0; i < oldValues.size; i++) {
                oldArray[i] = oldValues.get(i);
                newArray[i] = newValues.get(i);
            }
            EditorAction action = kids == null && groupKids == null
                    ? EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, newArray, oldArray)
                    : EditorAction.propertiesChangedQuiet(editor, editor.getSelectedActor().getName(), field, newArray, oldArray);
            editor.updateProperties();
            editor.getSaveState();
            if (field.equals("tileX") || field.equals("tileY") || field.toLowerCase().contains("progress")) {
                ((EditorItem) (editor.getSelectedActor())).setProperties(propertySet);
                if (action != null) action.setItemProperties();
            } else {
                ((EditorItem) editor.getSelectedActor()).update();
                if (action != null) action.updateItemProperties();
            }
            if (kids != null) com.star4droid.star2d.editor.Hierarchy.pushMove(editor, action, kidsBefore, field);
            if (groupKids != null) {
                groupKids.apply(propertySet.getFloat("width") / gw0, propertySet.getFloat("height") / gh0);
                com.star4droid.star2d.editor.Hierarchy.pushMove(editor, action, groupBefore, field);
            }
            editor.getSaveState();
        } catch (Exception ex) {
            Gdx.files.external("floatUndo.txt").writeString("error : " + Utils.getStackTraceString(ex) + "\n" + "_".repeat(15) + "\n", true);
        }
    }

    /** type "image": path relative to the images folder (starts with "/"). */
    public static void applyImage(TestApp app, String field, String path) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> propertySet = ps(editor);
        String old = propertySet.getString(field);
        propertySet.put(field, path.replace(Utils.seperator, "/"));
        String shown = propertySet.getString(field);
        ((EditorItem) (editor.getSelectedActor())).setProperties(propertySet);
        editor.getSaveState();
        EditorAction a = EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, shown.replace("/", Utils.seperator)}, new String[]{field, old});
        if (a != null) a.setItemProperties(); // null when the value did not change
    }

    /** type "boolean": "true" / "false". */
    public static void applyBoolean(TestApp app, String field, String value) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> propertySet = ps(editor);
        String old = propertySet.getString(field);
        propertySet.put(field, value);
        EditorAction action = EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, value}, new String[]{field, old});
        if (field.equals("Visible")) {
            ((EditorItem) editor.getSelectedActor()).update();
            if (action != null) action.updateItemProperties();
        }
    }

    /** type "spinner". (Like the original, setItemProperties() is always flagged.) */
    public static void applySpinner(TestApp app, String field, String value) {
        LibgdxEditor editor = app.getEditor();
        PropertySet<String, Object> p = ps(editor);
        if (field.equals("Shape")) {
            changeShape(editor, p, value);
            return;
        }
        String old = p.getString(field);
        p.put(field, value);
        EditorAction action = EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, value}, new String[]{field, old});
        if (field.equals("Light Type"))
            ((EditorItem) (editor.getSelectedActor())).setProperties(ps(editor));
        if (action != null) action.setItemProperties();
        editor.getSaveState();
    }

    /** Another shape has other properties: one undo step brings all of them back. */
    private static void changeShape(LibgdxEditor editor, PropertySet<String, Object> p, String shape) {
        if (shape.equals(p.getString("Shape"))) return;
        String name = editor.getSelectedActor().getName();
        java.util.LinkedHashMap<String, String> was = texts(p);
        p.put("Shape", shape);
        ((EditorItem) editor.getSelectedActor()).setProperties(p);
        java.util.LinkedHashMap<String, String> is = texts(p);
        // only what changed: later edits of the other properties stay when this step is undone
        java.util.LinkedHashMap<String, String> same = new java.util.LinkedHashMap<>(was);
        same.entrySet().retainAll(is.entrySet());
        was.entrySet().removeAll(same.entrySet());
        is.entrySet().removeAll(same.entrySet());
        EditorAction.propertiesReplaced(editor, name, "Shape", is, was).setItemProperties();
        editor.getSaveState();
    }

    private static java.util.LinkedHashMap<String, String> texts(PropertySet<String, Object> p) {
        java.util.LinkedHashMap<String, String> m = new java.util.LinkedHashMap<>();
        for (String k : p.keySet()) m.put(k, p.getString(k));
        return m;
    }

    /** type "string" (name / Text). Returns an error message, or null when applied. */
    public static String applyString(TestApp app, String field, String value) {
        LibgdxEditor editor = app.getEditor();
        if (field.equals("name")) {
            if (editor.getBodiesList().contains(value))
                return "Name already used by another element!";
            // English or Arabic letters, digits and _ (the name is a Java identifier in the scene code)
            String bad = com.star4droid.star2d.ui.Dialogs.checkIdentifier(value);
            if (bad != null) return bad;
        }
        PropertySet<String, Object> ps = ps(editor);
        String scr = ps.getString("Script");
        if ((scr.contains("/") && scr.split("/")[0].equals(editor.getScene()) && scr.split("/")[1].equals(ps.getString("name")))
                || (field.equals("name") && scr.equals(ps.getString("name")) && !ps.getString("name").equals(value))) {
            ps.put("Script", value);
        }
        String old = ps.getString(field);
        try {
            if (field.equals("name")) {
                FileHandle newHandle = Gdx.files.absolute(editor.getProject().getBodyScriptPath(value, editor.getScene()));
                Gdx.files.absolute(editor.getProject().getBodyScriptPath(ps.getString("name"), editor.getScene())).moveTo(newHandle);
                newHandle.writeString(newHandle.readString().replace(old + "Script", value + "Script"), false);
                if (app.getControlLayer() != null) app.getControlLayer().getBodiesList().update(false);
            }
        } catch (Exception ignored) {}
        ps.put(field, value);
        ((EditorItem) editor.getSelectedActor()).update();
        editor.getSaveState();
        if (field.equals("name")) {
            editor.getSelectedActor().setName(value);
            EditorAction.itemRenamed(editor, old, value).updateEditorProperties();
        } else {
            EditorAction a = EditorAction.propertiesChanged(editor, editor.getSelectedActor().getName(), field, new String[]{field, value}, new String[]{field, old});
            if (a != null) a.updateItemProperties();
        }
        return null;
    }
}
