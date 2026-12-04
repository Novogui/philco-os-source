package com.philco.ultra777.home.weather;

/**
 * [fiscal] Lote 2: formatacao e classificacao PURAS do clima, extraidas da
 * MainActivity para serem testaveis em JVM. Esta classe nao referencia Android:
 * a obtencao de recursos/desenho continua na MainActivity, que apenas mapeia o
 * {@link Glyph} devolvido aqui para o R.drawable correspondente. Cada metodo
 * replica exatamente a decisao/string anterior, entao a delegacao preserva o
 * comportamento.
 */
public final class WeatherFormatter {

    private WeatherFormatter() { }

    /** Familia visual do icone; a MainActivity traduz para o drawable certo. */
    public enum Glyph {
        SUNNY, PARTLY_CLOUDY, CLOUDY, FOGGY, SNOWY, THUNDERSTORM, RAINY
    }

    /** Descricao pt-BR do codigo WMO devolvido pelo Open-Meteo. */
    public static String describeWeather(int code) {
        if (code == 0) return "Céu limpo";
        if (code == 1) return "Predomínio de sol";
        if (code == 2) return "Parcialmente nublado";
        if (code == 3) return "Nublado";
        if (code == 45 || code == 48) return "Neblina";
        if (code >= 51 && code <= 57) return "Garoa";
        if (code >= 61 && code <= 67) return "Chuva";
        if (code >= 71 && code <= 77) return "Neve";
        if (code >= 80 && code <= 82) return "Pancadas de chuva";
        if (code >= 85 && code <= 86) return "Neve";
        if (code >= 95) return "Trovoadas";
        return "Condição variável";
    }

    /** Nome curto: texto antes da primeira virgula, ou a cidade padrao. */
    public static String compactCityName(String city, String fallbackCity) {
        if (city == null || city.length() == 0) return fallbackCity;
        int separator = city.indexOf(',');
        return (separator < 0 ? city : city.substring(0, separator)).trim();
    }

    /** Texto de acessibilidade do card de clima (contentDescription). */
    public static String cardDescription(String city, String temperature, String condition) {
        return "Clima em " + city + ": " + temperature + ", " + condition
                + ". OK atualiza; pressione e segure para trocar a cidade.";
    }

    /** Icone diurno por codigo meteorologico. */
    public static Glyph dayGlyph(int code) {
        if (code == 0) return Glyph.SUNNY;
        if (code == 1 || code == 2) return Glyph.PARTLY_CLOUDY;
        if (code == 45 || code == 48) return Glyph.FOGGY;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return Glyph.SNOWY;
        if (code >= 95) return Glyph.THUNDERSTORM;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return Glyph.RAINY;
        return Glyph.CLOUDY;
    }

    /** Icone noturno por codigo meteorologico (sem lua; ver isMoonGlyph). */
    public static Glyph nightGlyph(int code) {
        if (code == 2) return Glyph.CLOUDY;
        if (code == 45 || code == 48) return Glyph.FOGGY;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return Glyph.SNOWY;
        if (code >= 95) return Glyph.THUNDERSTORM;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) return Glyph.RAINY;
        return Glyph.CLOUDY;
    }

    /** Noite de ceu limpo/parcial usa a lua desenhada em canvas. */
    public static boolean isMoonGlyph(int code, boolean night) {
        return night && (code == 0 || code == 1);
    }

    /**
     * True quando e noite. Prefere o is_day do Open-Meteo (0 noite, 1 dia);
     * quando o provedor nunca respondeu, cai na janela local 06:00-18:00.
     */
    public static boolean isNight(int isDayFlag, int hourOfDay) {
        if (isDayFlag == 0) return true;
        if (isDayFlag == 1) return false;
        return hourOfDay < 6 || hourOfDay >= 18;
    }

    /** Normaliza o tamanho do desenho da lua; <= 0 usa o padrao da tela. */
    public static int moonSizePx(int sizePx, int fallbackSizePx) {
        return sizePx <= 0 ? fallbackSizePx : sizePx;
    }
}
