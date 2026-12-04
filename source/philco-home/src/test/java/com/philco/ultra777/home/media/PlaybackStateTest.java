package com.philco.ultra777.home.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.philco.ultra777.home.media.PlaybackState.Status;

/** Testes JVM puros do PlaybackState (clamp de posicao/duracao + idle()). */
public class PlaybackStateTest {

    @Test public void idle() {
        PlaybackState s = PlaybackState.idle();
        assertEquals(Status.IDLE, s.status);
        assertNull(s.track);
        assertEquals(0, s.positionMs);
        assertEquals(0, s.durationMs);
    }

    @Test public void clampNegativoEmZero() {
        PlaybackState s = new PlaybackState(Status.PLAYING, null, -5, -3);
        assertEquals(0, s.positionMs);
        assertEquals(0, s.durationMs);
    }

    @Test public void positivosPreservados() {
        PlaybackState s = new PlaybackState(Status.PAUSED, null, 1000, 3000);
        assertEquals(1000, s.positionMs);
        assertEquals(3000, s.durationMs);
        assertEquals(Status.PAUSED, s.status);
    }

    @Test public void enumStatusCompleto() {
        assertEquals(7, Status.values().length);
        assertEquals(Status.IDLE, Status.valueOf("IDLE"));
        assertEquals(Status.ERROR, Status.valueOf("ERROR"));
        assertTrue(Status.PLAYING.ordinal() > Status.PREPARING.ordinal());
    }
}