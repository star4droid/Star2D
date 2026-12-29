package com.star4droid.star2d.Views;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.content.ContextCompat;

import com.star4droid.star2d.Helpers.EngineSettings;
import com.star4droid.star2d.MainActivity;
import com.star4droid.star2d.editor.ui.sub.EditorField;
import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.ui.Ui;
import android.view.ViewGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native Android home screen (Projects / Templates / Community / Settings).
 * It is placed on top of the LibGDX editor surface and hidden while a project is open.
 */
public class ProjectsHomeView extends FrameLayout {

    /** Actions that need the hosting activity / the LibGDX app. */
    public interface Host {
        /** Open the project located at the given absolute path. */
        void openProject(File projectDir);
        void exportProject(File projectDir);
        void backupProject(File projectDir);
        void importProject();
        void openDonate();
    }

    private static final int P_HOME = 0, P_PROJECTS = 1, P_LEARN = 2, P_TEMPLATES = 3, P_SETTINGS = 4;

    private static final String[] LANG_NAMES = {"English", "العربيه", "Français", "Português", "Русский", "Español"};
    private static final String[] LANG_CODES = {"en", "ar", "fr", "br", "ru", "es"};
    private static final String[] COMPILERS = {"ecj", "javac"};

    private final Activity activity;
    private final Host host;
    private final File projectsDir;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private TextView[] tabs;
    private View[] pages;
    private int current = 0;
    private TextView notifBadge;
    private LinearLayout projectsList;
    private TextView projectsCount, projectsEmpty;
    private EditText search;

    public ProjectsHomeView(Activity activity, Host host) {
        super(activity);
        this.activity = activity;
        this.host = host;
        this.projectsDir = new File(activity.getFilesDir(), "projects");
        com.star4droid.star2d.ui.Tr.init(activity);
        LayoutInflater.from(activity).inflate(R.layout.home_screen, this, true);
        translateTree(this);
        setLayoutDirection(Ui.isRtl(activity) ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        setupLearn();
        setupProjects();
        setupTemplates();
        setupSettings();
        setupTabs();
        findViewById(R.id.home_gear).setOnClickListener(v -> selectTab(P_SETTINGS));
        // the tab bar is gone: the logo and the title take you back to the home grid
        findViewById(R.id.home_logo).setOnClickListener(v -> selectTab(P_HOME));
        findViewById(R.id.home_title).setOnClickListener(v -> selectTab(P_HOME));
        View blocksBtn = findViewById(R.id.home_blocks);
        blocksBtn.setContentDescription(T("home_block_creator", "Block creator"));
        blocksBtn.setOnClickListener(v -> com.star4droid.star2d.ui.blocks.BlockCreatorActivity.open(activity));
        androidx.appcompat.widget.TooltipCompat.setTooltipText(blocksBtn, T("home_block_creator", "Block creator"));
        View cloneBtn = findViewById(R.id.home_clone);
        cloneBtn.setContentDescription(T("gh_clone_title", "Clone from GitHub"));
        cloneBtn.setOnClickListener(v -> com.star4droid.star2d.git.ui.CloneDialog.show(activity, projectsDir, dir -> {
            refresh();
            host.openProject(dir);
        }));
        themePrimary(findViewById(R.id.btn_new_project));
        com.star4droid.star2d.ui.Motion.press(findViewById(R.id.btn_open), 0.95f);
        styleHeader();
        buildHomeGrid();
        selectTab(com.star4droid.star2d.ui.Theme.reopenSettings ? P_SETTINGS : P_HOME);
        com.star4droid.star2d.ui.Theme.reopenSettings = false;
        refresh();
        askLanguageOnFirstRun();
    }


    // ---------------------------------------------------------------- i18n

    static String T(String key, String def) {
        return com.star4droid.star2d.ui.Tr.t(key, def);
    }

    /** XML texts -> translated (keys derived from the English text). */
    private static final String[][] XML_KEYS = {
            {"Projects", "home_tab_projects"}, {"Learn", "home_tab_learn"}, {"Templates", "home_tab_templates"},
            {"Community", "home_tab_community"}, {"Settings", "home_tab_settings"}, {"Open", "home_open"},
            {"New project", "home_new_project"}, {"Search projects...", "home_search"}, {"No projects yet", "home_no_projects"},
            {"Templates & Examples", "home_templates_title"}, {"Jumpstart your game with ready-to-run starter projects and engine features", "home_templates_sub"},
            {"Learn by making games", "home_learn_title"}, {"(Experimental)", "home_experimental"}, {"Interactive tutorials guide every tap, step by step", "home_learn_sub"},
            {"Community & Support", "home_community_title"}, {"Connect with the Star3D developer community across the globe", "home_community_sub"},
            {"Support Engine Development", "home_support"}, {"Star3D is developed with passion. Help keep updates and features coming!", "home_support_sub"},
            {"Donate", "home_donate"}, {"Engine Settings", "home_settings_title"}, {"Configure editor behaviors, code generation, and preferences", "home_settings_sub"},
            {"EDITOR & COMPILER", "home_editor_compiler"}, {"Interface Language", "home_language"}, {"Java Compiler Backend", "home_compiler"},
            {"Script Code Completion", "codeCompletion"}, {"Automatic Scene Saving", "autoSave"}, {"Persist Undo/Redo History", "saveUndoRedo"},
            {"+ Use Template", "home_use_template"}, {"Join", "home_join"},
    };

    static void translateTree(View v) {
        if (v instanceof TextView) {
            String t = ((TextView) v).getText().toString();
            for (String[] k : XML_KEYS) if (k[0].equals(t)) { ((TextView) v).setText(T(k[1], t)); break; }
            if (v instanceof EditText) {
                CharSequence h = ((EditText) v).getHint();
                if (h != null) for (String[] k : XML_KEYS) if (k[0].contentEquals(h)) ((EditText) v).setHint(T(k[1], k[0]));
            }
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) translateTree(g.getChildAt(i));
        }
    }

    // ---------------------------------------------------------------- learn (interactive tutorials)

    private void setupLearn() {
        LinearLayout list = findViewById(R.id.learn_list);
        for (com.star4droid.star2d.ui.tutorial.TutorialCatalog.Info t : com.star4droid.star2d.ui.tutorial.TutorialCatalog.all(activity)) {
            View card = LayoutInflater.from(activity).inflate(R.layout.home_item_template, list, false);
            ((TextView) card.findViewById(R.id.template_title)).setText(t.title);
            ((TextView) card.findViewById(R.id.template_tag)).setText(t.tag);
            themeTag(card.findViewById(R.id.template_tag));
            themePrimary(card.findViewById(R.id.template_use));
            ((TextView) card.findViewById(R.id.template_desc)).setText(t.description);
            TextView start = card.findViewById(R.id.template_use);
            start.setText(T("home_start_lesson", "▶ Start lesson"));
            start.setOnClickListener(v -> com.star4droid.star2d.ui.tutorial.TutorialCatalog.start(activity, t.id, projectsDir, dir -> {
                refresh();
                host.openProject(dir);
            }));
            list.addView(card);
        }
    }

    // ---------------------------------------------------------------- home grid and pages

    /** One big icon button of the home grid: icon in a soft circle, name under it (wraps, never squeezed). */
    private View tile(int icon, String label, int c1, int c2, boolean wide, Runnable action) {
        LinearLayout t = new LinearLayout(activity);
        t.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(dp(12), dp(12), dp(12), dp(12));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        bg.setCornerRadius(dp(20));
        t.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), bg, null));
        t.setElevation(dp(2));
        FrameLayout circle = new FrameLayout(activity);
        android.graphics.drawable.GradientDrawable cb = new android.graphics.drawable.GradientDrawable();
        cb.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        cb.setColor(0x33FFFFFF);
        circle.setBackground(cb);
        android.widget.ImageView i = new android.widget.ImageView(activity);
        i.setImageResource(icon);
        i.setColorFilter(0xFFFFFFFF);
        circle.addView(i, new FrameLayout.LayoutParams(dp(30), dp(30), android.view.Gravity.CENTER));
        t.addView(circle, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView l = new TextView(activity);
        l.setText(label);
        l.setTextColor(0xFFFFFFFF);
        l.setTextSize(wide ? 17 : 14);
        l.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        l.setGravity(wide ? android.view.Gravity.START | android.view.Gravity.CENTER_VERTICAL : android.view.Gravity.CENTER);
        l.setMaxLines(2);
        l.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lp = wide ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (wide) lp.setMarginStart(dp(14)); else lp.topMargin = dp(8);
        t.addView(l, lp);
        t.setContentDescription(label);
        t.setOnClickListener(v -> action.run());
        com.star4droid.star2d.ui.Motion.press(t, 0.95f);
        FrameLayout f = new FrameLayout(activity);
        f.addView(t, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return f;
    }

    // label pills of the picture cards, as parts of the card: left, top, right, bottom (from the artwork)
    private static final float[] PILL_PROJECTS = {0.513f, 0.664f, 0.976f, 0.956f}, PILL_DOCS = {0.551f, 0.668f, 0.972f, 0.960f},
            PILL_TEMPLATES = {0.473f, 0.644f, 0.976f, 0.954f}, PILL_MARKET = {0.539f, 0.644f, 0.972f, 0.954f},
            PILL_COMMUNITY = {0.594f, 0.626f, 0.976f, 0.953f}, PILL_NOTIF = {0.555f, 0.626f, 0.972f, 0.953f},
            PILL_SUPPORT = {0.590f, 0.632f, 0.972f, 0.943f}, PILL_PROFILE = {0.527f, 0.632f, 0.972f, 0.943f},
            PILL_WIDE = {0.62f, 0.64f, 0.975f, 0.92f}, PILL_NEW = {0.511f, 0.640f, 0.972f, 0.939f};

    private void buildHomeGrid() {
        LinearLayout grid = findViewById(R.id.home_grid);
        grid.removeAllViews();
        grid.setPadding(dp(10), dp(4), dp(10), dp(18));
        Activity a = activity;
        com.star4droid.star2d.ads.AdsManager.loadRewarded(a, null);

        // banners: questions go to the community; the video supports the engine
        grid.addView(banner(scene(R.drawable.home_banner_help), 1025f / 188f, T("home_help", "Need help or have questions?"),
                new float[]{0.07f, 0.12f, 0.70f, 0.88f}, 0xFF143C8C, 2,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.CommunityActivity.class))), full());
        grid.addView(banner(scene(R.drawable.home_banner_ad), 1025f / 175f, T("home_watch_ad", "Watch an ad to support the engine"),
                new float[]{0.215f, 0.12f, 0.805f, 0.88f}, 0xFF8A2A06, 2, () -> {
                    if (com.star4droid.star2d.ads.AdsManager.rewardedReady())
                        com.star4droid.star2d.ads.AdsManager.showRewarded(a, () -> a.runOnUiThread(() -> {
                            com.star4droid.star2d.ads.SupportPoints.earn(a);
                            toast(String.format(java.util.Locale.US, T("sp_thanks", "Thank you! +%d points and no ads for 1 hour."), com.star4droid.star2d.ads.SupportPoints.PER_AD));
                        }), null);
                    else {
                        com.star4droid.star2d.ads.AdsManager.loadRewarded(a, null);
                        toast(T("home_ad_loading", "The video is loading. Try again in a moment."));
                    }
                }), full());

        java.util.List<View> cards = new ArrayList<>();
        cards.add(artCard(R.drawable.home_card_projects, 497f / 226f, T("home_tab_projects", "Projects"), PILL_PROJECTS, 0xFF02634A, () -> selectTab(P_PROJECTS)));
        // contests, next to the projects (the rest moved one cell on)
        cards.add(artCard(R.drawable.home_card_contests, 499f / 214f, T("ct_title", "Contests"), PILL_NEW, 0xFF0B3D26,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.ContestsActivity.class))));
        cards.add(artCard(R.drawable.home_card_docs, 499f / 226f, T("docs_tile", "Docs"), PILL_DOCS, 0xFF013082, () -> com.star4droid.star2d.docs.DocsActivity.open(a, null)));
        cards.add(artCard(R.drawable.home_card_templates, 497f / 216f, T("home_tab_templates", "Templates"), PILL_TEMPLATES, 0xFF2D0A82, () -> selectTab(P_TEMPLATES)));
        cards.add(artCard(R.drawable.home_card_market, 499f / 216f, T("mk_title", "Market"), PILL_MARKET, 0xFF035C26,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.MarketActivity.class))));
        cards.add(artCard(R.drawable.home_card_community, 497f / 214f, T("sc_community", "Community"), PILL_COMMUNITY, 0xFF870D4D,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.CommunityActivity.class))));
        FrameLayout bell = artCard(R.drawable.home_card_notif, 499f / 214f, T("sc_notifications", "Notifications"), PILL_NOTIF, 0xFFA22B1D,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.NotificationsActivity.class)));
        cards.add(bell);
        cards.add(artCard(R.drawable.home_card_support, 497f / 212f, T("sc_support", "Support"), PILL_SUPPORT, 0xFF035C5C,
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.SupportActivity.class))));
        cards.add(artCard(R.drawable.home_card_profile, 499f / 212f, T("sc_profile", "Profile"), PILL_PROFILE, 0xFF0E1783, () -> {
            if (com.star4droid.star2d.suda.Suda3D.loggedIn(a)) com.star4droid.star2d.suda.Social.openProfile(a, 0);
            else com.star4droid.star2d.suda.Paywall.login(a, () -> { if (com.star4droid.star2d.suda.Suda3D.loggedIn(a)) com.star4droid.star2d.suda.Social.openProfile(a, 0); });
        }));
        // live chat with the team (moderators: the list of conversations)
        cards.add(artCard(R.drawable.home_card_livechat, 499f / 214f, T("lc_title", "Live chat"), PILL_NEW, 0xFF0E4250, () -> {
            Runnable open = () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.Suda3D.isMod(a)
                    ? com.star4droid.star2d.suda.SupportInboxActivity.class : com.star4droid.star2d.suda.SupportChatActivity.class));
            if (com.star4droid.star2d.suda.Suda3D.loggedIn(a)) open.run();
            else com.star4droid.star2d.suda.Paywall.login(a, () -> { if (com.star4droid.star2d.suda.Suda3D.loggedIn(a)) open.run(); });
        }));

        // live unread count on the bell (where the bell's own badge sits in the picture)
        notifBadge = new TextView(activity);
        notifBadge.setTextColor(0xFFFFFFFF);
        notifBadge.setTextSize(11.5f);
        notifBadge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        notifBadge.setGravity(android.view.Gravity.CENTER);
        notifBadge.setMinWidth(dp(22));
        notifBadge.setMinHeight(dp(22));
        notifBadge.setPadding(dp(6), 0, dp(6), 0);
        android.graphics.drawable.GradientDrawable nb = new android.graphics.drawable.GradientDrawable();
        nb.setColor(0xFFEF4444);
        nb.setStroke(dp(2), 0xFFFFFFFF);
        nb.setCornerRadius(dp(12));
        notifBadge.setBackground(nb);
        notifBadge.setVisibility(GONE);
        bell.addView(notifBadge, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bell.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            notifBadge.setTranslationX(w * 0.433f - notifBadge.getWidth() / 2f);
            notifBadge.setTranslationY(h * 0.28f - notifBadge.getHeight() / 2f);
        });

        float wDp = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        int cols = wDp >= 900 ? 4 : wDp >= 600 ? 3 : 2;
        for (int i = 0; i < cards.size(); i += cols) {
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < cols; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                if (i + j < cards.size()) row.addView(cards.get(i + j), lp);
                else row.addView(new View(activity), lp);
            }
            grid.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // wide cards at the bottom: the AI tools (workspace) and the interactive lessons
        grid.addView(wideCard(ArtBannerView.AI, R.drawable.ic_s3d_auto_awesome, T("home_ai_tools", "AI Tools"),
                () -> a.startActivity(new Intent(a, com.star4droid.star2d.suda.ws.WorkspacesActivity.class))), full());
        grid.addView(wideCard(ArtBannerView.LEARN, R.drawable.ic_s2_school, T("home_tab_learn", "Learn"), () -> selectTab(P_LEARN)), full());
    }

    /** The living picture of a card: background, moving objects and particles (see CardScene). */
    private CardScene scene(int res) {
        CardScene sc = new CardScene(activity, res);
        final int W = 0xFFFFFFFF, GOLD = 0xFFFFF3B0;
        if (res == R.drawable.home_banner_help) {
            sc.sprite(R.drawable.home_spr_projects_cloud2, 0.03f, 0.12f, 0.15f, 0.4f, CardScene.DRIFT, 0.02f, 0.35f, 0f)
              .sprite(R.drawable.home_spr_projects_cloud1, 0.86f, 0.1f, 0.95f, 0.33f, CardScene.DRIFT, 0.015f, 0.45f, 1.5f)
              .sprite(R.drawable.home_spr_help_bubble, 0.72f, 0.399f, 0.8185f, 0.904f, CardScene.FLOAT, 0.05f, 1.6f, 0f)
              .particles(CardScene.SPARKLES, 7, 0.04f, 0.15f, 0.97f, 0.85f, W, 11);
        } else if (res == R.drawable.home_banner_ad) {
            sc.sprite(R.drawable.home_spr_ad_clapper, 0.0624f, 0.0448f, 0.1922f, 0.9552f, CardScene.BOB_TILT, 0.05f, 2.2f, 0f, 1.08f)
              .sprite(R.drawable.home_spr_ad_coins, 0.8156f, 0.2687f, 0.9854f, 1.0f, CardScene.PULSE, 0.04f, 2.4f, 0.5f, 1.05f)
              .particles(CardScene.SPARKLES, 8, 0.03f, 0.12f, 0.97f, 0.88f, W, 12);
        } else if (res == R.drawable.home_card_projects) {
            sc.sprite(R.drawable.home_spr_projects_cloud1, 0.1408f, 0.0752f, 0.2213f, 0.177f, CardScene.DRIFT, 0.035f, 0.5f, 0f)
              .sprite(R.drawable.home_spr_projects_cloud2, 0.5553f, 0.0752f, 0.6841f, 0.2257f, CardScene.DRIFT, 0.03f, 0.4f, 2f)
              .particles(CardScene.SPARKLES, 5, 0.05f, 0.1f, 0.55f, 0.6f, W, 13);
        } else if (res == R.drawable.home_card_docs) {
            sc.sprite(R.drawable.home_spr_docs_book, 0.0521f, 0.2876f, 0.5952f, 0.9115f, CardScene.FLOAT, 0.035f, 1.5f, 0f)
              .sprite(R.drawable.home_spr_docs_cap, 0.3146f, 0.0664f, 0.5892f, 0.4425f, CardScene.BOB_TILT, 0.045f, 1.7f, 1.3f)
              .particles(CardScene.SPARKLES, 6, 0.05f, 0.08f, 0.68f, 0.6f, W, 14);
        } else if (res == R.drawable.home_card_templates) {
            sc.sprite(R.drawable.home_spr_templates_island, 0.0262f, 0.1852f, 0.7042f, 0.9815f, CardScene.FLOAT, 0.03f, 1.2f, 0f)
              .particles(CardScene.SPARKLES, 6, 0.05f, 0.08f, 0.65f, 0.55f, W, 15);
        } else if (res == R.drawable.home_card_market) {
            sc.particles(CardScene.SPARKLES, 7, 0.06f, 0.1f, 0.7f, 0.85f, GOLD, 16);
        } else if (res == R.drawable.home_card_community) {
            sc.particles(CardScene.BUBBLES, 3, 0.12f, 0.25f, 0.5f, 0.75f, W, 17)
              .particles(CardScene.SPARKLES, 7, 0.05f, 0.1f, 0.62f, 0.9f, W, 18);
        } else if (res == R.drawable.home_card_notif) {
            sc.sprite(R.drawable.home_spr_notif_bell, 0.2084f, 0.1168f, 0.499f, 0.8598f, CardScene.SWING, 9f, 3.2f, 0f)
              .particles(CardScene.SPARKLES, 5, 0.05f, 0.1f, 0.62f, 0.85f, W, 19);
        } else if (res == R.drawable.home_card_support) {
            sc.particles(CardScene.HEARTS, 6, 0.08f, 0.2f, 0.55f, 0.95f, 0xFFFF5C8A, 20)
              .particles(CardScene.SPARKLES, 6, 0.05f, 0.1f, 0.62f, 0.9f, W, 21);
        } else if (res == R.drawable.home_card_contests) {
            sc.sprite(R.drawable.home_spr_contests_trophy, 0.07f, 0.13f, 0.37f, 0.83f, CardScene.FLOAT, 0.05f, 1.5f, 0f)
              .particles(CardScene.SPARKLES, 7, 0.04f, 0.08f, 0.6f, 0.9f, GOLD, 23);
        } else if (res == R.drawable.home_card_livechat) {
            sc.sprite(R.drawable.home_spr_livechat_bubbles, 0.07f, 0.13f, 0.37f, 0.83f, CardScene.FLOAT, 0.05f, 1.3f, 0.8f)
              .particles(CardScene.BUBBLES, 3, 0.1f, 0.2f, 0.55f, 0.8f, W, 24)
              .particles(CardScene.SPARKLES, 5, 0.04f, 0.08f, 0.6f, 0.9f, W, 25);
        } else if (res == R.drawable.home_card_profile) {
            sc.sprite(R.drawable.home_spr_profile_avatar, 0.2144f, 0.0896f, 0.5311f, 0.8255f, CardScene.PULSE, 0.03f, 1.8f, 0f)
              .particles(CardScene.SPARKLES, 6, 0.04f, 0.1f, 0.64f, 0.9f, W, 22);
        }
        return sc;
    }

    private LinearLayout.LayoutParams full() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(5), dp(5), dp(5), dp(5));
        return lp;
    }

    /** A picture card: the artwork keeps its shape; the label is a pill over the picture's own pill, in any language. */
    private FrameLayout artCard(int res, float aspect, String label, float[] pill, int pillColor, Runnable action) {
        return artCard(scene(res), aspect, label, pill, pillColor, action);
    }

    private FrameLayout artCard(View art, float aspect, String label, float[] pill, int pillColor, Runnable action) {
        RatioFrame f = new RatioFrame(activity, aspect, 0);
        f.addView(art, new FrameLayout.LayoutParams(-1, -1));
        addPill(f, label, pill, pillColor);
        f.setContentDescription(label);
        f.setForeground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null,
                Ui.rounded(0xFFFFFFFF, dp(18))));
        f.setOnClickListener(v -> action.run());
        com.star4droid.star2d.ui.Motion.press(f, 0.96f);
        return f;
    }

    private View wideCard(int kind, int icon, String label, Runnable action) {
        RatioFrame f = new RatioFrame(activity, 4.2f, 0);
        ArtBannerView art = new ArtBannerView(activity, kind, icon);
        f.addView(art, new FrameLayout.LayoutParams(-1, -1));
        addPill(f, label, PILL_WIDE, art.pillColor());
        f.setContentDescription(label);
        f.setForeground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, Ui.rounded(0xFFFFFFFF, dp(22))));
        f.setOnClickListener(v -> action.run());
        com.star4droid.star2d.ui.Motion.press(f, 0.97f);
        return f;
    }

    /**
     * The label pill, anchored at the right of its place in the picture. It is at least as big as the picture's pill
     * (which it covers) and grows to the left for a long label (at most 92 % of the card); the text shrinks to fit.
     */
    private void addPill(FrameLayout f, String label, float[] fr, int color) {
        TextView t = new TextView(activity);
        t.setText(label);
        t.setTextColor(0xFFFFFFFF);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setGravity(android.view.Gravity.CENTER);
        t.setSingleLine(true);
        t.setIncludeFontPadding(false);
        t.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{com.star4droid.star2d.ui.Theme.lighten(color, 0.14f), color});
        bg.setStroke(Math.max(1, dp(1)), 0x40FFFFFF);
        t.setBackground(bg);
        f.addView(t, new FrameLayout.LayoutParams(0, 0));
        f.addOnLayoutChangeListener((v, l, top, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - top;
            if (w <= 0 || (w == or - ol && h == ob - ot && t.getWidth() > 0)) return;
            int ph = Math.round((fr[3] - fr[1]) * h);
            int right = Math.round(fr[2] * w);
            int minW = Math.round((fr[2] - fr[0]) * w);
            float size = Math.max(9f, Math.min(15f, ph / getResources().getDisplayMetrics().scaledDensity * 0.52f));
            t.setTextSize(size);
            int need = (int) (t.getPaint().measureText(label) + ph * 0.9f);
            int pw = Math.min(Math.max(minW, need), Math.round(w * 0.92f));
            // still too long: smaller text inside the widest pill
            while (t.getPaint().measureText(label) + ph * 0.7f > pw && size > 7f) {
                size -= 0.5f;
                t.setTextSize(size);
            }
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(ph / 3, 0, ph / 3, 0);
            bg.setCornerRadius(ph / 2f);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(pw, ph);
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            lp.leftMargin = right - pw;
            lp.topMargin = Math.round(fr[1] * h);
            v.post(() -> t.setLayoutParams(lp));
        });
    }

    /** A banner picture with its text over the empty middle part (one or two lines, shrinks to fit). */
    private View banner(View art, float aspect, String text, float[] fr, int color, int lines, Runnable action) {
        RatioFrame f = new RatioFrame(activity, aspect, 0);
        f.addView(art, new FrameLayout.LayoutParams(-1, -1));
        TextView t = new TextView(activity);
        t.setText(text);
        t.setTextColor(color);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setGravity(android.view.Gravity.CENTER);
        t.setMaxLines(lines);
        t.setIncludeFontPadding(false);
        t.setLineSpacing(0, 1.05f);
        t.setShadowLayer(dp(3), 0, 0, 0x99FFFFFF);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(t, 9, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        f.addView(t, new FrameLayout.LayoutParams(0, 0));
        f.addOnLayoutChangeListener((v, l, top, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - top;
            if (w <= 0 || (w == or - ol && h == ob - ot && t.getWidth() > 0)) return;
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round((fr[2] - fr[0]) * w), Math.round((fr[3] - fr[1]) * h));
            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT;
            lp.leftMargin = Math.round(fr[0] * w);
            lp.topMargin = Math.round(fr[1] * h);
            v.post(() -> t.setLayoutParams(lp));
        });
        f.setContentDescription(text);
        f.setForeground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, Ui.rounded(0xFFFFFFFF, dp(16))));
        f.setOnClickListener(v -> action.run());
        com.star4droid.star2d.ui.Motion.press(f, 0.98f);
        return f;
    }

    private void setupTabs() {
        tabs = new TextView[]{findViewById(R.id.tab_home), findViewById(R.id.tab_projects), findViewById(R.id.tab_learn),
                findViewById(R.id.tab_templates), findViewById(R.id.tab_settings)};
        pages = new View[]{findViewById(R.id.page_home), findViewById(R.id.page_projects), findViewById(R.id.page_learn),
                findViewById(R.id.page_templates), findViewById(R.id.page_settings)};
        int[] icons = {R.drawable.ic_s2_home, R.drawable.ic_s2_folder, R.drawable.ic_s2_school, R.drawable.ic_s2_widgets, R.drawable.ic_s2_settings};
        String[][] names = {{"sc_home", "Home"}, {"home_tab_projects", "Projects"}, {"home_tab_learn", "Learn"},
                {"home_tab_templates", "Templates"}, {"home_tab_settings", "Settings"}};
        for (int i = 0; i < tabs.length; i++) {
            final int index = i;
            TextView t = tabs[i];
            String label = T(names[i][0], names[i][1]);
            t.setText("");
            t.setContentDescription(label);
            if (android.os.Build.VERSION.SDK_INT >= 26) t.setTooltipText(label);
            t.setCompoundDrawablesWithIntrinsicBounds(0, icons[i], 0, 0);
            t.setPadding(0, dp(8), 0, 0);
            t.setMinWidth(0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, t.getLayoutParams().height, 1f);
            lp.setMargins(4, 0, 4, 0);
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> selectTab(index));
            t.setOnLongClickListener(v -> { toast(label); return true; });
        }
    }

    private void selectTab(int index) {
        current = index;
        for (int i = 0; i < tabs.length; i++) {
            boolean sel = i == index;
            tabs[i].setBackgroundResource(sel ? R.drawable.home_tab_selected : 0);
            tabs[i].setCompoundDrawableTintList(ColorStateList.valueOf(color(sel ? R.color.home_text : R.color.home_text_secondary)));
            boolean was = pages[i].getVisibility() == VISIBLE;
            pages[i].setVisibility(sel ? VISIBLE : GONE);
            if (sel && !was) {
                // the page rises in; on Home the tiles follow one after the other
                if (i == P_HOME) com.star4droid.star2d.ui.Motion.stagger((ViewGroup) findViewById(R.id.home_grid), 8);
                else com.star4droid.star2d.ui.Motion.rise(pages[i], 0);
            }
        }
        if (index == P_HOME) refreshBadge();
        headerForPage(index);
    }

    /** Hardware back: any page goes back to Home. Returns false on Home itself. */
    public boolean onBack() {
        if (current == P_HOME) return false;
        selectTab(P_HOME);
        return true;
    }

    /** Red count on the Notifications button (what is newer than this phone's last visit). */
    public void refreshBadge() {
        if (notifBadge == null || !com.star4droid.star2d.suda.Suda3D.loggedIn(activity)) { if (notifBadge != null) notifBadge.setVisibility(GONE); return; }
        com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
            int n = com.star4droid.star2d.suda.Social.unread(activity);
            ui.post(() -> { notifBadge.setVisibility(n > 0 ? VISIBLE : GONE); notifBadge.setText(n > 98 ? "99+" : String.valueOf(n)); });
        });
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && isShown()) {
            com.star4droid.star2d.suda.Social.startup(activity);
            if (current == P_HOME) refreshBadge();
            updateNotifLangRow();
        }
    }

    // ------------------------------------------------------------ projects

    private void setupProjects() {
        projectsList = findViewById(R.id.projects_list);
        projectsCount = findViewById(R.id.projects_count);
        projectsEmpty = findViewById(R.id.projects_empty);
        search = findViewById(R.id.projects_search);
        findViewById(R.id.btn_new_project).setOnClickListener(v -> createNewProject());
        findViewById(R.id.btn_open).setOnClickListener(v -> host.importProject());
        View sv = (View) projectsList.getParent();
        if (sv instanceof android.widget.ScrollView) ((android.widget.ScrollView) sv).setOnScrollChangeListener((v, x, y, ox, oy) -> {
            View c = ((android.widget.ScrollView) v).getChildAt(0);
            if (c != null && shownRows < filtered.size() && y + v.getHeight() >= c.getHeight() - dp(240)) appendProjects();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { refresh(); }
        });
    }

    /** Long, distinctly coloured "AI Workspace" button above the create-project buttons. */
    private void addWorkspaceButton() {
        View header = (View) findViewById(R.id.btn_new_project).getParent();
        if (!(header.getParent() instanceof LinearLayout)) return;
        LinearLayout parent = (LinearLayout) header.getParent();
        LinearLayout b = new LinearLayout(activity);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(android.view.Gravity.CENTER_VERTICAL);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFFF5A524, 0xFFE0661B});
        bg.setCornerRadius(dp(14));
        b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), bg, null));
        android.widget.ImageView icon = new android.widget.ImageView(activity);
        icon.setImageResource(R.drawable.ic_s2_nodes);
        icon.setColorFilter(0xFF1B1300);
        b.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        TextView t = new TextView(activity);
        t.setText(T("home_ai_tools", "AI Tools"));
        t.setTextColor(0xFF1B1300);
        t.setSingleLine(true);
        t.setTextSize(16);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        TextView sub = new TextView(activity);
        sub.setText(T("s3d_workspace_sub", "Generate images and 3D models with nodes (SUDA3D)"));
        sub.setTextColor(0xCC1B1300);
        sub.setTextSize(12.5f);
        texts.addView(t);
        texts.addView(sub);
        b.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView arrow = new TextView(activity);
        arrow.setText(Ui.isRtl(activity) ? "‹" : "›");
        arrow.setTextColor(0xFF1B1300);
        arrow.setTextSize(24);
        b.addView(arrow);
        b.setOnClickListener(v -> activity.startActivity(new android.content.Intent(activity, com.star4droid.star2d.suda.ws.WorkspacesActivity.class)));
        sub.setMaxLines(2);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);

        // "Market" sits next to it: icon over a short label, same height
        LinearLayout market = new LinearLayout(activity);
        market.setOrientation(LinearLayout.VERTICAL);
        market.setGravity(android.view.Gravity.CENTER);
        market.setPadding(dp(10), dp(8), dp(10), dp(8));
        android.graphics.drawable.GradientDrawable mbg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF7C4DFF, 0xFF3F51B5});
        mbg.setCornerRadius(dp(14));
        market.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), mbg, null));
        android.widget.ImageView mi = new android.widget.ImageView(activity);
        mi.setImageResource(R.drawable.ic_s2_market);
        mi.setColorFilter(0xFFFFFFFF);
        market.addView(mi, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView mt = new TextView(activity);
        mt.setText(T("mk_title", "Market"));
        mt.setTextColor(0xFFFFFFFF);
        mt.setTextSize(13.5f);
        mt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        mt.setSingleLine(true);
        mt.setGravity(android.view.Gravity.CENTER);
        market.addView(mt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        market.setContentDescription(T("mk_title", "Market"));
        market.setOnClickListener(v -> activity.startActivity(new android.content.Intent(activity, com.star4droid.star2d.suda.MarketActivity.class)));

        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(dp(88), ViewGroup.LayoutParams.MATCH_PARENT);
        ml.setMarginStart(dp(10));
        row.addView(market, ml);
        // the documentation, same look as Market
        LinearLayout docs = new LinearLayout(activity);
        docs.setOrientation(LinearLayout.VERTICAL);
        docs.setGravity(android.view.Gravity.CENTER);
        docs.setPadding(dp(10), dp(8), dp(10), dp(8));
        android.graphics.drawable.GradientDrawable dbg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, new int[]{0xFF29B6F6, 0xFF1565C0});
        dbg.setCornerRadius(dp(14));
        docs.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), dbg, null));
        android.widget.ImageView di = new android.widget.ImageView(activity);
        di.setImageResource(R.drawable.ic_s2_book);
        di.setColorFilter(0xFFFFFFFF);
        docs.addView(di, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView dt = new TextView(activity);
        dt.setText(T("docs_tile", "Docs"));
        dt.setTextColor(0xFFFFFFFF);
        dt.setTextSize(13.5f);
        dt.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        dt.setSingleLine(true);
        dt.setGravity(android.view.Gravity.CENTER);
        docs.addView(dt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        docs.setContentDescription(T("docs_title", "Documentation"));
        docs.setOnClickListener(v -> com.star4droid.star2d.docs.DocsActivity.open(activity, null));
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(88), ViewGroup.LayoutParams.MATCH_PARENT);
        dl.setMarginStart(dp(10));
        row.addView(docs, dl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        parent.addView(row, parent.indexOfChild(header), lp);
    }

    /** Reload the projects list (safe to call from any thread). */
    public void refresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            ui.post(this::refresh);
            return;
        }
        File[] files = projectsDir.listFiles(File::isDirectory);
        List<File> all = files == null ? new ArrayList<>() : new ArrayList<>(Arrays.asList(files));
        // each date is read once: the storage was asked again for every comparison
        final java.util.HashMap<File, Long> dates = new java.util.HashMap<>();
        for (File f : all) dates.put(f, f.lastModified());
        java.util.Collections.sort(all, (a, b) -> Long.compare(dates.get(b), dates.get(a)));
        projectsCount.setText(String.format(T("home_count", "%d project(s) in workspace"), all.size()));

        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        projectsList.removeAllViews();
        filtered.clear();
        for (File project : all) if (project.getName().toLowerCase(Locale.ROOT).contains(query)) filtered.add(project);
        shownRows = 0;
        appendProjects();
        int shown = filtered.size();
        projectsEmpty.setText(all.isEmpty() ? T("home_no_projects", "No projects yet") : T("home_no_match", "No matching projects"));
        projectsEmpty.setVisibility(shown == 0 ? VISIBLE : GONE);
    }

    private final List<File> filtered = new ArrayList<>();
    private int shownRows;
    /** A multiple of 2, 3 and 4 columns, so every page ends on a full row. */
    private static final int PAGE = 24;
    private static final int[][] CARD_COLORS = {
            {0xFF34D399, 0xFF047857}, {0xFF60A5FA, 0xFF1D4ED8}, {0xFFA78BFA, 0xFF6D28D9},
            {0xFFF472B6, 0xFFBE185D}, {0xFFFBBF24, 0xFFC2410C}, {0xFF2DD4BF, 0xFF0F766E}};
    private static final int[] PLACEHOLDERS = {R.drawable.project_ph_island, R.drawable.project_ph_castle, R.drawable.project_ph_shop};

    private int projectColumns() {
        float wDp = getResources().getDisplayMetrics().widthPixels / getResources().getDisplayMetrics().density;
        return wDp >= 900 ? 4 : wDp >= 600 ? 3 : 2;
    }

    /** The projects list is loaded page by page: more cards are added when the scroll reaches the bottom. */
    private void appendProjects() {
        SimpleDateFormat format = new SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH);
        int cols = projectColumns();
        int end = Math.min(filtered.size(), shownRows + PAGE);
        LinearLayout row = null;
        for (int i = shownRows; i < end; i++) {
            if ((i % cols) == 0 || row == null) {
                row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setBaselineAligned(false); // each card is measured once (see Ui.row)
                projectsList.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            File project = filtered.get(i);
            View card = projectCard(project, format.format(new Date(project.lastModified())));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(5), dp(5), dp(5), dp(5));
            row.addView(card, lp);
            // empty places keep the last row's cards at the same width
            if (i == end - 1) for (int k = (i % cols) + 1; k < cols; k++)
                row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
            if (i < 12 && search.getText().length() == 0) com.star4droid.star2d.ui.Motion.rise(card, 35L * (i - shownRows));
        }
        shownRows = end;
    }

    /** A colored rounded card: the project's picture on top (taken when it was closed), its name and date under it. */
    private View projectCard(File project, String date) {
        int[] col = CARD_COLORS[(project.getName().hashCode() & 0x7fffffff) % CARD_COLORS.length];
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(6), dp(6), dp(6), dp(2));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR, col);
        bg.setCornerRadius(dp(20));
        bg.setStroke(Math.max(1, Math.round(1.5f * getResources().getDisplayMetrics().density)), 0x55FFFFFF);
        card.setBackground(bg);
        card.setClipToOutline(true);
        card.setElevation(dp(3));

        RatioFrame preview = new RatioFrame(activity, 16f / 9f, dp(14));
        android.widget.ImageView iv = new android.widget.ImageView(activity);
        iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        iv.setImageResource(PLACEHOLDERS[(project.getName().hashCode() & 0x7fffffff) % PLACEHOLDERS.length]);
        preview.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        // a soft shade at the bottom of the picture
        View shade = new View(activity);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x33000000}));
        preview.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        card.addView(preview, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));
        File pic = com.star4droid.star2d.Helpers.ProjectPreview.file(project);
        if (pic.isFile()) {
            final long stamp = pic.lastModified();
            iv.setTag(stamp);
            com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
                android.graphics.Bitmap b = android.graphics.BitmapFactory.decodeFile(pic.getAbsolutePath());
                if (b != null) ui.post(() -> { if (Long.valueOf(stamp).equals(iv.getTag())) iv.setImageBitmap(b); });
            });
        }

        LinearLayout info = new LinearLayout(activity);
        info.setOrientation(LinearLayout.HORIZONTAL);
        info.setGravity(android.view.Gravity.CENTER_VERTICAL);
        info.setBaselineAligned(false);
        info.setPadding(dp(6), dp(6), 0, dp(4));
        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(activity);
        name.setText(project.getName());
        name.setTextColor(0xFFFFFFFF);
        name.setTextSize(15);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setShadowLayer(dp(2), 0, dp(1), 0x55000000);
        TextView when = new TextView(activity);
        when.setText(date);
        when.setTextColor(0xD9FFFFFF);
        when.setTextSize(11.5f);
        when.setSingleLine(true);
        texts.addView(name);
        texts.addView(when);
        info.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        android.widget.ImageView menu = new android.widget.ImageView(activity);
        menu.setImageResource(R.drawable.ic_s2_more);
        menu.setColorFilter(0xFFFFFFFF);
        menu.setPadding(dp(9), dp(9), dp(9), dp(9));
        menu.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null));
        menu.setContentDescription(T("home_project_menu", "Project options"));
        menu.setOnClickListener(v -> showProjectMenu(project, menu));
        com.star4droid.star2d.ui.Motion.press(menu, 0.85f);
        info.addView(menu, new LinearLayout.LayoutParams(dp(40), dp(40)));
        card.addView(info, new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT));

        card.setForeground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, Ui.rounded(0xFFFFFFFF, dp(20))));
        card.setOnClickListener(v -> openProject(project));
        card.setOnLongClickListener(v -> { showProjectMenu(project, menu); return true; });
        com.star4droid.star2d.ui.Motion.press(card, 0.97f);
        return card;
    }

    private void openProject(File project) {
        createDefaultPaths(project);
        host.openProject(project);
    }

    private void showProjectMenu(File project, View anchor) {
        com.star4droid.star2d.ui.IconPopupMenu menu = new com.star4droid.star2d.ui.IconPopupMenu(activity, anchor);
        menu.icon(1, R.drawable.flm_open).icon(5, R.drawable.flm_document_edit).icon(6, R.drawable.flm_document_copy)
                .icon(2, R.drawable.flm_phone_arrow_right).icon(3, R.drawable.flm_archive).icon(4, R.drawable.flm_delete, true);
        menu.getMenu().add(0, 1, 0, T("open", "Open"));
        menu.getMenu().add(0, 5, 1, T("home_edit_project", "Edit project"));
        menu.getMenu().add(0, 6, 2, T("ui_duplicate", "Duplicate"));
        menu.getMenu().add(0, 2, 3, T("home_export", "Export APK"));
        menu.getMenu().add(0, 3, 4, T("home_backup", "Backup"));
        menu.getMenu().add(0, 4, 5, T("delete", "Delete"));
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 5: ProjectDialogs.edit(activity, project, this::refresh); break;
                case 6: ProjectDialogs.duplicate(activity, project, this::refresh); break;
                case 1: openProject(project); break;
                case 2: host.exportProject(project); break;
                case 3: host.backupProject(project); break;
                case 4: confirmDelete(project); break;
            }
            return true;
        });
        menu.show();
    }

    private void confirmDelete(File project) {
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(activity)
                .setTitle(T("home_delete_project", "Delete project"))
                .setMessage(String.format(T("home_delete_msg", "Delete \"%s\"? This can't be undone."), project.getName()))
                .setPositiveButton(T("delete", "Delete"), (d, w) -> io.execute(() -> {
                    boolean ok = deleteRecursive(project);
                    ui.post(() -> {
                        toast(ok ? T("home_deleted", "Project deleted.") : T("ui_failed", "Failed"));
                        refresh();
                    });
                }))
                .setNegativeButton(T("cancel", "Cancel"), null)
                .show());
    }

    private void createNewProject() {
        ProjectDialogs.create(activity, projectsDir, dir -> {
            refresh();
            host.openProject(dir);
        });
    }

    // ----------------------------------------------------------- templates

    private void setupTemplates() {
        LinearLayout list = findViewById(R.id.templates_list);
        LayoutInflater inflater = LayoutInflater.from(activity);
        AssetManager assets = activity.getAssets();
        // listing the files inside the app package took seconds on some phones and stopped the app while it opened
        com.star4droid.star2d.suda.Suda3D.IO.execute(() -> {
            List<String> examples = new ArrayList<>();
            try {
                String[] names = assets.list("files/examples");
                if (names != null)
                    for (String n : names)
                        if (!n.endsWith(".txt")) examples.add(n);
            } catch (Exception ignored) {}
            List<String> sorted = sortTemplates(examples);
            for (String folder : sorted) ui.post(() -> addTemplate(list, inflater, folder));
        });
    }

    private static List<String> sortTemplates(List<String> examples) {
        // Known templates first, in the designed order; any other example after them.
        String[] order = {"MazeChase", "WifiStars", "City3D", "HorrorHouse3D", "EndlessRoad3D", "SeaDock3D", "StarValley", "platformer", "CarsExample", "Paul", "example1"};
        List<String> sorted = new ArrayList<>();
        for (String o : order) if (examples.remove(o)) sorted.add(o);
        sorted.addAll(examples);
        return sorted;
    }

    private void addTemplate(LinearLayout list, LayoutInflater inflater, String folder) {
        String[] info = templateInfo(folder);
        View card = inflater.inflate(R.layout.home_item_template, list, false);
        ((TextView) card.findViewById(R.id.template_title)).setText(T("tpl_" + folder + "_title", info[0]));
        ((TextView) card.findViewById(R.id.template_tag)).setText(T("tpl_" + folder + "_tag", info[1]));
        themeTag(card.findViewById(R.id.template_tag));
        themePrimary(card.findViewById(R.id.template_use));
        ((TextView) card.findViewById(R.id.template_desc)).setText(T("tpl_" + folder + "_desc", info[2]));
        ((TextView) card.findViewById(R.id.template_use)).setText(T("home_use_template", "+ Use Template"));
        card.findViewById(R.id.template_use).setOnClickListener(v -> useTemplate(folder));
        list.addView(card);
    }

    /** {title, tag, description} for an example folder. */
    private String[] templateInfo(String folder) {
        switch (folder) {
            case "StarValley":
                return new String[]{"Star Valley RPG", "RPG / Adventure",
                        "Drive your vehicle with on-screen joystick, collect collectibles, Day/Night lighting system and compass navigation."};
            case "platformer":
                return new String[]{"2D Platformer", "Action / Platformer",
                        "Classic 2D platformer starter kit with jump physics, obstacle colliders, and level mechanics."};
            case "CarsExample":
                return new String[]{"Vehicle Physics", "Simulation / Physics",
                        "Pick one of five cars and its wheels in the garage, then drive a long desert road on wheel joints: dunes, a ramp, coins, flags and a finish."};
            case "Paul":
                return new String[]{"Character Demo", "Platformer",
                        "Animated player character controller demonstrating state machine actions and sprite animations."};
            case "City3D":
                return new String[]{"3D City Drive", "3D / Driving",
                        "Drive a car with real wheels through a small 3D city: joystick or pedals, follow camera, minimap camera view and traffic."};
            case "HorrorHouse3D":
                return new String[]{"3D Horror House", "3D / Horror",
                        "Walk around a house at night, find the key, open creaking doors, climb the stairs and explore with a flashlight. Inventory, sounds and screen effects."};
            case "EndlessRoad3D":
                return new String[]{"3D Endless Racer", "3D / Arcade",
                        "Endless highway: dodge traffic, collect coins, speed grows with the distance. Score, distance and speed on the HUD."};
            case "SeaDock3D":
                return new String[]{"3D Sea Dock", "3D / Relax",
                        "A pier on a calm sea with customizable water simulation. Walk to the bench and tap Sit: the camera sits down and stands up again."};
            case "MazeChase":
                return new String[]{"Maze Chase", "Path finding",
                        "Tap where to go: the player walks the shortest way through the maze. Smart Chase ghosts find their way around the walls, a guard walks a drawn patrol path, and the key opens a door so the ghosts find new ways. A second scene plays on a hexagon grid."};
            case "WifiStars":
                return new String[]{"Wi-Fi Stars", "Multiplayer / Wi-Fi",
                        "Local multiplayer made of blocks: host or search a game on the same Wi-Fi (or a phone's hotspot), see the rooms and players, start for everybody. Each phone moves its own ball with a joystick; the host spawns the stars and counts the points, first to 10 wins."};
            case "example1":
                return new String[]{"2D Starter Core", "Starter",
                        "A small gravity-flip level: touch the arrows to fall up or down, avoid the spikes, a box swinging on a rope of joints, and a lose scene."};
            default:
                return new String[]{folder, "Example", readAssetText("files/examples/" + folder + ".txt")};
        }
    }

    private void useTemplate(String folder) {
        askProjectName(T("home_use_template", "Use template"), folder, name -> {
            File target = new File(projectsDir, name);
            toast(T("home_creating", "Creating project..."));
            io.execute(() -> {
                try {
                    copyAssetDir(activity.getAssets(), "files/examples/" + folder, target);
                    createDefaultPaths(target);
                    ui.post(() -> {
                        toast(T("home_created", "Project created") + ": " + name);
                        search.setText("");
                        selectTab(P_PROJECTS);
                        refresh();
                    });
                } catch (Exception | Error e) {
                    deleteRecursive(target);
                    ui.post(() -> {
                        toast(T("ui_failed", "Failed") + ": " + e);
                        refresh();
                    });
                }
            });
        });
    }

    // ----------------------------------------------------------- community

    private void openUrl(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast(T("home_no_app", "No app found to open the link."));
        }
    }

    // ------------------------------------------------------------ settings

    private void updateNotifLangRow() {
        boolean on = com.star4droid.star2d.suda.Suda3D.loggedIn(activity);
        findViewById(R.id.setting_notif_label).setVisibility(on ? VISIBLE : GONE);
        TextView v = findViewById(R.id.setting_notif_lang);
        v.setVisibility(on ? VISIBLE : GONE);
        if (!on) return;
        String code = com.star4droid.star2d.suda.Suda3D.notifLang(activity);
        String[] codes = com.star4droid.star2d.suda.Social.NOTIF_CODES, names = com.star4droid.star2d.suda.Social.NOTIF_NAMES;
        String shown = "";
        for (int i = 0; i < codes.length; i++) if (codes[i].equals(code)) shown = names[i];
        v.setText(shown.isEmpty() ? T("sc_not_chosen", "Not chosen yet") : shown);
    }

    private void setupSettings() {
        SharedPreferences prefs = prefs();
        // Theme color: a card at the top of the settings (under the title and subtitle)
        try {
            LinearLayout settingsCol = (LinearLayout) ((ViewGroup) findViewById(R.id.page_settings)).getChildAt(0);
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl.topMargin = dp(18);
            settingsCol.addView(com.star4droid.star2d.ui.ThemePicker.card(activity), Math.min(2, settingsCol.getChildCount()), tl);
        } catch (Throwable ignored) {
        }
        ((TextView) findViewById(R.id.setting_notif_label)).setText(T("sc_notif_lang", "Notification language"));
        findViewById(R.id.setting_notif_lang).setOnClickListener(v -> com.star4droid.star2d.suda.Social.askNotifLang(activity, this::updateNotifLangRow));
        updateNotifLangRow();

        Spinner language = findViewById(R.id.setting_language);
        language.setAdapter(spinnerAdapter(LANG_NAMES));
        String currentLang = prefs.getString("lang", "en");
        language.setSelection(Math.max(0, Arrays.asList(LANG_CODES).indexOf(currentLang)));
        language.setOnItemSelectedListener(new SimpleSelection(position -> {
            String code = LANG_CODES[position];
            if (code.equals(prefs().getString("lang", "en"))) return;
            prefs().edit().putString("lang", code).putBoolean("langSelected", true).commit();
            askRestart();
        }));

        Spinner compiler = findViewById(R.id.setting_compiler);
        compiler.setAdapter(spinnerAdapter(COMPILERS));
        compiler.setSelection(Math.max(0, Arrays.asList(COMPILERS).indexOf(prefs.getString("compiler", "ecj"))));
        compiler.setOnItemSelectedListener(new SimpleSelection(position ->
                prefs().edit().putString("compiler", COMPILERS[position]).apply()));

        // dex builder: D8 (default) or the old dx (Java 7 code only)
        Spinner dexer = findViewById(R.id.setting_dexer);
        String[] dexerLabels = {T("dexer_d8", "D8 (recommended)"), T("dexer_dx", "dx (old, Java 7 code only)")};
        dexer.setAdapter(spinnerAdapter(dexerLabels));
        dexer.setSelection("dx".equals(prefs.getString("dexer", "d8")) ? 1 : 0);
        dexer.setOnItemSelectedListener(new SimpleSelection(position ->
                prefs().edit().putString("dexer", position == 1 ? "dx" : "d8").apply()));
        ((TextView) findViewById(R.id.setting_dexer_label)).setText(T("dexer", "Dex builder"));

        bindSwitch(R.id.setting_completion, "Auto Completion");
        bindSwitch(R.id.setting_autosave, "AutoSave");
        bindSwitch(R.id.setting_undo, "SaveUndoRedo");

        // icon size (small / medium / large) used by the editor toolbars
        LinearLayout card = (LinearLayout) findViewById(R.id.setting_undo).getParent();
        addGitHubCard((LinearLayout) card.getParent(), card);
        TextView label = new TextView(activity);
        label.setText(T("ui_icon_size", "Icon size"));
        label.setTextColor(color(R.color.home_text_secondary));
        label.setTextSize(14);
        label.setPadding(0, dp(14), 0, dp(6));
        card.addView(label);
        String[] sizeKeys = {"small", "medium", "large"};
        String[] sizeNames = {T("ui_small", "Small"), T("ui_medium", "Medium"), T("ui_large", "Large")};
        FrameLayout box = new FrameLayout(activity);
        Spinner sizes = new Spinner(activity);
        sizes.setBackgroundResource(R.drawable.home_input_bg);
        sizes.setAdapter(spinnerAdapter(sizeNames));
        sizes.setSelection(Math.max(0, Arrays.asList(sizeKeys).indexOf(Ui.iconSize(activity))));
        sizes.setOnItemSelectedListener(new SimpleSelection(position ->
                prefs().edit().putString(Ui.PREF_ICON_SIZE, sizeKeys[position]).apply()));
        box.addView(sizes, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        card.addView(box, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    /** "GitHub" row of the settings page: shows the account and opens the connection page. */
    private void addGitHubCard(LinearLayout parent, View before) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.home_card_bg);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        android.widget.ImageView icon = new android.widget.ImageView(activity);
        icon.setImageResource(R.drawable.ic_s2_git);
        icon.setColorFilter(color(R.color.home_text));
        row.addView(icon, new LinearLayout.LayoutParams(dp(28), dp(28)));
        LinearLayout texts = new LinearLayout(activity);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(14), 0, dp(14), 0);
        TextView title = new TextView(activity);
        title.setText(T("gh_title", "GitHub"));
        title.setTextColor(color(R.color.home_text));
        title.setTextSize(16);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        final TextView sub = new TextView(activity);
        sub.setTextColor(color(R.color.home_text_secondary));
        sub.setTextSize(13);
        texts.addView(title);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView arrow = new TextView(activity);
        arrow.setText(Ui.isRtl(activity) ? "‹" : "›");
        arrow.setTextColor(color(R.color.home_text_secondary));
        arrow.setTextSize(24);
        row.addView(arrow);
        final Runnable refreshSub = () -> {
            com.star4droid.star2d.git.GitHubApi.User u = com.star4droid.star2d.git.GitHubSession.user(activity);
            boolean on = com.star4droid.star2d.git.GitHubSession.connected(activity);
            sub.setText(on ? T("gh_connected_as", "Connected as") + " @" + (u == null ? "" : u.login)
                    : T("gh_not_connected", "Not connected"));
            sub.setTextColor(on ? color(R.color.home_accent) : color(R.color.home_text_secondary));
        };
        refreshSub.run();
        row.setOnClickListener(v -> com.star4droid.star2d.git.ui.GitHubConnect.show(activity, refreshSub));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(18);
        parent.addView(row, parent.indexOfChild(before), lp);
        // the original card had its own top margin; keep spacing even
        ((LinearLayout.LayoutParams) before.getLayoutParams()).topMargin = dp(14);
    }

    private void bindSwitch(int id, String key) {
        SwitchCompat s = findViewById(id);
        int[][] states = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFBDBDBD}));
        s.setTrackTintList(new ColorStateList(states, new int[]{color(R.color.home_accent), 0xFF555555}));
        s.setChecked(prefs().getBoolean(key, true));
        s.setOnCheckedChangeListener((b, checked) -> prefs().edit().putBoolean(key, checked).apply());
    }

    private ArrayAdapter<String> spinnerAdapter(String[] items) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, R.layout.home_spinner_item, items);
        adapter.setDropDownViewResource(R.layout.home_spinner_item);
        return adapter;
    }

    private void askRestart() {
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(activity)
                .setTitle(T("ui_restart", "Restart required"))
                .setMessage(T("langNextTime", "The new language will be applied after restarting Star3D."))
                .setPositiveButton(T("ui_restart_now", "Restart now"), (d, w) -> restartApp())
                .setNegativeButton(T("cancel", "Later"), null)
                .show());
    }

    private void askLanguageOnFirstRun() {
        if (prefs().getBoolean("langSelected", false)) return;
        com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(activity)
                .setTitle("Language / اللغة")
                .setCancelable(false)
                .setItems(LANG_NAMES, (d, which) -> {
                    String code = LANG_CODES[which];
                    boolean changed = !code.equals(prefs().getString("lang", "en"));
                    // commit() (not apply): the process restarts right after
                    prefs().edit().putString("lang", code).putBoolean("langSelected", true).commit();
                    if (changed) restartApp();
                })
                .show());
    }

    private void restartApp() {
        Intent intent = new Intent(activity, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        activity.startActivity(intent);
        activity.finishAffinity();
        Runtime.getRuntime().exit(0);
    }

    // ------------------------------------------------------------- helpers

    private interface NameCallback { void onName(String name); }

    private void askProjectName(String title, String defaultName, NameCallback callback) {
        EditText input = new EditText(activity);
        input.setText(defaultName);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.selectAll();
        FrameLayout container = new FrameLayout(activity);
        int pad = dp(20);
        container.setPadding(pad, dp(8), pad, 0);
        container.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(T("home_name_rule", "Project name (A-Z, a-z, 0-9, _):"))
                .setView(container)
                .setPositiveButton(T("home_create", "Create"), null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim().replace(" ", "_");
            if (name.isEmpty()) {
                input.setError(T("emptyError", "Enter a name"));
                return;
            }
            for (char c : name.toCharArray()) {
                if (!EditorField.allowedChars.contains(String.valueOf(c))) {
                    input.setError(T("ui_bad_char", "Not allowed") + ": " + c);
                    return;
                }
            }
            if (new File(projectsDir, name).exists()) {
                input.setError(T("projectConflict", "A project with this name already exists"));
                return;
            }
            dialog.dismiss();
            callback.onName(name);
        }));
        dialog.show(); com.star4droid.star2d.ui.Ui.fitDialog(dialog);
    }

    private static void createDefaultPaths(File project) {
        for (String path : new String[]{"sounds", "anims", "images", "files", "icon"}) {
            File child = new File(project, path);
            if (!child.exists()) child.mkdirs();
        }
    }

    private static void copyAssetDir(AssetManager assets, String assetPath, File target) throws Exception {
        String[] children = assets.list(assetPath);
        if (children == null || children.length == 0) {
            // A file (asset folders are never empty in the APK).
            File parent = target.getParentFile();
            if (parent != null) parent.mkdirs();
            try (InputStream in = assets.open(assetPath); OutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[16 * 1024];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
            }
            return;
        }
        target.mkdirs();
        for (String child : children)
            copyAssetDir(assets, assetPath + "/" + child, new File(target, child));
    }

    private static boolean deleteRecursive(File file) {
        File[] children = file.listFiles();
        if (children != null)
            for (File child : children) deleteRecursive(child);
        return file.delete() || !file.exists();
    }

    private String readAssetText(String path) {
        try (InputStream in = activity.getAssets().open(path)) {
            byte[] data = new byte[in.available()];
            int read = in.read(data);
            return new String(data, 0, Math.max(read, 0), "UTF-8").trim();
        } catch (Exception e) {
            return "";
        }
    }

    private SharedPreferences prefs() {
        if (EngineSettings.get() == null) EngineSettings.init(activity);
        return EngineSettings.get();
    }

    private int color(int id) {
        // the theme color (Settings > Theme color) replaces the fixed blue of the layouts
        if (id == R.color.home_accent) return Ui.ACCENT;
        if (id == R.color.home_accent_dark) return Ui.ACCENT_DARK;
        return ContextCompat.getColor(activity, id);
    }

    /** The top bar: the engine icon in a rounded tile, the title, and the three buttons in one rounded capsule. */
    private void styleHeader() {
        try {
            android.widget.ImageView logo = findViewById(R.id.home_logo);
            logo.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(10)); }
            });
            logo.setClipToOutline(true);
            logo.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            LinearLayout header = (LinearLayout) logo.getParent();
            header.setBackgroundColor(color(R.color.home_bg));
            header.getLayoutParams().height = dp(64);
            ViewGroup.LayoutParams ll = logo.getLayoutParams();
            ll.width = dp(42);
            ll.height = dp(42);
            // a back button sits where the icon is; on the inner pages the icon and the name fade out and it fades in
            int li = header.indexOfChild(logo);
            header.removeView(logo);
            FrameLayout slot = new FrameLayout(activity);
            slot.addView(logo, new FrameLayout.LayoutParams(dp(42), dp(42), android.view.Gravity.CENTER));
            headerBack = new android.widget.ImageView(activity);
            headerBack.setImageResource(R.drawable.fl_arrow_back);
            headerBack.setColorFilter(0xFFFFFFFF);
            headerBack.setPadding(dp(9), dp(9), dp(9), dp(9));
            headerBack.setBackground(Ui.rounded(0xFF1E2430, dp(21), 0xFF2C3442, Math.max(1, dp(1))));
            headerBack.setContentDescription(T("back", "Back"));
            headerBack.setAlpha(0f);
            headerBack.setVisibility(GONE);
            headerBack.setOnClickListener(v -> selectTab(P_HOME));
            com.star4droid.star2d.ui.Motion.press(headerBack, 0.88f);
            slot.addView(headerBack, new FrameLayout.LayoutParams(dp(42), dp(42), android.view.Gravity.CENTER));
            header.addView(slot, li, new LinearLayout.LayoutParams(dp(42), dp(42)));
            View[] btns = {findViewById(R.id.home_blocks), findViewById(R.id.home_clone), findViewById(R.id.home_gear)};
            LinearLayout cap = new LinearLayout(activity);
            cap.setOrientation(LinearLayout.HORIZONTAL);
            cap.setGravity(android.view.Gravity.CENTER_VERTICAL);
            cap.setPadding(dp(4), 0, dp(4), 0);
            cap.setBackground(Ui.rounded(0xFF1E2430, dp(22), 0xFF2C3442, Math.max(1, dp(1))));
            int at = header.indexOfChild(btns[0]);
            for (int i = 0; i < btns.length; i++) {
                header.removeView(btns[i]);
                if (i > 0) {
                    View div = new View(activity);
                    div.setBackgroundColor(0xFF343C4B);
                    cap.addView(div, new LinearLayout.LayoutParams(Math.max(1, dp(1)), dp(20)));
                }
                cap.addView(btns[i], new LinearLayout.LayoutParams(dp(42), dp(42)));
                com.star4droid.star2d.ui.Motion.press(btns[i], 0.85f);
            }
            header.addView(cap, at, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
            // support points next to the buttons, always in sight
            View pts = com.star4droid.star2d.ui.NoAdsDialog.pill(activity, false);
            if (pts != null) {
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
                plp.rightMargin = dp(8);
                plp.gravity = android.view.Gravity.CENTER_VERTICAL;
                header.addView(pts, header.indexOfChild(cap), plp);
            }
        } catch (Throwable ignored) {
        }
    }

    private android.widget.ImageView headerBack;

    /** Inner page: the engine icon and name fade out and the back button fades in at their place (and back). */
    private void headerForPage(int index) {
        if (headerBack == null) return;
        boolean inner = index != P_HOME;
        View logo = findViewById(R.id.home_logo), title = findViewById(R.id.home_title);
        long d = com.star4droid.star2d.ui.Motion.enabled(this) ? 220 : 0;
        if (inner) {
            headerBack.setVisibility(VISIBLE);
            headerBack.animate().alpha(1f).setDuration(d).start();
            logo.animate().alpha(0f).setDuration(d).withEndAction(() -> { if (current != P_HOME) logo.setVisibility(INVISIBLE); }).start();
            title.animate().alpha(0f).setDuration(d).start();
        } else {
            logo.setVisibility(VISIBLE);
            logo.animate().alpha(1f).setDuration(d).start();
            title.animate().alpha(1f).setDuration(d).start();
            headerBack.animate().alpha(0f).setDuration(d).withEndAction(() -> { if (current == P_HOME) headerBack.setVisibility(GONE); }).start();
        }
    }

    /** A primary button of the layouts in the theme color, pressing in when touched. */
    private void themePrimary(View v) {
        if (v == null) return;
        v.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), Ui.accentGradient(activity, dp(10)), null));
        if (v instanceof TextView) ((TextView) v).setTextColor(Ui.ON_ACCENT);
        com.star4droid.star2d.ui.Motion.press(v, 0.95f);
    }

    /** The small tag of a template card in the theme color. */
    private void themeTag(TextView t) {
        if (t == null) return;
        t.setTextColor(Ui.ACCENT_TEXT);
        t.setBackground(Ui.rounded(Ui.ACCENT_SOFT, dp(8), Ui.ACCENT, Math.max(1, dp(1))));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    public void toast(String message) {
        com.star4droid.star2d.ui.Snack.show(message);
    }

    /** Spinner listener that ignores the initial callback fired by setSelection. */
    private static class SimpleSelection implements AdapterView.OnItemSelectedListener {
        interface OnPick { void pick(int position); }
        private final OnPick onPick;
        private boolean first = true;
        SimpleSelection(OnPick onPick) { this.onPick = onPick; }
        @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            if (first) { first = false; return; }
            onPick.pick(position);
        }
        @Override public void onNothingSelected(AdapterView<?> parent) {}
    }
}
