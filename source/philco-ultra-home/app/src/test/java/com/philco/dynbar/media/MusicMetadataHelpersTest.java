package com.philco.dynbar.media;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** [MUSIC-METADATA-HELPERS-01] Helpers puros extraidos de MusicActivity. */
public class MusicMetadataHelpersTest {

    // ---- normalize ----

    @Test public void normalize_basic() {
        assertEquals("cafe", MusicMetadataHelpers.normalize("Café"));
        assertEquals("hello world", MusicMetadataHelpers.normalize("  Hello World  "));
    }

    @Test public void normalize_null() {
        assertEquals("", MusicMetadataHelpers.normalize(null));
    }

    @Test public void normalize_empty() {
        assertEquals("", MusicMetadataHelpers.normalize(""));
        assertEquals("", MusicMetadataHelpers.normalize("   "));
    }

    // ---- isUnknown ----

    @Test public void isUnknown_nullAndEmpty() {
        assertTrue(MusicMetadataHelpers.isUnknown(null));
        assertTrue(MusicMetadataHelpers.isUnknown(""));
        assertTrue(MusicMetadataHelpers.isUnknown("   "));
    }

    @Test public void isUnknown_knownPlaceholders() {
        assertTrue(MusicMetadataHelpers.isUnknown("<unknown>"));
        assertTrue(MusicMetadataHelpers.isUnknown("unknown"));
        assertTrue(MusicMetadataHelpers.isUnknown("Artista desconhecido"));
        assertTrue(MusicMetadataHelpers.isUnknown("Faixa sem título"));
    }

    @Test public void isUnknown_valid() {
        assertFalse(MusicMetadataHelpers.isUnknown("Radiohead"));
        assertFalse(MusicMetadataHelpers.isUnknown("OK Computer"));
    }

    @Test public void isUnknown_caseInsensitive() {
        assertTrue(MusicMetadataHelpers.isUnknown("UNKNOWN"));
        assertTrue(MusicMetadataHelpers.isUnknown("  <Unknown>  "));
    }

    // ---- safeMetadata ----

    @Test public void safeMetadata_unknownReturnsEmpty() {
        assertEquals("", MusicMetadataHelpers.safeMetadata(null));
        assertEquals("", MusicMetadataHelpers.safeMetadata("<unknown>"));
        assertEquals("", MusicMetadataHelpers.safeMetadata("unknown"));
    }

    @Test public void safeMetadata_validReturnsTrimmed() {
        assertEquals("Radiohead", MusicMetadataHelpers.safeMetadata("  Radiohead  "));
    }

    // ---- stripArtistPrefix ----

    @Test public void stripArtistPrefix_removes() {
        assertEquals("Creep", MusicMetadataHelpers.stripArtistPrefix("Radiohead - Creep", "Radiohead"));
    }

    @Test public void stripArtistPrefix_noMatch() {
        assertEquals("Creep", MusicMetadataHelpers.stripArtistPrefix("Creep", "Radiohead"));
    }

    @Test public void stripArtistPrefix_unknownTitle() {
        assertEquals("<unknown>", MusicMetadataHelpers.stripArtistPrefix("<unknown>", "Radiohead"));
    }

    @Test public void stripArtistPrefix_nullTitle() {
        assertEquals("", MusicMetadataHelpers.stripArtistPrefix(null, "Radiohead"));
    }

    @Test public void stripArtistPrefix_caseInsensitive() {
        assertEquals("Creep", MusicMetadataHelpers.stripArtistPrefix("radiohead - Creep", "Radiohead"));
    }

    // ---- parseFilename ----

    @Test public void parseFilename_withSeparator() {
        String[] r = MusicMetadataHelpers.parseFilename("/music/Radiohead - Creep.mp3");
        assertEquals("Creep", r[0]);
        assertEquals("Radiohead", r[1]);
    }

    @Test public void parseFilename_noSeparator() {
        String[] r = MusicMetadataHelpers.parseFilename("/music/Creep.mp3");
        assertEquals("Creep", r[0]);
        assertEquals("", r[1]);
    }

    @Test public void parseFilename_null() {
        String[] r = MusicMetadataHelpers.parseFilename(null);
        assertEquals("", r[0]);
        assertEquals("", r[1]);
    }

    @Test public void parseFilename_empty() {
        String[] r = MusicMetadataHelpers.parseFilename("");
        assertEquals("", r[0]);
        assertEquals("", r[1]);
    }

    @Test public void parseFilename_variousExtensions() {
        String[] r = MusicMetadataHelpers.parseFilename("/music/Artist - Song.flac");
        assertEquals("Song", r[0]);
        assertEquals("Artist", r[1]);
    }

    // ---- padDirection ----

    @Test public void padDirection_left() {
        assertEquals(-1, MusicMetadataHelpers.padDirection(-1f, 0f));
        assertEquals(-1, MusicMetadataHelpers.padDirection(0f, -0.5f));
    }

    @Test public void padDirection_right() {
        assertEquals(1, MusicMetadataHelpers.padDirection(1f, 0f));
        assertEquals(1, MusicMetadataHelpers.padDirection(0f, 0.5f));
    }

    @Test public void padDirection_center() {
        assertEquals(0, MusicMetadataHelpers.padDirection(0f, 0f));
    }
}