package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.Renderable;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.environment.PointLight;
import com.badlogic.gdx.graphics.g3d.environment.SpotLight;
import com.badlogic.gdx.graphics.g3d.attributes.DirectionalLightsAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.PointLightsAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.SpotLightsAttribute;
import com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.math.collision.Ray;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectSet;
import com.star4droid.template.Items.StageImp;
import com.star4droid.template.Utils.PlayerItem;
import com.star4droid.template.Utils.PropertySet;

import net.mgsx.gltf.scene3d.lights.DirectionalShadowLight;
import net.mgsx.gltf.scene3d.lights.PointLightEx;
import net.mgsx.gltf.scene3d.lights.SpotLightEx;
import net.mgsx.gltf.scene3d.scene.SceneSkybox;
import net.mgsx.gltf.scene3d.shaders.PBRDepthShaderProvider;
import net.mgsx.gltf.scene3d.utils.IBLBuilder;
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute;

/**
 * The 3D world of a 3D scene: elements, lights, cameras, sky, fog, physics, render modes, quality and post effects.
 * The scene ({@link StageImp}) renders it before its 2D stages, so HUDs, joysticks and UI holders stay on top.
 * The editor uses the same class for its viewport (editor = true: no physics, no scripts).
 */
public class World3D implements Disposable {
	/** Seconds since the start (shaders, water). */
	public static float time;
	/** World being drawn now (shaders read its sun / ambient). */
	public static World3D drawing;
	/** World of the scene running now (blocks without a world argument use it). */
	public static World3D current;

	public final StageImp stage;
	public boolean editor;
	public final Array<Object3D> objects = new Array<Object3D>();
	public final Array<Light3D> lights = new Array<Light3D>();
	public final Array<Camera3D> cameras = new Array<Camera3D>();
	public Camera3D activeCamera;
	/** Camera used when the scene has none (and by the editor). */
	public final PerspectiveCamera defaultCamera = new PerspectiveCamera(60, 16, 9);
	public Camera camera = defaultCamera;
	private Physics3D physics;

	// ---- look
	public String renderMode = Shaders3D.SIMPLE, preset = "DAY", skyMode = "GRADIENT", postEffect = "NONE", postParams = "";
	public final Color ambient = new Color(0.45f, 0.47f, 0.52f, 1f), sunColor = new Color(1f, 0.96f, 0.88f, 1f);
	public final Color skyTop = new Color(0.36f, 0.62f, 0.95f, 1f), skyBottom = new Color(0.78f, 0.88f, 0.98f, 1f), fogColor = new Color(0.78f, 0.86f, 0.95f, 1f);
	public final Vector3 sunDir = new Vector3(-0.45f, -1f, -0.35f).nor();
	public float sunIntensity = 1f, ambientIntensity = 1f, fogNear = 40, fogFar = 160, shadowDistance = 40;
	public boolean sunEnabled = true, sunShadows = true, fogEnabled;
	public String skyImage = "";
	public String defaultQuality = "";
	public float exposure = 1f;

	// ---- render objects
	private ModelBatch batch, unlitBatch, shadowBatch, outlineBatch;
	private String batchMode = "";
	private boolean batchPixel;
	private final Environment env = new Environment();
	/** Same lights as env without the shadow map (elements with Receive Shadows off). */
	private final Environment envNoShadow = new Environment();
	private DirectionalLight sun;
	private DirectionalShadowLight shadowLight;
	private int shadowSizeNow = -1;
	private ShapeRenderer shapes;
	private ModelInstance skyDome;
	private Texture skyTexture;
	private String skyTextureFor = "";
	private FrameBuffer fbo;
	private boolean fboFailed;
	private PostFx3D post;
	private final Array<Renderable> outlines = new Array<Renderable>();
	private final Array<Object3D> visible = new Array<Object3D>();
	private final Array<Object3D> waters = new Array<Object3D>();
	private com.badlogic.gdx.graphics.g3d.Attribute iblDiffuse, iblSpecular;
	/** Lighting read from the sky picture (PBR): replaces the generic outdoor light when the sky is a picture. */
	private SkyIbl.Result skyIbl;
	private String skyIblFailed;
	/** Scene setting "Sky Lighting": PBR elements are lit and mirror the sky picture. */
	public boolean skyLighting = true;
	/** Scene setting "Baked Lighting": the scenery uses the light worked out in the editor (lighting/scene.bake), when there is one. */
	public boolean bakedLighting = true;
	/** The scene whose baked light is used (the editor sets it; a game uses its stage's scene). */
	public String bakeScene;

	public String bakeSceneName() {
		if (bakeScene != null) return bakeScene;
		return stage != null ? stage.sceneName : null;
	}

	/** Scene setting "Sun From Sky": the sun's direction is taken from the brightest spot of the sky picture. */
	public boolean sunFromSky;
	private Texture brdfLut;

	public World3D(StageImp stage) {
		this.stage = stage;
		Assets3D.checkContext();
		if (stage != null) current = this;
		defaultCamera.position.set(0, 4, 10);
		defaultCamera.lookAt(0, 0.5f, 0);
		defaultCamera.near = 0.1f;
		defaultCamera.far = 500f;
		defaultCamera.update();
		if (stage != null && stage.getProject() != null) Assets3D.projectPath = stage.getProject().getPath();
	}

	// ------------------------------------------------------------------ registry

	public void add(Object3D o) {
		if (!objects.contains(o, true)) objects.add(o);
	}

	public void remove(Object3D o) {
		objects.removeValue(o, true);
		touchingPairs.removeIf(o.getName());
	}

	public void addLight(Light3D l) {
		if (!lights.contains(l, true)) lights.add(l);
	}

	public void removeLight(Light3D l) {
		lights.removeValue(l, true);
	}

	public void addCamera(Camera3D c) {
		if (!cameras.contains(c, true)) cameras.add(c);
		if (c.def != null && c.def.Active || activeCamera == null && !editor) setActiveCamera(c);
	}

	public void setActiveCamera(Camera3D c) {
		activeCamera = c;
	}

	/** Physics allowed (game, not the editor). */
	public boolean physicsAllowed() {
		return !editor;
	}

	public Physics3D physics() {
		if (physics == null) {
			physics = new Physics3D(this);
			physics.setGravity(gravity.x, gravity.y, gravity.z);
		}
		return physics;
	}

	public boolean hasPhysics() {
		return physics != null;
	}

	public final Vector3 gravity = new Vector3(0, -9.81f, 0);

	public void setGravity(float x, float y, float z) {
		gravity.set(x, y, z);
		if (physics != null) physics.setGravity(x, y, z);
	}

	public Object3D find(String name) {
		for (Object3D o : objects) if (name.equals(o.getName())) return o;
		return null;
	}

	// ------------------------------------------------------------------ scene settings

	private static String str(PropertySet<String, Object> p, String k, String def) {
		if (p == null || !p.containsKey(k) || p.get(k) == null) return def;
		String s = p.get(k).toString();
		return s.length() == 0 ? def : s;
	}

	private static float num(PropertySet<String, Object> p, String k, float def) {
		try {
			String s = str(p, k, null);
			return s == null ? def : Float.parseFloat(s);
		} catch (Exception e) {
			return def;
		}
	}

	private static boolean bool(PropertySet<String, Object> p, String k, boolean def) {
		String s = str(p, k, null);
		return s == null ? def : "true".equalsIgnoreCase(s);
	}

	/** Reads the 3D settings of the scene (configs/scene.json). */
	public void configure(PropertySet<String, Object> p) {
		renderMode = str(p, "Render Mode", Shaders3D.SIMPLE).toUpperCase();
		preset = str(p, "Lighting Preset", "DAY").toUpperCase();
		applyPreset(preset);
		if ("CUSTOM".equals(preset)) {
			ambient.set(Materials3D.color(str(p, "Ambient Color", "#737882"), ambient));
			ambientIntensity = num(p, "Ambient Intensity", 1f);
			sunEnabled = bool(p, "Sun", true);
			sunColor.set(Materials3D.color(str(p, "Sun Color", "#FFF5E0"), sunColor));
			sunIntensity = num(p, "Sun Intensity", 1f);
			setSunAngles(num(p, "Sun Pitch", -55), num(p, "Sun Yaw", 35));
			skyTop.set(Materials3D.color(str(p, "Sky Top", "#5C9EF2"), skyTop));
			skyBottom.set(Materials3D.color(str(p, "Sky Bottom", "#C7E0FA"), skyBottom));
			fogEnabled = bool(p, "Fog", false);
			fogColor.set(Materials3D.color(str(p, "Fog Color", "#C7DBF2"), fogColor));
			fogNear = num(p, "Fog Near", 40);
			fogFar = num(p, "Fog Far", 160);
		}
		skyMode = str(p, "Sky", skyMode).toUpperCase();
		skyImage = str(p, "Sky Image", "");
		skyLighting = bool(p, "Sky Lighting", true);
		sunFromSky = bool(p, "Sun From Sky", false);
		bakedLighting = bool(p, "Baked Lighting", true);
		cascadedShadows = bool(p, "Cascaded Shadows", false);
		Shaders3D.contactShadows = bool(p, "Contact Shadows", true) && !Quality3D.LOW.equals(Quality3D.level);
		sunShadows = bool(p, "Shadows", true);
		shadowDistance = num(p, "Shadow Distance", 40);
		gravity.set(num(p, "Gravity X", 0), num(p, "Gravity Y", -9.81f), num(p, "Gravity Z", 0));
		if (physics != null) physics.setGravity(gravity.x, gravity.y, gravity.z);
		postEffect = str(p, "Post Effect", "NONE").toUpperCase();
		postParams = str(p, "Post Params", "");
		PostFx3D.amount = 1f; // every scene starts at full strength ("amount=0.5" in Post Params)
		PostFx3D.resetLook();
		PostFx3D.resetBloom();
		PostFx3D.bloom = Math.max(0f, num(p, "Bloom", 0f));
		PostFx3D.bloomThreshold = num(p, "Bloom Threshold", 0.7f);
		PostFx3D.bloomRadius = num(p, "Bloom Radius", 1f);
		PostFx3D.resetCamera();
		PostFx3D.hdr = bool(p, "HDR", false);
		PostFx3D.exposure = num(p, "Exposure", 1f);
		PostFx3D.screenReflections = num(p, "Screen Reflections", 1f);
		PostFx3D.fogDensity = num(p, "Height Fog", 0f);
		PostFx3D.fogHeight = num(p, "Fog Height", 0f);
		PostFx3D.lightShafts = num(p, "Light Shafts", 0f);
		PostFx3D.depthOfField = num(p, "Depth Of Field", 0f);
		PostFx3D.focusDistance = num(p, "Focus Distance", 0f);
		PostFx3D.motionBlur = num(p, "Motion Blur", 0f);
		PostFx3D.lensFlare = num(p, "Lens Flare", 0f);
		for (String part : postParams.split(";")) {
			int eq = part.indexOf('=');
			if (eq <= 0) continue;
			String key = part.substring(0, eq).trim().toLowerCase();
			float val;
			try {
				val = Float.parseFloat(part.substring(eq + 1).trim());
			} catch (Exception ignored) {
				continue;
			}
			if ("amount".equals(key)) PostFx3D.amount = val;
			else if ("contrast".equals(key)) PostFx3D.contrast = val;
			else if ("saturation".equals(key)) PostFx3D.saturation = val;
			else if ("warmth".equals(key)) PostFx3D.warmth = val;
			else if ("filmic".equals(key)) PostFx3D.filmic = val;
			else if ("bloom".equals(key)) PostFx3D.bloom = Math.max(0f, val);
			else if ("bloom_threshold".equals(key)) PostFx3D.bloomThreshold = val;
			else if ("bloom_radius".equals(key)) PostFx3D.bloomRadius = val;
		}
		Shaders3D.toonBands = num(p, "Toon Bands", 3);
		exposure = num(p, "Exposure", 1f);
		defaultQuality = str(p, "Quality", "MEDIUM");
		if (!editor) Quality3D.load(defaultQuality);
	}

	public void setSunAngles(float pitch, float yaw) {
		sunDir.set(0, 0, -1).mul(new com.badlogic.gdx.math.Quaternion().setEulerAngles(yaw, pitch, 0)).nor();
	}

	/** Ready-made lighting moods. */
	public void applyPreset(String p) {
		preset = p == null ? "DAY" : p.toUpperCase();
		fogEnabled = false;
		sunEnabled = true;
		if ("SUNSET".equals(preset)) {
			ambient.set(0.42f, 0.33f, 0.36f, 1);
			sunColor.set(1f, 0.62f, 0.36f, 1);
			sunIntensity = 1.1f;
			setSunAngles(-14, 60);
			skyTop.set(0.25f, 0.33f, 0.62f, 1);
			skyBottom.set(1f, 0.6f, 0.38f, 1);
			fogEnabled = true;
			fogColor.set(0.95f, 0.62f, 0.45f, 1);
			fogNear = 50;
			fogFar = 220;
		} else if ("NIGHT".equals(preset)) {
			ambient.set(0.12f, 0.14f, 0.24f, 1);
			sunColor.set(0.45f, 0.55f, 0.85f, 1);
			sunIntensity = 0.35f;
			setSunAngles(-40, -30);
			skyTop.set(0.02f, 0.03f, 0.08f, 1);
			skyBottom.set(0.07f, 0.09f, 0.18f, 1);
			fogEnabled = true;
			fogColor.set(0.05f, 0.06f, 0.12f, 1);
			fogNear = 20;
			fogFar = 90;
		} else if ("OVERCAST".equals(preset)) {
			ambient.set(0.55f, 0.57f, 0.6f, 1);
			sunColor.set(0.7f, 0.72f, 0.75f, 1);
			sunIntensity = 0.55f;
			setSunAngles(-70, 20);
			skyTop.set(0.6f, 0.63f, 0.68f, 1);
			skyBottom.set(0.78f, 0.8f, 0.82f, 1);
			fogEnabled = true;
			fogColor.set(0.75f, 0.77f, 0.8f, 1);
			fogNear = 30;
			fogFar = 140;
		} else if ("STUDIO".equals(preset)) {
			ambient.set(0.55f, 0.55f, 0.58f, 1);
			sunColor.set(1f, 1f, 1f, 1);
			sunIntensity = 0.9f;
			setSunAngles(-45, 45);
			skyTop.set(0.22f, 0.23f, 0.26f, 1);
			skyBottom.set(0.36f, 0.37f, 0.4f, 1);
		} else if ("HORROR".equals(preset)) {
			ambient.set(0.2f, 0.21f, 0.26f, 1);
			sunColor.set(0.55f, 0.6f, 0.78f, 1);
			sunIntensity = 0.45f;
			setSunAngles(-35, -60);
			skyTop.set(0.08f, 0.09f, 0.14f, 1);
			skyBottom.set(0.2f, 0.21f, 0.27f, 1);
			fogEnabled = true;
			fogColor.set(0.16f, 0.17f, 0.22f, 1);
			fogNear = 12;
			fogFar = 60;
		} else if ("INDOOR".equals(preset)) {
			ambient.set(0.5f, 0.47f, 0.42f, 1);
			sunColor.set(1f, 0.92f, 0.8f, 1);
			sunIntensity = 0.5f;
			setSunAngles(-60, 30);
			skyTop.set(0.3f, 0.28f, 0.26f, 1);
			skyBottom.set(0.4f, 0.37f, 0.34f, 1);
		} else if ("CARTOON".equals(preset)) {
			ambient.set(0.6f, 0.62f, 0.68f, 1);
			sunColor.set(1f, 0.98f, 0.92f, 1);
			sunIntensity = 0.9f;
			setSunAngles(-50, 30);
			skyTop.set(0.3f, 0.6f, 1f, 1);
			skyBottom.set(0.75f, 0.9f, 1f, 1);
		} else if (!"CUSTOM".equals(preset)) { // DAY
			ambient.set(0.45f, 0.47f, 0.52f, 1);
			sunColor.set(1f, 0.96f, 0.88f, 1);
			sunIntensity = 1f;
			setSunAngles(-55, 35);
			skyTop.set(0.36f, 0.62f, 0.95f, 1);
			skyBottom.set(0.78f, 0.88f, 0.98f, 1);
			fogColor.set(0.78f, 0.86f, 0.95f, 1);
			fogNear = 60;
			fogFar = 260;
		}
		ambientIntensity = 1f;
	}

	// ------------------------------------------------------------------ frame

	private boolean playing = true;

	/** Logic of a frame (physics, animations, cameras). The scene calls it before {@link #render()}. */
	public void update(float dt, boolean playing) {
		this.playing = playing;
		if (!editor) current = this;
		time += dt;
		if (playing && !editor) Tween3D.update(dt);
		if (playing && physics != null) {
			buoyancy(dt);
			physics.step(dt);
		}
		for (int i = 0; i < objects.size; i++) {
			Object3D o = objects.get(i);
			if (playing || editorAnimate || o == animPreview) o.updateAnimation(dt);
		}
		int w = Math.max(1, Gdx.graphics.getWidth()), h = Math.max(1, Gdx.graphics.getHeight());
		if (activeCamera != null && !editor) {
			activeCamera.resize(w, h);
			activeCamera.frame(dt);
			camera = activeCamera.cam;
		} else if (!editorCameraLocked) {
			defaultCamera.viewportWidth = w;
			defaultCamera.viewportHeight = h;
			defaultCamera.update();
			camera = defaultCamera;
		}
		for (int i = 0; i < cameras.size; i++) {
			Camera3D c = cameras.get(i);
			if (c != activeCamera && !editor) c.frame(dt);
		}
		for (int i = 0; i < lights.size; i++) lights.get(i).frame(dt);
	}

	/** Editor: animations preview. */
	public boolean editorAnimate;
	/** Editor: the one element whose animation is being previewed by the Play button (null = none). */
	public Object3D animPreview;

	/** Editor: starts previewing an element's animation (plays its clip and ticks only it). */
	public void playAnimPreview(Object3D o) {
		if (o == null) return;
		if (animPreview != null && animPreview != o) stopAnimPreview();
		animPreview = o;
		o.playAnimation(o.getDef().Animation, o.getDef().Animation_Loop, o.getDef().Animation_Speed);
	}

	/** Editor: an animation is being previewed (the view must stay smooth). */
	public boolean isAnimPreview() {
		return animPreview != null;
	}

	/** Editor: stops the preview and rebuilds the element so it returns to its rest pose. */
	public void stopAnimPreview() {
		Object3D o = animPreview;
		animPreview = null;
		if (o != null) try {
			o.buildModel();
		} catch (Throwable ignored) {
		}
	}
	/** Editor: camera set by the editor. */
	public boolean editorCameraLocked;

	private void buoyancy(float dt) {
		waters.clear();
		for (Object3D o : objects) if (o.water != null && o.isVisible()) waters.add(o);
		if (waters.size == 0) return;
		for (Object3D o : objects) {
			if (o.rigid == null || !"DYNAMIC".equals(o.def.Body)) continue;
			for (Object3D w : waters) {
				if (w.def.Buoyancy <= 0) continue;
				// inside the water's square?
				float hx = w.getSizeX() * 0.5f, hz = w.getSizeZ() * 0.5f;
				if (Math.abs(o.position.x - w.position.x) > hx || Math.abs(o.position.z - w.position.z) > hz) continue;
				float surface = w.heightAt(o.position.x, o.position.z);
				float half = o.getSizeY() * 0.5f;
				float bottom = o.position.y - half;
				float depth = surface - bottom;
				if (depth <= 0) continue;
				float sub = MathUtils.clamp(depth / Math.max(0.01f, half * 2), 0, 1);
				float mass = Math.max(0.001f, o.def.Mass);
				Vector3 v = o.rigid.getLinearVelocity();
				float lift = -physics.gravity.y * mass * sub * 1.6f * w.def.Buoyancy;
				o.applyForce(-v.x * mass * 0.8f * sub, lift - v.y * mass * 1.5f * sub, -v.z * mass * 0.8f * sub);
				o.rigid.setAngularVelocity(o.rigid.getAngularVelocity().scl(1f - Math.min(1f, 1.5f * dt * sub)));
				break;
			}
		}
	}

	// ------------------------------------------------------------------ render

	private void ensureBatches(boolean main) {
		boolean pixel = Quality3D.pixelLighting;
		if (batch != null && renderMode.equals(batchMode) && pixel == batchPixel) return;
		// a picture drawn into a frame buffer with other quality settings (the editor's camera preview): the existing batches
		// (making new ones builds the light pictures in frame buffers, which binds the screen)
		if (!main && batch != null && renderMode.equals(batchMode)) return;
		if (batch != null) batch.dispose();
		if (Shaders3D.PBR.equals(renderMode)) {
			batch = new SafeBatch(Shaders3D.pbr());
			if (shadowBatch != null) shadowBatch.dispose();
			com.badlogic.gdx.graphics.g3d.shaders.DepthShader.Config dc = PBRDepthShaderProvider.createDefaultConfig();
			dc.numBones = Shaders3D.NUM_BONES; // default 12: animated characters would throw "too many bones" in the shadow pass
			shadowBatch = new SafeBatch(new PBRDepthShaderProvider(dc));
			buildIbl();
		} else {
			batch = new SafeBatch(new Shaders3D.Provider(renderMode, pixel));
			if (shadowBatch != null) shadowBatch.dispose();
			shadowBatch = new SafeBatch(new Shaders3D.DepthProvider());
		}
		if (unlitBatch == null) unlitBatch = new SafeBatch(new Shaders3D.Provider(Shaders3D.UNLIT, false));
		if (outlineBatch == null) outlineBatch = new SafeBatch(new Shaders3D.Provider(Shaders3D.SIMPLE, false));
		batchMode = renderMode;
		batchPixel = pixel;
	}

	private void buildIbl() {
		if (iblDiffuse != null) return;
		try {
			DirectionalLight l = new DirectionalLight();
			l.direction.set(sunDir);
			l.color.set(sunColor);
			IBLBuilder ib = IBLBuilder.createOutdoor(l);
			com.badlogic.gdx.graphics.Cubemap diff = ib.buildIrradianceMap(64);
			com.badlogic.gdx.graphics.Cubemap spec = ib.buildRadianceMap(6);
			ib.dispose();
			iblDiffuse = PBRCubemapAttribute.createDiffuseEnv(diff);
			iblSpecular = PBRCubemapAttribute.createSpecularEnv(spec);
			brdfLut = new Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"));
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "IBL: " + t);
		}
	}

	private final Vector3 tmp = new Vector3(), tmp2 = new Vector3();

	/** The lighting of the sky picture, built when the picture changes; null when the sky is not a picture (or it failed). */
	private SkyIbl.Result skyLight() {
		if (!skyLighting || !"IMAGE".equals(skyMode) || skyImage == null || skyImage.length() == 0) return null;
		if (skyIbl != null && skyImage.equals(skyIbl.key)) return skyIbl;
		if (skyImage.equals(skyIblFailed)) return null;
		if (skyIbl != null) skyIbl.dispose();
		skyIbl = SkyIbl.build(skyImage);
		if (skyIbl == null) skyIblFailed = skyImage;
		return skyIbl;
	}

	private void buildEnvironment() {
		env.clear();
		float ai = ambientIntensity * (Shaders3D.UNLIT.equals(renderMode) ? 1 : 1);
		env.set(new ColorAttribute(ColorAttribute.AmbientLight, ambient.r * ai, ambient.g * ai, ambient.b * ai, 1f));
		if (fogEnabled) env.set(new ColorAttribute(ColorAttribute.Fog, fogColor));
		Shaders3D.fogNear = fogEnabled ? fogNear : 1e6f;
		Shaders3D.fogFar = fogEnabled ? fogFar : 1e7f;
		boolean pbr = Shaders3D.PBR.equals(renderMode);
		SkyIbl.Result sky = pbr ? skyLight() : null;
		if (sky != null && sunFromSky && sky.sunStrength > 1.6f) {
			// the sun's side from the picture; kept at least 18 degrees high so the shadows stay short enough to read
			sunDir.set(sky.toSun).scl(-1f);
			float minY = 0.309f;
			if (-sunDir.y < minY) {
				float h = (float) Math.sqrt(sunDir.x * sunDir.x + sunDir.z * sunDir.z);
				float k = h < 1e-4f ? 0f : (float) Math.sqrt(1f - minY * minY) / h;
				sunDir.set(sunDir.x * k, -minY, sunDir.z * k);
			}
		}
		if (sky != null) {
			// the sky picture lights the scene: its colors, not the ambient color (Ambient Intensity scales it)
			env.set(PBRCubemapAttribute.createDiffuseEnv(sky.diffuse));
			env.set(PBRCubemapAttribute.createSpecularEnv(sky.specular));
			env.set(new ColorAttribute(ColorAttribute.AmbientLight, ai, ai, ai, 1f));
			if (brdfLut != null) env.set(new PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, brdfLut));
			env.set(new PBRFloatAttribute(PBRFloatAttribute.ShadowBias, 1f / 255f));
		} else if (pbr && iblDiffuse != null) {
			env.set(iblDiffuse);
			env.set(iblSpecular);
			if (brdfLut != null) env.set(new PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, brdfLut));
			env.set(new PBRFloatAttribute(PBRFloatAttribute.ShadowBias, 1f / 255f));
		}
		DirectionalLightsAttribute dirs = new DirectionalLightsAttribute();
		PointLightsAttribute points = new PointLightsAttribute();
		SpotLightsAttribute spots = new SpotLightsAttribute();
		if (sunEnabled && sunIntensity > 0) {
			DirectionalLight d = shadowLight != null && useShadows() ? shadowLight : (sun == null ? (sun = new net.mgsx.gltf.scene3d.lights.DirectionalLightEx()) : sun);
			d.direction.set(sunDir);
			d.color.set(sunColor.r * sunIntensity, sunColor.g * sunIntensity, sunColor.b * sunIntensity, 1f);
			if (d instanceof net.mgsx.gltf.scene3d.lights.DirectionalLightEx) {
				((net.mgsx.gltf.scene3d.lights.DirectionalLightEx) d).intensity = pbr ? sunIntensity * 3f : 1f;
				d.color.set(sunColor.r * (pbr ? 1 : sunIntensity), sunColor.g * (pbr ? 1 : sunIntensity), sunColor.b * (pbr ? 1 : sunIntensity), 1f);
			}
			dirs.lights.add(d);
		}
		// lights: directional ones always, the nearest point / spot lights to the camera
		lightsTmp.clear();
		for (Light3D l : lights) {
			if (!l.on || !l.isVisible()) continue;
			float inten = l.frame(0);
			if (inten <= 0) continue;
			if ("DIRECTIONAL".equals(l.type)) {
				if (l.dir == null) l.dir = new net.mgsx.gltf.scene3d.lights.DirectionalLightEx();
				l.dir.direction.set(l.direction);
				l.dir.color.set(l.color.r * inten, l.color.g * inten, l.color.b * inten, 1f);
				l.dir.intensity = pbr ? inten * 3f : 1f;
				if (pbr) l.dir.color.set(l.color);
				if (dirs.lights.size < 2) dirs.lights.add(l.dir);
			} else lightsTmp.add(l);
		}
		lightsTmp.sort(byCameraDistance);
		int maxPoint = Quality3D.pixelLighting ? 6 : 4, maxSpot = 3;
		for (Light3D l : lightsTmp) {
			float inten = l.frame(0);
			if ("SPOT".equals(l.type)) {
				if (spots.lights.size >= maxSpot) continue;
				if (l.spot == null) l.spot = new SpotLightEx();
				l.spot.position.set(l.position);
				l.spot.direction.set(l.direction);
				if (pbr) l.spot.setConeDeg(l.cone, l.cone * (1f - MathUtils.clamp(l.softness, 0f, 0.95f))); // gdx-gltf: angle offset / scale
				else {
					l.spot.cutoffAngle = l.cone; // SIMPLE / SOFT / TOON (Shaders3D.spotFragment): half angle in degrees + edge sharpness
					l.spot.exponent = 1f + (1f - l.softness) * 10f;
				}
				l.spot.color.set(l.color);
				// same falloff as the point lights (color * intensity / (1 + d^2)), a bit stronger: a spot lights a small area
				l.spot.intensity = pbr ? inten * 25f * l.range : inten * l.range * 1.6f;
				l.spot.range = l.range;
				spots.lights.add(l.spot);
			} else {
				if (points.lights.size >= maxPoint) continue;
				if (l.point == null) l.point = new PointLightEx();
				l.point.position.set(l.position);
				l.point.color.set(l.color);
				l.point.intensity = pbr ? inten * 25f * l.range : inten * l.range * 1.2f;
				l.point.range = l.range;
				points.lights.add(l.point);
			}
		}
		if (dirs.lights.size > 0) env.set(dirs);
		if (points.lights.size > 0) env.set(points);
		if (spots.lights.size > 0) env.set(spots);
		if (useShadows() && shadowLight != null) env.shadowMap = shadowLight;
		else env.shadowMap = null;
		envNoShadow.clear();
		envNoShadow.set(env);
		envNoShadow.shadowMap = null;
	}

	private final Array<Light3D> lightsTmp = new Array<Light3D>();
	private final java.util.Comparator<Light3D> byCameraDistance = new java.util.Comparator<Light3D>() {
		@Override
		public int compare(Light3D a, Light3D b) {
			Vector3 cp = camera.position;
			return Float.compare(a.position.dst2(cp), b.position.dst2(cp));
		}
	};

	/**
	 * The scaled picture's frame buffer. libGDX gives it a 16-bit depth buffer: surfaces a few centimeters apart (a road on
	 * the grass) flickered into blocks at 20 m. A 24-bit depth render buffer is used when the GPU has one.
	 */
	/** The main picture's depth as a texture (for the camera effects), when the GPU has one. */
	private Texture depthTex;
	private boolean fboHdr, fboDepth, fboWantHdr, fboWantDepth;
	private Target3D target;
	private final com.badlogic.gdx.math.Matrix4 lastViewProj = new com.badlogic.gdx.math.Matrix4();
	private boolean lastViewProjSet;

	private static FrameBuffer newFrameBuffer(int fw, int fh) {
		try {
			com.badlogic.gdx.graphics.glutils.FrameBuffer.FrameBufferBuilder b = new com.badlogic.gdx.graphics.glutils.FrameBuffer.FrameBufferBuilder(fw, fh);
			b.addBasicColorTextureAttachment(Pixmap.Format.RGB888);
			b.addDepthRenderBuffer(0x81A6); // GL_DEPTH_COMPONENT24
			return b.build();
		} catch (Throwable t) {
			return new FrameBuffer(Pixmap.Format.RGB888, fw, fh, true);
		}
	}

	private final Vector3 snapRight = new Vector3(), snapUp = new Vector3(), snapDir = new Vector3();

	/** Moves the shadow area center in whole shadow-map texels (seen from the sun): shadow edges no longer swim while the camera moves. */
	private void snapShadowCenter(Vector3 center) {
		if (shadowSizeNow <= 0) return;
		float texel = Math.max(10f, shadowDistance) / shadowSizeNow;
		snapDir.set(sunDir).nor();
		if (snapDir.isZero() || Float.isNaN(snapDir.x)) return;
		snapUp.set(Math.abs(snapDir.y) > 0.99f ? Vector3.X : Vector3.Y);
		snapRight.set(snapDir).crs(snapUp).nor();
		snapUp.set(snapRight).crs(snapDir).nor();
		float a = Math.round(center.dot(snapRight) / texel) * texel;
		float b = Math.round(center.dot(snapUp) / texel) * texel;
		float c = center.dot(snapDir);
		center.set(snapRight).scl(a).mulAdd(snapUp, b).mulAdd(snapDir, c);
	}

	private boolean useShadows() {
		return sunEnabled && sunShadows && Quality3D.shadowSize > 0 && !Shaders3D.UNLIT.equals(renderMode);
	}

	private void ensureShadow(boolean main) {
		int size = useShadows() ? Quality3D.shadowSize : 0;
		if (size == shadowSizeNow) return;
		// only the screen picture may make it again: making a frame buffer binds the screen, and a picture drawn into a frame
		// buffer (the editor's camera preview, a CAMERAVIEW, the mirror) would end up on the screen (it uses the existing one)
		if (!main && shadowLight != null) return;
		if (shadowLight != null) {
			shadowLight.dispose();
			shadowLight = null;
		}
		shadowSizeNow = size;
		if (size > 0) {
			float d = Math.max(10f, shadowDistance);
			shadowLight = new DirectionalShadowLight(size, size, d, d, 0.1f, d * 3f);
		}
	}

	/** Draws the world with its camera on the whole screen (or into the frame buffer for scale / post effects). */
	public void render() {
		render(camera, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
	}

	/**
	 * Draws the world with a camera into the current target (screen or a frame buffer of size w x h).
	 * main = the screen picture (render scale + post effects apply).
	 */
	public void render(Camera cam, int w, int h, boolean main) {
		drawing = this;
		if (main) { // the editor shows the mirror too
			try {
				Reflect3D.capture(this, cam, w, h);
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "reflection: " + t);
			}
			drawing = this;
		}
		if (main) {
			try {
				Canvas3D.upload();
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "canvas: " + t);
			}
		}
		// the frame buffer this picture goes into (a preview, a CAMERAVIEW, the mirror): put back if a step below binds another
		int outer = main ? -1 : boundFramebuffer();
		ensureBatches(main);
		ensureShadow(main);
		if (!editor) Quality3D.apply();
		// visible elements
		float viewDist = Quality3D.viewDistance;
		visible.clear();
		for (int i = 0; i < objects.size; i++) {
			Object3D o = objects.get(i);
			o.sync();
			if (!o.isVisible() || o.instance == null) continue;
			if (!editor && Gdx.graphics.getFrameId() - o.batchedFrame <= 2) continue; // drawn by a batch
			o.center(tmp);
			float maxD = o.def.Draw_Distance > 0 ? o.def.Draw_Distance : (o.water != null || "TERRAIN".equals(o.def.Mesh) ? viewDist * 4 : viewDist);
			float dist = tmp.dst(cam.position) - o.radius;
			if (dist > maxD && !editor) continue;
			if (!cam.frustum.sphereInFrustum(tmp, o.radius)) continue;
			visible.add(o);
		}
		buildEnvironment();
		if (main) {
			findContacts(cam);
			try {
				Bake3D.apply(this, objects, bakeSceneName(), bakedLighting);
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "baked lighting: " + t);
			}
		}
		if (main && Shaders3D.PBR.equals(renderMode) && !Quality3D.LOW.equals(Quality3D.level)) {
			try {
				probes.update(objects, visible);
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "reflection probes: " + t);
				SafeBatch.reset(batch);
				SafeBatch.reset(unlitBatch);
			}
		}
		// shadows (main picture only: the shadow pass binds its own frame buffer)
		boolean csmOn = false;
		if (main && useShadows() && shadowLight != null && visible.size > 0) {
			Vector3 center = tmp2.set(cam.direction).scl(shadowDistance * 0.4f).add(cam.position);
			snapShadowCenter(center);
			shadowLight.setCenter(center);
			shadowLight.direction.set(sunDir);
			Shaders3D.shadowTexel = Math.max(10f, shadowDistance) / shadowSizeNow;
			Shaders3D.shadowRange = Math.max(10f, shadowDistance) * 3f - 0.1f;
			Shaders3D.shadowDir.set(sunDir).nor();
			// cascades (PBR, large scenes): sharp shadows near the camera and shadows far away too
			csmOn = cascadedShadows && Shaders3D.PBR.equals(renderMode) && cam instanceof PerspectiveCamera && !editor;
			if (csmOn) {
				try {
					if (csm == null) csm = new net.mgsx.gltf.scene3d.scene.CascadeShadowMap(2);
					PerspectiveCamera pc = (PerspectiveCamera) cam;
					csmCam.fieldOfView = pc.fieldOfView;
					csmCam.viewportWidth = pc.viewportWidth;
					csmCam.viewportHeight = pc.viewportHeight;
					csmCam.position.set(pc.position);
					csmCam.direction.set(pc.direction);
					csmCam.up.set(pc.up);
					csmCam.near = pc.near;
					csmCam.far = Math.min(pc.far, Math.max(60f, shadowDistance * 4f));
					csmCam.update();
					csm.setCascades(csmCam, shadowLight, 0f, 4f);
				} catch (Throwable t) {
					Gdx.app.error("Star2D-3D", "cascaded shadows: " + t);
					cascadedShadows = false;
					csmOn = false;
				}
			}
			renderShadowCasters(shadowLight, center, csmOn ? csmCam.far : shadowDistance);
			if (csmOn) for (DirectionalShadowLight l : csm.lights) renderShadowCasters(l, l.getCenter(tmp4), csmCam.far);
		}
		if (csmOn) {
			env.set(csm.attribute);
		} else {
			env.remove(net.mgsx.gltf.scene3d.attributes.CascadeShadowMapAttribute.Type);
		}
		// glass: the picture behind see-through materials (sky + solid elements), read by their shader
		if (main && Shaders3D.PBR.equals(renderMode) && Quality3D.postEffects && cam instanceof PerspectiveCamera) {
			boolean glass = false;
			for (int i = 0; i < visible.size && !glass; i++) glass = Surface3D.hasTransmission(visible.get(i).instance);
			if (glass) drawGlassSource(cam, w, h);
		}
		// realistic camera: HDR light, screen reflections, fog, light shafts, depth of field, motion blur, lens flare (game only)
		boolean ssrHere = false;
		if (main && !editor && PostFx3D.screenReflections > 0f && Shaders3D.PBR.equals(renderMode))
			for (int i = 0; i < visible.size && !ssrHere; i++) {
				ModelInstance vi = visible.get(i).instance;
				for (com.badlogic.gdx.graphics.g3d.Material m : vi.materials) if (m.has(Surface3D.ScreenReflect.Type)) { ssrHere = true; break; }
			}
		boolean camFx = main && !editor && Quality3D.postEffects && !Quality3D.LOW.equals(Quality3D.level);
		boolean wantDepth = camFx && PostFx3D.needsDepth(ssrHere);
		boolean wantHdr = camFx && PostFx3D.hdr;
		boolean useFbo = main && !editor && !fboFailed && (Quality3D.renderScale < 0.999f || wantDepth || wantHdr
				|| ((!"NONE".equals(postEffect) || PostFx3D.grading() || PostFx3D.bloomOn()) && Quality3D.postEffects));
		int fw = w, fh = h;
		if (useFbo) {
			fw = Math.max(16, (int) (w * Quality3D.renderScale));
			fh = Math.max(16, (int) (h * Quality3D.renderScale));
			if (wantDepth || wantHdr) {
				// the camera effects: HDR color and depth texture (plain GL, works on OpenGL ES 2 too)
				if (target == null || target.getWidth() != fw || target.getHeight() != fh || wantHdr != fboWantHdr || wantDepth != fboWantDepth) {
					if (target != null) target.dispose();
					target = null;
					fboWantHdr = wantHdr;
					fboWantDepth = wantDepth;
					try {
						target = Target3D.create(fw, fh, wantHdr, true, wantDepth);
					} catch (Throwable t) {
						Gdx.app.error("Star2D-3D", "camera buffer: " + t);
						target = null;
					}
				}
				if (target != null) {
					if (fbo != null) { fbo.dispose(); fbo = null; }
					fboHdr = target.hdr;
					depthTex = target.getDepthTexture();
					fboDepth = depthTex != null;
				}
			} else if (target != null) {
				target.dispose();
				target = null;
			}
			if (target == null && (fbo == null || com.badlogic.gdx.graphics.glutils.SafeFrameBuffers.isBroken(fbo) || fbo.getWidth() != fw || fbo.getHeight() != fh)) {
				if (fbo != null) fbo.dispose();
				fbo = null;
				fboHdr = fboDepth = false;
				depthTex = null;
				try {
					fbo = newFrameBuffer(fw, fh);
					fbo.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
				} catch (Throwable t) {
					// a GPU that can't render into this frame buffer: draw straight to the screen (no scale / post effect)
					Gdx.app.error("Star2D-3D", "frame buffer: " + t);
					fboFailed = true;
					fbo = null;
				}
			}
			if (target != null) target.begin();
			else if (fbo == null) {
				useFbo = false;
				fw = w;
				fh = h;
			} else fbo.begin();
		}
		if (!main && outer >= 0 && boundFramebuffer() != outer) {
			Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, outer);
			Gdx.gl.glViewport(0, 0, w, h);
		}
		UserShader.targetW = fw;
		UserShader.targetH = fh;
		if (main) Gdx.gl.glViewport(0, 0, fw, fh);
		// sky
		Gdx.gl.glClearColor(skyBottom.r, skyBottom.g, skyBottom.b, 1f);
		Gdx.gl.glDepthMask(true); // a depth clear needs depth writes on
		Gdx.gl.glDisable(GL20.GL_DEPTH_TEST); // the gradient sky is a 2D picture behind everything
		Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
		drawSky(cam, fw, fh);
		// worlds of World Builder (Mesh WORLD): ground, water, trees and houses, before the elements of the scene
		try {
			WorldLayer.renderAll(cam, objects);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "worlds: " + t);
		}
		boolean unlitScene = Shaders3D.UNLIT.equals(renderMode);
		// a model the shaders can't draw must not break the whole picture (a batch left open = only the sky, every frame)
		drawSafely(batch, cam, false, unlitScene);
		// unlit elements
		drawSafely(unlitBatch, cam, true, unlitScene);
		// outlines (selection / Outline property)
		outlines.clear();
		for (Object3D o : visible) {
			if (o.selected) { if (o.terrain == null) Outline3D.collect(o.instance, Color.WHITE, Math.min(0.12f, Math.max(0.02f, o.radius * 0.025f)), outlines); }
			else if (o.outline) Outline3D.collect(o.instance, o.outlineColor, o.outlineWidth, outlines);
		}
		if (outlines.size > 0) {
			outlineBatch.begin(cam);
			try {
				for (Renderable r : outlines) outlineBatch.render(r);
				outlineBatch.end();
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "outlines: " + t);
				try {
					outlineBatch.getRenderContext().end();
				} catch (Throwable ignored) {
				}
				SafeBatch.reset(outlineBatch);
			}
			Outline3D.free(outlines);
		}
		// batched copies asked by the game (nothing to do when there are none)
		try {
			Batch3D.renderAll(this, cam);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "batch: " + t);
		}
		// particle effects: after the solid elements, depth tested, without depth writes
		try {
			Particles3D.renderAll(cam, objects, editor);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "particles: " + t);
		}
		// lines, trails and ground marks asked by the game (nothing to do when there are none)
		try {
			Draw3D.renderAll(this, cam, main);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "shapes: " + t);
		}
		if (useFbo) {
			Texture pic;
			if (target != null) {
				target.end();
				pic = target.getColorBufferTexture();
			} else {
				fbo.end();
				fboHdr = fboDepth = false;
				pic = fbo.getColorBufferTexture();
			}
			if (post == null) post = new PostFx3D();
			Gdx.gl.glViewport(0, 0, w, h);
			cameraFrame(cam, fw, fh, ssrHere);
			post.draw(pic, Quality3D.postEffects ? postEffect : "NONE", postParams, w, h);
		} else if (main && editor && PostFx3D.bloomOn() && Quality3D.postEffects) {
			// the editor keeps drawing on the screen (its grid and handles need the depth of the scene): the glow is added on top
			if (post == null) post = new PostFx3D();
			try {
				post.glowOver(w, h);
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "editor bloom: " + t);
			}
			Gdx.gl.glViewport(0, 0, w, h);
		}
		drawing = null;
	}

	private void drawList(ModelBatch b, Camera cam, Array<Object3D> list, boolean unlitPass, boolean unlitScene) {
		b.begin(cam);
		try {
			for (Object3D o : list) {
				boolean unlit = unlitScene || o.def.Unlit;
				if (unlit != unlitPass) continue;
				if (unlitPass) {
					b.render(o.instance);
					continue;
				}
				ModelInstance mi = o.instance;
				if (o.terrain != null) {
					o.terrain.cull(cam, mi, o.transform, o.scale);
					com.badlogic.gdx.graphics.g3d.Environment tenv = !o.def.Receive_Shadows && env.shadowMap != null ? envNoShadow : env;
					b.render(mi, tenv);
					if (o.terrain.foliage != null) o.terrain.foliage.render(b, cam, tenv, o);
					continue;
				}
				if (o.lowInstance != null && o.def.LOD_Distance > 0 && tmp.set(o.position).dst(cam.position) > o.def.LOD_Distance * Quality3D.lodBias) mi = o.lowInstance;
				// the environment is read when the batch flushes: elements without shadows use their own copy
				b.render(mi, !o.def.Receive_Shadows && env.shadowMap != null ? envNoShadow : env);
			}
		} finally {
			try {
				b.end();
			} catch (Throwable t) {
				// flush failed: close the batch by hand so the next frame can begin it again
				try {
					b.getRenderContext().end();
				} catch (Throwable ignored) {
				}
				SafeBatch.reset(b);
				throw t instanceof RuntimeException ? (RuntimeException) t : new RuntimeException(t);
			}
		}
	}

	private final Array<Object3D> one = new Array<Object3D>();

	/** Draws the visible elements; when that fails, finds the element that breaks it and shows it as a plain box instead. */
	private void drawSafely(ModelBatch b, Camera cam, boolean unlitPass, boolean unlitScene) {
		try {
			drawList(b, cam, visible, unlitPass, unlitScene);
			return;
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "draw: " + t);
		}
		for (Object3D o : visible) {
			one.clear();
			one.add(o);
			try {
				drawList(b, cam, one, unlitPass, unlitScene);
			} catch (Throwable t) {
				Gdx.app.error("Star2D-3D", "element " + o.getName() + " can't be drawn, shown as a box: " + t);
				o.markBroken();
			}
		}
		one.clear();
	}

	/** A ModelBatch that can be closed by hand after its flush threw (else every next begin() throws: blank viewport). */
	static final class SafeBatch extends ModelBatch {
		SafeBatch(com.badlogic.gdx.graphics.g3d.utils.ShaderProvider p) {
			super(p);
		}

		void reset() {
			camera = null;
			renderables.clear();
		}

		static void reset(ModelBatch b) {
			if (b instanceof SafeBatch) ((SafeBatch) b).reset();
		}
	}

	private void drawSky(Camera cam, int w, int h) {
		if ("IMAGE".equals(skyMode) && skyImage.length() > 0) {
			if (!skyImage.equals(skyTextureFor)) {
				skyTextureFor = skyImage;
				skyTexture = Assets3D.texture(skyImage, false);
				skyDome = null;
			}
			if (skyTexture != null) {
				if (skyDome == null) {
					skyDome = new ModelInstance(Shapes3D.get(Shapes3D.SPHERE, 1, 0));
					for (com.badlogic.gdx.graphics.g3d.Material m : skyDome.materials) {
						m.clear();
						m.set(TextureAttribute.createDiffuse(skyTexture));
						m.set(IntAttribute.createCullFace(0)); // seen from inside and mirrored on X: draw both sides
						m.set(new DepthTestAttribute(0, false));
					}
				}
				float r = Math.min(cam.far * 0.9f, 400f) * 2f;
				skyDome.transform.setToTranslationAndScaling(cam.position.x, cam.position.y, cam.position.z, -r, r, r);
				ensureBatches(false);
				unlitBatch.begin(cam);
				unlitBatch.render(skyDome);
				unlitBatch.end();
				return;
			}
		}
		if ("COLOR".equals(skyMode)) return;
		// gradient: horizon color at the horizon line of the camera, top color above
		if (shapes == null) shapes = new ShapeRenderer();
		shapes.getProjectionMatrix().setToOrtho2D(0, 0, w, h);
		shapes.begin(ShapeRenderer.ShapeType.Filled);
		float pitch = MathUtils.asin(MathUtils.clamp(cam.direction.y, -1, 1));
		float fov = cam instanceof PerspectiveCamera ? ((PerspectiveCamera) cam).fieldOfView * MathUtils.degreesToRadians : 1f;
		float horizon = 0.5f - pitch / Math.max(0.1f, fov);
		horizon = MathUtils.clamp(horizon, -1f, 2f) * h;
		if (horizon > 0) shapes.rect(0, 0, w, Math.min(h, horizon), skyBottom, skyBottom, skyBottom, skyBottom);
		float top = Math.max(0, horizon);
		if (top < h) {
			Color mid = tmpColor.set(skyBottom).lerp(skyTop, MathUtils.clamp((top - horizon) / h, 0, 1));
			shapes.rect(0, top, w, h - top, mid, mid, skyTop, skyTop);
		}
		shapes.end();
	}

	private final Color tmpColor = new Color();

	/** What the camera effects need to know about this picture: depth, matrices, the sun on screen. */
	private void cameraFrame(Camera cam, int fw, int fh, boolean ssrHere) {
		PostFx3D p = post;
		p.depth = fboDepth ? depthTex : null;
		p.hdrPicture = fboHdr;
		p.ssrInPicture = ssrHere;
		p.proj.set(cam.projection);
		p.invProj.set(cam.projection).inv();
		p.invView.set(cam.view).inv();
		p.prevViewProj.set(lastViewProjSet ? lastViewProj : cam.combined);
		lastViewProj.set(cam.combined);
		lastViewProjSet = true;
		p.near = cam.near;
		p.far = cam.far;
		// toward the sun, in view space and on screen
		Vector3 toSun = tmp2.set(sunDir).scl(-1).nor();
		p.sunView.set(toSun).mul(new com.badlogic.gdx.math.Matrix3().set(cam.view)).nor();
		float s = sunEnabled ? sunIntensity : 0f;
		p.sunColor.set(sunColor.r * s, sunColor.g * s, sunColor.b * s, 1f);
		p.fogColor.set(fogColor);
		p.sunOn = 0f;
		if (sunEnabled && cam.direction.dot(toSun) > 0.05f) {
			Vector3 sp = tmp.set(cam.position).mulAdd(toSun, Math.max(cam.near * 2f, cam.far * 0.9f));
			cam.project(sp, 0, 0, 1, 1);
			if (sp.z < 1f) {
				p.sunU = sp.x;
				p.sunV = sp.y;
				float edge = Math.min(Math.min(sp.x + 0.25f, 1.25f - sp.x), Math.min(sp.y + 0.25f, 1.25f - sp.y));
				p.sunOn = Math.max(0f, Math.min(1f, edge * 4f));
			}
		}
	}

	// ------------------------------------------------------------------ glass

	private FrameBuffer glassFbo;
	private boolean glassFailed;
	private final Array<Object3D> solid = new Array<Object3D>();

	private static int pot(int v, int max) {
		int p = 64;
		while (p < v && p < max) p <<= 1;
		return p;
	}

	final Probes3D probes = new Probes3D(this);

	/** Takes the pictures of the reflection probes again (after lights or big elements changed). */
	public void refreshProbes() {
		probes.refresh();
	}

	/** One side of a reflection probe's picture: the sky and the elements around it. */
	void drawProbeView(Camera cam, Array<Object3D> list, int size) {
		boolean unlitScene = Shaders3D.UNLIT.equals(renderMode);
		Gdx.gl.glClearColor(skyBottom.r, skyBottom.g, skyBottom.b, 1f);
		Gdx.gl.glDepthMask(true);
		Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
		drawSky(cam, size, size);
		solid.clear();
		for (Object3D o : list) if (cam.frustum.sphereInFrustum(o.center(tmp3), o.radius)) solid.add(o);
		try {
			drawList(batch, cam, solid, false, unlitScene);
			drawList(unlitBatch, cam, solid, true, unlitScene);
		} catch (Throwable t) {
			SafeBatch.reset(batch);
			SafeBatch.reset(unlitBatch);
		}
		solid.clear();
	}

	/** Scene setting "Cascaded Shadows": three shadow pictures (near, middle, far) on the PBR render mode. */
	public boolean cascadedShadows;
	private net.mgsx.gltf.scene3d.scene.CascadeShadowMap csm;
	private final PerspectiveCamera csmCam = new PerspectiveCamera();
	private final Vector3 tmp4 = new Vector3();

	/** Draws the elements that cast shadows into one shadow picture. */
	private void renderShadowCasters(DirectionalShadowLight light, Vector3 center, float dist) {
		light.begin();
		shadowBatch.begin(light.getCamera());
		try {
			for (int i = 0; i < objects.size; i++) {
				Object3D o = objects.get(i);
				if (o.terrain != null && o.terrain.foliage != null && o.isVisible() && o.instance != null)
					o.terrain.foliage.renderShadows(shadowBatch, light.getCamera(), center, dist, o);
				if (!o.isVisible() || o.instance == null || !o.def.Cast_Shadows || o.water != null || o.def.Opacity <= 0.5f) continue;
				if (!editor && Gdx.graphics.getFrameId() - o.batchedFrame <= 2) continue;
				if (o.position.dst(center) - o.radius > dist) continue;
				if (o.terrain != null) o.terrain.cull(light.getCamera(), o.instance, o.transform, o.scale);
				shadowBatch.render(o.instance);
			}
			shadowBatch.end();
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "shadows: " + t);
			try {
				shadowBatch.getRenderContext().end();
			} catch (Throwable ignored) {
			}
			SafeBatch.reset(shadowBatch);
		}
		light.end();
	}

	private final java.nio.IntBuffer fbBinding = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16);

	private int boundFramebuffer() {
		fbBinding.clear();
		Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, fbBinding);
		return fbBinding.get(0);
	}

	private final Vector3 tmp3 = new Vector3();
	private final Vector3 contactTmp = new Vector3();
	private final float[] contactDist = new float[8];

	/** The soft dark ground under the nearest visible objects that cast shadows (cars, characters, props; not floors or big buildings). */
	private void findContacts(Camera cam) {
		int n = 0;
		if (Shaders3D.contactShadows)
			for (int i = 0; i < visible.size; i++) {
				Object3D o = visible.get(i);
				if (!o.def.Cast_Shadows || o.water != null || o.terrain != null || o.def.Opacity <= 0.5f) continue;
				com.badlogic.gdx.math.collision.BoundingBox b = o.localBounds();
				float sx = Math.abs(o.scale.x), sy = Math.abs(o.scale.y), sz = Math.abs(o.scale.z);
				float hh = b.getHeight() * sy * 0.5f, r = Math.max(b.getWidth() * sx, b.getDepth() * sz) * 0.62f;
				if (hh < 0.04f || r > 8f || r < 0.05f) continue;
				o.center(contactTmp);
				float d = contactTmp.dst2(cam.position);
				int slot = n;
				if (n == 8) {
					slot = -1;
					for (int k = 0; k < 8; k++) if (contactDist[k] > d && (slot < 0 || contactDist[k] > contactDist[slot])) slot = k;
					if (slot < 0) continue;
				} else n++;
				contactDist[slot] = d;
				float[] c = Shaders3D.contacts;
				c[slot * 4] = contactTmp.x;
				c[slot * 4 + 1] = contactTmp.z;
				c[slot * 4 + 2] = r;
				c[slot * 4 + 3] = contactTmp.y - hh;
			}
		Shaders3D.contactCount = n;
	}

	/** Draws the sky and the solid elements into a small picture (power of two: blurred levels for frosted glass). */
	private void drawGlassSource(Camera cam, int w, int h) {
		if (glassFailed) return;
		int tw = pot(w / 2, 1024), th = pot(h / 2, 512);
		try {
			if (glassFbo == null || com.badlogic.gdx.graphics.glutils.SafeFrameBuffers.isBroken(glassFbo) || glassFbo.getWidth() != tw || glassFbo.getHeight() != th) {
				if (glassFbo != null) glassFbo.dispose();
				glassFbo = new FrameBuffer(Pixmap.Format.RGBA8888, tw, th, true);
			}
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "glass buffer: " + t);
			glassFailed = true;
			glassFbo = null;
			return;
		}
		solid.clear();
		for (Object3D o : visible) if (!Surface3D.hasTransmission(o.instance)) solid.add(o);
		boolean unlitScene = Shaders3D.UNLIT.equals(renderMode);
		glassFbo.begin();
		try {
			Gdx.gl.glClearColor(skyBottom.r, skyBottom.g, skyBottom.b, 1f);
			Gdx.gl.glDepthMask(true);
			Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
			drawSky(cam, tw, th);
			try {
				drawList(batch, cam, solid, false, unlitScene);
				drawList(unlitBatch, cam, solid, true, unlitScene);
			} catch (Throwable t) {
				SafeBatch.reset(batch);
				SafeBatch.reset(unlitBatch);
			}
		} finally {
			glassFbo.end();
		}
		Texture t = glassFbo.getColorBufferTexture();
		t.bind();
		Gdx.gl.glGenerateMipmap(GL20.GL_TEXTURE_2D);
		t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		env.set(new PBRTextureAttribute(PBRTextureAttribute.TransmissionSourceTexture, t));
		envNoShadow.set(new PBRTextureAttribute(PBRTextureAttribute.TransmissionSourceTexture, t));
		solid.clear();
	}

	// ------------------------------------------------------------------ picking

	private final Ray ray = new Ray();
	private final BoundingBox wb = new BoundingBox();
	public final Vector3 pickPoint = new Vector3();

	/** Element under a screen point (pixels, y down), null = none. */
	public Object3D pick(float screenX, float screenY) {
		return pick(camera, screenX, screenY, 0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), null);
	}

	public Object3D pick(Camera cam, float sx, float sy, float vx, float vy, float vw, float vh, Object3D ignore) {
		Ray r = cam.getPickRay(sx, sy, vx, vy, vw, vh);
		return pickRay(r, ignore);
	}

	public Object3D pickRay(Ray r, Object3D ignore) {
		ray.set(r);
		Object3D best = null;
		float bestD = Float.MAX_VALUE;
		for (Object3D o : objects) {
			if (!o.isVisible() || o == ignore || o.instance == null && !editor) continue;
			wb.set(o.localBounds()).mul(o.transform);
			// a terrain is hit where its surface is (its bounds are huge and often contain the camera: they would win every pick)
			if (o.terrain() != null) {
				if (!Intersector.intersectRayBounds(ray, wb, tmp) || !o.terrain().intersect(o, ray, tmp)) continue;
				float d = tmp.dst2(ray.origin);
				if (d < bestD) {
					bestD = d;
					best = o;
					pickPoint.set(tmp);
				}
				continue;
			}
			if (Intersector.intersectRayBounds(ray, wb, tmp)) {
				// the camera inside the bounds (a room, a big element): the entry point is the camera itself, use the middle instead
				if (wb.contains(ray.origin)) wb.getCenter(tmp);
				float d = tmp.dst2(ray.origin);
				// inside a big element (terrain, room): prefer smaller ones in front
				if (d < bestD) {
					bestD = d;
					best = o;
					pickPoint.set(tmp);
				}
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ contacts

	private final PairSet touchingPairs = new PairSet();

	void contactBegin(Object3D a, Object3D b) {
		touchingPairs.add(a.getName(), b.getName());
		if (stage != null) stage.contact3D(a, b, true);
	}

	void contactEnd(Object3D a, Object3D b) {
		touchingPairs.remove(a.getName(), b.getName());
		if (stage != null) stage.contact3D(a, b, false);
	}

	public boolean touching(PlayerItem a, PlayerItem b) {
		return a != null && b != null && touchingPairs.has(a.getName(), b.getName());
	}

	static class PairSet {
		final ObjectSet<String> set = new ObjectSet<String>();

		void add(String a, String b) {
			set.add(a + "\u0001" + b);
			set.add(b + "\u0001" + a);
		}

		void remove(String a, String b) {
			set.remove(a + "\u0001" + b);
			set.remove(b + "\u0001" + a);
		}

		boolean has(String a, String b) {
			return set.contains(a + "\u0001" + b);
		}

		void removeIf(String name) {
			Array<String> rm = new Array<String>();
			for (String s : set) if (s.startsWith(name + "\u0001") || s.endsWith("\u0001" + name)) rm.add(s);
			for (String s : rm) set.remove(s);
		}
	}

	// ------------------------------------------------------------------ input

	private InputProcessor input;
	private final Object3D[] pressed = new Object3D[10];
	private final float[] downX = new float[10], downY = new float[10], lastX = new float[10], lastY = new float[10];
	/** dragCam: this pointer turns the camera (it went down on the 3D view, not on a joystick / 2D control). */
	private final boolean[] dragCam = new boolean[10];
	private float pinchStart = -1;

	/** The two camera pointers of a pinch (zoom of an orbit / third person camera), or -1. */
	private int[] pinchPair() {
		int a = -1, b = -1;
		for (int i = 0; i < dragCam.length; i++) {
			if (!dragCam[i] || !Gdx.input.isTouched(i)) continue;
			if (a < 0) a = i;
			else if (b < 0) b = i;
		}
		return b < 0 ? null : new int[] {a, b};
	}

	/** Touches on the 3D elements (events onTouchStart / onTouchEnd / onClick) and the camera's touch look. */
	public InputProcessor input() {
		if (input != null) return input;
		input = new InputAdapter() {
			@Override
			public boolean touchDown(int x, int y, int pointer, int button) {
				if (pointer >= pressed.length) return false;
				downX[pointer] = lastX[pointer] = x;
				downY[pointer] = lastY[pointer] = y;
				Object3D o = pick(x, y);
				pressed[pointer] = o;
				dragCam[pointer] = true;
				if (o != null) {
					touchStart(o, x, y, pointer);
					dragCam[pointer] = activeCamera != null && activeCamera.touchLook;
				}
				lastTouchX = x;
				lastTouchY = y;
				touchingScreen = true;
				return o != null || (activeCamera != null && activeCamera.touchLook);
			}

			@Override
			public boolean touchDragged(int x, int y, int pointer) {
				if (pointer >= pressed.length) return false;
				float dx = x - lastX[pointer], dy = y - lastY[pointer];
				lastX[pointer] = x;
				lastY[pointer] = y;
				lastTouchX = x;
				lastTouchY = y;
				if (activeCamera != null && dragCam[pointer]) {
					// multi-touch: a finger on the joystick / 2D buttons never reaches here (dragCam false), so a second finger
					// dragging on the view turns the camera while the first one walks. Pinch only with two fingers on the view.
					String fm = activeCamera.followMode;
					int[] pair = "ORBIT".equals(fm) || "THIRD_PERSON".equals(fm) ? pinchPair() : null;
					if (pair != null) {
						if (pointer == pair[0] || pointer == pair[1]) {
							float d = Vector3.dst(Gdx.input.getX(pair[0]), Gdx.input.getY(pair[0]), 0, Gdx.input.getX(pair[1]), Gdx.input.getY(pair[1]), 0);
							if (pinchStart > 0) activeCamera.pinch(pinchStart / Math.max(1f, d));
							pinchStart = d;
						}
					} else {
						pinchStart = -1;
						activeCamera.drag(dx, dy);
					}
					return activeCamera.touchLook;
				}
				return false;
			}

			@Override
			public boolean touchUp(int x, int y, int pointer, int button) {
				if (pointer >= pressed.length) return false;
				Object3D o = pressed[pointer];
				pressed[pointer] = null;
				dragCam[pointer] = false;
				pinchStart = -1;
				touchingScreen = Gdx.input.isTouched();
				if (o != null) {
					touchEnd(o, x, y, pointer);
					if (Math.abs(x - downX[pointer]) < 20 && Math.abs(y - downY[pointer]) < 20 && pick(x, y) == o) click(o);
					return true;
				}
				return false;
			}
		};
		return input;
	}

	public float lastTouchX, lastTouchY;
	public boolean touchingScreen;

	private InputEvent event(float x, float y, int pointer, InputEvent.Type type) {
		InputEvent e = new InputEvent();
		e.setType(type);
		e.setStageX(x);
		e.setStageY(Gdx.graphics.getHeight() - y);
		e.setPointer(pointer);
		if (stage != null && stage.getGameStage() != null) e.setStage(stage.getGameStage());
		return e;
	}

	public void touchStart(Object3D o, float x, float y, int pointer) {
		InputEvent e = event(x, y, pointer, InputEvent.Type.touchDown);
		try {
			if (o.getScript() != null) o.getScript().touchStart(e);
			else if (o.elementEvent != null) o.elementEvent.onTouchStart(o, e);
		} catch (Throwable t) { if (stage != null) stage.reportGameError(t); }
	}

	public void touchEnd(Object3D o, float x, float y, int pointer) {
		InputEvent e = event(x, y, pointer, InputEvent.Type.touchUp);
		try {
			if (o.getScript() != null) o.getScript().touchEnd(e);
			else if (o.elementEvent != null) o.elementEvent.onTouchEnd(o, e);
		} catch (Throwable t) { if (stage != null) stage.reportGameError(t); }
	}

	public void click(Object3D o) {
		try {
			if (o.getScript() != null) o.getScript().click();
			else if (o.elementEvent != null) o.elementEvent.onClick(o);
		} catch (Throwable t) {
			// the click comes from the input thread: an error in the game's code is shown at the next frame, not a closed app
			if (stage != null) stage.reportGameError(t);
		}
	}

	// ------------------------------------------------------------------ helpers for blocks

	/** Screen position (pixels, y up like the UI) of a 3D point; z < 0 = behind the camera. */
	public Vector3 toScreen(float x, float y, float z) {
		Vector3 v = new Vector3(x, y, z);
		camera.project(v);
		return v;
	}

	private static void disposeCubemap(com.badlogic.gdx.graphics.g3d.Attribute a) {
		try {
			if (a instanceof com.badlogic.gdx.graphics.g3d.attributes.CubemapAttribute) {
				com.badlogic.gdx.graphics.GLTexture t = ((com.badlogic.gdx.graphics.g3d.attributes.CubemapAttribute) a).textureDescription.texture;
				if (t != null) t.dispose();
			}
		} catch (Throwable ignored) {
		}
	}

	public void dispose() {
		if (csm != null) csm.dispose();
		probes.dispose();
		Draw3D.dispose(this);
		Canvas3D.disposeAll();
		Batch3D.dispose(this);
		Reflect3D.dispose(this);
		if (!editor) {
			Tween3D.clear();
			Sounds3D.stopAll(); // engine loops, ambient hums, footsteps, B3 sounds: nothing plays after the scene is closed
		}
		if (current == this) current = null;
		if (physics != null) physics.dispose();
		physics = null;
		for (int i = 0; i < objects.size; i++) objects.get(i).disposeOwned();
		if (batch != null) batch.dispose();
		if (unlitBatch != null) unlitBatch.dispose();
		if (shadowBatch != null) shadowBatch.dispose();
		if (outlineBatch != null) outlineBatch.dispose();
		if (shadowLight != null) shadowLight.dispose();
		if (shapes != null) shapes.dispose();
		if (fbo != null) fbo.dispose();
		if (glassFbo != null) glassFbo.dispose();
		glassFbo = null;
		if (target != null) target.dispose();
		target = null;
		if (post != null) post.dispose();
		if (brdfLut != null) brdfLut.dispose();
		if (skyIbl != null) skyIbl.dispose();
		skyIbl = null;
		disposeCubemap(iblDiffuse);
		disposeCubemap(iblSpecular);
		iblDiffuse = iblSpecular = null;
		brdfLut = null;
		batch = unlitBatch = shadowBatch = outlineBatch = null;
	}
}
