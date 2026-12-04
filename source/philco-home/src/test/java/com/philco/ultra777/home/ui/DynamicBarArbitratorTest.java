package com.philco.ultra777.home.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Testes JVM puros do arbitro de prioridades da Dynamic Bar (regras P0>P1>idle,
 * stack +N, TTL de P1). Automatiza o que o harness manual (32 checks) fazia.
 */
public class DynamicBarArbitratorTest {

    private static final long T0 = 1_000_000L;

    @Test public void vazioResolveIdle() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        DynamicBarState s = a.resolve(T0);
        assertEquals(DynamicBarState.Kind.IDLE, s.getKind());
        assertEquals(2, s.getPriority());
        assertEquals("PhilcoOS", s.getTitle());
    }

    @Test public void idleCustomizado() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.setIdle("Radio", "98 FM");
        DynamicBarState s = a.resolve(T0);
        assertEquals("Radio", s.getTitle());
        assertEquals("98 FM", s.getDetail());
    }

    @Test public void p1ExibidoComTituloEDetalhe() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(50), T0);
        DynamicBarState s = a.resolve(T0);
        assertEquals(DynamicBarState.Kind.VOLUME, s.getKind());
        assertEquals(1, s.getPriority());
        assertEquals("Volume", s.getTitle());
        assertEquals("50%", s.getDetail());
        assertEquals(1, a.transientCount());
    }

    @Test public void volumeLimita100() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(999), T0);
        assertEquals("100%", a.resolve(T0).getDetail());
    }

    @Test public void p0VenceP1EIdle() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(40), T0);
        a.post(DynamicBarEvent.muted(), T0);
        DynamicBarState s = a.resolve(T0);
        assertEquals(DynamicBarState.Kind.MUTED, s.getKind());
        assertEquals(0, s.getPriority());
    }

    @Test public void p0MaisRecenteNoTopoComStack() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.muted(), T0);
        a.post(DynamicBarEvent.wifiOff(), T0 + 10);
        DynamicBarState s = a.resolve(T0 + 10);
        assertEquals(DynamicBarState.Kind.WIFI_OFF, s.getKind()); // mais recente no topo
        assertTrue(s.hasStack());
        assertEquals(1, s.getStackedPersistent()); // 2 P0, 1 atras
        assertEquals(2, a.persistentCount());
    }

    @Test public void clearRemoveSoUmP0() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.muted(), T0);
        a.post(DynamicBarEvent.wifiOff(), T0 + 10);
        a.clear(DynamicBarEvent.Type.WIFI_OFF);
        DynamicBarState s = a.resolve(T0 + 20);
        assertEquals(DynamicBarState.Kind.MUTED, s.getKind()); // muted permaneceu
        assertFalse(s.hasStack());
        assertEquals(1, a.persistentCount());
    }

    @Test public void p1MesmoTipoSubstitui() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(30), T0);
        a.post(DynamicBarEvent.volume(80), T0 + 100);
        assertEquals(1, a.transientCount()); // um slot por tipo
        assertEquals("80%", a.resolve(T0 + 100).getDetail());
    }

    @Test public void p1NovoPorTempoDePostagem() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(30), T0);
        a.post(DynamicBarEvent.news("Manchete A"), T0 + 50);
        // track postado por ultimo (maior postedAt) vence
        a.post(DynamicBarEvent.track("Faixa X", true), T0 + 100);
        DynamicBarState s = a.resolve(T0 + 100);
        assertEquals(DynamicBarState.Kind.TRACK, s.getKind());
        assertEquals("Faixa X", s.getTitle());
        assertEquals("tocando", s.getDetail());
    }

    @Test public void p1ExpiraEVoltaProIdle() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(30), T0);
        assertEquals(DynamicBarState.Kind.VOLUME, a.resolve(T0 + 100).getKind());
        DynamicBarState expired = a.resolve(T0 + DynamicBarEvent.TTL_VOLUME_MS); // == ttl -> expirado
        assertEquals(DynamicBarState.Kind.IDLE, expired.getKind());
        assertEquals(0, a.transientCount()); // podado, nao reaparece
        assertEquals(-1L, a.nextExpiryAtMs(T0 + DynamicBarEvent.TTL_VOLUME_MS));
    }

    @Test public void p0NaoExpiraComTempo() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.muted(), T0);
        assertEquals(DynamicBarState.Kind.MUTED, a.resolve(T0 + 3600_000L).getKind());
        assertEquals(1, a.persistentCount());
    }

    @Test public void nextExpiryRetomaMaisProximo() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(30), T0);                 // expira em T0+1800
        a.post(DynamicBarEvent.news("X"), T0 + 100);            // expira em T0+100+3000
        assertEquals(T0 + DynamicBarEvent.TTL_VOLUME_MS, a.nextExpiryAtMs(T0 + 100));
        assertEquals(-1L, a.nextExpiryAtMs(T0 + 4000));         // tudo expirado
    }

    @Test public void clearTransientMantemP0() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.muted(), T0);
        a.post(DynamicBarEvent.volume(30), T0);
        a.clearTransient();
        assertEquals(0, a.transientCount());
        assertEquals(DynamicBarState.Kind.MUTED, a.resolve(T0 + 10).getKind());
    }

    @Test public void postNullIgnorado() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(null, T0);       // nao quebra
        a.clear(null);
        assertEquals(DynamicBarState.Kind.IDLE, a.resolve(T0).getKind());
    }

    @Test public void trackNovazio() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.track("", false), T0);
        DynamicBarState s = a.resolve(T0);
        assertEquals(DynamicBarState.Kind.TRACK, s.getKind());
        assertEquals("Música", s.getTitle()); // titulo vazio vira "Musica"
        assertEquals("pausada", s.getDetail());
    }
}