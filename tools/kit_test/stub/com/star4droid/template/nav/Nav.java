package com.star4droid.template.nav;

import com.star4droid.template.Utils.PlayerItem;

public final class Nav {
	public static float xOf(PlayerItem i) { return i.getActor().getX(); }
	public static float yOf(PlayerItem i) { return i.getActor().getY(); }
}
