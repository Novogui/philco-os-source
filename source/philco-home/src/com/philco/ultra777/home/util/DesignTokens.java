package com.philco.ultra777.home.util;

import android.graphics.Typeface;

/**
 * [fiscal] Design tokens extraidos da MainActivity (Lote 1 da decomposicao).
 * Fonte unica para cores/tipografia da Home. Referenciados em MainActivity via
 * `import static ...DesignTokens.*`, entao nenhum call-site muda.
 */
public final class DesignTokens {

    private DesignTokens() { }

    // Paleta Glass & Aurora (prototipo HTML), adaptada para API 19 / 512 MB RAM.
    public static final int TOKEN_GOLD         = 0xFFD9B45E; // ouro principal
    public static final int TOKEN_GOLD_LIGHT   = 0xFFF2D68D; // ouro claro
    public static final int TOKEN_BG           = 0xFF080D11; // fundo escuro
    public static final int TOKEN_PANEL_FILL   = 0xFF12171D; // painel vidro escuro
    public static final int TOKEN_PANEL_STROKE = 0xFF3A424B; // borda painel
    public static final int TOKEN_MUTED        = 0xFFAEB2B6; // texto secundario
    public static final int TOKEN_CYAN         = 0xFF57D6D0; // destaque ciano
    public static final int TOKEN_GREEN        = 0xFF50D3A0; // destaque verde
    public static final int TOKEN_TEXT_WHITE   = 0xFFF5F3EE; // texto principal
    public static final int TOKEN_TEXT_DIM     = 0xFFB9C1CD; // texto suave
    public static final int TOKEN_FOCUS_RING   = 0xFFFFFFFF; // anel de foco D-pad

    public static final Typeface TYPE_DISPLAY       = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    public static final Typeface TYPE_DISPLAY_THIN  = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    public static final Typeface TYPE_DISPLAY_LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    // Peso do relogio/data: o Regular (nao Light) ficava legivel a 116sp.
    public static final Typeface TYPE_CLOCK_FACE    = Typeface.create("sans-serif", Typeface.NORMAL);
}