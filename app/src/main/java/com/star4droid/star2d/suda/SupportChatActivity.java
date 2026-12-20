package com.star4droid.star2d.suda;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.PullRefresh;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Live chat with the Star3D team. Users talk to the moderators; a moderator opens one user's chat (extra "user").
 * Text, pictures (made smaller before sending) and a private project (kept a few days, then removed).
 * New messages come when the chat is opened or pulled down (no repeated requests in the background).
 */
public class SupportChatActivity extends Activity {
    private static final int REQ_IMAGE = 81;
    private long user; // moderator: whose chat
    private final List<JsonObject> msgs = new ArrayList<>();
    private RecyclerView rv;
    private LinearLayoutManager lm;
    private Adapter adapter;
    private EditText input;
    private ImageView sendBtn, attachBtn;
    private TextView state, pausedBar;
    private PullRefresh pull;
    private boolean sending, hasOlder, loadingOlder, paused;
    private long otherReadAt;
    private int maxProjectMb = 20, projectDays = 3;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        user = getIntent().getLongExtra("user", 0);
        if (!Suda3D.loggedIn(this)) { Paywall.login(this, () -> { if (Suda3D.loggedIn(this)) recreate(); else finish(); }); }
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        topBar = SudaUi.topBar(this, user > 0 ? Tr.t("lc_chat", "Chat") : Tr.t("lc_title", "Live chat"));
        root.addView(topBar, Ui.matchWrap());

        pausedBar = Ui.text(this, Tr.t("lc_paused", "The chat is paused right now. Try again later."), 13, 0xFFFDE68A);
        pausedBar.setGravity(Gravity.CENTER);
        pausedBar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        pausedBar.setBackgroundColor(0x33FBBF24);
        pausedBar.setVisibility(View.GONE);
        root.addView(pausedBar, Ui.matchWrap());

        FrameLayout body = new FrameLayout(this);
        rv = new RecyclerView(this);
        lm = new LinearLayoutManager(this);
        lm.setStackFromEnd(true);
        rv.setLayoutManager(lm);
        rv.setClipToPadding(false);
        rv.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        adapter = new Adapter();
        rv.setAdapter(adapter);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                if (dy < 0 && hasOlder && !loadingOlder && lm.findFirstVisibleItemPosition() <= 2) loadOlder();
            }
        });
        pull = new PullRefresh(this, rv, () -> load(true));
        body.addView(pull, Ui.match());
        state = Ui.text(this, "", 14, Ui.TEXT_3);
        state.setGravity(Gravity.CENTER);
        state.setPadding(Ui.dp(this, 30), 0, Ui.dp(this, 30), 0);
        body.addView(state, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        // input bar
        LinearLayout bar = Ui.row(this);
        bar.setGravity(Gravity.BOTTOM);
        bar.setBackgroundColor(Ui.SURFACE);
        bar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        attachBtn = Ui.iconButton(this, R.drawable.ic_s2_attach, Tr.t("lc_attach", "Attach"), v -> attachMenu(v));
        bar.addView(attachBtn);
        input = Ui.input(this, "", Tr.t("lc_write", "Write a message..."));
        input.setSingleLine(false);
        input.setMaxLines(5);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        bar.addView(input, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 4, 0, 4, 0));
        sendBtn = Ui.iconButton(this, R.drawable.ic_s2_send, Tr.t("sc_send", "Send"), v -> sendText());
        bar.addView(SudaUi.busyWrap(sendBtn));
        root.addView(bar, Ui.matchWrap());
        SudaUi.setup(this, root);
        load(true);
    }

    // ------------------------------------------------------------------ loading

    private void load(boolean showState) {
        if (msgs.isEmpty() && showState) state.setText(Tr.t("loading", "Loading..."));
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.chat(this, user, 0);
                Ui.ui(() -> {
                    if (isFinishing()) return;
                    pull.done();
                    apply(r, false);
                });
            } catch (Exception e) {
                Ui.ui(() -> { pull.done(); if (msgs.isEmpty()) state.setText(Social.err(e)); else Ui.toast(this, Social.err(e)); });
            }
        });
    }

    private void apply(JsonObject r, boolean older) {
        JsonArray d = MarketApi.data(r);
        List<JsonObject> got = new ArrayList<>();
        for (JsonElement e : d) got.add(e.getAsJsonObject());
        if (older) { msgs.addAll(0, got); adapter.notifyItemRangeInserted(0, got.size()); }
        else { msgs.clear(); msgs.addAll(got); adapter.notifyDataSetChanged(); rv.scrollToPosition(Math.max(0, msgs.size() - 1)); }
        hasOlder = Suda3D.bool(r, "has_older");
        otherReadAt = SudaUi.parseTime(Suda3D.str(r, "other_read_at"));
        paused = Suda3D.bool(r, "paused") && user == 0;
        maxProjectMb = (int) Suda3D.num(r, "max_project_mb", 20);
        projectDays = (int) Suda3D.num(r, "project_days", 3);
        pausedBar.setVisibility(paused ? View.VISIBLE : View.GONE);
        input.setEnabled(!paused);
        attachBtn.setEnabled(!paused);
        attachBtn.setAlpha(paused ? 0.4f : 1f);
        sendBtn.setAlpha(paused ? 0.4f : 1f);
        JsonObject u = Suda3D.obj(r, "user");
        if (user > 0 && u != null) {
            TextView t = findTitle();
            if (t != null) t.setText(Suda3D.str(u, "name"));
        }
        state.setText(msgs.isEmpty() ? (user > 0 ? Tr.t("lc_empty_mod", "No messages yet.") : Tr.t("lc_empty", "Write to the Star3D team: questions, problems, ideas. We answer here.")) : "");
    }

    private LinearLayout topBar;

    private TextView findTitle() {
        for (int i = 0; topBar != null && i < topBar.getChildCount(); i++) {
            View v = topBar.getChildAt(i);
            if (v instanceof TextView && !(v instanceof EditText)) return (TextView) v;
        }
        return null;
    }

    private void loadOlder() {
        if (msgs.isEmpty()) return;
        loadingOlder = true;
        long before = (long) Suda3D.num(msgs.get(0), "id", 0);
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.chat(this, user, before);
                Ui.ui(() -> { loadingOlder = false; apply(r, true); });
            } catch (Exception e) { Ui.ui(() -> loadingOlder = false); }
        });
    }

    // ------------------------------------------------------------------ sending

    private void sendText() {
        String t = input.getText().toString().trim();
        if (t.isEmpty() || paused) return;
        send(t, null, null, null);
    }

    private void send(String text, File image, File project, String projectName) {
        if (sending) return;
        sending = true;
        SudaUi.busy(sendBtn, true);
        input.setEnabled(false);
        Suda3D.IO.execute(() -> {
            try {
                JsonObject m = ContestApi.send(this, user, text, image, project, projectName);
                Ui.ui(() -> {
                    sending = false;
                    SudaUi.busy(sendBtn, false);
                    input.setEnabled(true);
                    if (text != null) input.setText("");
                    msgs.add(m);
                    adapter.notifyItemInserted(msgs.size() - 1);
                    rv.scrollToPosition(msgs.size() - 1);
                    state.setText("");
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    sending = false;
                    SudaUi.busy(sendBtn, false);
                    input.setEnabled(true);
                    if (e instanceof Suda3D.ApiException && "chat_paused".equals(((Suda3D.ApiException) e).code)) { paused = true; pausedBar.setVisibility(View.VISIBLE); }
                    Ui.toast(this, Social.err(e));
                });
            } finally {
                if (project != null) project.delete();
            }
        });
    }

    private void attachMenu(View anchor) {
        if (paused) return;
        new com.star4droid.star2d.ui.IconMenu(this)
                .add(R.drawable.ic_s2_image, Tr.t("lc_picture", "Picture"),
                        () -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), REQ_IMAGE))
                .add(R.drawable.ic_s2_folder, Tr.t("lc_project", "Private project"), this::pickProject)
                .show(anchor);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMAGE || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        SudaUi.busy(sendBtn, true);
        Suda3D.IO.execute(() -> {
            try {
                File f = Social.compress(this, u, 600, 1280, "chat"); // smaller picture: faster and lighter
                Ui.ui(() -> { SudaUi.busy(sendBtn, false); send(input.getText().toString().trim(), f, null, null); });
            } catch (Exception e) { Ui.ui(() -> { SudaUi.busy(sendBtn, false); Ui.toast(this, Social.err(e)); }); }
        });
    }

    /** One of my local projects, packed and sent privately (removed from the chat after a few days). */
    private void pickProject() {
        List<File> l = MarketPack.localProjects(this);
        if (l.isEmpty()) { Ui.toast(this, Tr.t("lc_no_projects", "You have no projects yet.")); return; }
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = l.get(i).getName();
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("lc_project", "Private project"))
                .setItems(names, (d, w) -> packAndSend(l.get(w))).setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
    }

    private void packAndSend(File proj) {
        SudaUi.busy(sendBtn, true);
        sending = true;
        Suda3D.IO.execute(() -> {
            File zip = new File(getCacheDir(), "chat_project.zip");
            try {
                MarketPack.pack(proj, zip, false, null, new boolean[1]);
                if (zip.length() > maxProjectMb * 1048576L) {
                    zip.delete();
                    Ui.ui(() -> { sending = false; SudaUi.busy(sendBtn, false);
                        Ui.toast(this, Tr.t("lc_too_big", "The project is larger than {n} MB.").replace("{n}", String.valueOf(maxProjectMb))); });
                    return;
                }
                Ui.ui(() -> { sending = false; send(input.getText().toString().trim(), null, zip, proj.getName()); });
            } catch (Exception e) {
                zip.delete();
                Ui.ui(() -> { sending = false; SudaUi.busy(sendBtn, false); Ui.toast(this, Social.err(e)); });
            }
        });
    }

    /** A project of the chat: downloaded and added to my projects. */
    private void openFile(JsonObject m) {
        JsonObject f = Suda3D.obj(m, "file");
        if (f == null || Suda3D.bool(f, "expired")) { Ui.toast(this, Tr.t("lc_expired", "This file is no longer available.")); return; }
        long mid = (long) Suda3D.num(m, "id", 0);
        String name = Suda3D.str(f, "name");
        Ui.toast(this, Tr.t("lc_downloading", "Downloading..."));
        Suda3D.IO.execute(() -> {
            File zip = new File(getCacheDir(), "chat_dl_" + mid + ".zip");
            try {
                ContestApi.download(this, Suda3D.baseUrl(this) + Suda3D.API_PREFIX + "/support/files/" + mid, zip);
                File tmp = new File(getCacheDir(), "chat_unpack/" + mid);
                MarketPack.deleteRecursive(tmp);
                File dir = MarketPack.unpack(zip, tmp);
                File target = MarketPack.freeDir(MarketPack.projectsDir(this), name.isEmpty() ? dir.getName() : name);
                MarketPack.projectsDir(this).mkdirs();
                if (!dir.renameTo(target)) throw new java.io.IOException("move failed");
                MarketPack.deleteRecursive(tmp);
                zip.delete();
                Ui.ui(() -> { if (!isFinishing() && !isDestroyed()) com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("mk_saved", "Downloaded"))
                        .setMessage(String.format(Locale.US, Tr.t("mk_saved_msg", "Saved to your projects as \"%s\"."), target.getName()))
                        .setPositiveButton(Tr.t("ok", "OK"), null).show()); });
            } catch (Exception e) { zip.delete(); Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    private void showImage(String url) {
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Glide.with(this).load(ContestApi.authed(this, url)).into(iv);
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setView(iv).setPositiveButton(Tr.t("close", "Close"), null).show());
    }

    // ------------------------------------------------------------------ bubbles

    private final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        @Override public int getItemCount() { return msgs.size(); }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int t) {
            FrameLayout f = new FrameLayout(SupportChatActivity.this);
            f.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerView.ViewHolder(f) {};
        }

        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int pos) {
            FrameLayout f = (FrameLayout) h.itemView;
            f.removeAllViews();
            f.addView(bubble(msgs.get(pos)));
        }
    }

    /** Mine on the end side (accent colour), theirs on the start side; picture / project card inside; time and ticks. */
    private View bubble(JsonObject m) {
        boolean fromMod = Suda3D.bool(m, "from_mod");
        boolean mine = user > 0 ? fromMod : !fromMod;
        LinearLayout b = Ui.column(this);
        b.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 6));
        b.setBackground(Ui.rounded(mine ? 0xFF1F3A5F : Ui.SURFACE_2, Ui.dp(this, 16)));
        JsonObject sender = Suda3D.obj(m, "sender");
        if (!mine && fromMod && sender != null) {
            TextView s = MarketUi.line(this, Suda3D.str(sender, "name"), 11.5f, SudaUi.ORANGE);
            s.setTypeface(Typeface.DEFAULT_BOLD);
            b.addView(s);
        }
        String img = Suda3D.str(m, "image");
        if (!img.isEmpty()) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackground(Ui.rounded(Ui.SURFACE_3, Ui.dp(this, 12)));
            iv.setClipToOutline(true);
            iv.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
            Glide.with(this).load(ContestApi.authed(this, img)).centerCrop().into(iv);
            iv.setOnClickListener(v -> showImage(img));
            iv.setContentDescription(Tr.t("lc_picture", "Picture"));
            b.addView(iv, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 220), Ui.dp(this, 160)), this, 0, 4, 0, 4));
        }
        JsonObject file = Suda3D.obj(m, "file");
        if (file != null) {
            boolean expired = Suda3D.bool(file, "expired");
            LinearLayout fc = Ui.row(this);
            fc.setGravity(Gravity.CENTER_VERTICAL);
            fc.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            fc.setBackground(Ui.ripple(0x22000000, Ui.dp(this, 12)));
            ImageView ic = new ImageView(this);
            ic.setImageResource(R.drawable.ic_s2_folder);
            ic.setImageTintList(android.content.res.ColorStateList.valueOf(expired ? Ui.TEXT_3 : 0xFF64B5F6));
            fc.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
            LinearLayout tx = Ui.column(this);
            TextView fn = MarketUi.line(this, Suda3D.str(file, "name"), 13.5f, Ui.TEXT);
            fn.setTypeface(Typeface.DEFAULT_BOLD);
            tx.addView(fn, Ui.matchWrap());
            String sub = expired ? Tr.t("lc_expired_short", "Removed (older than {n} days)").replace("{n}", String.valueOf(projectDays))
                    : MarketActivity.sizeText(Suda3D.num(file, "size", 0)) + "  -  " + Tr.t("lc_kept", "kept {n} days").replace("{n}", String.valueOf(projectDays));
            tx.addView(MarketUi.line(this, sub, 11.5f, Ui.TEXT_3), Ui.matchWrap());
            fc.addView(tx, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 10, 0, 0, 0));
            if (!expired) fc.setOnClickListener(v -> openFile(m));
            fc.setContentDescription(Suda3D.str(file, "name") + ", " + sub);
            b.addView(fc, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 240), -2), this, 0, 4, 0, 4));
        }
        String body = Suda3D.str(m, "body");
        if (!body.isEmpty()) {
            TextView t = Ui.text(this, body, 14.5f, Ui.TEXT);
            t.setTextIsSelectable(true);
            t.setLinksClickable(true);
            android.text.util.Linkify.addLinks(t, android.text.util.Linkify.WEB_URLS);
            b.addView(t);
        }
        // time + read ticks on my messages
        long at = SudaUi.parseTime(Suda3D.str(m, "created_at"));
        String time = at > 0 ? android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(at)) : "";
        LinearLayout meta = Ui.row(this);
        meta.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        meta.addView(Ui.text(this, time, 10.5f, Ui.TEXT_3));
        if (mine) {
            boolean read = otherReadAt > 0 && at > 0 && otherReadAt >= at;
            ImageView tick = new ImageView(this);
            tick.setImageResource(R.drawable.ic_s2_checkmark);
            tick.setImageTintList(android.content.res.ColorStateList.valueOf(read ? 0xFF4FC3F7 : Ui.TEXT_3));
            tick.setContentDescription(read ? Tr.t("lc_read", "Read") : Tr.t("lc_sent", "Sent"));
            meta.addView(tick, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)), this, 4, 0, 0, 0));
            if (read) {
                ImageView tick2 = new ImageView(this);
                tick2.setImageResource(R.drawable.ic_s2_checkmark);
                tick2.setImageTintList(android.content.res.ColorStateList.valueOf(0xFF4FC3F7));
                tick2.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                meta.addView(tick2, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)), this, -8, 0, 0, 0));
            }
        }
        b.addView(meta, Ui.margins(new LinearLayout.LayoutParams(-1, -2), this, 0, 2, 0, 0));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, mine ? Gravity.END : Gravity.START);
        lp.setMargins(mine ? Ui.dp(this, 48) : 0, Ui.dp(this, 3), mine ? 0 : Ui.dp(this, 48), Ui.dp(this, 3));
        b.setLayoutParams(lp);
        b.setMinimumWidth(Ui.dp(this, 80));
        return b;
    }
}
