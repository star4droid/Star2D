package com.star4droid.template.behaviors.lib;

import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.behaviors.Behavior;
import com.star4droid.template.behaviors.BehaviorInfo;
import com.star4droid.template.behaviors.Block;
import com.star4droid.template.behaviors.Header;
import com.star4droid.template.behaviors.Param;

@BehaviorInfo(name = "States 3D", icon = "shuffle-variant", category = "Gameplay", targets = BehaviorInfo.Target.THREE_D, types = {"OBJ3D"},
		events = {"onStateStart(String state)", "onStateUpdate(String state)", "onStateEnd(String state)"},
		desc = "Gives the element named states (idle, patrol, chase, flee): one is active, and its events say when it starts, while it runs and when it ends. Put the logic of each state in those events, and switch with the blocks. Keeps enemy and unit logic tidy.")
public class States3D extends Behavior {
	@Header("States")
	@Param(desc = "Names of the states, separated by commas.")
	public String states = "idle,patrol,chase";
	@Param(desc = "State at start (empty = the first of the list).")
	public String startState = "";
	@Param(desc = "Automatic changes between states, drawn with the States diagram button: from>to:after 2 (seconds in the state) or from>to:on NAME (a signal sent with the block), separated by ; and * as from means any state.")
	public String transitions = "";
	@Param(desc = "Places of the boxes in the States diagram (written by the editor, not used by the game).")
	public String diagram = "";
	@Param(desc = "Writes every change of state to the game log (to find mistakes while testing).")
	public boolean logChanges = false;

	private String current = "", next;
	private float time, timer = -1;
	private String timerState;
	private boolean firing;

	private String[][] rules; // from, to, "after" | "on", value
	private String rulesText;
	private final java.util.HashSet<String> signals = new java.util.HashSet<String>();

	private void readRules() {
		rulesText = transitions;
		java.util.ArrayList<String[]> list = new java.util.ArrayList<String[]>();
		if (transitions != null)
			for (String part : transitions.split(";")) {
				int gt = part.indexOf('>'), colon = part.indexOf(':');
				if (gt <= 0 || colon <= gt) continue;
				String from = part.substring(0, gt).trim(), to = part.substring(gt + 1, colon).trim(), cond = part.substring(colon + 1).trim();
				int sp = cond.indexOf(' ');
				if (sp <= 0 || from.isEmpty() || to.isEmpty()) continue;
				String kind = cond.substring(0, sp).trim().toLowerCase(), value = cond.substring(sp + 1).trim();
				if (!kind.equals("after") && !kind.equals("on")) continue;
				list.add(new String[]{from, to, kind, value});
			}
		rules = list.toArray(new String[0][]);
	}

	/** The state the drawn transitions ask for now, or null. */
	private String ruleTarget() {
		if (rules == null || rulesText != transitions) readRules();
		for (int i = 0; i < rules.length; i++) {
			String[] r = rules[i];
			if (!(r[0].equals("*") || r[0].equals(current)) || r[1].equals(current) || !known(r[1])) continue;
			if (r[2].equals("on")) {
				if (signals.contains(r[3])) return r[1];
			} else {
				float secs;
				try {
					secs = Float.parseFloat(r[3]);
				} catch (Exception e) {
					continue;
				}
				if (time >= secs) return r[1];
			}
		}
		return null;
	}

	private boolean known(String s) {
		if (s == null) return false;
		String[] all = states.split(",");
		for (int i = 0; i < all.length; i++)
			if (all[i].trim().equals(s.trim())) return true;
		return false;
	}

	public void onStart() {
		String s = startState == null ? "" : startState.trim();
		if (s.isEmpty() || !known(s)) s = states.split(",")[0].trim();
		change(s);
	}

	private void change(String s) {
		if (firing) { // asked from inside a state event: switch when that event returns
			next = s;
			return;
		}
		firing = true;
		try {
			if (!current.isEmpty()) fire("onStateEnd", current);
			current = s;
			time = 0;
			timer = -1;
			if (logChanges) com.star4droid.template.Utils.GameLog.write("states", item.getName() + ": " + current);
			fire("onStateStart", current);
		} finally {
			firing = false;
		}
		flush(0);
	}

	private void flush(int depth) {
		if (next == null || depth > 8) {
			next = null;
			return;
		}
		String n = next;
		next = null;
		if (known(n)) change(n);
	}

	public void onUpdate(float dt) {
		if (current.isEmpty()) return;
		time += dt;
		if (timer >= 0) {
			timer -= dt;
			if (timer <= 0) {
				String t = timerState;
				timer = -1;
				if (known(t)) change(t);
			}
		}
		String byRule = ruleTarget();
		signals.clear();
		if (byRule != null) change(byRule);
		firing = true;
		try {
			fire("onStateUpdate", current);
		} finally {
			firing = false;
		}
		flush(0);
	}

	@Block(label = "go to state", desc = "Ends the current state and starts another one of the list (unknown names are ignored).", labelAr = "انتقل إلى الحالة", descAr = "ينهي الحالة الحالية ويبدأ أخرى من القائمة (الأسماء غير المعروفة تُهمل).", category = "States 3D", args = {"state"})
	public void goTo(String state) {
		if (state != null && known(state)) change(state.trim());
	}

	@Block(label = "go to state after", desc = "Switches after some seconds, unless the state changes before.", labelAr = "انتقل إلى الحالة بعد", descAr = "ينتقل بعد عدد من الثواني ما لم تتغير الحالة قبل ذلك.", category = "States 3D", args = {"state", "seconds"})
	public void goToAfter(String state, float seconds) {
		timerState = state == null ? "" : state.trim();
		timer = Math.max(0, seconds);
	}

	@Block(label = "send signal to states", desc = "Tells the drawn transitions that something happened (seen, hit, arrived): a transition \"on\" that name from the active state switches in the next frame.", labelAr = "أرسل إشارة للحالات", descAr = "يخبر الانتقالات المرسومة أن شيئاً حدث (رأى، أُصيب، وصل): الانتقال المعلق على هذا الاسم من الحالة النشطة ينفذ في الإطار التالي.", category = "States", args = {"signal"})
	public void signal(String signal) {
		if (signal != null && !signal.trim().isEmpty()) signals.add(signal.trim());
	}

	@Block(label = "state is", desc = "True while this state is the active one.", labelAr = "الحالة هي", descAr = "صحيح ما دامت هذه الحالة هي النشطة.", category = "States 3D", args = {"state"})
	public boolean isState(String state) {
		return state != null && current.equals(state.trim());
	}

	@Block(label = "current state", desc = "Name of the active state.", labelAr = "الحالة الحالية", descAr = "اسم الحالة النشطة.", category = "States 3D")
	public String getState() {
		return current;
	}

	@Block(label = "time in state", desc = "Seconds since the active state started.", labelAr = "الزمن في الحالة", descAr = "الثواني منذ بدء الحالة النشطة.", category = "States 3D")
	public float getStateTime() {
		return time;
	}
}
