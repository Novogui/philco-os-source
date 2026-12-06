package com.philco.dynbar.ui;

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
    public static final int SCRIM_TOP = 0x99060810;
    public static final int SCRIM_BOTTOM = 0xE606080F;

    /** Texto. */
    public static final int TEXT = 0xFFF7F8FC;
    public static final int TEXT_MUTED = 0xA8F5F7FB;
    public static final int TEXT_FAINT = 0x8CF5F7FB;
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

    /** Tipografia (cacheadas: nunca criar Typeface em onDraw). */
    public static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    public static final Typeface REG = Typeface.create("sans-serif", Typeface.NORMAL);
    public static final Typeface MED = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    private Theme() { }
}
