package com.philco.dynbar.remote;

import static org.junit.Assert.assertEquals;

import android.view.KeyEvent;

import org.junit.Test;

/** [REMOTE-NAV-01] Mapeamento acao da Central Remota -> keycode. */
public class RemoteCommandServerNavTest {

    @Test public void mapsKnownActions() {
        assertEquals(KeyEvent.KEYCODE_DPAD_UP, RemoteCommandHelpers.navKeyCode("up"));
        assertEquals(KeyEvent.KEYCODE_DPAD_DOWN, RemoteCommandHelpers.navKeyCode("down"));
        assertEquals(KeyEvent.KEYCODE_DPAD_LEFT, RemoteCommandHelpers.navKeyCode("left"));
        assertEquals(KeyEvent.KEYCODE_DPAD_RIGHT, RemoteCommandHelpers.navKeyCode("right"));
        assertEquals(KeyEvent.KEYCODE_DPAD_CENTER, RemoteCommandHelpers.navKeyCode("ok"));
        assertEquals(KeyEvent.KEYCODE_ENTER, RemoteCommandHelpers.navKeyCode("enter"));
        assertEquals(KeyEvent.KEYCODE_BACK, RemoteCommandHelpers.navKeyCode("back"));
    }

    @Test public void rejectsUnknownActions() {
        assertEquals(0, RemoteCommandHelpers.navKeyCode("boom"));
        assertEquals(0, RemoteCommandHelpers.navKeyCode(""));
        assertEquals(0, RemoteCommandHelpers.navKeyCode(null));
        assertEquals(0, RemoteCommandHelpers.navKeyCode("OK"));   // case-sensitive de proposito
    }
}
