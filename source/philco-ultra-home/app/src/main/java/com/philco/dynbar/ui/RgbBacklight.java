package com.philco.dynbar.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

/**
 * Backlight RGB animado (estilo "mouse RGB"): anel externo usado na Dynamic Bar
 * quando ativada e no card de musica.
 *
 * <p>Compartilhado para que os dois lugares usem o mesmo efeito. {@code cycle}
 * verdadeiro cicla o hue ao longo do tempo; falso usa {@code color} fixa. Nao
 * ha sentinela em {@code color}: a decisao ciclo/fixo e explicita, evitando a
 * colisao de {@code -1} com branco opaco ({@code 0xFFFFFFFF}).</p>
 *
 * <p>Zero alocacao em onDraw: o {@link RectF} e o vetor HSV sao reusados
 * (thread da UI, chamada sequencial — seguro).</p>
 */
public final class RgbBacklight {

    private RgbBacklight() { }

    // Reusados entre chamadas (UI thread, sequencial) — evita GC em onDraw.
    private static final RectF TMP_RECT = new RectF();
    private static final float[] HSV = new float[3];

    public static void draw(Canvas c, RectF rect, float timeSec, float strength,
                            Paint paint, float radius, int color, boolean cycle) {
        if (c == null || rect == null || strength <= 0.003f) return;
        int rgb;
        if (cycle) {
            HSV[0] = (timeSec * 70f) % 360f;       // ~70 graus/s, estilo mouse RGB
            HSV[1] = 0.90f;
            HSV[2] = 1f;
            rgb = Color.HSVToColor(HSV);
        } else {
            rgb = color & 0x00FFFFFF;
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setShader(null);
        final int layers = 4;
        for (int i = 0; i < layers; i++) {
            float expand = 2f + i * 2.5f;
            float a = strength * (1f - (float) i / layers)
                    * (0.55f + 0.45f * (float) Math.sin(timeSec * 3.2f + i));
            if (a < 0.02f) continue;
            int alpha = Math.min(255, Math.max(0, (int) (255f * a)));
            paint.setColor(rgb | (alpha << 24));
            paint.setStrokeWidth(1.6f + i * 0.6f);
            TMP_RECT.set(rect.left - expand, rect.top - expand,
                         rect.right + expand, rect.bottom + expand);
            float q = Math.max(0f, radius + expand);
            c.drawRoundRect(TMP_RECT, q, q, paint);
        }
    }
}