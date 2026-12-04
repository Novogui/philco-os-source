package com.philco.ultra777.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.lang.reflect.Method;

/** Restores the last verified Realtek input after Android finishes booting. */
public final class InputRestoreReceiver extends BroadcastReceiver {
    private static final String TAG = "PhilcoUltra777";
    private static final String PREFS = "philco_home";
    private static final String PREF_LAST_INPUT = "last_confirmed_input_source";
    private static final String PREF_RESTORE_LAST_INPUT = "restore_last_input_on_boot";
    private static final String PREF_LAST_AUDIBLE_VOLUME = "music_last_audible_volume";

    @Override public void onReceive(final Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        final SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        restoreBacklightAfterUnexpectedPowerLoss(context, prefs);
        // [audio-reboot] Apos o reboot o volume de midia (STREAM_MUSIC) no dispositivo de
        // saida ativo sobe a 0 nesta firmware, deixando a TV "sem audio" mesmo com a musica
        // tocando. Restaura o ultimo volume audivel conhecido para o som voltar.
        restoreMediaVolumeAfterBoot(context, prefs);
        if (!prefs.getBoolean(PREF_RESTORE_LAST_INPUT, true)) {
            Log.i(TAG, "Boot input restore disabled by user");
            return;
        }
        int target = prefs.getInt(PREF_LAST_INPUT, -1);
        if (!isKnownSource(target)) {
            target = Settings.System.getInt(context.getContentResolver(), "PlayingSource", -1);
        }
        if (!isKnownSource(target)) {
            Log.i(TAG, "Boot input restore skipped: no valid saved Realtek input");
            return;
        }

        final int sourceId = target;
        final PendingResult pending = goAsync();
        final Handler handler = new Handler(Looper.getMainLooper());
        final int[] attempts = new int[]{0};
        final boolean[] finished = new boolean[]{false};
        final Runnable finish = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                finished[0] = true;
                pending.finish();
            }
        };
        final Runnable restore = new Runnable() {
            @Override public void run() {
                if (finished[0]) return;
                try {
                    Object tvManager = context.getSystemService("tv");
                    if (tvManager == null) throw new IllegalStateException("Realtek TV service unavailable");
                    Method getCurrent = tvManager.getClass().getMethod("getCurLiveSource");
                    int current = ((Integer)getCurrent.invoke(tvManager)).intValue();
                    if (current == sourceId) {
                        Settings.System.putInt(context.getContentResolver(), "PlayingSource", sourceId);
                        Log.i(TAG, "Boot input restore verified: source=" + sourceId);
                        finish.run();
                        return;
                    }
                    if (attempts[0] >= 6) {
                        Log.w(TAG, "Boot input restore not verified: target=" + sourceId + ", current=" + current);
                        finish.run();
                        return;
                    }
                    Method setSource = tvManager.getClass().getMethod("setSource", Integer.TYPE);
                    Object result = setSource.invoke(tvManager, Integer.valueOf(sourceId));
                    boolean persisted = Settings.System.putInt(context.getContentResolver(), "PlayingSource", sourceId);
                    Log.i(TAG, "Boot input restore attempt " + (attempts[0] + 1) + ": target=" + sourceId
                            + ", current=" + current + ", apiResult=" + result + ", persisted=" + persisted);
                    attempts[0]++;
                    handler.postDelayed(this, 800L);
                } catch (Throwable t) {
                    Log.w(TAG, "Boot input restore attempt failed", t);
                    if (attempts[0]++ < 5) handler.postDelayed(this, 800L);
                    else finish.run();
                }
            }
        };
        Log.i(TAG, "Scheduling boot input restore for source=" + sourceId);
        handler.postDelayed(restore, 2500L);
        handler.postDelayed(finish, 9000L);
    }

    /**
     * Se a TV foi desligada enquanto o screensaver tinha reduzido o backlight,
     * o valor original fica persistido em philco_home. Restaurá-lo no boot
     * evita que a TV acorde com a tela apagada/escura e pareça morta — o
     * sintoma relatado de "só volta tirando da tomada".
     */
    private static void restoreBacklightAfterUnexpectedPowerLoss(Context context, SharedPreferences prefs) {
        int original = prefs.getInt("idle_saver_original_backlight", -1);
        if (original < 0 || original > 100) return;
        try {
            Object tvManager = context.getSystemService("tv");
            if (tvManager == null) throw new IllegalStateException("Realtek TV service unavailable");
            tvManager.getClass().getMethod("setBacklight", Integer.TYPE)
                    .invoke(tvManager, Integer.valueOf(original));
            prefs.edit().remove("idle_saver_original_backlight").commit();
            Log.i(TAG, "Boot backlight recovery: restored " + original);
        } catch (Throwable t) {
            Log.w(TAG, "Boot backlight recovery failed", t);
        }
    }

    /**
     * [audio-reboot] Restaura o volume de midia quando o boot o deixa em 0. Usa a mesma ponte
     * OEM (setStreamVolumeForL4300) que o app ja usa, com fallback para setStreamVolume. Reintenta
     * algumas vezes porque o HAL de audio pode nao estar pronto no primeiro instante do boot.
     */
    private static void restoreMediaVolumeAfterBoot(final Context context, final SharedPreferences prefs) {
        // [cfg] Opcao do dono (padrao ligado): sem ela, o boot nao mexe no volume.
        if (!prefs.getBoolean("restore_volume_on_boot", true)) return;
        final Handler handler = new Handler(Looper.getMainLooper());
        final int[] attempts = new int[]{0};
        final Runnable restore = new Runnable() {
            @Override public void run() {
                try {
                    AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
                    if (audio == null) throw new IllegalStateException("AudioManager unavailable");
                    int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    if (max <= 0) throw new IllegalStateException("Invalid STREAM_MUSIC max volume");
                    int current = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                    if (current > 0) {
                        Log.i(TAG, "Boot media volume already audible: " + current + "/" + max);
                        return;
                    }
                    int target = prefs.getInt(PREF_LAST_AUDIBLE_VOLUME, -1);
                    if (target <= 0) {
                        // Sem valor audivel persistido, restaurar seria adivinhar
                        // (ex.: max/2): o volume do usuario nao e tocado.
                        Log.i(TAG, "Boot media volume restore: sem valor audivel persistido, volume mantido");
                        return;
                    }
                    if (target > max) target = max;
                    try {
                        Method setFor = audio.getClass().getMethod("setStreamVolumeForL4300",
                                Integer.TYPE, Integer.TYPE, Integer.TYPE, Boolean.TYPE);
                        setFor.invoke(audio, Integer.valueOf(AudioManager.STREAM_MUSIC),
                                Integer.valueOf(target), Integer.valueOf(1), Boolean.TRUE);
                    } catch (NoSuchMethodException unavailable) {
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, 1);
                    }
                    int readBack = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                    Log.i(TAG, "Boot media volume restore: target=" + target + ", readBack=" + readBack);
                    if (readBack > 0) return;
                } catch (Throwable t) {
                    Log.w(TAG, "Boot media volume restore attempt failed", t);
                }
                if (attempts[0]++ < 5) handler.postDelayed(this, 1000L);
            }
        };
        handler.postDelayed(restore, 3000L);
    }

    private static boolean isKnownSource(int source) {
        return source == 1 || source == 5 || source == 17 || source == 18 || source == 27;
    }
}
