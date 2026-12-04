package com.philco.ultra777.home.ui;

import android.view.animation.Interpolator;

/**
 * Curva de easing cubic-bezier(x1, y1, x2, y2), equivalente ao
 * <code>cubic-bezier(.32, .72, 0, 1)</code> do porte de design (Vision Pro style).
 *
 * <p><b>Por que nao PathInterpolator:</b> `PathInterpolator` so existe na API 21.
 * A TV roda KitKat (minSdk = targetSdk = 19), entao a curva e resolvida aqui em
 * Java puro: Newton-Raphson (8 iteracoes, tol 1e-7) com bissecao de fallback
 * (40 iteracoes). Custo: ~8 multiplicacoes por frame de animacao, zero alocacao.
 * A instancia APPLE eh statica e imutavel — pode ser compartilhada.
 */
public final class CubicBezier implements Interpolator {

    /** cubic-bezier(.32, .72, 0, 1) — a curva do design. */
    public static final CubicBezier APPLE = new CubicBezier(0.32, 0.72, 0, 1);

    private final double x1;
    private final double y1;
    private final double x2;
    private final double y2;

    /**
     * @param x1 abcissa do primeiro ponto de controle, em [0,1]
     * @param y1 ordenada do primeiro ponto de controle
     * @param x2 abcissa do segundo ponto de controle, em [0,1]
     * @param y2 ordenada do segundo ponto de controle
     */
    public CubicBezier(double x1, double y1, double x2, double y2) {
        if (x1 < 0 || x1 > 1 || x2 < 0 || x2 > 1) {
            throw new IllegalArgumentException("x1 e x2 devem estar em [0,1]");
        }
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
    }

    @Override
    public float getInterpolation(float input) {
        if (!(input > 0f)) return 0f;   // NaN-safe
        if (input >= 1f) return 1f;
        return (float) solve(input);
    }

    /** Resolve t tal que bezierX(t) == x e devolve bezierY(t). */
    private double solve(double x) {
        double t = x;
        for (int i = 0; i < 8; i++) {
            double err = curve(x1, x2, t) - x;
            if (Math.abs(err) < 1e-7) {
                return curve(y1, y2, t);
            }
            double d = dCurve(x1, x2, t);
            if (Math.abs(d) < 1e-6) {
                break;
            }
            t -= err / d;
            if (t < 0) t = 0;
            else if (t > 1) t = 1;
        }
        // bissecao de fallback
        double lo = 0;
        double hi = 1;
        t = x;
        for (int i = 0; i < 40; i++) {
            double v = curve(x1, x2, t);
            if (Math.abs(v - x) < 1e-7) {
                return curve(y1, y2, t);
            }
            if (v < x) lo = t;
            else hi = t;
            t = (lo + hi) / 2;
        }
        return curve(y1, y2, t);
    }

    /** Curva cubica: 3(a)(1-t)^2 t + 3(b)(1-t) t^2 + t^3. */
    private static double curve(double a, double b, double t) {
        double u = 1 - t;
        return 3 * u * u * t * a + 3 * u * t * t * b + t * t * t;
    }

    /** Derivada da curva acima. */
    private static double dCurve(double a, double b, double t) {
        return 3 * (1 - t) * (1 - 3 * t) * a + 3 * t * (2 - 3 * t) * b + 3 * t * t;
    }
}