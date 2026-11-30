package com.star4droid.template.kit;

import java.util.ArrayList;

/** A list variable for blocks and scripts: numbers, texts or elements, in order. Positions start at 1 like the blocks show them. */
public class KList extends ArrayList<Object> {
	private static final long serialVersionUID = 1L;

	public KList() {
	}

	/** The value at a position (1 = first), or null when the position does not exist. */
	public Object at(float position) {
		int i = Math.round(position) - 1;
		return i < 0 || i >= size() ? null : get(i);
	}
}
