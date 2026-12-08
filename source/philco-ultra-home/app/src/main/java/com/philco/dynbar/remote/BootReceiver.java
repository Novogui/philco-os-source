package com.philco.dynbar.remote;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

/**
 * [REMOTE-BOOT-01] Religa a Central Remota após o boot quando ela estava ligada
 * antes de desligar. Com o controle IR da TV indisponível, o servidor HTTP
 * (porta 8766) é o canal primário de controle — precisa voltar sozinho a cada
 * inicialização. A preferência {@code remote_enabled} é gravada no toggle do
 * TV Hub (HomeActivity.toggleRemote).
 */
public final class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "PhilcoRemoteService";
    private static final String PREF = "philco_ultra_home";
    public static final String KEY_ENABLED = "remote_enabled";

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)) return;
        SharedPreferences prefs = context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_ENABLED, false)) return;
        Log.i(TAG, "Boot: religando Central Remota (remote_enabled)");
        try {
            context.startService(new Intent(context, RemoteCommandService.class));
        } catch (Throwable error) {
            Log.w(TAG, "Boot: falha ao religar Central Remota", error);
        }
    }
}
