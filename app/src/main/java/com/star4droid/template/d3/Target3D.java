package com.star4droid.template.d3;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.GLOnlyTextureData;
import com.badlogic.gdx.utils.Disposable;

/**
 * A picture to draw into, made with plain GL calls so it also works on OpenGL ES 2 (where libGDX's frame buffer builder
 * refuses depth textures and HDR colors): an HDR color (half floats) when the GPU can draw into one, and the depth as a
 * texture when the camera effects need it. Falls back step by step to what the GPU has.
 */
public final class Target3D implements Disposable {
	public final int width, height;
	private int handle, depthBuffer;
	private Texture color, depth;
	public boolean hdr, requestedHdr;

	private Target3D(int w, int h) {
		width = w;
		height = h;
	}

	private static Boolean halfOk, depthOk;

	private static boolean ext(String e) {
		try {
			return Gdx.graphics.supportsExtension(e);
		} catch (Throwable t) {
			return false;
		}
	}

	private static boolean desktop() {
		return Gdx.app != null && Gdx.app.getType() == com.badlogic.gdx.Application.ApplicationType.Desktop;
	}

	/** Color formats to try: {internal, format, type}. */
	private static int[][] colors(boolean wantHdr) {
		boolean es3 = Gdx.gl30 != null;
		if (wantHdr && halfOk != Boolean.FALSE) {
			if (es3) return new int[][]{{0x881A, GL20.GL_RGBA, 0x140B}, {GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE}};
			if (desktop()) return new int[][]{{0x881A, GL20.GL_RGBA, GL20.GL_FLOAT}, {GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE}};
			if (ext("GL_OES_texture_half_float") && (ext("GL_EXT_color_buffer_half_float") || ext("GL_EXT_color_buffer_float")))
				return new int[][]{{GL20.GL_RGBA, GL20.GL_RGBA, 0x8D61}, {GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE}};
		}
		return new int[][]{{GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE}};
	}

	/** Depth texture formats to try: {internal, format, type}; empty when there is none. */
	private static int[][] depths() {
		if (depthOk == Boolean.FALSE) return new int[0][];
		if (Gdx.gl30 != null) return new int[][]{{0x81A6, GL20.GL_DEPTH_COMPONENT, GL20.GL_UNSIGNED_INT}};
		if (desktop()) return new int[][]{{GL20.GL_DEPTH_COMPONENT, GL20.GL_DEPTH_COMPONENT, GL20.GL_UNSIGNED_INT}};
		if (ext("GL_OES_depth_texture") || ext("GL_ANGLE_depth_texture") || ext("GL_WEBGL_depth_texture"))
			return new int[][]{{GL20.GL_DEPTH_COMPONENT, GL20.GL_DEPTH_COMPONENT, GL20.GL_UNSIGNED_INT},
					{GL20.GL_DEPTH_COMPONENT, GL20.GL_DEPTH_COMPONENT, GL20.GL_UNSIGNED_SHORT}};
		return new int[0][];
	}

	/**
	 * Makes a picture of w x h. wantHdr: light brighter than white kept; withDepth: a depth buffer (as a texture when
	 * wantDepthTexture and the GPU has one). Never null: the last fallback is a plain 8-bit color.
	 */
	public static Target3D create(int w, int h, boolean wantHdr, boolean withDepth, boolean wantDepthTexture) {
		int[][] cs = colors(wantHdr);
		int[][] ds = withDepth && wantDepthTexture ? depths() : new int[0][];
		for (int[] c : cs) {
			for (int di = 0; di <= ds.length; di++) {
				int[] d = di < ds.length ? ds[di] : null;
				Target3D t = tryMake(w, h, c, d, withDepth);
				if (t != null) {
					t.requestedHdr = wantHdr;
					if (wantHdr && c[2] != GL20.GL_UNSIGNED_BYTE) halfOk = true;
					if (d != null) depthOk = true;
					return t;
				}
				if (d != null && di == ds.length - 1) depthOk = depthOk == null ? Boolean.FALSE : depthOk;
			}
			if (wantHdr && c[2] != GL20.GL_UNSIGNED_BYTE && halfOk == null) halfOk = false;
		}
		Target3D t = tryMake(w, h, new int[]{GL20.GL_RGBA, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE}, null, withDepth);
		if (t == null) throw new IllegalStateException("no frame buffer " + w + "x" + h);
		t.requestedHdr = wantHdr;
		return t;
	}

	private static Target3D tryMake(int w, int h, int[] c, int[] d, boolean withDepth) {
		Target3D t = new Target3D(w, h);
		GL20 gl = Gdx.gl;
		try {
			gl.glGetError();
			t.color = new Texture(new GLOnlyTextureData(w, h, 0, c[0], c[1], c[2]));
			boolean floatColor = c[2] != GL20.GL_UNSIGNED_BYTE;
			boolean linear = !floatColor || Gdx.gl30 != null || desktop() || ext("GL_OES_texture_half_float_linear");
			t.color.setFilter(linear ? Texture.TextureFilter.Linear : Texture.TextureFilter.Nearest, linear ? Texture.TextureFilter.Linear : Texture.TextureFilter.Nearest);
			t.color.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
			if (gl.glGetError() != GL20.GL_NO_ERROR) throw new IllegalStateException("color");
			t.handle = gl.glGenFramebuffer();
			gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, t.handle);
			gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_COLOR_ATTACHMENT0, GL20.GL_TEXTURE_2D, t.color.getTextureObjectHandle(), 0);
			if (d != null) {
				t.depth = new Texture(new GLOnlyTextureData(w, h, 0, d[0], d[1], d[2]));
				t.depth.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
				t.depth.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
				gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, t.handle);
				gl.glFramebufferTexture2D(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_TEXTURE_2D, t.depth.getTextureObjectHandle(), 0);
			} else if (withDepth) {
				t.depthBuffer = gl.glGenRenderbuffer();
				gl.glBindRenderbuffer(GL20.GL_RENDERBUFFER, t.depthBuffer);
				int fmt = Gdx.gl30 != null || desktop() || ext("GL_OES_depth24") ? 0x81A6 : GL20.GL_DEPTH_COMPONENT16;
				gl.glRenderbufferStorage(GL20.GL_RENDERBUFFER, fmt, w, h);
				gl.glFramebufferRenderbuffer(GL20.GL_FRAMEBUFFER, GL20.GL_DEPTH_ATTACHMENT, GL20.GL_RENDERBUFFER, t.depthBuffer);
			}
			int status = gl.glCheckFramebufferStatus(GL20.GL_FRAMEBUFFER);
			FrameBuffer.unbind();
			if (status != GL20.GL_FRAMEBUFFER_COMPLETE || gl.glGetError() != GL20.GL_NO_ERROR) {
				t.dispose();
				return null;
			}
			t.hdr = c[2] != GL20.GL_UNSIGNED_BYTE;
			return t;
		} catch (Throwable e) {
			try {
				FrameBuffer.unbind();
			} catch (Throwable ignored) {
			}
			t.dispose();
			gl.glGetError();
			return null;
		}
	}

	public void begin() {
		Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, handle);
		Gdx.gl.glViewport(0, 0, width, height);
	}

	public void end() {
		FrameBuffer.unbind();
		Gdx.gl.glViewport(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
	}

	public Texture getColorBufferTexture() {
		return color;
	}

	/** The depth texture, or null when the depth is a plain buffer. */
	public Texture getDepthTexture() {
		return depth;
	}

	public int getWidth() {
		return width;
	}

	public int getHeight() {
		return height;
	}

	@Override
	public void dispose() {
		if (handle != 0) {
			Gdx.gl.glDeleteFramebuffer(handle);
			handle = 0;
		}
		if (depthBuffer != 0) {
			Gdx.gl.glDeleteRenderbuffer(depthBuffer);
			depthBuffer = 0;
		}
		if (color != null) color.dispose();
		if (depth != null) depth.dispose();
		color = depth = null;
	}
}
