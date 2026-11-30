package com.star4droid.template.kit;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.template.Items.StageImp;

/**
 * Touch gestures as scene events: tap, double tap, long press, drag (start / move / end) and pinch. The detector only
 * listens (it never takes a touch away from buttons or joysticks), and a gesture that starts on a UI element is left to
 * that element. Points are given in the world (px, y up) in 2D scenes and on the screen (px, y up) in 3D scenes.
 */
final class KitGestures implements GestureDetector.GestureListener {
	static float sx, sy;

	private final StageImp stage;
	private boolean dragging, dragOnUi, pinching;
	private final Vector2 tmp = new Vector2(), tmp2 = new Vector2();

	private KitGestures(StageImp stage) {
		this.stage = stage;
	}

	static GestureDetector detector(StageImp stage) {
		// half tap square 20 px, double tap within 0.4 s, long press after 0.6 s, fling window 0.15 s
		return new GestureDetector(20, 0.4f, 0.6f, 0.15f, new KitGestures(stage));
	}

	private StageImp live() {
		try {
			return stage.activeStage() == stage || stage.activeStage() == null ? stage : null;
		} catch (Throwable t) {
			return stage;
		}
	}

	private boolean overUi(float x, float y) {
		try {
			if (stage.UiStage == null) return false;
			tmp2.set(x, y);
			stage.UiStage.screenToStageCoordinates(tmp2);
			Actor a = stage.UiStage.hit(tmp2.x, tmp2.y, true);
			return a != null;
		} catch (Throwable t) {
			return false;
		}
	}

	/** Screen point (y down, as touches come) to the point the events give. */
	private Vector2 point(float x, float y, Vector2 out) {
		sx = x;
		sy = Gdx.graphics.getHeight() - y;
		out.set(x, y);
		try {
			if (!stage.is3D() && stage.GameStage != null) stage.GameStage.screenToStageCoordinates(out);
			else out.set(sx, sy);
		} catch (Throwable t) {
			out.set(sx, sy);
		}
		return out;
	}

	@Override
	public boolean touchDown(float x, float y, int pointer, int button) {
		return false;
	}

	@Override
	public boolean tap(float x, float y, int count, int button) {
		StageImp s = live();
		if (s == null || overUi(x, y)) return false;
		point(x, y, tmp);
		try {
			s.onTap(tmp.x, tmp.y, count);
		} catch (RuntimeException e) {
			Kit.log("onTap: " + e);
		}
		return false;
	}

	@Override
	public boolean longPress(float x, float y) {
		StageImp s = live();
		if (s == null || overUi(x, y)) return false;
		point(x, y, tmp);
		try {
			s.onLongPress(tmp.x, tmp.y);
		} catch (RuntimeException e) {
			Kit.log("onLongPress: " + e);
		}
		return false;
	}

	@Override
	public boolean fling(float velocityX, float velocityY, int button) {
		return false;
	}

	private float lastX, lastY;

	@Override
	public boolean pan(float x, float y, float deltaX, float deltaY) {
		StageImp s = live();
		if (s == null || pinching) return false;
		try {
			if (!dragging) {
				dragging = true;
				dragOnUi = overUi(x - deltaX, y - deltaY);
				if (dragOnUi) return false;
				point(x - deltaX, y - deltaY, tmp);
				lastX = tmp.x;
				lastY = tmp.y;
				s.onDragStart(tmp.x, tmp.y);
			}
			if (dragOnUi) return false;
			point(x, y, tmp);
			float dx = tmp.x - lastX, dy = tmp.y - lastY;
			lastX = tmp.x;
			lastY = tmp.y;
			s.onDrag(tmp.x, tmp.y, dx, dy);
		} catch (RuntimeException e) {
			Kit.log("onDrag: " + e);
		}
		return false;
	}

	@Override
	public boolean panStop(float x, float y, int pointer, int button) {
		StageImp s = live();
		boolean was = dragging && !dragOnUi;
		dragging = false;
		dragOnUi = false;
		if (s == null || !was) return false;
		point(x, y, tmp);
		try {
			s.onDragEnd(tmp.x, tmp.y);
		} catch (RuntimeException e) {
			Kit.log("onDragEnd: " + e);
		}
		return false;
	}

	@Override
	public boolean zoom(float initialDistance, float distance) {
		StageImp s = live();
		if (s == null || initialDistance <= 0) return false;
		pinching = true;
		float cx = (Gdx.input.getX(0) + Gdx.input.getX(1)) * 0.5f, cy = (Gdx.input.getY(0) + Gdx.input.getY(1)) * 0.5f;
		if (overUi(cx, cy)) return false;
		point(cx, cy, tmp);
		try {
			s.onPinch(distance / initialDistance, tmp.x, tmp.y);
		} catch (RuntimeException e) {
			Kit.log("onPinch: " + e);
		}
		return false;
	}

	@Override
	public boolean pinch(Vector2 initialPointer1, Vector2 initialPointer2, Vector2 pointer1, Vector2 pointer2) {
		return false;
	}

	@Override
	public void pinchStop() {
		pinching = false;
	}
}
