package com.philco.dynbar;

/**
 * Porte 1:1 do store/reducer do app.js. Mesmas ações, mesma semântica
 * (inclusive "bump" do volume P1: expande, e RESTORE devolve modo/aberto anteriores).
 * Mutável, mas toda mudança passa pelos métodos abaixo, que notificam o Listener.
 */
public final class DynamicBarModel {

    public static final int MODE_VOLUME = 0, MODE_WIFI = 1, MODE_WEATHER = 2, MODE_MUSIC = 3, MODE_NEWS = 4,
            MODE_CLOCK = 5, MODE_SOURCE = 6, MODE_MUTE = 7, MODE_GAMING = 8, MODE_TRANSFER = 9,
            MODE_REMOTE = 10, MODE_NOWIFI = 11, MODE_COUNT = 12;

    /** Ações (tipo do dispatch no JS). */
    public static final int A_MODE = 0, A_OPEN = 1, A_VOL = 2, A_RESTORE = 3, A_PLAY = 4, A_TRACK = 5,
            A_NEWS = 6, A_REFRESH = 7, A_FRESH_OFF = 8, A_SRC = 9, A_TICK = 10;

    public static final String[] NEWS = {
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
        Track(String t, String a, int d) { title = t; artist = a; dur = d; }
    }

    public static final Track[] TR = {
            new Track("Neon Horizon", "Aurora Vale", 214),
            new Track("Vidro Líquido", "Maré Alta", 187),
            new Track("Sinal Fraco", "Lumen", 241)};

    public static final String[] SRC = {"TV", "HDMI 1", "HDMI 2 · AV", "USB"};

    public interface Listener { void onModelChanged(int action); }

    // ---- estado (valores iniciais = createStore(...) do app.js)
    public int mode = MODE_MUSIC, prev = MODE_CLOCK;
    public boolean expanded = true;
    public int vol = 40;
    public boolean muted = false, playing = true;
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

    public String headline() { return NEWS[(news + rot) % NEWS.length]; }

    // ---- ações
    public void setMode(int m) {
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
    public void stepTrack(int d) { track = mod(track + d, TR.length); pos = 0f; fire(A_TRACK); }
    public void stepNews(int d) { news = mod(news + d, NEWS.length); fire(A_NEWS); }
    public void refreshNews() { rot += 3; news = 0; fresh = true; fire(A_REFRESH); }
    public void freshOff() { fresh = false; fire(A_FRESH_OFF); }
    public void stepSrc(int d) { src = mod(src + d, SRC.length); fire(A_SRC); }

    public void tick(float dt) {
        float p = pos + (playing ? dt : 0f);
        int t = track;
        if (p >= TR[t].dur) { p = 0f; t = (t + 1) % TR.length; }
        float x = (mode == MODE_TRANSFER) ? Math.min(100f, xfer + 1.4f) : xfer;
        if (p == pos && x == xfer) return;           // reducer devolve o mesmo estado -> sem render
        pos = p; track = t; xfer = x;
        fire(A_TICK);
    }
}
