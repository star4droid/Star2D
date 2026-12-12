import com.star4droid.template.game.StateMachine;

/** Headless checks of the state machine: order of enter / exit, parents, rules, timers, changes from inside state code. */
public class StateTest {
	static int fails, checks;
	static StringBuilder log = new StringBuilder();
	static int cargo;
	static boolean danger;

	static void check(boolean ok, String what) {
		checks++;
		if (!ok) {
			fails++;
			System.out.println("FAIL " + what + "   log=" + log);
		}
	}

	static StateMachine.State st(final String n) {
		return new StateMachine.State() {
			public void enter() { log.append("+").append(n).append(' '); }
			public void exit() { log.append("-").append(n).append(' '); }
			public void update(float dt) { log.append(n).append(' '); }
		};
	}

	public static void main(String[] a) {
		final StateMachine m = new StateMachine();
		m.add("work", st("work")).add("seek", "work", st("seek")).add("mine", "work", new StateMachine.State() {
			public void enter() { log.append("+mine "); }
			public void exit() { log.append("-mine "); }
			public void update(float dt) { cargo += 10; if (cargo >= 30) m.go("home"); }
		}).add("home", st("home")).add("flee", st("flee"));
		m.rule("seek", "mine", new StateMachine.Condition() { public boolean test() { return cargo == 0 && m.time() >= 0.5f; } });
		m.after("home", 1f, "seek");
		m.anyRule("flee", 10, new StateMachine.Condition() { public boolean test() { return danger; } });
		m.rule("flee", "seek", new StateMachine.Condition() { public boolean test() { return !danger; } });
		final String[] last = new String[2];
		m.onChange(new StateMachine.Listener() { public void changed(String f, String t) { last[0] = f; last[1] = t; } });
		check(m.current() == null, "not started");
		m.update(1); // nothing happens before the first go
		check(log.length() == 0, "idle before start");
		m.go("seek");
		check(log.toString().equals("+work +seek "), "enter parent then child");
		check(m.is("work") && m.is("seek") && !m.is("home") && "seek".equals(m.current()), "is / current");
		log.setLength(0);
		m.update(0.25f);
		check(log.toString().equals("work seek "), "update parent then child");
		log.setLength(0);
		m.update(0.3f); // time 0.55: rule seek -> mine, sibling inside the same parent
		check(log.toString().startsWith("-seek +mine "), "sibling change keeps the parent");
		check("seek".equals(last[0]) && "mine".equals(last[1]), "listener");
		m.update(0.1f);
		log.setLength(0);
		m.update(0.1f); // cargo reaches 30 inside update: go("home") from state code
		check(log.toString().contains("-mine -work +home"), "change from inside update, exits child then parent");
		check("home".equals(m.current()) && m.time() == 0, "home, time restarted");
		m.update(0.6f);
		check("home".equals(m.current()), "timer not yet");
		cargo = 0;
		m.update(0.5f);
		check("seek".equals(m.current()), "timer rule after 1 s");
		danger = true;
		log.setLength(0);
		m.update(0.01f);
		check("flee".equals(m.current()) && log.toString().startsWith("-seek -work +flee"), "any-state rule wins by priority");
		m.update(0.01f);
		check("flee".equals(m.current()), "any-state rule does not restart its target");
		danger = false;
		m.update(0.01f);
		check("seek".equals(m.current()), "back when safe");
		m.go("nowhere");
		check("seek".equals(m.current()), "unknown state ignored");
		log.setLength(0);
		m.go("seek");
		check(log.toString().equals("-seek +seek "), "re-entering restarts only that state");
		// two rules that bounce: must stop, not hang
		StateMachine b = new StateMachine();
		b.add("a", null).add("b", null);
		StateMachine.Condition yes = new StateMachine.Condition() { public boolean test() { return true; } };
		b.rule("a", "b", yes).rule("b", "a", yes);
		b.go("a");
		b.update(0.1f);
		check(b.current() != null, "bouncing rules end");
		System.out.println(fails == 0 ? "STATES OK (" + checks + " checks)" : "FAILED " + fails);
		System.exit(fails == 0 ? 0 : 1);
	}
}
