package com.star4droid.template.Utils;

/** Test stand-in: only what the kit asks of an element. */
public interface PlayerItem {
	String getName();

	com.badlogic.gdx.scenes.scene2d.Actor getActor();

	com.badlogic.gdx.physics.box2d.Body getBody();

	Object getProperties();
}
