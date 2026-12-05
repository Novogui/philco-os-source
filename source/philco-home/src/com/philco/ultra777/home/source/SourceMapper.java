package com.philco.ultra777.home.source;

/**
 * [fiscal] Rótulos das fontes Realtek (Java puro, sem Android, testavel).
 * IDs fixos do middleware Realtek validados nesta TV (DOC/AI_HANDOFF):
 * cabo=1, AV=5, HDMI2=17, HDMI1=18, TV aberta=27. IDs desconhecidos retornam null
 * (o chamador decide o fallback). Delegação preserva o comportamento — SourceMapperTest.
 */
public final class SourceMapper {

    private SourceMapper() { }

    /** Rótulo pt-BR da fonte; {@code null} se o ID não é conhecido. */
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
}