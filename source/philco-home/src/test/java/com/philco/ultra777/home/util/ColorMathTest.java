package com.philco.ultra777.home.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Testes JVM puros da matematica de cor extraida da MainActivity (Lote 1 da
 * decomposicao). Valores esperados calculados a mao e conferidos com a
 * semantica antiga (Color.argb/rgb + truncamento `(int)`).
 */
public class ColorMathTest {

    @Test public void mixExtremosMantemACor() {
        int c = 0x12345678;
        assertEquals(c, ColorMath.mix(c, 0x00000000, 0f)); // t=0 -> a
        assertEquals(0x00000000, ColorMath.mix(c, 0x00000000, 1f)); // t=1 -> b
    }

    @Test public void mixPretoBrancoNoMeio() {
        // cada canal: (int)(0*0.5 + 255*0.5) = 127 (0x7F); alpha 255
        assertEquals(0xFF7F7F7F, ColorMath.mix(0xFF000000, 0xFFFFFFFF, 0.5f));
    }

    @Test public void mixQuarto() {
        // (int)(255*0.25 + 0*0.75) = 63 = 0x3F
        assertEquals(0xFF3F3F3F, ColorMath.blendWeatherColor(0xFF000000, 0xFFFFFFFF, 0.25f));
    }

    @Test public void mixPorCanalIndependente() {
        // alpha de a=255,b=127 -> 0xBF; rgb de a=0,b=255 -> 0x7F (independentes)
        int a = 0xFF000000, b = 0x7FFFFFFF;
        int mid = ColorMath.mix(a, b, 0.5f);
        assertEquals(0xBF, (mid >> 24) & 0xFF);
        assertEquals(0x7F, (mid >> 16) & 0xFF);
        assertEquals(0x7F, (mid >> 8) & 0xFF);
        assertEquals(0x7F, mid & 0xFF);
    }

    @Test public void darkenOnWhite() {
        // 100*0.30=30(0x1E)  170*0.30=51(0x33)  255*0.30=76(0x4C)
        assertEquals(0xFF1E334C, ColorMath.darkenOnWhite(0xFF64AAFF));
    }

    @Test public void darkenDoZeroFicaZero() {
        assertEquals(0xFF000000, ColorMath.darkenOnWhite(0xFF000000));
    }

    @Test public void blendForcaAlphaOpaco() {
        int r = ColorMath.blendWeatherColor(0x80000000, 0x00FFFFFF, 1f); // t=1 -> bg, alpha forcado FF
        assertEquals(0xFF, (r >> 24) & 0xFF);
    }
}