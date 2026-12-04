package com.philco.ultra777.home.media;

/**
 * [fiscal] Matemática PURA de volume (percent↔índice/step/clamp), sem Android.
 * Estava DUPLICADA em MainActivity, RemoteCommandServer, MusicActivity e
 * AuroraDynamicBarView — um lugar só, com teste, para a regra de conversão
 * (evita divergência de arredondamento/off-by-one entre elas).
 */
public final class VolumeMath {

    private VolumeMath() { }

    /** Clampeia um percentual para [0,100]. */
    public static int clampPercent(int percent) {
        return Math.max(0, Math.min(100, percent));
    }

    /** Clampeia o passo de volume para [1,5]. */
    public static int clampStep(int step) {
        return Math.max(1, Math.min(5, step));
    }

    /** Índice do stream → percentual [0,100]. {@code max<=0} → 0 (evita divisão por zero/Infinito). */
    public static int indexToPercent(int index, int max) {
        if (max <= 0) return 0;
        return clampPercent(Math.round(index * 100f / max));
    }

    /** Percentual [0,100] → índice do stream [0,max]. {@code max<=0} → 0. */
    public static int percentToIndex(int percent, int max) {
        if (max <= 0) return 0;
        return Math.max(0, Math.min(max, Math.round(clampPercent(percent) * max / 100f)));
    }
}