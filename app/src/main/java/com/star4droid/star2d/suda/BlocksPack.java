package com.star4droid.star2d.suda;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;
import com.star4droid.star2d.ui.blocks.BlockModel;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Blocks Store packages: custom blocks (made in the Block creator or added by Claude) and whole block sections,
 * in the same format as the user's library files (Nodes/nodes.json for action / C blocks, Nodes/blocks.json for
 * value blocks). The zip holds one {@link #ENTRY}: {"format":1,"nodes":[sections],"blocks":[sections]}.
 */
public final class BlocksPack {
    private BlocksPack() {}

    public static final String KIND = "blocks";
    static final String ENTRY = "star3d_blocks.json";

    /** One custom block of the library. */
    public static final class Item {
        public final String section, title;
        public final boolean value;   // a value block (blocks.json) or an action / C block (nodes.json)
        public final JsonObject json;
        Item(String section, String title, boolean value, JsonObject json) { this.section = section; this.title = title; this.value = value; this.json = json; }
    }

    static File nodesFile(Context c) { return new File(c.getExternalFilesDir(null), "Nodes/nodes.json"); }
    static File blocksFile(Context c) { return new File(c.getExternalFilesDir(null), "Nodes/blocks.json"); }

    static String str(JsonObject o, String k, String def) {
        try {
            JsonElement e = o.get(k);
            return e == null || e.isJsonNull() ? def : e.getAsString();
        } catch (Exception ex) {
            return def;
        }
    }

    static JsonArray readArray(File f) {
        try {
            if (f.exists()) {
                JsonElement e = JsonParser.parseString(BlockModel.read(f));
                if (e.isJsonArray()) return e.getAsJsonArray();
            }
        } catch (Exception ignored) {}
        return new JsonArray();
    }

    /** The name shown for a block: its creator label, else its title / name. */
    static String titleOf(JsonObject n) {
        try {
            if (n.has("s2")) {
                String l = str(n.getAsJsonObject("s2"), "label", "");
                if (!l.isEmpty()) return l;
            }
        } catch (Exception ignored) {}
        String t = str(n, "title", "");
        return t.isEmpty() ? str(n, "name", "custom") : t;
    }

    /** Every block of the given section arrays (nodes first, then value blocks), grouped by section in order. */
    static LinkedHashMap<String, List<Item>> group(JsonArray nodes, JsonArray values) {
        LinkedHashMap<String, List<Item>> out = new LinkedHashMap<>();
        for (int pass = 0; pass < 2; pass++) {
            JsonArray secs = pass == 0 ? nodes : values;
            String key = pass == 0 ? "nodes" : "blocks";
            if (secs == null) continue;
            for (JsonElement se : secs) {
                if (!se.isJsonObject()) continue;
                JsonObject s = se.getAsJsonObject();
                if (!s.has(key) || !s.get(key).isJsonArray()) continue;
                String sec = str(s, "name", "Custom");
                for (JsonElement ne : s.getAsJsonArray(key)) {
                    if (!ne.isJsonObject()) continue;
                    JsonObject n = ne.getAsJsonObject();
                    if (!n.has("code")) continue;
                    List<Item> l = out.get(sec);
                    if (l == null) out.put(sec, l = new ArrayList<>());
                    l.add(new Item(sec, titleOf(n), pass == 1, n));
                }
            }
        }
        return out;
    }

    public static LinkedHashMap<String, List<Item>> local(Context c) {
        return group(readArray(nodesFile(c)), readArray(blocksFile(c)));
    }

    /** The package JSON of the chosen blocks; each section keeps its own settings (scene type...) from the library. */
    static JsonObject build(Context c, List<Item> chosen) {
        JsonObject pack = new JsonObject();
        pack.addProperty("format", 1);
        pack.addProperty("engine", com.star4droid.star2d.evo.BuildConfig.VERSION_NAME);
        for (int pass = 0; pass < 2; pass++) {
            boolean value = pass == 1;
            String key = value ? "blocks" : "nodes";
            JsonArray lib = readArray(value ? blocksFile(c) : nodesFile(c));
            LinkedHashMap<String, JsonObject> secs = new LinkedHashMap<>();
            for (Item it : chosen) {
                if (it.value != value) continue;
                JsonObject s = secs.get(it.section);
                if (s == null) {
                    s = new JsonObject();
                    for (JsonElement se : lib) // section-level settings, without its block list
                        if (se.isJsonObject() && str(se.getAsJsonObject(), "name", "").equals(it.section))
                            for (Map.Entry<String, JsonElement> e : se.getAsJsonObject().entrySet())
                                if (!e.getKey().equals(key)) s.add(e.getKey(), e.getValue().deepCopy());
                    s.addProperty("name", it.section);
                    s.add(key, new JsonArray());
                    secs.put(it.section, s);
                }
                s.getAsJsonArray(key).add(it.json.deepCopy());
            }
            JsonArray arr = new JsonArray();
            for (JsonObject s : secs.values()) arr.add(s);
            pack.add(key, arr);
        }
        return pack;
    }

    static void zip(JsonObject pack, File zip) throws Exception {
        zip.getParentFile().mkdirs();
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(zip))) {
            z.putNextEntry(new ZipEntry(ENTRY));
            z.write(new GsonBuilder().setPrettyPrinting().create().toJson(pack).getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }
    }

    /** Reads a downloaded package; throws when it is not a blocks package. */
    static JsonObject read(File zip) throws Exception {
        try (ZipInputStream z = new ZipInputStream(new FileInputStream(zip))) {
            ZipEntry e;
            while ((e = z.getNextEntry()) != null) {
                if (!ENTRY.equals(e.getName())) continue;
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[16 * 1024];
                int n;
                long total = 0;
                while ((n = z.read(buf)) > 0) {
                    total += n;
                    if (total > 8L * 1024 * 1024) throw new java.io.IOException("too large");
                    b.write(buf, 0, n);
                }
                JsonObject o = JsonParser.parseString(b.toString("UTF-8")).getAsJsonObject();
                if (!group(arr(o, "nodes"), arr(o, "blocks")).isEmpty()) return o;
            }
        }
        throw new java.io.IOException(Tr.t("bs_bad_pack", "This package has no blocks."));
    }

    static JsonArray arr(JsonObject o, String k) {
        try { return o.getAsJsonArray(k); } catch (Exception e) { return new JsonArray(); }
    }

    /**
     * Adds the package's blocks to the user's library (same section name = same palette category).
     * A block already there (same section, title and code) is skipped. Returns {added, skipped}.
     */
    static int[] install(Context c, JsonObject pack) throws Exception {
        int added = 0, skipped = 0;
        for (int pass = 0; pass < 2; pass++) {
            boolean value = pass == 1;
            String key = value ? "blocks" : "nodes";
            JsonArray in = arr(pack, key);
            if (in.size() == 0) continue;
            File f = value ? blocksFile(c) : nodesFile(c);
            JsonArray lib = readArray(f);
            for (JsonElement se : in) {
                if (!se.isJsonObject()) continue;
                JsonObject s = se.getAsJsonObject();
                if (!s.has(key) || !s.get(key).isJsonArray()) continue;
                String name = str(s, "name", "Custom").trim();
                if (name.isEmpty()) name = "Custom";
                JsonObject target = null;
                for (JsonElement le : lib)
                    if (le.isJsonObject() && str(le.getAsJsonObject(), "name", "").equals(name)) { target = le.getAsJsonObject(); break; }
                if (target == null) {
                    target = new JsonObject();
                    for (Map.Entry<String, JsonElement> e : s.entrySet()) if (!e.getKey().equals(key)) target.add(e.getKey(), e.getValue().deepCopy());
                    target.addProperty("name", name);
                    lib.add(target);
                }
                if (!target.has(key) || !target.get(key).isJsonArray()) target.add(key, new JsonArray());
                JsonArray blocks = target.getAsJsonArray(key);
                for (JsonElement ne : s.getAsJsonArray(key)) {
                    if (!ne.isJsonObject() || !ne.getAsJsonObject().has("code")) continue;
                    JsonObject n = ne.getAsJsonObject();
                    boolean dup = false;
                    for (JsonElement oe : blocks)
                        if (oe.isJsonObject() && titleOf(oe.getAsJsonObject()).equals(titleOf(n))
                                && str(oe.getAsJsonObject(), "code", "").equals(str(n, "code", ""))) { dup = true; break; }
                    if (dup) { skipped++; continue; }
                    blocks.add(n.deepCopy());
                    added++;
                }
            }
            BlockModel.write(f, new GsonBuilder().setPrettyPrinting().create().toJson(lib));
        }
        com.star4droid.star2d.ui.blocks.BlockCatalog.reload(c);
        return new int[]{added, skipped};
    }

    // ------------------------------------------------------------ choosing what to share

    public interface Chosen { void on(List<Item> items, String suggestedName); }

    /** A checklist of the library: a section's box picks the whole section, or pick single blocks. */
    public static void choose(Activity a, Chosen done) {
        LinkedHashMap<String, List<Item>> lib = local(a);
        if (lib.isEmpty()) {
            Ui.fitDialog(new AlertDialog.Builder(a).setTitle(Tr.t("bs_choose", "Choose blocks"))
                    .setMessage(Tr.t("bs_no_blocks", "You have no custom blocks yet. Make some in the Block creator (in the blocks editor), then share them here."))
                    .setPositiveButton(Tr.t("ok", "OK"), null).show());
            return;
        }
        LinearLayout col = Ui.column(a);
        col.setPadding(Ui.dp(a, 16), Ui.dp(a, 4), Ui.dp(a, 16), Ui.dp(a, 4));
        TextView hint = Ui.text(a, Tr.t("bs_choose_hint", "Tick a section to share all of it, or tick single blocks."), 12.5f, Ui.TEXT_3);
        col.addView(hint, Ui.matchWrap());
        final LinkedHashMap<CheckBox, Item> boxes = new LinkedHashMap<>();
        for (Map.Entry<String, List<Item>> e : lib.entrySet()) {
            CheckBox sec = box(a, e.getKey() + "  (" + e.getValue().size() + ")", true);
            col.addView(sec, Ui.margins(Ui.matchWrap(), a, 0, 10, 0, 0));
            final List<CheckBox> kids = new ArrayList<>();
            for (Item it : e.getValue()) {
                CheckBox cb = box(a, it.title + (it.value ? "  [" + Tr.t("bs_value", "value") + "]" : ""), false);
                LinearLayout.LayoutParams lp = Ui.matchWrap();
                lp.setMarginStart(Ui.dp(a, 26));
                col.addView(cb, lp);
                kids.add(cb);
                boxes.put(cb, it);
                cb.setOnCheckedChangeListener((v, on) -> {
                    boolean all = true;
                    for (CheckBox k : kids) all &= k.isChecked();
                    sec.setTag(Boolean.TRUE); // internal update, not a click on the section
                    sec.setChecked(all);
                    sec.setTag(null);
                });
            }
            sec.setOnCheckedChangeListener((v, on) -> {
                if (sec.getTag() != null) return;
                for (CheckBox k : kids) k.setChecked(on);
            });
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(a);
        sv.addView(col);
        Ui.fitDialog(new AlertDialog.Builder(a).setTitle(Tr.t("bs_choose", "Choose blocks")).setView(sv)
                .setPositiveButton(Tr.t("ok", "OK"), (d, w) -> {
                    List<Item> out = new ArrayList<>();
                    LinkedHashMap<String, Integer> perSection = new LinkedHashMap<>();
                    for (Map.Entry<CheckBox, Item> b : boxes.entrySet())
                        if (b.getKey().isChecked()) {
                            out.add(b.getValue());
                            Integer n = perSection.get(b.getValue().section);
                            perSection.put(b.getValue().section, n == null ? 1 : n + 1);
                        }
                    if (out.isEmpty()) { Ui.toast(a, Tr.t("bs_none_chosen", "Choose at least one block.")); return; }
                    String name = out.size() == 1 ? out.get(0).title : perSection.size() == 1 ? perSection.keySet().iterator().next() : "";
                    done.on(out, name);
                })
                .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
    }

    private static CheckBox box(Context a, String text, boolean bold) {
        CheckBox cb = new CheckBox(a);
        cb.setText(text);
        cb.setTextColor(bold ? Ui.TEXT : Ui.TEXT_2);
        cb.setTextSize(bold ? 14.5f : 13.5f);
        if (bold) cb.setTypeface(Typeface.DEFAULT_BOLD);
        cb.setButtonTintList(ColorStateList.valueOf(Ui.ACCENT));
        return cb;
    }

    /** "3 blocks in 2 sections" for the edit screen. */
    static String summary(List<Item> items) {
        java.util.HashSet<String> secs = new java.util.HashSet<>();
        for (Item it : items) secs.add(it.section);
        return String.format(Locale.US, Tr.t("bs_summary", "%1$d block(s) in %2$d section(s)"), items.size(), secs.size());
    }

    /** The list of a package's sections and blocks, for the "Add to my blocks" confirmation. */
    static String describe(JsonObject pack) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, List<Item>> e : group(arr(pack, "nodes"), arr(pack, "blocks")).entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.getKey()).append(":\n");
            for (Item it : e.getValue()) sb.append("   - ").append(it.title).append('\n');
        }
        return sb.toString().trim();
    }
}
