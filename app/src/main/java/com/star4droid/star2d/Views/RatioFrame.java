package com.star4droid.star2d.Views;

import android.content.Context;
import android.graphics.Outline;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

/** A frame whose height follows its width (height = width / aspect), with rounded corners that clip the content. */
public class RatioFrame extends FrameLayout {
	private final float aspect;
	private float radius;

	public RatioFrame(Context c, float aspect, float radiusPx) {
		super(c);
		this.aspect = aspect;
		this.radius = radiusPx;
		setOutlineProvider(new ViewOutlineProvider() {
			@Override
			public void getOutline(View v, Outline o) {
				o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), radius);
			}
		});
		setClipToOutline(radius > 0);
	}

	public void setRadius(float r) {
		radius = r;
		setClipToOutline(r > 0);
		invalidateOutline();
	}

	@Override
	protected void onMeasure(int widthSpec, int heightSpec) {
		int w = MeasureSpec.getSize(widthSpec);
		int h = Math.round(w / aspect);
		super.onMeasure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
	}
}
