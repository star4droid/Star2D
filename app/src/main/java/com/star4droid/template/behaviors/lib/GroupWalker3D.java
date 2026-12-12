package com.star4droid.template.behaviors.lib;

import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.behaviors.BehaviorInfo;
import com.star4droid.template.behaviors.Block;
import com.star4droid.template.behaviors.Header;
import com.star4droid.template.behaviors.Param;

@BehaviorInfo(name = "Group Walker 3D", icon = "account-group", category = "Motion", targets = BehaviorInfo.Target.THREE_D, types = {"OBJ3D"},
		events = {"onArrive()", "onCannotReach()"},
		desc = "Walks to a point over a Path grid together with the other group walkers sent to the same place: they share one path search, keep apart and settle around the target instead of piling on it. For many units (strategy, crowds, herds) in top-down and 3D scenes.")
public class GroupWalker3D extends Behavior {
	@Header("Walk")
	@Param(desc = "Name of the Path grid (empty = the scene's grid).")
	public String grid = "";
	@Param(desc = "Walking speed.", unit = "m/s", min = 0, max = 100000)
	public float speed = 4;
	@Param(desc = "Room kept around the element (0 = from its size).", unit = "m", min = 0, max = 100000)
	public float radius = 0;

	@Param(desc = "Kinds of ground it may use, as area numbers separated by commas (empty = everywhere; 0 = ordinary ground). Areas are set with the Navigation area blocks.")
	public String areas = "";

	private boolean walking;

	public void onStart() {
		if (radius > 0) com.star4droid.template.nav.Crowd.setRadius(item, radius);
		com.star4droid.template.nav.Crowd.setAreas(item, areas);
	}

	public void onUpdate(float dt) {
		if (walking && !com.star4droid.template.nav.Crowd.isMoving(item)) {
			walking = false;
			fire("onArrive");
		}
	}

	public void onDisable() {
		com.star4droid.template.nav.Crowd.stop(item);
		walking = false;
	}

	public void onDestroy() {
		com.star4droid.template.nav.Crowd.remove(item);
	}

	@Block(label = "walk with the group to", desc = "Goes to a point of the grid (m). Walkers sent to the same place in the same moment move as one group.", labelAr = "امشِ مع المجموعة إلى", descAr = "يذهب إلى نقطة على الشبكة (m). المرسَلون إلى المكان نفسه في اللحظة نفسها يتحركون كمجموعة واحدة.", category = "Group Walker 3D", args = {"x", "z"})
	public void walkTo(float x, float y) {
		if (radius > 0) com.star4droid.template.nav.Crowd.setRadius(item, radius);
		com.star4droid.template.nav.Crowd.move(item, grid, x, y, speed);
		walking = com.star4droid.template.nav.Crowd.isMoving(item);
		if (!walking) fire("onCannotReach");
	}

	@Block(label = "walk with the group to element", desc = "Goes to where another element is now.", labelAr = "امشِ مع المجموعة إلى عنصر", descAr = "يذهب إلى مكان عنصر آخر الآن.", category = "Group Walker 3D", args = {"element"})
	public void walkToItem(PlayerItem target) {
		if (target == null) return;
		float[] p = com.star4droid.template.game.Query.pos(target);
		walkTo(p[0], p[1]);
	}

	@Block(label = "stop group walk", desc = "Stops where it is.", labelAr = "أوقف مشي المجموعة", descAr = "يتوقف في مكانه.", category = "Group Walker 3D")
	public void stopWalk() {
		com.star4droid.template.nav.Crowd.stop(item);
		walking = false;
	}

	@Block(label = "set group walk speed", desc = "Speed of the next walks (m per second).", labelAr = "اضبط سرعة مشي المجموعة", descAr = "سرعة المشي القادم (m في الثانية).", category = "Group Walker 3D", args = {"speed"})
	public void setWalkSpeed(float s) {
		speed = Math.max(0, s);
	}

	@Block(label = "is group walking", desc = "True while it walks to its target.", labelAr = "يمشي مع المجموعة", descAr = "صحيح ما دام يمشي إلى هدفه.", category = "Group Walker 3D")
	public boolean isWalking() {
		return com.star4droid.template.nav.Crowd.isMoving(item);
	}
}
