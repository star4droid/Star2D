package com.star4droid.star2d.ui.behaviors;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.star4droid.star2d.evo.R;
import com.star4droid.star2d.git.ui.FullPage;
import com.star4droid.star2d.ui.Dialogs;
import com.star4droid.star2d.ui.Tr;
import com.star4droid.star2d.ui.Ui;

import java.util.ArrayList;

/**
 * The States behavior as a picture: the states as boxes around a circle, the automatic changes between them as arrows
 * ("after 2 s", "on seen"). States and transitions are added, renamed and removed here; every change is saved at once
 * into the behavior's parameters (states, startState, transitions).
 */
public final class StatesDialog {
	public interface Result {
		void on(String states, String start, String transitions);
	}

	private final Activity a;
	private final Result result;
	private final ArrayList<String> states = new ArrayList<String>();
	/** from ("*" = any state), to, "after" | "on", value. */
	private final ArrayList<String[]> trans = new ArrayList<String[]>();
	private String start = "";
	private Graph graph;
	private LinearLayout list;

	private StatesDialog(Activity a, Result r) {
		this.a = a;
		this.result = r;
	}

	public static void show(Activity a, String title, String states, String start, String transitions, Result r) {
		StatesDialog d = new StatesDialog(a, r);
		if (states != null)
			for (String s : states.split(",")) if (!s.trim().isEmpty() && !d.states.contains(s.trim())) d.states.add(s.trim());
		d.start = start == null ? "" : start.trim();
		if (transitions != null)
			for (String part : transitions.split(";")) {
				int gt = part.indexOf('>'), colon = part.indexOf(':');
				if (gt <= 0 || colon <= gt) continue;
				String cond = part.substring(colon + 1).trim();
				int sp = cond.indexOf(' ');
				if (sp <= 0) continue;
				String kind = cond.substring(0, sp).trim().toLowerCase(java.util.Locale.ROOT);
				if (!kind.equals("after") && !kind.equals("on")) continue;
				d.trans.add(new String[]{part.substring(0, gt).trim(), part.substring(gt + 1, colon).trim(), kind, cond.substring(sp + 1).trim()});
			}
		d.build(title);
	}

	private int dp(float v) {
		return Ui.dp(a, v);
	}

	private String startState() {
		return states.contains(start) ? start : (states.isEmpty() ? "" : states.get(0));
	}

	private void save() {
		StringBuilder s = new StringBuilder(), t = new StringBuilder();
		for (String st : states) s.append(s.length() > 0 ? "," : "").append(st);
		for (String[] r : trans) t.append(t.length() > 0 ? ";" : "").append(r[0]).append('>').append(r[1]).append(':').append(r[2]).append(' ').append(r[3]);
		result.on(s.toString(), states.contains(start) ? start : "", t.toString());
	}

	private void changed() {
		save();
		fill();
		graph.invalidate();
	}

	private void build(String title) {
		FullPage page = new FullPage(a, title);
		page.addAction(R.drawable.ic_s2_add, Tr.t("st_add_state", "Add state"), v -> addState());
		page.addAction(R.drawable.ic_s2_link, Tr.t("st_add_trans", "Add transition"), v -> editTransition(-1, null));
		page.addAction(R.drawable.ic_s2_help, Tr.t("help", "Help"), v -> Dialogs.confirm(a, Tr.t("st_title", "States diagram"),
				Tr.t("st_help", "One state is active at a time. Put what each state does in the behavior's events: On state start, On state update and On state end (the Events button).\n\nAn arrow is an automatic change: after some seconds in the state, or when a signal arrives (block \"send signal to states\"). \"Any state\" as the start of an arrow works from every state (died, stunned).\n\nThe block \"go to state\" still switches at any time."),
				Tr.t("ok", "OK"), () -> {
				}));
		LinearLayout col = Ui.column(a);
		graph = new Graph(a);
		boolean land = Ui.isLandscape(a);
		ScrollView sv = new ScrollView(a);
		list = Ui.column(a);
		list.setPadding(dp(12), dp(8), dp(12), dp(24));
		sv.addView(list);
		if (land) {
			LinearLayout row = Ui.row(a);
			row.addView(graph, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
			row.addView(sv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
			col.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
		} else {
			col.addView(graph, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
			col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
		}
		page.content(col);
		fill();
		page.show();
	}

	// ------------------------------------------------------------------ lists

	private String condText(String[] r) {
		return r[2].equals("after") ? Tr.t("st_after", "after") + " " + r[3] + " " + Tr.t("st_seconds", "s") : Tr.t("st_on", "on") + " " + r[3];
	}

	private String fromText(String from) {
		return from.equals("*") ? Tr.t("st_any", "Any state") : from;
	}

	private void fill() {
		list.removeAllViews();
		list.addView(Ui.sectionLabel(a, Tr.t("st_states", "States")));
		String st = startState();
		for (int i = 0; i < states.size(); i++) {
			final String s = states.get(i);
			LinearLayout r = Ui.row(a);
			r.setGravity(Gravity.CENTER_VERTICAL);
			r.setPadding(dp(10), dp(2), dp(2), dp(2));
			r.setBackground(Ui.rounded(Ui.SURFACE, dp(10), s.equals(st) ? Ui.ACCENT : Ui.BORDER, dp(1)));
			TextView t = Ui.text(a, s + (s.equals(st) ? "  ·  " + Tr.t("st_start", "start") : ""), 14, Ui.TEXT);
			t.setTypeface(Typeface.DEFAULT_BOLD);
			r.addView(t, Ui.weight(1));
			r.addView(Ui.iconButton(a, R.drawable.ic_s2_more, Tr.t("more", "More"), v -> stateMenu(s)));
			LinearLayout.LayoutParams lp = Ui.matchWrap();
			lp.bottomMargin = dp(6);
			list.addView(r, lp);
		}
		list.addView(Ui.button(a, R.drawable.ic_s2_add, Tr.t("st_add_state", "Add state"), false, v -> addState()));
		TextView gap = Ui.sectionLabel(a, Tr.t("st_transitions", "Automatic changes"));
		gap.setPadding(0, dp(14), 0, dp(4));
		list.addView(gap);
		if (trans.isEmpty()) list.addView(Ui.text(a, Tr.t("st_no_trans", "None yet. Without them, switch with the block \"go to state\"."), 12.5f, Ui.TEXT_3));
		for (int i = 0; i < trans.size(); i++) {
			final int k = i;
			final String[] tr = trans.get(i);
			boolean broken = !(tr[0].equals("*") || states.contains(tr[0])) || !states.contains(tr[1]);
			LinearLayout r = Ui.row(a);
			r.setGravity(Gravity.CENTER_VERTICAL);
			r.setPadding(dp(10), dp(2), dp(2), dp(2));
			r.setBackground(Ui.rounded(Ui.SURFACE, dp(10), broken ? Ui.DANGER : Ui.BORDER, dp(1)));
			LinearLayout texts = Ui.column(a);
			TextView l1 = Ui.text(a, fromText(tr[0]) + "  →  " + tr[1], 13.5f, Ui.TEXT);
			l1.setTextDirection(View.TEXT_DIRECTION_LTR);
			texts.addView(l1);
			texts.addView(Ui.text(a, broken ? Tr.t("st_broken", "A state of this change no longer exists") : condText(tr), 12, broken ? Ui.DANGER : Ui.TEXT_3));
			r.addView(texts, Ui.weight(1));
			r.addView(Ui.iconButton(a, R.drawable.ic_s2_edit, Tr.t("edit", "Edit"), v -> editTransition(k, null)));
			r.addView(Ui.iconButton(a, R.drawable.ic_s2_delete, Tr.t("delete", "Delete"), v -> {
				trans.remove(k);
				changed();
			}));
			LinearLayout.LayoutParams lp = Ui.matchWrap();
			lp.bottomMargin = dp(6);
			list.addView(r, lp);
		}
		list.addView(Ui.button(a, R.drawable.ic_s2_link, Tr.t("st_add_trans", "Add transition"), false, v -> editTransition(-1, null)));
	}

	private String validName(String v, String except) {
		String s = v.trim();
		if (s.isEmpty() || s.contains(",") || s.contains(";") || s.contains(">") || s.contains(":") || s.equals("*")) return Tr.t("ui_bad_char", "Not allowed");
		if (!s.equals(except) && states.contains(s)) return Tr.t("ui_name_used", "Name already used");
		return null;
	}

	private void addState() {
		Dialogs.input(a, Tr.t("st_add_state", "Add state"), Tr.t("name", "Name"), "attack", v -> validName(v, null), v -> {
			states.add(v.trim());
			changed();
		});
	}

	private void stateMenu(final String s) {
		String[] items = {Tr.t("rename", "Rename"), Tr.t("st_make_start", "Start in this state"), Tr.t("st_trans_from", "Add a change from this state"),
				Tr.t("st_move_up", "Move earlier in the list"), Tr.t("delete", "Delete")};
		Dialogs.choose(a, s, items, i -> {
			if (i == 0) {
				Dialogs.input(a, Tr.t("rename", "Rename"), Tr.t("name", "Name"), s, v -> validName(v, s), v -> {
					String n = v.trim();
					states.set(states.indexOf(s), n);
					if (start.equals(s)) start = n;
					for (String[] t : trans) {
						if (t[0].equals(s)) t[0] = n;
						if (t[1].equals(s)) t[1] = n;
					}
					changed();
				});
			} else if (i == 1) {
				start = s;
				changed();
			} else if (i == 2) {
				editTransition(-1, s);
			} else if (i == 3) {
				int k = states.indexOf(s);
				if (k > 0) {
					states.add(k - 1, states.remove(k));
					changed();
				}
			} else if (i == 4) {
				if (states.size() <= 1) {
					Ui.toast(a, Tr.t("st_keep_one", "Keep at least one state"));
					return;
				}
				Dialogs.confirm(a, Tr.t("delete", "Delete"), s + "\n" + Tr.t("st_delete_msg", "Its automatic changes are removed too."), Tr.t("delete", "Delete"), () -> {
					states.remove(s);
					for (int k = trans.size() - 1; k >= 0; k--) if (trans.get(k)[0].equals(s) || trans.get(k)[1].equals(s)) trans.remove(k);
					changed();
				});
			}
		});
	}

	/** Asks from, to, condition and its value one after the other. index -1 = a new transition. */
	private void editTransition(final int index, final String presetFrom) {
		if (states.isEmpty()) return;
		final String[] cur = index >= 0 ? trans.get(index).clone() : new String[]{presetFrom == null ? "" : presetFrom, "", "after", "2"};
		final ArrayList<String> froms = new ArrayList<String>(states);
		froms.add("*");
		final Runnable askValue = () -> {
			boolean after = cur[2].equals("after");
			Dialogs.input(a, after ? Tr.t("st_ask_seconds", "Seconds in the state before changing") : Tr.t("st_ask_signal", "Name of the signal"),
					after ? null : Tr.t("st_signal_hint", "Send it with the block \"send signal to states\"."), index >= 0 && cur[3] != null && after == trans.get(index)[2].equals("after") ? cur[3] : (after ? "2" : "seen"), v -> {
						String s = v.trim();
						if (s.isEmpty() || s.contains(";")) return Tr.t("ui_bad_char", "Not allowed");
						if (after) {
							try {
								if (Float.parseFloat(s) < 0) return Tr.t("ui_bad_char", "Not allowed");
							} catch (Exception e) {
								return Tr.t("ui_bad_char", "Not allowed");
							}
						}
						return null;
					}, v -> {
						cur[3] = v.trim();
						if (index >= 0) trans.set(index, cur);
						else trans.add(cur);
						changed();
					});
		};
		final Runnable askKind = () -> Dialogs.choose(a, Tr.t("st_ask_when", "When does it change?"),
				new String[]{Tr.t("st_kind_after", "After some seconds in the state"), Tr.t("st_kind_on", "When a signal arrives")}, i -> {
					cur[2] = i == 0 ? "after" : "on";
					askValue.run();
				});
		final Runnable askTo = () -> {
			final ArrayList<String> tos = new ArrayList<String>();
			for (String s : states) if (!s.equals(cur[0])) tos.add(s);
			if (tos.isEmpty()) {
				Ui.toast(a, Tr.t("st_need_two", "Add a second state first"));
				return;
			}
			Dialogs.choose(a, fromText(cur[0]) + "  →  ?", tos.toArray(new String[0]), i -> {
				cur[1] = tos.get(i);
				askKind.run();
			});
		};
		if (presetFrom != null && index < 0) {
			askTo.run();
			return;
		}
		String[] labels = new String[froms.size()];
		for (int i = 0; i < labels.length; i++) labels[i] = fromText(froms.get(i));
		Dialogs.choose(a, Tr.t("st_ask_from", "From which state?"), labels, i -> {
			cur[0] = froms.get(i);
			askTo.run();
		});
	}

	// ------------------------------------------------------------------ the picture

	private final class Graph extends View {
		private final Paint box = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG),
				small = new Paint(Paint.ANTI_ALIAS_FLAG), pill = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final RectF r = new RectF();
		private final Path path = new Path();
		private float[] cx = new float[0], cy = new float[0], hw = new float[0];
		private float hh;

		Graph(Context c) {
			super(c);
			setBackgroundColor(0xFF101214);
			text.setColor(Ui.TEXT);
			text.setTextSize(dp(13));
			text.setTypeface(Typeface.DEFAULT_BOLD);
			text.setTextAlign(Paint.Align.CENTER);
			small.setColor(0xFFDDE3EA);
			small.setTextSize(dp(10.5f));
			small.setTextAlign(Paint.Align.CENTER);
			line.setStyle(Paint.Style.STROKE);
			line.setStrokeWidth(dp(1.6f));
			pill.setColor(0xF0202328);
		}

		private void layout() {
			int n = states.size();
			cx = new float[n];
			cy = new float[n];
			hw = new float[n];
			hh = dp(17);
			float w = getWidth(), h = getHeight(), maxHw = 0;
			for (int i = 0; i < n; i++) {
				hw[i] = Math.min(dp(64), Math.max(dp(30), text.measureText(states.get(i)) / 2 + dp(12)));
				maxHw = Math.max(maxHw, hw[i]);
			}
			float rx = Math.max(dp(20), w / 2 - maxHw - dp(14)), ry = Math.max(dp(20), h / 2 - hh - dp(22));
			for (int i = 0; i < n; i++) {
				double ang = -Math.PI / 2 + i * 2 * Math.PI / Math.max(1, n);
				cx[i] = n == 1 ? w / 2 : (float) (w / 2 + rx * Math.cos(ang));
				cy[i] = n == 1 ? h / 2 : (float) (h / 2 + ry * Math.sin(ang));
			}
		}

		/** Point on the edge of a box toward another point. */
		private void edge(int i, float tx, float ty, float[] out) {
			float dx = tx - cx[i], dy = ty - cy[i];
			if (Math.abs(dx) < 1e-3f && Math.abs(dy) < 1e-3f) {
				out[0] = cx[i];
				out[1] = cy[i];
				return;
			}
			float k = Math.min(hw[i] / Math.max(1e-3f, Math.abs(dx)), hh / Math.max(1e-3f, Math.abs(dy)));
			out[0] = cx[i] + dx * k;
			out[1] = cy[i] + dy * k;
		}

		private void arrow(Canvas c, float x0, float y0, float x1, float y1, float bend, String label, int color) {
			float mx = (x0 + x1) / 2, my = (y0 + y1) / 2, dx = x1 - x0, dy = y1 - y0, len = (float) Math.sqrt(dx * dx + dy * dy);
			if (len < 1) return;
			float nx = -dy / len, ny = dx / len, qx = mx + nx * bend, qy = my + ny * bend;
			line.setColor(color);
			path.reset();
			path.moveTo(x0, y0);
			path.quadTo(qx, qy, x1, y1);
			c.drawPath(path, line);
			// head, along the end of the curve
			float ax = x1 - qx, ay = y1 - qy, al = (float) Math.sqrt(ax * ax + ay * ay);
			if (al > 1) {
				ax /= al;
				ay /= al;
				float s = dp(8);
				path.reset();
				path.moveTo(x1, y1);
				path.lineTo(x1 - ax * s - ay * s * 0.5f, y1 - ay * s + ax * s * 0.5f);
				path.lineTo(x1 - ax * s + ay * s * 0.5f, y1 - ay * s - ax * s * 0.5f);
				path.close();
				box.setStyle(Paint.Style.FILL);
				box.setColor(color);
				c.drawPath(path, box);
			}
			if (label != null) {
				float lx = mx + nx * bend * 0.55f, ly = my + ny * bend * 0.55f, tw = small.measureText(label) / 2 + dp(5);
				r.set(lx - tw, ly - dp(8), lx + tw, ly + dp(8));
				c.drawRoundRect(r, dp(8), dp(8), pill);
				c.drawText(label, lx, ly + dp(3.5f), small);
			}
		}

		@Override
		protected void onDraw(Canvas c) {
			layout();
			int n = states.size();
			if (n == 0) return;
			float[] p0 = new float[2], p1 = new float[2];
			String st = startState();
			// arrows between states (two arrows between one pair bend to opposite sides)
			int[] anyCount = new int[n];
			for (String[] t : trans) {
				int to = states.indexOf(t[1]);
				if (to < 0) continue;
				if (t[0].equals("*")) {
					// from outside the circle
					float ox = cx[to] - getWidth() / 2f, oy = cy[to] - getHeight() / 2f, ol = (float) Math.sqrt(ox * ox + oy * oy);
					if (ol < 1) {
						ox = 0;
						oy = -1;
						ol = 1;
					}
					float side = anyCount[to]++ * dp(18);
					float sx = cx[to] + ox / ol * (hw[to] + dp(26)) - oy / ol * side, sy = cy[to] + oy / ol * (hh + dp(26)) + ox / ol * side;
					sx = Math.max(dp(6), Math.min(getWidth() - dp(6), sx));
					sy = Math.max(dp(12), Math.min(getHeight() - dp(6), sy));
					edge(to, sx, sy, p1);
					arrow(c, sx, sy, p1[0], p1[1], 0, "* " + condText(t), 0xFFFFB74D);
					continue;
				}
				int from = states.indexOf(t[0]);
				if (from < 0 || from == to) continue;
				edge(from, cx[to], cy[to], p0);
				edge(to, cx[from], cy[from], p1);
				arrow(c, p0[0], p0[1], p1[0], p1[1], dp(20), condText(t), 0xFF7FC8F8);
			}
			for (int i = 0; i < n; i++) {
				r.set(cx[i] - hw[i], cy[i] - hh, cx[i] + hw[i], cy[i] + hh);
				boolean isStart = states.get(i).equals(st);
				box.setStyle(Paint.Style.FILL);
				box.setColor(isStart ? 0xFF1F3B57 : Ui.SURFACE_2);
				c.drawRoundRect(r, dp(10), dp(10), box);
				line.setColor(isStart ? Ui.ACCENT : Ui.BORDER);
				c.drawRoundRect(r, dp(10), dp(10), line);
				String name = states.get(i);
				float max = hw[i] * 2 - dp(10);
				if (text.measureText(name) > max) name = name.substring(0, Math.max(1, text.breakText(name, true, max - text.measureText("…"), null))) + "…";
				c.drawText(name, cx[i], cy[i] + dp(4.5f), text);
			}
		}

		@Override
		public boolean onTouchEvent(MotionEvent e) {
			if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
			if (e.getAction() != MotionEvent.ACTION_UP) return false;
			for (int i = 0; i < states.size() && i < cx.length; i++)
				if (Math.abs(e.getX() - cx[i]) <= hw[i] + dp(6) && Math.abs(e.getY() - cy[i]) <= hh + dp(8)) {
					performClick();
					stateMenu(states.get(i));
					return true;
				}
			return true;
		}

		@Override
		public boolean performClick() {
			return super.performClick();
		}
	}
}
