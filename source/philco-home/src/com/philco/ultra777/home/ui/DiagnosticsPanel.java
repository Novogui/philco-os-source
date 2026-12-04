package com.philco.ultra777.home.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Debug;
import android.os.Environment;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * On-demand evidence panel for the television. No periodic work: everything is
 * collected when the dialog opens, and all heavy work (APK hash) runs in a
 * background thread. It never exports SSID, MAC, PIN, cookies or stack traces.
 */
public final class DiagnosticsPanel {

    private static final String TAG = "Diagnostics";
    private static final String PREFS = "philco_diagnostics";
    private static final String KEY_CRASH_COUNT = "crash_count";
    private static final String KEY_CRASH_LAST = "crash_last";
    private static final String FOOTER =
            "Quedas contadas pelo app; não é logcat do sistema.";

    private static boolean counterInstalled;
    private static String cachedHash;

    private DiagnosticsPanel() { }

    /** Chains to the previous handler so a crash is never hidden by the counter. */
    public static synchronized void installCrashCounter(Context context) {
        if (counterInstalled || context == null) return;
        counterInstalled = true;
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(
                new CrashHandler(context.getApplicationContext(), previous));
    }

    public static Dialog show(final Activity activity) {
        if (activity == null || activity.isFinishing()) return null;

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFocusable(false);
        root.setClickable(false);
        GradientDrawable panel = new GradientDrawable();
        panel.setShape(GradientDrawable.RECTANGLE);
        panel.setColor(0xF212171D);
        panel.setStroke(dp(activity, 1), 0xFF3A424B);
        panel.setCornerRadius(dp(activity, 26));
        root.setBackgroundDrawable(panel);
        root.setPadding(dp(activity, 28), dp(activity, 24), dp(activity, 28), dp(activity, 20));

        TextView title = new TextView(activity);
        title.setText("Diagnóstico · PhilcoOS Ultra 777");
        title.setTextSize(24);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(0xFFF5F3EE);
        title.setFocusable(false);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        final TextView body = new TextView(activity);
        body.setTextSize(16);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextColor(0xFFF5F3EE);
        body.setFocusable(false);
        body.setText(collect(activity));
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        bodyParams.topMargin = dp(activity, 14);
        root.addView(body, bodyParams);

        TextView footer = new TextView(activity);
        footer.setText(FOOTER);
        footer.setTextSize(14);
        footer.setTextColor(0xFFB9C1CD);
        footer.setFocusable(false);
        root.addView(footer, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout buttons = new LinearLayout(activity);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.END);
        buttons.setFocusable(false);
        LinearLayout.LayoutParams buttonRow = new LinearLayout.LayoutParams(-1, -2);
        buttonRow.topMargin = dp(activity, 12);
        root.addView(buttons, buttonRow);

        final TextView export = button(activity, "Exportar", 0xFF57D6D0);
        final TextView close = button(activity, "Fechar", 0xFFD9B45E);
        buttons.addView(export, new LinearLayout.LayoutParams(dp(activity, 190), dp(activity, 48)));
        LinearLayout.LayoutParams closeParams =
                new LinearLayout.LayoutParams(dp(activity, 190), dp(activity, 48));
        closeParams.leftMargin = dp(activity, 12);
        buttons.addView(close, closeParams);

        // Container nao e focavel; apenas os dois botoes navegam, com arestas explicitas.
        export.setNextFocusDownId(close.getId());
        export.setNextFocusUpId(export.getId());
        close.setNextFocusUpId(export.getId());
        close.setNextFocusDownId(close.getId());

        export.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { export(activity); }
        });
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });

        dialog.setContentView(root);
        dialog.setCancelable(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dp(activity, 760), dp(activity, 560));
        }
        dialog.show();
        export.requestFocus();

        if (cachedHash == null) {
            new Thread(new Runnable() {
                @Override public void run() {
                    final String hash = computeApkHash(activity);
                    cachedHash = hash;
                    activity.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (dialog.isShowing()) body.setText(collect(activity));
                        }
                    });
                }
            }, "diag-hash").start();
        }
        return dialog;
    }

    private static TextView button(Activity activity, String label, int accent) {
        TextView view = new TextView(activity);
        view.setId(View.generateViewId());
        view.setText(label);
        view.setTextSize(18);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setTextColor(accent);
        view.setGravity(Gravity.CENTER);
        view.setFocusable(true);
        view.setClickable(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setColor(0x14FFFFFF);
        bg.setStroke(dp(activity, 1), accent);
        bg.setCornerRadius(dp(activity, 16));
        view.setBackgroundDrawable(bg);
        return view;
    }

    /** Builds the complete, already-sanitized text shown and exported. */
    private static String collect(Context c) {
        StringBuilder s = new StringBuilder(1400);
        s.append("App: ").append(c.getPackageName()).append('\n');

        String version = "—";
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            version = pi.versionCode + " · " + pi.versionName;
        } catch (Throwable ignored) { }
        s.append("Versão: ").append(version).append('\n');
        s.append("ABI: ").append(android.os.Build.CPU_ABI).append('\n');

        String[] hash = DiagnosticsFormat.wrapHash(cachedHash);
        s.append("APK SHA-256:\n").append(hash[0]).append('\n').append(hash[1]).append('\n');

        s.append("Ligado há: ")
                .append(DiagnosticsFormat.formatUptime(SystemClock.elapsedRealtime())).append('\n');

        int source = -1;
        try { source = Settings.System.getInt(c.getContentResolver(), "PlayingSource", -1); }
        catch (Throwable ignored) { }
        s.append("Fonte: ").append(DiagnosticsFormat.sourceLabel(source)).append('\n');
        s.append("Backlight: — (sem leitura segura)\n");

        android.app.ActivityManager am =
                (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        Debug.MemoryInfo[] infos = am == null ? null
                : am.getProcessMemoryInfo(new int[]{Process.myPid()});
        Debug.MemoryInfo mem = infos != null && infos.length > 0 ? infos[0] : null;
        if (mem != null) {
            s.append("PSS: ").append(DiagnosticsFormat.formatMb(mem.getTotalPss()))
                    .append(" MB (dalvik ")
                    .append(DiagnosticsFormat.formatMb(mem.dalvikPss))
                    .append(" / native ")
                    .append(DiagnosticsFormat.formatMb(mem.nativePss))
                    .append(" / other ")
                    .append(DiagnosticsFormat.formatMb(mem.otherPss)).append(" MB)\n");
        } else {
            s.append("PSS: —\n");
        }

        Runtime runtime = Runtime.getRuntime();
        long usedKb = (runtime.totalMemory() - runtime.freeMemory()) / 1024L;
        long maxKb = runtime.maxMemory() / 1024L;
        s.append("Heap Java: ").append(DiagnosticsFormat.formatMb(usedKb))
                .append(" / ").append(DiagnosticsFormat.formatMb(maxKb)).append(" MB\n");
        s.append("Heap nativo: ")
                .append(DiagnosticsFormat.formatMb(Debug.getNativeHeapAllocatedSize() / 1024L))
                .append(" MB\n");

        if (am != null) {
            android.app.ActivityManager.MemoryInfo info = new android.app.ActivityManager.MemoryInfo();
            am.getMemoryInfo(info);
            s.append("Memória livre: ").append(info.availMem / 1048576L)
                    .append(" MB · lowMemory=").append(info.lowMemory).append('\n');
        }

        s.append("Temperatura: ").append(readTemperature()).append('\n');

        WifiManager wifi = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        WifiInfo connection = wifi == null ? null : wifi.getConnectionInfo();
        if (connection != null) {
            int rssi = connection.getRssi();
            int bars = WifiManager.calculateSignalLevel(rssi, 4);
            s.append("Wi-Fi: ").append(bars).append("/4 · ").append(rssi).append(" dBm\n");
            s.append("IP da LAN: ")
                    .append(DiagnosticsFormat.formatIp(connection.getIpAddress())).append('\n');
        } else {
            s.append("Wi-Fi: —\nIP da LAN: —\n");
        }

        SharedPreferences prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int crashes = prefs.getInt(KEY_CRASH_COUNT, 0);
        long last = prefs.getLong(KEY_CRASH_LAST, 0L);
        String when = last > 0L
                ? new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(last)) : "—";
        s.append("Quedas registradas: ").append(crashes).append(" · última: ").append(when);
        return s.toString();
    }

    private static String readTemperature() {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/sys/class/thermal/thermal_zone0/temp"));
            String line = reader.readLine();
            if (!TextUtils.isEmpty(line)) {
                long milli = Long.parseLong(line.trim());
                if (milli > 1000L && milli < 150000L) return (milli / 1000L) + " °C";
            }
        } catch (Throwable ignored) {
            // Este kernel RTD298X nao expoe thermal_zone0; "—" e resultado valido.
        } finally {
            if (reader != null) {
                try { reader.close(); } catch (Throwable ignored) { }
            }
        }
        return "—";
    }

    private static String computeApkHash(Context c) {
        try {
            ApplicationInfo app = c.getPackageManager()
                    .getApplicationInfo(c.getPackageName(), 0);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            FileInputStream in = new FileInputStream(app.sourceDir);
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) digest.update(buffer, 0, read);
            in.close();
            byte[] bytes = digest.digest();
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) hex.append(String.format(Locale.US, "%02x", b & 0xFF));
            return hex.toString();
        } catch (Throwable t) {
            Log.w(TAG, "hash indisponível: " + t.getMessage());
            return null;
        }
    }

    private static void export(Context c) {
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "PhilcoOS/diagnostics");
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("mkdirs falhou");
            File out = new File(dir, DiagnosticsFormat.safeFileName(System.currentTimeMillis()));
            FileOutputStream stream = new FileOutputStream(out);
            try {
                stream.write(collect(c).getBytes("UTF-8"));
            } finally {
                stream.close();
            }
            Toast.makeText(c, "Salvo: " + out.getName(), Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(c, "Falha ao exportar: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static int dp(Context c, float value) {
        return (int) (value * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static final class CrashHandler implements Thread.UncaughtExceptionHandler {
        private final Context app;
        private final Thread.UncaughtExceptionHandler previous;

        CrashHandler(Context app, Thread.UncaughtExceptionHandler previous) {
            this.app = app;
            this.previous = previous;
        }

        @Override public void uncaughtException(Thread thread, Throwable error) {
            try {
                SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                int count = prefs.getInt(KEY_CRASH_COUNT, 0) + 1;
                prefs.edit()
                        .putInt(KEY_CRASH_COUNT, count)
                        .putLong(KEY_CRASH_LAST, System.currentTimeMillis())
                        .commit();
            } catch (Throwable ignored) { }

            // Encadear e obrigatorio: sem isso o app pareceria "sem crashes".
            if (previous != null) previous.uncaughtException(thread, error);
            else System.exit(1);
        }
    }
}
