package com.star4droid.template.behaviors.lib;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.behaviors.BehaviorInfo;
import com.star4droid.template.behaviors.Block;
import com.star4droid.template.behaviors.Exclusive;
import com.star4droid.template.behaviors.Header;
import com.star4droid.template.behaviors.Param;
import com.star4droid.template.d3.Camera3D;
import com.star4droid.template.d3.Object3D;
import com.star4droid.template.d3.World3D;

@BehaviorInfo(name = "Camera Pan Touch 3D", icon = "cursor-move", category = "Camera", targets = BehaviorInfo.Target.THREE_D, types = {"CAMERA3D"},
		events = {"onTap(float x, float y)", "onPanStart()", "onPanEnd()"},
		desc = "A free camera over the map: drag to move it over the ground, pinch to zoom, twist two fingers to turn, inside limits you set. For strategy games, city builders, board games and level maps. A short touch without dragging raises On tap with the screen position.")
@Exclusive("camera")
public class CameraPanTouch3D extends Behavior {
	@Header("View")
	@Param(desc = "View angle (negative = from above).", unit = "deg", min = -89, max = -5)
	public float pitch = -55;
	@Param(desc = "Distance at start (0 = the distance at start).", unit = "m", min = 0, max = 2000, step = 0.5)
	public float distance = 0;
	@Param(desc = "Closest zoom.", unit = "m", min = 0.5, max = 2000, step = 0.5)
	public float minDistance = 8;
	@Param(desc = "Farthest zoom.", unit = "m", min = 1, max = 5000, step = 0.5)
	public float maxDistance = 80;
	@Param(desc = "Height of the ground the camera slides over.", unit = "m", min = -10000, max = 10000, step = 0.5)
	public float groundY = 0;

	@Header("Touch")
	@Param(desc = "Fingers that move the camera: 1, or 2 to leave one finger free for the game (selection boxes, taps).", min = 1, max = 2, step = 1)
	public float panFingers = 1;
	@Param(desc = "Pinch to zoom.")
	public boolean pinchZoom = true;
	@Param(desc = "Twist two fingers to turn the view.")
	public boolean twistRotate = true;
	@Param(desc = "How fast the camera follows the finger (1 = the ground stays under it).", unit = "x", min = 0.1, max = 5, step = 0.1)
	public float panSpeed = 1;
	@Param(desc = "Smoothing of moves and zoom (0 = none).", min = 0, max = 30, step = 1)
	public float smooth = 14;

	@Header("Limits")
	@Param(desc = "Keeps the looked-at point inside the rectangle below.")
	public boolean useBounds = false;
	@Param(desc = "Left limit of the looked-at point (x).", unit = "m", min = -100000, max = 100000)
	public float minX = -50;
	@Param(desc = "Right limit of the looked-at point (x).", unit = "m", min = -100000, max = 100000)
	public float maxX = 50;
	@Param(desc = "Far limit of the looked-at point (z).", unit = "m", min = -100000, max = 100000)
	public float minZ = -50;
	@Param(desc = "Near limit of the looked-at point (z).", unit = "m", min = -100000, max = 100000)
	public float maxZ = 50;

	private final Vector3 pivot = new Vector3(), want = new Vector3();
	private float dist, wantDist, yaw, wantYaw;
	private boolean has, panning, moved;
	private int lastCount;
	private float lx, ly, lspan, lang, downX, downY, downT;

	@Block(label = "move camera to", desc = "Looks at a point of the ground (x, z in meters), kept inside the limits.", labelAr = "حرّك الكاميرا إلى", descAr = "ينظر إلى نقطة على الأرض (x و z بالأمتار) ضمن الحدود.", category = "Camera pan 3D", args = {"x", "z"})
	public void lookAt(float x, float z) {
		want.set(x, groundY, z);
		clampWant();
	}

	@Block(label = "move camera to element", desc = "Looks at where an element is.", labelAr = "حرّك الكاميرا إلى عنصر", descAr = "ينظر إلى مكان عنصر.", category = "Camera pan 3D", args = {"element"})
	public void lookAtItem(PlayerItem it) {
		if (it instanceof Object3D) lookAt(((Object3D) it).position.x, ((Object3D) it).position.z);
	}

	@Block(label = "set pan zoom", desc = "Camera distance (m), kept within the limits.", labelAr = "اضبط تكبير الكاميرا الحرة", descAr = "بعد الكاميرا (م) ضمن الحدود.", category = "Camera pan 3D", args = {"meters"})
	public void setZoom(float m) {
		wantDist = clamp(m, minDistance, maxDistance);
	}

	@Block(label = "set pan heading", desc = "Direction the camera looks from (degrees).", labelAr = "اضبط اتجاه الكاميرا الحرة", descAr = "الاتجاه الذي تنظر منه الكاميرا (بالدرجات).", category = "Camera pan 3D", args = {"degrees"})
	public void setHeading(float deg) {
		wantYaw = deg;
	}

	@Block(label = "pan zoom", desc = "Current distance (m).", labelAr = "تكبير الكاميرا الحرة", descAr = "المسافة الحالية (م).", category = "Camera pan 3D")
	public float getZoom() {
		return dist;
	}

	@Block(label = "looked-at x", desc = "x of the ground point in the middle of the view.", labelAr = "x النقطة المنظور إليها", descAr = "x لنقطة الأرض في وسط المشهد.", category = "Camera pan 3D")
	public float getLookX() {
		return pivot.x;
	}

	@Block(label = "looked-at z", desc = "z of the ground point in the middle of the view.", labelAr = "z النقطة المنظور إليها", descAr = "z لنقطة الأرض في وسط المشهد.", category = "Camera pan 3D")
	public float getLookZ() {
		return pivot.z;
	}

	@Block(label = "is panning", desc = "True while a finger moves the camera.", labelAr = "الكاميرا تُسحب", descAr = "صحيح ما دام إصبع يحرك الكاميرا.", category = "Camera pan 3D")
	public boolean isPanning() {
		return panning && moved;
	}

	private void clampWant() {
		if (!useBounds) return;
		want.x = clamp(want.x, Math.min(minX, maxX), Math.max(minX, maxX));
		want.z = clamp(want.z, Math.min(minZ, maxZ), Math.max(minZ, maxZ));
	}

	private void setup(Camera3D c) {
		has = true;
		c.setTouchLook(false);
		c.stopFollow();
		// the point of the ground the camera looks at now (or straight ahead when it looks at the sky)
		Vector3 d = c.cam.direction;
		float t = d.y < -0.01f ? (groundY - c.position.y) / d.y : 0;
		if (t <= 0 || t > 5000) t = distance > 0 ? distance : 20;
		pivot.set(c.position.x + d.x * t, groundY, c.position.z + d.z * t);
		want.set(pivot);
		clampWant();
		dist = wantDist = clamp(distance > 0 ? distance : t, minDistance, maxDistance);
		yaw = wantYaw = MathUtils.atan2(-d.x, -d.z) * MathUtils.radiansToDegrees;
	}

	@Override
	public void onEnable() {
		has = false;
		lastCount = 0;
		panning = false;
	}

	@Override
	public void onUpdate(float dt) {
		Camera3D c = camera3d();
		World3D w = world3d();
		if (c == null || w == null) return;
		if (!has) setup(c);
		touches(w, dt);
		float k = smooth <= 0 ? 1 : 1 - (float) Math.exp(-dt * smooth);
		pivot.lerp(want, k);
		dist += (wantDist - dist) * k;
		float dy = ((wantYaw - yaw) % 360 + 540) % 360 - 180;
		yaw += dy * k;
		float p = clamp(pitch, -89, -5);
		c.yaw = yaw;
		c.pitch = p;
		c.position.set(pivot.x + MathUtils.sinDeg(yaw) * MathUtils.cosDeg(-p) * dist, pivot.y + MathUtils.sinDeg(-p) * dist,
				pivot.z + MathUtils.cosDeg(yaw) * MathUtils.cosDeg(-p) * dist);
	}

	private void touches(World3D w, float dt) {
		int n = 0, a = -1, b = -1;
		for (int i = 0; i < 5; i++)
			if (Gdx.input.isTouched(i)) {
				if (n == 0) a = i;
				else if (n == 1) b = i;
				n++;
			}
		// a gesture only starts on the 3D world (touches taken by buttons and UI never reach it)
		if (n > 0 && lastCount == 0 && !w.touchingScreen) return;
		downT += dt;
		if (n == 0) {
			if (lastCount > 0) {
				if (panning && moved) fire("onPanEnd");
				else if (lastCount == 1 && !moved && downT < 0.35f) fire("onTap", downX, downY);
			}
			panning = false;
			moved = false;
			lastCount = 0;
			return;
		}
		float x = Gdx.input.getX(a), y = Gdx.input.getY(a), span = 0, ang = 0;
		if (n >= 2) {
			float x2 = Gdx.input.getX(b), y2 = Gdx.input.getY(b);
			span = (float) Math.sqrt((x2 - x) * (x2 - x) + (y2 - y) * (y2 - y));
			ang = MathUtils.atan2(y2 - y, x2 - x) * MathUtils.radiansToDegrees;
			x = (x + x2) * 0.5f;
			y = (y + y2) * 0.5f;
		}
		if (n != lastCount) { // a finger came or left: restart the measures so nothing jumps
			if (lastCount == 0) {
				downX = x;
				downY = y;
				downT = 0;
				moved = false;
			} else moved = true; // more than one finger was involved: not a tap
			lx = x;
			ly = y;
			lspan = span;
			lang = ang;
			lastCount = n;
			return;
		}
		float dx = x - lx, dy = y - ly;
		if (!moved && (Math.abs(x - downX) > 12 || Math.abs(y - downY) > 12 || n >= 2)) moved = true;
		int fingers = panFingers >= 1.5f ? 2 : 1;
		if (moved && (n == fingers || n >= 2)) {
			if (!panning) {
				panning = true;
				fire("onPanStart");
			}
			// meters of ground per screen pixel at the looked-at point
			float m = 2f * dist * (float) Math.tan(Math.toRadians(Math.max(10, camera3d().getFov()) * 0.5f)) / Math.max(1, Gdx.graphics.getHeight()) * panSpeed;
			float s = MathUtils.sinDeg(wantYaw), co = MathUtils.cosDeg(wantYaw);
			float fz = m / Math.max(0.2f, MathUtils.sinDeg(-clamp(pitch, -89, -5))); // the ground is seen at an angle: forward moves count more
			// finger right: the ground follows it, so the view point goes left; finger down: the view point goes forward
			want.x += -co * dx * m - s * dy * fz;
			want.z += s * dx * m - co * dy * fz;
			clampWant();
		}
		if (n >= 2 && lspan > 1 && span > 1) {
			if (pinchZoom) wantDist = clamp(wantDist * lspan / span, minDistance, maxDistance);
			if (twistRotate) {
				float da = ((ang - lang) % 360 + 540) % 360 - 180;
				if (Math.abs(da) < 30) wantYaw -= da;
			}
		}
		lx = x;
		ly = y;
		lspan = span;
		lang = ang;
	}
}
