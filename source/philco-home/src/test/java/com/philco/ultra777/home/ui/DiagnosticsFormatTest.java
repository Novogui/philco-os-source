package com.philco.ultra777.home.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/** Testes JVM puros dos helpers de formatacao do painel de diagnostico. */
public class DiagnosticsFormatTest {

    @Test public void formatMbVirgulaDecimal() {
        assertEquals("1,0", DiagnosticsFormat.formatMb(1024L));
        assertEquals("0,5", DiagnosticsFormat.formatMb(512L));
        assertEquals("12,1", DiagnosticsFormat.formatMb(12345L));
        assertEquals("0,0", DiagnosticsFormat.formatMb(0L));
    }

    @Test public void sourceLabelRealtekConfirmados() {
        assertEquals("AR (27)", DiagnosticsFormat.sourceLabel(27));
        assertEquals("Cabo (1)", DiagnosticsFormat.sourceLabel(1));
        assertEquals("AV (5)", DiagnosticsFormat.sourceLabel(5));
        assertEquals("HDMI 1 (18)", DiagnosticsFormat.sourceLabel(18));
        assertEquals("HDMI 2 (17)", DiagnosticsFormat.sourceLabel(17));
    }

    @Test public void sourceLabelDesconhecidoENegativo() {
        assertEquals("Fonte 99 (99)", DiagnosticsFormat.sourceLabel(99));
        assertEquals("—", DiagnosticsFormat.sourceLabel(-1));
    }

    @Test public void formatIpLittleEndianEZero() {
        int ip = 192 + (168 << 8) + (0 << 16) + (71 << 24); // 192.168.0.71
        assertEquals("192.168.0.71", DiagnosticsFormat.formatIp(ip));
        assertEquals("—", DiagnosticsFormat.formatIp(0));
    }

    @Test public void sanitizeRemoveSeparadores() {
        // espaco, /, ?, ! removidos; a-z0-9 . _ - mantidos
        assertEquals("abcde.f", DiagnosticsFormat.sanitize("a b/c?d!e.f"));
        assertEquals("", DiagnosticsFormat.sanitize(null));
        assertEquals("ok-1_2.txt", DiagnosticsFormat.sanitize("ok-1_2.txt"));
        assertEquals("vazio se nada permitido", "", DiagnosticsFormat.sanitize("@#$"));
    }

    @Test public void formatUptimeCurtoELongo() {
        assertEquals("00:00", DiagnosticsFormat.formatUptime(0L));
        assertEquals("negativo vira 00:00", "00:00", DiagnosticsFormat.formatUptime(-5L));
        assertEquals("02:03", DiagnosticsFormat.formatUptime(2L * 3600000L + 3L * 60000L));
        long oneDayPlus = 24L * 3600000L + 2L * 3600000L + 3L * 60000L;
        assertEquals("1 d 02:03", DiagnosticsFormat.formatUptime(oneDayPlus));
    }

    @Test public void isSha256HexAceita64Hex() {
        assertTrue(DiagnosticsFormat.isSha256Hex("a5d9bc7ba432dd998df4349c1913dfdc70363bad58307ec1cc1ef40416d3a59c"));
        assertFalse(DiagnosticsFormat.isSha256Hex("short"));
        assertFalse(DiagnosticsFormat.isSha256Hex(null));
        // 64 chars mas com 'g' (nao-hex)
        char[] bad = new char[64]; Arrays.fill(bad, 'g');
        assertFalse(DiagnosticsFormat.isSha256Hex(new String(bad)));
    }

    @Test public void wrapHashDivideEmDois() {
        String hash = "a5d9bc7ba432dd998df4349c1913dfdc70363bad58307ec1cc1ef40416d3a59c";
        String[] parts = DiagnosticsFormat.wrapHash(hash);
        assertEquals(32, parts[0].length());
        assertEquals(32, parts[1].length());
        assertEquals(hash, parts[0] + parts[1]);
        String[] bad = DiagnosticsFormat.wrapHash("invalido");
        assertEquals("—", bad[0]);
        assertEquals("", bad[1]);
    }

    @Test public void safeFileNameSomenteCaracteresSeguros() {
        String name = DiagnosticsFormat.safeFileName(0L);
        assertTrue("prefiro diag-", name.startsWith("diag-"));
        assertTrue("sufixo .txt", name.endsWith(".txt"));
        // re-sanitizar e idempotente (nenhum caractere removivel sobrou)
        assertEquals(name, DiagnosticsFormat.sanitize(name));
    }
}