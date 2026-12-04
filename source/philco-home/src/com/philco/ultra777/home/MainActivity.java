package com.philco.ultra777.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.ActivityManager.RunningAppProcessInfo;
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
import android.text.format.DateFormat;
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
    /** [dyncfg] Conteudo do centro da Dynamic Bar: 0 auto, 1 noticias, 2 clima, 3 sistema,
     *  4 relogio, 5 fonte. */
    private static final String PREF_DYN_CENTER_MODE = "dyn_center_mode";
    /** [cfg] Preferencias opcionais do dono (todas com padrao seguro). */
    private static final String PREF_VOLUME_STEP = "volume_step";           // 1..5, padrao 2
    private static final String PREF_RGB_ON_MUSIC = "rgb_on_music";         // padrao true
    private static final String PREF_RESTORE_VOLUME = "restore_volume_on_boot"; // padrao true
    private static final String PREF_BAR_AUTOHIDE = "dyn_bar_autohide";     // padrao false
    /** [perf] Modo desempenho reversivel (NAO é overclock): reduz ciclos da Home
     *  e prioriza menos threads de trabalho. Padrao false. */
    private static final String PREF_PERFORMANCE_MODE = "performance_mode";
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
    /** [audio-reboot] Ultimo indice de volume de midia realmente audivel (para restaurar apos o boot). */
    private static final String PREF_LAST_AUDIBLE_VOLUME = "music_last_audible_volume";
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
    /* RASCUNHA (fora do commit de Home): remover/revisar comentarios mock isoladamente. */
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
    private TextView clockView, dateView, cityView, temperatureView,
            highLowMaxView, highLowMinView,
            weatherDescriptionView, weatherUpdatedView, weatherNowLabelView, brandView,
            nowPlayingTitleView, nowPlayingStatusView;
    /** Ultimo artista exibido no card; preservado enquanto o foco mostra a dica de teclas. */
    private String lastNowPlayingArtist = "";
    private ProgressBar nowPlayingProgress;
    private LinearLayout weatherCard;
    private LinearLayout nowPlayingBar;
    private MusicWaveView nowPlayingWave;
    private DockCaptionView dockCaptionView;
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
        if (homeActive) foregroundHandler.postDelayed(newsCycleRunnable,
                isPerformanceModeEnabled() ? 60000L : 10000L);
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
            // [audio-reboot] A retomada da ultima faixa fica a cargo do MusicPlaybackService
            // (restorePersistedPlayback, em thread de fundo). Duplicar aqui gerava race de
            // duplo play() e query MediaStore na main thread.
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            homeMusicService = null;
            foregroundHandler.removeCallbacks(homePlaybackProgressTick);
        }
    };
    private int currentWeatherCode = -1;
    private TvGlyphView volumeGlyph;
    private ImageView wifiGlyph, saverWeatherGlyph;
    private TvGlyphView weatherGlyph;
    private TvGlyphView saverWifiGlyph;
    private TextView wifiStatusView, volumeStatusView, padStatusView;
    private View padDivider;
    private LinearLayout homeStatusRow;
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
    // Dynamic Bar: a ilha interativa antiga (DynamicBarIsland) foi REMOVIDA.
    // [vibe] 01/12: a Aurora pill (auroraDynamicBar) assumiu o id dynamic_bar,
    // o foco D-pad e todos os dados; o ciclo de noticias alimenta o centro dela.
    private AuroraDynamicBarView auroraDynamicBar;
    // [vibe] Alvo de ▲ do dock: o FocusFinder exige que o nextFocusUpId aponte para uma
    // view FOCABLE (o container dynamic_bar e unfocusable). Marcamos o primeiro filho
    // focavel da barra com id gerado e usamos esse id nos tiles.
    private int auroraBarFirstFocusId = View.NO_ID;
    /** [beam] Fonte Realtek ativa (0 = nenhuma), para marcar o tile no dock. */
    private int activeSourceId = 0;

    /**
     * [audio-reboot] Le o snapshot persistido do player (status + ultima faixa tocada). O estado
     * de reproducao em memoria se perde no reboot da TV, entao este e a fonte para retomar som.
     */
    private boolean persistedMediaPlaybackWasPlaying() {
        try {
            SharedPreferences prefs = getSharedPreferences("philco_music_player", MODE_PRIVATE);
            int statusOrdinal = prefs.getInt("playback_status", PlaybackState.Status.IDLE.ordinal());
            String lastUri = prefs.getString("last_uri", null);
            return statusOrdinal == PlaybackState.Status.PLAYING.ordinal() && lastUri != null;
        } catch (Throwable t) { Log.w(TAG, "Persisted music playback state read failed", t); return false; }
    }

    /** Repaint unico no fim do P1 mais curto (volume/manchete), sem timer fixo. */
    private final Runnable dynBarRefresh = new Runnable() {
        @Override public void run() {
            if (isFinishing()) return;
            updateDynamicBar();
        }
    };
    private final Runnable volumeIndicatorRefreshRunnable = new Runnable() {
        @Override public void run() { updateVolumeIndicator(); }
    };
    /**
     * [audio-reboot] Recuperacao unica do volume de midia apos o resume/boot. O atraso cobre o
     * HAL de audio, que nao aceita volume nos primeiros segundos depois do BOOT_COMPLETED.
     */
    private final Runnable audioVolumeRecoveryRunnable = new Runnable() {
        @Override public void run() { recoverAudibleMediaVolumeAfterResume(); }
    };
    /**
     * [audio-reboot] Recuperacao de volume roda UMA vez por ciclo de vida do processo (boot).
     * Sem isto, baixar o volume a 0 manualmente e voltar a Home faria o app subir o volume
     * contra a vontade do dono. So e marcada quando a recuperacao conclui ou desiste.
     */
    private volatile boolean audioVolumeRecoveryDone;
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
            // [audio-reboot] O firmware consome as teclas de volume, então o app não vê cada
            // mudança. Esta leitura periódica mantém o alerta de volume e, principalmente, o
            // `music_last_audible_volume` usado pela restauração no boot sempre certo.
            updateVolumeIndicator();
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
                // [kimi] padding top maior para o conteudo ficar abaixo da Aurora Bar do topo.
                content.setPadding(dp(56), dp(124), dp(48), dp(24));
                content.setClipChildren(false);
                root.addView(content, new FrameLayout.LayoutParams(-1, -1));

                // [kimi] A Aurora Dynamic Bar SUBSTITUI a ilha do topo, no MESMO lugar e com o
                // MESMO id (dynamic_bar) para a navegacao D-pad continuar. A ilha antiga nao e
                // montada (dynamicBar = null; seus metodos tem null-check e retornam cedo).
                auroraDynamicBar = new AuroraDynamicBarView(this);
                auroraDynamicBar.setId(R.id.dynamic_bar);
                auroraDynamicBar.setListener(new AuroraDynamicBarView.Listener() {
                    @Override public void onVolumeClick() { openQuickControls(); }
                    @Override public void onWifiClick() { launchSettings(); }
                    @Override public void onCenterClick() { dynBarPrimaryAction(); }
                    @Override public void onCenterLongClick() { refreshNews(true); }
                    @Override public void onPrevClick() { skipHomeTrack(false); }
                    @Override public void onPlayClick() { toggleHomePlayback(); }
                    @Override public void onNextClick() { skipHomeTrack(true); }
                    // [beam] Redesenho da barra: volume direto, mute, folhas e OEM.
                    @Override public void onVolumeAdjust(final int deltaPercent) { adjustMediaVolume(deltaPercent); }
                    @Override public void onVolumeMuteToggle() { toggleMediaMuteFromBar(); }
                    @Override public void onQuickSheet() { openQuickControls(); }
                    @Override public void onOemSound() { launchOemTvSettings("sound"); }
                    @Override public void onMusicApp() { openMusicPage(); }
                    @Override public void onNewsRefresh() { refreshNews(true); }
                    // [fix] Manchete anterior/proxima direto na folha (antes "anterior"
                    // chamava o centro duas vezes e avancava duas manchetes).
                    @Override public void onNewsStep(final boolean next) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { cycleNewsManually(next); }
                        });
                    }
                    // [dyncfg] Dono escolhe o conteudo do centro da barra.
                    @Override public void onCenterModePick(final int mode) {
                        preferences().edit().putInt(PREF_DYN_CENTER_MODE, mode).apply();
                        final String[] names = {"Automático", "Notícias", "Clima (detalhes)",
                                "Sistema", "Relógio", "Fonte de vídeo"};
                        final String chosen = mode >= 0 && mode < names.length ? names[mode] : "Automático";
                        Log.i(TAG, "Dynamic bar center mode: " + chosen);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                toast("Barra: " + chosen);
                                updateDynamicBar();
                            }
                        });
                    }
                    @Override public void onVolumeStepChange() {
                        int next = volumeStepValue() % 5 + 1;
                        preferences().edit().putInt(PREF_VOLUME_STEP, next).apply();
                        Log.i(TAG, "Volume step: " + next);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                toast("Passo do volume: " + next + " ponto(s)");
                                updateDynamicBar();
                            }
                        });
                    }
                    @Override public void onRgbToggle() {
                        boolean next = !preferences().getBoolean(PREF_RGB_ON_MUSIC, true);
                        preferences().edit().putBoolean(PREF_RGB_ON_MUSIC, next).apply();
                        Log.i(TAG, "Aurora RGB on music: " + next);
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                toast(next ? "Borda colorida ligada" : "Borda colorida desligada");
                                updateDynamicBar();
                            }
                        });
                    }
                });
                // [hybrid] WRAP_CONTENT: a barra vira pílula de 396 dp e o root passa a medir o
                // pill (468 quando a folha abre). MATCH_PARENT aqui seguraria 1176 px e
                // nada do esboço caberia. Margens laterais a 0 para centralizar de verdade
                // (eram 56/48, 4 px de assimetria).
                FrameLayout.LayoutParams auroraParams = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                auroraParams.leftMargin = 0;
                auroraParams.rightMargin = 0;
                auroraParams.topMargin = dp(28);
                root.addView(auroraDynamicBar, auroraParams);

                // [vibe] Id no primeiro elemento focavel da barra (volBtn, hoje dentro do pill)
                // para virar alvo explicito de ▲. Busca recursiva: a barra agrupa
                // seus itens dentro do pill, entao o filho direto nao e focavel.
                View barFocusTarget = firstFocusable(auroraDynamicBar);
                if (barFocusTarget != null) {
                    barFocusTarget.setId(View.generateViewId());
                    auroraBarFirstFocusId = barFocusTarget.getId();
                    Log.i(TAG, "Aurora bar focus target: " + barFocusTarget.getId());
                } else {
                    Log.w(TAG, "Aurora bar has no focusable child for dock UP");
                }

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
                // Card de horario plano: sem tilt, perspectiva ou camera distance.
                // O relogio usa o peso Light (traco visivel a 100sp); o Thin ficava
                // fino demais ao lado do vidro mais escuro. Sombra curta apenas para
                // separar o numero do wallpaper.
                clockView = text("00:00", 116, Color.WHITE, TYPE_CLOCK_FACE);


        clockView.setIncludeFontPadding(false);
        clockView.setShadowLayer(dp(1.5f), 0, dp(1), 0x66000000);
        dateView = text("", 28, 0xFFF7FBFF, TYPE_CLOCK_FACE);
        dateView.setSingleLine(true);
        dateView.setEllipsize(TextUtils.TruncateAt.END);
                        dateView.setIncludeFontPadding(false);
                dateView.setShadowLayer(dp(1), 0, dp(1), 0x55000000);
                timeBlock.addView(clockView, new LinearLayout.LayoutParams(-1, dp(126)));
                LinearLayout.LayoutParams dateParams = wrap();
                dateParams.topMargin = dp(5);
                timeBlock.addView(dateView, dateParams);
                LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(dp(360), dp(216));
                timeParams.topMargin = dp(106);
                header.addView(timeBlock, timeParams);
                // [kimi] Relogio grande GONE: a Aurora Bar do topo ja mostra a hora (anti-redundancia).
                timeBlock.setVisibility(View.GONE);
                View headerSpacer = new View(this);
                header.addView(headerSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

                LinearLayout right = new LinearLayout(this);
                right.setOrientation(LinearLayout.VERTICAL);
                right.setGravity(Gravity.TOP | Gravity.RIGHT);
                right.setClipChildren(false);
                LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(dp(392), -2);
                rightParams.topMargin = dp(52);
                header.addView(right, rightParams);

                // Tres pills independentes, como na referencia. Cada botao mantem
                // seu id, foco e acao; o vidro pertence ao botao, nao ao contêiner.
                LinearLayout controls = new LinearLayout(this);

        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setPadding(0, 0, 0, 0);
        controls.setClipChildren(false);
        addActionButton(controls, "Paisagem", TvGlyphView.SCENE, 0xFFE6F4F6,
                R.id.shortcut_scenes, new View.OnClickListener() {
                    @Override public void onClick(View v) { showScenePicker(); }
                });
        addActionButton(controls, "Ajustes", TvGlyphView.SETTINGS, 0xFFE6F4F6,
                R.id.shortcut_settings, new View.OnClickListener() {
                    @Override public void onClick(View v) { showQuickControls(); }
                });
        addActionButton(controls, "Standby", TvGlyphView.MOON, 0xFFE6F4F6,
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
        weatherParams.topMargin = dp(36);
        weatherParams.gravity = Gravity.RIGHT;
        right.addView(weather, weatherParams);
        // [kimi] Card de clima GONE: a Aurora Bar do topo ja mostra o clima (anti-redundancia).
        weatherCard.setVisibility(View.GONE);

        nowPlayingBar = createNowPlayingBar();
        LinearLayout.LayoutParams nowPlayingParams = new LinearLayout.LayoutParams(dp(392), dp(78));
        nowPlayingParams.topMargin = dp(28);
        nowPlayingParams.gravity = Gravity.RIGHT;
        right.addView(nowPlayingBar, nowPlayingParams);

        // Wi-Fi e volume ficam na Command Bar expandida. Esta linha so reaparece
        // como aviso quando os eixos do gamepad estiverem indisponiveis.
        homeStatusRow = createStatusRow();
        homeStatusRow.setVisibility(View.GONE);
        LinearLayout.LayoutParams statusParams =
                new LinearLayout.LayoutParams(-2, dp(34));
        statusParams.topMargin = dp(10);
        statusParams.gravity = Gravity.RIGHT;
        right.addView(homeStatusRow, statusParams);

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
        // Legenda da navibar: nome do tile em foco, branco com contorno preto,
        // centralizado logo acima da capsula do dock ("no topo, em cima no meio").
        dockCaptionView = new DockCaptionView(this);
        LinearLayout.LayoutParams captionParams = new LinearLayout.LayoutParams(-1, dp(26));
        captionParams.gravity = Gravity.CENTER_HORIZONTAL;
        captionParams.bottomMargin = dp(2);
        content.addView(dockCaptionView, captionParams);
        // Dock compacto da referencia: 880x100dp, somente icones.
        LinearLayout.LayoutParams dockParams = new LinearLayout.LayoutParams(dp(880), dp(100));
        dockParams.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(createDock(), dockParams);
        // Indicador decorativo sob o dock. Nao fokavel.
        View homeIndicator = new View(this);
        homeIndicator.setFocusable(false);
        homeIndicator.setBackgroundDrawable(barPanel(0x66FFFFFF, 0, dp(2), 0));
        LinearLayout.LayoutParams indicatorParams = new LinearLayout.LayoutParams(dp(70), dp(4));
        indicatorParams.gravity = Gravity.CENTER_HORIZONTAL;
        indicatorParams.topMargin = dp(12);
        indicatorParams.bottomMargin = dp(38);
        content.addView(homeIndicator, indicatorParams);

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

    /** OK na barra: controla a musica; sem musica, gira manchetes; senao abre detalhes. */
    private void dynBarPrimaryAction() {
        if (dynHasTrack()) { toggleHomePlayback(); return; }
        if (newsSnapshot != null && newsSnapshot.hasTitles()) {
            cycleNewsManually(true);
            return;
        }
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

    /** [cfg] Auto-ocultar a barra: so entra em acao se o dono ligar a opcao. */
    private final Runnable barAutoHide = new Runnable() {
        @Override public void run() {
            if (!preferences().getBoolean(PREF_BAR_AUTOHIDE, false)) return;
            if (auroraDynamicBar == null || isIdleScreensaverVisible()) return;
            if (auroraDynamicBar.isSubmenuOpen()) return; // folha aberta = usuario usando
            // [fix] Nao esconder um item que esta com o foco: a barra sumiria por
            // baixo do dono e as teclas seguintes pareceriam mortas.
            if (auroraDynamicBar.hasFocus()) return;
            auroraDynamicBar.animate().cancel();
            auroraDynamicBar.animate().alpha(0f).translationY(-dp(8))
                    .setDuration(220L).start();
            Log.i(TAG, "Dynamic bar auto-hidden");
        }
    };

    private void scheduleBarAutoHide() {
        foregroundHandler.removeCallbacks(barAutoHide);
        if (!preferences().getBoolean(PREF_BAR_AUTOHIDE, false)) return;
        foregroundHandler.postDelayed(barAutoHide, 10000L);
    }

    private void cancelBarAutoHide() {
        foregroundHandler.removeCallbacks(barAutoHide);
        if (auroraDynamicBar != null && auroraDynamicBar.getAlpha() < 1f) {
            auroraDynamicBar.animate().cancel();
            auroraDynamicBar.animate().alpha(1f).translationY(0f).setDuration(180L).start();
        }
    }

    /** [cfg] Nome legivel da fonte Realtek ativa (usado no modo Fonte e no dock). */
    private String sourceLabel(int source) {
        switch (source) {
            case 1: return "TV a cabo";
            case 5: return "AV";
            case 17: return "HDMI 2";
            case 18: return "HDMI 1";
            case 27: return "TV aberta";
            default: return null;
        }
    }

    /** [cfg] Passo do volume escolhido pelo dono (1..5, padrao 2). */
    private int volumeStepValue() {
        return Math.max(1, Math.min(5, preferences().getInt(PREF_VOLUME_STEP, 2)));
    }

    /** [dyncfg] Existe algum estado P0 de sistema para mostrar (senao o modo Sistema
     *  cai no comportamento automatico, para nao ficar uma linha vazia). */
    private boolean dynHasSystemState() {
        return dynP0Gaming || dynP0Transfer || dynP0Remote || dynP0Muted;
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

    /** [kimi] Alimenta a Aurora Dynamic Bar com os mesmos dados da ilha do topo. */
    private void updateAuroraDynamicBar() {
        if (auroraDynamicBar == null) return;
        PlaybackState state = lastPlaybackState != null ? lastPlaybackState
                : PlayerStateRepository.get().getState();
        boolean hasTrack = state != null && state.track != null
                && (state.status == PlaybackState.Status.PLAYING
                || state.status == PlaybackState.Status.PAUSED);
        boolean playing = hasTrack && state.status == PlaybackState.Status.PLAYING;
        int vol = Math.max(0, lastVolumePercent);
        boolean wifiConnected = wifiSignal != null && wifiSignal.connected;
        int centerMode = preferences().getInt(PREF_DYN_CENTER_MODE,
                AuroraDynamicBarView.MODE_AUTO);
        auroraDynamicBar.setCenterMode(centerMode);
        auroraDynamicBar.setVolumeStep(volumeStepValue());
        auroraDynamicBar.setRgbEnabled(preferences().getBoolean(PREF_RGB_ON_MUSIC, true));
        auroraDynamicBar.setVolume(vol, lastVolumeMuted);
        auroraDynamicBar.setWifi(wifiConnected, wifiSignal == null ? 0 : wifiSignal.bars, lastWifiSsid);

        String centerSummary;
        // [dyncfg] O dono escolhe o conteudo do centro; "Automatico" mantem a
        // cadeia de sempre (faixa > estado do sistema > noticias).
        if (centerMode == AuroraDynamicBarView.MODE_WEATHER) {
            SharedPreferences weather = preferences();
            String temp = weather.getString(PREF_TEMP, "");
            if (temp.endsWith("°")) temp += "C";
            String desc = weather.getString(PREF_DESC, "");
            String city = weather.getString(PREF_CITY, DEFAULT_CITY);
            boolean hasMax = weather.contains(PREF_TEMP_MAX) && weather.contains(PREF_TEMP_MIN);
            String range = hasMax
                    ? "Máx " + weather.getInt(PREF_TEMP_MAX, 0) + "° · Mín " + weather.getInt(PREF_TEMP_MIN, 0) + "°"
                    : "";
            long updatedAt = weather.getLong(PREF_TIME, 0L);
            String when = updatedAt > 0
                    ? DateFormat.format("HH:mm", updatedAt).toString() : "";
            String line2 = (TextUtils.isEmpty(desc) ? "Condição indisponível" : desc)
                    + (hasMax || when.length() == 0 ? "" : " · " + when);
            String line3 = (range.length() == 0 ? "" : range + (when.length() == 0 ? "" : " · "))
                    + (when.length() == 0 ? "" : "Atualizado " + when);
            String title = TextUtils.isEmpty(temp) ? "--°C" : temp;
            auroraDynamicBar.setWeatherDetail(
                    city.length() > 18 ? city.substring(0, 18) + "…" : city,
                    title, line2, line3);
            centerSummary = "Clima: " + title + " " + line2;
        } else if (centerMode == AuroraDynamicBarView.MODE_SYSTEM) {
            // Sistema sempre mostra algo do aparelho: com P0 ativo o estado
            // relevante; sem P0, volume/wifi/saida de audio (nunca cair em
            // noticias — o dono escolheu "Sistema" de proposito).
            if (dynHasSystemState()) {
                String output = audioOutputLabel();
                String label, title, subtitle;
                if (dynP0Gaming) {
                    label = "GAMING"; title = "Modo jogo ativo"; subtitle = "Moonlight";
                } else if (dynP0Transfer) {
                    label = "TRANSFERÊNCIA"; title = "Enviando arquivos para a TV"; subtitle = "Aguarde o término";
                } else if (dynP0Remote) {
                    label = "REMOTO"; title = "Central remota ativa";
                    subtitle = dynRemotePin == null ? "Na rede local" : "PIN " + dynRemotePin;
                } else if (dynP0Muted) {
                    label = "MUDO"; title = "Áudio silenciado"; subtitle = output + " · VOL+ para voltar";
                } else {
                    label = "SEM WI-FI"; title = "Conecte-se para clima e notícias"; subtitle = "Exibindo cache";
                }
                auroraDynamicBar.setSystemDetail(label, title, subtitle);
                centerSummary = title;
            } else {
                String output = audioOutputLabel();
                String volLine = lastVolumeMuted ? "Áudio silenciado"
                        : "Volume " + Math.max(0, lastVolumePercent) + "%";
                String wifiLine = wifiConnected
                        ? (lastWifiSsid.length() > 0 ? lastWifiSsid : "Wi-Fi conectado")
                        : "Sem Wi-Fi";
                auroraDynamicBar.setSystemDetail("SISTEMA", volLine, wifiLine + " · " + output);
                centerSummary = volLine + " " + wifiLine;
            }
        } else if (centerMode == AuroraDynamicBarView.MODE_CLOCK) {
            // [cfg] Relogio grande + data: util quando a barra e a unica coisa
            // que o dono olha (modo de tela limpa).
            String time = DateFormat.format("HH:mm", System.currentTimeMillis()).toString();
            String date = DateFormat.format("EEE, dd/MM", System.currentTimeMillis()).toString();
            auroraDynamicBar.setCenterClock(time, date);
            centerSummary = "Relogio: " + time;
        } else if (centerMode == AuroraDynamicBarView.MODE_SOURCE) {
            // [cfg] Qual entrada esta no ar + como trocar.
            int source = -1;
            try { source = Settings.System.getInt(getContentResolver(), "PlayingSource", -1); }
            catch (Throwable ignored) { }
            String name = sourceLabel(source);
            auroraDynamicBar.setSourceDetail("FONTE DE VÍDEO",
                    name == null ? "Entrada desconhecida" : name,
                    "OK nos tiles do dock para trocar");
            centerSummary = "Fonte: " + (name == null ? "desconhecida" : name);
        } else if (centerMode == AuroraDynamicBarView.MODE_NEWS
                && newsSnapshot != null && newsSnapshot.hasTitles()) {
            int total = newsSnapshot.titles.size();
            int idx = newsIndex < 0 ? 0 : (newsIndex % total);
            String headline = newsSnapshot.titles.get(idx);
            auroraDynamicBar.setNews(headline, idx, total);
            centerSummary = "Notícias: " + headline;
        } else if (hasTrack) {
            String title = !TextUtils.isEmpty(state.track.title) ? state.track.title : "Música";
            String artist = state.track.artist == null ? "" : state.track.artist;
            auroraDynamicBar.setTrack(title, artist, playing, true);
            centerSummary = title + (TextUtils.isEmpty(artist) ? "" : " - " + artist);
        } else if (dynGetPriority() == 0) {
            // [vibe] Estados P0 no centro quando nao ha faixa (herdado da ilha
            // antiga): gaming, transferencia, central remota (PIN), mudo, sem wifi.
            // Com faixa tocando o centro fica na musica; volume/wifi ja refletem.
            String output = audioOutputLabel();
            String label, title, subtitle;
            int glyph, accent;
            if (dynP0Gaming) {
                glyph = TvGlyphView.GAMING; accent = 0xFFB18CFF;
                label = "GAMING"; title = "Modo jogo ativo"; subtitle = "Moonlight";
            } else if (dynP0Transfer) {
                glyph = TvGlyphView.WIFI; accent = TOKEN_CYAN;
                label = "TRANSFERÊNCIA"; title = "Enviando arquivos para a TV"; subtitle = "Aguarde o termino";
            } else if (dynP0Remote) {
                glyph = TvGlyphView.APPS; accent = TOKEN_GOLD;
                label = "REMOTO"; title = "Central remota ativa";
                subtitle = dynRemotePin == null ? "Na rede local" : "PIN " + dynRemotePin;
            } else if (dynP0Muted) {
                glyph = TvGlyphView.VOLUME; accent = TOKEN_GOLD_LIGHT;
                label = "MUDO"; title = "Áudio silenciado"; subtitle = output + " · VOL+ para voltar";
            } else {
                glyph = TvGlyphView.WIFI; accent = 0xFFFF8A80;
                label = "SEM WI-FI"; title = "Conecte-se para clima e notícias"; subtitle = "Exibindo cache";
            }
            auroraDynamicBar.setStatus(glyph, accent, label, title, subtitle);
            centerSummary = title;
        } else if (newsSnapshot != null && newsSnapshot.hasTitles()) {
            int total = newsSnapshot.titles.size();
            int idx = newsIndex < 0 ? 0 : (newsIndex % total);
            String headline = newsSnapshot.titles.get(idx);
            auroraDynamicBar.setNews(headline, idx, total);
            centerSummary = "Notícias: " + headline;
        } else {
            auroraDynamicBar.setTrack("Nenhuma faixa", "", false, false);
            centerSummary = "Nenhuma faixa";
        }
        SharedPreferences prefs = preferences();
        // [kimi] mesma normalizacao do card de clima: so completa "C" quando ja termina em "°".
        String temp = prefs.getString(PREF_TEMP, "");
        if (temp.endsWith("°")) temp += "C";
        String desc = prefs.getString(PREF_DESC, "");
        auroraDynamicBar.setWeather(temp, desc, prefs.getInt(PREF_CODE, -1), isNightNow());
        auroraDynamicBar.setContentDescription("Volume " + (lastVolumeMuted ? "mudo" : vol + "%")
                + ", " + (wifiConnected ? "Wi-Fi conectado" : "Sem Wi-Fi")
                + ", " + centerSummary
                + (TextUtils.isEmpty(temp) ? "" : ", " + temp + " " + desc)
                + ". OK controla, esquerda e direita trocam de faixa, segurar atualiza as notícias.");
    }

    private void updateDynamicBar() {
        // [vibe] 01/12: a ilha antiga foi removida; este metodo e o unico
        // caminho de pintura da Aurora pill (eventos + ciclo de noticias).
        // Os estados P0 moram em updateAuroraDynamicBar (centro da pill).
        updateAuroraDynamicBar();
        // Repaint unico no fim do P1 mais curto (expiracao de destaque).
        long now = SystemClock.elapsedRealtime();
        long next = Math.max(dynP1VolumeExpireMs, Math.max(dynP1MusicExpireMs, dynP1NewsExpireMs));
        foregroundHandler.removeCallbacks(dynBarRefresh);
        if (next > now) foregroundHandler.postDelayed(dynBarRefresh, next - now + 60L);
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
        if (auroraDynamicBar != null) auroraDynamicBar.setVisibility(View.GONE);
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
        if (auroraDynamicBar != null) auroraDynamicBar.setVisibility(View.VISIBLE);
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
     * Card de clima (identidade nova, hierarquia Apple): vidro grafite espelhado
     * em duas zonas. Zona esquerda fixa com a condicao no topo e o glifo vetorial
     * centralizado; divisor discreto; zona direita com cidade + selo AGORA,
     * temperatura dominante, Max/Min em linha unica e credito do provedor.
     * Sem blur em tempo real, sem alocacao em onDraw, compat. API 19.
     */
    private LinearLayout createWeatherCard() {
        LinearLayout card = new LinearLayout(this);
        weatherCard = card;
        card.setId(R.id.weather_box);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(12), dp(6), dp(12), dp(6));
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

        // Zona esquerda (118dp): condicao no topo, glifo vetorial centralizado.
        LinearLayout conditionPanel = new LinearLayout(this);
        conditionPanel.setOrientation(LinearLayout.VERTICAL);
        conditionPanel.setGravity(Gravity.CENTER);
        weatherDescriptionView = text("Buscando…", 15, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        weatherDescriptionView.setSingleLine(true);
        weatherDescriptionView.setGravity(Gravity.CENTER);
        weatherDescriptionView.setEllipsize(TextUtils.TruncateAt.END);
        conditionPanel.addView(weatherDescriptionView, new LinearLayout.LayoutParams(-1, dp(20)));

        weatherGlyph = new TvGlyphView(this, TvGlyphView.WEATHER, Color.WHITE);
        LinearLayout.LayoutParams glyphParams = new LinearLayout.LayoutParams(dp(66), dp(66));
        glyphParams.topMargin = dp(4);
        conditionPanel.addView(weatherGlyph, glyphParams);
        LinearLayout.LayoutParams conditionParams = new LinearLayout.LayoutParams(dp(118), -1);
        card.addView(conditionPanel, conditionParams);

        // Divisor discreto entre as duas zonas.
        View divider = new View(this);
        divider.setBackgroundColor(0x2EFFFFFF);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(dp(1), dp(84));
        dividerParams.leftMargin = dp(6);
        dividerParams.rightMargin = dp(10);
        card.addView(divider, dividerParams);

        // Zona direita: cidade + AGORA, temperatura, Max/Min e credito.
        LinearLayout currentPanel = new LinearLayout(this);
        currentPanel.setOrientation(LinearLayout.VERTICAL);
        currentPanel.setGravity(Gravity.CENTER_VERTICAL);
        currentPanel.setPadding(dp(8), 0, 0, 0);

        LinearLayout cityRow = new LinearLayout(this);
        cityRow.setGravity(Gravity.CENTER_VERTICAL);
        cityView = text(DEFAULT_CITY, 17, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cityView.setSingleLine(true);
        cityView.setEllipsize(TextUtils.TruncateAt.END);
        cityRow.addView(cityView, new LinearLayout.LayoutParams(0, dp(22), 1f));
        weatherNowLabelView = text("AGORA", 9, 0xFFB8CADB,
                Typeface.create("sans-serif", Typeface.BOLD));
        weatherNowLabelView.setSingleLine(true);
        LinearLayout.LayoutParams nowParams = new LinearLayout.LayoutParams(-2, dp(14));
        nowParams.leftMargin = dp(6);
        cityRow.addView(weatherNowLabelView, nowParams);
        currentPanel.addView(cityRow, new LinearLayout.LayoutParams(-1, dp(22)));

        temperatureView = text("--°", 46, Color.WHITE, displayTypeface());
        temperatureView.setSingleLine(true);
        temperatureView.setShadowLayer(dp(2), 0, dp(1), 0x66000000);
        LinearLayout.LayoutParams tempParams = new LinearLayout.LayoutParams(-1, dp(50));
        tempParams.topMargin = dp(2);
        currentPanel.addView(temperatureView, tempParams);

        LinearLayout highLowRow = new LinearLayout(this);
        highLowRow.setGravity(Gravity.CENTER_VERTICAL);
        highLowMaxView = text("", 12, 0xFFDDE7F2, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        highLowMaxView.setSingleLine(true);
        highLowRow.addView(highLowMaxView, wrap());
        View dot = new View(this);
        dot.setBackgroundDrawable(barPanel(0xFFDDE7F2, 0, dp(2), 0));
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(3), dp(3));
        dotParams.leftMargin = dp(6);
        dotParams.rightMargin = dp(6);
        highLowRow.addView(dot, dotParams);
        highLowMinView = text("", 12, 0xFFDDE7F2, Typeface.create("sans-serif-medium", Typeface.NORMAL));
        highLowMinView.setSingleLine(true);
        highLowRow.addView(highLowMinView, wrap());
        currentPanel.addView(highLowRow, new LinearLayout.LayoutParams(-1, dp(18)));

        TextView attribution = text(getString(R.string.weather_attribution), 7, 0xFF8295A8,
                Typeface.create("sans-serif", Typeface.NORMAL));
        attribution.setSingleLine(true);
        currentPanel.addView(attribution, new LinearLayout.LayoutParams(-1, dp(11)));

        card.addView(currentPanel, new LinearLayout.LayoutParams(0, -1, 1f));

        card.setNextFocusLeftId(R.id.shortcut_scenes);
        card.setNextFocusRightId(R.id.shortcut_settings);
        // Up lands on the FIRST shortcut (Scenes); landing on Standby would dim the
        // screen on an accidental press — real navigation bug caught via uiautomator dump.
        // Alvo explicito focavel: o container dynamic_bar e unfocusable.
        card.setNextFocusUpId(auroraBarFocusTargetId());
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

        // REV12: estado visivel quando o gamepad esta conectado mas o no evdev
        // nao abre (sem permissao). Fica oculto no caso normal.
        padDivider = new View(this);
        padDivider.setBackgroundColor(0x33FFFFFF);
        padDivider.setVisibility(View.GONE);
        LinearLayout.LayoutParams padDividerParams = new LinearLayout.LayoutParams(dp(1), dp(14));
        padDividerParams.leftMargin = dp(11);
        padDividerParams.rightMargin = dp(11);
        row.addView(padDivider, padDividerParams);
        padStatusView = text("Sem controle", 11, 0xFFFFC46B,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        padStatusView.setVisibility(View.GONE);
        LinearLayout.LayoutParams padTextParams = wrap();
        padTextParams.leftMargin = dp(7);
        row.addView(padStatusView, padTextParams);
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

    /**
     * Icone HDMI: plugue branco (philco_hdmi.png) com o numero da porta impresso no
     * centro do corpo do conector. O numero usa cor grafite (contraste sobre o branco)
     * e ocupa a area solida abaixo das duas lâminas, sem encostar no recorte superior.
     */
    private FrameLayout createHdmiPortIcon(String port, int accent) {
        FrameLayout icon = new FrameLayout(this);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        ImageView connector = new ImageView(this);
        connector.setImageResource(R.drawable.philco_hdmi);
        connector.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams connectorParams = new FrameLayout.LayoutParams(-1, -1,
                Gravity.CENTER);
        icon.addView(connector, connectorParams);
        // Numero na cor do tile escurecida (contraste alto sobre o branco) para HDMI1
        // continuar ciano e HDMI2 continuar violeta sem perder legibilidade.
        TextView portNumber = text(port, 18, darkenOnWhite(accent),
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        portNumber.setGravity(Gravity.CENTER);
        // Sem sombra: o numero e impresso sobre o plugue branco.
        portNumber.setShadowLayer(0, 0, 0, 0);
        // O centro do CORPO do plugue fica ~4dp abaixo do centro geometrico do quadro
        // (as duas laminas superiores ocupam a parte de cima da imagem).
        portNumber.setPadding(0, dp(7), 0, 0);
        FrameLayout.LayoutParams numberParams = new FrameLayout.LayoutParams(-1, -1,
                Gravity.CENTER);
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
        // [vibe] weather_box fica GONE (anti-redundancia): UP do dock sobe para o primeiro
        // filho focavel da Aurora Bar (alvo explicito precisa ser focavel).
        tile.setNextFocusUpId(auroraBarFocusTargetId());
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
        // Somente o icone fica visivel; titulo e funcao seguem no contentDescription.
        View icon = (glyph == TvGlyphView.HDMI1 || glyph == TvGlyphView.HDMI2)
                ? createHdmiPortIcon(glyph == TvGlyphView.HDMI1 ? "1" : "2", accent)
                : new TvGlyphView(this, glyph, accent);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
        // 9 * 82 + 8 * 9 + margens ~= 810dp: folga para foco dentro do dock 880dp.
        // [beam] métrica unica com o restante da interface (raio 22, respiro 9).
        LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(dp(82), dp(78));
        tileParams.leftMargin = (id == R.id.tile_ar ? dp(3) : dp(9));
        tileParams.rightMargin = 0;
        row.addView(tile, tileParams);
        // [beam] guarda a referencia para marcar a entrada ATIVA no dock.
        dockTileRefs.add(new DockTileRef(tile, accent, sourceForGlyph(glyph)));
        tile.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(final View view, boolean focused) {
                view.setBackgroundDrawable(dockTileBackground(focused, isActiveDockTile(view), accent));
                if (dockCaptionView != null) {
                    if (focused) {
                        // Nome do item em foco, sempre centralizado no topo do dock.
                        dockCaptionView.setCaption(title);
                    } else if (dockScroll == null || dockScroll.findFocus() == null) {
                        // Foco saiu do dock para outro controle da Home.
                        dockCaptionView.setCaption("");
                    }
                }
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

    /** Pill independente de vidro claro; anel branco somente no foco. */
    private GradientDrawable actionSegmentBackground(boolean focused) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xA8C2D4D8, 0x8A809BA6}
                        : new int[]{0x7299ADB3, 0x66778894});
        shape.setCornerRadius(dp(25));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFFFFFFFF : 0x55E7F4F5);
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
    /** Capsula do dock: vidro grafite/azul translucido, sem blur em tempo real. */
    private GradientDrawable dockCapsuleBackground() {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xC9435B68, 0xB8253947});
        shape.setCornerRadius(dp(30));
        shape.setStroke(dp(1), 0x66D8ECEF);
        return shape;
    }

    private GradientDrawable dockTileBackground(boolean focused, int accent) {
        return dockTileBackground(focused, false, accent);
    }

    /**
     * [beam] Tile do dock: foco manda (vidro claro + anel branco); sem foco, a
     * entrada ATIVA leva um anel ciano discreto — o dono ve qual fonte está no
     * ar sem precisar ler a faixa de marca.
     */
    private GradientDrawable dockTileBackground(boolean focused, boolean active, int accent) {
        if (focused) return glassBackground(true, accent, 22);
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                active ? new int[]{0x66536B7A, 0x66405763} : new int[]{0x55536B7A, 0x5534485A});
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(active ? 2 : 1), active ? 0xCC7FE3F2 : 0x38D7E7EE);
        return shape;
    }

    /** [beam] Referencia de um tile do dock para o estado "entrada ativa". */
    private static final class DockTileRef {
        final View view; final int accent; final int sourceId;
        DockTileRef(View view, int accent, int sourceId) {
            this.view = view; this.accent = accent; this.sourceId = sourceId;
        }
    }

    private final java.util.ArrayList<DockTileRef> dockTileRefs = new java.util.ArrayList<DockTileRef>();

    /** [beam] Fonte Realtek de cada tile (0 = tile que nao representa entrada). */
    private int sourceForGlyph(int glyph) {
        switch (glyph) {
            case TvGlyphView.ANTENNA: return 27;   // TV aberta
            case TvGlyphView.RECEIVER: return 1;   // TV a cabo
            case TvGlyphView.RCA: return 5;        // AV
            case TvGlyphView.HDMI1: return 18;
            case TvGlyphView.HDMI2: return 17;
            default: return 0;
        }
    }

    private boolean isActiveDockTile(View tile) {
        if (tile == null) return false;
        for (DockTileRef ref : dockTileRefs) {
            if (ref.view == tile) return ref.sourceId > 0 && ref.sourceId == activeSourceId;
        }
        return false;
    }

    /** [beam] Repinta os 9 tiles para refletir a entrada ativa (barato, so 9 views). */
    private void refreshDockActiveTiles() {
        if (dockTileRefs.isEmpty()) return;
        for (DockTileRef ref : dockTileRefs) {
            boolean active = ref.sourceId > 0 && ref.sourceId == activeSourceId;
            ref.view.setBackgroundDrawable(dockTileBackground(ref.view.hasFocus(), active, ref.accent));
        }
    }

    /** Card de musica (mock): vidro lilas. Foco = mais vivo + anel branco.
     *  O gradiente focado continua escuro o bastante para o texto branco. */
    private GradientDrawable musicGlassBackground(boolean focused) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xC99B83C8, 0xB67E67AD, 0xC6A88CD0}
                        : new int[]{0xA88770B2, 0x966A5798, 0xAA9475B8});
        shape.setCornerRadius(dp(30));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xFFFFFFFF : 0x77E4D5F2);
        return shape;
    }

    /**
     * [vibe] Alvo de foco EXPLICITO para a Aurora Bar: sempre o PRIMEIRO FILHO
     * FOCAVEL (volBtn), porque o container dynamic_bar e unfocusable e o
     * FocusFinder descarta alvos nao focaveis ou invisiveis -- era a causa real
     * do "UP preso no dock" (DOCKUP-01). Fallback para o id do container apenas
     * enquanto a barra ainda nao foi montada.
     */
    private int auroraBarFocusTargetId() {
        return auroraBarFirstFocusId != View.NO_ID ? auroraBarFirstFocusId : R.id.dynamic_bar;
    }

    /** Todos os atalhos do dock sobem para o mesmo alvo: a Aurora Bar. */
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
        // Gradiente estatico simula vidro fosco claro sem blur nem alocacao por frame.
        GradientDrawable shape = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0x8AB7C8CC, 0x71869CA8, 0x7FA8B9BE}
                        : new int[]{0x669EB5BB, 0x5274878F, 0x6295A7AD});
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(focused ? 2 : 1), focused ? 0xEFFFFFFF : 0x77D9ECEE);
        return shape;
    }

    private GradientDrawable glassBackground(boolean focused, int accent, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(focused ? 0xE52C3A4D : 0xD0101926);
        shape.setCornerRadius(dp(radiusDp));
        shape.setStroke(dp(focused ? 2.5f : 1f), focused ? TOKEN_FOCUS_RING : ((accent & 0x00FFFFFF) | 0x77000000));
        return shape;
    }

    /** Vidro grafite do card de clima: duas zonas, alto contraste, anel ciano no foco. */
    private GradientDrawable weatherGlassBackground(boolean focused) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xF02A3444, 0xF01B2431}
                        : new int[]{0xE6242C36, 0xE61A2028});
        shape.setCornerRadius(dp(20));
        shape.setStroke(dp(focused ? 3 : 1), focused ? 0xFF00E5FF : 0x44FFFFFF);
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
                    nowPlayingStatusView.setTextColor(0xFFF1E8FF);
                } else {
                    nowPlayingStatusView.setText(lastNowPlayingArtist);
                    nowPlayingStatusView.setTextColor(0xFFF1E8FF);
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
        // weather_box esta GONE (anti-redundancia): alvo explicito focavel.
        bar.setNextFocusUpId(auroraBarFocusTargetId());
        bar.setNextFocusDownId(R.id.tile_smarttube);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        bar.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));

        TextView badge = text("\u266B", 22, Color.WHITE,
                Typeface.create("sans-serif-medium", Typeface.NORMAL));
        badge.setGravity(Gravity.CENTER);
        GradientDrawable badgeShape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xAA9B7BC4, 0xAA71519B});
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

        nowPlayingStatusView = text("", 12, 0xFFF1E8FF,
                Typeface.create("sans-serif", Typeface.NORMAL));
        nowPlayingStatusView.setSingleLine(true);
        nowPlayingStatusView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams statusLine = new LinearLayout.LayoutParams(-1, -2);
        statusLine.topMargin = dp(2);
        labels.addView(nowPlayingStatusView, statusLine);

        nowPlayingWave = new MusicWaveView(this, 0xFF8FE6F2, 0xFFD7B4FA, 0xFFFFF0A6);
        row.addView(nowPlayingWave, new LinearLayout.LayoutParams(dp(78), dp(36)));

        nowPlayingProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        nowPlayingProgress.setMax(1000);
        GradientDrawable progressTrack = new GradientDrawable();
        progressTrack.setColor(0x44ffffff);
        progressTrack.setCornerRadius(dp(2));
        GradientDrawable progressFill = new GradientDrawable();
        progressFill.setColor(0xffd9c2f2);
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
        // Nunca abandonar o foco numa view que ficou GONE: ao parar a musica com
        // o card focado, desce para o clima; ao reaparecer, restaura quando possivel.
        View focusedBefore = nowPlayingBar.findFocus();
        View weatherBox = findViewById(R.id.weather_box);
        // [kimi] Mini-player sempre GONE: a Aurora Bar do topo ja mostra a faixa (anti-redundancia).
        int visibility = View.GONE;
        if (nowPlayingBar.getVisibility() != visibility) {
            nowPlayingBar.setVisibility(visibility);
            if (visibility == View.GONE && focusedBefore != null) {
                // Fallback so funciona em alvo VISIVEL: requestFocus em view GONE
                // nao move o foco (weather_box esta GONE por anti-redundancia).
                View fallback = weatherBox != null && weatherBox.getVisibility() == View.VISIBLE
                        ? weatherBox : findViewById(R.id.tile_smarttube);
                if (fallback == null) fallback = findViewById(R.id.dynamic_bar);
                if (fallback != null) fallback.requestFocus();
            } else if (visibility == View.VISIBLE && focusedBefore != null
                    && nowPlayingBar.findFocus() == null) {
                focusedBefore.requestFocus();
            }
        }
        if (weatherBox != null) weatherBox.setNextFocusDownId(active
                ? R.id.music_card : R.id.tile_smarttube);
        // [vibe] music_card/weather_box estao GONE: UP unificado no primeiro filho focavel
        // da Aurora Bar (o container dynamic_bar nao e focavel e seria rejeitado).
        retargetDockUp(auroraBarFocusTargetId());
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
        // music_card esta GONE: alvo explicito focavel (barra Aurora).
        strip.setNextFocusUpId(auroraBarFocusTargetId());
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
        Thread newsWorker = new Thread(new Runnable() {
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
        }, "news-refresh");
        startPerfWorkerThread(newsWorker);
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
            foregroundHandler.postDelayed(homePlaybackProgressTick,
                    isPerformanceModeEnabled() ? 4000L : 1000L);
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
        params.leftMargin = id == R.id.shortcut_scenes ? 0 : dp(8);
        parent.addView(button, params);
        if (id == R.id.shortcut_scenes) {
            // Esquerda leva a Aurora Bar; o alvo explicito precisa ser FOCAVEL
            // (o container dynamic_bar e unfocusable e o FocusFinder o descarta,
            // caindo no heuristico -- mesma causa do bug do UP do dock).
            button.setNextFocusLeftId(auroraBarFocusTargetId());
            button.setNextFocusRightId(R.id.shortcut_settings);
            button.setNextFocusDownId(R.id.tile_smarttube);
            button.setNextFocusUpId(id);
        } else if (id == R.id.shortcut_settings) {
            button.setNextFocusLeftId(R.id.shortcut_scenes);
            button.setNextFocusRightId(R.id.shortcut_standby);
            button.setNextFocusDownId(R.id.tile_smarttube);
            button.setNextFocusUpId(id);
        } else if (id == R.id.shortcut_standby) {
            button.setNextFocusLeftId(R.id.shortcut_settings);
            button.setNextFocusRightId(id);
            button.setNextFocusDownId(R.id.tile_smarttube);
            button.setNextFocusUpId(id);
        } else {
            button.setNextFocusLeftId(R.id.shortcut_scenes);
            button.setNextFocusRightId(id);
            button.setNextFocusDownId(R.id.tile_smarttube);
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
    /** Escurece a cor de destaque para texto/numero legivel sobre branco (mantem o matiz). */
    private int darkenOnWhite(int accent) {
        int r = (int)(Color.red(accent) * 0.30f);
        int g = (int)(Color.green(accent) * 0.30f);
        int b = (int)(Color.blue(accent) * 0.30f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
    private SharedPreferences preferences() { return getSharedPreferences(PREFS, MODE_PRIVATE); }

    /** [perf] Estado persistido do Modo Desempenho. Sempre reversivel e sem tocar em clock. */
    private boolean isPerformanceModeEnabled() {
        try {
            return preferences().getBoolean(PREF_PERFORMANCE_MODE, false);
        } catch (Throwable t) {
            Log.w(TAG, "Could not read performance mode flag", t);
            return false;
        }
    }

    /** [perf] Alterna o Modo Desempenho e regula os ciclos internos da Home. */
    private void setPerformanceModeEnabled(boolean enabled) {
        preferences().edit().putBoolean(PREF_PERFORMANCE_MODE, enabled).apply();
        // Fecha ciclos novos imediatamente; a reativacao volta pelos pontos normais
        // de update (news, tick de progresso e barras dinamicas).
        if (enabled) {
            foregroundHandler.removeCallbacks(newsCycleRunnable);
            foregroundHandler.postDelayed(newsCycleRunnable, performanceDelayMs(10000L));
            foregroundHandler.postDelayed(dynBarRefresh, performanceDelayMs(4000L));
        } else {
            foregroundHandler.postDelayed(newsCycleRunnable, 10000L);
            foregroundHandler.postDelayed(dynBarRefresh, 1000L);
        }
        // Só rearma o tick quando a música estiver realmente rodando; ao
        // iniciar/atualizar uma faixa os fluxos normais refazem o agendamento.
        scheduleHomePlaybackProgress(null);
    }

    /** [perf] Delay base normal em modo comum, mais lento em modo desempenho. */
    private long performanceDelayMs(long baseMs) {
        return isPerformanceModeEnabled() ? Math.max(baseMs * 4L, 60000L) : baseMs;
    }

    /** [perf] Aplica prioridade menor às threads de trabalho quando o modo está ligado. */
    private void startPerfWorkerThread(Thread thread) {
        try {
            thread.setPriority(isPerformanceModeEnabled()
                    ? Thread.MIN_PRIORITY + 2 : Thread.NORM_PRIORITY);
        } catch (Throwable t) {
            Log.w(TAG, "Could not set performance thread priority", t);
        }
        thread.start();
    }

    private void updateClock() {
        if (clockView == null || dateView == null) return;
        // IANA Etc/GMT signs are reversed: Etc/GMT+3 is fixed UTC-03:00.
        TimeZone displayZone = TimeZone.getTimeZone("Etc/GMT+3");
        Calendar now = Calendar.getInstance(displayZone);
        clockView.setText(String.format(Locale.getDefault(), "%02d:%02d",
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
        // Dia da semana abreviado: "Segunda-feira • 30/11/2026" nao cabe nos 298dp
        // uteis do card e quebrava em duas linhas, com a segunda cortada pela borda.
        SimpleDateFormat homeDateFormat = new SimpleDateFormat("EEE, dd/MM/yyyy",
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
                highLowMaxView.setText("M\u00E1x " + prefs.getInt(PREF_TEMP_MAX, 0) + "\u00B0");
                highLowMinView.setText("M\u00EDn " + prefs.getInt(PREF_TEMP_MIN, 0) + "\u00B0");
            } else {
                highLowMaxView.setText("");
                highLowMinView.setText("");
            }
        }
        if (weatherNowLabelView != null) {
            boolean fresh = updatedAt > 0 && System.currentTimeMillis() - updatedAt < WEATHER_TTL_MS;
            weatherNowLabelView.setText(fresh ? "AGORA" : "\u00DALTIMA");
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
        if (weatherGlyph != null) {
            weatherGlyph.setWeatherCode(code);
            weatherGlyph.setWeatherNight(night);
        }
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
            weatherTask = new WeatherRefreshTask(this, city, prefs, reportFailure).execute();
        } catch (Throwable t) { weatherTask = null; Log.e(TAG, "Could not start weather refresh", t); if (reportFailure) toast("Previsão indisponível."); }
    }

    /**
     * [fiscal] AsyncTask estatico + WeakReference: a versao anonima mantinha
     * referencia implicita a MainActivity e vazava a tela em recreate/rotacao
     * (lint StaticFieldLeak). Toda atualizacao de UI passa por get() com
     * checagem de null/isFinishing, no padrao AsyncTask/WeakReference.
     */
    private static final class WeatherRefreshTask extends AsyncTask<Void, Void, WeatherResult> {
        private final java.lang.ref.WeakReference<MainActivity> ref;
        private final String city;
        private final SharedPreferences prefs;
        private final boolean reportFailure;

        WeatherRefreshTask(MainActivity activity, String city, SharedPreferences prefs, boolean reportFailure) {
            this.ref = new java.lang.ref.WeakReference<MainActivity>(activity);
            this.city = city;
            this.prefs = prefs;
            this.reportFailure = reportFailure;
        }

        @Override protected WeatherResult doInBackground(Void... ignored) {
            MainActivity activity = ref.get();
            if (activity == null) return null;
            try { return activity.fetchWeather(city, prefs); }
            catch (Throwable t) { Log.w(TAG, "Weather request failed; using cached value", t); return WeatherResult.error("NETWORK"); }
        }

        @Override protected void onPostExecute(WeatherResult result) {
            MainActivity activity = ref.get();
            if (activity == null) return;
            activity.weatherTask = null;
            try {
                if (activity.isFinishing()) return;
                if (!city.equalsIgnoreCase(prefs.getString(PREF_CITY, DEFAULT_CITY))) {
                    activity.refreshWeather(true, reportFailure);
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
                    activity.updateWeatherDisplay(null);
                } else {
                    Log.w(TAG, "Weather refresh returned no usable data (" + (result == null ? "null" : result.error) + ")");
                    String cached = prefs.getString(PREF_WEATHER, "");
                    activity.updateWeatherDisplay(TextUtils.isEmpty(cached)
                            ? (result != null && "CITY_NOT_FOUND".equals(result.error) ? "Cidade não encontrada" : "Sem dados · toque para tentar")
                            : "Último dado salvo · offline");
                    if (reportFailure) activity.toast("Previsão indisponível. O último dado salvo foi mantido.");
                }
                activity.schedulePeriodicWeatherRefresh();
            } catch (Throwable t) { Log.e(TAG, "Weather display update failed", t); }
        }

        @Override protected void onCancelled(WeatherResult result) {
            MainActivity activity = ref.get();
            if (activity == null) return;
            activity.weatherTask = null;
            activity.schedulePeriodicWeatherRefresh();
        }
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

            dialog.setContentView(panel);
            dialog.show();
            // [beam] Paisagens tambem ancorado na navibar (mesmo encaixe dos
            // ajustes rapidos): menu deixa de flutuar no meio da tela.
            Window pickerWindow = dialog.getWindow();
            if (pickerWindow != null) {
                pickerWindow.setBackgroundDrawableResource(android.R.color.transparent);
                WindowManager.LayoutParams attrs = pickerWindow.getAttributes();
                attrs.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                attrs.dimAmount = 0.35f;
                pickerWindow.setAttributes(attrs);
                pickerWindow.setLayout(Math.min(dp(880),
                                getResources().getDisplayMetrics().widthPixels - dp(32)),
                        WindowManager.LayoutParams.WRAP_CONTENT);
                int gap = dp(70);
                View anchor = dockScroll != null ? dockScroll : homeContent;
                if (anchor != null) {
                    int[] location = new int[2];
                    anchor.getLocationOnScreen(location);
                    gap = Math.max(dp(24),
                            getResources().getDisplayMetrics().heightPixels - location[1] + dp(10));
                }
                WindowManager.LayoutParams positioned = pickerWindow.getAttributes();
                positioned.y = gap;
                pickerWindow.setAttributes(positioned);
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
                        AlertDialog picker = new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Escolher foto de parede")
                            .setItems(items, new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface dialog, int which) {
                                    final String chosen = uris.get(which);
                                    dialog.dismiss();
                                    applyPhotoWallpaper(chosen);
                                }
                            })
                            .setNegativeButton("Cancelar", null)
                            .create();
                        showModalDialog(picker);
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

    private void showModalDialog(final Dialog dialog) {
        showModalDialog(dialog, null);
    }

    /**
     * Registra o diálogo como modal ativo e mostra. Quem precisar de um
     * OnDismissListener próprio passa em {@code extra}; o registro interno não
     * descarta mais o listener de quem chamou.
     */
    private void showModalDialog(final Dialog dialog,
            final DialogInterface.OnDismissListener extra) {
        if (dialog == null || isFinishing()) return;
        dismissDialogSafely(activeModalDialog);
        activeModalDialog = dialog;
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface dismissed) {
                if (activeModalDialog == dialog) activeModalDialog = null;
                if (extra != null) extra.onDismiss(dismissed);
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

    /**
     * [tester] Home é launcher padrão: VOLTAR não pode sair do app. Antes o
     * comportamento padrão concluía a Activity e trazia a activity anterior da
     * pilha (player de TV / SmartTube) para a frente. Um launcher de verdade
     * apenas ignora o VOLTAR — quem quer outro app usa os tiles do dock.
     */
    @Override public void onBackPressed() {
        if (auroraDynamicBar != null && auroraDynamicBar.isSubmenuOpen()) {
            auroraDynamicBar.closeSubmenu();
            return;
        }
        // Fica na Home de propósito (nada a fazer).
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
                        // [audio-reboot] Guarda o INDICE real do volume no dispositivo de saida ativo.
                        // O percentual enganaria: a UI mostra um valor enquanto o device ativo (2:)
                        // pode estar em 0. Sem isto o alvo de restauracao do boot ficava defasado
                        // (travado no ultimo valor lido) e o reboot voltava com o volume errado.
                        if (!muted && audio != null) {
                            int index = getMediaVolumeIndex(audio);
                            if (index > 0) preferences().edit().putInt(PREF_LAST_AUDIBLE_VOLUME, index).apply();
                        }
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
                                boolean changed = lastVolumePercent >= 0
                                        && (current != lastVolumePercent || muted != lastVolumeMuted);
                                lastVolumePercent = current;
                                lastVolumeMuted = muted;
                                updateIdleScreensaverContent();
                                if (changed && homeActive && !isIdleScreensaverVisible()) {
                                    // A tecla de volume e consumida pelo firmware; a barra
                                    // devolve o valor por 2 s como P1 (sem expandir em loop).
                                    dynP1VolumeExpireMs = SystemClock.elapsedRealtime() + 2000L;
                                }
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
            padRawInput.setAvailabilityListener(new PadRawInput.AvailabilityListener() {
                @Override public void onPadAxesAvailable(final boolean available) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (homeStatusRow != null) {
                                homeStatusRow.setVisibility(available ? View.GONE : View.VISIBLE);
                            }
                            if (padStatusView != null) {
                                padStatusView.setVisibility(available ? View.GONE : View.VISIBLE);
                            }
                            if (padDivider != null) {
                                padDivider.setVisibility(available ? View.GONE : View.VISIBLE);
                            }
                            if (available) {
                                padAxesWarningShown = false;
                                Log.i(TAG, "Gamepad axes available");
                            } else {
                                Log.w(TAG, "Gamepad axes unavailable: evdev node not readable");
                                if (!padAxesWarningShown) {
                                    padAxesWarningShown = true;
                                    toast("Controle: eixos indisponíveis. Os botões seguem funcionando.");
                                }
                            }
                        }
                    });
                }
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
            } else if (persistedMediaPlaybackWasPlaying()) {
                // [audio-reboot] Estado de playback em memoria perdeu-se no reboot; retoma a
                // ultima trilha persistida para o audio voltar apos a reinicializacao.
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
            // [audio-reboot] O volume de midia pode subir a 0 no boot; o HAL leva alguns
            // segundos para aceitar volume, por isso a recuperacao e agendada com atraso.
            foregroundHandler.postDelayed(audioVolumeRecoveryRunnable, 3500L);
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
        cancelBarAutoHide();
        foregroundHandler.removeCallbacks(audioVolumeRecoveryRunnable);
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
        foregroundHandler.removeCallbacks(dynBarRefresh);
        if (isIdleScreensaverVisible()) finishDismissIdleScreensaver();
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

    /**
     * [audio-reboot] Apos o reboot desta firmware o volume de midia (STREAM_MUSIC) no dispositivo
     * de saida ativo sobe a 0, e o BOOT_COMPLETED nao chega ao app (whitelist CVTE). Quando a Home
     * aparece, se o volume estiver em 0 e nao houver mute persistido, restaura o ultimo valor
     * audivel CONHECIDO (persistido) — evita que a TV "venha sem audio" sem adivinhar volume.
     * Sem valor persistido, o volume do usuario nao e tocado. Reintenta: o HAL pode nao estar pronto.
     */
    private void recoverAudibleMediaVolumeAfterResume() {
        // [audio-reboot] Uma recuperacao por ciclo de vida do processo (evita sobrescrever
        // um volume 0 escolhido manualmente pelo dono em resumes seguintes).
        if (audioVolumeRecoveryDone) return;
        // [cfg] Opcao do dono: sem ela, a TV nunca mexe no volume sozinha.
        if (!preferences().getBoolean(PREF_RESTORE_VOLUME, true)) return;
        ensureQuickControlWorker();
        if (quickControlWorker == null) return;
        final int[] attempts = new int[]{0};
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    if (preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    int max = audio == null ? 0 : audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    if (audio == null || max <= 0) throw new IllegalStateException("AudioManager unavailable");
                    int current = getMediaVolumeIndex(audio);
                    if (current > 0) {
                        audioVolumeRecoveryDone = true;
                        preferences().edit().putInt(PREF_LAST_AUDIBLE_VOLUME, current).apply();
                        return;
                    }
                    int target = preferences().getInt(PREF_LAST_AUDIBLE_VOLUME, -1);
                    if (target <= 0) {
                        // Sem volume audivel persistido nao ha o que restaurar:
                        // inventar um valor (ex.: max/2) mudaria o volume do usuario
                        // sem nenhuma evidencia do que ele tinha antes.
                        audioVolumeRecoveryDone = true;
                        Log.i(TAG, "Resume media volume recovery: sem valor audivel persistido, volume mantido");
                        return;
                    }
                    if (target > max) target = max;
                    setMediaVolumeIndex(audio, target);
                    int readBack = getMediaVolumeIndex(audio);
                    Log.i(TAG, "Resume media volume recovery: target=" + target + ", readBack=" + readBack);
                    if (readBack > 0) {
                        audioVolumeRecoveryDone = true;
                        preferences().edit().putInt(PREF_LAST_AUDIBLE_VOLUME, readBack).apply();
                        updateVolumeIndicator();
                        return;
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "Resume media volume recovery attempt failed", t);
                }
                if (attempts[0]++ < 5) quickControlWorker.postDelayed(this, 1000L);
                else audioVolumeRecoveryDone = true;
            }
        });
    }

    private void recoverPersistedMediaMute() {
        if (!preferences().getBoolean(PREF_MEDIA_MUTE_ACTIVE, false)) return;
        ensureQuickControlWorker();
        if (quickControlWorker == null) return;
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
            // [kimi] SmartTube e o mini-player do launcher nao podem disputar RAM/audio
            // num hardware de 512 MB. Pausa antes de abrir, sem tocar no player da TV.
            pauseHomeMusicForExternalPlayback();
            // [kimi] 720p no SmartTube morria por OOM neste hardware de 456 MB;
            // limpa processos em background antes de abrir (sem root, so sob pressao de RAM).
            freeRamForExternalPlayback();
            PackageManager pm = getPackageManager();
            Intent intent = pm.getLaunchIntentForPackage("org.smarttube.stable");
            startExternal(intent, "SmartTube não encontrado. Instale uma versão compatível.");
        } catch (Throwable t) { Log.e(TAG, "SmartTube launch failed", t); toast("Não foi possível abrir a SmartTube."); }
    }

    /** [kimi] Pausa somente o mini-player local, se ele estiver realmente tocando. */
    private void pauseHomeMusicForExternalPlayback() {
        try {
            if (homeMusicService != null && homeMusicService.isPlaying()) {
                homeMusicService.pause();
                updateNowPlaying(homeMusicService.getState());
            }
        } catch (Throwable t) {
            Log.w(TAG, "SmartTube launch: could not pause home mini-player", t);
        }
    }

    /** [kimi] Unicos pacotes que PODEM ser parados sob pressao de RAM.
     *  Pesquisa externa (AOSP 4.4.4 + notas em tmp/kimi-oom-research): matar adj 9-15
     *  preventivamente e liquido NEGATIVO — tira o pool de vitimas do LMK e o SIGKILL
     *  passa a cair no player em foreground. A excecao segura sao helpers realmente
     *  mortos no dia a dia desta TV (instalador, keychain, TTS, dialogos, wallpapers).
     *  Regra: o que nao esta aqui e protegido. */
    private static final String[] RAM_KILL_JUNK_PREFIXES = {
        "com.android.defcontainer",
        "com.android.keychain",
        "com.android.packageinstaller",
        "com.android.backupconfirm",
        "com.android.certinstaller",
        "com.android.vpndialogs",
        "com.android.proxyhandler",
        "com.android.sharedstoragebackup",
        "com.android.smspush",
        "com.android.dreams.",
        "com.android.galaxy4",
        "com.android.noisefield",
        "com.android.documentsui",
        "com.android.htmlviewer",
        "com.android.pacprocessor",
        "com.android.speechrecorder",
        "com.android.wallpapercropper",
        "com.android.wallpaper.livepicker",
        "com.android.development",
        "com.svox.pico",
    };

    /** [kimi] true se o pacote e um helper morto, liberavel sob pressao de RAM. */
    private boolean isRamKillJunk(String pkg) {
        for (String prefix : RAM_KILL_JUNK_PREFIXES) {
            if (pkg.equals(prefix) || pkg.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** [kimi] intervalo minimo entre duas limpezas (evita martelar se o dono insiste no tile). */
    private static final long RAM_KILL_COOLDOWN_MS = 60L * 1000L;
    /** [kimi] no mata mais que isto por vez: cada kill custa reinicio do app. */
    private static final int RAM_KILL_MAX_PER_CALL = 3;
    private long mLastRamKillAt = 0L;

    /**
     * [kimi] Libera RAM antes de abrir app externo, sem root.
     * Pela API publica {@link ActivityManager#killBackgroundProcesses(String)}
     * (permissao normal KILL_BACKGROUND_PROCESSES). Semantica verificada no AOSP 4.4.4:
     * mata servicos (adj 5) home/previous (6-7), cache (9-15) e nunca o foreground —
     * "the same as the kernel killing those processes... system will restart them as needed".
     * Portanto: so sob pressao real de memoria, com cooldown, com teto de kills,
     * sem processos compartilhados (pkgList com mais de um pacote), sem provider/service
     * em uso, sem foreground/visivel e somente para helpers mortos (ver {@link #RAM_KILL_JUNK_PREFIXES}).
     */
    private void freeRamForExternalPlayback() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) {
                return;
            }
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            // Gatilho conservador: lowMemory oficial do sistema, ou folga abaixo do
            // maior valor entre o proprio limite do sistema e 48 MB (nesta TV de
            // 456 MB, 48 MB livres ja eh pressao real para o decoder de video).
            long limit = Math.max(mi.threshold, 48L << 20);
            if (!(mi.lowMemory || mi.availMem < limit)) {
                Log.i(TAG, "freeRamForExternalPlayback: memoria folgada, nada feito (avail="
                        + (mi.availMem >> 20) + "MB limit=" + (limit >> 20) + "MB)");
                return;
            }
            long now = SystemClock.elapsedRealtime();
            if (now - mLastRamKillAt < RAM_KILL_COOLDOWN_MS) {
                Log.i(TAG, "freeRamForExternalPlayback: cooldown ativo, nada feito");
                return;
            }
            List<RunningAppProcessInfo> procs = am.getRunningAppProcesses();
            if (procs == null) {
                return;
            }
            int killed = 0;
            int skipped = 0;
            for (RunningAppProcessInfo p : procs) {
                if (killed >= RAM_KILL_MAX_PER_CALL) {
                    break;
                }
                if (p == null || p.pkgList == null || p.pkgList.length != 1) {
                    continue; // processo compartilhado: matar afeta varios pacotes
                }
                // IMPORTANCE_BACKGROUND (400) e o minimo seguro na API 19:
                // nao existem IMPORTANCE_CACHE/CANT_SAVE_STATE/FOREGROUND_SERVICE nesta API.
                if (p.importance < RunningAppProcessInfo.IMPORTANCE_BACKGROUND) {
                    continue;
                }
                // Nao matar quem tem provider ou servico em uso.
                if (p.importanceReasonCode == RunningAppProcessInfo.REASON_PROVIDER_IN_USE
                        || p.importanceReasonCode == RunningAppProcessInfo.REASON_SERVICE_IN_USE) {
                    continue;
                }
                String pkg = p.pkgList[0];
                if (pkg == null || getPackageName().equals(pkg) || !isRamKillJunk(pkg)) {
                    skipped++;
                    continue;
                }
                try {
                    am.killBackgroundProcesses(pkg);
                    killed++;
                    Log.i(TAG, "freeRamForExternalPlayback: parando " + pkg
                            + " (adj=" + p.importance + ")");
                } catch (Throwable t) {
                    Log.w(TAG, "freeRamForExternalPlayback: falha ao parar " + pkg, t);
                }
            }
            if (killed > 0) {
                mLastRamKillAt = now;
            }
            Log.i(TAG, "freeRamForExternalPlayback: memoria apertada (avail=" + (mi.availMem >> 20)
                    + "MB low=" + mi.lowMemory + ") parados=" + killed + " protegidos=" + skipped);
        } catch (Throwable t) {
            Log.w(TAG, "freeRamForExternalPlayback falhou", t);
        }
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
            AlertDialog prompt = new AlertDialog.Builder(this)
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
                .create();
            showModalDialog(prompt);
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
            AlertDialog launch = new AlertDialog.Builder(this)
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
                .create();
            showModalDialog(launch);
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
            showModalDialog(dialog);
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
            activeSourceId = source;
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
            // [beam] a navibar tambem mostra a entrada ativa (anel no tile).
            refreshDockActiveTiles();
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
                + "\nServidor ativo (desliga sozinho após 7 h)";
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
        // Modal ativo: dispatchSyntheticDpad escolhe a janela de destino. Sem este
        // registro o stick/HAT do gamepad continua movendo a Home atrás do diálogo.
        dismissDialogSafely(activeModalDialog);
        activeModalDialog = dialog;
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
        // parada, timeout de 7 h). Sem isso o dialogo exibia PIN morto.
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
                if (activeModalDialog == dialog) activeModalDialog = null;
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

    /**
     * [beam] Ajuste de volume DIRETO pela Dynamic Bar (bug do dono: a barra so
     * mostrava o valor). Usa a mesma ponte Realtek do painel rapido, com leitura
     * de confirmacao; falha devolve toast em vez de silencio.
     */
    private void adjustMediaVolume(final int deltaPercent) {
        ensureQuickControlWorker();
        if (quickControlWorker == null) return;
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    Object tvManager = getSystemService("tv");
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    if (audio == null) throw new IllegalStateException("AudioManager unavailable");
                    int current = getMediaVolumePercent(audio);
                    int requested = Math.max(0, Math.min(100, current + deltaPercent));
                    setRealtekVolume(tvManager, audio, requested);
                    final int readBack = getMediaVolumePercent(audio);
                    Log.i(TAG, "Bar volume adjust: current=" + current + ", requested="
                            + requested + ", readBack=" + readBack);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            updateVolumeIndicator();
                            updateDynamicBar();
                        }
                    });
                } catch (final Throwable t) {
                    Log.w(TAG, "Bar volume adjust failed", t);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("Não foi possível mudar o volume pela barra."); }
                    });
                }
            }
        });
    }

    /** [beam] Silenciar/ativar som pelo long-press do item de volume da barra. */
    private void toggleMediaMuteFromBar() {
        ensureQuickControlWorker();
        if (quickControlWorker == null) return;
        quickControlWorker.post(new Runnable() {
            @Override public void run() {
                try {
                    Object tvManager = getSystemService("tv");
                    AudioManager audio = (AudioManager)getSystemService(Context.AUDIO_SERVICE);
                    if (audio == null) throw new IllegalStateException("AudioManager unavailable");
                    int sourceType = -1;
                    if (tvManager != null) {
                        try { sourceType = getRealtekSourceType(tvManager); } catch (Throwable ignored) { }
                    }
                    boolean requested = !isRealtekMuted(tvManager, audio, sourceType);
                    setRealtekMute(tvManager, audio, requested, sourceType);
                    final boolean actual = isRealtekMuted(tvManager, audio, sourceType);
                    Log.i(TAG, "Bar mute toggle: requested=" + requested + ", actual=" + actual);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (actual != requested) toast("A TV não confirmou o estado de mudo.");
                            updateVolumeIndicator();
                            updateDynamicBar();
                        }
                    });
                } catch (final Throwable t) {
                    Log.w(TAG, "Bar mute toggle failed", t);
                    runOnUiThread(new Runnable() {
                        @Override public void run() { toast("Não foi possível silenciar pela barra."); }
                    });
                }
            }
        });
    }

    /** [beam] Entrada unica dos "ajustes rapidos" (barra, pill Ajustes e sheet). */
    private void openQuickControls() {
        showQuickControls();
    }

    /**
     * [beam] Painel ANCORADO À NAVIBAR: em vez de flutuar no meio da tela, a
     * janela encosta acima do dock (mesma largura da capsula), com dim leve para
     * a Home continuar legivel. E assim que os menus deixam de ser "soltos".
     */
    private void anchorSheetAboveNavibar(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window == null) return;
        window.setBackgroundDrawableResource(android.R.color.transparent);
        WindowManager.LayoutParams attrs = window.getAttributes();
        attrs.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        attrs.dimAmount = 0.35f;
        window.setAttributes(attrs);
        int maxWidth = Math.min(dp(880), getResources().getDisplayMetrics().widthPixels - dp(32));
        window.setLayout(maxWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        // Base do painel = topo do dock + 10dp de respiro (painel "colado" na navibar).
        int gapFromBottom = dp(70);
        View anchor = dockScroll != null ? dockScroll : (homeContent != null ? homeContent : null);
        if (anchor != null) {
            int[] location = new int[2];
            anchor.getLocationOnScreen(location);
            gapFromBottom = Math.max(dp(24),
                    getResources().getDisplayMetrics().heightPixels - location[1] + dp(10));
        }
        WindowManager.LayoutParams positioned = window.getAttributes();
        positioned.y = gapFromBottom;
        window.setAttributes(positioned);
        Log.i(TAG, "Control sheet anchored above navibar (gap=" + gapFromBottom + "px)");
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
            // Dois cliques rapidos em "Ajustes" abririam duas centrais uma sobre a outra.
            if (quickControlsDialog != null && quickControlsDialog.isShowing()) {
                dismissDialogSafely(quickControlsDialog);
            }
            quickControlsDialog = null;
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

            // [beam] Pagina 1 curta: so o que se mexe na hora. O resto (status,
            // central remota, comportamento ao ligar, energia) mora na pagina 2.
            final TextView moreButton = quickPanelButton("Mais opções", 0xFF80DEEA);
            LinearLayout.LayoutParams moreParams = new LinearLayout.LayoutParams(-1, dp(44));
            moreParams.topMargin = dp(8);
            panel.addView(moreButton, moreParams);
            moreButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    showMoreControls();
                }
            });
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
            controls.muteButton.setNextFocusDownId(moreButton.getId());
            moreButton.setNextFocusUpId(controls.muteButton.getId());
            moreButton.setNextFocusDownId(moreButton.getId());
            moreButton.setNextFocusLeftId(moreButton.getId());
            moreButton.setNextFocusRightId(moreButton.getId());
            controls.volumeSlider.setNextFocusLeftId(controls.volumeSlider.getId());
            controls.volumeSlider.setNextFocusRightId(controls.volumeSlider.getId());
            controls.brightnessSlider.setNextFocusLeftId(controls.brightnessSlider.getId());
            controls.brightnessSlider.setNextFocusRightId(controls.brightnessSlider.getId());
            controls.backlightSlider.setNextFocusLeftId(controls.backlightSlider.getId());
            controls.backlightSlider.setNextFocusRightId(controls.backlightSlider.getId());

            dialog.setContentView(panel);
            dialog.show();
            anchorSheetAboveNavibar(dialog);
            controls.volumeSlider.requestFocus();
            loadQuickControlState(controls);
        } catch (Throwable t) {
            Log.e(TAG, "Could not open quick controls", t);
            toast("Central de controle indisponível.");
        }
    }

/**
     * [beam] Pagina 2 dos ajustes rapidos: o que nao se mexe a toda hora
     * (status do sistema, central remota, comportamento ao ligar, energia).
     * Mesmo encaixe ancorado na navibar da pagina 1.
     */
    private void showMoreControls() {
        try {
            // Mesma protecao da pagina 1: nunca duas janelas da Central abertas.
            if (activeModalDialog != null && activeModalDialog.isShowing()) {
                dismissDialogSafely(activeModalDialog);
            }
            activeModalDialog = null;
            final Dialog dialog = new Dialog(this);
            dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface dismissed) {
                    if (activeModalDialog == dialog) activeModalDialog = null;
                }
            });
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCancelable(true);
            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setPadding(dp(26), dp(18), dp(26), dp(16));
            panel.setBackgroundDrawable(panelGlassBackground());
            panel.addView(text("Mais opções", 25, Color.WHITE,
                    Typeface.create("sans-serif-medium", Typeface.NORMAL)), wrap());

            final TextView statusButton = quickPanelButton("Status do sistema", 0xFFB9E39A);
            statusButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    showSystemStatusDialog();
                }
            });
            final TextView remoteButton = quickPanelButton("Central remota (celular)", 0xFF80DEEA);
            remoteButton.setId(R.id.shortcut_remote);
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
            restoreInputButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    boolean enabled = !preferences().getBoolean(PREF_RESTORE_LAST_INPUT, true);
                    preferences().edit().putBoolean(PREF_RESTORE_LAST_INPUT, enabled).apply();
                    updateRestoreInputLabel.run();
                    toast(enabled ? "A última entrada será restaurada ao ligar."
                            : "A restauração automática de entrada foi desativada.");
                }
            });
            // [cfg]Volume ao ligar: opcao do dono (padrao ligado).
            final TextView volumeOnBootButton = quickPanelButton("Volume ao ligar", 0xFF80DEEA);
            final Runnable updateVolumeBootLabel = new Runnable() {
                @Override public void run() {
                    boolean enabled = preferences().getBoolean(PREF_RESTORE_VOLUME, true);
                    volumeOnBootButton.setText(enabled
                            ? "Volume ao ligar: restaurar  ✓"
                            : "Volume ao ligar: manter como estiver");
                    volumeOnBootButton.setContentDescription(enabled
                            ? "Restaurar o ultimo volume audivel ao ligar"
                            : "Nao mexer no volume ao ligar");
                }
            };
            updateVolumeBootLabel.run();
            volumeOnBootButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    boolean enabled = !preferences().getBoolean(PREF_RESTORE_VOLUME, true);
                    preferences().edit().putBoolean(PREF_RESTORE_VOLUME, enabled).apply();
                    updateVolumeBootLabel.run();
                    toast(enabled ? "O volume será restaurado ao ligar."
                            : "O volume não será mexido ao ligar.");
                }
            });
            // [cfg] Auto-ocultar a barra: padrao desligado (barra sempre visivel).
            final TextView barAutoHideButton = quickPanelButton("Barra some sozinha", 0xFF80DEEA);
            final Runnable updateAutoHideLabel = new Runnable() {
                @Override public void run() {
                    boolean enabled = preferences().getBoolean(PREF_BAR_AUTOHIDE, false);
                    barAutoHideButton.setText(enabled
                            ? "Barra some sozinha: sim  ✓"
                            : "Barra some sozinha: não");
                    barAutoHideButton.setContentDescription(enabled
                            ? "A barra se esconde depois de 10 segundos sem uso"
                            : "A barra fica sempre visivel");
                }
            };
            updateAutoHideLabel.run();
            barAutoHideButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    boolean enabled = !preferences().getBoolean(PREF_BAR_AUTOHIDE, false);
                    preferences().edit().putBoolean(PREF_BAR_AUTOHIDE, enabled).apply();
                    updateAutoHideLabel.run();
                    if (enabled) scheduleBarAutoHide();
                    else cancelBarAutoHide();
                    toast(enabled ? "A barra vai se esconder quando não estiver em uso."
                            : "A barra fica sempre visível.");
                }
            });
            // [perf] Modo desempenho reversível. NÃO é overclock: reduz ciclos da Home
// e prioriza menos as threads de trabalho, sem tocar em clock/PLL/DVFS.
final TextView performanceButton = quickPanelButton("Modo desempenho", 0xFF80DEEA);
final Runnable updatePerformanceLabel = new Runnable() {
    @Override public void run() {
        boolean enabled = isPerformanceModeEnabled();
        performanceButton.setText(enabled
                ? "Modo desempenho: ligado  ✓"
                : "Modo desempenho: desligado");
        performanceButton.setContentDescription(enabled
                ? "Modo desempenho ligado. Não aumenta velocidade do processador."
                : "Modo desempenho desligado. Não aumenta velocidade do processador.");
    }
};
updatePerformanceLabel.run();
performanceButton.setOnClickListener(new View.OnClickListener() {
    @Override public void onClick(View view) {
        boolean enabled = !isPerformanceModeEnabled();
        setPerformanceModeEnabled(enabled);
        updatePerformanceLabel.run();
        toast(enabled
                ? "Modo desempenho ligado. Não é overclock; reduz trabalhos repetidos da Home."
                : "Modo desempenho desligado. A Home voltou ao ritmo normal.");
    }
});
final TextView powerActionsButton = hasDevicePowerPermission()
                    ? quickPanelButton("Energia da TV", 0xFFFFB977) : null;
            if (powerActionsButton != null) {
                powerActionsButton.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View view) { showPowerActions(); }
                });
            }
            final TextView backButton = quickPanelButton("Voltar", 0xFFF0D693);
            backButton.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    dialog.dismiss();
                    showQuickControls();
                }
            });

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(44));
            rowParams.topMargin = dp(6);
            panel.addView(statusButton, rowParams);
            panel.addView(remoteButton, rowParams);
            LinearLayout.LayoutParams restoreParams = new LinearLayout.LayoutParams(-1, dp(44));
            restoreParams.topMargin = dp(7);
final TextView tvSettingsButton = quickPanelButton("Configurações da TV", 0xFFF0D693);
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
            LinearLayout.LayoutParams oemPictureParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            oemPictureParams.rightMargin = dp(4);
            oemSettingsRow.addView(pictureSettingsButton, oemPictureParams);
            LinearLayout.LayoutParams oemSoundParams = new LinearLayout.LayoutParams(0, dp(44), 1f);
            oemSoundParams.leftMargin = dp(4);
            oemSettingsRow.addView(soundSettingsButton, oemSoundParams);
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
            LinearLayout.LayoutParams tvSettingsParams = new LinearLayout.LayoutParams(-1, dp(44));
            tvSettingsParams.topMargin = dp(6);
            panel.addView(tvSettingsButton, tvSettingsParams);
            panel.addView(oemSettingsRow, rowParams);
            panel.addView(restoreInputButton, restoreParams);
            panel.addView(performanceButton, restoreParams);
            if (powerActionsButton != null) panel.addView(powerActionsButton, rowParams);
            tvSettingsButton.setNextFocusDownId(pictureSettingsButton.getId());
            pictureSettingsButton.setNextFocusUpId(tvSettingsButton.getId());
            pictureSettingsButton.setNextFocusDownId(soundSettingsButton.getId());
            pictureSettingsButton.setNextFocusRightId(soundSettingsButton.getId());
            soundSettingsButton.setNextFocusUpId(pictureSettingsButton.getId());
            soundSettingsButton.setNextFocusLeftId(pictureSettingsButton.getId());
            soundSettingsButton.setNextFocusDownId(restoreInputButton.getId());
            restoreInputButton.setNextFocusDownId(performanceButton.getId());
            performanceButton.setNextFocusUpId(restoreInputButton.getId());
            performanceButton.setNextFocusDownId(powerActionsButton == null
                    ? backButton.getId() : powerActionsButton.getId());
            LinearLayout.LayoutParams backParams = new LinearLayout.LayoutParams(-1, dp(46));
            backParams.topMargin = dp(8);
            panel.addView(backButton, backParams);

            statusButton.setNextFocusDownId(remoteButton.getId());
            remoteButton.setNextFocusUpId(statusButton.getId());
            remoteButton.setNextFocusDownId(restoreInputButton.getId());
            restoreInputButton.setNextFocusUpId(remoteButton.getId());
            if (powerActionsButton != null) {
                powerActionsButton.setNextFocusUpId(performanceButton.getId());
                powerActionsButton.setNextFocusDownId(backButton.getId());
            }
            backButton.setNextFocusUpId(powerActionsButton == null
                    ? performanceButton.getId() : powerActionsButton.getId());
            backButton.setNextFocusDownId(backButton.getId());
            TextView footer = text("OK selecionar    VOLTAR fechar", 12,
                    0xFFA8B5C8, Typeface.create("sans-serif", Typeface.NORMAL));
            LinearLayout.LayoutParams footerParams = wrap();
            footerParams.topMargin = dp(8);
            panel.addView(footer, footerParams);

            dialog.setContentView(panel);
            dialog.show();
            anchorSheetAboveNavibar(dialog);
            backButton.requestFocus();
        } catch (Throwable t) {
            Log.e(TAG, "Could not open more controls", t);
            toast("Mais opções indisponíveis.");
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

    private GradientDrawable panelGlassBackground() {
        // Vidro teal plano dos menus da Home: mesma familia do card de horario
        // (gradiente diagonal + borda clara), sem blur, tilt ou custo por frame.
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
        Thread statusWorker = new Thread(new Runnable() {
            @Override public void run() {
                final String[] sample = readSystemStatusSample();
                statusSampleRunning = false;
                runOnUiThread(new Runnable() {
                    @Override public void run() { applySystemStatusSample(sample); }
                });
            }
        }, "status-sample");
        startPerfWorkerThread(statusWorker);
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
            WifiManager manager = (WifiManager)getApplicationContext().getSystemService(Context.WIFI_SERVICE);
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
        // Um diálogo por vez: o painel de controle sai de cena para o D-pad
        // sintético (stick do gamepad) navegar nas opções de energia.
        dismissDialogSafely(quickControlsDialog);
        AlertDialog actions = new AlertDialog.Builder(this)
                .setTitle("Energia da TV")
                .setItems(new CharSequence[]{"Desligar tela / standby", "Reiniciar TV"},
                        new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dialog, int which) {
                                confirmPowerAction(which == 1);
                            }
                        })
                .setNegativeButton("Fechar", null)
                .create();
        showModalDialog(actions);
    }

    private void confirmPowerAction(final boolean reboot) {
        AlertDialog confirm = new AlertDialog.Builder(this)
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
                .create();
        showModalDialog(confirm);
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
        // REV14: os botões X/Y/C do gamepad/controle não podem escapar para o
        // TvManagerService da Realtek — se escapam, a TV volta ao launcher
        // original (com.haiersoft.launcherproject2995hk). Consumimos aqui.
        int raw = event.getKeyCode();
        if (raw == KeyEvent.KEYCODE_BUTTON_X || raw == KeyEvent.KEYCODE_BUTTON_Y
                || raw == KeyEvent.KEYCODE_BUTTON_C) {
            if (isIdleScreensaverVisible() && event.getAction() == KeyEvent.ACTION_DOWN)
                dismissIdleScreensaver();
            return true;
        }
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
    /** REV12: aviso único de eixos indisponíveis, rearmado quando o nó volta a abrir. */
    private boolean padAxesWarningShown;

    private static KeyEvent mapGamepadKey(KeyEvent event) {
        int code = event.getKeyCode();
        // X/Y/C são consumidos em dispatchKeyEvent (não devem escapar p/ o firmware).
        int mapped = code == KeyEvent.KEYCODE_BUTTON_A ? KeyEvent.KEYCODE_DPAD_CENTER
                   : code == KeyEvent.KEYCODE_BUTTON_B ? KeyEvent.KEYCODE_BACK
                   : code == KeyEvent.KEYCODE_BUTTON_SELECT ? KeyEvent.KEYCODE_BACK
                   : code == KeyEvent.KEYCODE_BUTTON_START ? KeyEvent.KEYCODE_MENU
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
    private static final long PAD_AXIS_FIRST_DELAY_MS = 1300L;
    private static final long PAD_AXIS_REPEAT_MS = 1000L;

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
        // [beam] Dynamic Bar: com a linha "Ajustar volume" focada, ◀ ▶ mudam o
        // volume da TV em vez de sair da linha (mesmo contrato das teclas reais).
        if (auroraDynamicBar != null && auroraDynamicBar.handleSyntheticAdjust(direction)) return;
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
        android.view.Window targetWindow = pickDpadWindow();
        View focused = targetWindow.getCurrentFocus();
        boolean mainWindow = targetWindow == getWindow();
        if (focused == null) {
            // Focus lost (touch mode, window switch): re-seed on the default tile
            // and still apply this movement, instead of parking it on the decor
            // (a full-screen dead end just like the root container was). Dentro
            // de um diálogo, re-semeia no primeiro alvo focável do próprio
            // diálogo, senão o controle fica mudo na janela aberta.
            View seed = mainWindow ? findViewById(R.id.tile_smarttube) : dialogContent(targetWindow);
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
        } else if (swallowsWindowFocus(focused)) {
            // Proven dead end: a focusable view spanning the whole window has no
            // directional candidate, so every key is dropped and the TV goes
            // inert. Re-seed on the default tile (Home) or on the dialog's first
            // focusable child and apply the movement once.
            View seed = mainWindow ? findViewById(R.id.tile_smarttube) : dialogContent(targetWindow);
            if (seed != null && seed != focused) {
                seed.requestFocus();
                View retry = seed.focusSearch(direction);
                if (retry != null && retry != seed) retry.requestFocus(direction);
            }
        }
    }

    /**
     * Janela que deve receber o D-pad sintético. Antes existia uma cadeia fixa
     * de prioridade: com dois diálogos abertos (ou nenhum foco semeado) o
     * movimento ia para a janela errada e o controle parecia morto. Agora a
     * janela que tem foco vence; sem foco em nenhuma, vale a última registrada.
     */
    private android.view.Window pickDpadWindow() {
        final Dialog[] dialogs = {activeModalDialog, systemStatusDialog,
                quickControlsDialog, joystickControlDialog};
        android.view.Window firstShowing = null;
        for (int i = 0; i < dialogs.length; i++) {
            Dialog dialog = dialogs[i];
            if (dialog == null || !dialog.isShowing()) continue;
            android.view.Window window = dialog.getWindow();
            if (window == null) continue;
            if (window.getCurrentFocus() != null) return window;
            if (firstShowing == null) firstShowing = window;
        }
        return firstShowing != null ? firstShowing : getWindow();
    }

    /** Primeiro alvo focável visível dentro da janela de um diálogo. */
    private View dialogContent(android.view.Window window) {
        if (window == null) return null;
        View content = window.getDecorView().findViewById(android.R.id.content);
        return firstFocusable(content);
    }

    private View firstFocusable(View root) {
        if (root == null || root.getVisibility() != View.VISIBLE) return null;
        if (root.isFocusable() && root.isEnabled()) return root;
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = firstFocusable(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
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
        // [cfg] Qualquer tecla traz a barra de volta e rearma o temporizador.
        cancelBarAutoHide();
        scheduleBarAutoHide();
        // [beam] VOLTAR fecha a folha de submenu da Dynamic Bar antes de qualquer
        // outra acao (a folha e integrada a Home, nao e dialogo).
        if (keyCode == KeyEvent.KEYCODE_BACK
                && auroraDynamicBar != null && auroraDynamicBar.isSubmenuOpen()) {
            auroraDynamicBar.closeSubmenu();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            // Dynamic Bar: mirror the real volume change without intercepting the key.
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
            showModalDialog(builder.create());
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
