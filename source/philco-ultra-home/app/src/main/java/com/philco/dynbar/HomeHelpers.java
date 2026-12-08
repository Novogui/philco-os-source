package com.philco.dynbar;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

import com.philco.dynbar.assistant.HolidayCalendar;

/**
 * Helpers puros (sem dependencia de Context/Activity/View) extraidos de
 * {@link HomeActivity} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento; a delegacao
 * no HomeActivity nao altera nenhuma rota.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE).
 */
public final class HomeHelpers {

    private HomeHelpers() { }

    /** Volume percentual (0..100) a partir de v/max. */
    public static int volumePercentOf(int v, int max) {
        return max == 0 ? 0 : Math.round(v * 100f / max);
    }

    /** Clamp de brilho (0.05..1.0). */
    public static float clampBrightness(float value) {
        return value < 0.05f ? 0.05f : (value > 1f ? 1f : value);
    }

    /** Dias ate o feriado (meio-dia contra meio-dia). */
    public static int daysUntil(Calendar now, HolidayCalendar.Holiday h) {
        if (now == null || h == null) return 0;
        Calendar target = Calendar.getInstance();
        target.clear();
        target.set(h.year, h.month - 1, h.day, 12, 0, 0);
        Calendar today = (Calendar) now.clone();
        today.set(Calendar.HOUR_OF_DAY, 12);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        return (int) Math.round((target.getTimeInMillis() - today.getTimeInMillis()) / 86400000.0);
    }

    /** "314=23,240=20" -> {314:23, 240:20}. Entrada invalida ignorada. */
    public static Map<Integer, Integer> parseScanMap(String spec) {
        Map<Integer, Integer> map = new HashMap<Integer, Integer>();
        if (spec == null || spec.trim().length() == 0) return map;
        for (String pair : spec.split(",")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            try {
                int scan = Integer.parseInt(pair.substring(0, eq).trim());
                int key = Integer.parseInt(pair.substring(eq + 1).trim());
                if (scan > 0 && key > 0) map.put(scan, key);
            } catch (NumberFormatException ignored) { }
        }
        return map;
    }
}