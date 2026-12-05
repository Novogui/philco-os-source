package com.philco.ultra777.home.source;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Testes JVM puros do mapeamento de rotulos das fontes Realtek (SourceMapper). */
public class SourceMapperTest {

    @Test public void labelsConhecidos() {
        assertEquals("TV a cabo", SourceMapper.label(1));
        assertEquals("AV", SourceMapper.label(5));
        assertEquals("HDMI 2", SourceMapper.label(17));
        assertEquals("HDMI 1", SourceMapper.label(18));
        assertEquals("TV aberta", SourceMapper.label(27));
    }

    @Test public void desconhecidoRetornaNull() {
        assertNull(SourceMapper.label(99));
        assertNull(SourceMapper.label(0));
        assertNull(SourceMapper.label(-1));
    }

    @Test public void fontePorGlifoConhecido() {
        assertEquals(27, SourceMapper.sourceForGlyph(1)); // ANTENNA -> TV aberta
        assertEquals(1,  SourceMapper.sourceForGlyph(2)); // RECEIVER -> TV a cabo
        assertEquals(5,  SourceMapper.sourceForGlyph(3)); // RCA -> AV
        assertEquals(18, SourceMapper.sourceForGlyph(4)); // HDMI1
        assertEquals(17, SourceMapper.sourceForGlyph(5)); // HDMI2
    }

    @Test public void glifoDesconhecidoNaoTemFonte() {
        assertEquals(0, SourceMapper.sourceForGlyph(0));
        assertEquals(0, SourceMapper.sourceForGlyph(9));
    }
}