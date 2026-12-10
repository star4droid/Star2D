package com.star4droid.star2d.suda;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.ReplacementSpan;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.gson.JsonObject;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.Locale;

/**
 * Pieces of the store's look: icon + number lines drawn as ONE text (icons are spans), so a narrow card ends the
 * line with "…" instead of squeezing or cutting words; kind pills; the stat tiles of the details screen.
 * Icons: Fluent UI System Icons (MIT).
 */
final class MarketUi {
    private MarketUi() {}

    static final int C_DOWNLOAD = 0xFF4FC3F7, C_STAR = 0xFFFFC107, C_COMMENT = 0xFFB0BEC5, C_SIZE = 0xFF9FA8DA;

    static boolean isGame(JsonObject m) { return "game".equals(Suda3D.str(m, "kind")); }
    static boolean isBlocks(JsonObject m) { return BlocksPack.KIND.equals(Suda3D.str(m, "kind")); }

    static int kindIcon(JsonObject m) { return isGame(m) ? R.drawable.flm_games_filled : isBlocks(m) ? R.drawable.flm_puzzle_piece_filled : R.drawable.flm_folder_filled; }
    static int kindColor(JsonObject m) { return isGame(m) ? 0xFF66BB6A : isBlocks(m) ? 0xFFAB47BC : 0xFF42A5F5; }
    static String kindLabel(JsonObject m) { return isGame(m) ? Tr.t("mk_game", "Game") : isBlocks(m) ? Tr.t("mk_blocks", "Blocks") : Tr.t("mk_project", "Project"); }

    /** 950, 1.2K, 3.4M */
    static String compact(long n) {
        if (n < 1000) return String.valueOf(n);
        if (n < 1_000_000) return trim(String.format(Locale.US, "%.1f", n / 1000.0)) + "K";
        return trim(String.format(Locale.US, "%.1f", n / 1_000_000.0)) + "M";
    }

    private static String trim(String s) { return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s; }

    /** An icon inside a text, vertically centred on the line, sized from the text. */
    static final class IconSpan extends ReplacementSpan {
        private final Drawable d;
        private final float scale;

        IconSpan(Context c, int res, int tint, float scale) {
            d = c.getDrawable(res).mutate();
            d.setTint(tint);
            this.scale = scale;
        }

        @Override
        public int getSize(Paint p, CharSequence t, int s, int e, Paint.FontMetricsInt fm) {
            int sz = (int) (p.getTextSize() * scale);
            if (fm != null) {
                Paint.FontMetricsInt pf = p.getFontMetricsInt();
                fm.ascent = pf.ascent; fm.descent = pf.descent; fm.top = pf.top; fm.bottom = pf.bottom;
            }
            return sz;
        }

        @Override
        public void draw(Canvas c, CharSequence t, int s, int e, float x, int top, int y, int bottom, Paint p) {
            int sz = (int) (p.getTextSize() * scale);
            Paint.FontMetricsInt fm = p.getFontMetricsInt();
            int mid = y + (fm.ascent + fm.descent) / 2;
            d.setBounds(0, 0, sz, sz);
            c.save();
            c.translate(x, mid - sz / 2f);
            d.draw(c);
            c.restore();
        }
    }

    /** Appends [icon] text, with a gap before it when the line is not empty. */
    static SpannableStringBuilder add(Context c, SpannableStringBuilder sb, int icon, int iconTint, String text, int textColor) {
        if (sb.length() > 0) sb.append("   ");
        int s = sb.length();
        sb.append(" ");
        sb.setSpan(new IconSpan(c, icon, iconTint, 1.15f), s, s + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(' ');
        int ts = sb.length();
        sb.append(text);
        if (textColor != 0) sb.setSpan(new ForegroundColorSpan(textColor), ts, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    /** One line that never wraps or squeezes: ends with … when there is no room. */
    static TextView line(Context c, CharSequence text, float sp, int color) {
        TextView t = Ui.text(c, "", sp, color);
        t.setText(text);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setIncludeFontPadding(true);
        return t;
    }

    /** Downloads, stars, comments (and the size in the list view). */
    static CharSequence stats(Context c, JsonObject m, boolean withSize) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        add(c, sb, R.drawable.flm_arrow_download_filled, C_DOWNLOAD, compact((long) Suda3D.num(m, "downloads", 0)), Ui.TEXT_2);
        add(c, sb, R.drawable.flm_star_filled, C_STAR, compact((long) Suda3D.num(m, "stars", 0)), Ui.TEXT_2);
        add(c, sb, R.drawable.flm_comment_filled, C_COMMENT, compact((long) Suda3D.num(m, "comments", 0)), Ui.TEXT_2);
        if (withSize) add(c, sb, R.drawable.flm_document_filled, C_SIZE, MarketActivity.sizeText(Suda3D.num(m, "size_bytes", 0)), Ui.TEXT_2);
        return sb;
    }

    /** What TalkBack reads for a card. */
    static String spoken(JsonObject m) {
        StringBuilder b = new StringBuilder(Suda3D.str(m, "name"));
        b.append(", ").append(kindLabel(m));
        String au = Suda3D.str(m, "author");
        if (!au.isEmpty()) b.append(", ").append(Tr.t("sc_by", "by")).append(' ').append(au);
        b.append(", ").append((long) Suda3D.num(m, "downloads", 0)).append(' ').append(Tr.t("mk_downloads", "downloads"));
        b.append(", ").append((long) Suda3D.num(m, "stars", 0)).append(' ').append(Tr.t("mk_stars", "stars"));
        b.append(", ").append((long) Suda3D.num(m, "comments", 0)).append(' ').append(Tr.t("mk_comments", "comments"));
        b.append(", ").append(MarketActivity.sizeText(Suda3D.num(m, "size_bytes", 0)));
        if (Suda3D.bool(m, "editor_choice")) b.append(", ").append(Tr.t("sc_editor_choice", "Editor's Choice"));
        return b.toString();
    }

    /** Small rounded label with an icon: the kind of the upload. {@code onPicture}: dark glass for use over the cover. */
    static TextView pill(Context c, int icon, int color, String label, boolean onPicture) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        add(c, sb, icon, color, label, onPicture ? 0xFFFFFFFF : color);
        TextView t = line(c, sb, 11, 0xFFFFFFFF);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(Ui.dp(c, 7), Ui.dp(c, 3), Ui.dp(c, 9), Ui.dp(c, 3));
        t.setBackground(onPicture ? Ui.rounded(0xB3101216, Ui.dp(c, 10)) : Ui.rounded((color & 0x00FFFFFF) | 0x26000000, Ui.dp(c, 10)));
        t.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    /** A tile of the details screen: icon, value, caption (Play Store style). */
    static LinearLayout tile(Context c, int icon, int color, String value, String caption) {
        LinearLayout t = Ui.column(c);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
        t.setMinimumWidth(Ui.dp(c, 88));
        t.setBackground(Ui.rounded(Ui.SURFACE_2, Ui.dp(c, 14), Ui.BORDER, 1));
        android.widget.ImageView ic = new android.widget.ImageView(c);
        ic.setImageResource(icon);
        ic.setImageTintList(android.content.res.ColorStateList.valueOf(color));
        t.addView(ic, new LinearLayout.LayoutParams(Ui.dp(c, 22), Ui.dp(c, 22)));
        TextView v = line(c, value, 15, Ui.TEXT);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(0, Ui.dp(c, 4), 0, 0);
        t.addView(v, new LinearLayout.LayoutParams(-2, -2));
        TextView cap = line(c, caption, 11, Ui.TEXT_3);
        cap.setGravity(Gravity.CENTER);
        t.addView(cap, new LinearLayout.LayoutParams(-2, -2));
        t.setFocusable(true);
        t.setContentDescription(value + " " + caption);
        return t;
    }

    /** The tiles in a row that scrolls sideways when the screen is narrow (nothing is squeezed). */
    static HorizontalScrollView tiles(Context c, LinearLayout... ts) {
        HorizontalScrollView hs = new HorizontalScrollView(c);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setClipToPadding(false);
        LinearLayout row = Ui.row(c);
        for (int i = 0; i < ts.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.setMarginStart(Ui.dp(c, 8));
            row.addView(ts[i], lp);
        }
        hs.addView(row);
        return hs;
    }
}
