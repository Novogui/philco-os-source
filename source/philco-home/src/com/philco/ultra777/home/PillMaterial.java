package com.philco.ultra777.home;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * [design] Material da pílula da Dynamic Bar, portado 1:1 do esboço HTML/CSS
 * (prototypes/dynbar-esboco3/styles.css linhas 58-81).
 *
 * <p>O protótipo compõe 4 camadas com {@code backdrop-filter}. Na API 19 não há blur de
 * backdrop (RenderEffect é API 29, setBackgroundBlurRadius é API 31), então a solução é a
 * mesma do {@link AuroraBorder}: <b>pré-renderizar tudo 1 vez num Canvas de software</b> —
 * onde {@link BlurMaskFilter} funciona — e blitar com 1 draw call por frame.
 *
 * <pre>
 *   1 vidro      linear-gradient(160deg, rgba(56,62,78,.52), rgba(6,7,10,.76))
 *   2 especular  radial(120% 90% at 0 0, branco .22 → transparente 52%)
 *               + linear(115deg, branco .09 → 38% → 70% → branco .05)   opacidade .75 → 1 no foco
 *   3 rim        stroke 1px, linear(150deg, branco .28 → branco .04@36% → transparente@62% → preto .6)
 *   4 sombra     4 camadas de box-shadow (2 inset + 2 projetadas) + brilho de acento
 *   5 foco       0 0 0 2px acento .95 + 0 0 18px 1px acento .5
 * </pre>
 *
 * <p>Geometria medida em runtime no protótipo (GEOMETRIA_MEDIDA.md): pílula 396x56, raio 28,
 * sombra projetada alcançando ~22px abaixo. Por isso o bitmap tem padding.
 */
public final class PillMaterial {

    // ---- tokens do esboço (styles.css :23, :27, :63, :68) --------------------
    private static final int GLASS_TOP = 0x85383E4E;   // rgba( 56, 62, 78, .52)
    private static final int GLASS_BOT = 0xC206070A;   // rgba(  6,  7, 10, .76)
    private static final int RIM_HI   = 0x47FFFFFF;    // rgba(255,255,255, .28)
    private static final int RIM_MID  = 0x0AFFFFFF;    // rgba(255,255,255, .04) @36%
    private static final int RIM_FAR  = 0x00FFFFFF;    // transparente          @62%
    private static final int RIM_LO   = 0x99000000;    // rgba(  0,  0,  0, .60)
    // especular a .75 de opacidade (::before, styles.css :69). No foco vai a 1.0 (:72),
    // satisfeito por SPEC_* diretamente.
    private static final int SPEC_RADIAL = 0x2AFFFFFF; // .22 * .75
    private static final int SPEC_LIN_A   = 0x11FFFFFF; // .09 * .75
    private static final int SPEC_LIN_B   = 0x0AFFFFFF; // .05 * .75
    private static final int SHADOW       = 0xB3000000;  // rgba(0,0,0,.70) projetada
    private static final int SHADOW_SOFT  = 0x66000000;  // rgba(0,0,0,.40) curta
    private static final int INSET_TOP    = 0x33FFFFFF;  // fio de luz no topo
    private static final int INSET_BOT    = 0x99000000;  // escurecimento inferior
    private static final int ACCENT_GLOW   = 0x52FFFFFF;  // acento .32 do brilho externo
    private static final int ACCENT_RING  = 0xF2FFFFFF;  // acento .95 do anel
    private static final int ACCENT_BLOOM = 0x80FFFFFF;  // acento .50 do brilho do anel

    /** Escala do pré-render, igual ao AuroraBorder: o bitmap é borrado e blitado com FILTER. */
    private static final float RES = 0.5f;

    private Bitmap bmp;
    private Bitmap bmpFocused;
    private final RectF dst = new RectF();
    private final RectF rr = new RectF();
    private final RectF rrInset = new RectF();
    private final RectF rrGlow = new RectF();
    private final Paint blit = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private int accent = 0xFF4FD2FF;
    private float padPx;
    private int w0, h0;
    private float r0;

    public boolean isReady() {
        return bmp != null && !bmp.isRecycled();
    }

    /**
     * [review] O material era construído uma única vez e nunca se reconstruía quando o pill
     * mudava de altura (manchete em 2 linhas, relógio 20sp, modos). Metade do vidro/rim/
     * sombra ficava deslocada. Com este teste o onDraw pede rebuild só quando a geometria
     * REALMENTE mudou — e não a cada frame.
     */
    public boolean matches(int w, int h) {
        return isReady() && w0 == w && h0 == h;
    }

    /** Cor de acento do estado corrente (cyan | rose | amber do esboço). */
    public void setAccent(int argb) {
        if (argb == accent) return;
        accent = argb;
        // [review] setAccent chamado antes do primeiro build teria w0=0 e devolveria sem
        // bitmaps — e o pill não tem mais background próprio, então a barra ficaria sem
        // vidro algum. Sem geometria válida, só guarda o acento para o próximo rebuild.
        if (w0 <= 0 || h0 <= 0) return;
        rebuild(w0, h0, r0);
    }

    /**
     * (Re)constrói os dois bitmaps. Chamar em onSizeChanged ou na troca de acento.
     * Não roda por frame.
     */
    public void rebuild(int w, int h, float radiusPx) {
        recycle();
        if (w <= 0 || h <= 0 || radiusPx <= 0f) return;
        w0 = w;
        h0 = h;
        r0 = radiusPx;
        padPx = Math.max(10f, h * 0.45f);   // sombra ~22px + brilho de acento ~40px
        bmp = render(w, h, radiusPx, false);
        bmpFocused = render(w, h, radiusPx, true);
    }

    private Bitmap render(int w, int h, float radiusPx, boolean focused) {
        int bw = Math.max(2, Math.round((w + 2f * padPx) * RES));
        int bh = Math.max(2, Math.round((h + 2f * padPx) * RES));
        Bitmap out = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.scale(RES, RES);
        c.translate(padPx, padPx);

        rr.set(0f, 0f, w, h);
        float r = radiusPx;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        // ---- 4a. sombra projetada (borrada no Canvas de software) ----
        p.setStyle(Paint.Style.FILL);
        p.setColor(SHADOW);
        p.setMaskFilter(new BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL));
        c.save();
        c.translate(0f, 14f);
        c.drawRoundRect(rr, r, r, p);
        c.restore();
        // [review] a sombra curta (0 2px 6px .4) herdava o blur 14 da longa e as duas se
        // fundiam num único blob.
        p.setMaskFilter(new BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL));
        p.setColor(SHADOW_SOFT);
        c.save();
        c.translate(0f, 2f);
        c.drawRoundRect(rr, r, r, p);
        c.restore();
        p.setMaskFilter(null);

        // ---- 4b. brilho de acento ao redor (0 0 40px -8px acento .32) ----
        // [medicao] o CSS tem spread -8: o brilho é um ANEL na borda, não um
        // preenchimento. Com preenchimento chapado o interior da pílua media
        // (40,85,105) — 2x mais claro e muito mais ciano que a referência (24,97,90).
        // Encolher a forma em 8px + blur 20 deixa o tom concentrado na borda, como no CSS.
        p.setColor(alpha(accent, ACCENT_GLOW));
        p.setMaskFilter(new BlurMaskFilter(20f, BlurMaskFilter.Blur.NORMAL));
        rrGlow.set(8f, 8f, w - 8f, h - 8f);
        c.drawRoundRect(rrGlow, r - 8f, r - 8f, p);
        p.setMaskFilter(null);

        // ---- 1. vidro ----
        p.reset();
        p.setAntiAlias(true);
        float[] g160 = line(w, h, 160f);
        p.setShader(new LinearGradient(g160[0], g160[1], g160[2], g160[3],
                new int[]{GLASS_TOP, GLASS_BOT}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(rr, r, r, p);

        // ---- 2b. especular linear 115° ----
        // [review] Ordem invertida vs o CSS: em `background: radial(...), linear(...)` o
        // PRIMEIRO elemento fica por cima. Desenhar o linear antes deixa o radial por
        // cima, que é o que o protótipo faz.
        float[] g115 = line(w, h, 115f);
        int specA = focused ? 0x17FFFFFF : SPEC_LIN_A;   // .09 no foco, .09*.75 normal
        int specB = focused ? 0x0DFFFFFF : SPEC_LIN_B;   // .05 no foco, .05*.75 normal
        p.setShader(new LinearGradient(g115[0], g115[1], g115[2], g115[3],
                new int[]{specA, 0x00FFFFFF, 0x00FFFFFF, specB},
                new float[]{0f, 0.38f, 0.70f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(rr, r, r, p);

        // ---- 2a. especular radial ELÍPTICO (120% 90% at 0 0) ----
        // RadialGradient da API 19 é circular: escalar o canvas transforma o círculo em
        // elipse, que é exatamente o que "120% 90%" pede. razão = (1.2w)/(0.9h).
        // drawRect(0,0,w,h*sy) cobre o pill INTEIRO: h*sy em coords escaladas = h reais.
        // (o revisor errou esta conta: confundiu a escala com o valor — h*sy, não h*sy²)
        float rx = 1.2f * w, ry = 0.9f * h, sy = ry / rx;
        c.save();
        c.scale(1f, sy);
        // [review] .bar:focus::before{opacity:1} promove as DUAS camadas do especular;
        // antes só as lineares eram promovidas e o radial continuava em 75%.
        int radialTop = focused ? 0x38FFFFFF : SPEC_RADIAL;
        p.setShader(new RadialGradient(0f, 0f, 0.52f * rx,
                new int[]{radialTop, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0f, 0f, w, h * sy, p);
        c.restore();
        p.setShader(null);

        // ---- 4c. fio de luz no topo (inset 0 1px 0 branco .20) ----
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1f);
        p.setColor(INSET_TOP);
        rrInset.set(0.5f, 0.5f, w - 0.5f, h - 0.5f);
        c.drawRoundRect(rrInset, r, r, p);

        // ---- 4d. escurecimento inferior (inset 0 -12px 24px -14px preto .60) ----
        // [review] 0.35h cobria 65% da altura; a faixa do CSS (deslocamento -12, blur 24,
        // spread -14) começa por volta de 48% — donde 0.45h.
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0f, h * 0.45f, 0f, h,
                new int[]{0x00000000, INSET_BOT}, null, Shader.TileMode.CLAMP));
        c.drawRoundRect(rr, r, r, p);

        // ---- 3. rim 1px em 150° ----
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        float stroke = Math.max(1f, h * 0.018f);
        p.setStrokeWidth(stroke);
        float[] g150 = line(w, h, 150f);
        p.setShader(new LinearGradient(g150[0], g150[1], g150[2], g150[3],
                new int[]{RIM_HI, RIM_MID, RIM_FAR, RIM_LO},
                new float[]{0f, 0.36f, 0.62f, 1f}, Shader.TileMode.CLAMP));
        float half = stroke * 0.5f;
        rrInset.set(half, half, w - half, h - half);
        c.drawRoundRect(rrInset, r - half, r - half, p);

        // ---- 5. anel de foco (0 0 0 2px acento .95 + 0 0 18px 1px acento .5) ----
        if (focused) {
            // [review] O shader do rim (LinearGradient 150°) ainda estava preso no Paint:
            // com shader ativo o setColor é IGNORADO e o anel saía no gradiente do rim
            // (branco→preto) em vez da cor de acento. Fix obrigatório.
            p.setShader(null);
            p.setMaskFilter(new BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL));
            p.setStrokeWidth(6f);
            p.setColor(alpha(accent, ACCENT_BLOOM));
            // [review] `0 0 0 2px` do CSS é spread para FORA; o anel estava 2px dentro,
            // colado no rim. Há 43 px de pad disponíveis no bitmap.
            rrInset.set(-1f, -1f, w + 1f, h + 1f);
            c.drawRoundRect(rrInset, r + 1f, r + 1f, p);
            p.setMaskFilter(null);
            p.setStrokeWidth(2f);
            p.setColor(alpha(accent, ACCENT_RING));
            c.drawRoundRect(rrInset, r + 1f, r + 1f, p);
        }
        return out;
    }

    /**
     * Linha de gradiente para um ângulo CSS (0° = para cima, sentido horário), cobrindo a
     * caixa inteira — mesma convenção do protótipo. Sem isto um ângulo fixo perde efeito
     * em caixa larga, que é o que a medição do RGB da borda provou.
     */
    private static float[] line(int w, int h, float deg) {
        double a = Math.toRadians(deg);
        float dx = (float) Math.sin(a);
        float dy = (float) -Math.cos(a);          // y do Canvas cresce para baixo
        float len = Math.abs(w * dx) + Math.abs(h * dy);
        float cx = w * 0.5f, cy = h * 0.5f;
        float hx = dx * len * 0.5f, hy = dy * len * 0.5f;
        return new float[]{cx - hx, cy - hy, cx + hx, cy + hy};
    }

    private static int alpha(int argb, int a) {
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** Desenha o material. Chamar no onDraw, antes do conteúdo da barra. */
    public void draw(Canvas c, boolean focused) {
        Bitmap b = (focused ? bmpFocused : bmp);
        if (b == null || b.isRecycled()) b = bmp;
        if (b == null || b.isRecycled()) return;
        dst.set(-padPx, -padPx, w0 + padPx, h0 + padPx);
        c.drawBitmap(b, null, dst, blit);
    }

    public void recycle() {
        if (bmp != null) {
            bmp.recycle();
            bmp = null;
        }
        if (bmpFocused != null) {
            bmpFocused.recycle();
            bmpFocused = null;
        }
    }
}