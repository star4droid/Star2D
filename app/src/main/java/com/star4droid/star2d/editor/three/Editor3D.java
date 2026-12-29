package com.star4droid.star2d.editor.three;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Plane;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.items.Editor3DItem;
import com.star4droid.star2d.editor.items.EditorItem;
import com.star4droid.star2d.editor.utils.EditorAction;
import com.star4droid.template.d3.Assets3D;
import com.star4droid.template.d3.Object3D;
import com.star4droid.template.d3.Quality3D;
import com.star4droid.template.d3.World3D;

/**
 * The 3D viewport of the editor: renders the scene's {@link World3D} with an orbit camera, draws the grid, the icons of
 * lights / cameras and the gizmo of the selected element (move / scale / rotate arrows and rings), and turns touches
 * into camera moves, selection and gizmo drags (with undo).
 *
 * Touch: tap = select (empty = deselect), drag on empty space = orbit, two fingers = pan + pinch zoom,
 * double tap = focus, drag on an arrow / ring = edit along that axis, drag on the center = move on the ground plane.
 */
public class Editor3D {
	public final LibgdxEditor editor;
	public final World3D world;
	public final PerspectiveCamera cam = new PerspectiveCamera(60, 16, 9);
	private final ShapeRenderer shapes = new ShapeRenderer();
	/** Orbit camera: target point, angles (degrees), distance. */
	public final Vector3 target = new Vector3(0, 0.5f, 0);
	public float yaw = 35, pitch = -28, distance = 14;
	/** Snap moves to 0.25 m, rotations to 15 degrees, scales to 0.1. */
	public boolean snap = false;
	/** Gizmo axes follow the element's rotation (move / scale). */
	public boolean localAxes = false;
	/** Touches go to the 2D layer (HUD / UI elements) instead of the 3D world. */
	public boolean edit2D = false;
	public boolean showGrid = true;
	/** While editing the 2D layer: draw the 3D picture behind it (off = a normal 2D canvas with grid and frame). */
	public boolean show3DBehind = false;
	/** Draw the collider of the selected element (saved for the editor). */
	public static boolean showColliders = true;
	/** Collider editor on: handles on the collider faces instead of the gizmo. */
	public boolean colliderEdit = false;
	private Actor colliderTarget;
	private final ShapeRenderer screen = new ShapeRenderer();
	/** Terrain editor (brushes) while a terrain is being edited, else idle. */
	public final TerrainSession terrain = new TerrainSession(this);
	/** NavGrid elements on the ground (draw, pick, paint, move). */
	private final NavGrid3D navGrids = new NavGrid3D(this);

	public boolean terrainMode() {
		return terrain.item != null;
	}

	/** Editor viewport quality (independent of the game's). */
	public static String editorQuality = "MEDIUM";

	public Editor3D(LibgdxEditor editor) {
		this.editor = editor;
		world = new World3D(null);
		world.editor = true;
		world.editorCameraLocked = true;
		world.bakeScene = editor.getScene();
		cam.near = 0.05f;
		cam.far = 1000f;
		Assets3D.projectPath = editor.getProject().getPath();
		try {
			showColliders = Gdx.app.getPreferences("star2d_editor3d").getBoolean("showColliders", true);
		} catch (Throwable ignored) {
		}
		updateCamera();
	}

	public static void setShowColliders(boolean on) {
		showColliders = on;
		try {
			com.badlogic.gdx.Preferences p = Gdx.app.getPreferences("star2d_editor3d");
			p.putBoolean("showColliders", on);
			p.flush();
		} catch (Throwable ignored) {
		}
	}

	/** Switches between editing the 3D world and the 2D layer (HUD / UI); a selected element of the other side is released. */
	public void setEdit2D(boolean on) {
		if (edit2D == on) return;
		edit2D = on;
		colliderEdit = false;
		Actor sel = editor.getSelectedActor();
		boolean side3D = sel instanceof Editor3DItem || sel instanceof com.star4droid.star2d.editor.items.EditorNavGridItem;
		if (sel != null && side3D == on) editor.deselect3D();
	}

	/** Turns the collider editor on / off for the selected element; false when it has no collider. */
	public boolean toggleColliderEdit() {
		Editor3DItem it = selected3D();
		if (colliderEdit || it == null || !hasCollider(it)) {
			colliderEdit = false;
			return false;
		}
		colliderEdit = true;
		colliderTarget = it;
		return true;
	}

	public static boolean hasCollider(Editor3DItem it) {
		return it != null && it.obj != null && it.obj.getDef() != null && it.obj.getDef().Body != null
				&& !"NONE".equalsIgnoreCase(it.obj.getDef().Body) && it.obj.getDef().Mesh != null && !"EMPTY".equalsIgnoreCase(it.obj.getDef().Mesh);
	}

	public void configure(PropertySet<String, Object> config) {
		try {
			com.star4droid.template.Utils.PropertySet<String, Object> p = new com.star4droid.template.Utils.PropertySet<String, Object>();
			if (config != null) p.putAll(config);
			world.configure(p);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "editor config: " + t);
		}
	}

	/** The editor camera's angles as last drawn, read by the view gizmo overlay (UI thread). */
	public static volatile float shownYaw = 35, shownPitch = -28;

	public void updateCamera() {
		pitch = MathUtils.clamp(pitch, -89, 89);
		shownYaw = yaw;
		shownPitch = pitch;
		distance = MathUtils.clamp(distance, 0.5f, 600f);
		float cp = MathUtils.cosDeg(pitch), sp = MathUtils.sinDeg(pitch);
		cam.position.set(target.x + MathUtils.sinDeg(yaw) * cp * distance, target.y - sp * distance, target.z + MathUtils.cosDeg(yaw) * cp * distance);
		cam.up.set(Vector3.Y);
		cam.lookAt(target);
		cam.viewportWidth = Math.max(1, Gdx.graphics.getWidth());
		cam.viewportHeight = Math.max(1, Gdx.graphics.getHeight());
		cam.far = Math.max(200f, distance * 20f);
		// a farther near plane = much finer depth: close surfaces (a road on the grass) no longer flicker
		cam.near = MathUtils.clamp(distance * 0.02f, 0.05f, 0.6f);
		cam.update();
	}

	// ------------------------------------------------------------------ views

	public void viewTop() {
		pitch = -89;
		yaw = 0;
		updateCamera();
	}

	public void viewFront() {
		pitch = -5;
		yaw = 0;
		updateCamera();
	}

	public void viewSide() {
		pitch = -5;
		yaw = 90;
		updateCamera();
	}

	public void viewPerspective() {
		pitch = -28;
		yaw = 35;
		updateCamera();
	}

	public void focusSelected() {
		Editor3DItem it = selected3D();
		if (it == null) {
			target.set(0, 0.5f, 0);
		} else if (it.obj != null) {
			it.obj.center(target);
			distance = Math.max(3f, it.obj.getSizeX() + it.obj.getSizeY() + it.obj.getSizeZ()) * 1.6f;
		} else target.set(it.px(), it.py(), it.pz());
		updateCamera();
	}

	// ------------------------------------------------------------------ view glide (view gizmo)

	private float turnFromYaw, turnFromPitch, turnGoalYaw, turnGoalPitch, turnT = 1f;

	/** Turns the orbit camera smoothly to look from the given angles (degrees), the short way round. */
	public void glideView(float goalYaw, float goalPitch) {
		turnFromYaw = yaw;
		turnFromPitch = pitch;
		float d = ((goalYaw - yaw) % 360f + 540f) % 360f - 180f;
		turnGoalYaw = yaw + d;
		turnGoalPitch = MathUtils.clamp(goalPitch, -89, 89);
		turnT = 0f;
	}

	/** Turns the view by a drag on the view gizmo (same feel as dragging the viewport); stops a glide. */
	public void orbitBy(float dx, float dy) {
		turnT = 1f;
		yaw -= dx * 0.4f;
		pitch -= dy * 0.4f;
		updateCamera();
	}

	private void stepTurn(float dt) {
		if (turnT >= 1f) return;
		turnT = Math.min(1f, turnT + dt / 0.35f);
		float k = com.badlogic.gdx.math.Interpolation.smooth.apply(turnT);
		yaw = MathUtils.lerp(turnFromYaw, turnGoalYaw, k);
		pitch = MathUtils.lerp(turnFromPitch, turnGoalPitch, k);
		if (turnT >= 1f) yaw = ((yaw % 360f) + 360f) % 360f;
	}

	// ------------------------------------------------------------------ camera glide (pivot editing)

	private final Vector3 flyFrom = new Vector3(), flyGoal = new Vector3();
	private float flyFromDist, flyGoalDist, flyT = 1f;

	/** Glides the orbit camera to look at {@code at} from {@code dist} meters (keeps the viewing angle). */
	public void flyTo(Vector3 at, float dist) {
		flyFrom.set(target);
		flyFromDist = distance;
		flyGoal.set(at);
		flyGoalDist = MathUtils.clamp(dist, 1f, 400f);
		flyT = 0f;
	}

	/** The camera glides or an animation is previewed: every frame shows something new. */
	public boolean animating() {
		return turnT < 1f || flyT < 1f || (world != null && world.isAnimPreview());
	}

	private void stepFly(float dt) {
		if (flyT >= 1f) return;
		flyT = Math.min(1f, flyT + dt / 0.5f);
		float k = com.badlogic.gdx.math.Interpolation.smooth.apply(flyT);
		target.set(flyFrom).lerp(flyGoal, k);
		distance = MathUtils.lerp(flyFromDist, flyGoalDist, k);
	}

	public Editor3DItem selected3D() {
		Actor a = editor.getSelectedActor();
		return a instanceof Editor3DItem ? (Editor3DItem) a : null;
	}

	// ------------------------------------------------------------------ a part (node) of the selected model

	private String partId;
	private Editor3DItem partOwner;
	private final Matrix4 partWorld = new Matrix4(), partParentInv = new Matrix4();
	private final Vector3 partStartT = new Vector3(), partStartS = new Vector3();
	private final Quaternion partStartQ = new Quaternion(), partQ = new Quaternion();
	private final Vector3[] partAxes = {new Vector3(), new Vector3(), new Vector3()};
	private String partStartText;

	/** The gizmo edits this part of the model instead of the whole element (until another element is selected). */
	public void selectPart(Editor3DItem owner, String id) {
		partOwner = owner;
		partId = id;
	}

	public void clearPart() {
		partOwner = null;
		partId = null;
	}

	/** Id of the selected part of this element, or null. */
	public String partOf(Editor3DItem it) {
		return it != null && it == partOwner && it == selected3D() ? partId : null;
	}

	private com.badlogic.gdx.graphics.g3d.model.Node partNode() {
		if (partId == null) return null;
		Editor3DItem it = selected3D();
		if (it == null || it != partOwner || it.obj == null || it.obj.instance == null) {
			clearPart();
			return null;
		}
		com.badlogic.gdx.graphics.g3d.model.Node n = it.obj.instance.getNode(partId, true);
		if (n == null) clearPart();
		return n;
	}

	// ------------------------------------------------------------------ draw

	private final Vector3 tmp = new Vector3(), tmp2 = new Vector3(), tmp3 = new Vector3();

	private final com.badlogic.gdx.utils.ObjectSet<Object> live = new com.badlogic.gdx.utils.ObjectSet<Object>(), liveLights = new com.badlogic.gdx.utils.ObjectSet<Object>(),
			liveCams = new com.badlogic.gdx.utils.ObjectSet<Object>();

	/**
	 * In the editor every 3D object belongs to an element of the scene. One left in the world without its element (a
	 * scene reloaded while the defaults were being added, an element rebuilt after an error) was drawn forever and could
	 * not be selected or deleted: drop it.
	 */
	private void pruneGhosts() {
		for (int i = world.objects.size - 1; i >= 0; i--) {
			com.star4droid.template.d3.Object3D o = world.objects.get(i);
			if (!live.contains(o)) world.remove(o);
		}
		for (int i = world.lights.size - 1; i >= 0; i--) {
			if (!liveLights.contains(world.lights.get(i))) world.removeLight(world.lights.get(i));
		}
		for (int i = world.cameras.size - 1; i >= 0; i--) {
			if (!liveCams.contains(world.cameras.get(i))) world.cameras.removeIndex(i);
		}
	}

	public void render() {
		float dt = Math.min(0.05f, Gdx.graphics.getDeltaTime());
		stepFly(dt);
		stepTurn(dt);
		updateCamera();
		Object[] gameQuality = Quality3D.snapshot();
		Quality3D.setLevel(editorQuality, false);
		Quality3D.renderScale = 1f;
		live.clear();
		liveLights.clear();
		liveCams.clear();
		for (Actor a : editor.getActors()) {
			if (a instanceof Editor3DItem) {
				Editor3DItem it = (Editor3DItem) a;
				if (it.obj != null) {
					it.obj.selected = (a == editor.getSelectedActor()) || editor.isInMulti(a.getName());
					live.add(it.obj);
				}
				if (it.light != null) liveLights.add(it.light);
				if (it.camera != null) liveCams.add(it.camera);
			}
		}
		pruneGhosts();
		world.camera = cam;
		terrain.update(dt);
		world.update(dt, false);
		world.render(cam, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
		Quality3D.restore(gameQuality);
		Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
		Gdx.gl.glEnable(GL20.GL_BLEND);
		Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		shapes.setProjectionMatrix(cam.combined);
		if (showGrid) drawGrid();
		drawIcons();
		navGrids.draw(shapes);
		shapes.setProjectionMatrix(cam.combined);
		editor.pathDraw.draw3D(shapes, cam);
		shapes.setProjectionMatrix(cam.combined);
		Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
		Editor3DItem sel = selected3D();
		if (colliderEdit && (sel == null || sel != colliderTarget || !hasCollider(sel))) colliderEdit = false;
		if ((showColliders || colliderEdit) && hasCollider(sel)) drawCollider(sel);
		if (terrainMode()) {
			Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
			shapes.setProjectionMatrix(cam.combined);
			terrain.drawCursor(shapes);
			Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
		} else if (pivotEditing()) drawPivot();
		else if (colliderEdit) drawColliderHandles(sel);
		else drawGizmo();
		Gdx.gl.glEnable(GL20.GL_BLEND);
	}

	// ------------------------------------------------------------------ collider

	private static final Color COLLIDER = new Color(0.3f, 1f, 0.55f, 0.95f);
	private static final Color HANDLE_FILL = new Color(1f, 0.6f, 0.1f, 1f);
	private final Vector3 cHalf = new Vector3(), cCenter = new Vector3(), cw = new Vector3(), cw2 = new Vector3();

	/** Local collider point (meters, rotated with the element) to world. */
	private Vector3 cwp(Editor3DItem it, float x, float y, float z, Vector3 out) {
		return out.set(x, y, z).mul(it.obj.rotation).add(it.obj.position);
	}

	private void cline(Editor3DItem it, float x1, float y1, float z1, float x2, float y2, float z2) {
		shapes.line(cwp(it, x1, y1, z1, cw), cwp(it, x2, y2, z2, cw2));
	}

	/** Ring around the local Y axis (axis 1), X axis (0) or Z axis (2). */
	private void cring(Editor3DItem it, float cx, float cy, float cz, float r, int axis, float from, float to) {
		int seg = 28;
		float px = 0, py = 0, pz = 0;
		for (int i = 0; i <= seg; i++) {
			float a = from + (to - from) * i / seg;
			float u = MathUtils.cos(a) * r, v = MathUtils.sin(a) * r;
			float x = cx, y = cy, z = cz;
			if (axis == 1) { x += u; z += v; } else if (axis == 0) { y += v; z += u; } else { x += u; y += v; }
			if (i > 0) cline(it, px, py, pz, x, y, z);
			px = x; py = y; pz = z;
		}
	}

	private void drawCollider(Editor3DItem it) {
		it.obj.colliderBox(cHalf, cCenter);
		String k = it.obj.colliderKind();
		float hx = cHalf.x, hy = cHalf.y, hz = cHalf.z, cx = cCenter.x, cy = cCenter.y, cz = cCenter.z;
		Gdx.gl.glLineWidth(2.5f);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		shapes.setColor(COLLIDER);
		if ("SPHERE".equals(k)) {
			float r = Math.max(hx, Math.max(hy, hz));
			cring(it, cx, cy, cz, r, 0, 0, MathUtils.PI2);
			cring(it, cx, cy, cz, r, 1, 0, MathUtils.PI2);
			cring(it, cx, cy, cz, r, 2, 0, MathUtils.PI2);
		} else if ("CAPSULE".equals(k) || "CYLINDER".equals(k) || "CONE".equals(k)) {
			float r = "CYLINDER".equals(k) ? hx : Math.max(hx, hz);
			float h = "CAPSULE".equals(k) ? Math.max(0.005f, hy - r) : hy;
			if ("CONE".equals(k)) {
				cring(it, cx, cy - h, cz, r, 1, 0, MathUtils.PI2);
				cline(it, cx + r, cy - h, cz, cx, cy + h, cz);
				cline(it, cx - r, cy - h, cz, cx, cy + h, cz);
				cline(it, cx, cy - h, cz + r, cx, cy + h, cz);
				cline(it, cx, cy - h, cz - r, cx, cy + h, cz);
			} else {
				cring(it, cx, cy - h, cz, r, 1, 0, MathUtils.PI2);
				cring(it, cx, cy + h, cz, r, 1, 0, MathUtils.PI2);
				cline(it, cx + r, cy - h, cz, cx + r, cy + h, cz);
				cline(it, cx - r, cy - h, cz, cx - r, cy + h, cz);
				cline(it, cx, cy - h, cz + r, cx, cy + h, cz + r);
				cline(it, cx, cy - h, cz - r, cx, cy + h, cz - r);
				if ("CAPSULE".equals(k)) {
					cring(it, cx, cy + h, cz, r, 2, 0, MathUtils.PI);
					cring(it, cx, cy - h, cz, r, 2, MathUtils.PI, MathUtils.PI2);
					cring(it, cx, cy + h, cz, r, 0, 0, MathUtils.PI);
					cring(it, cx, cy - h, cz, r, 0, MathUtils.PI, MathUtils.PI2);
				}
			}
		} else {
			// BOX, and the bounds of MESH / CONVEX colliders (they follow the model)
			if (!"BOX".equals(k)) shapes.setColor(COLLIDER.r, COLLIDER.g, COLLIDER.b, 0.55f);
			for (int sy = -1; sy <= 1; sy += 2) {
				cline(it, cx - hx, cy + sy * hy, cz - hz, cx + hx, cy + sy * hy, cz - hz);
				cline(it, cx + hx, cy + sy * hy, cz - hz, cx + hx, cy + sy * hy, cz + hz);
				cline(it, cx + hx, cy + sy * hy, cz + hz, cx - hx, cy + sy * hy, cz + hz);
				cline(it, cx - hx, cy + sy * hy, cz + hz, cx - hx, cy + sy * hy, cz - hz);
			}
			cline(it, cx - hx, cy - hy, cz - hz, cx - hx, cy + hy, cz - hz);
			cline(it, cx + hx, cy - hy, cz - hz, cx + hx, cy + hy, cz - hz);
			cline(it, cx + hx, cy - hy, cz + hz, cx + hx, cy + hy, cz + hz);
			cline(it, cx - hx, cy - hy, cz + hz, cx - hx, cy + hy, cz + hz);
		}
		shapes.end();
		Gdx.gl.glLineWidth(1f);
	}

	/** Handle i (0..5 = +X -X +Y -Y +Z -Z) of the collider, local point. */
	private boolean handleLocal(Editor3DItem it, int i, Vector3 out) {
		it.obj.colliderBox(cHalf, cCenter);
		String k = it.obj.colliderKind();
		float hx = cHalf.x, hy = cHalf.y, hz = cHalf.z;
		if ("SPHERE".equals(k)) hx = hy = hz = Math.max(hx, Math.max(hy, hz));
		else if ("CYLINDER".equals(k)) hz = hx;
		else if ("CAPSULE".equals(k) || "CONE".equals(k)) hx = hz = Math.max(hx, hz);
		int axis = i / 2;
		float sign = i % 2 == 0 ? 1 : -1;
		out.set(cCenter);
		if (axis == 0) out.x += sign * hx;
		else if (axis == 1) out.y += sign * hy;
		else out.z += sign * hz;
		return true;
	}

	private int dragHandle = -1;
	private String[] startCollider;
	private float handleAccum;

	private float handleRadius() {
		return Math.max(16f, Gdx.graphics.getWidth() * 0.016f);
	}

	private void drawColliderHandles(Editor3DItem it) {
		screen.getProjectionMatrix().setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
		float r = handleRadius();
		Vector3 p = new Vector3();
		for (int pass = 0; pass < 2; pass++) {
			screen.begin(ShapeRenderer.ShapeType.Filled);
			for (int i = 0; i < 6; i++) {
				handleLocal(it, i, p);
				cwp(it, p.x, p.y, p.z, p);
				cam.project(p);
				if (p.z < 0 || p.z > 1) continue;
				if (pass == 0) {
					// stroke: a white ring around the colored center
					screen.setColor(Color.WHITE);
					screen.circle(p.x, p.y, r + 4f, 24);
				} else {
					screen.setColor(dragHandle == i ? Color.YELLOW : (i / 2 == 0 ? AXIS_COLORS[0] : (i / 2 == 1 ? AXIS_COLORS[1] : AXIS_COLORS[2])));
					screen.circle(p.x, p.y, r, 24);
					screen.setColor(HANDLE_FILL);
					screen.circle(p.x, p.y, r * 0.45f, 16);
				}
			}
			screen.end();
		}
	}

	private int hitHandle(float x, float y) {
		Editor3DItem it = selected3D();
		if (!colliderEdit || it == null || !hasCollider(it)) return -1;
		Vector3 p = new Vector3();
		float best = handleRadius() * 1.9f;
		int hit = -1;
		float sy = Gdx.graphics.getHeight() - y;
		for (int i = 0; i < 6; i++) {
			handleLocal(it, i, p);
			cwp(it, p.x, p.y, p.z, p);
			cam.project(p);
			if (p.z < 0 || p.z > 1) continue;
			float d = Vector2.dst(p.x, p.y, x, sy);
			if (d < best) {
				best = d;
				hit = i;
			}
		}
		return hit;
	}

	private static final String[] COLLIDER_KEYS = {"Collider Scale X", "Collider Scale Y", "Collider Scale Z", "Collider Offset X", "Collider Offset Y", "Collider Offset Z"};

	private static String[] colliderState(PropertySet<String, Object> ps) {
		String[] r = new String[COLLIDER_KEYS.length * 2];
		for (int i = 0; i < COLLIDER_KEYS.length; i++) {
			r[i * 2] = COLLIDER_KEYS[i];
			r[i * 2 + 1] = ps.getString(COLLIDER_KEYS[i]);
		}
		return r;
	}

	/** Moves handle h of the collider by d meters outwards (keeps the opposite face where it is). */
	private void moveHandle(Editor3DItem it, int h, float d) {
		if (Math.abs(d) < 1e-5f) return;
		com.star4droid.star2d.ElementDefs.Object3DDef def = it.obj.getDef();
		PropertySet<String, Object> ps = it.getPropertySet();
		String k = it.obj.colliderKind();
		com.badlogic.gdx.math.collision.BoundingBox bb = it.obj.localBounds();
		Vector3 bcv = bb.getCenter(new Vector3());
		float[] size = {bb.getWidth(), bb.getHeight(), bb.getDepth()};
		float[] bc = {bcv.x, bcv.y, bcv.z};
		float[] sc = {Math.max(1e-4f, Math.abs(it.obj.scale.x)), Math.max(1e-4f, Math.abs(it.obj.scale.y)), Math.max(1e-4f, Math.abs(it.obj.scale.z))};
		float[] cs = {def.Collider_Scale_X, def.Collider_Scale_Y, def.Collider_Scale_Z};
		float[] off = {def.Collider_Offset_X, def.Collider_Offset_Y, def.Collider_Offset_Z};
		it.obj.colliderBox(cHalf, cCenter);
		float[] half = {cHalf.x, cHalf.y, cHalf.z};
		float[] cen = {cCenter.x, cCenter.y, cCenter.z};
		int axis = h / 2;
		float sign = h % 2 == 0 ? 1 : -1;
		boolean mesh = "MESH".equals(k) || "CONVEX".equals(k);
		boolean round = "SPHERE".equals(k) || (axis != 1 && ("CAPSULE".equals(k) || "CYLINDER".equals(k) || "CONE".equals(k)));
		if (round) {
			// radius: all axes of a sphere, X and Z of a capsule / cylinder / cone, centered
			float r = "SPHERE".equals(k) ? Math.max(half[0], Math.max(half[1], half[2])) : ("CYLINDER".equals(k) ? half[0] : Math.max(half[0], half[2]));
			float nr = Math.max(0.01f, r + d);
			float f = nr / Math.max(1e-4f, r);
			for (int a = 0; a < 3; a++) {
				if (!"SPHERE".equals(k) && a == 1) continue;
				cs[a] = Math.max(0.001f, cs[a] * f);
			}
		} else if (mesh) {
			float nh = Math.max(0.005f, half[axis] + d);
			cs[axis] = Math.max(0.001f, cs[axis] * nh / Math.max(1e-4f, half[axis]));
		} else {
			float nh = Math.max(0.005f, half[axis] + d * 0.5f);
			cen[axis] += sign * (nh - half[axis]);
			cs[axis] = Math.max(0.001f, 2f * nh / Math.max(1e-4f, size[axis] * sc[axis]));
		}
		// cen is around the anchor (colliderBox subtracts anchor * scale): the offset is stored around the model's origin
		float[] anc = {def.Anchor_X * sc[0], def.Anchor_Y * sc[1], def.Anchor_Z * sc[2]};
		if (!mesh) for (int a = 0; a < 3; a++) off[a] = cen[a] + anc[a] - bc[a] * sc[a] * cs[a];
		for (int a = 0; a < 3; a++) {
			ps.put(COLLIDER_KEYS[a], String.valueOf(MathUtils.round(cs[a] * 1000f) / 1000f));
			ps.put(COLLIDER_KEYS[a + 3], String.valueOf(MathUtils.round(off[a] * 1000f) / 1000f));
		}
		it.update();
	}

	private void dragHandleBy(float dx, float dy) {
		Editor3DItem it = selected3D();
		if (it == null) return;
		Vector3 a = new Vector3(), b = new Vector3();
		handleLocal(it, dragHandle, a);
		b.set(a);
		int axis = dragHandle / 2;
		float sign = dragHandle % 2 == 0 ? 1 : -1;
		if (axis == 0) b.x += sign; else if (axis == 1) b.y += sign; else b.z += sign;
		cwp(it, a.x, a.y, a.z, a);
		cwp(it, b.x, b.y, b.z, b);
		Vector2 sa = toScreen(a, new Vector2()), sb = toScreen(b, new Vector2());
		Vector2 dir = new Vector2(sb).sub(sa);
		float pxPerMeter = Math.max(2f, dir.len());
		dir.nor();
		float meters = (dx * dir.x + dy * dir.y) / pxPerMeter;
		if (snap) {
			handleAccum += meters;
			float q = MathUtils.round(handleAccum * 10f) / 10f;
			if (q == 0) return;
			handleAccum -= q;
			meters = q;
		}
		moveHandle(it, dragHandle, meters);
	}

	private void endHandleDrag() {
		Editor3DItem it = selected3D();
		if (it != null && startCollider != null) {
			try {
				EditorAction a = EditorAction.propertiesChanged(editor, it.getName(), "collider", colliderState(it.getPropertySet()), startCollider);
				if (a != null) a.updateEditorProperties().updateItemProperties();
			} catch (Throwable ignored) {
			}
			editor.getSaveState();
			editor.afterEdit3D();
		}
		startCollider = null;
		dragHandle = -1;
	}

	private void drawGrid() {
		float step = distance > 60 ? 10 : (distance > 25 ? 2 : 1);
		int n = 40;
		float cx = MathUtils.round(target.x / step) * step, cz = MathUtils.round(target.z / step) * step;
		// a little above y = 0 and without depth writes: the lines no longer fight with a ground / road at 0
		float gy = Math.min(0.05f, 0.0015f * distance);
		shapes.translate(0, gy, 0);
		Gdx.gl.glDepthMask(false);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		for (int i = -n; i <= n; i++) {
			float a = i % 5 == 0 ? 0.35f : 0.16f;
			shapes.setColor(0.7f, 0.72f, 0.78f, a);
			shapes.line(cx + i * step, 0, cz - n * step, cx + i * step, 0, cz + n * step);
			shapes.line(cx - n * step, 0, cz + i * step, cx + n * step, 0, cz + i * step);
		}
		shapes.setColor(0.95f, 0.3f, 0.3f, 0.8f);
		shapes.line(cx - n * step, 0, 0, cx + n * step, 0, 0);
		shapes.setColor(0.3f, 0.5f, 0.95f, 0.8f);
		shapes.line(0, 0, cz - n * step, 0, 0, cz + n * step);
		shapes.end();
		shapes.translate(0, -gy, 0);
		Gdx.gl.glDepthMask(true);
	}

	private void drawIcons() {
		shapes.begin(ShapeRenderer.ShapeType.Line);
		for (Actor a : editor.getActors()) {
			if (!(a instanceof Editor3DItem)) continue;
			Editor3DItem it = (Editor3DItem) a;
			boolean sel = a == editor.getSelectedActor() || editor.isInMulti(a.getName());
			float s = iconSize(it.px(), it.py(), it.pz());
			if (it.light != null) {
				Color c = it.light.color;
				shapes.setColor(sel ? Color.WHITE : c);
				Vector3 p = it.light.position;
				shapes.box(p.x - s * 0.5f, p.y - s * 0.5f, p.z + s * 0.5f, s, s, s);
				if (!"POINT".equals(it.light.type)) {
					tmp.set(it.light.direction).scl(s * 4f).add(p);
					shapes.line(p, tmp);
				} else {
					shapes.circle(p.x, p.y, s, 12);
				}
			} else if (it.camera != null) {
				shapes.setColor(sel ? Color.WHITE : new Color(1f, 0.75f, 0.2f, 1f));
				it.camera.resize(16, 9);
				it.camera.cam.position.set(it.camera.position);
				com.badlogic.gdx.math.Quaternion qq = new com.badlogic.gdx.math.Quaternion().setEulerAngles(it.camera.yaw, it.camera.pitch, it.camera.roll);
				it.camera.cam.direction.set(0, 0, -1).mul(qq);
				it.camera.cam.up.set(0, 1, 0).mul(qq);
				float far = it.camera.cam.far;
				it.camera.cam.far = s * 6f;
				it.camera.cam.update();
				Vector3[] pts = it.camera.cam.frustum.planePoints;
				Vector3 o = it.camera.position;
				for (int i = 4; i < 8; i++) shapes.line(o, pts[i]);
				shapes.line(pts[4], pts[5]);
				shapes.line(pts[5], pts[6]);
				shapes.line(pts[6], pts[7]);
				shapes.line(pts[7], pts[4]);
				it.camera.cam.far = far;
			} else if (it.obj != null && it.obj.instance == null) {
				// EMPTY: a small cross (a reflection probe: cyan, with its radius when selected)
				boolean probe = "PROBE".equals(it.obj.getDef().Mesh);
				shapes.setColor(sel ? Color.WHITE : (probe ? Color.CYAN : (it.obj.particles != null ? new Color(1f, 0.45f, 0.7f, 1f) : Color.LIGHT_GRAY)));
				Vector3 p = it.obj.position;
				if (probe && sel) {
					float r = Math.max(0.1f, it.obj.getDef().Probe_Radius);
					shapes.setColor(Color.CYAN);
					for (int k = 0; k < 48; k++) {
						float a0 = k * MathUtils.PI2 / 48f, a1 = (k + 1) * MathUtils.PI2 / 48f;
						float c0 = MathUtils.cos(a0) * r, s0 = MathUtils.sin(a0) * r, c1 = MathUtils.cos(a1) * r, s1 = MathUtils.sin(a1) * r;
						shapes.line(p.x + c0, p.y, p.z + s0, p.x + c1, p.y, p.z + s1);
						shapes.line(p.x + c0, p.y + s0, p.z, p.x + c1, p.y + s1, p.z);
						shapes.line(p.x, p.y + c0, p.z + s0, p.x, p.y + c1, p.z + s1);
					}
					shapes.setColor(Color.WHITE);
				}
				shapes.line(p.x - s, p.y, p.z, p.x + s, p.y, p.z);
				shapes.line(p.x, p.y - s, p.z, p.x, p.y + s, p.z);
				shapes.line(p.x, p.y, p.z - s, p.x, p.y, p.z + s);
			}
		}
		shapes.end();
	}

	private float iconSize(float x, float y, float z) {
		return Math.max(0.05f, cam.position.dst(x, y, z) * 0.035f);
	}

	// ------------------------------------------------------------------ gizmo

	/** MOVE, SCALE, ROTATE or NONE (from the editor's touch mode). */
	private String mode() {
		String m = editor.getTouchModeName();
		return m == null ? "MOVE" : m;
	}

	private final Vector3 origin = new Vector3();
	private final Vector3[] axes = {new Vector3(), new Vector3(), new Vector3()};
	private static final Color[] AXIS_COLORS = {new Color(0.95f, 0.3f, 0.3f, 1), new Color(0.35f, 0.85f, 0.35f, 1), new Color(0.3f, 0.55f, 1f, 1)};
	private float gizmoLen;

	private boolean gizmoFrame() {
		return gizmoFrame(false);
	}

	/** @param marker true = also in select mode (the plain axis lines that show what is selected) */
	private boolean gizmoFrame(boolean marker) {
		java.util.ArrayList<Editor3DItem> mt = multiDrag ? null : multiTargets();
		if (multiDrag || mt != null) {
			// several 3D elements selected: one gizmo in their middle, on the world axes
			if (!marker && "GRID".equals(mode())) return false;
			if (multiDrag) origin.set(num(virt, "x", 0), num(virt, "y", 0), num(virt, "z", 0));
			else middle(mt, origin);
			gizmoLen = cam.position.dst(origin) * 0.18f;
			axes[0].set(1, 0, 0);
			axes[1].set(0, 1, 0);
			axes[2].set(0, 0, 1);
			return true;
		}
		Editor3DItem it = selected3D();
		if (it == null || (!marker && "GRID".equals(mode()))) return false;
		com.badlogic.gdx.graphics.g3d.model.Node part = partNode();
		if (part != null) {
			// a part of the model: the gizmo sits on the node and, when turning or scaling, follows the node's own axes
			partWorld.set(it.obj.instance.transform).mul(part.globalTransform);
			partWorld.getTranslation(origin);
			gizmoLen = cam.position.dst(origin) * 0.18f;
			axes[0].set(1, 0, 0);
			axes[1].set(0, 1, 0);
			axes[2].set(0, 0, 1);
			if (localAxes || !"MOVE".equals(mode())) {
				partWorld.getRotation(partQ, true);
				for (Vector3 a : axes) a.mul(partQ).nor();
			}
			return true;
		}
		origin.set(it.px(), it.py(), it.pz());
		// the gizmo sits on the anchor when the element has one (it turns around it), else on the model's center
		if (it.obj != null && it.obj.instance != null && !it.obj.hasAnchor()) it.obj.center(origin);
		gizmoLen = cam.position.dst(origin) * 0.18f;
		boolean local = (localAxes || "SCALE".equals(mode())) && it.obj != null;
		axes[0].set(1, 0, 0);
		axes[1].set(0, 1, 0);
		axes[2].set(0, 0, 1);
		if (local) for (Vector3 a : axes) a.mul(it.obj.rotation);
		return true;
	}

	/**
	 * Select mode: the three axes of the move gizmo as plain lines (no arrow heads, no center box, nothing to grab), so a
	 * selected element shows even without a collider or an outline (an empty, a particle effect, a light, a camera...).
	 */
	private void drawSelectionMarker() {
		if (!gizmoFrame(true)) return;
		Gdx.gl.glLineWidth(3f);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		for (int i = 0; i < 3; i++) {
			shapes.setColor(AXIS_COLORS[i]);
			tmp.set(axes[i]).scl(gizmoLen).add(origin);
			shapes.line(origin, tmp);
		}
		shapes.end();
		Gdx.gl.glLineWidth(1f);
	}

	private void drawGizmo() {
		if ("GRID".equals(mode())) { drawSelectionMarker(); return; }
		if (!gizmoFrame()) return;
		String m = mode();
		Gdx.gl.glLineWidth(4f);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		for (int i = 0; i < 3; i++) {
			Color c = dragAxis == i ? Color.YELLOW : AXIS_COLORS[i];
			shapes.setColor(c);
			if ("ROTATE".equals(m)) {
				ring(origin, axes[i], gizmoLen * 0.9f, 40);
			} else {
				tmp.set(axes[i]).scl(gizmoLen).add(origin);
				shapes.line(origin, tmp);
				float h = gizmoLen * 0.08f;
				if ("SCALE".equals(m)) shapes.box(tmp.x - h, tmp.y - h, tmp.z + h, h * 2, h * 2, h * 2);
				else {
					// arrow head
					Vector3 side = tmp2.set(axes[i]).crs(Math.abs(axes[i].y) > 0.9f ? Vector3.X : Vector3.Y).nor().scl(h);
					tmp3.set(axes[i]).scl(-h * 2.2f).add(tmp);
					shapes.line(tmp, tmp3.cpy().add(side));
					shapes.line(tmp, tmp3.cpy().sub(side));
				}
			}
		}
		if (!"ROTATE".equals(m)) {
			shapes.setColor(dragAxis == 3 ? Color.YELLOW : Color.WHITE);
			float h = gizmoLen * 0.1f;
			shapes.box(origin.x - h, origin.y - h, origin.z + h, h * 2, h * 2, h * 2);
		}
		shapes.end();
		Gdx.gl.glLineWidth(1f);
	}

	private void ring(Vector3 c, Vector3 axis, float r, int seg) {
		Vector3 u = new Vector3(axis).crs(Math.abs(axis.y) > 0.9f ? Vector3.X : Vector3.Y).nor();
		Vector3 v = new Vector3(axis).crs(u).nor();
		Vector3 prev = null;
		for (int i = 0; i <= seg; i++) {
			float a = (float) i / seg * MathUtils.PI2;
			Vector3 p = new Vector3(u).scl(MathUtils.cos(a) * r).add(new Vector3(v).scl(MathUtils.sin(a) * r)).add(c);
			if (prev != null) shapes.line(prev, p);
			prev = p;
		}
	}

	// ------------------------------------------------------------------ pivot (anchor) editing

	private int pivotAxis = -1;
	private final Vector3 pv = new Vector3(), pa = new Vector3();
	private float pivotLen;

	private boolean pivotEditing() {
		return editor.pivotEdit.active() && editor.pivotEdit.is3D();
	}

	/** The element's box (its own bounds, turned and scaled like it) and the anchor with its three arrows. */
	private void drawPivot() {
		com.star4droid.star2d.editor.PivotEdit pe = editor.pivotEdit;
		com.star4droid.template.d3.Object3D o = pe.object3D();
		com.badlogic.gdx.math.collision.BoundingBox b = pe.bounds3D();
		if (o == null || b == null) return;
		pe.anchorWorld(pv);
		pivotLen = cam.position.dst(pv) * 0.16f;
		Gdx.gl.glLineWidth(2f);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		shapes.setColor(pe.bounds ? new Color(0.35f, 0.85f, 1f, 0.9f) : new Color(0.7f, 0.7f, 0.7f, 0.6f));
		Vector3[] c = new Vector3[8];
		for (int i = 0; i < 8; i++)
			c[i] = new Vector3((i & 1) == 0 ? b.min.x : b.max.x, (i & 2) == 0 ? b.min.y : b.max.y, (i & 4) == 0 ? b.min.z : b.max.z).mul(o.transform);
		int[][] e = {{0, 1}, {2, 3}, {4, 5}, {6, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
		for (int[] ed : e) shapes.line(c[ed[0]], c[ed[1]]);
		shapes.end();
		Gdx.gl.glLineWidth(4f);
		shapes.begin(ShapeRenderer.ShapeType.Line);
		for (int i = 0; i < 3; i++) {
			pe.axis(i, pa);
			shapes.setColor(pivotAxis == i ? Color.YELLOW : AXIS_COLORS[i]);
			// both directions: the anchor moves either way along the axis
			Vector3 a0 = new Vector3(pa).scl(-pivotLen).add(pv), a1 = new Vector3(pa).scl(pivotLen).add(pv);
			shapes.line(a0, a1);
			float h = pivotLen * 0.09f;
			for (int sgn = -1; sgn <= 1; sgn += 2) {
				Vector3 tip = sgn > 0 ? a1 : a0;
				Vector3 dir = new Vector3(pa).scl(sgn);
				Vector3 side = new Vector3(dir).crs(Math.abs(dir.y) > 0.9f ? Vector3.X : Vector3.Y).nor().scl(h);
				Vector3 back = new Vector3(dir).scl(-h * 2.2f).add(tip);
				shapes.line(tip, new Vector3(back).add(side));
				shapes.line(tip, new Vector3(back).sub(side));
			}
		}
		shapes.end();
		Gdx.gl.glLineWidth(1f);
		// the anchor point: a dot that stays the same size on screen
		Vector3 sp = cam.project(new Vector3(pv));
		if (sp.z >= 0 && sp.z <= 1) {
			screen.getProjectionMatrix().setToOrtho2D(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
			float r = handleRadius();
			screen.begin(ShapeRenderer.ShapeType.Filled);
			screen.setColor(Color.WHITE);
			screen.circle(sp.x, sp.y, r + 4f, 24);
			screen.setColor(HANDLE_FILL);
			screen.circle(sp.x, sp.y, r, 24);
			screen.setColor(Color.WHITE);
			screen.circle(sp.x, sp.y, r * 0.35f, 16);
			screen.end();
		}
	}

	/** The arrow under a screen point (0 x, 1 y, 2 z) or -1. */
	private int hitPivot(float x, float y) {
		com.star4droid.star2d.editor.PivotEdit pe = editor.pivotEdit;
		if (pe.object3D() == null) return -1;
		pe.anchorWorld(pv);
		Vector2 p = new Vector2(x, y);
		float tol = Math.max(30f, Gdx.graphics.getWidth() * 0.028f);
		int best = -1;
		float bestD = tol;
		for (int i = 0; i < 3; i++) {
			pe.axis(i, pa);
			Vector2 a = toScreen(new Vector3(pa).scl(-pivotLen).add(pv), new Vector2()), e = toScreen(new Vector3(pa).scl(pivotLen).add(pv), new Vector2());
			float d = segDist(p, a, e);
			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}
		return best;
	}

	/** Drag along arrow {@code pivotAxis}: the finger's movement projected on the arrow, in meters. */
	private void dragPivot(float dx, float dy) {
		com.star4droid.star2d.editor.PivotEdit pe = editor.pivotEdit;
		pe.anchorWorld(pv);
		pe.axis(pivotAxis, pa);
		Vector2 o = toScreen(pv, new Vector2()), e = toScreen(new Vector3(pa).scl(pivotLen).add(pv), new Vector2());
		Vector2 sdir = new Vector2(e).sub(o);
		float slen = Math.max(1f, sdir.len());
		sdir.scl(1f / slen);
		float along = dx * sdir.x + dy * sdir.y;
		pe.moveAlong(pivotAxis, along / slen * pivotLen);
	}

	// ------------------------------------------------------------------ touch

	private int dragAxis = -1; // 0..2 axis, 3 = center (free), -1 none
	private boolean orbiting, panning, moved;
	private float lastX, lastY, downX, downY, pinchDist = -1;
	private final Vector2 lastF0 = new Vector2(), lastF1 = new Vector2();
	private float pinchStartDist = -1, pinchStartZoom = 1;
	private long lastTap;
	private String[] startTransform;
	private final Vector3 dragStartWorld = new Vector3(), startPos = new Vector3(), startScale = new Vector3(), startRot = new Vector3();
	private float accum;

	private Vector2 toScreen(Vector3 world, Vector2 out) {
		Vector3 p = tmp3.set(world);
		cam.project(p);
		return out.set(p.x, Gdx.graphics.getHeight() - p.y);
	}

	/** Distance (pixels) from point p to segment ab. */
	private static float segDist(Vector2 p, Vector2 a, Vector2 b) {
		return Intersector.distanceSegmentPoint(a, b, p);
	}

	private int hitGizmo(float x, float y) {
		if (!gizmoFrame()) return -1;
		String m = mode();
		Vector2 p = new Vector2(x, y), o = toScreen(origin, new Vector2());
		float tol = Math.max(28f, Gdx.graphics.getWidth() * 0.025f);
		if (!"ROTATE".equals(m) && p.dst(o) < tol * 1.1f) return 3;
		int best = -1;
		float bestD = tol;
		for (int i = 0; i < 3; i++) {
			if ("ROTATE".equals(m)) {
				// sample the ring
				Vector3 u = new Vector3(axes[i]).crs(Math.abs(axes[i].y) > 0.9f ? Vector3.X : Vector3.Y).nor();
				Vector3 v = new Vector3(axes[i]).crs(u).nor();
				for (int k = 0; k < 32; k++) {
					float a = (float) k / 32 * MathUtils.PI2;
					Vector3 w = new Vector3(u).scl(MathUtils.cos(a) * gizmoLen * 0.9f).add(new Vector3(v).scl(MathUtils.sin(a) * gizmoLen * 0.9f)).add(origin);
					float d = toScreen(w, new Vector2()).dst(p);
					if (d < bestD) {
						bestD = d;
						best = i;
					}
				}
			} else {
				Vector2 e = toScreen(new Vector3(axes[i]).scl(gizmoLen).add(origin), new Vector2());
				float d = segDist(p, o, e);
				if (d < bestD) {
					bestD = d;
					best = i;
				}
			}
		}
		return best;
	}

	private float lastTwist;

	public boolean touchDown(int x, int y, int pointer) {
		moved = false;
		if (pointer == 1) {
			// second finger: pan + pinch, cancel a gizmo drag
			if (terrainMode()) terrain.cancelStroke();
			navGrids.cancel();
			cancelDrag();
			pivotAxis = -1;
			if (dragHandle >= 0) endHandleDrag();
			orbiting = false;
			panning = true;
			// a new two-finger gesture starts from the zoom the camera has NOW
			pinchDist = Vector2.dst(Gdx.input.getX(0), Gdx.input.getY(0), Gdx.input.getX(1), Gdx.input.getY(1));
			pinchStartDist = pinchDist;
			pinchStartZoom = distance;
			lastF0.set(Gdx.input.getX(0), Gdx.input.getY(0));
			lastF1.set(Gdx.input.getX(1), Gdx.input.getY(1));
			lastTwist = MathUtils.atan2(lastF1.y - lastF0.y, lastF1.x - lastF0.x);
			return true;
		}
		if (pointer > 1) return true;
		turnT = 1f; // a finger on the viewport stops a view glide
		lastX = downX = x;
		lastY = downY = y;
		if (pivotEditing()) {
			// pivot editing: an arrow moves the anchor, anything else turns the view (nothing gets selected)
			dragAxis = -1;
			dragHandle = -1;
			pivotAxis = hitPivot(x, y);
			orbiting = pivotAxis < 0;
			return true;
		}
		if (!terrainMode() && navGrids.touchDown(x, y)) {
			dragAxis = -1;
			dragHandle = -1;
			orbiting = false;
			return true;
		}
		if (terrainMode()) {
			dragHandle = -1;
			dragAxis = -1;
			if (terrain.navigate) orbiting = true;
			else terrain.touchDown(x, y);
			return true;
		}
		dragHandle = editor.isLocked3D() ? -1 : hitHandle(x, y);
		if (dragHandle >= 0) {
			startCollider = colliderState(selected3D().getPropertySet());
			handleAccum = 0;
			dragAxis = -1;
			return true;
		}
		dragAxis = editor.isLocked3D() || colliderEdit ? -1 : hitGizmo(x, y);
		if (dragAxis >= 0) beginDrag(x, y);
		else orbiting = true;
		return true;
	}

	public boolean touchDragged(int x, int y, int pointer) {
		if (Gdx.input.isTouched(1) && Gdx.input.isTouched(0) && panning) {
			float x0 = Gdx.input.getX(0), y0 = Gdx.input.getY(0), x1 = Gdx.input.getX(1), y1 = Gdx.input.getY(1);
			float d = Vector2.dst(x0, y0, x1, y1);
			// zoom: the finger distance now against the distance when this gesture began (applied to the zoom of that moment)
			if (pinchStartDist > 1f && d > 1f) distance = MathUtils.clamp(pinchStartZoom * pinchStartDist / d, 0.5f, 600f);
			// pan: only the movement both fingers share; one finger moving alone (held finger + dragging finger) is a pure zoom
			float d0x = x0 - lastF0.x, d0y = y0 - lastF0.y, d1x = x1 - lastF1.x, d1y = y1 - lastF1.y;
			if (d0x * d1x + d0y * d1y > 0) {
				float mx = Math.abs(d0x) < Math.abs(d1x) ? d0x : d1x, my = Math.abs(d0y) < Math.abs(d1y) ? d0y : d1y;
				float k = distance / Math.max(1, Gdx.graphics.getHeight()) * 1.1f;
				Vector3 right = new Vector3(cam.direction).crs(cam.up).nor();
				Vector3 up = new Vector3(right).crs(cam.direction).nor();
				target.add(right.scl(-mx * k)).add(up.scl(my * k));
			}
			// twist of the two fingers = turn the view around (yaw); both fingers moving up / down together while apart = tilt
			float tw = MathUtils.atan2(y1 - y0, x1 - x0);
			float dtw = tw - lastTwist;
			while (dtw > MathUtils.PI) dtw -= MathUtils.PI2;
			while (dtw < -MathUtils.PI) dtw += MathUtils.PI2;
			if (d > 40f) yaw += dtw * MathUtils.radiansToDegrees;
			lastTwist = tw;
			lastF0.set(x0, y0);
			lastF1.set(x1, y1);
			moved = true;
			updateCamera();
			return true;
		}
		if (pointer != 0) return true;
		if (navGrids.busy()) {
			navGrids.touchDragged(x, y);
			lastX = x;
			lastY = y;
			moved = true;
			return true;
		}
		float dx = x - lastX, dy = y - lastY;
		if (Math.abs(x - downX) > 8 || Math.abs(y - downY) > 8) moved = true;
		lastX = x;
		lastY = y;
		if (pivotAxis >= 0 && pivotEditing()) {
			dragPivot(dx, dy);
			return true;
		}
		if (terrainMode() && !terrain.navigate) {
			terrain.touchDragged(x, y);
			return true;
		}
		if (dragHandle >= 0) {
			dragHandleBy(dx, dy);
			return true;
		}
		if (dragAxis >= 0) {
			drag(x, y, dx, dy);
			return true;
		}
		if (orbiting && moved) {
			yaw -= dx * 0.3f;
			pitch -= dy * 0.3f;
			updateCamera();
		}
		return true;
	}

	public boolean touchUp(int x, int y, int pointer) {
		if (pointer == 1 || panning) {
			// any finger up ends the two-finger gesture (the other finger does not orbit by accident)
			panning = false;
			pinchDist = -1;
			pinchStartDist = -1;
			orbiting = false;
			return true;
		}
		if (pivotEditing()) {
			pivotAxis = -1;
			orbiting = false;
			return true;
		}
		if (navGrids.busy()) {
			navGrids.touchUp();
			orbiting = false;
			return true;
		}
		if (terrainMode()) {
			terrain.touchUp();
			orbiting = false;
			return true;
		}
		if (dragHandle >= 0) {
			endHandleDrag();
			return true;
		}
		if (dragAxis >= 0) {
			endDrag();
			dragAxis = -1;
			return true;
		}
		orbiting = false;
		if (!moved) {
			long now = System.currentTimeMillis();
			Actor hit = pick(x, y);
			if (editor.isMultiMode()) {
				// select mode: a tap adds / removes the element; empty space keeps the selection
				if (hit != null) {
					clearPart();
					editor.toggleMulti(hit);
				}
				lastTap = now;
				return true;
			}
			if (now - lastTap < 320 && hit != null && hit == editor.getSelectedActor()) {
				focusSelected();
			} else if (hit != null) {
				if (hit != editor.getSelectedActor()) clearPart(); // another element: no part of the old one stays selected
				editor.selectActor(hit);
			} else {
				clearPart();
				editor.deselect3D();
			}
			lastTap = now;
		}
		return true;
	}

	/** Element under a screen point: lights / cameras icons first, then models. */
	public Actor pick(float x, float y) {
		Actor grid = navGrids.pick(x, y);
		if (grid != null) return grid;
		Ray ray = cam.getPickRay(x, y);
		Actor best = null;
		float bestD = Float.MAX_VALUE;
		for (Actor a : editor.getActors()) {
			if (!(a instanceof Editor3DItem)) continue;
			Editor3DItem it = (Editor3DItem) a;
			if (it.light == null && it.camera == null && (it.obj == null || it.obj.instance != null)) continue;
			Vector3 p = tmp.set(it.px(), it.py(), it.pz());
			float s = iconSize(p.x, p.y, p.z) * 1.4f;
			if (Intersector.intersectRaySphere(ray, p, s, tmp2)) {
				float d = tmp2.dst2(ray.origin);
				if (d < bestD) {
					bestD = d;
					best = a;
				}
			}
		}
		if (best != null) return best;
		Object3D o = world.pickRay(ray, null);
		if (o == null) return null;
		for (Actor a : editor.getActors()) if (a instanceof Editor3DItem && ((Editor3DItem) a).obj == o) return a;
		return null;
	}

	// ------------------------------------------------------------------ several elements selected (select mode)

	/** A gizmo edit of several elements: they follow this frame (their middle, no turn, size 1) like children follow a parent. */
	private boolean multiDrag;
	private PropertySet<String, Object> virt;

	/** The 3D elements to edit together in select mode (unlocked), or null when the normal one-element gizmo applies. */
	private java.util.ArrayList<Editor3DItem> multiTargets() {
		if (!editor.isMulti()) return null;
		java.util.ArrayList<Editor3DItem> out = new java.util.ArrayList<>();
		for (Actor a : editor.getMultiSelection()) {
			if (!(a instanceof Editor3DItem)) continue;
			PropertySet<String, Object> ps = ((Editor3DItem) a).getPropertySet();
			if (ps == null || com.star4droid.star2d.editor.Hierarchy.isLocked(ps)) continue;
			out.add((Editor3DItem) a);
		}
		if (out.isEmpty() || (out.size() == 1 && out.get(0) == editor.getSelectedActor())) return null;
		return out;
	}

	private static Vector3 middle(java.util.List<Editor3DItem> list, Vector3 out) {
		out.setZero();
		for (Editor3DItem it : list) out.add(it.px(), it.py(), it.pz());
		return out.scl(1f / Math.max(1, list.size()));
	}

	private boolean beginMultiDrag(float x, float y) {
		java.util.ArrayList<Editor3DItem> mt = multiTargets();
		if (mt == null) return false;
		Vector3 c = middle(mt, new Vector3());
		virt = new PropertySet<>();
		virt.put("x", String.valueOf(c.x));
		virt.put("y", String.valueOf(c.y));
		virt.put("z", String.valueOf(c.z));
		virt.put("Rotation X", "0");
		virt.put("Rotation Y", "0");
		virt.put("Rotation Z", "0");
		virt.put("Scale X", "1");
		virt.put("Scale Y", "1");
		virt.put("Scale Z", "1");
		multiDrag = true;
		partStartText = null;
		startTransform = transform(virt);
		// the picked elements and the 3D elements under them, each once (a child picked with its parent moves once)
		kids.clear();
		kidStart.clear();
		kidOffset.clear();
		Matrix4 inv = matrixOf(virt, new Matrix4()).inv();
		java.util.LinkedHashSet<Editor3DItem> all = new java.util.LinkedHashSet<>(mt);
		for (Editor3DItem it : mt)
			for (Actor a : com.star4droid.star2d.editor.Hierarchy.descendantsOf(editor, it.getName()))
				if (a instanceof Editor3DItem && ((Editor3DItem) a).getPropertySet() != null) all.add((Editor3DItem) a);
		for (Editor3DItem k : all) {
			PropertySet<String, Object> kp = k.getPropertySet();
			kids.add(k);
			kidStart.add(transform(kp));
			kidOffset.add(new Matrix4(inv).mul(matrixOf(kp, new Matrix4())));
		}
		startPos.set(c);
		startRot.setZero();
		startScale.set(1, 1, 1);
		accum = 0;
		groundPoint(x, y, startPos.y, dragStartWorld);
		return true;
	}

	private void endMultiDrag() {
		String m = mode();
		String msg = "ROTATE".equals(m) ? "rotation" : ("SCALE".equals(m) ? "scale" : "position");
		java.util.ArrayList<EditorAction> subs = new java.util.ArrayList<>();
		for (int i = 0; i < kids.size(); i++) {
			Editor3DItem k = kids.get(i);
			EditorAction ka = EditorAction.propertiesChangedQuiet(editor, k.getName(), msg, transform(k.getPropertySet()), kidStart.get(i));
			if (ka != null) subs.add(ka.updateItemProperties());
		}
		if (subs.size() == 1) editor.pushUndoEvent(subs.get(0));
		else if (!subs.isEmpty()) editor.pushUndoEvent(EditorAction.batch(editor, msg, subs));
		multiDrag = false;
		virt = null;
		kids.clear();
		kidStart.clear();
		kidOffset.clear();
		editor.updateProperties();
		editor.getSaveState();
		editor.afterEdit3D();
		startTransform = null;
	}

	private void beginDrag(float x, float y) {
		multiDrag = false;
		if (beginMultiDrag(x, y)) return;
		Editor3DItem it = selected3D();
		if (it == null) {
			dragAxis = -1;
			return;
		}
		PropertySet<String, Object> ps = it.getPropertySet();
		com.badlogic.gdx.graphics.g3d.model.Node part = partNode();
		if (part != null) {
			partStartText = ps.getString(PartActions.KEY);
			partStartT.set(part.translation);
			partStartQ.set(part.rotation);
			partStartS.set(part.scale);
			for (int i = 0; i < 3; i++) partAxes[i].set(axes[i]);
			partParentInv.set(it.obj.instance.transform);
			if (part.getParent() != null) partParentInv.mul(part.getParent().globalTransform);
			try {
				partParentInv.inv();
			} catch (Throwable t) { // a size of 0 above this part: it can't be dragged
				dragAxis = -1;
				partStartText = null;
				return;
			}
			startTransform = null;
			startPos.set(origin);
			accum = 0;
			groundPoint(x, y, startPos.y, dragStartWorld);
			return;
		}
		partStartText = null;
		startTransform = transform(ps);
		grabKids(it);
		startPos.set(ps.getFloat("x"), ps.getFloat("y"), ps.getFloat("z"));
		startRot.set(ps.getFloat("Rotation X"), ps.getFloat("Rotation Y"), ps.getFloat("Rotation Z"));
		startScale.set(ps.getFloat("Scale X"), ps.getFloat("Scale Y"), ps.getFloat("Scale Z"));
		accum = 0;
		groundPoint(x, y, startPos.y, dragStartWorld);
	}

	private boolean groundPoint(float x, float y, float height, Vector3 out) {
		Ray r = cam.getPickRay(x, y);
		Plane p = new Plane(Vector3.Y, -height);
		return Intersector.intersectRayPlane(r, p, out);
	}

	private void drag(float x, float y, float dx, float dy) {
		Editor3DItem it = selected3D();
		if (it == null && !multiDrag) return;
		PropertySet<String, Object> ps = multiDrag ? virt : it.getPropertySet();
		String m = mode();
		if (partStartText != null) {
			dragPart(it, x, y, dx, dy, m);
			return;
		}
		if (dragAxis == 3) {
			if ("SCALE".equals(m)) {
				accum += (dx - dy) * 0.01f;
				float k = Math.max(0.01f, 1f + accum);
				put(ps, "Scale X", snapS(startScale.x * k));
				put(ps, "Scale Y", snapS(startScale.y * k));
				put(ps, "Scale Z", snapS(startScale.z * k));
			} else {
				Vector3 now = new Vector3();
				if (groundPoint(x, y, startPos.y, now)) {
					now.sub(dragStartWorld);
					put(ps, "x", snapM(startPos.x + now.x));
					put(ps, "z", snapM(startPos.z + now.z));
				}
			}
		} else {
			Vector3 axis = axes[dragAxis];
			Vector2 o = toScreen(origin, new Vector2()), e = toScreen(new Vector3(axis).scl(gizmoLen).add(origin), new Vector2());
			Vector2 sdir = new Vector2(e).sub(o);
			float slen = Math.max(1f, sdir.len());
			sdir.scl(1f / slen);
			float along = dx * sdir.x + dy * sdir.y; // pixels along the axis on screen
			if ("ROTATE".equals(m)) {
				accum += (dx - dy) * 0.5f;
				String key = dragAxis == 0 ? "Rotation X" : (dragAxis == 1 ? "Rotation Y" : "Rotation Z");
				float base = dragAxis == 0 ? startRot.x : (dragAxis == 1 ? startRot.y : startRot.z);
				put(ps, key, snapR(base + accum));
			} else if ("SCALE".equals(m)) {
				accum += along / slen;
				String key = dragAxis == 0 ? "Scale X" : (dragAxis == 1 ? "Scale Y" : "Scale Z");
				float base = dragAxis == 0 ? startScale.x : (dragAxis == 1 ? startScale.y : startScale.z);
				put(ps, key, snapS(base * Math.max(0.01f, 1f + accum)));
			} else {
				accum += along / slen * gizmoLen;
				Vector3 np = new Vector3(axis).scl(accum).add(startPos);
				put(ps, "x", snapM(np.x));
				put(ps, "y", snapM(np.y));
				put(ps, "z", snapM(np.z));
			}
		}
		if (!multiDrag) it.update();
		moveKids(ps);
	}

	/** Gizmo drag of the selected part: the node's own position / rotation / scale inside its parent node. */
	private void dragPart(Editor3DItem it, float x, float y, float dx, float dy, String m) {
		Vector3 t = new Vector3(partStartT), sc = new Vector3(partStartS);
		Quaternion q = new Quaternion(partStartQ);
		if (dragAxis == 3) {
			if ("SCALE".equals(m)) {
				accum += (dx - dy) * 0.01f;
				sc.scl(Math.max(0.01f, 1f + accum));
			} else {
				Vector3 now = new Vector3();
				if (groundPoint(x, y, startPos.y, now)) t.add(now.sub(dragStartWorld).rot(partParentInv));
			}
		} else {
			Vector3 axis = partAxes[dragAxis];
			Vector2 o = toScreen(startPos, new Vector2()), e = toScreen(new Vector3(axis).scl(gizmoLen).add(startPos), new Vector2());
			Vector2 sdir = new Vector2(e).sub(o);
			float slen = Math.max(1f, sdir.len());
			sdir.scl(1f / slen);
			float along = dx * sdir.x + dy * sdir.y;
			if ("ROTATE".equals(m)) {
				accum += (dx - dy) * 0.5f;
				Vector3 local = new Vector3(axis).rot(partParentInv).nor();
				q.set(new Quaternion(local, snapR(accum))).mul(partStartQ).nor();
			} else if ("SCALE".equals(m)) {
				accum += along / slen;
				float k = Math.max(0.01f, 1f + accum);
				if (dragAxis == 0) sc.x *= k;
				else if (dragAxis == 1) sc.y *= k;
				else sc.z *= k;
			} else {
				accum += along / slen * gizmoLen;
				t.add(new Vector3(axis).scl(accum).rot(partParentInv));
			}
		}
		com.star4droid.template.d3.ModelParts mp = com.star4droid.template.d3.ModelParts.parse(partStartText);
		com.star4droid.template.d3.ModelParts.Part p = mp.edit(partId);
		if ("ROTATE".equals(m)) p.r = new float[]{q.x, q.y, q.z, q.w};
		else if ("SCALE".equals(m)) p.s = new float[]{snapS(sc.x), snapS(sc.y), snapS(sc.z)};
		else p.p = new float[]{t.x, t.y, t.z};
		it.getPropertySet().put(PartActions.KEY, mp.toString());
		it.update();
	}

	private float snapM(float v) {
		return snap ? MathUtils.round(v * 4f) / 4f : MathUtils.round(v * 1000f) / 1000f;
	}

	private float snapR(float v) {
		return snap ? MathUtils.round(v / 15f) * 15f : MathUtils.round(v * 10f) / 10f;
	}

	private float snapS(float v) {
		return snap ? Math.max(0.1f, MathUtils.round(v * 10f) / 10f) : MathUtils.round(v * 1000f) / 1000f;
	}

	// ------------------------------------------------------------------ children follow their parent's gizmo edits

	private final java.util.ArrayList<Editor3DItem> kids = new java.util.ArrayList<>();
	private final java.util.ArrayList<String[]> kidStart = new java.util.ArrayList<>();
	private final java.util.ArrayList<Matrix4> kidOffset = new java.util.ArrayList<>();

	/** Before a gizmo edit: the 3D elements under the dragged one and where each sits in its space. */
	private void grabKids(Editor3DItem parent) {
		kids.clear();
		kidStart.clear();
		kidOffset.clear();
		Matrix4 inv = matrixOf(parent.getPropertySet(), new Matrix4());
		try {
			inv.inv();
		} catch (Throwable t) { // a size of 0: the children can't follow
			return;
		}
		for (com.badlogic.gdx.scenes.scene2d.Actor a : com.star4droid.star2d.editor.Hierarchy.descendantsOf(editor, parent.getName())) {
			if (!(a instanceof Editor3DItem)) continue;
			Editor3DItem k = (Editor3DItem) a;
			PropertySet<String, Object> kp = k.getPropertySet();
			if (kp == null) continue;
			kids.add(k);
			kidStart.add(transform(kp));
			kidOffset.add(new Matrix4(inv).mul(matrixOf(kp, new Matrix4())));
		}
	}

	private final Matrix4 kidTmp = new Matrix4(), parentNow = new Matrix4();
	private final Vector3 kidPos = new Vector3(), kidScale = new Vector3();
	private final Quaternion kidRot = new Quaternion();

	/** During a gizmo edit: the children move, turn and scale with the parent, keeping their place in its space. */
	private void moveKids(PropertySet<String, Object> parentPs) {
		if (kids.isEmpty()) return;
		matrixOf(parentPs, parentNow);
		for (int i = 0; i < kids.size(); i++) {
			Editor3DItem k = kids.get(i);
			PropertySet<String, Object> kp = k.getPropertySet();
			kidTmp.set(parentNow).mul(kidOffset.get(i));
			kidTmp.getTranslation(kidPos);
			kidTmp.getRotation(kidRot, true);
			kidTmp.getScale(kidScale);
			put(kp, "x", round3(kidPos.x));
			put(kp, "y", round3(kidPos.y));
			put(kp, "z", round3(kidPos.z));
			if (kp.containsKey("Rotation X")) {
				put(kp, "Rotation X", round3(kidRot.getPitch()));
				put(kp, "Rotation Y", round3(kidRot.getYaw()));
				put(kp, "Rotation Z", round3(kidRot.getRoll()));
			}
			if (kp.containsKey("Scale X")) {
				put(kp, "Scale X", round3(kidScale.x));
				put(kp, "Scale Y", round3(kidScale.y));
				put(kp, "Scale Z", round3(kidScale.z));
			}
			k.update();
		}
	}

	private static float round3(float v) {
		return MathUtils.round(v * 1000f) / 1000f;
	}

	/** Position, rotation (X pitch, Y yaw, Z roll, like the elements) and scale of an element as a matrix. */
	private static Matrix4 matrixOf(PropertySet<String, Object> ps, Matrix4 out) {
		Quaternion q = new Quaternion().setEulerAngles(num(ps, "Rotation Y", 0), num(ps, "Rotation X", 0), num(ps, "Rotation Z", 0));
		float sx = num(ps, "Scale X", 1), sy = num(ps, "Scale Y", 1), sz = num(ps, "Scale Z", 1);
		return out.set(new Vector3(num(ps, "x", 0), num(ps, "y", 0), num(ps, "z", 0)), q, new Vector3(sx, sy, sz));
	}

	private static float num(PropertySet<String, Object> ps, String k, float def) {
		if (!ps.containsKey(k)) return def;
		try {
			return Float.parseFloat(String.valueOf(ps.get(k)));
		} catch (Exception e) {
			return def;
		}
	}

	private static void put(PropertySet<String, Object> ps, String k, float v) {
		ps.put(k, String.valueOf(v));
	}

	private static String[] transform(PropertySet<String, Object> ps) {
		return new String[]{"x", ps.getString("x"), "y", ps.getString("y"), "z", ps.getString("z"), "Rotation X", ps.getString("Rotation X"), "Rotation Y", ps.getString("Rotation Y"),
				"Rotation Z", ps.getString("Rotation Z"), "Scale X", ps.getString("Scale X"), "Scale Y", ps.getString("Scale Y"), "Scale Z", ps.getString("Scale Z")};
	}

	private void endDrag() {
		if (multiDrag) {
			endMultiDrag();
			return;
		}
		Editor3DItem it = selected3D();
		if (it != null && partStartText != null) {
			String now = it.getPropertySet().getString(PartActions.KEY), old = partStartText;
			partStartText = null;
			if (!now.equals(old)) PartActions.pushed(editor, it.getName(), "part " + mode().toLowerCase(), now, old);
			return;
		}
		if (it == null || startTransform == null) return;
		String[] end = transform(it.getPropertySet());
		String m = mode();
		String msg = "ROTATE".equals(m) ? "rotation" : ("SCALE".equals(m) ? "scale" : "position");
		try {
			if (kids.isEmpty()) {
				EditorAction a = EditorAction.propertiesChanged(editor, it.getName(), msg, end, startTransform);
				if (a != null) a.updateEditorProperties().updateItemProperties();
			} else {
				// the parent and the children that moved with it: one undo step
				java.util.ArrayList<EditorAction> subs = new java.util.ArrayList<>();
				EditorAction a = EditorAction.propertiesChangedQuiet(editor, it.getName(), msg, end, startTransform);
				if (a != null) subs.add(a.updateEditorProperties().updateItemProperties());
				for (int i = 0; i < kids.size(); i++) {
					Editor3DItem k = kids.get(i);
					EditorAction ka = EditorAction.propertiesChangedQuiet(editor, k.getName(), msg, transform(k.getPropertySet()), kidStart.get(i));
					if (ka != null) subs.add(ka.updateItemProperties());
				}
				if (subs.size() == 1) editor.pushUndoEvent(subs.get(0));
				else if (!subs.isEmpty()) editor.pushUndoEvent(EditorAction.batch(editor, msg, subs));
			}
		} catch (Throwable ignored) {
		}
		kids.clear();
		kidStart.clear();
		kidOffset.clear();
		editor.getSaveState();
		editor.afterEdit3D();
		startTransform = null;
	}

	private void cancelDrag() {
		if (dragAxis < 0) return;
		if (multiDrag) {
			for (int i = 0; i < kids.size(); i++) {
				PropertySet<String, Object> kp = kids.get(i).getPropertySet();
				String[] t = kidStart.get(i);
				for (int j = 0; j < t.length; j += 2) if (kp.containsKey(t[j])) kp.put(t[j], t[j + 1]);
				kids.get(i).update();
			}
			multiDrag = false;
			virt = null;
			startTransform = null;
			kids.clear();
			kidStart.clear();
			kidOffset.clear();
		}
		Editor3DItem it = selected3D();
		if (it != null && partStartText != null) {
			it.getPropertySet().put(PartActions.KEY, partStartText);
			it.update();
			partStartText = null;
		}
		if (it != null && startTransform != null) {
			PropertySet<String, Object> ps = it.getPropertySet();
			for (int i = 0; i < startTransform.length; i += 2) ps.put(startTransform[i], startTransform[i + 1]);
			it.update();
			for (int i = 0; i < kids.size(); i++) {
				PropertySet<String, Object> kp = kids.get(i).getPropertySet();
				String[] t = kidStart.get(i);
				for (int j = 0; j < t.length; j += 2) if (kp.containsKey(t[j])) kp.put(t[j], t[j + 1]);
				kids.get(i).update();
			}
		}
		kids.clear();
		kidStart.clear();
		kidOffset.clear();
		dragAxis = -1;
		startTransform = null;
	}

	/** A point in front of the camera on the ground (new elements appear there). */
	public Vector3 spawnPoint() {
		Vector3 p = new Vector3(target);
		p.y = Math.max(0, p.y);
		return p;
	}

	public void dispose() {
		CameraPreview3D.dispose();
		world.dispose();
		shapes.dispose();
		screen.dispose();
	}

	/** Editor element of a 3D element by name (blocks / lists). */
	public static boolean is3DItem(Actor a) {
		return a instanceof Editor3DItem;
	}

	public static boolean is3DType(String type) {
		return "OBJ3D".equals(type) || "LIGHT3D".equals(type) || "CAMERA3D".equals(type);
	}

	static boolean isEditorItem(Actor a) {
		return a instanceof EditorItem;
	}
}
