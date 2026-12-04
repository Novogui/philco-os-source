package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;

import com.philco.ultra777.home.PillMaterial;

/**
 * [preview] sonda do source set DEBUG: desenha o {@link PillMaterial} isolado, com a
 * geometria REAL da pílula de produção (largura chega a 1176 px na TV; aqui uso a largura
 * do probe e altura 96), longe da barra de produção — que no preview tem 366 px de altura
 * e confundiria qualquer medição.
 *
 * Desenha as DUAS variantes (normal em cima, focada embaixo) para a medição comparar as
 * duas na mesma imagem: o anel de acento só existe na variante focada, e é justamente ele
 * que depende de o shader do rim ser solto antes do setColor.
 */
public final class MaterialProbe extends View {

    /** Altura da pílula de produção (~96 dp). A largura é a do probe. */
    private static final int PILL_H = 96;
    private static final float RADIUS = 28f;

    private final PillMaterial material = new PillMaterial();
    private boolean built;

    public MaterialProbe(Context context) {
        super(context);
    }

    public MaterialProbe(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!built && getWidth() > 0) {
            material.rebuild(getWidth(), PILL_H, Math.min(RADIUS, PILL_H / 2f));
            built = true;
        }
        if (!material.isReady()) return;
        // variante normal no terço de cima
        canvas.save();
        canvas.translate(0f, getHeight() * 0.12f);
        material.draw(canvas, false);
        canvas.restore();
        // variante focada no terço de baixo
        canvas.save();
        canvas.translate(0f, getHeight() * 0.62f);
        material.draw(canvas, true);
        canvas.restore();
    }
}