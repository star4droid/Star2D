package com.star4droid.star2d.suda;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.FlowRow;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.Locale;

/** Shared pieces of the contest screens: the banner card, state chip, prize chips, the live countdown, place colours. */
public final class ContestUi {
    private ContestUi() {}

    public static final int GREEN = 0xFF4ADE80, GREEN_DARK = 0xFF16A34A;
    public static final int GOLD = 0xFFFFC93C, SILVER = 0xFFCBD5E1, BRONZE = 0xFFF59E5B;

    public static int placeColor(int place) {
        return place == 1 ? GOLD : place == 2 ? SILVER : place == 3 ? BRONZE : GREEN;
    }

    public static String placeLabel(int place) {
        return Tr.t("ct_place", "Place {n}").replace("{n}", String.valueOf(place));
    }

    /** The state as the app sees it now: the server's state, moved on by the countdown (no new request). */
    public static String state(JsonObject c) {
        String s = Suda3D.str(c, "state");
        long now = PageCache.serverNow();
        long start = SudaUi.parseTime(Suda3D.str(c, "starts_at")), end = SudaUi.parseTime(Suda3D.str(c, "ends_at"));
        if ("upcoming".equals(s) && start > 0 && now >= start) s = end > 0 && now >= end ? "judging" : "running";
        if ("running".equals(s) && end > 0 && now >= end) s = "judging";
        return s;
    }

    public static String stateLabel(String s) {
        switch (s) {
            case "running": return Tr.t("ct_s_running", "Live");
            case "upcoming": return Tr.t("ct_s_upcoming", "Upcoming");
            case "judging": return Tr.t("ct_s_judging", "Judging");
            case "finished": return Tr.t("ct_s_finished", "Finished");
            case "stopped": return Tr.t("ct_s_stopped", "Stopped");
            default: return s;
        }
    }

    public static int stateColor(String s) {
        switch (s) {
            case "running": return GREEN;
            case "upcoming": return 0xFF60A5FA;
            case "judging": return 0xFFFBBF24;
            case "stopped": return 0xFFF87171;
            default: return 0xFF94A3B8;
        }
    }

    public static String entryStatusLabel(String s) {
        switch (s) {
            case "accepted": return Tr.t("ct_e_accepted", "Accepted");
            case "rejected": return Tr.t("ct_e_rejected", "Excluded");
            default: return Tr.t("ct_e_pending", "Pending");
        }
    }

    public static int entryStatusColor(String s) {
        return "accepted".equals(s) ? GREEN : "rejected".equals(s) ? 0xFFF87171 : 0xFFFBBF24;
    }

    /** A pill: icon + text in the given colour on a soft tint of it. */
    public static TextView pill(Context c, int icon, int color, String text, float sp) {
        TextView t = MarketUi.line(c, text, sp, color);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        if (icon != 0) {
            android.graphics.drawable.Drawable d = c.getDrawable(icon).mutate();
            d.setTint(color);
            int s = Ui.dp(c, sp + 3);
            d.setBounds(0, 0, s, s);
            t.setCompoundDrawablesRelative(d, null, null, null);
            t.setCompoundDrawablePadding(Ui.dp(c, 6));
        }
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(Ui.dp(c, 12), Ui.dp(c, 6), Ui.dp(c, 12), Ui.dp(c, 6));
        t.setBackground(Ui.rounded((color & 0x00FFFFFF) | 0x26000000, Ui.dp(c, 14), (color & 0x00FFFFFF) | 0x55000000, 1));
        return t;
    }

    /** A prize written as a plain number ("1000", "1,500") is money: "1000 $". Any other text is shown as it was written. */
    public static String amount(String prize) {
        String t = prize == null ? "" : prize.trim();
        return t.matches("[0-9][0-9.,\\s]*") ? t + " $" : t;
    }

    /** Prize chips: the first three places in gold / silver / bronze, then "N winners". Nothing when there are no prizes. */
    public static View prizes(Context c, JsonArray prizes, boolean big) {
        FlowRow row = new FlowRow(c, 8, 8);
        if (prizes == null || prizes.size() == 0) return row;
        int shown = 0;
        for (JsonElement e : prizes) {
            JsonObject p = e.getAsJsonObject();
            int place = (int) Suda3D.num(p, "place", 0);
            String title = amount(Suda3D.str(p, "title"));
            if (title.isEmpty()) continue;
            if (shown >= 3) break;
            int col = place > 0 ? placeColor(place) : GREEN;
            TextView t = pill(c, R.drawable.ic_s2_medal, col, (place > 0 ? "#" + place + "  " : "") + title, big ? 15 : 13);
            t.setContentDescription(placeLabel(place) + ": " + title);
            row.addView(t);
            shown++;
        }
        if (prizes.size() > 0) {
            row.addView(pill(c, R.drawable.ic_s2_trophy, 0xFFC4B5FD,
                    Tr.t("ct_winners", "{n} winners").replace("{n}", String.valueOf(prizes.size())), big ? 13 : 12));
        }
        return row;
    }

    // ------------------------------------------------------------------ countdown

    /** D : H : M : S boxes that count down every second to the contest's next time (start, or the end of entries). */
    public static final class Countdown extends LinearLayout {
        private final TextView[] nums = new TextView[4];
        private final TextView label;
        private final JsonObject c;
        private final Runnable tick = this::tick;
        private Runnable onZero;
        private String lastState;

        public Countdown(Context ctx, JsonObject contest, boolean big) {
            super(ctx);
            c = contest;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            label = Ui.text(ctx, "", big ? 14 : 12.5f, Ui.TEXT_2);
            label.setGravity(Gravity.CENTER);
            addView(label, new LayoutParams(-1, -2));
            LinearLayout boxes = new LinearLayout(ctx);
            boxes.setGravity(Gravity.CENTER);
            boxes.setLayoutDirection(LAYOUT_DIRECTION_LTR); // days first, whatever the language
            String[] units = {Tr.t("ct_u_d", "D"), Tr.t("ct_u_h", "H"), Tr.t("ct_u_m", "M"), Tr.t("ct_u_s", "S")};
            int bw = Ui.dp(ctx, big ? 62 : 50);
            for (int i = 0; i < 4; i++) {
                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView n = Ui.text(ctx, "00", big ? 24 : 19, GREEN);
                n.setTypeface(Typeface.DEFAULT_BOLD);
                n.setGravity(Gravity.CENTER);
                n.setBackground(Ui.rounded(0xFF141A1F, Ui.dp(ctx, 12), 0x5534D399, 1));
                n.setTextDirection(TEXT_DIRECTION_LTR);
                col.addView(n, new LayoutParams(bw, bw));
                TextView u = Ui.text(ctx, units[i], 11, Ui.TEXT_3);
                u.setGravity(Gravity.CENTER);
                col.addView(u, Ui.margins(new LayoutParams(-2, -2), ctx, 0, 4, 0, 0));
                nums[i] = n;
                boxes.addView(col);
                if (i < 3) {
                    TextView sep = Ui.text(ctx, ":", big ? 20 : 16, GREEN);
                    sep.setGravity(Gravity.CENTER);
                    sep.setPadding(Ui.dp(ctx, 5), 0, Ui.dp(ctx, 5), Ui.dp(ctx, 16));
                    boxes.addView(sep);
                }
            }
            addView(boxes, Ui.margins(new LayoutParams(-2, -2), ctx, 0, 8, 0, 0));
            setFocusable(true);
        }

        /** Called once when the time is over (the state moved on: the screen can redraw). */
        public Countdown onZero(Runnable r) {
            onZero = r;
            return this;
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            tick();
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }

        private void tick() {
            String s = state(c);
            long target = "upcoming".equals(s) ? SudaUi.parseTime(Suda3D.str(c, "starts_at")) : SudaUi.parseTime(Suda3D.str(c, "ends_at"));
            long left = Math.max(0, target - PageCache.serverNow());
            label.setText("upcoming".equals(s) ? Tr.t("ct_starts_in", "Starts in") : Tr.t("ct_closes_in", "Submissions close in"));
            long sec = left / 1000;
            long[] v = {sec / 86400, (sec % 86400) / 3600, (sec % 3600) / 60, sec % 60};
            for (int i = 0; i < 4; i++) nums[i].setText(String.format(Locale.US, "%02d", v[i]));
            setContentDescription(label.getText() + " " + v[0] + " " + Tr.t("ct_days", "days") + " " + v[1] + " " + Tr.t("ct_hours", "hours")
                    + " " + v[2] + " " + Tr.t("ct_minutes", "minutes"));
            if (lastState != null && !lastState.equals(s) && onZero != null) post(onZero);
            lastState = s;
            if (isAttachedToWindow() && ("running".equals(s) || "upcoming".equals(s))) postDelayed(tick, 1000 - (PageCache.serverNow() % 1000));
        }
    }

    // ------------------------------------------------------------------ banner card

    /**
     * One contest as a banner: picture on top (or a coloured band with the trophy), the state chip, title, prizes,
     * the countdown (running / upcoming) or the result line, and the number of entries.
     */
    public static View card(Activity a, JsonObject c, Runnable onClick) {
        return card(a, c, onClick, true);
    }

    public static View card(Activity a, JsonObject c, Runnable onClick, boolean withCountdown) {
        String st = state(c);
        int accent = stateColor(st);
        int base = parseColor(Suda3D.str(c, "color"), 0xFF16A34A);
        LinearLayout card = Ui.column(a);
        card.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x22FFFFFF),
                Ui.rounded(0xFF12171C, Ui.dp(a, 20), (accent & 0x00FFFFFF) | 0x66000000, Ui.dp(a, 1)), null));
        card.setClipToOutline(true);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);

        // banner picture
        FrameLayout top = new FrameLayout(a) {
            @Override protected void onMeasure(int w, int h) {
                int width = MeasureSpec.getSize(w);
                super.onMeasure(w, MeasureSpec.makeMeasureSpec((int) (width / 2.6f), MeasureSpec.EXACTLY));
            }
        };
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{mix(base, 0xFF0B1015, 0.35f), mix(base, 0xFF0B1015, 0.8f)});
        top.setBackground(g);
        String banner = Suda3D.str(c, "banner");
        ImageView img = new ImageView(a);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (!banner.isEmpty()) Glide.with(a).load(banner).centerCrop().into(img);
        else {
            img.setImageResource(R.drawable.ic_s2_trophy);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setImageTintList(ColorStateList.valueOf(0x55FFFFFF));
            int p = Ui.dp(a, 22);
            img.setPadding(p, p, p, p);
        }
        top.addView(img, new FrameLayout.LayoutParams(-1, -1));
        TextView chip = stateChip(a, st);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        cl.setMargins(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), 0);
        top.addView(chip, cl);
        if (Suda3D.bool(c, "hidden")) {
            // moderators only: users don't get hidden contests at all
            TextView hc = MarketUi.line(a, Tr.t("ct_hidden_chip", "Hidden"), 12.5f, 0xFFE2E8F0);
            hc.setTypeface(Typeface.DEFAULT_BOLD);
            hc.setPadding(Ui.dp(a, 12), Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4));
            hc.setBackground(Ui.rounded(0xCC0B1015, Ui.dp(a, 12), 0x88E2E8F0, 1));
            FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            hl.setMargins(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), 0);
            top.addView(hc, hl);
        }
        card.addView(top, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout body = Ui.column(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(Ui.dp(a, 14), Ui.dp(a, 12), Ui.dp(a, 14), Ui.dp(a, 14));
        TextView title = Ui.text(a, Suda3D.str(c, "title"), 19, Ui.TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(title, new LinearLayout.LayoutParams(-1, -2));
        View pz = prizes(a, c.has("prizes") && c.get("prizes").isJsonArray() ? c.getAsJsonArray("prizes") : null, false);
        body.addView(pz, Ui.margins(new LinearLayout.LayoutParams(-1, -2), a, 0, 10, 0, 0));
        if (("running".equals(st) || "upcoming".equals(st)) && !withCountdown) {
            // the screen shows its own big countdown
        } else if ("running".equals(st) || "upcoming".equals(st)) {
            Countdown cd = new Countdown(a, c, false);
            body.addView(cd, Ui.margins(new LinearLayout.LayoutParams(-1, -2), a, 0, 12, 0, 0));
        } else {
            String line = "stopped".equals(st) ? Tr.t("ct_stopped_reason", "Stopped: {reason}").replace("{reason}", Suda3D.str(c, "stop_reason"))
                    : "judging".equals(st) ? Tr.t("ct_judging_line", "Entries are closed. The results are coming soon.")
                    : Tr.t("ct_finished_line", "The results are out. See the winners.");
            TextView l = Ui.text(a, line, 13, accent);
            l.setGravity(Gravity.CENTER);
            body.addView(l, Ui.margins(new LinearLayout.LayoutParams(-1, -2), a, 0, 12, 0, 0));
        }
        // entries
        View div = new View(a);
        div.setBackgroundColor(0x22FFFFFF);
        body.addView(div, Ui.margins(new LinearLayout.LayoutParams(-1, 1), a, 0, 14, 0, 10));
        int n = (int) Suda3D.num(c, "entries", 0);
        TextView en = pillPlain(a, R.drawable.ic_s2_people, GREEN, Tr.t("ct_entries_n", "{n} games entered").replace("{n}", String.valueOf(n)));
        body.addView(en, new LinearLayout.LayoutParams(-2, -2));
        card.addView(body, new LinearLayout.LayoutParams(-1, -2));
        if (onClick != null) {
            card.setOnClickListener(v -> onClick.run());
            com.star4droid.star2d.ui.Motion.press(card, 0.98f);
        }
        card.setContentDescription(Suda3D.str(c, "title") + ", " + stateLabel(st));
        return card;
    }

    public static TextView stateChip(Context a, String st) {
        int col = stateColor(st);
        TextView chip = MarketUi.line(a, stateLabel(st), 12.5f, col);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(col);
        int ds = Ui.dp(a, 8);
        dot.setSize(ds, ds);
        dot.setBounds(0, 0, ds, ds);
        chip.setCompoundDrawablesRelative(dot, null, null, null);
        chip.setCompoundDrawablePadding(Ui.dp(a, 7));
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 12), Ui.dp(a, 4));
        chip.setBackground(Ui.rounded(0xCC0B1015, Ui.dp(a, 12), (col & 0x00FFFFFF) | 0x88000000, 1));
        if ("running".equals(st)) {
            // the live dot breathes
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofInt(255, 90);
            va.setDuration(900);
            va.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            va.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            va.addUpdateListener(x -> { dot.setAlpha((int) x.getAnimatedValue()); chip.invalidate(); });
            chip.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { if (com.star4droid.star2d.ui.Motion.enabled(v)) va.start(); }
                @Override public void onViewDetachedFromWindow(View v) { va.cancel(); }
            });
        }
        return chip;
    }

    public static TextView pillPlain(Context a, int icon, int color, String text) {
        TextView t = MarketUi.line(a, text, 13, Ui.TEXT_2);
        android.graphics.drawable.Drawable d = a.getDrawable(icon).mutate();
        d.setTint(color);
        int s = Ui.dp(a, 17);
        d.setBounds(0, 0, s, s);
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setCompoundDrawablePadding(Ui.dp(a, 7));
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    static int parseColor(String s, int def) {
        try {
            return s == null || s.isEmpty() ? def : android.graphics.Color.parseColor(s);
        } catch (Exception e) {
            return def;
        }
    }

    static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
