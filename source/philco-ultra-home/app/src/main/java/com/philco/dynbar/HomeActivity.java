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
import android.util.SparseArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Handler;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.Toast;

import com.philco.dynbar.ui.Actions;
import com.philco.dynbar.ui.AppCatalog;
import com.philco.dynbar.ui.AuroraFxView;
import com.philco.dynbar.ui.AppEntry;
import com.philco.dynbar.ui.DiagnosticsPanel;
import com.philco.dynbar.ui.HomeItem;
import com.philco.dynbar.assistant.AssistantPrompts;
import com.philco.dynbar.assistant.HolidayCalendar;
import com.philco.dynbar.ui.IdleView;
import com.philco.dynbar.ui.HomeSurface;
import com.philco.dynbar.ui.Theme;
import com.philco.dynbar.weather.City;
import com.philco.dynbar.weather.WeatherRepository;
import com.philco.dynbar.ui.Overlays;
import com.philco.dynbar.media.MusicActivity;
import com.philco.dynbar.media.MusicPlaybackService;
import com.philco.dynbar.media.PlaybackState;
import com.philco.dynbar.media.PlayerController;
import com.philco.dynbar.media.PlayerStateRepository;
import com.philco.dynbar.remote.RemoteCommandService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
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
    private AuroraFxView fx;   // camada de luz ambiente (acima da Home, abaixo do descanso)
    private IdleView idleView;
    private Overlays overlays;
    private final AppCatalog catalog = new AppCatalog();
    private AudioManager audio;
    private SharedPreferences prefs;

    /** [INPUT-GENERIC-01] scancode->keycode da pref "scancode_map" ("314=23,240=20").
     *  Permite adaptar QUALQUER controle (IR substituto, gamepad, teclado USB) na TV
     *  sem rebuild: capture o scancode (getevent), grave a pref via adb root e
     *  reinicie o app. Vazio = so as regras fixas do gamepad ShanWan valem. */
    private java.util.Map<Integer, Integer> scanMap;

    private PlayerController playerController;
    private ServiceConnection musicConnection;
    private boolean streamMuted = false;   // fonte da verdade p/ mute (setStreamMute nao e legivel na API 19)
    private final Handler musicHandler = new Handler();
    private PlayerStateRepository.Observer musicObserver;
    private boolean syncingPlayback;
    private int lastMusicTrack;

    private float brightness = 0.8f;
    private int wallpaper;
    private int ambientColor = -1;
    private boolean ambientCycle = true;   // true = hue ciclando; false = cor fixa em ambientColor
    private int ambientLevel = 25;
    private int eqPreset = 0;                 // preset de EQ escolhido na barra (persistido)
    private boolean gamingMode;               // Gaming (ALLM) e estado proprio, nao derivado
    private int weatherCity;
    private boolean weatherFetching;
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
        Theme.init(this);   // fontes/ícones (idempotente) antes de criar qualquer view
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512 | 4096); // immersive sticky (API 19)

        prefs = getSharedPreferences(PREF, MODE_PRIVATE);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);
        brightness = clampBrightness(prefs.getFloat("brightness", 0.8f));
        wallpaper = prefs.getInt("wallpaper", 0);
        ambientColor = prefs.getInt("ambient_color", -1);
        // Pref "ambient_cycle" pode estar ausente apos upgrade de versoes antigas:
        // nesse caso inferimos do ambient_color (-1 => ciclo) em vez de defaultar
        // para true (o que reverteria silenciosamente uma cor fixa escolhida).
        if (prefs.contains("ambient_cycle")) {
            ambientCycle = prefs.getBoolean("ambient_cycle", true);
        } else {
            ambientCycle = (ambientColor == -1);
        }
        ambientLevel = prefs.getInt("ambient_level", 50);
        eqPreset = HomeBarHelpers.clampEqPreset(prefs.getInt("eq_preset", 0));
        gamingMode = prefs.getBoolean("gaming_mode", false);
        volumeStep = Math.max(1, Math.min(3, prefs.getInt("volume_step", 1)));
        reduceMotion = prefs.getBoolean("reduce_motion", false);
        performanceMode = prefs.getBoolean("performance_mode", false);
        weatherCity = WeatherRepository.cityOf(this);
        idleMinutes = Math.max(0, prefs.getInt("idle_minutes", 5));
        scanMap = parseScanMap(prefs.getString("scancode_map", ""));
        applyBrightness(false);
        catalog.load(this, prefs);
        try { startService(new Intent(this, MusicPlaybackService.class)); } catch (Throwable ignored) { }
        // Central Remota e opt-in, mas o opt-in do dono sobrevive ao reboot:
        // a Home e o caminho garantido (BOOT_COMPLETED ordered deste firmware
        // Realtek nao chega a manifest receivers de terceiros — provar no device,
        // 21/12). BootReceiver fica como via auxiliar para Android puro.
        if (prefs.getBoolean(com.philco.dynbar.remote.BootReceiver.KEY_ENABLED, false)
                && !RemoteCommandService.isActive()) {
            try { RemoteCommandService.start(this); } catch (Throwable ignored) { }
        }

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
                        if (fx != null) {
                            fx.setMusic(state != null && state.status == PlaybackState.Status.PLAYING);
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
        bar.setAmbient(ambientColor, ambientCycle);
        bar.setOnBarChangeListener(this);
        FrameLayout.LayoutParams barParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        barParams.topMargin = dp(4);
        // fx ANTES da barra: a luz ambiente fica acima do wallpaper, mas NUNCA sobre o
        // texto da Dynamic Bar (z-order = ordem de addView no FrameLayout).
        fx = new AuroraFxView(this);
        root.addView(fx, new FrameLayout.LayoutParams(-1, -1));

        root.addView(bar, barParams);

        idleView = new IdleView(this);
        idleView.setVisibility(View.GONE);
        idleView.setFocusable(true);   // D1: IdleView e folha (sem filhos) — pode receber foco
        root.addView(idleView, new FrameLayout.LayoutParams(-1, -1));

        setContentView(root);
        if (fx != null) {
            fx.setColor(ambientColor);
            fx.setLevel(ambientLevel);
        }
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
        refreshWeather();   // pinta o cache na barra ja e rebusca so se estiver velho (offline incluso)
        if (bar != null) bar.setActive(true);
        restartProgressLoop();
        if (home != null) home.requestFocus();   // N2: foco defensivo ao voltar de app/overlay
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
            } else if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)
                    || RemoteCommandService.ACTION_STATE.equals(action)) {
                syncBarInfo();
                updateIdleContent();
            } else if (RemoteCommandService.ACTION_NAV.equals(action)) {
                // [REMOTE-NAV-01] D-pad do celular: KeyEvent sintetico na propria
                // janela (onReceive ja roda na main thread).
                injectNav(intent.getIntExtra(RemoteCommandService.EXTRA_NAV_KEY, 0));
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
            sysFilter.addAction(RemoteCommandService.ACTION_STATE);
            sysFilter.addAction(RemoteCommandService.ACTION_NAV);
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
            case Actions.APP_OPEN:
                if (item.payload >= 0 && item.payload < catalog.pinned.size()) {
                    launch(catalog.pinned.get(item.payload));
                }
                return true;
            case Actions.OPEN_APPS:
            case Actions.OPEN_QUICK:
            case Actions.OPEN_TV:
            case Actions.OPEN_SEARCH:
            case Actions.OPEN_ASSISTANT:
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
            default:
                return true;
        }
    }

    @Override public void focusBar() { bar.requestFocus(); }

    @Override public int wallpaper() { return wallpaper; }
    @Override public Context context() { return this; }
    @Override public int ambientColor() { return ambientColor; }
    @Override public boolean ambientCycle() { return ambientCycle; }
    @Override public void setAmbient(int argb, boolean cycle) {
        ambientColor = argb;
        ambientCycle = cycle;
        applyAmbient();
    }
    /** Persiste e propaga o estado ambiente (cor + ciclo) atual. */
    private void applyAmbient() {
        prefs.edit().putInt("ambient_color", ambientColor)
                .putBoolean("ambient_cycle", ambientCycle).apply();
        if (bar != null) bar.setAmbient(ambientColor, ambientCycle);
        if (home != null) home.invalidate();
        if (fx != null) fx.setColor(ambientColor);
    }
    @Override public int ambientLevel() { return ambientLevel; }
    @Override public void setAmbientLevel(int level) {
        ambientLevel = Math.max(0, Math.min(100, level));
        prefs.edit().putInt("ambient_level", ambientLevel).apply();
        if (home != null) home.invalidate();
        if (fx != null) fx.setLevel(ambientLevel);
    }
    /** [BUG O-01] invalidateSurface pode ser chamado de thread de fundo (worker de thumbs):
     *  postInvalidate agenda na thread da UI e evita CalledFromWrongThreadException. */
    @Override public void invalidateSurface() { if (home != null) home.postInvalidate(); }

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
                    PerformanceMode.delay(30000L, performanceMode && !idleVisible));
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
        try { idleView.requestFocus(); } catch (Throwable ignored) { }   // D1: devolve foco a folha visivel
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
        else if (which == Actions.OPEN_ASSISTANT) mapped = Overlays.ASSISTANT;
        else mapped = Overlays.POWER;
        overlays.open(mapped);
        home.requestFocus();
        if (bar != null) { bar.setVisibility(View.GONE); bar.setActive(false); }   // G5: para timers com overlay aberto
        home.invalidate();
        if (fx != null) fx.setActive(true);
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
        if (home != null) home.requestFocus();   // N2: devolve foco antes de reexibir a barra
        if (bar != null) { bar.setVisibility(View.VISIBLE); bar.setActive(true); }   // G5: reativa timers ao fechar overlay
        if (home != null) home.invalidate();
        if (fx != null) fx.setActive(false);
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

    @Override public int city() { return weatherCity; }

    @Override public void setCity(int index) {
        weatherCity = Math.max(0, Math.min(City.CITIES.length - 1, index));
        WeatherRepository.saveCity(this, weatherCity);
        // [review 2026-12-07] cache fresco da cidade anterior nao sobrevive a troca.
        WeatherRepository.invalidateCache(this);
        toast("Cidade: " + City.CITIES[weatherCity].label);
        refreshWeather();
    }

    @Override public String cityLabel() { return City.safe(weatherCity).label; }

    // Assistente IA local (ASSIST-GLUE 20261208): completa o WIP da sessao-supervisor
    // (Overlays.Host.assistantAnswer, 01:47) sem o qual a arvore nao compilava.
    // Monta os fatos do dia e delega ao AssistantPrompts (100% offline, sem rede).
    @Override public String assistantAnswer(int category) {
        Calendar cal = Calendar.getInstance();
        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH) + 1;
        int day = cal.get(Calendar.DAY_OF_MONTH);
        String hm = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(cal.getTime());
        String wd = WEEKDAYS_PT[cal.get(Calendar.DAY_OF_WEEK) - 1];
        WeatherRepository.Snapshot wx = WeatherRepository.loadCached(this);
        String city = wx == null ? null : City.safe(weatherCity).label;
        PlaybackState ps = PlayerStateRepository.get().getState();
        boolean hasTrack = ps != null && ps.track != null;
        HolidayCalendar.Holiday hol = HolidayCalendar.nextHoliday(year, month, day);
        return AssistantPrompts.answer(category, new AssistantPrompts.Facts(
                hm, wd, day, month, year, cal.get(Calendar.DAY_OF_YEAR),
                city, wx == null ? null : wx.desc, wx == null ? null : wx.temp,
                hasTrack ? ps.track.title : null,
                hasTrack ? ps.track.artist : null,
                hol, daysUntil(cal, hol)));
    }

    private static final String[] WEEKDAYS_PT = {
            "domingo", "segunda", "terca", "quarta", "quinta", "sexta", "sabado"
    };

    /** Dias ate o feriado (meio-dia contra meio-dia: imune a horario de verao). */
    private static int daysUntil(Calendar now, HolidayCalendar.Holiday h) {
        return HomeHelpers.daysUntil(now, h);
    }

    @Override public void refreshWeather() {
        if (weatherFetching) return;
        if (!WeatherRepository.isStale(this)) { syncWeather(); return; }
        weatherFetching = true;
        // [review 2026-12-07] resultado pertence a cidade buscada, nao a atual:
        // trocar de cidade durante o fetch gravava o clima antigo como se fosse o novo.
        final int cityAtFetch = weatherCity;
        WeatherRepository.fetch(this, City.safe(cityAtFetch), new WeatherRepository.Callback() {
            @Override public void onOk(String desc, String temp, String range) {
                weatherFetching = false;
                if (cityAtFetch != weatherCity) { refreshWeather(); return; }   // cidade mudou: descarta e rebusca
                WeatherRepository.saveCache(HomeActivity.this, cityAtFetch, desc, temp, range);
                syncWeather();
            }
            @Override public void onFail() { weatherFetching = false; }
        });
    }

    /** Cache do clima -> DynamicBarView.Info (nunca bloqueia a UI). */
    private void syncWeather() {
        if (bar == null) return;
        WeatherRepository.Snapshot snapshot = WeatherRepository.loadCached(this);
        // [review 2026-12-07] sem cache OU cache de outra cidade -> limpa o cartao.
        // Antes so saia, e a temperatura da cidade anterior continuava na tela sob o
        // rotulo da nova ate o fetch responder (ou para sempre, se o fetch falhasse).
        if (snapshot == null || snapshot.cityIndex != weatherCity) {
            bar.info.city = "";
            bar.info.weatherDesc = null;
            bar.info.temp = null;
            bar.info.forecastRange = null;
            bar.applyInfo();
            return;
        }
        bar.info.city = City.safe(weatherCity).name;
        bar.info.weatherDesc = snapshot.desc;
        bar.info.temp = snapshot.temp;
        bar.info.forecastRange = snapshot.range;
        bar.applyInfo();
    }

    @Override public void toggleRemote() { setRemoteState(!RemoteCommandService.isActive()); }

    /** Aplica o estado pedido (OK ou ◀/▶) e agenda o sync com o service real. */
    private void setRemoteState(boolean on) {
        boolean active = RemoteCommandService.isActive();
        if (on != active) {
            try {
                if (on) RemoteCommandService.start(this);
                else RemoteCommandService.stop(this);
                // [REMOTE-BOOT-01] Estado persistido: BootReceiver religa no boot.
                prefs.edit().putBoolean(com.philco.dynbar.remote.BootReceiver.KEY_ENABLED, on).apply();
                toast(on ? "Central Remota iniciando" : "Central Remota desligando");
            } catch (Throwable t) {
                Log.w(TAG, "Falha ao alternar Central Remota", t);
                toast("Central Remota indispon\u00edvel");
            }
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
        final long infoDelay = PerformanceMode.delay(30000L, on);
        if (!paused) {
            musicHandler.removeCallbacks(infoRefresh);
            musicHandler.postDelayed(infoRefresh, infoDelay);
            restartProgressLoop();
        }
        toast(on ? "Modo desempenho: ligado" : "Modo desempenho: desligado");
        Log.i(TAG, "Modo desempenho: " + (on ? "ligado" : "desligado")
                + " (info=" + infoDelay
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
        return HomeHelpers.volumePercentOf(v, max);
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
        home.invalidate();   // sem flash no preview: navegar a galeria não pode piscar a tela
    }

    @Override public void commitWallpaper(int index) {
        wallpaper = index;
        prefs.edit().putInt("wallpaper", index).apply();
        home.invalidate();
        if (fx != null) fx.flash();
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
        return HomeHelpers.clampBrightness(value);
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
        int active = TvInputController.readActiveIndex(this);
        if (home != null) home.setActiveInput(active);
        bar.info.output = "Alto-falantes da TV";
        boolean remote = RemoteCommandService.isActive();
        String remotePin = RemoteCommandService.getPin();
        // Estado dos modos vive so no DynamicBarModel; Info = dados externos.
        bar.getModel().remoteActive = remote;
        bar.getModel().remotePin = HomeBarHelpers.formatRemotePin(remotePin);

        bar.getModel().gamingMode = gamingMode; // toggle explicito, nao derivado de HDMI/perf
        // Firmware calado (-1) NAO vira "TV (Antena)": mantem o ultimo valor conhecido
        // (syncBarInfo nao deve inventar entrada ativa — bug reviewado 07/12).
        if (active >= 0) {
            final int actual = HomeBarHelpers.clampInputSource(active);
            // Enquanto a folha de Entrada esta aberta, o ◀/▶ e preview: o sync
            // periodico nao pode sobrescrever o valor que o usuario esta vendo.
            if (bar.getModel().inputApplying) {
                if (actual == bar.getModel().inputSource) {
                    bar.getModel().confirmedInput = actual;
                    bar.getModel().inputApplying = false;
                }
            } else {
                bar.getModel().confirmedInput = actual;
                if (!(bar.getModel().expanded && bar.getModel().mode == DynamicBarModel.MODE_INPUT)) {
                    bar.getModel().inputSource = actual;
                }
            }
        }
        bar.getModel().performanceMode = performanceMode;
        bar.getModel().brightness = HomeBarHelpers.brightnessToPercent(brightness);
        bar.getModel().eqPreset = eqPreset; // preset do usuario (persistido; nao resetar a cada sync)

        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
            if (wi != null && wi.getNetworkId() != -1) {
                bar.info.ssid = HomeBarHelpers.displaySsid(wi.getSSID());
                int rssi = wi.getRssi();
                bar.info.wifiBars = WifiManager.calculateSignalLevel(rssi, 5);
                bar.info.signal = rssi + " dBm";
                bar.info.speed = wi.getLinkSpeed() + " Mb/s";
                int ip = wi.getIpAddress();
                bar.info.ip = HomeBarHelpers.formatIpAddress(ip);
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
                int delta = HomeBarHelpers.trackDelta(model.track, lastMusicTrack, len);
                if (HomeBarHelpers.shouldSkipPrevious(delta, len)) playerController.skipPrevious();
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
            // Brightness change (MODE_BRIGHTNESS fires A_MODE when left/right pressed)
            if (model.mode == DynamicBarModel.MODE_BRIGHTNESS) {
                brightness = model.brightness / 100f;
                applyBrightness(true);
                prefs.edit().putFloat("brightness", brightness).apply();
            }
            if (model.mode == DynamicBarModel.MODE_EQ && model.eqPreset != eqPreset) {
                eqPreset = HomeBarHelpers.clampEqPreset(model.eqPreset);
                prefs.edit().putInt("eq_preset", eqPreset).apply();   // selecao do usuario sobrevive ao sync
            }
        } else if (action == DynamicBarModel.A_GAMING_TOGGLE) {
            // Gaming (ALLM/baixa latencia): estado proprio, independente do Modo desempenho.
            gamingMode = model.gamingMode;
            prefs.edit().putBoolean("gaming_mode", gamingMode).apply();
            toast(gamingMode ? "Gaming ON · Baixa latência" : "Gaming OFF");
            syncBarInfo();
        } else if (action == DynamicBarModel.A_PERF_TOGGLE) {
            performanceMode = model.performanceMode;
            prefs.edit().putBoolean("performance_mode", performanceMode).apply();
            if (home != null) home.setReduceMotion(!performanceMode);
            bar.setReduceMotion(!performanceMode);
            toast(performanceMode ? "Desempenho ON" : "Desempenho OFF");
            syncBarInfo();
        } else if (action == DynamicBarModel.A_INPUT_CHANGED) {
            TvInputController.switchTo(this, model.inputSource);
            syncBarInfo();
        } else if (action == DynamicBarModel.A_REMOTE_TOGGLE) {
            toggleRemote();                 // liga/desliga o servico HTTP de verdade
        } else if (action == DynamicBarModel.A_REMOTE_SET) {
            setRemoteState(model.remoteRequestOn);
        } else if (action == DynamicBarModel.A_WEATHER_REFRESH) {
            refreshWeather();               // OK no card de clima: rebusca agora
        }
        // A HomeSurface nao le o modelo da barra; nada a redesenhar aqui (perf ①).
    }

    /** [INPUT-GENERIC-01] "314=23,240=20" -> {314:23, 240:20}. Entrada invalida e
     *  ignorada (nunca derruba a Home por causa da pref). */
    private static java.util.Map<Integer, Integer> parseScanMap(String spec) {
        return HomeHelpers.parseScanMap(spec);
    }

    /** [REMOTE-NAV-01] Tecla vinda da Central Remota (celular): KeyEvent sintetico
     *  na propria janela — mesmo funil do gamepad/IR (normalizacao + idle wake).
     *  Sem INJECT_EVENTS: su e negado ao app (uid 10054, medido 06/12), e injetar
     *  no proprio DecorView nao exige permissao. scan=0 -> src=0 no log PhilcoKeys. */
    private void injectNav(int keyCode) {
        if (keyCode == 0) return;
        long now = SystemClock.uptimeMillis();
        dispatchKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, 0, 0, 0));
        dispatchKeyEvent(new KeyEvent(now, now + 40, KeyEvent.ACTION_UP, keyCode, 0, 0, 0, 0));
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {        // Gamepad ShanWan 20bc:5500 (medido via getevent 06/12): SELECT=scan 314
        // chega como BACK (key 314 BACK no .kl) e CROSS=scan 304 chega como
        // BUTTON_A (sem linha no .kl -> Generic) — a Home ficava sem CONFIRMAR:
        // SELECT/O saiam da tela e CROSS era morto. Normaliza para DPAD_CENTER
        // pelo scancode (IR remoto nunca emite 314/304 — fora da lista de
        // capacidades de venus_IR_input). BACK real (scan 158) e O (305) seguem
        // como BACK.
        int scan = event.getScanCode();
        int key = event.getKeyCode();
        // [INPUT-GENERIC-01] Mapa generico da pref tem prioridade sobre as regras
        // fixas: o dono pode remapear qualquer botao fisico na TV (scan 0 = evento
        // sintetico/injetado — nunca remapear, o keycode dele ja esta pronto).
        int mapped = HomeBarHelpers.remapKey(scan, key, scanMap);
        if (mapped != key) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                Log.d("PhilcoKeys", "remap scan=" + scan + " key=" + key + " -> " + mapped);
            }
            event = new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(),
                    mapped, event.getRepeatCount(), event.getMetaState(),
                    event.getDeviceId(), scan, event.getFlags(), event.getSource());
            key = mapped;
        }
        if (HomeBarHelpers.isGamepadNormalization(key, scan)) {
            event = new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(),
                    KeyEvent.KEYCODE_DPAD_CENTER, event.getRepeatCount(), event.getMetaState(),
                    event.getDeviceId(), scan, event.getFlags(), event.getSource());
            key = KeyEvent.KEYCODE_DPAD_CENTER;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            // Diagnóstico de navegação (PhilcoKeys): keycode REAL que chega da
            // fonte (IR vs gamepad vs adb) + scancode bruto, já pós-normalização
            // do gamepad acima.
            Log.d("PhilcoKeys", "key=" + key + " scan=" + scan + " src=" + event.getSource()
                    + " name=" + KeyEvent.keyCodeToString(key)
                    + " idle=" + idleVisible);
            if (idleVisible) {
                hideIdle();
                // OK acorda E age: o dono reportou OK "morto" e o primeiro toque
                // apos o screensaver era descartado por inteiro. Setas/BACK/volume
                // continuam apenas acordando; confirmar e reenviado a Home.
                int wake = event.getKeyCode();
                if (event.getRepeatCount() == 0 && HomeBarHelpers.isIdleWakeKey(wake)) {
                    return dispatchKeyEvent(event);  // idleVisible ja false: caminho normal
                }
                return true;
            }
            resetIdleTimer();
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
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
