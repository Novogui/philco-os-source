package com.philco.dynbar;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Icones do protótipo (viewBox 24x24) convertidos para android.graphics.Path.
 * A API 19 não tem PathParser publico nem VectorDrawable, entao ha um mini parser de "d" de SVG
 * (M L H V A Z, absolutos e relativos, flags de arco compactas tipo "0119 0").
 * Tudo roda UMA vez no construtor da view: zero custo por frame.
 */
public final class SvgIcons {
    public static final int VOL = 0, MUTE = 1, WIFI = 2, NOWIFI = 3, SUN = 4, NEWS = 5, SRC = 6, GAME = 7,
            XFER = 8, LOCK = 9, OUT = 10, PLAY = 11, PAUSE = 12, PREV = 13, NEXT = 14,
            HOME = 15, SEARCH = 16, GRID = 17, TVSET = 18, NOTE = 19, GEAR = 20,
            CLOUD = 21, CAST = 22, SPEED = 23, EQUALIZER = 24, BRIGHTNESS_HIGH = 25, LINK = 26,
            GAMEPAD = 27, INPUT = 28, COUNT = 29;

    /** stroke = contorno (stroke-width 1.7); fill = preenchimento (icones "f" e o pontinho do Wi-Fi). */
    public static final class Icon {
        public final Path stroke = new Path();
        public final Path fill = new Path();
    }

    private static final String SPK = "M4 9.5v5h3.5L12 18.5v-13L7.5 9.5H4z";
    private static final String WIFI_ARCS = "M2.5 9a15 15 0 0119 0M5.5 12.5a10.5 10.5 0 0113 0M8.7 16a6 6 0 016.6 0";

    public static Icon[] build() {
        Icon[] a = new Icon[COUNT];
        for (int i = 0; i < COUNT; i++) a[i] = new Icon();

        parse(SPK + "M15.5 9a4 4 0 010 6M18 6.5a8 8 0 010 11", a[VOL].stroke);
        parse(SPK + "M16 9.5l5 5M21 9.5l-5 5", a[MUTE].stroke);

        parse(WIFI_ARCS, a[WIFI].stroke);
        a[WIFI].stroke.addCircle(12f, 19.2f, 1f, Path.Direction.CW);
        a[WIFI].fill.addCircle(12f, 19.2f, 1f, Path.Direction.CW);
        parse(WIFI_ARCS + "M4 4l16 16", a[NOWIFI].stroke);

        a[SUN].stroke.addCircle(12f, 12f, 4f, Path.Direction.CW);
        parse("M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4", a[SUN].stroke);

        a[NEWS].stroke.addRoundRect(new RectF(3f, 5f, 21f, 19f), 2.5f, 2.5f, Path.Direction.CW);
        parse("M7 9h6M7 12.5h10M7 15.5h10", a[NEWS].stroke);

        parse("M4 12h11M11 7l5 5-5 5M15 4h3.5A1.5 1.5 0 0120 5.5v13a1.5 1.5 0 01-1.5 1.5H15", a[SRC].stroke);

        a[GAME].stroke.addRoundRect(new RectF(2.5f, 7.5f, 21.5f, 17.5f), 5f, 5f, Path.Direction.CW);
        parse("M7.5 10.5v4M5.5 12.5h4M16 11.2v.1M18.3 13.6v.1", a[GAME].stroke);

        parse("M12 4v11M7 11l5 5 5-5M5 20h14", a[XFER].stroke);

        a[LOCK].stroke.addRoundRect(new RectF(5f, 10.5f, 19f, 20.5f), 2.5f, 2.5f, Path.Direction.CW);
        parse("M8 10.5V8a4 4 0 018 0v2.5", a[LOCK].stroke);

        a[OUT].stroke.addRoundRect(new RectF(6f, 3f, 18f, 21f), 3f, 3f, Path.Direction.CW);
        a[OUT].stroke.addCircle(12f, 14.5f, 3f, Path.Direction.CW);
        a[OUT].stroke.addCircle(12f, 7.5f, 1f, Path.Direction.CW);

        parse("M8 5.5v13l11-6.5z", a[PLAY].fill);
        parse("M8 5.5h3v13H8zM13 5.5h3v13h-3z", a[PAUSE].fill);
        parse("M7 5.5h2.5v13H7zM19 5.5v13L10 12z", a[PREV].fill);
        parse("M14.5 5.5H17v13h-2.5zM5 5.5v13L14 12z", a[NEXT].fill);

        // Glifos do rail da Home Ambiente (aurora.html): 24x24, so contorno.
        parse("M4 12L12 4l8 8M6.5 10.5V19h11v-8.5", a[HOME].stroke);
        parse("M4 10.5A6.5 6.5 0 1117 10.5 6.5 6.5 0 114 10.5zM15.2 15.2L20.5 20.5", a[SEARCH].stroke);
        parse("M4.5 4.5h6v6h-6zM13.5 4.5h6v6h-6zM4.5 13.5h6v6h-6zM13.5 13.5h6v6h-6z", a[GRID].stroke);
        parse("M3.5 6h17v10.5h-17zM9.5 20h5", a[TVSET].stroke);
        parse("M9.5 18V5.5L19 3.5v12M4 18a2.75 2.75 0 105.5 0 2.75 2.75 0 10-5.5 0zM13.5 15.5a2.75 2.75 0 105.5 0 2.75 2.75 0 10-5.5 0z", a[NOTE].stroke);
        a[GEAR].stroke.addCircle(12f, 12f, 3.5f, Path.Direction.CW);
        parse("M12 2.8v2.4M12 18.8v2.4M2.8 12h2.4M18.8 12h2.4M5.4 5.4l1.7 1.7M16.9 16.9l1.7 1.7M18.6 5.4l-1.7 1.7M7.1 16.9l-1.7 1.7", a[GEAR].stroke);

        // Novos icones para modos extras
        a[CLOUD].stroke.addRoundRect(new RectF(4f, 6f, 20f, 18f), 2.5f, 2.5f, Path.Direction.CW);
        parse("M12 10v4M12 16v.01M12 4v2M12 18v2M5.5 11.5l1.5 1.5M17 11.5l-1.5 1.5M5.5 16.5l1.5-1.5M17 16.5l-1.5-1.5", a[CLOUD].stroke);

        a[CAST].stroke.addRect(new RectF(6f, 14f, 18f, 18f), Path.Direction.CW);
        parse("M9 14V6M12 14V6M15 14V6", a[CAST].stroke);

        a[SPEED].stroke.addCircle(12f, 12f, 9f, Path.Direction.CW);
        parse("M12 4v3M12 17v3M4 12h3M17 12h3M6.3 6.3l2.1 2.1M15.6 15.6l2.1 2.1M6.3 17.7l2.1-2.1M15.6 8.4l2.1-2.1", a[SPEED].stroke);

        a[EQUALIZER].stroke.addRect(new RectF(4f, 7f, 8f, 17f), Path.Direction.CW);
        parse("M10 7h4v10h-4zM14 4h4v13h-4zM18 10h4v7h-4z", a[EQUALIZER].stroke);

        a[BRIGHTNESS_HIGH].stroke.addCircle(12f, 12f, 5f, Path.Direction.CW);
        parse("M12 2v2M12 20v2M2 12h2M20 12h2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4", a[BRIGHTNESS_HIGH].stroke);

        parse("M4 12h16M8 8l4-4 4 4M16 8l-4 4", a[LINK].stroke);

        a[GAMEPAD].stroke.addRoundRect(new RectF(2.5f, 7.5f, 21.5f, 17.5f), 5f, 5f, Path.Direction.CW);
        parse("M7.5 10.5v4M5.5 12.5h4M16 11.2v.1M18.3 13.6v.1", a[GAMEPAD].stroke);

        parse("M4 12h11M11 7l5 5-5 5M15 4h3.5A1.5 1.5 0 0120 5.5v13a1.5 1.5 0 01-1.5 1.5H15", a[INPUT].stroke);

        return a;
    }

    // ------------------------------------------------------------------ mini parser de path SVG

    private static final class Sc {
        final String s;
        int i;
        Sc(String s) { this.s = s; }
        void ws() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c == ' ' || c == ',' || c == '\n' || c == '\t') i++; else break;
            }
        }
        boolean more() { ws(); return i < s.length(); }
        float num() {
            ws();
            int st = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            boolean dot = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (c >= '0' && c <= '9') i++;
                else if (c == '.' && !dot) { dot = true; i++; }
                else break;
            }
            return Float.parseFloat(s.substring(st, i));
        }
        boolean flag() { ws(); return s.charAt(i++) == '1'; }
    }

    static void parse(String d, Path p) {
        Sc sc = new Sc(d);
        char cmd = 0;
        float cx = 0, cy = 0, sx = 0, sy = 0;
        while (sc.more()) {
            char c = d.charAt(sc.i);
            if (Character.isLetter(c)) { cmd = c; sc.i++; }
            else if (cmd == 0) break;
            boolean rel = Character.isLowerCase(cmd);
            switch (Character.toUpperCase(cmd)) {
                case 'M': {
                    float x = sc.num(), y = sc.num();
                    if (rel) { x += cx; y += cy; }
                    p.moveTo(x, y); cx = sx = x; cy = sy = y;
                    cmd = rel ? 'l' : 'L';          // pares seguintes viram lineTo
                    break;
                }
                case 'L': {
                    float x = sc.num(), y = sc.num();
                    if (rel) { x += cx; y += cy; }
                    p.lineTo(x, y); cx = x; cy = y;
                    break;
                }
                case 'H': {
                    float x = sc.num();
                    if (rel) x += cx;
                    p.lineTo(x, cy); cx = x;
                    break;
                }
                case 'V': {
                    float y = sc.num();
                    if (rel) y += cy;
                    p.lineTo(cx, y); cy = y;
                    break;
                }
                case 'A': {
                    float rx = sc.num(), ry = sc.num();
                    sc.num();                         // rotacao: todos os icones usam 0
                    boolean large = sc.flag(), sweep = sc.flag();
                    float x = sc.num(), y = sc.num();
                    if (rel) { x += cx; y += cy; }
                    arc(p, cx, cy, rx, ry, large, sweep, x, y);
                    cx = x; cy = y;
                    break;
                }
                case 'Z':
                    p.close(); cx = sx; cy = sy; cmd = 0;
                    break;
                default:
                    throw new IllegalArgumentException("comando SVG nao suportado: " + cmd);
            }
        }
    }

    /** Arco SVG (endpoint) -> Path.arcTo (centro). Implementacao das notas F.6.5 da spec, rotacao = 0. */
    private static void arc(Path p, float x1, float y1, float rx, float ry, boolean large, boolean sweep,
                            float x2, float y2) {
        if (rx == 0f || ry == 0f) { p.lineTo(x2, y2); return; }
        rx = Math.abs(rx); ry = Math.abs(ry);
        double dx = (x1 - x2) / 2.0, dy = (y1 - y2) / 2.0;
        double lam = (dx * dx) / ((double) rx * rx) + (dy * dy) / ((double) ry * ry);
        if (lam > 1) { double k = Math.sqrt(lam); rx = (float) (rx * k); ry = (float) (ry * k); }
        double rx2 = (double) rx * rx, ry2 = (double) ry * ry;
        double num = rx2 * ry2 - rx2 * dy * dy - ry2 * dx * dx;
        double den = rx2 * dy * dy + ry2 * dx * dx;
        double coef = (large != sweep ? 1 : -1) * Math.sqrt(Math.max(0, num / den));
        double cxp = coef * rx * dy / ry, cyp = coef * -(ry * dx / rx);
        double cx = cxp + (x1 + x2) / 2.0, cy = cyp + (y1 + y2) / 2.0;
        double ux = (dx - cxp) / rx, uy = (dy - cyp) / ry;
        double vx = (-dx - cxp) / rx, vy = (-dy - cyp) / ry;
        double theta = Math.toDegrees(Math.atan2(uy, ux));
        double dTheta = Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy));
        if (!sweep && dTheta > 0) dTheta -= 360;
        else if (sweep && dTheta < 0) dTheta += 360;
        p.arcTo(new RectF((float) (cx - rx), (float) (cy - ry), (float) (cx + rx), (float) (cy + ry)),
                (float) theta, (float) dTheta);
    }
}
