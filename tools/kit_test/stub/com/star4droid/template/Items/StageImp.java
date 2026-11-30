package com.star4droid.template.Items;

import com.star4droid.template.Utils.PlayerItem;

/** Test stand-in of the scene: records the events the kit raises. */
public class StageImp {
	public com.badlogic.gdx.scenes.scene2d.Stage GameStage, UiStage;
	public com.badlogic.gdx.InputMultiplexer multiplexer;
	public final java.util.ArrayList<String> log = new java.util.ArrayList<String>();
	public static StageImp only;

	public boolean is3D() { return false; }
	public StageImp activeStage() { return this; }
	public static StageImp of(PlayerItem item) { return only; }
	public void onSignal(String name, String data, PlayerItem from, PlayerItem to) { log.add("signal " + name + " " + data + " " + (to == null ? "-" : to.getName())); }
	public void onTap(float x, float y, int count) {}
	public void onLongPress(float x, float y) {}
	public void onDragStart(float x, float y) {}
	public void onDrag(float x, float y, float dx, float dy) {}
	public void onDragEnd(float x, float y) {}
	public void onPinch(float scale, float x, float y) {}
	public void onFixedStep(int step) { log.add("step " + step); }
	public void onStateChanged(PlayerItem current, String state, String previous) { log.add("state " + current.getName() + " " + previous + ">" + state); }
	public void onCommand(String name, String data, int player, int step) { log.add("cmd " + step + " p" + player + " " + name + " " + data); }
	public void onOutOfStep(int player, int step) { log.add("out p" + player + " " + step); }
}
