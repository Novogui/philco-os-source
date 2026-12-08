package com.philco.dynbar;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class DynamicBarHelpersTest {

    @Test public void modeForKey_mapsDigits() {
        assertEquals(DynamicBarModel.MODE_VOLUME, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_1));
        assertEquals(DynamicBarModel.MODE_WIFI, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_2));
        assertEquals(DynamicBarModel.MODE_MUSIC, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_3));
        assertEquals(DynamicBarModel.MODE_CLOCK, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_4));
        assertEquals(DynamicBarModel.MODE_MUTE, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_5));
        assertEquals(-1, DynamicBarHelpers.modeForKey(android.view.KeyEvent.KEYCODE_6));
    }

    @Test public void inputLabel_clamps() {
        assertEquals("TV (Antena)", DynamicBarHelpers.inputLabel(0));
        assertEquals("Cabo", DynamicBarHelpers.inputLabel(4));
        assertEquals("TV (Antena)", DynamicBarHelpers.inputLabel(-1));
        assertEquals("Cabo", DynamicBarHelpers.inputLabel(99));
    }

    @Test public void inputShortLabel_clamps() {
        assertEquals("TV", DynamicBarHelpers.inputShortLabel(0));
        assertEquals("CABO", DynamicBarHelpers.inputShortLabel(4));
        assertEquals("TV", DynamicBarHelpers.inputShortLabel(-5));
    }

    @Test public void eqLabel_clamps() {
        assertEquals("Filmes e TV", DynamicBarHelpers.eqLabel(0));
        assertEquals("Usuário", DynamicBarHelpers.eqLabel(3));
        assertEquals("Filmes e TV", DynamicBarHelpers.eqLabel(-1));
        assertEquals("Usuário", DynamicBarHelpers.eqLabel(10));
    }

    @Test public void eqShortLabel_clamps() {
        assertEquals("FILMES", DynamicBarHelpers.eqShortLabel(0));
        assertEquals("USER", DynamicBarHelpers.eqShortLabel(3));
    }

    @Test public void weatherLabel_formats() {
        assertEquals("Clima", DynamicBarHelpers.weatherLabel(null));
        assertEquals("Clima", DynamicBarHelpers.weatherLabel("  "));
        assertEquals("Clima · Joinville", DynamicBarHelpers.weatherLabel("Joinville"));
    }

    @Test public void hasWeather_checks() {
        assertFalse(DynamicBarHelpers.hasWeather(null, "desc"));
        assertFalse(DynamicBarHelpers.hasWeather("25", null));
        assertFalse(DynamicBarHelpers.hasWeather("", "desc"));
        assertTrue(DynamicBarHelpers.hasWeather("25°C", "Ensolarado"));
    }

    @Test public void weatherValue_formats() {
        assertEquals("Sem dados de clima", DynamicBarHelpers.weatherValue(null, null));
        assertEquals("25°C · Ensolarado", DynamicBarHelpers.weatherValue("25°C", "Ensolarado"));
    }

    @Test public void remoteLabel_formats() {
        assertEquals("Desligada", DynamicBarHelpers.remoteLabel(false, "1234"));
        assertEquals("Ativa", DynamicBarHelpers.remoteLabel(true, null));
        assertEquals("Ativa", DynamicBarHelpers.remoteLabel(true, ""));
        assertEquals("PIN 1234", DynamicBarHelpers.remoteLabel(true, "1234"));
    }

    @Test public void musicTrackDetail_handlesNull() {
        assertEquals(0L * 2L + 0, DynamicBarHelpers.musicTrackDetail(0, false, null));
    }

    @Test public void musicTrackDetail_computesHash() {
        DynamicBarModel.Track[] tracks = {new DynamicBarModel.Track("Song", "Artist", 180)};
        long detail = DynamicBarHelpers.musicTrackDetail(0, true, tracks);
        // playing=true => track*2+1 = 1
        assertTrue(detail > 0);
    }

    @Test public void nextTrackTitle_handlesEmpty() {
        assertEquals("", DynamicBarHelpers.nextTrackTitle(null, 0));
        assertEquals("", DynamicBarHelpers.nextTrackTitle(new DynamicBarModel.Track[0], 0));
    }

    @Test public void nextTrackTitle_returnsNext() {
        DynamicBarModel.Track[] tracks = {
            new DynamicBarModel.Track("A", "B", 30),
            new DynamicBarModel.Track("C", "D", 40)
        };
        assertEquals("C", DynamicBarHelpers.nextTrackTitle(tracks, 0));
        assertEquals("A", DynamicBarHelpers.nextTrackTitle(tracks, 1));
    }

    // ---- D-pad da barra: tabela de decisao (contrato de foco) ----
    // Regressao do bug do controle remoto (08/12/2026): ▲ e BACK precisam
    // devolver o foco para a Home; antes ▲ so recolhia a folha (consumindo a
    // tecla) e BACK era tecla morta — o usuario ficava preso na Dynamic Bar.

    @Test public void dpadAction_up_alwaysLeavesTheBar() {
        assertEquals(DynamicBarHelpers.DPAD_COLLAPSE_EXIT,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_UP, false, false));
        assertEquals(DynamicBarHelpers.DPAD_COLLAPSE_EXIT,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_UP, false, true));
    }

    @Test public void dpadAction_down_expandsWhenClosedAndLeavesWhenOpen() {
        assertEquals(DynamicBarHelpers.DPAD_EXPAND,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_DOWN, false, false));
        assertEquals(DynamicBarHelpers.DPAD_EXIT,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_DOWN, false, true));
    }

    @Test public void dpadAction_sides_cycleModesWhenClosed() {
        assertEquals(DynamicBarHelpers.DPAD_CYCLE_MODE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_LEFT, false, false));
        assertEquals(DynamicBarHelpers.DPAD_CYCLE_MODE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_RIGHT, false, false));
    }

    @Test public void dpadAction_sides_adjustValueWhenOpen() {
        assertEquals(DynamicBarHelpers.DPAD_ADJUST_VALUE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_LEFT, false, true));
        assertEquals(DynamicBarHelpers.DPAD_ADJUST_VALUE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_RIGHT, false, true));
    }

    @Test public void dpadAction_transport_movesFocusAndLeavesWithDown() {
        assertEquals(DynamicBarHelpers.DPAD_TRANSPORT_MOVE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_LEFT, true, true));
        assertEquals(DynamicBarHelpers.DPAD_TRANSPORT_MOVE,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_RIGHT, true, true));
        assertEquals(DynamicBarHelpers.DPAD_TRANSPORT_BACK,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_UP, true, true));
        assertEquals(DynamicBarHelpers.DPAD_EXIT,
                DynamicBarHelpers.dpadAction(DynamicBarHelpers.DIR_DOWN, true, true));
    }
}