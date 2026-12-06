package com.philco.dynbar.ui;

import java.util.ArrayList;

/** Linha (prateleira ou barra) da Home: estilo, geometria e itens. */
public final class HomeRow {

    public static final int STYLE_TABS = 0;   // abas do topo (Google TV)
    public static final int STYLE_HERO = 1;   // destaque cinematografico (Apple TV)
    public static final int STYLE_APPS = 2;   // tiles de app
    public static final int STYLE_CHIPS = 3;  // chips compactos (entradas)

    public final int style;
    public final String title;
    public final ArrayList<HomeItem> items = new ArrayList<HomeItem>();

    /** Geometria em coordenadas de 1280x720. */
    public int y, itemW, itemH, gap, padX;

    public HomeRow(int style, String title, int y, int itemW, int itemH, int gap, int padX) {
        this.style = style;
        this.title = title;
        this.y = y;
        this.itemW = itemW;
        this.itemH = itemH;
        this.gap = gap;
        this.padX = padX;
    }

    public HomeRow add(HomeItem item) {
        items.add(item);
        return this;
    }

    public int size() { return items.size(); }

    public HomeItem get(int index) {
        if (items.isEmpty()) return null;
        return items.get(clamp(index));
    }

    public int clamp(int index) {
        if (items.isEmpty()) return 0;
        if (index < 0) return 0;
        if (index >= items.size()) return items.size() - 1;
        return index;
    }
}
