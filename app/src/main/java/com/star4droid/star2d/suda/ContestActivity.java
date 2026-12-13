package com.star4droid.star2d.suda;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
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
import com.star4droid.star2d.ui.PullRefresh;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;
import java.util.List;

/**
 * One contest: banner, prizes, countdown, description and rules, payment methods (with the warning), "Enter with your
 * game", the person's own entries and their state, the winners and ranking after the results, all entries.
 * Moderators also edit, end, stop (with a reason), judge every entry and announce the results here.
 */
public class ContestActivity extends Activity {
    private long id;
    private JsonObject c;
    private LinearLayout holder, entriesBox;
    private ScrollView sv;
    private int entriesPage = 1;
    private boolean entriesMore, entriesLoading;
    private String judgeFilter = "all";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        id = getIntent().getLongExtra("id", 0);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(SudaUi.topBar(this, Tr.t("ct_contest", "Contest")), Ui.matchWrap());
        sv = new ScrollView(this);
        holder = Ui.column(this);
        holder.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 32));
        sv.addView(holder);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View ch = sv.getChildAt(0);
            if (ch != null && entriesMore && !entriesLoading && y + sv.getHeight() >= ch.getHeight() - Ui.dp(this, 260)) loadEntries(false);
        });
        root.addView(new PullRefresh(this, sv, () -> { PageCache.refresh(); load(); }), new LinearLayout.LayoutParams(-1, 0, 1));
        SudaUi.setup(this, root);
        load();
    }

    private boolean dirty;
    @Override protected void onResume() {
        super.onResume();
        if (dirty || ContestsActivity.dirty && c != null) { dirty = false; PageCache.refresh(); load(); }
    }

    private void load() {
        if (c == null) {
            holder.removeAllViews();
            holder.addView(Ui.text(this, Tr.t("loading", "Loading..."), 14, Ui.TEXT_3));
        }
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.get(this, id);
                Ui.ui(() -> { if (isFinishing()) return; c = r; draw(); });
            } catch (Exception e) {
                Ui.ui(() -> { if (c == null) { holder.removeAllViews(); holder.addView(Ui.text(this, Social.err(e), 14, Ui.TEXT_3)); } else Ui.toast(this, Social.err(e)); });
            }
        });
    }

    private TextView title(String s, int icon, int color) {
        TextView t = ContestUi.pillPlain(this, icon, color, s);
        t.setTextSize(15.5f);
        t.setTextColor(Ui.TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout box() {
        LinearLayout b = Ui.column(this);
        b.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14));
        b.setBackground(Ui.rounded(Ui.SURFACE, Ui.dp(this, 16), Ui.BORDER, 1));
        return b;
    }

    private void draw() {
        holder.removeAllViews();
        String st = ContestUi.state(c);
        boolean mod = Suda3D.isMod(this);

        // the banner card itself (no click)
        holder.addView(ContestUi.card(this, c, null, false), Ui.matchWrap());
        // replace the small countdown by a big one when it runs
        if ("running".equals(st) || "upcoming".equals(st)) {
            ContestUi.Countdown cd = new ContestUi.Countdown(this, c, true).onZero(this::draw);
            LinearLayout b = box();
            b.addView(cd, Ui.matchWrap());
            holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // enter
        if ("running".equals(st)) {
            LinearLayout enter = Ui.button(this, R.drawable.ic_s2_rocket, Tr.t("ct_enter", "Enter with your game"), true, v -> enter());
            holder.addView(enter, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // my entries
        JsonArray mine = c.has("mine") && c.get("mine").isJsonArray() ? c.getAsJsonArray("mine") : new JsonArray();
        if (mine.size() > 0) {
            LinearLayout b = box();
            b.addView(title(Tr.t("ct_my_entries", "My entries"), R.drawable.ic_s2_gamepad, ContestUi.GREEN));
            for (JsonElement e : mine) b.addView(entryRow(e.getAsJsonObject(), true, st), Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
            holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // winners podium
        JsonArray win = c.has("winners") && c.get("winners").isJsonArray() ? c.getAsJsonArray("winners") : null;
        if (win != null && win.size() > 0) {
            LinearLayout b = box();
            b.addView(title(Tr.t("ct_winners_title", "Winners"), R.drawable.ic_s2_trophy, ContestUi.GOLD));
            LinearLayout pod = Ui.row(this);
            pod.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            int[] order = {1, 0, 2}; // 2nd, 1st, 3rd
            for (int k : order) {
                if (k >= win.size()) continue;
                pod.addView(podium(win.get(k).getAsJsonObject()), new LinearLayout.LayoutParams(0, -2, 1));
            }
            b.addView(pod, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
            if (win.size() > 3) {
                b.addView(title(Tr.t("ct_ranking", "Ranking"), R.drawable.ic_s2_medal, ContestUi.GREEN), Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 14, 0, 0));
                for (int i = 3; i < win.size(); i++) b.addView(entryRow(win.get(i).getAsJsonObject(), false, st), Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
            }
            holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // about
        String desc = Suda3D.str(c, "description"), rules = Suda3D.str(c, "rules");
        if (!desc.isEmpty() || !rules.isEmpty()) {
            LinearLayout b = box();
            if (!desc.isEmpty()) {
                b.addView(title(Tr.t("ct_about", "About"), R.drawable.ic_s2_info, 0xFF60A5FA));
                TextView d = Ui.text(this, desc, 14, Ui.TEXT_2);
                d.setTextIsSelectable(true);
                d.setLineSpacing(0, 1.15f);
                b.addView(d, Ui.margins(Ui.matchWrap(), this, 0, 6, 0, 0));
            }
            if (!rules.isEmpty()) {
                b.addView(title(Tr.t("ct_rules", "Rules"), R.drawable.ic_s2_document, 0xFFC4B5FD), Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, desc.isEmpty() ? 0 : 14, 0, 0));
                TextView d = Ui.text(this, rules, 14, Ui.TEXT_2);
                d.setTextIsSelectable(true);
                d.setLineSpacing(0, 1.15f);
                b.addView(d, Ui.margins(Ui.matchWrap(), this, 0, 6, 0, 0));
            }
            // Google Play: contests run in apps say Google is not a sponsor
            TextView g = Ui.text(this, Tr.t("ct_google_note", "Google is not a sponsor of this contest and is not involved in it in any way."), 11.5f, Ui.TEXT_3);
            b.addView(g, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
            holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // payment methods + warning
        JsonArray pm = c.has("payment_methods") && c.get("payment_methods").isJsonArray() ? c.getAsJsonArray("payment_methods") : new JsonArray();
        if (pm.size() > 0) {
            LinearLayout b = box();
            b.addView(title(Tr.t("ct_payment", "Prize payment methods"), R.drawable.ic_s2_wallet, ContestUi.GOLD));
            for (JsonElement e : pm) {
                JsonObject m = e.getAsJsonObject();
                LinearLayout r = Ui.column(this);
                r.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
                r.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 12)));
                TextView n = Ui.text(this, Suda3D.str(m, "name"), 14, Ui.TEXT);
                n.setTypeface(Typeface.DEFAULT_BOLD);
                r.addView(n);
                String det = Suda3D.str(m, "details");
                if (!det.isEmpty()) r.addView(Ui.text(this, det, 12.5f, Ui.TEXT_2));
                b.addView(r, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
            }
            LinearLayout warn = Ui.row(this);
            warn.setGravity(Gravity.CENTER_VERTICAL);
            warn.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            warn.setBackground(Ui.rounded(0x26FBBF24, Ui.dp(this, 12), 0x66FBBF24, 1));
            ImageView wi = new ImageView(this);
            wi.setImageResource(R.drawable.ic_s2_alert);
            wi.setImageTintList(android.content.res.ColorStateList.valueOf(0xFFFBBF24));
            warn.addView(wi, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView wt = Ui.text(this, Tr.t("ct_payment_warn", "You must have one of these ways to receive the prize, otherwise your entry will be rejected. We contact the winners through the links of their profile (WhatsApp, Telegram...)."), 12.5f, 0xFFFDE68A);
            warn.addView(wt, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 10, 0, 0, 0));
            b.addView(warn, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
            holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        }

        // moderator tools
        if (mod) holder.addView(modTools(st), Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));

        // all entries
        LinearLayout b = box();
        b.addView(title(mod ? Tr.t("ct_judging", "Entries (judging)") : Tr.t("ct_all_entries", "All entries"), R.drawable.ic_s2_people, ContestUi.GREEN));
        if (mod) b.addView(judgeFilters(), Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
        entriesBox = Ui.column(this);
        b.addView(entriesBox, Ui.matchWrap());
        holder.addView(b, Ui.margins(Ui.matchWrap(), this, 0, 12, 0, 0));
        loadEntries(true);
    }

    // ------------------------------------------------------------------ entries

    private View judgeFilters() {
        FlowRow f = new FlowRow(this, 6, 6).centered(false);
        String[] keys = {"all", "pending", "accepted", "rejected"};
        String[] labels = {Tr.t("mk_f_all", "All"), ContestUi.entryStatusLabel("pending"), ContestUi.entryStatusLabel("accepted"), ContestUi.entryStatusLabel("rejected")};
        for (int i = 0; i < keys.length; i++) {
            String k = keys[i];
            boolean on = k.equals(judgeFilter);
            TextView t = MarketUi.line(this, labels[i], 12.5f, on ? 0xFFFFFFFF : Ui.TEXT_2);
            t.setPadding(Ui.dp(this, 12), Ui.dp(this, 5), Ui.dp(this, 12), Ui.dp(this, 5));
            t.setBackground(on ? Ui.rounded(Ui.ACCENT, Ui.dp(this, 14)) : Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 14), Ui.BORDER, 1));
            t.setOnClickListener(v -> { judgeFilter = k; draw(); });
            f.addView(t);
        }
        return f;
    }

    private void loadEntries(boolean fresh) {
        if (fresh) { entriesPage = 1; entriesBox.removeAllViews(); }
        final int pg = entriesPage;
        final String st = ContestUi.state(c);
        final LinearLayout box = entriesBox;
        entriesLoading = true;
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.entries(this, id, Suda3D.isMod(this) ? judgeFilter : null, pg);
                JsonArray d = MarketApi.data(r);
                Ui.ui(() -> {
                    entriesLoading = false;
                    if (box != entriesBox) return;
                    for (JsonElement e : d) box.addView(entryRow(e.getAsJsonObject(), false, st), Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
                    if (pg == 1 && d.size() == 0) box.addView(Ui.text(this, Tr.t("ct_no_entries", "No entries yet. Be the first!"), 13, Ui.TEXT_3), Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
                    entriesMore = Suda3D.bool(r, "has_more");
                    entriesPage = pg + 1;
                });
            } catch (Exception e) { Ui.ui(() -> { entriesLoading = false; Ui.toast(this, Social.err(e)); }); }
        });
    }

    private View projectIcon(JsonObject p, int dp) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(Ui.rounded(Ui.SURFACE_3, Ui.dp(this, 12)));
        f.setClipToOutline(true);
        f.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        ImageView i = new ImageView(this);
        i.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (p != null && Suda3D.bool(p, "has_icon"))
            Glide.with(this).load(MarketApi.iconUrl(this, (long) Suda3D.num(p, "id", 0), Suda3D.str(p, "updated_at"))).centerCrop().into(i);
        else {
            i.setImageResource(R.drawable.ic_s2_gamepad);
            i.setImageTintList(android.content.res.ColorStateList.valueOf(0x88FFFFFF));
            int pd = Ui.dp(this, dp / 4f);
            i.setPadding(pd, pd, pd, pd);
        }
        f.addView(i, new FrameLayout.LayoutParams(-1, -1));
        f.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, dp), Ui.dp(this, dp)));
        return f;
    }

    /** One entry: game picture and name, author, its place / state; tap opens the game; moderators judge it. */
    private View entryRow(JsonObject e, boolean mineRow, String st) {
        JsonObject p = Suda3D.obj(e, "project");
        JsonObject u = Suda3D.obj(e, "user");
        boolean mod = Suda3D.isMod(this);
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        r.setBackground(Ui.ripple(Ui.SURFACE_2, Ui.dp(this, 14)));
        r.addView(projectIcon(p, 52));
        LinearLayout col = Ui.column(this);
        TextView n = MarketUi.line(this, p == null ? "-" : Suda3D.str(p, "name"), 14.5f, Ui.TEXT);
        n.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(n, Ui.matchWrap());
        if (u != null) col.addView(MarketUi.line(this, Suda3D.str(u, "name"), 12, 0xFF64B5F6), Ui.matchWrap());
        String status = Suda3D.str(e, "status");
        int place = (int) Suda3D.num(e, "place", 0);
        boolean finished = "finished".equals(st);
        FlowRow tags = new FlowRow(this, 6, 4).centered(false);
        if (place > 0 && (finished || mod)) tags.addView(ContestUi.pill(this, R.drawable.ic_s2_medal, ContestUi.placeColor(place), ContestUi.placeLabel(place), 11.5f));
        if (mineRow || mod) tags.addView(ContestUi.pill(this, 0, ContestUi.entryStatusColor(status), ContestUi.entryStatusLabel(status), 11.5f));
        if (tags.getChildCount() > 0) col.addView(tags, Ui.margins(Ui.matchWrap(), this, 0, 5, 0, 0));
        String reason = Suda3D.str(e, "reason");
        if ((mineRow || mod) && "rejected".equals(status) && !reason.isEmpty()) {
            TextView rt = Ui.text(this, Tr.t("ct_reason", "Reason") + ": " + reason, 12, 0xFFFCA5A5);
            col.addView(rt, Ui.margins(Ui.matchWrap(), this, 0, 4, 0, 0));
        }
        r.addView(col, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 10, 0, 6, 0));
        long eid = (long) Suda3D.num(e, "id", 0);
        if (mineRow && "running".equals(st)) {
            ImageView w = Ui.iconButton(this, R.drawable.ic_s2_delete, Tr.t("ct_withdraw", "Withdraw"), v -> withdraw(eid));
            r.addView(w);
        }
        if (mod && !mineRow) {
            ImageView j = Ui.iconButton(this, R.drawable.ic_s2_shield, Tr.t("ct_judge", "Judge"), v -> judge(e));
            r.addView(j);
        }
        long pid = p == null ? 0 : (long) Suda3D.num(p, "id", 0);
        if (pid > 0) r.setOnClickListener(v -> Social.openProject(this, pid));
        return r;
    }

    private View podium(JsonObject e) {
        JsonObject p = Suda3D.obj(e, "project");
        JsonObject u = Suda3D.obj(e, "user");
        int place = (int) Suda3D.num(e, "place", 0);
        LinearLayout col = Ui.column(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        int size = place == 1 ? 84 : 66;
        View ic = projectIcon(p, size);
        ic.setBackground(Ui.rounded(Ui.SURFACE_3, Ui.dp(this, 14), ContestUi.placeColor(place), Ui.dp(this, 2)));
        col.addView(ic);
        TextView medal = ContestUi.pill(this, R.drawable.ic_s2_medal, ContestUi.placeColor(place), "#" + place, 12);
        col.addView(medal, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 6, 0, 0));
        TextView n = MarketUi.line(this, p == null ? "-" : Suda3D.str(p, "name"), 13, Ui.TEXT);
        n.setTypeface(Typeface.DEFAULT_BOLD);
        n.setGravity(Gravity.CENTER);
        col.addView(n, Ui.margins(new LinearLayout.LayoutParams(-1, -2), this, 0, 4, 0, 0));
        if (u != null) {
            TextView a = MarketUi.line(this, Suda3D.str(u, "name"), 11.5f, 0xFF64B5F6);
            a.setGravity(Gravity.CENTER);
            col.addView(a, new LinearLayout.LayoutParams(-1, -2));
        }
        // the base of the podium: taller for the first place
        View base = new View(this);
        base.setBackground(Ui.rounded((ContestUi.placeColor(place) & 0x00FFFFFF) | 0x33000000, Ui.dp(this, 10)));
        col.addView(base, Ui.margins(new LinearLayout.LayoutParams(-1, Ui.dp(this, place == 1 ? 44 : place == 2 ? 30 : 20)), this, 0, 8, 0, 0));
        long pid = p == null ? 0 : (long) Suda3D.num(p, "id", 0);
        if (pid > 0) col.setOnClickListener(v -> Social.openProject(this, pid));
        col.setContentDescription(ContestUi.placeLabel(place) + ": " + (p == null ? "" : Suda3D.str(p, "name")));
        return col;
    }

    // ------------------------------------------------------------------ taking part

    private void enter() {
        if (!Suda3D.loggedIn(this)) { Paywall.login(this, this::enter); return; }
        if (!Suda3D.bool(c, "has_contact")) {
            com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("ct_need_contact_t", "Add a contact link"))
                    .setMessage(Tr.t("ct_need_contact", "Add a contact link (WhatsApp, Telegram...) to your profile first, so we can reach you about the prize."))
                    .setPositiveButton(Tr.t("ct_open_profile", "Open my profile"), (d, w) -> { dirty = true; Social.openProfile(this, 0); })
                    .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
            return;
        }
        Suda3D.IO.execute(() -> {
            try {
                JsonArray all = MarketApi.data(MarketApi.mine(this, ""));
                List<JsonObject> ok = new ArrayList<>();
                for (JsonElement e : all) {
                    JsonObject p = e.getAsJsonObject();
                    String st = Suda3D.str(p, "status");
                    // a game still waiting for the Market's review can enter too (accepting the entry publishes it)
                    if (("published".equals(st) || "pending".equals(st)) && !"blocks".equals(Suda3D.str(p, "kind"))) ok.add(p);
                }
                Ui.ui(() -> pickProject(ok));
            } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    static final int REQ_UPLOAD = 7301;

    /** Upload a new game to the Market; when it is up, it enters this contest (see onActivityResult). */
    private void uploadNew() {
        Intent i = new Intent(this, MarketEditActivity.class).putExtra(MarketEditActivity.EXTRA_RETURN_ID, true);
        startActivityForResult(i, REQ_UPLOAD);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_UPLOAD || res != RESULT_OK || data == null) return;
        long pid = data.getLongExtra("id", 0);
        if (pid > 0) submit(pid);
    }

    private void pickProject(List<JsonObject> ok) {
        LinearLayout list = Ui.column(this);
        list.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        AlertDialog[] dlg = new AlertDialog[1];
        // first: upload a new game, then it enters at once
        {
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            r.setBackground(Ui.ripple(0, Ui.dp(this, 12)));
            android.widget.ImageView up = new android.widget.ImageView(this);
            up.setImageResource(R.drawable.ic_s2_upload);
            up.setImageTintList(android.content.res.ColorStateList.valueOf(SudaUi.ORANGE));
            int pad = Ui.dp(this, 10);
            up.setPadding(pad, pad, pad, pad);
            up.setBackground(Ui.rounded(0x33F59E0B, Ui.dp(this, 12), SudaUi.ORANGE, 1));
            r.addView(up, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
            LinearLayout tc = Ui.column(this);
            TextView t1 = MarketUi.line(this, Tr.t("ct_upload_new", "Upload a new project"), 14.5f, SudaUi.ORANGE);
            t1.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            tc.addView(t1);
            TextView t2 = Ui.text(this, Tr.t("ct_upload_new_hint", "Choose one of your projects, then it enters this contest"), 12, Ui.TEXT_3);
            tc.addView(t2);
            r.addView(tc, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 12, 0, 0, 0));
            r.setContentDescription(Tr.t("ct_upload_new", "Upload a new project"));
            r.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); uploadNew(); });
            list.addView(r, Ui.matchWrap());
        }
        if (ok.isEmpty()) {
            TextView none = Ui.text(this, Tr.t("ct_no_projects", "Publish your game in the store first, then enter it here."), 12.5f, Ui.TEXT_3);
            none.setPadding(Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4));
            list.addView(none, Ui.matchWrap());
        } else {
            View sep = new View(this);
            sep.setBackgroundColor(Ui.BORDER);
            list.addView(sep, Ui.margins(new LinearLayout.LayoutParams(-1, 1), this, 4, 6, 4, 6));
        }
        for (JsonObject p : ok) {
            LinearLayout r = Ui.row(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
            r.setBackground(Ui.ripple(0, Ui.dp(this, 12)));
            r.addView(projectIcon(p, 44));
            LinearLayout nc = Ui.column(this);
            TextView n = MarketUi.line(this, Suda3D.str(p, "name"), 14.5f, Ui.TEXT);
            nc.addView(n);
            if ("pending".equals(Suda3D.str(p, "status"))) nc.addView(MarketUi.line(this, Tr.t("mk_pending", "Awaiting review"), 11.5f, 0xFFFFB74D));
            r.addView(nc, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 12, 0, 0, 0));
            long pid = (long) Suda3D.num(p, "id", 0);
            r.setOnClickListener(v -> { if (dlg[0] != null) dlg[0].dismiss(); submit(pid); });
            list.addView(r, Ui.matchWrap());
        }
        ScrollView s = new ScrollView(this);
        s.addView(list);
        dlg[0] = new AlertDialog.Builder(this).setTitle(Tr.t("ct_pick_game", "Pick your game")).setView(s).setNegativeButton(Tr.t("cancel", "Cancel"), null).show();
        com.star4droid.star2d.ui.Ui.fitDialog(dlg[0]);
    }

    private void submit(long pid) {
        Suda3D.IO.execute(() -> {
            try {
                ContestApi.enter(this, id, pid);
                Ui.ui(() -> { Ui.toast(this, Tr.t("ct_entered", "Your game is in. It will be reviewed.")); ContestsActivity.dirty = true; PageCache.refresh(); load(); });
            } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }

    private void withdraw(long eid) {
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setTitle(Tr.t("ct_withdraw", "Withdraw"))
                .setMessage(Tr.t("ct_withdraw_q", "Take this game out of the contest?"))
                .setPositiveButton(Tr.t("ct_withdraw", "Withdraw"), (d, w) -> Suda3D.IO.execute(() -> {
                    try {
                        ContestApi.withdraw(this, id, eid);
                        Ui.ui(() -> { ContestsActivity.dirty = true; PageCache.refresh(); load(); });
                    } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
                }))
                .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
    }

    // ------------------------------------------------------------------ moderators

    private View modTools(String st) {
        LinearLayout b = box();
        b.addView(title(Tr.t("ct_manage", "Manage"), R.drawable.ic_s2_shield, SudaUi.ORANGE));
        final boolean hidden = Suda3D.bool(c, "hidden");
        b.addView(Ui.text(this, hidden ? Tr.t("ct_hidden_note", "Hidden: only moderators see this contest. Show it when it is ready.")
                : Tr.t("ct_shown_note", "Shown: everyone sees this contest."), 13, hidden ? SudaUi.ORANGE : Ui.TEXT_3));
        FlowRow f = new FlowRow(this, 8, 8);
        f.addView(Ui.button(this, hidden ? R.drawable.ic_s2_visible : R.drawable.ic_s2_visible_off,
                hidden ? Tr.t("ct_show", "Show to users") : Tr.t("ct_hide", "Hide from users"), hidden,
                v -> confirm(hidden ? Tr.t("ct_show_q", "Show this contest to everyone?") : Tr.t("ct_hide_q", "Hide this contest from users? Only moderators will see it."),
                        () -> ContestApi.setHidden(this, id, !hidden))));
        f.addView(Ui.button(this, R.drawable.ic_s2_edit, Tr.t("edit", "Edit"), false,
                v -> { dirty = true; startActivity(new Intent(this, ContestEditActivity.class).putExtra("json", c.toString())); }));
        if ("running".equals(st)) f.addView(Ui.button(this, R.drawable.ic_s2_timer, Tr.t("ct_end_now", "End now"), false, v -> confirm(Tr.t("ct_end_now_q", "Close the entries now and start judging?"), () -> ContestApi.end(this, id))));
        if ("running".equals(st) || "upcoming".equals(st)) f.addView(Ui.button(this, R.drawable.ic_s2_stop, Tr.t("ct_stop", "Stop"), false, v -> stopDialog()));
        if ("judging".equals(st)) f.addView(Ui.button(this, R.drawable.ic_s2_trophy, Tr.t("ct_announce", "Announce results"), true,
                v -> confirm(Tr.t("ct_announce_q", "Announce the results? Places and badges are given and the entries can be changed again."), () -> ContestApi.results(this, id))));
        f.addView(Ui.button(this, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), false, v -> new AlertDialog.Builder(this)
                .setTitle(Tr.t("delete", "Delete")).setMessage(Tr.t("ct_delete_q", "Delete this contest and its entries list? The games stay in the store."))
                .setPositiveButton(Tr.t("delete", "Delete"), (d, w) -> Suda3D.IO.execute(() -> {
                    try { ContestApi.delete(this, id); Ui.ui(() -> { ContestsActivity.dirty = true; finish(); }); }
                    catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
                })).setNegativeButton(Tr.t("cancel", "Cancel"), null).show()));
        b.addView(f, Ui.margins(Ui.matchWrap(), this, 0, 10, 0, 0));
        return b;
    }

    private interface Call { void run() throws Exception; }

    private void confirm(String q, Call call) {
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(this).setMessage(q)
                .setPositiveButton(Tr.t("ok", "OK"), (d, w) -> Suda3D.IO.execute(() -> {
                    try { call.run(); Ui.ui(() -> { ContestsActivity.dirty = true; PageCache.refresh(); load(); }); }
                    catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
                }))
                .setNegativeButton(Tr.t("cancel", "Cancel"), null).show());
    }

    private void stopDialog() {
        EditText e = Ui.input(this, "", Tr.t("ct_stop_reason", "Why is it stopped? (participants see this)"));
        e.setSingleLine(false);
        e.setMinLines(2);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        col.addView(e);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(Tr.t("ct_stop", "Stop")).setView(col)
                .setPositiveButton(Tr.t("ct_stop", "Stop"), null).setNegativeButton(Tr.t("cancel", "Cancel"), null).create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String r = e.getText().toString().trim();
            if (r.length() < 3) { e.setError(Tr.t("ct_reason_needed", "Write the reason.")); return; }
            d.dismiss();
            Suda3D.IO.execute(() -> {
                try { ContestApi.stop(this, id, r); Ui.ui(() -> { ContestsActivity.dirty = true; PageCache.refresh(); load(); }); }
                catch (Exception ex) { Ui.ui(() -> Ui.toast(this, Social.err(ex))); }
            });
        }));
        d.show();
        com.star4droid.star2d.ui.Ui.fitDialog(d);
    }

    /** Accept (with a place, optional) / exclude (with a reason) / back to pending; the participant gets a notification. */
    private void judge(JsonObject e) {
        long eid = (long) Suda3D.num(e, "id", 0);
        JsonObject u = Suda3D.obj(e, "user");
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 20), Ui.dp(this, 8), Ui.dp(this, 20), 0);
        // the person's contact links (the prize is arranged there)
        JsonObject contact = Suda3D.obj(e, "contact");
        if (contact != null && contact.size() > 0) {
            col.addView(Ui.text(this, Tr.t("ct_contact", "Contact"), 12.5f, Ui.TEXT_3));
            FlowRow links = new FlowRow(this, 8, 6).centered(false);
            for (int i = 0; i < ProfileActivity.LINK_KEYS.length; i++) {
                String k = ProfileActivity.LINK_KEYS[i], v = Suda3D.str(contact, k);
                if (v.isEmpty()) continue;
                TextView t = ContestUi.pill(this, ProfileActivity.linkIcon(this, k), ProfileActivity.LINK_COLORS[i], ProfileActivity.LINK_NAMES[i], 12);
                t.setOnClickListener(x -> {
                    if (v.startsWith("https://")) { try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(v))); } catch (Exception ignored) {} }
                    else { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Star3D", v)); Ui.toast(this, v); }
                });
                links.addView(t);
            }
            col.addView(links, Ui.margins(Ui.matchWrap(), this, 0, 6, 0, 12));
        }
        EditText place = Ui.input(this, Suda3D.num(e, "place", 0) > 0 ? String.valueOf((int) Suda3D.num(e, "place", 0)) : "", Tr.t("ct_place_hint", "Place (optional, for accepted)"));
        place.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        col.addView(place, Ui.matchWrap());
        EditText reason = Ui.input(this, Suda3D.str(e, "reason"), Tr.t("ct_reason_hint", "Reason (needed to exclude)"));
        reason.setSingleLine(false);
        col.addView(reason, Ui.margins(Ui.matchWrap(), this, 0, 8, 0, 0));
        String name = u == null ? "" : Suda3D.str(u, "name");
        AlertDialog d = new AlertDialog.Builder(this).setTitle(Tr.t("ct_judge", "Judge") + (name.isEmpty() ? "" : ": " + name)).setView(col)
                .setPositiveButton(Tr.t("ct_accept", "Accept"), null)
                .setNegativeButton(Tr.t("ct_exclude", "Exclude"), null)
                .setNeutralButton(ContestUi.entryStatusLabel("pending"), null).create();
        d.setOnShowListener(x -> {
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                int pl = 0;
                try { pl = Integer.parseInt(place.getText().toString().trim()); } catch (Exception ignored) {}
                d.dismiss();
                doJudge(eid, "accepted", null, pl);
            });
            d.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
                String r = reason.getText().toString().trim();
                if (r.isEmpty()) { reason.setError(Tr.t("ct_reason_needed", "Write the reason.")); return; }
                d.dismiss();
                doJudge(eid, "rejected", r, 0);
            });
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> { d.dismiss(); doJudge(eid, "pending", null, 0); });
        });
        d.show();
        com.star4droid.star2d.ui.Ui.fitDialog(d);
    }

    private void doJudge(long eid, String status, String reason, int place) {
        Suda3D.IO.execute(() -> {
            try {
                ContestApi.judge(this, id, eid, status, reason, place);
                Ui.ui(() -> { PageCache.refresh(); load(); });
            } catch (Exception e) { Ui.ui(() -> Ui.toast(this, Social.err(e))); }
        });
    }
}
