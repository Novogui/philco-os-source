package com.philco.dynbar.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import java.util.Random;

/**
 * Wallpapers procedurais cinematograficos em RGB_565 (inspirados em "Aerial").
 *
 * <p>Granulacao anti-banding e scrims de legibilidade sao pre-renderizados
 * ("baked") no proprio bitmap (w x h do destino) para reduzir overdraw em runtime na TV
 * de 512 MB / KitKat: {@link HomeSurface} desenha o fundo em 1 unica passada.
 */
final class AerialWallpapers {

    private AerialWallpapers() { }

    static Bitmap make(int idx, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random rnd = new Random(idx * 7919L + 13L);
        switch (((idx % 5) + 5) % 5) {
            case 1: sunsetRidge(c, p, rnd, w, h); break;
            case 2: ocean(c, p, rnd, w, h); break;
            case 3: forest(c, p, rnd, w, h); break;
            case 4: graphite(c, p, w, h); break;
            default: aurora(c, p, rnd, w, h); break;
        }
        grain(c, p, rnd, w, h);
        bakeScrims(c, p, w, h);
        return b;
    }

    private static void vGrad(Canvas c, Paint p, int w, int h, int[] cols, float[] stops) {
        p.setShader(new LinearGradient(0, 0, 0, h, cols, stops, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void glow(Canvas c, Paint p, float x, float y, float r, int core, int edge) {
        p.setShader(new RadialGradient(x, y, r, core, edge, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    private static void mountains(Canvas c, Paint p, Random rnd, int w, int h,
                                  float base, float amp, int color, int steps) {
        Path path = new Path();
        path.moveTo(0, h);
        path.lineTo(0, base);
        for (int i = 1; i <= steps; i++) {
            float x = w * i / (float) steps;
            float y = base + (rnd.nextFloat() - 0.5f) * amp;
            path.lineTo(x, y);
        }
        path.lineTo(w, h);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    // 0 — Aurora
    private static void aurora(Canvas c, Paint p, Random rnd, int w, int h) {
        vGrad(c, p, w, h, new int[]{0xFF04060F, 0xFF0A1626, 0xFF0E2233},
                new float[]{0f, 0.6f, 1f});
        for (int i = 0; i < 80; i++) {
            p.setColor(0x20FFFFFF + (rnd.nextInt(36) << 24));
            c.drawPoint(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.58f, p);
        }
        for (int band = 0; band < 3; band++) {
            c.save();
            c.rotate(-8f + band * 5f, w * 0.5f, h * 0.3f);
            float bx = w * (0.22f + band * 0.22f);
            p.setShader(new LinearGradient(bx, 0, bx + w * 0.14f, 0,
                    new int[]{0x002AF5C8, 0x362AF5C8, 0x265FB4FF, 0x005FB4FF},
                    new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(bx, -h * 0.1f, bx + w * 0.14f, h * 0.64f, p);
            p.setShader(null);
            c.restore();
        }
        mountains(c, p, rnd, w, h, h * 0.78f, h * 0.10f, 0xFF060B14, 9);
        mountains(c, p, rnd, w, h, h * 0.88f, h * 0.07f, 0xFF03050A, 7);
    }

    // 1 — Por do sol (cordilheira ao anoitecer)
    private static void sunsetRidge(Canvas c, Paint p, Random rnd, int w, int h) {
        vGrad(c, p, w, h, new int[]{0xFF1A1030, 0xFF4A2545, 0xFFB85C38, 0xFFE3A258},
                new float[]{0f, 0.38f, 0.64f, 0.74f});
        glow(c, p, w * 0.68f, h * 0.58f, h * 0.32f, 0x58FFE9C4, 0x00FFE9C4);
        glow(c, p, w * 0.68f, h * 0.58f, h * 0.055f, 0xFFFFF3DC, 0x80F4DFAE);
        mountains(c, p, rnd, w, h, h * 0.63f, h * 0.10f, 0xFF3A2440, 8);
        mountains(c, p, rnd, w, h, h * 0.75f, h * 0.12f, 0xFF1E1226, 9);
        mountains(c, p, rnd, w, h, h * 0.88f, h * 0.08f, 0xFF0A0612, 7);
    }

    // 2 — Oceano
    private static void ocean(Canvas c, Paint p, Random rnd, int w, int h) {
        float horizon = h * 0.55f;
        p.setShader(new LinearGradient(0, 0, 0, horizon,
                new int[]{0xFF060F20, 0xFF0C1E34, 0xFF15324C}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, horizon, p);
        p.setShader(new LinearGradient(0, horizon, 0, h,
                new int[]{0xFF0C2033, 0xFF050B16}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, horizon, w, h, p);
        p.setShader(null);
        float mx = w * 0.76f, my = h * 0.24f;
        glow(c, p, mx, my, h * 0.22f, 0x30FFF2D8, 0x00FFF2D8);
        glow(c, p, mx, my, h * 0.045f, 0xFFFFF6E0, 0xC0F4DFAE);
        p.setStrokeWidth(1.4f);
        for (int i = 0; i < 42; i++) {
            float y = horizon + rnd.nextFloat() * (h - horizon) * 0.8f;
            float len = 20f + rnd.nextFloat() * 110f;
            float x = mx - len * 0.5f + (rnd.nextFloat() - 0.5f) * w * 0.2f;
            p.setColor(0x0AE8C98A + (rnd.nextInt(32) << 24));
            c.drawLine(x, y, x + len, y, p);
        }
    }

    // 3 — Floresta
    private static void forest(Canvas c, Paint p, Random rnd, int w, int h) {
        vGrad(c, p, w, h, new int[]{0xFF04100C, 0xFF092219, 0xFF103425},
                new float[]{0f, 0.58f, 1f});
        glow(c, p, w * 0.74f, h * 0.28f, w * 0.42f, 0x423CC76C, 0x003CC76C);
        glow(c, p, w * 0.28f, h * 0.72f, w * 0.35f, 0x267FE8C3, 0x007FE8C3);
        mountains(c, p, rnd, w, h, h * 0.70f, h * 0.11f, 0xFF081A13, 12);
        mountains(c, p, rnd, w, h, h * 0.84f, h * 0.08f, 0xFF040D09, 10);
    }

    // 4 — Grafite (prisma escuro discreto)
    private static void graphite(Canvas c, Paint p, int w, int h) {
        p.setColor(0xFF07090F);
        c.drawRect(0, 0, w, h, p);
        glow(c, p, w * 0.22f, h * 0.28f, w * 0.45f, 0x345FB4FF, 0x005FB4FF);
        glow(c, p, w * 0.84f, h * 0.74f, w * 0.40f, 0x2CE8C98A, 0x00E8C98A);
        glow(c, p, w * 0.60f, h * 0.18f, w * 0.30f, 0x222AF5C8, 0x002AF5C8);
    }

    /** Granulacao estatica baked — reduz banding em RGB_565 sem custo em runtime. */
    private static void grain(Canvas c, Paint p, Random rnd, int w, int h) {
        p.setStrokeWidth(1f);
        for (int i = 0; i < 1400; i++) {
            int a = 5 + rnd.nextInt(8);
            p.setColor(rnd.nextBoolean() ? (a << 24) | 0xFFFFFF : (a << 24));
            c.drawPoint(rnd.nextInt(w), rnd.nextInt(h), p);
        }
    }

    /** Scrims baked no bitmap: 1 unica passada de drawBitmap em runtime. */
    private static void bakeScrims(Canvas c, Paint p, int w, int h) {
        p.setShader(new LinearGradient(0, 0, w * 0.75f, 0,
                0x8805070B, 0x0005070B, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w * 0.75f, h, p);

        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0x55060810, 0x7006080E, 0xA806080F}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }
}
