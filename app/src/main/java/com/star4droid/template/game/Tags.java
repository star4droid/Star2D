package com.star4droid.template.game;

import com.star4droid.template.Utils.PlayerItem;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.WeakHashMap;

/**
 * Free labels on elements ("enemy", "unit", "team1"...): an element may carry several. Up to 63 different tags per game.
 * {@link Query} finds elements by tag. Copies made at run time do not inherit tags: call {@link #copy}.
 */
public final class Tags {
	private static final HashMap<String, Integer> BITS = new HashMap<String, Integer>();
	private static final WeakHashMap<PlayerItem, Long> MASKS = new WeakHashMap<PlayerItem, Long>();
	static final ArrayList<WeakReference<PlayerItem>> ITEMS = new ArrayList<WeakReference<PlayerItem>>();
	static int version;

	private Tags() {}

	/** Bit mask of one tag or several separated by commas ("enemy,boss"); unknown names get a bit. 0 for an empty text. */
	public static synchronized long mask(String tags) {
		if (tags == null) return 0;
		long m = 0;
		for (String t : tags.split(",")) {
			t = t.trim();
			if (t.isEmpty()) continue;
			Integer b = BITS.get(t);
			if (b == null) {
				if (BITS.size() >= 63) continue;
				BITS.put(t, b = BITS.size());
			}
			m |= 1L << b;
		}
		return m;
	}

	static synchronized long maskOf(PlayerItem item) {
		Long m = item == null ? null : MASKS.get(item);
		return m == null ? 0 : m;
	}

	public static synchronized void add(PlayerItem item, String tags) {
		if (item == null) return;
		Long old = MASKS.get(item);
		if (old == null) ITEMS.add(new WeakReference<PlayerItem>(item));
		MASKS.put(item, (old == null ? 0 : old) | mask(tags));
		version++;
	}

	public static synchronized void remove(PlayerItem item, String tags) {
		Long old = item == null ? null : MASKS.get(item);
		if (old == null) return;
		MASKS.put(item, old & ~mask(tags));
		version++;
	}

	/** True when the element has at least one of the tags. */
	public static boolean has(PlayerItem item, String tags) {
		return (maskOf(item) & mask(tags)) != 0;
	}

	/** Gives {@code to} the tags of {@code from} (for copies made with spawn / clone). */
	public static synchronized void copy(PlayerItem from, PlayerItem to) {
		Long m = from == null ? null : MASKS.get(from);
		if (m == null || to == null) return;
		if (!MASKS.containsKey(to)) ITEMS.add(new WeakReference<PlayerItem>(to));
		MASKS.put(to, m);
		version++;
	}

	/** Forgets every tag (a new game). */
	public static synchronized void reset() {
		MASKS.clear();
		ITEMS.clear();
		version++;
	}
}
