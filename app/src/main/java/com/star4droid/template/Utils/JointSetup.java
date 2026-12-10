package com.star4droid.template.Utils;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.physics.box2d.Body;
import com.badlogic.gdx.physics.box2d.BodyDef;
import com.badlogic.gdx.physics.box2d.Joint;
import com.badlogic.gdx.physics.box2d.World;
import com.badlogic.gdx.physics.box2d.joints.GearJointDef;
import com.badlogic.gdx.physics.box2d.joints.MouseJointDef;
import com.badlogic.gdx.physics.box2d.joints.RopeJointDef;

/**
 * Sets up the joints whose libGDX definition has no initialize(...) (rope, mouse, gear), with the same inputs the
 * editor's joint dialog gives, and reports a joint that cannot be made (an element without a physics body, a missing
 * joint) in the game's console instead of crashing the game. Used by the generated scene code.
 */
public final class JointSetup {
	private JointSetup() {}

	private static final java.util.WeakHashMap<World, Body> GROUND = new java.util.WeakHashMap<>();

	private static Body need(Body b, String what) {
		if (b == null) throw new IllegalStateException(what + " has no physics body (set its Body Type to Dynamic, Static or Kinematic)");
		return b;
	}

	/** Rope: anchors are world points; the length is the distance between them unless Max Length was set. */
	public static void rope(RopeJointDef d, Body a, Body b, Vector2 anchorA, Vector2 anchorB) {
		need(a, "bodyA");
		need(b, "bodyB");
		d.bodyA = a;
		d.bodyB = b;
		Vector2 pa = anchorA == null ? a.getWorldCenter() : anchorA, pb = anchorB == null ? b.getWorldCenter() : anchorB;
		d.localAnchorA.set(a.getLocalPoint(pa));
		d.localAnchorB.set(b.getLocalPoint(pb));
		if (d.maxLength <= 0) d.maxLength = Math.max(0.01f, pa.dst(pb));
	}

	/** Mouse: pulls {@code body} toward {@code target}; the other side is a fixed ground body of the world. */
	public static void mouse(World w, MouseJointDef d, Body body, Vector2 target) {
		need(body, "bodyA");
		Body g = GROUND.get(w);
		if (g == null) {
			BodyDef bd = new BodyDef();
			bd.type = BodyDef.BodyType.StaticBody;
			g = w.createBody(bd);
			GROUND.put(w, g);
		}
		d.bodyA = g;
		d.bodyB = body;
		d.target.set(target == null ? body.getWorldCenter() : target);
		if (d.maxForce <= 0) d.maxForce = 1000f * Math.max(0.01f, body.getMass());
		body.setAwake(true);
	}

	/** Gear: links two revolute / prismatic joints made before it. */
	public static void gear(GearJointDef d, Joint j1, Joint j2, float ratio) {
		if (j1 == null || j2 == null) throw new IllegalStateException("a gear needs two joints made before it (revolute or prismatic)");
		d.joint1 = j1;
		d.joint2 = j2;
		d.bodyA = j1.getBodyB();
		d.bodyB = j2.getBodyB();
		d.ratio = ratio;
	}

	/** A joint that could not be made: written to the game's console (the game goes on without it). */
	public static void failed(String name, Throwable t) {
		String m = t == null ? "" : (t.getMessage() == null ? t.toString() : t.getMessage());
		if (t instanceof NullPointerException) m = "an element of this joint has no physics body, or a joint it needs is missing";
		GameLog.write("console", "Joint \"" + name + "\" was not created: " + m);
		try { com.badlogic.gdx.Gdx.app.error("Star2D", "Joint " + name + " not created", t); } catch (Throwable ignored) {}
	}
}
