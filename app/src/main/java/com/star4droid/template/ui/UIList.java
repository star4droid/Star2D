package com.star4droid.template.ui;

import com.star4droid.template.Items.UIHolder;
import com.star4droid.template.game.Tables;

import java.util.ArrayList;
import java.util.List;

/**
 * Lists made from data while the game runs: design ONE row (or card) in the UI Maker, then repeat it for a number of
 * items or for every row of a data table. The widgets of row number n get the id of the designed one + "_" + n
 * (title_0, title_1...), so the usual UI blocks and code reach them. Put the row inside a Linear layout, a Grid or a
 * Scroll view so the copies line up by themselves.
 */
public final class UIList {
	/** Tap on a row: its number, from 0. */
	public interface Click {
		void run(int index);
	}

	private static final String MARK = "listOf";

	private UIList() {}

	/** Id of the widget {@code id} inside row {@code index}. */
	public static String idOf(String id, int index) {
		return id + "_" + index;
	}

	/** The widget {@code id} of row {@code index} (set its text, image, value, events). */
	public static UINodeRef item(UIHolder holder, String id, int index) {
		return new UINodeRef(holder, idOf(id, index));
	}

	/**
	 * Shows {@code count} copies of the widget {@code templateId} (with everything inside it) next to it, replacing the
	 * copies made before; the designed one is hidden and kept as the pattern. Returns how many rows there are now.
	 */
	public static int fill(UIHolder holder, String templateId, int count) {
		UIView v = holder == null ? null : holder.ui();
		UINode t = v == null ? null : v.node(templateId);
		if (t == null || t.parent == null) return 0;
		UINode parent = t.parent;
		for (int i = parent.children.size() - 1; i >= 0; i--) {
			UINode c = parent.children.get(i);
			if (c != t && c.props.has(MARK) && templateId.equals(c.props.get(MARK).getAsString())) c.removeFromParent();
		}
		t.visible = false;
		int at = t.indexInParent() + 1, n = Math.max(0, Math.min(500, count));
		for (int i = 0; i < n; i++) {
			UINode c = t.copyDeep();
			final int index = i;
			c.walk(new UINode.Visitor() {
				public void visit(UINode node) {
					node.id = idOf(node.id, index);
				}
			});
			c.visible = true;
			c.props.addProperty(MARK, templateId);
			parent.addChild(at + i, c);
		}
		v.rebuild();
		return n;
	}

	/** Calls {@code click} with the row number when the widget {@code id} of any of the first {@code count} rows is tapped. */
	public static void onClick(UIHolder holder, String id, int count, final Click click) {
		if (holder == null || click == null) return;
		for (int i = 0; i < count; i++) {
			final int index = i;
			item(holder, id, i).onClick(new Runnable() {
				public void run() {
					click.run(index);
				}
			});
		}
	}

	/**
	 * One row per row of the data table data/NAME.csv: inside each copy, a widget whose id is the name of a column gets
	 * that cell (a label, button or text field its text; an image or icon its picture). Returns the number of rows.
	 */
	public static int fillFromTable(UIHolder holder, String templateId, String table) {
		List<String> rows = Tables.rows(table);
		int n = fill(holder, templateId, rows.size());
		Tables.Table t = Tables.table(table);
		ArrayList<String> cols = t.columns;
		for (int i = 0; i < n; i++)
			for (int c = 0; c < cols.size(); c++) {
				UINodeRef r = item(holder, cols.get(c), i);
				if (!r.exists()) continue;
				String cell = t.get(rows.get(i), cols.get(c));
				UINode node = r.node();
				String type = node == null || node.type == null ? "" : node.type.toLowerCase();
				if (type.contains("image") || type.contains("icon")) r.setImage(cell);
				else r.setText(cell);
			}
		return n;
	}
}
