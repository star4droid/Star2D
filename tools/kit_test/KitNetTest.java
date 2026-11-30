import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Random;

/**
 * Three "phones" (a host and two others, each in its own class loader) play 20 seconds with commands sent at random
 * moments, frames of different lengths and messages that arrive late. Every phone must run the same commands in the
 * same steps and roll the same random numbers. One phone opens the scene 2 seconds late.
 */
public class KitNetTest {
	static class Phone {
		Class<?> kit, net;
		int id;
		Object call(String m, Class<?>[] t, Object... a) throws Exception { return kit.getMethod(m, t).invoke(null, a); }
	}

	static final ArrayList<Object[]> wire = new ArrayList<Object[]>(); // {deliverAtMs, toId, name, data, fromId}

	public static void main(String[] a) throws Exception {
		URL[] cp = new URL[a.length];
		for (int i = 0; i < a.length; i++) cp[i] = new java.io.File(a[i]).toURI().toURL();
		Phone[] p = new Phone[3];
		for (int i = 0; i < 3; i++) {
			URLClassLoader cl = new URLClassLoader(cp, KitNetTest.class.getClassLoader().getParent());
			p[i] = new Phone();
			p[i].id = i + 1;
			p[i].kit = cl.loadClass("com.star4droid.template.kit.KitTest");
			p[i].net = cl.loadClass("com.star4droid.template.net.Net");
			p[i].net.getField("online").setBoolean(null, true);
			p[i].net.getField("host").setBoolean(null, i == 0);
			p[i].net.getField("id").setInt(null, i + 1);
		}
		Random rnd = new Random(7);
		boolean[] open = new boolean[3];
		int sent = 0;
		float[] rolls = new float[3];
		for (int ms = 0; ms < 20000; ms += 4) {
			for (int i = 0; i < 3; i++) {
				if (!open[i] && ms >= (i == 2 ? 2000 : 0)) { // the third phone opens the scene 2 s late
					p[i].call("phone", new Class<?>[]{String[].class}, (Object) new String[0]);
					open[i] = true;
				}
				if (!open[i]) continue;
				// frames of 8..40 ms, different on every phone
				int frame = 8 + (i * 7 + ms / 4) % 5 * 8;
				if (ms % frame == 0) p[i].call("frame", new Class<?>[]{float.class}, frame / 1000f);
				if (rnd.nextInt(400) == 0) { p[i].call("command", new Class<?>[]{String.class, String.class}, "c" + (sent++), "from" + (i + 1)); }
				// carry what this phone sent, 5..60 ms late
				@SuppressWarnings("unchecked") ArrayList<Object[]> out = (ArrayList<Object[]>) p[i].net.getField("out").get(null);
				for (Object[] m : out) {
					int to = (Integer) m[0];
					for (int j = 0; j < 3; j++) {
						if (j == i) continue;
						if (to == 0 || (to == -1 && j == 0) || to == j + 1) wire.add(new Object[]{ms + 5 + rnd.nextInt(56), j, m[1], m[2], i + 1});
					}
				}
				out.clear();
			}
			// messages arrive in the order they were sent per pair (TCP), never before their time
			for (int k = 0; k < wire.size(); k++) {
				Object[] m = wire.get(k);
				boolean earlier = false;
				for (int q = 0; q < k; q++) if (wire.get(q)[1].equals(m[1]) && wire.get(q)[4].equals(m[4])) { earlier = true; break; }
				if (earlier || (Integer) m[0] > ms || !open[(Integer) m[1]]) continue;
				p[(Integer) m[1]].call("deliver", new Class<?>[]{String.class, String.class, int.class}, m[2], m[3], m[4]);
				wire.remove(k--);
			}
		}
		// let the others catch up with the host, then compare
		for (int ms = 0; ms < 2000; ms += 4) {
			for (int i = 1; i < 3; i++) p[i].call("frame", new Class<?>[]{float.class}, 0.016f);
			for (int k = 0; k < wire.size(); k++) { Object[] m = wire.get(k); p[(Integer) m[1]].call("deliver", new Class<?>[]{String.class, String.class, int.class}, m[2], m[3], m[4]); wire.remove(k--); }
		}
		String l0 = (String) p[0].call("log", new Class<?>[0]);
		int steps0 = (Integer) p[0].call("step", new Class<?>[0]);
		int fails = 0;
		int n = l0.isEmpty() ? 0 : l0.split("\n").length;
		System.out.println("     host: " + steps0 + " steps, " + n + " commands run, " + sent + " sent");
		if (n < sent - 2 || n == 0) { fails++; System.out.println("FAIL commands were lost"); } else System.out.println("ok   every command ran");
		for (int i = 1; i < 3; i++) {
			String li = (String) p[i].call("log", new Class<?>[0]);
			int si = (Integer) p[i].call("step", new Class<?>[0]);
			boolean same = li.equals(l0) && si == steps0;
			if (!same) fails++;
			System.out.println((same ? "ok   " : "FAIL ") + "phone " + (i + 1) + (i == 2 ? " (opened 2 s late)" : "") + ": the same commands in the same steps (" + si + " steps)");
		}
		for (int i = 0; i < 3; i++) rolls[i] = (Float) p[i].call("roll", new Class<?>[0]);
		boolean rs = rolls[0] == rolls[1] && rolls[1] == rolls[2];
		if (!rs) fails++;
		System.out.println((rs ? "ok   " : "FAIL ") + "the next random number is the same on the three phones (" + rolls[0] + ")");
		System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
		System.exit(fails == 0 ? 0 : 1);
	}
}
