package com.philco.ultra777.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;

/**
 * Legenda da navibar da Home: mostra o nome do tile em foco acima do dock,
 * centralizado, em branco com contorno preto.
 *
 * Desenho em duas passadas (contorno + preenchimento) em um unico Canvas:
 * nada de alocacao por frame, nenhum blur e nenhuma animacao. As duas Paints
 * e a linha de base sao reaproveitadas; so o texto muda.
 *
 * [beam] Espessura do contorno: um traco STROKE nasce CENTRADO no contorno do
 * glifo — metade come a letra branca por dentro. Com 4,2dp a fonte branca
 * perdia o peso e o texto parecia borrado (reclamação do dono em 02/12:
 * "outline MUITO alto preto na fonte branca"). 2,2dp da contorno visivel sobre
 * qualquer papel de parede sem engolir o branco.
 */
final class DockCaptionView extends View {

    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int OUTLINE_COLOR = 0xFF000000;
    private static final float TEXT_SIZE_SP = 18f;
    private static final float OUTLINE_DP = 2.2f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float baseline;
    private String caption = "";

    DockCaptionView(Context context) {
        super(context);
        android.util.DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        float density = metrics.density;
        // sp de verdade (densidade + escala de fonte do sistema), nao sp * density:
        // assim a legenda acompanha a acessibilidade de fonte da TV.
        float textPx = android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP, metrics);
        Typeface face = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        fill.setTypeface(face);
        fill.setTextAlign(Paint.Align.CENTER);
        fill.setColor(TEXT_COLOR);
        fill.setTextSize(textPx);

        outline.setTypeface(face);
        outline.setTextAlign(Paint.Align.CENTER);
        outline.setColor(OUTLINE_COLOR);
        outline.setTextSize(textPx);
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(OUTLINE_DP * density);
        outline.setStrokeJoin(Paint.Join.ROUND);

        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Nome a exibir; string vazia apenas nao desenha nada (sem mudar o layout). */
    void setCaption(String value) {
        String next = value == null ? "" : value;
        if (next.equals(caption)) return;
        caption = next;
        invalidate();
    }

    String getCaption() {
        return caption;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        Paint.FontMetrics metrics = fill.getFontMetrics();
        baseline = (height - metrics.descent - metrics.ascent) / 2f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (caption.length() == 0) return;
        float x = getWidth() / 2f;
        // Contorno primeiro; o preenchimento cobre a metade interna do traco.
        canvas.drawText(caption, x, baseline, outline);
        canvas.drawText(caption, x, baseline, fill);
    }

    @Override
    protected void onDetachedFromWindow() {
        caption = "";
        super.onDetachedFromWindow();
    }
}
