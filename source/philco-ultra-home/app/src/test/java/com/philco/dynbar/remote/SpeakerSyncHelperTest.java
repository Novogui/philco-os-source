package com.philco.dynbar.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

/** Testes JVM puros do helper da rede de speakers (Range 206, MIME e TTL). */
public class SpeakerSyncHelperTest {

    @Test public void rangeFullAndOpenEnded() {
        SpeakerSyncHelper.ByteRange full = SpeakerSyncHelper.parseRange(null, 1000L);
        assertTrue(full.valid);
        assertEquals(0L, full.start);
        assertEquals(999L, full.end);

        SpeakerSyncHelper.ByteRange open = SpeakerSyncHelper.parseRange("bytes=250-", 1000L);
        assertTrue(open.valid);
        assertEquals(250L, open.start);
        assertEquals(999L, open.end);
    }

    @Test public void rangeClosedSuffixAndClamp() {
        SpeakerSyncHelper.ByteRange closed = SpeakerSyncHelper.parseRange("bytes=100-199", 1000L);
        assertTrue(closed.valid);
        assertEquals(100L, closed.start);
        assertEquals(199L, closed.end);

        SpeakerSyncHelper.ByteRange clamped = SpeakerSyncHelper.parseRange("bytes=800-5000", 1000L);
        assertTrue(clamped.valid);
        assertEquals(800L, clamped.start);
        assertEquals(999L, clamped.end);

        SpeakerSyncHelper.ByteRange suffix = SpeakerSyncHelper.parseRange("bytes=-120", 1000L);
        assertTrue(suffix.valid);
        assertEquals(880L, suffix.start);
        assertEquals(999L, suffix.end);
    }

    @Test public void rangeInvalidCases() {
        assertFalse(SpeakerSyncHelper.parseRange("bytes=1000-", 1000L).valid);
        assertFalse(SpeakerSyncHelper.parseRange("bytes=500-100", 1000L).valid);
        assertFalse(SpeakerSyncHelper.parseRange("items=0-10", 1000L).valid);
        assertFalse(SpeakerSyncHelper.parseRange("bytes=abc-def", 1000L).valid);
        assertFalse(SpeakerSyncHelper.parseRange("bytes=0-10", 0L).valid);
    }

    @Test public void mimeMappingAndNameSanitization() {
        assertEquals("audio/mpeg", SpeakerSyncHelper.mimeForName("/sdcard/Music/song.mp3"));
        assertEquals("audio/mp4", SpeakerSyncHelper.mimeForName("track.M4A"));
        assertEquals("audio/ogg", SpeakerSyncHelper.mimeForName("track.opus"));
        assertEquals("audio/flac", SpeakerSyncHelper.mimeForName("track.flac"));
        assertEquals("Speaker", SpeakerSyncHelper.cleanSpeakerName("  \n\t "));
        assertEquals(24, SpeakerSyncHelper.cleanSpeakerName("123456789012345678901234567890").length());
    }

    @Test public void speakerRegistryTtlAndRemoval() {
        SpeakerSyncHelper helper = new SpeakerSyncHelper();
        helper.touch("s1", "Celular", "192.168.0.10", 1000L, 12);
        helper.touch("s2", "Notebook", "192.168.0.11", 5000L, -5);
        assertEquals(2, helper.count(6000L));

        // s1 expira apos > 8000ms sem heartbeat (1000 + 8000 < 9500)
        List<SpeakerSyncHelper.Speaker> active = helper.snapshot(9500L);
        assertEquals(1, active.size());
        assertEquals("s2", active.get(0).id);

        helper.remove("s2", 9600L);
        assertEquals(0, helper.count(9600L));
    }
}
