package com.star4droid.star2d.suda;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.PullRefresh;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

/** Contests: banners by state (live and upcoming first), pull down to refresh; moderators create contests from here. */
public class ContestsActivity extends Activity {
    public static volatile boolean dirty;
    private static final String[] TABS = {"active", "finished", "stopped"};
    private String tab = "active";
    private LinearLayout list, tabsRow;
    private TextView state;
    private ScrollView sv;
    private int page = 1, gen;
    private boolean more, loading;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout bar;
        if (Suda3D.isMod(this)) {
            ImageView add = Ui.iconButton(this, R.drawable.ic_s2_add, Tr.t("ct_new", "New contest"), v -> startActivity(new Intent(this, ContestEditActivity.class)));
            bar = SudaUi.topBar(this, Tr.t("ct_title", "Contests"), add);
        } else bar = SudaUi.topBar(this, Tr.t("ct_title", "Contests"));
        root.addView(bar, Ui.matchWrap());

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        tabsRow = Ui.row(this);
        tabsRow.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 4));
        hs.addView(tabsRow);
        root.addView(hs, Ui.matchWrap());
        paintTabs();

        sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 28));
        list = Ui.column(this);
        col.addView(list, Ui.matchWrap());
        state = Ui.text(this, "", 14, Ui.TEXT_3);
        state.setGravity(Gravity.CENTER);
        state.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), 0);
        col.addView(state, Ui.matchWrap());
        sv.addView(col);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View c = sv.getChildAt(0);
            if (c != null && more && !loading && y + sv.getHeight() >= c.getHeight() - Ui.dp(this, 300)) load(false);
        });
        root.addView(new PullRefresh(this, sv, () -> { PageCache.refresh(); load(true); }), new LinearLayout.LayoutParams(-1, 0, 1));
        SudaUi.setup(this, root);
        load(true);
    }

    @Override protected void onResume() {
        super.onResume();
        if (dirty) { dirty = false; PageCache.refresh(); load(true); }
    }

    private void paintTabs() {
        tabsRow.removeAllViews();
        String[] labels = {Tr.t("ct_tab_active", "Live and upcoming"), Tr.t("ct_s_finished", "Finished"), Tr.t("ct_s_stopped", "Stopped")};
        for (int i = 0; i < TABS.length; i++) {
            String k = TABS[i];
            boolean on = k.equals(tab);
            TextView t = MarketUi.line(this, labels[i], 13.5f, on ? 0xFFFFFFFF : Ui.TEXT_2);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setPadding(Ui.dp(this, 16), Ui.dp(this, 7), Ui.dp(this, 16), Ui.dp(this, 7));
            t.setBackground(on ? Ui.rounded(ContestUi.GREEN_DARK, Ui.dp(this, 16)) : Ui.rounded(Ui.SURFACE_2, Ui.dp(this, 16), Ui.BORDER, 1));
            t.setOnClickListener(v -> { if (!tab.equals(k)) { tab = k; paintTabs(); load(true); } });
            tabsRow.addView(t, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 0, 0, 8, 0));
        }
    }

    private void load(boolean fresh) {
        if (fresh) { page = 1; more = false; list.removeAllViews(); state.setText(Tr.t("loading", "Loading...")); }
        final int my = ++gen, pg = page;
        final String t = tab;
        loading = true;
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.list(this, t, pg);
                JsonArray d = MarketApi.data(r);
                Ui.ui(() -> {
                    if (my != gen || isFinishing()) return;
                    loading = false;
                    for (JsonElement e : d) {
                        JsonObject c = e.getAsJsonObject();
                        long id = (long) Suda3D.num(c, "id", 0);
                        View card = ContestUi.card(this, c, () -> startActivity(new Intent(this, ContestActivity.class).putExtra("id", id)));
                        list.addView(card, Ui.margins(Ui.matchWrap(), this, 0, 0, 0, 14));
                        com.star4droid.star2d.ui.Motion.rise(card, Math.min(6, list.getChildCount()) * 50L);
                    }
                    more = Suda3D.bool(r, "has_more");
                    page = pg + 1;
                    state.setText(list.getChildCount() == 0 ? Tr.t("ct_empty", "No contests here yet.") : "");
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    if (my != gen || isFinishing()) return;
                    loading = false;
                    state.setText(list.getChildCount() == 0 ? Social.err(e) : "");
                });
            }
        });
    }
}
