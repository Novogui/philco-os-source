package com.philco.dynbar.weather;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.philco.dynbar.Tls12SocketFactory;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

import javax.net.ssl.HttpsURLConnection;

/**
 * Clima via Open-Meteo (HTTPS + TLS 1.2 via {@link Tls12SocketFactory}).
 *
 * Regras:
 *  - NUNCA na main thread: {@link #fetch} dispara uma Thread daemon; o resultado
 *    volta pelo Handler da main thread via {@link Callback}.
 *  - Cache em SharedPreferences ("philco_ultra_home", chaves weather_*): a UI pode
 *    pintar algo util offline; {@link #isStale} decide quando rebuscar (15 min).
 *  - Nenhuma rede no construtor/estático: só dentro de fetch().
 */
public final class WeatherRepository {

    private static final String PREFS = "philco_ultra_home";
    private static final String KEY_DESC = "weather_desc";
    private static final String KEY_TEMP = "weather_temp";
    private static final String KEY_RANGE = "weather_range";
    private static final String KEY_TIME = "weather_time";
    private static final String KEY_CITY = "weather_city_index";
    /** Janela de previsao que rotula o cache ("Cidade · 3 dias"); nao ha mais parsing diario. */
    private static final int FORECAST_DAYS = 3;
    private static final long STALE_MS = 15L * 60L * 1000L;
    private static final int TIMEOUT_MS = 5000;
    private static final int MAX_BODY_CHARS = 128 * 1024;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Resultado de uma consulta publicada na main thread. */
    public interface Callback {
        /** desc = texto pt-BR ("Parcialmente nublado"), temp = "24°C". */
        void onOk(String desc, String temp, String range);
        void onFail();
    }

    /** Snapshot do cache; {@code cityIndex} diz a qual cidade o cache pertence. */
    public static final class Snapshot {
        public final String desc;
        public final String temp;
        public final String range;
        public final int cityIndex;
        public final long timestamp;

        Snapshot(String desc, String temp, String range, int cityIndex, long timestamp) {
            this.desc = desc;
            this.temp = temp;
            this.range = range;
            this.cityIndex = cityIndex;
            this.timestamp = timestamp;
        }
    }

    private WeatherRepository() { }

    /** Dispara a busca em thread propria (daemon). Nunca bloqueia a main. */
    public static void fetch(Context context, final City city, final Callback callback) {
        final Context app = context == null ? null : context.getApplicationContext();
        if (app == null || city == null) {
            postFail(callback);
            return;
        }
        Thread worker = new Thread(new Runnable() {
            @Override public void run() {
                final Result result = fetchBlocking(app, city);
                if (callback == null) return;
                MAIN.post(new Runnable() {
                    @Override public void run() {
                        if (result != null) {
                            callback.onOk(result.desc, result.temp, result.range);
                        } else {
                            callback.onFail();
                        }
                    }
                });
            }
        }, "philco-weather");
        worker.setDaemon(true);
        worker.start();
    }

    /** Le o cache gravado por {@link #saveCache}; null se vazio/incompleto. */
    public static Snapshot loadCached(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return null;
        String desc = prefs.getString(KEY_DESC, null);
        if (desc == null) return null;
        String temp = prefs.getString(KEY_TEMP, "—");
        String range = prefs.getString(KEY_RANGE, "");
        return new Snapshot(desc, temp, range, prefs.getInt(KEY_CITY, 0), prefs.getLong(KEY_TIME, 0L));
    }

    public static void saveCache(Context context, int cityIndex, String desc, String temp,
                                 String range) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return;
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_DESC, desc);
        editor.putString(KEY_TEMP, temp);
        editor.putString(KEY_RANGE, range);
        editor.putInt(KEY_CITY, cityIndex);
        editor.putLong(KEY_TIME, System.currentTimeMillis());
        // Chaves da previsao diaria removida ficam limpas no proximo save.
        for (int i = 0; i < FORECAST_DAYS; i++) {
            editor.remove("weather_f" + i + "_label");
            editor.remove("weather_f" + i + "_value");
        }
        editor.apply();
    }

    /**
     * Invalida o cache do clima. Usado na troca de cidade: com {@link #saveCache}
     * ativo, o tempo fresco da cidade anterior faria {@link #loadCached} devolver
     * o clima dela por ate 15 min sob o rotulo da cidade nova.
     */
    public static void invalidateCache(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return;
        prefs.edit().remove(KEY_TIME).apply();
    }

    /** true quando o cache tem mais de 15 min (ou nao existe). */
    public static boolean isStale(SharedPreferences prefs) {
        if (prefs == null) return true;
        return System.currentTimeMillis() - prefs.getLong(KEY_TIME, 0L) > STALE_MS;
    }

    /** Sobrecarga por Context — {@link #prefs(Context)} é privado, o chamador não tem o objeto. */
    public static boolean isStale(Context context) {
        return isStale(prefs(context));
    }

    /** Cidade corrente do cache, clampada a {@link City#CITIES}. */
    public static int cityOf(Context context) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return 0;
        return Math.max(0, Math.min(City.CITIES.length - 1, prefs.getInt(KEY_CITY, 0)));
    }

    /** Persiste a cidade escolhida (clampada); no-op se prefs indisponível. */
    public static void saveCity(Context context, int cityIndex) {
        SharedPreferences prefs = prefs(context);
        if (prefs == null) return;
        int safe = Math.max(0, Math.min(City.CITIES.length - 1, cityIndex));
        prefs.edit().putInt(KEY_CITY, safe).apply();
    }

    // ------------------------------------------------------------------ interno

    private static SharedPreferences prefs(Context context) {
        if (context == null) return null;
        try {
            return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        } catch (Throwable t) {
            return null;
        }
    }

    private static void postFail(final Callback callback) {
        if (callback == null) return;
        MAIN.post(new Runnable() {
            @Override public void run() { callback.onFail(); }
        });
    }

    private static final class Result {
        final String desc, temp, range;

        Result(String desc, String temp, String range) {
            this.desc = desc;
            this.temp = temp;
            this.range = range;
        }
    }

    private static Result fetchBlocking(Context app, City city) {
        HttpsURLConnection connection = null;
        BufferedReader reader = null;
        try {
            String url = "https://api.open-meteo.com/v1/forecast?latitude=" + city.lat
                    + "&longitude=" + city.lon
                    + "&current=temperature_2m,weather_code"
                    + "&timezone=America/Sao_Paulo";
            connection = (HttpsURLConnection) new URL(url).openConnection();
            try {
                connection.setSSLSocketFactory(Tls12SocketFactory.create(app));
            } catch (Throwable tls) {
                return null; // TLS 1.2 indisponivel: sem fallback inseguro
            }
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setUseCaches(false);
            connection.setRequestMethod("GET");
            connection.setRequestProperty("User-Agent", "PhilcoOS-Ultra777/2.0 (Android 4.4)");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Connection", "close");
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) return null;

            InputStream stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            StringBuilder body = new StringBuilder(2048);
            char[] buffer = new char[2048];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                if (body.length() + read > MAX_BODY_CHARS) return null;
                body.append(buffer, 0, read);
            }
            return parse(body.toString(), city);
        } catch (Throwable t) {
            return null;
        } finally {
            if (reader != null) { try { reader.close(); } catch (Throwable ignored) { } }
            if (connection != null) connection.disconnect();
        }
    }

    private static Result parse(String json, City city) throws Exception {
        JSONObject root = new JSONObject(json);
        JSONObject current = root.getJSONObject("current");
        double currentTemp = current.optDouble("temperature_2m", Double.NaN);
        if (Double.isNaN(currentTemp)) throw new IllegalStateException("sem temperature_2m");
        int weatherCode = current.optInt("weather_code", -1);
        String temp = Math.round(currentTemp) + "°C";
        String desc = WeatherFormatter.describeWeather(weatherCode);
        String range = city.name + " · " + FORECAST_DAYS + " dias";
        return new Result(desc, temp, range);
    }
}
