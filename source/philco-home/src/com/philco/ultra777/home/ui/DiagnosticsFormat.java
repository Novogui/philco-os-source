package com.philco.ultra777.home.ui;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Pure formatting helpers for the diagnostics panel. No Android dependency. */
public final class DiagnosticsFormat {

    private DiagnosticsFormat() { }

    /** KB (as reported by Debug.MemoryInfo) to "12,3" MB, Brazilian decimal comma. */
    public static String formatMb(long kb) {
        float mb = kb / 1024f;
        String value = String.format(Locale.US, "%.1f", mb);
        return value.replace('.', ',');
    }

    /** Realtek source IDs proven on this TV; unknown IDs are shown raw. */
    public static String sourceLabel(int source) {
        switch (source) {
            case 27: return "AR (27)";
            case 1:  return "Cabo (1)";
            case 5:  return "AV (5)";
            case 18: return "HDMI 1 (18)";
            case 17: return "HDMI 2 (17)";
            default: return source < 0 ? "—" : "Fonte " + source + " (" + source + ")";
        }
    }

    /** Integer IP from WifiInfo to dotted decimal. Never emits MAC or SSID. */
    public static String formatIp(int address) {
        if (address == 0) return "—";
        return (address & 0xFF) + "." + ((address >> 8) & 0xFF) + "."
                + ((address >> 16) & 0xFF) + "." + ((address >> 24) & 0xFF);
    }

    /** "diag-AAAAMMDD-HHMMSS.txt" — only digits, dash and dot survive. */
    public static String safeFileName(long epochMs) {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date(epochMs));
        return sanitize("diag-" + stamp + ".txt");
    }

    public static String sanitize(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.') {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** "01 d 02:03" for long uptimes, "02:03" for short ones. */
    public static String formatUptime(long elapsedMs) {
        if (elapsedMs < 0L) elapsedMs = 0L;
        long totalMinutes = elapsedMs / 60000L;
        long days = totalMinutes / 1440L;
        long hours = (totalMinutes % 1440L) / 60L;
        long minutes = totalMinutes % 60L;
        String clock = String.format(Locale.US, "%02d:%02d", hours, minutes);
        return days > 0L ? days + " d " + clock : clock;
    }

    /** The APK hash is public information; the signing key never is. */
    public static boolean isSha256Hex(String value) {
        if (value == null || value.length() != 64) return false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F'))) {
                return false;
            }
        }
        return true;
    }

    /** Splits the hash in two 32-char lines, as required by the panel layout. */
    public static String[] wrapHash(String hash) {
        if (!isSha256Hex(hash)) return new String[]{"—", ""};
        return new String[]{hash.substring(0, 32), hash.substring(32)};
    }
}
