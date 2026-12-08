package com.philco.dynbar.remote;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

import java.io.FileDescriptor;
import java.io.PrintWriter;

/**
 * Servidor de comando remoto da Etapa 7B (extensao da transferencia Wi-Fi do plano master).
 * Servico iniciado sob demanda: mantem o servidor HTTP vivo enquanto a TV estiver em uso,
 * sem exigir que a Home esteja em primeiro plano.
 */
public final class RemoteCommandService extends Service {
    private static final String TAG = "PhilcoRemoteService";

    public static final String ACTION_STATE = "com.philco.dynbar.remote.STATE";
    public static final String EXTRA_ACTIVE = "active";
    public static final String EXTRA_PIN = "pin";
    public static final String EXTRA_IP = "ip";
    public static final String EXTRA_PORT = "port";
    public static final String EXTRA_UPLOADING = "uploading";
    public static final String EXTRA_SPEAKERS = "speakers";

    /** [REMOTE-NAV-01] D-pad do navegador: o servidor emite, a Home injeta o
     *  KeyEvent na própria janela (su é NEGADO ao app — uid 10054, medido 06/12). */
    public static final String ACTION_NAV = "com.philco.dynbar.remote.NAV";
    public static final String EXTRA_NAV_KEY = "keycode";

    private static volatile RemoteCommandService instance;

    private RemoteCommandServer server;

    @Override public void onCreate() {
        super.onCreate();
        com.philco.dynbar.ui.DiagnosticsPanel.installCrashCounter(this);
        instance = this;
        server = new RemoteCommandServer(getApplicationContext());
        try {
            server.start();
            Log.i(TAG, "Remote command service started");
        } catch (Exception error) {
            Log.e(TAG, "Could not start remote command server", error);
            server = null;
            stopSelf();
        }
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        // START_STICKY: com o IR da TV morto, o servidor HTTP e o canal de controle
        // primario — se o sistema matar o servico, ele volta sozinho (o onCreate
        // reinicia o servidor independente do intent null do restart).
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    /** Diagnostico local via dumpsys (somente shell/root): estado do servidor e PIN da sessao. */
    @Override protected void dump(FileDescriptor fd, PrintWriter writer, String[] args) {
        writer.println("remote_command_active=" + isActive());
        writer.println("remote_command_address=" + getAddress());
        writer.println("remote_command_pin=" + getPin());
        writer.println("remote_command_uploading=" + isUploading());
    }

    @Override public void onDestroy() {
        if (server != null) {
            server.stop();
            server = null;
        }
        instance = null;
        Log.i(TAG, "Remote command service stopped");
        super.onDestroy();
    }

    public static boolean isActive() {
        RemoteCommandService service = instance;
        return service != null && service.server != null && service.server.isRunning();
    }

    public static String getPin() {
        RemoteCommandService service = instance;
        return service == null || service.server == null ? null : service.server.getPin();
    }

    public static String getAddress() {
        RemoteCommandService service = instance;
        return service == null || service.server == null ? null : service.server.getAddress();
    }

    public static boolean isUploading() {
        RemoteCommandService service = instance;
        return service != null && service.server != null && service.server.isUploading();
    }

    public static int getSpeakerCount() {
        RemoteCommandService service = instance;
        return service == null || service.server == null ? 0 : service.server.getSpeakerCount();
    }

    static void publishState() {
        RemoteCommandService service = instance;
        if (service == null) return;
        Intent state = new Intent(ACTION_STATE).setPackage(service.getPackageName());
        state.putExtra(EXTRA_ACTIVE, service.server != null && service.server.isRunning());
        state.putExtra(EXTRA_PIN, service.server == null ? null : service.server.getPin());
        state.putExtra(EXTRA_IP, service.server == null ? null : service.server.getAddress());
        state.putExtra(EXTRA_PORT, RemoteCommandServer.getPort());
        state.putExtra(EXTRA_UPLOADING, service.server != null && service.server.isUploading());
        state.putExtra(EXTRA_SPEAKERS, service.server == null ? 0 : service.server.getSpeakerCount());
        service.sendBroadcast(state);
    }

    public static void start(Context context) {
        context.startService(new Intent(context, RemoteCommandService.class));
    }

    public static void stop(Context context) {
        context.stopService(new Intent(context, RemoteCommandService.class));
    }
}
