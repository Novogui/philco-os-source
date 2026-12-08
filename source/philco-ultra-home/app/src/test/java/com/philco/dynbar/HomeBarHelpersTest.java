package com.philco.dynbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

/** [HOMEBAR-HELPERS-01] Helpers puros extraidos da logica de barra do HomeActivity. */
public class HomeBarHelpersTest {

    // ---- formatRemotePin ----

    @Test public void formatRemotePin_null() {
        assertEquals("------", HomeBarHelpers.formatRemotePin(null));
    }

    @Test public void formatRemotePin_empty() {
        assertEquals("------", HomeBarHelpers.formatRemotePin(""));
    }

    @Test public void formatRemotePin_value() {
        assertEquals("123456", HomeBarHelpers.formatRemotePin("123456"));
    }

    // ---- clampInputSource ----

    @Test public void clampInputSource_basic() {
        assertEquals(2, HomeBarHelpers.clampInputSource(2));
    }

    @Test public void clampInputSource_belowZero() {
        assertEquals(0, HomeBarHelpers.clampInputSource(-1));
    }

    @Test public void clampInputSource_above4() {
        assertEquals(4, HomeBarHelpers.clampInputSource(10));
    }

    // ---- formatIpAddress ----

    @Test public void formatIpAddress() {
        assertEquals("1.2.3.4", HomeBarHelpers.formatIpAddress(0x04030201));
    }

    // ---- cleanSsid / displaySsid ----

    @Test public void cleanSsid_quoted() {
        assertEquals("MyWifi", HomeBarHelpers.cleanSsid("\"MyWifi\""));
    }

    @Test public void cleanSsid_unquoted() {
        assertEquals("MyWifi", HomeBarHelpers.cleanSsid("MyWifi"));
    }

    @Test public void cleanSsid_null() {
        assertEquals(null, HomeBarHelpers.cleanSsid(null));
    }

    @Test public void displaySsid_null() {
        assertEquals("Wi-Fi conectado", HomeBarHelpers.displaySsid(null));
    }

    @Test public void displaySsid_empty() {
        assertEquals("Wi-Fi conectado", HomeBarHelpers.displaySsid(""));
    }

    @Test public void displaySsid_value() {
        assertEquals("MyWifi", HomeBarHelpers.displaySsid("\"MyWifi\""));
    }

    // ---- clampEqPreset ----

    @Test public void clampEqPreset_basic() {
        assertEquals(2, HomeBarHelpers.clampEqPreset(2));
    }

    @Test public void clampEqPreset_below() {
        assertEquals(0, HomeBarHelpers.clampEqPreset(-1));
    }

    @Test public void clampEqPreset_above() {
        assertEquals(3, HomeBarHelpers.clampEqPreset(5));
    }

    // ---- brightnessToPercent ----

    @Test public void brightnessToPercent() {
        assertEquals(85, HomeBarHelpers.brightnessToPercent(0.85f));
        assertEquals(0, HomeBarHelpers.brightnessToPercent(0f));
        assertEquals(100, HomeBarHelpers.brightnessToPercent(1.0f));
    }

    // ---- trackDelta ----

    @Test public void trackDelta_basic() {
        assertEquals(1, HomeBarHelpers.trackDelta(2, 1, 5));
    }

    @Test public void trackDelta_wrap() {
        assertEquals(4, HomeBarHelpers.trackDelta(0, 1, 5));
    }

    @Test public void trackDelta_zeroLen() {
        assertEquals(0, HomeBarHelpers.trackDelta(2, 1, 0));
    }

    // ---- shouldSkipPrevious ----

    @Test public void shouldSkipPrevious_true() {
        assertTrue(HomeBarHelpers.shouldSkipPrevious(4, 5));
    }

    @Test public void shouldSkipPrevious_false() {
        assertFalse(HomeBarHelpers.shouldSkipPrevious(1, 5));
    }

    @Test public void shouldSkipPrevious_singleTrack() {
        assertFalse(HomeBarHelpers.shouldSkipPrevious(0, 1));
    }

    // ---- remapKey / wasRemapped ----

    @Test public void remapKey_noMap() {
        assertEquals(10, HomeBarHelpers.remapKey(5, 10, null));
    }

    @Test public void remapKey_scanZero() {
        Map<Integer, Integer> map = new HashMap<>();
        map.put(5, 20);
        assertEquals(10, HomeBarHelpers.remapKey(0, 10, map));
    }

    @Test public void remapKey_remapped() {
        Map<Integer, Integer> map = new HashMap<>();
        map.put(5, 20);
        assertEquals(20, HomeBarHelpers.remapKey(5, 10, map));
    }

    @Test public void remapKey_sameKey() {
        Map<Integer, Integer> map = new HashMap<>();
        map.put(5, 10);
        assertEquals(10, HomeBarHelpers.remapKey(5, 10, map));
    }

    // ---- isGamepadNormalization ----

    @Test public void isGamepadNormalization_back314() {
        assertTrue(HomeBarHelpers.isGamepadNormalization(android.view.KeyEvent.KEYCODE_BACK, 314));
    }

    @Test public void isGamepadNormalization_buttonA304() {
        assertTrue(HomeBarHelpers.isGamepadNormalization(android.view.KeyEvent.KEYCODE_BUTTON_A, 304));
    }

    @Test public void isGamepadNormalization_false() {
        assertFalse(HomeBarHelpers.isGamepadNormalization(android.view.KeyEvent.KEYCODE_BACK, 100));
    }

    // ---- isIdleWakeKey ----

    @Test public void isIdleWakeKey() {
        assertTrue(HomeBarHelpers.isIdleWakeKey(android.view.KeyEvent.KEYCODE_DPAD_CENTER));
        assertTrue(HomeBarHelpers.isIdleWakeKey(android.view.KeyEvent.KEYCODE_ENTER));
        assertTrue(HomeBarHelpers.isIdleWakeKey(android.view.KeyEvent.KEYCODE_NUMPAD_ENTER));
        assertFalse(HomeBarHelpers.isIdleWakeKey(android.view.KeyEvent.KEYCODE_DPAD_UP));
    }

}