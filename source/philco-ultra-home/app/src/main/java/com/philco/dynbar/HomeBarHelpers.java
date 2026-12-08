package com.philco.dynbar;

import android.view.KeyEvent;
import java.util.Map;

/**
 * Helpers puros (sem dependencia de Context/Activity/View) extraidos da logica
 * de barra do {@link HomeActivity} (syncBarInfo, onBarChanged, dispatchKeyEvent)
 * para serem testaveis na JVM. Cada metodo replica exatamente a decisao anterior,
 * preservando o comportamento.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class HomeBarHelpers {

    private HomeBarHelpers() { }

    // ---- Remote PIN formatting ----

    /** Formata o PIN remoto: null/empty -> "------". */
    public static String formatRemotePin(String pin) {
        return pin == null || pin.length() == 0 ? "------" : pin;
    }

    // ---- Input source clamping ----

    /** Clamp de indice de entrada (0..4). */
    public static int clampInputSource(int active) {
        return Math.max(0, Math.min(4, active));
    }

    // ---- IP formatting ----

    /** Formata IP a partir de int (little-endian). */
    public static String formatIpAddress(int ip) {
        return (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
    }

    // ---- SSID cleaning ----

    /** Remove aspas do SSID. */
    public static String cleanSsid(String ssid) {
        if (ssid == null) return null;
        if (ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() >= 2) {
            return ssid.substring(1, ssid.length() - 1);
        }
        return ssid;
    }

    /** SSID para exibicao: null/empty -> "Wi-Fi conectado". */
    public static String displaySsid(String ssid) {
        String cleaned = cleanSsid(ssid);
        return cleaned == null || cleaned.length() == 0 ? "Wi-Fi conectado" : cleaned;
    }

    // ---- EQ preset clamping ----

    /** Clamp de preset de EQ (0..3). */
    public static int clampEqPreset(int preset) {
        return Math.max(0, Math.min(3, preset));
    }

    // ---- Brightness conversion ----

    /** Converte brilho (0.0..1.0) para percentual (0..100). */
    public static int brightnessToPercent(float brightness) {
        return (int) (brightness * 100);
    }

    // ---- Track delta ----

    /** Delta de faixa (circular). */
    public static int trackDelta(int current, int last, int len) {
        if (len <= 0) return 0;
        return Math.floorMod(current - last, len);
    }

    /** True se deve pular para anterior (delta == len-1). */
    public static boolean shouldSkipPrevious(int delta, int len) {
        return len > 1 && delta == len - 1;
    }

    // ---- Key remapping ----

    /** Remapeia tecla via scanMap. Retorna o keycode original se nao houver mapeamento. */
    public static int remapKey(int scan, int key, Map<Integer, Integer> scanMap) {
        if (scan == 0 || scanMap == null) return key;
        Integer mapped = scanMap.get(scan);
        if (mapped != null && mapped != 0 && mapped != key) return mapped;
        return key;
    }


    // ---- Gamepad normalization ----

    /** True se a tecla deve ser normalizada para DPAD_CENTER (gamepad ShanWan). */
    public static boolean isGamepadNormalization(int key, int scan) {
        return (key == KeyEvent.KEYCODE_BACK && scan == 314)
                || (key == KeyEvent.KEYCODE_BUTTON_A && scan == 304);
    }

    // ---- Idle wake ----

    /** True se a tecla acorda e age (OK/ENTER). */
    public static boolean isIdleWakeKey(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

}
