package com.philco.dynbar.media;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Contrato das preferencias persistidas do player (shuffle/repeat).
 *
 * <p>A Activity e o Service precisam concordar sobre nome de arquivo, chaves e
 * intervalo valido do repeat. Espalhados em literais soltos, o Service gravava
 * {@code repeat_mode = 0} por cima da preferencia do usuario no restart (bug 1->0).
 */
public class PlayerPrefsTest {

    @Test public void clampRepeatLimitaAoIntervaloValido() {
        assertEquals(0, PlayerPrefs.clampRepeat(-1));
        assertEquals(0, PlayerPrefs.clampRepeat(0));
        assertEquals(1, PlayerPrefs.clampRepeat(1));
        assertEquals(2, PlayerPrefs.clampRepeat(2));
        assertEquals(2, PlayerPrefs.clampRepeat(3));
        assertEquals(2, PlayerPrefs.clampRepeat(Integer.MAX_VALUE));
    }

    @Test public void chavesUsadasPelaActivityEPeloServiceSaoAsMesmas() {
        // Nomes literais: se a Activity gravar numa chave e o Service ler de
        // outra, o modo persistido some sem erro visivel.
        assertEquals("philco_music_player", PlayerPrefs.NAME);
        assertEquals("shuffle", PlayerPrefs.KEY_SHUFFLE);
        assertEquals("repeat_mode", PlayerPrefs.KEY_REPEAT);
    }
}
