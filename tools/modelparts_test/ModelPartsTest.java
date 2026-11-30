import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.star4droid.template.d3.ModelParts;

/** Headless checks of ModelParts (no GL): text round trip, apply, restore, re-parent keeping the place, hide / delete. */
public class ModelPartsTest {
	static int fails;

	static void ok(boolean c, String what) {
		if (!c) { fails++; System.out.println("FAIL " + what); } else System.out.println("ok   " + what);
	}

	static Node node(String id, float x, float y, float z) {
		Node n = new Node();
		n.id = id;
		n.translation.set(x, y, z);
		n.parts.add(new NodePart());
		return n;
	}

	static ModelInstance car() {
		ModelInstance inst = new ModelInstance(new Model());
		Node body = node("Body", 0, 1, 0), wheel = node("Wheel \"FL\"", 1, -0.5f, 2), hub = node("Hub", 0.1f, 0, 0), door = node("Door", -1, 0, 0);
		Node anon = new Node(); // a node without a name: its children are listed one level up
		anon.id = "";
		Node mirror = node("Mirror", 0, 0.5f, 0);
		body.rotation.setEulerAngles(30, 0, 0);
		body.scale.set(2, 2, 2);
		body.addChild(wheel);
		wheel.addChild(hub);
		body.addChild(anon);
		anon.addChild(mirror);
		inst.nodes.add(body);
		inst.nodes.add(door);
		inst.calculateTransforms();
		return inst;
	}

	static boolean same(Matrix4 a, Matrix4 b) {
		for (int i = 0; i < 16; i++) if (Math.abs(a.val[i] - b.val[i]) > 1e-3f) return false;
		return true;
	}

	public static void main(String[] a) {
		// ---- text
		ModelParts mp = new ModelParts();
		mp.edit("Wheel \"FL\"").p = new float[]{1, 2.5f, -3};
		mp.edit("Wheel \"FL\"").name = "front left";
		mp.edit("Door").hide = true;
		mp.edit("Hub").parent = "";
		mp.edit("Nothing"); // empty: dropped
		String text = mp.toString();
		ok(text.indexOf("Nothing") < 0, "empty edits are not written");
		ModelParts back = ModelParts.parse(text);
		ok(back.toString().equals(text), "text round trip: " + text);
		ok("Wheel \"FL\"".equals(back.idOf("front left")), "a given name finds its node");
		ok("front left".equals(back.label("Wheel \"FL\"")) && "Door".equals(back.label("Door")), "labels");
		ok(ModelParts.parse("").isEmpty() && ModelParts.parse("{}").isEmpty() && ModelParts.parse("{broken").isEmpty() && ModelParts.parse(null).isEmpty(), "empty / broken text = no edits");
		ok(new ModelParts().toString().equals(""), "no edits = empty text");

		// ---- apply + restore
		ModelInstance inst = car();
		ModelParts.Snapshot snap = ModelParts.snapshot(inst);
		Node wheel = inst.getNode("Wheel \"FL\"", true), hub = inst.getNode("Hub", true), door = inst.getNode("Door", true), body = inst.getNode("Body", true);
		Matrix4 hubWorld = new Matrix4(hub.globalTransform), wheelWorld = new Matrix4(wheel.globalTransform);
		back.apply(inst);
		ok(wheel.translation.epsilonEquals(1, 2.5f, -3, 1e-4f), "position applied");
		ok(!door.parts.get(0).enabled, "hidden part is off");
		ok(hub.getParent() == null && inst.nodes.contains(hub, true), "part moved to the top of the model");
		ModelParts.restore(inst, snap);
		inst.calculateTransforms();
		ok(hub.getParent() == wheel && !inst.nodes.contains(hub, true) && inst.nodes.size == 2, "restore: parents");
		ok(same(hub.globalTransform, hubWorld) && same(wheel.globalTransform, wheelWorld) && door.parts.get(0).enabled, "restore: places and visibility");

		// ---- re-parent keeping the place on screen (under a rotated + scaled node, and to the top)
		float[] k = ModelParts.keepPlace(hub, null);
		ModelParts mp2 = new ModelParts();
		ModelParts.Part p = mp2.edit("Hub");
		p.parent = "";
		p.p = new float[]{k[0], k[1], k[2]};
		p.r = new float[]{k[3], k[4], k[5], k[6]};
		p.s = new float[]{k[7], k[8], k[9]};
		mp2.apply(inst);
		ok(same(hub.globalTransform, hubWorld), "moved to the top: same place");
		ModelParts.restore(inst, snap);
		inst.calculateTransforms();
		Matrix4 doorWorld = new Matrix4(door.globalTransform);
		k = ModelParts.keepPlace(door, wheel);
		ModelParts mp3 = ModelParts.parse("{\"Door\":{\"parent\":\"Wheel \\\"FL\\\"\",\"p\":[" + k[0] + "," + k[1] + "," + k[2] + "],\"r\":[" + k[3] + "," + k[4] + "," + k[5] + "," + k[6] + "],\"s\":[" + k[7] + "," + k[8] + "," + k[9] + "]}}");
		mp3.apply(inst);
		ok(door.getParent() == wheel && same(door.globalTransform, doorWorld), "moved under a turned and scaled part: same place");

		// ---- loops and unknown names are ignored, delete switches the whole branch off
		ModelParts.restore(inst, snap);
		ModelParts mp4 = ModelParts.parse("{\"Body\":{\"parent\":\"Hub\"},\"Ghost\":{\"hide\":true},\"Wheel \\\"FL\\\"\":{\"del\":true},\"Door\":{\"parent\":\"Ghost\"}}");
		mp4.apply(inst);
		ok(body.getParent() == null && door.getParent() == null, "a loop / an unknown parent changes nothing");
		ok(!wheel.parts.get(0).enabled && !hub.parts.get(0).enabled && body.parts.get(0).enabled, "delete switches the part and what is below it off");

		// ---- the tree the editor lists
		ModelParts.restore(inst, snap);
		java.util.ArrayList<String[]> tree = ModelParts.tree(inst);
		StringBuilder sb = new StringBuilder();
		for (String[] r : tree) sb.append(r[0]).append(':').append(r[1]).append(' ');
		ok(sb.toString().equals("Body:0 Wheel \"FL\":1 Hub:2 Mirror:1 Door:0 "), "tree: " + sb);

		// ---- many edits on a big rig stay cheap
		ModelInstance big = new ModelInstance(new Model());
		Node prev = null;
		StringBuilder json = new StringBuilder("{");
		for (int i = 0; i < 300; i++) {
			Node n = node("b" + i, 0, 0.1f, 0);
			if (prev == null) big.nodes.add(n); else prev.addChild(n);
			prev = n;
			if (i % 3 == 0) json.append(i == 0 ? "" : ",").append("\"b").append(i).append("\":{\"p\":[0,").append(i * 0.01f).append(",0]}");
		}
		json.append('}');
		ModelParts.Snapshot bs = ModelParts.snapshot(big);
		long t0 = System.nanoTime();
		for (int r = 0; r < 200; r++) {
			ModelParts.restore(big, bs);
			ModelParts.parse(json.toString()).apply(big);
		}
		double ms = (System.nanoTime() - t0) / 1e6 / 200;
		System.out.println("     300 nodes, 100 edits: " + String.format("%.2f", ms) + " ms per re-apply (editor only, while dragging)");
		ok(ms < 20, "re-apply is fast enough to drag");
		Vector3 v = new Vector3();
		big.getNode("b299", true).globalTransform.getTranslation(v);
		ok(Math.abs(v.y - (200 * 0.1f + (0 + 297) * 100 / 2f * 0.01f)) < 0.05f, "chain of edits adds up (y=" + v.y + ")");

		System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
		System.exit(fails == 0 ? 0 : 1);
	}
}
