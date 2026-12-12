package com.star4droid.star2d.ui;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.star4droid.star2d.editor.three.Editor3D;

/**
 * The view gizmo of the 3D editor (top right of the canvas): the X / Y / Z axes as seen by the editor camera, turning
 * live with it. Tap an axis to turn the camera smoothly to look along it (tap the axis you already look along to see
 * the other side); drag on the gizmo to turn the view. Shown by default; its button beside Camera preview hides / shows it.
 */
public final class ViewGizmo extends View {
	private static final String PREFS = "star2d_editor3d", KEY = "viewGizmo";
	private static final int[] COLORS = {0xFFF0454F, 0xFF8CD620, 0xFF3D8EF5}; // X red, Y green, Z blue
	private static final String[] NAMES = {"X", "Y", "Z"};

	private final Activity a;
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final float r, len, slop;
	private boolean on, inScene;
	private float lastYaw = Float.NaN, lastPitch = Float.NaN;
	// the 6 axis ends: screen offset from the centre and depth (larger = farther from the camera)
	private final float[] ex = new float[6], ey = new float[6], ez = new float[6];
	private final Integer[] order = {0, 1, 2, 3, 4, 5};
	private boolean pressed, dragging;
	private float downX, downY, lastX, lastY;
	private int hot = -1;

	private final Runnable tick = new Runnable() {
		@Override public void run() {
			if (getVisibility() != VISIBLE || !isAttachedToWindow()) return;
			if (Editor3D.shownYaw != lastYaw || Editor3D.shownPitch != lastPitch) invalidate();
			postOnAnimation(this);
		}
	};

	public ViewGizmo(Activity a) {
		super(a);
		this.a = a;
		r = Ui.dp(a, 10);
		len = Ui.dp(a, 34);
		slop = ViewConfiguration.get(a).getScaledTouchSlop();
		line.setStyle(Paint.Style.STROKE);
		line.setStrokeCap(Paint.Cap.ROUND);
		line.setStrokeWidth(Ui.dp(a, 2.5f));
		text.setTypeface(Typeface.DEFAULT_BOLD);
		text.setTextAlign(Paint.Align.CENTER);
		text.setTextSize(Ui.dp(a, 11.5f));
		text.setColor(0xFF15171B);
		setContentDescription(Tr.t("vg_title", "View gizmo") + ": " + Tr.t("vg_hint", "tap an axis to look along it, drag to turn the view"));
		on = prefs().getBoolean(KEY, true);
		setVisibility(GONE);
	}

	private SharedPreferences prefs() {
		return a.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
	}

	/** Top right of the canvas area, whatever the language direction. */
	public void attach(FrameLayout middle) {
		if (getParent() == middle) return;
		if (getParent() != null) ((ViewGroup) getParent()).removeView(this);
		int s = Ui.dp(a, 104);
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(s, s, Gravity.TOP | Gravity.RIGHT);
		lp.setMargins(0, Ui.dp(a, 6), Ui.dp(a, 6), 0);
		middle.addView(this, lp);
		apply();
	}

	public boolean isOn() {
		return on;
	}

	public void toggle() {
		on = !on;
		prefs().edit().putBoolean(KEY, on).apply();
		apply();
	}

	/** Whether the scene being edited shows its 3D world (a 2D scene or the 2D layer hides the gizmo). */
	public void setInScene(boolean in3D) {
		inScene = in3D;
		apply();
	}

	private void apply() {
		boolean show = on && inScene;
		setVisibility(show ? VISIBLE : GONE);
		if (show) {
			bringToFront();
			removeCallbacks(tick);
			postOnAnimation(tick);
			invalidate();
		}
	}

	// ------------------------------------------------------------------ drawing

	private void project() {
		float yaw = Editor3D.shownYaw, pitch = Editor3D.shownPitch;
		lastYaw = yaw;
		lastPitch = pitch;
		double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
		// forward = from the camera to its target
		float fx = (float) (-Math.sin(y) * Math.cos(p)), fy = (float) Math.sin(p), fz = (float) (-Math.cos(y) * Math.cos(p));
		// right = forward x worldUp, up = right x forward
		float rx = -fz, ry = 0, rz = fx;
		float rl = (float) Math.sqrt(rx * rx + rz * rz);
		if (rl < 1e-4f) { rx = (float) Math.cos(y); rz = (float) -Math.sin(y); rl = 1; }
		rx /= rl; rz /= rl;
		float ux = ry * fz - rz * fy, uy = rz * fx - rx * fz, uz = rx * fy - ry * fx;
		for (int i = 0; i < 6; i++) {
			int axis = i % 3;
			float sgn = i < 3 ? 1 : -1;
			float ax = axis == 0 ? sgn : 0, ay = axis == 1 ? sgn : 0, az = axis == 2 ? sgn : 0;
			ex[i] = (ax * rx + ay * ry + az * rz) * len;
			ey[i] = -(ax * ux + ay * uy + az * uz) * len;
			ez[i] = ax * fx + ay * fy + az * fz;
		}
		java.util.Arrays.sort(order, (i, j) -> Float.compare(ez[j], ez[i])); // farthest first
	}

	@Override
	protected void onDraw(Canvas c) {
		project();
		float cx = getWidth() / 2f, cy = getHeight() / 2f;
		if (pressed) {
			fill.setColor(0x33FFFFFF);
			c.drawCircle(cx, cy, len + r + Ui.dp(a, 4), fill);
		}
		for (int i : order) {
			int col = COLORS[i % 3];
			boolean pos = i < 3;
			float x = cx + ex[i], y = cy + ey[i];
			if (pos) {
				line.setColor(col);
				c.drawLine(cx, cy, cx + ex[i] * (1f - r / len), cy + ey[i] * (1f - r / len), line);
			}
			// farther ends are a little darker, like depth
			float shade = ez[i] > 0.2f ? 0.78f : 1f;
			int cc = darken(col, shade);
			if (pos) {
				fill.setColor(cc);
				c.drawCircle(x, y, i == hot ? r * 1.15f : r, fill);
				c.drawText(NAMES[i], x, y - (text.descent() + text.ascent()) / 2f, text);
			} else {
				fill.setColor((cc & 0x00FFFFFF) | 0x66000000);
				c.drawCircle(x, y, r * 0.82f, fill);
				line.setColor(cc);
				float w = line.getStrokeWidth();
				line.setStrokeWidth(Ui.dp(a, 1.5f));
				c.drawCircle(x, y, r * 0.82f, line);
				line.setStrokeWidth(w);
			}
		}
	}

	private static int darken(int c, float k) {
		int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	// ------------------------------------------------------------------ touch

	/** The axis end under the finger, the nearest to the camera first; -1 = none. */
	private int hit(float x, float y) {
		float cx = getWidth() / 2f, cy = getHeight() / 2f;
		for (int k = order.length - 1; k >= 0; k--) {
			int i = order[k];
			float dx = x - (cx + ex[i]), dy = y - (cy + ey[i]);
			if (dx * dx + dy * dy <= r * r * 2.2f) return i;
		}
		return -1;
	}

	@Override
	public boolean onTouchEvent(MotionEvent e) {
		switch (e.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
				getParent().requestDisallowInterceptTouchEvent(true);
				pressed = true;
				dragging = false;
				downX = lastX = e.getX();
				downY = lastY = e.getY();
				hot = hit(downX, downY);
				invalidate();
				return true;
			case MotionEvent.ACTION_MOVE: {
				float x = e.getX(), y = e.getY();
				if (!dragging && Math.hypot(x - downX, y - downY) > slop) { dragging = true; hot = -1; }
				if (dragging) {
					final float dx = x - lastX, dy = y - lastY;
					Bridge.gl(() -> {
						Editor3D ed = Bridge.editor() == null ? null : Bridge.editor().get3D();
						if (ed != null) ed.orbitBy(dx, dy);
					});
				}
				lastX = x;
				lastY = y;
				return true;
			}
			case MotionEvent.ACTION_UP:
				if (!dragging) {
					int i = hit(e.getX(), e.getY());
					if (i >= 0) { lookAlong(i); performClick(); }
				}
				// fall through
			case MotionEvent.ACTION_CANCEL:
				pressed = false;
				dragging = false;
				hot = -1;
				invalidate();
				return true;
		}
		return super.onTouchEvent(e);
	}

	@Override
	public boolean performClick() {
		return super.performClick();
	}

	/** Turns the camera to the side of axis end {@code i} (0..2 = +X +Y +Z, 3..5 = -X -Y -Z), looking at the centre. */
	private void lookAlong(int i) {
		float yaw = Editor3D.shownYaw, pitch = Editor3D.shownPitch;
		float[] g = goal(i, yaw);
		// already looking from there: show the other side
		if (Math.abs(angle(g[0] - yaw)) < 3f && Math.abs(g[1] - pitch) < 3f) g = goal((i + 3) % 6, yaw);
		final float gy = g[0], gp = g[1];
		Bridge.gl(() -> {
			Editor3D ed = Bridge.editor() == null ? null : Bridge.editor().get3D();
			if (ed != null) ed.glideView(gy, gp);
		});
		String[] names = {"+X", "+Y", "+Z", "-X", "-Y", "-Z"};
		announceForAccessibility(names[i]);
	}

	private static float[] goal(int i, float yaw) {
		switch (i) {
			case 0: return new float[]{90, 0};
			case 3: return new float[]{-90, 0};
			case 2: return new float[]{0, 0};
			case 5: return new float[]{180, 0};
			case 1: return new float[]{yaw, -89}; // from above: keep the heading
			default: return new float[]{yaw, 89}; // from below
		}
	}

	private static float angle(float d) {
		return ((d % 360f) + 540f) % 360f - 180f;
	}
}
