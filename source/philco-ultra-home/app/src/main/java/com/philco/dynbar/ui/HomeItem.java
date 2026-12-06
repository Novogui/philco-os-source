package com.philco.dynbar.ui;

import android.graphics.drawable.Drawable;

/**
 * Item de uma linha da Home: rotulo, acao e payload. Imutavel.
 */
public final class HomeItem {

    public static final int KIND_TAB = 0;
    public static final int KIND_ACTION = 1;
    public static final int KIND_APP = 2;
    public static final int KIND_CHIP = 3;

    public final int kind;
    public final String label;
    public final String sub;
    public final int accent;
    public final int action;
    public final int payload;

    /** Icone de app (KIND_APP). */
    public Drawable icon;

    public HomeItem(int kind, String label, String sub, int accent, int action) {
        this(kind, label, sub, accent, action, -1);
    }

    public HomeItem(int kind, String label, String sub, int accent, int action, int payload) {
        this.kind = kind;
        this.label = label == null ? "" : label;
        this.sub = sub == null ? "" : sub;
        this.accent = accent;
        this.action = action;
        this.payload = payload;
    }
}
