package com.philco.dynbar;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

/**
 * Substituto do backdrop-filter: blur(30px) saturate(1.7), que NAO existe na API 19.
 * Roda uma vez quando o wallpaper muda (nunca por frame): reduz, satura e borra (3x box blur ~ gaussiano).
 */
public final class BackdropUtil {
    private BackdropUtil() {}

    /**
     * @param src         imagem do que fica atras da barra, cobrindo a JANELA inteira (ex.: wallpaper renderizado)
     * @param outW        largura reduzida (ex.: 320)
     * @param outH        altura reduzida (ex.: 180)
     * @param blurCssPx   o "30px" do CSS, na escala de 1280 de largura
     * @param saturation  o "1.7" do CSS
     */
    public static Bitmap makeBackdrop(Bitmap src, int outW, int outH, float blurCssPx, float saturation) {
        if (src == null || outW <= 0 || outH <= 0) return null;
        Bitmap small = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(small);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(saturation);
        p.setColorFilter(new ColorMatrixColorFilter(cm));
        c.drawBitmap(src, new android.graphics.Rect(0, 0, src.getWidth(), src.getHeight()),
                new android.graphics.Rect(0, 0, outW, outH), p);

        float sigma = BackdropHelpers.sigmaForBlur(blurCssPx, outW); // sigma na escala reduzida
        int r = BackdropHelpers.radiusFromSigma(sigma);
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
        BackdropHelpers.boxBlur(in, out, w, h, r, horiz);
    }

    private static int clampI(int v, int lo, int hi) { return BackdropHelpers.clampI(v, lo, hi); }
}
