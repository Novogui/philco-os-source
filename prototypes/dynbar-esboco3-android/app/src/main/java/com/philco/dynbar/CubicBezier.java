package com.philco.dynbar;

import android.view.animation.Interpolator;

/**
 * cubic-bezier(x1,y1,x2,y2) — o que o PORT_MAP chama de PathInterpolator, que só existe na
 * API 21+. Mesma matemática validada no projeto (ui/CubicBezier): Newton-Raphson 8 iterações
 * com bisseção (40) como rede de segurança.
 */
public final class CubicBezier implements Interpolator {
    public static final CubicBezier LINEAR = new CubicBezier(0f, 0f, 1f, 1f);
    public static final CubicBezier EASE = new CubicBezier(0.32f, 0.72f, 0f, 1f);   // --ease do porte
    public static final CubicBezier EASE_OUT = new CubicBezier(0f, 0f, 0.58f, 1f);  // ease-out do CSS

    private final float x1, y1, x2, y2;

    public CubicBezier(float x1, float y1, float x2, float y2) {
        this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
    }

    @Override public float getInterpolation(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        float x = t;
        for (int i = 0; i < 8; i++) {                 // Newton-Raphson em x(t) = t
            float dx = bezierX(x) - t;
            if (Math.abs(dx) < 1e-6f) return bezierY(x);
            float d = derivativeX(x);
            if (Math.abs(d) < 1e-6f) break;
            x -= dx / d;
        }
        float lo = 0f, hi = 1f;                       // bisseção
        x = t;
        for (int i = 0; i < 40; i++) {
            float bx = bezierX(x);
            if (Math.abs(bx - t) < 1e-6f) break;
            if (bx < t) lo = x; else hi = x;
            x = (lo + hi) * 0.5f;
        }
        return bezierY(x);
    }

    private float bezierX(float t) { return b(t, x1, x2); }
    private float bezierY(float t) { return b(t, y1, y2); }

    private static float b(float t, float a, float c) {
        float u = 1f - t;
        return 3f * u * u * t * a + 3f * u * t * t * c + t * t * t;
    }

    private float derivativeX(float t) {
        float u = 1f - t;
        return 3f * u * u * x1 + 6f * u * t * (x2 - x1) + 3f * t * t * (1f - x2);
    }
}
