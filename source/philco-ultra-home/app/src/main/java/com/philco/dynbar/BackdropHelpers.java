package com.philco.dynbar;

/**
 * Helpers puros (sem dependencia de Bitmap/Canvas/Context) extraidos de
 * {@link BackdropUtil} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class BackdropHelpers {

    private BackdropHelpers() { }

    /** Clamp inteiro. */
    public static int clampI(int v, int lo, int hi) {
        if (v < lo) return lo;
        if (v > hi) return hi;
        return v;
    }

    /**
     * Box blur horizontal ou vertical sobre um array de pixels ARGB.
     * Replica a logica de BackdropUtil.boxBlur com bounds guards.
     *
     * @param in     array de entrada (outW*outH pixels)
     * @param out    array de saida (mesmo tamanho)
     * @param w      largura
     * @param h      altura
     * @param r      raio do blur
     * @param horiz  true = horizontal, false = vertical
     */
    public static void boxBlur(int[] in, int[] out, int w, int h, int r, boolean horiz) {
        if (in == null || out == null || w <= 0 || h <= 0) return;
        if (r < 0) r = 0;
        int lines = horiz ? h : w;
        int len = horiz ? w : h;
        int stepIn = horiz ? 1 : w;
        int div = 2 * r + 1;
        if (div <= 0) div = 1;
        for (int l = 0; l < lines; l++) {
            int base = horiz ? l * w : l;
            long sa = 0, sr = 0, sg = 0, sb = 0;
            for (int k = -r; k <= r; k++) {
                int idx = base + clampI(k, 0, len - 1) * stepIn;
                if (idx < 0 || idx >= in.length) continue;
                int v = in[idx];
                sa += v >>> 24; sr += (v >> 16) & 255; sg += (v >> 8) & 255; sb += v & 255;
            }
            for (int i = 0; i < len; i++) {
                int outIdx = base + i * stepIn;
                if (outIdx < 0 || outIdx >= out.length) continue;
                out[outIdx] = ((int) (sa / div) << 24) | ((int) (sr / div) << 16)
                        | ((int) (sg / div) << 8) | (int) (sb / div);
                int vOutIdx = base + clampI(i - r, 0, len - 1) * stepIn;
                int vInIdx = base + clampI(i + r + 1, 0, len - 1) * stepIn;
                if (vOutIdx < 0 || vOutIdx >= in.length) continue;
                if (vInIdx < 0 || vInIdx >= in.length) continue;
                int vOut = in[vOutIdx];
                int vIn = in[vInIdx];
                sa += (vIn >>> 24) - (vOut >>> 24);
                sr += ((vIn >> 16) & 255) - ((vOut >> 16) & 255);
                sg += ((vIn >> 8) & 255) - ((vOut >> 8) & 255);
                sb += (vIn & 255) - (vOut & 255);
            }
        }
    }

    /**
     * Calcula sigma na escala reduzida (blurCssPx * outW / 1280).
     */
    public static float sigmaForBlur(float blurCssPx, int outW) {
        return blurCssPx * outW / 1280f;
    }

    /**
     * Raio do blur a partir do sigma.
     */
    public static int radiusFromSigma(float sigma) {
        return Math.max(1, Math.round(sigma));
    }
}