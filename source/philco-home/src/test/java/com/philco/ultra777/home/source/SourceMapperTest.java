package com.philco.ultra777.home.source;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Testes JVM puros do mapeamento de rótulos das fontes Realtek (SourceMapper). */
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
}