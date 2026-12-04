package com.star4droid.star2d.ui.panels;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.editor.Hierarchy;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.items.Editor3DItem;
import com.star4droid.star2d.editor.items.EditorItem;
import com.star4droid.star2d.editor.three.PartActions;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Bridge;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.template.d3.ModelParts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

/**
 * The "parent" chooser: the scene's elements as a tree, with the parts (nodes) of imported 3D models under their element,
 * so an element can hang on one part of a model (a sword in a hand). The element itself and everything inside it are
 * left out (no cycles). The tree scrolls both ways (deep trees and long names).
 */
public final class ParentPicker {
    private ParentPicker() {}

    /** One row: an element ({@code node} null) or a part of the model element {@code element}. */
    public static final class Row {
        public String element, node, label, type;
        public int depth;
        public final ArrayList<Row> kids = new ArrayList<>();
        Row up;
        boolean open;
    }

    public interface Picked { void on(String parent, String node); }

    /** GL thread: the tree for the selected element {@code self}. */
    public static ArrayList<Row> build(String self) {
        ArrayList<Row> roots = new ArrayList<>();
        LibgdxEditor ed = Bridge.editor();
        if (ed == null) return roots;
        HashMap<String, PropertySet<String, Object>> byName = new HashMap<>();
        ArrayList<PropertySet<String, Object>> order = new ArrayList<>();
        HashMap<String, Actor> actors = new HashMap<>();
        HashMap<String, String> types = new HashMap<>();
        for (Actor a : ed.getActors()) {
            if (!(a instanceof EditorItem)) continue;
            PropertySet<String, Object> ps = PropertySet.getPropertySet(a);
            if (ps == null || !ps.containsKey("name")) continue;
            String n = ps.getString("name");
            byName.put(n, ps);
            order.add(ps);
            actors.put(n, a);
            String t;
            try { t = ((EditorItem) a).getTypeName(); } catch (Throwable e) { t = a.getClass().getSimpleName(); }
            types.put(n, t);
        }
        java.util.Collections.sort(order, (x, y) -> Float.compare(Bridge.num(x.getString("z")), Bridge.num(y.getString("z"))));
        HashSet<String> seen = new HashSet<>();
        for (PropertySet<String, Object> ps : order) {
            String p = ps.getString("parent");
            if (!p.isEmpty() && byName.containsKey(p)) continue;
            add(ed, ps, null, 0, order, actors, types, self, roots, seen);
        }
        return roots;
    }

    private static void add(LibgdxEditor ed, PropertySet<String, Object> ps, Row up, int depth, List<PropertySet<String, Object>> all,
                            HashMap<String, Actor> actors, HashMap<String, String> types, String self, ArrayList<Row> out, HashSet<String> seen) {
        String name = ps.getString("name");
        if (!seen.add(name)) return;
        if (name.equals(self) || (self != null && Hierarchy.isSelfOrDescendant(ed, name, self))) return; // not itself, not inside itself
        if ("LIGHT".equals(String.valueOf(ps.get("TYPE")))) return; // a 2D light can't be a parent
        Row r = new Row();
        r.element = name;
        r.label = name;
        r.type = types.get(name);
        r.depth = depth;
        r.up = up;
        r.open = true;
        out.add(r);
        // the parts of an imported model, under its element (closed at first: a rig has hundreds of bones)
        Actor a = actors.get(name);
        if (a instanceof Editor3DItem && PartActions.isModel((Editor3DItem) a)) {
            Editor3DItem it = (Editor3DItem) a;
            if (it.obj != null && it.obj.instance != null) {
                ModelParts mp = ModelParts.parse(ps.getString(PartActions.KEY));
                for (Node n : it.obj.instance.nodes) parts(r, name, n, depth + 1, mp, r.kids);
            }
            // a model made of one single part has nothing to pick apart
            if (r.kids.size() == 1 && r.kids.get(0).kids.isEmpty() && it.obj.instance.nodes.size == 1) r.kids.clear();
        }
        for (PropertySet<String, Object> c : all)
            if (name.equals(c.getString("parent"))) add(ed, c, r, depth + 1, all, actors, types, self, r.kids, seen);
    }

    private static void parts(Row up, String owner, Node n, int depth, ModelParts mp, ArrayList<Row> out) {
        ModelParts.Part p = n.id == null ? null : mp.get(n.id);
        if (p != null && p.del) return;
        if (n.id == null || n.id.isEmpty()) { // a node without a name: its children take its place
            for (int k = 0; k < n.getChildCount(); k++) parts(up, owner, n.getChild(k), depth, mp, out);
            return;
        }
        Row r = new Row();
        r.element = owner;
        r.node = n.id;
        r.label = mp.label(n.id);
        r.type = "Part";
        r.depth = depth;
        r.up = up;
        out.add(r);
        for (int k = 0; k < n.getChildCount(); k++) parts(r, owner, n.getChild(k), depth + 1, mp, r.kids);
    }

    // ------------------------------------------------------------ dialog

    public static void show(Context c, String title, ArrayList<Row> roots, String curParent, String curNode, Picked picked) {
        // open the way to the current choice
        Row cur = find(roots, curParent, curNode == null || curNode.isEmpty() ? null : curNode);
        for (Row r = cur == null ? null : cur.up; r != null; r = r.up) r.open = true;

        LinearLayout box = Ui.column(c);
        box.setPadding(Ui.dp(c, 12), Ui.dp(c, 4), Ui.dp(c, 12), 0);
        EditText search = Ui.input(c, "", Tr.t("pp_search", "Search elements and parts"));
        box.addView(search, Ui.matchWrap());

        LinearLayout list = Ui.column(c);
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setFillViewport(true);
        hs.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView vs = new ScrollView(c);
        vs.setFillViewport(true);
        vs.addView(hs, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        // a list that grows with its rows, never taller than the room (the dialog itself is fitted to the screen)
        box.addView(vs, Ui.shrinkable(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog[] d = new AlertDialog[1];
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.removeAllViews();
            String q = search.getText().toString().trim().toLowerCase();
            list.addView(row(c, null, 0, "— " + Tr.t("ui_none", "None"), false, false, curParent == null || curParent.isEmpty(), null, () -> {
                d[0].dismiss();
                picked.on("", "");
            }));
            if (q.isEmpty()) {
                for (Row r : roots) addRows(c, r, list, curParent, curNode, fill, d, picked);
            } else {
                ArrayList<Row> hits = new ArrayList<>();
                match(roots, q, hits);
                for (Row r : hits) list.addView(row(c, r, 0, path(r), false, false, same(r, curParent, curNode), null, () -> { d[0].dismiss(); picked.on(r.element, r.node == null ? "" : r.node); }));
                if (hits.isEmpty()) {
                    TextView none = Ui.text(c, Tr.t("pp_nothing", "Nothing matches"), 13, Ui.TEXT_3);
                    none.setPadding(Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14));
                    list.addView(none);
                }
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int e) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int e) {}
            @Override public void afterTextChanged(Editable s) { fill[0].run(); }
        });
        d[0] = new AlertDialog.Builder(c).setTitle(title).setView(box).setNegativeButton(Tr.t("cancel", "Cancel"), null).create();
        fill[0].run();
        d[0].show();
        Ui.fitDialog(d[0]);
        // the current choice in view
        if (cur != null) list.post(() -> {
            for (int i = 0; i < list.getChildCount(); i++) {
                View v = list.getChildAt(i);
                if (v.getTag() == cur) { vs.scrollTo(0, Math.max(0, v.getTop() - Ui.dp(c, 60))); break; }
            }
        });
    }

    private static void addRows(Context c, Row r, LinearLayout list, String curParent, String curNode, Runnable[] fill, AlertDialog[] d, Picked picked) {
        boolean has = !r.kids.isEmpty();
        list.addView(row(c, r, r.depth, r.label, has, r.open, same(r, curParent, curNode), has ? () -> { r.open = !r.open; fill[0].run(); } : null,
                () -> { d[0].dismiss(); picked.on(r.element, r.node == null ? "" : r.node); }));
        if (has && r.open) for (Row k : r.kids) addRows(c, k, list, curParent, curNode, fill, d, picked);
    }

    private static View row(Context c, Row r, int depth, String label, boolean hasKids, boolean open, boolean current, Runnable toggle, Runnable pick) {
        LinearLayout row = Ui.row(c);
        row.setTag(r);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumWidth(Ui.dp(c, 260));
        row.setPadding(Ui.dp(c, 4 + 18 * depth), 0, Ui.dp(c, 14), 0);
        row.setBackground(current ? Ui.rounded(0x332F81F7, Ui.dp(c, 8)) : Ui.ripple(0x22FFFFFF, Ui.dp(c, 8)));
        // open / close arrow (or the same room, so the names line up)
        ImageView arrow = new ImageView(c);
        if (hasKids) {
            arrow.setImageResource(R.drawable.ic_s2_chevron_right);
            arrow.setRotation(open ? 90 : 0);
            arrow.setImageTintList(ColorStateList.valueOf(Ui.TEXT_2));
            arrow.setPadding(Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6), Ui.dp(c, 6));
            arrow.setOnClickListener(v -> toggle.run());
        }
        row.addView(arrow, new LinearLayout.LayoutParams(Ui.dp(c, 32), Ui.dp(c, 32)));
        boolean part = r != null && r.node != null;
        if (r != null) {
            ImageView ic = new ImageView(c);
            ic.setImageResource(part ? R.drawable.ic_s2_link : R.drawable.ic_s2_layers);
            ic.setImageTintList(ColorStateList.valueOf(part ? 0xFFFFB74D : Ui.TEXT_3));
            row.addView(ic, new LinearLayout.LayoutParams(Ui.dp(c, 18), Ui.dp(c, 18)));
        }
        TextView t = Ui.text(c, label, 14, part ? 0xFFFFCC80 : Ui.TEXT);
        t.setSingleLine(true);
        if (current) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(c, 8), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> pick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 42));
        lp.topMargin = Ui.dp(c, 2);
        row.setLayoutParams(lp);
        return row;
    }

    private static boolean same(Row r, String parent, String node) {
        if (r == null || parent == null || !parent.equals(r.element)) return false;
        String n = node == null ? "" : node;
        return r.node == null ? n.isEmpty() : r.node.equals(n);
    }

    private static Row find(List<Row> rows, String parent, String node) {
        if (parent == null || parent.isEmpty()) return null;
        for (Row r : rows) {
            if (r.element.equals(parent) && (node == null ? r.node == null : node.equals(r.node))) return r;
            Row k = find(r.kids, parent, node);
            if (k != null) return k;
        }
        return null;
    }

    private static void match(List<Row> rows, String q, ArrayList<Row> out) {
        for (Row r : rows) {
            if (r.label.toLowerCase().contains(q) || (r.node != null && r.node.toLowerCase().contains(q))) out.add(r);
            match(r.kids, q, out);
        }
    }

    /** "car / body / wheel" for search results. */
    private static String path(Row r) {
        StringBuilder sb = new StringBuilder(r.label);
        for (Row u = r.up; u != null; u = u.up) sb.insert(0, u.label + "  /  ");
        return sb.toString();
    }
}
