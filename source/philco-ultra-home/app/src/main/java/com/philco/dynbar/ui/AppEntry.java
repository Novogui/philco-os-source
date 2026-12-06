package com.philco.dynbar.ui;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

/** App inicializavel instalado na TV. */
public final class AppEntry {

    public final String pkg;
    public final String cls;
    public final String label;
    public final String shortLabel;
    public final Drawable icon;
    public final String key;            // cache (evita concatenação por comparação)

    public AppEntry(String pkg, String cls, String label, Drawable icon) {
        this.pkg = pkg;
        this.cls = cls;
        this.label = label;
        this.shortLabel = ellipsize(label, 14);
        this.icon = icon;
        this.key = pkg + "/" + cls;
    }

    public ComponentName component() { return new ComponentName(pkg, cls); }

    public String key() { return pkg + "/" + cls; }

    private static String ellipsize(String s, int n) {
        if (s == null) return "";
        return s.length() > n ? s.substring(0, n - 1) + "\u2026" : s;
    }
}
