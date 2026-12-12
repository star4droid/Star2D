package com.star4droid.template.behaviors.lib;

import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.behaviors.BehaviorInfo;
import com.star4droid.template.behaviors.Block;
import com.star4droid.template.behaviors.Header;
import com.star4droid.template.behaviors.Param;

@BehaviorInfo(name = "Tags 3D", icon = "tag-multiple", category = "Gameplay", targets = BehaviorInfo.Target.THREE_D, types = {"OBJ3D"},
		desc = "Labels the element (enemy, unit, coin, team1...) so game logic can find it: the nearest one, all inside a circle, how many are left. Several labels separated by commas. Copies made while the game runs keep the labels.")
public class Tagged3D extends Behavior {
	@Header("Tags")
	@Param(desc = "One label or several separated by commas: enemy,boss")
	public String tags = "enemy";
	@Param(desc = "Carries the labels from the start (off = only after the Add tag block).")
	public boolean taggedAtStart = true;
	@Param(desc = "How far the Nearest blocks of this element look (0 = any distance; a limit is faster with many elements).", unit = "m", min = 0, max = 1000000)
	public float searchDistance = 0;

	public void onStart() {
		if (taggedAtStart) com.star4droid.template.game.Tags.add(item, tags);
	}

	private PlayerItem near(String tag) {
		return searchDistance > 0 ? com.star4droid.template.game.Query.nearest(item, tag, searchDistance) : com.star4droid.template.game.Query.nearest(item, tag);
	}

	@Block(label = "add tag", desc = "Gives the element one more label.", labelAr = "أضف وسماً", descAr = "يعطي العنصر وسماً إضافياً.", category = "Tags 3D", args = {"tag"})
	public void addTag(String tag) {
		com.star4droid.template.game.Tags.add(item, tag);
	}

	@Block(label = "remove tag", desc = "Takes a label away from the element.", labelAr = "احذف وسماً", descAr = "يزيل وسماً من العنصر.", category = "Tags 3D", args = {"tag"})
	public void removeTag(String tag) {
		com.star4droid.template.game.Tags.remove(item, tag);
	}

	@Block(label = "has tag", desc = "True when the element carries the label.", labelAr = "له الوسم", descAr = "صحيح عندما يحمل العنصر الوسم.", category = "Tags 3D", args = {"tag"})
	public boolean hasTag(String tag) {
		return com.star4droid.template.game.Tags.has(item, tag);
	}

	@Block(label = "count with tag nearby", desc = "How many living elements with the label are within the distance (m) of this one.", labelAr = "عدد أصحاب الوسم بالقرب", descAr = "عدد العناصر الحية التي تحمل الوسم ضمن المسافة (m) من هذا العنصر.", category = "Tags 3D", args = {"tag", "distance"})
	public float countNear(String tag, float distance) {
		return com.star4droid.template.game.Query.around(item, distance, tag).size();
	}

	@Block(label = "nearest with tag", desc = "The closest living element with the label (nothing when there is none).", labelAr = "الأقرب بالوسم", descAr = "أقرب عنصر حي يحمل الوسم (لا شيء إن لم يوجد).", category = "Tags 3D", args = {"tag"})
	public PlayerItem nearest(String tag) {
		return near(tag);
	}

	@Block(label = "distance to nearest with tag", desc = "Distance (m) to the closest element with the label, -1 when there is none.", labelAr = "المسافة إلى الأقرب بالوسم", descAr = "المسافة (m) إلى أقرب عنصر يحمل الوسم، و-1 إن لم يوجد.", category = "Tags 3D", args = {"tag"})
	public float nearestDistance(String tag) {
		PlayerItem n = near(tag);
		if (n == null) return -1;
		float[] a = com.star4droid.template.game.Query.pos(item), b = com.star4droid.template.game.Query.pos(n);
		return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]));
	}
}
