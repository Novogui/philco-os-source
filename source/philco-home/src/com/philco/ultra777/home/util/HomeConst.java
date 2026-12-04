package com.philco.ultra777.home.util;

/**
 * [fiscal] Constantes da Home extraidas da MainActivity (Lote 1). Preferencias
 * (`PREF_WEATHER*`, gaming, mudo), intervalos de clima/idle e acoes de broadcast.
 * Referenciadas via `import static ...HomeConst.*`, sem mudar call-sites.
 */
public final class HomeConst {

    private HomeConst() { }

    public static final String PREF_WEATHER = "weather_text";
    public static final String PREF_TIME = "weather_time";
    public static final String PREF_LAT = "weather_lat";
    public static final String PREF_LON = "weather_lon";
    public static final String PREF_COORD_CITY = "weather_coord_city";
    public static final String PREF_SCENE = "wallpaper_scene";
    public static final String PREF_WALLPAPER_PHOTO_URI = "wallpaper_photo_uri";
    public static final String PREF_SAVER_SCENE = "idle_saver_scene";
    public static final String PREF_SAVER_BACKLIGHT_ORIGINAL = "idle_saver_original_backlight";
    public static final String PREF_GAMING_MODE_ACTIVE = "gaming_mode_active";
    public static final String PREF_GAMING_SAVED_TRACK_URI = "gaming_saved_track_uri";
    public static final String PREF_GAMING_SAVED_POSITION_MS = "gaming_saved_position_ms";
    public static final String PREF_GAMING_SAVED_WAS_PLAYING = "gaming_saved_was_playing";
    public static final String PREF_GAMING_HOST_IP = "gaming_host_ip";
    public static final String PREF_TEMP = "weather_temperature";
    public static final String PREF_TEMP_MAX = "weather_temperature_max";
    public static final String PREF_TEMP_MIN = "weather_temperature_min";
    public static final String PREF_DAILY_FETCHED = "weather_daily_fetched";
    public static final String PREF_DESC = "weather_description";
    public static final String PREF_CODE = "weather_code";
    public static final String PREF_WEATHER_ATTEMPT = "weather_attempt_time";
    public static final String PREF_IS_DAY = "weather_is_day";
    public static final String PREF_MEDIA_MUTE_ACTIVE = "media_mute_active";
    public static final String PREF_MEDIA_MUTE_VOLUME = "media_mute_previous_volume";
    public static final String PREF_LAST_AUDIBLE_VOLUME = "music_last_audible_volume";
    public static final String PREF_LAST_INPUT = "last_confirmed_input_source";
    public static final String PREF_RESTORE_LAST_INPUT = "restore_last_input_on_boot";
    public static final String DEFAULT_CITY = "Joinville, SC";
    public static final long WEATHER_TTL_MS = 30L * 60L * 1000L;
    public static final long WEATHER_CONNECTIVITY_RETRY_MS = 2L * 60L * 1000L;
    public static final long WEATHER_CONNECTIVITY_DEBOUNCE_MS = 1200L;
    public static final long WEATHER_TIMER_INTERVAL_MS = 30L * 60L * 1000L;
    public static final long IDLE_SAVER_AFTER_MS = 5L * 60L * 1000L;
    public static final long IDLE_DIM_AFTER_MS = 15L * 60L * 1000L;
    public static final long IDLE_BACKLIGHT_MIN_AFTER_MS = 30L * 60L * 1000L;
    public static final long IDLE_STANDBY_AFTER_MS = 60L * 60L * 1000L;
    public static final long IDLE_SAVER_ROTATE_MS = 7L * 60L * 1000L;
    public static final long IDLE_STANDBY_COUNTDOWN_MS = 30L * 1000L;
    public static final String SOURCE_CHANGE_ACTION = "com.realtek.TVSignalAlarm.SourceChange";
    public static final String VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION";
}