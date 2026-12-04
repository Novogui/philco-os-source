package com.philco.ultra777.home.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

/**
 * Testes JVM puros das factories de DynamicBarEvent: texto/tipo/prioridade de
 * cada evento, clamp de volume 0-100, titulo padrao de faixa, TTL nao-negativo
 * e a distincao P0 (persistente) x P1 (transitorio).
 */
public class DynamicBarEventTest {

    @Test public void mutedEhP0Persistente() {
        DynamicBarEvent e = DynamicBarEvent.muted();
        assertEquals(DynamicBarEvent.Type.MUTE, e.getType());
        assertEquals(DynamicBarEvent.PRIORITY_P0, e.getPriority());
        assertEquals("Áudio silenciado", e.getTitle());
        assertEquals("", e.getDetail());
        assertEquals(0L, e.getTtlMs());
        assertTrue(e.isPersistent());
    }

    @Test public void wifiOffEhP0Persistente() {
        DynamicBarEvent e = DynamicBarEvent.wifiOff();
        assertEquals(DynamicBarEvent.Type.WIFI_OFF, e.getType());
        assertEquals("Sem conexão Wi-Fi", e.getTitle());
        assertEquals(0L, e.getTtlMs());
        assertTrue(e.isPersistent());
    }

    @Test public void gamingEhP0Persistente() {
        DynamicBarEvent e = DynamicBarEvent.gaming();
        assertEquals(DynamicBarEvent.Type.GAMING, e.getType());
        assertEquals("GAMING · Moonlight", e.getTitle());
        assertEquals(0L, e.getTtlMs());
        assertTrue(e.isPersistent());
    }

    @Test public void transferEhP0Persistente() {
        DynamicBarEvent e = DynamicBarEvent.transfer();
        assertEquals(DynamicBarEvent.Type.TRANSFER, e.getType());
        assertEquals("Transferência Wi-Fi ativa", e.getTitle());
        assertEquals(0L, e.getTtlMs());
        assertTrue(e.isPersistent());
    }

    @Test public void remoteUsaPinComoDetalhe() {
        DynamicBarEvent e = DynamicBarEvent.remote("1234");
        assertEquals(DynamicBarEvent.Type.REMOTE, e.getType());
        assertEquals("Central remota", e.getTitle());
        assertEquals("1234", e.getDetail());
        assertTrue(e.isPersistent());
    }

    @Test public void remotePinNuloViraVazio() {
        DynamicBarEvent e = DynamicBarEvent.remote(null);
        assertEquals("", e.getDetail());
        assertEquals(0L, e.getTtlMs());
    }

    @Test public void volumeLimitaEmZero() {
        assertEquals("0%", DynamicBarEvent.volume(-1).getDetail());
        assertEquals("0%", DynamicBarEvent.volume(-999).getDetail());
        assertEquals("0%", DynamicBarEvent.volume(0).getDetail());
    }

    @Test public void volumePreservaIntervalo() {
        assertEquals("42%", DynamicBarEvent.volume(42).getDetail());
        assertEquals("100%", DynamicBarEvent.volume(100).getDetail());
    }

    @Test public void volumeLimitaEmCem() {
        assertEquals("100%", DynamicBarEvent.volume(101).getDetail());
        assertEquals("100%", DynamicBarEvent.volume(999).getDetail());
    }

    @Test public void volumeEhP1ComTtlProprio() {
        DynamicBarEvent e = DynamicBarEvent.volume(50);
        assertEquals(DynamicBarEvent.Type.VOLUME, e.getType());
        assertEquals(DynamicBarEvent.PRIORITY_P1, e.getPriority());
        assertEquals("Volume", e.getTitle());
        assertEquals(DynamicBarEvent.TTL_VOLUME_MS, e.getTtlMs());
        assertEquals(1800L, e.getTtlMs());
        assertFalse(e.isPersistent());
    }

    @Test public void trackTituloVazioOuNuloViraMusica() {
        assertEquals("Música", DynamicBarEvent.track(null, true).getTitle());
        assertEquals("Música", DynamicBarEvent.track("", false).getTitle());
        assertEquals("Faixa X", DynamicBarEvent.track("Faixa X", true).getTitle());
    }

    @Test public void trackDetalheSegueEstadoDeReproducao() {
        assertEquals("tocando", DynamicBarEvent.track("A", true).getDetail());
        assertEquals("pausada", DynamicBarEvent.track("A", false).getDetail());
    }

    @Test public void trackEhP1ComTtlProprio() {
        DynamicBarEvent e = DynamicBarEvent.track("A", true);
        assertEquals(DynamicBarEvent.Type.TRACK, e.getType());
        assertEquals(DynamicBarEvent.PRIORITY_P1, e.getPriority());
        assertEquals(2600L, e.getTtlMs());
        assertFalse(e.isPersistent());
    }

    @Test public void newsUsaMancheteComoDetalhe() {
        DynamicBarEvent e = DynamicBarEvent.news("Manchete A");
        assertEquals(DynamicBarEvent.Type.NEWS, e.getType());
        assertEquals("Notícias", e.getTitle());
        assertEquals("Manchete A", e.getDetail());
        assertEquals(3000L, e.getTtlMs());
        assertFalse(e.isPersistent());
    }

    @Test public void newsMancheteNulaViraVazio() {
        assertEquals("", DynamicBarEvent.news(null).getDetail());
    }

    @Test public void construtorTipoNuloRejeitado() {
        try {
            new DynamicBarEvent(null, DynamicBarEvent.PRIORITY_P0, "T", "D", 0L);
            fail("esperava IllegalArgumentException para type == null");
        } catch (IllegalArgumentException expected) {
            // ok
        }
    }

    @Test public void construtorTtlNegativoViraZero() {
        DynamicBarEvent e = new DynamicBarEvent(
                DynamicBarEvent.Type.NEWS, DynamicBarEvent.PRIORITY_P1, "T", "D", -500L);
        assertEquals(0L, e.getTtlMs());
    }

    @Test public void construtorTituloEDetalheNulosViramVazio() {
        DynamicBarEvent e = new DynamicBarEvent(
                DynamicBarEvent.Type.VOLUME, DynamicBarEvent.PRIORITY_P1, null, null, 100L);
        assertEquals("", e.getTitle());
        assertEquals("", e.getDetail());
    }

    @Test public void persistenciaDependeSoDaPrioridade() {
        // P0 mesmo com ttl > 0 continua persistente (o dono e quem limpa).
        DynamicBarEvent p0 = new DynamicBarEvent(
                DynamicBarEvent.Type.MUTE, DynamicBarEvent.PRIORITY_P0, "T", "D", 123L);
        assertTrue(p0.isPersistent());
        // P1 nunca e persistente, mesmo sendo um tipo normalmente P0.
        DynamicBarEvent p1 = new DynamicBarEvent(
                DynamicBarEvent.Type.MUTE, DynamicBarEvent.PRIORITY_P1, "T", "D", 123L);
        assertFalse(p1.isPersistent());
    }
}
