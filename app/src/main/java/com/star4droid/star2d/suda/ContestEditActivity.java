package com.star4droid.star2d.suda;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.FlowRow;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Moderators: create or edit a contest. Title, banner (upload a picture or paste a link, copy its link), colour, start and
 * end, games per person, prizes (any number, or none), payment methods (typed once, then picked from the saved list),
 * description and rules.
 */
public class ContestEditActivity extends Activity {
    private static final int REQ_BANNER = 71;
    private long id;
    private JsonObject src;
    private EditText title, desc, rules, maxEntries, bannerUrl;
    private long startMs, endMs;
    private TextView startBtn, endBtn;
    private String color = "#16A34A";
    private File bannerFile;
    private boolean removeBanner;
    private ImageView bannerPreview;
    private final List<String[]> prizes = new ArrayList<>();
    private final List<String[]> methods = new ArrayList<>();
    private LinearLayout prizesBox, methodsBox, colors;
    private TextView saveBtn;
    private boolean saving;
    private static final String[] COLORS = {"#16A34A", "#2563EB", "#7C3AED", "#DB2777", "#EA580C", "#CA8A04", "#0891B2", "#475569"};

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        String json = getIntent().getStringExtra("json");
        if (json != null) src = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        id = src == null ? 0 : (long) Suda3D.num(src, "id", 0);

        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        saveBtn = Ui.text(this, Tr.t("save", "Save"), 14, 0xFFFFFFFF);
        saveBtn.setTypeface(Typeface.DEFAULT_BOLD);
        saveBtn.setPadding(Ui.dp(this, 16), Ui.dp(this, 7), Ui.dp(this, 16), Ui.dp(this, 7));
        saveBtn.setBackground(Ui.rounded(Ui.ACCENT, Ui.dp(this, 16)));
        saveBtn.setOnClickListener(v -> save());
        root.addView(SudaUi.topBar(this, id > 0 ? Tr.t("ct_edit", "Edit contest") : Tr.t("ct_new", "New contest"), SudaUi.busyWrap(saveBtn)), Ui.matchWrap());

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 40));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        // title
        col.addView(label(Tr.t("ct_f_title", "Title")));
        title = Ui.input(this, src == null ? "" : Suda3D.str(src, "title"), Tr.t("ct_f_title_hint", "e.g. Winter Game Jam"));
        col.addView(title, Ui.matchWrap());

        // banner
        col.addView(label(Tr.t("ct_f_banner", "Banner")));
        FrameLayout pv = new FrameLayout(this) {
            @Override protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec((int) (MeasureSpec.getSize(w) / 2.6f), MeasureSpec.EXACTLY)); }
        };
        pv.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 14), Ui.BORDER, 1));
        pv.setClipToOutline(true);
        pv.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        bannerPreview = new ImageView(this);
        bannerPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pv.addView(bannerPreview, new FrameLayout.LayoutParams(-1, -1));
        col.addView(pv, Ui.matchWrap());
        String link = src == null ? "" : Suda3D.str(src, "banner");
        if (!link.isEmpty()) Glide.with(this).load(link).centerCrop().into(bannerPreview);
        FlowRow bb = new FlowRow(this, 8, 8).centered(false);
        bb.addView(Ui.button(this, R.drawable.ic_s2_image, Tr.t("ct_upload_banner", "Upload picture"), false,
                v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), REQ_BANNER)));
        bb.addView(Ui.button(this, R.drawable.ic_s2_copy, Tr.t("ct_copy_banner", "Copy banner link"), false, v -> {
            String l = src == null ? "" : Suda3D.str(src, "banner");
            if (l.isEmpty()) l = bannerUrl.getText().toString().trim();
            if (l.isEmpty()) { Ui.toast(this, Tr.t("ct_no_banner", "There is no banner link yet.")); return; }
            ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("banner", l));
            Ui.toast(this, Tr.t("pf_link_copied", "Copied"));
        }));
        bb.addView(Ui.button(this, R.drawable.ic_s2_delete, Tr.t("ct_remove_banner", "Remove"), false, v -> {
            removeBanner = true; bannerFile = null; bannerUrl.setText(""); bannerPreview.setImageDrawable(null);
        }));
        col.addView(bb, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
        bannerUrl = Ui.input(this, src == null ? "" : Suda3D.str(src, "banner_url"), Tr.t("ct_banner_url", "...or paste a picture link (https://)"));
        bannerUrl.setTextDirection(View.TEXT_DIRECTION_LTR);
        bannerUrl.setSingleLine(true);
        bannerUrl.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        col.addView(bannerUrl, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));

        // colour
        col.addView(label(Tr.t("ct_f_color", "Colour")));
        colors = Ui.row(this);
        if (src != null && !Suda3D.str(src, "color").isEmpty()) color = Suda3D.str(src, "color");
        paintColors();
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(colors);
        col.addView(hs, Ui.matchWrap());

        // times
        Calendar cal = Calendar.getInstance();
        startMs = src == null ? roundHour(cal.getTimeInMillis() + 3600_000L) : SudaUi.parseTime(Suda3D.str(src, "starts_at"));
        endMs = src == null ? startMs + 7L * 86400_000L : SudaUi.parseTime(Suda3D.str(src, "ends_at"));
        col.addView(label(Tr.t("ct_f_start", "Start")));
        startBtn = timeButton(true);
        col.addView(startBtn, Ui.matchWrap());
        col.addView(label(Tr.t("ct_f_end", "End of entries")));
        endBtn = timeButton(false);
        col.addView(endBtn, Ui.matchWrap());

        // games per person
        col.addView(label(Tr.t("ct_f_max", "Games per person")));
        maxEntries = Ui.input(this, src == null ? "1" : String.valueOf((int) Suda3D.num(src, "max_entries", 1)), "1");
        maxEntries.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        col.addView(maxEntries, Ui.matchWrap());

        // prizes
        col.addView(label(Tr.t("ct_f_prizes", "Prizes (leave empty for none)")));
        prizesBox = Ui.column(this);
        col.addView(prizesBox, Ui.matchWrap());
        if (src != null && src.has("prizes") && src.get("prizes").isJsonArray())
            for (JsonElement e : src.getAsJsonArray("prizes")) prizes.add(new String[]{String.valueOf((int) Suda3D.num(e.getAsJsonObject(), "place", 0)), Suda3D.str(e.getAsJsonObject(), "title")});
        paintPrizes();
        col.addView(Ui.button(this, R.drawable.ic_s2_add, Tr.t("ct_add_prize", "Add a prize"), false, v -> {
            prizes.add(new String[]{String.valueOf(prizes.size() + 1), ""});
            paintPrizes();
        }), Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 8, 0, 0));

        // payment methods
        col.addView(label(Tr.t("ct_payment", "Prize payment methods")));
        methodsBox = Ui.column(this);
        col.addView(methodsBox, Ui.matchWrap());
        if (src != null && src.has("payment_methods") && src.get("payment_methods").isJsonArray())
            for (JsonElement e : src.getAsJsonArray("payment_methods")) methods.add(new String[]{Suda3D.str(e.getAsJsonObject(), "name"), Suda3D.str(e.getAsJsonObject(), "details")});
        paintMethods();
        FlowRow mb = new FlowRow(this, 8, 8).centered(false);
        mb.addView(Ui.button(this, R.drawable.ic_s2_add, Tr.t("ct_add_method", "Add a method"), false, v -> methodDialog(null)));
        mb.addView(Ui.button(this, R.drawable.ic_s2_wallet, Tr.t("ct_saved_methods", "From the saved list"), false, v -> savedMethods()));
        col.addView(mb, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));

        // texts
        col.addView(label(Tr.t("ct_about", "About")));
        desc = Ui.input(this, src == null ? "" : Suda3D.str(src, "description"), Tr.t("ct_f_desc_hint", "Theme, what to make, how it is judged..."));
        desc.setSingleLine(false);
        desc.setMinLines(4);
        desc.setGravity(Gravity.TOP);
        col.addView(desc, Ui.matchWrap());
        col.addView(label(Tr.t("ct_rules", "Rules")));
        rules = Ui.input(this, src == null ? "" : Suda3D.str(src, "rules"), Tr.t("ct_f_rules_hint", "Who can take part, what is not allowed..."));
        rules.setSingleLine(false);
        rules.setMinLines(4);
        rules.setGravity(Gravity.TOP);
        col.addView(rules, Ui.matchWrap());
        SudaUi.setup(this, root);
    }

    private TextView label(String s) {
        TextView t = Ui.text(this, s, 13, Ui.TEXT_2);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(this, 2), Ui.dp(this, 16), 0, Ui.dp(this, 6));
        return t;
    }

    private static long roundHour(long ms) { return ms - ms % 3600_000L; }

    private void paintColors() {
        colors.removeAllViews();
        for (String c : COLORS) {
            View v = new View(this);
            boolean on = c.equalsIgnoreCase(color);
            v.setBackground(Ui.rounded(android.graphics.Color.parseColor(c), Ui.dp(this, 18), on ? 0xFFFFFFFF : 0x33FFFFFF, Ui.dp(this, on ? 3 : 1)));
            v.setOnClickListener(x -> { color = c; paintColors(); });
            v.setContentDescription(c);
            colors.addView(v, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)), this, 0, 0, 10, 0));
        }
    }

    private TextView timeButton(boolean start) {
        TextView t = Ui.text(this, "", 15, Ui.TEXT);
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        t.setBackground(Ui.ripple(Ui.SURFACE_2, Ui.dp(this, 12)));
        android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_s2_calendar).mutate();
        d.setTint(SudaUi.ORANGE);
        d.setBounds(0, 0, Ui.dp(this, 20), Ui.dp(this, 20));
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(this, 10));
        t.setOnClickListener(v -> pickTime(start));
        paintTime(t, start ? startMs : endMs);
        return t;
    }

    private void paintTime(TextView t, long ms) {
        t.setText(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new java.util.Date(ms)));
    }

    private void pickTime(boolean start) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(start ? startMs : endMs);
        new DatePickerDialog(this, (dp, y, m, d) -> {
            c.set(y, m, d);
            new TimePickerDialog(this, (tp, h, min) -> {
                c.set(Calendar.HOUR_OF_DAY, h);
                c.set(Calendar.MINUTE, min);
                c.set(Calendar.SECOND, 0);
                if (start) { startMs = c.getTimeInMillis(); paintTime(startBtn, startMs); }
                else { endMs = c.getTimeInMillis(); paintTime(endBtn, endMs); }
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(this)).show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void paintPrizes() {
        prizesBox.removeAllViews();
        for (int i = 0; i < prizes.size(); i++) {
            final String[] p = prizes.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            int place = 0;
            try { place = Integer.parseInt(p[0]); } catch (Exception ignored) {}
            ImageView medal = new ImageView(this);
            medal.setImageResource(R.drawable.ic_s2_medal);
            medal.setImageTintList(android.content.res.ColorStateList.valueOf(ContestUi.placeColor(place)));
            r.addView(medal, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            EditText pl = Ui.input(this, p[0], "#");
            pl.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            pl.addTextChangedListener(watch(s -> p[0] = s));
            r.addView(pl, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 58), -2), this, 8, 0, 0, 0));
            EditText ti = Ui.input(this, p[1], Tr.t("ct_prize_hint", "Prize, e.g. $100"));
            ti.addTextChangedListener(watch(s -> p[1] = s));
            r.addView(ti, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 8, 0, 0, 0));
            final int k = i;
            r.addView(Ui.iconButton(this, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), v -> { prizes.remove(k); paintPrizes(); }));
            prizesBox.addView(r, Ui.margins(Ui.matchWrap(), this, 0, 4, 0, 4));
        }
        if (prizes.isEmpty()) prizesBox.addView(Ui.text(this, Tr.t("ct_no_prizes", "No prizes: the contest is for fun and badges."), 12.5f, Ui.TEXT_3));
    }

    private interface Set1 { void set(String s); }

    private android.text.TextWatcher watch(Set1 s) {
        return new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void onTextChanged(CharSequence a, int b, int c, int d) {}
            @Override public void afterTextChanged(android.text.Editable e) { s.set(e.toString()); }
        };
    }

    private void paintMethods() {
        methodsBox.removeAllViews();
        for (int i = 0; i < methods.size(); i++) {
            final int k = i;
            String[] m = methods.get(i);
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            r.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 12)));
            LinearLayout t = Ui.column(this);
            TextView n = Ui.text(this, m[0], 14, Ui.TEXT);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            t.addView(n);
            if (!m[1].isEmpty()) t.addView(Ui.text(this, m[1], 12.5f, Ui.TEXT_2));
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(Ui.iconButton(this, R.drawable.ic_s2_edit, Tr.t("edit", "Edit"), v -> methodDialog(k)));
            r.addView(Ui.iconButton(this, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), v -> { methods.remove(k); paintMethods(); }));
            methodsBox.addView(r, Ui.margins(Ui.matchWrap(), this, 0, 4, 0, 4));
        }
    }

    /** Add (or edit) a method; a new one is also kept in the saved list for later contests. */
    private void methodDialog(Integer index) {
        String[] cur = index == null ? new String[]{"", ""} : methods.get(index);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        EditText n = Ui.input(this, cur[0], Tr.t("ct_method_name", "Name, e.g. PayPal"));
        EditText d = Ui.input(this, cur[1], Tr.t("ct_method_details", "Details (what the winner needs)"));
        d.setSingleLine(false);
        col.addView(n, Ui.matchWrap());
        col.addView(d, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(Tr.t("ct_add_method", "Add a method")).setView(col)
                .setPositiveButton(Tr.t("save", "Save"), null).setNegativeButton(Tr.t("cancel", "Cancel"), null).create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = n.getText().toString().trim(), det = d.getText().toString().trim();
            if (name.isEmpty()) { n.setError(Tr.t("required", "Required")); return; }
            if (index == null) methods.add(new String[]{name, det});
            else methods.set(index, new String[]{name, det});
            paintMethods();
            dlg.dismiss();
            if (index == null) Suda3D.IO.execute(() -> { try { ContestApi.saveMethod(this, 0, name, det); } catch (Exception ignored) {} });
        }));
        dlg.show();
        com.star4droid.star2d.ui.Ui.fitDialog(dlg);
    }

    private void savedMethods() {
        Suda3D.IO.execute(() -> {
            try {
                JsonArray all = MarketApi.data(ContestApi.methods(this));
                Ui.ui(() -> {
                    if (all.size() == 0) { Ui.toast(this, Tr.t("ct_no_saved", "The saved list is empty: add a method first.")); return; }
                    LinearLayout list = Ui.column(this);
                    list.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
                    AlertDialog[] dlg = new AlertDialog[1];
                    for (JsonElement e : all) {
                        JsonObject m = e.getAsJsonObject();
                        LinearLayout r = Ui.row(this);
                        r.setGravity(Gravity.CENTER_VERTICAL);
                        r.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
                        r.setBackground(Ui.ripple(0, Ui.dp(this, 10)));
                        ImageView ic = new ImageView(this);
                        ic.setImageResource(R.drawable.ic_s2_wallet);
                        ic.setImageTintList(android.content.res.ColorStateList.valueOf(ContestUi.GOLD));
                        r.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
                        LinearLayout t = Ui.column(this);
                        TextView n = Ui.text(this, Suda3D.str(m, "name"), 14, Ui.TEXT);
                        n.setTypeface(Typeface.DEFAULT_BOLD);
                        t.addView(n);
                        String det = Suda3D.str(m, "details");
                        if (!det.isEmpty()) t.addView(Ui.text(this, det, 12, Ui.TEXT_2));
                        r.addView(t, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 10, 0, 0, 0));
                        long mid = (long) Suda3D.num(m, "id", 0);
                        r.addView(Ui.iconButton(this, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), v -> Suda3D.IO.execute(() -> {
                            try { ContestApi.deleteMethod(this, mid); Ui.ui(() -> { r.setVisibility(View.GONE); }); } catch (Exception ex) { Ui.ui(() -> Ui.toast(this, Social.err(ex))); }
                        })));
                        r.setOnClickListener(v -> {
                            methods.add(new String[]{Suda3D.str(m, "name"), det});
                            paintMethods();
                            if (dlg[0] != null) dlg[0].dismiss();
                        });
                        list.addView(r, Ui.matchWrap());
                    }
                    ScrollView s = new ScrollView(this);
                    s.addView(list);
                    dlg[0] = new AlertDialog.Builder(this).setTitle(Tr.t("ct_saved_methods", "From the saved list")).setView(s)
                            .setNegativeButton(Tr.t("cancel", "Cancel"), null).show();
                    com.star4droid.star2d.ui.Ui.fitDialog(dlg[0]);
                });
            } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_BANNER || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        Suda3D.IO.execute(() -> {
            try {
                File f = Social.compress(this, u, 1600, 2048, "banner");
                Ui.ui(() -> { bannerFile = f; removeBanner = false; bannerUrl.setText(""); Glide.with(this).load(f).centerCrop().into(bannerPreview); });
            } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    private static String iso(long ms) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US);
        return f.format(new java.util.Date(ms));
    }

    private void save() {
        if (saving) return;
        String t = title.getText().toString().trim();
        if (t.length() < 3) { title.setError(Tr.t("ct_title_short", "At least 3 letters")); title.requestFocus(); return; }
        if (endMs <= startMs) { Ui.toast(this, Tr.t("ct_dates_bad", "The end must be after the start.")); return; }
        Map<String, String> f = new LinkedHashMap<>();
        f.put("title", t);
        f.put("description", desc.getText().toString().trim());
        f.put("rules", rules.getText().toString().trim());
        f.put("starts_at", iso(startMs));
        f.put("ends_at", iso(endMs));
        f.put("max_entries", maxEntries.getText().toString().trim().isEmpty() ? "1" : maxEntries.getText().toString().trim());
        f.put("color", color);
        JsonArray pz = new JsonArray();
        for (String[] p : prizes) {
            if (p[1].trim().isEmpty()) continue;
            JsonObject o = new JsonObject();
            try { o.addProperty("place", Integer.parseInt(p[0].trim())); } catch (Exception e) { o.addProperty("place", 0); }
            o.addProperty("title", p[1].trim());
            pz.add(o);
        }
        f.put("prizes", pz.toString());
        JsonArray pm = new JsonArray();
        for (String[] m : methods) {
            JsonObject o = new JsonObject();
            o.addProperty("name", m[0]);
            o.addProperty("details", m[1]);
            pm.add(o);
        }
        f.put("payment_methods", pm.toString());
        String bu = bannerUrl.getText().toString().trim();
        if (!bu.isEmpty() && bannerFile == null) f.put("banner_url", bu);
        if (removeBanner && bannerFile == null && bu.isEmpty()) f.put("remove_banner", "1");
        saving = true;
        SudaUi.busy(saveBtn, true);
        File banner = bannerFile;
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.save(this, id, f, banner);
                ContestsActivity.dirty = true;
                PageCache.refresh();
                long nid = (long) Suda3D.num(r, "id", 0);
                Ui.ui(() -> {
                    if (id == 0 && nid > 0) {
                        Ui.toast(this, Tr.t("ct_published_hidden", "Published hidden. Press Show to users when it is ready."));
                        startActivity(new Intent(this, ContestActivity.class).putExtra("id", nid));
                    }
                    finish();
                });
            } catch (Exception e) {
                Ui.ui(() -> { saving = false; SudaUi.busy(saveBtn, false); Ui.toast(this, Social.err(e)); });
            }
        });
    }
}
