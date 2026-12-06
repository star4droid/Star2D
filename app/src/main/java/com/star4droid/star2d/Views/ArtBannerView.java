package com.star4droid.star2d.Views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.core.content.ContextCompat;

/**
 * A wide home card drawn in code in the style of the picture cards: a glossy gradient, sparkles, an illustration on
 * the left and a round badge with an icon on the right. The label pill is laid over it like on the other cards.
 * AI: three node boxes joined by glowing wires, with light running along them. LEARN: stacked lesson cards with a
 * play button. Sparkles twinkle while the card is on screen.
 */
public class ArtBannerView extends View {
	public static final int AI = 0, LEARN = 1;

	private final int kind;
	private final int c1, c2, badge;
	private final Drawable icon;
	private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF r = new RectF();
	private final Path path = new Path();
	private final long start = System.currentTimeMillis();
	private final boolean animate;

	public ArtBannerView(Context c, int kind, int iconRes) {
		super(c);
		this.kind = kind;
		if (kind == AI) { c1 = 0xFF8B5CF6; c2 = 0xFF2563EB; badge = 0xFF4C1D95; }
		else { c1 = 0xFFFB923C; c2 = 0xFFEC4899; badge = 0xFF9D174D; }
		icon = ContextCompat.getDrawable(c, iconRes).mutate();
		icon.setTint(Color.WHITE);
		animate = com.star4droid.star2d.ui.Motion.enabled(this);
	}

	/** The badge color: the label pill uses it too. */
	public int pillColor() { return badge; }

	@Override
	protected void onDraw(Canvas c) {
		float w = getWidth(), h = getHeight();
		if (w <= 0 || h <= 0) return;
		float t = (System.currentTimeMillis() - start) / 1000f;
		float rad = h * 0.22f;

		// body: diagonal gradient + glossy top + light rim
		r.set(0, 0, w, h);
		p.setShader(new LinearGradient(0, 0, w, h, c1, c2, Shader.TileMode.CLAMP));
		c.drawRoundRect(r, rad, rad, p);
		p.setShader(new LinearGradient(0, 0, 0, h * 0.55f, 0x38FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
		c.drawRoundRect(r, rad, rad, p);
		p.setShader(new RadialGradient(w * 0.3f, h * 0.55f, h * 1.1f, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
		c.drawRoundRect(r, rad, rad, p);
		p.setShader(null);
		p.setStyle(Paint.Style.STROKE);
		p.setStrokeWidth(Math.max(2f, h * 0.018f));
		p.setColor(0x55FFFFFF);
		r.inset(p.getStrokeWidth() / 2, p.getStrokeWidth() / 2);
		c.drawRoundRect(r, rad, rad, p);
		p.setStyle(Paint.Style.FILL);

		// sparkles
		float[][] st = {{0.06f, 0.2f, 0.07f}, {0.48f, 0.16f, 0.05f}, {0.58f, 0.72f, 0.06f}, {0.7f, 0.22f, 0.045f}, {0.36f, 0.86f, 0.04f}, {0.9f, 0.14f, 0.035f}};
		for (int i = 0; i < st.length; i++) {
			float tw = animate ? 0.55f + 0.45f * (float) Math.sin(t * 2.2 + i * 1.7) : 1f;
			star(c, w * st[i][0], h * st[i][1], h * st[i][2] * (0.8f + 0.2f * tw), (int) (200 * tw));
		}

		if (kind == AI) drawNodes(c, w, h, t);
		else drawLessons(c, w, h, t);

		// badge (top right, like the picture cards)
		float br = h * 0.2f, bx = w - h * 0.33f, by = h * 0.3f;
		p.setColor(0x33000000);
		c.drawCircle(bx, by + h * 0.02f, br, p);
		p.setColor(badge);
		c.drawCircle(bx, by, br, p);
		p.setColor(0x30FFFFFF);
		p.setStyle(Paint.Style.STROKE);
		p.setStrokeWidth(h * 0.012f);
		c.drawCircle(bx, by, br, p);
		p.setStyle(Paint.Style.FILL);
		int is = (int) (br * 1.05f);
		icon.setBounds((int) (bx - is / 2f), (int) (by - is / 2f), (int) (bx + is / 2f), (int) (by + is / 2f));
		icon.draw(c);

		if (animate) postInvalidateDelayed(33);
	}

	private void star(Canvas c, float x, float y, float s, int alpha) {
		path.reset();
		path.moveTo(x, y - s);
		path.quadTo(x, y, x + s, y);
		path.quadTo(x, y, x, y + s);
		path.quadTo(x, y, x - s, y);
		path.quadTo(x, y, x, y - s);
		p.setColor(Color.argb(Math.max(0, Math.min(255, alpha)), 255, 255, 255));
		c.drawPath(path, p);
	}

	/** Three node cards with ports, joined by wires; a dot of light runs along each wire. */
	private void drawNodes(Canvas c, float w, float h, float t) {
		float nw = h * 0.62f, nh = h * 0.42f;
		float[][] nodes = {{w * 0.06f, h * 0.18f}, {w * 0.06f + nw * 1.45f, h * 0.44f}, {w * 0.06f + nw * 2.9f, h * 0.14f}};
		int[] heads = {0xFF22D3EE, 0xFFF472B6, 0xFFFACC15};
		// wires first (behind the nodes)
		for (int i = 0; i < 2; i++) {
			float x0 = nodes[i][0] + nw, y0 = nodes[i][1] + nh * 0.62f;
			float x1 = nodes[i + 1][0], y1 = nodes[i + 1][1] + nh * 0.62f;
			path.reset();
			path.moveTo(x0, y0);
			float dx = (x1 - x0) * 0.5f;
			path.cubicTo(x0 + dx, y0, x1 - dx, y1, x1, y1);
			p.setStyle(Paint.Style.STROKE);
			p.setStrokeCap(Paint.Cap.ROUND);
			p.setStrokeWidth(h * 0.07f);
			p.setColor(0x40FFFFFF);
			c.drawPath(path, p);
			p.setStrokeWidth(h * 0.03f);
			p.setColor(0xE6FFFFFF);
			c.drawPath(path, p);
			p.setStyle(Paint.Style.FILL);
			if (animate) {
				PathMeasure pm = new PathMeasure(path, false);
				float[] pos = new float[2];
				pm.getPosTan(pm.getLength() * ((t * 0.6f + i * 0.5f) % 1f), pos, null);
				p.setShader(new RadialGradient(pos[0], pos[1], h * 0.09f, new int[]{0xFFFFFFFF, heads[i + 1] & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
				c.drawCircle(pos[0], pos[1], h * 0.09f, p);
				p.setShader(null);
			}
		}
		for (int i = 0; i < 3; i++) {
			float x = nodes[i][0], y = nodes[i][1] + (animate ? (float) Math.sin(t * 1.6 + i) * h * 0.015f : 0);
			// shadow, body, colored head
			r.set(x, y + h * 0.03f, x + nw, y + nh + h * 0.03f);
			p.setColor(0x33000000);
			c.drawRoundRect(r, h * 0.07f, h * 0.07f, p);
			r.set(x, y, x + nw, y + nh);
			p.setColor(0xFFF8FAFC);
			c.drawRoundRect(r, h * 0.07f, h * 0.07f, p);
			c.save();
			c.clipRect(x, y, x + nw, y + nh * 0.3f);
			p.setColor(heads[i]);
			c.drawRoundRect(r, h * 0.07f, h * 0.07f, p);
			c.restore();
			// little lines (the node's fields)
			p.setColor(0xFFCBD5E1);
			for (int k = 0; k < 2; k++) {
				float ly = y + nh * (0.5f + k * 0.22f);
				r.set(x + nw * 0.14f, ly - h * 0.014f, x + nw * (k == 0 ? 0.78f : 0.56f), ly + h * 0.014f);
				c.drawRoundRect(r, h * 0.014f, h * 0.014f, p);
			}
			// ports
			p.setColor(heads[i]);
			if (i > 0) c.drawCircle(x, y + nh * 0.62f, h * 0.035f, p);
			if (i < 2) c.drawCircle(x + nw, y + nh * 0.62f, h * 0.035f, p);
		}
	}

	/** Stacked lesson cards with a play button and a progress line. */
	private void drawLessons(Canvas c, float w, float h, float t) {
		float cw = h * 1.25f, ch = h * 0.62f, x = w * 0.08f, y = h * 0.2f;
		for (int i = 2; i >= 0; i--) {
			float ox = x + i * h * 0.16f, oy = y + i * h * 0.05f;
			float lift = (i == 0 && animate) ? (float) Math.sin(t * 1.8) * h * 0.02f : 0;
			r.set(ox, oy + h * 0.03f - lift, ox + cw, oy + ch + h * 0.03f - lift);
			p.setColor(0x30000000);
			c.drawRoundRect(r, h * 0.08f, h * 0.08f, p);
			r.set(ox, oy - lift, ox + cw, oy + ch - lift);
			p.setColor(i == 0 ? 0xFFFFFFFF : (i == 1 ? 0xFFFDE68A : 0xFFFBCFE8));
			c.drawRoundRect(r, h * 0.08f, h * 0.08f, p);
			if (i == 0) {
				float cx = ox + cw * 0.3f, cy = oy + ch * 0.45f - lift, pr = ch * 0.24f;
				p.setColor(c2);
				c.drawCircle(cx, cy, pr, p);
				path.reset();
				path.moveTo(cx - pr * 0.3f, cy - pr * 0.45f);
				path.lineTo(cx + pr * 0.5f, cy);
				path.lineTo(cx - pr * 0.3f, cy + pr * 0.45f);
				path.close();
				p.setColor(Color.WHITE);
				c.drawPath(path, p);
				p.setColor(0xFFE2E8F0);
				r.set(ox + cw * 0.55f, oy + ch * 0.3f - lift, ox + cw * 0.88f, oy + ch * 0.38f - lift);
				c.drawRoundRect(r, h, h, p);
				r.set(ox + cw * 0.55f, oy + ch * 0.48f - lift, ox + cw * 0.78f, oy + ch * 0.56f - lift);
				c.drawRoundRect(r, h, h, p);
				// progress
				float prog = animate ? 0.25f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 0.9)) : 0.6f;
				r.set(ox + cw * 0.1f, oy + ch * 0.78f - lift, ox + cw * 0.9f, oy + ch * 0.86f - lift);
				c.drawRoundRect(r, h, h, p);
				p.setColor(c1);
				r.right = r.left + (r.width()) * prog;
				c.drawRoundRect(r, h, h, p);
			}
		}
	}
}
