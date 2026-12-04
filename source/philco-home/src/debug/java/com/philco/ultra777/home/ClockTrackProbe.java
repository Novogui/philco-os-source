package com.philco.ultra777.home;

import android.content.Context;
import android.util.AttributeSet;

/**
 * [preview] sonda do source set DEBUG: forca a barra no modo RELOGIO para o
 * preview desktop provar que o letter-tracking portado (TrackedLabel, -1.2px)
 * aparece VISIVEL — o bug que a medicao de pixel pegou foi justamente texto
 * desenhado preto em fundo escuro.
 *
 * Fica no pacote `home` (e nao `.ui`) porque MODE_CLOCK eh package-private em
 * AuroraDynamicBarView. Nao entra no APK release.
 */
public final class ClockTrackProbe extends AuroraDynamicBarPreview {

    public ClockTrackProbe(Context context) {
        super(context);
    }

    public ClockTrackProbe(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // O mesmo valor que a MainActivity usaria no modo CLOCK.
        setCenterMode(MODE_CLOCK);
        setCenterClock("21:47", "quinta, 3 dez");
        invalidate();
    }
}