package com.philco.dynbar.media;

/**
 * Contrato das preferencias persistidas do player (shuffle / repeat).
 *
 * <p>A Activity e o Service precisam concordar sobre nome de arquivo, chaves e
 * intervalo valido do repeat. Espalhados em literais soltos, o Service gravava
 * {@code repeat_mode = 0} por cima da preferencia do usuario no restart (bug 1->0).
 */
final class PlayerPrefs {
    /** Arquivo de preferencias do player (Activity e Service). */
    static final String NAME = "philco_music_player";
    static final String KEY_SHUFFLE = "shuffle";
    static final String KEY_REPEAT = "repeat_mode";

    static final int REPEAT_OFF = 0;
    static final int REPEAT_QUEUE = 1;
    static final int REPEAT_TRACK = 2;

    private PlayerPrefs() {}

    /** Limita o modo de repeticao ao intervalo valido (0..2). */
    static int clampRepeat(int repeat) {
        return Math.max(REPEAT_OFF, Math.min(REPEAT_TRACK, repeat));
    }
}
