package com.philco.ultra777.home.media;

import android.media.audiofx.Visualizer;

/**
 * [eq] Niveis de audio da faixa atual para o mini visualizador da Dynamic Bar.
 *
 * Duas fontes, nesta ordem:
 *  1. {@link Visualizer} (API 9) na sessao do MediaPlayer — dados REAIS do
 *     hardware. Em varias TVs Realtek esse efeito nao existe no HAL; ai cai no
 *     sintetico.
 *  2. Sintetico: uma caminhada suavizada por banda, que imita um equalizador
 *     reagindo. Nao inveneta ritmo: apenas mantem a animacao viva quando o
 *     hardware nao entrega FFT.
 *
 * Acesso estatico de proposito: a barra (uma View) le os niveis a ~20fps sem
 * precisar de binder nem de publicar estado 20x por segundo.
 */
public final class MusicLevels {

    public static final int BANDS = 9;

    private static final float[] SYNTHETIC = new float[BANDS];
    private static final float[] OUTPUT = new float[BANDS];
    private static float[] real = null;
    private static long realAt = 0;
    private static boolean realWorks = false;
    private static long lastSynthAt = 0;
    private static final java.util.Random RANDOM = new java.util.Random(7);

    private MusicLevels() {}

    /** Chamado pelo servico quando o Visualizer entrega uma captura. */
    public static void publishReal(float[] bands) {
        if (bands == null || bands.length == 0) return;
        real = bands;
        realAt = android.os.SystemClock.uptimeMillis();
        realWorks = true;
    }

    /** true quando o hardware realmente entrega dados (o sintetico nao engana a UI). */
    public static boolean isReal() { return realWorks; }

    /** Niveis 0..1 por banda, prontos para desenhar. */
    public static float[] get() {
        long now = android.os.SystemClock.uptimeMillis();
        boolean fresh = real != null && now - realAt < 900L;
        if (fresh) {
            for (int i = 0; i < BANDS; i++) {
                OUTPUT[i] = i < real.length ? clamp(real[i]) : 0f;
            }
            return OUTPUT;
        }
        // Sintetico: caminhada aleatoria suavizada (nunca zerada enquanto toca).
        if (now - lastSynthAt < 45L && lastSynthAt != 0) return OUTPUT;
        lastSynthAt = now;
        for (int i = 0; i < BANDS; i++) {
            float target = 0.18f + 0.82f * RANDOM.nextFloat();
            // Bandas graves um pouco mais altas: parece um equalizador de verdade.
            float weight = 1f - (i / (float) BANDS) * 0.35f;
            target *= weight;
            SYNTHETIC[i] += (target - SYNTHETIC[i]) * 0.35f;
            OUTPUT[i] = clamp(SYNTHETIC[i]);
        }
        return OUTPUT;
    }

    /** Zera tudo (faixa parada/trocada). */
    public static void clear() {
        real = null;
        realAt = 0;
        for (int i = 0; i < BANDS; i++) { SYNTHETIC[i] = 0f; OUTPUT[i] = 0f; }
    }

    private static float clamp(float v) { return v < 0f ? 0f : (v > 1f ? 1f : v); }
}