package com.philco.ultra777.home;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;

/**
 * Contorno aurora (rosa/ambar/ciano) pre-renderizado 1x em Canvas de software.
 * API 19: BlurMaskFilter nao funciona em canvas HW — aqui ele so roda no rebuild().
 * O RGB de musica reutiliza um shader/matriz; draw() nao aloca objetos por frame.
 */
public final class AuroraBorder {

    private static final int PINK  = 0xFFFF5FA8;
    private static final int AMBER = 0xFFFFB74D;
    private static final int CYAN  = 0xFF4FD2FF;
    private static final long RGB_PERIOD_MS = 4800L;
    // [design] inclinacao fixa do gradiente da borda.
    // Calibrado por medicao: a barra de PRODUCAO tem 1176 px (MATCH_PARENT - 56 - 48)
    // e density 1.0, nao os 468 px do preview debug. Um angulo fixo perde efeito em
    // barra larga: -18 dava so 6,24 graus de tilt la (limiar do invisivel).
    // 45 da o mesmo resultado que -18 daria no preview, sem custo por frame.
    private static final float RGB_ANGLE = 45f;
    private static final int[] RGB_COLORS = {
            0xFFFF5FA8, 0xFFFF8A65, 0xFFFFD166, 0xFF63E6A5,
            0xFF4FD2FF, 0xFF7C8CFF, 0xFFB18CFF, 0xFFFF5FA8,
    };

    private static final float RES = 0.5f;

    private Bitmap bmp;
    private float padPx;
    private float rgbRadius;
    private boolean musicActive;
    private final RectF dst = new RectF();
    private final RectF rgbRect = new RectF();
    private final Matrix rgbMatrix = new Matrix();
    private final Paint blit = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint rgbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public boolean isReady() {
        return bmp != null && !bmp.isRecycled();
    }

    /** Chamar em onSizeChanged. radiusPx = mesmo raio do fundo da barra. */
    public void rebuild(int w, int h, float radiusPx) {
        recycle();
        if (w <= 0 || h <= 0) return;
        padPx = Math.max(6f, h * 0.12f);
        float k = RES;
        int bw = Math.max(2, Math.round((w + 2f * padPx) * k));
        int bh = Math.max(2, Math.round((h + 2f * padPx) * k));
        bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        RectF rr = new RectF(padPx * k, padPx * k, padPx * k + w * k, padPx * k + h * k);
        float r = radiusPx * k;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setShader(new LinearGradient(rr.left, 0f, rr.right, 0f,
                new int[]{PINK, AMBER, CYAN}, new float[]{0f, 0.5f, 1f},
                Shader.TileMode.CLAMP));
        p.setMaskFilter(new BlurMaskFilter(9f * k, BlurMaskFilter.Blur.NORMAL));
        p.setStrokeWidth(7f * k);
        p.setAlpha(150);
        c.drawRoundRect(rr, r, r, p);
        p.setMaskFilter(new BlurMaskFilter(3.5f * k, BlurMaskFilter.Blur.NORMAL));
        p.setStrokeWidth(3.5f * k);
        p.setAlpha(210);
        c.drawRoundRect(rr, r, r, p);
        p.setMaskFilter(null);
        p.setAlpha(255);
        p.setStrokeWidth(2.4f * k);
        c.drawRoundRect(rr, r, r, p);

        rgbRect.set(2f, 2f, w - 2f, h - 2f);
        rgbRadius = Math.max(0f, radiusPx - 2f);
        rgbPaint.setStyle(Paint.Style.STROKE);
        rgbPaint.setStrokeWidth(Math.max(1.5f, h * 0.022f));
        rgbPaint.setAlpha(225);
        rgbPaint.setShader(new LinearGradient(0f, 0f, w, 0f,
                RGB_COLORS, null, Shader.TileMode.REPEAT));
    }

    /** Somente a view agenda frames; este flag apenas decide o que sera desenhado. */
    public void setMusicActive(boolean active) {
        musicActive = active;
    }

    /** Chamar no onDraw, apos o fundo da barra e antes do conteudo. */
    public void draw(Canvas c, int w, int h) {
        if (isReady()) {
            dst.set(-padPx, -padPx, w + padPx, h + padPx);
            c.drawBitmap(bmp, null, dst, blit);
        }
        if (!musicActive || rgbPaint.getShader() == null || rgbRect.width() <= 0f) return;
        float width = rgbRect.width();
        float phase = (SystemClock.uptimeMillis() % RGB_PERIOD_MS) / (float) RGB_PERIOD_MS;
        // [design] base inclinada + deslocamento da fase: gradiente angular, custo zero.
        rgbMatrix.setRotate(RGB_ANGLE, w * 0.5f, h * 0.5f);
        rgbMatrix.postTranslate(-phase * width, 0f);
        rgbPaint.getShader().setLocalMatrix(rgbMatrix);
        c.drawRoundRect(rgbRect, rgbRadius, rgbRadius, rgbPaint);
    }

    public void recycle() {
        if (bmp != null) {
            bmp.recycle();
            bmp = null;
        }
        rgbPaint.setShader(null);
    }
}
