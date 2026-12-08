package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.util.Log;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/**
 * Camada de efeitos da Home (pedido do dono, 07/12: "ta muito escuro, morta a
 * UI", "pisque RGB como luzes refletivas", "animacao quando a musica toca").
 *
 * <p>Three levels, chosen by context (nunca o tempo todo):</p>
 * <ul>
 *   <li>IDLE: brilho ambiente suave no topo + respiracao lenta (responde "morta");</li>
 *   <li>MUSICA: aura/equalizador de luz reativo (sem FFT — Visualizer nao existe
 *       nesta ROM; alturas deterministicas no tempo, zero alloc por frame);</li>
 *   <li>ATIVA (barra/overlay em foco): pulso RGB com a cor configuravel, ciclo
 *       de matiz lento nas bordas (o "mouse RGB" da Dynbar).</li>
 * </ul>
 *
 * <p>Regras de origem do projeto: API 19 puro, zero alocacao em onDraw (Paint/
 * Rect/float finais no ctor; shaders recriados só em onSizeChanged), Java 7,
 * 30fps só quando ha algo animando (para sozinho quando idle), cor e intensidade
 * vem das Preferencias (overlay Ambiente), flash na troca de wallpaper.</p>
 */
public final class AuroraFxView extends View {

    /** Cores preset do overlay Ambiente (ordem fixa — o overlay depende dela). */
    static final int[] PRESETS = {
            0xFFFF3B30, 0xFFFF9500, 0xFFFFCC00, 0xFFA3E048, 0xFF34C759, 0xFF00C7BE,
            0xFF32ADE6, 0xFF0A84FF, 0xFF5E5CE6, 0xFFBF5AF2, 0xFFFF375F, 0xFFFFFFFF,
    };

    private static final int BANDS = 14;   // discreto: barras largas e calmas (dono: "cafona" -> menos, mais suave)
    private static final long FRAME_MS = 33L;          // ~30fps

    // Estado
    private int color = Theme.ACCENT;
    private int level = 50;                            // 0..100 (0 = desligado; default = prefs do HomeActivity)
    private boolean music;
    private boolean active;
    private long flashUntil;
    // Veu ESCURO (nunca branco: flash branco derrubava o contraste dos textos sobre
// o papel — dono: "com o wallpaper a visibilidade tá ruim").
private int flashColor = 0xFF060810;
    private long startedAt = android.os.SystemClock.uptimeMillis();

    // Objetos de desenho — final, zero alloc no onDraw
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.Rect dst = new android.graphics.Rect();
    private final float[] heights = new float[BANDS];
    private final float[] hsvTmp = new float[3];
    private LinearGradient topGlow;
    private RadialGradient bottomGlow;
    private int w, h;

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            invalidate();
            if (running()) postDelayed(this, FRAME_MS);
        }
    };

    public AuroraFxView(Context context) {
        super(context);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
        setFocusableInTouchMode(false);
    }

    // ------------------------------------------------------------- estado

    public void setColor(int argb) {
        // -1 = automatico (ainda sem cor do papel conectada): champagne discreto.
        color = (argb == -1 ? Theme.AMBER : argb) | 0xFF000000;
        rebuildShaders();   // os gradientes seguram a cor: sem isso a aura fica na cor velha
        kick();
    }

    public void setLevel(int zeroTo100) { level = Math.max(0, Math.min(100, zeroTo100)); kick(); }

    public void setMusic(boolean playing) {
        if (music != playing) {
            music = playing;
            Log.i("PhilcoFx", "music=" + playing);
            kick();
        }
    }

    public void setActive(boolean barActive) {
        if (active != barActive) {
            active = barActive;
            Log.i("PhilcoFx", "active=" + barActive);
            kick();
        }
    }

    /** Flash de crossfade na troca de wallpaper (e em selects do overlay). */
    public void flash() { flashUntil = android.os.SystemClock.uptimeMillis() + 260L; kick(); }

    /** Nivel efetivo: 0 idle, 1 musica, 2 ativa. */
    private int stage() {
        if (level <= 0) return 0;
        if (active) return 2;
        if (music) return 1;
        return 0;
    }

    private boolean running() {
        long now = android.os.SystemClock.uptimeMillis();
        return now < flashUntil || stage() > 0 || now - startedAt < 3000L;
    }

    private void kick() { removeCallbacks(loop); postDelayed(loop, FRAME_MS); }

    @Override protected void onSizeChanged(int nw, int nh, int ow, int oh) {
        super.onSizeChanged(nw, nh, ow, oh);
        w = nw; h = nh;
        rebuildShaders();
    }

    private void rebuildShaders() {
        if (w <= 0 || h <= 0) return;
        topGlow = new LinearGradient(0, 0, 0, h * 0.32f,
                new int[]{withAlpha(color, 0xFF), withAlpha(color, 0x00)}, null, Shader.TileMode.CLAMP);
        bottomGlow = new RadialGradient(w * 0.5f, h, h * 0.75f,
                new int[]{withAlpha(color, 0xFF), withAlpha(color, 0x00)}, null, Shader.TileMode.CLAMP);
    }

    private static int withAlpha(int argb, int a255) {
        return (a255 << 24) | (argb & 0x00FFFFFF);
    }

    @Override protected void onDraw(Canvas c) {
        if (w <= 0) return;
        int st = stage();
        long now = android.os.SystemClock.uptimeMillis();
        float t = (now - startedAt) / 1000f;
        float k = level / 100f;

        if (st >= 1) {
            // Aura/equalizador de luz: alturas deterministicas no tempo.
            fill.setShader(bottomGlow);
            int ga = (int) (st == 2 ? 14 * k : 10 * k);
            fill.setAlpha(ga);
            dst.set(0, h - (int) (h * 0.42f), w, h);
            c.drawRect(dst, fill);
            fill.setShader(null);

            float base = h * 0.10f;
            float bw = w / (float) BANDS;
            for (int i = 0; i < BANDS; i++) {
                float phase = i * 0.7f + t * (1.1f + (i % 5) * 0.13f);
                float v = (float) Math.abs(Math.sin(phase)) * (0.55f + 0.45f * (float) Math.abs(Math.sin(phase * 0.37f + 1.3f)));
                heights[i] = base * (0.18f + 0.82f * v);
            }
            bar.setColor(color);
            int ba = (int) ((st == 2 ? 26 : 18) * k);
            bar.setAlpha(ba);
            for (int i = 0; i < BANDS; i++) {
                float x = i * bw;
                float bh = heights[i];
                dst.set((int) x + 2, (int) (h - bh), (int) (x + bw) - 2, h);
                c.drawRect(dst, bar);
            }
        } else {
            // Idle: so o brilho ambiente do topo, respirando.
            fill.setShader(topGlow);
            float breathe = 0.75f + 0.25f * (float) Math.sin(t / 3.2f);
            fill.setAlpha((int) (9 * k * breathe));
            dst.set(0, 0, w, (int) (h * 0.32f));
            c.drawRect(dst, fill);
            fill.setShader(null);
        }

        if (st == 2) {
            // Pulso discreto: cor fixa, alpha respirando (sem ciclo de matiz = sem arco-iris cafona).
            float pulse = 0.5f + 0.5f * (float) Math.sin(t * 1.4f);
            fill.setColor(color);
            fill.setAlpha((int) ((int) (22 + 14 * pulse) * k));
            dst.set(0, 0, w, (int) (h * 0.06f));
            c.drawRect(dst, fill);
            dst.set(0, h - (int) (h * 0.06f), w, h);
            c.drawRect(dst, fill);
        }

        if (now < flashUntil) {
            float f = (flashUntil - now) / 260f;
            fill.setColor(flashColor);
            fill.setAlpha((int) (52 * f));
            dst.set(0, 0, w, h);
            c.drawRect(dst, fill);
        }
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(loop);
        super.onDetachedFromWindow();
    }
}