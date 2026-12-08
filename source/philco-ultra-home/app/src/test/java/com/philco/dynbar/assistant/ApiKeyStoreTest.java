package com.philco.dynbar.assistant;

import org.junit.Test;
import static org.junit.Assert.*;

public class ApiKeyStoreTest {

    // normalizeKeyLine
    @Test
    public void normalizeKeyLine_plainKey() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("gsk_abc123"));
    }

    @Test
    public void normalizeKeyLine_whitespaceAround() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("  gsk_abc123  "));
    }

    @Test
    public void normalizeKeyLine_trailingNewline() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("gsk_abc123\n"));
    }

    @Test
    public void normalizeKeyLine_withEquals() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("GROQ_KEY=gsk_abc123"));
    }

    @Test
    public void normalizeKeyLine_withEqualsAndSpaces() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("GROQ_KEY = gsk_abc123 "));
    }

    @Test
    public void normalizeKeyLine_leadingEquals() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("=gsk_abc123"));
    }

    @Test
    public void normalizeKeyLine_doubleQuotes() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("\"gsk_abc123\""));
    }

    @Test
    public void normalizeKeyLine_singleQuotes() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("'gsk_abc123'"));
    }

    @Test
    public void normalizeKeyLine_bomPrefix() {
        assertEquals("gsk_abc123", ApiKeyStore.normalizeKeyLine("\uFEFFgsk_abc123"));
    }

    @Test
    public void normalizeKeyLine_emptyString() {
        assertNull(ApiKeyStore.normalizeKeyLine(""));
    }

    @Test
    public void normalizeKeyLine_onlySpaces() {
        assertNull(ApiKeyStore.normalizeKeyLine("   "));
    }

    @Test
    public void normalizeKeyLine_onlyTabsNewlines() {
        assertNull(ApiKeyStore.normalizeKeyLine("\t\n"));
    }

    @Test
    public void normalizeKeyLine_nullInput() {
        assertNull(ApiKeyStore.normalizeKeyLine(null));
    }

    @Test
    public void normalizeKeyLine_internalSpace() {
        assertNull(ApiKeyStore.normalizeKeyLine("gsk abc"));
    }

    @Test
    public void normalizeKeyLine_internalTab() {
        assertNull(ApiKeyStore.normalizeKeyLine("gsk\tabc"));
    }

    @Test
    public void normalizeKeyLine_maxLength512() {
        StringBuilder sb = new StringBuilder(512);
        for (int i = 0; i < 512; i++) {
            sb.append('a');
        }
        String key512 = sb.toString();
        assertEquals(key512, ApiKeyStore.normalizeKeyLine(key512));
    }

    @Test
    public void normalizeKeyLine_overMaxLength513() {
        StringBuilder sb = new StringBuilder(513);
        for (int i = 0; i < 513; i++) {
            sb.append('a');
        }
        String key513 = sb.toString();
        assertNull(ApiKeyStore.normalizeKeyLine(key513));
    }

    // extractKeyFromFile
    @Test
    public void extractKeyFromFile_simple() {
        assertEquals("gsk_abc123", ApiKeyStore.extractKeyFromFile("gsk_abc123\n"));
    }

    @Test
    public void extractKeyFromFile_leadingBlankLines() {
        assertEquals("gsk_abc123", ApiKeyStore.extractKeyFromFile("\n\n  \ngsk_abc123\n"));
    }

    @Test
    public void extractKeyFromFile_withEqualsPrefix() {
        assertEquals("gsk_abc123", ApiKeyStore.extractKeyFromFile("GROQ_KEY=gsk_abc123\n"));
    }

    @Test
    public void extractKeyFromFile_onlyWhitespace() {
        assertNull(ApiKeyStore.extractKeyFromFile("   \n\t\n"));
    }

    @Test
    public void extractKeyFromFile_empty() {
        assertNull(ApiKeyStore.extractKeyFromFile(""));
    }

    @Test
    public void extractKeyFromFile_null() {
        assertNull(ApiKeyStore.extractKeyFromFile(null));
    }

    // pickMostRecentCandidate
    @Test
    public void pickMostRecentCandidate_secondNewer() {
        String[] names = new String[] { "philco_key.txt", "philco_key (2).txt" };
        long[] times = new long[] { 100, 200 };
        assertEquals("philco_key (2).txt", ApiKeyStore.pickMostRecentCandidate(names, times));
    }

    @Test
    public void pickMostRecentCandidate_firstNewer() {
        String[] names = new String[] { "philco_key.txt", "philco_key (2).txt" };
        long[] times = new long[] { 200, 100 };
        assertEquals("philco_key.txt", ApiKeyStore.pickMostRecentCandidate(names, times));
    }

    @Test
    public void pickMostRecentCandidate_tieHigherIndexWins() {
        String[] names = new String[] { "philco_key.txt", "philco_key (2).txt" };
        long[] times = new long[] { 100, 100 };
        assertEquals("philco_key (2).txt", ApiKeyStore.pickMostRecentCandidate(names, times));
    }

    @Test
    public void pickMostRecentCandidate_nullArray() {
        assertNull(ApiKeyStore.pickMostRecentCandidate(null, new long[] { 100 }));
        assertNull(ApiKeyStore.pickMostRecentCandidate(new String[] { "a.txt" }, null));
        assertNull(ApiKeyStore.pickMostRecentCandidate(null, null));
    }

    @Test
    public void pickMostRecentCandidate_emptyArray() {
        assertNull(ApiKeyStore.pickMostRecentCandidate(new String[0], new long[0]));
    }

    @Test
    public void pickMostRecentCandidate_mismatchedLengths() {
        assertNull(ApiKeyStore.pickMostRecentCandidate(new String[] { "a.txt", "b.txt" }, new long[] { 100 }));
    }

    // isKeyFileName
    @Test
    public void isKeyFileName_exactPrefixSuffix() {
        assertTrue(ApiKeyStore.isKeyFileName("philco_key.txt"));
    }

    @Test
    public void isKeyFileName_withNumberSuffix() {
        assertTrue(ApiKeyStore.isKeyFileName("philco_key (2).txt"));
        assertTrue(ApiKeyStore.isKeyFileName("philco_key (3).txt"));
    }

    @Test
    public void isKeyFileName_differentPrefix() {
        assertFalse(ApiKeyStore.isKeyFileName("chave.txt"));
    }

    @Test
    public void isKeyFileName_missingSuffix() {
        assertFalse(ApiKeyStore.isKeyFileName("philco_key"));
    }

    @Test
    public void isKeyFileName_wrongExtension() {
        assertFalse(ApiKeyStore.isKeyFileName("philco_keyX.txt"));
    }

    @Test
    public void isKeyFileName_emptyString() {
        assertFalse(ApiKeyStore.isKeyFileName(""));
    }

    @Test
    public void isKeyFileName_null() {
        assertFalse(ApiKeyStore.isKeyFileName(null));
    }
}