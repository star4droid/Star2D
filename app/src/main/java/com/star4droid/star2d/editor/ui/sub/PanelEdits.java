package com.star4droid.star2d.editor.ui.sub;

import com.star4droid.star2d.editor.MultiEdit;
import com.star4droid.star2d.editor.TestApp;

/**
 * What the Properties panel calls to change a property: like {@link PropertyEditing}, but while several elements are
 * selected (select mode) the change goes to each of them that has the property, as one undo step. GL thread.
 */
public final class PanelEdits {
    private PanelEdits() {}

    public static void applyScript(TestApp app, String field, String script) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyScript(app, field, script));
    }

    public static String applyBody(TestApp app, String field, String value) {
        return MultiEdit.call(app.getEditor(), field, () -> PropertyEditing.applyBody(app, field, value));
    }

    public static void applyFile(TestApp app, String field, String path) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyFile(app, field, path));
    }

    public static void applyColor(TestApp app, String field, String value) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyColor(app, field, value));
    }

    /** The live preview of a drag moves the main element only; the value is given to all when the finger lifts. */
    public static void previewFloat(TestApp app, String field, float f) {
        PropertyEditing.previewFloat(app, field, f);
    }

    public static void applyFloat(TestApp app, String field, float f) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyFloat(app, field, f));
    }

    public static void applyImage(TestApp app, String field, String path) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyImage(app, field, path));
    }

    public static void applyBoolean(TestApp app, String field, String value) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applyBoolean(app, field, value));
    }

    public static void applySpinner(TestApp app, String field, String value) {
        MultiEdit.run(app.getEditor(), field, () -> PropertyEditing.applySpinner(app, field, value));
    }

    public static String applyString(TestApp app, String field, String value) {
        return MultiEdit.call(app.getEditor(), field, () -> PropertyEditing.applyString(app, field, value));
    }
}
