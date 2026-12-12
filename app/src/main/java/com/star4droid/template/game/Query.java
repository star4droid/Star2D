package com.star4droid.template.game;

import com.badlogic.gdx.Gdx;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.d3.B3;
import com.star4droid.template.d3.Object3D;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

/**
 * Finds tagged elements by place: all with a tag, inside a circle or rectangle, the nearest one. Distances and points
 * are in the units the editor shows: px in 2D scenes (element centers), meters on the ground (x / z) in 3D scenes.
 * The index is rebuilt at most once per frame, on the first question of that frame.
 */
public final class Query {
	private static SpatialGrid grid2 = new SpatialGrid(128), grid3 = new SpatialGrid(8);
	private static long frame = -1;
	private static int seenVersion = -1;
	private static final ArrayList<Object> TMP = new ArrayList<Object>();

	private Query() {}

	/** False for null, destroyed or removed elements. */
	public static boolean alive(PlayerItem item) {
		if (item == null) return false;
		try {
			if (item instanceof Object3D) return !((Object3D) item).isDestroyed();
			return item.getChildsHolder() == null || !item.getChildsHolder().destroyed;
		} catch (Throwable t) {
			return false;
		}
	}

	/** Center of an element: {x, y} px in 2D, {x, z} meters in 3D. */
	public static float[] pos(PlayerItem item) {
		float[] p = new float[2];
		try {
			if (item instanceof Object3D) {
				p[0] = ((Object3D) item).getX3();
				p[1] = ((Object3D) item).getZ3();
			} else { // the same center the Navigation blocks and behaviors use (editor px)
				p[0] = com.star4droid.template.behaviors.Behavior.cx(item);
				p[1] = com.star4droid.template.behaviors.Behavior.cy(item);
			}
		} catch (Throwable ignored) {}
		return p;
	}

	private static void refresh() {
		long f = Gdx.graphics == null ? frame + 1 : Gdx.graphics.getFrameId();
		if (f == frame && seenVersion == Tags.version) return;
		frame = f;
		seenVersion = Tags.version;
		grid2.clear();
		grid3.clear();
		synchronized (Tags.class) {
			for (int i = Tags.ITEMS.size() - 1; i >= 0; i--) {
				WeakReference<PlayerItem> r = Tags.ITEMS.get(i);
				PlayerItem it = r.get();
				if (it == null || !alive(it)) {
					Tags.ITEMS.remove(i);
					continue;
				}
				long m = Tags.maskOf(it);
				if (m == 0) continue;
				float[] p = pos(it);
				(it instanceof Object3D ? grid3 : grid2).add(it, p[0], p[1], m);
			}
		}
	}

	private static ItemList out() {
		ItemList l = new ItemList();
		for (int i = 0; i < TMP.size(); i++) l.add((PlayerItem) TMP.get(i));
		TMP.clear();
		return l;
	}

	/** Every living element with one of the tags. */
	public static synchronized ItemList withTag(String tags) {
		refresh();
		float big = 1e9f;
		grid2.rect(-big, -big, big, big, Tags.mask(tags), TMP);
		grid3.rect(-big, -big, big, big, Tags.mask(tags), TMP);
		return out();
	}

	public static int count(String tags) {
		return withTag(tags).size();
	}

	/** 2D: elements with a tag whose center is within radius px of the point. */
	public static synchronized ItemList inCircle(float x, float y, float radius, String tags) {
		refresh();
		grid2.circle(x, y, radius, Tags.mask(tags), TMP);
		return out();
	}

	/** 3D: elements with a tag within radius meters of the ground point x / z. */
	public static synchronized ItemList inCircle3D(float x, float z, float radius, String tags) {
		refresh();
		grid3.circle(x, z, radius, Tags.mask(tags), TMP);
		return out();
	}

	/** Elements with a tag around an element (px in 2D, meters in 3D); the element itself is left out. */
	public static synchronized ItemList around(PlayerItem item, float radius, String tags) {
		if (!alive(item)) return new ItemList();
		refresh();
		float[] p = pos(item);
		(item instanceof Object3D ? grid3 : grid2).circle(p[0], p[1], radius, Tags.mask(tags), TMP);
		TMP.remove(item);
		return out();
	}

	/** The closest element with a tag, any distance (null when there is none). */
	public static PlayerItem nearest(PlayerItem item, String tags) {
		return nearest(item, tags, 1e6f);
	}

	public static synchronized PlayerItem nearest(PlayerItem item, String tags, float maxDistance) {
		if (!alive(item)) return null;
		refresh();
		float[] p = pos(item);
		SpatialGrid g = item instanceof Object3D ? grid3 : grid2;
		if (maxDistance >= 1e6f) { // no limit: a ring walk over an unbounded area would be slow, scan the tagged ones
			return withTagOf(g, tags).nearestTo(item);
		}
		return (PlayerItem) g.nearest(p[0], p[1], maxDistance, Tags.mask(tags), item);
	}

	private static ItemList withTagOf(SpatialGrid g, String tags) {
		float big = 1e9f;
		g.rect(-big, -big, big, big, Tags.mask(tags), TMP);
		return out();
	}

	/** 2D: elements with a tag whose center is inside the rectangle (px, any two opposite corners). */
	public static synchronized ItemList inRect(float x1, float y1, float x2, float y2, String tags) {
		refresh();
		grid2.rect(x1, y1, x2, y2, Tags.mask(tags), TMP);
		return out();
	}

	/** 3D: elements with a tag that are drawn inside a rectangle of the screen (px, touch coordinates): a selection box. */
	public static synchronized ItemList inScreenRect(float x1, float y1, float x2, float y2, String tags) {
		ItemList all = withTagOf(grid3Refreshed(), tags), res = new ItemList();
		float ax = Math.min(x1, x2), bx = Math.max(x1, x2), ay = Math.min(y1, y2), by = Math.max(y1, y2);
		for (int i = 0; i < all.size(); i++) {
			float sx = B3.screenX(all.get(i)), sy = B3.screenY(all.get(i));
			if (sx >= ax && sx <= bx && sy >= ay && sy <= by) res.add(all.get(i));
		}
		return res;
	}

	private static SpatialGrid grid3Refreshed() {
		refresh();
		return grid3;
	}

	/** Size of the index cells: about the usual search radius (2D px, default 128; 3D meters, default 8). */
	public static synchronized void setCellSize(float px2D, float meters3D) {
		grid2 = new SpatialGrid(px2D);
		grid3 = new SpatialGrid(meters3D);
		frame = -1;
	}
}
