package com.star4droid.star2d.Helpers;

import android.graphics.Bitmap;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.ScreenUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

/**
 * The picture of a project on its card in the projects list: the editor's canvas, saved when the project is closed.
 * Cropped to 16:9 from the middle and made small (480 x 270 JPEG, about 30 KB).
 */
public final class ProjectPreview {
	private ProjectPreview() {}

	public static final String FILE = ".s3d_preview.jpg";
	private static final int W = 480, H = 270;

	public static File file(File project) {
		return new File(project, FILE);
	}

	/** GL thread, right after a frame of the editor was drawn. Never throws. */
	public static void capture(String projectPath) {
		Pixmap pm = null;
		try {
			int bw = Gdx.graphics.getBackBufferWidth(), bh = Gdx.graphics.getBackBufferHeight();
			if (bw <= 0 || bh <= 0) return;
			// the 16:9 window in the middle of the canvas
			int cw = bw, ch = Math.round(bw * 9f / 16f);
			if (ch > bh) { ch = bh; cw = Math.round(bh * 16f / 9f); }
			int cx = (bw - cw) / 2, cy = (bh - ch) / 2;
			pm = ScreenUtils.getFrameBufferPixmap(cx, cy, cw, ch);
			ByteBuffer buf = pm.getPixels();
			int[] px = new int[W * H];
			for (int y = 0; y < H; y++) {
				int sy = (ch - 1) - (int) ((y + 0.5f) * ch / H); // GL rows are bottom-up
				for (int x = 0; x < W; x++) {
					int sx = (int) ((x + 0.5f) * cw / W);
					int i = (sy * cw + sx) * 4;
					px[y * W + x] = 0xFF000000 | ((buf.get(i) & 255) << 16) | ((buf.get(i + 1) & 255) << 8) | (buf.get(i + 2) & 255);
				}
			}
			Bitmap b = Bitmap.createBitmap(px, W, H, Bitmap.Config.ARGB_8888);
			File out = new File(projectPath, FILE);
			File tmp = new File(projectPath, FILE + ".tmp");
			try (FileOutputStream fo = new FileOutputStream(tmp)) {
				b.compress(Bitmap.CompressFormat.JPEG, 82, fo);
			}
			b.recycle();
			if (!tmp.renameTo(out)) { out.delete(); tmp.renameTo(out); }
		} catch (Throwable ignored) {
		} finally {
			if (pm != null) pm.dispose();
		}
	}
}
