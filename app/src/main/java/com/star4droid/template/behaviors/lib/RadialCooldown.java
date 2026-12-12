package com.star4droid.template.behaviors.lib;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.behaviors.BehaviorInfo;
import com.star4droid.template.behaviors.Block;
import com.star4droid.template.behaviors.Header;
import com.star4droid.template.behaviors.Param;

@BehaviorInfo(name = "Radial Cooldown", icon = "timer-sand", category = "UI effects", targets = BehaviorInfo.Target.BOTH,
		events = {"onCooldownEnd()"},
		desc = "Covers the element with a clock-like wipe that shrinks as time passes: skill and build buttons that recharge, production in progress, a round countdown. Start it with a block (or at start); it raises an event when it ends.")
public class RadialCooldown extends Behavior {
	@Header("Cooldown")
	@Param(desc = "Length of the cooldown.", unit = "s", min = 0.05, max = 100000, step = 0.1)
	public float seconds = 3;
	@Param(desc = "Starts a cooldown when the game starts.")
	public boolean startAtStart = false;
	@Param(desc = "Taps on the element do nothing while it recharges.")
	public boolean blockTouchWhileRunning = true;

	@Header("Look")
	@Param(desc = "Color of the cover (#RRGGBBAA).")
	public String color = "#000000AA";
	@Param(desc = "Angle where the wipe starts (0 = up).", unit = "deg", min = -360, max = 360)
	public float startAngle = 0;
	@Param(desc = "The cover shrinks clockwise.")
	public boolean clockwise = true;

	private static Texture white;
	private float fraction; // part still covered, 1..0
	private float left;
	private boolean running;
	private Overlay overlay;
	private Touchable savedTouch;
	private final Color col = new Color();

	private final class Overlay extends Actor {
		private final float[] v = new float[20];
		private final Vector2 p = new Vector2();

		@Override
		public void draw(Batch batch, float parentAlpha) {
			Actor a = actor();
			if (a == null || fraction <= 0.001f || !a.isVisible()) return;
			if (white == null) {
				Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
				pm.setColor(Color.WHITE);
				pm.fill();
				white = new Texture(pm);
				pm.dispose();
			}
			// the element's rectangle in the coordinates this overlay is drawn in (the same stage)
			p.set(0, 0);
			a.localToStageCoordinates(p);
			float x0 = p.x, y0 = p.y;
			p.set(a.getWidth(), a.getHeight());
			a.localToStageCoordinates(p);
			float hw = Math.abs(p.x - x0) * 0.5f, hh = Math.abs(p.y - y0) * 0.5f, cx = (x0 + p.x) * 0.5f, cy = (y0 + p.y) * 0.5f;
			if (hw < 0.5f || hh < 0.5f) return;
			float c = Color.toFloatBits(col.r, col.g, col.b, col.a * parentAlpha);
			int n = Math.max(2, (int) (64 * fraction) + 1);
			float sweep = 360f * fraction * (clockwise ? -1 : 1);
			// the cover is what is LEFT: it ends at the start angle, so the free part grows from there
			float a0 = 90 + (clockwise ? -1 : 1) * startAngle - sweep;
			float px = 0, py = 0;
			for (int i = 0; i <= n; i++) {
				float ang = a0 + sweep * i / n, cs = MathUtils.cosDeg(ang), sn = MathUtils.sinDeg(ang);
				// the point where the ray leaves the rectangle: a square wipe, not a round one
				float t = Math.min(hw / Math.max(1e-4f, Math.abs(cs)), hh / Math.max(1e-4f, Math.abs(sn)));
				float qx = cx + cs * t, qy = cy + sn * t;
				if (i > 0) {
					set(0, cx, cy, c);
					set(1, px, py, c);
					set(2, qx, qy, c);
					set(3, qx, qy, c);
					batch.draw(white, v, 0, 20);
				}
				px = qx;
				py = qy;
			}
		}

		private void set(int i, float x, float y, float c) {
			int o = i * 5;
			v[o] = x;
			v[o + 1] = y;
			v[o + 2] = c;
			v[o + 3] = 0.5f;
			v[o + 4] = 0.5f;
		}
	}

	private void ensureOverlay() {
		Actor a = actor();
		if (a == null || a.getStage() == null) return;
		if (overlay == null) {
			overlay = new Overlay();
			overlay.setTouchable(Touchable.disabled);
		}
		if (overlay.getStage() != a.getStage()) a.getStage().addActor(overlay);
		overlay.toFront(); // above everything of its stage
	}

	private void finish(boolean fire) {
		running = false;
		fraction = 0;
		Actor a = actor();
		if (a != null && savedTouch != null) a.setTouchable(savedTouch);
		savedTouch = null;
		if (fire) fire("onCooldownEnd");
	}

	public void onStart() {
		if (startAtStart) startCooldown(seconds);
	}

	public void onUpdate(float dt) {
		try {
			col.set(Color.valueOf(color == null || color.isEmpty() ? "#000000AA" : color));
		} catch (Throwable t) {
			col.set(0, 0, 0, 0.66f);
		}
		if (fraction > 0) ensureOverlay();
		if (!running) return;
		left -= dt;
		fraction = Math.max(0, left / Math.max(0.01f, seconds));
		if (left <= 0) finish(true);
	}

	public void onDisable() {
		finish(false);
		if (overlay != null) overlay.remove();
	}

	public void onDestroy() {
		if (overlay != null) overlay.remove();
		overlay = null;
	}

	@Block(label = "start cooldown", desc = "Covers the element and uncovers it over this many seconds, then raises On cooldown end.", labelAr = "ابدأ فترة الانتظار", descAr = "يغطي العنصر ثم يكشفه خلال هذا العدد من الثواني، ثم يطلق حدث انتهاء الانتظار.", category = "Radial cooldown", args = {"seconds"})
	public void startCooldown(float secs) {
		seconds = Math.max(0.05f, secs);
		left = seconds;
		fraction = 1;
		Actor a = actor();
		if (!running && a != null && blockTouchWhileRunning) {
			savedTouch = a.getTouchable();
			a.setTouchable(Touchable.disabled);
		}
		running = true;
		ensureOverlay();
	}

	@Block(label = "stop cooldown", desc = "Uncovers the element at once (no event).", labelAr = "أوقف فترة الانتظار", descAr = "يكشف العنصر فوراً (بلا حدث).", category = "Radial cooldown")
	public void stopCooldown() {
		finish(false);
	}

	@Block(label = "set covered part", desc = "Shows a fixed cover from 0 (none) to 1 (all), without a timer: a round progress you drive yourself.", labelAr = "اضبط الجزء المغطى", descAr = "يعرض غطاء ثابتاً من 0 (لا شيء) إلى 1 (الكل) بلا مؤقت: تقدم دائري تتحكم به بنفسك.", category = "Radial cooldown", args = {"part"})
	public void setCovered(float part) {
		if (running) finish(false);
		fraction = MathUtils.clamp(part, 0, 1);
		if (fraction > 0) ensureOverlay();
	}

	@Block(label = "is cooling down", desc = "True while the cooldown runs.", labelAr = "في فترة انتظار", descAr = "صحيح ما دامت فترة الانتظار جارية.", category = "Radial cooldown")
	public boolean isCoolingDown() {
		return running;
	}

	@Block(label = "cooldown time left", desc = "Seconds until the cooldown ends (0 when idle).", labelAr = "الوقت المتبقي للانتظار", descAr = "الثواني حتى نهاية فترة الانتظار (0 عند السكون).", category = "Radial cooldown")
	public float getTimeLeft() {
		return running ? Math.max(0, left) : 0;
	}
}
