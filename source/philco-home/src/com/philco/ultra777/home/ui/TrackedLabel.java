package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.util.AttributeSet;
import android.widget.TextView;

/**
 * Label com tracking manual (letter-spacing) — porta o acabamento premium do
 * porte de design.
 *
 * <p><b>Por que nao TextView.setLetterSpacing:</b> essa API (e o atributo
 * <code>android:letterSpacing</code>) so existe na <b>API 21</b>. A TV roda
 * KitKat (minSdk = targetSdk = 19), entao o tracking eh desenhado caractere a
 * caractere em {@link Canvas#drawPosText} (API 16), replicando o posicionamento
 * vertical que o TextView usaria (offset de padding + baseline do Layout).
 *
 * <p><b>Custo:</b> 1 draw call por glifo. Por isso so deve ser usado em labels
 * curtos (&le;14 chars — NOW PLAYING, MUDO, VOL 50%, o relogio). Para texto
 * longo o {@link #onDraw} cai no super sem custo extra.
 */
public final class TrackedLabel extends TextView {

    /** Trackings do porte, em px no palco 1280x720 (density 2.0 -> /2 em dp). */
    public static final float TRACK_MUSIC_SUB = 0.72f;
    public static final float TRACK_PINNED_CHIP = 1.68f;
    public static final float TRACK_CLOCK = -1.2f;
    private static final int MAX_TRACKED_CHARS = 14;

    private float trackingPx;
    private String cached;
    private float[] advances;
    private float[] pos;

    public TrackedLabel(Context context) {
        super(context);
    }

    public TrackedLabel(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    /** Define o tracking em pixels do palco (converte pelo density do device). */
    public void setTrackingPx(float px) {
        float dp = px / 2f;             // palco de referencia eh hdpi (density 2)
        float real = dp * getResources().getDisplayMetrics().density;
        if (real != trackingPx) {
            trackingPx = real;
            cached = null;
            invalidate();
        }
    }

    public float getTrackingPx() {
        return trackingPx;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        CharSequence t = getText();
        if (trackingPx == 0f || t == null || t.length() == 0
                || t.length() > MAX_TRACKED_CHARS) {
            super.onDraw(canvas);
            return;
        }
        Layout layout = getLayout();
        if (layout == null) {
            super.onDraw(canvas);
            return;
        }

        String s = t.toString();
        Paint paint = getPaint();
        // TextView aplica a cor do texto dentro do onDraw original; como aqui
        // NAO chamamos super, o paint chegaria preto (default) e o texto sairia
        // invisivel em fundo escuro. Define explicitamente.
        paint.setColor(getCurrentTextColor());

        if (cached == null || !cached.equals(s) || advances == null) {
            int n = s.length();
            advances = new float[n];
            pos = new float[n * 2];
            for (int i = 0; i < n; i++) {
                advances[i] = paint.measureText(s, i, i + 1);
            }
            cached = s;
        }

        // largura total do texto com tracking (o ultimo glifo nao le tracking)
        float total = -trackingPx;
        for (int i = 0; i < s.length(); i++) total += advances[i] + trackingPx;

        float cursor = layout.getLineLeft(0);
        if (paint.getTextAlign() == Paint.Align.CENTER) {
            cursor += (layout.getWidth() - total) / 2f;
        } else if (paint.getTextAlign() == Paint.Align.RIGHT) {
            cursor += layout.getWidth() - total;
        }

        // baseline: relative ao topo do Layout + padding (esta view tem altura wrap,
        // entao nao ha offset vertical de gravity a compensar).
        float baseline = layout.getLineBaseline(0) + getPaddingTop();
        for (int i = 0; i < s.length(); i++) {
            pos[i * 2] = cursor;
            pos[i * 2 + 1] = baseline;
            cursor += advances[i] + trackingPx;
        }

        int saveCount = canvas.save();
        canvas.translate(getCompoundPaddingLeft() + getScrollX(), 0f);
        canvas.drawPosText(s, pos, paint);
        canvas.restoreToCount(saveCount);
    }
}