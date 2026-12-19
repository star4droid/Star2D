package com.star4droid.template.Utils;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.utils.SnapshotArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;

/**
 * Drawing order of a scene's elements: lower z below, equal z keep the scene order. z is a sort value (0, 10, 100...), not an
 * index. Elements of different parents (game / UI stage, groups) are ordered among their own siblings; other actors keep their places.
 */
public final class ZOrder {
	private ZOrder() {}

	public static void apply(PlayerItem[] items, float[] z) {
		if (items == null || z == null) return;
		final IdentityHashMap<Actor, Float> zs = new IdentityHashMap<>();
		final IdentityHashMap<Actor, Integer> rank = new IdentityHashMap<>();
		HashMap<Group, ArrayList<Actor>> byParent = new HashMap<>();
		for (int i = 0; i < items.length && i < z.length; i++) {
			if (items[i] == null) continue;
			Actor a;
			try {
				a = items[i].getActor();
			} catch (Throwable t) {
				continue;
			}
			if (a == null || a.getParent() == null || zs.containsKey(a)) continue;
			zs.put(a, z[i]);
			rank.put(a, i);
			ArrayList<Actor> l = byParent.get(a.getParent());
			if (l == null) byParent.put(a.getParent(), l = new ArrayList<>());
			l.add(a);
		}
		for (Group g : byParent.keySet()) {
			ArrayList<Actor> list = byParent.get(g);
			if (list.size() < 2) continue;
			SnapshotArray<Actor> ch = g.getChildren();
			ArrayList<Integer> slots = new ArrayList<>();
			for (Actor a : list) slots.add(ch.indexOf(a, true));
			Collections.sort(slots);
			Collections.sort(list, new Comparator<Actor>() {
				public int compare(Actor a, Actor b) {
					int c = Float.compare(zs.get(a), zs.get(b));
					return c != 0 ? c : rank.get(a) - rank.get(b);
				}
			});
			Actor[] arr = ch.toArray(Actor.class);
			for (int k = 0; k < list.size(); k++) arr[slots.get(k)] = list.get(k);
			ch.clear();
			ch.addAll(arr);
		}
	}
}
