package com.philco.dynbar;

/**
 * Helpers puros (sem dependencia de Context/Activity/View) extraidos da
 * {@link DynamicBarView} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class DynamicBarHelpers {

    private DynamicBarHelpers() { }

    // ---- Tabelas de metadados dos modos (movidas da view para serem testaveis) ----

    public static final String[] INPUT_LABELS = {"TV (Antena)", "HDMI 1", "HDMI 2", "AV", "Cabo"};
    public static final String[] INPUT_SHORT = {"TV", "HDMI1", "HDMI2", "AV", "CABO"};
    public static final String[] EQ_LABELS = {"Filmes e TV", "Música", "Voz", "Usuário"};
    public static final String[] EQ_SHORT = {"FILMES", "MÚSICA", "VOZ", "USER"};

    // ---- Tecla de atalho -> modo ----

    /** Mapeia tecla numerica para modo da barra; -1 se nao for atalho. */
    public static int modeForKey(int keyCode) {
        switch (keyCode) {
            case android.view.KeyEvent.KEYCODE_1: return DynamicBarModel.MODE_VOLUME;
            case android.view.KeyEvent.KEYCODE_2: return DynamicBarModel.MODE_WIFI;
            case android.view.KeyEvent.KEYCODE_3: return DynamicBarModel.MODE_MUSIC;
            case android.view.KeyEvent.KEYCODE_4: return DynamicBarModel.MODE_CLOCK;
            case android.view.KeyEvent.KEYCODE_5: return DynamicBarModel.MODE_MUTE;
            default: return -1;
        }
    }

    // ---- Labels de entrada (input) ----

    /** Label completo da entrada, com clamping defensivo. */
    public static String inputLabel(int source) {
        int idx = clampIndex(source, INPUT_LABELS.length);
        return INPUT_LABELS[idx];
    }

    /** Label curto da entrada, com clamping defensivo. */
    public static String inputShortLabel(int source) {
        int idx = clampIndex(source, INPUT_SHORT.length);
        return INPUT_SHORT[idx];
    }

    // ---- Labels de EQ ----

    /** Label completo do preset de EQ, com clamping defensivo. */
    public static String eqLabel(int preset) {
        int idx = clampIndex(preset, EQ_LABELS.length);
        return EQ_LABELS[idx];
    }

    /** Label curto do preset de EQ, com clamping defensivo. */
    public static String eqShortLabel(int preset) {
        int idx = clampIndex(preset, EQ_SHORT.length);
        return EQ_SHORT[idx];
    }

    // ---- Clima ----

    /** "Clima" ou "Clima · cidade" (cidade curta ja vem da Activity). */
    public static String weatherLabel(String city) {
        final String c = city == null ? "" : city.trim();
        return c.length() == 0 ? "Clima" : "Clima · " + c;
    }

    /** True se ha dado de clima real. */
    public static boolean hasWeather(String temp, String weatherDesc) {
        return temp != null && temp.length() > 0
                && weatherDesc != null && weatherDesc.length() > 0;
    }

    /** Valor do clima: "temp · desc" ou "Sem dados de clima". */
    public static String weatherValue(String temp, String weatherDesc) {
        return hasWeather(temp, weatherDesc) ? temp + " · " + weatherDesc : "Sem dados de clima";
    }

    // ---- Central Remota ----

    /** Estado real da Central Remota: PIN para parear, ou "Desligada"/"Ativa". */
    public static String remoteLabel(boolean active, String pin) {
        if (!active) return "Desligada";
        return pin == null || pin.length() == 0 ? "Ativa" : "PIN " + pin;
    }

    // ---- clamp helpers ----

    private static int clampIndex(int v, int len) {
        if (len <= 0) return 0;
        if (v < 0) return 0;
        if (v >= len) return len - 1;
        return v;
    }

    // ---- contentKey detail (parte pura: hash do track de musica) ----

    /**
     * Calcula o "detail" do contentKey para o modo musica, a partir do track atual.
     * Retorna 0 se nao houver track valido.
     */
    public static long musicTrackDetail(int trackIndex, boolean playing, DynamicBarModel.Track[] tracks) {
        long detail = trackIndex * 2L + (playing ? 1 : 0);
        if (tracks != null && trackIndex >= 0 && trackIndex < tracks.length && tracks[trackIndex] != null) {
            DynamicBarModel.Track t = tracks[trackIndex];
            detail = detail * 31 + (t.title == null ? 0 : t.title.hashCode());
            detail = detail * 31 + (t.artist == null ? 0 : t.artist.hashCode());
            detail = detail * 31 + t.dur;
        }
        return detail;
    }

    // ---- next track info ----

    /** Titulo da proxima faixa (ou "" se nao houver). */
    public static String nextTrackTitle(DynamicBarModel.Track[] tracks, int currentTrack) {
        if (tracks == null || tracks.length == 0) return "";
        int next = (currentTrack + 1) % tracks.length;
        DynamicBarModel.Track n = tracks[next];
        if (n == null || n.title == null) return "";
        return n.title;
    }

    /** Artista da proxima faixa (ou "" se nao houver). */
    public static String nextTrackArtist(DynamicBarModel.Track[] tracks, int currentTrack) {
        if (tracks == null || tracks.length == 0) return "";
        int next = (currentTrack + 1) % tracks.length;
        DynamicBarModel.Track n = tracks[next];
        if (n == null || n.artist == null) return "";
        return n.artist;
    }

    // ---- D-pad da Dynamic Bar (decisao pura: a view so executa) ----

    /** Direcoes do D-pad (fonte unica; a view espelha em K_L/K_R/K_U/K_D). */
    public static final int DIR_LEFT = 0, DIR_RIGHT = 1, DIR_UP = 2, DIR_DOWN = 3;

    /** O que o D-pad deve fazer dentro da barra. */
    public static final int DPAD_CYCLE_MODE = 0;      // recolhida: ◀▶ cicla os 12 modos
    public static final int DPAD_ADJUST_VALUE = 1;    // folha aberta: ◀▶ ajusta o valor do modo
    public static final int DPAD_EXPAND = 2;          // ▼ recolhida: abre a folha
    public static final int DPAD_COLLAPSE_EXIT = 3;   // ▲: recolhe a folha e devolve o foco a Home
    public static final int DPAD_EXIT = 4;            // ▼/BACK: devolve o foco a Home
    public static final int DPAD_TRANSPORT_MOVE = 5;  // ◀▶ nos botoes de transporte: move o foco fino
    public static final int DPAD_TRANSPORT_BACK = 6;  // ▲ nos botoes de transporte: sai dos botoes (fica na barra)

    /**
     * Decide o que o D-pad faz dentro da barra (a view apenas executa a acao).
     *
     * Contrato de foco (bug do controle remoto, 08/12/2026): a barra fica no
     * topo e a Home cobre a tela, logo a Home e o unico destino. Como a view
     * focada consome a tecla, o framework NAO faz a busca de foco (no KitKat o
     * ViewRootImpl so move o foco quando a view focada nao consome o evento) —
     * por isso ▲ e BACK devolvem o foco explicitamente. Antes ▲ so recolhia a
     * folha e BACK era tecla morta: o usuario ficava preso na barra.
     *
     * @param dir       {@link #DIR_LEFT}, {@link #DIR_RIGHT}, {@link #DIR_UP} ou {@link #DIR_DOWN}
     * @param transport true quando o foco fino esta nos botoes de transporte
     * @param expanded  true quando a folha esta aberta
     */
    public static int dpadAction(int dir, boolean transport, boolean expanded) {
        if (transport) {
            if (dir == DIR_UP) return DPAD_TRANSPORT_BACK;   // sai dos botoes, fica na barra
            if (dir == DIR_DOWN) return DPAD_EXIT;           // ▼ sai da barra
            return DPAD_TRANSPORT_MOVE;                     // ◀▶ move o foco fino
        }
        if (dir == DIR_UP) return DPAD_COLLAPSE_EXIT;       // ▲ recolhe e sai
        if (dir == DIR_DOWN) return expanded ? DPAD_EXIT : DPAD_EXPAND;
        return expanded ? DPAD_ADJUST_VALUE : DPAD_CYCLE_MODE;
    }
}