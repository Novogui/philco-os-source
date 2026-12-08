package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;

import com.philco.dynbar.R;

/**
 * Pilha de wallpapers da Home: as 15 fotos reais que ja vem no APK
 * ({@code res/drawable-nodpi/wallpaper_01..15.jpg}, as mesmas da Home legacy).
 *
 * <p>Decodifica na resolucao NATIVA do asset e entrega exatamente w x h por
 * "cover" (escala + corte central, nunca estica a proporcao). O decode anterior
 * (inSampleSize = 2 -> 640x360 -> upscale 2x na tela) custava 17x de nitidez
 * medida no asset real e era a causa do fundo "sem resolucao".</p>
 */
final class HomeWallpapers {

    private static final int[] PHOTOS = {
            R.drawable.wallpaper_01, R.drawable.wallpaper_02, R.drawable.wallpaper_03,
            R.drawable.wallpaper_04, R.drawable.wallpaper_05, R.drawable.wallpaper_06,
            R.drawable.wallpaper_07, R.drawable.wallpaper_08, R.drawable.wallpaper_09,
            R.drawable.wallpaper_10, R.drawable.wallpaper_11, R.drawable.wallpaper_12,
            R.drawable.wallpaper_13, R.drawable.wallpaper_14, R.drawable.wallpaper_15
    };

    static final int COUNT = PHOTOS.length;

    private HomeWallpapers() { }

    /** Indice sempre dentro da pilha (negativos incluidos). */
    static int index(int i) {
        return ((i % COUNT) + COUNT) % COUNT;
    }

    /**
     * Foto em w x h; null quando o decode falha (o chamador cai no procedural).
     *
     * <p>Os assets sao 1280x720 e o destino da Surface tambem (Theme.W x Theme.H),
     * entao o bitmap chega a tela 1:1 - sem upscale e sem esticar (cover com
     * corte central para as poucas fontes 3:2 / 16:10 da pilha).</p>
     */
    static Bitmap load(Context context, int idx, int w, int h) {
        if (context == null) return null;
        Bitmap src = null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;                                   // drawable-nodpi: nao deixar a densidade mexer
            o.inPreferredConfig = Bitmap.Config.ARGB_8888;         // sem quantizacao 565 no fundo
            src = BitmapFactory.decodeResource(context.getResources(), PHOTOS[index(idx)], o);
            if (src == null) return null;
            if (src.getWidth() == w && src.getHeight() == h) {
                Bitmap exact = src;
                src = null;                                       // nao reciclar o que sera devolvido
                return exact;
            }
            return cover(src, w, h);
        } catch (Throwable t) {
            return null;
        } finally {
            if (src != null && !src.isRecycled()) src.recycle();
        }
    }

    /** Escala "cover" + corte central: preenche w x h sem distorcer a proporcao. */
    private static Bitmap cover(Bitmap src, int w, int h) {
        final int sw = src.getWidth(), sh = src.getHeight();
        final float s = Math.max(w / (float) sw, h / (float) sh);
        final float dx = (w - sw * s) * 0.5f, dy = (h - sh * s) * 0.5f;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postTranslate(dx, dy);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        c.drawBitmap(src, m, p);
        return out;
    }

    /**
     * Cor de destaque tirada do wallpaper: media dos pixels que tem cor de
     * verdade (ignora quase-preto/quase-branco) e depois clareada, para o
     * realce nao sumir sobre fotos escuras.
     */
    static int accentOf(Bitmap b) {
        if (b == null) return Theme.ACCENT;
        int w = b.getWidth(), h = b.getHeight();
        if (w <= 0 || h <= 0) return Theme.ACCENT;
        long r = 0, g = 0, bl = 0, n = 0;
        float[] hsv = new float[3];
        int stepX = Math.max(1, w / 24), stepY = Math.max(1, h / 14);
        for (int y = 0; y < h; y += stepY) {
            for (int x = 0; x < w; x += stepX) {
                int p = b.getPixel(x, y);
                Color.colorToHSV(p, hsv);
                if (hsv[2] < 0.18f || hsv[1] < 0.12f) continue;   // preto/branco/cinza
                r += Color.red(p);
                g += Color.green(p);
                bl += Color.blue(p);
                n++;
            }
        }
        if (n == 0) return Theme.ACCENT;
        Color.colorToHSV(Color.rgb((int) (r / n), (int) (g / n), (int) (bl / n)), hsv);
        hsv[1] = Math.max(0.55f, Math.min(0.95f, hsv[1]));
        hsv[2] = Math.max(0.80f, Math.min(0.97f, hsv[2]));
        return Color.HSVToColor(hsv);
    }
}