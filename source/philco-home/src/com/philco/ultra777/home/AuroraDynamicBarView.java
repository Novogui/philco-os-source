package com.philco.ultra777.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.Interpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * [kimi] Aurora Dynamic Bar — pill horizontal da Home, copiada do mock do dono.
 *
 * [beam] Redesenho de UX (pedido do dono, 02/12):
 *  - Volume: ajuste DIRETO pelo D-pad (◀ ▶ na linha "Ajustar volume" do submenu e
 *    long-press no item = silenciar). A barra deixa de ser só indicador.
 *  - Wi-Fi: a "alavanca" vertical sem sentido foi removida — agora mostra SSID e
 *    sinal de verdade; OK abre os ajustes de Wi-Fi.
 *  - Submenus: cada item do pill abre uma folha integrada ABAIXO da própria
 *    barra (não é diálogo flutuante). ▲▼ navegam as linhas, VOLTAR fecha.
 *  - Visual: hairlines, tipografia e Anéis de foco refinados; a folha desliza
 *    com a mesma curva da entrada do pill.
 *
 * Dados reais via setters chamados pela MainActivity; o relogio se atualiza por
 * minuto so quando a view esta anexada. Sem blur em tempo real e sem alocacao
 * por frame: o RGB usa shader/matriz reutilizados a ~12fps somente com musica.
 */
class AuroraDynamicBarView extends LinearLayout {

    interface Listener {
        void onVolumeClick();
        void onWifiClick();
        void onCenterClick();
        void onCenterLongClick();
        void onPrevClick();
        void onPlayClick();
        void onNextClick();
        // [beam] novos contratos do redesenho
        void onVolumeAdjust(int deltaPercent);
        void onVolumeMuteToggle();
        void onQuickSheet();
        void onOemSound();
        void onMusicApp();
        void onNewsRefresh();
        /** [fix] Manchete anterior/proxima direto: o ciclo de noticias e da Home. */
        void onNewsStep(boolean next);
        /** [dyncfg] Dono escolheu o que a barra mostra no centro. */
        void onCenterModePick(int mode);
        /** [cfg] Passo do volume (1..5) e liga/desliga do efeito aurora. */
        void onVolumeStepChange();
        void onRgbToggle();
        /** [HOME-BARFOCO-01] Prompts do assistente (respostas locais da Home). */
        void onAssistantPrompt(int prompt);
    }

    /** [beam] Folhas integradas (submenus) do pill. */
    private static final int SUB_NONE = 0, SUB_VOLUME = 1, SUB_WIFI = 2, SUB_MUSIC = 3, SUB_NEWS = 4,
            SUB_MODES = 5, SUB_ASSISTANT = 6;

    /** [dyncfg] Modos de conteudo do centro (espelham a preferencia da Home). */
    public static final int MODE_AUTO = 0, MODE_NEWS = 1, MODE_WEATHER = 2, MODE_SYSTEM = 3,
            MODE_CLOCK = 4, MODE_SOURCE = 5;

    private static final int TEXT = 0xFFF5F3EE;
    private static final int DIM = 0xFFB9C1CD;
    private static final int CYAN = 0xFF57D6D0;
    private static final int GOLD = 0xFFF2D68D;
    private static final int TRACK = 0x33FFFFFF;
    private static final int DIVIDER = 0x26FFFFFF;
    private static final int SHEET_BG_TOP = 0xE62A2036;
    private static final int SHEET_BG_BOTTOM = 0xE61B2431;
    // [motion] 83 ms = 12 fps: o gradiente RGB andava aos saltos e a borda parecia
    // "seca". A 33 ms (30 fps) o movimento fica continuo. Custo medido: 1 drawRoundRect
    // com shader por frame, <0,1% da GPU do SGX544 (ver analise de custo no handoff).
    // 60 fps (16 ms) seria 2x o custo para um ganco imperceptivel a 3 m — 30 basta.
    private static final long RGB_FRAME_MS = 33L; // ~30fps
    private static final long ENTRANCE_DURATION_MS = 180L;
    // [motion] esboço: --dur-open 170ms com atraso de 70ms, --dur-close 130ms. A folha
    // "espera" 70 ms antes de aparecer, o que a lê como saida da barra e nao colada nela.
    private static final long SHEET_DURATION_MS = 170L;
    private static final long SHEET_OPEN_DELAY_MS = 70L;
    private static final int VOLUME_STEP = 2; // pontos percentuais por toque de direcional (padrao)
    private int volumeStep = VOLUME_STEP;
    private boolean rgbEnabled = true;

    /** [eq] Mini equalizador que danca no ritmo da faixa. */
    private static final long FRAME_MS = 50L; // ~20fps: fluido sem custo de GPU
    private static final class MiniEqView extends View {
        private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint barTop = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path corner = new Path();
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                if (!isShown() || getWindowVisibility() != VISIBLE) return;
                invalidate();
                postDelayed(this, FRAME_MS);
            }
        };
        private boolean running;

        MiniEqView(Context context) {
            super(context);
            bar.setColor(0xFF57D6D0);
            barTop.setColor(0xFFF2D68D);
        }

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            running = true;
            removeCallbacks(tick);
            post(tick);
        }

        @Override protected void onDetachedFromWindow() {
            running = false;
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }

        @Override protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility == VISIBLE && running) { removeCallbacks(tick); post(tick); }
            else removeCallbacks(tick);
        }

        @Override protected void onDraw(Canvas canvas) {
            float[] levels = com.philco.ultra777.home.media.MusicLevels.get();
            int n = levels.length;
            float w = getWidth() / (float) n;
            float gap = w * 0.22f;
            float barWidth = w - gap;
            float base = getHeight() - dp2(2);
            for (int i = 0; i < n; i++) {
                float h = Math.max(dp2(3), levels[i] * (getHeight() - dp2(4)));
                float left = i * w + gap / 2f;
                // Barras com topo arredondado e uma faixa clara no alto (brilho).
                corner.rewind();
                float r = Math.min(barWidth / 2f, dp2(3));
                corner.moveTo(left, base);
                corner.lineTo(left, base - h + r);
                corner.quadTo(left, base - h, left + r, base - h);
                corner.lineTo(left + barWidth - r, base - h);
                corner.quadTo(left + barWidth, base - h, left + barWidth, base - h + r);
                corner.lineTo(left + barWidth, base);
                corner.close();
                canvas.drawPath(corner, bar);
                if (h > dp2(6)) {
                    canvas.save();
                    canvas.clipRect(left, base - h, left + barWidth, base - h + dp2(2.5f));
                    canvas.drawPath(corner, barTop);
                    canvas.restore();
                }
            }
        }

        private float dp2(float v) { return v * getResources().getDisplayMetrics().density; }
    }

    /** [cfg] Passo do volume escolhido pelo dono (1..5 pontos por toque). */
    void setVolumeStep(int step) { volumeStep = Math.max(1, Math.min(5, step)); }

    /** [cfg] Efeito aurora com musica (o dono pode desligar). */
    void setRgbEnabled(boolean enabled) {
        if (rgbEnabled == enabled) return;
        rgbEnabled = enabled;
        updateRgbAnimation();
    }
    private static final int ITEM_WIDTH = 118; // largura padrao dos itens do pill (harmonia)

    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);

    private final float density;
    private final Handler clock = new Handler();

    private final LinearLayout volBtn;
    private final LinearLayout wifiBtn;
    private final LinearLayout centerBtn;
    private final FrameLayout prevBtn;
    private final FrameLayout playBtn;
    private final FrameLayout nextBtn;
    private final TvGlyphView volumeGlyph;
    private final TextView volumeLabel;
    private final View volumeFill;
    private final View volumeThumb;
    private final TvGlyphView wifiGlyph;
    private final TextView wifiLabel;
    private final TextView wifiDetail;
    private final TextView nowPlayingLabel;
    private final TextView trackTitle;
    private final TextView trackArtist;
    /** [dyncfg] linha extra do centro (detalhes de clima/sistema); GONE nos outros modos. */
    private final TextView centerDetail;
    private final LinearLayout transportView;
    private final TvGlyphView playGlyph;
    private final TextView tempView;
    private final TextView weatherDesc;
    private final TvGlyphView weatherGlyph;
    private final com.philco.ultra777.home.ui.TrackedLabel clockView;
    /** [vibe] glifo do tile central (MUSIC em regime; P0s trocam via setStatus). */
    private final TvGlyphView artGlyph;
    /** [eq] mini equalizador no lugar da arte quando há faixa tocando. */
    private final MiniEqView miniEq;
    private final LinearLayout weatherSection;
    // [hybrid] dividerBeforeWeather/dividerBeforeClock removidos: os divisores do pill
    // eram filhos dele, e as zonas viraram cards da folha.
    private final GradientDrawable bgNormal;
    private final GradientDrawable sheetBackground;
    private final AuroraBorder auroraBorder = new AuroraBorder();
    /** [design] vidro/especular/rim/sombra do esboço 3, pré-renderizado (ver PillMaterial). */
    private final PillMaterial pillMaterial = new PillMaterial();
    /** O pill virou campo porque o onDraw precisa da sua geometria para posicionar o vidro. */
    private LinearLayout pill;
    /** [esboco] hairline de progresso sob o conteudo (S2 do porte). <0 = escondida. */
    private float progressFraction = -1f;
    private final Paint hairPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hairTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** [hybrid] largura da pílula recolhida, medida no esboço (styles.css --w). */
    private static final int PILL_W_DP = 396;
    /** [hybrid] largura da folha expandida (styles.css --w-open). */
    private static final int SHEET_W_DP = 468;
    /** [hybrid] a folha: irma do pill, com as zonas como cards. */
    private LinearLayout zonesPanel;

    /**
     * [motion] Tween proprio, portado do esboco (DynamicBarView.java:110-132).
     *
     * <p>Motivo de existir: nao uso {@link android.animation.ValueAnimator} para o morph.
     * A medicao provou que nesta TV o framework completa um ValueAnimator de 520 ms em
     * 13 ms MESMO com {@code settings get global animator_duration_scale = 1} — build
     * KitKat/Realtek forca a escala por um caminho que nao é a chave padrao. Este Tween
     * e avancado no onDraw e reposto por postInvalidateOnAnimation(): imune a escala.
     */
    private static final class Tween {
        float from, to, cur;
        long t0;
        int dur, delay;
        android.view.animation.Interpolator ip;
        boolean run;

        void set(float v) { from = to = cur = v; run = false; }

        void go(float target, int duration, int delayMs, android.view.animation.Interpolator i, long now) {
            if (target == to && !run) return;   // mesma meta: CSS tambem ignora
            from = cur; to = target; t0 = now; dur = duration; delay = delayMs; ip = i; run = true;
        }

        /** @return true se ainda animando (quem chama deve repostar o frame). */
        boolean step(long now) {
            if (!run) return false;
            long e = now - t0 - delay;
            if (e < 0) { cur = from; return true; }
            if (e >= dur) { cur = to; run = false; return false; }
            float t = (ip == null) ? (e / (float) dur) : ip.getInterpolation(e / (float) dur);
            cur = from + (to - from) * t;
            return true;
        }
    }

    /** Tween da largura do pill: 396 <-> 468 dp (--w / --w-open do esboco). */
    private final Tween widthT = new Tween();
    /** Tween do preenchimento do volume (140 ms, styles.css .vs b). */
    private Tween volT;
    private Runnable volTickRunnable;
    private android.view.animation.Interpolator volumeInterpolator;
    private boolean widthInit;

    {
        // mesma curva do esboco (--ease). Corre no inicializador de instancia porque
        // volumeInterpolator inicializado no campo ficaria null no primeiro uso.
        volumeInterpolator = com.philco.ultra777.home.ui.CubicBezier.APPLE;
    }
    private final android.view.ViewTreeObserver.OnGlobalFocusChangeListener globalFocus =
            new android.view.ViewTreeObserver.OnGlobalFocusChangeListener() {
                @Override public void onGlobalFocusChanged(View oldFocus, View newFocus) {
                    // [review] invalidar por QUALQUER troca de foco da janela (dock, Home)
                    // é desperdício, e o flag do anel pode ser cacheado de graça.
                    boolean inside = isWithin(pill, oldFocus) || isWithin(pill, newFocus);
                    if (!inside) return;
                    boolean has = pill != null && pill.findFocus() != null;
                    if (has != barHasFocus) {
                        barHasFocus = has;
                        invalidate();
                    } else if (has) {
                        // transição entre dois filhos do pill: o anel não muda de estado,
                        // mas o conteúdo do item focado sim.
                        invalidate();
                    }
                }
            };
    private boolean barHasFocus;
    private android.view.ViewTreeObserver focusObserver;

    /** Sobe de um view até a raiz: true se `v` está dentro de `root` (ou é `root`). */
    private static boolean isWithin(View root, View v) {
        if (root == null || v == null) return false;
        View p = v;
        while (p != null) {
            if (p == root) return true;
            Object parent = p.getParent();
            p = (parent instanceof View) ? (View) parent : null;
        }
        return false;
    }
    // [design] curva do porte Vision Pro: cubic-bezier(.32, .72, 0, 1).
    // PathInterpolator so existe na API 21; a TV eh KitKat (19), por isso a curva
    // eh resolvida em Java puro (ver ui/CubicBezier.java, testado offline).
    private final Interpolator entranceInterpolator = com.philco.ultra777.home.ui.CubicBezier.APPLE;
    private Listener listener;
    private boolean newsLayout;
    /** [fix] Tamanho atual do titulo do centro (Relogio usa 20sp; voltar precisa restaurar). */
    private float headlineSp = 16f;
    private boolean attached;
    private boolean musicPlaying;
    private long lastEntranceMs = -1000L;

    private int lastVolume = -1;
    private int lastWifiBars = -1;
    private boolean lastMuted = false;

    /** [beam] Folha de submenu: container + linha de ajuste de volume (atualizada ao vivo). */
    private LinearLayout submenuPanel;
    private TextView submenuAdjustValue;
    private View volumeAdjustRow;
    private View submenuOwner;
    private int openSubmenu = SUB_NONE;
    private int submenuSeq = 0; // identidade da folha aberta (evita callback de folha velha)

    /**
     * [beam] Stick/analógico: enquanto a linha "Ajustar volume" está focada, ◀ ▶
     * mudam o volume em vez de sair da linha (o dispatchSyntheticDpad da Home
     * perguntar aqui antes de buscar foco).
     */
    boolean handleSyntheticAdjust(int direction) {
        if (openSubmenu != SUB_VOLUME || volumeAdjustRow == null) return false;
        if (!volumeAdjustRow.isFocused()) return false;
        if (direction != View.FOCUS_LEFT && direction != View.FOCUS_RIGHT) return false;
        int delta = direction == View.FOCUS_RIGHT ? volumeStep : -volumeStep;
        int next = Math.max(0, Math.min(100, Math.max(0, lastVolume) + delta));
        if (submenuAdjustValue != null) setText(submenuAdjustValue, next + "%");
        if (listener != null) listener.onVolumeAdjust(delta);
        return true;
    }

    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            updateClock();
            // Agenda para o proximo minuto: relogio HH:mm nao precisa de tick por segundo.
            clock.postDelayed(this, millisToNextMinute());
        }
    };
    private final Runnable rgbTick = new Runnable() {
        @Override public void run() {
            if (!canAnimateRgb()) {
                updateRgbAnimation();
                return;
            }
            invalidate();
            clock.postDelayed(this, RGB_FRAME_MS);
        }
    };

    AuroraDynamicBarView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setOrientation(VERTICAL);
        setClipChildren(false);
        setWillNotDraw(false);
        bgNormal = buildAuroraBackground(false);
        sheetBackground = buildSheetBackground();

        // ---------------------------------------------------------------- pill
        pill = new LinearLayout(getContext());
        pill.setOrientation(HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setFocusable(false);
        pill.setFocusableInTouchMode(false);
        pill.setClickable(false);
        pill.setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        pill.setPadding(dp(14), dp(8), dp(14), dp(8));
        // [design] O GradientDrawable de antes era opaco (alfa 232) e cobriria o material novo.
        // O vidro do esboço (PillMaterial) é desenhado no onDraw da RAIZ, por trás do
        // conteúdo, então o pill fica sem fundo próprio.
        // [hybrid] largura FIXA de 396 dp (a do esboço) em vez de MATCH_PARENT: o root
        // agora é WRAP_CONTENT, e o pill é o que define a largura recolhida. A folha
        // mede 468 e o root cresce para ela quando abre.
        pill.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        addView(pill, new LayoutParams(dp(PILL_W_DP), -2));

        // [hybrid] folha com as ZONAS como cards (volume, wi-fi, clima, relogio).
        // Irma do pill, nao dentro: sobrepor de verdade exigiria re-parent + z-order e
        // mexeria na ordem de draw. Comeca GONE; quem alterna eh setSheetVisible().
        zonesPanel = new LinearLayout(getContext());
        zonesPanel.setOrientation(VERTICAL);
        zonesPanel.setVisibility(GONE);
        addView(zonesPanel, new LayoutParams(dp(SHEET_W_DP), -2));

        // 1) Volume: glifo + "VOL n%" + slider vertical focavel.
        //    [beam] OK abre o submenu (ajuste direto); long-press silencia.
        volBtn = makeFocusGroup(dp(10), dp(4), dp(14));
        LinearLayout volumeBox = column();
        volumeGlyph = new TvGlyphView(getContext(), TvGlyphView.VOLUME, TEXT);
        volumeBox.addView(volumeGlyph, new LayoutParams(dp(34), dp(34)));
        volumeLabel = label("VOL --%", 12, MEDIUM, TEXT);
        LayoutParams volumeLabelParams = wrap();
        volumeLabelParams.topMargin = dp(4);
        volumeBox.addView(volumeLabel, volumeLabelParams);
        volBtn.addView(volumeBox, wrap());
        volBtn.addView(verticalSlider(CYAN, true), sliderParams());
        volumeFill = lastFill;
        volumeThumb = lastThumb;
        volBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { openSubmenu(SUB_VOLUME); }
        });
        volBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (listener != null) listener.onVolumeMuteToggle();
                return true;
            }
        });
        // [beam] Larguras fixas e iguais para Volume e Wi-Fi: o pill fica simétrico e
        // calmo, em vez de um bloco largo e outro estreito.
        LayoutParams fixedItem = new LayoutParams(-1, -2);
        fixedItem.gravity = Gravity.CENTER_VERTICAL;
        // [hybrid] a zona sai do pill e vira card da folha (largura -1: preenche o card).
        zonesPanel.addView(volBtn, fixedItem);

        // 2) Wi-Fi: glifo + SSID + sinal. [beam] sem "alavanca": sinal nao se arrasta.
        wifiBtn = makeFocusGroup(dp(10), dp(4), dp(14));
        LinearLayout wifiBox = column();
        wifiBox.setGravity(Gravity.CENTER_HORIZONTAL);
        wifiGlyph = new TvGlyphView(getContext(), TvGlyphView.WIFI, TEXT);
        LayoutParams wifiGlyphParams = new LayoutParams(dp(38), dp(38));
        wifiGlyphParams.gravity = Gravity.CENTER_HORIZONTAL;
        wifiBox.addView(wifiGlyph, wifiGlyphParams);
        wifiLabel = label("Wi-Fi", 12, MEDIUM, TEXT);
        wifiLabel.setGravity(Gravity.CENTER_HORIZONTAL);
        LayoutParams wifiLabelParams = wrap();
        wifiLabelParams.topMargin = dp(3);
        wifiBox.addView(wifiLabel, wifiLabelParams);
        wifiDetail = label("conectado", 10, LIGHT, DIM);
        wifiDetail.setGravity(Gravity.CENTER_HORIZONTAL);
        LayoutParams wifiDetailParams = wrap();
        wifiDetailParams.topMargin = dp(1);
        wifiBox.addView(wifiDetail, wifiDetailParams);
        wifiBtn.addView(wifiBox, wrap());
        wifiBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { openSubmenu(SUB_WIFI); }
        });
        LayoutParams wifiItem = new LayoutParams(-1, -2);
        wifiItem.gravity = Gravity.CENTER_VERTICAL;
        zonesPanel.addView(wifiBtn, wifiItem);

        // 3) Centro: capa + NOW PLAYING/NOTICIAS/P0.
        centerBtn = makeFocusGroup(dp(10), dp(4), dp(14));
        FrameLayout art = new FrameLayout(getContext());
        art.setBackgroundDrawable(rounded(0x66FFFFFF, dp(8)));
        artGlyph = new TvGlyphView(getContext(), TvGlyphView.MUSIC, 0x66FFFFFF);
        art.addView(artGlyph, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
        // [eq] Ocupa o mesmo quadro da arte: so aparece com musica tocando.
        miniEq = new MiniEqView(getContext());
        miniEq.setVisibility(GONE);
        art.addView(miniEq, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER));
        LayoutParams artParams = new LayoutParams(dp(54), dp(54));
        artParams.gravity = Gravity.CENTER_VERTICAL;
        centerBtn.addView(art, artParams);

        LinearLayout trackBox = column();
        trackBox.setGravity(Gravity.LEFT);
        LayoutParams trackBoxParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        trackBoxParams.leftMargin = dp(12);
        nowPlayingLabel = label("NOW PLAYING", 9, MEDIUM, DIM);
        trackBox.addView(nowPlayingLabel, wrap());
        trackTitle = label("Nenhuma faixa", 16, MEDIUM, TEXT);
        trackBox.addView(trackTitle, wrap());
        trackArtist = label("", 13, LIGHT, DIM);
        trackBox.addView(trackArtist, wrap());
        centerDetail = label("", 11, LIGHT, 0xFF9FB0C4);
        centerDetail.setVisibility(GONE);
        trackBox.addView(centerDetail, wrap());
        centerBtn.addView(trackBox, trackBoxParams);
        centerBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (listener == null) return;
                if (dynHasTrackLocal()) listener.onCenterClick();
                else if (openSubmenu == SUB_NONE) openSubmenu(currentCenterSubmenu());
                else closeSubmenu();
            }
        });
        centerBtn.setOnLongClickListener(new OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                if (listener != null) listener.onCenterLongClick();
                return true;
            }
        });
        // [hybrid] peso 1f aqui era para dividir o espaco com as 5 zonas que moravam no pill.
    // Sobrando o centro sozinho, o peso colapsava: o pill media 323 px de altura em vez
    // de 96 e o texto empilhava. Sem peso, o centro pega o que sobra dos 396 - padding
    // - transporte (~248 px), que eh onde o esboco poe o titulo.
    LayoutParams centerParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        centerParams.gravity = Gravity.CENTER_VERTICAL;
        pill.addView(centerBtn, centerParams);

        transportView = new LinearLayout(getContext());
        transportView.setGravity(Gravity.CENTER_VERTICAL);
        transportView.setOrientation(HORIZONTAL);
        TvGlyphView prev = new TvGlyphView(getContext(), TvGlyphView.PLAY, DIM);
        prev.setRotation(180f);
        prevBtn = makeTransportButton(prev, dp(18), dp(36), dp(18), "Faixa anterior", false);
        prevBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (listener != null) listener.onPrevClick(); }
        });
        transportView.addView(prevBtn, new LayoutParams(dp(36), dp(36)));

        playGlyph = new TvGlyphView(getContext(), TvGlyphView.PLAY, TEXT);
        playBtn = makeTransportButton(playGlyph, dp(28), dp(44), dp(22), "Reproduzir ou pausar", true);
        playBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (listener != null) listener.onPlayClick(); }
        });
        LayoutParams playBtnParams = new LayoutParams(dp(44), dp(44));
        playBtnParams.leftMargin = dp(4);
        playBtnParams.rightMargin = dp(4);
        transportView.addView(playBtn, playBtnParams);

        TvGlyphView next = new TvGlyphView(getContext(), TvGlyphView.PLAY, DIM);
        nextBtn = makeTransportButton(next, dp(18), dp(36), dp(18), "Próxima faixa", false);
        nextBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { if (listener != null) listener.onNextClick(); }
        });
        transportView.addView(nextBtn, new LayoutParams(dp(36), dp(36)));

        LayoutParams transportParams = wrap();
        transportParams.gravity = Gravity.CENTER_VERTICAL;
        transportParams.leftMargin = dp(4);
        pill.addView(transportView, transportParams);

        nextBtn.setNextFocusRightId(R.id.shortcut_scenes);
        setTransportFocusable(false);
        // [hybrid] clima e relogio tambem viram cards da folha.
        LayoutParams cardItem = new LayoutParams(-1, -2);
        cardItem.gravity = Gravity.CENTER_VERTICAL;

        // 4) Clima (informação única na barra; card dedicado da Home esta GONE).
        weatherSection = column();
        tempView = label("--°C", 16, MEDIUM, TEXT);
        weatherSection.addView(tempView, wrap());
        weatherDesc = label("", 11, LIGHT, DIM);
        weatherDesc.setMaxWidth(dp(120));
        weatherSection.addView(weatherDesc, wrap());
        LayoutParams weatherBoxParams = wrap();
        weatherBoxParams.gravity = Gravity.CENTER_VERTICAL;
        zonesPanel.addView(weatherSection, cardItem);
        weatherGlyph = new TvGlyphView(getContext(), TvGlyphView.WEATHER, TEXT);
        LayoutParams weatherGlyphParams = new LayoutParams(dp(34), dp(34));
        weatherGlyphParams.leftMargin = dp(10);
        weatherGlyphParams.gravity = Gravity.CENTER_VERTICAL;
        zonesPanel.addView(weatherGlyph, weatherGlyphParams);

        // 5) Relogio (informação única na barra; relogio grande da Home esta GONE).
        // [design] tracking negativo do relogio grande do porte (-1.2px no palco):
        // da a leveza de "display" ao 21:47. TextView.setLetterSpacing eh API 21+,
        // por isso usa TrackedLabel (drawPosText, API 16).
        clockView = trackedLabel("--:--", 22, LIGHT, TEXT);
        clockView.setTrackingPx(com.philco.ultra777.home.ui.TrackedLabel.TRACK_CLOCK);
        LayoutParams clockParams = wrap();
        clockParams.gravity = Gravity.CENTER_VERTICAL;
        zonesPanel.addView(clockView, cardItem);

        // ------------------------------------------------- folha de submenu
        submenuPanel = new LinearLayout(getContext());
        submenuPanel.setOrientation(VERTICAL);
        submenuPanel.setPadding(dp(14), dp(2), dp(14), dp(10));
        submenuPanel.setBackgroundDrawable(sheetBackground);
        submenuPanel.setVisibility(GONE);
        addView(submenuPanel, new LayoutParams(dp(SHEET_W_DP), -2));

        updateClock();
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    // ---- dados reais (MainActivity chama quando algo muda) ----

    void setVolume(int percent, boolean muted) {
        int clamped = Math.max(0, Math.min(100, percent));
        lastVolume = clamped;
        lastMuted = muted;
        setText(volumeLabel, (muted ? "MUDO" : "VOL " + clamped + "%"));
        volBtn.setContentDescription("Volume " + (muted ? "mudo" : clamped + "%")
                + ". OK abre opcoes de audio, segurar silencia");
        volumeGlyph.setMuted(muted);
        volumeGlyph.setLevel(muted || clamped == 0 ? 0 : (clamped <= 50 ? 2 : 4));
        // Valor autoritario vindo da TV: sempre repinta slider e linha da folha.
        applySlider(volumeFill, volumeThumb, clamped);
        if (submenuAdjustValue != null) setText(submenuAdjustValue, muted ? "mudo" : clamped + "%");
    }

    void setWifi(boolean connected, int bars) { setWifi(connected, bars, ""); }

    /** [beam] SSID de verdade no lugar da antiga "alavanca" de sinal. */
    void setWifi(boolean connected, int bars, String ssid) {
        int safeBars = Math.max(0, Math.min(4, bars));
        lastWifiBars = safeBars;
        String name = TextUtils.isEmpty(ssid) ? "" : ssid.trim();
        if (!connected) {
            setText(wifiLabel, "Wi-Fi");
            setText(wifiDetail, "sem rede");
        } else if (name.length() > 0) {
            setText(wifiLabel, name);
            setText(wifiDetail, safeBars + "/4");
        } else {
            // [flaw] "conectado 3/4" convivia com o modo SSID ("3/4"): padrao unico.
            setText(wifiLabel, "Wi-Fi");
            setText(wifiDetail, safeBars + "/4");
        }
        wifiBtn.setContentDescription((connected ? "Wi-Fi conectado" : "Sem Wi-Fi")
                + ". OK mostra opcoes de rede");
        wifiGlyph.setLevel(connected ? Math.max(1, safeBars) : 0);
        wifiGlyph.setColor(connected ? TEXT : 0xFFFF8A80);
    }

    void setTrack(String title, String artist, boolean playing, boolean hasTrack) {
        setHeadlineMultiline(false);
        setHeadlineSize(16f);
        centerDetail.setVisibility(GONE);
        setMusicPlaying(hasTrack && playing);
        artGlyph.setType(TvGlyphView.MUSIC);
        artGlyph.setColor(0x66FFFFFF);
        // [flaw] Sem faixa, o rotulo "NOW PLAYING" e os botoes de transporte
        // mentiam: nada tocava. Agora vira a identidade do produto e o
        // transporte soma da tela.
        if (hasTrack) {
            setText(nowPlayingLabel, "NOW PLAYING");
            artGlyph.setVisibility(GONE);
            miniEq.setVisibility(VISIBLE);
            String resolvedTitle = TextUtils.isEmpty(title) ? "Nenhuma faixa" : title;
            String resolvedArtist = artist == null ? "" : artist;
            setText(trackTitle, resolvedTitle);
            setText(trackArtist, resolvedArtist);
            centerBtn.setContentDescription(resolvedTitle
                    + (TextUtils.isEmpty(resolvedArtist) ? "" : " - " + resolvedArtist)
                    + ". OK reproduz ou pausa, segurar atualiza noticias");
            transportView.setVisibility(VISIBLE);
        } else {
            setText(nowPlayingLabel, "PHILCOOS");
            miniEq.setVisibility(GONE);
            artGlyph.setVisibility(VISIBLE);
            setText(trackTitle, "Ultra 777");
            setText(trackArtist, "Sem faixa · OK abre opções");
            centerBtn.setContentDescription("Sem faixa. OK abre opcoes, segurar atualiza noticias");
            transportView.setVisibility(GONE);
        }
        setTransportFocusable(hasTrack);
        playGlyph.setColor(playing ? CYAN : (hasTrack ? TEXT : DIM));
    }

    void setNews(String headline, int index, int total) {
        // Manchete longa respira em duas linhas; sem marquee nem animacao na TV.
        setMusicPlaying(false);
        setHeadlineMultiline(true);
        setHeadlineSize(16f);
        artGlyph.setType(TvGlyphView.NEWS);
        artGlyph.setColor(0xFF57D6D0);
        setText(nowPlayingLabel, total > 1 ? "NOTÍCIAS · " + (index + 1) + "/" + total : "NOTÍCIAS");
        String resolved = TextUtils.isEmpty(headline) ? "Sem notícias" : headline;
        setText(trackTitle, resolved);
        setText(trackArtist, "OK próxima · segurar atualiza");
        centerBtn.setContentDescription("Noticias: " + resolved + ". OK proxima, segurar atualiza");
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    /**
     * [vibe] Estado de sistema no centro da pill (P0: gaming, transferência,
     * central remota, mudo, sem Wi-Fi) — substitui o papel da ilha antiga.
     */
    void setStatus(int glyph, int accent, String label, String title, String subtitle) {
        setMusicPlaying(false);
        setHeadlineMultiline(false);
        setHeadlineSize(16f);
        artGlyph.setType(glyph);
        artGlyph.setColor(accent);
        setText(nowPlayingLabel, label);
        setText(trackTitle, title);
        setText(trackArtist, subtitle == null ? "" : subtitle);
        centerBtn.setContentDescription(label + ": " + title
                + (TextUtils.isEmpty(subtitle) ? "" : ". " + subtitle));
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    void setWeather(String temperature, String description, int code, boolean night) {
        setText(tempView, TextUtils.isEmpty(temperature) ? "--°C" : temperature);
        setText(weatherDesc, description == null ? "" : description);
        weatherGlyph.setWeatherCode(code);
        weatherGlyph.setWeatherNight(night);
        // [flaw] Sem dados de clima, a secao mostrava "--°C" com descricao vazia e
        // dois divisores soltos no meio do pill. Sem dados, a secao soma inteira.
        boolean hasWeather = !TextUtils.isEmpty(temperature);
        weatherSection.setVisibility(hasWeather ? VISIBLE : GONE);
        weatherGlyph.setVisibility(hasWeather ? VISIBLE : GONE);
        // [hybrid] os divisores do pill sairam com as zonas; sem dados de clima o card
        // da folha some inteiro, em vez de deixar divisor solto.
    }

    /** [dyncfg] Modo "Clima": o centro da barra vira os detalhes do tempo. */
    void setWeatherDetail(String label, String title, String line2, String line3) {
        setHeadlineMultiline(false);
        setMusicPlaying(false);
        setHeadlineSize(16f);
        artGlyph.setType(TvGlyphView.WEATHER);
        artGlyph.setColor(0xFF7FD8E8);
        setText(nowPlayingLabel, label);
        setText(trackTitle, title);
        setText(trackArtist, line2 == null ? "" : line2);
        setText(centerDetail, line3 == null ? "" : line3);
        centerDetail.setVisibility(TextUtils.isEmpty(line3) ? GONE : VISIBLE);
        centerBtn.setContentDescription(label + ": " + title
                + (TextUtils.isEmpty(line2) ? "" : ", " + line2)
                + (TextUtils.isEmpty(line3) ? "" : ", " + line3)
                + ". OK abre opcoes de conteudo");
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    /** [dyncfg] Modo "Sistema": estado do aparelho em uma linha so. */
    void setSystemDetail(String label, String title, String line2) {
        setHeadlineMultiline(false);
        setMusicPlaying(false);
        setHeadlineSize(16f);
        artGlyph.setType(TvGlyphView.APPS);
        artGlyph.setColor(GOLD);
        setText(nowPlayingLabel, label);
        setText(trackTitle, title);
        setText(trackArtist, line2 == null ? "" : line2);
        centerDetail.setVisibility(GONE);
        centerBtn.setContentDescription(label + ": " + title
                + (TextUtils.isEmpty(line2) ? "" : ", " + line2)
                + ". OK abre opcoes de conteudo");
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    /** [cfg] Modo "Relogio": hora grande + data no centro da barra. */
    void setCenterClock(String time, String dateLine) {
        setHeadlineMultiline(false);
        setMusicPlaying(false);
        setHeadlineSize(20f);
        artGlyph.setType(TvGlyphView.APPS);
        artGlyph.setColor(0xFF7FD8E8);
        setText(nowPlayingLabel, "RELÓGIO");
        setText(trackTitle, TextUtils.isEmpty(time) ? "--:--" : time);
        setText(trackArtist, dateLine == null ? "" : dateLine);
        centerDetail.setVisibility(GONE);
        centerBtn.setContentDescription("Relogio: " + trackTitle.getText()
                + (TextUtils.isEmpty(dateLine) ? "" : ", " + dateLine)
                + ". OK abre opcoes de conteudo");
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    /** [cfg] Modo "Fonte": qual entrada esta no ar + como trocar. */
    void setSourceDetail(String label, String title, String line2) {
        setHeadlineMultiline(false);
        setMusicPlaying(false);
        setHeadlineSize(16f);
        artGlyph.setType(TvGlyphView.ANTENNA);
        artGlyph.setColor(0xFF7FD8E8);
        setText(nowPlayingLabel, label);
        setText(trackTitle, title);
        setText(trackArtist, line2 == null ? "" : line2);
        centerDetail.setVisibility(GONE);
        centerBtn.setContentDescription(label + ": " + title
                + (TextUtils.isEmpty(line2) ? "" : ", " + line2)
                + ". OK abre opcoes de conteudo");
        setTransportFocusable(false);
        transportView.setVisibility(GONE);
    }

    /** [dyncfg] Modo em uso, para marcar "• em uso" na folha de escolha. */
    void setCenterMode(int mode) { centerMode = mode; }

    private int centerMode = MODE_AUTO;

    // ---- relogio ----

    private void updateClock() {
        setText(clockView, DateFormat.format("HH:mm", System.currentTimeMillis()));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        rebuildPillGeometry();
    }

    /** [hybrid] (Re)constrói contorno e vidro com a geometria do PILL. */
    private void rebuildPillGeometry() {
        if (pill == null) return;
        if (pill.getWidth() <= 0 || pill.getHeight() <= 0) return;
        float radius = Math.min(dp(48), pill.getHeight() / 2f);
        auroraBorder.rebuild(pill.getWidth(), pill.getHeight(), radius);
        pillMaterial.rebuild(pill.getWidth(), pill.getHeight(), radius);
    }

    /**
     * [hybrid] Abre/fecha a folha INTEIRA: o painel de zonas (cards) e o painel de
     * detalhe. Os dois são irmãos do pill; um GONE sem o outro deixaria a folha
     * pela metade. A ordem importa: GONE antes do requestFocus (armadilha do
     * setVisibility em pai derrubar foco — AGENTS.md).
     */
    private void setSheetVisible(boolean visible) {
        if (zonesPanel != null) zonesPanel.setVisibility(visible ? VISIBLE : GONE);
        submenuPanel.setVisibility(visible ? VISIBLE : GONE);
        morphPillWidth(visible);
    }

    /**
     * [motion] Morph de largura do porte do esboço (--dur-morph 520 ms). O pill é uma
     * View real com LayoutParams, então o morph traduz-se em animar a largura com
     * requestLayout por quadro — o demo faz o mesmo por desenho (W animado no onDraw).
     * Custo a MEDIR: 520 ms de passadas de layout podem pesar no SGX544; a baseline
     * medida eh CPU 9,6% / PSS 26,9 MB com musica. Se passar de ~15%, reprovo e volto
     * a arquitetura (view Canvas unica, como o demo).
     */
    private void morphPillWidth(boolean expanded) {
        if (pill == null || pill.getWidth() <= 0) return;
        final float to = dp(expanded ? SHEET_W_DP : PILL_W_DP);
        // [reduced-motion] equivalente do prefers-reduced-motion do CSS. Le
        // Settings.Global (a chave de System nao existe e o default 1f fazia o detector
        // nunca disparar). Com 0, o morph eh instantaneo por escolha do usuario.
        float scale = android.provider.Settings.Global.getFloat(
                getContext().getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (scale <= 0f) {
            widthT.set(to);
            setPillWidth(Math.round(to));
            return;
        }
        widthT.go(to, MORPH_MS, 0, entranceInterpolator, SystemClock.uptimeMillis());
        invalidate();
    }

    /** --dur-morph do esboco (styles.css). */
    private static final int MORPH_MS = 520;

    /** Sem alocação por quadro: só mexe no LayoutParams existente. */
    private void setPillWidth(int w) {
        android.view.ViewGroup.LayoutParams lp = pill.getLayoutParams();
        if (lp == null || lp.width == w) return;
        lp.width = w;
        pill.setLayoutParams(lp);
    }

    /**
     * [motion] Recuo sutil da pílula quando a folha abre. Feito no PILL (filho), não
     * na raiz: a raiz é WRAP_CONTENT e escalá-la moveria as margens. Não mexe em foco.
     */
    private void pillAnimateScale(float scale) {
        if (pill == null) return;
        pill.animate().cancel();
        pill.animate().scaleX(scale).scaleY(scale)
                .setDuration(240L)
                .setInterpolator(entranceInterpolator)
                .start();
    }

    @Override protected void onDraw(Canvas canvas) {
        // [motion] Tween da largura: avanca e reposta o frame. Imune a escala do
        // framework (que provou zerar ValueAnimator de 520 ms nesta TV — ver handoff).
        boolean morphing = widthT.step(SystemClock.uptimeMillis());
        if (morphing) postInvalidateOnAnimation();
        if (pill != null) {
            int w = Math.round(widthT.cur);
            if (w > 0 && pill.getWidth() != w) setPillWidth(w);
        }
        // [design] o material do esboço entra ANTES de super.onDraw: num ViewGroup o
        // onDraw roda antes dos filhos (dispatchDraw), então o vidro fica atrás do
        // conteúdo — que é onde o protótipo o põe (camada 1 de 7).
        // [design] Rebuild preguiçoso: onSizeChanged da RAIZ roda antes de os filhos serem
        // laid out (ViewGroup.layout chama super.layout antes de layoutar os filhos),
        // então pill.getWidth() ainda era 0 lá e o material nunca era construído.
        // [review] E também por geometria obsoleta: quando o pill mudava de altura
        // (manchete em 2 linhas, relógio 20sp), o vidro continuava com a medida velha.
        // [motion] matches() agora tambem cobre a LARGURA: durante o morph de 520 ms a
        // largura muda a cada quadro, e sem isto o material so reconstruiria no fim —
        // o vidro/rim/sombra ficariam 520 ms defasados em relacao a barra que cresce.
        // Custo real: ~31 reconstrucoes de 2 bitmaps em 520 ms, so durante o morph.
        if (pill != null && !pillMaterial.matches(pill.getWidth(), pill.getHeight())) {
            rebuildPillGeometry();
        }
        if (pillMaterial.isReady()) {
            // [review] lógica invertida: pill nulo significa "sem material", não "focado".
            boolean barFocused = pill != null && pill.findFocus() != null;
            canvas.save();
            canvas.translate(pill.getLeft(), pill.getTop());
            pillMaterial.draw(canvas, barFocused);
            canvas.restore();
        }
        // [esboco] hairline de progresso: fina linha dourada sob o conteudo do pill.
        // Antes de super.onDraw (fundo do conteudo), agora por cima do vidro.
        if (progressFraction >= 0f && pill != null && pill.getHeight() > 0) {
            float left = pill.getLeft() + dp(14);
            float right = pill.getLeft() + pill.getWidth() - dp(14);
            float y = pill.getTop() + pill.getHeight() - dp(3);
            hairTrackPaint.setStyle(Paint.Style.STROKE);
            hairTrackPaint.setStrokeWidth(dp(2));
            hairTrackPaint.setStrokeCap(Paint.Cap.ROUND);
            hairTrackPaint.setColor(0x26FFFFFF);
            canvas.drawLine(left, y, right, y, hairTrackPaint);
            hairPaint.setStyle(Paint.Style.STROKE);
            hairPaint.setStrokeWidth(dp(2));
            hairPaint.setStrokeCap(Paint.Cap.ROUND);
            hairPaint.setColor(GOLD);
            canvas.drawLine(left, y, left + (right - left) * progressFraction, y, hairPaint);
        }
        super.onDraw(canvas);
        // [hybrid] O contorno aurora usa a geometria do PILL, não da raiz: a raiz agora é
        // WRAP_CONTENT e mede max(pill=396, folha=468). Usando a raiz, a borda RGB
        // atravessaria 468 px em volta de uma pílula de 396 — "retângulo fantasma".
        canvas.save();
        canvas.translate(pill.getLeft(), pill.getTop());
        auroraBorder.draw(canvas, pill.getWidth(), pill.getHeight());
        canvas.restore();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (!auroraBorder.isReady()) {
            rebuildPillGeometry();
        }
        // [design] o anel de foco do esboço (0 0 0 2px acento .95) vive no bitmap do
        // material, que é pré-renderizado: sem invalidar na troca de foco o anel
        // demoraria um frame de RGB (83 ms) a aparecer.
        // [review] guardar o observer: getViewTreeObserver() no detach pode devolver outro
        // (merge/attach-info), e aí o remove não acharia o registro.
        focusObserver = getViewTreeObserver();
        focusObserver.addOnGlobalFocusChangeListener(globalFocus);
        clock.removeCallbacks(clockTick);
        clock.postDelayed(clockTick, millisToNextMinute());
        playEntrance();
        updateRgbAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        attached = false;
        // [review] o listener era registrado no attach e NUNCA removido: referência forte
        // do observer da janela sobre a view/Activity, e duplicação a cada reanexo.
        if (focusObserver != null) {
            focusObserver.removeOnGlobalFocusChangeListener(globalFocus);
            focusObserver = null;
        }
        barHasFocus = false;
        clock.removeCallbacks(clockTick);
        clock.removeCallbacks(rgbTick);
        // [fix] o tick do Tween do volume tambem precisa sair junto com a view.
        if (volTickRunnable != null) { removeCallbacks(volTickRunnable); volTickRunnable = null; }
        animate().cancel();
        auroraBorder.setMusicActive(false);
        auroraBorder.recycle();
        pillMaterial.recycle();
        setAlpha(1f);
        setTranslationY(0f);
        super.onDetachedFromWindow();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (changedView != this || clock == null) return;
        if (visibility == VISIBLE) {
            playEntrance();
        } else {
            animate().cancel();
            if (visibility != VISIBLE) closeSubmenu();
        }
        updateRgbAnimation();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (clock == null) return;
        if (visibility == VISIBLE) {
            playEntrance();
        } else {
            animate().cancel();
            if (visibility != VISIBLE) closeSubmenu();
        }
        updateRgbAnimation();
    }

    private void playEntrance() {
        if (!attached || !isShown() || getWindowVisibility() != VISIBLE) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastEntranceMs < 500L) return;
        lastEntranceMs = now;
        animate().cancel();
        setAlpha(0f);
        setTranslationY(-dp(10));
        animate().alpha(1f).translationY(0f)
                .setDuration(ENTRANCE_DURATION_MS)
                .setInterpolator(entranceInterpolator)
                .start();
    }

    /**
     * [esboco] Progresso da faixa (0..1) sob a barra. Passe negativo para esconder
     * a hairline (ex.: sem faixa). Early return sem invalidate se nada mudou.
     * Quem chama (MainActivity): 1x por segundo enquanto há faixa, passando
     * position/duration; -1 no stop/troca de faixa.
     */
    public void setProgress(float fraction) {
        float clamped = fraction < 0f ? -1f : Math.min(1f, Math.max(0f, fraction));
        if (clamped == progressFraction) return;   // early return: zero invalidate se nada mudou
        progressFraction = clamped;
        invalidate();
    }

    private void setMusicPlaying(boolean playing) {
        if (musicPlaying == playing) return;
        musicPlaying = playing;
        updateRgbAnimation();
    }

    private boolean canAnimateRgb() {
        return rgbEnabled && attached && musicPlaying && isShown() && getWindowVisibility() == VISIBLE;
    }

    private void updateRgbAnimation() {
        if (clock == null || auroraBorder == null) return;
        clock.removeCallbacks(rgbTick);
        boolean animateRgb = canAnimateRgb();
        auroraBorder.setMusicActive(animateRgb);
        invalidate();
        if (animateRgb) clock.postDelayed(rgbTick, RGB_FRAME_MS);
    }

    private long millisToNextMinute() {
        long now = System.currentTimeMillis();
        return 60000L - (now % 60000L) + 250L;
    }

    // ---------------------------------------------------------- submenus [beam]

    boolean isSubmenuOpen() { return openSubmenu != SUB_NONE; }

    /** [HOME-BARFOCO-01] Abre a folha do assistente direto (botão "Assistente" da Home). */
    public void openAssistant() { openSubmenu(SUB_ASSISTANT); }

    /**
     * [beam] Intercepta ◀ ▶ quando a folha de volume está aberta: o ajuste não
     * depende de a linha estar focada (era o bug do dono — a tecla chegava mas
     * ninguém a consumoia dentro da folha).
     */
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (openSubmenu == SUB_VOLUME && event.getAction() == KeyEvent.ACTION_DOWN) {
            int code = event.getKeyCode();
            if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                // getFocusedChild() devolve o CONTAINER focada (a folha), nao a
                // linha: o teste correto e hasFocus() na propria linha.
                boolean rowFocused = volumeAdjustRow != null && volumeAdjustRow.isFocused();
                boolean nothingFocused = getFocusedChild() == null;
                if (rowFocused || nothingFocused) {
                    int delta = code == KeyEvent.KEYCODE_DPAD_RIGHT ? volumeStep : -volumeStep;
                    int next = Math.max(0, Math.min(100, Math.max(0, lastVolume) + delta));
                    if (submenuAdjustValue != null) setText(submenuAdjustValue, next + "%");
                    if (listener != null) listener.onVolumeAdjust(delta);
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    int openSubmenuKind() { return openSubmenu; }

    void closeSubmenu() {
        if (submenuPanel == null || openSubmenu == SUB_NONE) return;
        // Devolve o ▼ do item do pill ao dock (a folha sai de cena).
        if (submenuOwner != null) submenuOwner.setNextFocusDownId(R.id.tile_smarttube);
        submenuOwner = null;
        openSubmenu = SUB_NONE;
        submenuSeq++;
        submenuPanel.removeAllViews();
        setSheetVisible(false);
        submenuAdjustValue = null;
        volumeAdjustRow = null;
        // Aurora do topo: devolve o foco ao pill para o D-pad nao ficar orfao.
        // [hybrid] as zonas sairam do pill: o alvo de volta agora eh o summaryRow
        // (centerBtn), nao volBtn.
        if (centerBtn != null) centerBtn.requestFocus();
        playEntrance();
    }

    private void openSubmenu(int kind) {
        if (submenuPanel == null) return;
        boolean same = openSubmenu == kind;
        submenuSeq++;
        openSubmenu = SUB_NONE;
        submenuPanel.removeAllViews();
        submenuAdjustValue = null;
        volumeAdjustRow = null;
        if (same) { // segundo OK no mesmo item fecha a folha
            setSheetVisible(false);
            return;
        }
        setSheetVisible(true);
        openSubmenu = kind;
        submenuOwner = kind == SUB_VOLUME ? volBtn : kind == SUB_WIFI ? wifiBtn : centerBtn;
        int seq = submenuSeq;
        View firstRow = null;
        switch (kind) {
            case SUB_VOLUME:
                firstRow = buildVolumeRows();
                break;
            case SUB_WIFI:
                firstRow = buildWifiRows();
                break;
            case SUB_MUSIC:
                firstRow = buildMusicRows();
                break;
            case SUB_NEWS:
                firstRow = buildNewsRows();
                break;
            case SUB_MODES:
                firstRow = buildModeRows();
                break;
            case SUB_ASSISTANT:
                firstRow = buildAssistantRows();
                break;
            default:
                firstRow = buildNewsRows();
                break;
        }
        if (firstRow != null) firstRow.requestFocus();
        attachSheetEscape(firstRow);
        addSheetHint();
        submenuPanel.setAlpha(0f);
        submenuPanel.setTranslationY(-dp(6));
        submenuPanel.animate().cancel();
        // [motion] atraso de 70 ms na abertura: a folha "sai" da barra em vez de
        // aparecer colada nela. No fechamento o atraso sai (--dur-close 130 ms).
        boolean opening = openSubmenu != SUB_NONE;
        submenuPanel.animate().alpha(1f).translationY(0f)
                .setDuration(opening ? SHEET_DURATION_MS : 130L)
                .setStartDelay(opening ? SHEET_OPEN_DELAY_MS : 0L)
                .setInterpolator(entranceInterpolator).start();
        // [motion] a pílula dá um recuo sutil quando a folha abre (0.985), o que faz a
        // folha parecer sairde trás dela em vez de empurrá-la. 240 ms, curva Apple.
        pillAnimateScale(opening ? 0.985f : 1f);
        // [motion] o painel de zones entra junto, com o mesmo atraso.
        if (zonesPanel != null) {
            zonesPanel.setAlpha(0f);
            zonesPanel.setTranslationY(-dp(6));
            zonesPanel.animate().cancel();
            zonesPanel.animate().alpha(1f).translationY(0f)
                    .setDuration(opening ? SHEET_DURATION_MS : 130L)
                    .setStartDelay(opening ? SHEET_OPEN_DELAY_MS : 0L)
                    .setInterpolator(entranceInterpolator).start();
        }
        if (seq != submenuSeq) return; // folha fechada durante a animacao
        updateRgbAnimation();
    }

    private int currentCenterSubmenu() {
        // Sem faixa e sem P0 o centro mostra noticias; com faixa, transporte.
        return transportView != null && transportView.getVisibility() == VISIBLE ? SUB_MUSIC : SUB_NEWS;
    }

    private boolean dynHasTrackLocal() {
        return transportView != null && transportView.getVisibility() == VISIBLE;
    }

    /**
     * [tester] SAIDA da folha pela primeira linha: ▲ fecha e devolve o foco ao
     * pill. Sem isso a linha "Ajustar volume" virava uma armadilha — ◀ ▶ muda o
     * volume (recurso pedido pelo dono) e ▲ não fazia nada para escapar.
     */
    private void attachSheetEscape(View firstRow) {
        if (firstRow == null) return;
        final View row = firstRow;
        row.setOnKeyListener(new OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN
                        && keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    closeSubmenu();
                    return true;
                }
                return false;
            }
        });
    }

    /** [polish] Rodape de ajuda dentro da propria folha: o dono nao precisa decorar
     *  que botoes existem — a barra ensina na hora. */
    private void addSheetHint() {
        if (submenuPanel == null) return;
        TextView hint = label("▲▼ navegar    OK selecionar    VOLTAR fecha", 10, LIGHT, 0xFF9FB0C4);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(-1, -2);
        hintParams.topMargin = dp(8);
        submenuPanel.addView(hint, hintParams);
    }

    /** [beam] Linha da folha + divisor alinhado ao texto (ritmo de lista, sem ruido). */
    private void addSheetRow(LinearLayout panel, View row, boolean last) {
        row.setMinimumHeight(dp(44));
        if (row.getId() == View.NO_ID) row.setId(View.generateViewId());
        panel.addView(row, chainWidth());
        if (last) return;
        View line = new View(getContext());
        line.setBackgroundColor(0x1AFFFFFF);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(-1, dp(1));
        lineParams.leftMargin = dp(44);
        panel.addView(line, lineParams);
    }

    /** Linha da folha: glifo + rotulo (+ valor) + ação. */
    private View sheetRow(int glyph, String label, int accent, final int action, String hint) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setFocusable(true);
        row.setFocusableInTouchMode(true);
        row.setClickable(true);
        TvGlyphView icon = new TvGlyphView(getContext(), glyph, accent);
        row.addView(icon, new LayoutParams(dp(22), dp(22)));
        TextView title = label(label, 14, MEDIUM, TEXT);
        LayoutParams titleParams = new LayoutParams(0, -2, 1f);
        titleParams.leftMargin = dp(10);
        row.addView(title, titleParams);
        if (hint != null) {
            TextView hintView = label(hint, 12, LIGHT, DIM);
            row.addView(hintView, wrap());
        }
        final GradientDrawable focusBg = itemFocusBg(dp(14));
        row.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundDrawable(hasFocus ? focusBg : null);
            }
        });
        row.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { runSheetAction(action); }
        });
        // [fix] Id no momento da criacao: a cadeia ▲▼ e montada antes de a
        // proxima linha ser anexada — gerar o id so no addSheetRow deixava
        // setNextFocusDownId(NO_ID) e o ▼ caia no heurístico geometrico.
        row.setId(View.generateViewId());
        row.setContentDescription(label + (hint == null ? "" : ", " + hint));
        return row;
    }

    /** [beam] Linha de volume ajustavel: ◀ ▶ mudam o valor na hora (bug do dono). */
    private View buildVolumeRows() {
        LinearLayout adjust = new LinearLayout(getContext());
        adjust.setOrientation(HORIZONTAL);
        adjust.setGravity(Gravity.CENTER_VERTICAL);
        adjust.setPadding(dp(12), dp(10), dp(12), dp(10));
        adjust.setFocusable(true);
        adjust.setFocusableInTouchMode(true);
        adjust.setClickable(true);
        TvGlyphView icon = new TvGlyphView(getContext(), TvGlyphView.VOLUME, CYAN);
        adjust.addView(icon, new LayoutParams(dp(22), dp(22)));
        TextView title = label("Ajustar volume", 14, MEDIUM, TEXT);
        LayoutParams titleParams = new LayoutParams(0, -2, 1f);
        titleParams.leftMargin = dp(10);
        adjust.addView(title, titleParams);
        TextView left = label("◀", 13, MEDIUM, DIM);
        adjust.addView(left, wrap());
        submenuAdjustValue = label(lastMuted ? "mudo" : Math.max(0, lastVolume) + "%", 15, MEDIUM, TEXT);
        submenuAdjustValue.setMinWidth(dp(56));
        submenuAdjustValue.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(-2, -2);
        valueParams.leftMargin = dp(10);
        valueParams.rightMargin = dp(10);
        adjust.addView(submenuAdjustValue, valueParams);
        TextView right = label("▶", 13, MEDIUM, DIM);
        adjust.addView(right, wrap());
        final GradientDrawable focusBg = itemFocusBg(dp(14));
        adjust.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundDrawable(hasFocus ? focusBg : null);
            }
        });
        adjust.setContentDescription("Ajustar volume. Esquerda e direita mudam o volume da TV");
        adjust.setId(View.generateViewId());
        volumeAdjustRow = adjust;
        // ◀ ▶ são interceptados no dispatchKeyEvent da barra (nao dependem de a
        // linha estar focada), entao nao ha OnKeyListener aqui.

        View mute = sheetRow(TvGlyphView.VOLUME, lastMuted ? "Ativar som" : "Silenciar",
                0xFF80DEEA, 1, null);
        View oemSound = sheetRow(TvGlyphView.SETTINGS, "Som da TV", 0xFF70DCD2, 2, null);
        View sheet = sheetRow(TvGlyphView.SETTINGS, "Ajustes rápidos", GOLD, 3, "brilho · energia");
        // [cfg] Passo do volume: quem tem audicao sensivel escolhe 1 ponto.
        View step = sheetRow(TvGlyphView.VOLUME, "Passo do volume", 0xFF80DEEA, 26,
                volumeStep + (volumeStep == 1 ? " ponto" : " pontos"));
        // [cfg] Efeito aurora com musica (o dono pode desligar).
        View rgb = sheetRow(TvGlyphView.MUSIC, "Borda colorida com música", 0xFF7FD8E8, 27,
                rgbEnabled ? "ligada" : "desligada");
        // [HOME-BARFOCO-01] Assistente: respostas locais (hora, clima, fonte).
        View assistant = sheetRow(TvGlyphView.ASSISTANT, "Assistente", 0xFFB79AFF, 28,
                "respostas da Home");

        addSheetRow(submenuPanel, adjust, false);
        chain(submenuPanel, adjust, mute);
        addSheetRow(submenuPanel, mute, false);
        chain(submenuPanel, mute, oemSound);
        addSheetRow(submenuPanel, oemSound, false);
        chain(submenuPanel, oemSound, sheet);
        addSheetRow(submenuPanel, sheet, false);
        chain(submenuPanel, sheet, step);
        addSheetRow(submenuPanel, step, false);
        chain(submenuPanel, step, rgb);
        addSheetRow(submenuPanel, rgb, false);
        chain(submenuPanel, rgb, assistant);
        addSheetRow(submenuPanel, assistant, true);
        tailChain(assistant, adjust, volBtn);
        return adjust;
    }

    private View buildWifiRows() {
        boolean connected = wifiGlyph.getLevel() > 0;
        int bars = Math.max(0, lastWifiBars);
        String name = TextUtils.isEmpty(wifiLabel.getText()) ? "" : wifiLabel.getText().toString();
        View status = sheetRow(TvGlyphView.WIFI, connected ? "Conectado" : "Sem rede",
                connected ? TEXT : 0xFFFF8A80, -1,
                connected ? (name + " · " + bars + "/4") : "verifique o roteador");
        status.setFocusable(false);
        status.setClickable(false);
        View settings = sheetRow(TvGlyphView.SETTINGS, "Ajustes de Wi-Fi", CYAN, 4, null);
        addSheetRow(submenuPanel, status, false);
        addSheetRow(submenuPanel, settings, true);
        tailChain(settings, settings, wifiBtn);
        return settings;
    }

    private View buildMusicRows() {
        View prev = sheetRow(TvGlyphView.PLAY, "Faixa anterior", DIM, 5, null);
        View play = sheetRow(TvGlyphView.PLAY, "Reproduzir ou pausar", CYAN, 6,
                musicPlaying ? "tocando" : "pausada");
        View next = sheetRow(TvGlyphView.PLAY, "Próxima faixa", DIM, 7, null);
        View app = sheetRow(TvGlyphView.MUSIC, "Abrir app Música", GOLD, 8, null);
        addSheetRow(submenuPanel, prev, false);
        chain(submenuPanel, prev, play);
        addSheetRow(submenuPanel, play, false);
        chain(submenuPanel, play, next);
        addSheetRow(submenuPanel, next, false);
        chain(submenuPanel, next, app);
        addSheetRow(submenuPanel, app, true);
        tailChain(app, prev, centerBtn);
        return prev;
    }

    private View buildNewsRows() {
        View prev = sheetRow(TvGlyphView.NEWS, "Manchete anterior", DIM, 9, null);
        View next = sheetRow(TvGlyphView.NEWS, "Próxima manchete", DIM, 10, null);
        View refresh = sheetRow(TvGlyphView.NEWS, "Atualizar agora", CYAN, 11, null);
        // [dyncfg] O dono pode escolher o que a barra mostra no centro.
        View change = sheetRow(TvGlyphView.APPS, "Trocar conteúdo do centro", GOLD, 12, "6 opções");
        addSheetRow(submenuPanel, prev, false);
        chain(submenuPanel, prev, next);
        addSheetRow(submenuPanel, next, false);
        chain(submenuPanel, next, refresh);
        addSheetRow(submenuPanel, refresh, false);
        chain(submenuPanel, refresh, change);
        addSheetRow(submenuPanel, change, true);
        tailChain(change, prev, centerBtn);
        return prev;
    }

    /** [dyncfg] As opcoes de conteudo do centro, com a em uso marcada. */
    private View buildModeRows() {
        View auto = sheetRow(TvGlyphView.APPS, "Automático", GOLD, 20,
                centerMode == MODE_AUTO ? "• em uso" : "música · notícias · sistema");
        View news = sheetRow(TvGlyphView.NEWS, "Notícias", CYAN, 21,
                centerMode == MODE_NEWS ? "• em uso" : "manchetes internacionais");
        View weather = sheetRow(TvGlyphView.WEATHER, "Clima (detalhes)", 0xFF7FD8E8, 22,
                centerMode == MODE_WEATHER ? "• em uso" : "temperatura · máx/mín · cidade");
        View system = sheetRow(TvGlyphView.SETTINGS, "Sistema", 0xFF7FD8E8, 23,
                centerMode == MODE_SYSTEM ? "• em uso" : "volume · wi-fi · saída de áudio");
        View clock = sheetRow(TvGlyphView.APPS, "Relógio", 0xFF7FD8E8, 24,
                centerMode == MODE_CLOCK ? "• em uso" : "hora e data na tela");
        View source = sheetRow(TvGlyphView.ANTENNA, "Fonte de vídeo", 0xFF7FD8E8, 25,
                centerMode == MODE_SOURCE ? "• em uso" : "qual entrada está no ar");
        addSheetRow(submenuPanel, auto, false);
        chain(submenuPanel, auto, news);
        addSheetRow(submenuPanel, news, false);
        chain(submenuPanel, news, weather);
        addSheetRow(submenuPanel, weather, false);
        chain(submenuPanel, weather, system);
        addSheetRow(submenuPanel, system, false);
        chain(submenuPanel, system, clock);
        addSheetRow(submenuPanel, clock, false);
        chain(submenuPanel, clock, source);
        addSheetRow(submenuPanel, source, true);
        tailChain(source, auto, centerBtn);
        return auto;
    }

    /** [HOME-BARFOCO-01] Folha do assistente: respostas locais da Home, sem rede. */
    private View buildAssistantRows() {
        View summary = sheetRow(TvGlyphView.SETTINGS, "Resumo do dia", GOLD, 30,
                "hora · clima · fonte");
        View hours = sheetRow(TvGlyphView.SETTINGS, "Que horas são?", DIM, 31, null);
        View weather = sheetRow(TvGlyphView.WEATHER, "Clima agora", 0xFF7FD8E8, 32, null);
        View source = sheetRow(TvGlyphView.ANTENNA, "O que está na TV?", 0xFFB79AFF, 33, null);
        addSheetRow(submenuPanel, summary, false);
        chain(submenuPanel, summary, hours);
        addSheetRow(submenuPanel, hours, false);
        chain(submenuPanel, hours, weather);
        addSheetRow(submenuPanel, weather, false);
        chain(submenuPanel, weather, source);
        addSheetRow(submenuPanel, source, true);
        tailChain(source, summary, centerBtn);
        return summary;
    }

    private void runSheetAction(int action) {
        if (listener == null) return;
        switch (action) {
            case 1: listener.onVolumeMuteToggle(); break;
            case 2: listener.onOemSound(); break;
            case 3: listener.onQuickSheet(); break;
            case 4: listener.onWifiClick(); break;
            case 5: listener.onPrevClick(); break;
            case 6: listener.onPlayClick(); break;
            case 7: listener.onNextClick(); break;
            case 8: listener.onMusicApp(); break;
            case 9: listener.onNewsStep(false); break;
            case 10: listener.onNewsStep(true); break;
            case 11: listener.onNewsRefresh(); break;
            case 12: openSubmenu(SUB_MODES); break;   // trocar o conteudo do centro
            case 20: listener.onCenterModePick(MODE_AUTO); break;
            case 21: listener.onCenterModePick(MODE_NEWS); break;
            case 22: listener.onCenterModePick(MODE_WEATHER); break;
            case 23: listener.onCenterModePick(MODE_SYSTEM); break;
            case 24: listener.onCenterModePick(MODE_CLOCK); break;
            case 25: listener.onCenterModePick(MODE_SOURCE); break;
            case 26: listener.onVolumeStepChange(); break;
            case 27: listener.onRgbToggle(); break;
            case 28: openSubmenu(SUB_ASSISTANT); break; // [HOME-BARFOCO-01] Assistente
            case 30: listener.onAssistantPrompt(0); break; // Resumo do dia
            case 31: listener.onAssistantPrompt(1); break; // Que horas são?
            case 32: listener.onAssistantPrompt(2); break; // Clima agora
            case 33: listener.onAssistantPrompt(3); break; // O que está na TV?
            default: break; // linha informativa
        }
        // Acoes pontais fecham a folha; ciclo de manchete e a folha de modos nao.
        if (action != 9 && action != 10 && action != 12 && action != 28) closeSubmenu();
    }

    private LinearLayout.LayoutParams chainWidth() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    /** Liga a linha atual à próxima (▲▼ dentro da folha). */
    private void chain(LinearLayout panel, View current, View next) {
        current.setNextFocusDownId(next.getId());
        next.setNextFocusUpId(current.getId());
    }

    /**
     * Fecha a cadeia: ▼ na ultima linha volta para a primeira e o item do pill
     * passa a apontar ▼ para a folha (em vez do dock) enquanto ela está aberta.
     */
    private void tailChain(View last, View first, View pillItem) {
        last.setNextFocusDownId(first.getId());
        if (pillItem != null) pillItem.setNextFocusDownId(first.getId());
    }

    // ------------------------------------------------------ construção auxiliar

    private View lastFill;
    private View lastThumb;

    /** Slider vertical: trilho + preenchimento de baixo para cima + thumb circular. */
    private FrameLayout verticalSlider(int accent, boolean withThumb) {
        FrameLayout frame = new FrameLayout(getContext());
        View track = new View(getContext());
        track.setBackgroundDrawable(rounded(TRACK, dp(2)));
        frame.addView(track, new FrameLayout.LayoutParams(dp(2), -1, Gravity.CENTER_HORIZONTAL));
        View fill = new View(getContext());
        fill.setBackgroundDrawable(rounded(accent, dp(2)));
        FrameLayout.LayoutParams fillParams =
                new FrameLayout.LayoutParams(dp(2), 0, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        frame.addView(fill, fillParams);
        View thumb = new View(getContext());
        thumb.setBackgroundDrawable(rounded(accent, dp(6)));
        frame.addView(thumb, new FrameLayout.LayoutParams(dp(10), dp(10),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        lastFill = fill;
        lastThumb = thumb;
        return frame;
    }

    private void applySlider(final View fill, final View thumb, int percent) {
        if (fill == null) return;
        final FrameLayout parent = (FrameLayout) fill.getParent();
        if (parent == null) return;
        // [fix] Cancela a cadeia de ticks ANTES de qualquer return: cada ajuste criava um
        // Runnable NOVO sem remover o post pendente do anterior (e o runnable posta o
        // CAMPO volTickRunnable) => o mesmo tick rodava N vezes por frame (harness JVM:
        // 5 ajustes = 5 ticks no quadro; com o cancel = 1). Era inofensivo porque o
        // Tween quase nunca rodava (o guard travava antes); com 1a2e428 ele roda em
        // TODO ajuste de volume, inclusive no repeat de tecla. Cancelar aqui tambem
        // garante que nenhum tick antigo sobreponha o valor aplicado direto.
        if (volTickRunnable != null) { removeCallbacks(volTickRunnable); volTickRunnable = null; }
        int height = parent.getHeight();
        if (height <= 0) {
            // Altura ainda nao medida (primeiro layout): reaplica quando souber.
            final int pending = Math.max(0, lastVolume);
            parent.post(new Runnable() {
                @Override public void run() { applySlider(fill, thumb, pending); }
            });
            return;
        }
        int target = (int) (height * Math.max(0, Math.min(100, percent)) / 100f);
        // [motion] O preenchimento do volume saltava de um valor para o outro: 0 -> 50%
        // era um corte seco. O esboco anima a barra de volume em 140 ms
        // (styles.css --dur-*.vs b). Mesma ideia do Tween da largura: imune a escala do
        // framework, que provou zerar ValueAnimator nesta TV.
        final int to = target;
        final int from = fill.getHeight();
        // [motion][causa raiz 04/12] O Tween de 140 ms do commit 640e3fc NUNCA rodou: o
        // guard era "if (volT == null || ...)" e o volT so era criado DEPOIS do return —
        // a primeira clausula era sempre verdadeira, entao o caminho animado era
        // inalcancavel em 100% dos casos (ate um salto 0->50%). O limiar de 2 dp era um
        // segundo bloqueio (passos reais de 1 ponto = 0,64 px na trilha de 64 px), mas
        // nunca chegava a ser avaliado (curto-circuito). Agora (1a2e428): o volT nasce
        // fora do guard e o limiar foi removido — o esboco anima qualquer mudanca
        // (styles.css .vs b). from <= 0 = preenchimento ainda vazio (volume 0% ou antes
        // do 1o layout), nao "trilha nao medida": a altura da trilha e testada no guard
        // "height <= 0" acima.
        if (from <= 0 || to == from) {
            // Sincroniza o Tween com o valor aplicado: sem isso o proximo go() partiria
            // de um cur defasado (salto de ~1 px).
            if (volT != null) volT.set(to);
            applySliderNow(fill, thumb, height, to);
            return;
        }
        final View f = fill, th = thumb;
        final int h = height;
        if (volT == null) { volT = new Tween(); volT.set(from); }   // primeiro uso: parte do valor atual
        volT.go(to, 140, 0, volumeInterpolator, SystemClock.uptimeMillis());
        volTickRunnable = new Runnable() {
            @Override public void run() {
                boolean running = volT.step(SystemClock.uptimeMillis());
                applySliderNow(f, th, h, Math.round(volT.cur));
                if (running) {
                    if (!post(volTickRunnable)) return;
                } else {
                    volTickRunnable = null;
                }
            }
        };
        if (!post(volTickRunnable)) applySliderNow(fill, thumb, height, to);
    }

    /** Sem alocação por quadro: só mexe nos LayoutParams existentes. */
    private void applySliderNow(View fill, View thumb, int height, int target) {
        android.view.ViewGroup.LayoutParams fp = fill.getLayoutParams();
        if (fp.height != target) { fp.height = target; fill.setLayoutParams(fp); }
        if (thumb != null) {
            FrameLayout.LayoutParams tp = (FrameLayout.LayoutParams) thumb.getLayoutParams();
            int offset = Math.max(0, Math.min(height - dp(10), target - dp(5)));
            if (tp.bottomMargin != offset) { tp.bottomMargin = offset; thumb.setLayoutParams(tp); }
        }
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(getContext());
        column.setOrientation(VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        return column;
    }

    private View divider() {
        View divider = new View(getContext());
        divider.setBackgroundColor(DIVIDER);
        return divider;
    }

    private LayoutParams dividerParams() {
        LayoutParams params = new LayoutParams(dp(1), dp(52));
        params.leftMargin = dp(14);
        params.rightMargin = dp(14);
        params.gravity = Gravity.CENTER_VERTICAL;
        return params;
    }

    private LayoutParams sliderParams() {
        LayoutParams params = new LayoutParams(dp(12), dp(64));
        params.leftMargin = dp(10);
        params.gravity = Gravity.CENTER_VERTICAL;
        return params;
    }

    private com.philco.ultra777.home.ui.TrackedLabel trackedLabel(
            String value, float sp, Typeface face, int color) {
        com.philco.ultra777.home.ui.TrackedLabel view =
                new com.philco.ultra777.home.ui.TrackedLabel(getContext());
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTypeface(face);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setIncludeFontPadding(false);
        view.setFocusable(false);
        view.setClickable(false);
        return view;
    }

    private TextView label(String value, float sp, Typeface face, int color) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTypeface(face);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setIncludeFontPadding(false);
        view.setFocusable(false);
        view.setClickable(false);
        return view;
    }

    private void setHeadlineMultiline(boolean multiline) {
        if (newsLayout == multiline) return;
        newsLayout = multiline;
        if (multiline) {
            trackTitle.setSingleLine(false);
            trackTitle.setMaxLines(2);
        } else {
            trackTitle.setSingleLine(true);
            trackTitle.setMaxLines(1);
        }
        trackTitle.setEllipsize(TextUtils.TruncateAt.END);
    }

    /** [fix] Relogio usa 20sp e Fonte 16sp; sem restaurar, o 20sp vazava para
     *  Noticias/Musica/Sistema depois de visitar o modo Relogio. */
    private void setHeadlineSize(float sp) {
        if (headlineSp == sp) return;
        headlineSp = sp;
        trackTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    }

    private void setTransportFocusable(boolean enabled) {
        if (!enabled && (prevBtn.hasFocus() || playBtn.hasFocus() || nextBtn.hasFocus())) {
            centerBtn.requestFocus();
        }
        prevBtn.setFocusable(enabled);
        prevBtn.setFocusableInTouchMode(enabled);
        prevBtn.setClickable(enabled);
        playBtn.setFocusable(enabled);
        playBtn.setFocusableInTouchMode(enabled);
        playBtn.setClickable(enabled);
        nextBtn.setFocusable(enabled);
        nextBtn.setFocusableInTouchMode(enabled);
        nextBtn.setClickable(enabled);
        centerBtn.setNextFocusRightId(enabled ? View.NO_ID : R.id.shortcut_scenes);
    }

    private LinearLayout makeFocusGroup(int padH, int padV, int radiusDp) {
        LinearLayout group = new LinearLayout(getContext());
        group.setOrientation(HORIZONTAL);
        group.setGravity(Gravity.CENTER_VERTICAL);
        group.setPadding(padH, padV, padH, padV);
        group.setFocusable(true);
        group.setFocusableInTouchMode(true);
        group.setClickable(true);
        group.setNextFocusDownId(R.id.tile_smarttube);
        final GradientDrawable focusBg = itemFocusBg(dp(radiusDp));
        group.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundDrawable(hasFocus ? focusBg : null);
                // [polish] Mesma linguagem do dock: o item focado cresce de leve.
                v.animate().cancel();
                v.animate().scaleX(hasFocus ? 1.05f : 1f).scaleY(hasFocus ? 1.05f : 1f)
                        .setDuration(120L).start();
            }
        });
        return group;
    }

    private FrameLayout makeTransportButton(View glyph, int glyphDp, int boxDp, int radiusDp,
                                            String contentDescription, boolean showIdleCircle) {
        FrameLayout btn = new FrameLayout(getContext());
        btn.setContentDescription(contentDescription);
        btn.setNextFocusDownId(R.id.tile_smarttube);
        btn.addView(glyph, new FrameLayout.LayoutParams(dp(glyphDp), dp(glyphDp), Gravity.CENTER));
        final GradientDrawable focusBg = itemFocusBg(dp(radiusDp));
        final GradientDrawable idleBg = showIdleCircle ? rounded(0x20FFFFFF, dp(radiusDp)) : null;
        btn.setBackgroundDrawable(idleBg);
        btn.setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                v.setBackgroundDrawable(hasFocus ? focusBg : idleBg);
            }
        });
        return btn;
    }

    private GradientDrawable itemFocusBg(int radiusPx) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0x28FFFFFF);
        shape.setCornerRadius(radiusPx);
        shape.setStroke(dp(1.5f), 0xDDFFFFFF);
        return shape;
    }

    private GradientDrawable buildAuroraBackground(boolean focused) {
        // [polish] Vidro com pontas aurora (rosa esq./ciano dir.) e uma borda
        // clara fina permanente: sem ela o pill parecia um retangulo chapado.
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xE8522E44, 0xE8262B33, 0xE8262B33, 0xE8203C40});
        shape.setCornerRadius(dp(48));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xDDFFFFFF : 0x40FFFFFF);
        return shape;
    }

    private GradientDrawable buildSheetBackground() {
        // [flaw] A folha tinha raio 24 e o pill 48: na emenda davam-se duas
        // curvas diferentes e pareciam dois cartazes colados. Mesma curvatura.
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{SHEET_BG_TOP, SHEET_BG_BOTTOM});
        shape.setCornerRadius(dp(48));
        shape.setStroke(dp(1), 0x33FFFFFF);
        return shape;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        return shape;
    }

    private LayoutParams wrap() { return new LayoutParams(-2, -2); }

    private static void setText(TextView view, CharSequence value) {
        if (TextUtils.equals(view.getText(), value)) return;
        view.setText(value == null ? "" : value);
    }

    private int dp(float value) { return (int) (value * density + 0.5f); }
}
