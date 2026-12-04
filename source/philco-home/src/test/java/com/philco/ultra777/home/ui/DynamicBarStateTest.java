package com.philco.ultra777.home.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Testes JVM puros do estado imutavel que a Dynamic Bar renderiza: sanidade de
 * nulos, clamp do stack "+N", igualdade/hash e o formato exato do toString.
 * Nao toca em android.* — roda direto na JVM.
 */
public class DynamicBarStateTest {

    @Test public void idleUsaPrioridadeDoisSemStack() {
        DynamicBarState s = DynamicBarState.idle("Radio", "98 FM");
        assertEquals(DynamicBarState.Kind.IDLE, s.getKind());
        assertEquals("Radio", s.getTitle());
        assertEquals("98 FM", s.getDetail());
        assertEquals(2, s.getPriority());
        assertEquals(0, s.getStackedPersistent());
        assertFalse(s.hasStack());
    }

    @Test public void kindNuloViraIdle() {
        DynamicBarState s = new DynamicBarState(null, "T", "D", 0, 0);
        assertEquals(DynamicBarState.Kind.IDLE, s.getKind());
    }

    @Test public void tituloEDetalheNulosViramVazio() {
        DynamicBarState s = new DynamicBarState(DynamicBarState.Kind.NEWS, null, null, 1, 0);
        assertEquals("", s.getTitle());
        assertEquals("", s.getDetail());
    }

    @Test public void stackNegativoViraZero() {
        DynamicBarState s = new DynamicBarState(DynamicBarState.Kind.MUTED, "T", "", 0, -7);
        assertEquals(0, s.getStackedPersistent());
        assertFalse(s.hasStack());
    }

    @Test public void stackPositivoExpostoEHasStack() {
        DynamicBarState s = new DynamicBarState(DynamicBarState.Kind.MUTED, "T", "", 0, 3);
        assertEquals(3, s.getStackedPersistent());
        assertTrue(s.hasStack());
    }

    @Test public void prioridadePreservadaSemClamp() {
        assertEquals(0, new DynamicBarState(DynamicBarState.Kind.MUTED, "", "", 0, 0).getPriority());
        assertEquals(7, new DynamicBarState(DynamicBarState.Kind.NEWS, "", "", 7, 0).getPriority());
    }

    @Test public void equalsPorValoresEReflexivo() {
        DynamicBarState a = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "50%", 1, 2);
        DynamicBarState b = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "50%", 1, 2);
        assertEquals(a, a);
        assertEquals(a, b);
        assertEquals(b, a);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test public void equalsDistingueCadaCampo() {
        DynamicBarState base = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "50%", 1, 2);
        assertNotEquals(base, new DynamicBarState(DynamicBarState.Kind.NEWS, "Volume", "50%", 1, 2));
        assertNotEquals(base, new DynamicBarState(DynamicBarState.Kind.VOLUME, "Outro", "50%", 1, 2));
        assertNotEquals(base, new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "51%", 1, 2));
        assertNotEquals(base, new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "50%", 0, 2));
        assertNotEquals(base, new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "50%", 1, 1));
    }

    @Test public void equalsRejeitaNullEOutroTipo() {
        DynamicBarState s = DynamicBarState.idle("a", "b");
        assertNotEquals(s, null);
        assertNotEquals(s, "DynamicBarState");
    }

    @Test public void toStringIdleExato() {
        assertEquals("DynamicBarState{IDLE, p=2, title='Radio', detail='98 FM'}",
                DynamicBarState.idle("Radio", "98 FM").toString());
    }

    @Test public void toStringSemDetalhe() {
        DynamicBarState s = new DynamicBarState(DynamicBarState.Kind.NEWS, "Notícias", "", 1, 0);
        assertEquals("DynamicBarState{NEWS, p=1, title='Notícias'}", s.toString());
    }

    @Test public void toStringComStack() {
        DynamicBarState s = new DynamicBarState(DynamicBarState.Kind.MUTED, "Áudio silenciado", "", 0, 2);
        assertEquals("DynamicBarState{MUTED, p=0, +2, title='Áudio silenciado'}", s.toString());
    }
}
