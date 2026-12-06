package com.star4droid.template;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;

/**
 * The loading screen of an exported game, drawn in code (no layout, so the prebuilt template's resources stay the same):
 * the game icon breathing in a turning ring of light, the game's name, a moving progress bar and "Made with Star3D".
 */
public class LoadingArt extends View {
	private static final int ACCENT = 0xFF3D8BFF, ACCENT_2 = 0xFFB15CFF;
	private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF r = new RectF();
	private final float dp;
	private final long start = System.currentTimeMillis();
	private Bitmap icon;
	private String name = "", made = "Made with Star3D";
	private String error;

	public LoadingArt(Context c) {
		super(c);
		dp = c.getResources().getDisplayMetrics().density;
		try {
			icon = BitmapFactory.decodeResource(c.getResources(), c.getApplicationInfo().icon);
		} catch (Throwable ignored) {
		}
		try {
			CharSequence l = c.getApplicationInfo().loadLabel(c.getPackageManager());
			if (l != null) name = l.toString();
		} catch (Throwable ignored) {
		}
		text.setTextAlign(Paint.Align.CENTER);
	}

	public void setError(String e) {
		error = e;
		invalidate();
	}

	@Override
	protected void onDraw(Canvas c) {
		int w = getWidth(), h = getHeight();
		float t = (System.currentTimeMillis() - start) / 1000f;
		float in = Math.min(1f, t / 0.5f); // fade in
		in = 1f - (1f - in) * (1f - in);

		// background: deep dark with a soft glow behind the icon
		c.drawColor(0xFF0D0F13);
		float cx = w / 2f, cy = h / 2f - 18 * dp;
		p.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.6f, new int[]{0x403D8BFF, 0x00000000}, null, Shader.TileMode.CLAMP));
		p.setAlpha((int) (255 * in));
		c.drawRect(0, 0, w, h, p);
		p.setShader(null);

		if (error != null) {
			text.setColor(0xFFFF8A80);
			text.setTextSize(13 * dp);
			text.setTypeface(Typeface.MONOSPACE);
			float y = 48 * dp;
			for (String line : error.split("\n")) {
				c.drawText(line.length() > 70 ? line.substring(0, 70) : line, cx, y, text);
				y += 17 * dp;
				if (y > h) break;
			}
			return;
		}

		float size = 84 * dp;
		float breathe = 1f + 0.035f * (float) Math.sin(t * 2.6);
		float half = size / 2f * breathe * (0.85f + 0.15f * in);

		// ring of light turning around the icon
		float ring = half + 14 * dp;
		p.setStyle(Paint.Style.STROKE);
		p.setStrokeWidth(3.2f * dp);
		p.setStrokeCap(Paint.Cap.ROUND);
		SweepGradient sg = new SweepGradient(cx, cy, new int[]{0x003D8BFF, ACCENT, ACCENT_2, 0x00B15CFF}, new float[]{0f, 0.45f, 0.8f, 1f});
		Matrix m = new Matrix();
		m.setRotate(t * 220f, cx, cy);
		sg.setLocalMatrix(m);
		p.setShader(sg);
		p.setAlpha((int) (255 * in));
		r.set(cx - ring, cy - ring, cx + ring, cy + ring);
		c.drawArc(r, t * 220f, 300f, false, p);
		p.setShader(null);
		p.setStyle(Paint.Style.FILL);

		// the icon, rounded
		r.set(cx - half, cy - half, cx + half, cy + half);
		if (icon != null) {
			BitmapShader bs = new BitmapShader(icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
			Matrix im = new Matrix();
			im.setRectToRect(new RectF(0, 0, icon.getWidth(), icon.getHeight()), r, Matrix.ScaleToFit.FILL);
			bs.setLocalMatrix(im);
			p.setShader(bs);
		} else p.setColor(0xFF262B33);
		p.setAlpha((int) (255 * in));
		c.drawRoundRect(r, half * 0.42f, half * 0.42f, p);
		p.setShader(null);

		// game name
		float ty = cy + ring + 40 * dp;
		text.setTypeface(Typeface.DEFAULT_BOLD);
		text.setTextSize(19 * dp);
		text.setColor(Color.argb((int) (255 * in), 242, 244, 247));
		c.drawText(name, cx, ty, text);

		// progress bar: a light moving along a rounded track
		float bw = Math.min(w * 0.46f, 220 * dp), bh = 4 * dp, by = ty + 22 * dp;
		r.set(cx - bw / 2, by, cx + bw / 2, by + bh);
		p.setColor(0x26FFFFFF);
		p.setAlpha((int) (0x26 * in));
		c.drawRoundRect(r, bh, bh, p);
		float seg = bw * 0.34f;
		float phase = (t * 0.75f) % 1f;
		phase = phase < 0.5f ? 2 * phase * phase : 1 - (float) Math.pow(-2 * phase + 2, 2) / 2; // ease in-out
		float sx = cx - bw / 2 - seg + (bw + seg) * phase;
		c.save();
		c.clipRect(r);
		p.setShader(new LinearGradient(sx, 0, sx + seg, 0, new int[]{0x003D8BFF, ACCENT, ACCENT_2}, null, Shader.TileMode.CLAMP));
		p.setAlpha((int) (255 * in));
		c.drawRoundRect(new RectF(sx, by, sx + seg, by + bh), bh, bh, p);
		p.setShader(null);
		c.restore();

		// credit
		text.setTypeface(Typeface.DEFAULT);
		text.setTextSize(11.5f * dp);
		text.setColor(Color.argb((int) (150 * in), 200, 206, 214));
		c.drawText(made, cx, h - 28 * dp, text);

		postInvalidateOnAnimation();
	}
}
