package com.philco.ultra777.home.media;

/**
 * [fiscal] Formatacao PURA do player (tempo mm:ss e percentual), extraida da
 * MainActivity para ser testavel em JVM. Sem Android. Delegação preserva o
 * comportamento — ver PlayerFormatterTest.
 */
public final class PlayerFormatter {

    private PlayerFormatter() { }

    /** "m:ss" (ou "mm:ss"); valores negativos contam como 0. */
    public static String time(long ms) {
        long totalSeconds = Math.max(0L, ms) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
    }

    /** Percentual 0..100 de positionMs/durationMs; 0 quando não há duração. */
    public static int percent(PlaybackState state) {
        if (state == null || state.durationMs <= 0L) return 0;
        long percent = state.positionMs * 100L / state.durationMs;
        return (int) Math.max(0L, Math.min(100L, percent));
    }
}