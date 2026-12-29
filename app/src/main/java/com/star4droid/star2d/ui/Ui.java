package com.star4droid.star2d.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.star4droid.star2d.Helpers.EngineSettings;

/**
 * Shared look &amp; helpers for the native Android editor UI (colors, sizes, buttons, inputs).
 * Everything is built in code so panels stay light and fast.
 */
public final class Ui {
    private Ui() {}

    // ---- palette (dark, matches the projects home screen) ----
    public static final int BG = 0xFF17191D;
    public static final int SURFACE = 0xFF202328;
    public static final int SURFACE_2 = 0xFF292D33;
    public static final int SURFACE_3 = 0xFF333840;
    public static final int BORDER = 0xFF3A4048;
    // the theme color (Settings > Theme color, see Theme): not final, set at start-up
    public static int ACCENT = 0xFF2196F3;
    public static int ACCENT_DARK = 0xFF1565C0;
    public static int ACCENT_SOFT = 0x332196F3;
    public static int ACCENT_GLOW = 0x662196F3;
    /** The accent, lighter: links and highlighted text on dark surfaces. */
    public static int ACCENT_TEXT = 0xFF7CC0F7;
    /** Text and icons on an accent background. */
    public static int ON_ACCENT = 0xFFFFFFFF;
    public static final int TEXT = 0xFFF2F4F7;
    public static final int TEXT_2 = 0xFFB0B6BF;
    public static final int TEXT_3 = 0xFF7D8590;
    public static final int DANGER = 0xFFEF5350;
    public static final int SUCCESS = 0xFF4CAF50;
    public static final int WARNING = 0xFFFFB300;

    public static final String PREF_ICON_SIZE = "icon_size";

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // ------------------------------------------------------------ prefs

    public static SharedPreferences prefs(Context c) {
        if (EngineSettings.get() == null) EngineSettings.init(c);
        return EngineSettings.get();
    }

    /** "small" | "medium" | "large" */
    public static String iconSize(Context c) {
        return prefs(c).getString(PREF_ICON_SIZE, "medium");
    }

    /** Icon glyph size in dp for the current icon-size setting. */
    public static int iconDp(Context c) {
        switch (iconSize(c)) {
            case "small": return 19;
            case "large": return 28;
            default: return 23;
        }
    }

    /** Touch target size in dp for toolbar buttons. */
    public static int buttonDp(Context c) {
        switch (iconSize(c)) {
            case "small": return 36;
            case "large": return 52;
            default: return 44;
        }
    }

    /** Expand chevrons that point in a reading direction. Back and forward arrows are not mirrored: supportsRtl is off, so the layout stays left to right and Back stays on the left. */
    public static boolean isDirectional(int drawable) {
        return drawable == com.star4droid.star2d.evo.R.drawable.ic_s2_chevron_right;
    }

    /** Sets a drawable and flips it horizontally when it is a direction arrow and the UI language is right-to-left. */
    public static void setDirIcon(ImageView v, int drawable) {
        v.setImageResource(drawable);
        v.setScaleX(isDirectional(drawable) && isRtl(v.getContext()) ? -1f : 1f);
    }

    public static boolean isRtl(Context c) {
        return "ar".equals(prefs(c).getString("lang", "en"));
    }

    // ------------------------------------------------------------ units

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    public static boolean isLandscape(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels > c.getResources().getDisplayMetrics().heightPixels;
    }

    // ------------------------------------------------------------ drawables

    public static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable rounded(int color, float radiusPx, int strokeColor, int strokePx) {
        GradientDrawable d = rounded(color, radiusPx);
        d.setStroke(strokePx, strokeColor);
        return d;
    }

    /** The theme color as a soft diagonal gradient (primary buttons, selected chips). */
    public static GradientDrawable accentGradient(Context c, float radiusPx) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{Theme.lighten(ACCENT, 0.08f), ACCENT_DARK});
        d.setCornerRadius(radiusPx);
        return d;
    }

    /** Background with a ripple on press. */
    public static Drawable ripple(int color, float radiusPx) {
        GradientDrawable mask = rounded(Color.WHITE, radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(ACCENT_SOFT), color == 0 ? null : rounded(color, radiusPx), mask);
    }

    /** Selected / normal state background for toggle buttons. */
    public static Drawable toggleBg(Context c) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_selected}, rounded(ACCENT_SOFT, dp(c, 8), ACCENT, dp(c, 1)));
        s.addState(new int[]{}, rounded(0x00000000, dp(c, 8)));
        s.setEnterFadeDuration(140);
        s.setExitFadeDuration(180);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), s, rounded(Color.WHITE, dp(c, 8)));
    }

    // ------------------------------------------------------------ widgets

    public static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 17, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        androidx.core.view.ViewCompat.setAccessibilityHeading(t, true);
        return t;
    }

    public static TextView sectionLabel(Context c, CharSequence s) {
        TextView t = text(c, s.toString().toUpperCase(), 12, TEXT_3);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.06f);
        t.setPadding(dp(c, 4), dp(c, 14), dp(c, 4), dp(c, 6));
        // screen readers: a heading (jump between sections), read in normal case rather than letter by letter
        androidx.core.view.ViewCompat.setAccessibilityHeading(t, true);
        if (s != null && s.length() > 0) t.setContentDescription(s);
        return t;
    }

    /** Tintable vector icon button sized by the icon-size setting. */
    public static ImageView iconButton(Context c, int drawable, CharSequence tooltip, View.OnClickListener l) {
        ImageView b = new ImageView(c);
        Drawable d = ContextCompat.getDrawable(c, drawable);
        b.setImageDrawable(d);
        if (isDirectional(drawable) && isRtl(c)) b.setScaleX(-1f);
        b.setImageTintList(ColorStateList.valueOf(TEXT));
        int size = dp(c, buttonDp(c));
        int pad = (size - dp(c, iconDp(c))) / 2;
        b.setPadding(pad, pad, pad, pad);
        b.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        b.setBackground(toggleBg(c));
        if (tooltip != null) {
            b.setContentDescription(tooltip);
            if (android.os.Build.VERSION.SDK_INT >= 26) b.setTooltipText(tooltip);
            b.setOnLongClickListener(v -> { toast(c, tooltip.toString()); return true; });
        }
        b.setOnClickListener(l);
        com.star4droid.star2d.ui.a11y.A11y.button(b);
        Motion.press(b, 0.86f);
        return b;
    }

    /**
     * Makes the icon buttons of a toolbar row always fit the screen, whatever the icon-size setting is.
     * The title keeps at least {@code reserveDp}; if the buttons need more than the rest, they shrink evenly
     * (touch size and glyph padding), never below 34 dp. Call after the row is filled; also in RTL and landscape
     * (it measures the real screen width, so it works the same on every orientation).
     */
    public static void fitIconRow(Context c, LinearLayout row, int reserveDp) {
        int count = 0;
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (v instanceof ImageView && v.getLayoutParams() != null && v.getLayoutParams().width > 0) count++;
        }
        if (count == 0) return;
        int avail = c.getResources().getDisplayMetrics().widthPixels - row.getPaddingLeft() - row.getPaddingRight() - dp(c, reserveDp);
        int size = Math.min(dp(c, buttonDp(c)), avail / count);
        size = Math.max(size, dp(c, 34));
        for (int i = 0; i < row.getChildCount(); i++) {
            View v = row.getChildAt(i);
            if (!(v instanceof ImageView) || v.getLayoutParams() == null || v.getLayoutParams().width <= 0) continue;
            if (v.getLayoutParams().width <= size) continue;
            int glyph = Math.min(dp(c, iconDp(c)), size - dp(c, 6));
            int pad = Math.max(0, (size - glyph) / 2);
            v.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) v.getLayoutParams();
            lp.width = size;
            lp.height = size;
            v.setLayoutParams(lp);
        }
    }

    public static ImageView smallIcon(Context c, int drawable, int color, int sizeDp) {
        ImageView i = new ImageView(c);
        i.setImageDrawable(ContextCompat.getDrawable(c, drawable));
        if (isDirectional(drawable) && isRtl(c)) i.setScaleX(-1f);
        i.setImageTintList(ColorStateList.valueOf(color));
        i.setLayoutParams(new LinearLayout.LayoutParams(dp(c, sizeDp), dp(c, sizeDp)));
        return i;
    }

    /** Filled (primary) or outlined button with optional leading icon. */
    public static LinearLayout button(Context c, int icon, CharSequence label, boolean primary, View.OnClickListener l) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        int h = dp(c, 38);
        b.setMinimumHeight(h);
        b.setPadding(dp(c, 12), 0, dp(c, 14), 0);
        b.setBackground(primary
                ? new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), accentGradient(c, dp(c, 10)), null)
                : new RippleDrawable(ColorStateList.valueOf(ACCENT_SOFT), rounded(SURFACE_2, dp(c, 10), BORDER, dp(c, 1)), null));
        if (icon != 0) {
            ImageView i = smallIcon(c, icon, primary ? ON_ACCENT : TEXT, 18);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) i.getLayoutParams();
            lp.setMarginEnd(dp(c, 6));
            b.addView(i);
        }
        TextView t = text(c, label, 14, primary ? ON_ACCENT : TEXT);
        t.setTypeface(primary ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setMaxLines(1);
        b.addView(t);
        b.setClickable(true);
        b.setOnClickListener(l);
        com.star4droid.star2d.ui.a11y.A11y.button(b);
        Motion.press(b, 0.95f);
        b.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, h));
        return b;
    }

    /**
     * Edge-to-edge screens (targetSdk 36): keeps the content below the status bar / cutout and above the navigation bar and the keyboard.
     * The window shows {@code barColor} behind the system bars, so the top bar looks like it continues up under the clock.
     * Call it after every setContentView of an activity that builds its own views.
     */
    public static void insets(final android.app.Activity a, int barColor) {
        try {
            a.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(barColor));
            View content = a.findViewById(android.R.id.content);
            if (content == null) return;
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
                androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars() | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
                androidx.core.graphics.Insets ime = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
                return androidx.core.view.WindowInsetsCompat.CONSUMED;
            });
            androidx.core.view.ViewCompat.requestApplyInsets(content);
        } catch (Throwable ignored) {}
    }

    public static EditText input(Context c, String value, String hint) {
        EditText e = new EditText(c);
        e.setText(value);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(TEXT_3);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setBackground(fieldBg(c));
        e.setHighlightColor(ACCENT_GLOW);
        e.setPadding(dp(c, 10), dp(c, 7), dp(c, 10), dp(c, 7));
        return e;
    }

    /** Text field background: the border lights up in the theme color while the field has the focus. */
    public static Drawable fieldBg(Context c) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(0xFF101215, dp(c, 8), ACCENT, dp(c, 1.5f)));
        s.addState(new int[]{}, rounded(0xFF121417, dp(c, 8), BORDER, dp(c, 1)));
        s.setEnterFadeDuration(120);
        s.setExitFadeDuration(160);
        return s;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 0.7f))));
        return v;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        // children are centered, not aligned by their text. Left on, every row measured its weighted children twice, and rows
        // inside rows four, eight... times: panels full of fields froze slow phones.
        l.setBaselineAligned(false);
        return l;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /**
     * Layout of a list inside a dialog: {@code height} when there is room, smaller when the screen is short (landscape),
     * so the dialog's title, other rows and buttons stay on screen and the list scrolls.
     */
    public static LinearLayout.LayoutParams shrinkable(int width, int height) {
        return new LinearLayout.LayoutParams(width, height, 1f);
    }

    /**
     * The context itself, or one with the app's theme when the screen has none that AppCompat dialogs accept (the 3D
     * viewer, World Builder): "You need to use a Theme.AppCompat theme".
     */
    public static Context themed(Context c) {
        android.content.res.TypedArray a = c.obtainStyledAttributes(new int[]{androidx.appcompat.R.attr.windowActionBar});
        try {
            return a.hasValue(0) ? c : new android.view.ContextThemeWrapper(c, com.star4droid.star2d.evo.R.style.AppTheme);
        } finally {
            a.recycle();
        }
    }

    /**
     * Keeps a shown dialog inside the visible part of the screen. The editor hides the system bars; when a dialog opens
     * they can come back over its bottom (its Save / Cancel buttons) until the next layout (keyboard, resume). This caps
     * the dialog's height to the screen minus the bars and, when its content is still taller and has no list of its own,
     * lets that content scroll. Call right after show(); returns the dialog.
     */
    public static <T extends android.app.Dialog> T fitDialog(T d) {
        if (d == null) return null;
        try {
            final android.view.Window w = d.getWindow();
            if (w == null) return d;
            final View decor = w.getDecorView();
            // Full-window pages (UI maker, Git pages, a post) and bottom sheets fill the window and pad themselves by the
            // system bars: capping their height left an empty band above and below them (the window is centred).
            if (fillsWindow(d)) {
                Motion.popIn(decor);
                return d;
            }
            final Runnable fit = () -> {
                try {
                    if (!d.isShowing()) return;
                    int maxH = usableHeight(d.getContext());
                    if (maxH <= 0) return;
                    wrapTallContent(d, maxH);
                    int h = decor.getHeight();
                    if (h > maxH) {
                        android.view.WindowManager.LayoutParams lp = w.getAttributes();
                        w.setLayout(lp.width, maxH);
                    }
                } catch (Throwable ignored) {
                }
            };
            decor.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (b - t != ob - ot) decor.post(fit);
            });
            decor.post(fit);
            Motion.popIn(decor);
        } catch (Throwable ignored) {
        }
        return d;
    }

    /** A dialog whose window takes the whole screen height (its own insets handling keeps it clear of the bars). */
    static boolean fillsWindow(android.app.Dialog d) {
        try {
            if (d instanceof com.google.android.material.bottomsheet.BottomSheetDialog) return true;
            android.view.Window w = d.getWindow();
            return w != null && w.getAttributes().height == ViewGroup.LayoutParams.MATCH_PARENT;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Height a dialog may use: the screen minus the system bars and cutout (even while they are hidden), minus a margin. */
    static int usableHeight(Context c) {
        android.app.Activity a = activityOf(c);
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        int screenH = dm.heightPixels, top = 0, bottom = 0;
        if (a != null) {
            View root = a.getWindow().getDecorView();
            if (root.getHeight() > 0) screenH = root.getHeight();
            androidx.core.view.WindowInsetsCompat in = androidx.core.view.ViewCompat.getRootWindowInsets(root);
            if (in != null) {
                androidx.core.graphics.Insets i = in.getInsetsIgnoringVisibility(androidx.core.view.WindowInsetsCompat.Type.systemBars() | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
                top = i.top;
                bottom = i.bottom;
            }
        }
        return screenH - top - bottom - dp(c, 24);
    }

    static android.app.Activity activityOf(Context c) {
        while (c instanceof android.content.ContextWrapper) {
            if (c instanceof android.app.Activity) return (android.app.Activity) c;
            c = ((android.content.ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    /** A dialog's own view taller than the room and without a list or scroll of its own goes into a ScrollView. */
    private static void wrapTallContent(android.app.Dialog d, int maxH) {
        View custom = d.findViewById(androidx.appcompat.R.id.custom);
        if (custom == null) custom = d.findViewById(android.R.id.custom);
        if (!(custom instanceof ViewGroup) || ((ViewGroup) custom).getChildCount() != 1) return;
        ViewGroup holder = (ViewGroup) custom;
        View content = holder.getChildAt(0);
        if (content.getTag(FIT_TAG) != null || scrolls(content)) return;
        // the window may already be cut to the screen by the system (so never "taller than the room"): what matters is
        // whether the content wants more height than its holder got, or than the room
        int w = holder.getWidth() - holder.getPaddingLeft() - holder.getPaddingRight();
        boolean clipped = false;
        if (w > 0 && holder.getHeight() > 0) {
            content.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            clipped = content.getMeasuredHeight() > holder.getHeight() + 2;
        }
        if (!clipped && d.getWindow().getDecorView().getHeight() <= maxH) return;
        content.setTag(FIT_TAG, Boolean.TRUE);
        ViewGroup.LayoutParams lp = content.getLayoutParams();
        holder.removeView(content);
        android.widget.ScrollView sv = new android.widget.ScrollView(d.getContext());
        sv.setFillViewport(true);
        sv.setTag(FIT_TAG, Boolean.TRUE);
        sv.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        holder.addView(sv, lp != null ? new FrameLayout.LayoutParams(lp.width, ViewGroup.LayoutParams.WRAP_CONTENT) : new FrameLayout.LayoutParams(-1, -2));
    }

    private static final int FIT_TAG = 0x5f17d1a1;

    private static boolean scrolls(View v) {
        if (v instanceof android.widget.ScrollView || v instanceof android.widget.AbsListView || v instanceof androidx.recyclerview.widget.RecyclerView
                || v instanceof androidx.core.widget.NestedScrollView || v instanceof android.webkit.WebView) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (scrolls(g.getChildAt(i))) return true;
        }
        return false;
    }

    public static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w);
    }

    public static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    public static LinearLayout.LayoutParams margins(LinearLayout.LayoutParams lp, Context c, int l, int t, int r, int b) {
        lp.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return lp;
    }

    // ------------------------------------------------------------ threads / toast

    public static void ui(Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else MAIN.post(r);
    }

    /** Short message (swipeable snackbar on the current screen; falls back to a toast). */
    public static void toast(Context c, String msg) {
        ui(() -> {
            if (Snack.activity() != null) Snack.show(msg);
            else Toast.makeText(c.getApplicationContext(), msg, Toast.LENGTH_SHORT).show();
        });
    }
}
