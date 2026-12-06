package com.star4droid.star2d.Views;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.Random;

/**
 * A living picture card of the home screen: the background picture, its main objects as separate pictures that
 * float, swing, drift or pulse, and small particles (sparkles, hearts, chat bubbles) moving over it. Objects keep
 * their place in the picture (fractions of the card) and their shape. It animates only while it is on screen and
 * stands still when the system animations are off.
 */
public class CardScene extends View {
	public static final int FLOAT = 0, SWING = 1, DRIFT = 2, PULSE = 3, BOB_TILT = 4;
	public static final int SPARKLES = 0, HEARTS = 1, BUBBLES = 2;

	private static final class Spr {
		Bitmap bmp;
		float cx, cy, fw; // center and width as parts of the card
		int anim;
		float amp, speed, phase, scale;
	}

	private static final class Part {
		float x, y, s, ph, sp;
		int kind, color;
	}

	private final Bitmap base;
	private final ArrayList<Spr> sprites = new ArrayList<>();
	private final ArrayList<Part> parts = new ArrayList<>();
	private final Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
	private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Matrix m = new Matrix();
	private final RectF dst = new RectF();
	private final Rect vis = new Rect();
	private final Path path = new Path();
	private final long start = System.currentTimeMillis();
	private final boolean animate;

	public CardScene(Context c, int baseRes) {
		super(c);
		base = decode(c, baseRes);
		animate = com.star4droid.star2d.ui.Motion.enabled(this);
	}

	private static Bitmap decode(Context c, int res) {
		BitmapFactory.Options o = new BitmapFactory.Options();
		o.inScaled = false;
		return BitmapFactory.decodeResource(c.getResources(), res, o);
	}

	/** An object of the picture: its rect as parts of the card (left, top, right, bottom of the original picture). */
	public CardScene sprite(int res, float l, float t, float r, float b, int anim, float amp, float speed, float phase) {
		return sprite(res, l, t, r, b, anim, amp, speed, phase, 1f);
	}

	public CardScene sprite(int res, float l, float t, float r, float b, int anim, float amp, float speed, float phase, float scale) {
		Spr s = new Spr();
		s.bmp = decode(getContext(), res);
		s.cx = (l + r) / 2f;
		s.cy = (t + b) / 2f;
		s.fw = r - l;
		s.anim = anim;
		s.amp = amp;
		s.speed = speed;
		s.phase = phase;
		s.scale = scale;
		sprites.add(s);
		return this;
	}

	/** n particles of a kind in the area (parts of the card), in this color. */
	public CardScene particles(int kind, int n, float l, float t, float r, float b, int color, long seed) {
		Random rnd = new Random(seed);
		for (int i = 0; i < n; i++) {
			Part q = new Part();
			q.kind = kind;
			q.x = l + rnd.nextFloat() * (r - l);
			q.y = t + rnd.nextFloat() * (b - t);
			q.s = 0.6f + rnd.nextFloat() * 0.6f;
			q.ph = rnd.nextFloat() * 6.28f;
			q.sp = 0.6f + rnd.nextFloat() * 0.8f;
			q.color = color;
			parts.add(q);
		}
		return this;
	}

	@Override
	protected void onDraw(Canvas c) {
		int w = getWidth(), h = getHeight();
		if (w <= 0 || h <= 0 || base == null) return;
		float t = animate ? (System.currentTimeMillis() - start) / 1000f : 0f;
		dst.set(0, 0, w, h);
		c.drawBitmap(base, null, dst, bp);

		for (Spr s : sprites) {
			if (s.bmp == null) continue;
			float sw = s.fw * w * s.scale, sh = sw * s.bmp.getHeight() / (float) s.bmp.getWidth();
			float cx = s.cx * w, cy = s.cy * h;
			float wave = (float) Math.sin(t * s.speed + s.phase);
			m.reset();
			m.setScale(sw / s.bmp.getWidth(), sh / s.bmp.getHeight());
			m.postTranslate(cx - sw / 2f, cy - sh / 2f);
			switch (s.anim) {
				case FLOAT: m.postTranslate(0, wave * s.amp * h); break;
				case DRIFT: m.postTranslate(wave * s.amp * w, 0); break;
				case SWING: m.postRotate(wave * s.amp, cx, cy - sh / 2f); break; // around its top (a bell)
				case PULSE: {
					float k = 1f + wave * s.amp;
					m.postScale(k, k, cx, cy);
					m.postTranslate(0, (float) Math.sin(t * s.speed * 0.5f + s.phase) * 0.015f * h);
					break;
				}
				case BOB_TILT:
					m.postRotate(wave * s.amp * 120f, cx, cy);
					m.postTranslate(0, (float) Math.cos(t * s.speed + s.phase) * s.amp * h);
					break;
			}
			c.drawBitmap(s.bmp, m, bp);
		}

		float unit = h * 0.07f;
		for (Part q : parts) {
			float wave = (float) Math.sin(t * q.sp + q.ph);
			switch (q.kind) {
				case SPARKLES: {
					float x = q.x * w, y = q.y * h + wave * h * 0.03f;
					float a = animate ? 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * q.sp * 2.2f + q.ph)) : 0.8f;
					star(c, x, y, unit * q.s * (0.75f + 0.25f * a), q.color, a);
					break;
				}
				case HEARTS: {
					// rise and fade, then start again at the bottom
					float life = animate ? ((t * 0.18f * q.sp + q.ph / 6.28f) % 1f) : 0.5f;
					float x = q.x * w + (float) Math.sin(t * 1.3f + q.ph) * w * 0.012f;
					float y = h * (0.95f - life * 0.8f);
					float a = life < 0.2f ? life / 0.2f : (1f - life) / 0.8f;
					heart(c, x, y, unit * 1.3f * q.s, q.color, a);
					break;
				}
				case BUBBLES: {
					float x = q.x * w + wave * w * 0.01f, y = q.y * h + (float) Math.cos(t * q.sp + q.ph) * h * 0.04f;
					bubble(c, x, y, unit * 2.2f * q.s, q.color, t, q.ph);
					break;
				}
			}
		}

		// keep moving while any of it can be seen (a card scrolled away stops; scrolling back draws it again)
		if (animate && getLocalVisibleRect(vis)) postInvalidateDelayed(33);
	}

	private void star(Canvas c, float x, float y, float s, int color, float a) {
		path.reset();
		path.moveTo(x, y - s);
		path.quadTo(x, y, x + s, y);
		path.quadTo(x, y, x, y + s);
		path.quadTo(x, y, x - s, y);
		path.quadTo(x, y, x, y - s);
		p.setColor(color);
		p.setAlpha((int) (255 * Math.max(0, Math.min(1, a)) * (Color.alpha(color) / 255f)));
		c.drawPath(path, p);
	}

	private void heart(Canvas c, float x, float y, float s, int color, float a) {
		path.reset();
		path.moveTo(x, y + s * 0.35f);
		path.cubicTo(x - s * 0.9f, y - s * 0.25f, x - s * 0.4f, y - s * 0.85f, x, y - s * 0.35f);
		path.cubicTo(x + s * 0.4f, y - s * 0.85f, x + s * 0.9f, y - s * 0.25f, x, y + s * 0.35f);
		p.setColor(color);
		p.setAlpha((int) (255 * Math.max(0, Math.min(1, a)) * (Color.alpha(color) / 255f)));
		c.drawPath(path, p);
	}

	/** A small chat bubble with three dots that light up one after the other. */
	private void bubble(Canvas c, float x, float y, float s, int color, float t, float ph) {
		RectF r = new RectF(x - s / 2f, y - s * 0.32f, x + s / 2f, y + s * 0.32f);
		p.setColor(0x33000000);
		c.drawRoundRect(new RectF(r.left, r.top + s * 0.06f, r.right, r.bottom + s * 0.06f), s * 0.3f, s * 0.3f, p);
		p.setColor(color);
		c.drawRoundRect(r, s * 0.3f, s * 0.3f, p);
		path.reset();
		path.moveTo(x - s * 0.25f, r.bottom - 1);
		path.lineTo(x - s * 0.34f, r.bottom + s * 0.2f);
		path.lineTo(x - s * 0.06f, r.bottom - 1);
		path.close();
		c.drawPath(path, p);
		for (int i = 0; i < 3; i++) {
			float on = animate ? 0.5f + 0.5f * (float) Math.sin(t * 4f - i * 0.9f + ph) : 0.8f;
			p.setColor(Color.argb((int) (120 + 135 * on), 236, 72, 153));
			c.drawCircle(x + (i - 1) * s * 0.22f, y, s * 0.07f, p);
		}
	}
}
