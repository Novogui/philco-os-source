package com.philco.dynbar;

import java.util.Locale;

/**
 * Helpers puros (sem dependencia de Thread/Handler/Context) extraidos de
 * {@link PadRawInput} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento; a delegacao
 * no PadRawInput nao altera nenhuma rota de leitura.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class PadInputHelpers {

    public static final int DEADZONE_NUM = 70;
    public static final int RELEASE_NUM = 40;
    public static final int DEADZONE_DEN = 128;

    private static final String[] NAME_KEYWORDS = {
        "gamepad", "controller", "joystick", "xbox", "x-box",
        "playstation", "microsoft", "sony", "wireless"
    };

    private PadInputHelpers() { }

    /** Nome de dispositivo contem palavra-chave de gamepad? */
    public static boolean isGamepadName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.US);
        for (int i = 0; i < NAME_KEYWORDS.length; i++) {
            if (n.contains(NAME_KEYWORDS[i])) return true;
        }
        return false;
    }

    /** Perfil signed (Xbox/xpad) semeado pelo nome. */
    public static boolean isSignedProfile(String deviceName) {
        if (deviceName == null) return false;
        String n = deviceName.toLowerCase(Locale.US);
        return n.contains("xbox") || n.contains("x-box") || n.contains("microsoft");
    }

    /** Extrai texto entre aspas de uma linha do /proc/bus/input/devices. */
    public static String extractName(String line) {
        if (line == null) return "";
        int a = line.indexOf('"');
        int b = a >= 0 ? line.indexOf('"', a + 1) : -1;
        return (a >= 0 && b > a) ? line.substring(a + 1, b) : "";
    }

    /** Converte "B: KEY=ffff0000 0 ..." em words long (hex, sem sinal). */
    public static long[] parseBitmap(String line) {
        if (line == null) return new long[0];
        int eq = line.indexOf('=');
        if (eq < 0) return new long[0];
        String[] parts = line.substring(eq + 1).trim().split("\\s+");
        long[] words = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].length() == 0) { words[i] = 0L; continue; }
            try { words[i] = Long.parseLong(parts[i], 16); }
            catch (NumberFormatException e) { words[i] = 0L; }
        }
        return words;
    }

    /** Bit logico de um bitmap de /proc/bus/input/devices. */
    public static boolean bitSet(long[] printed, int bit) {
        if (printed == null || printed.length == 0) return false;
        if (bit < 0) return false;
        int idx = printed.length - 1 - (bit / 32);
        if (idx < 0 || idx >= printed.length) return false;
        return (printed[idx] & (1L << (bit % 32))) != 0;
    }

    /** Algum bit do word logico (32 bits) esta setado? */
    public static boolean isZeroWord(long[] printed, int logicalWord) {
        if (printed == null || printed.length == 0) return true;
        if (logicalWord < 0) return true;
        int idx = printed.length - 1 - logicalWord;
        if (idx < 0 || idx >= printed.length) return true;
        return printed[idx] == 0;
    }

    /** Bitmap inteiramente zero? */
    public static boolean isEmptyBitmap(long[] printed) {
        if (printed == null || printed.length == 0) return true;
        for (int i = 0; i < printed.length; i++) {
            if (printed[i] != 0) return false;
        }
        return true;
    }

    /** Direcao com histerese por eixo. */
    public static int axisDirection(int hat, int stickOffset, int amplitude, int current) {
        if (amplitude <= 0) amplitude = 1;
        int enter = (amplitude * DEADZONE_NUM) / DEADZONE_DEN;
        int release = (amplitude * RELEASE_NUM) / DEADZONE_DEN;
        int candidate;
        if (hat < 0 || stickOffset < -enter) candidate = -1;
        else if (hat > 0 || stickOffset > enter) candidate = 1;
        else candidate = 0;
        if (candidate != 0 || current == 0 || candidate == current) return candidate;
        if (current < 0 && (hat < 0 || stickOffset < -release)) return -1;
        if (current > 0 && (hat > 0 || stickOffset > release)) return 1;
        return 0;
    }

    /** Le u16 little-endian com bounds guard. */
    public static int u16(byte[] b, int off) {
        if (b == null || off < 0 || off + 1 >= b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    /** Le s32 little-endian com bounds guard. */
    public static int s32(byte[] b, int off) {
        if (b == null || off < 0 || off + 3 >= b.length) return 0;
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }
}