package com.philco.ultra777.home.media;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.philco.ultra777.home.media.PlaybackState.Status;

/** Testes JVM puros da formatacao do player (extraida da MainActivity). */
public class PlayerFormatterTest {

    @Test public void tempo() {
        assertEquals("0:00", PlayerFormatter.time(0L));
        assertEquals("0:01", PlayerFormatter.time(1000L));
        assertEquals("0:09", PlayerFormatter.time(9000L));
        assertEquals("0:10", PlayerFormatter.time(10000L)); // zero a esquerda so <10
        assertEquals("0:59", PlayerFormatter.time(59999L));
        assertEquals("1:00", PlayerFormatter.time(60000L));
        assertEquals("1:01", PlayerFormatter.time(61000L));
        assertEquals("3:34", PlayerFormatter.time(214000L)); // 214s
        assertEquals("59:59", PlayerFormatter.time(3599000L));
        assertEquals("60:00", PlayerFormatter.time(3600000L));
    }

    @Test public void tempoNegativoViraZero() {
        assertEquals("0:00", PlayerFormatter.time(-5L));
    }

    @Test public void percentual() {
        assertEquals(0, PlayerFormatter.percent(null));
        assertEquals(0, PlayerFormatter.percent(new PlaybackState(Status.PLAYING, null, 0, 0))); // sem duracao
        assertEquals(33, PlayerFormatter.percent(new PlaybackState(Status.PLAYING, null, 500, 1500)));
        assertEquals(0, PlayerFormatter.percent(new PlaybackState(Status.PLAYING, null, 0, 3000)));
        assertEquals(100, PlayerFormatter.percent(new PlaybackState(Status.PLAYING, null, 3000, 3000)));
        assertEquals(100, PlayerFormatter.percent(new PlaybackState(Status.PLAYING, null, 9999, 3000))); // clamp
    }
}