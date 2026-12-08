package com.philco.dynbar.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Glifos do Material Symbols Outlined (subset 51 icones, Apache 2.0 —
 * atribuicao na tela Sobre). Codepoints PUA: na API 19 o drawText nao faz
 * ligaduras, entao cada icone e um caractere unico. Fonte em
 * assets/fonts/MaterialSymbolsOutlined.ttf, carregada por Theme.init.
 */
public final class Icons {

    // 12 modos da Dynamic Bar
    public static final String VOLUME_UP = "\uE050";
    public static final String VOLUME_OFF = "\uE04F";
    public static final String WIFI = "\uE63E";
    public static final String WIFI_OFF = "\uE648";
    public static final String WEATHER = "\uF172";           // partly_cloudy_day
    public static final String PARTLY_CLOUDY_DAY = "\uF172";
    public static final String MUSIC_NOTE = "\uE3A1";
    public static final String NEWSPAPER = "\uEB81";
    public static final String SCHEDULE = "\uE192";
    public static final String SOURCE = "\uE8C2";            // settings_input_hdmi
    public static final String GAMING = "\uE6EC";            // sports_esports
    public static final String TRANSFER = "\uE8D4";          // swap_horiz
    public static final String PODCASTS = "\uF048";

    // rail e overlays
    public static final String HOME = "\uE88A";
    public static final String APPS = "\uE5C3";
    public static final String SEARCH = "\uE8B6";
    public static final String TV = "\uE333";
    public static final String WALLPAPER = "\uE1BC";
    public static final String TUNE = "\uE429";
    public static final String BOLT = "\uEA0B";

    // painel rapido / preferencias / cidade
    public static final String BRIGHTNESS_HIGH = "\uE1AC";    // brightness_high
    public static final String NOTIFICATIONS = "\uE7F4";
    public static final String LANGUAGE = "\uE894";
    public static final String DOWNLOAD = "\uE171";
    public static final String DELETE = "\uE872";
    public static final String INFO = "\uE88E";
    public static final String SETTINGS = "\uE8B8";
    public static final String CLOUD = "\uE2BD";
    public static final String LOCK = "\uE88D";
    public static final String CHECK = "\uE5CA";
    public static final String IMAGE = "\uE251";
    public static final String EVENT = "\uE24F";
    public static final String PALETTE = "\uE3B7";
    public static final String EXPLORE = "\uE87A";

    // clima
    public static final String SUNNY = "\uE81A";
    public static final String RAINY = "\uF176";
    public static final String CLOUDY = "\uF172";            // partly_cloudy_day
    public static final String THUNDERSTORM = "\uEBDB";
    public static final String SNOWING = "\uE80F";
    public static final String FOGGY = "\uE818";
    public static final String WATER_DROP = "\uE798";
    public static final String AIR = "\uEFD8";

    // player
    public static final String PLAY_ARROW = "\uE037";
    public static final String PAUSE = "\uE034";
    public static final String SKIP_NEXT = "\uE044";
    public static final String SKIP_PREVIOUS = "\uE045";

    // cidade / rede / sistema
    public static final String LOCATION_ON = "\uE0C8";       // place
    public static final String CAST = "\uE307";
    public static final String SMART_DISPLAY = "\uF06A";
    public static final String MEMORY = "\uE322";
    public static final String SERVER = "\uE875";            // dns
    public static final String POWER = "\uE63C";

    /**
     * Desenha um glifo no baseline informado. O Paint deve ja ter cor e
     * alinhamento definidos; tamanho/typeface sao restaurados ao fim
     * (zero alocacao). Sem SYMBOLS: nao desenha nada.
     */
    public static void draw(Canvas c, String glyph, Paint p, float sizePx, float x, float yBaseline) {
        Typeface sym = Theme.SYMBOLS;
        if (glyph == null || sym == null) return;
        Typeface prev = p.getTypeface();
        float prevSize = p.getTextSize();
        p.setTypeface(sym);
        p.setTextSize(sizePx);
        c.drawText(glyph, x, yBaseline, p);
        p.setTypeface(prev);
        p.setTextSize(prevSize);
    }

    private Icons() { }
}