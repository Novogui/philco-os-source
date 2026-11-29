package com.philco.ultra777.home.ui;

/** Offline harness: javac -encoding UTF-8 this file plus DiagnosticsFormat.java. */
public final class DiagnosticsFormatHarness {

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        check("mb zero", "0,0".equals(DiagnosticsFormat.formatMb(0L)));
        check("mb decimal comma", "12,3".equals(DiagnosticsFormat.formatMb(12600L)));

        check("source AR", "AR (27)".equals(DiagnosticsFormat.sourceLabel(27)));
        check("source cable", "Cabo (1)".equals(DiagnosticsFormat.sourceLabel(1)));
        check("source AV", "AV (5)".equals(DiagnosticsFormat.sourceLabel(5)));
        check("source HDMI1", "HDMI 1 (18)".equals(DiagnosticsFormat.sourceLabel(18)));
        check("source HDMI2", "HDMI 2 (17)".equals(DiagnosticsFormat.sourceLabel(17)));
        check("source unknown", "—".equals(DiagnosticsFormat.sourceLabel(-1)));

        int ip = (192) | (168 << 8) | (0 << 16) | (71 << 24);
        check("ip format", "192.168.0.71".equals(DiagnosticsFormat.formatIp(ip)));
        check("ip missing", "—".equals(DiagnosticsFormat.formatIp(0)));

        String file = DiagnosticsFormat.safeFileName(0L);
        check("file regex", file.matches("diag-[0-9]{8}-[0-9]{6}\\.txt"));
        check("sanitize slashes", "diag20261129".equals(DiagnosticsFormat.sanitize("diag/2026\\11:29")));

        check("uptime short", "00:02".equals(DiagnosticsFormat.formatUptime(123000L)));
        check("uptime days", "1 d 02:03".equals(DiagnosticsFormat.formatUptime((1440L + 123L) * 60000L)));

        String hash = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        check("hash accepted", DiagnosticsFormat.isSha256Hex(hash));
        check("hash rejects short", !DiagnosticsFormat.isSha256Hex("abc"));
        check("hash rejects garbage", !DiagnosticsFormat.isSha256Hex(
                "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"));
        String[] lines = DiagnosticsFormat.wrapHash(hash);
        check("hash line 1", lines[0].equals(hash.substring(0, 32)));
        check("hash line 2", lines[1].equals(hash.substring(32)));
        check("hash fallback", DiagnosticsFormat.wrapHash(null)[0].equals("—"));

        System.out.println();
        System.out.println("RESULT " + (failed == 0 ? "ALL PASS" : "FAILURES " + failed)
                + " (" + passed + " checks passed)");
        if (failed != 0) System.exit(1);
    }

    private static void check(String label, boolean condition) {
        if (condition) { passed++; System.out.println("PASS " + label); }
        else { failed++; System.out.println("FAIL " + label); }
    }

    private DiagnosticsFormatHarness() { }
}
