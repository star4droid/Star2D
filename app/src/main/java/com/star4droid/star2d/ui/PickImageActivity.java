package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Picks one picture from the phone (the system picker) from anywhere, even from a dialog: a see-through screen opens the picker,
 * copies the chosen picture to the cache and gives the file to the callback.
 */
public class PickImageActivity extends Activity {
    public interface Done { void on(File file); }

    private static Done pending;
    private static final int REQ = 7411;

    public static void pick(Context c, Done done) {
        pending = done;
        Intent i = new Intent(c, PickImageActivity.class);
        if (!(c instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) return; // back from the picker after a recreate: the result comes to onActivityResult
        Intent g = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(g, REQ);
        } catch (Exception e) {
            Ui.toast(this, e.getMessage());
            pending = null;
            finish();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        Done d = pending;
        pending = null;
        File out = null;
        if (req == REQ && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                String mime = getContentResolver().getType(data.getData());
                String ext = mime != null && mime.contains("jpeg") ? ".jpg" : ".png";
                out = new File(getCacheDir(), "picked_image" + ext);
                try (InputStream in = getContentResolver().openInputStream(data.getData()); OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[64 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                }
            } catch (Exception e) {
                out = null;
                Ui.toast(this, e.getMessage());
            }
        }
        finish();
        overridePendingTransition(0, 0);
        if (d != null && out != null) d.on(out);
    }
}
