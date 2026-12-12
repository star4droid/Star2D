package com.star4droid.template.nav;

import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.d3.Object3D;
import com.star4droid.template.game.Query;
import com.star4droid.template.game.SpatialGrid;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.WeakHashMap;

/**
 * Moves groups of elements over a Path grid: all the elements sent to one place share a single {@link FlowField}, keep
 * apart from each other (each has a radius) and stop around the target instead of piling on it. For top-down 2D scenes
 * and 3D scenes. Units: px and px / second in 2D, meters and meters / second in 3D (like the Navigation blocks).
 */
public final class Crowd {
	/** 3D: turn the walkers to where they go. */
	public static boolean face3D = true;

	private static final class Unit {
		PlayerItem item;
		NavGrid grid;
		FlowField field;
		float speed, radius, arrive, stuck, lastX, lastY;
		boolean moving;
		int areas = -1;
	}

	private static final WeakHashMap<StageImp, ArrayList<Unit>> UNITS = new WeakHashMap<StageImp, ArrayList<Unit>>();
	private static final float[] DIR = new float[2];
	private static final ArrayList<Object> NEAR = new ArrayList<Object>();

	private Crowd() {}

	private static float px(PlayerItem it) {
		return it instanceof Object3D ? ((Object3D) it).position.x : Behavior.cx(it);
	}

	private static float py(PlayerItem it) {
		return it instanceof Object3D ? ((Object3D) it).position.z : Behavior.cy(it);
	}

	private static float defaultRadius(PlayerItem it) {
		if (it instanceof Object3D) return 0.5f;
		try {
			return Math.max(4, Math.max(Behavior.wPx(it), Behavior.hPx(it)) * 0.5f);
		} catch (Throwable t) {
			return 16;
		}
	}

	private static Unit unit(PlayerItem item, boolean create) {
		StageImp s = StageImp.of(item);
		if (s == null) return null;
		ArrayList<Unit> list = UNITS.get(s);
		if (list == null) {
			if (!create) return null;
			UNITS.put(s, list = new ArrayList<Unit>());
		}
		for (int i = 0; i < list.size(); i++)
			if (list.get(i).item == item) return list.get(i);
		if (!create) return null;
		Unit u = new Unit();
		u.item = item;
		u.radius = defaultRadius(item);
		list.add(u);
		return u;
	}

	/** Sends every element of the list to a point of the grid at a speed. Elements that cannot reach it stay where they are. */
	public static synchronized void move(List<? extends PlayerItem> items, Object grid, float x, float y, float speed) {
		NavGrid g = Nav.grid(grid);
		if (g == null || items == null || items.isEmpty()) return;
		java.util.HashMap<Integer, FlowField> byAreas = new java.util.HashMap<Integer, FlowField>();
		int n = 0;
		float rsum = 0;
		ArrayList<Unit> sent = new ArrayList<Unit>();
		for (int i = 0; i < items.size(); i++) {
			PlayerItem it = items.get(i);
			if (!Query.alive(it)) continue;
			Unit u = unit(it, true);
			if (u == null) continue;
			try { Nav.stop(it); } catch (Throwable ignored) {}
			FlowField f = byAreas.get(u.areas);
			if (f == null) byAreas.put(u.areas, f = new FlowField(g, x, y, u.areas));
			u.grid = g;
			u.field = f;
			u.speed = Math.max(0, speed);
			u.stuck = 0;
			u.lastX = px(it);
			u.lastY = py(it);
			u.moving = f.reachable(u.lastX, u.lastY) || g.nearestWalkable(u.lastX, u.lastY, 3) >= 0;
			sent.add(u);
			rsum += u.radius;
			n++;
		}
		// room for the whole group around the target: a disc whose area fits n circles
		float arrive = n == 0 ? 0 : (rsum / n) * (0.6f + (float) Math.sqrt(n) * 1.1f);
		for (int i = 0; i < sent.size(); i++) sent.get(i).arrive = arrive;
	}

	private static FlowField lastField;

	/**
	 * Sends one element. Calls for the same grid and target cell share one map (a "for each" over the selected units costs
	 * one search), and the group that shares it settles around the target together.
	 */
	public static synchronized void move(PlayerItem item, Object grid, float x, float y, float speed) {
		NavGrid g = Nav.grid(grid);
		if (g == null || !Query.alive(item)) return;
		Unit u = unit(item, true);
		if (u == null) return;
		FlowField f = lastField;
		int cell = g.cellAt(x, y);
		if (f == null || f.grid != g || f.stale() || f.areas != u.areas || cell < 0 || g.cellAt(f.targetX, f.targetY) != cell) lastField = f = new FlowField(g, x, y, u.areas);
		try { Nav.stop(item); } catch (Throwable ignored) {}
		u.grid = g;
		u.field = f;
		u.speed = Math.max(0, speed);
		u.stuck = 0;
		u.lastX = px(item);
		u.lastY = py(item);
		u.moving = f.reachable(u.lastX, u.lastY) || g.nearestWalkable(u.lastX, u.lastY, 3) >= 0;
		u.arrive = -1; // sized from the group at the next update
	}

	/** Space an element keeps around itself (px in 2D, meters in 3D). Default: half its size (2D), 0.5 m (3D). */
	public static synchronized void setRadius(PlayerItem item, float radius) {
		Unit u = unit(item, true);
		if (u != null) u.radius = Math.max(0.01f, radius);
	}

	/** Limits an element to some areas of the grid: "1" = only area 1 (a boat on water), "0,1" = ground and water, "" = everywhere. */
	public static synchronized void setAreas(PlayerItem item, String areas) {
		Unit u = unit(item, true);
		if (u != null) u.areas = NavAreas.mask(areas);
	}

	public static synchronized boolean isMoving(PlayerItem item) {
		Unit u = unit(item, false);
		return u != null && u.moving;
	}

	public static synchronized void stop(PlayerItem item) {
		Unit u = unit(item, false);
		if (u != null && u.moving) halt(u);
	}

	/** The element is no longer part of the crowd (others stop keeping away from it). */
	public static synchronized void remove(PlayerItem item) {
		StageImp s = StageImp.of(item);
		ArrayList<Unit> list = s == null ? null : UNITS.get(s);
		if (list == null) return;
		for (int i = list.size() - 1; i >= 0; i--)
			if (list.get(i).item == item) {
				if (list.get(i).moving) halt(list.get(i));
				list.remove(i);
			}
	}

	private static void halt(Unit u) {
		u.moving = false;
		try {
			if (u.item instanceof Object3D) {
				Object3D o = (Object3D) u.item;
				if (o.isDynamic()) o.setVelocityKeepY(0, 0);
			} else {
				Body b = u.item.getBody();
				if (b != null && b.getType() != BodyDef.BodyType.StaticBody) b.setLinearVelocity(0, 0);
			}
		} catch (Throwable ignored) {}
	}

	/** Engine: once per frame. */
	public static synchronized void update(StageImp stage, float dt, boolean playing) {
		ArrayList<Unit> list = UNITS.get(stage);
		if (list == null || list.isEmpty() || !playing || dt <= 0) return;
		float maxR = 0.01f;
		boolean any = false;
		for (int i = list.size() - 1; i >= 0; i--) {
			Unit u = list.get(i);
			if (!Query.alive(u.item)) {
				list.remove(i);
				continue;
			}
			maxR = Math.max(maxR, u.radius);
			any |= u.moving;
		}
		if (!any) return;
		for (int i = 0; i < list.size(); i++) { // groups formed by single orders: room for all who share the map
			Unit u = list.get(i);
			if (!u.moving || u.arrive >= 0) continue;
			int n = 0;
			float rsum = 0;
			for (int k = 0; k < list.size(); k++)
				if (list.get(k).moving && list.get(k).field == u.field) {
					n++;
					rsum += list.get(k).radius;
				}
			float arrive = (rsum / n) * (0.6f + (float) Math.sqrt(n) * 1.1f);
			for (int k = 0; k < list.size(); k++)
				if (list.get(k).moving && list.get(k).field == u.field && list.get(k).arrive < 0) list.get(k).arrive = arrive;
		}
		SpatialGrid near = new SpatialGrid(maxR * 2.5f);
		for (int i = 0; i < list.size(); i++) near.add(list.get(i), px(list.get(i).item), py(list.get(i).item), 1);
		HashMap<FlowField, FlowField> fresh = null;
		int steps = Math.max(1, stage.getSteps());
		for (int i = 0; i < list.size(); i++) {
			Unit u = list.get(i);
			if (!u.moving) continue;
			if (u.field.stale()) { // walls changed: one new field for everybody who shared the old one
				if (fresh == null) fresh = new HashMap<FlowField, FlowField>();
				FlowField nf = fresh.get(u.field);
				if (nf == null) fresh.put(u.field, nf = new FlowField(u.grid, u.field.targetX, u.field.targetY, u.field.areas));
				u.field = nf;
			}
			float x = px(u.item), y = py(u.item);
			float moved = (float) Math.sqrt((x - u.lastX) * (x - u.lastX) + (y - u.lastY) * (y - u.lastY));
			u.stuck = moved < u.speed * dt * 0.25f ? u.stuck + dt : Math.max(0, u.stuck - dt * 2);
			u.lastX = x;
			u.lastY = y;
			float tx = u.field.targetX - x, ty = u.field.targetY - y, td = (float) Math.sqrt(tx * tx + ty * ty);
			if (td < u.arrive * 0.45f || (td < u.arrive && u.stuck > 0.35f) || (td < u.arrive * 2.2f && u.stuck > 1.2f) || u.stuck > 4f) {
				halt(u);
				continue;
			}
			if (!u.field.dir(x, y, DIR)) {
				halt(u);
				continue;
			}
			float ux = DIR[0], uy = DIR[1], sx = 0, sy = 0;
			NEAR.clear();
			near.circle(x, y, u.radius + maxR, 0, NEAR);
			for (int k = 0; k < NEAR.size(); k++) {
				Unit o = (Unit) NEAR.get(k);
				if (o == u) continue;
				float dx = x - px(o.item), dy = y - py(o.item), rr = u.radius + o.radius, d2 = dx * dx + dy * dy;
				if (d2 >= rr * rr) continue;
				float d = (float) Math.sqrt(d2);
				if (d < 1e-4f) { // exactly on top of each other: split by index so both do not push the same way
					dx = (i & 1) == 0 ? 1 : -1;
					dy = (i & 2) == 0 ? 0.5f : -0.5f;
					d = 1;
				}
				float push = (rr - d) / rr * (o.moving ? 1f : 0.5f);
				sx += dx / d * push;
				sy += dy / d * push;
			}
			float vx = ux + sx * 1.6f, vy = uy + sy * 1.6f, vl = (float) Math.sqrt(vx * vx + vy * vy);
			if (vl > 1) {
				vx /= vl;
				vy /= vl;
			}
			// slow down on the last stretch so the group settles instead of bouncing
			float k = td < u.arrive * 2 ? Math.max(0.35f, td / (u.arrive * 2)) : 1;
			apply(u, vx * k, vy * k, ux, uy, dt, steps);
		}
	}

	private static void apply(Unit u, float vx, float vy, float faceX, float faceY, float dt, int steps) {
		float step = u.speed * dt;
		if (u.item instanceof Object3D) {
			Object3D o = (Object3D) u.item;
			if (face3D) o.setYaw3((float) Math.toDegrees(Math.atan2(-faceX, -faceY)));
			if (o.isDynamic()) {
				o.setVelocityKeepY(vx * u.speed, vy * u.speed);
				return;
			}
			float nx = o.position.x + vx * step, nz = o.position.z + vy * step;
			if (!NavAreas.allowedAt(u.grid, nx, nz, u.areas)) { // slide along the wall / the shore
				if (NavAreas.allowedAt(u.grid, nx, o.position.z, u.areas)) nz = o.position.z;
				else if (NavAreas.allowedAt(u.grid, o.position.x, nz, u.areas)) nx = o.position.x;
				else return;
			}
			o.setPosition3(nx, o.position.y, nz);
			return;
		}
		Body b = u.item.getBody();
		if (b != null) {
			if (b.getType() == BodyDef.BodyType.StaticBody) {
				b.setTransform(b.getPosition().x + vx * step * Behavior.W, b.getPosition().y + vy * step * Behavior.W, b.getAngle());
				return;
			}
			float k = Behavior.W / steps;
			b.setLinearVelocity(vx * u.speed * k, vy * u.speed * k);
			b.setAwake(true);
			return;
		}
		if (u.item.getActor() != null) u.item.getActor().moveBy(vx * step, vy * step);
	}
}
