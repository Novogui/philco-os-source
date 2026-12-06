package com.philco.dynbar;

/**
 * Porte 1:1 do store/reducer do app.js. Mesmas ações, mesma semântica
 * (inclusive "bump" do volume P1: expande, e RESTORE devolve modo/aberto anteriores).
 * Mutavel, mas toda mudança passa pelos métodos abaixo, que notificam o Listener.
 */
public final class DynamicBarModel {

    public static final int MODE_VOLUME = 0, MODE_WIFI = 1, MODE_WEATHER = 2, MODE_MUSIC = 3, MODE_NEWS = 4,
            MODE_CLOCK = 5, MODE_SOURCE = 6, MODE_MUTE = 7, MODE_GAMING = 8, MODE_TRANSFER = 9,
            MODE_REMOTE = 10, MODE_NOWIFI = 11, MODE_COUNT = 12;

    /** Ações (tipo do dispatch no JS). */
    public static final int A_MODE = 0, A_OPEN = 1, A_VOL = 2, A_RESTORE = 3, A_PLAY = 4, A_TRACK = 5,
            A_NEWS = 6, A_REFRESH = 7, A_FRESH_OFF = 8, A_SRC = 9, A_TICK = 10, A_DATA = 11;

    public static final String[] DEFAULT_NEWS = {
            "Ponte nova liga as duas margens e encurta o trajeto em 18 minutos",
            "Pesquisa aponta alta no uso de energia solar em residências",
            "Festival de cinema abre inscrições para curtas independentes",
            "Seleção feminina divulga lista de convocadas para os amistosos",
            "Novo satélite brasileiro entra em órbita após lançamento",
            "Mercado formal cria 120 mil vagas no trimestre",
            "Museu inaugura mostra imersiva sobre os oceanos",
            "Fim de semana deve ter sol e temperaturas amenas"};

    public static final class Track {
        public final String title, artist;
        public final int dur;
        public Track(String t, String a, int d) { title = t; artist = a; dur = Math.max(1, d); }
    }

    public static final Track[] DEFAULT_TRACKS = {
            new Track("Neon Horizon", "Aurora Vale", 214),
            new Track("Vidro Líquido", "Maré Alta", 187),
            new Track("Sinal Fraco", "Lumen", 241)};

    public static final String[] DEFAULT_SOURCES = {"TV", "HDMI 1", "HDMI 2 · AV", "USB"};

    /** Dados exibidos. Troque com setNewsList/setTracks/setSources (sempre na thread de UI). */
    public String[] newsList = DEFAULT_NEWS;
    public Track[] tracks = DEFAULT_TRACKS;
    public String[] sources = DEFAULT_SOURCES;

    public interface Listener { void onModelChanged(int action); }

    // ---- estado inicial enxuto para TV (barra recolhida no relogio, sem musica falsa)
    public int mode = MODE_CLOCK, prev = MODE_SOURCE;
    public boolean expanded = false;
    public int vol = 40;
    public boolean muted = false, playing = false;
    public int track = 0;
    public float pos = 72f;
    public int news = 2, rot = 0;
    public boolean fresh = false;
    public int src = 2;
    public float xfer = 38f;
    public boolean bumpActive = false, bumpOpen = false;
    public int bumpMode = 0;

    private Listener listener;

    public void setListener(Listener l) { listener = l; }
    private void fire(int a) { if (listener != null) listener.onModelChanged(a); }

    public static int clamp(int v, int a, int b) { return Math.min(b, Math.max(a, v)); }
    public static int mod(int a, int n) { return ((a % n) + n) % n; }

    public static String fmt(int sec) {
        int s = sec % 60;
        return (sec / 60) + ":" + (s < 10 ? "0" : "") + s;
    }

    public String headline() {
        if (newsList == null || newsList.length == 0) return "";
        return newsList[mod(news + rot, newsList.length)];
    }

    public void setNewsList(String[] l) {
        if (l == null || l.length == 0) return;
        String[] safe = new String[l.length];
        for (int i = 0; i < l.length; i++) safe[i] = l[i] == null ? "" : l[i];
        newsList = safe; news = 0; rot = 0; fire(A_DATA);
    }

    public void setTracks(Track[] t) {
        if (t == null || t.length == 0) return;
        Track[] safe = new Track[t.length];
        for (int i = 0; i < t.length; i++) {
            Track item = t[i];
            safe[i] = item == null ? new Track("Faixa desconhecida", "", 1) : item;
        }
        tracks = safe; track = 0; pos = 0f; fire(A_DATA);
    }

    public void setSources(String[] s) {
        if (s == null || s.length == 0) return;
        String[] safe = new String[s.length];
        for (int i = 0; i < s.length; i++) safe[i] = s[i] == null ? "" : s[i];
        sources = safe; src = clamp(src, 0, safe.length - 1); fire(A_DATA);
    }

    // ---- ações
    public void setMode(int m) {
        if (m < 0 || m >= MODE_COUNT) return;
        if (mode != m) prev = mode;
        mode = m; bumpActive = false; muted = (m == MODE_MUTE);
        if (m == MODE_TRANSFER) xfer = 38f;
        fire(A_MODE);
    }

    public void setOpen(boolean v) { expanded = v; fire(A_OPEN); }
    public void toggleOpen() { setOpen(!expanded); }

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

    public void togglePlay() { playing = !playing; fire(A_PLAY); }
    public void stepTrack(int d) { track = mod(track + d, tracks.length); pos = 0f; fire(A_TRACK); }
    public void stepNews(int d) { news = mod(news + d, newsList.length); fire(A_NEWS); }
    public void refreshNews() { rot += 3; news = 0; fresh = true; fire(A_REFRESH); }
    public void freshOff() { fresh = false; fire(A_FRESH_OFF); }
    public void stepSrc(int d) { src = mod(src + d, sources.length); fire(A_SRC); }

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

        float x = (mode == MODE_TRANSFER) ? Math.min(100f, xfer + 1.4f) : xfer;
        if (p == pos && t == track && x == xfer) return;
        pos = p; track = t; xfer = x;
        fire(A_TICK);
    }
}
