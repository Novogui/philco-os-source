package com.philco.dynbar;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import java.lang.reflect.Method;

/**
 * Troca de entradas Realtek sem acoplar a Home ao TvManager em compile time.
 *
 * IDs vieram do DEX do SourceMenu de fabrica: TV aberta (AIR)=27, HDMI1=18,
 * HDMI2=17, AV=5. USB nao tem ID de fonte no firmware; a Home apenas orienta
 * o usuario a abrir um app de midia. Falhas caem no seletor OEM, nunca em uma
 * tela preta.
 */
public final class TvInputController {

    private static final String TAG = "PhilcoInput";
    private static final String PLAYING_SOURCE = "PlayingSource";
    private static final String SOURCE_CHANGE_ACTION = "com.realtek.TVSignalAlarm.SourceChange";

    public static final String[] NAMES = {"TV", "HDMI 1", "HDMI 2", "AV", "USB"};
    private static final int[] IDS = {27, 18, 17, 5, -1};

    private TvInputController() { }

    /** Indice de {@link #NAMES} da entrada ativa, ou -1 quando o firmware nao informa. */
    public static int readActiveIndex(Context context) {
        int id = -1;
        try {
            id = Settings.System.getInt(context.getContentResolver(), PLAYING_SOURCE, -1);
        } catch (Throwable ignored) { }
        if (!known(id)) {
            try {
                Object tv = context.getSystemService("tv");
                if (tv != null) {
                    Method current = tv.getClass().getMethod("getCurLiveSource");
                    Object value = current.invoke(tv);
                    if (value instanceof Integer) id = ((Integer) value).intValue();
                }
            } catch (Throwable ignored) { }
        }
        for (int i = 0; i < IDS.length; i++) if (IDS[i] == id) return i;
        return -1;
    }

    public static boolean switchTo(Context context, int index) {
        if (index < 0 || index >= IDS.length) return false;
        int sourceId = IDS[index];
        if (sourceId < 0) {
            Toast.makeText(context, "USB: abra um app de mídia para acessar o pendrive.",
                    Toast.LENGTH_SHORT).show();
            return false;
        }
        Object tv = context.getSystemService("tv");
        if (tv == null) {
            toastFallback(context, index);
            openSourceMenu(context);
            return false;
        }
        try {
            Method setSource = tv.getClass().getMethod("setSource", Integer.TYPE);
            Object result = setSource.invoke(tv, Integer.valueOf(sourceId));
            try {
                Settings.System.putInt(context.getContentResolver(), PLAYING_SOURCE, sourceId);
            } catch (Throwable t) {
                Log.w(TAG, "Nao foi possivel persistir PlayingSource", t);
            }
            try { context.sendBroadcast(new Intent(SOURCE_CHANGE_ACTION)); }
            catch (Throwable t) { Log.w(TAG, "Broadcast de fonte falhou", t); }
            Log.i(TAG, "Realtek source " + sourceId + " (" + NAMES[index] + ") result=" + result);
            openTv(context);
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "Troca de fonte falhou: " + NAMES[index], t);
            toastFallback(context, index);
            openSourceMenu(context);
            return false;
        }
    }

    private static boolean known(int id) {
        for (int value : IDS) if (value == id) return true;
        return false;
    }

    private static void toastFallback(Context context, int index) {
        Toast.makeText(context,
                "Use o seletor da TV para " + NAMES[index] + ".",
                Toast.LENGTH_SHORT).show();
    }

    private static void openTv(Context context) {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.tsb.tv", "com.tsb.tv.Tv_strategy"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Tv_strategy indisponivel", t);
            openSourceMenu(context);
        }
    }

    private static void openSourceMenu(Context context) {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.hikeen.xymenu", "com.hikeen.xymenu.SourceMenu"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "SourceMenu indisponivel", t);
        }
    }
}
