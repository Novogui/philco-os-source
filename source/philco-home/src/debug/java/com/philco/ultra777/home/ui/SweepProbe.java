package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;

/**
 * [preview] sonda do source set DEBUG: desenha as 3 variantes da borda RGB da
 * Dynamic Bar empilhadas, para comparar no preview desktop qual fica mais
 * proxima do "rim" do Vision Pro. Nao entra no APK release.
 *
 * (a) LINEAR    — gradiente horizontal atual do AuroraBorder (referencia)
 * (b) SWEEP     — SweepGradient ciclico (cores[0] == cores[ultima])
 * (c) SWEEP+ROT — SweepGradient com Matrix.postRotate (fase da animacao)
 *
 * A barra de producao eh 468x96dp (raio 48dp = pilula). Como 3 empilhadas nao
 * cabem em 720px, a sonda preserva a PROPORCAO (468:96) e deriva o tamanho da
 * altura disponivel: o objeto da comparacao eh o comportamento do gradiente,
 * nao o tamanho absoluto.
 */
public final class SweepProbe extends View {

    private static final int BG = 0xFF0A0C11;

    private static final int[] RGB_COLORS = {
            0xFFFF5FA8, 0xFFFF8A65, 0xFFFFD166, 0xFF63E6A5,
            0xFF4FD2FF, 0xFF7C8CFF, 0xFFB18CFF, 0xFFFF5FA8,
    };

    private static final int LABEL_COLOR = 0xFF9AA4B2;
    private static final int GUIDE_COLOR = 0x26FFFFFF;

    /** Proporcao da barra de producao: 468dp x 96dp (raio = altura/2). */
    private static final float BAR_RATIO = 468f / 96f;
    /** Espessura relativa do traco: 3dp numa barra de 96dp. */
    private static final float STROKE_FRAC = 3f / 96f;

    private static final int MARGIN_DP = 16;
    private static final int BAND_PAD_DP = 8;
    private static final int LABEL_GAP_DP = 10;
    private static final int LABEL_H_DP = 18;
    private static final int SLOT_GAP_DP = 14;
    private static final int LABEL_SP = 13;

    /** Fase fixa do sweep+rot: render determinístico (mesmo PNG a cada run). */
    private static final float ROT_PHASE = 0.5f;

    private final Paint bgPaint = new Paint();
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint guidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();

    public SweepProbe(Context context) {
        this(context, null);
    }

    public SweepProbe(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SweepProbe(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);

        bgPaint.setColor(BG);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setAntiAlias(true);
        strokePaint.setAlpha(235);

        labelPaint.setColor(LABEL_COLOR);
        labelPaint.setTextSize(sp(LABEL_SP));
        labelPaint.setAntiAlias(true);

        guidePaint.setColor(GUIDE_COLOR);
        guidePaint.setStyle(Paint.Style.STROKE);
        guidePaint.setStrokeWidth(1f);
        guidePaint.setAntiAlias(true);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawRect(0f, 0f, w, h, bgPaint);

        // --- geometria derivada da altura disponível (3 slots + 3 rótulos) ---
        float margin = dp(MARGIN_DP);
        float bandPad = dp(BAND_PAD_DP);
        float labelGap = dp(LABEL_GAP_DP);
        float labelH = dp(LABEL_H_DP);
        float slotGap = dp(SLOT_GAP_DP);
        float labelBlock = labelGap + labelH;

        float avail = h - margin * 2f;
        float bandsTotal = avail - 3f * labelBlock - 2f * slotGap;
        float bandH = bandsTotal / 3f;
        float barH = Math.max(dp(24), bandH - bandPad * 2f);
        float barW = Math.min(barH * BAR_RATIO, w * 0.82f);
        if (barW < barH * BAR_RATIO) {
            barH = barW / BAR_RATIO;
            bandH = barH + bandPad * 2f;
        }

        float strokeW = Math.max(2f, barH * STROKE_FRAC);
        strokePaint.setStrokeWidth(strokeW);
        float strokeHalf = strokeW * 0.5f;
        float radius = barH * 0.5f;
        float left = (w - barW) * 0.5f;
        float cx = left + barW * 0.5f;

        // centraliza o bloco inteiro (barras + rótulos) na vertical.
        float usedH = bandH * 3f + labelBlock * 3f + slotGap * 2f;
        float top0 = margin + (avail - usedH) * 0.5f;

        for (int i = 0; i < 3; i++) {
            float top = top0 + (bandH + labelBlock + slotGap) * i;
            float cy = top + bandH * 0.5f;
            float innerTop = top + bandPad;
            float innerH = bandH - bandPad * 2f;

            rect.set(left - strokeHalf, innerTop - strokeHalf,
                    left + barW + strokeHalf, innerTop + innerH + strokeHalf);

            if (i == 0) {
                // (a) LINEAR — gradiente horizontal atual (TileMode.REPEAT).
                // 3 ciclos do gradiente para o REPEAT ficar visível no preview
                // (a barra de produção tem 2,4 ciclos em 468dp).
                strokePaint.setShader(new LinearGradient(0f, 0f, barW / 3f, 0f,
                        RGB_COLORS, null, Shader.TileMode.REPEAT));
                matrix.reset();
            } else if (i == 1) {
                // (b) SWEEP — cíclico estático, centro no meio do roundRect.
                strokePaint.setShader(new SweepGradient(cx, cy, RGB_COLORS, null));
                matrix.reset();
            } else {
                // (c) SWEEP+ROT — fase aplicada pela Matrix reutilizada.
                strokePaint.setShader(new SweepGradient(cx, cy, RGB_COLORS, null));
                matrix.reset();
                matrix.postRotate(ROT_PHASE * 360f, cx, cy);
            }
            strokePaint.getShader().setLocalMatrix(matrix);
            canvas.drawRoundRect(rect, radius, radius, strokePaint);
            strokePaint.setShader(null);

            canvas.drawText(i == 0 ? "linear (atual)"
                            : (i == 1 ? "sweep" : "sweep+rot"),
                    left, top + labelH, labelPaint);
        }

        // guia do contorno exato (raio = altura/2) sobre a primeira barra.
        float gTop = top0 + bandPad;
        float gH = bandH - bandPad * 2f;
        rect.set(left, gTop, left + barW, gTop + gH);
        canvas.drawRoundRect(rect, radius, radius, guidePaint);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}