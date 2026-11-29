package com.philco.ultra777.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.ContentUris;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.ServiceConnection;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.LayerDrawable;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.database.Cursor;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import com.philco.ultra777.home.media.PlaybackState;
import com.philco.ultra777.home.media.PlayerStateRepository;
import com.philco.ultra777.home.media.MusicPlaybackService;
import com.philco.ultra777.home.remote.RemoteCommandService;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

import javax.net.ssl.HttpsURLConnection;

/** Lightweight, foreground-only TV home screen for the Realtek RTD298x platform. */
public class MainActivity extends Activity {
    private static final String TAG = "PhilcoUltra777";
    private static final String EXTRA_JOYSTICK_CONTROL_MENU =
            "com.philco.ultra777.home.extra.JOYSTICK_CONTROL_MENU";
    private static final String PREFS = "philco_home";
    private static final String PREF_CITY = "weather_city";
    private static final String PREF_WEATHER = "weather_text";
    private static final String PREF_TIME = "weather_time";
    private static final String PREF_LAT = "weather_lat";
    private static final String PREF_LON = "weather_lon";
    private static final String PREF_COORD_CITY = "weather_coord_city";
    private static final String PREF_SCENE = "wallpaper_scene";
    private static final String PREF_WALLPAPER_PHOTO_URI = "wallpaper_photo_uri";
    private static final String PREF_SAVER_SCENE = "idle_saver_scene";
    private static final String PREF_SAVER_BACKLIGHT_ORIGINAL = "idle_saver_original_backlight";
    private static final String PREF_GAMING_MODE_ACTIVE = "gaming_mode_active";
    private static final String PREF_GAMING_SAVED_TRACK_URI = "gaming_saved_track_uri";
    private static final String PREF_GAMING_SAVED_POSITION_MS = "gaming_saved_position_ms";
    private static final String PREF_GAMING_SAVED_WAS_PLAYING = "gaming_saved_was_playing";
    private static final String PREF_GAMING_HOST_IP = "gaming_host_ip";
    private static final String PREF_TEMP = "weather_temperature";
    private static final String PREF_TEMP_MAX = "weather_temperature_max";
    private static final String PREF_TEMP_MIN = "weather_temperature_min";
    private static final String PREF_DAILY_FETCHED = "weather_daily_fetched";
    private static final String PREF_DESC = "weather_description";
    private static final String PREF_CODE = "weather_code";
    private static final String PREF_WEATHER_ATTEMPT = "weather_attempt_time";
    private static final String PREF_IS_DAY = "weather_is_day";
    private static final String PREF_MEDIA_MUTE_ACTIVE = "media_mute_active";
    private static final String PREF_MEDIA_MUTE_VOLUME = "media_mute_previous_volume";
    private static final String PREF_LAST_INPUT = "last_confirmed_input_source";
    private static final String PREF_RESTORE_LAST_INPUT = "restore_last_input_on_boot";
    private static final String DEFAULT_CITY = "Joinville, SC";
    private static final long WEATHER_TTL_MS = 30L * 60L * 1000L;
    private static final long WEATHER_CONNECTIVITY_RETRY_MS = 2L * 60L * 1000L;
    private static final long WEATHER_CONNECTIVITY_DEBOUNCE_MS = 1200L;
    private static final long WEATHER_TIMER_INTERVAL_MS = 30L * 60L * 1000L;
    private static final long IDLE_SAVER_AFTER_MS = 5L * 60L * 1000L;
    private static final long IDLE_DIM_AFTER_MS = 15L * 60L * 1000L;
    private static final long IDLE_BACKLIGHT_MIN_AFTER_MS = 30L * 60L * 1000L;
    private static final long IDLE_STANDBY_AFTER_MS = 60L * 60L * 1000L;
    private static final long IDLE_SAVER_ROTATE_MS = 7L * 60L * 1000L;
    private static final long IDLE_STANDBY_COUNTDOWN_MS = 30L * 1000L;
    private static final String SOURCE_CHANGE_ACTION = "com.realtek.TVSignalAlarm.SourceChange";
    private static final String VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION";

    // ── Design Tokens (único ponto de verdade para cores/tipografia) ──
    // Paleta Glass & Aurora (prototipo HTML), adaptada para API 19 / 512 MB RAM.
    private static final int TOKEN_GOLD        = 0xFFD9B45E; // ouro principal
    private static final int TOKEN_GOLD_LIGHT  = 0xFFF2D68D; // ouro claro
    private static final int TOKEN_BG          = 0xFF080D11; // fundo escuro
    private static final int TOKEN_PANEL_FILL  = 0xFF12171D; // painel vidro escuro
    private static final int TOKEN_PANEL_STROKE= 0xFF3A424B; // borda painel
    private static final int TOKEN_MUTED       = 0xFFAEB2B6; // texto secundário
    private static final int TOKEN_CYAN        = 0xFF57D6D0; // destaque ciano
    private static final int TOKEN_GREEN       = 0xFF50D3A0; // destaque verde
    private static final int TOKEN_TEXT_WHITE  = 0xFFF5F3EE; // texto principal
    private static final int TOKEN_TEXT_DIM    = 0xFFB9C1CD; // texto suave
    private static final int TOKEN_FOCUS_RING  = 0xFFFFFFFF; // anel de foco D-pad
    private static final android.graphics.Typeface TYPE_DISPLAY      = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL);
    private static final android.graphics.Typeface TYPE_DISPLAY_THIN = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL);
    private static final android.graphics.Typeface TYPE_DISPLAY_LIGHT= android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL);
    // Peso do relogio/data no mock (Roboto Regular): o Light ficava fino demais a 116sp.
    private static final android.graphics.Typeface TYPE_CLOCK_FACE = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL);

    private AuroraBackdropView backdrop;
    private AlertDialog joystickControlDialog;
    private Dialog activeModalDialog;
    private Dialog quickControlsDialog;
    // Grade do drawer de aplicativos: re-semeadura de foco do D-pad sintético
    // quando a janela do diálogo está ativa mas nenhuma view tem foco.
    private GridLayout appDrawerGrid;
    // Seletor de paisagens: enquanto visível, o foco é isolado no diálogo e o
    // D-pad sintético (stick) é roteado para o handler dele, nunca para os tiles.
    private Dialog scenePickerDialog;
    private DialogInterface.OnKeyListener scenePickerKeyHandler;
    private MuteOverlayView muteOverlay;
    private boolean volumeUpUnmuteKeyHeld;
    private FrameLayout idleScreensaver;
    private LinearLayout homeContent;
    private HorizontalScrollView dockScroll;
    private TextView clockView, dateView, cityView, temperatureView, highLowMaxLabelView, highLowMinLabelView,
            highLowMaxView, highLowMinView,
            weatherDescriptionView, weatherUpdatedView, brandView,
            nowPlayingTitleView, nowPlayingStatusView;
    /** Ultimo artista exibido no card; preservado enquanto o foco mostra a dica de teclas. */
    private String lastNowPlayingArtist = "";
    private ProgressBar nowPlayingProgress;
    private LinearLayout weatherCard;
    private LinearLayout nowPlayingBar;
    private MusicWaveView nowPlayingWave;
    private TextView dockCaptionView;
    /** Faixa de noticias fora da Home (as manchetes seguem na Dynamic Bar). */
    private static final boolean SHOW_NEWS_STRIP = false;
    private LinearLayout newsStrip;
    private TextView newsHeadlineView;
    private TextView newsMetaView;
    private NewsRepository.Snapshot newsSnapshot;
    private int newsIndex;
    private long dynP1NewsExpireMs = 0;
    private boolean newsRefreshing;
    private final Runnable newsCycleRunnable = new Runnable() {
        @Override public void run() {
            if (!homeActive || isIdleScreensaverVisible()) { scheduleNewsCycle(); return; }
            if (newsStrip != null && newsStrip.hasFocus()) { scheduleNewsCycle(); return; }
            if (newsSnapshot != null && newsSnapshot.hasTitles()) {
                int n = newsSnapshot.titles.size();
                if (n > 1) {
                    newsIndex = (newsIndex + 1) % n;
                    renderNews();
                    updateDynamicBar();
                }
            }
            scheduleNewsCycle();
        }
    };
    private void scheduleNewsCycle() {
        foregroundHandler.removeCallbacks(newsCycleRunnable);
        if (homeActive) foregroundHandler.postDelayed(newsCycleRunnable, 10000L);
    }
    private MusicPlaybackService homeMusicService;
    private boolean homeMusicBound;
    private final Runnable homePlaybackProgressTick = new Runnable() {
        @Override public void run() {
            if (!homeActive || !homeMusicBound || homeMusicService == null) return;
            try {
                PlaybackState state = homeMusicService.getState();
                updateNowPlaying(state);
                if (state.status == PlaybackState.Status.PLAYING)
                    foregroundHandler.postDelayed(this, 1000L);
            } catch (Throwable t) { Log.w(TAG, "Home mini-player progress update failed", t); }
        }
    };

    /**
     * Periodic tick that updates the screensaver now-playing progress bar once
     * per second while music is actively playing. Mirrors the Home mini-player
     * tick so the hairline bar advances smoothly during standby.
     */
    private final Runnable saverPlaybackProgressTick = new Runnable() {
        @Override public void run() {
            if (!isIdleScreensaverVisible() || saverNowPlayingBar == null
                    || saverNowPlayingBar.getVisibility() != View.VISIBLE) return;
            PlaybackState state = PlayerStateRepository.get().getState();
            if (state != null && state.status == PlaybackState.Status.PLAYING) {
                updateSaverProgress(state);
                foregroundHandler.postDelayed(this, 1000L);
            }
        }
    };
    private final ServiceConnection homeMusicConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            if (binder instanceof MusicPlaybackService.LocalBinder)
                homeMusicService = ((MusicPlaybackService.LocalBinder)binder).getService();
            PlaybackState state = PlayerStateRepository.get().getState();
            updateNowPlaying(state);
            scheduleHomePlaybackProgress(state);
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            homeMusicService = null;
            foregroundHandler.removeCallbacks(homePlaybackProgressTick);
        }
    };
    private int currentWeatherCode = -1;
    private TvGlyphView volumeGlyph;
    private ImageView weatherGlyph, wifiGlyph, saverWeatherGlyph;
    private TvGlyphView saverWifiGlyph;
    private TextView wifiStatusView, volumeStatusView;
    private TextView saverClockView, saverDateView, saverTemperatureView, saverWeatherView,
            saverWifiStatusView, saverCountdownView;
    private LinearLayout saverNowPlayingBar;
    private TextView saverNowPlayingTitleView, saverNowPlayingArtistView;
    private View saverNowPlayingProgressTrack, saverNowPlayingProgressFill;
    /** Cena de clima do standby (imagem 1280x720) e cidade exibida sob a data. */
    private ImageView saverBackdropView;
    private TextView saverCityView;
    /** Ultimo recurso aplicado na cena do standby (evita redecodificar a cada tick). */
    private int saverSceneRes = -1;
    /** Bitmap unico da cena do standby, para reciclar ao trocar de clima. */
    private android.graphics.Bitmap saverSceneBitmap;
    /** Tracks whether a hide animation is in flight so show/hide stay idempotent. */
    private boolean saverNowPlayingHiding;
    // System status dialog (telemetry): refreshed every five seconds while visible.
    private Dialog systemStatusDialog;
    private TextView statusRamView, statusCpuView, statusTempView, statusClockView,
            statusGpuView, statusWifiView, statusLoadView, statusUptimeView;
    private boolean statusSampleRunning;
    private boolean lastNightGlyph = true;
    // Dynamic Bar: compact contextual pill that expands briefly on real state changes.
    private LinearLayout dynamicBar, dynamicBarCompact, dynamicBarExpanded;
    private TvGlyphView dynCompactGlyph, dynWifiGlyphExpanded, dynVolumeGlyphExpanded;
    private TextView dynCompactLabel, dynWifiLabel, dynVolumeLabel, dynOutputLabel, dynClockLabel, dynNowLabel;
    // Command Bar (Dynamic Bar v2): segunda linha de contexto, controles de midia
    // embutidos e barra fina de progresso/volume.
    private TextView dynCompactSub, dynPlayBtn;
    private LinearLayout dynTransport;
    private FrameLayout dynProgressRow;
    private View dynProgressFill;
    private boolean dynBarFocused;
    private View dynVolumeTrack, dynVolumeFill;
    private boolean dynamicBarExpandedVisible;
    private int lastDynVolumeWidth = -1;
    private final Runnable volumeIndicatorRefreshRunnable = new Runnable() {
        @Override public void run() { updateVolumeIndicator(); }
    };
    private boolean lastPlaybackWasPlaying;
    /** Ultimo estado de reproducao recebido do servico (posicao fresca, 1x/s).
     *  O repositorio so publica eventos de estado, nao o avanco da posicao. */
    private PlaybackState lastPlaybackState;
    private String lastWifiSsid = "";
    private int lastVolumePercent = -1;
    private boolean lastVolumeMuted;
    // Etapa 2: arbitragem de prioridades P0/P1/P2 na Dynamic Bar.
    private boolean dynP0Muted = false;
    private boolean dynP0WifiOff = false;
    private boolean dynP0Gaming = false;
    // Etapa 6 – Gaming Mode
    private boolean gamingModeActive = false;
    /** Volta do Moonlight deve devolver o foco ao tile que abriu o modo jogo. */
    private boolean returnFocusToGames = false;
    private final Set<Integer> shoulderPressed = new HashSet<Integer>();
    private static final String PREF_MOUSE_MODE = "mouse_mode_enabled";
    private String gamingSavedTrackUri = null;
    private long gamingSavedPositionMs = 0L;
    private boolean gamingSavedWasPlaying = false;
    private String gamingHostIp = null;
    private AlertDialog gamingResumeDialog = null;
    private boolean dynP0Transfer = false;
    private boolean dynP0Remote = false;
    private String dynRemotePin = null;
    private boolean remoteReceiverRegistered = false;
    private final BroadcastReceiver remoteStateReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            boolean active = intent.getBooleanExtra(RemoteCommandService.EXTRA_ACTIVE, false);
            boolean uploading = intent.getBooleanExtra(RemoteCommandService.EXTRA_UPLOADING, false);
            String pin = intent.getStringExtra(RemoteCommandService.EXTRA_PIN);
            dynRemotePin = pin;
            setDynP0Remote(active);
            setDynP0Transfer(uploading);
            updateVolumeIndicator();
        }
    };
    private long dynP1MusicExpireMs = 0;
    private long dynP1VolumeExpireMs = 0;
    private final Runnable dynamicBarHide = new Runnable() {
        @Override public void run() {
            // Enquanto o usuario navega pela barra, o painel de detalhes fica aberto.
            if (dynamicBar != null && dynamicBar.hasFocus()) return;
            collapseDynamicBar();
        }
    };
    private AsyncTask<Void, Void, WeatherResult> weatherTask;
    private BroadcastReceiver systemReceiver, timeReceiver;
    private final Handler foregroundHandler = new Handler();
    private final Handler sourceHandler = new Handler();
    private final PlayerStateRepository.Observer homePlaybackObserver = new PlayerStateRepository.Observer() {
        @Override public void onStateChanged(final PlaybackState state) {
            foregroundHandler.post(new Runnable() {
                @Override public void run() {
                    if (homeActive && !isFinishing()) {
                        updateNowPlaying(state);
                        scheduleHomePlaybackProgress(state);
                        boolean playing = state != null && state.status == PlaybackState.Status.PLAYING;
                        if (playing && !lastPlaybackWasPlaying) {
                            // Like a Dynamic Island: announce playback with a brief expansion.
                            expandDynamicBar();
                        }
                        lastPlaybackWasPlaying = playing;
                        updateDynamicBar();
                    }
                }
            });
        }
    };
    private HandlerThread quickControlThread;
    private Handler quickControlWorker;
    private boolean homeActive;
    private boolean refreshWeatherWhenHomeResumes = true;
    private long lastHomeInteraction = SystemClock.elapsedRealtime();
    private long saverStartElapsed;
    private long lastSaverRotation;
    private int homeSceneBeforeSaver = -1;
    private volatile int saverOriginalBacklight = -1;
    private volatile boolean saverBacklightDimmed;
    private volatile int saverBacklightStage;
    private boolean saverStandbyRequested;
    private boolean saverStandbyUnavailable;
    private boolean saverStandbyDeferredByMusic;
    private boolean saverTransitioning;
    private boolean returnFocusToMusicEntry;
    private int focusBeforeSaver = R.id.tile_smarttube;
    private WifiSignal wifiSignal = WifiSignal.disconnected();
    private Typeface displayTypeface;
    private Runnable pendingInputVerification;
    private final Runnable homeIdleMonitor = new Runnable() {
        @Override public void run() {
            if (!homeActive || isFinishing()) return;
            long idle = 0L;
            try {
                long now = SystemClock.elapsedRealtime();
                idle = Math.max(0L, now - lastHomeInteraction);
                if (idle >= IDLE_SAVER_AFTER_MS && !isIdleScreensaverVisible()) showIdleScreensaver(now);
                if (isIdleScreensaverVisible()) {
                    if (!saverStandbyUnavailable && idle >= IDLE_DIM_AFTER_MS && saverBacklightStage < 1) setBacklightForIdle(40, 1);
                    if (!saverStandbyUnavailable && idle >= IDLE_BACKLIGHT_MIN_AFTER_MS && saverBacklightStage < 2) setBacklightForIdle(20, 2);
                    if (now - lastSaverRotation >= IDLE_SAVER_ROTATE_MS) rotateIdleWallpaper(now);
                    PlaybackState playback = PlayerStateRepository.get().getState();
                    boolean musicPlaying = playback != null && playback.status == PlaybackState.Status.PLAYING;
                    long countdownAt = IDLE_STANDBY_AFTER_MS - IDLE_STANDBY_COUNTDOWN_MS;
                    if (idle >= countdownAt && !saverStandbyRequested && !saverStandbyUnavailable) {
                        if (musicPlaying) {
                            saverStandbyDeferredByMusic = true;
                            saverCountdownView.setVisibility(View.GONE);
                        } else {
                            long remaining = saverStandbyDeferredByMusic
                                    ? IDLE_STANDBY_COUNTDOWN_MS : IDLE_STANDBY_AFTER_MS - idle;
                            if (remaining > 0) {
                                saverCountdownView.setText("Standby em " + Math.max(1, (remaining + 999) / 1000) + " s");
                                saverCountdownView.setVisibility(View.VISIBLE);
                                if (saverStandbyDeferredByMusic) {
                                    // Music ended after the one-hour deadline; give the user
                                    // the full warning interval before powering down.
                                    saverStandbyDeferredByMusic = false;
                                    lastHomeInteraction = now - (IDLE_STANDBY_AFTER_MS - IDLE_STANDBY_COUNTDOWN_MS);
                                }
                            } else requestIdleRest();
                        }
                    }
                }
            } catch (Throwable t) { Log.w(TAG, "Idle screensaver update failed", t); }
            foregroundHandler.postDelayed(this, idle >= IDLE_STANDBY_AFTER_MS - IDLE_STANDBY_COUNTDOWN_MS
                    && !saverStandbyRequested ? 1000L : 15000L);
        }
    };
    private final Runnable periodicWeatherRefresh = new Runnable() {
        @Override public void run() {
            if (!homeActive || isFinishing()) return;
            refreshWeather(false, false);
            schedulePeriodicWeatherRefresh();
        }
    };
    private final Runnable connectivityWeatherRefresh = new Runnable() {
        @Override public void run() {
            if (homeActive && isNetworkConnected()) refreshWeather(false, false, true);
        }
    };

    private void schedulePeriodicWeatherRefresh() {
        try {
            if (!homeActive || isFinishing()) return;
            foregroundHandler.removeCallbacks(periodicWeatherRefresh);
            SharedPreferences prefs = preferences();
            long now = System.currentTimeMillis();
            long lastSuccess = prefs.getLong(PREF_TIME, 0);
            long lastAttempt = prefs.getLong(PREF_WEATHER_ATTEMPT, 0);
            long basis = Math.max(lastSuccess, lastAttempt);
            long delay = WEATHER_TIMER_INTERVAL_MS;
            if (isNetworkConnected() && basis > 0 && now >= basis)
                delay = WEATHER_TIMER_INTERVAL_MS - (now - basis);
            foregroundHandler.postDelayed(periodicWeatherRefresh, Math.max(1000L, delay));
        } catch (Throwable t) { Log.w(TAG, "Could not schedule automatic weather refresh", t); }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        try {
            // Limpa marca de Gaming Mode stale (app morto/reboot): nao retoma sozinho.
            SharedPreferences earlyPrefs = preferences();
            if (earlyPrefs.getBoolean(PREF_GAMING_MODE_ACTIVE, false)) {
                earlyPrefs.edit().putBoolean(PREF_GAMING_MODE_ACTIVE, false).apply();
                gamingModeActive = false;
                setDynP0Gaming(false);
            }
            getWindow().requestFeature(Window.FEATURE_NO_TITLE);
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            setContentView(createHome());
            SharedPreferences prefs = preferences();
            backdrop.setScene(prefs.getInt(PREF_SCENE, AuroraBackdropView.AURORA));
            loadPhotoWallpaper();
            updateClock();
            updateWeatherDisplay(null);
            updateSystemIndicators();
            final View first = findViewById(R.id.tile_smarttube);
            if (first != null) {
                first.post(new Runnable() {
                    @Override public void run() {
                        if (!isIdleScreensaverVisible()) first.requestFocus();
                    }
                });
            }
        } catch (Throwable t) {
            Log.e(TAG, "Could not create the premium home screen; showing safe fallback", t);
            showSafeFallback();
        }
        showJoystickMenuIfRequested(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        showJoystickMenuIfRequested(intent);
    }

    private void showJoystickMenuIfRequested(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(EXTRA_JOYSTICK_CONTROL_MENU, false)) return;
        intent.removeExtra(EXTRA_JOYSTICK_CONTROL_MENU);
        if (isIdleScreensaverVisible()) dismissIdleScreensaver();
        View decor = getWindow() == null ? null : getWindow().getDecorView();
        if (decor == null) return;
        decor.post(new Runnable() {
            @Override public void run() { showJoystickControlMenu(); }
        });
    }

    private void showJoystickControlMenu() {
        if (isFinishing()) return;
        if (joystickControlDialog != null && joystickControlDialog.isShowing()) return;
        final LinearLayout items = new LinearLayout(this);
        items.setOrientation(LinearLayout.VERTICAL);
        items.setPadding(dp(20), dp(8), dp(20), dp(8));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("PhilcoOS • Controle da TV")
                .setView(items)
                .setNegativeButton("Fechar", null)
                .create();
        joystickControlDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface ignored) {
                if (joystickControlDialog == dialog) joystickControlDialog = null;
            }
        });

        addJoystickMenuItem(items, "Ir para Home", true, new Runnable() {
            @Override public void run() { dialog.dismiss(); }
        });
        addJoystickMenuItem(items, "Desligar TV — indisponível", false, null);
        addJoystickMenuItem(items, "Reiniciar TV — indisponível", false, null);

        TextView note = text("O firmware não concedeu ao PhilcoOS uma API de energia validada.",
                13, 0xFFB8C1CE, Typeface.create("sans-serif", Typeface.NORMAL));
        note.setGravity(Gravity.CENTER_VERTICAL);
        note.setPadding(dp(8), dp(10), dp(8), dp(4));
        items.addView(note, new LinearLayout.LayoutParams(-1, -2));

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface ignored) {
                if (items.getChildCount() > 0) {
                    View first = items.getChildAt(0);
                    if (first != null) first.requestFocus();
                }
            }
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams attributes = window.getAttributes();
            attributes.dimAmount = 0.58f;
            window.setAttributes(attributes);
            window.setLayout(dp(480), -2);
        }
    }

    private void addJoystickMenuItem(LinearLayout parent, String label, boolean enabled,
                                     final Runnable action) {
        final TextView item = text(label, 19, enabled ? Color.WHITE : 0xFF777F8B,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(18), 0, dp(18), 0);
        item.setFocusable(enabled);
        item.setEnabled(enabled);
        item.setBackground(joystickMenuRowBackground(false, enabled));
        if (enabled && action != null) {
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { action.run(); }
            });
            item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View view, boolean focused) {
                    item.setBackground(joystickMenuRowBackground(focused, true));
                }
            });
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(58));
        params.topMargin = dp(4);
        params.bottomMargin = dp(4);
        parent.addView(item, params);
    }

    private GradientDrawable joystickMenuRowBackground(boolean focused, boolean enabled) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.RECTANGLE);
        shape.setCornerRadius(dp(12));
        shape.setColor(focused ? 0xFF263B50 : (enabled ? 0xFF252A32 : 0xFF1C2026));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFF50C8E8 : 0x55FFFFFF);
        return shape;
    }

    private View createHome() {
        FrameLayout root = new FrameLayout(this);
        // Root is a plain layout container: if it ever takes focus (it spans the
        // whole window), FocusFinder finds no candidate in any direction and the
        // whole UI goes inert — seen live on the panel on 2026-11-27.
        root.setClipChildren(false);
                        backdrop = new AuroraBackdropView(this);
                root.addView(backdrop, new FrameLayout.LayoutParams(-1, -1));

                LinearLayout content = new LinearLayout(this);
                homeContent = content;
                content.setOrientation(LinearLayout.VERTICAL);
                // Mantem cada elemento de borda dentro da area segura do TV.
                content.setPadding(dp(56), dp(28), dp(48), dp(24));
                content.setClipChildren(false);
                root.addView(content, new FrameLayout.LayoutParams(-1, -1));

                // Dynamic Bar fica no vao livre entre o relogio (ate x=312) e a coluna direita
                // (a partir de x=796). Centralizada na tela, uma manchete longa empurrava a
                // pilula ate x~975 e cobria o botao "Paisagens" (visto na TV em 28/11).
                dynamicBar = createDynamicBar();

        // Pilula centralizada no topo (mock): compacta com no maximo ~350dp, ocupa
        // x~465..815 e deixa livres o relogio (ate 424) e "Paisagens" (a partir de ~836).
        FrameLayout.LayoutParams dynamicBarParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        dynamicBarParams.topMargin = dp(28);
        root.addView(dynamicBar, dynamicBarParams);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.TOP);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setClipChildren(false);
        content.addView(header, new LinearLayout.LayoutParams(-1, 0, 1f));

                                                 // Relogio em painel Liquid Glass estatico: o gradiente e desenhado pelo
                // GradientDrawable (sem blur em tempo real, RenderScript ou alocacao por frame).
                LinearLayout timeBlock = new LinearLayout(this);

                timeBlock.setOrientation(LinearLayout.VERTICAL);
                timeBlock.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
                timeBlock.setFocusable(false);
                timeBlock.setPadding(dp(40), dp(20), dp(22), dp(18));
                timeBlock.setBackgroundDrawable(homeGlassBackground(false, 34));
                // Inclinacao 3D do card de horario: perspectiva com o lado esquerdo
                // mais perto, eixo Y no canto esquerdo. Camera perto o bastante para a
                // difference de altura entre as bordas aparecer.
                timeBlock.setCameraDistance(getResources().getDisplayMetrics().density * 1500f);
                timeBlock.setPivotX(0f);
                timeBlock.setPivotY(dp(108));
                timeBlock.setRotationY(8f);
                // O relogio usa o peso Light (tracio visivel a 100sp); o Thin ficava
                // fino demais ao lado do vidro mais escuro. Sombra um pouco mais densa
                // para destacar o numero sobre qualquer wallpaper.
                clockView = text("00:00", 116, Color.WHITE, TYPE_CLOCK_FACE);


        clockView.setIncludeFontPadding(false);
        clockView.setShadowLayer(dp(4), 0, dp(2), 0x88000000);
        dateView = text("", 28, 0xFFF7FBFF, TYPE_CLOCK_FACE);
                        dateView.setIncludeFontPadding(false);
                dateView.setShadowLayer(dp(1), 0, dp(1), 0x55000000);
                timeBlock.addView(clockView, new LinearLayout.LayoutParams(-1, dp(126)));
                LinearLayout.LayoutParams dateParams = wrap();
                dateParams.topMargin = dp(5);
                timeBlock.addView(dateView, dateParams);
                LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(dp(360), dp(216));
                timeParams.topMargin = dp(106);
                header.addView(timeBlock, timeParams);
                View headerSpacer = new View(this);
                header.addView(headerSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

                LinearLayout right = new LinearLayout(this);
                right.setOrientation(LinearLayout.VERTICAL);
                right.setGravity(Gravity.TOP | Gravity.RIGHT);
                right.setClipChildren(false);
                LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(dp(392), -2);
                rightParams.topMargin = dp(62);
                header.addView(right, rightParams);

                // Atalhos rapidos: uma capsula segmentada unica (identidade nova) em vez de
                // tres pilulas soltas. Cada segmento mantem id, foco e acao.
                LinearLayout controls = new LinearLayout(this);

        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setBackgroundDrawable(barPanel(0x6614262D, 0x33FFFFFF, dp(30), dp(1)));
        controls.setPadding(dp(5), dp(5), dp(5), dp(5));
        controls.setClipChildren(false);
        addActionButton(controls, "Paisagens", TvGlyphView.SCENE, 0xFF70E6CF,
                R.id.shortcut_scenes, new View.OnClickListener() {
                    @Override public void onClick(View v) { showScenePicker(); }
                });
        addActionButton(controls, "Ajustes", TvGlyphView.SETTINGS, 0xFFF0D693,
                R.id.shortcut_settings, new View.OnClickListener() {
                    @Override public void onClick(View v) { showQuickControls(); }
                });
        addActionButton(controls, "Standby", TvGlyphView.STANDBY, 0xFF9CCBFF,
                R.id.shortcut_standby, new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        lastHomeInteraction = SystemClock.elapsedRealtime();
                        showIdleScreensaver(lastHomeInteraction);
                    }
                });
        LinearLayout.LayoutParams controlsParams =
                new LinearLayout.LayoutParams(-2, LinearLayout.LayoutParams.WRAP_CONTENT);
        controlsParams.gravity = Gravity.RIGHT;
        right.addView(controls, controlsParams);

        LinearLayout weather = createWeatherCard();
        LinearLayout.LayoutParams weatherParams = new LinearLayout.LayoutParams(dp(392), dp(150));
        weatherParams.topMargin = dp(16);
        weatherParams.gravity = Gravity.RIGHT;
        right.addView(weather, weatherParams);

        nowPlayingBar = createNowPlayingBar();
        LinearLayout.LayoutParams nowPlayingParams = new LinearLayout.LayoutParams(dp(392), dp(78));
        nowPlayingParams.topMargin = dp(12);
        nowPlayingParams.gravity = Gravity.RIGHT;
        right.addView(nowPlayingBar, nowPlayingParams);

        // Linha de status sempre visivel: Wi-Fi e audio (info que antes so existia
        // escondida dentro da Dynamic Bar expandida).
        LinearLayout statusRow = createStatusRow();
        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(-2, dp(34));
        statusParams.topMargin = dp(10);
        statusParams.gravity = Gravity.RIGHT;
        right.addView(statusRow, statusParams);

        newsStrip = createNewsStrip();
        LinearLayout.LayoutParams newsParams = new LinearLayout.LayoutParams(dp(392), dp(52));
        newsParams.topMargin = dp(8);
        right.addView(newsStrip, newsParams);
        newsStrip.setVisibility(SHOW_NEWS_STRIP ? View.VISIBLE : View.GONE);

        brandView = text("PHILCO  /  ULTRA 777", 13, 0xDDEEF2FF,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        brandView.setAllCaps(true);
        brandView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        brandRow.addView(brandView, wrap());
        LinearLayout.LayoutParams brandParams = new LinearLayout.LayoutParams(-1, -2);
        brandParams.bottomMargin = dp(10);
        content.addView(brandRow, brandParams);
        // Dock centralizado, dentro de uma cápsula translúcida. Lembra o nome do card
        // focado como legenda centralizada logo acima da linha de cards.
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(dp(1040), dp(110));
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(createDock(), dockParams);
        // Indicador decorativo sob o dock. Nao fokavel.
        View homeIndicator = new View(this);
        homeIndicator.setFocusable(false);
        homeIndicator.setBackgroundDrawable(barPanel(0x66FFFFFF, 0, dp(2), 0));
        LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(dp(70), dp(4));
        indicatorParams.gravity = Gravity.CENTER_HORIZONTAL;
        indicatorParams.topMargin = dp(12);
        indicatorParams.bottomMargin = dp(28);
        content.addView(homeIndicator, indicatorParams);

        // Dock so com icones (mock): o nome do atalho focado aparece centralizado
        // logo acima do dock. Overlay no root para nao deslocar o layout vertical
        // (o dock tem altura fixa e o indicador fica colado na borda inferior).
        dockCaptionView = text("", 15, 0xFFFFE3A0, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        dockCaptionView.setSingleLine(true);
        dockCaptionView.setEllipsize(TextUtils.TruncateAt.END);
        dockCaptionView.setGravity(Gravity.CENTER);
        dockCaptionView.setShadowLayer(dp(3), 0, dp(1), 0x99000000);
        // Nome do card do dock com foco, centralizado logo acima da linha de cards.
        dockCaptionView.setVisibility(View.VISIBLE);
        FrameLayout.LayoutParams captionParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        captionParams.bottomMargin = dp(180);
        root.addView(dockCaptionView, captionParams);

        muteOverlay = new MuteOverlayView(this);
        muteOverlay.setVisibility(View.GONE);
        muteOverlay.setContentDescription("Áudio silenciado");
        FrameLayout.LayoutParams muteParams = new FrameLayout.LayoutParams(dp(84), dp(84),
                Gravity.LEFT | Gravity.BOTTOM);
        muteParams.leftMargin = dp(60);
        muteParams.bottomMargin = dp(208);
        root.addView(muteOverlay, muteParams);
        idleScreensaver = createIdleScreensaver();
        idleScreensaver.setVisibility(View.GONE);
        root.addView(idleScreensaver, new FrameLayout.LayoutParams(-1, -1));
        return root;
    }

    private Typeface displayTypeface() {
        if (displayTypeface == null) {
            try { displayTypeface = Typeface.createFromAsset(getAssets(), "fonts/Lato-Medium.ttf"); }
            catch (Throwable t) {
                Log.w(TAG, "Lato display font unavailable; using Android sans-serif-medium", t);
                displayTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            }
        }
        return displayTypeface;
    }

    private ImageView createWifiImage() {
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageResource(R.drawable.philco_wifi_off);
        return icon;
    }

    private FrameLayout createIdleScreensaver() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setFocusable(true);
        overlay.setFocusableInTouchMode(true);
        overlay.setClickable(true);
        // Minimalist standby: translucent backdrop so the wallpaper breathes softly behind the clock.
        GradientDrawable field =
                new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0xBF0B0E15, 0xCF05070B});
        overlay.setBackgroundDrawable(field);

        // Cena de clima do standby: imagem gerada (1280x720) por condicao, com
        // scrim em gradiente por cima para o relogio branco manter contraste.
        // Sem blur em tempo real — so a foto + o gradiente.
        saverBackdropView = new ImageView(this);
        saverBackdropView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        saverBackdropView.setAlpha(1f);
        overlay.addView(saverBackdropView, new FrameLayout.LayoutParams(-1, -1));
        View saverScrim = new View(this);
        saverScrim.setBackgroundDrawable(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x6605080D, 0xB305070B, 0xD905070B}));
        overlay.addView(saverScrim, new FrameLayout.LayoutParams(-1, -1));

        // Centered composition: clock, date, concise weather — calm and uncluttered.
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setClipChildren(false);
        center.setClipToPadding(false);
        saverClockView = text("00:00", 150, TOKEN_TEXT_WHITE,
                TYPE_DISPLAY_THIN);
        saverClockView.setGravity(Gravity.CENTER_HORIZONTAL);
        center.addView(saverClockView, wrap());
        saverDateView = text("", 24, TOKEN_MUTED,
                TYPE_DISPLAY_LIGHT);
        saverDateView.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams date = wrap();
        date.topMargin = dp(8);
        center.addView(saverDateView, date);
        // Cidade do clima em standby: linha discreta em dourado sob a data.
        saverCityView = text("", 15, 0xFFFFE3A0,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        saverCityView.setAllCaps(true);
        saverCityView.setSingleLine(true);
        saverCityView.setEllipsize(TextUtils.TruncateAt.END);
        saverCityView.setGravity(Gravity.CENTER_HORIZONTAL);
        saverCityView.setShadowLayer(dp(2), 0, dp(1), 0x99000000);
        LinearLayout.LayoutParams cityParams = wrap();
        cityParams.topMargin = dp(10);
        center.addView(saverCityView, cityParams);

        LinearLayout weather = new LinearLayout(this);
        weather.setOrientation(LinearLayout.HORIZONTAL);
        weather.setGravity(Gravity.CENTER_VERTICAL);
        saverWeatherGlyph = new ImageView(this);
        saverWeatherGlyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        saverWeatherGlyph.setImageResource(R.drawable.weather_cloud);
        saverWeatherGlyph.setAlpha(0.78f);
        weather.addView(saverWeatherGlyph, new LinearLayout.LayoutParams(dp(24), dp(24)));
        saverTemperatureView = text("--°C", 18, TOKEN_TEXT_WHITE, TYPE_DISPLAY_LIGHT);
        LinearLayout.LayoutParams temperature = wrap();
        temperature.leftMargin = dp(8);
        weather.addView(saverTemperatureView, temperature);
        saverWeatherView = text("", 15, TOKEN_MUTED, TYPE_DISPLAY_LIGHT);
        LinearLayout.LayoutParams condition = wrap();
        condition.leftMargin = dp(8);
        weather.addView(saverWeatherView, condition);
        LinearLayout.LayoutParams weatherParams = wrap();
        weatherParams.topMargin = dp(22);
        center.addView(weather, weatherParams);
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(-2, -2);
        centerParams.gravity = Gravity.CENTER;
        centerParams.bottomMargin = dp(20);
        overlay.addView(center, centerParams);

        // Status is a bare Wi-Fi glyph with real signal levels: information without chrome.
        saverWifiGlyph = new TvGlyphView(this, TvGlyphView.WIFI, TOKEN_TEXT_WHITE);
        saverWifiGlyph.setAlpha(0.55f);
        FrameLayout.LayoutParams wifiParams = new FrameLayout.LayoutParams(dp(20), dp(20),
                Gravity.TOP | Gravity.RIGHT);
        wifiParams.topMargin = dp(36);
        wifiParams.rightMargin = dp(44);
        overlay.addView(saverWifiGlyph, wifiParams);

        saverCountdownView = text("", 14, TOKEN_MUTED, TYPE_DISPLAY_LIGHT);
        saverCountdownView.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams countdownParams = new FrameLayout.LayoutParams(-1, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        countdownParams.bottomMargin = dp(32);
        overlay.addView(saverCountdownView, countdownParams);

        // Now playing, chromeless: centered lines and a hairline progress bar.
        saverNowPlayingBar = new LinearLayout(this);
        saverNowPlayingBar.setOrientation(LinearLayout.VERTICAL);
        saverNowPlayingBar.setGravity(Gravity.CENTER_HORIZONTAL);
        saverNowPlayingBar.setPadding(dp(24), 0, dp(24), 0);
        // MarqueeTextView overrides isFocused() to reliably enable the built-in
        // marquee engine on API 19 (where setSelected(true) alone is often
        // insufficient). It also provides a manual Handler-based scroll as a
        // fallback (enable via setManualMarqueeEnabled(true) if the built-in
        // still does not scroll on a specific device).
        saverNowPlayingTitleView = new MarqueeTextView(this, 17, TOKEN_TEXT_WHITE, TYPE_DISPLAY_LIGHT);
        saverNowPlayingTitleView.setSingleLine(true);
        saverNowPlayingTitleView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        saverNowPlayingTitleView.setMarqueeRepeatLimit(-1);
        saverNowPlayingTitleView.setSelected(true);
        saverNowPlayingTitleView.setFocusable(false);
        saverNowPlayingTitleView.setFocusableInTouchMode(false);
        saverNowPlayingTitleView.setGravity(Gravity.CENTER);
        saverNowPlayingBar.addView(saverNowPlayingTitleView, new LinearLayout.LayoutParams(-2, dp(26)));
        saverNowPlayingArtistView = text("", 14, TOKEN_MUTED, TYPE_DISPLAY_LIGHT);
        saverNowPlayingArtistView.setSingleLine(true);
        saverNowPlayingArtistView.setEllipsize(TextUtils.TruncateAt.END);
        saverNowPlayingArtistView.setGravity(Gravity.CENTER);
        saverNowPlayingBar.addView(saverNowPlayingArtistView, new LinearLayout.LayoutParams(-2, dp(19)));
        saverNowPlayingProgressTrack = new View(this);
        saverNowPlayingProgressTrack.setBackgroundColor(0x24FFFFFF);
        FrameLayout progress = new FrameLayout(this);
        progress.addView(saverNowPlayingProgressTrack,
                new FrameLayout.LayoutParams(-1, dp(2), Gravity.CENTER_VERTICAL));
        saverNowPlayingProgressFill = new View(this);
        saverNowPlayingProgressFill.setBackgroundColor(TOKEN_GOLD);
        FrameLayout.LayoutParams fillParams = new FrameLayout.LayoutParams(0, dp(2), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        progress.addView(saverNowPlayingProgressFill, fillParams);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(240), dp(2));
        progressParams.topMargin = dp(11);
        saverNowPlayingBar.addView(progress, progressParams);
        saverNowPlayingBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams nowPlayingBarParams = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        nowPlayingBarParams.bottomMargin = dp(88);
        overlay.addView(saverNowPlayingBar, nowPlayingBarParams);
        updateIdleScreensaverContent();
        return overlay;
    }

    /**
     * Dynamic Bar v2 — "Command Bar".
     *
     * Vidro teal escuro com icone contextual, titulo + linha de contexto e, quando
     * ha midia, os tres controles de transporte embutidos mais uma barra fina de
     * progresso (ou de volume). A barra inteira e um unico alvo de foco do D-pad:
     * OK pausa/retoma, esquerda/direita trocam faixa (ou manchete) e, ao focar, o
     * painel de detalhes (volume, saida de audio, Wi-Fi) abre como numa Dynamic
     * Island. Sem blur, sem animacao continua e sem alocacao por frame.
     */
    private LinearLayout createDynamicBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setId(R.id.dynamic_bar);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setGravity(Gravity.CENTER_HORIZONTAL);
        bar.setFocusable(true);
        bar.setFocusableInTouchMode(true);
        bar.setClickable(true);
        bar.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        bar.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                dynBarFocused = focused;
                if (focused) expandDynamicBar();
                else collapseDynamicBar();
                updateDynamicBar();
            }
        });
        bar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dynBarPrimaryAction(); }
        });
        bar.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT)
                    return false;
                // Sem midia, esquerda/direita precisam voltar a navegar (a barra
                // nao pode virar armadilha de foco). Com midia, sao o transporte.
                if (!dynHasTrack()) return false;
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                    skipHomeTrack(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT);
                return true;
            }
        });

        dynamicBarCompact = new LinearLayout(this);
        dynamicBarCompact.setOrientation(LinearLayout.VERTICAL);
        dynamicBarCompact.setGravity(Gravity.CENTER_VERTICAL);
        dynamicBarCompact.setPadding(dp(10), dp(8), dp(12), dp(8));
        dynamicBarCompact.setBackgroundDrawable(commandBarBackground(false));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        dynCompactGlyph = new TvGlyphView(this, TvGlyphView.MUSIC, TOKEN_GOLD);
        dynCompactGlyph.setBackgroundDrawable(barPanel(0x26FFFFFF, 0x33FFFFFF, dp(13), dp(1)));
        top.addView(dynCompactGlyph, new LinearLayout.LayoutParams(dp(40), dp(40)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(0, -2, 1f);
        labelsParams.leftMargin = dp(10);
        labelsParams.rightMargin = dp(8);
        top.addView(labels, labelsParams);
        dynCompactLabel = text("", 14, TOKEN_TEXT_WHITE, TYPE_DISPLAY);
        dynCompactLabel.setSingleLine(true);
        dynCompactLabel.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(dynCompactLabel, new LinearLayout.LayoutParams(-1, dp(19)));
        dynCompactSub = text("", 11, 0xCCD9E8EF, TYPE_DISPLAY_LIGHT);
        dynCompactSub.setSingleLine(true);
        dynCompactSub.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(dynCompactSub, new LinearLayout.LayoutParams(-1, dp(15)));

        // Cluster de transporte: indicador + atalhos reais (o foco fica na barra).
        dynTransport = new LinearLayout(this);
        dynTransport.setOrientation(LinearLayout.HORIZONTAL);
        dynTransport.setGravity(Gravity.CENTER_VERTICAL);
        dynTransport.setVisibility(View.GONE);
        dynTransport.addView(transportChip("\u25C0\u25C0"), transportParams(0));
        // Play/pausa e o controle primario: chip claro com glifo escuro.
        dynPlayBtn = transportChip("\u25B6");
        dynPlayBtn.setTextColor(0xFF15242B);
        dynPlayBtn.setBackgroundDrawable(barPanel(0xE6F3F7FA, 0, dp(15), 0));
        dynTransport.addView(dynPlayBtn, transportParams(4));
        dynTransport.addView(transportChip("\u25B6\u25B6"), transportParams(4));
        top.addView(dynTransport, wrap());
        dynamicBarCompact.addView(top, new LinearLayout.LayoutParams(-1, dp(40)));

        dynProgressRow = new FrameLayout(this);
        View track = new View(this);
        track.setBackgroundColor(0x38FFFFFF);
        dynProgressRow.addView(track, new FrameLayout.LayoutParams(-1, dp(3), Gravity.CENTER_VERTICAL));
        dynProgressFill = new View(this);
        dynProgressFill.setBackgroundColor(TOKEN_GOLD);
        dynProgressRow.addView(dynProgressFill,
                new FrameLayout.LayoutParams(0, dp(3), Gravity.LEFT | Gravity.CENTER_VERTICAL));
        dynProgressRow.setVisibility(View.GONE);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(3));
        progressParams.topMargin = dp(7);
        dynamicBarCompact.addView(dynProgressRow, progressParams);
        bar.addView(dynamicBarCompact, new LinearLayout.LayoutParams(dp(430), -2));
        // A pilula fica entre o relogio e a coluna de atalhos da direita.
        bar.setNextFocusLeftId(R.id.dynamic_bar);
        bar.setNextFocusRightId(R.id.shortcut_scenes);
        // Cima sai da barra para a capsula de atalhos; baixo vai para o clima.
        bar.setNextFocusUpId(R.id.shortcut_scenes);
        bar.setNextFocusDownId(R.id.weather_box);

        dynamicBarExpanded = new LinearLayout(this);
        dynamicBarExpanded.setOrientation(LinearLayout.VERTICAL);
        dynamicBarExpanded.setGravity(Gravity.CENTER_HORIZONTAL);
        dynamicBarExpanded.setPadding(dp(20), dp(10), dp(20), dp(10));
        dynamicBarExpanded.setBackgroundDrawable(barPanel(0xEE173039, 0x4DFFFFFF, dp(20), dp(1)));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        dynVolumeGlyphExpanded = new TvGlyphView(this, TvGlyphView.VOLUME, TOKEN_TEXT_WHITE);
        row.addView(dynVolumeGlyphExpanded, new LinearLayout.LayoutParams(dp(18), dp(18)));
        dynVolumeLabel = text("--", 12, TOKEN_TEXT_WHITE, TYPE_DISPLAY);
        LinearLayout.LayoutParams volumeLabel = wrap();
        volumeLabel.leftMargin = dp(7);
        row.addView(dynVolumeLabel, volumeLabel);
        dynVolumeTrack = new View(this);
        dynVolumeTrack.setBackgroundColor(0x2EFFFFFF);
        FrameLayout volumeTrack = new FrameLayout(this);
        volumeTrack.addView(dynVolumeTrack, new FrameLayout.LayoutParams(-1, dp(4), Gravity.CENTER_VERTICAL));
        dynVolumeFill = new View(this);
        dynVolumeFill.setBackgroundColor(TOKEN_GOLD);
        volumeTrack.addView(dynVolumeFill, new FrameLayout.LayoutParams(0, dp(4), Gravity.LEFT | Gravity.CENTER_VERTICAL));
        LinearLayout.LayoutParams volumeTrackParams = new LinearLayout.LayoutParams(dp(64), dp(10));
        volumeTrackParams.leftMargin = dp(8);
        row.addView(volumeTrack, volumeTrackParams);

        row.addView(barDivider());

        dynOutputLabel = text("Alto-falante da TV", 12, 0xFFC9D7DE, TYPE_DISPLAY_LIGHT);
        dynOutputLabel.setSingleLine(true);
        dynOutputLabel.setEllipsize(TextUtils.TruncateAt.END);
        dynOutputLabel.setMaxWidth(dp(96));
        row.addView(dynOutputLabel, wrap());

        row.addView(barDivider());

        dynWifiGlyphExpanded = new TvGlyphView(this, TvGlyphView.WIFI, TOKEN_TEXT_WHITE);
        row.addView(dynWifiGlyphExpanded, new LinearLayout.LayoutParams(dp(18), dp(18)));
        dynWifiLabel = text("Wi-Fi", 12, TOKEN_TEXT_WHITE, TYPE_DISPLAY);
        dynWifiLabel.setSingleLine(true);
        dynWifiLabel.setEllipsize(TextUtils.TruncateAt.END);
        dynWifiLabel.setMaxWidth(dp(96));
        LinearLayout.LayoutParams wifiLabel = wrap();
        wifiLabel.leftMargin = dp(7);
        row.addView(dynWifiLabel, wifiLabel);
        dynamicBarExpanded.addView(row, wrap());

        dynNowLabel = text("", 13, TOKEN_GOLD_LIGHT, TYPE_DISPLAY_LIGHT);
        dynNowLabel.setSingleLine(true);
        dynNowLabel.setEllipsize(TextUtils.TruncateAt.END);
        dynNowLabel.setGravity(Gravity.CENTER);
        dynNowLabel.setMaxWidth(dp(400));
        LinearLayout.LayoutParams nowParams = new LinearLayout.LayoutParams(-2, dp(20));
        nowParams.topMargin = dp(6);
        dynamicBarExpanded.addView(dynNowLabel, nowParams);
        dynamicBarExpanded.setVisibility(View.GONE);
        LinearLayout.LayoutParams expandedParams =
                new LinearLayout.LayoutParams(dp(430), LinearLayout.LayoutParams.WRAP_CONTENT);
        expandedParams.topMargin = dp(6);
        bar.addView(dynamicBarExpanded, expandedParams);
        updateDynamicBar();
        return bar;
    }

    private GradientDrawable commandBarIdleBackground, commandBarFocusedBackground;

    /** Command Bar: vidro teal escuro (alto contraste). Drawables cacheados: a barra
     *  e atualizada a cada segundo durante a reproducao, sem alocar por tick. */
    private GradientDrawable commandBarBackground(boolean focused) {
        if (focused) {
            if (commandBarFocusedBackground == null) commandBarFocusedBackground = buildCommandBarBackground(true);
            return commandBarFocusedBackground;
        }
        if (commandBarIdleBackground == null) commandBarIdleBackground = buildCommandBarBackground(false);
        return commandBarIdleBackground;
    }

    private GradientDrawable buildCommandBarBackground(boolean focused) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xEE1D3841, 0xEE173039});
        shape.setCornerRadius(dp(28));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFFFFFFFF : 0x4DFFFFFF);
        return shape;
    }

    /** Botao de transporte imbutido na Command Bar (30x30, sem foco proprio). */
    private TextView transportChip(String glyph) {
        TextView chip = text(glyph, 10, TOKEN_TEXT_WHITE, TYPE_DISPLAY);
        chip.setGravity(Gravity.CENTER);
        chip.setIncludeFontPadding(false);
        chip.setFocusable(false);
        chip.setClickable(false);
        chip.setBackgroundDrawable(barPanel(0x30FFFFFF, 0x40FFFFFF, dp(15), dp(1)));
        return chip;
    }

    private LinearLayout.LayoutParams transportParams(int leftMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(30), dp(30));
        params.leftMargin = dp(leftMargin);
        return params;
    }

    /** OK na barra: controla a musica; sem musica, gira manchetes; senao abre detalhes. */
    private void dynBarPrimaryAction() {
        if (dynHasTrack()) { toggleHomePlayback(); return; }
        if (newsSnapshot != null && newsSnapshot.hasTitles()) {
            cycleNewsManually(true);
            expandDynamicBar();
            return;
        }
        expandDynamicBar();
    }

    private void cycleNewsManually(boolean next) {
        if (newsSnapshot == null || !newsSnapshot.hasTitles()) return;
        int n = newsSnapshot.titles.size();
        if (n <= 1) { updateDynamicBar(); return; }
        newsIndex = next ? (newsIndex + 1) % n : (newsIndex - 1 + n) % n;
        renderNews();
        updateDynamicBar();
    }

    /** mm:ss da Command Bar (sem alocacao por frame: chamado so na atualizacao). */
    private String formatPlaybackTime(long ms) {
        long totalSeconds = Math.max(0L, ms) / 1000L;
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return minutes + ":" + (seconds < 10 ? "0" : "") + seconds;
    }

    private int playbackPercent(PlaybackState state) {
        if (state == null || state.durationMs <= 0L) return 0;
        long percent = state.positionMs * 100L / state.durationMs;
        return (int)Math.max(0L, Math.min(100L, percent));
    }

    private boolean dynHasTrack() {
        PlaybackState state = PlayerStateRepository.get().getState();
        return state != null && state.track != null
                && (state.status == PlaybackState.Status.PLAYING
                || state.status == PlaybackState.Status.PAUSED);
    }

    private GradientDrawable barPanel(int fill, int stroke, int radius, int strokeWidth) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(radius);
        shape.setStroke(strokeWidth, stroke);
        return shape;
    }

    private View barDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(0x24FFFFFF);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(1), dp(22));
        dividerParams.leftMargin = dp(9);
        dividerParams.rightMargin = dp(9);
        divider.setLayoutParams(dividerParams);
        return divider;
    }

    private void expandDynamicBar() {
        if (dynamicBar == null || isIdleScreensaverVisible()) return;
        foregroundHandler.removeCallbacks(dynamicBarHide);
        if (!dynamicBarExpandedVisible) {
            dynamicBarExpandedVisible = true;
            lastDynVolumeWidth = -1;
            // A pilula compacta continua visivel (com os controles de midia); o
            // painel de detalhes abre logo abaixo, como uma Dynamic Island.
            dynamicBarExpanded.setVisibility(View.VISIBLE);
            dynamicBarExpanded.setAlpha(0f);
            dynamicBarExpanded.setTranslationY(-dp(6));
            dynamicBarExpanded.animate().cancel();
            dynamicBarExpanded.animate().alpha(1f).translationY(0f).setDuration(160L).start();
        }
        updateDynamicBar();
        // Com foco, o painel fica aberto ate o usuario sair da barra.
        if (!dynamicBar.hasFocus()) foregroundHandler.postDelayed(dynamicBarHide, 3200L);
    }

    private void collapseDynamicBar() {
        if (dynamicBar == null || !dynamicBarExpandedVisible) return;
        dynamicBarExpandedVisible = false;
        dynamicBar.animate().cancel();
        dynamicBarExpanded.animate().cancel();
        dynamicBarExpanded.animate().alpha(0f).translationY(-dp(6)).setDuration(150L)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (dynamicBarExpanded == null) return;
                        dynamicBarExpanded.setAlpha(1f);
                        dynamicBarExpanded.setTranslationY(0f);
                        dynamicBarExpanded.setVisibility(View.GONE);
                        updateDynamicBar();
                    }
                }).start();
    }

    private String audioOutputLabel() {
        try {
            AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
            if (audio == null) return "Alto-falante";
            if (audio.isBluetoothA2dpOn()) return "Bluetooth";
            if (audio.isWiredHeadsetOn()) return "Fone de ouvido";
            return "Alto-falante da TV";
        } catch (Throwable t) {
            return "Alto-falante";
        }
    }

    private void updateDynamicBar() {
        if (dynamicBar == null) return;
        PlaybackState state = lastPlaybackState != null ? lastPlaybackState
                : PlayerStateRepository.get().getState();
        boolean hasTrack = state != null && state.track != null
                && (state.status == PlaybackState.Status.PLAYING || state.status == PlaybackState.Status.PAUSED);
        boolean playing = hasTrack && state.status == PlaybackState.Status.PLAYING;
        int bars = wifiSignal == null ? 0 : (wifiSignal.connected ? Math.max(1, wifiSignal.bars) : 0);
        int wifiTint = wifiSignal == null ? 0xFFB9C1CD : wifiStateColor(wifiSignal);
        String wifiText = wifiSignal != null && wifiSignal.connected
                ? (TextUtils.isEmpty(lastWifiSsid) ? "Wi-Fi" : lastWifiSsid)
                : "Offline";
        boolean silent = lastVolumeMuted || lastVolumePercent == 0;
        int volumeLevel = silent ? 0 : (lastVolumePercent <= 50 ? 2 : 4);
        String output = audioOutputLabel();

        if (dynCompactGlyph != null && dynCompactLabel != null) {
            int priority = dynGetPriority();
            long now = SystemClock.elapsedRealtime();
            boolean p1Music = dynP1MusicExpireMs > now;
            boolean p1Volume = dynP1VolumeExpireMs > now;
            boolean p1News = dynP1NewsExpireMs > now;

            String trackTitle = hasTrack && !TextUtils.isEmpty(state.track.title)
                    ? state.track.title : "Música";
            String trackArtist = hasTrack && !TextUtils.isEmpty(state.track.artist) ? state.track.artist : "";
            String wifiSub = wifiSignal != null && wifiSignal.connected
                    ? "Wi-Fi " + (TextUtils.isEmpty(lastWifiSsid) ? "conectado" : lastWifiSsid)
                        + " \u00B7 " + wifiSignal.bars + "/4"
                    : "Sem Wi-Fi";
            String audioSub = (silent ? "Mudo" : "Áudio " + Math.max(0, lastVolumePercent) + "%")
                    + " \u00B7 " + output;
            String headline = newsSnapshot != null && newsSnapshot.hasTitles()
                    ? newsSnapshot.titles.get(newsIndex < 0 ? 0 : (newsIndex % newsSnapshot.titles.size()))
                    : "";
            int newsTotal = newsSnapshot == null ? 0 : newsSnapshot.titles.size();
            String source = brandView != null ? brandView.getText().toString() : "";
            int dot = source.lastIndexOf('·');
            String activeSource = dot >= 0 && dot + 1 < source.length()
                    ? source.substring(dot + 1).trim() : "PhilcoOS";

            int accent = TOKEN_GOLD;
            int glyphType = TvGlyphView.MUSIC;
            String title;
            String sub;
            boolean showTransport = false;
            boolean showProgress = false;
            int progressPercent = 0;
            boolean dimTitle = false;

            if (priority == 0 && (dynP0Muted || dynP0WifiOff || dynP0Gaming || dynP0Transfer || dynP0Remote)) {
                // P0: estado persistente. A midia continua controlavel quando existe.
                if (dynP0Muted) {
                    glyphType = TvGlyphView.VOLUME; accent = TOKEN_GOLD_LIGHT;
                    title = "Áudio silenciado"; sub = output + " \u00B7 pressione VOL+";
                } else if (dynP0WifiOff) {
                    glyphType = TvGlyphView.WIFI; accent = 0xFFFF8A80;
                    title = "Sem conexão Wi-Fi"; sub = "Clima e notícias em cache";
                } else if (dynP0Gaming) {
                    glyphType = TvGlyphView.GAMING; accent = 0xFFB18CFF;
                    title = "GAMING \u00B7 Moonlight"; sub = "Modo jogo ativo \u00B7 OK abre detalhes";
                } else if (dynP0Transfer) {
                    glyphType = TvGlyphView.WIFI; accent = TOKEN_CYAN;
                    title = "Transferência Wi-Fi ativa"; sub = "Enviando arquivos para a TV";
                } else {
                    glyphType = TvGlyphView.APPS; accent = TOKEN_GOLD;
                    title = "Central remota";
                    sub = dynRemotePin == null ? "Ativa na rede local" : "PIN " + dynRemotePin + " \u00B7 na TV";
                }
                if (hasTrack) {
                    showTransport = true;
                    showProgress = true;
                    progressPercent = playbackPercent(state);
                    sub = trackArtist.length() > 0 ? trackArtist : (playing ? "tocando" : "pausada");
                }
            } else if (priority == 1 && p1Volume) {
                glyphType = TvGlyphView.VOLUME; accent = TOKEN_GOLD;
                title = "Volume " + Math.max(0, lastVolumePercent) + "%";
                sub = audioSub;
                showProgress = true;
                progressPercent = Math.max(0, Math.min(100, lastVolumePercent));
            } else if ((priority == 1 && p1Music && hasTrack) || (priority == 2 && hasTrack)) {
                glyphType = TvGlyphView.MUSIC;
                accent = playing ? TOKEN_GOLD : 0xFFB8C2D1;
                title = trackTitle;
                String timing = state.durationMs > 0
                        ? " \u00B7 " + formatPlaybackTime(state.positionMs) + " / " + formatPlaybackTime(state.durationMs)
                        : "";
                sub = (trackArtist.length() > 0 ? trackArtist + " \u00B7 " : "")
                        + (playing ? "tocando" : "pausada") + timing;
                showTransport = true;
                showProgress = true;
                progressPercent = playbackPercent(state);
                dimTitle = !playing;
            } else if (newsSnapshot != null && newsSnapshot.hasTitles()) {
                glyphType = TvGlyphView.NEWS; accent = TOKEN_CYAN;
                title = headline;
                // Sem midia, esquerda/direita navegam a Home; OK avanca a manchete.
                sub = "Manchetes " + (newsTotal > 1 ? (Math.max(0, newsIndex) % newsTotal + 1) + "/" + newsTotal + " " : "")
                        + "\u00B7 OK pr\u00F3xima \u00B7 \u25BC clima";
                dimTitle = priority == 2;
            } else {
                glyphType = TvGlyphView.WIFI;
                accent = wifiSignal != null && wifiSignal.connected ? TOKEN_CYAN : 0xFFFF8A80;
                title = activeSource + " \u00B7 " + output;
                sub = wifiSub + " \u00B7 " + (silent ? "mudo" : "áudio " + Math.max(0, lastVolumePercent) + "%");
                dimTitle = true;
            }

            dynCompactGlyph.setType(glyphType);
            dynCompactGlyph.setColor(accent);
            dynCompactLabel.setText(title);
            dynCompactLabel.setTextColor(dimTitle ? 0xFFD7E3EA : TOKEN_TEXT_WHITE);
            if (dynCompactSub != null) dynCompactSub.setText(sub);
            if (dynTransport != null) dynTransport.setVisibility(showTransport ? View.VISIBLE : View.GONE);
            if (dynPlayBtn != null) dynPlayBtn.setText(playing ? "II" : "\u25B6");
            if (dynProgressRow != null) {
                dynProgressRow.setVisibility(showProgress ? View.VISIBLE : View.GONE);
                if (showProgress) {
                    int trackWidth = dynProgressRow.getWidth();
                    if (trackWidth > 0) {
                        int target = (int)(trackWidth * Math.max(0, Math.min(100, progressPercent)) / 100f);
                        FrameLayout.LayoutParams params =
                                (FrameLayout.LayoutParams)dynProgressFill.getLayoutParams();
                        if (params.width != target) {
                            params.width = target;
                            dynProgressFill.setLayoutParams(params);
                        }
                    }
                }
            }
            if (dynamicBarCompact != null)
                dynamicBarCompact.setBackgroundDrawable(commandBarBackground(dynBarFocused));
            dynamicBar.setContentDescription(title + ". " + sub
                    + ". OK controla, esquerda e direita trocam, descer vai para o clima.");
        }
        if (!dynamicBarExpandedVisible) return;

        if (dynWifiGlyphExpanded != null) { dynWifiGlyphExpanded.setLevel(bars); dynWifiGlyphExpanded.setColor(wifiTint); }
        if (dynVolumeGlyphExpanded != null) { dynVolumeGlyphExpanded.setLevel(volumeLevel); dynVolumeGlyphExpanded.setMuted(silent); }
        if (dynWifiLabel != null) {
            dynWifiLabel.setText(wifiText + (wifiSignal != null && wifiSignal.connected
                    ? " · " + wifiSignal.bars + "/4" : ""));
            dynWifiLabel.setTextColor(wifiTint);
        }
        if (dynVolumeLabel != null) {
            dynVolumeLabel.setText(lastVolumeMuted ? "Mudo" : Math.max(0, lastVolumePercent) + "%");
        }
        if (dynOutputLabel != null) dynOutputLabel.setText(output);
        if (dynNowLabel != null) {
            String detail = "";
            if (hasTrack) {
                detail = "♫  " + (TextUtils.isEmpty(state.track.title) ? "Música" : state.track.title);
                if (state.durationMs > 0L) {
                    long remaining = Math.max(0L, state.durationMs - state.positionMs);
                    detail += "  ·  " + formatPlaybackTime(state.positionMs) + " / "
                            + formatPlaybackTime(state.durationMs)
                            + "  ·  restam " + formatPlaybackTime(remaining);
                } else {
                    detail += "  ·  " + (playing ? "tocando" : "pausada");
                }
            }
            dynNowLabel.setText(detail);
            dynNowLabel.setVisibility(hasTrack ? View.VISIBLE : View.GONE);
        }
        if (dynVolumeFill != null && dynVolumeTrack != null) {
            int trackWidth = dynVolumeTrack.getWidth();
            if (trackWidth > 0) {
                int targetWidth = (int)(trackWidth * Math.max(0, Math.min(100, lastVolumePercent)) / 100f);
                if (targetWidth != lastDynVolumeWidth) {
                    lastDynVolumeWidth = targetWidth;
                    FrameLayout.LayoutParams params =
                            (FrameLayout.LayoutParams)dynVolumeFill.getLayoutParams();
                    params.width = targetWidth;
                    dynVolumeFill.setLayoutParams(params);
                }
            }
        }
    }

    // ── Etapa 2: arbitragem de prioridades P0/P1/P2 ──
    private int dynGetPriority() {
        if (dynP0Muted || dynP0WifiOff || dynP0Gaming || dynP0Transfer || dynP0Remote) return 0;
        long now = SystemClock.elapsedRealtime();
        if (dynP1MusicExpireMs > now || dynP1VolumeExpireMs > now || dynP1NewsExpireMs > now) return 1;
        return 2;
    }

    public void setDynP0Muted(boolean on) {
        if (dynP0Muted == on) return;
        dynP0Muted = on;
        updateDynamicBar();
    }

    public void setDynP0WifiOff(boolean on) {
        if (dynP0WifiOff == on) return;
        dynP0WifiOff = on;
        updateDynamicBar();
    }

    public void setDynP0Gaming(boolean on) {
        if (dynP0Gaming == on) return;
        dynP0Gaming = on;
        updateDynamicBar();
    }

    public void setDynP0Transfer(boolean on) {
        if (dynP0Transfer == on) return;
        dynP0Transfer = on;
        updateDynamicBar();
    }

    private void setDynP0Remote(boolean on) {
        dynP0Remote = on;
        updateDynamicBar();
    }

    public void setDynP1Music(long expireMs) {
        dynP1MusicExpireMs = expireMs;
        updateDynamicBar();
    }

    public void setDynP1Volume(long expireMs) {
        dynP1VolumeExpireMs = expireMs;
        updateDynamicBar();
    }

    private boolean isIdleScreensaverVisible() {
        return idleScreensaver != null && idleScreensaver.getVisibility() == View.VISIBLE;
    }

    private void showIdleScreensaver(long now) {
        if (idleScreensaver == null || backdrop == null || isIdleScreensaverVisible()) return;
        homeSceneBeforeSaver = backdrop.getScene();
        View currentFocus = getCurrentFocus();
        if (currentFocus != null && currentFocus.getId() != View.NO_ID) focusBeforeSaver = currentFocus.getId();
        preferences().edit().putInt(PREF_SAVER_SCENE, homeSceneBeforeSaver).apply();
        lastSaverRotation = now;
        saverStartElapsed = now;
        saverStandbyRequested = false;
        saverStandbyUnavailable = false;
        saverStandbyDeferredByMusic = false;
        saverTransitioning = false;
        saverCountdownView.setVisibility(View.GONE);
        Typeface saverFace = displayTypeface();
        saverClockView.setTypeface(saverFace);
        saverDateView.setTypeface(saverFace);
        if (homeContent != null) homeContent.setVisibility(View.GONE);
        // The Dynamic Bar belongs to the active Home, not to the standby clock.
        if (dynamicBar != null) dynamicBar.setVisibility(View.GONE);
        updateMuteOverlay(false);
        idleScreensaver.animate().cancel();
        idleScreensaver.setAlpha(0f);
        idleScreensaver.setVisibility(View.VISIBLE);
        idleScreensaver.bringToFront();
        updateIdleScreensaverContent();
        idleScreensaver.requestFocus();
        idleScreensaver.animate().alpha(1f).setDuration(420L).start();
        Log.i(TAG, "Idle screensaver shown after five minutes on Home");
    }

    private void rotateIdleWallpaper(long now) {
        if (backdrop == null) return;
        int last = preferences().getInt(PREF_SAVER_SCENE, -1);
        int next = (last + 1) % (AuroraBackdropView.FOREST + 1);
        if (next == backdrop.getScene()) next = (next + 1) % (AuroraBackdropView.FOREST + 1);
        preferences().edit().putInt(PREF_SAVER_SCENE, next).apply();
        backdrop.setScene(next);
        lastSaverRotation = now;
        if (isIdleScreensaverVisible()) Log.i(TAG, "Idle screensaver landscape changed to scene " + next);
    }

    private void dismissIdleScreensaver() {
        // Stop the now-playing progress tick, manual marquee fallback, and any
        // pending bar animation.
        foregroundHandler.removeCallbacks(saverPlaybackProgressTick);
        if (saverNowPlayingTitleView instanceof MarqueeTextView) {
            ((MarqueeTextView) saverNowPlayingTitleView).stopManualMarquee();
        }
        if (saverNowPlayingBar != null) {
            saverNowPlayingBar.animate().cancel();
            // cancel() does not fire withEndAction, so reset state manually.
            saverNowPlayingHiding = false;
            saverNowPlayingBar.setAlpha(1f);
            saverNowPlayingBar.setVisibility(View.GONE);
        }
        if (idleScreensaver == null || idleScreensaver.getVisibility() != View.VISIBLE || saverTransitioning) return;
        saverTransitioning = true;
        idleScreensaver.animate().cancel();
        idleScreensaver.animate().alpha(0f).setDuration(360L).start();
        foregroundHandler.postDelayed(new Runnable() {
            @Override public void run() { finishDismissIdleScreensaver(); }
        }, 380L);
    }

    private void finishDismissIdleScreensaver() {
        if (idleScreensaver == null) return;
        idleScreensaver.animate().cancel();
        idleScreensaver.setAlpha(1f);
        idleScreensaver.setVisibility(View.GONE);
        if (homeContent != null) homeContent.setVisibility(View.VISIBLE);
        if (dynamicBar != null) {
            dynamicBar.setAlpha(1f);
            dynamicBar.setScaleY(1f);
            dynamicBar.setVisibility(View.VISIBLE);
        }
        if (backdrop != null && homeSceneBeforeSaver >= 0) backdrop.setScene(homeSceneBeforeSaver);
        homeSceneBeforeSaver = -1;
        saverTransitioning = false;
        saverStandbyRequested = false;
        saverStandbyUnavailable = false;
        saverCountdownView.setVisibility(View.GONE);
        // D-pad input is consumed by dispatchKeyEvent while the saver is visible,
        // so Activity.onUserInteraction() is not reliable on this Android TV build.
        // Reset idle here to prevent the monitor from immediately dimming again.
        lastHomeInteraction = SystemClock.elapsedRealtime();
        scheduleHomeIdleMonitor();
        restoreBacklightAfterIdle();
        updateMuteOverlay(volumeGlyph != null && volumeGlyph.isMuted());
        View focus = findViewById(focusBeforeSaver);
        if (focus == null) focus = findViewById(R.id.tile_smarttube);
        if (focus != null) focus.requestFocus();
        Log.i(TAG, "Idle screensaver dismissed by user activity");
    }

    private void updateIdleScreensaverContent() {
        if (saverClockView == null || !isIdleScreensaverVisible()) return;
        if (clockView != null) saverClockView.setText(clockView.getText());
        if (temperatureView != null) saverTemperatureView.setText(temperatureView.getText());
        if (weatherDescriptionView != null) {
            String condition = weatherDescriptionView.getText().toString();
            if (condition.indexOf("Buscando") >= 0 || condition.indexOf("Sem dados") >= 0
                    || condition.indexOf("Último dado") >= 0) {
                saverWeatherView.setText("");
            } else {
                saverWeatherView.setText(condition);
            }
        }
        if (saverWeatherGlyph != null)
            applyWeatherGlyph(saverWeatherGlyph, getCurrentWeatherCode(), isNightNow());
        if (saverCityView != null) {
            String city = cityView != null && cityView.getText().length() > 0
                    ? cityView.getText().toString()
                    : preferences().getString(PREF_CITY, DEFAULT_CITY);
            saverCityView.setText(city);
        }
        applySaverWeatherScene();
        applyWifiSignalToViews();
        updateSaverNowPlaying(PlayerStateRepository.get().getState());
    }

    /**
     * Escolhe a cena do standby pela condicao atual do clima (imagens geradas
     * 1280x720 em drawable-nodpi). Só troca o recurso quando muda de fato.
     */
    private void applySaverWeatherScene() {
        if (saverBackdropView == null) return;
        int code = getCurrentWeatherCode();
        boolean night = isNightNow();
        int res;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            res = R.drawable.weather_scene_snow;
        } else if (code >= 95) {
            res = R.drawable.weather_scene_storm;
        } else if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            res = R.drawable.weather_scene_rain;
        } else if (code == 45 || code == 48) {
            res = night ? R.drawable.weather_scene_night : R.drawable.weather_scene_partly;
        } else if (code == 0) {
            res = night ? R.drawable.weather_scene_night : R.drawable.weather_scene_sunny;
        } else if (code < 0) {
            res = night ? R.drawable.weather_scene_night : R.drawable.weather_scene_partly;
        } else {
            res = night ? R.drawable.weather_scene_night : R.drawable.weather_scene_partly;
        }
        if (res != saverSceneRes) {
            saverSceneRes = res;
            // RGB_565 + uma unica cena viva: 720p custa ~1,8 MB de bitmap, o
            // mesmo caminho ja usado pelo wallpaper de foto da TV.
            android.graphics.Bitmap bmp = decodeSceneBitmap(res);
            if (bmp == null) return;
            android.graphics.Bitmap previous = saverSceneBitmap;
            saverSceneBitmap = bmp;
            saverBackdropView.setImageBitmap(bmp);
            if (previous != null && previous != bmp && !previous.isRecycled()) previous.recycle();
        }
    }

    private android.graphics.Bitmap decodeSceneBitmap(int res) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
            opts.inDither = true;
            return BitmapFactory.decodeResource(getResources(), res, opts);
        } catch (Throwable t) {
            Log.w(TAG, "Could not decode standby weather scene", t);
            return null;
        }
    }

    private void updateSaverNowPlaying(PlaybackState state) {
        if (saverNowPlayingBar == null) return;
        boolean visible = isIdleScreensaverVisible();
        boolean active = visible && state != null && state.track != null
                && (state.status == PlaybackState.Status.PLAYING || state.status == PlaybackState.Status.PAUSED);
        if (active) {
            saverNowPlayingTitleView.setText(state.track.title);
            // Kick the manual marquee fallback (no-op unless enabled).
            if (saverNowPlayingTitleView instanceof MarqueeTextView) {
                ((MarqueeTextView) saverNowPlayingTitleView).startManualMarqueeIfNeeded();
            }
            saverNowPlayingArtistView.setText(state.track.artist + (state.status == PlaybackState.Status.PLAYING
                    ? "  ·  Tocando" : "  ·  Pausada"));
            updateSaverProgress(state);
            showSaverNowPlayingBar();
            foregroundHandler.removeCallbacks(saverPlaybackProgressTick);
            if (state.status == PlaybackState.Status.PLAYING) {
                foregroundHandler.post(saverPlaybackProgressTick);
            }
        } else {
            hideSaverNowPlayingBar();
            foregroundHandler.removeCallbacks(saverPlaybackProgressTick);
        }
    }

    /**
     * Updates only the hairline progress bar fill width, without touching
     * the title/artist text. Called by both the full update and the periodic
     * tick so the bar advances smoothly during playback.
     */
    private void updateSaverProgress(PlaybackState state) {
        if (saverNowPlayingProgressTrack == null || state == null) return;
        final int duration = state.durationMs;
        final int position = state.positionMs;
        saverNowPlayingProgressTrack.post(new Runnable() {
            @Override public void run() {
                int width = saverNowPlayingProgressTrack.getWidth();
                int fill = duration <= 0 ? 0 : (int)((long)width * Math.min(position, duration) / duration);
                FrameLayout.LayoutParams params = (FrameLayout.LayoutParams)saverNowPlayingProgressFill.getLayoutParams();
                params.width = fill;
                saverNowPlayingProgressFill.setLayoutParams(params);
            }
        });
    }

    /** Smooth fade-in for the now-playing bar (avoids abrupt pop-in).
     *  Idempotent: cancels any in-flight hide, resets alpha, and only skips
     *  when the bar is already fully visible (alpha ~1) with no pending hide. */
    private void showSaverNowPlayingBar() {
        if (saverNowPlayingBar == null) return;
        // Cancel any running animation first so we never stack fades.
        saverNowPlayingBar.animate().cancel();
        saverNowPlayingHiding = false;
        // If already visible and fully opaque, nothing to do.
        if (saverNowPlayingBar.getVisibility() == View.VISIBLE
                && saverNowPlayingBar.getAlpha() >= 0.99f) {
            return;
        }
        saverNowPlayingBar.setAlpha(0f);
        saverNowPlayingBar.setVisibility(View.VISIBLE);
        saverNowPlayingBar.animate().alpha(1f).setDuration(250L).start();
    }

    /** Smooth fade-out for the now-playing bar (avoids abrupt pop-out).
     *  Idempotent: cancels any in-flight show, and no-ops when already hidden. */
    private void hideSaverNowPlayingBar() {
        // Stop manual marquee fallback if active.
        if (saverNowPlayingTitleView instanceof MarqueeTextView) {
            ((MarqueeTextView) saverNowPlayingTitleView).stopManualMarquee();
        }
        if (saverNowPlayingBar == null) return;
        // If already fully hidden, nothing to do.
        if (saverNowPlayingBar.getVisibility() != View.VISIBLE) {
            saverNowPlayingHiding = false;
            return;
        }
        // If a hide is already in flight, don't restart it.
        if (saverNowPlayingHiding) return;
        saverNowPlayingHiding = true;
        saverNowPlayingBar.animate().cancel();
        saverNowPlayingBar.animate().alpha(0f).setDuration(200L).withEndAction(new Runnable() {
            @Override public void run() {
                if (saverNowPlayingBar != null) {
                    saverNowPlayingBar.setVisibility(View.GONE);
                    saverNowPlayingBar.setAlpha(1f);
                }
                saverNowPlayingHiding = false;
            }
        }).start();
    }

    private int getCurrentWeatherCode() { return preferences().getInt(PREF_CODE, -1); }
    private int getCurrentWifiLevel() { return wifiSignal == null ? -1 : wifiSignal.bars; }
    private int getCurrentVolumeLevel() { return volumeGlyph == null ? 0 : volumeGlyph.getLevel(); }
    private boolean isCurrentVolumeMuted() { return volumeGlyph != null && volumeGlyph.isMuted(); }

    private void setBacklightForIdle(final int target, final int stage) {
        if (stage <= saverBacklightStage) return;
        saverBacklightStage = stage;
        ensureQuickControlWorker();
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    Object tvManager = getSystemService("tv");
                    SharedPreferences prefs = preferences();
                    int original = saverOriginalBacklight;
                    if (original < 0) original = prefs.getInt(PREF_SAVER_BACKLIGHT_ORIGINAL, -1);
                    if (original < 0) original = readRealtekValue(tvManager, "getBacklight");
                    if (original < 0 || original > 100) throw new IllegalStateException("Invalid original backlight " + original);
                    if (!prefs.contains(PREF_SAVER_BACKLIGHT_ORIGINAL)
                            && !prefs.edit().putInt(PREF_SAVER_BACKLIGHT_ORIGINAL, original).commit())
                        throw new IllegalStateException("Could not persist original backlight before dimming");
                    saverOriginalBacklight = original;
                    writeRealtekValue(tvManager, "setBacklight", target);
                    int actual = readRealtekValue(tvManager, "getBacklight");
                    if (actual != target) throw new IllegalStateException("Backlight readback " + actual + " != " + target);
                    saverBacklightDimmed = true;
                    Log.i(TAG, "Idle screensaver backlight stage " + stage + ": " + original + " -> " + actual);
                } catch (Throwable t) {
                    if (saverBacklightStage == stage) saverBacklightStage = stage - 1;
                    Log.w(TAG, "Could not reduce backlight for idle screensaver", t);
                }
            }
        });
    }

    private void restoreBacklightAfterIdle() {
        if (!saverBacklightDimmed && saverOriginalBacklight < 0
                && preferences().getInt(PREF_SAVER_BACKLIGHT_ORIGINAL, -1) < 0) return;
        saverBacklightDimmed = false;
        saverBacklightStage = 0;
        ensureQuickControlWorker();
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    int original = saverOriginalBacklight;
                    SharedPreferences prefs = preferences();
                    if (original < 0) original = prefs.getInt(PREF_SAVER_BACKLIGHT_ORIGINAL, -1);
                    if (original < 0) return;
                    Object tvManager = getSystemService("tv");
                    writeRealtekValue(tvManager, "setBacklight", original);
                    int actual = readRealtekValue(tvManager, "getBacklight");
                    if (actual != original) throw new IllegalStateException("Backlight restore readback " + actual + " != " + original);
                    if (!prefs.edit().remove(PREF_SAVER_BACKLIGHT_ORIGINAL).commit())
                        throw new IllegalStateException("Could not clear restored backlight recovery value");
                    saverOriginalBacklight = -1;
                    Log.i(TAG, "Idle screensaver restored backlight to " + actual);
                } catch (Throwable t) { Log.w(TAG, "Could not restore original backlight", t); }
            }
        });
    }

    /**
     * Fim do ciclo de inatividade: mantém a tela ambiente e o sistema acordados.
     *
     * O standby elétrico via TvManager.standBy() foi removido de propósito:
     * nesta firmware ele colocava a TV num estado em que o botão/joystick de
     * energia não a acordava (só voltava tirando da tomada). O brilho já está
     * no mínimo desde os 30 min; o usuário continua podendo desligar pela tecla
     * física do controle, que é o caminho de energia do firmware.
     */
    private void requestIdleRest() {
        saverStandbyRequested = true;
        saverCountdownView.setVisibility(View.GONE);
        Log.i(TAG, "Idle deadline reached: screensaver kept alive; vendor standby disabled for wake safety");
    }

    private void scheduleHomeIdleMonitor() {
        foregroundHandler.removeCallbacks(homeIdleMonitor);
        if (homeActive) foregroundHandler.postDelayed(homeIdleMonitor, 15000L);
    }

    /**
     * Card de clima (identidade nova): icone grande a esquerda, cidade + chip de
     * atualizacao, condicao, temperatura grande e chips de maxima/minima, com o
     * credito do provedor no rodape. Tudo em vidro teal, texto branco de alto
     * contraste e sem blur em tempo real.
     */
    private LinearLayout createWeatherCard() {
        LinearLayout card = new LinearLayout(this);
        weatherCard = card;
        card.setId(R.id.weather_box);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(12));
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setContentDescription("Clima atual. OK atualiza; pressione e segure para trocar a cidade.");
        card.setBackgroundDrawable(weatherGlassBackground(false));
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                view.setBackgroundDrawable(weatherGlassBackground(focused));
            }
        });
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refreshWeather(true, true); }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { askForCity(); return true; }
        });

        LinearLayout iconColumn = new LinearLayout(this);
        iconColumn.setOrientation(LinearLayout.VERTICAL);
        iconColumn.setGravity(Gravity.CENTER);
        weatherGlyph = new ImageView(this);
        weatherGlyph.setScaleType(ImageView.ScaleType.FIT_CENTER);
        weatherGlyph.setImageResource(R.drawable.weather_cloud);
        iconColumn.addView(weatherGlyph, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout.LayoutParams iconColumnParams = new LinearLayout.LayoutParams(dp(72), -1);
        iconColumnParams.rightMargin = dp(12);
        card.addView(iconColumn, iconColumnParams);

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout cityRow = new LinearLayout(this);
        cityRow.setGravity(Gravity.CENTER_VERTICAL);
        cityView = text(DEFAULT_CITY, 16, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cityView.setSingleLine(true);
        cityView.setEllipsize(TextUtils.TruncateAt.END);
        cityView.setShadowLayer(dp(2), 0, dp(1), 0x55000000);
        cityRow.addView(cityView, new LinearLayout.LayoutParams(0, dp(21), 1f));
        weatherUpdatedView = text("--:--", 10, 0xFFEAF5FB,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        weatherUpdatedView.setSingleLine(true);
        weatherUpdatedView.setIncludeFontPadding(false);
        weatherUpdatedView.setGravity(Gravity.CENTER);
        weatherUpdatedView.setPadding(dp(6), dp(2), dp(6), dp(2));
        weatherUpdatedView.setBackgroundDrawable(barPanel(0x2EFFFFFF, 0x44FFFFFF, dp(8), dp(1)));
        LinearLayout.LayoutParams updatedParams = new LinearLayout.LayoutParams(dp(96), dp(21));
        updatedParams.leftMargin = dp(6);
        cityRow.addView(weatherUpdatedView, updatedParams);
        info.addView(cityRow, new LinearLayout.LayoutParams(-1, dp(21)));

        weatherDescriptionView = text("Buscando previsão…", 11, 0xFFDCEBF2,
                Typeface.create("sans-serif", Typeface.NORMAL));
        weatherDescriptionView.setSingleLine(true);
        weatherDescriptionView.setEllipsize(TextUtils.TruncateAt.END);
        weatherDescriptionView.setIncludeFontPadding(false);
        weatherDescriptionView.setShadowLayer(dp(1), 0, dp(1), 0x55000000);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, dp(17));
        descriptionParams.topMargin = dp(1);
        info.addView(weatherDescriptionView, descriptionParams);

        LinearLayout temperatureRow = new LinearLayout(this);
        temperatureRow.setGravity(Gravity.CENTER_VERTICAL);
        temperatureView = text("--°C", 42, Color.WHITE, displayTypeface());
        temperatureView.setSingleLine(true);
        temperatureView.setIncludeFontPadding(false);
        temperatureView.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
        temperatureRow.addView(temperatureView, new LinearLayout.LayoutParams(0, dp(54), 1f));

        LinearLayout highLowPanel = new LinearLayout(this);
        highLowPanel.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        highLowPanel.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout highLowMaxRow = new LinearLayout(this);
        highLowMaxRow.setGravity(Gravity.CENTER_VERTICAL);
        highLowMaxRow.setPadding(dp(6), 0, dp(6), 0);
        highLowMaxRow.setBackgroundDrawable(barPanel(0x2EFFFFFF, 0x22FFFFFF, dp(8), dp(1)));
        highLowMaxLabelView = text("Máx.", 10, 0xFFD3E6EE, Typeface.create("sans-serif", Typeface.NORMAL));
        highLowMaxLabelView.setSingleLine(true);
        highLowMaxLabelView.setIncludeFontPadding(false);
        highLowMaxLabelView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        highLowMaxRow.addView(highLowMaxLabelView, new LinearLayout.LayoutParams(0, dp(18), 1f));
        highLowMaxView = text("", 11, Color.WHITE, Typeface.create("sans-serif", Typeface.BOLD));
        highLowMaxView.setSingleLine(true);
        highLowMaxView.setIncludeFontPadding(false);
        highLowMaxView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        highLowMaxRow.addView(highLowMaxView, new LinearLayout.LayoutParams(dp(34), dp(18)));
        LinearLayout.LayoutParams maxParams = new LinearLayout.LayoutParams(dp(44), dp(18));
        highLowPanel.addView(highLowMaxRow, maxParams);

        LinearLayout highLowMinRow = new LinearLayout(this);
        highLowMinRow.setGravity(Gravity.CENTER_VERTICAL);
        highLowMinRow.setPadding(dp(6), 0, dp(6), 0);
        highLowMinRow.setBackgroundDrawable(barPanel(0x2EFFFFFF, 0x22FFFFFF, dp(8), dp(1)));
        highLowMinLabelView = text("Mín.", 10, 0xFFD3E6EE, Typeface.create("sans-serif", Typeface.NORMAL));
        highLowMinLabelView.setSingleLine(true);
        highLowMinLabelView.setIncludeFontPadding(false);
        highLowMinLabelView.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        highLowMinRow.addView(highLowMinLabelView, new LinearLayout.LayoutParams(0, dp(18), 1f));
        highLowMinView = text("", 11, Color.WHITE, Typeface.create("sans-serif", Typeface.BOLD));
        highLowMinView.setSingleLine(true);
        highLowMinView.setIncludeFontPadding(false);
        highLowMinView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        highLowMinRow.addView(highLowMinView, new LinearLayout.LayoutParams(dp(34), dp(18)));
        LinearLayout.LayoutParams minParams = new LinearLayout.LayoutParams(dp(44), dp(18));
        minParams.leftMargin = dp(4);
        highLowPanel.addView(highLowMinRow, minParams);
        temperatureRow.addView(highLowPanel, new LinearLayout.LayoutParams(dp(88), dp(40)));
        info.addView(temperatureRow, new LinearLayout.LayoutParams(-1, dp(48)));

        TextView attribution = text(getString(R.string.weather_attribution), 10, 0xB3E7F2F8,
                Typeface.create("sans-serif", Typeface.NORMAL));
        attribution.setSingleLine(true);
        attribution.setIncludeFontPadding(false);
        info.addView(attribution, new LinearLayout.LayoutParams(-1, dp(14)));
        card.addView(info, new LinearLayout.LayoutParams(0, -1, 1f));

        card.setNextFocusLeftId(R.id.shortcut_scenes);
        card.setNextFocusRightId(R.id.shortcut_settings);
        // Up lands on the FIRST shortcut (Scenes); landing on Standby would dim the
        // screen on an accidental press — real navigation bug caught via uiautomator dump.
        card.setNextFocusUpId(R.id.dynamic_bar);
        card.setNextFocusDownId(R.id.tile_smarttube);
        return card;
    }

    /** Linha compacta de status (Wi-Fi + volume) sempre visivel na coluna direita. */
    private LinearLayout createStatusRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), 0, dp(12), 0);
        row.setBackgroundDrawable(barPanel(0x59182C33, 0x2EFFFFFF, dp(17), dp(1)));
        row.setFocusable(false);
        row.setContentDescription("Status da rede e do áudio da TV.");

        wifiGlyph = createWifiImage();
        volumeGlyph = new TvGlyphView(this, TvGlyphView.VOLUME, Color.WHITE);
        wifiStatusView = text("Wi-Fi", 11, 0xFFE6F1F6,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        volumeStatusView = text("Áudio", 11, 0xFFE6F1F6,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(wifiGlyph, new LinearLayout.LayoutParams(dp(17), dp(17)));
        LinearLayout.LayoutParams wifiTextParams = wrap();
        wifiTextParams.leftMargin = dp(7);
        row.addView(wifiStatusView, wifiTextParams);

        View divider = new View(this);
        divider.setBackgroundColor(0x33FFFFFF);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(1), dp(14));
        dividerParams.leftMargin = dp(11);
        dividerParams.rightMargin = dp(11);
        row.addView(divider, dividerParams);

        row.addView(volumeGlyph, new LinearLayout.LayoutParams(dp(17), dp(17)));
        LinearLayout.LayoutParams volumeTextParams = wrap();
        volumeTextParams.leftMargin = dp(7);
        row.addView(volumeStatusView, volumeTextParams);
        return row;
    }

    private HorizontalScrollView createDock() {
        dockScroll = new HorizontalScrollView(this);
        dockScroll.setHorizontalScrollBarEnabled(false);
        dockScroll.setFillViewport(true);
        dockScroll.setClipChildren(false);
        dockScroll.setClipToPadding(false);
        dockScroll.setFocusable(false);
        dockScroll.setPadding(dp(8), dp(8), dp(8), dp(8));
        dockScroll.setBackgroundDrawable(dockCapsuleBackground());
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        // Full-width viewport plus the original 64dp safe margins keeps all eight tiles visible.
        row.setPadding(dp(2), dp(2), dp(2), dp(2));
        row.setClipChildren(false);
        // Ordem: entradas primeiro (AR, Cabo, AV, HDMI1, HDMI2), depois Apps e Jogos,
        // e Música por último (à direita) para que swipar à direita abra o player.
        addTile(row, "AR", "TV aberta", TvGlyphView.ANTENNA, 0xFF5DB7FF,
                R.id.tile_ar, new View.OnClickListener() {
                    @Override public void onClick(View v) { switchInputOrOpenMenu("TV aberta", 27, true); }
                });
        addTile(row, "Cabo", "TV a cabo", TvGlyphView.RECEIVER, 0xFF48D89A,
                R.id.tile_cable, new View.OnClickListener() {
                    @Override public void onClick(View v) { openCableMode(); }
                });
        addTile(row, "AV", "Composto", TvGlyphView.RCA, 0xFFFFB84C,
                R.id.tile_av, new View.OnClickListener() {
                    @Override public void onClick(View v) { switchInputOrOpenMenu("AV", 5); }
                });
        addTile(row, "HDMI 1", "Entrada 1", TvGlyphView.HDMI1, 0xFF53DCE8,
                R.id.tile_hdmi1, new View.OnClickListener() {
                    @Override public void onClick(View v) { switchInputOrOpenMenu("HDMI 1", 18); }
                });
        addTile(row, "HDMI 2", "Entrada 2", TvGlyphView.HDMI2, 0xFFAC83FF,
                R.id.tile_hdmi2, new View.OnClickListener() {
                    @Override public void onClick(View v) { switchInputOrOpenMenu("HDMI 2", 17); }
                });
        addTile(row, "Apps", "Sistema", TvGlyphView.APPS, 0xFFF27CC4,
                R.id.tile_apps, new View.OnClickListener() {
                    @Override public void onClick(View v) { showAppDrawer(); }
                });
        addTile(row, "Jogos", "Moonlight", TvGlyphView.GAMING, 0xFF9B5DE5,
                R.id.tile_games, new View.OnClickListener() {
                    @Override public void onClick(View v) { launchMoonlight(); }
                });
        addTile(row, "SmartTube", "YouTube", TvGlyphView.YOUTUBE, 0xFFFF4B55,
                R.id.tile_smarttube, new View.OnClickListener() {
                    @Override public void onClick(View v) { launchSmartTube(); }
                });
        addTile(row, "Música", "Player local", TvGlyphView.MUSIC, 0xFFFFC857,
                R.id.tile_settings, new View.OnClickListener() {
                    @Override public void onClick(View v) { openMusicPage(); }
                });
        dockScroll.addView(row, new FrameLayout.LayoutParams(-2, -1));
        return dockScroll;
    }

    private FrameLayout createHdmiPortIcon(String port, int accent) {
        FrameLayout icon = new FrameLayout(this);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ImageView connector = new ImageView(this);
        connector.setImageResource(R.drawable.philco_hdmi);
        connector.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams connectorParams = new FrameLayout.LayoutParams(dp(45), dp(45),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        icon.addView(connector, connectorParams);
        TextView portNumber = text(port, 12, accent,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        portNumber.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams numberParams = new FrameLayout.LayoutParams(-2, dp(15),
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        icon.addView(portNumber, numberParams);
        return icon;
    }

    private void addTile(LinearLayout row, String title, String subtitle, int glyph,
                         int accent, int id, View.OnClickListener action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setId(id);
        tile.setGravity(Gravity.CENTER);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setFocusable(true);
        tile.setFocusableInTouchMode(true);
        tile.setClickable(true);
        tile.setContentDescription(title + ". " + subtitle);
        tile.setPadding(0, 0, 0, 0);
        tile.setBackgroundDrawable(dockTileBackground(false, accent));
        tile.setOnClickListener(action);
        // Ordem visual do dock (precisa espelhar createDock()). O anel anterior estava
        // em outra ordem: RIGHT em Apps pulava o Jogos e LEFT em AR saltava para ele,
        // deixando o tile Jogos alcancavel por um unico caminho.
        int[] ids = {R.id.tile_ar, R.id.tile_cable, R.id.tile_av, R.id.tile_hdmi1,
                R.id.tile_hdmi2, R.id.tile_apps, R.id.tile_games, R.id.tile_smarttube,
                R.id.tile_settings};
        int index = 0;
        while (index < ids.length && ids[index] != id) index++;
        // Bordas param no proprio tile (sem volta circular). A borda direita do tile
        // Musica ja abre a pagina do player pelo OnKeyListener abaixo.
        int left = index == 0 ? id : ids[index - 1];
        int right = index == ids.length - 1 ? id : ids[index + 1];
        tile.setNextFocusLeftId(left);
        tile.setNextFocusRightId(right);
        tile.setNextFocusUpId(R.id.weather_box);
        tile.setNextFocusDownId(id);
        if (id == R.id.tile_settings) {
            tile.setContentDescription("Música. Player local. Pressione direita para abrir o player de música.");
            tile.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View view, int keyCode, KeyEvent event) {
                    if (keyCode != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                    if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                        returnFocusToMusicEntry = true;
                        try {
                            startActivity(new Intent(MainActivity.this,
                                    com.philco.ultra777.home.media.MusicActivity.class));
                            overridePendingTransition(R.anim.page_enter_from_right,
                                    R.anim.page_exit_to_left);
                        } catch (Throwable t) {
                            returnFocusToMusicEntry = false;
                            Log.w(TAG, "Could not open Music page", t);
                        }
                    }
                    return true;
                }
            });
        }
        // Card do dock como na referencia: icone + titulo + subtitulo visiveis.
        View icon = (glyph == TvGlyphView.HDMI1 || glyph == TvGlyphView.HDMI2)
                ? createHdmiPortIcon(glyph == TvGlyphView.HDMI1 ? "1" : "2", accent)
                : new TvGlyphView(this, glyph, accent);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        TextView tileTitle = text(title, 12, 0xFFF2FAFD,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tileTitle.setSingleLine(true);
        tileTitle.setGravity(Gravity.CENTER);
        tileTitle.setEllipsize(TextUtils.TruncateAt.END);
        tileTitle.setIncludeFontPadding(false);
        LinearLayout.LayoutParams tileTitleParams = new LinearLayout.LayoutParams(-1, dp(14));
        tileTitleParams.topMargin = dp(5);
        tile.addView(tileTitle, tileTitleParams);
        TextView tileSubtitle = text(subtitle, 9, 0xB8D7E6EC,
                Typeface.create("sans-serif", Typeface.NORMAL));
        tileSubtitle.setSingleLine(true);
        tileSubtitle.setGravity(Gravity.CENTER);
        tileSubtitle.setEllipsize(TextUtils.TruncateAt.END);
        tileSubtitle.setIncludeFontPadding(false);
        tile.addView(tileSubtitle, new LinearLayout.LayoutParams(-1, dp(11)));
        // 9 cards * 96 + 8 * 5 = 904dp dentro da capsula de 1040dp (sobra folga para
        // o anel de foco e para o texto nao ser cortado).
        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(dp(98), dp(90));
        tileParams.leftMargin = (id == R.id.tile_ar ? dp(2) : dp(5));
        tileParams.rightMargin = 0;
        row.addView(tile, tileParams);
        tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(final View view, boolean focused) {
                view.setBackgroundDrawable(dockTileBackground(focused, accent));
                if (dockCaptionView != null && dockCaptionView.getVisibility() == View.VISIBLE)
                    dockCaptionView.setText(focused ? title : "");
                view.animate().cancel();
                boolean edgeTile = view.getId() == R.id.tile_smarttube
                        || view.getId() == R.id.tile_settings;
                float focusScale = focused && !edgeTile ? 1.08f : 1f;
                view.animate().scaleX(focusScale).scaleY(focusScale)
                        .setDuration(135).start();
                if (focused && dockScroll != null) {
                    dockScroll.post(new Runnable() {
                        @Override public void run() {
                            int target = Math.max(0, view.getLeft() - dp(12));
                            if (target < dockScroll.getScrollX() ||
                                    target + view.getWidth() + dp(12) > dockScroll.getScrollX() + dockScroll.getWidth())
                                dockScroll.smoothScrollTo(target, 0);
                        }
                    });
                }
            }
        });
    }

    /** Segmento da capsula de atalhos: transparente, anel branco quando focado. */
    private GradientDrawable actionSegmentBackground(boolean focused) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(focused ? 0x33FFFFFF : 0x00000000);
        shape.setCornerRadius(dp(25));
        if (focused) shape.setStroke(dp(2), 0xFFFFFFFF);
        return shape;
    }

    private View.OnFocusChangeListener focusListener(final int accent, final int radius) {
        return new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                view.setBackgroundDrawable(glassBackground(focused, accent, radius));
            }
        };
    }

    /**
     * Lightweight visionOS-inspired glass. This is a pre-composited gradient,
     * not a live backdrop blur; safe for the RTD298x / 512 MB memory budget.
     */
    /** Capsula do dock (mock): vidro escuro translucido, sem blur em tempo real. */
    private GradientDrawable dockCapsuleBackground() {
        // Capsula dos cards: raio menor (28) porque agora ela carrega cards com nome.
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x994A6A76, 0x992F4A56});
        shape.setCornerRadius(dp(28));
        shape.setStroke(dp(1), 0x55FFFFFF);
        return shape;
    }

    private GradientDrawable dockTileBackground(boolean focused, int accent) {
        if (focused) return glassBackground(true, accent, 20);
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0x66304A56, 0x66203541});
        shape.setCornerRadius(dp(20));
        shape.setStroke(dp(1), 0x33FFFFFF);
        return shape;
    }

    /** Card de musica (mock): vidro lilas. Foco = mais vivo + anel branco.
     *  O gradiente focado continua escuro o bastante para o texto branco. */
    private GradientDrawable musicGlassBackground(boolean focused) {
        // Card de musica em vidro dourado, na mesma familia do relogio e dos
        // aneis de foco.
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xF2A87D28, 0xE08A641C, 0xEBB48836}
                        : new int[]{0xDC8F6A22, 0xC4735218, 0xD19A742A});
        shape.setCornerRadius(dp(30));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFFFFFFFF : 0x88F6DFA4);
        return shape;
    }

    /** Todos os atalhos do dock sobem para o mesmo alvo (card de musica quando visivel, senao o clima). */
    private void retargetDockUp(int targetId) {
        int[] tiles = {R.id.tile_ar, R.id.tile_cable, R.id.tile_av, R.id.tile_hdmi1,
                R.id.tile_hdmi2, R.id.tile_apps, R.id.tile_games, R.id.tile_smarttube,
                R.id.tile_settings};
        for (int id : tiles) {
            View tile = findViewById(id);
            if (tile != null) tile.setNextFocusUpId(targetId);
        }
    }

    private GradientDrawable homeGlassBackground(boolean focused, int radiusDp) {
        // Mock: vidro teal escuro e saturado, claro no topo-esquerda e fechando no
        // fundo. O numero branco de 100sp mantem contraste em qualquer wallpaper.
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xD26697A1, 0xBF47747F, 0xCC52808C}
                        : new int[]{0xB8578B96, 0xA83A6472, 0xB343717D});
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xEFFFFFFF : 0x66FFFFFF);
        return shape;
    }

    private GradientDrawable glassBackground(boolean focused, int accent, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(focused ? 0xE52C3A4D : 0xD0101926);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(focused ? 2.5f : 1f), focused ? TOKEN_FOCUS_RING : ((accent & 0x00FFFFFF) | 0x77000000));
        return shape;
    }

    private GradientDrawable weatherGlassBackground(boolean focused) {
        // Static translucent cyan glass; vidro mais claro/fosco para casar com o mock.
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                focused
                        ? new int[]{0xCC6AAFC0, 0xB85A9DB0}
                        : new int[]{0xA060A0B2, 0x885090A2});
        shape.setCornerRadius(dp(30));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xDDFFFFFF : 0x66FFFFFF);
        return shape;
    }

    private int blendWeatherColor(int foreground, int background, float amount) {
        int r = (int)(Color.red(foreground) * (1f - amount) + Color.red(background) * amount);
        int g = (int)(Color.green(foreground) * (1f - amount) + Color.green(background) * amount);
        int b = (int)(Color.blue(foreground) * (1f - amount) + Color.blue(background) * amount);
        return Color.rgb(r, g, b);
    }

    /** Equalizador decorativo do card de musica. Anima (~8 fps) so enquanto toca e esta visivel. */
    private static final class MusicWaveView extends View {
        private static final int BARS = 16;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF rect = new android.graphics.RectF();
        private final int[] colors = new int[BARS];
        private boolean playing;
        private float phase;

        MusicWaveView(Context context, int from, int mid, int to) {
            super(context);
            for (int i = 0; i < BARS; i++) {
                float t = i / (float)(BARS - 1);
                colors[i] = t < 0.5f ? mix(from, mid, t * 2f) : mix(mid, to, (t - 0.5f) * 2f);
            }
            setFocusable(false);
        }

        private static int mix(int a, int b, float t) {
            return Color.argb(
                    (int)(Color.alpha(a) * (1f - t) + Color.alpha(b) * t),
                    (int)(Color.red(a) * (1f - t) + Color.red(b) * t),
                    (int)(Color.green(a) * (1f - t) + Color.green(b) * t),
                    (int)(Color.blue(a) * (1f - t) + Color.blue(b) * t));
        }

        void setPlaying(boolean value) {
            if (playing != value) { playing = value; invalidate(); }
        }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            // Fora da tela (card escondido / tela do saver) nao ha o que animar.
            if (!isShown()) return;
            float slot = w / (float)BARS;
            float barW = Math.max(2f, slot * 0.46f);
            for (int i = 0; i < BARS; i++) {
                float envelope = 0.40f + 0.60f * (float)Math.sin(Math.PI * (i + 0.5f) / BARS);
                float wave = playing
                        ? 0.35f + 0.65f * Math.abs((float)Math.sin(phase + i * 0.62f))
                        : 0.35f + 0.65f * Math.abs((float)Math.sin(i * 1.7f + 0.8f));
                float barH = Math.max(barW, h * envelope * wave);
                float left = i * slot + (slot - barW) / 2f;
                rect.set(left, (h - barH) / 2f, left + barW, (h + barH) / 2f);
                paint.setColor(playing ? colors[i] : ((colors[i] & 0x00FFFFFF) | 0x88000000));
                canvas.drawRoundRect(rect, barW / 2f, barW / 2f, paint);
            }
            if (playing) { phase += 0.5f; postInvalidateDelayed(200L); }
        }
    }

    private LinearLayout createNowPlayingBar() {
        final LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));
        bar.setBackgroundDrawable(musicGlassBackground(false));
        bar.setVisibility(View.GONE);
        bar.setId(R.id.music_card);
        // O card inteiro e UM unico alvo de foco (mock: sem botoes internos). Os botoes
        // |< > >| antigos ficavam como filhos de um pai nao focavel e o D-pad parava no
        // "centro". Agora: OK = tocar/pausar, ESQUERDA/DIREITA = faixa anterior/proxima,
        // segurar OK = abrir a pagina Musica.
        bar.setFocusable(true);
        bar.setFocusableInTouchMode(true);
        bar.setClickable(true);
        bar.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        bar.setOnClickListener(v -> toggleHomePlayback());
        bar.setOnLongClickListener(v -> { openMusicPage(); return true; });
        bar.setOnFocusChangeListener((v, focused) -> {
            v.setBackgroundDrawable(musicGlassBackground(focused));
            v.animate().cancel();
            v.animate().scaleX(focused ? 1.03f : 1f).scaleY(focused ? 1.03f : 1f)
                    .setDuration(135).start();
            // Ao focar, troca o artista por uma dica curta de teclas; ao sair,
            // devolve o artista real (sem perder o estado se a faixa mudar).
            if (nowPlayingStatusView != null) {
                if (focused) {
                    nowPlayingStatusView.setText("OK pausa/retoma  \u00B7  \u2190 \u2192 troca  \u00B7  segure OK abre M\u00FAsica");
                    nowPlayingStatusView.setTextColor(0xFFF6E3B4);
                } else {
                    nowPlayingStatusView.setText(lastNowPlayingArtist);
                    nowPlayingStatusView.setTextColor(0xFFFBF1D6);
                }
            }
        });
        bar.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode != KeyEvent.KEYCODE_DPAD_LEFT && keyCode != KeyEvent.KEYCODE_DPAD_RIGHT)
                return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0)
                skipHomeTrack(keyCode == KeyEvent.KEYCODE_DPAD_RIGHT);
            return true;
        });
        bar.setNextFocusLeftId(R.id.music_card);
        bar.setNextFocusRightId(R.id.music_card);
        bar.setNextFocusUpId(R.id.weather_box);
        bar.setNextFocusDownId(R.id.tile_smarttube);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView badge = text("\u266B", 22, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badge.setGravity(Gravity.CENTER);
        GradientDrawable badgeShape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xAAFBE7B4, 0xAAC9A04A});
        badgeShape.setShape(GradientDrawable.OVAL);
        badgeShape.setStroke(dp(1), 0x66FFFFFF);
        badge.setBackgroundDrawable(badgeShape);
        row.addView(badge, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(0, -2, 1f);
        labelsParams.leftMargin = dp(10);
        labelsParams.rightMargin = dp(6);
        row.addView(labels, labelsParams);

        nowPlayingTitleView = text("", 15, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        nowPlayingTitleView.setSingleLine(true);
        nowPlayingTitleView.setEllipsize(TextUtils.TruncateAt.END);
        labels.addView(nowPlayingTitleView, new LinearLayout.LayoutParams(-1, -2));

        nowPlayingStatusView = text("", 12, 0xFFFBF1D6,
                Typeface.create("sans-serif", Typeface.NORMAL));
        nowPlayingStatusView.setSingleLine(true);
        nowPlayingStatusView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams statusLine = new LinearLayout.LayoutParams(-1, -2);
        statusLine.topMargin = dp(2);
        labels.addView(nowPlayingStatusView, statusLine);

        nowPlayingWave = new MusicWaveView(this, 0xFFFFF1C9, 0xFFF2C14E, 0xFFC98A24);
        row.addView(nowPlayingWave, new LinearLayout.LayoutParams(dp(78), dp(36)));

        nowPlayingProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        nowPlayingProgress.setMax(1000);
        GradientDrawable progressTrack = new GradientDrawable();
        progressTrack.setColor(0x44ffffff);
        progressTrack.setCornerRadius(dp(2));
        GradientDrawable progressFill = new GradientDrawable();
        progressFill.setColor(0xffffdc86);
        progressFill.setCornerRadius(dp(2));
        ClipDrawable clipped = new ClipDrawable(progressFill, Gravity.LEFT, ClipDrawable.HORIZONTAL);
        LayerDrawable progressLayers = new LayerDrawable(new Drawable[]{progressTrack, clipped});
        progressLayers.setId(0, android.R.id.background);
        progressLayers.setId(1, android.R.id.progress);
        nowPlayingProgress.setProgressDrawable(progressLayers);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(-1, dp(2));
        progressParams.leftMargin = dp(4);
        progressParams.rightMargin = dp(4);
        bar.addView(nowPlayingProgress, progressParams);
        return bar;
    }

    private void updateNowPlaying(PlaybackState state) {
        if (state != null) lastPlaybackState = state;
        updateSaverNowPlaying(state);
        // Mantem o tempo/progresso da Command Bar andando junto com o card.
        updateDynamicBar();
        if (nowPlayingBar == null) return;
        boolean active = state != null && state.track != null
                && (state.status == PlaybackState.Status.PLAYING
                || state.status == PlaybackState.Status.PAUSED);
        // Trocar de faixa publica um instante sem track: GONE->VISIBLE derruba o
        // foco dos filhos. Guardar quem estava focado e devolver evita que o
        // D-pad salte para "Paisagens" no meio do uso dos botoes.
        View focusedBefore = nowPlayingBar.findFocus();
        int visibility = active ? View.VISIBLE : View.GONE;
        if (nowPlayingBar.getVisibility() != visibility) {
            nowPlayingBar.setVisibility(visibility);
            if (visibility == View.VISIBLE && focusedBefore != null
                    && nowPlayingBar.findFocus() == null) focusedBefore.requestFocus();
        }
        View weatherBox = findViewById(R.id.weather_box);
        if (weatherBox != null) weatherBox.setNextFocusDownId(active
                ? R.id.music_card : R.id.tile_smarttube);
        retargetDockUp(active ? R.id.music_card : R.id.weather_box);
        if (newsStrip != null) newsStrip.setNextFocusDownId(R.id.tile_smarttube);
        if (nowPlayingWave != null && !active) nowPlayingWave.setPlaying(false);
        if (!active) return;

        String title = TextUtils.isEmpty(state.track.title) ? "Faixa sem título" : state.track.title;
        boolean playing = state.status == PlaybackState.Status.PLAYING;
        String artist = TextUtils.isEmpty(state.track.artist)
                ? (playing ? "Tocando agora" : "Pausada") : state.track.artist;
        if (state.durationMs > 0L) {
            artist = artist + "  \u00B7  " + formatPlaybackTime(state.positionMs)
                    + " / " + formatPlaybackTime(state.durationMs);
        }
        lastNowPlayingArtist = artist;
        nowPlayingTitleView.setText(title);
        // Nao sobrescreve a dica de teclas enquanto o card esta focado.
        if (!nowPlayingBar.hasFocus()) {
            nowPlayingStatusView.setText(artist);
            nowPlayingStatusView.setTextColor(0xFFEDE4F8);
        }
        if (nowPlayingWave != null) nowPlayingWave.setPlaying(playing);
        nowPlayingProgress.setProgress(state.durationMs > 0
                ? (int)((long)state.positionMs * nowPlayingProgress.getMax() / state.durationMs) : 0);
        String artistDesc = TextUtils.isEmpty(state.track.artist) ? "" : state.track.artist;
        nowPlayingBar.setContentDescription(title
                + (artistDesc.length() == 0 ? "" : " — " + artistDesc) + ". "
                + (playing ? "Tocando agora. " : "Pausada. ")
                + "OK pausa ou retoma. Esquerda e direita trocam de faixa. Segure OK para abrir Música.");
    }

    private void openMusicPage() {
        try { startActivity(new Intent(this, com.philco.ultra777.home.media.MusicActivity.class)); }
        catch (Throwable t) { Log.e(TAG, "Could not open Music from Home mini-player", t); }
    }

    private LinearLayout createNewsStrip() {
        LinearLayout strip = new LinearLayout(this);
        strip.setId(R.id.news_strip);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(dp(10), dp(6), dp(10), dp(6));
        strip.setBackgroundDrawable(glassBackground(false, 0xFF57D6D0, 14));
        strip.setFocusable(true);
        strip.setFocusableInTouchMode(true);
        strip.setClickable(true);
        strip.setContentDescription("Faixa de notícias. OK atualiza; esquerda/direita muda a manchete.");
        strip.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackgroundDrawable(glassBackground(focused, 0xFF57D6D0, 14));
            }
        });
        strip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { refreshNews(true); }
        });
        strip.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                if (newsSnapshot == null || !newsSnapshot.hasTitles()) return false;
                int n = newsSnapshot.titles.size();
                if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    newsIndex = (newsIndex - 1 + n) % n;
                    renderNews();
                    return true;
                }
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    newsIndex = (newsIndex + 1) % n;
                    renderNews();
                    return true;
                }
                return false;
            }
        });

        newsHeadlineView = text("Notícias · OK para atualizar", 13, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        newsHeadlineView.setSingleLine(true);
        newsHeadlineView.setEllipsize(TextUtils.TruncateAt.END);
        strip.addView(newsHeadlineView, new LinearLayout.LayoutParams(-1, -2));

        newsMetaView = text("Toque OK para buscar", 11, 0xFFB8C2D1,
                Typeface.create("sans-serif", Typeface.NORMAL));
        newsMetaView.setSingleLine(true);
        newsMetaView.setEllipsize(TextUtils.TruncateAt.END);
        strip.addView(newsMetaView, new LinearLayout.LayoutParams(-1, -2));

        // Carrega cache inicial sem rede.
        newsSnapshot = NewsRepository.loadCached(this);
        newsIndex = 0;
        renderNews();
        strip.setNextFocusUpId(R.id.music_card);
        strip.setNextFocusDownId(R.id.tile_smarttube);
        return strip;
    }

    private void renderNews() {
        if (newsHeadlineView == null) return;
        if (newsMetaView == null) return;
        if (newsSnapshot == null || !newsSnapshot.hasTitles()) {
            newsHeadlineView.setText("Notícias · sem cache");
            newsMetaView.setText(newsSnapshot != null && newsSnapshot.error != null
                    ? newsSnapshot.error : "OK para atualizar");
            return;
        }
        int n = newsSnapshot.titles.size();
        if (newsIndex < 0 || newsIndex >= n) newsIndex = 0;
        newsHeadlineView.setText("Notícias · " + newsSnapshot.titles.get(newsIndex));
        String time = newsSnapshot.updatedAt > 0
                ? new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        .format(new java.util.Date(newsSnapshot.updatedAt))
                : "--:--";
        String meta = newsSnapshot.source + " · atualizado " + time;
        if (newsSnapshot.fromCache) meta += " · cache";
        newsMetaView.setText(meta);
    }

    private void refreshNews(final boolean userTriggered) {
        if (newsRefreshing) return;
        newsRefreshing = true;
        if (userTriggered) {
            dynP1NewsExpireMs = SystemClock.elapsedRealtime() + 3000L;
            updateDynamicBar();
        }
        new Thread(new Runnable() {
            @Override public void run() {
                final NewsRepository.Snapshot snap = NewsRepository.refresh(MainActivity.this);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        newsRefreshing = false;
                        if (isFinishing()) return;
                        newsSnapshot = snap;
                        newsIndex = 0;
                        renderNews();
                        updateDynamicBar();
                        if (snap.error != null) Log.w(TAG, "News refresh: " + snap.error);
                    }
                });
            }
        }, "news-refresh").start();
    }

    private TextView createNowPlayingSkipButton(String glyph, String description) {
        TextView button = text(glyph, 16, 0xFFFFE3A0,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setId(View.generateViewId());
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setClickable(true);
        button.setContentDescription(description);
        button.setBackgroundDrawable(glassBackground(false, 0xFFD6BC75, 12));
        button.setOnFocusChangeListener(focusListener(0xFFD6BC75, 12));
        return button;
    }

    private void skipHomeTrack(boolean next) {
        try {
            if (homeMusicService == null) { toast("Player de música indisponível"); return; }
            boolean changed = next ? homeMusicService.skipNext() : homeMusicService.skipPrevious();
            if (!changed && next) toast("Esta é a última faixa da fila");
            updateNowPlaying(homeMusicService.getState());
        } catch (Throwable t) {
            Log.w(TAG, "Home mini-player track navigation failed", t);
            toast("Não foi possível trocar a faixa");
        }
    }

    private void toggleHomePlayback() {
        try {
            if (homeMusicService == null) {
                toast("Player de música indisponível");
                return;
            }
            if (homeMusicService.isPlaying()) homeMusicService.pause();
            else homeMusicService.resume();
            updateNowPlaying(homeMusicService.getState());
        } catch (Throwable t) { Log.w(TAG, "Home mini-player control failed", t); toast("Não foi possível controlar a música"); }
    }

    private void scheduleHomePlaybackProgress(PlaybackState state) {
        foregroundHandler.removeCallbacks(homePlaybackProgressTick);
        if (homeActive && homeMusicService != null && state != null
                && state.status == PlaybackState.Status.PLAYING)
            foregroundHandler.postDelayed(homePlaybackProgressTick, 1000L);
    }

    private void addActionButton(LinearLayout parent, String label, int glyph, int accent,
                                 int id, View.OnClickListener action) {
        LinearLayout button = new LinearLayout(this);
        button.setId(id);
        button.setGravity(Gravity.CENTER);
        button.setOrientation(LinearLayout.HORIZONTAL);
        // Segmento dentro da capsula de atalhos: sem fundo proprio, so o anel
        // branco no foco (identidade nova: uma capsula, tres segmentos).
        button.setPadding(dp(13), dp(12), dp(13), dp(12));
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setClickable(true);
        button.setContentDescription(label);
        button.setBackgroundDrawable(actionSegmentBackground(false));
        button.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                view.setBackgroundDrawable(actionSegmentBackground(focused));
            }
        });
        button.setOnClickListener(action);
        TvGlyphView icon = new TvGlyphView(this, glyph, accent);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconParams.rightMargin = dp(7);
        button.addView(icon, iconParams);
        button.addView(text(label, 14, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL)), wrap());
        LinearLayout.LayoutParams params = wrap();
        params.leftMargin = dp(8);
        parent.addView(button, params);
        if (id == R.id.shortcut_scenes) {
            // Esquerda leva a Command Bar (unico caminho de foco novo na Home).
            button.setNextFocusLeftId(R.id.dynamic_bar);
            button.setNextFocusRightId(R.id.shortcut_settings);
            button.setNextFocusDownId(R.id.weather_box);
            button.setNextFocusUpId(id);
        } else if (id == R.id.shortcut_settings) {
            button.setNextFocusLeftId(R.id.shortcut_scenes);
            button.setNextFocusRightId(R.id.shortcut_standby);
            button.setNextFocusDownId(R.id.weather_box);
            button.setNextFocusUpId(id);
        } else if (id == R.id.shortcut_standby) {
            button.setNextFocusLeftId(R.id.shortcut_settings);
            button.setNextFocusRightId(id);
            button.setNextFocusDownId(R.id.weather_box);
            button.setNextFocusUpId(id);
        } else {
            button.setNextFocusLeftId(R.id.shortcut_scenes);
            button.setNextFocusRightId(id);
            button.setNextFocusDownId(R.id.weather_box);
            button.setNextFocusUpId(id);
        }
    }

/**
     * TextView subclass that reliably scrolls marquee text on API 19.
     *
     * <p>Primary mechanism: overrides {@link #isFocused()} to return {@code true},
     * which makes the built-in marquee engine believe the view is focused.
     * On API 19, {@code setSelected(true)} alone is often insufficient because
     * the marquee engine checks {@code isFocused()} in addition to selection.
     *
     * <p>Fallback mechanism: a manual {@link Handler}-based horizontal scroll
     * that can be enabled via {@link #setManualMarqueeEnabled(boolean)} if the
     * built-in marquee still does not scroll on a specific device. When the
     * manual fallback is active, the built-in marquee is disabled (ellipsize set
     * to null) to avoid conflicting scroll offsets.
     */
    private static class MarqueeTextView extends TextView {
        private final Handler marqueeHandler = new Handler(Looper.getMainLooper());
        private boolean manualEnabled;
        private boolean manualActive;
        private int manualScrollX;
        private int manualMaxScroll;
        private final Runnable manualTick = new Runnable() {
            @Override
            public void run() {
                if (!manualActive) return;
                manualScrollX += 2; // px per tick
                if (manualScrollX > manualMaxScroll) {
                    manualScrollX = 0;
                    scrollTo(0, 0);
                    marqueeHandler.postDelayed(this, 1500L); // pause at end
                    return;
                }
                scrollTo(manualScrollX, 0);
                marqueeHandler.postDelayed(this, 30L);
            }
        };

        MarqueeTextView(Context context, float size, int color, Typeface face) {
            super(context);
            setText("");
            setTextColor(color);
            setTextSize(size);
            setTypeface(face);
            setIncludeFontPadding(false);
            setShadowLayer(dp(context, 1.5f), 0, dp(context, 1), 0x66000000);
        }

        @Override
        public boolean isFocused() {
            // Workaround de API 19: o motor de marquee consulta isFocused().
            // Nao devolver true quando a view esta GONE, senao findFocus() a
            // encontra e a travessia de foco da Home pode quebrar.
            return super.isFocused() || (isShown() && isSelected());
        }

        /**
         * Enable or disable the manual scroll fallback. When enabled and the
         * text is wider than the view, manual scrolling starts after layout.
         * When disabled, the built-in marquee (via isFocused override) is used.
         */
        void setManualMarqueeEnabled(boolean enabled) {
            if (manualEnabled == enabled) return;
            manualEnabled = enabled;
            if (!enabled) {
                stopManualMarquee();
                setEllipsize(TextUtils.TruncateAt.MARQUEE);
            }
        }

        /**
         * Start manual marquee if enabled and text overflows the view width.
         * Safe to call repeatedly; no-ops if already active or not enabled.
         */
        void startManualMarqueeIfNeeded() {
            if (!manualEnabled || manualActive) return;
            post(new Runnable() {
                @Override
                public void run() {
                    if (!manualEnabled || manualActive) return;
                    String t = getText().toString();
                    if (t.isEmpty()) return;
                    int textWidth = (int) getPaint().measureText(t);
                    int viewWidth = getWidth();
                    if (viewWidth <= 0 || textWidth <= viewWidth) return;
                    manualActive = true;
                    manualMaxScroll = textWidth - viewWidth + dp(getContext(), 24);
                    manualScrollX = 0;
                    // Disable built-in marquee to avoid conflicting scroll offsets.
                    setEllipsize(null);
                    marqueeHandler.postDelayed(manualTick, 1000L);
                }
            });
        }

        /** Stop manual marquee and reset scroll position. */
        void stopManualMarquee() {
            manualActive = false;
            marqueeHandler.removeCallbacks(manualTick);
            scrollTo(0, 0);
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            stopManualMarquee();
        }

        private static int dp(Context ctx, float value) {
            return (int) (value * ctx.getResources().getDisplayMetrics().density + .5f);
        }
    }

    private TextView text(String value, float size, int color, Typeface face) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setTypeface(face);
        view.setIncludeFontPadding(false);
        view.setShadowLayer(dp(1.5f), 0, dp(1), 0x66000000);
        return view;
    }

    private LinearLayout.LayoutParams wrap() { return new LinearLayout.LayoutParams(-2, -2); }
    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + .5f); }
    private SharedPreferences preferences() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    private void updateClock() {
        if (clockView == null || dateView == null) return;
        // IANA Etc/GMT signs are reversed: Etc/GMT+3 is fixed UTC-03:00.
        TimeZone displayZone = TimeZone.getTimeZone("Etc/GMT+3");
        Calendar now = Calendar.getInstance(displayZone);
        clockView.setText(String.format(Locale.getDefault(), "%02d:%02d",
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
        SimpleDateFormat homeDateFormat = new SimpleDateFormat("EEEE '•' dd/MM/yyyy",
                new Locale("pt", "BR"));
        homeDateFormat.setTimeZone(displayZone);
        // Weather icons must follow the real day/night cycle, not just the last fetch.
        boolean night = isNightNow();
        if (night != lastNightGlyph) {
            lastNightGlyph = night;
            if (currentWeatherCode >= 0) setWeatherIcon(currentWeatherCode);
        }
        String date = homeDateFormat.format(now.getTime());
        if (date.length() > 0) date = date.substring(0, 1).toUpperCase(new Locale("pt", "BR")) + date.substring(1);
        dateView.setText(date);
        if (saverClockView != null) {
            saverClockView.setText(clockView.getText());
            SimpleDateFormat saverDateFormat = new SimpleDateFormat(
                    "EEEE, dd 'de' MMMM 'de' yyyy", new Locale("pt", "BR"));
            saverDateFormat.setTimeZone(displayZone);
            String saverDate = saverDateFormat.format(now.getTime());
            saverDate = saverDate.replace(".,", ",");
            if (saverDate.length() > 0) saverDate = saverDate.substring(0, 1)
                    .toUpperCase(new Locale("pt", "BR")) + saverDate.substring(1);
            saverDateView.setText(saverDate);
        }
        if (dynClockLabel != null) dynClockLabel.setText(clockView.getText());
    }

    private void updateWeatherDisplay(String status) {
        if (cityView == null) return;
        SharedPreferences prefs = preferences();
        String city = prefs.getString(PREF_CITY, DEFAULT_CITY);
        String cached = prefs.getString(PREF_WEATHER, "");
        cityView.setText(compactCityName(city));
        long updatedAt = prefs.getLong(PREF_TIME, 0L);
        if (weatherUpdatedView != null) {
            String updated = updatedAt > 0
                    ? android.text.format.DateFormat.format("'Atualizado' HH:mm", updatedAt).toString()
                    : "Sem atualização";
            weatherUpdatedView.setText(updated);
            weatherUpdatedView.setContentDescription(updatedAt > 0
                    ? "Última atualização do clima às "
                            + android.text.format.DateFormat.format("HH:mm", updatedAt)
                    : "Clima ainda não atualizado");
        }
        if (highLowMaxView != null && highLowMinView != null) {
            if (prefs.contains(PREF_TEMP_MAX) && prefs.contains(PREF_TEMP_MIN)) {
                highLowMaxView.setText(prefs.getInt(PREF_TEMP_MAX, 0) + "°");
                highLowMinView.setText(prefs.getInt(PREF_TEMP_MIN, 0) + "°");
            } else {
                highLowMaxView.setText("");
                highLowMinView.setText("");
            }
        }
        if (!TextUtils.isEmpty(prefs.getString(PREF_TEMP, ""))) {
            String temperature = prefs.getString(PREF_TEMP, "--°C");
            if (temperature.endsWith("°")) temperature += "C";
            temperatureView.setText(temperature);
            weatherDescriptionView.setText(status == null
                    ? prefs.getString(PREF_DESC, "Condição indisponível") : status);
            setWeatherIcon(prefs.getInt(PREF_CODE, -1));
        } else if (!TextUtils.isEmpty(cached)) {
            String[] parts = cached.split("·", 2);
            String temperature = parts[0].trim();
            if (temperature.endsWith("°")) temperature += "C";
            temperatureView.setText(temperature);
            weatherDescriptionView.setText(status == null && parts.length > 1 ? parts[1].trim()
                    : (status == null ? "Último dado salvo" : status));
            setWeatherIcon(prefs.getInt(PREF_CODE, -1));
        } else {
            temperatureView.setText("--°");
            weatherDescriptionView.setText(status == null ? "Toque para atualizar" : status);
            setWeatherIcon(-1);
        }
        cardDescription(city, temperatureView.getText().toString(), weatherDescriptionView.getText().toString());
        updateIdleScreensaverContent();
    }

    private String compactCityName(String city) {
        if (TextUtils.isEmpty(city)) return DEFAULT_CITY;
        int separator = city.indexOf(',');
        return (separator < 0 ? city : city.substring(0, separator)).trim();
    }

    private void setWeatherIcon(int code) {
        currentWeatherCode = code;
        boolean night = isNightNow();
        applyWeatherGlyph(weatherGlyph, code, night);
        applyWeatherGlyph(saverWeatherGlyph, code, night);
        if (weatherCard != null) weatherCard.setBackgroundDrawable(weatherGlassBackground(weatherCard.hasFocus()));
    }

    /** Day/night aware icon: swaps sun glyphs for a moon when it is dark outside. */
    private void applyWeatherGlyph(ImageView view, int code, boolean night) {
        if (view == null) return;
        if (night && (code == 0 || code == 1)) {
            view.setImageDrawable(moonDrawable(view.getWidth() > 0 ? view.getWidth() : dp(26)));
            return;
        }
        view.setImageResource(night ? nightWeatherDrawableForCode(code) : weatherDrawableForCode(code));
    }

    private int nightWeatherDrawableForCode(int code) {
        if (code == 2) return R.drawable.weather_cloud;
        if (code == 45 || code == 48) return R.drawable.weather_foggy;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86)
            return R.drawable.weather_snowy;
        if (code >= 95) return R.drawable.weather_thunderstorm;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82))
            return R.drawable.weather_rainy;
        return R.drawable.weather_cloud;
    }

    private int weatherDrawableForCode(int code) {
        if (code == 0) return R.drawable.weather_sunny;
        if (code == 1 || code == 2) return R.drawable.weather_3d_partly;
        if (code == 45 || code == 48) return R.drawable.weather_foggy;
        if ((code >= 71 && code <= 77) || code == 85 || code == 86)
            return R.drawable.weather_snowy;
        if (code >= 95) return R.drawable.weather_thunderstorm;
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82))
            return R.drawable.weather_3d_rainy;
        return R.drawable.weather_3d_cloud;
    }

    /**
     * True when it is dark outside. Prefers the is_day flag returned by Open-Meteo
     * (local to the forecast city); falls back to a local 06:00–18:00 window when
     * the flag has never been fetched.
     */
    private boolean isNightNow() {
        int flag = preferences().getInt(PREF_IS_DAY, -1);
        if (flag == 0) return true;
        if (flag == 1) return false;
        Calendar now = Calendar.getInstance();
        int hour = now.get(Calendar.HOUR_OF_DAY);
        return hour < 6 || hour >= 18;
    }

    /** Cached crescent moon drawn on canvas; used for clear/partly nights. */
    private Bitmap moonBitmap;
    private int moonBitmapSize;

    private Drawable moonDrawable(int sizePx) {
        if (sizePx <= 0) sizePx = dp(26);
        if (moonBitmap == null || moonBitmapSize != sizePx) {
            moonBitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
            moonBitmapSize = sizePx;
            Canvas canvas = new Canvas(moonBitmap);
            float center = sizePx / 2f;
            float radius = sizePx * 0.36f;
            Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            paint.setColor(0xFFE8EDF6);
            canvas.drawCircle(center, center, radius, paint);
            paint.setColor(Color.TRANSPARENT);
            paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            canvas.drawCircle(center + radius * 0.62f, center - radius * 0.34f, radius * 0.86f, paint);
            paint.setXfermode(null);
        }
        BitmapDrawable drawable = new BitmapDrawable(getResources(), moonBitmap);
        drawable.setFilterBitmap(true);
        return drawable;
    }

    private void cardDescription(String city, String temperature, String condition) {
        View card = findViewById(R.id.weather_box);
        if (card != null) card.setContentDescription("Clima em " + city + ": " + temperature + ", " + condition + ". OK atualiza; pressione e segure para trocar a cidade.");
    }

    private void askForCity() {
        try {
            if (isFinishing()) return;
            final EditText input = new EditText(this);
            input.setSingleLine(true);
            input.setHint("Ex.: Joinville, SC");
            input.setText(preferences().getString(PREF_CITY, DEFAULT_CITY));
            final AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Cidade do clima")
                    .setMessage("A previsão usa Open-Meteo por HTTPS e fica em cache neste aparelho.")
                    .setView(input).setNegativeButton("Cancelar", null)
                    .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialog, int which) {
                            try {
                                String city = input.getText().toString().trim();
                                if (city.length() == 0) return;
                                preferences().edit().putString(PREF_CITY, city).remove(PREF_WEATHER)
                                        .remove(PREF_TEMP).remove(PREF_TEMP_MAX).remove(PREF_TEMP_MIN)
                                        .remove(PREF_DAILY_FETCHED).remove(PREF_DESC).remove(PREF_WEATHER_ATTEMPT)
                                        .putLong(PREF_TIME, 0).apply();
                                updateWeatherDisplay("Buscando previsão…");
                                refreshWeather(true, true);
                            } catch (Throwable t) { Log.e(TAG, "Could not save weather city", t); toast("Não foi possível salvar a cidade."); }
                        }
                    }).create();
            showModalDialog(dialog);
        } catch (Throwable t) { Log.e(TAG, "Could not open the city selector", t); toast("Clima: não foi possível abrir as opções."); }
    }

    private void refreshWeather(boolean force, boolean reportFailure) {
        refreshWeather(force, reportFailure, false);
    }

    private void refreshWeather(boolean force, boolean reportFailure, boolean connectivityTrigger) {
        try {
            final SharedPreferences prefs = preferences();
            final String city = prefs.getString(PREF_CITY, DEFAULT_CITY);
            long now = System.currentTimeMillis();
            long lastSuccess = prefs.getLong(PREF_TIME, 0);
            if (weatherTask != null) {
                if (reportFailure) toast("Atualização do clima já em andamento.");
                return;
            }
            boolean dailyDataNotFetched = !prefs.getBoolean(PREF_DAILY_FETCHED, false);
            if (!force && !dailyDataNotFetched && lastSuccess > 0 && now >= lastSuccess
                    && now - lastSuccess < WEATHER_TTL_MS) return;
            if (!force && !isNetworkConnected()) return;
            if (!force && connectivityTrigger) {
                long lastAttempt = prefs.getLong(PREF_WEATHER_ATTEMPT, 0);
                if (lastAttempt > 0 && now >= lastAttempt && now - lastAttempt < WEATHER_CONNECTIVITY_RETRY_MS) return;
            }
            prefs.edit().putLong(PREF_WEATHER_ATTEMPT, now).apply();
            if (reportFailure || TextUtils.isEmpty(prefs.getString(PREF_WEATHER, "")))
                updateWeatherDisplay("Atualizando previsão…");
            Log.i(TAG, "Weather refresh started (manual=" + reportFailure + ")");
            weatherTask = new AsyncTask<Void, Void, WeatherResult>() {
                @Override protected WeatherResult doInBackground(Void... ignored) {
                    try { return fetchWeather(city, prefs); }
                    catch (Throwable t) { Log.w(TAG, "Weather request failed; using cached value", t); return WeatherResult.error("NETWORK"); }
                }
                @Override protected void onPostExecute(WeatherResult result) {
                    weatherTask = null;
                    try {
                        if (isFinishing()) return;
                        if (!city.equalsIgnoreCase(prefs.getString(PREF_CITY, DEFAULT_CITY))) {
                            refreshWeather(true, reportFailure);
                            return;
                        }
                        if (result != null && result.ok) {
                            Log.i(TAG, "Weather refresh succeeded; updating cached conditions");
                            SharedPreferences.Editor weatherEditor = prefs.edit()
                                    .putString(PREF_TEMP, result.temperature + "°C")
                                    .putString(PREF_DESC, result.description).putInt(PREF_CODE, result.code)
                                    .putInt(PREF_IS_DAY, result.isDay ? 1 : 0)
                                    .putString(PREF_WEATHER, result.temperature + "°C · " + result.description)
                                    .putBoolean(PREF_DAILY_FETCHED, true)
                                    .putLong(PREF_TIME, System.currentTimeMillis());
                            if (result.hasDailyRange) {
                                weatherEditor.putInt(PREF_TEMP_MAX, result.temperatureMax)
                                        .putInt(PREF_TEMP_MIN, result.temperatureMin);
                            } else {
                                weatherEditor.remove(PREF_TEMP_MAX).remove(PREF_TEMP_MIN);
                            }
                            weatherEditor.apply();
                            updateWeatherDisplay(null);
                        } else {
                            Log.w(TAG, "Weather refresh returned no usable data (" + (result == null ? "null" : result.error) + ")");
                            String cached = prefs.getString(PREF_WEATHER, "");
                            updateWeatherDisplay(TextUtils.isEmpty(cached)
                                    ? (result != null && "CITY_NOT_FOUND".equals(result.error) ? "Cidade não encontrada" : "Sem dados · toque para tentar")
                                    : "Último dado salvo · offline");
                            if (reportFailure) toast("Previsão indisponível. O último dado salvo foi mantido.");
                        }
                        schedulePeriodicWeatherRefresh();
                    } catch (Throwable t) { Log.e(TAG, "Weather display update failed", t); }
                }
                @Override protected void onCancelled(WeatherResult result) {
                    weatherTask = null;
                    schedulePeriodicWeatherRefresh();
                }
            }.execute();
        } catch (Throwable t) { weatherTask = null; Log.e(TAG, "Could not start weather refresh", t); if (reportFailure) toast("Previsão indisponível."); }
    }

    private WeatherResult fetchWeather(String city, SharedPreferences prefs) throws Exception {
        double lat = Double.NaN, lon = Double.NaN;
        if (city.equalsIgnoreCase(prefs.getString(PREF_COORD_CITY, ""))) {
            lat = Double.longBitsToDouble(prefs.getLong(PREF_LAT, 0));
            lon = Double.longBitsToDouble(prefs.getLong(PREF_LON, 0));
        }
        if (Double.isNaN(lat) || Double.isNaN(lon) || (lat == 0d && lon == 0d)) {
            String encoded = URLEncoder.encode(city, "UTF-8");
            JSONObject geocode = new JSONObject(readHttps(
                    "https://geocoding-api.open-meteo.com/v1/search?name=" + encoded + "&count=1&language=pt&format=json"));
            JSONArray results = geocode.optJSONArray("results");
            if (results == null || results.length() == 0) return WeatherResult.error("CITY_NOT_FOUND");
            JSONObject place = results.getJSONObject(0);
            lat = place.getDouble("latitude"); lon = place.getDouble("longitude");
        }
        String forecast = readHttps("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min"
                + "&forecast_days=1&temperature_unit=celsius&timezone=auto");
        JSONObject response = new JSONObject(forecast);
        JSONObject current = response.getJSONObject("current");
        WeatherResult result = new WeatherResult();
        result.ok = true;
        result.temperature = (int)Math.round(current.getDouble("temperature_2m"));
        result.code = current.getInt("weather_code");
        result.isDay = current.optInt("is_day", 1) != 0;
        result.description = describeWeather(result.code);
        JSONObject daily = response.optJSONObject("daily");
        if (daily != null) {
            JSONArray maximums = daily.optJSONArray("temperature_2m_max");
            JSONArray minimums = daily.optJSONArray("temperature_2m_min");
            if (maximums != null && minimums != null && maximums.length() > 0 && minimums.length() > 0
                    && !maximums.isNull(0) && !minimums.isNull(0)) {
                double maximum = maximums.getDouble(0);
                double minimum = minimums.getDouble(0);
                if (!Double.isNaN(maximum) && !Double.isInfinite(maximum)
                        && !Double.isNaN(minimum) && !Double.isInfinite(minimum)) {
                    result.temperatureMax = (int)Math.round(maximum);
                    result.temperatureMin = (int)Math.round(minimum);
                    result.hasDailyRange = true;
                }
            }
        }
        prefs.edit().putLong(PREF_LAT, Double.doubleToLongBits(lat)).putLong(PREF_LON, Double.doubleToLongBits(lon))
                .putString(PREF_COORD_CITY, city).apply();
        return result;
    }

    private String readHttps(String address) throws Exception {
        HttpURLConnection connection = null;
        BufferedReader reader = null;
        try {
            connection = (HttpURLConnection)new URL(address).openConnection();
            connection.setConnectTimeout(5000);
            connection.setReadTimeout(5000);
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", "PhilcoOS-Ultra777/1.0 (Android 4.4)");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Connection", "close");
            if (connection instanceof HttpsURLConnection)
                ((HttpsURLConnection)connection).setSSLSocketFactory(Tls12SocketFactory.getInstance(getApplicationContext()));
            else throw new SecurityException("Weather provider must use HTTPS");
            int response = connection.getResponseCode();
            if (response < 200 || response >= 300) throw new java.io.IOException("Weather HTTP status " + response);
            InputStream stream = connection.getInputStream();
            reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"));
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (body.length() + line.length() > 128 * 1024) throw new java.io.IOException("Weather response too large");
                body.append(line);
            }
            return body.toString();
        } finally {
            if (reader != null) try { reader.close(); } catch (Throwable ignored) { }
            if (connection != null) connection.disconnect();
        }
    }

    private String describeWeather(int code) {
        if (code == 0) return "Céu limpo";
        if (code == 1) return "Predomínio de sol";
        if (code == 2) return "Parcialmente nublado";
        if (code == 3) return "Nublado";
        if (code == 45 || code == 48) return "Neblina";
        if (code >= 51 && code <= 57) return "Garoa";
        if (code >= 61 && code <= 67) return "Chuva";
        if (code >= 71 && code <= 77) return "Neve";
        if (code >= 80 && code <= 82) return "Pancadas de chuva";
        if (code >= 85 && code <= 86) return "Neve";
        if (code >= 95) return "Trovoadas";
        return "Condição variável";
    }

    /** Offline trivia shown on the standby bar; rotates once per day of the year. */
    private static final String[] DAY_FACTS = {
            "O primeiro controle remoto de TV, de 1950, era chamado de Lazy Bones e ligado por cabo.",
            "Uma TV de plasma dos anos 90 consumia mais energia que uma geladeira moderna.",
            "O sinal de TV digital brasileiro usa o padrão ISDB-Tb, também adotado no Japão e em países da América do Sul.",
            "Pixel vem de picture element, ou elemento de imagem.",
            "O HDMI transmite vídeo e áudio pelo mesmo cabo desde 2002.",
            "A palavra televisão vem do grego tele (longe) e do latim visio (visão).",
            "O Wi-Fi usa as mesmas ondas de micro-ondas do forno, só que com potência milhares de vezes menor.",
            "O Android foi anunciado em 2007, no mesmo ano do primeiro iPhone.",
            "O primeiro vídeo do YouTube se chama Me at the zoo e tem 19 segundos.",
            "LCD significa Liquid Crystal Display, ou display de cristal líquido.",
            "LED na verdade é uma TV LCD com iluminação de diodos emissores de luz.",
            "O som surround 5.1 usa seis canais: cinco caixas e um subwoofer.",
            "A resolução Full HD tem exatamente 2.073.600 pixels.",
            "O Bluetooth foi batizado em homenagem a um rei dinamarquês do século X.",
            "O HDR aumenta o contraste entre o preto e o branco da imagem, não só o brilho.",
            "Um cabo de rede pode alcançar 100 metros sem perda de sinal.",
            "O protocolo da internet completou 50 anos em 2019.",
            "Antes do controle remoto, trocar de canal exigia levantar do sofá.",
            "O YouTube responde por mais da metade do tráfego de vídeo do mundo.",
            "O primeiro computador eletrônico pesava 30 toneladas.",
            "Cada segunda do vídeo a 60 fps tem 60 imagens completas.",
            "A Lua se afasta da Terra cerca de 3,8 centímetros por ano.",
            "A luz do Sol leva pouco mais de 8 minutos para chegar aqui.",
            "O processador desta TV tem quatro núcleos projetados para imagem em tempo real.",
            "O primeiro SMS da história dizia apenas Merry Christmas.",
            "A Nuvem de Magalhães é visível a olho nu no céu do sul do Brasil.",
            "O vento é ar em movimento, gerado pelo aquecimento desigual do planeta.",
            "Um raio pode chegar a 30 mil graus Celsius, cinco vezes mais quente que a superfície do Sol.",
            "O brilho das estrelas que você vê pode ter partido delas há séculos.",
            "O som não viaja no vácuo: no espaço, ninguém ouviria uma explosão.",
            "A água cobre cerca de 71% da superfície da Terra.",
            "O coração de uma baleia-azul é do tamanho de um carro pequeno.",
            "Um dia em Vênus dura mais que um ano de Vênus.",
            "O mel não estraga: potes com milhares de anos continuam comestíveis.",
            "A Amazonas é o rio com maior volume de água do planeta.",
            "Os polvos têm três corações e sangue azul.",
            "A velocidade da luz é de 299.792 km por segundo.",
            "A Grande Muralha da China não é visível da Lua a olho nu.",
            "O café foi introduzido no Brasil em 1727.",
            "Existem mais árvores na Terra do que estrelas na Via Láctea.",
            "O gelo flutua porque água congelada é menos densa que a líquida.",
            "O primeiro e-mail da história foi enviado em 1971.",
            "As abelhas se comunicam dançando para indicar onde há flores.",
            "A Torre Eiffel cresce até 15 centímetros no verão, pelo calor.",
            "O desenho animado mais longo da TV americana estreou em 1989.",
            "Cerca de 90% dos dados do mundo foram criados nos últimos anos.",
            "O maior Tyrannosaurus rex já escavado media mais de 12 metros de comprimento.",
            "A Atmosfera terrestre espalha a luz azul: por isso o céu é azul.",
            "Os relâmpagos produzem ozônio e ajudam a renovar a camada que protege do Sol.",
            "Um único fio de seda da aranha é mais resistente que o aço do mesmo peso.",
            "A palavra robot vem do tcheco robota, que significa trabalho forçado.",
            "O coração humano bate cerca de 100 mil vezes por dia.",
            "A Antártica é o maior deserto do mundo.",
            "O primeiro jogo de videogame popular, Pong, foi lançado em 1972.",
            "As nuvens podem pesar milhões de quilos e continuar no ar.",
            "O idioma mais falado do mundo por falantes nativos é o mandarim.",
            "O som viaja 4 vezes mais rápido na água do que no ar.",
            "A primeira mensagem telefônica foi Dá-me aqui o telefone, Sr. Watson.",
            "Um raio cai na Terra cerca de 100 vezes por segundo.",
            "O universo visível tem mais estrelas do que grãos de areia na Terra.",
            "O atalho Ctrl+C e Ctrl+v foi criado em 1983.",
            "As girafas têm a mesma quantidade de vértebras no pescoço que os humanos: sete.",
            "O Sol representa 99,86% de toda a massa do Sistema Solar.",
            "A energia que a Terra recebe do Sol em uma hora daria para abastecer o mundo por um ano.",
            "O papel é reciclável cerca de sete vezes antes de as fibras se desmancharem.",
            "A luz de uma vela é chamada de luminosidade de uma candela.",
            "O primeiro alarme-relógio tocava às 4 da manhã.",
            "As impressões digitais de um coala são quase idênticas às humanas.",
            "O satélite artificial mais antigo em órbita tem mais de 60 anos.",
            "O Brasil tem o maior acervo de floresta tropical do planeta.",
            "A palavra widget vem de gadget, termo do século XX para dispositivo pequeno.",
            "Venus é o planeta mais quente do Sistema Solar, não Mercúrio.",
            "Os olhos humanos conseguem distinguir cerca de 10 milhões de cores.",
            "O primeiro mouse de computador era feito de madeira.",
            "As formigas não têm pulmões; respiram por pequenos orifícios.",
            "O telescópio espacial Hubble orbita a Terra há mais de três décadas.",
            "O vidro é 100% reciclável e perde nada de qualidade no processo.",
            "A tarde mais longa do ano no sul do Brasil passa de 14 horas de luz.",
            "O primeiro e-mail entre dois países foi enviado em 1976 pela rainha Elizabeth II.",
            "Um trovão é ouvido até 40 quilômetros de distância.",
            "Os pinguins vivem naturalmente apenas no hemisfério sul.",
            "A palavra byte é a contração de binary term.",
            "O tempo de uma máquina de lavar elétrica moderna é menor que o das antigas por causa dos motores de indução.",
            "O mar pode estar a até 11 quilômetros de profundidade, na Fossa das Marianas.",
            "O maior deserto de areia, o Saara, é só o terceiro maior deserto da Terra.",
            "A bússola foi inventada na China, há mais de 2 mil anos.",
            "O nome Android foi inspirado em robôs com forma humana, os androides.",
            "A luz do brilho de Sirius, a estrela mais brilhante do céu, é reflexo da sua temperatura altíssima."
    };

    private String factOfTheDay() {
        Calendar now = Calendar.getInstance();
        int dayOfYear = now.get(Calendar.DAY_OF_YEAR);
        return DAY_FACTS[dayOfYear % DAY_FACTS.length];
    }

    private void showScenePicker() {
        try {
            if (isFinishing()) return;
            final String[] scenes = {"Lago alpino", "Luz dourada", "Mar de nuvens",
                    "Árvore ao entardecer", "Luz entre nuvens", "Montanha ao nascer do sol",
                    "Montanha azul", "Montanha noturna", "Lago glacial", "Leão monocromático",
                    "Montanhas douradas", "Cruz na neblina", "Céu violeta", "Mar ao entardecer",
                    "Praia violeta"};
            // Clamp: o pref pode conter indice de uma versao com lista diferente —
            // sem isso scenes[original] quebraria a dialog com OOB.
            final int original = Math.max(0, Math.min(scenes.length - 1,
                    preferences().getInt(PREF_SCENE, AuroraBackdropView.AURORA)));
            final int[] current = {original};
            final Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);
            // Cancel (BACK) restores the previous landscape; OK commits the previewed one.
            dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
                @Override public void onCancel(DialogInterface ignored) {
                    if (backdrop != null) backdrop.setScene(original);
                }
            });

            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(24), dp(16), dp(24), dp(14));
            panel.setBackgroundDrawable(panelGlassBackground());
            panel.addView(text("Paisagem da tela inicial", 23, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)));
            TextView hint = text("◀ ▶ navega com prévia ao vivo · OK aplica · VOLTAR cancela", 13,
                    0xB8E8EEF6, Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams hintParams = wrap();
            hintParams.topMargin = dp(4);
            panel.addView(hint, hintParams);

            FrameLayout previewFrame = new FrameLayout(this);
            final AuroraBackdropView preview = new AuroraBackdropView(this);
            preview.setScene(original);
            previewFrame.addView(preview, new FrameLayout.LayoutParams(-1, dp(180)));
            GradientDrawable frameBackground = new GradientDrawable();
            frameBackground.setCornerRadius(dp(12));
            frameBackground.setColor(0x14000000);
            frameBackground.setStroke(dp(1), 0x40FFFFFF);
            previewFrame.setBackgroundDrawable(frameBackground);
            LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, dp(182));
            previewParams.topMargin = dp(12);
            panel.addView(previewFrame, previewParams);

            LinearLayout caption = new LinearLayout(this);
            caption.setOrientation(LinearLayout.HORIZONTAL);
            caption.setGravity(Gravity.CENTER_VERTICAL);
            TextView leftArrow = text("◀", 15, 0x9CEBF1F8, Typeface.create("sans-serif", Typeface.NORMAL));
            caption.addView(leftArrow, new LinearLayout.LayoutParams(dp(24), dp(24)));
            final TextView captionName = text(scenes[original], 17, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            captionName.setSingleLine(true);
            captionName.setEllipsize(TextUtils.TruncateAt.END);
            captionName.setGravity(Gravity.CENTER);
            caption.addView(captionName, new LinearLayout.LayoutParams(0, dp(24), 1f));
            TextView rightArrow = text("▶", 15, 0x9CEBF1F8, Typeface.create("sans-serif", Typeface.NORMAL));
            caption.addView(rightArrow, new LinearLayout.LayoutParams(dp(24), dp(24)));
            LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, dp(24));
            captionParams.topMargin = dp(12);
            panel.addView(caption, captionParams);

            final TextView indexLabel = text((original + 1) + " de " + scenes.length, 12, 0xB8E8EEF6,
                    Typeface.create("sans-serif", Typeface.NORMAL));
            indexLabel.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams indexParams = new LinearLayout.LayoutParams(-1, dp(16));
            indexParams.topMargin = dp(3);
            panel.addView(indexLabel, indexParams);

            // Acoes de foto criadas abaixo; quando uma delas tem foco o teclado
            // pertence a ela (setas navegam, OK clica).
            final View[] footerButtons = new View[2];
            final DialogInterface.OnKeyListener pickerKeys = new DialogInterface.OnKeyListener() {
                @Override public boolean onKey(DialogInterface ignored, int keyCode, KeyEvent event) {
                    if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
                    View focusedNow = dialog.getCurrentFocus();
                    if (focusedNow != null
                            && (focusedNow == footerButtons[0] || focusedNow == footerButtons[1]))
                        return false;
                    if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                        int direction = keyCode == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1;
                        current[0] = (current[0] + direction + scenes.length) % scenes.length;
                        preview.setScene(current[0]);
                        captionName.setText(scenes[current[0]]);
                        indexLabel.setText((current[0] + 1) + " de " + scenes.length);
                        return true;
                    }
                    if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                        try {
                            preferences().edit().putInt(PREF_SCENE, current[0]).apply();
                            if (backdrop != null) backdrop.setScene(current[0]);
                        } catch (Throwable t) {
                            Log.e(TAG, "Could not change landscape", t);
                            toast("Não foi possível trocar a paisagem.");
                        }
                        dialog.dismiss();
                        return true;
                    }
                    return false;
                }
            };
            dialog.setOnKeyListener(pickerKeys);
            scenePickerDialog = dialog;
            scenePickerKeyHandler = pickerKeys;
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface ignored) {
                    if (scenePickerDialog == dialog) scenePickerDialog = null;
                    scenePickerKeyHandler = null;
                }
            });

            // Acoes de foto no mesmo vidro dos demais menus (antes eram botoes
            // cinza padrao do Android, que quebravam a identidade 3D).
            LinearLayout photoRow = new LinearLayout(this);
            photoRow.setOrientation(LinearLayout.HORIZONTAL);
            photoRow.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams photoRowParams = new LinearLayout.LayoutParams(-1, dp(44));
            photoRowParams.topMargin = dp(14);
            final TextView photoButton = quickPanelButton("Fotos da galeria", 0xFF80DEEA);
            photoButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { dialog.dismiss(); showPhotoPicker(); }
            });
            LinearLayout.LayoutParams photoButtonParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            photoButtonParams.rightMargin = dp(5);
            photoRow.addView(photoButton, photoButtonParams);
            final TextView clearButton = quickPanelButton("Limpar foto", 0xFFF0D693);
            clearButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    preferences().edit().remove(PREF_WALLPAPER_PHOTO_URI).apply();
                    if (backdrop != null) backdrop.clearPhoto();
                    toast("Paisagem padrão restaurada.");
                    dialog.dismiss();
                }
            });
            LinearLayout.LayoutParams clearButtonParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            clearButtonParams.leftMargin = dp(5);
            photoRow.addView(clearButton, clearButtonParams);
            panel.addView(photoRow, photoRowParams);
            // O painel mantem o foco por padrao (setas = previa) e DOWN leva as
            // acoes de foto; nelas o listener do dialogo devolve o teclado.
            panel.setId(View.generateViewId());
            panel.setFocusable(true);
            panel.setFocusableInTouchMode(true);
            footerButtons[0] = photoButton;
            footerButtons[1] = clearButton;
            photoButton.setNextFocusUpId(panel.getId());
            clearButton.setNextFocusUpId(panel.getId());
            clearButton.setNextFocusLeftId(photoButton.getId());
            photoButton.setNextFocusRightId(clearButton.getId());
            panel.setNextFocusDownId(photoButton.getId());

            applyMenuTilt(panel);
            dialog.setContentView(menuShell(panel));
            dialog.show();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawableResource(android.R.color.transparent);
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.dimAmount = 0.66f;
                window.setAttributes(attrs);
                window.setLayout(Math.min(dp(620) + dp(MENU_SHELL_PAD_DP) * 2,
                                getResources().getDisplayMetrics().widthPixels - dp(48)),
                        WindowManager.LayoutParams.WRAP_CONTENT);
            }
            panel.requestFocus();
        } catch (Throwable t) { Log.e(TAG, "Could not show landscape picker", t); toast("Paisagens indisponíveis."); }
    }

    private void loadPhotoWallpaper() {
        String uri = preferences().getString(PREF_WALLPAPER_PHOTO_URI, null);
        if (uri == null || uri.trim().length() == 0) return;
        final String target = uri;
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap bmp = decodeSampledPhoto(target, 1280, 720);
                if (bmp == null) return;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing() || backdrop == null) { if (bmp != null && !bmp.isRecycled()) bmp.recycle(); return; }
                        backdrop.setPhotoBitmap(bmp);
                    }
                });
            }
        }, "photo-wallpaper-load").start();
    }

    private Bitmap decodeSampledPhoto(String uriString, int reqWidth, int reqHeight) {
        try {
            android.net.Uri uri = android.net.Uri.parse(uriString);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            InputStream first = getContentResolver().openInputStream(uri);
            if (first == null) return null;
            BitmapFactory.decodeStream(first, null, opts);
            try { first.close(); } catch (Throwable ignored) {}
            int scale = 1;
            while (opts.outWidth / scale > reqWidth || opts.outHeight / scale > reqHeight) scale *= 2;
            opts.inJustDecodeBounds = false;
            opts.inSampleSize = Math.max(1, scale);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            opts.inDither = true;
            InputStream second = getContentResolver().openInputStream(uri);
            if (second == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(second, null, opts);
            try { second.close(); } catch (Throwable ignored) {}
            return bmp;
        } catch (Throwable t) { Log.w(TAG, "Could not decode photo wallpaper", t); return null; }
    }

    private void showPhotoPicker() {
        if (isFinishing()) return;
        new Thread(new Runnable() {
            @Override public void run() {
                final ArrayList<String> names = new ArrayList<String>();
                final ArrayList<String> uris = new ArrayList<String>();
                Cursor cursor = null;
                try {
                    String[] projection = { MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME };
                    cursor = getContentResolver().query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            projection, null, null, MediaStore.Images.Media.DATE_ADDED + " DESC");
                    if (cursor != null) {
                        int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                        int nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME);
                        int count = 0;
                        while (cursor.moveToNext() && count < 60) {
                            long id = cursor.getLong(idCol);
                            String name = cursor.getString(nameCol);
                            if (name == null || name.trim().length() == 0) name = "Foto " + id;
                            names.add(name);
                            uris.add(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id).toString());
                            count++;
                        }
                    }
                } catch (Throwable t) { Log.w(TAG, "Could not query photos", t); }
                finally { if (cursor != null) try { cursor.close(); } catch (Throwable ignored) {} }
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        if (names.isEmpty()) { toast("Nenhuma foto encontrada na galeria."); return; }
                        final String[] items = names.toArray(new String[names.size()]);
                        new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Escolher foto de parede")
                            .setItems(items, new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface dialog, int which) {
                                    final String chosen = uris.get(which);
                                    dialog.dismiss();
                                    applyPhotoWallpaper(chosen);
                                }
                            })
                            .setNegativeButton("Cancelar", null)
                            .show();
                    }
                });
            }
        }, "photo-picker").start();
    }

    private void applyPhotoWallpaper(final String uriString) {
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = decodeSampledPhoto(uriString, 1280, 720);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) { if (bmp != null && !bmp.isRecycled()) bmp.recycle(); return; }
                        if (bmp == null) { toast("Não foi possível carregar a foto."); return; }
                        if (backdrop != null) backdrop.setPhotoBitmap(bmp);
                        preferences().edit().putString(PREF_WALLPAPER_PHOTO_URI, uriString).apply();
                        toast("Foto aplicada como papel de parede.");
                    }
                });
            }
        }, "photo-apply").start();
    }

    private void showModalDialog(final AlertDialog dialog) {
        if (dialog == null || isFinishing()) return;
        dismissDialogSafely(activeModalDialog);
        activeModalDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface ignored) {
                if (activeModalDialog == dialog) activeModalDialog = null;
            }
        });
        dialog.show();
    }

    private void dismissDialogSafely(Dialog dialog) {
        if (dialog != null && dialog.isShowing()) {
            try { dialog.dismiss(); } catch (Throwable ignored) { }
        }
    }

    private void updateSystemIndicators() {
        updateWifiIndicator();
        updateVolumeIndicator();
    }

    private void ensureQuickControlWorker() {
        if (quickControlWorker != null) return;
        quickControlThread = new HandlerThread("PhilcoRealtekControls");
        quickControlThread.start();
        quickControlWorker = new Handler(quickControlThread.getLooper());
    }

    private boolean isNetworkConnected() {
        try {
            ConnectivityManager connectivity = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo active = connectivity == null ? null : connectivity.getActiveNetworkInfo();
            return active != null && active.isConnected();
        } catch (Throwable t) {
            Log.w(TAG, "Could not read network connectivity", t);
            return false;
        }
    }

    private void updateWifiIndicator() {
        try {
            WifiManager wifi = (WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifi == null) {
                setWifiSignal(WifiSignal.unavailable());
                return;
            }
            if (!wifi.isWifiEnabled()) {
                setWifiSignal(WifiSignal.disconnected());
                return;
            }
            ConnectivityManager connectivity = (ConnectivityManager)getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo wifiNetwork = connectivity == null ? null
                    : connectivity.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            WifiInfo info = wifi.getConnectionInfo();
            boolean connected = wifiNetwork == null
                    ? info != null && info.getNetworkId() >= 0
                    : wifiNetwork.isConnected();
            if (!connected) {
                setWifiSignal(WifiSignal.disconnected());
                return;
            }
            setWifiSignal(info == null ? WifiSignal.unavailable() : WifiSignal.fromRssi(info.getRssi()));
            if (info != null) {
                String ssid = info.getSSID() == null ? "" : info.getSSID().replace("\"", "");
                if (!"<unknown ssid>".equalsIgnoreCase(ssid)) lastWifiSsid = ssid;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not read Wi-Fi state", t);
            setWifiSignal(WifiSignal.unavailable());
        }
    }

    private void setWifiSignal(WifiSignal signal) {
        wifiSignal = signal == null ? WifiSignal.unavailable() : signal;
        applyWifiSignalToViews();
        updateIdleScreensaverContent();
        updateDynamicBar();
    }

    private int wifiDrawableForBars(int bars) {
        if (bars <= 0) return R.drawable.philco_wifi_off;
        switch (bars) {
            case 1: return R.drawable.philco_wifi_1;
            case 2: return R.drawable.philco_wifi_2;
            case 3: return R.drawable.philco_wifi_3;
            case 4: return R.drawable.philco_wifi_4;
            default: return R.drawable.philco_wifi_off;
        }
    }

    private void applyWifiSignalToViews() {
        if (wifiSignal == null) return;
        int image = wifiDrawableForBars(wifiSignal.bars);
        String label = wifiSignal.label;
        int tint = wifiStateColor(wifiSignal);
        if (wifiGlyph != null) {
            wifiGlyph.setImageResource(image);
            wifiGlyph.setColorFilter(tint);
            wifiGlyph.setContentDescription(label);
        }
        if (wifiStatusView != null) {
            wifiStatusView.setText(label);
            wifiStatusView.setTextColor(tint);
        }
        if (saverWifiGlyph != null) {
            // Vector glyph: the arc count itself encodes signal strength (0–4).
            saverWifiGlyph.setLevel(wifiSignal.connected ? Math.max(1, wifiSignal.bars) : 0);
            saverWifiGlyph.setColor(tint);
            saverWifiGlyph.setContentDescription(label);
        }
        if (saverWifiStatusView != null) {
            saverWifiStatusView.setText(label);
            saverWifiStatusView.setTextColor(tint);
        }
    }

    /** Visual-only state coding: white when healthy, amber when degraded, grey when offline. */
    private static int wifiStateColor(WifiSignal signal) {
        if (!signal.connected) return 0xFFB9C1CD;
        if (!signal.rssiAvailable || signal.bars <= 2) return 0xFFE8C083;
        return 0xFFF2F6FC;
    }

    @SuppressLint("WrongConstant") // "tv" is Realtek's vendor Context service name.
    private void updateVolumeIndicator() {
        try {
            ensureQuickControlWorker();
            quickControlWorker.post(new Runnable() {
                @Override public void run() {
                    try {
                        Object tvManager = getSystemService("tv");
                        AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                        final int current = getMediaVolumePercent(audio);
                        final boolean muted = isRealtekMuted(tvManager, audio, -1);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (volumeGlyph == null || volumeStatusView == null || isFinishing()) return;
                                boolean silent = muted || current == 0;
                                // Compact single-wave icon through 50%; two waves only above half volume.
                                volumeGlyph.setLevel(silent ? 0 : (current <= 50 ? 2 : 4));
                                volumeGlyph.setMuted(silent);
                                 updateMuteOverlay(silent);
                                volumeStatusView.setText((muted ? "Mudo · " : "") + current + " / 100");
                                volumeGlyph.setContentDescription("Volume da TV " + current + " de 100"
                                        + (muted ? ", mudo" : ""));
                                lastVolumePercent = current;
                                lastVolumeMuted = muted;
                                updateIdleScreensaverContent();
                                updateDynamicBar();
                            }
                        });
                    } catch (final Throwable t) {
                        Log.w(TAG, "Could not read Realtek TV volume", t);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (volumeGlyph != null && volumeStatusView != null && !isFinishing()) {
                                    volumeGlyph.setLevel(0);
                                    volumeGlyph.setMuted(false);
                                     updateMuteOverlay(false);
                                    volumeStatusView.setText("Áudio indisponível");
                                    updateIdleScreensaverContent();
                                }
                            }
                        });
                    }
                }
            });
        } catch (Throwable t) { Log.w(TAG, "Could not queue Realtek volume read", t); }
    }

    private void updateMuteOverlay(boolean visible) {
        if (muteOverlay != null) muteOverlay.setVisibility(visible && !isIdleScreensaverVisible()
                ? View.VISIBLE : View.GONE);
    }

    private void registerSystemReceiver() {
        try {
            if (systemReceiver != null) return;
            systemReceiver = new BroadcastReceiver() {
                @Override public void onReceive(Context context, Intent intent) {
                    try {
                        String action = intent == null ? "" : intent.getAction();
                        if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                            dismissQuickControlsForStandby("screen off broadcast");
                        } else if (VOLUME_CHANGED_ACTION.equals(action)) {
                            enforcePersistedMediaMute();
                            updateVolumeIndicator();
                        }
                        else if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                            updateWifiIndicator();
                            if (isNetworkConnected()) {
                                foregroundHandler.removeCallbacks(connectivityWeatherRefresh);
                                foregroundHandler.postDelayed(connectivityWeatherRefresh,
                                        WEATHER_CONNECTIVITY_DEBOUNCE_MS);
                            }
                        }
                        else updateWifiIndicator();
                    } catch (Throwable t) { Log.w(TAG, "System status update failed", t); }
                }
            };
            IntentFilter filter = new IntentFilter();
            filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
            filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
            filter.addAction(WifiManager.RSSI_CHANGED_ACTION);
            filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            filter.addAction(VOLUME_CHANGED_ACTION);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            registerReceiver(systemReceiver, filter);
        } catch (Throwable t) { systemReceiver = null; Log.w(TAG, "Could not register status receiver", t); }
    }

    private void registerTimeReceiver() {
        try {
            if (timeReceiver != null) return;
            timeReceiver = new BroadcastReceiver() {
                @Override public void onReceive(Context context, Intent intent) {
                    try { updateClock(); } catch (Throwable t) { Log.w(TAG, "Clock update failed", t); }
                }
            };
            IntentFilter filter = new IntentFilter(Intent.ACTION_TIME_TICK);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            registerReceiver(timeReceiver, filter);
        } catch (Throwable t) { timeReceiver = null; Log.w(TAG, "Could not register clock receiver", t); }
    }

    @Override protected void onResume() {
        super.onResume();
        if (padRawInput == null) {
            padRawInput = new PadRawInput(foregroundHandler, new PadRawInput.Listener() {
                @Override public void onPadAxis(int dx, int dy) { handlePadAxis(dx, dy); }
            });
        }
        padRawInput.start();
        try {
            homeActive = true;
            PlayerStateRepository playbackRepository = PlayerStateRepository.get();
            playbackRepository.addObserver(homePlaybackObserver);
            PlaybackState playback = playbackRepository.getState();
            updateNowPlaying(playback);
            if (playback != null && playback.track != null
                    && (playback.status == PlaybackState.Status.PLAYING
                    || playback.status == PlaybackState.Status.PAUSED)) {
                try {
                    homeMusicBound = bindService(new Intent(this, MusicPlaybackService.class),
                            homeMusicConnection, Context.BIND_AUTO_CREATE);
                } catch (Throwable t) { homeMusicBound = false; Log.w(TAG, "Home mini-player bind failed", t); }
            }
            int pendingBacklight = preferences().getInt(PREF_SAVER_BACKLIGHT_ORIGINAL, -1);
            if (pendingBacklight >= 0) {
                saverOriginalBacklight = pendingBacklight;
                restoreBacklightAfterIdle();
            }
            lastHomeInteraction = SystemClock.elapsedRealtime();
            scheduleHomeIdleMonitor();
            scheduleNewsCycle();
            registerTimeReceiver(); registerSystemReceiver();
            registerRemoteReceiver(); syncRemoteState();
            recoverPersistedMediaMute();
            updateClock(); updateSystemIndicators(); updateSourceIndicator();
            if (refreshWeatherWhenHomeResumes) {
                refreshWeatherWhenHomeResumes = false;
                refreshWeather(true, false);
            } else {
                refreshWeather(false, false);
            }
            schedulePeriodicWeatherRefresh();
            if (returnFocusToMusicEntry) {
                returnFocusToMusicEntry = false;
                final View musicEntry = findViewById(R.id.tile_settings);
                if (musicEntry != null) musicEntry.post(new Runnable() {
                    @Override public void run() {
                        if (!isIdleScreensaverVisible()) musicEntry.requestFocus();
                    }
                });
            }
            if (returnFocusToGames) {
                returnFocusToGames = false;
                restoreGamesFocus();
            } else if (getCurrentFocus() == null) {
                // App externo pode devolver a Home sem foco (janela trocada): sem
                // semente o D-pad morre no decor. Reassenta no primeiro tile.
                final View seedTile = findViewById(R.id.tile_smarttube);
                if (seedTile != null) seedTile.post(new Runnable() {
                    @Override public void run() {
                        if (!isIdleScreensaverVisible()) seedTile.requestFocus();
                    }
                });
            }
            checkGamingModeResume();
        } catch (Throwable t) { Log.e(TAG, "Resume recovery failed", t); }
    }

    @Override protected void onPause() {
        if (padRawInput != null) padRawInput.stop();
        padAxisX = 0; padAxisY = 0;
        foregroundHandler.removeCallbacks(padAxisRepeat);
        dismissQuickControlsForStandby("activity pause");
        homeActive = false;
        PlayerStateRepository.get().removeObserver(homePlaybackObserver);
        foregroundHandler.removeCallbacks(homePlaybackProgressTick);
        foregroundHandler.removeCallbacks(newsCycleRunnable);
        if (homeMusicBound) {
            try { unbindService(homeMusicConnection); } catch (Throwable t) { Log.w(TAG, "Mini-player unbind failed", t); }
            homeMusicBound = false;
        }
        homeMusicService = null;
        foregroundHandler.removeCallbacks(homeIdleMonitor);
        foregroundHandler.removeCallbacks(periodicWeatherRefresh);
        foregroundHandler.removeCallbacks(connectivityWeatherRefresh);
        foregroundHandler.removeCallbacks(dynamicBarHide);
        if (isIdleScreensaverVisible()) finishDismissIdleScreensaver();
        else restoreBacklightAfterIdle();
        unregisterSafely(timeReceiver); timeReceiver = null;
        if (remoteReceiverRegistered) {
            unregisterSafely(remoteStateReceiver);
            remoteReceiverRegistered = false;
        }
        if (!preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) {
            unregisterSafely(systemReceiver); systemReceiver = null;
        }
        if (weatherTask != null) {
            try { weatherTask.cancel(true); } catch (Throwable t) { Log.w(TAG, "Weather task cancellation failed", t); }
            weatherTask = null;
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        try {
            if (padRawInput != null) { padRawInput.stop(); padRawInput = null; }
            PlayerStateRepository.get().removeObserver(homePlaybackObserver);
            foregroundHandler.removeCallbacksAndMessages(null);
            sourceHandler.removeCallbacksAndMessages(null);
            pendingInputVerification = null;
            dismissDialogSafely(joystickControlDialog); joystickControlDialog = null;
            dismissDialogSafely(quickControlsDialog); quickControlsDialog = null;
            dismissDialogSafely(systemStatusDialog); systemStatusDialog = null;
            dismissDialogSafely(activeModalDialog); activeModalDialog = null;
            dismissDialogSafely(scenePickerDialog); scenePickerDialog = null;
            scenePickerKeyHandler = null;
            if (weatherTask != null) {
                try { weatherTask.cancel(true); } catch (Throwable ignored) { }
                weatherTask = null;
            }
            if (homeMusicBound) {
                try { unbindService(homeMusicConnection); } catch (Throwable ignored) { }
                homeMusicBound = false;
            }
            homeMusicService = null;
            restoreBacklightAfterIdle();
            unregisterSafely(systemReceiver); systemReceiver = null;
            unregisterSafely(timeReceiver); timeReceiver = null;
            // Let the queued backlight restoration run before the worker exits.
            if (quickControlThread != null) quickControlThread.quitSafely();
        } catch (Throwable t) { Log.w(TAG, "Could not stop quick-control worker", t); }
        super.onDestroy();
    }

    private void unregisterSafely(BroadcastReceiver receiver) {
        if (receiver == null) return;
        try { unregisterReceiver(receiver); } catch (Throwable t) { Log.w(TAG, "Receiver cleanup failed", t); }
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (isShoulderButton(keyCode)) shoulderPressed.remove(keyCode);
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && volumeUpUnmuteKeyHeld) {
            volumeUpUnmuteKeyHeld = false;
            return true;
        }
        if (preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)
                && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) return true;
        return super.onKeyUp(keyCode, event);
    }

    private void recoverPersistedMediaMute() {
        if (!preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
        ensureQuickControlWorker();
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    SharedPreferences prefs = preferences();
                    if (!prefs.getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
                    int saved = prefs.getInt(PREF_MEDIA_MUTE_VOLUME, -1);
                    if (saved <= 0) throw new IllegalStateException("Persisted mute has no valid restore volume");
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    int current = getMediaVolumeIndex(audio);
                    if (current != 0) setMediaVolumeIndex(audio, 0);
                    int readBack = getMediaVolumeIndex(audio);
                    Log.i(TAG, "Persisted media mute recovery: saved=" + saved + ", before=" + current
                            + ", readBack=" + readBack);
                    if (readBack != 0) throw new IllegalStateException("Could not reapply persisted media mute");
                } catch (Throwable t) { Log.e(TAG, "Persisted media mute recovery failed", t); }
            }
        });
    }

    private void enforcePersistedMediaMute() {
        if (!preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
        ensureQuickControlWorker();
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    SharedPreferences prefs = preferences();
                    if (!prefs.getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    int current = getMediaVolumeIndex(audio);
                    if (current != 0) {
                        int saved = prefs.getInt(PREF_MEDIA_MUTE_VOLUME, -1);
                        if (saved > 0) {
                            setMediaVolumeIndex(audio, saved);
                            if (getMediaVolumeIndex(audio) != saved)
                                throw new IllegalStateException("Could not restore saved media volume after volume-up");
                            Log.i(TAG, "Positive STREAM_MUSIC volume cleared persisted mute and restored saved index=" + saved);
                        } else {
                            Log.w(TAG, "Positive STREAM_MUSIC volume cleared persisted mute; saved index unavailable");
                        }
                        if (!prefs.edit().putBoolean(PREF_MEDIA_MUTE_ACTIVE, false)
                                .remove(PREF_MEDIA_MUTE_VOLUME).commit())
                            throw new IllegalStateException("Could not clear persisted media mute after volume-up");
                        return;
                    }
                    if (getMediaVolumeIndex(audio) != 0)
                        throw new IllegalStateException("Could not maintain persisted media mute");
                } catch (Throwable t) { Log.e(TAG, "Could not maintain persisted media mute", t); }
            }
        });
    }

    private void launchSmartTube() {
        try {
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage("org.smarttube.stable");
            startExternal(intent, "SmartTube não encontrado. Instale uma versão compatível.");
        } catch (Throwable t) { Log.e(TAG, "SmartTube launch failed", t); toast("Não foi possível abrir o SmartTube."); }
    }

    private void launchMoonlight() { startGamingMode(); }

    private void startGamingMode() {
        // Etapa 6 (Lote A): Gaming Mode com Moonlight.
        try {
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage("com.limelight");
            if (intent == null) {
                toast("Moonlight nao encontrado. Instale o Moonlight para jogar via streaming.");
                return;
            }
            // 1. Salva estado da musica e pausa (se estiver tocando).
            saveAndPauseMusicForGaming();
            // 2. Marca Gaming Mode ativo + chip na Dynamic Bar.
            gamingModeActive = true;
            SharedPreferences prefs = preferences();
            prefs.edit().putBoolean(PREF_GAMING_MODE_ACTIVE, true).apply();
            setDynP0Gaming(true);
            // 3. IP do host (informado pelo usuario; PhilcoOS nao le configs do Moonlight).
            if (gamingHostIp == null || gamingHostIp.trim().length() == 0) {
                gamingHostIp = prefs.getString(PREF_GAMING_HOST_IP, null);
            }
            if (gamingHostIp == null || gamingHostIp.trim().length() == 0) {
                promptGamingHostIp(new Runnable() {
                    @Override public void run() { runGamingTcpTestAndLaunch(intent); }
                });
                return;
            }
            runGamingTcpTestAndLaunch(intent);
        } catch (Throwable t) { Log.e(TAG, "Gaming mode start failed", t); toast("Não foi possível iniciar o modo jogo."); cleanupGamingMode(); }
    }

    private void saveAndPauseMusicForGaming() {
        try {
            PlaybackState state = PlayerStateRepository.get().getState();
            if (state != null && state.track != null) {
                gamingSavedTrackUri = state.track.uri == null ? null : state.track.uri.toString();
                gamingSavedPositionMs = state.positionMs;
                gamingSavedWasPlaying = (state.status == PlaybackState.Status.PLAYING);
                SharedPreferences prefs = preferences();
                prefs.edit()
                    .putString(PREF_GAMING_SAVED_TRACK_URI, gamingSavedTrackUri)
                    .putLong(PREF_GAMING_SAVED_POSITION_MS, gamingSavedPositionMs)
                    .putBoolean(PREF_GAMING_SAVED_WAS_PLAYING, gamingSavedWasPlaying)
                    .apply();
            }
            if (homeMusicService != null && homeMusicBound) {
                try { if (gamingSavedWasPlaying) homeMusicService.pause(); } catch (Throwable ignored) {}
            }
            // Player mantido preparado (pause apenas); resume() retoma sem recarregar.
        } catch (Throwable t) { Log.w(TAG, "Could not save/pause music for gaming", t); }
    }

    private void promptGamingHostIp(final Runnable after) {
        try {
            final EditText input = new EditText(this);
            input.setHint("IP do PC com Moonlight (ex.: 192.168.0.10)");
            input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
            String current = preferences().getString(PREF_GAMING_HOST_IP, "");
            if (current != null) input.setText(current);
            new AlertDialog.Builder(this)
                .setTitle("Modo jogo — host Moonlight")
                .setMessage("Informe o IP do PC que roda o Moonlight. PhilcoOS não lê as configs do Moonlight.")
                .setView(input)
                .setPositiveButton("Testar e jogar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        String ip = input.getText() == null ? "" : input.getText().toString().trim();
                        if (ip.length() == 0) { toast("IP inválido."); cleanupGamingMode(); return; }
                        gamingHostIp = ip;
                        preferences().edit().putString(PREF_GAMING_HOST_IP, ip).apply();
                        if (after != null) after.run();
                    }
                })
                .setNegativeButton("Cancelar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) { cleanupGamingMode(); }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface dialog) { cleanupGamingMode(); }
                })
                .show();
        } catch (Throwable t) { Log.e(TAG, "Gaming host prompt failed", t); cleanupGamingMode(); }
    }

    private void runGamingTcpTestAndLaunch(final Intent moonlightIntent) {
        // Teste TCP em background; resultado informa, nunca bloqueia.
        new Thread(new Runnable() {
            @Override public void run() {
                final String result = tcpTestGamingHost(gamingHostIp);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (isFinishing()) return;
                        toast(result);
                        // Passa o IP do host como argumento para o Moonlight, se o app suportar.
                        if (gamingHostIp != null && gamingHostIp.trim().length() > 0) {
                            moonlightIntent.putExtra("host", gamingHostIp.trim());
                            moonlightIntent.putExtra("hostname", gamingHostIp.trim());
                            moonlightIntent.putExtra("ip", gamingHostIp.trim());
                            moonlightIntent.setAction(Intent.ACTION_VIEW);
                            moonlightIntent.setData(android.net.Uri.parse("moonlight://" + gamingHostIp.trim()));
                        }
                        // Diálogo de instruções antes de lançar: o usuário precisa ter o Moonlight
                        // configurado no PC (host emparelhado) antes de tentar controlar.
                        showGamingLaunchDialog(moonlightIntent);
                    }
                });
            }
        }, "gaming-tcp").start();
    }

    private void showGamingLaunchDialog(final Intent moonlightIntent) {
        if (isFinishing()) return;
        try {
            new AlertDialog.Builder(this)
                .setTitle("Abrir Moonlight — " + gamingHostIp)
                .setMessage("O Moonlight será aberto com o IP do host: " + gamingHostIp + "\n\n" +
                        "Certifique-se de que:\n" +
                        "1) O PC com Moonlight está ligado e no mesmo Wi-Fi.\n" +
                        "2) O host já está emparelhado no Moonlight do PC.\n" +
                        "3) Use o controle/gamepad para navegar no Moonlight.\n" +
                        "4) PhilcoOS não alterna mouse — o controle do Moonlight usa o gamepad.\n\n" +
                        "O modo jogo (pausar música + chip GAMING) está ativo.")
                                        .setPositiveButton("Abrir Moonlight", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        // Sai do launcher: ao voltar, onResume devolve o foco ao tile Jogos.
                        returnFocusToGames = true;
                        if (!startExternal(moonlightIntent, "Moonlight não pôde ser aberto.")) {
                            returnFocusToGames = false;
                            cleanupGamingMode();
                        }
                    }
                })
                .setNegativeButton("Cancelar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        cleanupGamingMode();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface dialog) { cleanupGamingMode(); }
                })
                .show();
        } catch (Throwable t) {
            Log.w(TAG, "Could not show gaming launch dialog", t);
            if (!startExternal(moonlightIntent, "Moonlight não pôde ser aberto.")) cleanupGamingMode();
        }
    }

    private String tcpTestGamingHost(String host) {
        if (host == null || host.trim().length() == 0) return "Sem IP de host.";
        int samples = 3;
        long total = 0;
        int ok = 0;
        for (int i = 0; i < samples; i++) {
            long start = SystemClock.elapsedRealtime();
            java.net.Socket socket = null;
            try {
                socket = new java.net.Socket();
                socket.connect(new java.net.InetSocketAddress(host.trim(), 47989), 1500);
                ok++;
                total += (SystemClock.elapsedRealtime() - start);
            } catch (Throwable t) {
                // falha conta como ruim
            } finally {
                if (socket != null) try { socket.close(); } catch (Throwable ignored) {}
            }
            try { Thread.sleep(200L); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        if (ok == 0) return "Conexão ruim: host inacessível na porta 47989.";
        long avg = total / ok;
        String quality;
        if (avg < 20) quality = "boa";
        else if (avg < 50) quality = "aceitável";
        else quality = "ruim";
        return "Conexão " + quality + " (" + avg + " ms, " + ok + "/" + samples + ").";
    }

    private void cleanupGamingMode() {
        gamingModeActive = false;
        gamingSavedTrackUri = null;
        gamingSavedPositionMs = 0L;
        gamingSavedWasPlaying = false;
        try { preferences().edit().putBoolean(PREF_GAMING_MODE_ACTIVE, false).apply(); } catch (Throwable ignored) {}
        setDynP0Gaming(false);
        restoreGamesFocus();
    }

    /** Devolve o foco ao tile Jogos apos cancelar/falhar o Moonlight ou voltar dele. */
    private void restoreGamesFocus() {
        final View gamesTile = findViewById(R.id.tile_games);
        if (gamesTile == null) return;
        gamesTile.post(new Runnable() {
            @Override public void run() {
                if (!isIdleScreensaverVisible() && !gamesTile.hasFocus()) gamesTile.requestFocus();
            }
        });
    }

    private void checkGamingModeResume() {
        // Se o modo jogo estava ativo (voltou do Moonlight), pergunta se retoma a musica.
        SharedPreferences prefs = preferences();
        boolean wasActive = gamingModeActive || prefs.getBoolean(PREF_GAMING_MODE_ACTIVE, false);
        if (!wasActive) return;
        // Limpa a marca imediatamente (evita prompt repetido).
        gamingModeActive = false;
        prefs.edit().putBoolean(PREF_GAMING_MODE_ACTIVE, false).apply();
        setDynP0Gaming(false);
        // Carrega estado salvo.
        gamingSavedTrackUri = prefs.getString(PREF_GAMING_SAVED_TRACK_URI, null);
        gamingSavedPositionMs = prefs.getLong(PREF_GAMING_SAVED_POSITION_MS, 0L);
        gamingSavedWasPlaying = prefs.getBoolean(PREF_GAMING_SAVED_WAS_PLAYING, false);
        if (gamingSavedTrackUri == null || !gamingSavedWasPlaying) {
            // Nada a retomar; limpa estado salvo.
            prefs.edit().remove(PREF_GAMING_SAVED_TRACK_URI)
                    .remove(PREF_GAMING_SAVED_POSITION_MS)
                    .remove(PREF_GAMING_SAVED_WAS_PLAYING).apply();
            return;
        }
        // Prompt "Retomar musica?" com timeout de 10 s.
        try {
            if (gamingResumeDialog != null && gamingResumeDialog.isShowing()) gamingResumeDialog.dismiss();
        } catch (Throwable ignored) {}
        try {
            final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Retomar música?")
                .setMessage("O modo jogo foi encerrado. Deseja retomar a música pausada?")
                .setPositiveButton("Retomar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        resumeMusicAfterGaming();
                    }
                })
                .setNegativeButton("Não", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        clearGamingSavedMusic();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) { clearGamingSavedMusic(); }
                })
                .create();
            gamingResumeDialog = dialog;
            dialog.show();
            // Auto-dismiss apos 10 s (conta como "nao").
            foregroundHandler.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        if (dialog.isShowing()) { dialog.dismiss(); clearGamingSavedMusic(); }
                    } catch (Throwable ignored) {}
                }
            }, 10000L);
        } catch (Throwable t) { Log.w(TAG, "Gaming resume prompt failed", t); clearGamingSavedMusic(); }
    }

    private void resumeMusicAfterGaming() {
        try {
            if (homeMusicService != null && homeMusicBound) {
                try { homeMusicService.resume(); } catch (Throwable ignored) {}
                if (gamingSavedPositionMs > 0) {
                    try { homeMusicService.seekTo((int) gamingSavedPositionMs); } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable t) { Log.w(TAG, "Resume music after gaming failed", t); }
        clearGamingSavedMusic();
    }

    private void clearGamingSavedMusic() {
        gamingSavedTrackUri = null;
        gamingSavedPositionMs = 0L;
        gamingSavedWasPlaying = false;
        try {
            preferences().edit()
                .remove(PREF_GAMING_SAVED_TRACK_URI)
                .remove(PREF_GAMING_SAVED_POSITION_MS)
                .remove(PREF_GAMING_SAVED_WAS_PLAYING).apply();
        } catch (Throwable ignored) {}
    }

    private void launchTv() {
        openVerifiedActivity("com.tsb.tv", "com.tsb.tv.Tv_strategy",
                "O aplicativo original de TV digital não está disponível.");
    }

    private void launchTvStrategy(String input) {
        try {
            // Match the OEM SourceMenu: explicit component, empty Intent, NEW_TASK only.
            Intent intent = new Intent();
            intent.setComponent(new android.content.ComponentName("com.tsb.tv", "com.tsb.tv.Tv_strategy"));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (intent.resolveActivity(getPackageManager()) == null)
                throw new IllegalStateException("Tv_strategy is not resolvable");
            Log.i(TAG, "Launching OEM Tv_strategy for " + input + " after source dispatch/persistence");
            startActivity(intent);
        } catch (Throwable t) {
            Log.e(TAG, "Could not launch Realtek DVO activity for " + input, t);
            toast("A entrada foi selecionada, mas a tela de vídeo da TV não abriu.");
            openSourceMenu(input);
        }
    }

    private void updateSourceIndicator() {
        try {
            if (brandView == null) return;
            int source = Settings.System.getInt(getContentResolver(), "PlayingSource", -1);
            String name;
            switch (source) {
                case 1: name = "TV A CABO"; break;
                case 5: name = "AV"; break;
                case 17: name = "HDMI 2"; break;
                case 18: name = "HDMI 1"; break;
                case 27: name = "TV ABERTA"; break;
                default: name = null;
            }
            brandView.setText(name == null ? "PHILCO  /  ULTRA 777"
                    : "PHILCO  /  ULTRA 777     ·     " + name + " ATIVA");
        } catch (Throwable t) { Log.w(TAG, "Could not update active source label", t); }
    }

    private void openCableMode() {
        switchInputOrOpenMenu("TV a cabo", 1, true);
    }

    private void openSourceMenu(String requestedInput) {
        try {
            toast("Mova o foco para " + requestedInput + " e pressione OK no seletor.");
            openVerifiedActivity("com.hikeen.xymenu", "com.hikeen.xymenu.SourceMenu",
                    "O seletor original de entradas não está disponível.");
        } catch (Throwable t) { Log.e(TAG, "Source menu launch failed", t); toast("Não foi possível abrir o seletor de entradas."); }
    }

    /** IDs are taken from the factory SourceMenu DEX: cable=1, AV=5, HDMI2=17, HDMI1=18, AIR=27. */
    @SuppressLint("WrongConstant")
    private void switchInputOrOpenMenu(String input, int sourceId) {
        switchInputOrOpenMenu(input, sourceId, true);
    }

    @SuppressLint("WrongConstant")
    private void switchInputOrOpenMenu(final String input, final int sourceId, final boolean openTvOnSuccess) {
        try {
            Object tvManager = getSystemService("tv");
            if (tvManager == null) throw new IllegalStateException("Realtek TV service unavailable");
            Method setSource = tvManager.getClass().getMethod("setSource", Integer.TYPE);
            Object result = setSource.invoke(tvManager, Integer.valueOf(sourceId));
            Method getCurrentSource = tvManager.getClass().getMethod("getCurLiveSource");
            Log.i(TAG, "Requested Realtek source " + sourceId + " (" + input + "), result=" + result);
            try {
                boolean saved = Settings.System.putInt(getContentResolver(), "PlayingSource", sourceId);
                int readBack = Settings.System.getInt(getContentResolver(), "PlayingSource", -1);
                Log.i(TAG, "Realtek PlayingSource persist for " + input + ": write=" + saved
                        + ", readBack=" + readBack);
            } catch (Throwable t) { Log.w(TAG, "Could not persist Realtek PlayingSource", t); }
            try { sendBroadcast(new Intent(SOURCE_CHANGE_ACTION)); }
            catch (Throwable t) { Log.w(TAG, "Could not broadcast Realtek source change", t); }

            if (pendingInputVerification != null) sourceHandler.removeCallbacks(pendingInputVerification);
            final Object manager = tvManager;
            final Method currentSourceMethod = getCurrentSource;
            if (openTvOnSuccess) launchTvStrategy(input);
            else Log.w(TAG, "No OEM video activity requested for source " + input);
            toast("Abrindo entrada: " + input);
            pendingInputVerification = new Runnable() {
                private int attempts;
                @Override public void run() {
                    try {
                        int current = ((Integer)currentSourceMethod.invoke(manager)).intValue();
                        Log.i(TAG, "Realtek source check " + input + ": expected=" + sourceId + ", current=" + current);
                        if (current == sourceId) {
                            pendingInputVerification = null;
                            preferences().edit().putInt(PREF_LAST_INPUT, sourceId).apply();
                            updateSourceIndicator();
                            Log.i(TAG, "Realtek input verified after OEM launch: " + input + " (" + current + ")");
                            return;
                        }
                    } catch (Throwable t) {
                        pendingInputVerification = null;
                        Log.w(TAG, "Could not verify Realtek source " + input, t);
                        if (homeActive) toast("Não foi possível confirmar a entrada " + input + ".");
                        return;
                    }
                    if (++attempts < 20) sourceHandler.postDelayed(this, 500L);
                    else {
                        pendingInputVerification = null;
                        Log.w(TAG, "Realtek source did not reach expected ID " + sourceId + " for " + input);
                        if (homeActive) toast("A TV não confirmou a entrada " + input + ".");
                    }
                }
            };
            sourceHandler.postDelayed(pendingInputVerification, 500L);
        } catch (Throwable t) {
            Log.w(TAG, "Could not switch directly to " + input + "; opening OEM source menu", t);
            openSourceMenu(input);
        }
    }

    private void registerRemoteReceiver() {
        if (remoteReceiverRegistered) return;
        try {
            registerReceiver(remoteStateReceiver, new IntentFilter(RemoteCommandService.ACTION_STATE));
            remoteReceiverRegistered = true;
        } catch (Throwable t) { Log.w(TAG, "Could not register remote state receiver", t); }
    }

    private void syncRemoteState() {
        boolean active = RemoteCommandService.isActive();
        dynRemotePin = RemoteCommandService.getPin();
        setDynP0Remote(active);
        setDynP0Transfer(RemoteCommandService.isUploading());
    }

    /** Texto unico do painel: le o estado real do servico a cada chamada. */
    private String buildRemoteInfo() {
        if (!RemoteCommandService.isActive())
            return "Servidor desligado. Toque em Iniciar para liberar o controle.";
        String address = RemoteCommandService.getAddress();
        String code = RemoteCommandService.getPin();
        return (address == null ? "Sem rede Wi-Fi: conecte a TV a uma rede."
                : "Endereço: http://" + address)
                + "\nCódigo na TV: " + (code == null ? "—" : code)
                + "\nServidor ativo (desliga sozinho após 30 min)";
    }

    /** Etapa 7B: painel sob demanda do centro de comando HTTP (rede local + PIN). */
    private void showRemoteCommandDialog() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(20), dp(24), dp(18));
        panel.setBackgroundDrawable(panelGlassBackground());
        panel.addView(text("Central remota", 24, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL)), wrap());
        panel.addView(text("Controle a TV pelo navegador do celular, na mesma rede Wi-Fi.",
                14, 0xFFB9C6D8, Typeface.create("sans-serif", Typeface.NORMAL)), wrap());
        final TextView info = text("", 16, 0xFFEDEFF4, TYPE_DISPLAY);
        LinearLayout.LayoutParams infoParams = wrap();
        infoParams.topMargin = dp(14);
        panel.addView(info, infoParams);
        final TextView warning = text("Conexão HTTP local sem criptografia. Use somente em rede doméstica confiável "
                + "e pare o servidor quando terminar.", 13, 0xFFE8B26F,
                Typeface.create("sans-serif", Typeface.NORMAL));
        LinearLayout.LayoutParams warningParams = wrap();
        warningParams.topMargin = dp(10);
        panel.addView(warning, warningParams);

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCancelable(true);
        final TextView toggle = quickPanelButton("Iniciar", 0xFF80DEEA);
        toggle.setId(R.id.shortcut_remote);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(-1, dp(48));
        toggleParams.topMargin = dp(16);
        panel.addView(toggle, toggleParams);
        final Runnable refreshInfo = new Runnable() {
            @Override public void run() {
                if (isFinishing() || !dialog.isShowing()) return;
                info.setText(buildRemoteInfo());
                toggle.setText(RemoteCommandService.isActive() ? "Parar servidor" : "Iniciar servidor");
                syncRemoteState();
            }
        };
        // Fonte unica: o servico publica ACTION_STATE a cada mudanca (inicio,
        // parada, timeout de 30 min). Sem isso o dialogo exibia PIN morto.
        final BroadcastReceiver stateReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) { refreshInfo.run(); }
        };
        boolean registered = false;
        try {
            registerReceiver(stateReceiver, new IntentFilter(RemoteCommandService.ACTION_STATE));
            registered = true;
        } catch (Throwable t) { Log.w(TAG, "Could not listen to remote state in dialog", t); }
        final boolean listening = registered;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (!listening) return;
                try { unregisterReceiver(stateReceiver); }
                catch (Throwable t) { Log.w(TAG, "Could not unregister remote state receiver", t); }
            }
        });
        toggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final boolean starting = !RemoteCommandService.isActive();
                if (starting) RemoteCommandService.start(MainActivity.this);
                else RemoteCommandService.stop(MainActivity.this);
                toggle.postDelayed(new Runnable() {
                    @Override public void run() {
                        refreshInfo.run();
                        // onCreate do servico engole a falha de bind e faz stopSelf();
                        // sem esta mensagem o botao "nao faz nada".
                        if (starting && !RemoteCommandService.isActive())
                            info.setText("Não foi possível iniciar o servidor.\n"
                                    + "A porta 8766 pode estar em uso; toque em Iniciar de novo.");
                    }
                }, 500L);
            }
        });
        TextView close = quickPanelButton("Fechar", 0xFFF0D693);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1, dp(46));
        closeParams.topMargin = dp(8);
        panel.addView(close, closeParams);
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        dialog.setContentView(panel);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout(dp(560), WindowManager.LayoutParams.WRAP_CONTENT);
        }
        refreshInfo.run();
        toggle.requestFocus();
    }

    /** Compact D-pad control sheet backed by the TV's Realtek TV/audio service. */
    @SuppressLint("WrongConstant") // "tv" resolves to the Realtek TvManager on this firmware.
    private void showQuickControls() {
        try {
            ensureQuickControlWorker();
            final QuickControlViews controls = new QuickControlViews();
            controls.tvManager = getSystemService("tv");
            controls.audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
            if (controls.tvManager == null || controls.audio == null)
                throw new IllegalStateException("Realtek TV control service unavailable");
            final Dialog dialog = new Dialog(this);
            controls.dialog = dialog;
            quickControlsDialog = dialog;
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface dismissed) {
                    if (quickControlsDialog == dialog) quickControlsDialog = null;
                }
            });
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(26), dp(18), dp(26), dp(16));
            panel.setBackgroundDrawable(panelGlassBackground());

            TextView title = text("Central de controle", 25, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            panel.addView(title, wrap());
            controls.volumeValue = addQuickSliderSection(panel, "Volume da TV", TvGlyphView.VOLUME,
                    "Volume da televisão, de zero a cem", controls, 0xFF80DEEA);
            controls.volumeSlider = lastQuickSlider;
            controls.brightnessValue = addQuickSliderSection(panel, "Brilho da imagem", TvGlyphView.BRIGHTNESS,
                    "Brilho da imagem, de zero a cem", controls, 0xFFFFD25E);
            controls.brightnessSlider = lastQuickSlider;
            controls.backlightValue = addQuickSliderSection(panel, "Retroiluminação do painel", TvGlyphView.BACKLIGHT,
                    "Retroiluminação do painel, de zero a cem", controls, 0xFF70DCD2);
            controls.backlightSlider = lastQuickSlider;

            controls.muteButton = quickPanelButton("Mute: lendo estado…", 0xFF80DEEA);
            controls.muteButton.setEnabled(false);
            controls.muteButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (!controls.ready) return;
                    quickControlWorker.post(new Runnable() {
                        @Override public void run() {
                            try {
                                boolean requested = !isRealtekMuted(controls.tvManager, controls.audio, controls.sourceType);
                                setRealtekMute(controls.tvManager, controls.audio, requested, controls.sourceType);
                                final boolean actual = isRealtekMuted(controls.tvManager, controls.audio, controls.sourceType);
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (!controls.dialog.isShowing() || isFinishing()) return;
                                        if (actual != requested) {
                                            toast("A TV não confirmou o estado físico de Mute.");
                                            return;
                                        }
                                        controls.muteButton.setText(actual ? "Ativar som" : "Silenciar");
                                        controls.muteButton.setContentDescription(actual
                                                ? "Ativar som da televisão" : "Silenciar a televisão");
                                        controls.volumeIcon.setLevel(actual || controls.volumeSlider.getProgress() == 0
                                                ? 0 : Math.max(1, controls.volumeSlider.getProgress() * 4 / 100));
                                        controls.volumeIcon.setMuted(actual || controls.volumeSlider.getProgress() == 0);
                                        updateVolumeIndicator();
                                    }
                                });
                            } catch (final Throwable t) {
                                Log.e(TAG, "Realtek mute toggle failed", t);
                                runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        if (controls.dialog.isShowing() && !isFinishing())
                                            toast("Mute da TV indisponível.");
                                    }
                                });
                            }
                        }
                    });
                }
            });
            LinearLayout.LayoutParams muteParams = new LinearLayout.LayoutParams(-1, dp(44));
            muteParams.topMargin = dp(3);
            panel.addView(controls.muteButton, muteParams);

            final TextView tvSettingsButton = quickPanelButton("Configurações da TV", 0xFFF0D693);
            controls.settingsButton = tvSettingsButton;
            LinearLayout.LayoutParams settingsParams = new LinearLayout.LayoutParams(-1, dp(46));
            settingsParams.topMargin = dp(9);
            panel.addView(tvSettingsButton, settingsParams);
            tvSettingsButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    launchSettings();
                }
            });
            final TextView pictureSettingsButton = quickPanelButton("Imagem", 0xFFFFD25E);
            final TextView soundSettingsButton = quickPanelButton("Som", 0xFF70DCD2);
            LinearLayout oemSettingsRow = new LinearLayout(this);
            oemSettingsRow.setOrientation(LinearLayout.HORIZONTAL);
            oemSettingsRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams pictureParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            pictureParams.rightMargin = dp(4);
            oemSettingsRow.addView(pictureSettingsButton, pictureParams);
            LinearLayout.LayoutParams soundParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            soundParams.leftMargin = dp(4);
            oemSettingsRow.addView(soundSettingsButton, soundParams);
            LinearLayout.LayoutParams oemSettingsParams = new LinearLayout.LayoutParams(-1, dp(44));
            oemSettingsParams.topMargin = dp(6);
            panel.addView(oemSettingsRow, oemSettingsParams);
            pictureSettingsButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (launchOemTvSettings("picture")) dialog.dismiss();
                }
            });
            soundSettingsButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (launchOemTvSettings("sound")) dialog.dismiss();
                }
            });
            final TextView systemStatusButton = quickPanelButton("Status do sistema", 0xFFB9E39A);
            LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, dp(44));
            statusParams.topMargin = dp(6);
            panel.addView(systemStatusButton, statusParams);
            systemStatusButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    showSystemStatusDialog();
                }
            });
            final TextView remoteButton = quickPanelButton("Central remota (celular)", 0xFF80DEEA);
            remoteButton.setId(R.id.shortcut_remote);
            LinearLayout.LayoutParams remoteParams = new LinearLayout.LayoutParams(-1, dp(44));
            remoteParams.topMargin = dp(6);
            panel.addView(remoteButton, remoteParams);
            remoteButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    showRemoteCommandDialog();
                }
            });
            final TextView restoreInputButton = quickPanelButton("Ao ligar: restaurar última entrada", 0xFF80DEEA);
            final Runnable updateRestoreInputLabel = new Runnable() {
                @Override public void run() {
                    boolean enabled = preferences().getBoolean(PREF_RESTORE_LAST_INPUT, true);
                    restoreInputButton.setText(enabled
                            ? "Ao ligar: restaurar última entrada  ✓"
                            : "Ao ligar: manter entrada padrão");
                    restoreInputButton.setContentDescription(enabled
                            ? "Restauração da última entrada ao ligar ativada"
                            : "Restauração da última entrada ao ligar desativada");
                }
            };
            updateRestoreInputLabel.run();
            LinearLayout.LayoutParams restoreInputParams = new LinearLayout.LayoutParams(-1, dp(44));
            restoreInputParams.topMargin = dp(7);
            panel.addView(restoreInputButton, restoreInputParams);
            restoreInputButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    boolean enabled = !preferences().getBoolean(PREF_RESTORE_LAST_INPUT, true);
                    preferences().edit().putBoolean(PREF_RESTORE_LAST_INPUT, enabled).apply();
                    updateRestoreInputLabel.run();
                    toast(enabled ? "A última entrada será restaurada ao ligar."
                            : "A restauração automática da entrada foi desativada.");
                }
            });
            final TextView powerActionsButton = hasDevicePowerPermission()
                    ? quickPanelButton("Energia da TV", 0xFFFFB977) : null;
            if (powerActionsButton != null) {
                LinearLayout.LayoutParams powerParams = new LinearLayout.LayoutParams(-1, dp(44));
                powerParams.topMargin = dp(6);
                panel.addView(powerActionsButton, powerParams);
                powerActionsButton.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) { showPowerActions(); }
                });
            }
            TextView footer = text("← → ajustar    OK selecionar    VOLTAR fechar", 12,
                    0xFFA8B5C8, Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams footerParams = wrap();
            footerParams.topMargin = dp(8);
            panel.addView(footer, footerParams);

            controls.volumeSlider.setNextFocusUpId(controls.volumeSlider.getId());
            controls.volumeSlider.setNextFocusDownId(controls.brightnessSlider.getId());
            controls.brightnessSlider.setNextFocusUpId(controls.volumeSlider.getId());
            controls.brightnessSlider.setNextFocusDownId(controls.backlightSlider.getId());
            controls.backlightSlider.setNextFocusUpId(controls.brightnessSlider.getId());
            controls.backlightSlider.setNextFocusDownId(controls.muteButton.getId());
            controls.muteButton.setNextFocusUpId(controls.backlightSlider.getId());
            controls.muteButton.setNextFocusDownId(tvSettingsButton.getId());
            tvSettingsButton.setNextFocusUpId(controls.muteButton.getId());
            tvSettingsButton.setNextFocusDownId(pictureSettingsButton.getId());
            pictureSettingsButton.setNextFocusUpId(tvSettingsButton.getId());
            pictureSettingsButton.setNextFocusDownId(soundSettingsButton.getId());
            pictureSettingsButton.setNextFocusLeftId(pictureSettingsButton.getId());
            pictureSettingsButton.setNextFocusRightId(soundSettingsButton.getId());
            soundSettingsButton.setNextFocusUpId(pictureSettingsButton.getId());
            soundSettingsButton.setNextFocusDownId(systemStatusButton.getId());
            soundSettingsButton.setNextFocusLeftId(pictureSettingsButton.getId());
            soundSettingsButton.setNextFocusRightId(soundSettingsButton.getId());
            systemStatusButton.setNextFocusUpId(soundSettingsButton.getId());
            systemStatusButton.setNextFocusDownId(remoteButton.getId());
            systemStatusButton.setNextFocusLeftId(systemStatusButton.getId());
            systemStatusButton.setNextFocusRightId(systemStatusButton.getId());
            remoteButton.setNextFocusUpId(systemStatusButton.getId());
            remoteButton.setNextFocusDownId(restoreInputButton.getId());
            remoteButton.setNextFocusLeftId(remoteButton.getId());
            remoteButton.setNextFocusRightId(remoteButton.getId());
            restoreInputButton.setNextFocusUpId(remoteButton.getId());
            restoreInputButton.setNextFocusDownId(powerActionsButton == null
                    ? restoreInputButton.getId() : powerActionsButton.getId());
            restoreInputButton.setNextFocusLeftId(restoreInputButton.getId());
            restoreInputButton.setNextFocusRightId(restoreInputButton.getId());
            if (powerActionsButton != null) {
                powerActionsButton.setNextFocusUpId(restoreInputButton.getId());
                powerActionsButton.setNextFocusDownId(powerActionsButton.getId());
                powerActionsButton.setNextFocusLeftId(powerActionsButton.getId());
                powerActionsButton.setNextFocusRightId(powerActionsButton.getId());
            }
            controls.volumeSlider.setNextFocusLeftId(controls.volumeSlider.getId());
            controls.volumeSlider.setNextFocusRightId(controls.volumeSlider.getId());
            controls.brightnessSlider.setNextFocusLeftId(controls.brightnessSlider.getId());
            controls.brightnessSlider.setNextFocusRightId(controls.brightnessSlider.getId());
            controls.backlightSlider.setNextFocusLeftId(controls.backlightSlider.getId());
            controls.backlightSlider.setNextFocusRightId(controls.backlightSlider.getId());

            applyMenuTilt(panel);
            dialog.setContentView(menuShell(panel));
            dialog.show();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawableResource(android.R.color.transparent);
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.dimAmount = 0.66f;
                window.setAttributes(attrs);
                window.setLayout(Math.min(dp(650) + dp(MENU_SHELL_PAD_DP) * 2,
                                getResources().getDisplayMetrics().widthPixels - dp(48)),
                        WindowManager.LayoutParams.WRAP_CONTENT);
            }
            controls.volumeSlider.requestFocus();
            loadQuickControlState(controls);
        } catch (Throwable t) {
            Log.e(TAG, "Could not open quick controls", t);
            toast("Central de controle indisponível.");
        }
    }

    private void dismissQuickControlsForStandby(String reason) {
        final Dialog dialog = quickControlsDialog;
        if (dialog == null) return;
        quickControlsDialog = null;
        try {
            if (dialog.isShowing()) {
                dialog.dismiss();
                Log.i(TAG, "Quick controls closed for standby: " + reason);
            }
        } catch (Throwable t) {
            Log.w(TAG, "Could not close quick controls for standby: " + reason, t);
        }
    }

    private SeekBar lastQuickSlider;

    private TextView addQuickSliderSection(LinearLayout panel, String label, int glyph,
                                           String description, final QuickControlViews controls,
                                           int accent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        TvGlyphView icon = new TvGlyphView(this, glyph, accent);
        row.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView title = text(label, 14, 0xFFD8E3F2,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(0, -2, 1f);
        titleParams.leftMargin = dp(9);
        row.addView(title, titleParams);
        TextView value = text("Lendo…", 13, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(value, wrap());
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(24));
        rowParams.topMargin = dp(8);
        panel.addView(row, rowParams);

        final SeekBar slider = new SeekBar(this);
        slider.setId(View.generateViewId());
        slider.setMax(100);
        slider.setProgressDrawable(quickSliderDrawable());
        slider.setThumb(quickSliderThumb());
        slider.setPadding(dp(12), dp(4), dp(12), dp(4));
        slider.setFocusable(true);
        slider.setFocusableInTouchMode(true);
        slider.setContentDescription(description);
        slider.setKeyProgressIncrement(1);
        slider.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                slider.setThumb(quickSliderThumb(focused));
            }
        });
        LinearLayout.LayoutParams sliderParams = new LinearLayout.LayoutParams(-1, dp(39));
        panel.addView(slider, sliderParams);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser || !controls.ready) return;
                value.setText(progress + "%");
                queueRealtekSettingChange(controls, slider, value, progress, label);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        if ("Volume da TV".equals(label)) {
            controls.volumeIcon = icon;
            controls.volumeValue = value;
            lastQuickSlider = slider;
        } else if ("Brilho da imagem".equals(label)) {
            controls.brightnessValue = value;
            lastQuickSlider = slider;
        } else {
            controls.backlightValue = value;
            lastQuickSlider = slider;
        }
        return value;
    }

    private void loadQuickControlState(final QuickControlViews controls) {
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    final int source = getRealtekSourceType(controls.tvManager);
                    final int volume = getMediaVolumePercent(controls.audio);
                    final boolean muted = isRealtekMuted(controls.tvManager, controls.audio, source);
                    final int brightness = readRealtekValue(controls.tvManager, "getBrightness");
                    final int backlight = readRealtekValue(controls.tvManager, "getBacklight");
                    if (!validPictureLevel(brightness) || !validPictureLevel(backlight))
                        throw new IllegalStateException("Realtek picture level outside verified 0..100 range");
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!controls.dialog.isShowing() || isFinishing()) return;
                            controls.sourceType = source;
                            controls.ready = true;
                            controls.volumeSlider.setProgress(volume);
                            controls.brightnessSlider.setProgress(brightness);
                            controls.backlightSlider.setProgress(backlight);
                            controls.volumeValue.setText(volume + "%");
                            controls.brightnessValue.setText(brightness + "%");
                            controls.backlightValue.setText(backlight + "%");
                            controls.volumeIcon.setLevel(muted || volume == 0 ? 0 : Math.max(1, volume * 4 / 100));
                            controls.volumeIcon.setMuted(muted || volume == 0);
                            controls.muteButton.setText(muted ? "Ativar som" : "Silenciar");
                            controls.muteButton.setContentDescription(muted
                                    ? "Ativar som da televisão" : "Silenciar a televisão");
                            controls.muteButton.setEnabled(true);
                            controls.volumeSlider.requestFocus();
                        }
                    });
                } catch (final Throwable t) {
                    Log.e(TAG, "Could not read Realtek quick-control state", t);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!controls.dialog.isShowing() || isFinishing()) return;
                            controls.volumeValue.setText("indisponível");
                            controls.brightnessValue.setText("indisponível");
                            controls.backlightValue.setText("indisponível");
                            controls.volumeSlider.setEnabled(false);
                            controls.brightnessSlider.setEnabled(false);
                            controls.backlightSlider.setEnabled(false);
                            controls.muteButton.setText("Áudio da TV indisponível");
                            controls.muteButton.setEnabled(false);
                        }
                    });
                }
            }
        });
    }

    private void queueRealtekSettingChange(final QuickControlViews controls, final SeekBar slider,
                                          final TextView value, final int target, final String label) {
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    int actual;
                    if ("Volume da TV".equals(label)) {
                        setRealtekVolume(controls.tvManager, controls.audio, target);
                        actual = getMediaVolumePercent(controls.audio);
                    } else {
                        String setter = "Brilho da imagem".equals(label) ? "setBrightness" : "setBacklight";
                        writeRealtekValue(controls.tvManager, setter, target);
                        actual = readRealtekValue(controls.tvManager,
                                "Brilho da imagem".equals(label) ? "getBrightness" : "getBacklight");
                    }
                    final int readBack = actual;
                    final boolean muted = isRealtekMuted(controls.tvManager, controls.audio, controls.sourceType);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!controls.dialog.isShowing() || isFinishing()) return;
                            if (readBack != target) toast(label + ": a TV não confirmou o valor.");
                            slider.setProgress(readBack);
                            value.setText(readBack + "%");
                            if ("Volume da TV".equals(label)) {
                                controls.volumeIcon.setLevel(muted || readBack == 0 ? 0 : Math.max(1, readBack * 4 / 100));
                                controls.volumeIcon.setMuted(muted || readBack == 0);
                                controls.muteButton.setText(muted ? "Ativar som" : "Silenciar");
                                controls.muteButton.setContentDescription(muted
                                        ? "Ativar som da televisão" : "Silenciar a televisão");
                                updateVolumeIndicator();
                            }
                        }
                    });
                } catch (final Throwable t) {
                    Log.e(TAG, "Realtek quick-control write failed: " + label, t);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (!controls.dialog.isShowing() || isFinishing()) return;
                            value.setText("erro");
                            toast(label + " indisponível.");
                        }
                    });
                }
            }
        });
    }

    /** Respiro em volta dos menus 3D para a perspectiva nao ser cortada. */
    private static final int MENU_SHELL_PAD_DP = 20;

    /**
     * Menus da Home no mesmo vidro inclinado do card de horario: perspectiva
     * suave com pivo na esquerda, sem blur e sem animacao (custo zero por frame).
     */
    private void applyMenuTilt(View panel) {
        if (panel == null) return;
        panel.setCameraDistance(getResources().getDisplayMetrics().density * 1800f);
        panel.setPivotX(0f);
        panel.setPivotY(dp(40));
        panel.setRotationY(7f);
    }

    /** Envolve o painel numa moldura transparente para o tilt ter espaco. */
    private FrameLayout menuShell(View panel) {
        FrameLayout shell = new FrameLayout(this);
        int pad = dp(MENU_SHELL_PAD_DP);
        shell.setPadding(pad, pad, pad, pad);
        shell.addView(panel, new FrameLayout.LayoutParams(-1, -2));
        return shell;
    }

    private GradientDrawable panelGlassBackground() {
        // Vidro teal 3D dos menus da Home: mesma familia do card de horario
        // (gradiente diagonal + borda clara), sem blur e sem custo por frame.
        GradientDrawable background = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xF01C333A, 0xF2162832, 0xF01B3038});
        background.setCornerRadius(dp(26));
        // Acento dourado nos menus para casar com relogio, card de musica e aneis.
        background.setStroke(dp(1), 0xC4E8C98A);
        return background;
    }

    private Drawable quickSliderDrawable() {
        GradientDrawable track = new GradientDrawable();
        track.setColor(0x557C8EA5);
        track.setCornerRadius(dp(4));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(0xFF70DCD2);
        fill.setCornerRadius(dp(4));
        ClipDrawable clipped = new ClipDrawable(fill, Gravity.LEFT, ClipDrawable.HORIZONTAL);
        LayerDrawable layers = new LayerDrawable(new Drawable[]{track, clipped});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        return layers;
    }

    private Drawable quickSliderThumb() {
        return quickSliderThumb(false);
    }

    private Drawable quickSliderThumb(boolean focused) {
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(focused ? 0xFF70DCD2 : Color.WHITE);
        thumb.setStroke(dp(focused ? 3 : 2), focused ? Color.WHITE : 0xFF70DCD2);
        thumb.setSize(dp(focused ? 28 : 22), dp(focused ? 28 : 22));
        return thumb;
    }

    /** Live telemetry panel: RAM, CPU load, uptime, Wi-Fi and GPU driver info. */
    private void showSystemStatusDialog() {
        try {
            if (isFinishing()) return;
            if (systemStatusDialog != null && systemStatusDialog.isShowing()) return;
            final Dialog dialog = new Dialog(this);
            systemStatusDialog = dialog;
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface dismissed) {
                    if (systemStatusDialog == dialog) systemStatusDialog = null;
                    foregroundHandler.removeCallbacks(systemStatusAutoRefresh);
                }
            });
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(26), dp(18), dp(26), dp(16));
            panel.setBackgroundDrawable(panelGlassBackground());
            panel.addView(text("Status do sistema", 25, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)));
            TextView subtitle = text("Telemetria do aparelho · atualiza a cada 5 s", 13, 0xB8E8EEF6,
                    Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams subtitleParams = wrap();
            subtitleParams.topMargin = dp(4);
            panel.addView(subtitle, subtitleParams);

            statusRamView = addStatusRow(panel, "Memória");
            statusCpuView = addStatusRow(panel, "Uso de CPU");
            statusTempView = addStatusRow(panel, "Temperatura");
            statusClockView = addStatusRow(panel, "Frequência de CPU");
            statusGpuView = addStatusRow(panel, "GPU");
            statusWifiView = addStatusRow(panel, "Wi-Fi");
            statusLoadView = addStatusRow(panel, "Carga média");
            statusUptimeView = addStatusRow(panel, "Tempo ligado");

            final TextView refreshButton = quickPanelButton("Atualizar agora", 0xFFB9E39A);
            LinearLayout.LayoutParams refreshParams = new LinearLayout.LayoutParams(-1, dp(44));
            refreshParams.topMargin = dp(14);
            panel.addView(refreshButton, refreshParams);
            refreshButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { sampleSystemStatus(); }
            });
            TextView footer = text("VOLTAR fechar", 12, 0xFFA8B5C8,
                    Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams footerParams = wrap();
            footerParams.topMargin = dp(8);
            footerParams.gravity = Gravity.CENTER_HORIZONTAL;
            panel.addView(footer, footerParams);

            dialog.setContentView(panel);
            dialog.show();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawableResource(android.R.color.transparent);
                WindowManager.LayoutParams attrs = window.getAttributes();
                attrs.dimAmount = 0.66f;
                window.setAttributes(attrs);
                window.setLayout(Math.min(dp(650), getResources().getDisplayMetrics().widthPixels - dp(64)),
                        WindowManager.LayoutParams.WRAP_CONTENT);
            }
            sampleSystemStatus();
            foregroundHandler.postDelayed(systemStatusAutoRefresh, 5000L);
        } catch (Throwable t) {
            Log.e(TAG, "Could not open the system status dialog", t);
            toast("Não foi possível abrir o status do sistema.");
        }
    }

    private final Runnable systemStatusAutoRefresh = new Runnable() {
        @Override public void run() {
            if (systemStatusDialog == null || !systemStatusDialog.isShowing()) return;
            sampleSystemStatus();
            foregroundHandler.postDelayed(this, 5000L);
        }
    };

    private TextView addStatusRow(LinearLayout panel, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(text(label, 14, 0xB8E8EEF6, Typeface.create("sans-serif", Typeface.NORMAL)),
                new LinearLayout.LayoutParams(dp(160), -2));
        TextView valueView = text("Medindo…", 14, 0xFFEDEFF4, Typeface.create("sans-serif", Typeface.NORMAL));
        valueView.setSingleLine(true);
        valueView.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(valueView, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(10);
        panel.addView(row, params);
        return valueView;
    }

    private void sampleSystemStatus() {
        if (statusSampleRunning) return;
        statusSampleRunning = true;
        new Thread(new Runnable() {
            @Override public void run() {
                final String[] sample = readSystemStatusSample();
                statusSampleRunning = false;
                runOnUiThread(new Runnable() {
                    @Override public void run() { applySystemStatusSample(sample); }
                });
            }
        }, "status-sample").start();
    }

    /** Worker-side snapshot. Order: RAM, CPU, temperature, clock, GPU, Wi-Fi, load, uptime. */
    private String[] readSystemStatusSample() {
        String[] out = new String[8];

        // Memory: Android 4.4 kernels here expose MemFree/Buffers/Cached but not MemAvailable.
        long total = -1, free = -1, buffers = -1, cached = -1;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader("/proc/meminfo"));
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\\s+");
                if (fields.length < 2) continue;
                long value;
                try { value = Long.parseLong(fields[1]); } catch (NumberFormatException bad) { continue; }
                if ("MemTotal:".equals(fields[0])) total = value;
                else if ("MemFree:".equals(fields[0])) free = value;
                else if ("Buffers:".equals(fields[0])) buffers = value;
                else if ("Cached:".equals(fields[0])) cached = value;
            }
        } catch (Throwable ignored) {
        } finally {
            if (reader != null) try { reader.close(); } catch (Throwable ignored) { }
        }
        if (total > 0 && free >= 0) {
            long available = free + Math.max(0, buffers) + Math.max(0, cached);
            long used = Math.max(0, total - available);
            int percent = (int)(used * 100 / total);
            out[0] = used / 1024 + " MB de " + total / 1024 + " MB usados (" + percent + "%)";
        } else out[0] = "Indisponível";

        // CPU load: two samples of /proc/stat, 350 ms apart.
        long[] first = readCpuTicks();
        try { Thread.sleep(350); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        long[] second = readCpuTicks();
        if (first != null && second != null && second[1] > first[1]) {
            long busy = (second[0] - first[0]) * 100 / (second[1] - first[1]);
            out[1] = Math.max(0, Math.min(100, (int)busy)) + "%";
        } else out[1] = "Indisponível";

        // Temperature/frequency: sysprobe audit found no thermal or cpufreq nodes on this kernel.
        String thermal = readSmallFile("/sys/class/thermal/thermal_zone0/temp");
        if (thermal != null) {
            try {
                int milli = Integer.parseInt(thermal.trim().split("\\s+")[0]);
                out[2] = (milli < 1000 ? milli : milli / 1000) + " °C";
            } catch (NumberFormatException bad) { out[2] = null; }
        }
        if (out[2] == null) out[2] = "Indisponível no kernel";
        String clock = readSmallFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq");
        if (clock != null) {
            try {
                int khz = Integer.parseInt(clock.trim().split("\\s+")[0]);
                out[3] = khz / 1000 + " MHz";
            } catch (NumberFormatException bad) { out[3] = null; }
        }
        if (out[3] == null) out[3] = "Indisponível no kernel";

        // GPU: only the PowerVR driver banner is exposed; usage counters are not.
        String pvr = readSmallFile("/proc/pvr/version");
        if (pvr != null && pvr.trim().length() > 0) {
            String banner = pvr.trim().split("\n")[0];
            if (banner.length() > 48) banner = banner.substring(0, 48) + "…";
            out[4] = banner;
        } else out[4] = "Indisponível no kernel";

        try {
            WifiManager manager = (WifiManager)getSystemService(Context.WIFI_SERVICE);
            WifiInfo info = manager == null ? null : manager.getConnectionInfo();
            if (info == null || info.getNetworkId() == -1 || info.getRssi() == Integer.MAX_VALUE) {
                out[5] = "Desconectado";
            } else {
                int bars = WifiManager.calculateSignalLevel(info.getRssi(), 4);
                out[5] = "Conectado · " + info.getRssi() + " dBm · sinal " + bars + "/4"
                        + (info.getLinkSpeed() > 0 ? " · " + info.getLinkSpeed() + " Mbps" : "");
            }
        } catch (Throwable t) { out[5] = "Indisponível"; }

        String loadavg = readSmallFile("/proc/loadavg");
        if (loadavg != null && loadavg.trim().length() > 0) {
            String[] fields = loadavg.trim().split("\\s+");
            out[6] = fields.length >= 3 ? fields[0] + " / " + fields[1] + " / " + fields[2] : loadavg.trim();
        } else out[6] = "Indisponível";

        String uptime = readSmallFile("/proc/uptime");
        if (uptime != null) {
            try {
                long seconds = (long)Double.parseDouble(uptime.trim().split("\\s+")[0]);
                long days = seconds / 86400, hours = (seconds % 86400) / 3600, minutes = (seconds % 3600) / 60;
                out[7] = (days > 0 ? days + " d " : "") + hours + " h " + minutes + " min";
            } catch (NumberFormatException bad) { out[7] = null; }
        }
        if (out[7] == null) out[7] = "Indisponível";
        return out;
    }

    private long[] readCpuTicks() {
        String line = readSmallFile("/proc/stat");
        if (line == null) return null;
        for (String candidate : line.split("\n")) {
            if (!candidate.startsWith("cpu ")) continue;
            String[] fields = candidate.trim().split("\\s+");
            if (fields.length < 5) return null;
            try {
                long idle = Long.parseLong(fields[4]);
                long iowait = fields.length > 5 ? Long.parseLong(fields[5]) : 0;
                long total = 0;
                for (int i = 1; i < fields.length; i++) total += Long.parseLong(fields[i]);
                return new long[]{total - idle - iowait, total};
            } catch (NumberFormatException bad) { return null; }
        }
        return null;
    }

    private String readSmallFile(String path) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(path));
            StringBuilder body = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null && body.length() < 4096)
                body.append(line).append('\n');
            return body.length() > 0 ? body.toString() : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (Throwable ignored) { }
        }
    }

    private void applySystemStatusSample(String[] sample) {
        if (sample == null || sample.length < 8 || systemStatusDialog == null
                || !systemStatusDialog.isShowing()) return;
        if (statusRamView != null) statusRamView.setText(sample[0]);
        if (statusCpuView != null) statusCpuView.setText(sample[1]);
        if (statusTempView != null) statusTempView.setText(sample[2]);
        if (statusClockView != null) statusClockView.setText(sample[3]);
        if (statusGpuView != null) statusGpuView.setText(sample[4]);
        if (statusWifiView != null) statusWifiView.setText(sample[5]);
        if (statusLoadView != null) statusLoadView.setText(sample[6]);
        if (statusUptimeView != null) statusUptimeView.setText(sample[7]);
    }

    private TextView quickPanelButton(String label, int accent) {
        TextView button = text(label, 16, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setGravity(Gravity.CENTER);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setClickable(true);
        button.setBackgroundDrawable(glassBackground(false, accent, 16));
        button.setOnFocusChangeListener(focusListener(accent, 16));
        button.setId(View.generateViewId());
        return button;
    }

    private boolean launchOemTvSettings(String setting) {
        String label = "sound".equals(setting) ? "Som" : "Imagem";
        try {
            Intent intent = new Intent();
            intent.setClassName("com.tsb.tv", "com.tsb.tv.LiteActivity");
            intent.putExtra("setting", setting);
            if (intent.resolveActivity(getPackageManager()) == null) {
                toast("Menu de " + label + " da TV indisponível.");
                return false;
            }
            startActivity(intent);
            return true;
        } catch (Throwable t) {
            Log.e(TAG, "Could not open OEM TV " + label + " settings", t);
            toast("Não foi possível abrir o menu de " + label + " da TV.");
            return false;
        }
    }

    private int getRealtekSourceType(Object tvManager) throws Exception {
        Object result = tvManager.getClass().getMethod("getCurSourceType").invoke(tvManager);
        if (!(result instanceof Number)) throw new IllegalStateException("Invalid Realtek source type");
        return ((Number)result).intValue();
    }

    private int getMediaVolumeIndex(AudioManager audio) throws Exception {
        if (audio == null) throw new IllegalStateException("Android AudioManager unavailable");
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC);
    }

    private int getMediaVolumePercent(AudioManager audio) throws Exception {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (max <= 0) throw new IllegalStateException("Invalid STREAM_MUSIC maximum volume");
        return Math.max(0, Math.min(100, Math.round(getMediaVolumeIndex(audio) * 100f / max)));
    }

    private int readRealtekValue(Object tvManager, String methodName) throws Exception {
        Object result = tvManager.getClass().getMethod(methodName).invoke(tvManager);
        if (!(result instanceof Number)) throw new IllegalStateException("Invalid Realtek " + methodName + " result");
        return ((Number)result).intValue();
    }

    private boolean validPictureLevel(int value) { return value >= 0 && value <= 100; }

    private void writeRealtekValue(Object tvManager, String methodName, int value) throws Exception {
        tvManager.getClass().getMethod(methodName, Integer.TYPE).invoke(tvManager, Integer.valueOf(value));
    }

    private boolean isRealtekMuted(Object tvManager, AudioManager audio, int sourceType) throws Exception {
        if (audio == null) throw new IllegalStateException("Android AudioManager unavailable");
        boolean requested = preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false);
        int current = getMediaVolumeIndex(audio);
        // API state alone is not acoustic proof. Our QCC state is valid only while the
        // actual SmartTube/media stream remains at zero through the OEM volume bridge.
        return requested && current == 0;
    }

    private void setRealtekMute(Object tvManager, AudioManager audio, boolean muted, int sourceType) throws Exception {
        if (audio == null) throw new IllegalStateException("Android AudioManager unavailable");
        SharedPreferences prefs = preferences();
        int before = getMediaVolumeIndex(audio);
        int saved = prefs.getInt(PREF_MEDIA_MUTE_VOLUME, -1);
        boolean mutePersisted = prefs.getBoolean(PREF_MEDIA_MUTE_ACTIVE, false);
        if (muted && mutePersisted) {
            if (before != 0) setMediaVolumeIndex(audio, 0);
            int enforced = getMediaVolumeIndex(audio);
            Log.i(TAG, "Repeated media mute: saved=" + saved + ", before=" + before + ", readBack=" + enforced);
            if (enforced != 0) throw new IllegalStateException("Could not reapply media mute");
            return;
        }
        if (muted) {
            if (before <= 0) throw new IllegalStateException("Cannot mute: media stream has no positive volume to preserve");
            if (!prefs.edit().putInt(PREF_MEDIA_MUTE_VOLUME, before).commit())
                throw new IllegalStateException("Could not persist the pre-mute media volume");
            try {
                setMediaVolumeIndex(audio, 0);
                int after = getMediaVolumeIndex(audio);
                Log.i(TAG, "Media mute: source=" + sourceType + ", stream=3, before=" + before + ", requested=0, readBack=" + after);
                if (after != 0) throw new IllegalStateException("Realtek media volume did not reach zero");
                if (!prefs.edit().putBoolean(PREF_MEDIA_MUTE_ACTIVE, true).commit())
                    throw new IllegalStateException("Could not persist media mute state");
            } catch (Throwable failure) {
                try { setMediaVolumeIndex(audio, before); } catch (Throwable restore) { failure.addSuppressed(restore); }
                prefs.edit().putBoolean(PREF_MEDIA_MUTE_ACTIVE, false).commit();
                if (failure instanceof Exception) throw (Exception)failure;
                throw new RuntimeException(failure);
            }
            return;
        }

        if (!prefs.getBoolean(PREF_MEDIA_MUTE_ACTIVE, false) && before != 0) return;
        if (saved <= 0) throw new IllegalStateException("Cannot unmute: saved media volume is unavailable");
        setMediaVolumeIndex(audio, saved);
        int after = getMediaVolumeIndex(audio);
        Log.i(TAG, "Media unmute: source=" + sourceType + ", stream=3, requested=" + saved + ", readBack=" + after);
        if (after != saved) throw new IllegalStateException("Previous media volume was not restored");
        if (!prefs.edit().putBoolean(PREF_MEDIA_MUTE_ACTIVE, false).remove(PREF_MEDIA_MUTE_VOLUME).commit())
            throw new IllegalStateException("Could not persist restored media state");
    }

    private void setMediaVolumeIndex(AudioManager audio, int index) throws Exception {
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (index < 0 || index > max) throw new IllegalArgumentException("Media volume index outside 0.." + max);
        try {
            audio.getClass().getMethod("setStreamVolumeForL4300", Integer.TYPE, Integer.TYPE,
                            Integer.TYPE, Boolean.TYPE)
                    .invoke(audio, Integer.valueOf(AudioManager.STREAM_MUSIC), Integer.valueOf(index),
                            Integer.valueOf(1), Boolean.TRUE);
        } catch (NoSuchMethodException unavailable) {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, index, 1);
        }
    }

    /** Uses the same vendor AudioManager bridge used by the factory SourceMenu on this TV. */
    private void setRealtekVolume(Object tvManager, AudioManager audio, int volume) throws Exception {
        if (preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false))
            setRealtekMute(tvManager, audio, false, getRealtekSourceType(tvManager));
        int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        int index = Math.max(0, Math.min(max, Math.round(volume * max / 100f)));
        setMediaVolumeIndex(audio, index);
        int actual = getMediaVolumePercent(audio);
        if (Math.abs(actual - volume) > Math.max(1, Math.round(100f / max)))
            throw new IllegalStateException("Media volume did not read back near requested percentage");
    }

    private static final class QuickControlViews {
        Dialog dialog;
        Object tvManager;
        AudioManager audio;
        SeekBar volumeSlider, brightnessSlider, backlightSlider;
        TextView volumeValue, brightnessValue, backlightValue, muteButton, settingsButton;
        TvGlyphView volumeIcon;
        int sourceType = -1;
        boolean ready;
    }

    private boolean hasDevicePowerPermission() {
        return checkCallingOrSelfPermission("android.permission.DEVICE_POWER")
                == PackageManager.PERMISSION_GRANTED;
    }

    private void showPowerActions() {
        if (!hasDevicePowerPermission()) {
            toast("O firmware não concedeu permissão para controlar a energia da TV.");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Energia da TV")
                .setItems(new CharSequence[]{"Desligar tela / standby", "Reiniciar TV"},
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dialog, int which) {
                                confirmPowerAction(which == 1);
                            }
                        })
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void confirmPowerAction(final boolean reboot) {
        new AlertDialog.Builder(this)
                .setTitle(reboot ? "Reiniciar a TV?" : "Desligar a tela da TV?")
                .setMessage(reboot
                        ? "A televisão será reiniciada."
                        : "A TV entrará em standby. Para acordá-la, use o joystick/botão físico da TV.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Confirmar", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface dialog, int which) {
                        executePowerAction(reboot);
                    }
                })
                .show();
    }

    private void executePowerAction(boolean reboot) {
        if (!hasDevicePowerPermission()) {
            toast("Permissão de energia indisponível neste firmware.");
            return;
        }
        dismissQuickControlsForStandby(reboot ? "TV reboot" : "PowerManager standby");
        try {
            PowerManager power = (PowerManager)getSystemService(Context.POWER_SERVICE);
            if (power == null) throw new IllegalStateException("PowerManager indisponível");
            if (reboot) {
                PowerManager.class.getMethod("reboot", String.class).invoke(power, "PhilcoOS");
            } else {
                PowerManager.class.getMethod("goToSleep", Long.TYPE)
                        .invoke(power, Long.valueOf(SystemClock.uptimeMillis()));
            }
            Log.i(TAG, reboot ? "User requested TV reboot" : "User requested TV standby via PowerManager");
        } catch (Throwable t) {
            Throwable cause = t.getCause() == null ? t : t.getCause();
            Log.e(TAG, "TV power action failed", cause);
            toast("O firmware recusou a operação de energia.");
        }
    }

    private void launchSettings() {
        try {
            Intent intent = getPackageManager().getLaunchIntentForPackage("com.android.settings");
            if (intent == null) intent = new Intent(Settings.ACTION_SETTINGS);
            startExternal(intent, "As configurações da TV não estão disponíveis.");
        } catch (Throwable t) { Log.e(TAG, "Settings launch failed", t); toast("As configurações da TV não estão disponíveis."); }
    }

    private void openVerifiedActivity(String packageName, String className, String error) {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.setClassName(packageName, className);
            startExternal(intent, error);
        } catch (Throwable t) { Log.e(TAG, "OEM activity " + className + " failed", t); toast(error); }
    }

    private boolean startExternal(Intent intent, String error) {
        try {
            if (intent == null || intent.resolveActivity(getPackageManager()) == null) { toast(error); return false; }
            startActivity(intent);
            return true;
        } catch (Throwable t) { Log.e(TAG, "External activity launch failed", t); toast(error); return false; }
    }

    private void showAppDrawer() {
        try {
            final PackageManager pm = getPackageManager();
            final ArrayList<LaunchEntry> entries = new ArrayList<LaunchEntry>();
            for (ApplicationInfo app : pm.getInstalledApplications(0)) {
                if (app == null || getPackageName().equals(app.packageName)) continue;
                Intent launch = pm.getLaunchIntentForPackage(app.packageName);
                if (launch == null || launch.resolveActivity(pm) == null) continue;
                CharSequence label = app.loadLabel(pm);
                Drawable icon;
                try { icon = app.loadIcon(pm); } catch (Throwable ignored) { icon = getApplicationInfo().loadIcon(pm); }
                entries.add(new LaunchEntry(label == null ? app.packageName : label.toString(), launch, icon));
            }
            Collections.sort(entries, new Comparator<LaunchEntry>() {
                @Override public int compare(LaunchEntry a, LaunchEntry b) {
                    return a.label.toLowerCase(new Locale("pt", "BR")).compareTo(b.label.toLowerCase(new Locale("pt", "BR")));
                }
            });
            HashSet<String> visibleLabels = new HashSet<String>();
            Iterator<LaunchEntry> appIterator = entries.iterator();
            while (appIterator.hasNext()) {
                LaunchEntry entry = appIterator.next();
                String packageName = entry.intent.getComponent() == null ? "" : entry.intent.getComponent().getPackageName();
                String normalized = entry.label.trim().toLowerCase(new Locale("pt", "BR"));
                // Keep the drawer user-facing: SmartTube is the chosen YouTube client;
                // raw package-name labels are vendor diagnostics, not usable app names.
                if (packageName.startsWith("com.google.android.youtube") || normalized.equals(packageName.toLowerCase(Locale.US))
                        || !visibleLabels.add(normalized)) appIterator.remove();
            }
            if (entries.isEmpty()) { toast("Nenhum aplicativo inicializável foi encontrado."); return; }

            final Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(22), dp(8), dp(22), dp(12));
            GradientDrawable panelBackground = new GradientDrawable();
            panelBackground.setColor(0xF3111B2A);
            panelBackground.setCornerRadius(dp(24));
            panelBackground.setStroke(dp(1), 0x667CB9E8);
            panel.setBackgroundDrawable(panelBackground);
            TextView title = text("Aplicativos", 24, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            panel.addView(title, wrap());
            TextView hint = text("Escolha um aplicativo", 14, 0xFFCAD5E5,
                    Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams hintParams = wrap();
            hintParams.topMargin = dp(3);
            hintParams.bottomMargin = dp(12);
            panel.addView(hint, hintParams);

            final ScrollView scroll = new ScrollView(this);
            scroll.setFillViewport(true);
            scroll.setFocusable(false);
            GridLayout grid = new GridLayout(this);
            grid.setColumnCount(5);
            grid.setOrientation(GridLayout.HORIZONTAL);
            grid.setClipChildren(false);
            int[] accents = {0xFF59C8F2,0xFF7CDEA8,0xFFF0BB68,0xFFB79AFF,0xFFEC88B8};
            for (int i = 0; i < entries.size(); i++) {
                final LaunchEntry entry = entries.get(i);
                final int itemId = 0x700000 + i;
                LinearLayout item = new LinearLayout(this);
                item.setId(itemId);
                item.setGravity(Gravity.CENTER);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setPadding(dp(10), dp(8), dp(10), dp(8));
                item.setFocusable(true);
                item.setFocusableInTouchMode(true);
                item.setClickable(true);
                item.setContentDescription(entry.label);
                final int accent = accents[i % accents.length];
                item.setBackgroundDrawable(glassBackground(false, accent, 18));
                item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                    @Override public void onFocusChange(View view, boolean focused) {
                        view.setBackgroundDrawable(glassBackground(focused, accent, 18));
                        view.animate().cancel();
                        view.animate().scaleX(focused ? 1.035f : 1f).scaleY(focused ? 1.035f : 1f)
                                .setDuration(120).start();
                    }
                });
                item.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        try { dialog.dismiss(); startExternal(entry.intent, "Este aplicativo não pôde ser aberto."); }
                        catch (Throwable t) { Log.e(TAG, "App drawer launch failed: " + entry.label, t); toast("Não foi possível abrir " + entry.label + "."); }
                    }
                });
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(entry.icon);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                item.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
                TextView label = text(entry.label, 14, Color.WHITE,
                        Typeface.create("sans-serif-medium", Typeface.NORMAL));
                label.setGravity(Gravity.CENTER);
                label.setMaxLines(2);
                label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
                labelParams.topMargin = dp(5);
                item.addView(label, labelParams);

                int column = i % 5, row = i / 5;
                int previous = column == 0 ? itemId : itemId - 1;
                int next = column == 4 || i + 1 == entries.size() ? itemId : itemId + 1;
                int above = row == 0 ? itemId : itemId - 5;
                int below = i + 5 >= entries.size() ? itemId : itemId + 5;
                item.setNextFocusLeftId(previous);
                item.setNextFocusRightId(next);
                item.setNextFocusUpId(above);
                item.setNextFocusDownId(below);

                GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                        GridLayout.spec(row), GridLayout.spec(column));
                params.width = dp(184);
                params.height = dp(112);
                params.setMargins(dp(5), dp(5), dp(5), dp(5));
                grid.addView(item, params);
            }
            scroll.addView(grid, new ScrollView.LayoutParams(-1, -2));
            panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
            TextView footer = text("← → ↑ ↓ navegar     OK abrir     VOLTAR fechar", 12, 0xFFA8B5C8,
                    Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams footerParams = wrap();
            footerParams.topMargin = dp(10);
            panel.addView(footer, footerParams);
            dialog.setContentView(panel);
            dialog.show();
            // Registro como modal ativo: sem isto o D-pad sintético roteia o
            // movimento para a janela da Home e os tiles se mexem junto.
            dismissDialogSafely(activeModalDialog);
            activeModalDialog = dialog;
            appDrawerGrid = grid;
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface ignored) {
                    if (activeModalDialog == dialog) activeModalDialog = null;
                    appDrawerGrid = null;
                }
            });
            Window window = dialog.getWindow();
            if (window != null) {
                int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(72), dp(1120));
                int height = Math.min(getResources().getDisplayMetrics().heightPixels - dp(64), dp(620));
                window.setBackgroundDrawableResource(android.R.color.transparent);
                WindowManager.LayoutParams attributes = window.getAttributes();
                attributes.dimAmount = 0.68f;
                window.setAttributes(attributes);
                window.setLayout(width, height);
            }
            final View first = grid.getChildAt(0);
            if (first != null) scroll.post(new Runnable() {
                @Override public void run() { first.requestFocus(); }
            });
        } catch (Throwable t) { Log.e(TAG, "Could not build application list", t); toast("Lista de aplicativos indisponível."); }
    }

    private void showSafeFallback() {
        try {
            TextView safe = text("Philco Home\nOK abre a TV", 28, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL));
            safe.setGravity(Gravity.CENTER);
            safe.setFocusable(true); safe.setFocusableInTouchMode(true); safe.setClickable(true);
            safe.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { launchTv(); }
            });
            setContentView(safe);
            safe.requestFocus();
        } catch (Throwable ignored) { }
    }

    private void toast(String message) {
        try { Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show(); }
        catch (Throwable ignored) { }
    }

    @Override public void onUserInteraction() {
        super.onUserInteraction();
        lastHomeInteraction = SystemClock.elapsedRealtime();
        if (!isIdleScreensaverVisible() && (saverBacklightDimmed || saverOriginalBacklight >= 0))
            restoreBacklightAfterIdle();
        scheduleHomeIdleMonitor();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        event = mapGamepadKey(event);
        if (isIdleScreensaverVisible()) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) dismissIdleScreensaver();
            return true;
        }
        // REV11: segurar a seta nao dispara rajada de foco.
        if (PadRawInput.throttleDirectionalRepeat(event)) return true;
        return super.dispatchKeyEvent(event);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (isIdleScreensaverVisible()) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) dismissIdleScreensaver();
            return true;
        }
        return super.dispatchTouchEvent(event);
    }

    // ---- Gamepad (REV8): A/B + Xbox One remap + eixos via evdev (PadRawInput) ----
    private PadRawInput padRawInput;

    private static KeyEvent mapGamepadKey(KeyEvent event) {
        int code = event.getKeyCode();
        int mapped = code == KeyEvent.KEYCODE_BUTTON_A ? KeyEvent.KEYCODE_DPAD_CENTER
                   : code == KeyEvent.KEYCODE_BUTTON_B ? KeyEvent.KEYCODE_BACK
                   : code == KeyEvent.KEYCODE_BUTTON_SELECT ? KeyEvent.KEYCODE_BACK
                   : code == KeyEvent.KEYCODE_BUTTON_START ? KeyEvent.KEYCODE_MENU
                   : code == KeyEvent.KEYCODE_BUTTON_X ? KeyEvent.KEYCODE_MENU
                   : code == KeyEvent.KEYCODE_BUTTON_L1 ? KeyEvent.KEYCODE_VOLUME_DOWN
                   : code == KeyEvent.KEYCODE_BUTTON_R1 ? KeyEvent.KEYCODE_VOLUME_UP : code;
        if (mapped == code) return event;
        return new KeyEvent(event.getDownTime(), event.getEventTime(), event.getAction(),
                mapped, event.getRepeatCount(), event.getMetaState(),
                event.getDeviceId(), event.getScanCode(), event.getFlags(), event.getSource());
    }

    /** Primeiro disparo e repeticao do stick/gamepad na Home.
     *  Valores deliberadamente lentos: o analogico do controle do firmware
     *  gera muita variacao e a Home precisa de previsibilidade, nao de rajada. */
    private static final long PAD_AXIS_FIRST_DELAY_MS = 1100L;
    private static final long PAD_AXIS_REPEAT_MS = 900L;

    private int padAxisX = 0;
    private int padAxisY = 0;
    private final Runnable padAxisRepeat = new Runnable() {
        @Override public void run() {
            if (padAxisX != 0 || padAxisY != 0) {
                dispatchSyntheticDpad(padAxisX, padAxisY);
                foregroundHandler.postDelayed(this, PAD_AXIS_REPEAT_MS);
            }
        }
    };

    private void handlePadAxis(int dx, int dy) {
        if (dx != padAxisX || dy != padAxisY) {
            padAxisX = dx;
            padAxisY = dy;
            foregroundHandler.removeCallbacks(padAxisRepeat);
            if (dx != 0 || dy != 0) {
                if (isIdleScreensaverVisible()) dismissIdleScreensaver();
                dispatchSyntheticDpad(dx, dy);
                foregroundHandler.postDelayed(padAxisRepeat, PAD_AXIS_FIRST_DELAY_MS);
            }
        }
    }

    private void dispatchSyntheticDpad(int x, int y) {
        int direction = x < 0 ? View.FOCUS_LEFT
                      : x > 0 ? View.FOCUS_RIGHT
                      : y < 0 ? View.FOCUS_UP
                      : y > 0 ? View.FOCUS_DOWN : 0;
        if (direction == 0) return;
        // Seletor de paisagens: enquanto aberto, o foco vive no próprio diálogo.
        // Nada navega a Home (tiles não se mexem); ◀ ▶ mudam a prévia pelo mesmo
        // handler das teclas reais, OK aplica e fecha, ▲ ▼ são ignorados.
        if (scenePickerDialog != null && scenePickerDialog.isShowing()) {
            if (scenePickerKeyHandler != null) {
                int keyCode = x < 0 ? KeyEvent.KEYCODE_DPAD_LEFT
                              : x > 0 ? KeyEvent.KEYCODE_DPAD_RIGHT
                              : y < 0 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN;
                scenePickerKeyHandler.onKey(scenePickerDialog, keyCode,
                        new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
            }
            return;
        }
        // Navegação direta: no KitKat a busca de foco direcional acontece no
        // ViewRootImpl somente para eventos reais do pipeline; chaves sintéticas
        // via dispatchKeyEvent não navegam. Reproduzimos aqui o mesmo mecanismo.
        android.view.Window targetWindow = getWindow();
        if (systemStatusDialog != null && systemStatusDialog.isShowing() && systemStatusDialog.getWindow() != null)
            targetWindow = systemStatusDialog.getWindow();
        else if (quickControlsDialog != null && quickControlsDialog.isShowing() && quickControlsDialog.getWindow() != null)
            targetWindow = quickControlsDialog.getWindow();
        else if (joystickControlDialog != null && joystickControlDialog.isShowing() && joystickControlDialog.getWindow() != null)
            targetWindow = joystickControlDialog.getWindow();
        else if (activeModalDialog != null && activeModalDialog.isShowing() && activeModalDialog.getWindow() != null)
            targetWindow = activeModalDialog.getWindow();
        View focused = targetWindow.getCurrentFocus();
        boolean mainWindow = targetWindow == getWindow();
        if (focused == null) {
            // Focus lost (touch mode, window switch): re-seed on the default tile
            // and still apply this movement, instead of parking it on the decor
            // (a full-screen dead end just like the root container was). Dentro
            // de um diálogo, re-semeia no primeiro item do drawer para o
            // movimento permanecer no diálogo.
            View seed = mainWindow ? findViewById(R.id.tile_smarttube) : null;
            if (seed == null && appDrawerGrid != null) seed = appDrawerGrid.getChildAt(0);
            if (seed == null) {
                if (mainWindow) targetWindow.getDecorView().requestFocus();
                return;
            }
            seed.requestFocus();
            focused = seed;
        }
        View next = focused.focusSearch(direction);
        if (next != null && next != focused) {
            next.requestFocus(direction);
        } else if (mainWindow && swallowsWindowFocus(focused)) {
            // Proven dead end: a focusable view spanning the whole window has no
            // directional candidate, so every key is dropped and the TV goes
            // inert. Re-seed on the default tile and apply the movement once.
            View seed = findViewById(R.id.tile_smarttube);
            if (seed != null && seed != focused) {
                seed.requestFocus();
                View retry = seed.focusSearch(direction);
                if (retry != null && retry != seed) retry.requestFocus(direction);
            }
        }
    }

    // A view spanning the entire window (root container, saver overlay) can hold
    // focus while offering FocusFinder no way out in any direction.
    private boolean swallowsWindowFocus(View v) {
        if (v == null) return false;
        return v.getWidth() >= getResources().getDisplayMetrics().widthPixels
                && v.getHeight() >= getResources().getDisplayMetrics().heightPixels;
    }

    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_CLASS_JOYSTICK) != 0) {
            if (isIdleScreensaverVisible()) {
                dismissIdleScreensaver();
                return true;
            }
            // Quando o evdev está acessível (chmod 777), ele é a fonte boa:
            // MotionEvents esparsos com settle (0,0) fantasma são ignorados.
            // Sem acesso ao nó (após reboot), usa o fallback do framework para
            // os analógicos/HAT não ficarem mortos na Home.
            if (padRawInput == null || !padRawInput.hasActiveReader()) {
                int dx = padDirection(event.getAxisValue(MotionEvent.AXIS_HAT_X),
                        event.getAxisValue(MotionEvent.AXIS_X));
                int dy = padDirection(event.getAxisValue(MotionEvent.AXIS_HAT_Y),
                        event.getAxisValue(MotionEvent.AXIS_Y));
                handleFrameworkPadAxis(dx, dy);
            }
            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private boolean frameworkPadReleasePending;
    private final Runnable frameworkPadRelease = new Runnable() {
        @Override public void run() {
            if (!frameworkPadReleasePending) return;
            frameworkPadReleasePending = false;
            padAxisX = 0;
            padAxisY = 0;
            foregroundHandler.removeCallbacks(padAxisRepeat);
        }
    };

    /**
     * Fallback de eixos pelo framework. O firmware entrega um (0,0) fantasma
     * ~20 ms depois do evento real; zerar na hora matava a repetição do stick.
     * O zero só é aceito depois de 150 ms sem novo eixo não-zero.
     */
    private void handleFrameworkPadAxis(int dx, int dy) {
        if (dx != 0 || dy != 0) {
            foregroundHandler.removeCallbacks(frameworkPadRelease);
            frameworkPadReleasePending = false;
            if (dx != padAxisX || dy != padAxisY) {
                padAxisX = dx;
                padAxisY = dy;
                foregroundHandler.removeCallbacks(padAxisRepeat);
                if (isIdleScreensaverVisible()) dismissIdleScreensaver();
                dispatchSyntheticDpad(dx, dy);
                foregroundHandler.postDelayed(padAxisRepeat, PAD_AXIS_FIRST_DELAY_MS);
            }
            return;
        }
        if (padAxisX == 0 && padAxisY == 0) return;
        if (!frameworkPadReleasePending) {
            frameworkPadReleasePending = true;
            foregroundHandler.postDelayed(frameworkPadRelease, 150L);
        }
    }

    private static int padDirection(float hat, float stick) {
        if (hat < -0.5f || stick < -0.4f) return -1;
        if (hat > 0.5f || stick > 0.4f) return 1;
        return 0;
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // Dynamic Bar: mirror the real volume change without intercepting the key.
            expandDynamicBar();
            foregroundHandler.removeCallbacks(volumeIndicatorRefreshRunnable);
            foregroundHandler.postDelayed(volumeIndicatorRefreshRunnable, 380L);
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP && volumeUpUnmuteKeyHeld) return true;
        if (preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)
                && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                volumeUpUnmuteKeyHeld = true;
                try {
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    setRealtekMute(null, audio, false, -1);
                    updateVolumeIndicator();
                } catch (Throwable t) {
                    Log.e(TAG, "Volume-up could not clear persisted media mute", t);
                    toast("Não foi possível restaurar o áudio. Tente novamente.");
                }
            }
            // The first volume-up restores the exact pre-mute level. Consume both
            // volume keys until mute is cleared so no key changes the saved level.
            return true;
        }
        if (isShoulderButton(keyCode)) {
            shoulderPressed.add(keyCode);
            if (shoulderPressed.size() >= 4) {
                shoulderPressed.clear();
                showGamingOverlay();
                return true;
            }
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) { launchSettings(); return true; }
        return super.onKeyDown(keyCode, event);
    }

    private boolean isShoulderButton(int code) {
        return code == KeyEvent.KEYCODE_BUTTON_L1 || code == KeyEvent.KEYCODE_BUTTON_L2
                || code == KeyEvent.KEYCODE_BUTTON_R1 || code == KeyEvent.KEYCODE_BUTTON_R2;
    }

    private void showGamingOverlay() {
        if (isFinishing()) return;
        try {
            final boolean current = preferences().getBoolean(PREF_MOUSE_MODE, false);
            AlertDialog.Builder builder = new AlertDialog.Builder(this);
            builder.setTitle("Menu de jogo");
            builder.setMessage("Atalho R1+R2+L1+L2");
            builder.setPositiveButton(current ? "Desativar modo mouse" : "Ativar modo mouse",
                    new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialog, int which) {
                            preferences().edit().putBoolean(PREF_MOUSE_MODE, !current).apply();
                            toast(!current ? "Modo mouse ativado" : "Modo mouse desativado (D-pad)");
                        }
                    });
            builder.setNegativeButton("Fechar", null);
            builder.show();
        } catch (Throwable t) {
            Log.w(TAG, "Gaming overlay failed", t);
        }
    }

    private static final class WeatherResult {
        boolean ok;
        boolean hasDailyRange;
        boolean isDay = true;
        int temperature, temperatureMax, temperatureMin, code;
        String description, error;
        static WeatherResult error(String value) { WeatherResult result = new WeatherResult(); result.error = value; return result; }
    }

    private static final class LaunchEntry {
        final String label; final Intent intent; final Drawable icon;
        LaunchEntry(String label, Intent intent, Drawable icon) { this.label=label; this.intent=intent; this.icon=icon; }
    }
}
