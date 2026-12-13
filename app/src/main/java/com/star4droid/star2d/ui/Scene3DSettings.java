package com.star4droid.star2d.ui;

import com.star4droid.star2d.evo.R;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Typeface;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.SwitchCompat;

import com.star4droid.star2d.Helpers.PropertySet;
import com.star4droid.star2d.editor.LibgdxEditor;
import com.star4droid.star2d.editor.three.Editor3D;
import com.star4droid.star2d.editor.utils.EditorAction;

import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;

/**
 * Settings of a 3D scene (configs/scene.json): lighting mode and preset, sky, sun, ambient, fog, shadows, physics
 * gravity, default graphics quality and screen effect; plus the editor's 3D viewport options.
 */
public final class Scene3DSettings {
	private Scene3DSettings() {
	}

	/** {key, kind, default, options} kind: choice, color, float, bool, text (also read by the AI tools: scenes configure). */
	public static final String[][] FIELDS = {
			{"Render Mode", "choice", "SIMPLE", "SIMPLE,SOFT,TOON,PBR,UNLIT"},
			{"Lighting Preset", "choice", "DAY", "DAY,SUNSET,NIGHT,OVERCAST,STUDIO,HORROR,INDOOR,CARTOON,CUSTOM"},
			{"Toon Bands", "float", "3", ""},
			{"Sky", "choice", "GRADIENT", "GRADIENT,COLOR,IMAGE"},
			{"Sky Top", "color", "#5C9EF2", ""},
			{"Sky Bottom", "color", "#C7E0FA", ""},
			{"Sky Image", "image", "", ""},
			{"Ambient Color", "color", "#737882", ""},
			{"Ambient Intensity", "float", "1", ""},
			{"Sun", "bool", "true", ""},
			{"Sun Color", "color", "#FFF5E0", ""},
			{"Sun Intensity", "float", "1", ""},
			{"Sun Pitch", "float", "-55", ""},
			{"Sun Yaw", "float", "35", ""},
			{"Shadows", "bool", "true", ""},
			{"Shadow Distance", "float", "40", ""},
			{"Fog", "bool", "false", ""},
			{"Fog Color", "color", "#C7DBF2", ""},
			{"Fog Near", "float", "40", ""},
			{"Fog Far", "float", "160", ""},
			{"Gravity X", "float", "0", ""},
			{"Gravity Y", "float", "-9.81", ""},
			{"Gravity Z", "float", "0", ""},
			{"Quality", "choice", "MEDIUM", "LOW,MEDIUM,HIGH,ULTRA"},
			{"Post Effect", "choice", "NONE", "NONE,VIGNETTE,NIGHT_VISION,GRAYSCALE,SEPIA,HORROR,CHROMATIC,PIXELATE,BLOOM_LITE,UNDERWATER,DREAM"},
			{"Bloom", "float", "0", ""},
			{"Bloom Threshold", "float", "0.7", ""},
			{"Bloom Radius", "float", "1", ""},
			// realistic lighting (PBR)
			{"Sky Lighting", "bool", "true", ""},
			{"Sun From Sky", "bool", "false", ""},
			{"Cascaded Shadows", "bool", "false", ""},
			{"Contact Shadows", "bool", "true", ""},
			{"Baked Lighting", "bool", "true", ""},
			// camera (while playing)
			{"HDR", "bool", "false", ""},
			{"Exposure", "float", "1", ""},
			{"Screen Reflections", "float", "1", ""},
			{"Height Fog", "float", "0", ""},
			{"Fog Height", "float", "0", ""},
			{"Light Shafts", "float", "0", ""},
			{"Depth Of Field", "float", "0", ""},
			{"Focus Distance", "float", "0", ""},
			{"Motion Blur", "float", "0", ""},
			{"Lens Flare", "float", "0", ""},
	};

	/** Values a new 3D scene starts with. */
	public static void defaults(PropertySet<String, Object> cfg) {
		cfg.put("sceneType", "3D");
		for (String[] f : FIELDS) if (!cfg.containsKey(f[0])) cfg.put(f[0], f[2]);
	}

	public static void show(Activity a) {
		Bridge.query(() -> {
			LibgdxEditor ed = Bridge.editor();
			PropertySet<String, Object> cfg = ed.getConfig();
			LinkedHashMap<String, String> v = Bridge.snapshot(cfg);
			v.put("__old", cfg.toString());
			v.put("__images", ed.getProject().getImagesPath());
			Editor3D e = ed.get3D();
			if (e != null) {
				v.put("__snap", String.valueOf(e.snap));
				v.put("__local", String.valueOf(e.localAxes));
				v.put("__grid", String.valueOf(e.showGrid));
				v.put("__2d", String.valueOf(e.edit2D));
				v.put("__behind", String.valueOf(e.show3DBehind));
				v.put("__colliders", String.valueOf(Editor3D.showColliders));
			}
			return v;
		}, v -> build(a, v));
	}

	private static String label(String key) {
		return Tr.t("s3cfg_" + key.toLowerCase().replace(' ', '_'), key);
	}

	private static void build(Activity a, LinkedHashMap<String, String> v) {
		LinearLayout col = Ui.column(a);
		col.setPadding(Ui.dp(a, 20), Ui.dp(a, 6), Ui.dp(a, 20), Ui.dp(a, 8));
		col.addView(Ui.text(a, Tr.t("s3cfg_hint", "Look and physics of this 3D scene. CUSTOM lighting uses the colors below; the other presets set them for you."), 12.5f, Ui.TEXT_3));
		final HashMap<String, String> out = new HashMap<>();
		final HashMap<String, View> editors = new HashMap<>();
		final HashMap<String, TextView> choiceViews = new HashMap<>();
		for (String[] f : FIELDS) {
			final String key = f[0];
			String cur = v.containsKey(key) && v.get(key) != null && !v.get(key).isEmpty() ? v.get(key) : f[2];
			out.put(key, cur);
			if ("bool".equals(f[1])) {
				SwitchCompat sw = new SwitchCompat(a);
				sw.setText(label(key));
				sw.setTextColor(Ui.TEXT);
				sw.setChecked("true".equals(cur));
				sw.setMinHeight(Ui.dp(a, 44));
				sw.setOnCheckedChangeListener((b, on) -> out.put(key, String.valueOf(on)));
				col.addView(sw, Ui.matchWrap());
				continue;
			}
			col.addView(Ui.sectionLabel(a, label(key)));
			if ("choice".equals(f[1])) {
				final String[] opts = f[3].split(",");
				TextView t = Ui.text(a, Tr.t(cur, cur), 14, Ui.TEXT);
				t.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
				t.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 7)));
				t.setOnClickListener(x -> {
					String[] shown = new String[opts.length];
					for (int i = 0; i < opts.length; i++) shown[i] = Tr.t(opts[i], opts[i]);
					Dialogs.choose(a, label(key), shown, i -> {
						out.put(key, opts[i]);
						t.setText(shown[i]);
					});
				});
				choiceViews.put(key, t);
				col.addView(t, Ui.matchWrap());
			} else if ("image".equals(f[1])) {
				// a picture of the project (images folder): picker with folders and thumbnails; choosing one turns the sky to IMAGE
				LinearLayout row = Ui.row(a);
				row.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
				row.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 7)));
				ImageView iv = Ui.smallIcon(a, R.drawable.ic_s2_image, Ui.TEXT_3, 40);
				row.addView(iv);
				TextView name = Ui.text(a, cur.isEmpty() ? "[" + Tr.t("choose", "choose") + "]" : cur, 13.5f, Ui.TEXT);
				name.setPadding(Ui.dp(a, 10), 0, 0, 0);
				name.setMaxLines(2);
				row.addView(name, Ui.weight(1));
				final String imgs = v.get("__images");
				if (imgs != null && !cur.isEmpty()) {
					File img = new File(imgs, cur.startsWith("/") ? cur.substring(1) : cur);
					if (img.isFile()) FilePickerDialog.thumb(iv, img, Ui.dp(a, 40));
				}
				ImageView clear = Ui.iconButton(a, R.drawable.ic_s2_close, Tr.t("img_clear", "Clear"), null);
				clear.setVisibility(cur.isEmpty() ? View.GONE : View.VISIBLE);
				clear.setOnClickListener(x -> {
					out.put(key, "");
					name.setText("[" + Tr.t("choose", "choose") + "]");
					iv.setImageResource(R.drawable.ic_s2_image);
					clear.setVisibility(View.GONE);
				});
				row.addView(clear);
				row.setOnClickListener(x -> {
					if (imgs == null) return;
					// two ways: the project's own pictures, or the sky samples that come with the engine
					SkySamples.choose(a, label(key), imgs, (file, rel) -> {
						out.put(key, rel);
						name.setText(rel);
						FilePickerDialog.thumb(iv, file, Ui.dp(a, 40));
						clear.setVisibility(View.VISIBLE);
						if (!"IMAGE".equals(out.get("Sky"))) {
							out.put("Sky", "IMAGE");
							TextView sky = choiceViews.get("Sky");
							if (sky != null) sky.setText(Tr.t("IMAGE", "IMAGE"));
						}
					});
				});
				col.addView(row, Ui.matchWrap());
			} else if ("color".equals(f[1])) {
				LinearLayout row = Ui.row(a);
				View sw = new View(a);
				sw.setBackground(Ui.rounded(ColorPickerDialog.parse(cur), Ui.dp(a, 6), Ui.BORDER, 1));
				row.addView(sw, new LinearLayout.LayoutParams(Ui.dp(a, 40), Ui.dp(a, 30)));
				TextView hex = Ui.text(a, cur, 14, Ui.TEXT);
				hex.setTypeface(Typeface.MONOSPACE);
				hex.setPadding(Ui.dp(a, 10), 0, 0, 0);
				row.addView(hex, Ui.weight(1));
				row.setPadding(Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6), Ui.dp(a, 6));
				row.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 7)));
				row.setOnClickListener(x -> ColorPickerDialog.show(a, label(key), out.get(key), null, c -> {
					if (c == null) return;
					out.put(key, c);
					hex.setText(c);
					sw.setBackground(Ui.rounded(ColorPickerDialog.parse(c), Ui.dp(a, 6), Ui.BORDER, 1));
				}));
				col.addView(row, Ui.matchWrap());
			} else {
				EditText e = Ui.input(a, cur, f[2]);
				if ("float".equals(f[1])) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
				editors.put(key, e);
				col.addView(e, Ui.matchWrap());
			}
		}
		// baked lighting: worked out once here, saved in the project (lighting folder)
		col.addView(Ui.sectionLabel(a, Tr.t("s3cfg_bake", "Baked lighting")));
		col.addView(Ui.text(a, Tr.t("s3cfg_bake_hint", "Works out once the shade in corners and the sun's shadows on the scenery that never moves (Static Object). Free while playing. Bake again after moving the scenery."), 12.5f, Ui.TEXT_3));
		LinearLayout bakeRow = Ui.row(a);
		TextView bake = Ui.text(a, Tr.t("s3cfg_bake_now", "Bake lighting"), 14, Ui.TEXT);
		bake.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
		bake.setBackground(Ui.ripple(0xFF1D3B2A, Ui.dp(a, 7)));
		TextView unbake = Ui.text(a, Tr.t("s3cfg_bake_clear", "Remove"), 14, Ui.TEXT);
		unbake.setPadding(Ui.dp(a, 12), Ui.dp(a, 10), Ui.dp(a, 12), Ui.dp(a, 10));
		unbake.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 7)));
		bakeRow.addView(bake, Ui.weight(1));
		View gap = new View(a);
		bakeRow.addView(gap, new LinearLayout.LayoutParams(Ui.dp(a, 8), 1));
		bakeRow.addView(unbake);
		col.addView(bakeRow, Ui.matchWrap());
		bake.setOnClickListener(x -> bakeLighting(a, bake));
		unbake.setOnClickListener(x -> Bridge.gl(() -> {
			LibgdxEditor ed = Bridge.editor();
			Editor3D e3 = ed == null ? null : ed.get3D();
			if (e3 == null) return;
			com.star4droid.template.d3.Bake3D.clear(e3.world, ed.getScene());
			a.runOnUiThread(() -> Snack.show(Tr.t("s3cfg_bake_removed", "Baked lighting removed")));
		}));
		// editor viewport
		col.addView(Ui.sectionLabel(a, Tr.t("s3cfg_editor", "Editor 3D view")));
		final SwitchCompat snap = sw(a, Tr.t("s3cfg_snap", "Snap (0.25 m, 15°)"), "true".equals(v.get("__snap")));
		final SwitchCompat local = sw(a, Tr.t("s3cfg_local", "Gizmo on the element's own axes"), "true".equals(v.get("__local")));
		final SwitchCompat grid = sw(a, Tr.t("s3cfg_grid", "Show the grid"), !"false".equals(v.get("__grid")));
		final SwitchCompat two = sw(a, Tr.t("s3cfg_2d", "Edit the 2D layer (HUD, buttons) instead of the 3D world"), "true".equals(v.get("__2d")));
		col.addView(snap, Ui.matchWrap());
		col.addView(local, Ui.matchWrap());
		col.addView(grid, Ui.matchWrap());
		col.addView(two, Ui.matchWrap());
		final SwitchCompat behind = sw(a, Tr.t("s3cfg_behind", "Show the 3D world behind the 2D layer"), "true".equals(v.get("__behind")));
		final SwitchCompat colliders = sw(a, Tr.t("s3cfg_colliders", "Show the collider of the selected element"), !"false".equals(v.get("__colliders")));
		col.addView(behind, Ui.matchWrap());
		col.addView(colliders, Ui.matchWrap());
		final String[] eq = {Editor3D.editorQuality};
		TextView q = Ui.text(a, Tr.t("s3cfg_editor_quality", "Editor quality") + ": " + Tr.t(eq[0], eq[0]), 14, Ui.TEXT);
		q.setPadding(Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10), Ui.dp(a, 10));
		q.setBackground(Ui.ripple(0xFF121417, Ui.dp(a, 7)));
		final String[] levels = {"LOW", "MEDIUM", "HIGH"};
		q.setOnClickListener(x -> Dialogs.choose(a, Tr.t("s3cfg_editor_quality", "Editor quality"), new String[]{Tr.t("LOW", "LOW"), Tr.t("MEDIUM", "MEDIUM"), Tr.t("HIGH", "HIGH")}, i -> {
			eq[0] = levels[i];
			q.setText(Tr.t("s3cfg_editor_quality", "Editor quality") + ": " + Tr.t(eq[0], eq[0]));
		}));
		col.addView(q, Ui.matchWrap());

		ScrollView s = new ScrollView(a);
		s.addView(col);
		com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(a)
				.setTitle(Tr.t("s3cfg_title", "3D scene settings"))
				.setView(s)
				.setPositiveButton(Tr.t("save", "Save"), (d, w) -> {
					for (java.util.Map.Entry<String, View> e : editors.entrySet())
						out.put(e.getKey(), ((EditText) e.getValue()).getText().toString().trim());
					final String old = v.get("__old");
					final boolean bSnap = snap.isChecked(), bLocal = local.isChecked(), bGrid = grid.isChecked(), b2d = two.isChecked(), bBehind = behind.isChecked(), bCol = colliders.isChecked();
					Bridge.gl(() -> {
						LibgdxEditor ed = Bridge.editor();
						PropertySet<String, Object> cfg = ed.getConfig();
						cfg.put("sceneType", "3D");
						for (java.util.Map.Entry<String, String> e : out.entrySet()) cfg.put(e.getKey(), e.getValue());
						ed.saveConfig();
						Editor3D e3 = ed.get3D();
						if (e3 != null) {
							e3.configure(cfg);
							e3.snap = bSnap;
							e3.localAxes = bLocal;
							e3.showGrid = bGrid;
							e3.setEdit2D(b2d);
							e3.show3DBehind = bBehind;
						}
						Editor3D.editorQuality = eq[0];
						Editor3D.setShowColliders(bCol);
						try {
							EditorAction.sceneConfigChanged(ed, old, cfg.toString());
						} catch (Throwable ignored) {
						}
					});
					Snack.show(Tr.t("saved", "Saved"));
				})
				.setNegativeButton(Tr.t("cancel", "Cancel"), null)
				.show());
	}

	/** Bakes on the GL thread (meshes) + a background thread (rays); the button shows the progress. */
	private static void bakeLighting(Activity a, TextView button) {
		final String label = button.getText().toString();
		button.setEnabled(false);
		Bridge.gl(() -> {
			LibgdxEditor ed = Bridge.editor();
			Editor3D e3 = ed == null ? null : ed.get3D();
			if (e3 == null) return;
			com.star4droid.template.d3.Bake3D.bake(e3.world, ed.getScene(), 1.5f, (ok, msg) -> a.runOnUiThread(() -> {
				button.setEnabled(true);
				button.setText(label);
				if (ok) Snack.show(Tr.t("s3cfg_bake_done", "Lighting baked") + " (" + msg + ")");
				else if ("none".equals(msg)) Snack.show(Tr.t("s3cfg_bake_none", "Nothing to bake: mark the scenery as Static Object"));
				else if ("too_big".equals(msg)) Snack.show(Tr.t("s3cfg_bake_big", "The scenery is too detailed to bake"));
				else Snack.show(Tr.t("s3cfg_bake_failed", "Baking failed") + ": " + msg);
			}));
			// progress on the button
			final Runnable[] tick = new Runnable[1];
			tick[0] = () -> {
				float p = com.star4droid.template.d3.Bake3D.progress;
				if (p < 0f) return;
				button.setText(label + " " + Math.round(p * 100) + "%");
				button.postDelayed(tick[0], 300);
			};
			a.runOnUiThread(() -> button.postDelayed(tick[0], 300));
		});
	}

	private static SwitchCompat sw(Activity a, String text, boolean on) {
		SwitchCompat s = new SwitchCompat(a);
		s.setText(text);
		s.setTextColor(Ui.TEXT);
		s.setChecked(on);
		s.setMinHeight(Ui.dp(a, 44));
		return s;
	}

	/** Called after the 3D view menu changed the editing layer (the rail button updates its icon). */
	public static Runnable onLayerChanged;

	/** Quick menu of the 3D view (rail button): a grid of icons; toggles stay open and show their state. */
	public static void viewMenu(Activity a, View anchor) {
		Bridge.query(() -> {
			Editor3D e = Bridge.editor().get3D();
			if (e == null) return null;
			return new boolean[]{e.snap, e.world.editorAnimate, e.edit2D, e.show3DBehind, e.showGrid, Editor3D.showColliders, e.localAxes};
		}, st -> {
			if (st == null) {
				Ui.toast(a, Tr.t("s3v_only3d", "Only in 3D scenes"));
				return;
			}
			buildViewMenu(a, st);
		});
	}

	private static final int[][] VIEW_ICONS = {
			// {icon, toggle index or -1}
			{com.star4droid.star2d.evo.R.drawable.ic_s2_view3d, -1}, {com.star4droid.star2d.evo.R.drawable.ic_s2_arrow_down, -1},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_square, -1}, {com.star4droid.star2d.evo.R.drawable.ic_s2_arrow_forward, -1},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_fit, -1}, {com.star4droid.star2d.evo.R.drawable.ic_s2_layers, 2},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_visible, 3}, {com.star4droid.star2d.evo.R.drawable.ic_s2_grid, 0},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_animation, 1}, {com.star4droid.star2d.evo.R.drawable.ic_s2_view_grid, 4},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_collider, 5}, {com.star4droid.star2d.evo.R.drawable.ic_s2_rotate, 6},
			{com.star4droid.star2d.evo.R.drawable.ic_s2_settings, -1},
	};

	private static void buildViewMenu(Activity a, boolean[] st) {
		String[] names = {Tr.t("s3v_persp", "Perspective view"), Tr.t("s3v_top", "Top view"), Tr.t("s3v_front", "Front view"), Tr.t("s3v_side", "Side view"),
				Tr.t("s3v_focus", "Focus the selected element"), Tr.t("s3v_layer_short", "2D layer"), Tr.t("s3v_behind", "3D behind 2D"),
				Tr.t("s3v_snap_short", "Snap"), Tr.t("s3v_anim_short", "Animations"), Tr.t("s3v_grid", "Grid"), Tr.t("s3v_colliders", "Colliders"),
				Tr.t("s3v_local", "Local axes"), Tr.t("s3cfg_title", "3D scene settings")};
		final boolean[] state = st.clone();
		LinearLayout col = Ui.column(a);
		col.setPadding(Ui.dp(a, 12), Ui.dp(a, 8), Ui.dp(a, 12), Ui.dp(a, 4));
		final AlertDialog[] dlg = {null};
		final int perRow = 4;
		LinearLayout row = null;
		final View[] tiles = new View[VIEW_ICONS.length];
		for (int i = 0; i < VIEW_ICONS.length; i++) {
			if (i % perRow == 0) {
				row = Ui.row(a);
				col.addView(row, Ui.matchWrap());
			}
			final int idx = i, toggle = VIEW_ICONS[i][1];
			LinearLayout tile = Ui.column(a);
			tile.setGravity(android.view.Gravity.CENTER);
			tile.setPadding(Ui.dp(a, 4), Ui.dp(a, 10), Ui.dp(a, 4), Ui.dp(a, 8));
			tile.setBackground(Ui.toggleBg(a));
			android.widget.ImageView ic = Ui.smallIcon(a, VIEW_ICONS[i][0], idx == 12 ? 0xFF90CAF9 : Ui.TEXT, 28);
			tile.addView(ic);
			TextView l = Ui.text(a, names[i], 11, Ui.TEXT_2);
			l.setGravity(android.view.Gravity.CENTER);
			l.setMaxLines(2);
			l.setPadding(0, Ui.dp(a, 4), 0, 0);
			tile.addView(l);
			if (toggle >= 0) tile.setSelected(state[toggle]);
			tiles[i] = tile;
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(a, 86), 1f);
			lp.setMargins(Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3), Ui.dp(a, 3));
			tile.setOnClickListener(x -> {
				if (idx == 12) {
					if (dlg[0] != null) dlg[0].dismiss();
					show(a);
					return;
				}
				if (toggle >= 0) {
					state[toggle] = !state[toggle];
					tile.setSelected(state[toggle]);
				}
				Bridge.query(() -> {
					Editor3D e = Bridge.editor().get3D();
					if (e == null) return null;
					switch (idx) {
						case 0: e.viewPerspective(); break;
						case 1: e.viewTop(); break;
						case 2: e.viewFront(); break;
						case 3: e.viewSide(); break;
						case 4: e.focusSelected(); break;
						case 5: e.setEdit2D(!e.edit2D); return e.edit2D ? Tr.t("s3v_layer2d", "Editing the 2D layer") : Tr.t("s3v_layer3d", "Editing the 3D world");
						case 6: e.show3DBehind = !e.show3DBehind; break;
						case 7: e.snap = !e.snap; return e.snap ? Tr.t("s3v_snap_on", "Snap on") : Tr.t("s3v_snap_off", "Snap off");
						case 8: e.world.editorAnimate = !e.world.editorAnimate; return e.world.editorAnimate ? Tr.t("s3v_anim_on", "Animations playing") : Tr.t("s3v_anim_off", "Animations stopped");
						case 9: e.showGrid = !e.showGrid; break;
						case 10: Editor3D.setShowColliders(!Editor3D.showColliders); break;
						case 11: e.localAxes = !e.localAxes; break;
					}
					return "";
				}, msg -> {
					if (msg != null && !msg.isEmpty()) Ui.toast(a, msg);
					if (idx == 5 && onLayerChanged != null) onLayerChanged.run();
					// camera views close the menu so the result is visible
					if (idx <= 4 && dlg[0] != null) dlg[0].dismiss();
				});
			});
			row.addView(tile, lp);
		}
		while (row != null && row.getChildCount() % perRow != 0) row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
		ScrollView sv = new ScrollView(a);
		sv.addView(col);
		dlg[0] = com.star4droid.star2d.ui.Ui.fitDialog(new AlertDialog.Builder(a).setTitle(Tr.t("s3v_title", "3D view")).setView(sv).setNegativeButton(Tr.t("close", "Close"), null).show());
	}
}
