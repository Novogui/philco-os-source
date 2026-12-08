package com.philco.dynbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** [TVINPUT-HELPERS-01] Helpers puros extraidos de TvInputController. */
public class TvInputHelpersTest {

    // ---- known ----

    @Test public void known_true() {
        assertTrue(TvInputHelpers.known(27));
        assertTrue(TvInputHelpers.known(18));
        assertTrue(TvInputHelpers.known(17));
        assertTrue(TvInputHelpers.known(5));
        assertTrue(TvInputHelpers.known(-1));
    }

    @Test public void known_false() {
        assertFalse(TvInputHelpers.known(0));
        assertFalse(TvInputHelpers.known(999));
    }

    // ---- isValidIndex ----

    @Test public void isValidIndex_valid() {
        for (int i = 0; i < TvInputHelpers.inputCount(); i++) {
            assertTrue(TvInputHelpers.isValidIndex(i));
        }
    }

    @Test public void isValidIndex_invalid() {
        assertFalse(TvInputHelpers.isValidIndex(-1));
        assertFalse(TvInputHelpers.isValidIndex(100));
    }

    // ---- sourceIdForIndex ----

    @Test public void sourceIdForIndex_valid() {
        assertEquals(27, TvInputHelpers.sourceIdForIndex(0));
        assertEquals(18, TvInputHelpers.sourceIdForIndex(1));
        assertEquals(-1, TvInputHelpers.sourceIdForIndex(4));
    }

    @Test public void sourceIdForIndex_invalid() {
        assertEquals(-1, TvInputHelpers.sourceIdForIndex(-1));
        assertEquals(-1, TvInputHelpers.sourceIdForIndex(100));
    }

    // ---- indexForSourceId ----

    @Test public void indexForSourceId_found() {
        assertEquals(0, TvInputHelpers.indexForSourceId(27));
        assertEquals(4, TvInputHelpers.indexForSourceId(-1));
    }

    @Test public void indexForSourceId_notFound() {
        assertEquals(-1, TvInputHelpers.indexForSourceId(999));
    }

    // ---- isUsbIndex ----

    @Test public void isUsbIndex_true() {
        assertTrue(TvInputHelpers.isUsbIndex(4));
    }

    @Test public void isUsbIndex_false() {
        assertFalse(TvInputHelpers.isUsbIndex(0));
        assertFalse(TvInputHelpers.isUsbIndex(-1));
    }

    // ---- nameForIndex ----

    @Test public void nameForIndex_valid() {
        assertEquals("TV", TvInputHelpers.nameForIndex(0));
        assertEquals("USB", TvInputHelpers.nameForIndex(4));
    }

    @Test public void nameForIndex_invalid() {
        assertEquals(null, TvInputHelpers.nameForIndex(-1));
        assertEquals(null, TvInputHelpers.nameForIndex(100));
    }

    // ---- inputCount ----

    @Test public void inputCount() {
        assertEquals(5, TvInputHelpers.inputCount());
    }
}