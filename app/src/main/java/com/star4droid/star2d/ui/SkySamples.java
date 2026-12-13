package com.star4droid.star2d.ui;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/**
 * Ready sky pictures that come with the engine (assets/skies, real panoramas, free to use): shown as a grid of
 * pictures; the chosen one is copied into the project (images/skies) and its path given back.
 */
public final class SkySamples {
    private SkySamples() {}

    public interface OnPick { void picked(File file, String rel); }

    /** Names of the samples (without .jpg), in order. */
    public static ArrayList<String> list(Activity a) {
        ArrayList<String> out = new ArrayList<>();
        try {
            String[] all = a.getAssets().list("skies");
            if (all != null) {
                java.util.Arrays.sort(all);
                for (String n : all) if (n.endsWith(".jpg")) out.add(n.substring(0, n.length() - 4));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** Copies a sample into the project's images folder (kept when it is already there); returns the path to use, or null. */
    public static String copy(android.content.Context c, String name, String imagesPath) {
        File dir = new File(imagesPath, "skies");
        File f = new File(dir, name + ".jpg");
        if (!f.isFile()) {
            dir.mkdirs();
            try (InputStream in = c.getAssets().open("skies/" + name + ".jpg"); OutputStream out = new FileOutputStream(f)) {
                byte[] buf = new byte[32768];
                int r;
                while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            } catch (Exception e) {
                f.delete();
                return null;
            }
        }
        return "/skies/" + name + ".jpg";
    }

    /** Readable title of a sample: "05_pink_sunset" gives "Pink sunset". */
    public static String title(String name) {
        String s = name.replaceFirst("^\\d+_", "").replace('_', ' ');
        String key = "sky_" + name.replaceFirst("^\\d+_", "");
        return Tr.t(key, s.isEmpty() ? name : Character.toUpperCase(s.charAt(0)) + s.substring(1));
    }

    public static void show(Activity a, String imagesPath, OnPick onPick) {
        ArrayList<String> names = list(a);
        GridLayout grid = new GridLayout(a);
        grid.setColumnCount(2);
        grid.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        int w = (int) (Math.min(a.getResources().getDisplayMetrics().widthPixels * 0.92f, Ui.dp(a, 560)) - Ui.dp(a, 44)) / 2;
        final AlertDialog[] dlg = new AlertDialog[1];
        for (String n : names) {
            LinearLayout cell = Ui.column(a);
            cell.setPadding(Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 4), Ui.dp(a, 6));
            cell.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 10)));
            FrameLayout pic = new FrameLayout(a);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setContentDescription(title(n));
            try (InputStream in = a.getAssets().open("skies/thumbs/" + n + ".jpg")) {
                Bitmap b = BitmapFactory.decodeStream(in);
                if (b != null) iv.setImageBitmap(b);
            } catch (Exception ignored) {
            }
            pic.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            pic.setClipToOutline(true);
            pic.setBackground(Ui.rounded(0xFF000000, Ui.dp(a, 8)));
            cell.addView(pic, new LinearLayout.LayoutParams(w - Ui.dp(a, 8), (w - Ui.dp(a, 8)) / 2));
            TextView t = Ui.text(a, title(n), 12.5f, Ui.TEXT_2);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(a, 4), 0, 0);
            t.setSingleLine(true);
            cell.addView(t, Ui.matchWrap());
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = w;
            lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
            cell.setOnClickListener(v -> {
                String rel = copy(a, n, imagesPath);
                if (rel == null) {
                    Ui.toast(a, Tr.t("sky_copy_fail", "The picture could not be copied into the project."));
                    return;
                }
                if (dlg[0] != null) dlg[0].dismiss();
                onPick.picked(new File(imagesPath, rel.substring(1)), rel);
            });
            grid.addView(cell, lp);
        }
        LinearLayout col = Ui.column(a);
        TextView note = Ui.text(a, Tr.t("sky_samples_note", "Real sky panoramas, free to use in your games. The one you choose is copied into the project (images/skies)."), 12, Ui.TEXT_3);
        note.setPadding(Ui.dp(a, 14), Ui.dp(a, 2), Ui.dp(a, 14), Ui.dp(a, 4));
        col.addView(note);
        col.addView(grid);
        ScrollView sv = new ScrollView(a);
        sv.addView(col);
        dlg[0] = Dialogs.custom(a, Tr.t("sky_samples", "Sky samples"), sv, null, null);
    }

    /** Two ways to choose a sky picture: from the project's images, or from the samples. */
    public static void choose(Activity a, String title, String imagesPath, OnPick onPick) {
        Dialogs.choose(a, title, new String[]{Tr.t("sky_from_project", "Choose from the project"), Tr.t("sky_from_samples", "Choose from the samples")}, i -> {
            if (i == 0) FilePickerDialog.show(a, title, imagesPath, new String[]{"jpg", "png", "jpeg", "webp"}, true, (file, rel) -> onPick.picked(file, rel));
            else show(a, imagesPath, onPick);
        });
    }
}
