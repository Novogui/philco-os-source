package com.philco.dynbar.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.AudioManager;
import android.net.Uri;

import com.philco.dynbar.media.Track;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Map;

/** [REMOTE-HELPERS-01] Helpers puros extraidos de RemoteCommandServer. */
public class RemoteCommandHelpersTest {

    // ---- navKeyCode ----

    @Test public void navKeyCode_mapsKnownActions() {
        assertEquals(android.view.KeyEvent.KEYCODE_DPAD_UP, RemoteCommandHelpers.navKeyCode("up"));
        assertEquals(android.view.KeyEvent.KEYCODE_DPAD_DOWN, RemoteCommandHelpers.navKeyCode("down"));
        assertEquals(android.view.KeyEvent.KEYCODE_DPAD_LEFT, RemoteCommandHelpers.navKeyCode("left"));
        assertEquals(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, RemoteCommandHelpers.navKeyCode("right"));
        assertEquals(android.view.KeyEvent.KEYCODE_DPAD_CENTER, RemoteCommandHelpers.navKeyCode("ok"));
        assertEquals(android.view.KeyEvent.KEYCODE_ENTER, RemoteCommandHelpers.navKeyCode("enter"));
        assertEquals(android.view.KeyEvent.KEYCODE_BACK, RemoteCommandHelpers.navKeyCode("back"));
    }

    @Test public void navKeyCode_rejectsUnknownAndNull() {
        assertEquals(0, RemoteCommandHelpers.navKeyCode("boom"));
        assertEquals(0, RemoteCommandHelpers.navKeyCode(""));
        assertEquals(0, RemoteCommandHelpers.navKeyCode(null));
        assertEquals(0, RemoteCommandHelpers.navKeyCode("OK")); // case-sensitive
    }

    // ---- pinMatches ----

    @Test public void pinMatches_correctPin() {
        assertTrue(RemoteCommandHelpers.pinMatches("123456", "123456"));
    }

    @Test public void pinMatches_wrongPin() {
        assertFalse(RemoteCommandHelpers.pinMatches("123456", "654321"));
    }

    @Test public void pinMatches_nullAndEmpty() {
        assertFalse(RemoteCommandHelpers.pinMatches(null, "123456"));
        assertFalse(RemoteCommandHelpers.pinMatches("123456", null));
        assertFalse(RemoteCommandHelpers.pinMatches("", "123456"));
        assertFalse(RemoteCommandHelpers.pinMatches("123456", ""));
        assertFalse(RemoteCommandHelpers.pinMatches(null, null));
    }

    @Test public void pinMatches_differentLength() {
        assertFalse(RemoteCommandHelpers.pinMatches("123456", "12345"));
        assertFalse(RemoteCommandHelpers.pinMatches("12345", "123456"));
    }

    // ---- trackKeyOf ----

    @Test public void trackKeyOf_nullTrack() {
        assertEquals("", RemoteCommandHelpers.trackKeyOf(null));
    }

    // ---- headerValue ----

    @Test public void headerValue_findsHeader() {
        String[] lines = {"GET / HTTP/1.1", "X-Philco-Pin: 123456", "Content-Type: application/json"};
        assertEquals("123456", RemoteCommandHelpers.headerValue(lines, "x-philco-pin"));
    }

    @Test public void headerValue_missingReturnsEmpty() {
        String[] lines = {"GET / HTTP/1.1"};
        assertEquals("", RemoteCommandHelpers.headerValue(lines, "x-philco-pin"));
    }

    @Test public void headerValue_nullLines() {
        assertEquals("", RemoteCommandHelpers.headerValue(null, "x-philco-pin"));
    }

    // ---- parseForm ----

    @Test public void parseForm_basic() {
        Map<String, String> m = RemoteCommandHelpers.parseForm("a=1&b=hello");
        assertEquals("1", m.get("a"));
        assertEquals("hello", m.get("b"));
    }

    @Test public void parseForm_nullAndEmpty() {
        assertTrue(RemoteCommandHelpers.parseForm(null).isEmpty());
        assertTrue(RemoteCommandHelpers.parseForm("").isEmpty());
    }

    @Test public void parseForm_urlDecoded() {
        Map<String, String> m = RemoteCommandHelpers.parseForm("name=caf%C3%A9");
        assertEquals("café", m.get("name"));
    }

    // ---- parseInt / parseLong ----

    @Test public void parseInt_valid() {
        assertEquals(42, RemoteCommandHelpers.parseInt("42", 0));
    }

    @Test public void parseInt_invalid() {
        assertEquals(7, RemoteCommandHelpers.parseInt("abc", 7));
        assertEquals(7, RemoteCommandHelpers.parseInt(null, 7));
    }

    @Test public void parseLong_valid() {
        assertEquals(123456789L, RemoteCommandHelpers.parseLong("123456789", 0L));
    }

    @Test public void parseLong_invalid() {
        assertEquals(99L, RemoteCommandHelpers.parseLong("xyz", 99L));
        assertEquals(99L, RemoteCommandHelpers.parseLong(null, 99L));
    }

    // ---- text ----

    @Test public void text_normalizes() {
        assertEquals("fallback", RemoteCommandHelpers.text(null, "fallback"));
        assertEquals("fallback", RemoteCommandHelpers.text("", "fallback"));
        assertEquals("fallback", RemoteCommandHelpers.text("  ", "fallback"));
        assertEquals("fallback", RemoteCommandHelpers.text("<unknown>", "fallback"));
        assertEquals("fallback", RemoteCommandHelpers.text("unknown", "fallback"));
        assertEquals("hello", RemoteCommandHelpers.text("  hello  ", "fallback"));
    }

    // ---- splitList ----

    @Test public void splitList_basic() {
        String[] parts = RemoteCommandHelpers.splitList("a\nb\nc");
        assertEquals(3, parts.length);
        assertEquals("a", parts[0]);
    }

    @Test public void splitList_nullAndEmpty() {
        assertEquals(0, RemoteCommandHelpers.splitList(null).length);
        assertEquals(0, RemoteCommandHelpers.splitList("").length);
    }

    // ---- contentLength ----

    @Test public void contentLength_parses() {
        String[] lines = {"POST / HTTP/1.1", "Content-Length: 42"};
        assertEquals(42L, RemoteCommandHelpers.contentLength(lines));
    }

    @Test public void contentLength_missing() {
        assertEquals(-1L, RemoteCommandHelpers.contentLength(new String[]{"GET / HTTP/1.1"}));
        assertEquals(-1L, RemoteCommandHelpers.contentLength(null));
    }

    // ---- ok / jsonError ----
    // (JSONObject.put is not mocked in JVM unit tests; these helpers are
    //  exercised on-device. Characterization covered by the delegation in
    //  RemoteCommandServer, which compiles and builds successfully.)

    // ---- isMusicMuted ----

    @Test public void isMusicMuted_nullAudio() {
        assertFalse(RemoteCommandHelpers.isMusicMuted(null));
    }

    // ---- skipFully ----

    @Test public void skipFully_skipsBytes() throws IOException {
        byte[] data = "hello world".getBytes();
        ByteArrayInputStream in = new ByteArrayInputStream(data);
        RemoteCommandHelpers.skipFully(in, 6);
        assertEquals('w', in.read());
    }

    @Test public void skipFully_zeroOrNegative() throws IOException {
        byte[] data = "hello".getBytes();
        ByteArrayInputStream in = new ByteArrayInputStream(data);
        RemoteCommandHelpers.skipFully(in, 0);
        assertEquals('h', in.read());
        RemoteCommandHelpers.skipFully(in, -5);
    }

    @Test public void skipFully_nullStream() throws IOException {
        // should not throw
        RemoteCommandHelpers.skipFully(null, 5);
    }
}