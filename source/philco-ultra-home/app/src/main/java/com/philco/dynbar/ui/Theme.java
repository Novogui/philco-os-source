package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Typeface;

/**
 * Tokens visuais da Home — base 1280x720 (@720p da PH42F10DSGWAVA).
 *
 * Idioma: Apple TV (fundo cinematografico escuro, tipografia leve, foco com
 * anel branco) + Google TV (abas no topo, prateleiras de conteudo, cards
 * arredondados). Sem letterSpacing (API 21) e sem elevation (API 21): todo o
 * relevo e desenhado no Canvas.
 */
public final class Theme {

    public static final int W = 1280;
    public static final int H = 720;

    /** Fundo e superficies. */
    public static final int BG = 0xFF06070B;
    public static final int SURFACE = 0x1FFFFFFF;      // card em repouso
    public static final int SURFACE_FOCUS = 0x33FFFFFF; // card focado

    /** Texto. Alfas medidas: 55%/66% nao alcancam 4,5:1 sobre foto — piso 70%/80%. */
    public static final int TEXT = 0xFFF7F8FC;
    public static final int TEXT_MUTED = 0xCCF5F7FB;
    public static final int TEXT_FAINT = 0xB3F5F7FB;
    public static final int TEXT_ON_LIGHT = 0xFF0B0D12;

    /** Destaques. */
    public static final int RING = 0xFFFFFFFF;
    public static final int ACCENT = 0xFFFFD25E;

    /** Acentos do layout Ambiente (aurora.html): champagne, gelo, menta, rosa. */
    public static final int AMBER = 0xFFE8C97A;
    public static final int ICE = 0xFF7FD8E8;
    public static final int MINT = 0xFF70DCB2;
    public static final int ROSE = 0xFFF27A9D;

    /** Vidro (aurora.html .glass): preenchimento, fio de borda e brilho superior. */
    public static final int GLASS = 0x17FFFFFF;
    public static final int GLASS_LINE = 0x24FFFFFF;
    public static final int GLASS_HI = 0x33FFFFFF;

    /** Margens da grade de 1280x720. */
    public static final int PAD_X = 44;
    public static final int CONTENT_W = W - PAD_X * 2;

    /**
     * Tipografia (cacheadas: nunca criar Typeface em onDraw).
     * LIGHT continua do sistema (hierarquia do relogio grande); REG/MED/BOLD
     * sao Google Sans Flex (OFL) quando o asset existe (Theme.init).
     */
    public static Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    public static Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    public static Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    /**
     * Material Symbols Outlined (subset, Apache 2.0) — icones por codepoint PUA
     * (ligaduras nao funcionam na API 19). null = asset indisponivel: nenhum
     * icone e desenhado (nunca quebra).
     */
    public static volatile Typeface SYMBOLS;
    private static volatile boolean fontsReady;

    /** Idempotente; chamar 1x no onCreate ANTES de criar as views. */
    public static void init(Context context) {
        if (fontsReady) return;
        fontsReady = true;
        try {
            REG = Typeface.createFromAsset(context.getAssets(), "fonts/GoogleSansFlex-400.ttf");
            MED = Typeface.createFromAsset(context.getAssets(), "fonts/GoogleSansFlex-500.ttf");
            BOLD = Typeface.createFromAsset(context.getAssets(), "fonts/GoogleSansFlex-500.ttf");
            SYMBOLS = Typeface.createFromAsset(context.getAssets(), "fonts/MaterialSymbolsOutlined.ttf");
        } catch (Throwable ignored) {
            REG = Typeface.create("sans-serif", Typeface.NORMAL);
            MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            BOLD = Typeface.create("sans-serif", Typeface.BOLD);
            SYMBOLS = null;
        }
    }

    private Theme() { }
}