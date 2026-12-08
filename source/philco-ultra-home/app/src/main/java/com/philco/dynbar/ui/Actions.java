package com.philco.dynbar.ui;

/** Acoes que um item da Home pode disparar. O host decide o que fazer. */
public final class Actions {

    public static final int NONE = 0;

    // Abas do topo.
    public static final int NAV_HOME = 1;
    public static final int NAV_APPS = 2;
    public static final int NAV_TV = 3;
    public static final int NAV_SETTINGS = 5;

    // Linhas de conteudo.
    public static final int INPUT_SWITCH = 30;
    public static final int APP_OPEN = 40;

    // Atalhos de overlay (usados pela barra e pelo teclado).
    public static final int OPEN_APPS = 50;
    public static final int OPEN_QUICK = 51;
    public static final int OPEN_WALL = 52;
    public static final int OPEN_POWER = 53;
    public static final int OPEN_SEARCH = 54;
    public static final int OPEN_MUSIC = 55;
    public static final int TOGGLE_REMOTE = 56;
    public static final int OPEN_TV = 57;
    public static final int OPEN_ASSISTANT = 58;

    // Card de musica (condicional) da Home Ambiente.
    public static final int MEDIA_TOGGLE = 60;
    public static final int MEDIA_NEXT = 61;
    public static final int MEDIA_PREV = 62;

    private Actions() { }
}
