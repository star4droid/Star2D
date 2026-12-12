package com.star4droid.star2d.suda;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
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

/** Moderators: the users' conversations, newest first, with unread counts and read state; pull down to refresh. */
public class SupportInboxActivity extends Activity {
    private LinearLayout list;
    private TextView state;
    private ScrollView sv;
    private EditText search;
    private PullRefresh pull;
    private int page = 1, gen;
    private boolean more, loading, stale;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Tr.init(this);
        LinearLayout root = Ui.column(this);
        root.setBackgroundColor(Ui.BG);
        ImageView mine = Ui.iconButton(this, R.drawable.ic_s2_chat, Tr.t("lc_my_chat", "My own chat"), v -> startActivity(new Intent(this, SupportChatActivity.class)));
        root.addView(SudaUi.topBar(this, Tr.t("lc_inbox", "Live chat"), mine), Ui.matchWrap());
        search = Ui.input(this, "", Tr.t("lc_search", "Search by name or ID"));
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, a, e) -> { load(true); return true; });
        LinearLayout sb = Ui.column(this);
        sb.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 4));
        sb.addView(search, Ui.matchWrap());
        root.addView(sb, Ui.matchWrap());
        sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.column(this);
        col.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 24));
        list = Ui.column(this);
        col.addView(list, Ui.matchWrap());
        state = Ui.text(this, "", 14, Ui.TEXT_3);
        state.setGravity(Gravity.CENTER);
        state.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), 0);
        col.addView(state, Ui.matchWrap());
        sv.addView(col);
        sv.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View c = sv.getChildAt(0);
            if (c != null && more && !loading && y + sv.getHeight() >= c.getHeight() - Ui.dp(this, 200)) load(false);
        });
        pull = new PullRefresh(this, sv, () -> load(true));
        root.addView(pull, new LinearLayout.LayoutParams(-1, 0, 1));
        SudaUi.setup(this, root);
        load(true);
    }

    @Override protected void onPause() { super.onPause(); stale = true; }

    @Override protected void onResume() {
        super.onResume();
        if (stale) { stale = false; load(true); } // back from a conversation: its unread count changed
    }

    private void load(boolean fresh) {
        if (fresh) { page = 1; more = false; }
        final int my = ++gen, pg = page;
        final String q = search.getText().toString().trim();
        loading = true;
        if (fresh && list.getChildCount() == 0) state.setText(Tr.t("loading", "Loading..."));
        Suda3D.IO.execute(() -> {
            try {
                JsonObject r = ContestApi.threads(this, pg, q);
                JsonArray d = MarketApi.data(r);
                Ui.ui(() -> {
                    if (my != gen || isFinishing()) return;
                    pull.done();
                    loading = false;
                    if (pg == 1) list.removeAllViews();
                    for (JsonElement e : d) list.addView(row(e.getAsJsonObject()), Ui.margins(Ui.matchWrap(), this, 0, 0, 0, 8));
                    more = Suda3D.bool(r, "has_more");
                    page = pg + 1;
                    state.setText(list.getChildCount() == 0 ? Tr.t("lc_inbox_empty", "No conversations yet.") : "");
                });
            } catch (Exception e) {
                Ui.ui(() -> { pull.done(); loading = false; if (list.getChildCount() == 0) state.setText(Social.err(e)); });
            }
        });
    }

    private View row(JsonObject t) {
        JsonObject u = Suda3D.obj(t, "user");
        int unread = (int) Suda3D.num(t, "unread", 0);
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        r.setBackground(Ui.ripple(unread > 0 ? 0xFF1C2A36 : Ui.SURFACE, Ui.dp(this, 14)));
        ImageView av = new ImageView(this);
        if (u != null) Social.avatar(this, av, u, 46);
        r.addView(av);
        LinearLayout col = Ui.column(this);
        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView n = MarketUi.line(this, u == null ? "-" : Suda3D.str(u, "name"), 15, Ui.TEXT);
        n.setTypeface(unread > 0 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        top.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        long at = SudaUi.parseTime(Suda3D.str(t, "last_message_at"));
        if (at > 0) {
            String when = android.text.format.DateUtils.getRelativeTimeSpanString(at, PageCache.serverNow(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString();
            top.addView(Ui.text(this, when, 11.5f, Ui.TEXT_3));
        }
        col.addView(top, Ui.matchWrap());
        LinearLayout bottom = Ui.row(this);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        if (Suda3D.bool(t, "last_from_mod")) {
            ImageView tick = new ImageView(this);
            tick.setImageResource(R.drawable.ic_s2_checkmark);
            boolean read = Suda3D.bool(t, "user_read");
            tick.setImageTintList(android.content.res.ColorStateList.valueOf(read ? 0xFF4FC3F7 : Ui.TEXT_3));
            tick.setContentDescription(read ? Tr.t("lc_read", "Read") : Tr.t("lc_sent", "Sent"));
            bottom.addView(tick, Ui.margins(new LinearLayout.LayoutParams(Ui.dp(this, 15), Ui.dp(this, 15)), this, 0, 0, 4, 0));
        }
        String pv = Suda3D.str(t, "preview");
        if (pv.startsWith("[image]")) pv = Tr.t("lc_picture", "Picture");
        else if (pv.startsWith("[project] ")) pv = Tr.t("lc_project", "Private project") + ": " + pv.substring(10);
        TextView p = MarketUi.line(this, pv, 13, unread > 0 ? Ui.TEXT : Ui.TEXT_2);
        bottom.addView(p, new LinearLayout.LayoutParams(0, -2, 1));
        if (unread > 0) {
            TextView badge = Ui.text(this, unread > 99 ? "99+" : String.valueOf(unread), 11, 0xFFFFFFFF);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
            badge.setGravity(Gravity.CENTER);
            badge.setMinWidth(Ui.dp(this, 22));
            badge.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
            badge.setBackground(Ui.rounded(0xFF0EA5E9, Ui.dp(this, 11)));
            bottom.addView(badge, Ui.margins(new LinearLayout.LayoutParams(-2, -2), this, 6, 0, 0, 0));
        }
        col.addView(bottom, Ui.margins(Ui.matchWrap(), this, 0, 3, 0, 0));
        r.addView(col, Ui.margins(new LinearLayout.LayoutParams(0, -2, 1), this, 12, 0, 0, 0));
        long uid = u == null ? 0 : (long) Suda3D.num(u, "id", 0);
        r.setOnClickListener(v -> startActivity(new Intent(this, SupportChatActivity.class).putExtra("user", uid)));
        r.setContentDescription((u == null ? "" : Suda3D.str(u, "name")) + ", " + pv + (unread > 0 ? ", " + unread + " " + Tr.t("lc_unread", "unread") : ""));
        return r;
    }
}
