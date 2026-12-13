package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Cubemap;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.glutils.FrameBufferCubemap;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.ObjectMap;

import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute;

/**
 * Reflection probes: an element with the PROBE shape takes a 360 picture of the scene around it (a cube picture) and the
 * elements within its Probe Radius reflect that picture instead of the sky, so a shiny floor or car inside a room shows the
 * room and not the open sky. Taken once (and again when the probe moves, or by refresh()).
 */
final class Probes3D implements Disposable {
	static final int SIZE = 128, DIFFUSE = 16;

	static final class Probe {
		Object3D owner;
		final Vector3 at = new Vector3();
		boolean dirty = true;
		float lastCapture = -10f;
		/** Two pictures in turn: the elements read one while the other is drawn (a picture cannot be read and drawn at once). */
		FrameBufferCubemap[] spec = new FrameBufferCubemap[2], diff = new FrameBufferCubemap[2];
		int current = -1;
		PBRCubemapAttribute specAttr, diffAttr;
	}

	final World3D world;
	final Array<Probe> probes = new Array<Probe>();
	private final ObjectMap<Object3D, Probe> assigned = new ObjectMap<Object3D, Probe>();
	private final PerspectiveCamera pc = new PerspectiveCamera(90f, 1, 1);
	private final Array<Object3D> list = new Array<Object3D>();
	private final Vector3 tmp = new Vector3();
	private boolean failed;

	Probes3D(World3D world) {
		this.world = world;
	}

	static boolean isProbe(Object3D o) {
		return o != null && o.def != null && "PROBE".equals(o.def.Mesh);
	}

	/** Takes every probe's picture again (after the scene changed: lights on, doors open). */
	void refresh() {
		for (Probe p : probes) p.dirty = true;
	}

	void refresh(Object3D owner) {
		for (Probe p : probes) if (p.owner == owner) p.dirty = true;
	}

	/** Before the main picture: finds the probes, takes at most one dirty picture, and gives each visible element its probe. */
	void update(Array<Object3D> objects, Array<Object3D> visible) {
		if (failed) return;
		// the probes of the scene
		for (int i = probes.size - 1; i >= 0; i--) {
			Probe p = probes.get(i);
			if (!objects.contains(p.owner, true) || !isProbe(p.owner)) {
				release(p);
				probes.removeIndex(i);
			}
		}
		for (int i = 0; i < objects.size; i++) {
			Object3D o = objects.get(i);
			if (!isProbe(o)) continue;
			Probe p = find(o);
			if (p == null) {
				p = new Probe();
				p.owner = o;
				p.at.set(o.position);
				probes.add(p);
			} else if (p.at.dst2(o.position) > 0.0004f) {
				p.at.set(o.position);
				p.dirty = true;
			}
		}
		if (probes.size == 0) {
			if (assigned.size > 0) clearAll();
			return;
		}
		// one picture per frame at most (the editor waits half a second while a probe is being dragged)
		for (Probe p : probes) {
			if (!p.dirty) continue;
			if (world.editor && World3D.time - p.lastCapture < 0.5f && p.current >= 0) continue;
			capture(p, objects);
			break;
		}
		// each visible element reflects the nearest probe whose radius holds it
		for (int i = 0; i < visible.size; i++) {
			Object3D o = visible.get(i);
			if (o.instance == null || isProbe(o)) continue;
			o.center(tmp);
			Probe best = null;
			float bestD = Float.MAX_VALUE;
			for (Probe p : probes) {
				if (p.current < 0 || !p.owner.isVisible()) continue;
				float r = Math.max(0.1f, p.owner.def.Probe_Radius);
				float d = tmp.dst2(p.at);
				if (d <= r * r && d < bestD) {
					bestD = d;
					best = p;
				}
			}
			Probe had = assigned.get(o);
			if (best == had && (best == null || specOf(o) == best.specAttr)) continue;
			if (best == null) {
				for (Material m : o.instance.materials) {
					m.remove(PBRCubemapAttribute.SpecularEnv);
					m.remove(PBRCubemapAttribute.DiffuseEnv);
				}
				assigned.remove(o);
			} else {
				for (Material m : o.instance.materials) {
					m.set(best.specAttr);
					m.set(best.diffAttr);
				}
				assigned.put(o, best);
			}
		}
	}

	private static PBRCubemapAttribute specOf(Object3D o) {
		if (o.instance.materials.size == 0) return null;
		return (PBRCubemapAttribute) o.instance.materials.first().get(PBRCubemapAttribute.SpecularEnv);
	}

	private Probe find(Object3D o) {
		for (Probe p : probes) if (p.owner == o) return p;
		return null;
	}

	private void capture(Probe p, Array<Object3D> objects) {
		int next = p.current < 0 ? 0 : 1 - p.current;
		try {
			if (p.spec[next] == null) p.spec[next] = new FrameBufferCubemap(Pixmap.Format.RGBA8888, SIZE, SIZE, true);
			if (p.diff[next] == null) p.diff[next] = new FrameBufferCubemap(Pixmap.Format.RGBA8888, DIFFUSE, DIFFUSE, true);
		} catch (Throwable t) {
			Gdx.app.error("Star2D-3D", "reflection probe: " + t);
			failed = true;
			return;
		}
		list.clear();
		float far = Math.max(20f, Quality3D.viewDistance);
		for (int i = 0; i < objects.size; i++) {
			Object3D o = objects.get(i);
			if (o.instance == null || !o.isVisible() || o.water != null) continue;
			if (o.position.dst(p.at) - o.radius > far) continue;
			list.add(o);
		}
		pc.near = 0.05f;
		pc.far = far;
		pc.fieldOfView = 90f;
		pc.viewportWidth = 1;
		pc.viewportHeight = 1;
		currentAt.set(p.at);
		render(p.spec[next], SIZE);
		render(p.diff[next], DIFFUSE);
		Cubemap s = p.spec[next].getColorBufferTexture();
		s.bind();
		Gdx.gl.glGenerateMipmap(GL20.GL_TEXTURE_CUBE_MAP);
		s.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
		Cubemap d = p.diff[next].getColorBufferTexture();
		d.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
		p.current = next;
		p.specAttr = (PBRCubemapAttribute) PBRCubemapAttribute.createSpecularEnv(s);
		p.diffAttr = (PBRCubemapAttribute) PBRCubemapAttribute.createDiffuseEnv(d);
		p.dirty = false;
		p.lastCapture = World3D.time;
		list.clear();
	}

	private void render(FrameBufferCubemap fbo, int size) {
		fbo.begin();
		try {
			while (fbo.nextSide()) {
				fbo.getSide().getUp(pc.up);
				fbo.getSide().getDirection(pc.direction);
				pc.position.set(currentAt);
				pc.update();
				world.drawProbeView(pc, list, size);
			}
		} finally {
			fbo.end();
		}
	}

	private final Vector3 currentAt = new Vector3();

	private void clearAll() {
		for (ObjectMap.Entry<Object3D, Probe> e : assigned) {
			if (e.key.instance == null) continue;
			for (Material m : e.key.instance.materials) {
				m.remove(PBRCubemapAttribute.SpecularEnv);
				m.remove(PBRCubemapAttribute.DiffuseEnv);
			}
		}
		assigned.clear();
	}

	private void release(Probe p) {
		for (ObjectMap.Entries<Object3D, Probe> it = assigned.iterator(); it.hasNext(); ) {
			ObjectMap.Entry<Object3D, Probe> e = it.next();
			if (e.value != p) continue;
			if (e.key.instance != null)
				for (Material m : e.key.instance.materials) {
					m.remove(PBRCubemapAttribute.SpecularEnv);
					m.remove(PBRCubemapAttribute.DiffuseEnv);
				}
			it.remove();
		}
		for (int i = 0; i < 2; i++) {
			if (p.spec[i] != null) p.spec[i].dispose();
			if (p.diff[i] != null) p.diff[i].dispose();
		}
	}

	@Override
	public void dispose() {
		clearAll();
		for (Probe p : probes) release(p);
		probes.clear();
	}
}
