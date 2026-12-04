package com.philco.ultra777.home.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Testes JVM puros da logica de fila/repeat/shuffle (PlaybackQueue e Java puro,
 * sem Android). Segunda suite da rede de protecao antes das refatoracoes
 * arriscadas (race do player, decomposicao da MainActivity).
 */
public class PlaybackQueueTest {

    private static final List<String> FOUR = Arrays.asList("a", "b", "c", "d");

    private static PlaybackQueue queue(boolean shuffle, int repeat) {
        PlaybackQueue q = new PlaybackQueue(new Random(42L));
        q.set(FOUR, shuffle, repeat, "a");
        return q; // current = a (indice 0)
    }

    @Test public void setPreencheESCriaIndice() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF);
        assertEquals(4, q.size());
        assertFalse(q.isEmpty());
        assertEquals(0, q.current());
        assertEquals(2, q.indexOf("c"));
        assertEquals("c", FOUR.get(q.indexOf("c")));
        assertEquals(-1, q.indexOf("zzz"));
    }

    @Test public void vazioTemAtalhosSeguros() {
        PlaybackQueue q = new PlaybackQueue(new Random(1L));
        q.set(null, false, PlaybackQueue.REPEAT_OFF, null);
        assertTrue(q.isEmpty());
        assertEquals(-1, q.nextIndex());
        assertEquals(-1, q.previousIndex());
    }

    @Test public void nextSequencialRepeatOffParaNoFim() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF); // current=0(a)
        assertEquals(1, q.nextIndex()); // b
        q.moveTo(3, null);             // d (fim)
        assertEquals(-1, q.nextIndex());
    }

    @Test public void nextRepeatQueueDaAVolta() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_QUEUE);
        q.moveTo(3, null);             // d = ultimo
        assertEquals(0, q.nextIndex()); // volta para a
    }

    @Test public void shuffleNuncaRepeteOAtual() {
        PlaybackQueue q = queue(true, PlaybackQueue.REPEAT_OFF);
        q.moveTo(2, null);             // current=c
        for (int i = 0; i < 50; i++) {
            int n = q.nextIndex();
            assertTrue("indice valido", n >= 0 && n < 4);
            assertFalse("shuffle nao repete o atual", n == 2);
        }
    }

    @Test public void previousIndexUsaHistorico() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF); // current=a
        q.moveTo(2, "a");   // lembra "a" no historico, vai para c
        assertEquals(0, q.previousIndex()); // volta para a pelo historico
    }

    @Test public void previousIndexSequencialSemHistorico() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF);
        q.moveTo(3, null);  // d, sem lembrar
        assertEquals(2, q.previousIndex()); // c
    }

    @Test public void previousRepeatQueueDoPrimeiroVaiProUltimo() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_QUEUE);
        q.moveTo(0, null);  // a (primeiro), sem historico
        assertEquals(3, q.previousIndex()); // ultimo
    }

    @Test public void moveToForaDoIntervaloNaoFazNada() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF);
        q.moveTo(99, null);
        assertEquals(0, q.current()); // permanece em a
        q.moveTo(-1, null);
        assertEquals(0, q.current());
    }

    @Test public void moveToNaoGuardaOMesmoUriNoHistorico() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_OFF);
        q.moveTo(2, "c");   // lembrar exatamente o destino nao deve empurrar historico
        assertEquals(2, q.current());
        assertEquals(1, q.previousIndex()); // b, nao c (sem loop no historico)
    }

    @Test public void repeteRepeticaoDeTrackETrilha() {
        PlaybackQueue q = queue(false, PlaybackQueue.REPEAT_TRACK);
        assertEquals(PlaybackQueue.REPEAT_TRACK, q.repeatMode());
        q.moveTo(1, null);
        // repeat TRACK nao altera a escolha de proximo (isso e do Service), mas o
        // modo deve estar preservado e a fila continua navegavel.
        assertEquals(2, q.nextIndex());
    }
}