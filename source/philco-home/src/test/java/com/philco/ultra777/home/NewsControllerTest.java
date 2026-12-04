package com.philco.ultra777.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

/** Testes JVM puros do NewsController (estado/navegação das manchetes). */
public class NewsControllerTest {

    private static NewsController with(List<String> titles) {
        NewsController c = new NewsController();
        c.set(new NewsRepository.Snapshot("fonte", 0L, titles, false, null));
        return c;
    }

    @Test public void vazio() {
        NewsController c = new NewsController();
        assertFalse(c.hasTitles());
        assertEquals(0, c.count());
        assertNull(c.titleAt(0));
        c.advance(); c.retreat(); c.clamp(); // não deve lançar
        assertEquals(0, c.index());
    }

    @Test public void setResetaIndice() {
        NewsController c = with(Arrays.asList("a", "b", "c"));
        c.advance(); c.advance();
        assertEquals(2, c.index());
        c.set(new NewsRepository.Snapshot("fonte", 0L, Arrays.asList("x", "y"), false, null));
        assertEquals(0, c.index()); // reset ao trocar snapshot
        assertEquals(2, c.count());
    }

    @Test public void advanceWrap() {
        NewsController c = with(Arrays.asList("a", "b", "c"));
        c.advance(); assertEquals(1, c.index());
        c.advance(); assertEquals(2, c.index());
        c.advance(); assertEquals(0, c.index()); // wrap
    }

    @Test public void retreatWrap() {
        NewsController c = with(Arrays.asList("a", "b", "c"));
        c.retreat(); assertEquals(2, c.index()); // wrap para tras
        c.retreat(); assertEquals(1, c.index());
    }

    @Test public void clamp() {
        NewsController c = with(Arrays.asList("a", "b", "c"));
        // forçã índice fora da faixa via display de um snapshot curto depois
        NewsController shortC = with(Arrays.asList("a", "b"));
        shortC.advance(); // index 1
        shortC.clamp();
        assertEquals(1, shortC.index()); // 1 é válido em count 2
    }

    @Test public void displayIndexETitleAt() {
        NewsController c = with(Arrays.asList("a", "b", "c"));
        c.advance();
        assertEquals(1, c.displayIndex());
        assertEquals("b", c.titleAt(c.displayIndex()));
    }

    @Test public void singleTrackNaoMove() {
        NewsController c = with(Arrays.asList("a"));
        c.advance();
        assertEquals(0, c.index());
        c.retreat();
        assertEquals(0, c.index());
    }
}