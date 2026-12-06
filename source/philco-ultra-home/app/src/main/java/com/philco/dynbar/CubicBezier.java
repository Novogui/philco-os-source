package com.philco.dynbar;

import android.view.animation.Interpolator;

/**
 * cubic-bezier(x1,y1,x2,y2) do CSS. Substitui o PathInterpolator, que so existe a partir da API 21
 * (o PORT_MAP.md citava PathInterpolator, mas ele NAO existe no KitKat / API 19).
 */
public final class CubicBezier implements Interpolator {
    /** --ease do prototipo: cubic-bezier(.32,.72,0,1) */
    public static final CubicBezier EASE = new CubicBezier(0.32f, 0.72f, 0f, 1f);
    /** "ease-out" do CSS: cubic-bezier(0,0,.58,1) */
    public static final CubicBezier EASE_OUT = new CubicBezier(0f, 0f, 0.58f, 1f);
    public static final Interpolator LINEAR = new Interpolator() {
        @Override public float getInterpolation(float t) { return t; }
    };

    private final float ax, bx, cx, ay, by, cy;

    public CubicBezier(float x1, float y1, float x2, float y2) {
        cx = 3f * x1;
        bx = 3f * (x2 - x1) - cx;
        ax = 1f - cx - bx;
        cy = 3f * y1;
        by = 3f * (y2 - y1) - cy;
        ay = 1f - cy - by;
    }

    private float sampleX(float t) { return ((ax * t + bx) * t + cx) * t; }
    private float sampleY(float t) { return ((ay * t + by) * t + cy) * t; }
    private float slopeX(float t) { return (3f * ax * t + 2f * bx) * t + cx; }

    @Override
    public float getInterpolation(float x) {
        if (x <= 0f) return 0f;
        if (x >= 1f) return 1f;
        float t = x;
        for (int i = 0; i < 8; i++) {           // Newton-Raphson
            float err = sampleX(t) - x;
            if (Math.abs(err) < 1e-5f) return sampleY(t);
            float d = slopeX(t);
            if (Math.abs(d) < 1e-6f) break;
            t -= err / d;
        }
        float lo = 0f, hi = 1f;                  // bisseccao (fallback)
        t = x;
        for (int i = 0; i < 24; i++) {
            float xe = sampleX(t);
            if (Math.abs(xe - x) < 1e-5f) break;
            if (x > xe) lo = t; else hi = t;
            t = (hi - lo) * 0.5f + lo;
        }
        return sampleY(t);
    }
}
