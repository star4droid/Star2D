package com.star4droid.star2d.ui;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewParent;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;

/**
 * Android closes the app with "parameter must be a descendant of this view" when the text field that has the focus was
 * taken out of its window (a list row that was recycled, a panel that was rebuilt) and the window still points at it.
 * Before each drawing of every window (activities and dialogs) such a field gives the focus up.
 */
public final class FocusGuard implements ViewTreeObserver.OnPreDrawListener, ViewTreeObserver.OnWindowFocusChangeListener {
    private static final int TAG = com.star4droid.star2d.evo.R.id.focus_guard;
    private final View root;

    private FocusGuard(View root) {
        this.root = root;
    }

    public static void install(Application app) {
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {
                View decor = a.getWindow() == null ? null : a.getWindow().getDecorView();
                if (decor != null) decor.post(() -> watch(decor));
            }
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
    }

    /** Guards one window (its top view). Safe to call again for the same window. */
    public static void watch(View root) {
        try {
            if (root == null || root.getTag(TAG) != null || !root.isAttachedToWindow()) return;
            FocusGuard g = new FocusGuard(root);
            root.setTag(TAG, g);
            root.getViewTreeObserver().addOnPreDrawListener(g);
            root.getViewTreeObserver().addOnWindowFocusChangeListener(g);
        } catch (Throwable ignored) {}
    }

    /** The window lost the input focus: a dialog or a menu opened above it, guard that window too. */
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        if (!hasFocus) root.post(FocusGuard::watchAll);
    }

    private static void watchAll() {
        for (View v : windows()) watch(v);
    }

    @SuppressWarnings("unchecked")
    private static List<View> windows() {
        try {
            if (Build.VERSION.SDK_INT >= 29) return android.view.inspector.WindowInspector.getGlobalWindowViews();
            Class<?> k = Class.forName("android.view.WindowManagerGlobal");
            Object g = k.getMethod("getInstance").invoke(null);
            java.lang.reflect.Field f = k.getDeclaredField("mViews");
            f.setAccessible(true);
            return new ArrayList<>((List<View>) f.get(g));
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    @Override public boolean onPreDraw() {
        try {
            release(root);
        } catch (Throwable ignored) {}
        return true;
    }

    /** Takes the focus from a view that is no longer inside {@code root}. True when one was found. */
    static boolean release(View root) {
        View f = root.findFocus();
        if (f == null || inside(f, root)) return false;
        f.clearFocus();
        return true;
    }

    private static boolean inside(View v, View root) {
        if (v == root) return true;
        ViewParent p = v.getParent();
        while (p instanceof View) {
            if (p == root) return true;
            p = p.getParent();
        }
        return false;
    }
}
