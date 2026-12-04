package com.philco.ultra777.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Testes JVM puros do classificador de RSSI (WifiSignal, package-private). */
public class WifiSignalTest {

    @Test public void disconnected() {
        WifiSignal s = WifiSignal.disconnected();
        assertFalse(s.connected);
        assertFalse(s.rssiAvailable);
        assertEquals(WifiSignal.RSSI_INVALID, s.rssiDbm);
        assertEquals(-1, s.bars);
        assertEquals("Sem Wi-Fi", s.label);
    }

    @Test public void unavailable() {
        WifiSignal s = WifiSignal.unavailable();
        assertTrue(s.connected);
        assertFalse(s.rssiAvailable);
        assertEquals(WifiSignal.RSSI_INVALID, s.rssiDbm);
        assertEquals(0, s.bars);
        assertEquals("Wi-Fi indisponível", s.label);
    }

    @Test public void rssiInvalidoCaiEmUnavailable() {
        assertEquals("Wi-Fi indisponível", WifiSignal.fromRssi(WifiSignal.RSSI_INVALID).label); // -127
        assertEquals("Wi-Fi indisponível", WifiSignal.fromRssi(-200).label); // < -127
        assertEquals("Wi-Fi indisponível", WifiSignal.fromRssi(5).label);    // > 0
    }

    @Test public void faixasDeSinal() {
        assertBars(WifiSignal.fromRssi(-60), 4, "Wi-Fi Forte", -60);
        assertBars(WifiSignal.fromRssi(-61), 3, "Wi-Fi Bom", -61);
        assertBars(WifiSignal.fromRssi(-67), 3, "Wi-Fi Bom", -67);
        assertBars(WifiSignal.fromRssi(-68), 2, "Wi-Fi Regular", -68);
        assertBars(WifiSignal.fromRssi(-75), 2, "Wi-Fi Regular", -75);
        assertBars(WifiSignal.fromRssi(-76), 1, "Wi-Fi Fraco", -76);
    }

    private static void assertBars(WifiSignal s, int bars, String label, int rssi) {
        assertTrue(s.connected);
        assertTrue(s.rssiAvailable);
        assertEquals(bars, s.bars);
        assertEquals(label, s.label);
        assertEquals(rssi, s.rssiDbm);
    }
}