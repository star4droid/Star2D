package com.star4droid.star2d.CodeEditor;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;

import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion;
import io.github.rosemoe.sora.widget.component.EditorDiagnosticTooltipWindow;
import io.github.rosemoe.sora.widget.component.EditorTextActionWindow;

/**
 * The code editor's pop-ups (completion list, copy / paste bar, error tooltip) could open a moment after their screen
 * was closed: Android refused them (BadTokenException in EditorPopupWindow.show) and the app closed. These versions
 * only open while the editor is on a living screen, and a refused pop-up is just not shown.
 */
public final class SafePopups {
	private SafePopups() {}

	static boolean canShow(CodeEditor e) {
		if (e == null || e.getWindowToken() == null || !e.isAttachedToWindow()) return false;
		Context c = e.getContext();
		while (c instanceof ContextWrapper && !(c instanceof Activity)) c = ((ContextWrapper) c).getBaseContext();
		if (c instanceof Activity) {
			Activity a = (Activity) c;
			if (a.isFinishing() || a.isDestroyed()) return false;
		}
		return true;
	}

	public static void install(CodeEditor e) {
		try { e.replaceComponent(EditorAutoCompletion.class, new Completion(e)); } catch (Throwable ignored) {}
		try { e.replaceComponent(EditorTextActionWindow.class, new TextActions(e)); } catch (Throwable ignored) {}
		try { e.replaceComponent(EditorDiagnosticTooltipWindow.class, new Tooltip(e)); } catch (Throwable ignored) {}
	}

	public static final class Completion extends EditorAutoCompletion {
		public Completion(CodeEditor e) { super(e); }
		@Override public void show() {
			if (!canShow(getEditor())) return;
			try { super.show(); } catch (RuntimeException ignored) {}
		}
	}

	public static final class TextActions extends EditorTextActionWindow {
		public TextActions(CodeEditor e) { super(e); }
		@Override public void show() {
			if (!canShow(getEditor())) return;
			try { super.show(); } catch (RuntimeException ignored) {}
		}
	}

	public static final class Tooltip extends EditorDiagnosticTooltipWindow {
		public Tooltip(CodeEditor e) { super(e); }
		@Override public void show() {
			if (!canShow(getEditor())) return;
			try { super.show(); } catch (RuntimeException ignored) {}
		}
	}
}
