package com.philco.ultra777.home.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Testes JVM puros do WeatherFormatter (Lote 2: logica de clima extraida da
 * MainActivity). Sem Android. Fixam a semantica para que a delegacao na
 * MainActivity nao regresse.
 */
public class WeatherFormatterTest {

    @Test public void describeWeatherCodigos() {
        assertEquals("Céu limpo", WeatherFormatter.describeWeather(0));
        assertEquals("Predomínio de sol", WeatherFormatter.describeWeather(1));
        assertEquals("Parcialmente nublado", WeatherFormatter.describeWeather(2));
        assertEquals("Nublado", WeatherFormatter.describeWeather(3));
        assertEquals("Neblina", WeatherFormatter.describeWeather(45));
        assertEquals("Neblina", WeatherFormatter.describeWeather(48));
        assertEquals("Garoa", WeatherFormatter.describeWeather(55));      // 51..57
        assertEquals("Chuva", WeatherFormatter.describeWeather(63));      // 61..67
        assertEquals("Neve", WeatherFormatter.describeWeather(75));       // 71..77
        assertEquals("Pancadas de chuva", WeatherFormatter.describeWeather(81)); // 80..82
        assertEquals("Neve", WeatherFormatter.describeWeather(85));       // 85..86
        assertEquals("Neve", WeatherFormatter.describeWeather(86));
        assertEquals("Trovoadas", WeatherFormatter.describeWeather(95));  // >=95
        assertEquals("Trovoadas", WeatherFormatter.describeWeather(120)); // 120 tambem >=95
        assertEquals("Condição variável", WeatherFormatter.describeWeather(5));
        assertEquals("Condição variável", WeatherFormatter.describeWeather(4));
    }

    @Test public void compactCityName() {
        assertEquals("Joinville", WeatherFormatter.compactCityName("Joinville, SC", "Padrao"));
        assertEquals("Joinville", WeatherFormatter.compactCityName("Joinville", "Padrao"));
        assertEquals("São Paulo", WeatherFormatter.compactCityName("São Paulo, BR", "Padrao"));
        assertEquals("A", WeatherFormatter.compactCityName("A, B, C", "Padrao"));
        assertEquals("Joinville", WeatherFormatter.compactCityName("  Joinville  ,  SC  ", "Padrao")); // trim
        assertEquals("Padrao", WeatherFormatter.compactCityName(null, "Padrao"));
        assertEquals("Padrao", WeatherFormatter.compactCityName("", "Padrao"));
    }

    @Test public void cardDescription() {
        assertEquals("Clima em Joinville: 24°C, Parcialmente nublado. OK atualiza; pressione e segure para trocar a cidade.",
                WeatherFormatter.cardDescription("Joinville", "24°C", "Parcialmente nublado"));
    }

    @Test public void dayGlyph() {
        assertEquals(WeatherFormatter.Glyph.SUNNY, WeatherFormatter.dayGlyph(0));
        assertEquals(WeatherFormatter.Glyph.PARTLY_CLOUDY, WeatherFormatter.dayGlyph(1));
        assertEquals(WeatherFormatter.Glyph.PARTLY_CLOUDY, WeatherFormatter.dayGlyph(2));
        assertEquals(WeatherFormatter.Glyph.FOGGY, WeatherFormatter.dayGlyph(45));
        assertEquals(WeatherFormatter.Glyph.FOGGY, WeatherFormatter.dayGlyph(48));
        assertEquals(WeatherFormatter.Glyph.SNOWY, WeatherFormatter.dayGlyph(75));
        assertEquals(WeatherFormatter.Glyph.SNOWY, WeatherFormatter.dayGlyph(85));
        assertEquals(WeatherFormatter.Glyph.THUNDERSTORM, WeatherFormatter.dayGlyph(95));
        assertEquals(WeatherFormatter.Glyph.RAINY, WeatherFormatter.dayGlyph(63));
        assertEquals(WeatherFormatter.Glyph.RAINY, WeatherFormatter.dayGlyph(81));
        assertEquals(WeatherFormatter.Glyph.CLOUDY, WeatherFormatter.dayGlyph(3));
        assertEquals(WeatherFormatter.Glyph.CLOUDY, WeatherFormatter.dayGlyph(10)); // default
    }

    @Test public void nightGlyph() {
        assertEquals(WeatherFormatter.Glyph.CLOUDY, WeatherFormatter.nightGlyph(0));  // sem lua diurna
        assertEquals(WeatherFormatter.Glyph.CLOUDY, WeatherFormatter.nightGlyph(2));
        assertEquals(WeatherFormatter.Glyph.FOGGY, WeatherFormatter.nightGlyph(45));
        assertEquals(WeatherFormatter.Glyph.SNOWY, WeatherFormatter.nightGlyph(75));
        assertEquals(WeatherFormatter.Glyph.THUNDERSTORM, WeatherFormatter.nightGlyph(95));
        assertEquals(WeatherFormatter.Glyph.RAINY, WeatherFormatter.nightGlyph(63));
    }

    @Test public void isMoonGlyph() {
        assertTrue(WeatherFormatter.isMoonGlyph(0, true));   // noite ceu limpo
        assertTrue(WeatherFormatter.isMoonGlyph(1, true));   // noite parcial
        assertFalse(WeatherFormatter.isMoonGlyph(0, false)); // dia
        assertFalse(WeatherFormatter.isMoonGlyph(2, true));  // noite nublado -> nao lua
        assertFalse(WeatherFormatter.isMoonGlyph(3, true));
    }

    @Test public void isNight() {
        assertTrue(WeatherFormatter.isNight(0, -1));   // is_day=0 -> noite sempre
        assertTrue(WeatherFormatter.isNight(0, 12));
        assertFalse(WeatherFormatter.isNight(1, 23));  // is_day=1 -> dia sempre
        // flag desconhecida (provedor nao respondeu): janela 06-18
        assertTrue(WeatherFormatter.isNight(-1, 3));
        assertTrue(WeatherFormatter.isNight(-1, 23));
        assertFalse(WeatherFormatter.isNight(-1, 6));   // 6h = dia
        assertFalse(WeatherFormatter.isNight(-1, 17));  // 17h = dia
        assertTrue(WeatherFormatter.isNight(-1, 18));  // 18h = noite
    }

    @Test public void moonSizePx() {
        assertEquals(26, WeatherFormatter.moonSizePx(0, 26));  // <=0 usa fallback
        assertEquals(26, WeatherFormatter.moonSizePx(-4, 26));
        assertEquals(40, WeatherFormatter.moonSizePx(40, 26));
    }

    @Test public void invariantesParaTodaFaixaDeCodigos() {
        // Nenhum codigo WMO pode devolver null/vazio (travaria o painel). Espelha os
        // 787 checks de equivalencia do arquiteto, agora como rede de regressao.
        for (int code = -10; code <= 130; code++) {
            String desc = WeatherFormatter.describeWeather(code);
            assertNotNull("describeWeather " + code, desc);
            assertTrue("describeWeather nao-vazio " + code, desc.length() > 0);
            assertNotNull("dayGlyph " + code, WeatherFormatter.dayGlyph(code));
            assertNotNull("nightGlyph " + code, WeatherFormatter.nightGlyph(code));
        }
        // Lua so a noite e so em ceu limpo/parcial: de dia nunca.
        for (int code = -10; code <= 130; code++) {
            assertFalse("sem lua de dia " + code, WeatherFormatter.isMoonGlyph(code, false));
        }
        // Flag is_day do provedor ignora a hora local inteiramente.
        for (int h = 0; h < 24; h++) {
            assertTrue("is_day=0 -> noite h=" + h, WeatherFormatter.isNight(0, h));
            assertFalse("is_day=1 -> dia h=" + h, WeatherFormatter.isNight(1, h));
        }
    }
}