package com.philco.dynbar;

/**
 * Helper puro do Modo Desempenho (espelho do legado {@code MainActivity.performanceDelayMs}).
 *
 * <p>Sem estado e sem dependencias de Android: apenas aritmetica de delays, para
 * ser testavel na JVM (ver {@code PerformanceModeTest}).
 * <ul>
 *   <li>{@link #delay(long, boolean)}: ligado -&gt; {@code max(base*4, 60000)}; desligado -&gt; {@code base}.</li>
 *   <li>{@link #playbackDelay(boolean)}: ligado -&gt; {@code 4000}; desligado -&gt; {@code 1000}.</li>
 * </ul>
 */
final class PerformanceMode {

    private PerformanceMode() { }

    /** Delay base em ms: modo desempenho ligado alonga (minimo 60 s); desligado mantem o base. */
    static long delay(long baseMs, boolean enabled) {
        return enabled ? Math.max(baseMs * 4L, 60000L) : baseMs;
    }

    /** Delay do tick de progresso da musica: 4000 ms ligado, 1000 ms desligado. */
    static long playbackDelay(boolean enabled) {
        return enabled ? 4000L : 1000L;
    }
}