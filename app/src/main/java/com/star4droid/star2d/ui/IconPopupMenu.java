package com.star4droid.star2d.ui;

import android.content.Context;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.PopupMenu;

/**
 * A PopupMenu that shows as an {@link IconMenu}: the same items, each with its icon (MenuItem.setIcon with a drawable
 * resource id through {@link #icon}), red for "delete". Call sites keep the PopupMenu code: add items, set the
 * listener, show().
 */
public class IconPopupMenu extends PopupMenu {
	private final Context c;
	private final View anchor;
	private OnMenuItemClickListener listener;
	private final android.util.SparseIntArray icons = new android.util.SparseIntArray();
	private final android.util.SparseBooleanArray danger = new android.util.SparseBooleanArray();

	public IconPopupMenu(Context c, View anchor) {
		super(c, anchor);
		this.c = c;
		this.anchor = anchor;
	}

	/** The icon (drawable resource) of the item with this id; danger: shown in red (delete). */
	public IconPopupMenu icon(int itemId, int res, boolean dangerous) {
		icons.put(itemId, res);
		danger.put(itemId, dangerous);
		return this;
	}

	public IconPopupMenu icon(int itemId, int res) {
		return icon(itemId, res, false);
	}

	@Override
	public void setOnMenuItemClickListener(OnMenuItemClickListener l) {
		listener = l;
		super.setOnMenuItemClickListener(l);
	}

	@Override
	public void show() {
		Menu m = getMenu();
		java.util.ArrayList<MenuItem> items = new java.util.ArrayList<>();
		for (int i = 0; i < m.size(); i++) if (m.getItem(i).isVisible()) items.add(m.getItem(i));
		// the order the items were given (PopupMenu sorts by "order")
		java.util.Collections.sort(items, (a, b) -> Integer.compare(a.getOrder(), b.getOrder()));
		IconMenu im = new IconMenu(c);
		for (MenuItem it : items) {
			int id = it.getItemId();
			boolean bad = danger.get(id, false);
			im.add(icons.get(id, 0), bad ? 0xFFFF8A80 : Ui.TEXT_2, String.valueOf(it.getTitle()), () -> {
				if (listener != null) listener.onMenuItemClick(it);
			});
		}
		im.show(anchor);
	}
}
