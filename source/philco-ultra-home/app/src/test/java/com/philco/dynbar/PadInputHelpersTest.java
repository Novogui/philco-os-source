package com.philco.dynbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** [PAD-INPUT-HELPERS-01] Helpers puros extraidos de PadRawInput. */
public class PadInputHelpersTest {

    // ---- isGamepadName ----

    @Test public void isGamepadName_knownKeywords() {
        assertTrue(PadInputHelpers.isGamepadName("Xbox 360 Controller"));
        assertTrue(PadInputHelpers.isGamepadName("ShanWan Gamepad"));
        assertTrue(PadInputHelpers.isGamepadName("PLAYSTATION(R)3 Controller"));
        assertTrue(PadInputHelpers.isGamepadName("Wireless Controller"));
    }

    @Test public void isGamepadName_unknown() {
        assertFalse(PadInputHelpers.isGamepadName("Keyboard"));
        assertFalse(PadInputHelpers.isGamepadName("Mouse"));
        assertFalse(PadInputHelpers.isGamepadName(null));
        assertFalse(PadInputHelpers.isGamepadName(""));
    }

    @Test public void isGamepadName_caseInsensitive() {
        assertTrue(PadInputHelpers.isGamepadName("XBOX ONE"));
        assertTrue(PadInputHelpers.isGamepadName("gamepad"));
    }

    // ---- isSignedProfile ----

    @Test public void isSignedProfile_xbox() {
        assertTrue(PadInputHelpers.isSignedProfile("Xbox 360 Controller"));
        assertTrue(PadInputHelpers.isSignedProfile("Microsoft Xbox One"));
        assertTrue(PadInputHelpers.isSignedProfile("x-box wireless"));
    }

    @Test public void isSignedProfile_others() {
        assertFalse(PadInputHelpers.isSignedProfile("ShanWan Gamepad"));
        assertFalse(PadInputHelpers.isSignedProfile("PS3 Controller"));
        assertFalse(PadInputHelpers.isSignedProfile(null));
    }

    // ---- extractName ----

    @Test public void extractName_quoted() {
        assertEquals("ShanWan Gamepad", PadInputHelpers.extractName("N: Name=\"ShanWan Gamepad\""));
    }

    @Test public void extractName_noQuotes() {
        assertEquals("", PadInputHelpers.extractName("no quotes here"));
    }

    @Test public void extractName_null() {
        assertEquals("", PadInputHelpers.extractName(null));
    }

    @Test public void extractName_emptyQuotes() {
        assertEquals("", PadInputHelpers.extractName("N: Name=\"\""));
    }

    // ---- parseBitmap ----

    @Test public void parseBitmap_basic() {
        long[] w = PadInputHelpers.parseBitmap("B: KEY=ffff0000 00000001");
        assertEquals(2, w.length);
        assertEquals(0xffff0000L, w[0]);
        assertEquals(1L, w[1]);
    }

    @Test public void parseBitmap_noEquals() {
        assertEquals(0, PadInputHelpers.parseBitmap("no equals").length);
    }

    @Test public void parseBitmap_null() {
        assertEquals(0, PadInputHelpers.parseBitmap(null).length);
    }

    @Test public void parseBitmap_invalidHex() {
        long[] w = PadInputHelpers.parseBitmap("B: KEY=zzzz");
        assertEquals(1, w.length);
        assertEquals(0L, w[0]);
    }

    // ---- bitSet ----

    @Test public void bitSet_basic() {
        // printed[0]=high word (bits 32..63), printed[1]=low word (bits 0..31)
        long[] printed = new long[]{0x00000001L, 0x00000000L};
        // bit 32 is in the high word -> set
        assertTrue(PadInputHelpers.bitSet(printed, 32));
        // bit 0 is in the low word -> not set
        assertFalse(PadInputHelpers.bitSet(printed, 0));
    }

    @Test public void bitSet_nullOrEmpty() {
        assertFalse(PadInputHelpers.bitSet(null, 0));
        assertFalse(PadInputHelpers.bitSet(new long[0], 0));
    }

    @Test public void bitSet_outOfRange() {
        long[] printed = new long[]{0x1L};
        assertFalse(PadInputHelpers.bitSet(printed, 100));
        assertFalse(PadInputHelpers.bitSet(printed, -1));
    }

    // ---- isZeroWord ----

    @Test public void isZeroWord_zero() {
        long[] printed = new long[]{0x0L, 0x0L};
        assertTrue(PadInputHelpers.isZeroWord(printed, 0));
    }

    @Test public void isZeroWord_nonZero() {
        long[] printed = new long[]{0x0L, 0x1L};
        assertFalse(PadInputHelpers.isZeroWord(printed, 0));
    }

    @Test public void isZeroWord_nullOrEmpty() {
        assertTrue(PadInputHelpers.isZeroWord(null, 0));
        assertTrue(PadInputHelpers.isZeroWord(new long[0], 0));
    }

    // ---- isEmptyBitmap ----

    @Test public void isEmptyBitmap_allZero() {
        assertTrue(PadInputHelpers.isEmptyBitmap(new long[]{0, 0, 0}));
    }

    @Test public void isEmptyBitmap_hasValue() {
        assertFalse(PadInputHelpers.isEmptyBitmap(new long[]{0, 1, 0}));
    }

    @Test public void isEmptyBitmap_nullOrEmpty() {
        assertTrue(PadInputHelpers.isEmptyBitmap(null));
        assertTrue(PadInputHelpers.isEmptyBitmap(new long[0]));
    }

    // ---- axisDirection ----

    @Test public void axisDirection_hatLeft() {
        assertEquals(-1, PadInputHelpers.axisDirection(-1, 0, 128, 0));
    }

    @Test public void axisDirection_hatRight() {
        assertEquals(1, PadInputHelpers.axisDirection(1, 0, 128, 0));
    }

    @Test public void axisDirection_stickEnter() {
        assertEquals(1, PadInputHelpers.axisDirection(0, 100, 128, 0));
        assertEquals(-1, PadInputHelpers.axisDirection(0, -100, 128, 0));
    }

    @Test public void axisDirection_deadzone() {
        assertEquals(0, PadInputHelpers.axisDirection(0, 10, 128, 0));
    }

    @Test public void axisDirection_hysteresis() {
        // current=1, stick still in release zone (between release and deadzone)
        // should keep direction
        assertEquals(1, PadInputHelpers.axisDirection(0, 50, 128, 1));
    }

    @Test public void axisDirection_amplitudeZero() {
        // should not divide by zero
        assertEquals(0, PadInputHelpers.axisDirection(0, 0, 0, 0));
    }

    // ---- u16 ----

    @Test public void u16_basic() {
        byte[] b = new byte[]{(byte) 0x34, (byte) 0x12};
        assertEquals(0x1234, PadInputHelpers.u16(b, 0));
    }

    @Test public void u16_bounds() {
        assertEquals(0, PadInputHelpers.u16(null, 0));
        assertEquals(0, PadInputHelpers.u16(new byte[]{1}, 0));
        assertEquals(0, PadInputHelpers.u16(new byte[]{1, 2}, -1));
        assertEquals(0, PadInputHelpers.u16(new byte[]{1, 2}, 1));
    }

    // ---- s32 ----

    @Test public void s32_basic() {
        byte[] b = new byte[]{(byte) 0x78, (byte) 0x56, (byte) 0x34, (byte) 0x12};
        assertEquals(0x12345678, PadInputHelpers.s32(b, 0));
    }

    @Test public void s32_bounds() {
        assertEquals(0, PadInputHelpers.s32(null, 0));
        assertEquals(0, PadInputHelpers.s32(new byte[]{1, 2, 3}, 0));
        assertEquals(0, PadInputHelpers.s32(new byte[]{1, 2, 3, 4}, 1));
    }
}