package com.star4droid.star2d.ui.panels;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Adapters.VisualScriptingDialog;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.Helpers.editor.Project;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Bridge;
import com.star4droid.star2d.ui.Dialogs;
import com.star4droid.star2d.ui.EditorShell;
import com.star4droid.star2d.ui.PanelHost;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * Scene events, element events, body/scene scripts and custom scripts.
 * Opening an event uses the same VisualScriptingDialog entry points as before,
 * so files and paths are unchanged.
 */
public class EventsPanel implements PanelHost.Panel {
    private final EditorShell shell;
    private ScrollView root;
    private LinearLayout list;

    // name, translate?, english help, arabic help
    private static final String[][] SCENE_EVENTS = {
            {"OnCreate", "Runs once when the scene starts.", "يعمل مرة واحدة عند بدء المشهد."},
            {"OnStep", "Runs every frame (about 60 times per second).", "يعمل كل إطار (حوالي 60 مرة في الثانية)."},
            {"OnPause", "When the game is paused / app goes to background.", "عند إيقاف اللعبة مؤقتاً أو خروج التطبيق للخلفية."},
            {"OnResume", "When the game comes back.", "عند عودة اللعبة."},
            {"onCollisionStart", "When any two bodies start touching (body1, body2).", "عندما يبدأ أي جسمين بالتلامس (body1, body2)."},
            {"onCollisionEnd", "When two bodies stop touching.", "عندما يتوقف جسمان عن التلامس."},
    };
    private static final String[][] BODY_EVENTS = {
            {"onClick", "When this element is tapped.", "عند النقر على هذا العنصر."},
            {"OnBodyCreated", "When this element is created.", "عند إنشاء هذا العنصر."},
            {"OnBodyUpdate", "Every frame, for this element.", "كل إطار، لهذا العنصر."},
            {"onTouchStart", "When a finger starts touching it.", "عند بدء لمس العنصر."},
            {"onTouchEnd", "When the finger is lifted.", "عند رفع الإصبع."},
            {"onBodyCollided", "When it hits another body (body2).", "عند اصطدامه بجسم آخر (body2)."},
            {"onBodyCollideEnd", "When it stops touching another body.", "عند انتهاء تلامسه مع جسم آخر."},
    };

    public EventsPanel(EditorShell shell) {
        this.shell = shell;
    }

    @Override public String title() { return Tr.t("events", "Events"); }
    @Override public int icon() { return R.drawable.ic_s2_events; }

    @Override
    public View[] headerActions(Context c) {
        return new View[0];
    }

    @Override
    public View view(Context c) {
        if (root != null) return root;
        root = new ScrollView(c);
        list = Ui.column(c);
        list.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 8), Ui.dp(c, 16));
        root.addView(list);
        return root;
    }

    @Override public void onShown() { refresh(); }

    public void onSelectionChanged() {
        if (shell.panels.isShowing(this)) refresh();
    }

    /** [scene, selectedName or null, bodyKey, scripts, eventsWithCode] (GL thread). */
    private Object[] state() {
        Project p = Bridge.editor().getProject();
        String scene = Bridge.editor().getScene();
        Actor sel = Bridge.editor().getSelectedActor();
        String selName = null, bodyScene = scene, body = "";
        if (sel != null) {
            PropertySet ps = PropertySet.getPropertySet(sel);
            selName = ps.getString("name");
            body = ps.getString(ps.containsKey("Script") ? "Script" : "name");
            if (body.contains("/")) {
                String[] v = body.split("/");
                bodyScene = v[0];
                body = v[1];
            }
        }
        HashSet<String> withCode = new HashSet<>();
        for (String[] e : SCENE_EVENTS) if (hasCode(p.getEventPath(scene, "", e[0]))) withCode.add(e[0]);
        for (com.star4droid.star2d.behaviors.SceneEventsExt.Ev e : com.star4droid.star2d.behaviors.SceneEventsExt.ALL)
            if (hasCode(p.getEventPath(scene, "", e.name))) withCode.add(e.name);
        if (sel != null) for (String[] e : BODY_EVENTS) if (hasCode(p.getEventPath(bodyScene, body, e[0]))) withCode.add("body:" + e[0]);
        if (sel != null && Gdx.files.absolute(p.getBodyScriptPath(selName, scene)).exists()) withCode.add("Body Script");
        String sceneScript = p.getSceneScript(scene);
        if (Gdx.files.absolute(sceneScript).exists() || Gdx.files.absolute(sceneScript.substring(0, sceneScript.length() - 5) + ".njm").exists()) withCode.add("Scene Script");
        ArrayList<String> scripts = new ArrayList<>();
        FileHandle dir = Gdx.files.absolute(p.get("scripts"));
        if (dir.exists())
            for (FileHandle f : dir.list()) if (f.name().endsWith(".java")) scripts.add(f.name().replace(".java", ""));
        String bodyInfo = sel == null ? null : (bodyScene.equals(scene) ? body : bodyScene + "/" + body);
        // events raised by the behaviors added to the element ("Additional behaviors")
        java.util.List<String[]> behaviorEvents = new ArrayList<>();
        if (sel != null) {
            PropertySet ps2 = PropertySet.getPropertySet(sel);
            if (ps2.containsKey("behaviors")) behaviorEvents = com.star4droid.star2d.ui.behaviors.BehaviorEvents.listFor(selName, ps2.getString("behaviors"));
        }
        // select mode with several elements: their events are shared only when they all use the same Script
        int multi = Bridge.editor().isMulti() ? Bridge.editor().getMultiSelection().size() : 1;
        boolean same = multi <= 1 || com.star4droid.star2d.editor.MultiEdit.sameScript(Bridge.editor());
        return new Object[]{scene, selName, bodyInfo, scripts, withCode, uiEntries(p, scene, sel), behaviorEvents, p.getPath(), multi, same};
    }

    /**
     * UIHolder selected: its inner elements that can have events.
     * Entries: {holder, nodeId, nodeType, comma-separated events, "1" when some event has code, ui name}.
     */
    private static ArrayList<String[]> uiEntries(Project p, String scene, Actor sel) {
        ArrayList<String[]> out = new ArrayList<>();
        try {
            if (sel == null) return out;
            PropertySet ps = PropertySet.getPropertySet(sel);
            if (!"UIHOLDER".equals(ps.getString("TYPE"))) return out;
            String ui = ps.getString("ui");
            if (ui == null || ui.isEmpty()) return out;
            java.io.File f = com.star4droid.template.ui.UIView.uiFile(p.getPath(), ui); // "folder/name" and a trailing ".ui" are fine
            if (!f.exists()) return out;
            com.star4droid.template.ui.UIDocument doc = com.star4droid.template.ui.UIDocument.read(f);
            if (doc == null) return out;
            String holder = ps.getString("name");
            for (com.star4droid.template.ui.UINode n : doc.allNodes()) {
                String[] evs = com.star4droid.template.ui.UIWidgetRegistry.eventsOf(n);
                if (evs.length == 0) continue;
                boolean any = false;
                StringBuilder shown = new StringBuilder(); // "onClick ● · onTouchStart" (● = has code)
                for (String ev : evs) {
                    boolean has = hasCode(p.getEventPath(scene, com.star4droid.star2d.Helpers.UiEventsGen.body(holder, n.id), ev));
                    any |= has;
                    shown.append(shown.length() == 0 ? "" : " · ").append(ev).append(has ? " ●" : "");
                }
                String t = n.type;
                boolean interactive = t.equals("Button") || t.equals("Slider") || t.equals("Checkbox") || t.equals("Radio")
                        || t.equals("Switch") || t.equals("TextField") || t.equals("ScrollView");
                if (!interactive && !any) continue;
                out.add(new String[]{holder, n.id, t, String.join(",", evs), any ? "1" : "0", ui, shown.toString()});
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** Deletes a script whatever its language: X.java, and X.njm (Najma source, whose X.java is generated) when it exists. */
    private static void deleteScript(String javaPath) {
        if (javaPath == null || javaPath.isEmpty()) return;
        FileHandle j = Gdx.files.absolute(javaPath);
        if (j.exists()) j.delete();
        if (javaPath.endsWith(".java")) {
            FileHandle n = Gdx.files.absolute(javaPath.substring(0, javaPath.length() - 5) + ".njm");
            if (n.exists()) n.delete();
        }
    }

    private static boolean hasCode(String path) {
        FileHandle j = Gdx.files.absolute(path + ".java"), v = Gdx.files.absolute(path + ".visual");
        return (j.exists() && j.length() > 0) || (v.exists() && v.length() > 2);
    }

    public void refresh() {
        if (list == null || !Bridge.ready()) return;
        Bridge.query(this::state, this::render);
    }

    // ---------------------------------------------------------------- what is shown

    /** One event (or script) that can be in the list: shown when it has blocks / code, or was just added. */
    static final class Item {
        final String key, section, title, desc;
        final int icon, color;
        final boolean code;
        final View.OnClickListener open;
        final String tutTag;
        View.OnLongClickListener longClick;
        /** Several elements selected and this event can't be shared by them: shown dimmed, can't be opened. */
        boolean off;

        Item(String key, String section, int icon, int color, String title, String desc, boolean code, String tutTag, View.OnClickListener open) {
            this.key = key; this.section = section; this.icon = icon; this.color = color; this.title = title; this.desc = desc;
            this.code = code; this.tutTag = tutTag; this.open = open;
        }
    }

    /** Events added with "Add event" but still empty (so they stay in the list until they get blocks). Per project. */
    private static java.util.Set<String> pinned(Context c, String project) {
        return new HashSet<>(Ui.prefs(c).getStringSet("ev_pinned:" + project, new HashSet<>()));
    }

    private static void pin(Context c, String project, java.util.Collection<String> keys) {
        java.util.Set<String> s = pinned(c, project);
        s.addAll(keys);
        Ui.prefs(c).edit().putStringSet("ev_pinned:" + project, s).apply();
    }

    private ArrayList<Item> items(Context c, Object[] st) {
        boolean ar = Ui.isRtl(c);
        String scene = (String) st[0];
        String sel = (String) st[1];
        String bodyInfo = (String) st[2];
        HashSet<String> withCode = (HashSet<String>) st[4];
        ArrayList<Item> out = new ArrayList<>();
        String sceneSec = Tr.t("ui_scene_events", "Scene events");
        Item ss = new Item("s:" + scene + ":Scene Script", sceneSec, R.drawable.ic_s2_code, 0xFF26A69A, Tr.t("sceneScript", "Scene Script"),
                ar ? "كود جافا للمشهد كاملاً (للمحترفين)." : "Java code for the whole scene (advanced).", withCode.contains("Scene Script"), null,
                v -> Bridge.gl(() -> {
                    String sc = Bridge.editor().getScene();
                    VisualScriptingDialog.openSceneScript(sc, Bridge.editor().getProject().getSceneScript(sc));
                }));
        // long press: delete the scene script (asks first). A Najma script is X.njm with its generated X.java: both go.
        if (ss.code) ss.longClick = v -> {
            Dialogs.confirm(c, Tr.t("delete", "Delete"), Tr.t("sceneScript", "Scene Script") + " · " + scene + "\n" + Tr.t("areYouSure", "Are you sure?"),
                    Tr.t("delete", "Delete"), () -> Bridge.gl(() -> {
                        deleteScript(Bridge.editor().getProject().getSceneScript(Bridge.editor().getScene()));
                        com.star4droid.star2d.ui.Ui.ui(this::refresh);
                    }));
            return true;
        };
        out.add(ss);
        for (String[] e : SCENE_EVENTS)
            out.add(new Item("s:" + scene + ":" + e[0], sceneSec, R.drawable.ic_s2_events, 0xFFFFB300, Tr.t(e[0]), Tr.t("ui_ev_desc_" + e[0], ar ? e[2] : e[1]),
                    withCode.contains(e[0]), "scene_event:" + e[0], v -> VisualScriptingDialog.showFor(e[0], false, false)));
        String[][] groups = {
                {com.star4droid.star2d.behaviors.SceneEventsExt.NAV, Tr.t("ev_group_nav", "Path finding events"), String.valueOf(R.drawable.ic_s2_navgrid), String.valueOf(0xFF4DD0E1)},
                {com.star4droid.star2d.behaviors.SceneEventsExt.ANIM, Tr.t("ev_group_anim", "Animation events"), String.valueOf(R.drawable.ic_s2_timeline), String.valueOf(0xFFBA68C8)},
                {com.star4droid.star2d.behaviors.SceneEventsExt.NET, Tr.t("ev_group_net", "Network events"), String.valueOf(R.drawable.ic_s2_network), String.valueOf(0xFF81C784)},
        };
        for (String[] g : groups)
            for (com.star4droid.star2d.behaviors.SceneEventsExt.Ev e : com.star4droid.star2d.behaviors.SceneEventsExt.ALL) {
                if (!e.group.equals(g[0])) continue;
                out.add(new Item("s:" + scene + ":" + e.name, g[1], Integer.parseInt(g[2]), Integer.parseInt(g[3]), Tr.t(e.name),
                        Tr.t("ui_ev_desc_" + e.name, ar ? e.ar : e.en), withCode.contains(e.name), "scene_event:" + e.name,
                        v -> VisualScriptingDialog.showFor(e.name, false, false)));
            }
        if (sel != null) {
            String elSec = Tr.t("ui_element_events", "Element events") + " · " + sel;
            for (String[] e : BODY_EVENTS)
                out.add(new Item("b:" + bodyInfo + ":" + e[0], elSec, R.drawable.ic_s2_touch, 0xFF42A5F5, Tr.t(e[0]), Tr.t("ui_ev_desc_" + e[0], ar ? e[2] : e[1]),
                        withCode.contains("body:" + e[0]), "event:" + e[0], v -> VisualScriptingDialog.showFor(e[0], true, false)));
            java.util.List<String[]> behaviorEvents = (java.util.List<String[]>) st[6];
            String bhSec = Tr.t("bhv_events_group", "Behavior events") + " · " + sel;
            for (String[] be : behaviorEvents)
                out.add(new Item("be:" + sel + ":" + be[0] + "/" + be[2], bhSec, R.drawable.ic_s2_events, 0xFFAB47BC, be[3], be[1], !be[4].isEmpty(), null,
                        v -> com.star4droid.star2d.ui.behaviors.BehaviorEvents.open(sel, be[0], be[2])));
            Item bs = new Item("b:" + bodyInfo + ":Body Script", elSec, R.drawable.ic_s2_script, 0xFF7E57C2, Tr.t("bodyScript", "Body Script"),
                    ar ? "كود جافا خاص بهذا العنصر (للمحترفين)." : "Java code just for this element (advanced).", withCode.contains("Body Script"), null,
                    v -> VisualScriptingDialog.openCodeEditor());
            bs.longClick = v -> {
                Dialogs.confirm(c, Tr.t("delete", "Delete"), Tr.t("bodyScript", "Body Script") + " · " + sel + "\n" + Tr.t("areYouSure", "Are you sure?"),
                        Tr.t("delete", "Delete"), () -> Bridge.gl(() -> {
                            deleteScript(Bridge.editor().getProject().getBodyScriptPath(sel, Bridge.editor().getScene()));
                            com.star4droid.star2d.ui.Ui.ui(this::refresh);
                        }));
                return true;
            };
            out.add(bs);
        }
        int multi = st.length > 8 ? (Integer) st[8] : 1;
        if (multi > 1) {
            boolean same = Boolean.TRUE.equals(st[9]);
            // shared events (same Script) stay; the behaviors' events and the Body Script are each element's own
            for (Item it : out)
                if (it.key.startsWith("be:") || (it.key.startsWith("b:") && (!same || it.key.endsWith(":Body Script")))) it.off = true;
        }
        return out;
    }

    private Object[] last;

    private void render(Object[] st) {
        last = st;
        Context c = list.getContext();
        list.removeAllViews();
        String scene = (String) st[0];
        String sel = (String) st[1];
        String bodyInfo = (String) st[2];
        ArrayList<String> scripts = (ArrayList<String>) st[3];
        ArrayList<String[]> uiNodes = (ArrayList<String[]>) st[5];
        String project = (String) st[7];
        // only the events that have blocks or code (or were just added); a running lesson shows them all
        boolean all = com.star4droid.star2d.ui.tutorial.Tutorial.isRunning();
        java.util.Set<String> pins = pinned(c, project);
        ArrayList<Item> items = items(c, st);

        LinearLayout add = Ui.button(c, R.drawable.ic_s2_add, Tr.t("ev_add", "Add event"), true, v -> addEventsDialog(c));
        com.star4droid.star2d.ui.tutorial.Tut.tag(add, "events:add");
        list.addView(add, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(c, 42)), c, 4, 10, 4, 4));

        // scene: its events and its groups (path finding, animation, network)
        list.addView(Ui.sectionLabel(c, Tr.t("ui_scene_events", "Scene events") + " · " + scene));
        int shown = 0;
        String lastSec = null;
        for (Item it : items) {
            if (it.key.startsWith("b:") || it.key.startsWith("be:")) continue;
            if (!all && !it.code && !pins.contains(it.key)) continue;
            if (!it.section.equals(Tr.t("ui_scene_events", "Scene events")) && !it.section.equals(lastSec)) {
                TextView g = Ui.text(c, it.section, 12, Ui.TEXT_3);
                g.setTypeface(Typeface.DEFAULT_BOLD);
                g.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), 0, Ui.dp(c, 2));
                list.addView(g);
            }
            lastSec = it.section;
            list.addView(rowOf(c, it));
            shown++;
        }
        if (shown == 0) list.addView(hint(c, Tr.t("ev_none_scene", "No scene events yet. Use \"Add event\" to add one.")));

        // element
        int multi = st.length > 8 ? (Integer) st[8] : 1;
        list.addView(Ui.sectionLabel(c, Tr.t("ui_element_events", "Element events") + (sel == null ? ""
                : " · " + (multi > 1 ? String.format(java.util.Locale.US, Tr.t("multi_n_selected", "%d elements selected"), multi) : sel))));
        if (multi > 1) {
            TextView mt = Ui.text(c, Boolean.TRUE.equals(st[9])
                    ? Tr.t("multi_events_same", "They all use the same Script: their shared events can be edited here.")
                    : Tr.t("multi_events_diff", "They use different Scripts, so their events are off. Give them the same Script in Properties to edit their events together."), 12.5f, Ui.WARNING);
            mt.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 6), Ui.dp(c, 6));
            list.addView(mt);
        }
        if (sel == null) {
            list.addView(hint(c, Tr.t("ui_select_for_events", "Select an element to add events to it (tap it on the canvas).")));
        } else {
            if (bodyInfo != null && !bodyInfo.equals(sel)) {
                TextView t = Ui.text(c, Tr.t("ui_shared_events", "Uses the events of") + ": " + bodyInfo, 12, Ui.ACCENT);
                t.setPadding(Ui.dp(c, 6), 0, 0, Ui.dp(c, 4));
                list.addView(t);
            }
            shown = 0;
            lastSec = null;
            for (Item it : items) {
                if (!(it.key.startsWith("b:") || it.key.startsWith("be:"))) continue;
                if (!all && !it.code && !pins.contains(it.key)) continue;
                if (it.key.startsWith("be:") && !it.section.equals(lastSec)) list.addView(Ui.sectionLabel(c, it.section));
                lastSec = it.section;
                list.addView(rowOf(c, it));
                shown++;
            }
            if (shown == 0) list.addView(hint(c, Tr.t("ev_none_element", "This element has no events yet. Use \"Add event\" to add one.")));
        }

        // inner elements of a UIHolder
        if (!uiNodes.isEmpty()) {
            list.addView(Ui.sectionLabel(c, Tr.t("ui_inner_events", "UI elements") + " · " + uiNodes.get(0)[5]));
            TextView codeHint = Ui.text(c, Tr.t("sv_ui_code_hint", "From code") + ": " + uiNodes.get(0)[0] + ".onClick(\"" + uiNodes.get(0)[1] + "\", runnable)  ·  " + uiNodes.get(0)[0] + "_" + uiNodes.get(0)[1] + ".setText(\"..\")", 11, Ui.TEXT_3);
            codeHint.setPadding(Ui.dp(c, 8), 0, Ui.dp(c, 8), Ui.dp(c, 4));
            list.addView(codeHint);
            for (String[] n : uiNodes) {
                String[] evs = n[3].split(",");
                View r = row(c, R.drawable.ic_s2_widgets, 0xFFFF9800, n[1] + "  (" + n[2] + ")", n[6], "1".equals(n[4]), v -> {
                    if (evs.length == 1) VisualScriptingDialog.showForUi(n[0], n[1], evs[0]);
                    else Dialogs.choose(c, n[1], evs, i -> VisualScriptingDialog.showForUi(n[0], n[1], evs[i]));
                });
                list.addView(r);
            }
        }

        // custom scripts: their own title and button
        list.addView(Ui.sectionLabel(c, Tr.t("ui_custom_scripts", "Custom scripts")));
        boolean ar = Ui.isRtl(c);
        for (String sc : scripts) {
            View r = row(c, R.drawable.ic_s2_blocks, 0xFF66BB6A, sc, ar ? "دوال ومتغيرات مشتركة للمشهد." : "Shared functions & variables for the scene.", true,
                    v -> VisualScriptingDialog.showFor(sc, false, true));
            r.setOnLongClickListener(v -> { scriptMenu(c, v, sc); return true; });
            list.addView(r);
        }
        LinearLayout addScript = Ui.button(c, R.drawable.ic_s2_add, Tr.t("addScript", "Add script"), false, v -> addScript(c));
        list.addView(addScript, Ui.margins(new LinearLayout.LayoutParams(-2, Ui.dp(c, 38)), c, 4, 6, 4, 0));
    }

    private View rowOf(Context c, Item it) {
        // opening an event keeps it in the list: emptying its blocks leaves it there, just without the dot
        View r = row(c, it.icon, it.color, it.title, it.desc, it.code, v -> {
            if (last != null) pin(c, (String) last[7], java.util.Collections.singleton(it.key));
            if (it.open != null) it.open.onClick(v);
        });
        if (it.longClick != null) {
            r.setOnLongClickListener(it.longClick);
            com.star4droid.star2d.ui.a11y.A11y.action(r, Tr.t("delete", "Delete"), () -> it.longClick.onLongClick(r));
        }
        if (it.tutTag != null) com.star4droid.star2d.ui.tutorial.Tut.tag(r, it.tutTag);
        if (it.off) {
            r.setAlpha(0.4f);
            r.setOnLongClickListener(null);
            r.setOnClickListener(v -> Ui.toast(c, Tr.t("multi_events_off", "Several elements are selected: only events they share (the same Script) can be edited.")));
        }
        return r;
    }

    private static TextView hint(Context c, String text) {
        TextView t = Ui.text(c, text, 13, Ui.TEXT_3);
        t.setPadding(Ui.dp(c, 6), Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 8));
        return t;
    }

    /** The events not in the list yet, in sections, with round checks; Add puts the picked ones in the list. */
    private void addEventsDialog(Context c) {
        if (last == null) return;
        final Object[] st = last;
        final String project = (String) st[7];
        java.util.Set<String> pins = pinned(c, project);
        ArrayList<Item> candidates = new ArrayList<>();
        for (Item it : items(c, st)) if (!it.code && !it.off && !pins.contains(it.key)) candidates.add(it);
        final java.util.LinkedHashSet<String> picked = new java.util.LinkedHashSet<>();

        final androidx.appcompat.app.AlertDialog d = new androidx.appcompat.app.AlertDialog.Builder(c).create();
        LinearLayout root = Ui.column(c);
        root.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(c, 16)));
        LinearLayout head = Ui.column(c);
        head.setPadding(Ui.dp(c, 16), Ui.dp(c, 14), Ui.dp(c, 16), Ui.dp(c, 8));
        head.addView(Ui.title(c, Tr.t("ev_add_title", "Add events")));
        TextView sub = Ui.text(c, Tr.t("ev_add_sub", "Events are moments in the game: a tap, a hit, every frame... Pick the ones you need; each opens its own blocks."), 12.5f, Ui.TEXT_3);
        sub.setPadding(0, Ui.dp(c, 4), 0, 0);
        head.addView(sub);
        root.addView(head, Ui.matchWrap());
        root.addView(Ui.divider(c));

        LinearLayout box = Ui.column(c);
        box.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8), Ui.dp(c, 8));
        ScrollView sv = new ScrollView(c);
        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout footer = Ui.row(c);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 12));
        footer.setBackgroundColor(Ui.SURFACE_2);
        TextView count = Ui.text(c, "", 13, Ui.TEXT_2);
        footer.addView(count, Ui.weight(1));
        LinearLayout cancel = Ui.button(c, 0, Tr.t("export_cancel", "Cancel"), false, v -> d.dismiss());
        LinearLayout ok = Ui.button(c, R.drawable.ic_s2_add, Tr.t("ev_add_btn", "Add"), true, null);
        footer.addView(cancel, new LinearLayout.LayoutParams(-2, Ui.dp(c, 42)));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-2, Ui.dp(c, 42));
        op.setMarginStart(Ui.dp(c, 10));
        footer.addView(ok, op);
        root.addView(footer, Ui.matchWrap());

        Runnable paint = () -> {
            count.setText(picked.isEmpty() ? Tr.t("ev_add_pick", "Pick events") : String.format(java.util.Locale.ROOT, Tr.t("ev_add_n", "%d picked"), picked.size()));
            ok.setEnabled(!picked.isEmpty());
            ok.setAlpha(picked.isEmpty() ? 0.45f : 1f);
        };
        if (candidates.isEmpty()) {
            TextView t = Ui.text(c, Tr.t("ev_add_all", "Every event is in the list already."), 14, Ui.TEXT_3);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(c, 40), 0, Ui.dp(c, 40));
            box.addView(t, Ui.matchWrap());
        }
        String sec = null;
        for (Item it : candidates) {
            if (!it.section.equals(sec)) {
                box.addView(Ui.sectionLabel(c, it.section));
                sec = it.section;
            }
            LinearLayout r = Ui.row(c);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 4), Ui.dp(c, 8));
            r.setMinimumHeight(Ui.dp(c, 56));
            r.setBackground(Ui.ripple(0, Ui.dp(c, 10)));
            android.widget.FrameLayout ic = new android.widget.FrameLayout(c);
            ic.setBackground(Ui.rounded((it.color & 0x00FFFFFF) | 0x2A000000, Ui.dp(c, 10)));
            ic.addView(Ui.smallIcon(c, it.icon, it.color, 20), new android.widget.FrameLayout.LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20), Gravity.CENTER));
            r.addView(ic, new LinearLayout.LayoutParams(Ui.dp(c, 38), Ui.dp(c, 38)));
            LinearLayout tx = Ui.column(c);
            tx.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 6), 0);
            TextView ti = Ui.text(c, it.title, 14.5f, Ui.TEXT);
            ti.setTypeface(Typeface.DEFAULT_BOLD);
            tx.addView(ti);
            tx.addView(Ui.text(c, it.desc, 12, Ui.TEXT_3));
            r.addView(tx, Ui.weight(1));
            ImageView check = new ImageView(c);
            check.setPadding(Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8), Ui.dp(c, 8));
            check.setImageResource(R.drawable.flm_circle);
            check.setImageTintList(tint(Ui.TEXT_3));
            r.addView(check, new LinearLayout.LayoutParams(Ui.dp(c, 42), Ui.dp(c, 42)));
            View.OnClickListener toggle = v -> {
                boolean on = !picked.remove(it.key);
                if (on) picked.add(it.key);
                check.setImageResource(on ? R.drawable.flm_checkmark_circle_filled : R.drawable.flm_circle);
                check.setImageTintList(tint(on ? Ui.ACCENT : Ui.TEXT_3));
                check.setScaleX(0.8f);
                check.setScaleY(0.8f);
                check.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
                paint.run();
            };
            r.setOnClickListener(toggle);
            check.setOnClickListener(toggle);
            box.addView(r, Ui.matchWrap());
        }
        ok.setOnClickListener(v -> {
            if (picked.isEmpty()) return;
            pin(c, project, picked);
            d.dismiss();
            // one event: open it right away
            if (picked.size() == 1) for (Item it : candidates) if (picked.contains(it.key) && it.open != null) { it.open.onClick(v); break; }
            refresh();
        });
        paint.run();

        d.setView(root);
        d.setOnShowListener(x -> {
            android.view.Window w = d.getWindow();
            if (w == null) return;
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            boolean land = Ui.isLandscape(c);
            int width = land ? Math.min(dm.widthPixels - Ui.dp(c, 48), Ui.dp(c, 600)) : dm.widthPixels - Ui.dp(c, 24);
            int height = Math.min(dm.heightPixels - Ui.dp(c, 40), Ui.dp(c, land ? 480 : 660));
            w.setLayout(width, height);
            android.view.ViewGroup.LayoutParams rp = root.getLayoutParams();
            if (rp != null) { rp.height = android.view.ViewGroup.LayoutParams.MATCH_PARENT; root.setLayoutParams(rp); }
        });
        d.show();
    }

    private View row(Context c, int icon, int color, String title, String sub, boolean hasCode, View.OnClickListener l) {
        TextView dot = Ui.text(c, hasCode ? "●" : "", 12, Ui.SUCCESS);
        dot.setPadding(Ui.dp(c, 6), 0, Ui.dp(c, 6), 0);
        if (hasCode) dot.setContentDescription(Tr.t("a11y_has_blocks", "has blocks"));
        ImageView open = Ui.smallIcon(c, R.drawable.ic_s2_chevron_right, Ui.TEXT_3, 20);
        open.setScaleX(Ui.isRtl(c) ? -1 : 1);
        LinearLayout r = PanelHost.listRow(c, icon, color, title, sub, dot, open);
        ((TextView) ((LinearLayout) r.getChildAt(1)).getChildAt(0)).setTypeface(Typeface.DEFAULT_BOLD);
        r.setOnClickListener(l);
        return r;
    }

    private void scriptMenu(Context c, View anchor, String name) {
        com.star4droid.star2d.ui.IconPopupMenu m = new com.star4droid.star2d.ui.IconPopupMenu(c, anchor);
        m.icon(1, R.drawable.ic_s2_open_in_new).icon(2, R.drawable.ic_s2_delete, true);
        m.getMenu().add(0, 1, 0, Tr.t("open", "Open"));
        m.getMenu().add(0, 2, 1, Tr.t("delete", "Delete"));
        m.setOnMenuItemClickListener(it -> {
            if (it.getItemId() == 1) VisualScriptingDialog.showFor(name, false, true);
            else Dialogs.confirm(c, Tr.t("delete", "Delete"), name + "\n" + Tr.t("areYouSure", "Are you sure?"), Tr.t("delete", "Delete"),
                    () -> Bridge.gl(() -> {
                        String path = Bridge.editor().getProject().get("scripts") + name;
                        Gdx.files.absolute(path + ".java").delete();
                        Gdx.files.absolute(path + ".visual").delete();
                        Ui.ui(this::refresh);
                    }));
            return true;
        });
        m.show();
    }

    private void addScript(Context c) {
        Dialogs.input(c, Tr.t("addScript", "Add script"), Tr.t("name", "Name"), "Example", v -> {
            String e = Dialogs.checkName(v);
            if (e != null) return e;
            if (v.equals("Body Script")) return Tr.t("notAllowedName", "Not allowed name");
            return null;
        }, name -> Bridge.query(() -> {
            FileHandle path = Gdx.files.absolute(Bridge.editor().getProject().get("scripts") + name + ".java");
            if (path.exists()) return Tr.t("scriptNameConflict", "A script with this name already exists");
            path.writeString("", false);
            return null;
        }, err -> {
            if (err != null) Ui.toast(c, err);
            refresh();
        }));
    }

    static ColorStateList tint(int c) { return ColorStateList.valueOf(c); }
}
