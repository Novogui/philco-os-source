package com.philco.dynbar.remote;

import android.media.AudioManager;

import com.philco.dynbar.media.Track;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Helpers puros (sem dependencia de Context/Socket) extraidos de
 * {@link RemoteCommandServer} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao/string anterior, preservando o comportamento; a
 * delegacao no servidor nao altera nenhuma rota.
 *
 * Regras:
 *  - Nenhum metodo referencia Android alem de {@link AudioManager} (volume/mudo)
 *    e {@link Track} (chave de faixa); ambos presentes no classpath de teste.
 *  - Null/empty/bounds sao tratados defensivamente: nunca lancam NPE.
 */
public final class RemoteCommandHelpers {

    private RemoteCommandHelpers() { }

    // ---------------------------------------------------------------- nav

    /** Acao de navegacao -> keycode (0 = invalida). Case-sensitive de proposito. */
    public static int navKeyCode(String action) {
        if (action == null) return 0;
        if ("up".equals(action)) return android.view.KeyEvent.KEYCODE_DPAD_UP;
        if ("down".equals(action)) return android.view.KeyEvent.KEYCODE_DPAD_DOWN;
        if ("left".equals(action)) return android.view.KeyEvent.KEYCODE_DPAD_LEFT;
        if ("right".equals(action)) return android.view.KeyEvent.KEYCODE_DPAD_RIGHT;
        if ("ok".equals(action)) return android.view.KeyEvent.KEYCODE_DPAD_CENTER;
        if ("enter".equals(action)) return android.view.KeyEvent.KEYCODE_ENTER;
        if ("back".equals(action)) return android.view.KeyEvent.KEYCODE_BACK;
        return 0;
    }

    // ---------------------------------------------------------------- pin

    /**
     * Comparacao do PIN em tempo constante: varre sempre todo o token
     * (tamanho fixo de varredura), sem early-return por byte.
     */
    public static boolean pinMatches(String expected, String provided) {
        if (expected == null || provided == null) return false;
        if (expected.length() == 0 || provided.length() == 0) return false;
        int diff = expected.length() ^ provided.length();
        int n = Math.max(expected.length(), provided.length());
        for (int i = 0; i < n; i++) {
            char e = (i >= expected.length()) ? 0x2A : expected.charAt(i);
            char p = (i >= provided.length()) ? 0x2B : provided.charAt(i);
            diff |= e ^ p;
        }
        return diff == 0;
    }

    // ---------------------------------------------------------------- track key

    /** Chave estavel de uma faixa para a rede de speakers ("" se invalida). */
    public static String trackKeyOf(Track track) {
        if (track == null || track.uri == null) return "";
        String s = track.uri.toString();
        if (s == null) return "";
        if ("content".equalsIgnoreCase(track.uri.getScheme())) {
            String last = track.uri.getLastPathSegment();
            if (last != null && last.length() > 0) return "c:" + last;
        }
        return "u:" + Integer.toHexString(s.hashCode());
    }

    // ---------------------------------------------------------------- http helpers

    /** Valor de um header (case-insensitive); "" se ausente. */
    public static String headerValue(String[] lines, String wanted) {
        if (lines == null || wanted == null) return "";
        for (String line : lines) {
            if (line == null) continue;
            int colon = line.indexOf(':');
            if (colon > 0 && wanted.equalsIgnoreCase(line.substring(0, colon).trim()))
                return line.substring(colon + 1).trim();
        }
        return "";
    }

    /** Content-Length dos headers; -1 se ausente/invalido. */
    public static long contentLength(String[] lines) {
        try { return Long.parseLong(headerValue(lines, "content-length")); }
        catch (NumberFormatException ignored) { return -1L; }
    }

    /** Parse de form-urlencoded (body ou query string). */
    public static Map<String, String> parseForm(String body) {
        Map<String, String> values = new HashMap<String, String>();
        if (body == null || body.length() == 0) return values;
        for (String pair : body.split("&")) {
            if (pair == null || pair.length() == 0) continue;
            int equals = pair.indexOf('=');
            if (equals < 0) continue;
            try {
                values.put(URLDecoder.decode(pair.substring(0, equals), "UTF-8"),
                        URLDecoder.decode(pair.substring(equals + 1), "UTF-8"));
            } catch (Exception ignored) { }
        }
        return values;
    }

    /** Divide lista por '\\n' (nomes reais podem conter virgula). */
    public static String[] splitList(String value) {
        if (value == null || value.length() == 0) return new String[0];
        return value.split("\n");
    }

    /** parseInt defensivo. */
    public static int parseInt(String value, int fallback) {
        if (value == null) return fallback;
        try { return Integer.parseInt(value.trim()); } catch (Exception ignored) { return fallback; }
    }

    /** parseLong defensivo. */
    public static long parseLong(String value, long fallback) {
        if (value == null) return fallback;
        try { return Long.parseLong(value.trim()); } catch (Exception ignored) { return fallback; }
    }

    /** Normaliza texto: null/vazio/"<unknown>"/"unknown" -> fallback. */
    public static String text(String value, String fallback) {
        if (value == null) return fallback;
        String trimmed = value.trim();
        if (trimmed.length() == 0 || "<unknown>".equalsIgnoreCase(trimmed)
                || "unknown".equalsIgnoreCase(trimmed)) return fallback;
        return trimmed;
    }

    /** JSON de sucesso. */
    public static JSONObject ok() throws Exception {
        JSONObject out = new JSONObject();
        out.put("ok", true);
        return out;
    }

    /** JSON de erro. */
    public static JSONObject jsonError(String message) {
        JSONObject out = new JSONObject();
        try { out.put("ok", false); out.put("error", message == null ? "" : message); } catch (Exception ignored) { }
        return out;
    }

    /** Mudo real no KitKat: volume do stream == 0. */
    public static boolean isMusicMuted(AudioManager audio) {
        if (audio == null) return false;
        try {
            return audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        } catch (Throwable error) {
            return false;
        }
    }

    /** Pula bytes de um InputStream (skip + read fallback). */
    public static void skipFully(InputStream in, long bytes) throws java.io.IOException {
        if (in == null || bytes <= 0) return;
        long left = bytes;
        byte[] scratch = new byte[4096];
        while (left > 0) {
            long skipped = in.skip(left);
            if (skipped > 0) {
                left -= skipped;
            } else {
                int r = in.read(scratch, 0, (int) Math.min(scratch.length, left));
                if (r < 0) throw new java.io.IOException("EOF ao pular para o range");
                left -= r;
            }
        }
    }
}