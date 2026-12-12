package com.star4droid.template.game;

import com.star4droid.template.Utils.PlayerItem;

import java.util.ArrayList;

/**
 * A list of elements for game logic (selected units, enemies in range...). Destroyed elements leave it by themselves
 * ({@link #alive}), and {@link #each} may add or remove while it runs (it walks a copy).
 */
public class ItemList extends ArrayList<PlayerItem> {
	public interface Each {
		void run(PlayerItem item);
	}

	/** Drops destroyed elements; returns this. */
	public ItemList alive() {
		for (int i = size() - 1; i >= 0; i--)
			if (!Query.alive(get(i))) remove(i);
		return this;
	}

	public boolean addOnce(PlayerItem item) {
		if (item == null || contains(item)) return false;
		return add(item);
	}

	public void each(Each e) {
		Object[] copy = toArray();
		for (int i = 0; i < copy.length; i++)
			if (Query.alive((PlayerItem) copy[i])) e.run((PlayerItem) copy[i]);
	}

	/** The element of this list closest to {@code to} (null when empty). */
	public PlayerItem nearestTo(PlayerItem to) {
		if (to == null) return null;
		float[] p = Query.pos(to), q;
		PlayerItem best = null;
		float bd = Float.MAX_VALUE;
		for (int i = 0; i < size(); i++) {
			PlayerItem it = get(i);
			if (it == to || !Query.alive(it)) continue;
			q = Query.pos(it);
			float d = (q[0] - p[0]) * (q[0] - p[0]) + (q[1] - p[1]) * (q[1] - p[1]);
			if (d < bd) {
				bd = d;
				best = it;
			}
		}
		return best;
	}
}
