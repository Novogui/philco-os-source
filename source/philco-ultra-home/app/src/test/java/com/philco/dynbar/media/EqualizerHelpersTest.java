package com.philco.dynbar.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** [EQ-HELPERS-01] Helpers puros extraidos de EqualizerPanel. */
public class EqualizerHelpersTest {

    // ---- stepsForRepeat ----

    @Test public void stepsForRepeat_basic() {
        assertEquals(1, EqualizerHelpers.stepsForRepeat(0));
        assertEquals(1, EqualizerHelpers.stepsForRepeat(3));
        assertEquals(2, EqualizerHelpers.stepsForRepeat(4));
        assertEquals(2, EqualizerHelpers.stepsForRepeat(7));
        assertEquals(3, EqualizerHelpers.stepsForRepeat(8));
        assertEquals(3, EqualizerHelpers.stepsForRepeat(20));
    }

    // ---- clampTone ----

    @Test public void clampTone_basic() {
        assertEquals(50, EqualizerHelpers.clampTone(50));
    }

    @Test public void clampTone_belowZero() {
        assertEquals(0, EqualizerHelpers.clampTone(-5));
    }

    @Test public void clampTone_above100() {
        assertEquals(100, EqualizerHelpers.clampTone(150));
    }

    // ---- directionFor ----

    @Test public void directionFor_right() {
        assertEquals(1, EqualizerHelpers.directionFor(android.view.KeyEvent.KEYCODE_DPAD_RIGHT));
    }

    @Test public void directionFor_left() {
        assertEquals(-1, EqualizerHelpers.directionFor(android.view.KeyEvent.KEYCODE_DPAD_LEFT));
    }

    @Test public void directionFor_other() {
        assertEquals(0, EqualizerHelpers.directionFor(android.view.KeyEvent.KEYCODE_DPAD_UP));
    }

    // ---- indexOfPreset ----

    @Test public void indexOfPreset_found() {
        String[] ids = {"a", "b", "c"};
        assertEquals(1, EqualizerHelpers.indexOfPreset("b", ids));
    }

    @Test public void indexOfPreset_notFound() {
        String[] ids = {"a", "b", "c"};
        assertEquals(-1, EqualizerHelpers.indexOfPreset("z", ids));
    }

    @Test public void indexOfPreset_null() {
        assertEquals(-1, EqualizerHelpers.indexOfPreset(null, new String[]{"a"}));
        assertEquals(-1, EqualizerHelpers.indexOfPreset("a", null));
    }

    // ---- nextPresetId ----

    @Test public void nextPresetId_basic() {
        String[] ids = {"a", "b", "c"};
        assertEquals("b", EqualizerHelpers.nextPresetId("a", ids));
        assertEquals("c", EqualizerHelpers.nextPresetId("b", ids));
        assertEquals("a", EqualizerHelpers.nextPresetId("c", ids));
    }

    @Test public void nextPresetId_notFound() {
        String[] ids = {"a", "b", "c"};
        // index=-1, next = (-1+1+3)%3 = 0 -> "a"
        assertEquals("a", EqualizerHelpers.nextPresetId("z", ids));
    }

    @Test public void nextPresetId_nullOrEmpty() {
        assertEquals(null, EqualizerHelpers.nextPresetId("a", null));
        assertEquals(null, EqualizerHelpers.nextPresetId("a", new String[0]));
    }

    // ---- adjustValue ----

    @Test public void adjustValue_basic() {
        assertEquals(51, EqualizerHelpers.adjustValue(50, 1, 0));
        assertEquals(49, EqualizerHelpers.adjustValue(50, -1, 0));
    }

    @Test public void adjustValue_clamp() {
        assertEquals(100, EqualizerHelpers.adjustValue(99, 1, 0));
        assertEquals(0, EqualizerHelpers.adjustValue(1, -1, 0));
    }

    @Test public void adjustValue_repeat() {
        assertEquals(52, EqualizerHelpers.adjustValue(50, 1, 4));
    }

    // ---- isUserPreset ----

    @Test public void isUserPreset_true() {
        assertTrue(EqualizerHelpers.isUserPreset("user:foo"));
    }

    @Test public void isUserPreset_false() {
        assertFalse(EqualizerHelpers.isUserPreset("preset1"));
        assertFalse(EqualizerHelpers.isUserPreset(null));
    }
}