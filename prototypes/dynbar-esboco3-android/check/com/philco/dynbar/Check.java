package com.philco.dynbar;

/**
 * Checagem numérica do porte (roda na JVM, sem tocar em classes stub do android.jar):
 * - curva EASE (cubic-bezier .32,.72,0,1) e EASE_OUT vs. os valores medidos no porte original;
 * - semântica do modelo (bump do volume, restore, clamp de transferência, wrap de faixa, fmt);
 * - conversão endpoint->center dos arcos SVG vs. a checagem python do porte original.
 */
public class Check {
    static int fails = 0;

    static void eq(String what, double got, double want, double tol) {
        boolean ok = Math.abs(got - want) <= tol;
        if (!ok) fails++;
        System.out.println((ok ? "OK   " : "FAIL ") + what + ": got=" + got + " want=" + want);
    }

    public static void main(String[] a) {
        CubicBezier e = CubicBezier.EASE;
        System.out.printf("EASE 0=%.3f .1=%.3f .25=%.3f .5=%.3f .75=%.3f 1=%.3f%n",
                e.getInterpolation(0), e.getInterpolation(.1f), e.getInterpolation(.25f),
                e.getInterpolation(.5f), e.getInterpolation(.75f), e.getInterpolation(1));
        eq("EASE(0)", e.getInterpolation(0f), 0, 1e-3);
        eq("EASE(.1)", e.getInterpolation(.1f), 0.270, 2e-3);
        eq("EASE(.25)", e.getInterpolation(.25f), 0.779, 2e-3);
        eq("EASE(.5)", e.getInterpolation(.5f), 0.955, 2e-3);
        eq("EASE(.75)", e.getInterpolation(.75f), 0.992, 2e-3);
        eq("EASE(1)", e.getInterpolation(1f), 1, 1e-3);
        System.out.printf("EASE_OUT .5=%.3f%n", CubicBezier.EASE_OUT.getInterpolation(.5f));
        eq("EASE_OUT(.5)", CubicBezier.EASE_OUT.getInterpolation(.5f), 0.685, 5e-3);

        DynamicBarModel m = new DynamicBarModel();
        final int[] n = {0};
        m.setListener(new DynamicBarModel.Listener() { public void onModelChanged(int act) { n[0]++; } });

        m.setMode(DynamicBarModel.MODE_MUTE);                       // prev = music
        m.setVol(45);                                               // bump guarda bumpMode = prev(music)
        System.out.println("apos setVol: mode=" + m.mode + " bumpMode=" + m.bumpMode
                + " muted=" + m.muted + " vol=" + m.vol);
        eq("mode apos setVol", m.mode, DynamicBarModel.MODE_VOLUME, 0);
        eq("bumpMode", m.bumpMode, DynamicBarModel.MODE_MUSIC, 0);
        eq("vol", m.vol, 45, 0);
        m.restore();
        System.out.println("apos restore: mode=" + m.mode + " expanded=" + m.expanded + " bump=" + m.bumpActive);
        eq("mode apos restore", m.mode, DynamicBarModel.MODE_MUSIC, 0);
        eq("expanded apos restore", m.expanded ? 1 : 0, 1, 0);
        eq("bump inativo", m.bumpActive ? 1 : 0, 0, 0);

        m.setMode(DynamicBarModel.MODE_TRANSFER);
        for (int i = 0; i < 50; i++) m.tick(0.5f);
        System.out.println("xfer apos 50 ticks=" + m.xfer + " (limite 100)");
        eq("xfer clamp", m.xfer, 100, 0);

        m.setMode(DynamicBarModel.MODE_MUSIC);
        m.pos = 213.8f;
        m.tick(0.5f);
        System.out.println("fim da faixa: track=" + m.track + " pos=" + m.pos
                + " fmt(214)=" + DynamicBarModel.fmt(214) + " fmt(65)=" + DynamicBarModel.fmt(65));
        eq("wrap track", m.track, 1, 0);
        eq("wrap pos", m.pos, 0.3, 1e-3);  // wrap preserva o excedente (revisão 2026-12-04): 213.8+0.5-214
        eq("fmt(214)", "3:34".equals(DynamicBarModel.fmt(214)) ? 1 : 0, 1, 0);
        eq("fmt(65)", "1:05".equals(DynamicBarModel.fmt(65)) ? 1 : 0, 1, 0);

        m.stepTrack(-1);
        System.out.println("track -1 de 1 -> " + m.track);
        eq("track -1", m.track, 0, 0);

        // ---------------- arcos SVG (esperados da checagem python do porte original) ----------------
        double[] w = SvgIcons.arcCenter(2.5f, 9f, 15f, 15f, 0f, false, true, 21.5f, 9f);
        System.out.printf("wifi arc: center=(%.2f,%.2f) start=%.1f sweep=%.1f%n", w[0], w[1], w[2], w[3]);
        eq("wifi cx", w[0], 12.0, 1e-2);
        eq("wifi cy", w[1], 20.61, 1e-2);
        eq("wifi start", w[2], -129.3, 0.1);
        eq("wifi sweep", w[3], 78.6, 0.1);
        double midY = w[1] + 15.0 * Math.sin(Math.toRadians(w[2] + w[3] / 2.0));
        System.out.println("mid point y=" + String.format("%.2f", midY) + " (chord y=9) -> "
                + (midY < 9 ? "bulges up OK" : "WRONG"));
        eq("wifi bulge acima", midY < 9 ? 1 : 0, 1, 0);

        double[] c = SvgIcons.arcCenter(18.5f, 4f, 1.5f, 1.5f, 0f, false, true, 20f, 5.5f);
        System.out.printf("corner arc: center=(%.2f,%.2f) start=%.1f sweep=%.1f%n", c[0], c[1], c[2], c[3]);
        eq("corner cx", c[0], 18.5, 1e-2);
        eq("corner cy", c[1], 5.5, 1e-2);
        eq("corner start", c[2], -90, 0.1);
        eq("corner sweep", c[3], 90, 0.1);

        double[] l = SvgIcons.arcCenter(8f, 8f, 4f, 4f, 0f, false, true, 16f, 8f);
        System.out.printf("lock arc: center=(%.2f,%.2f) start=%.1f sweep=%.1f%n", l[0], l[1], l[2], l[3]);
        eq("lock cx", l[0], 12, 1e-2);
        eq("lock cy", l[1], 8, 1e-2);
        eq("lock start", l[2], 180, 0.1);
        eq("lock sweep", l[3], 180, 0.1);

        System.out.println("eventos=" + n[0] + " falhas=" + fails);
        if (fails > 0) System.exit(1);
    }
}
