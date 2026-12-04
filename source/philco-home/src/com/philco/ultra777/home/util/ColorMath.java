package com.philco.ultra777.home.util;

/**
 * [fiscal] Matematica de cor PURA (sem android.graphics.Color), extraida da
 * MainActivity para ser testavel em JVM. Cada replica exatamente a semantica
 * anterior (color.argb/rgb/red/green/blue + truncamento por `(int)`), entao a
 * delegacao preserva o comportamento — verificado por ColorMathTest.
 */
public final class ColorMath {

    private ColorMath() { }

    /** Mistura rgba(b) em rgba(a) pelo fator t em [0,1] (era Color.argb blend). */
    public static int mix(int a, int b, float t) {
        return ((chan((a >> 24) & 0xFF, (b >> 24) & 0xFF, t) << 24)
                | (chan((a >> 16) & 0xFF, (b >> 16) & 0xFF, t) << 16)
                | (chan((a >> 8) & 0xFF, (b >> 8) & 0xFF, t) << 8)
                | chan(a & 0xFF, b & 0xFF, t));
    }

    /** Mistura fg->bg por amount, alpha forçado opaco (era Color.rgb blend). */
    public static int blendWeatherColor(int foreground, int background, float amount) {
        int r = chan((foreground >> 16) & 0xFF, (background >> 16) & 0xFF, amount);
        int g = chan((foreground >> 8) & 0xFF, (background >> 8) & 0xFF, amount);
        int b = chan(foreground & 0xFF, background & 0xFF, amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Escurece cada canal para 30% mantendo o matiz, alpha opaco. */
    public static int darkenOnWhite(int accent) {
        int r = (int) (((accent >> 16) & 0xFF) * 0.30f);
        int g = (int) (((accent >> 8) & 0xFF) * 0.30f);
        int b = (int) ((accent & 0xFF) * 0.30f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Canal individual: interpolacao linear com truncamento (int), como o original. */
    private static int chan(int a, int b, float t) {
        return (int) (a * (1f - t) + b * t);
    }
}