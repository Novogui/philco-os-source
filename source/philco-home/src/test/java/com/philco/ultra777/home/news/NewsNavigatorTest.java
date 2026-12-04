package com.philco.ultra777.home.news;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Testes JVM puros da navegação de índice de manchetes (wrap/clamp). */
public class NewsNavigatorTest {

    @Test public void next() {
        assertEquals(1, NewsNavigator.next(0, 3));
        assertEquals(2, NewsNavigator.next(1, 3));
        assertEquals(0, NewsNavigator.next(2, 3)); // wrap
    }

    @Test public void prev() {
        assertEquals(2, NewsNavigator.prev(0, 3)); // wrap para tras
        assertEquals(0, NewsNavigator.prev(1, 3));
        assertEquals(1, NewsNavigator.prev(2, 3));
    }

    @Test public void wrap() {
        assertEquals(0, NewsNavigator.wrap(-5, 3));   // negativo -> 0
        assertEquals(0, NewsNavigator.wrap(0, 3));
        assertEquals(2, NewsNavigator.wrap(2, 3));
        assertEquals(0, NewsNavigator.wrap(3, 3));    // modulo
        assertEquals(1, NewsNavigator.wrap(4, 3));
    }

    @Test public void clampZero() {
        assertEquals(0, NewsNavigator.clampZero(-1, 3));
        assertEquals(0, NewsNavigator.clampZero(0, 3));
        assertEquals(2, NewsNavigator.clampZero(2, 3));
        assertEquals(0, NewsNavigator.clampZero(3, 3));   // fora -> 0 (nao modulo)
        assertEquals(0, NewsNavigator.clampZero(99, 3));
    }
}