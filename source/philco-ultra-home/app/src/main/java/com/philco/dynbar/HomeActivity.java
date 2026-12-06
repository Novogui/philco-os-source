package com.philco.dynbar;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.philco.dynbar.ui.Actions;
import com.philco.dynbar.ui.AppCatalog;
import com.philco.dynbar.ui.AppEntry;
import com.philco.dynbar.ui.HomeItem;
import com.philco.dynbar.ui.HomeSurface;
import com.philco.dynbar.ui.Overlays;
import com.philco.dynbar.media.MusicActivity;
import com.philco.dynbar.media.MusicPlaybackService;
import com.philco.dynbar.remote.RemoteCommandService;

import java.util.ArrayList;

/**
 * PhilcoOS ULTRA 777 — Home nativa para Android 4.4.2 (API 19).
 *
 * Reestruturada: a Activity so orquestra (ciclo de vida, teclas globais, audio,
 * brilho, Dynamic Bar). A UI vive em {@code com.philco.dynbar.ui}:
 *
 *  - {@link HomeSurface}: Canvas 1280x720 com modelo de linhas/itens e foco
 *    (linha, coluna) — abas, destaque e prateleiras no idioma Apple TV/Google TV;
 *  - {@link Overlays}: grade de apps, painel rapido, wallpapers, energia, busca;
 *  - {@link AppCatalog}: catalogo de apps + fixados;
 *  - {@link com.philco.dynbar.ui.Theme}: tokens visuais.
 *
 * Regras mantidas: API 19 estrita, Java 7, sem Compose/WebView, onDraw sem
 * alocacao por frame (Paints, Typefaces e RectF sao campos).
 */
public final class HomeActivity extends Activity
        implements DynamicBarView.OnBarChangeListener, HomeSurface.Host, Overlays.Host {

    private static final String TAG = "PhilcoHome";
    private static final String PREF = "philco_ultra_home";

    private HomeSurface home;
    private DynamicBarView bar;
    private Overlays overlays;
    private final AppCatalog catalog = new AppCatalog();
    private AudioManager audio;
    private SharedPreferences prefs;

    private float brightness = 0.8f;
    private int wallpaper;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512 | 4096); // immersive sticky (API 19)

        prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        brightness = clampBrightness(prefs.getFloat("brightness", 0.8f));
        wallpaper = prefs.getInt("wallpaper", 0);
        applyBrightness(false);
        catalog.load(this, prefs);
        try { startService(new Intent(this, MusicPlaybackService.class)); } catch (Throwable ignored) { }
        try { startService(new Intent(this, RemoteCommandService.class)); } catch (Throwable ignored) { }

        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(6, 7, 11));

        overlays = new Overlays(this);
        home = new HomeSurface(this, this);
        home.setId(View.generateViewId());
        home.setOverlays(overlays);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));

        bar = new DynamicBarView(this);
        bar.setId(View.generateViewId());
        bar.setNextFocusDownId(home.getId());
        home.setNextFocusUpId(bar.getId());
        bar.setFocusable(true);
        bar.setFocusableInTouchMode(true);
        bar.setOnBarChangeListener(this);
        bar.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                        && event.getRepeatCount() == 0) {
                    home.requestFocus();
                    return true;
                }
                return false;
            }
        });
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        barParams.topMargin = dp(4);
        root.addView(bar, barParams);

        setContentView(root);
        syncBarInfo();
        home.requestFocus();
        Log.i(TAG, "Home pronta: apps=" + catalog.apps.size() + " fixados=" + catalog.pinned.size());
    }

    @Override protected void onResume() {
        super.onResume();
        syncBarInfo();
        if (bar != null) bar.setActive(true);
    }

    @Override protected void onPause() {
        if (bar != null) bar.setActive(false);
        super.onPause();
    }

    // ------------------------------------------------------------ HomeSurface

    @Override public boolean onAction(HomeItem item) {
        if (item == null) return true;
        switch (item.action) {
            case Actions.NAV_HOME:
                home.resetFocus();
                return true;
            case Actions.NAV_APPS:
                openOverlay(Actions.OPEN_APPS);
                return true;
            case Actions.NAV_TV:
                openOverlay(Actions.OPEN_QUICK);
                return true;
            case Actions.NAV_SETTINGS:
                openSettings();
                return true;
            case Actions.INPUT_SWITCH:
                toast(item.label + ": a comuta\u00e7\u00e3o real depende do TvManager da ROM.");
                return true;
            case Actions.APP_OPEN:
                if (item.payload >= 0 && item.payload < catalog.pinned.size()) {
                    launch(catalog.pinned.get(item.payload));
                }
                return true;
            case Actions.OPEN_APPS:
            case Actions.OPEN_QUICK:
            case Actions.OPEN_WALL:
            case Actions.OPEN_POWER:
            case Actions.OPEN_SEARCH:
                openOverlay(item.action);
                return true;
            case Actions.OPEN_MUSIC:
                launchMusic();
                return true;
            default:
                return true;
        }
    }

    @Override public void focusBar() { bar.requestFocus(); }

    @Override public int wallpaper() { return wallpaper; }

    private void launchMusic() {
        try {
            Intent intent = new Intent(this, MusicActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Falha ao abrir M\u00fasica", t);
            toast("M\u00fasica indispon\u00edvel");
        }
    }

    @Override public void openOverlay(int which) {
        int mapped;
        if (which == Actions.OPEN_APPS) mapped = Overlays.APPS;
        else if (which == Actions.OPEN_QUICK) mapped = Overlays.QUICK;
        else if (which == Actions.OPEN_WALL) mapped = Overlays.WALL;
        else if (which == Actions.OPEN_SEARCH) mapped = Overlays.SEARCH;
        else mapped = Overlays.POWER;
        overlays.open(mapped);
        home.requestFocus();
        bar.setVisibility(View.GONE);
        home.invalidate();
    }

    @Override public void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override public ArrayList<AppEntry> apps() { return catalog.apps; }

    @Override public ArrayList<AppEntry> pinned() { return catalog.pinned; }

    // --------------------------------------------------------------- Overlays

    @Override public void launch(AppEntry entry) {
        if (entry == null) return;
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(entry.component());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            overlays.close();
            bar.setVisibility(View.VISIBLE);
            home.invalidate();
        } catch (Throwable t) {
            Log.w(TAG, "Falha ao abrir " + entry.label, t);
            toast("N\u00e3o foi poss\u00edvel abrir " + entry.label);
        }
    }

    @Override public boolean togglePin(AppEntry entry) {
        if (entry == null) return false;
        boolean changed = catalog.togglePin(entry);
        if (changed) {
            catalog.savePins(prefs);
            home.rebuildApps();
            toast(catalog.isPinned(entry) ? "App fixado na Home" : "App removido dos fixados");
        }
        return changed;
    }

    @Override public boolean isPinned(AppEntry entry) { return catalog.isPinned(entry); }

    @Override public int volumePercent() {
        if (audio == null) return 0;
        int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        return max == 0 ? 0 : Math.round(v * 100f / max);
    }

    @Override public void nudgeVolume(int steps) {
        if (audio == null) return;
        int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int next = Math.max(0, Math.min(max, v + steps));
        setSystemVolume(max == 0 ? 0 : Math.round(next * 100f / max));
        bar.setVolume(volumePercent());
    }

    @Override public boolean isMuted() {
        return audio != null && audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
    }

    @Override public void toggleMute() {
        if (audio == null) return;
        boolean muted = bar.getModel().muted;
        audio.setStreamMute(AudioManager.STREAM_MUSIC, !muted);
        bar.setPrimary(!muted ? DynamicBarModel.MODE_MUTE : DynamicBarModel.MODE_VOLUME);
    }

    @Override public float brightness() { return brightness; }

    @Override public void nudgeBrightness(float delta) {
        brightness = clampBrightness(brightness + delta);
        applyBrightness(true);
    }

    @Override public void previewWallpaper(int index) {
        if (wallpaper == index) return;
        wallpaper = index;
        home.invalidate();
    }

    @Override public void commitWallpaper(int index) {
        wallpaper = index;
        prefs.edit().putInt("wallpaper", index).apply();
        home.invalidate();
    }

    @Override public void openSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Throwable t) {
            toast("Configura\u00e7\u00f5es indispon\u00edveis");
        }
    }

    @Override public void closeOverlay() {
        overlays.close();
        bar.setVisibility(View.VISIBLE);
        home.invalidate();
    }

    // ------------------------------------------------------- audio / brightness

    private void setSystemVolume(int percent) {
        if (audio == null) return;
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max * percent / 100f), 0);
    }

    private static float clampBrightness(float value) {
        return value < 0.05f ? 0.05f : (value > 1f ? 1f : value);
    }

    /** Brilho real da janela; nao exige permissao de sistema. */
    private void applyBrightness(boolean persist) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = brightness;
        getWindow().setAttributes(lp);
        if (persist) prefs.edit().putFloat("brightness", brightness).apply();
    }

    /** Preenche a Dynamic Bar com dados reais da TV sem gerar bitmaps pesados de blur. */
    private void syncBarInfo() {
        if (bar == null) return;
        bar.getModel().vol = volumePercent();
        bar.getModel().muted = isMuted();
        bar.getModel().setSources(new String[]{"TV", "HDMI 1", "HDMI 2", "AV", "USB"});
        bar.info.output = "Alto-falantes da TV";
        bar.info.alarm = "Nenhum alarme";
        bar.info.timezone = "Bras\u00edlia \u00b7 GMT-3";
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
            if (wi != null && wi.getNetworkId() != -1) {
                String ssid = wi.getSSID();
                if (ssid != null && ssid.startsWith("\"") && ssid.endsWith("\"") && ssid.length() >= 2) {
                    ssid = ssid.substring(1, ssid.length() - 1);
                }
                bar.info.ssid = (ssid == null || ssid.length() == 0) ? "Wi-Fi conectado" : ssid;
                int rssi = wi.getRssi();
                bar.info.wifiBars = WifiManager.calculateSignalLevel(rssi, 5);
                bar.info.signal = rssi + " dBm";
                bar.info.speed = wi.getLinkSpeed() + " Mb/s";
                int ip = wi.getIpAddress();
                bar.info.ip = (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
                bar.info.band = "2.4 GHz";
            } else {
                bar.info.ssid = "Desconectado";
                bar.info.wifiBars = 0;
                bar.info.signal = "Sem sinal";
                bar.info.speed = "0 Mb/s";
                bar.info.ip = "—";
                bar.info.band = "—";
            }
        } catch (Throwable ignored) { }
        bar.applyInfo();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    // ---------------------------------------------------------------- teclado

    @Override public void onBarChanged(int action, DynamicBarModel model) {
        if (action == DynamicBarModel.A_VOL) {
            setSystemVolume(model.vol);
            if (audio != null) audio.setStreamMute(AudioManager.STREAM_MUSIC, false);
        } else if (action == DynamicBarModel.A_MODE) {
            if (audio != null) audio.setStreamMute(AudioManager.STREAM_MUSIC, model.muted);
        } else if (action == DynamicBarModel.A_SRC) {
            toast("Fonte selecionada: " + model.sources[model.src] + ". A troca f\u00edsica depende do TvManager da ROM.");
        }
        // A HomeSurface nao le o modelo da barra; nada a redesenhar aqui (perf ①).
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            int key = event.getKeyCode();
            if (key == KeyEvent.KEYCODE_VOLUME_UP) { nudgeVolume(+1); return true; }
            if (key == KeyEvent.KEYCODE_VOLUME_DOWN) { nudgeVolume(-1); return true; }
            // Atalhos de letra/menu so valem na Home: com um overlay aberto a
            // tecla pertence ao overlay (a busca precisa poder digitar "a", "s"...).
            if (!overlays.isOpen()) {
                if (key == KeyEvent.KEYCODE_M) {
                    bar.setPrimary(bar.getModel().muted ? DynamicBarModel.MODE_VOLUME : DynamicBarModel.MODE_MUTE);
                    return true;
                }
                if (key == KeyEvent.KEYCODE_P) { openOverlay(Actions.OPEN_QUICK); return true; }
                if (key == KeyEvent.KEYCODE_A) { openOverlay(Actions.OPEN_APPS); return true; }
                if (key == KeyEvent.KEYCODE_W) { openOverlay(Actions.OPEN_WALL); return true; }
                if (key == KeyEvent.KEYCODE_S) { openOverlay(Actions.OPEN_SEARCH); return true; }
                if (key == KeyEvent.KEYCODE_POWER) { openOverlay(Actions.OPEN_POWER); return true; }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override public void onBackPressed() {
        // Home é CATEGORY_HOME: nunca finalizar (tela preta/reinício). Fecha overlay e fica.
        if (overlays != null && overlays.isOpen()) {
            overlays.close();
            bar.setVisibility(View.VISIBLE);
            home.invalidate();
        }
    }
}
