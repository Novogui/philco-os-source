package com.philco.ultra777.home;

import android.content.Context;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import com.philco.ultra777.home.AuroraDynamicBarView;

/**
 * [preview] Arnês exclusivo do source set DEBUG (nao entra no APK release — provado no dex).
 *
 * Existe para o Android Studio renderizar a AuroraDynamicBarView no Layoutlib
 * (aba "Split"/"Design") sem precisar da TV. A view real e construida 100% em
 * codigo e so recebe estado via setters chamados pela MainActivity — este wrapper
 * chama os MESMOS setters com dados de demonstracao, usando os tokens reais.
 *
 * Uso no XML de preview (troca de estado sem recompilar):
 *   app:demo="music|volume|wifi|weather|news|clock|source|gaming|system|mute|nowifi"
 *   tools:demo="..." tambem funciona (atributo de design, nao empacota).
 * Se nenhum for informado, usa MUSIC.
 */
public class AuroraDynamicBarPreview extends AuroraDynamicBarView {

    /** Estados de demonstracao — cada um alimenta a barra com um modo real. */
    public static final String DEMO_MUSIC = "music";
    public static final String DEMO_VOLUME = "volume";
    public static final String DEMO_WIFI = "wifi";
    public static final String DEMO_WEATHER = "weather";
    public static final String DEMO_NEWS = "news";
    public static final String DEMO_CLOCK = "clock";
    public static final String DEMO_SOURCE = "source";
    public static final String DEMO_GAMING = "gaming";
    public static final String DEMO_SYSTEM = "system";
    public static final String DEMO_MUTE = "mute";
    public static final String DEMO_NOWIFI = "nowifi";

    // Modos reais da view (AuroraDynamicBarView.MODE_*).
    private static final int MODE_AUTO = 0;

    // Tokens identicos aos usados pela MainActivity em updateDynamicBar().
    private static final int TOKEN_CYAN       = 0xFF57D6D0;
    private static final int TOKEN_GOLD_LIGHT = 0xFFF2D68D;
    private static final int TOKEN_RED        = 0xFFFF8A80;
    private static final int TOKEN_PURPLE     = 0xFFB18CFF;

    private static final String TAG = "AuroraPreview";

    public AuroraDynamicBarPreview(Context context) {
        super(context);
        configure(DEMO_MUSIC);
    }

    /** Inflado a partir do XML de preview: le o estado pedido em app:/tools:. */
    public AuroraDynamicBarPreview(Context context, AttributeSet attrs) {
        super(context);
        configure(readDemo(context, attrs));
    }

    private static String readDemo(Context context, AttributeSet attrs) {
        if (attrs == null) return DEMO_MUSIC;
        int[] demoAttr = {R.attr.demo};
        int[] toolsDemo = {R.attr.tools_demo};
        String value = null;
        try {
            android.content.res.TypedArray a = context.obtainStyledAttributes(attrs, demoAttr);
            value = a.getString(0);
            a.recycle();
            if (value == null) {
                android.content.res.TypedArray t = context.obtainStyledAttributes(attrs, toolsDemo);
                value = t.getString(0);
                t.recycle();
            }
        } catch (Throwable t) {
            Log.w(TAG, "attr demo nao resolvido no Layoutlib; usando music", t);
        }
        if (value == null) return DEMO_MUSIC;
        value = value.trim().toLowerCase(java.util.Locale.US);
        // Valida contra os nomes conhecidos; desconhecido cai em MUSIC.
        for (String known : new String[]{
                DEMO_MUSIC, DEMO_VOLUME, DEMO_WIFI, DEMO_WEATHER, DEMO_NEWS,
                DEMO_CLOCK, DEMO_SOURCE, DEMO_GAMING, DEMO_SYSTEM, DEMO_MUTE, DEMO_NOWIFI}) {
            if (known.equals(value)) return value;
        }
        Log.w(TAG, "demo desconhecido '" + value + "'; usando music");
        return DEMO_MUSIC;
    }

    private void configure(String demo) {
        setCenterMode(MODE_AUTO);
        setVolumeStep(2);
        setRgbEnabled(true);
        setListener(new Listener() {
            @Override public void onVolumeClick() { }
            @Override public void onWifiClick() { }
            @Override public void onCenterClick() { }
            @Override public void onCenterLongClick() { }
            @Override public void onPrevClick() { }
            @Override public void onPlayClick() { }
            @Override public void onNextClick() { }
            @Override public void onVolumeAdjust(int deltaPercent) { }
            @Override public void onVolumeMuteToggle() { }
            @Override public void onQuickSheet() { }
            @Override public void onOemSound() { }
            @Override public void onMusicApp() { }
            @Override public void onNewsRefresh() { }
            @Override public void onNewsStep(boolean next) { }
            @Override public void onCenterModePick(int mode) { }
            @Override public void onVolumeStepChange() { }
            @Override public void onRgbToggle() { }
        });

        // Base comum: sem faixa, Wi-Fi ligado, volume 40.
        setWifi(true, 3, "Casa_5G");
        setVolume(40, false);
        setTrack("Nenhuma faixa", "", false, false);

        if (DEMO_MUSIC.equals(demo)) {
            setTrack("Neon Horizon", "Aurora Vale", true, true);

        } else if (DEMO_VOLUME.equals(demo)) {
            setStatus(TvGlyphView.VOLUME, TOKEN_GOLD_LIGHT, "VOLUME",
                    "Sa\u00EDda \u00B7 alto-falantes da TV", "Ajustar pelo D-pad");
            setVolume(65, false);

        } else if (DEMO_WIFI.equals(demo)) {
            setWifi(true, 4, "Casa_5G");
            setStatus(TvGlyphView.WIFI, TOKEN_CYAN, "WI-FI",
                    "Casa_5G \u00B7 conectado", "Sinal excelente");

        } else if (DEMO_WEATHER.equals(demo)) {
            setWeather("24\u00B0", "Parcialmente nublado", 2, false);
            setStatus(TvGlyphView.WEATHER, TOKEN_CYAN, "CLIMA",
                    "24\u00B0 \u00B7 parcialmente nublado", "Joinville");

        } else if (DEMO_NEWS.equals(demo)) {
            setNews("Ponte nova liga as duas margens e encurta o tra\u00E7o em 18 minutos", 3, 8);

        } else if (DEMO_CLOCK.equals(demo)) {
            setCenterClock("21:47", "quinta-feira, 3 de dezembro");

        } else if (DEMO_SOURCE.equals(demo)) {
            setSourceDetail("FONTE DE V\u00CDDEO", "HDMI 2", "Entrada 2 \u00B7 source 17");

        } else if (DEMO_GAMING.equals(demo)) {
            setStatus(TvGlyphView.GAMING, TOKEN_PURPLE, "MODO JOGO",
                    "Lat\u00EAncia m\u00EDnima ativa", "8 ms");

        } else if (DEMO_SYSTEM.equals(demo)) {
            setSystemDetail("SISTEMA", "Volume 40 \u00B7 Wi-Fi 3 barras",
                    "Sa\u00EDda \u00B7 alto-falantes da TV");

        } else if (DEMO_MUTE.equals(demo)) {
            setStatus(TvGlyphView.VOLUME, TOKEN_RED, "MUDO",
                    "Som desativado", "OK reativa o som");
            setVolume(40, true);

        } else if (DEMO_NOWIFI.equals(demo)) {
            setWifi(false, 0, "");
            setStatus(TvGlyphView.WIFI, TOKEN_RED, "SEM WI-FI",
                    "Rede indispon\u00EDvel", "Offline");
        }

        setVisibility(View.VISIBLE);
        injectFakeText();
        requestLayout();
        invalidate();
    }
/**

     * [preview] Injeta strings de demonstracao nas TextViews filhas.
     *
     * MOTIVO: os setters de estado (setTrack/setStatus/setNews...) gravam os tokens
     * mas a view real so aplica o texto quando a MainActivity chama updateDynamicBar()
     * com dados vivos. No preview nao ha player, entao as labels ficavam vazias e o
     * render nao permitia comparar TIPOGRAFIA com a TV.
     *
     * Isso eh 100% diagnostico do source set DEBUG (nao entra no APK release).
     */
    private void injectFakeText() {
        final String[] textos = {
                "Neon Horizon",          // titulo
                "Aurora Vale",           // artista
                "Casa_5G",               // rede
                "HDMI 2",                // fonte
                "VOLUME 40",             // estado
                "Sinal excelente"        // detalhe
        };
        final int[] idx = {0};
        walkText(this, textos, idx);
    }

    private static void walkText(View v, String[] textos, int[] idx) {
        if (v instanceof android.widget.TextView) {
            android.widget.TextView tv = (android.widget.TextView) v;
            String s = textos[Math.min(idx[0], textos.length - 1)];
            idx[0]++;
            tv.setText(s);
            tv.setVisibility(View.VISIBLE);
            return;
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                walkText(g.getChildAt(i), textos, idx);
            }
        }
    }
}
