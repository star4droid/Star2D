package com.star4droid.star2d.ui.panels;

import android.app.Activity;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.star4droid.star2d.Adapters.ExportDialog;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Bridge;
import com.star4droid.star2d.ui.EditorShell;
import com.star4droid.star2d.ui.PanelHost;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

/**
 * Export the open project as an APK from inside the editor (dock "+" menu). The form is {@link ExportDialog#buildView}, the
 * same one as the projects list, so both stay alike. The icon card goes beside the fields when the panel is wide (a
 * bottom dock in landscape), above them when it is narrow (portrait, or a side dock).
 */
public class ExportPanel implements PanelHost.Panel {
    private final EditorShell shell;
    private FrameLayout holder;
    private String project;
    private int builtWide = -1;

    public ExportPanel(EditorShell shell) {
        this.shell = shell;
    }

    @Override public String title() { return Tr.t("export_title_short", "Export"); }
    @Override public int icon() { return R.drawable.ic_s2_export; }

    @Override
    public View view(Context c) {
        if (holder == null) {
            holder = new FrameLayout(c);
            // the form changes between side by side and stacked when the panel crosses 560 dp (rotation, dock resize)
            holder.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (r - l != or - ol) holder.post(this::build);
            });
        }
        return holder;
    }

    @Override
    public void onShown() {
        if (!Bridge.ready() || holder == null) return;
        Bridge.query(() -> Bridge.editor().getProject().getPath(), p -> {
            if (p == null) return;
            boolean changed = !p.equals(project);
            project = p;
            if (changed) builtWide = -1;
            holder.post(this::build);
        });
    }

    private void build() {
        if (holder == null || project == null) return;
        Context c = holder.getContext();
        int w = holder.getWidth();
        int wide = w >= Ui.dp(c, 560) ? 1 : 0;
        if (wide == builtWide && holder.getChildCount() > 0) return;
        builtWide = wide;
        holder.removeAllViews();
        EditorShell.Host host = shell.host();
        View form = ExportDialog.buildView(c, project, null, host == null ? null : host.exportPicker(), wide == 1, false,
                () -> shell.panels.close(this), this::saveThen);
        holder.addView(form, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** Saves the open scene and writes its code, then runs the export (at most 10 s later, even if the code is late). */
    private void saveThen(Runnable export) {
        Activity a = shell.activity();
        final boolean[] done = {false};
        Runnable once = () -> {
            if (done[0]) return;
            done[0] = true;
            export.run();
        };
        Ui.toast(a, Tr.t("export_saving", "Saving the scene..."));
        Bridge.gl(() -> {
            try {
                com.star4droid.star2d.editor.LibgdxEditor ed = Bridge.editor();
                com.star4droid.star2d.Helpers.editor.Project pr = ed.getProject();
                String scene = ed.getScene();
                pr.save(ed);
                com.star4droid.star2d.Helpers.CodeGenerator.generateFor(ed, cd -> {
                    try { pr.writeCode(scene, cd); } catch (Throwable ignored) {}
                    a.runOnUiThread(once);
                });
            } catch (Throwable t) {
                a.runOnUiThread(once);
            }
        });
        holder.postDelayed(once, 10000);
    }
}
