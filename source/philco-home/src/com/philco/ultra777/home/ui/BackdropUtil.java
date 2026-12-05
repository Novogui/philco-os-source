package com.philco.ultra777.home.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

/**
 * Substituto do backdrop-filter (blur + saturate) do protótipo, para a API 19.
 * Roda UMA VEZ quando o wallpaper muda (nunca por frame): reduz, satura e borra
 * (3x box blur ~= gaussiano). Portado do porte Esboco 3 (prototypes/dynbar-esboco3-android,
 * BackdropUtil.java) com o mesmo algoritmo; mantido sem estado — seguro para reuso.
 *
 * Uso (camada atrás da Dynamic Bar):
 *   Bitmap small = BackdropUtil.makeBackdrop(wallpaper, 320, 180, 30f, 1.7f);
 * e desenhar esticado na área da barra uma única vez por mudança de wallpaper.
 */
public final class BackdropUtil {
    private BackdropUtil() {}

    /**
     * @param src         imagem de origem cobrindo a JANELA inteira (ex.: wallpaper já renderizado)
     * @param outW        largura reduzida (ex.: 320)
     * @param outH        altura reduzida (ex.: 180)
     * @param blurCssPx   o "30px" do CSS, na escala de 1280 px de largura
     * @param saturation  o "1.7" do CSS
     */
    public static Bitmap makeBackdrop(Bitmap src, int outW, int outH, float blurCssPx, float saturation) {
        Bitmap small = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(small);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(saturation);
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        c.drawBitmap(src, new android.graphics.Rect(0, 0, src.getWidth(), src.getHeight()),
                new android.graphics.Rect(0, 0, outW, outH), p);

        float sigma = blurCssPx * outW / 1280f;
        int r = Math.max(1, Math.round(sigma));
        int[] a = new int[outW * outH], b = new int[outW * outH];
        small.getPixels(a, 0, outW, 0, 0, outW, outH);
        for (int i = 0; i < 3; i++) {
            boxBlur(a, b, outW, outH, r, true);
            boxBlur(b, a, outW, outH, r, false);
        }
        small.setPixels(a, 0, outW, 0, 0, outW, outH);
        return small;
    }

    private static void boxBlur(int[] in, int[] out, int w, int h, int r, boolean horiz) {
        int lines = horiz ? h : w, len = horiz ? w : h;
        int stepIn = horiz ? 1 : w;
        int div = 2 * r + 1;
        for (int l = 0; l < lines; l++) {
            int base = horiz ? l * w : l;
            long sa = 0, sr = 0, sg = 0, sb = 0;
            for (int k = -r; k <= r; k++) {
                int v = in[base + clampI(k, 0, len - 1) * stepIn];
                sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255;
            }
            for (int i = 0; i < len; i++) {
                out[base + i * stepIn] = ((int) (sa / div) << 24) | ((int) (sr / div) << 16)
                        | ((int) (sg / div) << 8) | (int) (sb / div);
                int vOut = in[base + clampI(i - r, 0, len - 1) * stepIn];
                int vIn = in[base + clampI(i + r + 1, 0, len - 1) * stepIn];
                sa += (vIn >>> 24) - (vOut >>> 24);
                sr += ((vIn >> 16) & 255) - ((vOut >> 16) & 255);
                sg += ((vIn >> 8) & 255) - ((vOut >> 8) & 255);
                sb += (vIn & 255) - ((vOut) & 255);
            }
        }
    }

    private static int clampI(int v, int lo, int hi) { return v < lo ? lo : (v > hi ? hi : v); }
}
