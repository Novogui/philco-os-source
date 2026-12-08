package com.philco.dynbar;

/**
 * Estado da Dynamic Bar. Mutavel, mas toda mudanca passa pelos metodos abaixo,
 * que notificam o Listener.
 *
 * Modos (12): o que a barra consegue mostrar com dado real da TV e acionar
 * pelo controle D-pad — Volume, Wi-Fi, Musica, Relogio, Mudo, Gaming,
 * Entrada/Fonte, Controle Remoto, Desempenho, Clima, Brilho, EQ/Imagem.
 */
public final class DynamicBarModel {

    public static final int MODE_VOLUME = 0, MODE_WIFI = 1, MODE_MUSIC = 2, MODE_CLOCK = 3,
            MODE_MUTE = 4, MODE_GAMING = 5, MODE_INPUT = 6, MODE_REMOTE = 7,
            MODE_PERF = 8, MODE_WEATHER = 9, MODE_BRIGHTNESS = 10, MODE_EQ = 11,
            MODE_COUNT = 12;

    /** Ações (tipo do dispatch). */
    public static final int A_MODE = 0, A_OPEN = 1, A_VOL = 2, A_RESTORE = 3, A_PLAY = 4, A_TRACK = 5,
            A_TICK = 6, A_DATA = 7, A_INPUT_CHANGED = 8, A_GAMING_TOGGLE = 9, A_PERF_TOGGLE = 10,
            A_REMOTE_TOGGLE = 11, A_WEATHER_REFRESH = 12, A_REMOTE_SET = 13;

    public static final class Track {
        public final String title, artist;
        public final int dur;
        public Track(String t, String a, int d) { title = t; artist = a; dur = Math.max(1, d); }
    }

    /** Estado honesto quando o servico de musica ainda nao tem uma fila real. */
    public static final Track[] DEFAULT_TRACKS = {
            new Track("Nenhuma música", "Abra Música", 1)};

    /** Dados exibidos. Troque com setPlaybackState (sempre na thread de UI). */
    public Track[] tracks = DEFAULT_TRACKS;

    public interface Listener { void onModelChanged(int action); }

    // ---- estado inicial enxuto para TV (barra recolhida no relogio, sem musica falsa)
    public int mode = MODE_CLOCK, prev = MODE_VOLUME;
    public boolean expanded = false;
    public int vol = 40;
    public boolean muted = false, playing = false;
    public int track = 0;
    public float pos = 72f;
    public boolean bumpActive = false, bumpOpen = false;
    public int bumpMode = 0;

    // --- novos estados para modos extras
    public boolean gamingMode = false;           // MODE_GAMING: baixa latencia, ALLM, etc.
    public int inputSource = 0;                  // MODE_INPUT: preview 0=TV, 1=HDMI1, 2=HDMI2, 3=AV, 4=Cable
    public int confirmedInput = 0;               // ultima entrada confirmada (fonte real do firmware)
    public boolean inputApplying;                // OK pressionado: aguarda o firmware refletir a troca
    public boolean remoteActive = false;         // MODE_REMOTE: servidor HTTP ativo
    public String remotePin = "------";          // PIN para pareamento
    public boolean remoteRequestOn;              // A_REMOTE_SET: estado pedido por ◀/▶
    public boolean performanceMode = false;      // MODE_PERF: modo desempenho ligado
    public int brightness = 80;                  // MODE_BRIGHTNESS: 0..100
    public int eqPreset = 0;                     // MODE_EQ: indice do preset de som (0=Filmes, 1=Musica, 2=Voz, 3=Usuario)

    private Listener listener;

    public void setListener(Listener l) { listener = l; }
    private void fire(int a) { if (listener != null) listener.onModelChanged(a); }

    public static int clamp(int v, int a, int b) { return Math.min(b, Math.max(a, v)); }
    public static int mod(int a, int n) { return ((a % n) + n) % n; }

    public static String fmt(int sec) {
        int s = sec % 60;
        return (sec / 60) + ":" + (s < 10 ? "0" : "") + s;
    }

    // ---- ações
    public void setMode(int m) {
        if (m < 0 || m >= MODE_COUNT) return;
        if (mode != m) prev = mode;
        mode = m; bumpActive = false; muted = (m == MODE_MUTE);
        fire(A_MODE);
    }

    public void setOpen(boolean v) {
        // Sair da folha de Entrada sem OK descarta o preview e volta a fonte real.
        if (!v && mode == MODE_INPUT) inputSource = confirmedInput;
        expanded = v;
        fire(A_OPEN);
    }

    /** P1: muda volume -> expande e (a view agenda) volta sozinho em ~2s. */
    public void setVol(int v) {
        if (!bumpActive) {
            bumpActive = true;
            bumpMode = (mode == MODE_MUTE) ? prev : mode;
            bumpOpen = expanded;
        }
        vol = clamp(v, 0, 100); muted = false; mode = MODE_VOLUME; expanded = true;
        fire(A_VOL);
    }

    public void restore() {
        if (!bumpActive) return;
        mode = bumpMode; expanded = bumpOpen; bumpActive = false;
        fire(A_RESTORE);
    }

    /** Ajuste direto na folha: nao agenda o auto-restore que reabriria a barra. */
    public void adjustVol(int v) { vol = clamp(v, 0, 100); muted = false; fire(A_VOL); }

    /** Cancela um bump pendente (saiu da barra/recolheu antes dos 2s). */
    public void cancelBump() { bumpActive = false; }

    public void togglePlay() { playing = !playing; fire(A_PLAY); }
    public void stepTrack(int d) { track = mod(track + d, tracks.length); pos = 0f; fire(A_TRACK); }

    // --- ações dos novos modos
    public void toggleGaming() { gamingMode = !gamingMode; fire(A_GAMING_TOGGLE); }
    public void setGaming(boolean on) { if (gamingMode != on) { gamingMode = on; fire(A_GAMING_TOGGLE); } }
    public void cycleInput(int dir) { inputSource = mod(inputSource + dir, 5); } // preview only, no fire
    public void setInputSource(int src) { inputSource = clamp(src, 0, 4); } // preview only, no fire
    public void confirmInput() { confirmedInput = inputSource; inputApplying = true; fire(A_INPUT_CHANGED); } // OK confirma o preview
    public void toggleRemote() { fire(A_REMOTE_TOGGLE); } // host liga/desliga o servico e devolve o estado real
    public void requestRemote(boolean on) { remoteRequestOn = on; fire(A_REMOTE_SET); } // ◀/▶: liga/desliga de forma explicita
    public void setRemoteActive(boolean on, String pin) { remoteActive = on; if (on) remotePin = pin; else remotePin = "------"; fire(A_MODE); }
    public void togglePerf() { performanceMode = !performanceMode; fire(A_PERF_TOGGLE); }
    public void setPerf(boolean on) { if (performanceMode != on) { performanceMode = on; fire(A_PERF_TOGGLE); } }
    public void requestWeatherRefresh() { fire(A_WEATHER_REFRESH); }
    public void setBrightness(int v) { brightness = clamp(v, 0, 100); fire(A_MODE); }
    public void setEqPreset(int p) { eqPreset = clamp(p, 0, 3); fire(A_MODE); }

    /**
     * Sincroniza o mini-player da Dynamic Bar com o estado real do MusicPlaybackService.
     * Nao deve ser chamado a partir de acoes do usuario na barra (evita loop com o servico).
     */
    public void setPlaybackState(boolean playing, int trackIndex, float posSeconds, Track[] newTracks) {
        if (newTracks != null && newTracks.length > 0) {
            Track[] safe = new Track[newTracks.length];
            for (int i = 0; i < newTracks.length; i++) {
                Track item = newTracks[i];
                safe[i] = item == null ? new Track("Faixa desconhecida", "", 1) : item;
            }
            tracks = safe;
            track = clamp(trackIndex, 0, safe.length - 1);
        } else {
            // Servico sem fila real: limpa a faixa anterior em vez de manter um mock.
            tracks = new Track[] { new Track("Nenhuma música", "Abra Música", 1) };
            track = 0;
            posSeconds = 0f;
        }
        if (track < 0 || track >= tracks.length) track = 0;
        this.playing = playing;
        if (posSeconds >= 0f && !Float.isNaN(posSeconds) && !Float.isInfinite(posSeconds)) {
            this.pos = posSeconds;
        }
        fire(A_DATA);
    }

    /** Resumo de estado para diagnóstico/logcat (sem efeito colateral). */
    @Override
    public String toString() {
        return "DynamicBarModel{mode=" + mode + ", expanded=" + expanded
                + ", vol=" + vol + ", brightness=" + brightness + ", eq=" + eqPreset
                + ", input=" + inputSource + "/" + confirmedInput
                + ", remote=" + remoteActive + ", gaming=" + gamingMode
                + ", perf=" + performanceMode + ", muted=" + muted
                + ", playing=" + playing + ", track=" + track + "}";
    }

    public void tick(float dt) {
        if (tracks == null || tracks.length == 0) return;
        if (Float.isNaN(dt) || Float.isInfinite(dt) || dt <= 0f) dt = 0f;

        float p = pos + (playing ? dt : 0f);
        int t = mod(track, tracks.length);
        // Reduz atrasos extremos por um ciclo completo, sem loops proporcionais a dt.
        if (p > 86400f) {
            float cycle = 0f;
            for (int i = 0; i < tracks.length; i++) cycle += tracks[i].dur;
            if (cycle > 0f) p = p % cycle;
        }
        // Preserva o excedente ao atravessar uma ou mais faixas.
        int guard = 0;
        while (p >= tracks[t].dur && guard < tracks.length) {
            p -= tracks[t].dur;
            t = (t + 1) % tracks.length;
            guard++;
        }

        if (p == pos && t == track) return;
        pos = p; track = t;
        fire(A_TICK);
    }
}
