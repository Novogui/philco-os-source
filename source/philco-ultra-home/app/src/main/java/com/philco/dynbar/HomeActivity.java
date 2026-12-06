package com.philco.dynbar;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.philco.dynbar.ui.Actions;
import com.philco.dynbar.ui.AppCatalog;
import com.philco.dynbar.ui.AppEntry;
import com.philco.dynbar.ui.DiagnosticsPanel;
import com.philco.dynbar.ui.HomeItem;
import com.philco.dynbar.ui.IdleView;
import com.philco.dynbar.ui.HomeSurface;
import com.philco.dynbar.ui.Overlays;
import com.philco.dynbar.media.MusicActivity;
import com.philco.dynbar.media.MusicPlaybackService;
import com.philco.dynbar.media.PlaybackState;
import com.philco.dynbar.media.PlayerController;
import com.philco.dynbar.media.PlayerStateRepository;
import com.philco.dynbar.remote.RemoteCommandService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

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
    private IdleView idleView;
    private Overlays overlays;
    private final AppCatalog catalog = new AppCatalog();
    private AudioManager audio;
    private SharedPreferences prefs;

    private PlayerController playerController;
    private ServiceConnection musicConnection;
    private boolean streamMuted = false;   // fonte da verdade p/ mute (setStreamMute nao e legivel na API 19)
    private final Handler musicHandler = new Handler();
    private PlayerStateRepository.Observer musicObserver;
    private boolean syncingPlayback;
    private int lastMusicTrack;

    private float brightness = 0.8f;
    private int wallpaper;
    private int volumeStep = 1;
    private boolean reduceMotion;
    private boolean performanceMode;
    private boolean paused = true;
    private boolean receiversRegistered;
    private int idleMinutes = 5;
    private boolean idleVisible;
    private final SimpleDateFormat idleClockFormat =
            new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
    private final SimpleDateFormat idleDateFormat =
            new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR"));

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512 | 4096); // immersive sticky (API 19)

        prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        brightness = clampBrightness(prefs.getFloat("brightness", 0.8f));
        wallpaper = prefs.getInt("wallpaper", 0);
        volumeStep = Math.max(1, Math.min(3, prefs.getInt("volume_step", 1)));
        reduceMotion = prefs.getBoolean("reduce_motion", false);
        performanceMode = prefs.getBoolean("performance_mode", false);
        idleMinutes = Math.max(0, prefs.getInt("idle_minutes", 5));
        applyBrightness(false);
        catalog.load(this, prefs);
        try { startService(new Intent(this, MusicPlaybackService.class)); } catch (Throwable ignored) { }
        // Central Remota e opt-in: nao abre HTTP 8766 no boot sem o dono pedir.

        // Mini-player da Dynamic Bar: bind ao servico real e sincroniza com PlayerStateRepository.
        playerController = new PlayerController(this);
        musicConnection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                if (playerController != null) playerController.attach(binder);
                updatePlaybackState(PlayerStateRepository.get().getState());
                restartProgressLoop();
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                musicHandler.removeCallbacks(playbackProgressTick);
            }
        };
        try { playerController.bind(musicConnection); } catch (Throwable ignored) { }
        musicObserver = new PlayerStateRepository.Observer() {
            @Override public void onStateChanged(PlaybackState state) {
                musicHandler.post(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || isDestroyed() || paused) return;
                        updatePlaybackState(state);
                        if (state != null && state.status == PlaybackState.Status.PLAYING) {
                            restartProgressLoop();
                        }
                    }
                });
            }
        };
        PlayerStateRepository.get().addObserver(musicObserver);

        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(6, 7, 11));

        overlays = new Overlays(this);
        home = new HomeSurface(this, this);
        home.setId(View.generateViewId());
        home.setOverlays(overlays);
        home.setReduceMotion(reduceMotion);
        root.addView(home, new FrameLayout.LayoutParams(-1, -1));

        bar = new DynamicBarView(this);
        bar.setId(View.generateViewId());
        bar.setNextFocusDownId(home.getId());
        home.setNextFocusUpId(bar.getId());
        bar.setFocusable(true);
        bar.setFocusableInTouchMode(true);
        bar.setReduceMotion(reduceMotion);
        bar.setPerformanceMode(performanceMode);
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

        idleView = new IdleView(this);
        idleView.setVisibility(View.GONE);
        root.addView(idleView, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        syncBarInfo();
        updateIdleContent();
        home.requestFocus();
        resetIdleTimer();
        Log.i(TAG, "Home pronta: apps=" + catalog.apps.size() + " fixados=" + catalog.pinned.size());
    }

    @Override protected void onResume() {
        super.onResume();
        paused = false;
        registerSystemReceivers();
        syncBarInfo();
        if (bar != null) bar.setActive(true);
        restartProgressLoop();
        musicHandler.removeCallbacks(infoRefresh);
        musicHandler.postDelayed(infoRefresh, 1500L);
        resetIdleTimer();
    }

    @Override protected void onPause() {
        paused = true;
        unregisterSystemReceivers();
        if (bar != null) bar.setActive(false);
        if (idleVisible) hideIdle();
        stopLoops();
        super.onPause();
    }

    @Override protected void onDestroy() {
        paused = true;
        unregisterSystemReceivers();
        stopLoops();
        if (musicObserver != null) PlayerStateRepository.get().removeObserver(musicObserver);
        if (playerController != null && musicConnection != null) {
            try { playerController.unbind(musicConnection); } catch (Throwable ignored) { }
        }
        super.onDestroy();
    }

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (paused || isFinishing() || isDestroyed() || intent == null) return;
            String action = intent.getAction();
            if (Intent.ACTION_TIME_TICK.equals(action)
                    || Intent.ACTION_TIME_CHANGED.equals(action)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
                if (bar != null) bar.refreshClock();
                if (home != null) home.refreshDate();
                updateIdleContent();
            } else if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                syncBarInfo();
                updateIdleContent();
            }
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context ctx, Intent intent) {
            if (paused || isFinishing() || isDestroyed()) return;
            // load() faz queryIntentActivities + loadIcon: aceita-se na main thread
            // (evento raro; evita race com a UI — ver DYNBAR-QA-06).
            catalog.load(HomeActivity.this, prefs);
            if (home != null) home.rebuildApps();
        }
    };

    private void registerSystemReceivers() {
        if (receiversRegistered) return;
        try {
            IntentFilter sysFilter = new IntentFilter();
            sysFilter.addAction(Intent.ACTION_TIME_TICK);
            sysFilter.addAction(Intent.ACTION_TIME_CHANGED);
            sysFilter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            sysFilter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            registerReceiver(systemReceiver, sysFilter);

            IntentFilter pkgFilter = new IntentFilter();
            pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED);
            pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pkgFilter.addDataScheme("package");
            registerReceiver(packageReceiver, pkgFilter);
            receiversRegistered = true;
        } catch (Throwable t) {
            try { unregisterReceiver(systemReceiver); } catch (Throwable ignored) { }
        }
    }

    private void unregisterSystemReceivers() {
        if (!receiversRegistered) return;
        receiversRegistered = false;
        try { unregisterReceiver(systemReceiver); } catch (IllegalArgumentException ignored) { }
        try { unregisterReceiver(packageReceiver); } catch (IllegalArgumentException ignored) { }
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
                openOverlay(Actions.OPEN_TV);
                return true;
            case Actions.NAV_SETTINGS:
                openSettings();
                return true;
            case Actions.INPUT_SWITCH:
                if (TvInputController.switchTo(this, item.payload)) {
                    home.setActiveInput(item.payload);
                    syncBarInfo();
                }
                return true;
            case Actions.APP_OPEN:
                if (item.payload >= 0 && item.payload < catalog.pinned.size()) {
                    launch(catalog.pinned.get(item.payload));
                }
                return true;
            case Actions.OPEN_APPS:
            case Actions.OPEN_QUICK:
            case Actions.OPEN_TV:
            case Actions.OPEN_WALL:
            case Actions.OPEN_POWER:
            case Actions.OPEN_SEARCH:
                openOverlay(item.action);
                return true;
            case Actions.OPEN_MUSIC:
                launchMusic();
                return true;
            case Actions.MEDIA_TOGGLE:
                if (playerController != null) {
                    if (playerController.getState().status == PlaybackState.Status.PLAYING) {
                        playerController.pause();
                    } else {
                        playerController.resume();
                    }
                }
                return true;
            case Actions.MEDIA_NEXT:
                if (playerController != null) playerController.skipNext();
                return true;
            case Actions.MEDIA_PREV:
                if (playerController != null) playerController.skipPrevious();
                return true;
            case Actions.TOGGLE_REMOTE:
                toggleRemote();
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

    private void updatePlaybackState(PlaybackState state) {
        if (bar == null || state == null) return;
        DynamicBarModel.Track[] tracks = null;
        int trackIndex = 0;
        java.util.List<com.philco.dynbar.media.Track> queue =
                playerController == null ? null : playerController.queueSnapshot();
        final int durSec = state.durationMs > 0 ? Math.max(1, state.durationMs / 1000) : 1;
        if (queue != null && !queue.isEmpty()) {
            int idx = playerController.currentQueueIndex();
            if (idx < 0 || idx >= queue.size()) idx = 0;
            trackIndex = idx;
            tracks = new DynamicBarModel.Track[queue.size()];
            for (int i = 0; i < queue.size(); i++) {
                com.philco.dynbar.media.Track item = queue.get(i);
                int dur = (i == idx) ? durSec : 1;
                tracks[i] = new DynamicBarModel.Track(item.title, item.artist, dur);
            }
        } else if (state.track != null) {
            tracks = new DynamicBarModel.Track[] {
                    new DynamicBarModel.Track(state.track.title, state.track.artist, durSec) };
            trackIndex = 0;
        }
        syncingPlayback = true;
        try {
            bar.getModel().setPlaybackState(
                    state.status == PlaybackState.Status.PLAYING,
                    trackIndex,
                    state.durationMs > 0 ? (state.positionMs / 1000f) : -1f,
                    tracks);
            lastMusicTrack = bar.getModel().track;
        } finally {
            syncingPlayback = false;
        }
        // Card de musica da Home (condicional): so com faixa real tocando/pausada.
        if (home != null) {
            boolean hasTrack = state.track != null
                    && (state.status == PlaybackState.Status.PLAYING
                        || state.status == PlaybackState.Status.PAUSED);
            home.setMusicCard(hasTrack ? state.track.title : null,
                    hasTrack ? state.track.artist : null,
                    state.status == PlaybackState.Status.PLAYING,
                    hasTrack);
        }
    }

    private final Runnable infoRefresh = new Runnable() {
        @Override public void run() {
            if (paused || isFinishing()) return;
            if (!idleVisible) syncBarInfo();
            updateIdleContent();
            musicHandler.postDelayed(this,
                    idleVisible ? 30000L : PerformanceMode.delay(30000L, performanceMode));
        }
    };

    private final Runnable idleRunnable = new Runnable() {
        @Override public void run() {
            if (isFinishing() || idleVisible) return;
            if (overlays != null && overlays.isOpen()) {
                resetIdleTimer();
                return;
            }
            showIdle();
        }
    };

    private void resetIdleTimer() {
        musicHandler.removeCallbacks(idleRunnable);
        if (paused || idleVisible || idleMinutes <= 0) return;
        musicHandler.postDelayed(idleRunnable, idleMinutes * 60000L);
    }

    private void showIdle() {
        if (idleView == null || idleVisible) return;
        musicHandler.removeCallbacks(playbackProgressTick);
        musicHandler.removeCallbacks(infoRefresh);
        musicHandler.postDelayed(infoRefresh, 30000L);
        updateIdleContent();
        idleVisible = true;
        idleView.setVisibility(View.VISIBLE);
        if (bar != null) { bar.setVisibility(View.GONE); bar.setActive(false); }
        if (home != null) home.setVisibility(View.GONE);
    }

    private void hideIdle() {
        if (!idleVisible) return;
        idleVisible = false;
        if (idleView != null) idleView.setVisibility(View.GONE);
        if (bar != null) { bar.setVisibility(View.VISIBLE); bar.setActive(true); }
        if (home != null) {
            home.setVisibility(View.VISIBLE);
            home.requestFocus();
        }
        syncBarInfo();
        updateIdleContent();
        restartProgressLoop();
        resetIdleTimer();
    }

    private void updateIdleContent() {
        if (idleView == null || bar == null) return;
        Date now = new Date();
        String track = "Nenhuma m\u00fasica";
        DynamicBarModel model = bar.getModel();
        if (model.tracks != null && model.tracks.length > 0) {
            int at = Math.max(0, Math.min(model.track, model.tracks.length - 1));
            DynamicBarModel.Track t = model.tracks[at];
            track = t.artist == null || t.artist.length() == 0 ? t.title : t.title + " \u00b7 " + t.artist;
        }
        String network = bar.info.ssid == null || bar.info.ssid.length() == 0
                ? "Wi-Fi \u2014" : bar.info.ssid + " \u00b7 " + bar.info.signal;
        idleView.setContent(idleClockFormat.format(now), idleDateFormat.format(now), network, track);
    }

    private final Runnable playbackProgressTick = new Runnable() {
        @Override public void run() {
            if (paused || isFinishing() || bar == null) return;
            PlaybackState st = playerController == null
                    ? PlayerStateRepository.get().getState()
                    : playerController.getState();
            updatePlaybackState(st);
            if (st != null && st.status == PlaybackState.Status.PLAYING) {
                musicHandler.postDelayed(this, PerformanceMode.playbackDelay(performanceMode));
            }
        }
    };

    private void restartProgressLoop() {
        if (paused) return;
        musicHandler.removeCallbacks(playbackProgressTick);
        musicHandler.post(playbackProgressTick);
    }

    private void stopLoops() {
        musicHandler.removeCallbacks(playbackProgressTick);
        musicHandler.removeCallbacks(infoRefresh);
        musicHandler.removeCallbacks(idleRunnable);
    }

    @Override public void openOverlay(int which) {
        int mapped;
        if (which == Actions.OPEN_APPS) mapped = Overlays.APPS;
        else if (which == Actions.OPEN_QUICK) mapped = Overlays.QUICK;
        else if (which == Actions.OPEN_TV) mapped = Overlays.TV;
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
            closeOverlayAndShowBar();
        } catch (Throwable t) {
            Log.w(TAG, "Falha ao abrir " + entry.label, t);
            toast("N\u00e3o foi poss\u00edvel abrir " + entry.label);
        }
    }

    private void closeOverlayAndShowBar() {
        if (overlays != null) overlays.close();
        if (bar != null) bar.setVisibility(View.VISIBLE);
        if (home != null) home.invalidate();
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

    @Override public int activeInput() { return TvInputController.readActiveIndex(this); }

    @Override public void switchInput(int index) {
        if (TvInputController.switchTo(this, index)) {
            home.setActiveInput(index);
            syncBarInfo();
        }
    }

    @Override public boolean remoteActive() { return RemoteCommandService.isActive(); }

    @Override public void toggleRemote() {
        boolean active = RemoteCommandService.isActive();
        try {
            if (active) RemoteCommandService.stop(this);
            else RemoteCommandService.start(this);
            toast(active ? "Central Remota desligando" : "Central Remota iniciando");
        } catch (Throwable t) {
            Log.w(TAG, "Falha ao alternar Central Remota", t);
            toast("Central Remota indispon\u00edvel");
        }
        musicHandler.removeCallbacks(infoRefresh);
        musicHandler.postDelayed(infoRefresh, 700L);
    }

    @Override public int volumeStep() { return volumeStep; }

    @Override public void setVolumeStep(int step) {
        volumeStep = Math.max(1, Math.min(3, step));
        prefs.edit().putInt("volume_step", volumeStep).apply();
    }

    @Override public boolean reduceMotion() { return reduceMotion; }

    @Override public void setReduceMotion(boolean on) {
        reduceMotion = on;
        prefs.edit().putBoolean("reduce_motion", on).apply();
        if (bar != null) bar.setReduceMotion(on);
        if (home != null) home.setReduceMotion(on);
    }

    @Override public boolean performanceMode() { return performanceMode; }

    @Override public void setPerformanceMode(boolean on) {
        performanceMode = on;
        prefs.edit().putBoolean("performance_mode", on).apply();
        if (bar != null) bar.setPerformanceMode(on);
        if (!paused) {
            musicHandler.removeCallbacks(infoRefresh);
            musicHandler.postDelayed(infoRefresh, PerformanceMode.delay(30000L, on));
            restartProgressLoop();
        }
        toast(on ? "Modo desempenho: ligado" : "Modo desempenho: desligado");
        Log.i(TAG, "Modo desempenho: " + (on ? "ligado" : "desligado")
                + " (info=" + PerformanceMode.delay(30000L, on)
                + "ms news=" + PerformanceMode.delay(9000L, on)
                + "ms playback=" + PerformanceMode.playbackDelay(on) + "ms)");
    }

    @Override public int idleMinutes() { return idleMinutes; }

    @Override public void setIdleMinutes(int minutes) {
        idleMinutes = Math.max(0, Math.min(60, minutes));
        prefs.edit().putInt("idle_minutes", idleMinutes).apply();
        if (idleVisible) hideIdle();
        else resetIdleTimer();
    }

    @Override public void openDiagnostics() {
        closeOverlayAndShowBar();
        DiagnosticsPanel.show(this);
    }

    private static int volumePercentOf(int v, int max) {
        return max == 0 ? 0 : Math.round(v * 100f / max);
    }

    @Override public int volumePercent() {
        if (audio == null) return 0;
        return volumePercentOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC),
                audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
    }

    @Override public void nudgeVolume(int steps) {
        if (audio == null) return;
        int v = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int next = Math.max(0, Math.min(max, v + steps));
        setSystemVolume(volumePercentOf(next, max));
        bar.setVolume(volumePercent());
    }

    @Override public boolean isMuted() {
        return streamMuted;
    }

    private void applyMute(boolean muted) {
        streamMuted = muted;
        if (audio != null) audio.setStreamMute(AudioManager.STREAM_MUSIC, muted);
    }

    @Override public void toggleMute() {
        if (audio == null) return;
        applyMute(!streamMuted);
        bar.setPrimary(streamMuted ? DynamicBarModel.MODE_MUTE : DynamicBarModel.MODE_VOLUME);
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
        closeOverlayAndShowBar();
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
        bar.getModel().muted = streamMuted;
        bar.getModel().setSources(TvInputController.NAMES);
        int active = TvInputController.readActiveIndex(this);
        if (active >= 0) bar.getModel().setSourceIndex(active);
        if (home != null) home.setActiveInput(active);
        bar.info.output = "Alto-falantes da TV";
        bar.info.alarm = "Nenhum alarme";
        bar.info.timezone = "Bras\u00edlia \u00b7 GMT-3";
        boolean remote = RemoteCommandService.isActive();
        String remotePin = RemoteCommandService.getPin();
        String remoteAddress = RemoteCommandService.getAddress();
        bar.info.remoteActive = remote;
        bar.info.remotePin = remotePin == null || remotePin.length() == 0 ? "------" : remotePin;
        bar.info.remoteExpire = remoteAddress == null || remoteAddress.length() == 0 ? "—" : remoteAddress;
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
        // Status Wi-Fi da Home Surface usa os mesmos dados reais coletados acima.
        if (home != null) home.setWifiSummary(bar.info.ssid, bar.info.wifiBars, bar.info.signal);
        bar.applyInfo();
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    // ---------------------------------------------------------------- teclado

    @Override public void onBarChanged(int action, DynamicBarModel model) {
        if (syncingPlayback) return;
        if (action == DynamicBarModel.A_PLAY) {
            if (playerController != null) {
                if (model.playing) playerController.resume();
                else playerController.pause();
            }
            return;
        }
        if (action == DynamicBarModel.A_TRACK) {
            if (playerController != null) {
                int len = model.tracks == null ? 0 : model.tracks.length;
                if (len <= 1) { lastMusicTrack = model.track; return; }  // 1 faixa: nada a pular
                int delta = (model.track - lastMusicTrack + len) % len;
                if (delta == len - 1) playerController.skipPrevious();
                else playerController.skipNext();
                lastMusicTrack = model.track;
            }
            return;
        }
        if (action == DynamicBarModel.A_VOL) {
            setSystemVolume(model.vol);
            applyMute(false);
        } else if (action == DynamicBarModel.A_MODE) {
            applyMute(model.muted);
        } else if (action == DynamicBarModel.A_SRC) {
            toast("Fonte selecionada: " + model.sources[model.src] + ". A troca f\u00edsica depende do TvManager da ROM.");
        }
        // A HomeSurface nao le o modelo da barra; nada a redesenhar aqui (perf ①).
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (idleVisible) { hideIdle(); return true; }
            resetIdleTimer();
        }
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
            closeOverlayAndShowBar();
        }
    }
}
