package com.philco.dynbar;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.Interpolator;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import static com.philco.dynbar.DynamicBarModel.*;

/**
 * Dynamic Bar (PhilcoOS ULTRA 777) em Canvas puro, minSdk 19 / Android 4.4.2.
 *
 * Mapeamento do protótipo HTML/CSS (ver PORT_MAP.md):
 *   .bar vidro -> backdrop (bitmap pre-borrado) + gradiente 160   .bar::before -> reflexo especular
 *   .rim -> stroke com gradiente 150                              .sh -> shimmer (3 passadas, 2.2s)
 *   .row / .sheet / .hair -> drawRow / drawSheet / drawHair       transitions -> classe Tween (sem Animator)
 *
 * Regras de performance do projeto: Paint/Path/Shader/Matrix sao campos final criados no construtor,
 * nenhum "new" dentro de onDraw, strings dinamicas (vol, pos, xfer, relogio) cacheadas fora do onDraw,
 * sem setLayerType, sem BlurMaskFilter (sombras = camadas translucidas empilhadas).
 */
public class DynamicBarView extends View implements DynamicBarModel.Listener {

    /** Folga (dp) acima da barra dentro da view; use para posicionar: topo da barra = topo da view + PAD_TOP_DP. */
    public static final float PAD_TOP_DP = 10f;

    public interface OnBarChangeListener { void onBarChanged(int action, DynamicBarModel model); }

    // ------------------------------------------------------------------ tokens (PORT_MAP)
    private static final int CYAN = 0xFF00E5FF, ROSE = 0xFFFF5FA2, AMBER = 0xFFFFD25E, GOLD = 0xFFFFD25E;
    private static final int[] ACCENT = {CYAN, CYAN, AMBER, AMBER, CYAN, CYAN, CYAN, ROSE, CYAN, AMBER, CYAN, AMBER};
    private static final int GLASS_TOP = 0x85383E4E, GLASS_BOT = 0xC206070A;
    private static final int TEXT = 0xFFF5F7FB, DIM = 0xA3F5F7FB, GREY = 0xFF8B909B;
    private static final int CARD = 0x12FFFFFF, CARD_LINE = 0x1AFFFFFF;

    // direcoes dos linear-gradient(<ang>deg): (sin a, -cos a)
    private static final float D160X = (float) Math.sin(Math.toRadians(160)), D160Y = (float) -Math.cos(Math.toRadians(160));
    private static final float D115X = (float) Math.sin(Math.toRadians(115)), D115Y = (float) -Math.cos(Math.toRadians(115));
    private static final float D150X = (float) Math.sin(Math.toRadians(150)), D150Y = (float) -Math.cos(Math.toRadians(150));
    private static final float D105X = (float) Math.sin(Math.toRadians(105)), D105Y = (float) -Math.cos(Math.toRadians(105));

    private static final int K_L = 0, K_R = 1, K_U = 2, K_D = 3, K_OK = 4, K_LONG = 5;
    private static final int CHIP_NONE = 0, CHIP_TEXT = 1, CHIP_BARS = 2, CHIP_PIN = 3;

    // ------------------------------------------------------------------ dimensoes (px, calculadas no init)
    private float d, sd;
    private float rad, wClosed, wOpen, rowBase, rowClock, padX, padT, padB;

    // ------------------------------------------------------------------ estado / dados
    /** Textos reais preenchidos pela Activity; nenhum dado de aparelho ficticio. */
    public static final class Info {
        public String ssid = "Wi-Fi", signal = "—", speed = "—", ip = "—", band = "—";
        public int wifiBars;                              // 0..4
        public String city = "Clima", weatherDesc = "Indisponível", temp = "—",
                forecastRange = "Sem dados de clima";
        public String[][] forecast = {{"Agora", "—"}};    // 1..4 itens
        public String output = "Alto-falantes da TV", alarm = "Nenhum alarme", timezone = "—";
        public String xferName = "Nenhuma transferência ativa";
        public String remotePin = "------", remoteExpire = "—";
        public boolean remoteActive;
        public String gameLatency = "—", gamePost = "Não disponível", gameRate = "60 Hz";
    }

    public final Info info = new Info();
    private String[][] wifiCells, clockCells, gameCells, xferCells, remoteCells, nowifiCells;

    private void buildCells() {
        wifiCells = new String[][]{{"Sinal", info.signal}, {"Velocidade", info.speed}, {"Endereço IP", info.ip}, {"Banda", info.band}};
        clockCells = new String[][]{{"Próximo alarme", info.alarm}, {"Fuso horário", info.timezone}};
        gameCells = new String[][]{{"Pós-processamento", info.gamePost}, {"Taxa de quadros", info.gameRate}};
        xferCells = new String[][]{{"Status", info.xferName}, {"Dica", "Música > LAN"}};
        remoteCells = new String[][]{{"Servidor", info.remoteActive ? "Ativo" : "Desligado"},
                {"Endereço", info.remoteExpire}};
        nowifiCells = new String[][]{{"Rede", info.ssid}, {"Dica", "Verifique o roteador"}};
        if (srcCells.length != model.sources.length) srcCells = new String[model.sources.length][2];
    }

    /** Atualiza textos sem forcar o fade de troca de modo (Wi-Fi/PIN mudam em segundo plano). */
    public void applyInfo() {
        buildCells();
        rebuildTexts();
        size();
        patch();
        invalidate();
    }

    private final DynamicBarModel model = new DynamicBarModel();
    private final Handler handler = new Handler();
    private OnBarChangeListener host;
    private boolean reduceMotion;
    private boolean reduceMotionOverride;
    private boolean performanceMode;

    private int shown = MODE_MUSIC;               // modo cujo conteudo esta na tela (troca 90ms depois do modelo)
    private long lastKey = Long.MIN_VALUE;
    private boolean lastExpanded, firstRender = true;
    private int ac = CYAN, accFrom = CYAN, accTo = CYAN, accIdx = 0;
    private int hairKind;                          // 0 nada, 1 musica, 2 transferencia
    private float lastR;
    private int tpFocus = -1;                      // botao de transporte focado (0 prev, 1 play, 2 next)
    private boolean shimOn;
    private long shimT0 = -1;
    private String lastSay = "";

    // snapshots do conteudo (equivalem ao innerHTML gerado no render)
    private int rIcon;
    private String rTitle = "", rSub = "", chipText = "", nextStr = "", durStr = "";
    private int chipKind;
    private boolean rev, snapPlaying;
    private int snapSrc;
    private StaticLayout newsLayout;
    // strings dinamicas (cache fora do onDraw)
    private String volStr = "", xferStr = "", posStr = "", clockStr = "";

    private final SimpleDateFormat fmtHm = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
    private final SimpleDateFormat fmtWeek = new SimpleDateFormat("EEEE", new Locale("pt", "BR"));
    private final SimpleDateFormat fmtDay = new SimpleDateFormat("d 'de' MMMM", new Locale("pt", "BR"));
    private final Date date = new Date();

    // ------------------------------------------------------------------ animacao
    private static final class Tween {
        float from, to, cur;
        long t0;
        int dur, delay;
        Interpolator ip = CubicBezier.LINEAR;
        boolean run;

        void set(float v) { from = to = cur = v; run = false; }

        void go(float target, int duration, int delayMs, Interpolator i, long now) {
            if (target == to) return;                 // mesma meta: CSS tambem ignora
            from = cur; to = target; t0 = now; dur = duration; delay = delayMs; ip = i; run = true;
        }

        boolean step(long now) {
            if (!run) return false;
            long e = now - t0 - delay;
            if (e < 0) { cur = from; return true; }
            if (e >= dur) { cur = to; run = false; return false; }
            cur = from + (to - from) * ip.getInterpolation(e / (float) dur);
            return true;
        }
    }

    private final Tween wT = new Tween(), hT = new Tween(), sheetT = new Tween(), contentT = new Tween(),
            accT = new Tween(), focusT = new Tween(), bumpT = new Tween(), volT = new Tween(),
            hairP = new Tween(), hairA = new Tween(), hairG = new Tween();

    // ------------------------------------------------------------------ pincéis, shaders, geometria (todos final)
    private final Paint fillP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint backP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint glassP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint reflexP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconBgP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint artP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint volP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconStrokeP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFillP = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final TextPaint tTitle = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tSub = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tSubAcc = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tChip = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tPin = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tBig = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tCardL = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tCardV = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tHint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tHead = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tTime = new TextPaint(Paint.ANTI_ALIAS_FLAG);

    private final LinearGradient glassSh = new LinearGradient(0, 0, 1, 0, new int[]{GLASS_TOP, GLASS_BOT}, null, Shader.TileMode.CLAMP);
    private final RadialGradient reflexRadSh = new RadialGradient(0, 0, 1, new int[]{0x38FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.52f}, Shader.TileMode.CLAMP);
    private final LinearGradient reflexLinSh = new LinearGradient(0, 0, 1, 0, new int[]{0x17FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x0DFFFFFF}, new float[]{0f, 0.38f, 0.70f, 1f}, Shader.TileMode.CLAMP);
    private final LinearGradient shadeSh = new LinearGradient(0, 0, 0, 1, new int[]{0x00000000, 0x47000000}, null, Shader.TileMode.CLAMP);
    private final LinearGradient rimSh = new LinearGradient(0, 0, 1, 0, new int[]{0x47FFFFFF, 0x0AFFFFFF, 0x00FFFFFF, 0x00000000, 0x99000000}, new float[]{0f, 0.36f, 0.62f, 0.6201f, 1f}, Shader.TileMode.CLAMP);
    private final LinearGradient shimSh = new LinearGradient(0, 0, 1, 0, new int[]{0x00FFFFFF, 0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF, 0x00FFFFFF}, new float[]{0f, 0.35f, 0.5f, 0.65f, 1f}, Shader.TileMode.CLAMP);
    private RadialGradient[] iconBgSh;             // 3 acentos: cyan, rose, amber
    private LinearGradient[] volFillSh, volGlowSh;
    private SweepGradient artSh;
    private BitmapShader backSh;
    private int backRefW, backRefH, backBmpW, backBmpH;

    private final Matrix glassM = new Matrix(), reflexRadM = new Matrix(), reflexLinM = new Matrix(),
            shadeM = new Matrix(), rimM = new Matrix(), shimM = new Matrix(), backM = new Matrix(),
            volM = new Matrix();
    private final float[] mv = new float[9];
    private final int[] loc = new int[2];
    private final RectF barRect = new RectF(), rim = new RectF(), tmpR = new RectF(), cardR = new RectF();
    private final Path clipP = new Path();
    private SvgIcons.Icon[] icons;

    private float curA = 1f;                       // alpha aplicado a todo o conteudo desenhado

    // ------------------------------------------------------------------ construcao
    public DynamicBarView(Context c) { super(c); init(c); }
    public DynamicBarView(Context c, AttributeSet a) { super(c, a); init(c); }
    public DynamicBarView(Context c, AttributeSet a, int s) { super(c, a, s); init(c); }

    private float dp(float v) { return v * d; }
    private float sp(float v) { return v * sd; }

    private void init(Context ctx) {
        d = getResources().getDisplayMetrics().density;
        sd = getResources().getDisplayMetrics().scaledDensity;
        rad = dp(20); wClosed = dp(296); wOpen = dp(396); rowBase = dp(40); rowClock = dp(44);
        padX = dp(18); padT = dp(PAD_TOP_DP); padB = dp(16);

        setFocusable(true);
        setFocusableInTouchMode(true);

        icons = SvgIcons.build();

        strokeP.setStyle(Paint.Style.STROKE);
        rimP.setStyle(Paint.Style.STROKE);
        rimP.setStrokeWidth(dp(1));
        iconStrokeP.setStyle(Paint.Style.STROKE);
        iconStrokeP.setStrokeWidth(1.7f);                // unidades do viewBox 24 (escala com o canvas)
        iconStrokeP.setStrokeCap(Paint.Cap.ROUND);
        iconStrokeP.setStrokeJoin(Paint.Join.ROUND);
        iconFillP.setStyle(Paint.Style.FILL);

        Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
        Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);   // cai p/ regular se a ROM nao tiver
        Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL);
        Typeface thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);
        try {
            float hz = getDisplay() == null ? 0f : getDisplay().getRefreshRate();
            if (hz > 1f && hz < 240f) info.gameRate = Math.round(hz) + " Hz";
        } catch (Throwable ignored) { }
        setText(tTitle, 14, medium); setText(tSub, 11, light); setText(tSubAcc, 11, medium); setText(tChip, 11, regular);
        setText(tPin, 11, Typeface.create("sans-serif", Typeface.BOLD));
        setText(tBig, 24, thin); setText(tCardL, 10, light); setText(tCardV, 12, medium);
        setText(tHint, 11, light); setText(tHead, 13, regular); setText(tTime, 11, light);
        tHint.setTextAlign(Paint.Align.CENTER);

        // shaders dependentes de acento (3 acentos, criados uma vez)
        int[] accents = {CYAN, ROSE, AMBER};
        iconBgSh = new RadialGradient[3];
        volFillSh = new LinearGradient[3];
        volGlowSh = new LinearGradient[3];
        float s26 = dp(26);
        for (int i = 0; i < 3; i++) {
            int rgb = accents[i] & 0xFFFFFF;
            iconBgSh[i] = new RadialGradient(s26 * 0.30f, s26 * 0.22f, s26 * 1.048f,
                    new int[]{0x4DFFFFFF, (61 << 24) | rgb, (26 << 24) | rgb}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            volFillSh[i] = new LinearGradient(0, 1, 0, 0, new int[]{(128 << 24) | rgb, 0xEBFFFFFF}, null, Shader.TileMode.CLAMP);
            volGlowSh[i] = new LinearGradient(0, 1, 0, 0, new int[]{(153 << 24) | rgb, rgb}, null, Shader.TileMode.CLAMP);
        }
        artSh = new SweepGradient(s26 / 2f, s26 / 2f, new int[]{0xFFFF5FA2, 0xFFFFD25E, 0xFF00E5FF, 0xFFFF5FA2},
                new float[]{0f, 1f / 3f, 2f / 3f, 1f});

        refreshReduceMotion();
        model.setListener(this);
        shown = model.mode;
        wT.set(model.expanded ? wOpen : wClosed);
        sheetT.set(model.expanded ? 1f : 0f);
        contentT.set(1f);
        focusT.set(0f); bumpT.set(1f);
        volT.set(model.vol / 100f);
        hairA.set(0f); hairG.set(1f); hairP.set(0f);
        buildCells();
        updateClock();
        render();
    }

    private void setText(TextPaint p, float sizeSp, Typeface tf) {
        p.setTextSize(sp(sizeSp));
        p.setTypeface(tf);
        p.setColor(TEXT);
    }

    private void refreshReduceMotion() {
        if (reduceMotionOverride) return;
        try {
            reduceMotion = Settings.Global.getFloat(getContext().getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (RuntimeException e) {
            reduceMotion = false;
        }
    }

    // ------------------------------------------------------------------ API publica
    public DynamicBarModel getModel() { return model; }
    public void setOnBarChangeListener(OnBarChangeListener l) { host = l; }
    public void setPrimary(int mode) { tpFocus = -1; model.setMode(mode); }
    public void setVolume(int percent) { vol(percent); }
    public void setReduceMotion(boolean on) { reduceMotionOverride = true; reduceMotion = on; invalidate(); }

    /** Atualiza hora imediatamente (ex.: ACTION_TIME_TICK / TIME_CHANGED). */
    public void refreshClock() { updateClock(); invalidate(); }

    /** Alterna o Modo Desempenho; reagenda o ciclo de noticias apenas se os timers estiverem ativos. */
    public void setPerformanceMode(boolean on) {
        if (performanceMode == on) return;
        performanceMode = on;
        if (active) {
            handler.removeCallbacks(newsRun);
            handler.postDelayed(newsRun, newsDelay());
        }
    }

    /**
     * Backdrop pre-borrado (ver BackdropUtil). O bitmap deve representar a JANELA inteira (refW x refH em px).
     * Passe null para voltar ao vidro solido (#1B1E26), o mesmo fallback do @supports do CSS.
     */
    public void setBackdrop(Bitmap blurred, int refW, int refH) {
        if (blurred == null) { backSh = null; invalidate(); return; }
        backSh = new BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        backBmpW = blurred.getWidth(); backBmpH = blurred.getHeight();
        backRefW = refW; backRefH = refH;
        invalidate();
    }

    // ------------------------------------------------------------------ ciclo de vida
    private boolean active = true;                  // timers ligados (Activity.onResume/onPause)
    private final Runnable tickRun = new Runnable() {
        @Override public void run() { model.tick(0.5f); handler.postDelayed(this, 500); }
    };
    private final Runnable newsRun = new Runnable() {
        @Override public void run() { if (model.mode == MODE_NEWS) model.stepNews(1); handler.postDelayed(this, newsDelay()); }
    };
    private final Runnable clockRun = new Runnable() {
        @Override public void run() { updateClock(); invalidate(); handler.postDelayed(this, 1000); }
    };
    private final Runnable restoreRun = new Runnable() { @Override public void run() { model.restore(); } };
    private final Runnable freshOffRun = new Runnable() { @Override public void run() { model.freshOff(); } };
    private final Runnable swapRun = new Runnable() { @Override public void run() { put(); } };
    private final Runnable longRun = new Runnable() {
        @Override public void run() { longFired = true; act(K_LONG); }
    };

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Remove callbacks residuais antes de iniciar: evita duplicação após reattach.
        handler.removeCallbacksAndMessages(null);
        refreshReduceMotion();
        // O removeCallbacks acima podia matar o swap pendente dos A_DATA do syncBarInfo():
        // a linha ficava com contentT=0 e a pilula aparecia sem rotulo ate a primeira tecla.
        // put() e idempotente e garante conteudo visivel no primeiro quadro.
        put();
        focusT.set(isFocused() ? 1f : 0f);
        if (active) {
            startTimers();
        }
        if (model.bumpActive) handler.postDelayed(restoreRun, 2000);
    }

    private void cancelPress() {
        down = false;
        longFired = false;
        touchBtn = -1;
    }

    @Override protected void onDetachedFromWindow() {
        // A View não deve manter ciclos, ações longas ou referências agendadas fora da janela.
        cancelPress();
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    /** Liga/desliga os timers da barra (chamado em Activity.onResume/onPause). */
    public void setActive(boolean on) {
        if (on == active) return;
        active = on;
        handler.removeCallbacks(tickRun);
        handler.removeCallbacks(newsRun);
        handler.removeCallbacks(clockRun);
        if (on) {
            startTimers();
        }
    }

    private void startTimers() {
        handler.postDelayed(tickRun, 500);
        handler.postDelayed(newsRun, newsDelay());
        handler.postDelayed(clockRun, 1000);
    }

    /** Delay do ciclo de noticias: 9000 ms normal, 60000 ms no modo desempenho. */
    private long newsDelay() { return PerformanceMode.delay(9000L, performanceMode); }

    @Override protected void onFocusChanged(boolean gained, int direction, Rect prev) {
        super.onFocusChanged(gained, direction, prev);
        go(focusT, gained ? 1f : 0f, 350, 0, CubicBezier.EASE_OUT);
        invalidate();
    }

    @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);
        if (!hasWindowFocus) {          // B1: evita OK "preso" se o key-up se perdeu
            cancelPress();
            handler.removeCallbacks(longRun);
        }
    }

    // ------------------------------------------------------------------ tamanho
    private float sheetMax() { return dp(149); }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = Math.round(padX * 2 + wOpen);
        int h = Math.round(padT + rowClock + sheetMax() + padB);
        setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
    }

    private float rowHeight(int m) { return m == MODE_CLOCK ? rowClock : rowBase; }

    /** Alturas da folha derivadas do CSS (padding 2/14 + conteudo + hint 10+14). Ajuste fino na TV real. */
    private float sheetHeight(int m) {
        switch (m) {
            case MODE_VOLUME: return dp(149);
            case MODE_WIFI: case MODE_SOURCE: return dp(146);
            case MODE_WEATHER: return dp(114);
            case MODE_MUSIC: return dp(113);
            case MODE_NEWS: return dp(44) + (newsLayout != null ? newsLayout.getHeight() : dp(41));
            case MODE_CLOCK: case MODE_GAMING: case MODE_TRANSFER: return dp(65);
            case MODE_MUTE: return dp(40);
            default: return dp(89);                  // remote, nowifi
        }
    }

    // ------------------------------------------------------------------ render (state -> view)
    private long now() { return SystemClock.uptimeMillis(); }

    private void go(Tween t, float to, int dur, int delay, Interpolator ip) {
        if (reduceMotion || firstRender) t.set(to); else t.go(to, dur, delay, ip, now());
    }

    private static int idxOf(int color) { return color == ROSE ? 1 : (color == AMBER ? 2 : 0); }

    private long contentKey() {
        final DynamicBarModel s = model;
        long detail;
        switch (s.mode) {
            case MODE_MUSIC: {
                detail = s.track * 2L + (s.playing ? 1 : 0);
                DynamicBarModel.Track[] tr = s.tracks;
                if (tr != null && s.track >= 0 && s.track < tr.length && tr[s.track] != null) {
                    detail = detail * 31 + (tr[s.track].title == null ? 0 : tr[s.track].title.hashCode());
                    detail = detail * 31 + (tr[s.track].artist == null ? 0 : tr[s.track].artist.hashCode());
                    detail = detail * 31 + tr[s.track].dur;
                }
                break;
            }
            case MODE_NEWS: {
                detail = ((long) s.news * 100000L + s.rot) * 2L + (s.fresh ? 1 : 0);
                String[] nl = s.newsList;
                if (nl != null && nl.length > 0) {
                    int i = ((s.news + s.rot) % nl.length + nl.length) % nl.length;
                    String h = nl[i];
                    detail = detail * 31 + (h == null ? 0 : h.hashCode());
                }
                break;
            }
            case MODE_SOURCE: {
                detail = s.src;
                String[] srcs = s.sources;
                if (srcs != null && s.src >= 0 && s.src < srcs.length) {
                    String src = srcs[s.src];
                    detail = detail * 31 + (src == null ? 0 : src.hashCode());
                }
                break;
            }
            default:
                detail = 0;
        }
        return ((long) s.mode << 40) | detail;
    }

    private void render() {
        final DynamicBarModel s = model;

        // acento (--ac muda na hora, transicao de cor .35s)
        int target = ACCENT[s.mode];
        if (target != accTo) {
            if (firstRender || reduceMotion) { ac = accFrom = accTo = target; accT.set(1f); }
            else { accFrom = ac; accTo = target; accT.set(0f); accT.go(1f, 350, 0, CubicBezier.EASE_OUT, now()); }
            accIdx = idxOf(target);
        }

        // aberto/fechado: largura 520ms + folha (abre 170ms com delay 70, fecha 130ms)
        if (firstRender || s.expanded != lastExpanded) {
            lastExpanded = s.expanded;
            go(wT, s.expanded ? wOpen : wClosed, 520, 0, CubicBezier.EASE);
            if (s.expanded) go(sheetT, 1f, 170, 70, CubicBezier.EASE_OUT);
            else go(sheetT, 0f, 130, 0, CubicBezier.EASE_OUT);
            if (!firstRender) rebuildTexts();
        }

        // hairline / shimmer
        hairKind = s.mode == MODE_MUSIC ? 1 : 0;
        go(hairA, hairKind != 0 ? 1f : 0f, 250, 0, CubicBezier.EASE_OUT);
        boolean sh = s.mode == MODE_REMOTE;
        if (sh != shimOn) { shimOn = sh; shimT0 = (sh && !reduceMotion) ? now() : -1; }

        // troca de conteudo: fade-out 90ms -> troca -> fade-in 90ms (so quando a "assinatura" muda)
        long k = contentKey();
        if (k != lastKey) {
            lastKey = k;
            handler.removeCallbacks(swapRun);
            if (firstRender || reduceMotion) put();
            else { go(contentT, 0f, 90, 0, CubicBezier.EASE_OUT); handler.postDelayed(swapRun, 90); }
        } else {
            size();
        }
        patch();

        String say = say();
        if (!say.equals(lastSay)) { lastSay = say; if (!firstRender) announceForAccessibility(say); }

        firstRender = false;
        invalidate();
    }

    /** put(): equivalente ao rowEl.innerHTML = ... depois de 90ms. */
    private void put() {
        shown = model.mode;
        if (shown != MODE_MUSIC) tpFocus = -1;
        if (shown == MODE_VOLUME) volT.set(model.vol / 100f);   // elemento novo: sem transicao
        rebuildTexts();
        go(contentT, 1f, 90, 0, CubicBezier.EASE_OUT);
        size();
        patch();
        invalidate();
    }

    private void size() {
        float h = rowHeight(shown) + (model.expanded ? sheetHeight(shown) : 0f);
        go(hT, h, 520, 0, CubicBezier.EASE);
    }

    /** patch(): so texto/valores, sem relayout. Tudo que o onDraw le como String sai daqui. */
    private void patch() {
        final DynamicBarModel s = model;
        volStr = Integer.toString(s.vol) + "%";
        xferStr = "—";                                  // sem progresso ficticio de transferencia
        posStr = DynamicBarModel.fmt((int) s.pos);
        go(volT, s.vol / 100f, 140, 0, CubicBezier.EASE);
        float r = hairKind == 1 ? s.pos / s.tracks[s.track].dur : 0f;
        if (r < lastR) { hairP.set(r); }             // volta ao zero sem varrer ao contrario
        else go(hairP, r, 500, 0, CubicBezier.LINEAR);
        lastR = r;
        go(hairG, (hairKind == 1 && !s.playing) ? 0f : 1f, 300, 0, CubicBezier.EASE_OUT);
        if (shown == MODE_VOLUME) chipText = volStr;
        else if (shown == MODE_TRANSFER) chipText = xferStr;
    }

    private void updateClock() {
        date.setTime(System.currentTimeMillis());
        clockStr = fmtHm.format(date);
    }

    private String say() {
        final DynamicBarModel s = model;
        switch (s.mode) {
            case MODE_VOLUME: return "Volume " + s.vol + " por cento";
            case MODE_WIFI: return "Wi-Fi conectado, sinal bom";
            case MODE_WEATHER: return "Clima em " + info.city + ": " + info.temp + ", " + info.weatherDesc;
            case MODE_MUSIC: return (s.playing ? "Tocando: " : "Pausado: ") + s.tracks[s.track].title + ", " + s.tracks[s.track].artist;
            case MODE_NEWS: return "Notícia " + (s.news + 1) + " de " + s.newsList.length + ": " + s.headline();
            case MODE_CLOCK: return "Relógio";
            case MODE_SOURCE: return "Fonte " + s.sources[s.src];
            case MODE_MUTE: return "Mudo ativado";
            case MODE_GAMING: return "Modo jogo";
            case MODE_TRANSFER: return "Nenhuma transferência ativa";
            case MODE_REMOTE: return info.remoteActive
                    ? "Acesso remoto. PIN " + info.remotePin.replaceAll("\\s+", "").replaceAll("(.)", "$1 ").trim()
                    : "Central remota desligada";
            default: return "Sem Wi-Fi";
        }
    }

    // ------------------------------------------------------------------ conteudo da linha (V.* do app.js)
    private String ellip(String s, TextPaint p, float avail) {
        if (avail <= 0f) return "";
        return TextUtils.ellipsize(s, p, avail, TextUtils.TruncateAt.END).toString();
    }

    private float chipWidth(int kind, String text) {
        switch (kind) {
            case CHIP_BARS: return dp(18) + dp(24);
            case CHIP_PIN: return spacedWidth(text, tPin, tPin.getTextSize() * 0.14f) + dp(24);
            case CHIP_TEXT: return tChip.measureText(text) + dp(24);
            default: return 0f;
        }
    }

    private float spacedWidth(String s, Paint p, float spacing) {
        float w = 0;
        for (int i = 0; i < s.length(); i++) w += p.measureText(s, i, i + 1) + spacing;
        return w;
    }

    private void drawSpaced(Canvas c, String s, float x, float y, Paint p, float spacing) {
        for (int i = 0; i < s.length(); i++) {
            c.drawText(s, i, i + 1, x, y, p);
            x += p.measureText(s, i, i + 1) + spacing;
        }
    }

    private void rebuildTexts() {
        final DynamicBarModel s = model;
        snapPlaying = s.playing; snapSrc = s.src;
        rev = false; chipKind = CHIP_NONE; chipText = "";
        String title = "", sub = "";
        switch (shown) {
            case MODE_VOLUME: rIcon = SvgIcons.VOL; title = "Volume"; sub = "Saída · " + info.output.toLowerCase(new Locale("pt", "BR")); chipKind = CHIP_TEXT; chipText = volStr; break;
            case MODE_WIFI: rIcon = SvgIcons.WIFI; title = "Wi-Fi"; sub = info.ssid + " · conectado"; chipKind = CHIP_BARS; break;
            case MODE_WEATHER: rIcon = SvgIcons.SUN; title = info.city; sub = info.weatherDesc; chipKind = CHIP_TEXT; chipText = info.temp; break;
            case MODE_MUSIC: {
                Track t = s.tracks[s.track], n = s.tracks[(s.track + 1) % s.tracks.length];
                title = t.title; sub = t.artist; nextStr = n.title + " · " + n.artist; durStr = DynamicBarModel.fmt(t.dur);
                break;
            }
            case MODE_NEWS:
                rIcon = SvgIcons.NEWS; title = s.headline();
                sub = "NOTÍCIAS · " + (s.news + 1) + "/" + s.newsList.length + (s.fresh ? " · atualizado" : "");
                chipKind = CHIP_TEXT; chipText = "OK ›"; rev = true; break;
            case MODE_CLOCK:
                date.setTime(System.currentTimeMillis());
                title = fmtWeek.format(date); sub = fmtDay.format(date); break;
            case MODE_SOURCE: rIcon = SvgIcons.SRC; title = "Fonte"; sub = s.sources[s.src]; chipKind = CHIP_TEXT; chipText = "INPUT"; break;
            case MODE_MUTE: rIcon = SvgIcons.MUTE; title = "MUDO"; sub = "Som desativado"; chipKind = CHIP_TEXT; chipText = "OK ativa"; break;
            case MODE_GAMING: rIcon = SvgIcons.GAME; title = "MODO JOGO"; sub = "Sem ajuste de jogo ativo"; chipKind = CHIP_TEXT; chipText = info.gameLatency; break;
            case MODE_TRANSFER: rIcon = SvgIcons.XFER; title = "TRANSFERÊNCIA"; sub = info.xferName; chipKind = CHIP_TEXT; chipText = xferStr; break;
            case MODE_REMOTE: rIcon = SvgIcons.LOCK; title = "REMOTO";
                sub = info.remoteActive ? "Digite o PIN no celular" : "Servidor desligado";
                chipKind = CHIP_PIN; chipText = info.remoteActive ? info.remotePin : "—"; break;
            default: rIcon = SvgIcons.NOWIFI; title = "SEM WI-FI"; sub = "Rede indisponível"; chipKind = CHIP_TEXT; chipText = "Offline"; break;
        }
        // largura disponivel p/ o bloco de texto (usa a largura-alvo da barra)
        float W = s.expanded ? wOpen : wClosed;
        float x0 = dp(12) + (shown == MODE_CLOCK ? dp(4) + tBig.measureText("00:00") + dp(10)
                : dp(26) + dp(10));
        float right = W - dp(12);
        if (chipKind != CHIP_NONE) right -= chipWidth(chipKind, chipText) + dp(12);
        if (shown == MODE_MUSIC) right -= dp(94) + dp(12);
        float avail = right - x0;
        rTitle = ellip(title, tTitle, avail);
        rSub = ellip(sub, tSub, avail);

        // headline da folha de noticias (quebra em linhas)
        if (shown == MODE_NEWS) {
            newsLayout = new StaticLayout(s.headline(), tHead, Math.round(wOpen - dp(28) - dp(4)),
                    Layout.Alignment.ALIGN_NORMAL, 1.15f, 0f, false);
        }
    }

    // ------------------------------------------------------------------ desenho
    private void apply(Paint p, Shader sh, Matrix m) { sh.setLocalMatrix(m); p.setShader(sh); }

    /** linear-gradient(<ang>deg) do CSS sobre o retangulo x,y,w,h, para shaders em espaco unitario (0..1 em x). */
    private void cssLinear(Matrix m, float dirX, float dirY, float x, float y, float w, float h) {
        final float len = Math.abs(w * dirX) + Math.abs(h * dirY);
        final float dx = dirX * len, dy = dirY * len;
        final float x0 = x + w * 0.5f - dx * 0.5f, y0 = y + h * 0.5f - dy * 0.5f;
        mv[0] = dx; mv[1] = -dy; mv[2] = x0;
        mv[3] = dy; mv[4] = dx; mv[5] = y0;
        mv[6] = 0f; mv[7] = 0f; mv[8] = 1f;
        m.setValues(mv);
    }

    private int ga(int color) {
        int a = (int) ((color >>> 24) * curA + 0.5f);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private int alpha(int rgb, float a) {
        int v = (int) (a * 255f + 0.5f);
        return (rgb & 0x00FFFFFF) | ((v < 0 ? 0 : (v > 255 ? 255 : v)) << 24);
    }

    private int acA(float a) { return alpha(ac, a * curA); }

    private static int lerpColor(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }

    private boolean stepAll(long n) {
        boolean a = false;
        a |= wT.step(n); a |= hT.step(n); a |= sheetT.step(n); a |= contentT.step(n);
        a |= accT.step(n); a |= focusT.step(n); a |= bumpT.step(n); a |= volT.step(n);
        a |= hairP.step(n); a |= hairA.step(n); a |= hairG.step(n);
        ac = (accT.cur >= 1f) ? accTo : lerpColor(accFrom, accTo, accT.cur);
        return a;
    }

    /** Sombra suave = camadas translucidas empilhadas (nada de BlurMaskFilter no caminho quente). */
    private void soft(Canvas c, float l, float t, float r, float b, float rr, float dx, float dy,
                      float spread, float blur, int rgb, float a, int layers) {
        if (a <= 0.003f) return;
        final int col = alpha(rgb, 1f - (float) Math.pow(1f - a, 1f / layers));
        fillP.setShader(null);
        fillP.setColor(col);
        for (int i = 0; i < layers; i++) {
            float g = spread + blur * 0.8f * (1f - 2f * (i + 0.5f) / layers);
            tmpR.set(l + dx - g, t + dy - g, r + dx + g, b + dy + g);
            if (tmpR.width() <= 0 || tmpR.height() <= 0) continue;
            float q = Math.max(0f, rr + g);
            c.drawRoundRect(tmpR, q, q, fillP);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        final boolean anim = stepAll(now());
        final float W = wT.cur, H = hT.cur;
        final float L = (getWidth() - W) * 0.5f, T = padT, R = L + W, B = T + H;
        barRect.set(L, T, R, B);

        c.save();
        final float sc = bumpT.cur;
        if (sc != 1f) c.scale(sc, sc, (L + R) * 0.5f, (T + B) * 0.5f);

        drawOuterShadows(c, L, T, R, B);
        drawGlass(c, L, T, W, H);

        // folha (nao posicionada no CSS: fica abaixo do reflexo/rim)
        final float rowH = rowHeight(shown);
        c.save();
        c.clipRect(barRect);
        if (sheetT.cur > 0.003f && contentT.cur > 0.003f) {
            curA = contentT.cur * sheetT.cur;
            drawSheet(c, L, T + rowH - dp(6) * (1f - sheetT.cur), W);
        }
        c.restore();

        drawReflexAndShade(c, L, T, R, B, W, H);
        drawRim(c, L, T, R, B, W, H);
        final boolean shimAnim = drawShimmer(c, L, T, W, H);

        // linha (posicionada, acima do shimmer)
        c.save();
        c.clipRect(barRect);
        curA = contentT.cur;
        if (curA > 0.003f) drawRow(c, L, T, W, rowH);
        c.restore();

        curA = 1f;
        drawHair(c, L, R, B);
        c.restore();

        if (anim || shimAnim) postInvalidateOnAnimation();
    }

    private void drawOuterShadows(Canvas c, float L, float T, float R, float B) {
        // Sombra simples e leve (1 passo) em vez de 15 camadas pesadas para 512MB.
        fillP.setShader(null);
        fillP.setColor(0x44000000);
        tmpR.set(L, T + dp(3), R, B + dp(5));
        c.drawRoundRect(tmpR, rad, rad, fillP);

        // Anel de foco limpo e nitido (sem halo borrado marrom).
        final float f = focusT.cur;
        if (f > 0.01f) {
            strokeP.setStrokeWidth(dp(1.8f));
            strokeP.setColor(alpha(0xFFFFFFFF, 0.92f * f));
            tmpR.set(L - dp(2.5f), T - dp(2.5f), R + dp(2.5f), B + dp(2.5f));
            c.drawRoundRect(tmpR, rad + dp(2.5f), rad + dp(2.5f), strokeP);
        }
    }

    private void drawGlass(Canvas c, float L, float T, float W, float H) {
        if (backSh != null) {
            getLocationInWindow(loc);
            backM.setScale(backRefW / (float) backBmpW, backRefH / (float) backBmpH);
            backM.postTranslate(-loc[0], -loc[1]);
            apply(backP, backSh, backM);
            c.drawRoundRect(barRect, rad, rad, backP);
        } else {
            fillP.setShader(null);
            fillP.setColor(0xEA12151E);
            c.drawRoundRect(barRect, rad, rad, fillP);
        }
        cssLinear(glassM, D160X, D160Y, L, T, W, H);
        apply(glassP, glassSh, glassM);
        c.drawRoundRect(barRect, rad, rad, glassP);
    }

    private void drawReflexAndShade(Canvas c, float L, float T, float R, float B, float W, float H) {
        final int a = (int) (255f * (0.75f + 0.25f * focusT.cur));
        reflexRadM.setScale(1.2f * W, 0.9f * H);
        reflexRadM.postTranslate(L, T);
        apply(reflexP, reflexRadSh, reflexRadM);
        reflexP.setAlpha(a);
        c.drawRoundRect(barRect, rad, rad, reflexP);
        cssLinear(reflexLinM, D115X, D115Y, L, T, W, H);
        apply(reflexP, reflexLinSh, reflexLinM);
        reflexP.setAlpha(a);
        c.drawRoundRect(barRect, rad, rad, reflexP);

        final float sh = Math.min(H, dp(24));          // sombra interna inferior (inset 0 -12px 24px -14px)
        shadeM.setScale(1f, sh);
        shadeM.postTranslate(0f, B - sh);
        apply(shadeP, shadeSh, shadeM);
        c.drawRoundRect(barRect, rad, rad, shadeP);
    }

    private void drawRim(Canvas c, float L, float T, float R, float B, float W, float H) {
        final float h = dp(0.5f);
        rim.set(L + h, T + h, R - h, B - h);
        cssLinear(rimM, D150X, D150Y, L, T, W, H);
        apply(rimP, rimSh, rimM);
        c.drawRoundRect(rim, rad - h, rad - h, rimP);
    }

    /** Shimmer: 3 passadas de 2.2s com --ease, so em REMOTO/TRANSFERENCIA. */
    private boolean drawShimmer(Canvas c, float L, float T, float W, float H) {
        if (!shimOn || shimT0 < 0) return false;
        final long e = now() - shimT0;
        if (e >= 3 * 2200L) { shimT0 = -1; return false; }
        final float p = CubicBezier.EASE.getInterpolation((e % 2200L) / 2200f);
        cssLinear(shimM, D105X, D105Y, L, T, W, H);
        shimM.postTranslate((p * 2f - 1f) * W, 0f);
        apply(shimP, shimSh, shimM);
        c.drawRoundRect(barRect, rad, rad, shimP);
        return true;
    }

    private void drawHair(Canvas c, float L, float R, float B) {
        final float ha = hairA.cur;
        if (ha < 0.01f) return;
        // Linha de progresso acima da borda inferior (nao sobrepoe o contorno da pilula).
        final float hl = L + dp(22), hr = R - dp(22), hb = B - dp(6f), ht = hb - dp(2.5f), rr = dp(1.5f);
        if (hr <= hl) return;
        fillP.setShader(null);
        fillP.setColor(alpha(0xFFFFFF, 0.14f * ha));
        tmpR.set(hl, ht, hr, hb);
        c.drawRoundRect(tmpR, rr, rr, fillP);
        final float w = (hr - hl) * hairP.cur;
        if (w < 0.5f) return;
        final int col = hairKind == 1 ? lerpColor(GREY, GOLD, hairG.cur) : GOLD;
        fillP.setShader(null);
        fillP.setColor(alpha(col, ha));
        tmpR.set(hl, ht, hl + w, hb);
        c.drawRoundRect(tmpR, Math.min(rr, w / 2f), rr, fillP);
    }

    // ------------------------------------------------------------------ helpers de texto/icone
    private float cyOff(Paint p) { return -(p.ascent() + p.descent()) * 0.5f; }

    private void txt(Canvas c, String s, float x, float centerY, TextPaint p, int color) {
        p.setColor(ga(color));
        c.drawText(s, x, centerY + cyOff(p), p);
    }

    private void drawIcon(Canvas c, SvgIcons.Icon ic, float cx, float cy, float size, int color) {
        final float s = size / 24f;
        c.save();
        c.translate(cx - size / 2f, cy - size / 2f);
        c.scale(s, s);
        if (!ic.stroke.isEmpty()) { iconStrokeP.setColor(color); c.drawPath(ic.stroke, iconStrokeP); }
        if (!ic.fill.isEmpty()) { iconFillP.setColor(color); c.drawPath(ic.fill, iconFillP); }
        c.restore();
    }

    private void drawBars(Canvas c, float x, float bottom, int n, boolean useAccent) {
        final float[] hs = BAR_H;
        for (int i = 0; i < 4; i++) {
            fillP.setShader(null);
            fillP.setColor(i < n ? (useAccent ? acA(1f) : ga(TEXT)) : ga(0x3DFFFFFF));
            final float bx = x + i * dp(5);
            tmpR.set(bx, bottom - dp(hs[i]), bx + dp(3), bottom);
            c.drawRoundRect(tmpR, dp(2), dp(2), fillP);
        }
    }

    // ------------------------------------------------------------------ .row
    private void drawRow(Canvas c, float L, float T, float W, float rowH) {
        final float R = L + W, midY = T + rowH * 0.5f;
        float x = L + dp(12);

        if (shown == MODE_CLOCK) {
            x += dp(4);
            txt(c, clockStr, x, midY, tBig, TEXT);
            x += tBig.measureText("00:00") + dp(10);
        } else if (shown == MODE_MUSIC) {
            drawArt(c, x, midY - dp(13));
            x += dp(26) + dp(10);
        } else {
            drawIconBadge(c, x, midY - dp(13));
            x += dp(26) + dp(10);
        }

        float right = R - dp(12);
        if (shown == MODE_MUSIC) {
            right -= dp(94);
            drawTransport(c, right, midY);
            right -= dp(10);
        }
        if (chipKind != CHIP_NONE) {
            final float cw = chipWidth(chipKind, chipText);
            drawChip(c, right - cw, midY, cw, chipText);
            right -= cw + dp(10);
        }

        // bloco de texto (2 linhas compactas), recortado na area disponivel
        c.save();
        c.clipRect(x, T, Math.max(x, right), T + rowH);
        final float top = midY - dp(13.5f);
        if (rev) {
            drawSpaced2(c, rSub, x, top + dp(5.5f), tSubAcc, tSubAcc.getTextSize() * 0.06f, acA(1f));
            txt(c, rTitle, x, top + dp(12) + dp(8), tTitle, TEXT);
        } else {
            txt(c, rTitle, x, top + dp(8), tTitle, TEXT);
            txt(c, rSub, x, top + dp(17) + dp(5.5f), tSub, DIM);
        }
        c.restore();
    }

    private void drawSpaced2(Canvas c, String s, float x, float cy, TextPaint p, float spacing, int color) {
        p.setColor(color);
        drawSpaced(c, s, x, cy + cyOff(p), p, spacing);
    }

    private void drawIconBadge(Canvas c, float x, float y) {
        final float s = dp(26), r = s / 2f;
        c.save();
        c.translate(x, y);
        iconBgP.setShader(iconBgSh[accIdx]);
        iconBgP.setAlpha((int) (255f * curA));
        c.drawCircle(r, r, r, iconBgP);
        tmpR.set(dp(0.5f), dp(0.5f), s - dp(0.5f), s - dp(0.5f));
        strokeP.setStrokeWidth(dp(1));
        strokeP.setColor(ga(0x55FFFFFF));
        c.drawArc(tmpR, 205f, 130f, false, strokeP);
        c.restore();
        drawIcon(c, icons[rIcon], x + r, y + r, dp(15), ga(ac));
    }

    private void drawArt(Canvas c, float x, float y) {
        final float s = dp(26);
        c.save();
        c.translate(x, y);
        c.rotate(110f, s / 2f, s / 2f);
        artP.setShader(artSh);
        artP.setAlpha((int) (255f * curA));
        tmpR.set(0, 0, s, s);
        c.drawRoundRect(tmpR, dp(8), dp(8), artP);
        c.restore();
    }

    private static final float[] BAR_H = {5f, 8f, 11f, 14f};
    private final int[] tpIds = new int[3];          // reutilizado (zero-alloc por frame)
    private float tpLeft, tpMidY;                    // geometria dos botoes (hit-test do toque)

    private void drawTransport(Canvas c, float x, float midY) {
        tpLeft = x; tpMidY = midY;
        tpIds[0] = SvgIcons.PREV;
        tpIds[1] = snapPlaying ? SvgIcons.PAUSE : SvgIcons.PLAY;
        tpIds[2] = SvgIcons.NEXT;
        for (int i = 0; i < 3; i++) {
            final float cx = x + dp(15) + i * dp(32), cy = midY, r = dp(15);
            if (tpFocus == i) {                          // :focus -> anel 2px + glow 14px
                soft(c, cx - r, cy - r, cx + r, cy + r, r, 0, 0, dp(0), dp(14), ac, 0.5f * curA, 3);
                fillP.setShader(null);
                fillP.setColor(acA(0.95f));
                c.drawCircle(cx, cy, r + dp(2), fillP);
            }
            fillP.setShader(null);
            fillP.setColor(i == 1 ? ga(0x2BFFFFFF) : (tpFocus == i ? ga(0xFF14161C) : 0));
            if (i == 1 || tpFocus == i) c.drawCircle(cx, cy, r, fillP);
            drawIcon(c, icons[tpIds[i]], cx, cy, dp(15), ga(TEXT));
        }
    }

    private void drawChip(Canvas c, float x, float midY, float w, String text) {
        final float h = dp(26);
        tmpR.set(x, midY - h / 2f, x + w, midY + h / 2f);
        fillP.setShader(null);
        fillP.setColor(ga(CARD));
        c.drawRoundRect(tmpR, h / 2f, h / 2f, fillP);
        tmpR.inset(dp(0.5f), dp(0.5f));
        strokeP.setStrokeWidth(dp(1));
        strokeP.setColor(ga(CARD_LINE));
        c.drawRoundRect(tmpR, h / 2f, h / 2f, strokeP);
        if (chipKind == CHIP_BARS) {
            drawBars(c, x + dp(12), midY + dp(7), info.wifiBars, true);
        } else if (chipKind == CHIP_PIN) {
            tPin.setColor(ga(TEXT));
            drawSpaced(c, text, x + dp(12), midY + cyOff(tPin), tPin, tPin.getTextSize() * 0.14f);
        } else {
            txt(c, text, x + dp(12), midY, tChip, TEXT);
        }
    }

    // ------------------------------------------------------------------ .sheet
    private void drawCard(Canvas c, float x, float y, float w, float h, String label, String value,
                          boolean on, int iconId, int bars, boolean fc) {
        final float r16 = dp(16);
        cardR.set(x, y, x + w, y + h);
        fillP.setShader(null);
        fillP.setColor(on ? acA(0.2f) : ga(CARD));
        c.drawRoundRect(cardR, r16, r16, fillP);
        cardR.inset(dp(0.5f), dp(0.5f));
        strokeP.setStrokeWidth(dp(1));
        strokeP.setColor(on ? acA(0.55f) : ga(CARD_LINE));
        c.drawRoundRect(cardR, r16 - dp(0.5f), r16 - dp(0.5f), strokeP);
        strokeP.setColor(ga(0x1AFFFFFF));                       // inset 0 1px 0 branco .1
        c.drawLine(x + dp(12), y + dp(1.5f), x + w - dp(12), y + dp(1.5f), strokeP);

        if (fc) {
            final float cx = x + w * 0.5f;
            tCardL.setTextAlign(Paint.Align.CENTER); tCardV.setTextAlign(Paint.Align.CENTER);
            txt(c, label, cx, y + dp(15.5f), tCardL, DIM);
            drawIcon(c, icons[iconId], cx, y + dp(35), dp(18), acA(1f));
            txt(c, value, cx, y + dp(56.5f), tCardV, TEXT);
            tCardL.setTextAlign(Paint.Align.LEFT); tCardV.setTextAlign(Paint.Align.LEFT);
            return;
        }
        txt(c, label, x + dp(12), y + dp(15.5f), tCardL, DIM);
        float vx = x + dp(12);
        final float vy = y + dp(23) + (iconId >= 0 ? dp(10) : dp(8.5f));
        if (iconId >= 0) {
            drawIcon(c, icons[iconId], vx + dp(10), vy, dp(20), ga(TEXT));
            vx += dp(28);
        }
        txt(c, value, vx, vy, tCardV, TEXT);
        if (bars > 0) drawBars(c, vx + tCardV.measureText(value) + dp(8), vy + dp(7), bars, true);
    }

    private void drawHint(Canvas c, String s, float cx, float top) {
        tHint.setColor(ga(DIM));
        c.drawText(s, cx, top + dp(7) + cyOff(tHint), tHint);
    }

    private void grid(Canvas c, float x0, float y, float iw, int cols, String[][] cells, int activeIdx) {
        final float gap = dp(8), cw = (iw - gap * (cols - 1)) / cols, ch = dp(49);
        for (int i = 0; i < cells.length; i++) {
            final float cx = x0 + (i % cols) * (cw + gap), cy = y + (i / cols) * (ch + gap);
            drawCard(c, cx, cy, cw, ch, cells[i][0], cells[i][1], i == activeIdx, -1, 0, false);
        }
    }


    private String[][] srcCells = new String[DEFAULT_SOURCES.length][2];

    private void drawSheet(Canvas c, float L, float sheetTop, float W) {
        final float x0 = L + dp(14), iw = W - dp(28), cxm = x0 + iw * 0.5f;
        final float y = sheetTop + dp(2);
        switch (shown) {
            case MODE_VOLUME: {
                drawVolumeTrack(c, x0, y);
                final float cx = x0 + dp(56) + dp(12), cw = iw - dp(68);
                drawCard(c, cx, y, cw, dp(52), "Saída de áudio", info.output, false, SvgIcons.OUT, 0, false);
                drawCard(c, cx, y + dp(60), cw, dp(49), "Wi-Fi", info.ssid, false, -1, info.wifiBars, false);
                drawHint(c, "◀ ▶ ajusta · OK muda o som", cxm, y + dp(109) + dp(10));
                break;
            }
            case MODE_WIFI:
                grid(c, x0, y, iw, 2, wifiCells, -1);
                drawHint(c, "▲ recolhe", cxm, y + dp(106) + dp(10));
                break;
            case MODE_WEATHER: {
                final int n = Math.max(1, Math.min(4, info.forecast.length));
                final float gap = dp(8), cw = (iw - gap * (n - 1)) / n;
                for (int i = 0; i < n; i++)
                    drawCard(c, x0 + i * (cw + gap), y, cw, dp(74), info.forecast[i][0], info.forecast[i][1], false, SvgIcons.SUN, 0, true);
                drawHint(c, info.forecastRange, cxm, y + dp(74) + dp(10));
                break;
            }
            case MODE_MUSIC: {
                tTime.setColor(ga(DIM));
                final float cy = y + dp(9) + cyOff(tTime);
                tTime.setTextAlign(Paint.Align.LEFT);
                c.drawText(posStr, x0 + dp(2), cy, tTime);
                tTime.setTextAlign(Paint.Align.RIGHT);
                c.drawText(durStr, x0 + iw - dp(2), cy, tTime);
                tTime.setTextAlign(Paint.Align.LEFT);
                drawCard(c, x0, y + dp(24), iw, dp(49), "A seguir", nextStr, false, -1, 0, false);
                drawHint(c, "◀ ▶ faixa · OK toca/pausa", cxm, y + dp(24) + dp(49) + dp(10));
                break;
            }
            case MODE_NEWS:
                if (newsLayout != null) {
                    c.save();
                    c.translate(x0 + dp(2), y + dp(4));
                    tHead.setColor(ga(TEXT));
                    newsLayout.draw(c);
                    c.restore();
                    drawHint(c, "OK próxima · segurar atualiza", cxm, y + dp(4) + newsLayout.getHeight() + dp(10));
                }
                break;
            case MODE_CLOCK:
                grid(c, x0, y, iw, 2, clockCells, -1);
                break;
            case MODE_SOURCE:
                for (int i = 0; i < srcCells.length; i++) { srcCells[i][0] = i == snapSrc ? "Ativa" : "Entrada"; srcCells[i][1] = model.sources[i]; }
                grid(c, x0, y, iw, 2, srcCells, snapSrc);
                drawHint(c, "◀ ▶ troca · OK confirma", cxm, y + dp(106) + dp(10));
                break;
            case MODE_MUTE:
                drawHint(c, "OK reativa o som · + / − volume", cxm, y + dp(10));
                break;
            case MODE_GAMING: grid(c, x0, y, iw, 2, gameCells, -1); break;
            case MODE_TRANSFER: grid(c, x0, y, iw, 2, xferCells, -1); break;
            case MODE_REMOTE:
                grid(c, x0, y, iw, 2, remoteCells, -1);
                drawHint(c, "OK cancela", cxm, y + dp(49) + dp(10));
                break;
            default:
                grid(c, x0, y, iw, 2, nowifiCells, -1);
                drawHint(c, "OK tenta novamente", cxm, y + dp(49) + dp(10));
                break;
        }
    }

    /** .vs: trilho 56x98 com preenchimento escalado por scaleY(vol/100) a partir da base. */
    private void drawVolumeTrack(Canvas c, float x, float y) {
        final float w = dp(56), h = dp(98), r = dp(20);
        tmpR.set(x, y, x + w, y + h);
        fillP.setShader(null);
        fillP.setColor(ga(0x14FFFFFF));
        c.drawRoundRect(tmpR, r, r, fillP);

        final float f = volT.cur;
        final float fh = h * f;
        if (fh > 0.5f) {
            clipP.reset();
            clipP.addRoundRect(tmpR, r, r, Path.Direction.CW);
            c.save();
            c.clipPath(clipP);
            final float ft = y + h - fh;
            volM.setScale(1f, fh);                                    // gradiente escala junto (transform do CSS)
            volM.postTranslate(x, ft);
            apply(volP, volFillSh[accIdx], volM);
            volP.setAlpha((int) (255f * curA));
            c.drawRect(x, ft, x + w, y + h, volP);
            final float gh = dp(12);                                  // box-shadow 0 -2px 10px ac .6
            volM.setScale(1f, gh);
            volM.postTranslate(x, ft - gh);
            apply(volP, volGlowSh[accIdx], volM);
            volP.setAlpha((int) (255f * curA));
            c.drawRect(x, ft - gh, x + w, ft, volP);
            c.restore();
        }
        tmpR.inset(dp(0.5f), dp(0.5f));
        strokeP.setStrokeWidth(dp(1));
        strokeP.setColor(ga(CARD_LINE));
        c.drawRoundRect(tmpR, r - dp(0.5f), r - dp(0.5f), strokeP);
    }

    // ------------------------------------------------------------------ entrada (D-pad)
    private boolean down, longFired;

    private void vol(int v) {
        model.setVol(v);
        handler.removeCallbacks(restoreRun);
        handler.postDelayed(restoreRun, 2000);
    }

    private void btn(int i) {
        if (i == 1) model.togglePlay(); else model.stepTrack(i == 2 ? 1 : -1);
    }

    private void act(int k) {
        final DynamicBarModel s = model;
        final int m = s.mode;
        if (k == K_D) { s.setOpen(true); return; }
        if (k == K_U) { s.setOpen(false); return; }
        if (k == K_L || k == K_R) {
            final int n = k == K_L ? -1 : 1;
            if (m == MODE_MUSIC) s.stepTrack(n);
            else if (m == MODE_NEWS) s.stepNews(n);
            else if (m == MODE_VOLUME || m == MODE_MUTE) vol(s.vol + n * 5);
            else if (m == MODE_SOURCE) s.stepSrc(n);
            else {
                // Cicla entre os modos uteis de TV (Relogio <-> Fonte <-> Wi-Fi).
                int[] tvModes = {MODE_CLOCK, MODE_SOURCE, MODE_WIFI};
                int idx = 0;
                for (int i = 0; i < tvModes.length; i++) if (tvModes[i] == m) { idx = i; break; }
                s.setMode(tvModes[DynamicBarModel.mod(idx + n, tvModes.length)]);
            }
            return;
        }
        if (k == K_LONG) {
            if (m == MODE_NEWS) { s.refreshNews(); handler.postDelayed(freshOffRun, 1600); }
            return;
        }
        if (m == MODE_MUSIC) s.togglePlay();
        else if (m == MODE_NEWS) s.stepNews(1);
        else if (m == MODE_VOLUME) s.setMode(MODE_MUTE);
        else if (m == MODE_MUTE) vol(s.vol);
        else if (m == MODE_SOURCE) s.stepSrc(1);
        else if (m == MODE_REMOTE) s.setMode(s.prev == MODE_REMOTE ? MODE_CLOCK : s.prev);
        else s.setOpen(!s.expanded);
    }

    private void pressStart() {
        if (down) return;
        down = true; longFired = false;
        handler.postDelayed(longRun, 600);
    }

    private void pressEnd() {
        if (!down) return;
        down = false;
        handler.removeCallbacks(longRun);
        if (longFired) return;
        if (tpFocus >= 0 && shown == MODE_MUSIC) btn(tpFocus); else act(K_OK);
    }

    private boolean musicRowShown() { return shown == MODE_MUSIC; }

    private void tpMove(int dir) {
        tpFocus = tpFocus < 0 ? 0 : ((tpFocus + dir) % 3 + 3) % 3;
        invalidate();
    }

    private static int modeForKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_1: return MODE_VOLUME;
            case KeyEvent.KEYCODE_2: return MODE_WIFI;
            case KeyEvent.KEYCODE_4: return MODE_MUSIC;
            case KeyEvent.KEYCODE_6: return MODE_CLOCK;
            case KeyEvent.KEYCODE_7: return MODE_SOURCE;
            case KeyEvent.KEYCODE_8: return MODE_MUTE;
            case KeyEvent.KEYCODE_R: return MODE_REMOTE;
            case KeyEvent.KEYCODE_N: return MODE_NOWIFI;
            default: return -1;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e) {
        if (e.isCtrlPressed() || e.isMetaPressed() || e.isAltPressed()) return super.onKeyDown(keyCode, e);
        final int kk;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: kk = K_L; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: kk = K_R; break;
            case KeyEvent.KEYCODE_DPAD_UP: kk = K_U; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: kk = K_D; break;
            default: kk = -1;
        }
        if (kk >= 0) {
            if (tpFocus >= 0 && musicRowShown()) {                 // foco fino nos botoes de transporte
                if (kk == K_L) tpMove(-1); else if (kk == K_R) tpMove(1);
            } else act(kk);
            return true;
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                if (e.getRepeatCount() == 0) pressStart();
                return true;
            case KeyEvent.KEYCODE_PLUS: case KeyEvent.KEYCODE_EQUALS: case KeyEvent.KEYCODE_NUMPAD_ADD:
                vol(model.vol + 5); return true;
            case KeyEvent.KEYCODE_MINUS: case KeyEvent.KEYCODE_NUMPAD_SUBTRACT:
                vol(model.vol - 5); return true;
            case KeyEvent.KEYCODE_TAB:
                if (!musicRowShown()) return super.onKeyDown(keyCode, e);
                tpMove(e.isShiftPressed() ? -1 : 1);
                return true;
            case KeyEvent.KEYCODE_M:
                tpFocus = -1;
                if (model.mode == MODE_MUTE) vol(model.vol); else model.setMode(MODE_MUTE);
                return true;
            default:
                final int m = modeForKey(keyCode);
                if (m >= 0) { tpFocus = -1; model.setMode(m); return true; }
        }
        return super.onKeyDown(keyCode, e);
    }

    // ------------------------------------------------------------------ toque / mouse (pointer events do protótipo)
    private int touchBtn = -1;
    private float touchDownX, touchDownY;

    private int hitTransport(float x, float y) {
        if (shown != MODE_MUSIC) return -1;
        for (int i = 0; i < 3; i++) {
            final float cx = tpLeft + dp(15) + i * dp(32);
            if (Math.abs(x - cx) <= dp(17) && Math.abs(y - tpMidY) <= dp(22)) return i;
        }
        return -1;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                requestFocus();
                touchDownX = e.getX();
                touchDownY = e.getY();
                touchBtn = hitTransport(touchDownX, touchDownY);
                if (touchBtn < 0) pressStart();
                return true;
            case MotionEvent.ACTION_UP:
                if (e.getX() < 0 || e.getY() < 0 || e.getX() > getWidth() || e.getY() > getHeight()) {
                    touchBtn = -1;
                    if (down) { down = false; handler.removeCallbacks(longRun); }
                    return true;
                }
                if (touchBtn >= 0) { final int b = touchBtn; touchBtn = -1; btn(b); }
                else { tpFocus = -1; pressEnd(); }
                return true;
            case MotionEvent.ACTION_CANCEL:
                touchBtn = -1;
                if (down) { down = false; handler.removeCallbacks(longRun); }
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent e) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_SPACE:
                pressEnd();
                return true;
            default:
                return super.onKeyUp(keyCode, e);
        }
    }

    // ------------------------------------------------------------------ Listener do modelo
    @Override
    public void onModelChanged(int action) {
        if (action == A_DATA) { buildCells(); }
        render();
        if (action == A_MODE && !reduceMotion) {
            final boolean alert = model.mode == MODE_MUTE || model.mode == MODE_GAMING || model.mode == MODE_TRANSFER
                    || model.mode == MODE_REMOTE || model.mode == MODE_NOWIFI;
            bumpT.set(alert ? 0.94f : 0.985f);
            bumpT.go(1f, 480, 0, CubicBezier.EASE, now());
            invalidate();
        }
        if (host != null) host.onBarChanged(action, model);
    }
}
