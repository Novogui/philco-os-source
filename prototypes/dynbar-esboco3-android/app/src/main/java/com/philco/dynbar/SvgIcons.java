package com.philco.dynbar;

import android.graphics.Path;
import android.graphics.RectF;

/**
 * Ícones vetoriais do protótipo (tabela P do app.js), viewBox 24x24, desenhados com Path da API 19.
 * Elementos &lt;circle&gt;/&lt;rect&gt; do SVG viram addCircle/addRoundRect; os &lt;path d="..."&gt; passam
 * pelo parser abaixo (M m L l H h V v A a Z z + repetição implícita), com conversão
 * endpoint→center dos arcos (W3C) — mesma matemática validada no porte original.
 */
public final class SvgIcons {
    private SvgIcons() {}

    public static final class Icon {
        public final Path stroke, fill;
        Icon(Path s, Path f) {
            // drawIcon le isEmpty() dos dois: nunca null (icone fill-only / stroke-only)
            stroke = s != null ? s : new Path();
            fill = f != null ? f : new Path();
        }
    }

    // índices em build() (a View referencia por constante)
    public static final int VOL = 0, MUTE = 1, WIFI = 2, NOWIFI = 3, SUN = 4, NEWS = 5, SRC = 6,
            GAME = 7, XFER = 8, LOCK = 9, OUT = 10, PLAY = 11, PAUSE = 12, PREV = 13, NEXT = 14,
            COUNT = 15;

    public static Icon[] build() {
        Icon[] o = new Icon[COUNT];
        o[VOL] = new Icon(pd("M4 9.5v5h3.5L12 18.5v-13L7.5 9.5H4zM15.5 9a4 4 0 010 6M18 6.5a8 8 0 010 11"), null);
        o[MUTE] = new Icon(pd("M4 9.5v5h3.5L12 18.5v-13L7.5 9.5H4zM16 9.5l5 5M21 9.5l-5 5"), null);

        Path w = pd("M2.5 9a15 15 0 0119 0M5.5 12.5a10.5 10.5 0 0113 0M8.7 16a6 6 0 016.6 0");
        Path dot = new Path();
        dot.addCircle(12f, 19.2f, 1f, Path.Direction.CW);
        o[WIFI] = new Icon(w, dot);

        o[NOWIFI] = new Icon(pd("M2.5 9a15 15 0 0119 0M5.5 12.5a10.5 10.5 0 0113 0M8.7 16a6 6 0 016.6 0M4 4l16 16"), null);

        Path sun = new Path();
        sun.addCircle(12f, 12f, 4f, Path.Direction.CW);
        sun.addPath(pd("M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"));
        o[SUN] = new Icon(sun, null);

        Path news = rr(3f, 5f, 18f, 14f, 2.5f);
        news.addPath(pd("M7 9h6M7 12.5h10M7 15.5h10"));
        o[NEWS] = new Icon(news, null);

        o[SRC] = new Icon(pd("M4 12h11M11 7l5 5-5 5M15 4h3.5A1.5 1.5 0 0120 5.5v13a1.5 1.5 0 01-1.5 1.5H15"), null);

        Path game = rr(2.5f, 7.5f, 19f, 10f, 5f);
        game.addPath(pd("M7.5 10.5v4M5.5 12.5h4M16 11.2v.1M18.3 13.6v.1"));
        o[GAME] = new Icon(game, null);

        o[XFER] = new Icon(pd("M12 4v11M7 11l5 5 5-5M5 20h14"), null);

        Path lock = rr(5f, 10.5f, 14f, 10f, 2.5f);
        lock.addPath(pd("M8 10.5V8a4 4 0 018 0v2.5"));
        o[LOCK] = new Icon(lock, null);

        Path out = rr(6f, 3f, 12f, 18f, 3f);
        out.addCircle(12f, 14.5f, 3f, Path.Direction.CW);
        out.addCircle(12f, 7.5f, 1f, Path.Direction.CW);
        o[OUT] = new Icon(out, null);

        o[PLAY] = new Icon(null, pd("M8 5.5v13l11-6.5z"));
        o[PAUSE] = new Icon(null, pd("M8 5.5h3v13H8zM13 5.5h3v13h-3z"));
        o[PREV] = new Icon(null, pd("M7 5.5h2.5v13H7zM19 5.5v13L10 12z"));
        o[NEXT] = new Icon(null, pd("M14.5 5.5H17v13h-2.5zM5 5.5v13L14 12z"));
        return o;
    }

    private static Path rr(float x, float y, float w, float h, float r) {
        Path p = new Path();
        p.addRoundRect(new RectF(x, y, x + w, y + h), r, r, Path.Direction.CW);
        return p;
    }

    // ------------------------------------------------------------------ parser de path SVG

    public static Path pd(String d) {
        Path p = new Path();
        P s = new P(d);
        float x = 0, y = 0, sx = 0, sy = 0;
        char cmd = 0;
        while (s.more()) {
            char c = s.peek();
            if (isCmd(c)) { cmd = s.next(); }
            else if (cmd == 0) break;
            switch (cmd) {
                case 'M': x = s.num(); y = s.num(); p.moveTo(x, y); sx = x; sy = y; cmd = 'L'; break;
                case 'm': x += s.num(); y += s.num(); p.moveTo(x, y); sx = x; sy = y; cmd = 'l'; break;
                case 'L': x = s.num(); y = s.num(); p.lineTo(x, y); break;
                case 'l': x += s.num(); y += s.num(); p.lineTo(x, y); break;
                case 'H': x = s.num(); p.lineTo(x, y); break;
                case 'h': x += s.num(); p.lineTo(x, y); break;
                case 'V': y = s.num(); p.lineTo(x, y); break;
                case 'v': y += s.num(); p.lineTo(x, y); break;
                case 'A': {
                    float rx = s.num(), ry = s.num(), rot = s.num();
                    boolean lg = s.flag() != 0, sw = s.flag() != 0;
                    float x2 = s.num(), y2 = s.num();
                    arcTo(p, x, y, rx, ry, rot, lg, sw, x2, y2);
                    x = x2; y = y2;
                    break;
                }
                case 'a': {
                    float rx = s.num(), ry = s.num(), rot = s.num();
                    boolean lg = s.flag() != 0, sw = s.flag() != 0;
                    float x2 = x + s.num(), y2 = y + s.num();
                    arcTo(p, x, y, rx, ry, rot, lg, sw, x2, y2);
                    x = x2; y = y2;
                    break;
                }
                case 'Z': case 'z': p.close(); x = sx; y = sy; cmd = 0; break;
                default: return p;                       // comando não suportado: para com o que tem
            }
        }
        return p;
    }

    private static boolean isCmd(char c) { return "MmLlHhVvAaZz".indexOf(c) >= 0; }

    private static void arcTo(Path p, float x1, float y1, float rx, float ry, float rotDeg,
                              boolean large, boolean sweep, float x2, float y2) {
        if (x1 == x2 && y1 == y2) return;
        if (rx == 0 || ry == 0 || rotDeg != 0) { p.lineTo(x2, y2); return; }  // nenhum ícone usa rotação
        double[] a = arcCenter(x1, y1, rx, ry, rotDeg, large, sweep, x2, y2);
        RectF o = new RectF((float) (a[0] - rx), (float) (a[1] - ry), (float) (a[0] + rx), (float) (a[1] + ry));
        p.arcTo(o, (float) a[2], (float) a[3]);
    }

    /**
     * Parametrização endpoint→center (W3C). Retorna {cx, cy, startDeg, sweepDeg} na tela
     * (y para baixo; ângulos no mesmo sentido do Path.arcTo do Android).
     */
    public static double[] arcCenter(float x1, float y1, float rxIn, float ryIn, float rotDeg,
                                     boolean large, boolean sweep, float x2, float y2) {
        double rad = Math.toRadians(rotDeg);
        double cos = Math.cos(rad), sin = Math.sin(rad);
        double dx = (x1 - x2) / 2.0, dy = (y1 - y2) / 2.0;
        double x1p = cos * dx + sin * dy;
        double y1p = -sin * dx + cos * dy;
        double rx = rxIn, ry = ryIn;
        double rx2 = rx * rx, ry2 = ry * ry;
        double lam = x1p * x1p / rx2 + y1p * y1p / ry2;
        if (lam > 1) {
            double k = Math.sqrt(lam);
            rx *= k; ry *= k;
            rx2 = rx * rx; ry2 = ry * ry;
        }
        double num = rx2 * ry2 - rx2 * y1p * y1p - ry2 * x1p * x1p;
        double den = rx2 * y1p * y1p + ry2 * x1p * x1p;
        double coef = Math.sqrt(Math.max(0, num / den)) * ((large == sweep) ? -1 : 1);
        double cxp = coef * rx * y1p / ry;
        double cyp = -coef * ry * x1p / rx;
        double cx = cos * cxp - sin * cyp + (x1 + x2) / 2.0;
        double cy = sin * cxp + cos * cyp + (y1 + y2) / 2.0;
        double ux = (x1p - cxp) / rx, uy = (y1p - cyp) / ry;
        double vx = (-x1p - cxp) / rx, vy = (-y1p - cyp) / ry;
        double th = Math.toDegrees(Math.atan2(uy, ux));
        double dth = Math.toDegrees(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy));
        if (!sweep && dth > 0) dth -= 360;
        else if (sweep && dth < 0) dth += 360;
        return new double[]{cx, cy, th, dth};
    }

    // ------------------------------------------------------------------ tokenizer
    private static final class P {
        private final String s;
        private int i;
        P(String s) { this.s = s; }

        boolean more() { skip(); return i < s.length(); }
        char peek() { skip(); return s.charAt(i); }
        char next() { skip(); return s.charAt(i++); }

        float num() {
            skip();
            int st = i;
            if (i < s.length() && (s.charAt(i) == '-' || s.charAt(i) == '+')) i++;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            return i == st ? 0f : Float.parseFloat(s.substring(st, i));
        }

        /** Flags SVG são UM dígito ("0119 0" = large 0, sweep 1, x 19, y 0). */
        int flag() { skip(); return s.charAt(i++) - '0'; }

        private void skip() {
            while (i < s.length() && (s.charAt(i) == ' ' || s.charAt(i) == ',')) i++;
        }
    }
}
