package com.philco.ultra777.home.source;

/**
 * [fiscal] Rotulos e IDs das fontes Realtek (Java puro, sem Android, testavel).
 * IDs fixos do middleware Realtek validados nesta TV (DOC/AI_HANDOFF):
 * cabo=1, AV=5, HDMI2=17, HDMI1=18, TV aberta=27. IDs desconhecidos retornam null
 * (o chamador decide o fallback). Delegacao preserva o comportamento — SourceMapperTest.
 */
public final class SourceMapper {

    private SourceMapper() { }

    /** Rotulo pt-BR da fonte; {@code null} se o ID nao e conhecido. */
    public static String label(int source) {
        switch (source) {
            case 1:  return "TV a cabo";
            case 5:  return "AV";
            case 17: return "HDMI 2";
            case 18: return "HDMI 1";
            case 27: return "TV aberta";
            default: return null;
        }
    }

    /**
     * Fonte Realtek de um glifo do dock. Os IDs de glifo sao as constantes
     * package-private de TvGlyphView: ANTENNA=1, RECEIVER=2, RCA=3, HDMI1=4, HDMI2=5
     * (0/desconhecido = nenhuma fonte). Espelha o switch que era privado na MainActivity.
     */
    public static int sourceForGlyph(int glyph) {
        switch (glyph) {
            case 1: return 27; // ANTENNA  -> TV aberta
            case 2: return 1;  // RECEIVER -> TV a cabo
            case 3: return 5;  // RCA      -> AV
            case 4: return 18; // HDMI1
            case 5: return 17; // HDMI2
            default: return 0;
        }
    }
}