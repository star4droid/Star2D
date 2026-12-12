package com.star4droid.star2d.suda;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The project Market: community projects and games, browsed as a grid or a list. */
public class MarketActivity extends Activity {
    private static final String PREF_GRID = "market_grid";

    private final List<JsonObject> items = new ArrayList<>();
    private final List<JsonObject> featured = new ArrayList<>();
    /** Projects taking part in contests: their own strip under Editor's Choice. */
    private final List<JsonObject> contestItems = new ArrayList<>();
    private volatile boolean exclContest;
    /** "See all" of the contests strip: the contest entries first, then the other projects under a title. */
    private boolean contestsFirst;
    private int phase;
    private volatile boolean excl;
    private RecyclerView rv;
    private GridLayoutManager lm;
    private Adapter adapter;
    private TextView state;
    private EditText search;
    private ImageView viewToggle;
    private LinearLayout chips;
    private boolean grid = true, loading, more, mineMode;
    /** The Blocks Store tab: shared custom blocks and whole block sections (kind "blocks"). */
    private boolean blocks;
    private TextView tabProjects, tabBlocks;
    private ImageView uploadBtn;
    private String kind = "", sort = "";
    private int page = 1, gen;
    private TextView[] chipViews;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        grid = Ui.prefs(this).getBoolean(PREF_GRID, true);
        blocks = getIntent().getBooleanExtra("blocks", false);
        contestsFirst = getIntent().getBooleanExtra("contests_first", false);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);

        viewToggle = Ui.iconButton(this, grid ? R.drawable.ic_s2_view_list : R.drawable.ic_s2_view_grid, Tr.t("mk_view", "Grid / List"), v -> toggleView());
        ImageView upload = uploadBtn = Ui.iconButton(this, R.drawable.ic_s2_upload, Tr.t("mk_upload", "Upload a project"), v -> upload());
        LinearLayout bar = SudaUi.topBar(this, contestsFirst ? Tr.t("ct_from_contests", "From contests") : Tr.t("mk_title", "Market"), viewToggle, upload);
        // "Experimental" tag next to the title
        TextView exp = Ui.text(this, Tr.t("mk_experimental", "Experimental"), 10.5f, 0xFF1B1300);
        exp.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        exp.setPadding(Ui.dp(this, 7), Ui.dp(this, 2), Ui.dp(this, 7), Ui.dp(this, 2));
        exp.setBackground(Ui.rounded(SudaUi.ORANGE, Ui.dp(this, 9)));
        bar.addView(exp, 2, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 0, 6, 0));
        Ui.fitIconRow(this, bar, 150);
        root.addView(bar, Ui.matchWrap());

        // search
        search = Ui.input(this, "", "");
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, a, e) -> { reload(); return true; });
        search.addTextChangedListener(new TextWatcher() {
            Runnable r;
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void afterTextChanged(Editable s) {
                search.removeCallbacks(r);
                r = MarketActivity.this::reload;
                search.postDelayed(r, 450);
            }
        });
        LinearLayout sb = Ui.column(this);
        sb.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 4));
        // store tabs, above the search field: projects and games | the Blocks Store
        LinearLayout tabs = Ui.row(this);
        tabs.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 12), Ui.BORDER, 1));
        tabs.setPadding(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        tabProjects = tab(R.drawable.ic_s2_gamepad, Tr.t("mk_tab_projects", "Projects"), false);
        tabBlocks = tab(R.drawable.ic_s2_blocks, Tr.t("mk_tab_blocks", "Blocks Store"), true);
        tabs.addView(tabProjects, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1));
        tabs.addView(tabBlocks, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1));
        sb.addView(tabs, Ui.margins(Ui.matchWrap(), this, 0, 0, 0, 8));
        sb.addView(search, Ui.matchWrap());
        // filters
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        chips = Ui.row(this);
        hs.addView(chips);
        buildChips();
        sb.addView(hs, Ui.matchWrap());
        if (!contestsFirst) root.addView(sb, Ui.matchWrap());

        // list
        FrameLayout body = new FrameLayout(this);
        rv = new RecyclerView(this);
        rv.setClipToPadding(false);
        rv.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 20));
        adapter = new Adapter();
        lm = new GridLayoutManager(this, spans());
        lm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override public int getSpanSize(int position) {
                if (position < adapter.off()) return lm.getSpanCount();
                int i = position - adapter.off();
                return i < items.size() && items.get(i).has("_header") ? lm.getSpanCount() : 1;
            }
        });
        rv.setLayoutManager(lm);
        rv.setAdapter(adapter);
        rv.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(RecyclerView r, int dx, int dy) {
                if (dy > 0 && more && !loading && lm.findLastVisibleItemPosition() >= adapter.getItemCount() - 4) load(false);
            }
        });
        com.star4droid.star2d.ui.PullRefresh pull = new com.star4droid.star2d.ui.PullRefresh(this, rv, () -> { PageCache.refresh(); reload(); });
        body.addView(pull, Ui.match());
        state = Ui.text(this, "", 14, Ui.TEXT_3);
        state.setGravity(Gravity.CENTER);
        state.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), 0);
        body.addView(state, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        SudaUi.setup(this, root);
        paintMode();
        reload();
    }

    private TextView tab(int icon, String label, boolean isBlocks) {
        TextView t = Ui.text(this, label, 13.5f, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        android.graphics.drawable.Drawable d = getDrawable(icon).mutate();
        d.setBounds(0, 0, Ui.dp(this, 18), Ui.dp(this, 18));
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(this, 6));
        t.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        t.setOnClickListener(v -> switchStore(isBlocks));
        return t;
    }

    private void switchStore(boolean toBlocks) {
        if (blocks == toBlocks) return;
        blocks = toBlocks;
        mineMode = false;
        reviewMode = false;
        sort = "";
        kind = blocks ? BlocksPack.KIND : "";
        search.setText(""); // the watcher reloads after its short delay; reload now as well
        buildChips();
        paintMode();
        reload();
    }

    /** Filters of the current store: projects have the project / game filters, the Blocks Store has none. */
    private String[] chipKeys() {
        // moderators: "Review" lists the uploads waiting for review (when review is turned on in the admin site)
        if (!blocks && Suda3D.isMod(this)) return new String[]{"", "project", "game", "popular", "mine", "review"};
        return blocks ? new String[]{"", "popular", "mine"} : new String[]{"", "project", "game", "popular", "mine"};
    }

    private void buildChips() {
        chips.removeAllViews();
        String[] keys = chipKeys();
        chipViews = new TextView[keys.length];
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            String label;
            switch (key) {
                case "project": label = Tr.t("mk_f_projects", "Projects"); break;
                case "game": label = Tr.t("mk_f_games", "Games"); break;
                case "popular": label = Tr.t("mk_f_popular", "Popular"); break;
                case "mine": label = Tr.t("mk_f_mine", "Mine"); break;
                case "review": label = Tr.t("mk_f_review", "Review"); break;
                default: label = Tr.t("mk_f_all", "All");
            }
            TextView c = Ui.text(this, label, 13, Ui.TEXT);
            c.setGravity(Gravity.CENTER);
            c.setSingleLine(true);
            c.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 6));
            c.setOnClickListener(v -> pick(key));
            chipViews[i] = c;
            chips.addView(c, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 6, 8, 6));
        }
    }

    private void paintMode() {
        if (blocks) kind = BlocksPack.KIND;
        for (TextView t : new TextView[]{tabProjects, tabBlocks}) {
            boolean on = (t == tabBlocks) == blocks;
            t.setBackground(on ? Ui.rounded(Ui.ACCENT, Ui.dp(this, 9)) : null);
            t.setTextColor(on ? 0xFFFFFFFF : Ui.TEXT_2);
            for (android.graphics.drawable.Drawable d : t.getCompoundDrawablesRelative()) if (d != null) d.setTint(on ? 0xFFFFFFFF : Ui.TEXT_2);
        }
        search.setHint(blocks ? Tr.t("mk_search_blocks", "Search blocks") : Tr.t("mk_search", "Search projects"));
        uploadBtn.setContentDescription(blocks ? Tr.t("mk_share_blocks", "Share blocks") : Tr.t("mk_upload", "Upload a project"));
        paintChips();
    }

    @Override protected void onResume() { super.onResume(); if (!items.isEmpty() || !loading) { /* refresh after edits/uploads */ if (stale) { stale = false; reload(); } } }
    private boolean stale;
    /** Set by the detail / edit screens when something changed. */
    public static volatile boolean dirty;
    @Override protected void onStart() { super.onStart(); if (dirty) { dirty = false; stale = true; } }

    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); lm.setSpanCount(spans()); }

    private int spans() {
        if (!grid) return 1;
        float w = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        return Math.max(2, (int) (w / 170));
    }

    private void toggleView() {
        grid = !grid;
        Ui.prefs(this).edit().putBoolean(PREF_GRID, grid).apply();
        viewToggle.setImageResource(grid ? R.drawable.ic_s2_view_list : R.drawable.ic_s2_view_grid);
        lm.setSpanCount(spans());
        adapter.notifyDataSetChanged();
    }

    private boolean reviewMode;

    private void pick(String key) {
        reviewMode = "review".equals(key);
        mineMode = "mine".equals(key);
        sort = "popular".equals(key) ? "popular" : "";
        kind = blocks ? BlocksPack.KIND : "project".equals(key) || "game".equals(key) ? key : "";
        if (mineMode && !Suda3D.loggedIn(this)) { Paywall.login(this, () -> pick("mine")); return; }
        paintChips();
        reload();
    }

    private void paintChips() {
        String cur = reviewMode ? "review" : mineMode ? "mine" : !sort.isEmpty() ? "popular" : blocks ? "" : kind;
        String[] keys = chipKeys();
        for (int i = 0; i < chipViews.length; i++) {
            boolean on = keys[i].equals(cur);
            chipViews[i].setBackground(on ? Ui.rounded(Ui.ACCENT, Ui.dp(this, 16)) : Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 16), Ui.BORDER, 1));
        }
    }

    private void upload() {
        if (!Suda3D.loggedIn(this)) { Paywall.login(this, this::upload); return; }
        startActivity(new Intent(this, MarketEditActivity.class).putExtra("blocks", blocks));
    }

    private void reload() { load(true); }

    private void load(boolean fresh) {
        if (fresh) { page = 1; more = false; phase = 0; items.clear(); adapter.notifyDataSetChanged(); }
        if (contestsFirst) { loadContestsFirst(); return; }
        final int my = ++gen;
        loading = true;
        state.setText(fresh ? Tr.t("mk_loading", "Loading…") : "");
        final String q = search.getText().toString(), k = kind, so = sort;
        final int pg = page;
        final boolean mineReq = mineMode, blk = blocks, reviewReq = reviewMode;
        final boolean plain = k.isEmpty() && so.isEmpty() && !mineReq && !reviewReq && q.trim().isEmpty();
        Suda3D.IO.execute(() -> {
            try {
                if (plain && pg == 1) {
                    // Editor's Choice (own strip on top); the older server answers without it and the list then keeps them in place
                    try {
                        List<JsonObject> f = new ArrayList<>();
                        for (JsonElement e : MarketApi.data(CommunityApi.featured(this))) f.add(e.getAsJsonObject());
                        excl = !f.isEmpty();
                        runOnUiThread(() -> { featured.clear(); featured.addAll(f); });
                    } catch (Exception ignored) { excl = false; runOnUiThread(featured::clear); }
                    // projects of the contests: their own strip, not repeated in the list below
                    if (!blk) {
                        try {
                            List<JsonObject> f = new ArrayList<>();
                            for (JsonElement e : MarketApi.data(MarketApi.contestEntries(this, 1))) f.add(e.getAsJsonObject());
                            exclContest = !f.isEmpty();
                            runOnUiThread(() -> { contestItems.clear(); contestItems.addAll(f); });
                        } catch (Exception ignored) { exclContest = false; runOnUiThread(contestItems::clear); }
                    }
                } else if (!plain) { excl = false; exclContest = false; runOnUiThread(() -> { featured.clear(); contestItems.clear(); }); }
                JsonObject o = reviewReq ? MarketApi.reviewQueue(this, pg)
                        : mineReq ? MarketApi.mine(this, blk ? BlocksPack.KIND : "") : MarketApi.list(this, q, k, so, pg, 0, plain && excl, plain && exclContest);
                JsonArray arr = MarketApi.data(o);
                int last = reviewReq ? (Suda3D.bool(o, "has_more") ? pg + 1 : pg) : (int) Suda3D.num(o, "last_page", 1);
                runOnUiThread(() -> {
                    if (my != gen || isFinishing()) return;
                    for (JsonElement e : arr) {
                        JsonObject it = e.getAsJsonObject();
                        // an older server ignores the kind of "mine": keep each store to its own uploads
                        if (mineReq && blk != BlocksPack.KIND.equals(Suda3D.str(it, "kind"))) continue;
                        items.add(it);
                    }
                    adapter.notifyDataSetChanged();
                    page = pg + 1;
                    more = !mineReq && pg < last;
                    loading = false;
                    state.setText(items.isEmpty() && reviewReq ? Tr.t("mk_review_empty", "Nothing is waiting for review.") : items.isEmpty() ? (blk && !mineReq ? Tr.t("mk_empty_blocks", "No shared blocks yet. Be the first: tap the upload button to share your custom blocks.")
                            : Tr.t(mineReq ? "mk_empty_mine" : "mk_empty", mineReq ? "You have not uploaded anything yet." : "Nothing here yet.")) : "");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (my != gen || isFinishing()) return;
                    loading = false;
                    state.setText(items.isEmpty() ? Suda3D.message(e) + "\n\n" + Tr.t("mk_tap_retry", "Tap to retry") : "");
                    state.setOnClickListener(v -> { state.setOnClickListener(null); reload(); });
                });
            }
        });
    }

    static String sizeText(double bytes) {
        return bytes >= 1048576 ? String.format(Locale.US, "%.1f MB", bytes / 1048576) : String.format(Locale.US, "%.0f KB", Math.max(1, bytes / 1024));
    }

    // ------------------------------------------------------------ adapter

    /** The Editor's Choice / contests strips show only in the plain "All" view (no search, filter or sort). */
    private boolean plainView() { return !contestsFirst && kind.isEmpty() && sort.isEmpty() && !mineMode && search.getText().toString().trim().isEmpty(); }
    private boolean stripOn() { return !featured.isEmpty() && plainView(); }
    private boolean contestStripOn() { return !contestItems.isEmpty() && plainView() && !blocks; }

    /** "See all" of the contests strip: every contest entry, then the other projects under their own title. */
    private void loadContestsFirst() {
        final int my = ++gen;
        loading = true;
        final int pg = page, ph = phase;
        if (items.isEmpty()) state.setText(Tr.t("mk_loading", "Loading…"));
        Suda3D.IO.execute(() -> {
            try {
                JsonObject o = ph == 0 ? MarketApi.contestEntries(this, pg) : MarketApi.list(this, "", "", "", pg, 0, false, true);
                JsonArray arr = MarketApi.data(o);
                int last = (int) Suda3D.num(o, "last_page", 1);
                runOnUiThread(() -> {
                    if (my != gen || isFinishing()) return;
                    if (ph == 1 && pg == 1 && arr.size() > 0) {
                        JsonObject h = new JsonObject();
                        h.addProperty("_header", Tr.t("ct_other_projects", "All projects"));
                        items.add(h);
                    }
                    for (JsonElement e : arr) items.add(e.getAsJsonObject());
                    adapter.notifyDataSetChanged();
                    loading = false;
                    if (pg < last) { page = pg + 1; more = true; }
                    else if (ph == 0) { phase = 1; page = 1; more = true; }
                    else more = false;
                    state.setText(items.isEmpty() ? Tr.t("mk_empty", "Nothing here yet.") : "");
                    // the first phase may be short: go on with the rest without waiting for a scroll
                    if (more && lm.findLastVisibleItemPosition() >= adapter.getItemCount() - 4) rv.post(() -> load(false));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (my != gen || isFinishing()) return;
                    loading = false;
                    state.setText(items.isEmpty() ? Suda3D.message(e) + "\n\n" + Tr.t("mk_tap_retry", "Tap to retry") : "");
                    state.setOnClickListener(v -> { state.setOnClickListener(null); reload(); });
                });
            }
        });
    }

    private final class Adapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        int off() { return (stripOn() ? 1 : 0) + (contestStripOn() ? 1 : 0); }
        @Override public int getItemCount() { return items.size() + off(); }
        @Override public int getItemViewType(int pos) {
            if (pos < off()) return pos == 0 && stripOn() ? 1 : 2;
            return items.get(pos - off()).has("_header") ? 3 : 0;
        }

        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p, int type) {
            FrameLayout f = new FrameLayout(MarketActivity.this);
            f.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new RecyclerView.ViewHolder(f) {};
        }

        private final int[] risen = {-1};
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h, int pos) {
            FrameLayout f = (FrameLayout) h.itemView;
            f.removeAllViews();
            com.star4droid.star2d.ui.Motion.riseOnce(h.itemView, pos, risen);
            int type = getItemViewType(pos);
            if (type == 1) { f.addView(strip()); return; }
            if (type == 2) { f.addView(contestStrip()); return; }
            if (type == 3) { f.addView(header(Suda3D.str(items.get(pos - off()), "_header"))); return; }
            f.addView(card(items.get(pos - off()), grid, false));
        }
    }

    /** "Editor's Choice": a horizontal strip, part of the same vertical scroll. */
    private View strip() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), 0, Ui.dp(this, 6));
        LinearLayout head = Ui.row(this);
        head.addView(Social.plainIcon(this, R.drawable.ic_s2_star_badge, 20));
        TextView t = Ui.text(this, Tr.t("sc_editor_choice", "Editor's Choice"), 14, 0xFFFFB300);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(this, 6), 0, 0, 0);
        head.addView(t);
        col.addView(head);
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        hs.addView(row);
        for (JsonObject m : featured) {
            View c = card(m, true, true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dp(this, 150), -2);
            row.addView(c, lp);
        }
        col.addView(hs, Ui.margins(Ui.matchWrap(), this, 0, 6, 0, 0));
        return col;
    }

    /** "From contests": the projects taking part in contests, with See all (contests first, then the rest). */
    private View contestStrip() {
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 4), Ui.dp(this, 2), 0, Ui.dp(this, 6));
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(this);
        ic.setImageResource(R.drawable.ic_s2_trophy);
        ic.setImageTintList(android.content.res.ColorStateList.valueOf(0xFF4ADE80));
        head.addView(ic, new LinearLayout.LayoutParams(Ui.dp(this, 20), Ui.dp(this, 20)));
        TextView t = MarketUi.line(this, Tr.t("ct_from_contests", "From contests"), 14, 0xFF4ADE80);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView all = MarketUi.line(this, Tr.t("ct_see_all", "See all"), 13, SudaUi.ORANGE);
        all.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        all.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        all.setBackground(Ui.ripple(0, Ui.dp(this, 10)));
        all.setOnClickListener(v -> startActivity(new Intent(this, MarketActivity.class).putExtra("contests_first", true)));
        head.addView(all, new LinearLayout.LayoutParams(-2, -2));
        col.addView(head, Ui.margins(Ui.matchWrap(), this, 0, 6, 8, 0));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(this);
        hs.addView(row);
        for (JsonObject m : contestItems) row.addView(card(m, true, true), new LinearLayout.LayoutParams(Ui.dp(this, 150), -2));
        col.addView(hs, Ui.margins(Ui.matchWrap(), this, 0, 6, 0, 0));
        return col;
    }

    private View header(String text) {
        TextView t = MarketUi.line(this, text, 14, Ui.TEXT);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 4));
        return t;
    }

    /** Cover of a grid card: as wide as the card, a fixed shape whatever the picture. */
    private static final class Cover extends FrameLayout {
        Cover(android.content.Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            super.onMeasure(w, MeasureSpec.makeMeasureSpec((int) (width * 0.70f), MeasureSpec.EXACTLY));
        }
    }

    /**
     * One store card. Grid: the picture fills the top with the kind on it, then name, author and a line of icons with
     * numbers. List: the picture on the side, the description under the name. Every line is one line (… when long),
     * so names and numbers are never squeezed. Editor's Choice: warm card colour and a star badge on the picture.
     */
    private View card(JsonObject m, boolean gridMode, boolean inStrip) {
        boolean ed = Suda3D.bool(m, "editor_choice");
        FrameLayout wrap = new FrameLayout(this);
        int mg = Ui.dp(this, 5);
        wrap.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
        LinearLayout card = Ui.column(this);
        card.setOrientation(gridMode ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        card.setGravity(gridMode ? Gravity.START : Gravity.CENTER_VERTICAL);
        int pad = Ui.dp(this, gridMode ? 6 : 10);
        card.setPadding(pad, pad, pad, gridMode ? Ui.dp(this, 10) : pad);
        card.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                ed ? Ui.rounded(0xFF2E2614, Ui.dp(this, 16), 0xFF9A7418, Ui.dp(this, 1)) : Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 16), Ui.BORDER, 1), null));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-1, -2);
        clp.setMargins(mg, mg, mg, mg);
        wrap.addView(card, clp);

        // ---- picture (with the kind on it in the grid)
        FrameLayout cover = gridMode ? new Cover(this) : new FrameLayout(this);
        cover.setBackground(Ui.rounded(Ui.SURFACE_3, Ui.dp(this, 12)));
        cover.setClipToOutline(true);
        cover.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        long id = (long) Suda3D.num(m, "id", 0);
        if (m.has("has_icon") && m.get("has_icon").getAsBoolean())
            Glide.with(this).load(MarketApi.iconUrl(this, id, Suda3D.str(m, "updated_at"))).centerCrop().into(icon);
        else {
            // no picture: the kind's icon on a soft tint of its colour
            int kc = MarketUi.kindColor(m);
            cover.setBackground(Ui.rounded((kc & 0x00FFFFFF) | 0x22000000, Ui.dp(this, 12)));
            icon.setImageResource(MarketUi.kindIcon(m));
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setImageTintList(android.content.res.ColorStateList.valueOf((kc & 0x00FFFFFF) | 0xAA000000));
            int ip = Ui.dp(this, gridMode ? 30 : 16);
            icon.setPadding(ip, ip, ip, ip);
        }
        cover.addView(icon, new FrameLayout.LayoutParams(-1, -1));
        if (gridMode) {
            TextView kp = MarketUi.pill(this, MarketUi.kindIcon(m), MarketUi.kindColor(m), MarketUi.kindLabel(m), true);
            FrameLayout.LayoutParams kl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            kl.setMargins(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), 0);
            cover.addView(kp, kl);
        }
        JsonObject ct = m.has("contest") && m.get("contest").isJsonObject() ? m.getAsJsonObject("contest") : null;
        if (ct != null && gridMode) {
            int place = (int) Suda3D.num(ct, "place", 0);
            TextView cp = MarketUi.pill(this, R.drawable.ic_s2_trophy, place > 0 ? ContestUi.placeColor(place) : 0xFF4ADE80,
                    place > 0 ? ContestUi.placeLabel(place) : Tr.t("ct_entry", "Contest"), true);
            FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
            cl.setMargins(Ui.dp(this, 6), 0, Ui.dp(this, 6), Ui.dp(this, 6));
            cover.addView(cp, cl);
        }
        if (ed) {
            ImageView badge = new ImageView(this);
            badge.setImageResource(R.drawable.ic_s2_star_badge);
            badge.setBackgroundResource(R.drawable.editor_badge_bg);
            int p2 = Ui.dp(this, 4);
            badge.setPadding(p2, p2, p2, p2);
            FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(Ui.dp(this, 26), Ui.dp(this, 26), Gravity.TOP | Gravity.END);
            bl.setMargins(0, Ui.dp(this, 6), Ui.dp(this, 6), 0);
            cover.addView(badge, bl);
        }
        int lsz = Ui.dp(this, 76);
        card.addView(cover, gridMode ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(lsz, lsz));

        // ---- texts
        LinearLayout texts = Ui.column(this);
        TextView name = MarketUi.line(this, Suda3D.str(m, "name"), 15, Ui.TEXT);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        texts.addView(name, Ui.matchWrap());
        String author = Suda3D.str(m, "author");
        if (!author.isEmpty()) {
            android.text.SpannableStringBuilder ab = new android.text.SpannableStringBuilder();
            MarketUi.add(this, ab, R.drawable.flm_person_filled, 0xFF64B5F6, author, 0xFF64B5F6);
            TextView au = MarketUi.line(this, ab, 12, 0xFF64B5F6);
            au.setPadding(0, Ui.dp(this, 2), 0, 0);
            long aid = (long) Suda3D.num(m, "author_id", 0);
            if (aid > 0) au.setOnClickListener(v -> Social.openProfile(this, aid));
            au.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            texts.addView(au, new LinearLayout.LayoutParams(-2, -2));
        }
        if (!gridMode) {
            String d = Suda3D.str(m, "description");
            if (!d.isEmpty()) {
                TextView dt = Ui.text(this, d, 12.5f, Ui.TEXT_2);
                dt.setMaxLines(2);
                dt.setEllipsize(android.text.TextUtils.TruncateAt.END);
                dt.setPadding(0, Ui.dp(this, 3), 0, 0);
                texts.addView(dt, Ui.matchWrap());
            }
        }
        TextView st = MarketUi.line(this, MarketUi.stats(this, m, !gridMode), 12, Ui.TEXT_2);
        st.setPadding(0, Ui.dp(this, 6), 0, 0);
        texts.addView(st, Ui.matchWrap());
        LinearLayout tags = Ui.row(this);
        if (!gridMode) tags.addView(MarketUi.pill(this, MarketUi.kindIcon(m), MarketUi.kindColor(m), MarketUi.kindLabel(m), false));
        boolean mine = m.has("mine") && m.get("mine").getAsBoolean();
        String mst = Suda3D.str(m, "status");
        boolean hidden = "hidden".equals(mst), pending = "pending".equals(mst), rejected = "rejected".equals(mst);
        if (mine || hidden || pending || rejected) {
            String tx = hidden ? Tr.t("mk_hidden", "Hidden by admin") : pending ? Tr.t("mk_pending", "Awaiting review")
                    : rejected ? Tr.t("mk_rejected", "Not approved") : Tr.t("mk_yours", "Yours");
            TextView tag = MarketUi.line(this, tx, 11, hidden || rejected ? 0xFFFF8A65 : pending ? 0xFFFFB74D : SudaUi.ORANGE);
            tag.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            tag.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
            tag.setBackground(Ui.rounded(0x26FF9800, Ui.dp(this, 10)));
            LinearLayout.LayoutParams tl2 = new LinearLayout.LayoutParams(-2, -2);
            if (tags.getChildCount() > 0) tl2.setMarginStart(Ui.dp(this, 6));
            tags.addView(tag, tl2);
        }
        if (tags.getChildCount() > 0) texts.addView(tags, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 6, 0, 0));
        LinearLayout.LayoutParams tl = gridMode ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, 1);
        if (gridMode) { tl.topMargin = Ui.dp(this, 8); tl.setMarginStart(Ui.dp(this, 4)); tl.setMarginEnd(Ui.dp(this, 4)); }
        else tl.setMarginStart(Ui.dp(this, 12));
        card.addView(texts, tl);
        card.setOnClickListener(v -> startActivity(new Intent(this, MarketDetailActivity.class).putExtra("json", m.toString())));
        card.setContentDescription(MarketUi.spoken(m) + (mine ? ", " + Tr.t("mk_yours", "Yours") : "") + (hidden ? ", " + Tr.t("mk_hidden", "Hidden by admin") : ""));
        com.star4droid.star2d.ui.Motion.press(card, 0.97f);
        return wrap;
    }
}
