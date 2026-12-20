package com.star4droid.star2d.suda;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.star4droid.star2d.evo.BuildConfig;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.io.File;
import java.util.Locale;

import okhttp3.Call;

/** One Market entry: info, Download (project) or Play (game only), and Edit for the owner. */
public class MarketDetailActivity extends Activity {
    private JsonObject m;
    private long id;
    private boolean game, mine, blocks;
    private Call[] call = new Call[1];
    private AlertDialog progress;
    private ProgressBar bar;
    private TextView progressText;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        try { m = JsonParser.parseString(getIntent().getStringExtra("json")).getAsJsonObject(); } catch (Exception e) { finish(); return; }
        id = (long) Suda3D.num(m, "id", 0);
        game = "game".equals(Suda3D.str(m, "kind"));
        blocks = BlocksPack.KIND.equals(Suda3D.str(m, "kind"));
        mine = m.has("mine") && m.get("mine").getAsBoolean();
        build();
        refreshFromServer();
    }

    private void build() {
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(SudaUi.topBar(this, Suda3D.str(m, "name")), Ui.matchWrap());
        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 28));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(Ui.rounded(Ui.SURFACE_3, Ui.dp(this, 16)));
        icon.setClipToOutline(true);
        icon.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        int isz = Ui.dp(this, 92);
        if (m.has("has_icon") && m.get("has_icon").getAsBoolean())
            Glide.with(this).load(MarketApi.iconUrl(this, id, Suda3D.str(m, "updated_at"))).centerCrop().into(icon);
        else { icon.setImageResource(blocks ? R.drawable.ic_s2_blocks : R.drawable.ic_s2_gamepad); icon.setScaleType(ImageView.ScaleType.CENTER_INSIDE); icon.setPadding(isz / 4, isz / 4, isz / 4, isz / 4); icon.setImageTintList(android.content.res.ColorStateList.valueOf(Ui.TEXT_3)); }
        head.addView(icon, new LinearLayout.LayoutParams(isz, isz));
        LinearLayout hs = Ui.column(this);
        hs.setPadding(Ui.dp(this, 14), 0, 0, 0);
        TextView name = Ui.title(this, Suda3D.str(m, "name"));
        name.setTextSize(20);
        hs.addView(name, Ui.matchWrap());
        hs.addView(MarketUi.pill(this, MarketUi.kindIcon(m), MarketUi.kindColor(m), game ? Tr.t("mk_game_only", "Game only (play only)") : blocks ? Tr.t("bs_pack", "Custom blocks") : Tr.t("mk_full_project", "Full project"), false),
                Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 4, 0, 2));
        String author = Suda3D.str(m, "author");
        if (!author.isEmpty()) {
            android.text.SpannableStringBuilder ab = new android.text.SpannableStringBuilder();
            MarketUi.add(this, ab, R.drawable.flm_person_filled, 0xFF64B5F6, author, 0xFF64B5F6);
            TextView au = MarketUi.line(this, ab, 13.5f, 0xFF64B5F6);
            au.setContentDescription(Tr.t("sc_by", "by") + " " + author);
            au.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            long aid = (long) Suda3D.num(m, "author_id", 0);
            if (aid > 0) au.setOnClickListener(v -> Social.openProfile(this, aid));
            au.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
            hs.addView(au, Ui.matchWrap());
        }
        if (Suda3D.bool(m, "editor_choice")) {
            LinearLayout ec = Ui.row(this);
            ec.setBackground(Ui.rounded(0xFF332A14, Ui.dp(this, 12), 0xFF9A7418, Ui.dp(this, 1)));
            ec.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 3));
            ec.addView(Social.plainIcon(this, R.drawable.ic_s2_star_badge, 16));
            TextView et = Ui.text(this, Tr.t("sc_editor_choice", "Editor's Choice"), 12, 0xFFFFB300);
            et.setPadding(Ui.dp(this, 5), 0, 0, 0);
            ec.addView(et);
            hs.addView(ec, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 6, 0, 0));
        }
        head.addView(hs, Ui.weight(1));
        col.addView(head, Ui.matchWrap());
        // collaborators and the contest of the project (filled when the fresh data arrives)
        extraBox = Ui.column(this);
        col.addView(extraBox, Ui.matchWrap());
        fillExtra();
        // numbers as tiles (downloads, size, engine version); they scroll sideways on a narrow screen
        java.util.List<LinearLayout> ts = new java.util.ArrayList<>();
        ts.add(MarketUi.tile(this, R.drawable.flm_arrow_download_filled, MarketUi.C_DOWNLOAD, MarketUi.compact((long) Suda3D.num(m, "downloads", 0)), Tr.t("mk_downloads", "downloads")));
        ts.add(MarketUi.tile(this, R.drawable.flm_star_filled, MarketUi.C_STAR, MarketUi.compact((long) Suda3D.num(m, "stars", 0)), Tr.t("mk_stars", "stars")));
        ts.add(MarketUi.tile(this, R.drawable.flm_document_filled, MarketUi.C_SIZE, MarketActivity.sizeText(Suda3D.num(m, "size_bytes", 0)), Tr.t("mk_size", "size")));
        String ev = Suda3D.str(m, "engine_version");
        if (!ev.isEmpty()) ts.add(MarketUi.tile(this, R.drawable.flm_clock_filled, 0xFF80CBC4, ev, Tr.t("mk_made_with", "Star3D")));
        col.addView(MarketUi.tiles(this, ts.toArray(new LinearLayout[0])), Ui.margins(Ui.matchWrap(), this, 0, 14, 0, 0));

        String d = Suda3D.str(m, "description");
        if (!d.isEmpty()) {
            col.addView(Ui.sectionLabel(this, Tr.t("mk_description", "Description")));
            TextView dt = Ui.text(this, d, 14, Ui.TEXT_2);
            dt.setTextIsSelectable(true);
            dt.setLineSpacing(0, 1.15f);
            col.addView(dt, Ui.matchWrap());
        }
        if (blocks) {
            TextView note = Ui.text(this, Tr.t("bs_note", "These blocks are added to your blocks palette, under the ★ category of their section. Blocks you already have are skipped."), 12.5f, Ui.TEXT_3);
            col.addView(note, Ui.margins(Ui.matchWrap(), this, 0, 14, 0, 0));
        }
        if (game) {
            TextView note = Ui.text(this, Tr.t("mk_game_note", "This is a game only: it opens and plays directly. Its code and scenes are not included, so it cannot be opened in the editor."), 12.5f, Ui.TEXT_3);
            col.addView(note, Ui.margins(Ui.matchWrap(), this, 0, 14, 0, 0));
        }
        // star + comments
        LinearLayout react = Ui.row(this);
        react.addView(new StarButton(this, "project", id, Suda3D.bool(m, "starred"), (int) Suda3D.num(m, "stars", 0)));
        TextView cm = Ui.text(this, String.valueOf((int) Suda3D.num(m, "comments", 0)), 13, Ui.TEXT_2);
        cm.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        cm.setCompoundDrawablePadding(Ui.dp(this, 6));
        android.graphics.drawable.Drawable cd = getDrawable(R.drawable.ic_s2_comment).mutate();
        cd.setTint(Ui.TEXT_2);
        cd.setBounds(0, 0, Ui.dp(this, 20), Ui.dp(this, 20));
        cm.setCompoundDrawablesRelative(cd, null, null, null);
        cm.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
        cm.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 18)));
        cm.setOnClickListener(v -> CommentsSheet.show(this, "project", id, (int) Suda3D.num(m, "comments", 0), n -> { cm.setText(String.valueOf(n)); MarketActivity.dirty = true; }));
        react.addView(cm, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 8, 0, 0, 0));
        col.addView(react, Ui.margins(Ui.matchWrap(), this, 0, 14, 0, 0));

        LinearLayout actions = Ui.column(this);
        actions.addView(Ui.button(this, game ? R.drawable.ic_s2_play : R.drawable.ic_s2_download,
                game ? Tr.t("mk_play", "Play") : blocks ? Tr.t("bs_add", "Add to my blocks") : Tr.t("mk_download", "Download to my projects"), true, v -> start()), Ui.margins(fullW(), this, 0, 0, 0, 0));
        if (mine) {
            actions.addView(Ui.button(this, R.drawable.ic_s2_edit, Tr.t("mk_edit", "Edit / update"), false, v -> {
                Intent i = new Intent(this, MarketEditActivity.class);
                i.putExtra("json", m.toString());
                startActivity(i);
            }), Ui.margins(fullW(), this, 0, 10, 0, 0));
        }
        if (Suda3D.isMod(this)) {
            boolean ed = Suda3D.bool(m, "editor_choice");
            actions.addView(Ui.button(this, R.drawable.ic_s2_star_border, ed ? Tr.t("sc_remove_editor_choice", "Remove from Editor's Choice") : Tr.t("sc_make_editor_choice", "Make Editor's Choice"), false, v ->
                    Suda3D.IO.execute(() -> {
                        try {
                            CommunityApi.setFeatured(this, id, !ed);
                            MarketActivity.dirty = true;
                            JsonObject fresh = MarketApi.get(this, id);
                            runOnUiThread(() -> { m = fresh; getIntent().putExtra("json", fresh.toString()); recreate(); });
                        } catch (Exception e) { runOnUiThread(() -> Ui.toast(this, Social.err(e))); }
                    })), Ui.margins(fullW(), this, 0, 10, 0, 0));
        }
        if (Suda3D.isMod(this)) {
            // review (when the admin turned review on) and delete, straight from the app
            String st = Suda3D.str(m, "status");
            if ("pending".equals(st) || "rejected".equals(st)) {
                actions.addView(Ui.button(this, R.drawable.ic_s2_checkmark, Tr.t("mk_approve", "Approve and publish"), true, v -> review(true, null)),
                        Ui.margins(fullW(), this, 0, 10, 0, 0));
            }
            if ("pending".equals(st)) {
                actions.addView(Ui.button(this, R.drawable.ic_s2_dismiss_circle, Tr.t("mk_reject", "Reject"), false, v ->
                        reasonDialog(Tr.t("mk_reject", "Reject"), true, r -> review(false, r))), Ui.margins(fullW(), this, 0, 10, 0, 0));
            }
            actions.addView(Ui.button(this, R.drawable.ic_s2_delete, Tr.t("mk_mod_delete", "Delete from the Market"), false, v ->
                    reasonDialog(Tr.t("mk_mod_delete", "Delete from the Market"), false, this::modDelete)), Ui.margins(fullW(), this, 0, 10, 0, 0));
        }
        if (!mine) actions.addView(Ui.button(this, R.drawable.ic_s2_flag, Tr.t("sc_report", "Report"), false, v -> PostView.reportDialog(this, "project", id)), Ui.margins(fullW(), this, 0, 10, 0, 0));
        col.addView(actions, Ui.margins(Ui.matchWrap(), this, 0, 20, 0, 0));
        sv.addView(col);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        SudaUi.setup(this, root);
    }

    interface OnText { void on(String s); }

    /** A reason for the owner (required to reject, optional to delete). */
    private void reasonDialog(String title, boolean required, OnText ok) {
        android.widget.EditText e = Ui.input(this, "", Tr.t("mk_reason_hint", "Reason (the owner sees it)"));
        e.setSingleLine(false);
        e.setMinLines(2);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setPadding(Ui.dp(this, 20), Ui.dp(this, 6), Ui.dp(this, 20), 0);
        box.addView(e);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title)
                .setMessage(required ? null : Tr.t("mk_mod_delete_q", "The game, its files and pictures are deleted for good."))
                .setView(box)
                .setPositiveButton(title, null)
                .setNegativeButton(Tr.t("cancel", "Cancel"), null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String r = e.getText().toString().trim();
            if (required && r.isEmpty()) { e.setError(Tr.t("ct_reason_needed", "Write the reason")); return; }
            d.dismiss();
            ok.on(r);
        }));
        d.show();
        com.star4droid.star2d.ui.Ui.fitDialog(d);
    }

    private void review(boolean approve, String reason) {
        Suda3D.IO.execute(() -> {
            try {
                JsonObject fresh = MarketApi.review(this, id, approve, reason);
                MarketActivity.dirty = true;
                runOnUiThread(() -> {
                    Ui.toast(this, approve ? Tr.t("mk_approved", "Published") : Tr.t("mk_rejected_done", "Rejected. The owner was told the reason."));
                    if (fresh != null && fresh.has("id")) { m = fresh; getIntent().putExtra("json", fresh.toString()); }
                    recreate();
                });
            } catch (Exception e) { runOnUiThread(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    private void modDelete(String reason) {
        Suda3D.IO.execute(() -> {
            try {
                MarketApi.modDelete(this, id, reason);
                MarketActivity.dirty = true;
                runOnUiThread(() -> { Ui.toast(this, Tr.t("mk_deleted", "Deleted")); finish(); });
            } catch (Exception e) { runOnUiThread(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    private static LinearLayout.LayoutParams fullW() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    /** The list row may be old: fetch the current data (version, description) quietly. */
    private void refreshFromServer() {
        Suda3D.IO.execute(() -> {
            try {
                JsonObject fresh = MarketApi.get(this, id);
                runOnUiThread(() -> { if (!isFinishing()) { m = fresh; mine = fresh.has("mine") && fresh.get("mine").getAsBoolean(); fillExtra(); } });
            } catch (Exception ignored) {}
        });
    }

    private void start() {
        int code = (int) Suda3D.num(m, "engine_version_code", 0);
        if (blocks) { com.star4droid.star2d.ads.DownloadAdGate.run(this, this::runBlocks); return; }
        if (code != 0 && code != BuildConfig.VERSION_CODE) {
            String msg = String.format(Locale.US, Tr.t("mk_version_warn", "This %1$s was made with Star3D %2$s, you have %3$s. It may not work correctly. Continue?"),
                    game ? Tr.t("mk_game", "Game").toLowerCase(Locale.ROOT) : Tr.t("mk_project", "Project").toLowerCase(Locale.ROOT),
                    Suda3D.str(m, "engine_version"), BuildConfig.VERSION_NAME);
            com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("mk_other_version", "Different version")).setMessage(msg)
                    .setPositiveButton(Tr.t("mk_continue", "Continue"), (d, w) -> com.star4droid.star2d.ads.DownloadAdGate.run(this, this::run))
                    .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
        } else com.star4droid.star2d.ads.DownloadAdGate.run(this, this::run);
    }

    private void run() {
        File zip = new File(getCacheDir(), "market_dl/" + id + ".zip");
        showProgress(game ? Tr.t("mk_preparing", "Preparing the game…") : Tr.t("mk_downloading", "Downloading…"));
        Suda3D.IO.execute(() -> {
            try {
                MarketApi.download(this, id, zip, (done, total) -> runOnUiThread(() -> progress(done, total)), call);
                if (game) {
                    File base = new File(MarketPack.gamesDir(this), String.valueOf(id));
                    MarketPack.deleteRecursive(base); // always the newest upload
                    File dir = MarketPack.unpack(zip, base);
                    zip.delete();
                    runOnUiThread(() -> { hideProgress(); play(dir); });
                } else {
                    File tmp = new File(getCacheDir(), "market_unpack/" + id);
                    MarketPack.deleteRecursive(tmp);
                    File dir = MarketPack.unpack(zip, tmp);
                    File target = MarketPack.freeDir(MarketPack.projectsDir(this), dir.getName());
                    MarketPack.projectsDir(this).mkdirs();
                    if (!dir.renameTo(target)) throw new java.io.IOException("move failed");
                    MarketPack.deleteRecursive(tmp);
                    zip.delete();
                    runOnUiThread(() -> {
                        hideProgress();
                        if (isFinishing() || isDestroyed()) return; // the page was closed while downloading
                        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("mk_saved", "Downloaded"))
                                .setMessage(String.format(Locale.US, Tr.t("mk_saved_msg", "Saved to your projects as \"%s\"."), target.getName()))
                                .setPositiveButton(Tr.t("ok", "OK"), (d, w) -> finish()).show());
                    });
                }
            } catch (Exception e) {
                zip.delete();
                runOnUiThread(() -> { hideProgress(); if (!"Canceled".equals(e.getMessage()) && !"Socket closed".equals(e.getMessage())) Ui.toast(this, Suda3D.message(e)); });
            }
        });
    }

    /** Blocks Store: download, show what is inside, then add it to the user's block library. */
    private void runBlocks() {
        File zip = new File(getCacheDir(), "market_dl/" + id + ".zip");
        showProgress(Tr.t("mk_downloading", "Downloading…"));
        Suda3D.IO.execute(() -> {
            try {
                MarketApi.download(this, id, zip, (done, total) -> runOnUiThread(() -> progress(done, total)), call);
                JsonObject pack = BlocksPack.read(zip);
                zip.delete();
                runOnUiThread(() -> {
                    hideProgress();
                    if (isFinishing() || isDestroyed()) return;
                    TextView list = Ui.text(this, BlocksPack.describe(pack), 13.5f, Ui.TEXT_2);
                    list.setPadding(Ui.dp(this, 22), Ui.dp(this, 8), Ui.dp(this, 22), Ui.dp(this, 8));
                    list.setTextIsSelectable(true);
                    ScrollView sv = new ScrollView(this);
                    sv.addView(list);
                    com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("bs_add", "Add to my blocks")).setView(sv)
                            .setPositiveButton(Tr.t("ui_add", "Add"), (d, w) -> {
                                try {
                                    int[] r = BlocksPack.install(this, pack);
                                    String msg = String.format(Locale.US, Tr.t("bs_added", "%1$d block(s) added to your palette."), r[0])
                                            + (r[1] > 0 ? "\n" + String.format(Locale.US, Tr.t("bs_skipped", "%d you already had were skipped."), r[1]) : "");
                                    com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("mk_done", "Done")).setMessage(msg)
                                            .setPositiveButton(Tr.t("ok", "OK"), null).show());
                                } catch (Exception e) { Ui.toast(this, Suda3D.message(e)); }
                            })
                            .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
                });
            } catch (Exception e) {
                zip.delete();
                runOnUiThread(() -> { hideProgress(); if (!"Canceled".equals(e.getMessage()) && !"Socket closed".equals(e.getMessage())) Ui.toast(this, Suda3D.message(e)); });
            }
        });
    }

    private void play(File dir) {
        if (!MarketPack.isGamePackage(dir)) { Ui.toast(this, Tr.t("mk_bad_game", "This package is not a playable game.")); return; }
        String scene = "scene1", or = "landscape";
        try {
            JsonObject o = JsonParser.parseString(new String(java.nio.file.Files.readAllBytes(new File(dir, MarketPack.GAME_MARK).toPath()), "UTF-8")).getAsJsonObject();
            scene = Suda3D.str(o, "scene").isEmpty() ? scene : Suda3D.str(o, "scene");
            or = Suda3D.str(o, "or");
        } catch (Exception ignored) {}
        if (!MarketPack.hasBuild(dir)) { Ui.toast(this, Tr.t("mk_bad_game", "This package is not a playable game.")); return; }
        Class<?> c = "portrait".equals(or) ? com.star4droid.star2d.PortraitPlayer.class : com.star4droid.star2d.LandscapePlayer.class;
        startActivity(new Intent(this, c).putExtra("path", dir.getAbsolutePath()).putExtra("scene", scene));
    }

    // ------------------------------------------------------------ progress dialog

    private void showProgress(String title) {
        LinearLayout l = Ui.column(this);
        l.setPadding(Ui.dp(this, 22), Ui.dp(this, 16), Ui.dp(this, 22), Ui.dp(this, 8));
        progressText = Ui.text(this, "", 13, Ui.TEXT_2);
        l.addView(progressText, Ui.matchWrap());
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setIndeterminate(true);
        l.addView(bar, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
        progress = com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(title).setView(l).setCancelable(false)
                .setNegativeButton(Tr.t("cancel", "Cancel"), (d, w) -> { if (call[0] != null) call[0].cancel(); }).show());
    }

    private void progress(long done, long total) {
        if (bar == null) return;
        if (total > 0) { bar.setIndeterminate(false); bar.setMax(1000); bar.setProgress((int) (done * 1000 / total)); }
        progressText.setText(MarketActivity.sizeText(done) + (total > 0 ? " / " + MarketActivity.sizeText(total) : ""));
    }

    private void hideProgress() { if (progress != null) { try { progress.dismiss(); } catch (Exception ignored) {} progress = null; } }

    @Override protected void onDestroy() { hideProgress(); super.onDestroy(); }

    private LinearLayout extraBox;

    /** "With": the collaborators under the publisher (first ones + See all); the contest tag; the judging lock. */
    private void fillExtra() {
        if (extraBox == null) return;
        extraBox.removeAllViews();
        com.google.gson.JsonArray cs = m.has("collaborators") && m.get("collaborators").isJsonArray() ? m.getAsJsonArray("collaborators") : null;
        if (cs != null && cs.size() > 0) {
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            r.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(this, 14), Ui.BORDER, 1));
            TextView with = Ui.text(this, Tr.t("mk_with", "With"), 13, Ui.TEXT_3);
            r.addView(with);
            LinearLayout faces = Ui.row(this);
            int shown = Math.min(5, cs.size());
            long me = Suda3D.userId(this);
            boolean iAm = false;
            for (int i = 0; i < cs.size(); i++) if ((long) Suda3D.num(cs.get(i).getAsJsonObject(), "id", 0) == me) iAm = true;
            for (int i = 0; i < shown; i++) {
                JsonObject u = cs.get(i).getAsJsonObject();
                ImageView av = new ImageView(this);
                Social.avatar(this, av, u, 30);
                long uid = (long) Suda3D.num(u, "id", 0);
                av.setOnClickListener(v -> Social.openProfile(this, uid));
                av.setContentDescription(Suda3D.str(u, "name"));
                faces.addView(av, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)), this, i == 0 ? 8 : 4, 0, 0, 0));
            }
            r.addView(faces);
            String names = cs.size() == 1 ? Suda3D.str(cs.get(0).getAsJsonObject(), "name")
                    : Tr.t("mk_n_people", "{n} people").replace("{n}", String.valueOf(cs.size()));
            TextView nt = MarketUi.line(this, names, 13, 0xFF64B5F6);
            r.addView(nt, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 8, 0, 0, 0));
            if (cs.size() > 1) {
                TextView all = MarketUi.line(this, Tr.t("ct_see_all", "See all"), 13, SudaUi.ORANGE);
                all.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                all.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
                all.setOnClickListener(v -> collaboratorsDialog(cs));
                r.addView(all);
            } else if (cs.size() == 1) {
                long uid = (long) Suda3D.num(cs.get(0).getAsJsonObject(), "id", 0);
                nt.setOnClickListener(v -> Social.openProfile(this, uid));
            }
            extraBox.addView(r, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
            if (iAm) {
                TextView leave = MarketUi.line(this, Tr.t("mk_leave", "Remove me from the collaborators"), 12.5f, 0xFFF87171);
                leave.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 2));
                leave.setOnClickListener(v -> Suda3D.IO.execute(() -> {
                    try { MarketApi.leave(this, id); runOnUiThread(() -> { PageCache.refresh(); refreshFromServer(); }); }
                    catch (Exception e) { runOnUiThread(() -> Ui.toast(this, Social.err(e))); }
                }));
                extraBox.addView(leave, Ui.matchWrap());
            }
        }
        JsonObject ct = m.has("contest") && m.get("contest").isJsonObject() ? m.getAsJsonObject("contest") : null;
        if (ct != null) {
            int place = (int) Suda3D.num(ct, "place", 0);
            String label = Suda3D.str(ct, "title") + (place > 0 ? "  -  " + ContestUi.placeLabel(place) : "");
            TextView t = ContestUi.pill(this, R.drawable.ic_s2_trophy, place > 0 ? ContestUi.placeColor(place) : ContestUi.GREEN, label, 13);
            long cid = (long) Suda3D.num(ct, "id", 0);
            t.setOnClickListener(v -> startActivity(new Intent(this, ContestActivity.class).putExtra("id", cid)));
            extraBox.addView(t, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 10, 0, 0));
        }
        String st = Suda3D.str(m, "status");
        if ((mine || Suda3D.isMod(this)) && ("pending".equals(st) || "rejected".equals(st))) {
            boolean rej = "rejected".equals(st);
            String note = Suda3D.str(m, "review_note");
            String tx = rej ? Tr.t("mk_rejected", "Not approved") + (note.isEmpty() ? "" : ": " + note)
                    : Tr.t("mk_pending_note", "Awaiting review: it shows in the Market after a moderator approves it.");
            TextView sp = ContestUi.pill(this, rej ? R.drawable.ic_s2_dismiss_circle : R.drawable.ic_s2_clock, rej ? 0xFFF87171 : 0xFFFFB74D, tx, 12.5f);
            sp.setSingleLine(false);
            extraBox.addView(sp, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
        }
        if (mine && Suda3D.bool(m, "locked")) {
            TextView lk = ContestUi.pill(this, R.drawable.ic_s2_lock, 0xFFFBBF24, Tr.t("mk_locked", "In a contest being judged: it can be changed after the results."), 12.5f);
            lk.setSingleLine(false);
            extraBox.addView(lk, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
        }
    }

    private void collaboratorsDialog(com.google.gson.JsonArray cs) {
        LinearLayout list = Ui.column(this);
        list.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        for (com.google.gson.JsonElement e : cs) {
            JsonObject u = e.getAsJsonObject();
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            r.setBackground(Ui.ripple(0, Ui.dp(this, 10)));
            ImageView av = new ImageView(this);
            Social.avatar(this, av, u, 38);
            r.addView(av);
            r.addView(MarketUi.line(this, Suda3D.str(u, "name"), 14.5f, Ui.TEXT), Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 12, 0, 0, 0));
            long uid = (long) Suda3D.num(u, "id", 0);
            r.setOnClickListener(v -> Social.openProfile(this, uid));
            list.addView(r, Ui.matchWrap());
        }
        ScrollView s = new ScrollView(this);
        s.addView(list);
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("mk_collaborators", "Collaborators")).setView(s)
                .setPositiveButton(Tr.t("close", "Close"), null).show());
    }
}
