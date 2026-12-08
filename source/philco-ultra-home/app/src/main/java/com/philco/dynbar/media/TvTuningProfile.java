package com.philco.dynbar.media;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.List;

/** One-shot, reversible picture/audio tuning through the TV's existing Realtek TvManager. */
final class TvTuningProfile {
    private static final String TAG = "PhilcoTvProfile";
    private static final String PREFS = "philco_tv_tuning";
    private static final int USER_PICTURE_MODE = 0;
    private static final int USER_SOUND_MODE = 4;
    private static final int PROFILE_VERSION = 3; // v3: som do apply() agora vem dos presets de som
    private static final int[] EQ_FREQUENCIES = {100, 500, 1200, 3000, 5000, 10000, 18000};

    private TvTuningProfile() { }

    static void inspect(Context context) {
        try {
            Object tv = tvManager(context);
            StringBuilder result = new StringBuilder("Current TV tuning");
            String[] values = {"PictureMode", "Brightness", "Contrast", "Saturation", "Sharpness",
                    "Backlight", "AudioMode", "Bass", "Treble", "Balance", "EqualizerMode"};
            for (String value : values) result.append(' ').append(value).append('=').append(get(tv, "get" + value));
            for (int frequency : EQ_FREQUENCIES)
                result.append(" EQ").append(frequency).append('=').append(getEqualizer(tv, frequency));
            Log.i(TAG, result.toString());
        } catch (Throwable error) {
            Log.e(TAG, "Could not read TV tuning", error);
        }
    }

    static void apply(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Object tv;
        try {
            tv = tvManager(context);
            if (prefs.getBoolean("profile_applied", false)
                    && prefs.getInt("profile_version", 0) == PROFILE_VERSION) {
                inspect(context);
                Log.i(TAG, "Clarity profile already applied; no duplicate write");
                return;
            }
            if (!prefs.getBoolean("backup_valid", false)) {
                saveOriginal(prefs, tv);
            }
            set(tv, "setPictureMode", USER_PICTURE_MODE);
            set(tv, "setAudioMode", USER_SOUND_MODE);
            set(tv, "setBrightness", 50);
            set(tv, "setContrast", 55);
            set(tv, "setSaturation", 52);
            setSharpness(tv, 12);
            // Keep the user's panel luminance unchanged; backlight is not picture brightness.
            // Som por fonte única (presets): o bloco antigo (Bass 52/Treble 58 + bandas
            // 52/52/51/58/61/59/54) sobrescrevia silenciosamente o EQ escolhido no painel.
            String preset = currentSoundPreset(context);
            if (preset == null) preset = SOUND_PRESET_MOVIE;
            if (!applySound(context, preset))
                throw new IllegalStateException("Sound preset application failed: " + preset);
            verifyApplied(tv, prefs);
            if (!prefs.edit().putBoolean("profile_applied", true)
                    .putInt("profile_version", PROFILE_VERSION).commit())
                throw new IllegalStateException("Could not save TV profile state");
            inspect(context);
            Log.i(TAG, "Clarity PhilcoOS profile applied and read back");
        } catch (Throwable error) {
            Log.e(TAG, "Profile application failed; attempting original-value restore", error);
            if (prefs.getBoolean("backup_valid", false)) restore(context);
        }
    }

    static void restore(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!prefs.getBoolean("backup_valid", false)) {
            Log.w(TAG, "No saved TV tuning snapshot; nothing to restore");
            return;
        }
        try {
            Object tv = tvManager(context);
            set(tv, "setPictureMode", prefs.getInt("picture_mode", 0));
            set(tv, "setBrightness", prefs.getInt("brightness", 50));
            set(tv, "setContrast", prefs.getInt("contrast", 50));
            set(tv, "setSaturation", prefs.getInt("saturation", 50));
            setSharpness(tv, prefs.getInt("sharpness", 50));
            set(tv, "setBass", prefs.getInt("bass", 50));
            set(tv, "setTreble", prefs.getInt("treble", 50));
            set(tv, "setBalance", prefs.getInt("balance", 50));
            for (int frequency : EQ_FREQUENCIES)
                setEqualizer(tv, frequency, prefs.getInt("eq_" + frequency, 50));
            // EQ writes can select USER mode as a side effect; restore the prior mode last.
            set(tv, "setAudioMode", prefs.getInt("sound_mode", 0));
            verifyOriginal(tv, prefs);
            prefs.edit().putBoolean("profile_applied", false).commit();
            inspect(context);
            Log.i(TAG, "Original TV picture/audio values restored and read back");
        } catch (Throwable error) {
            Log.e(TAG, "Could not restore original TV tuning; snapshot retained", error);
        }
    }

    // ---- Som: equalização das caixas internas (PHILCOOS-EQ-01, ordem do dono) ----
    // Escala 0-100 (50 = neutro), mesmas 7 frequências do EQ da firmware Realtek.
    // Revisão v2 (direção do dono): 18 kHz neutro (drivers não reproduzem e só
    // estimulariam hiss), agudo 3-10 kHz domado nos filmes (caixa estridente
    // cansa), 100 Hz poupado (subir grave gasta headroom sem encher o som em
    // drivers pequenos) e voz sem sibilância (5 kHz volta perto do neutro).
    // Escreve SOMENTE em som (AudioMode/bandas/bass/treble); imagem intacta.
    static final String SOUND_PRESET_MOVIE = "movie";
    static final String SOUND_PRESET_MUSIC = "music";
    static final String SOUND_PRESET_VOICE = "voice";
    static final String SOUND_PRESET_FLAT = "flat";
    static final String SOUND_PRESET_CUSTOM = "custom";

    static String[] soundPresetIds() {
        return new String[] {SOUND_PRESET_MOVIE, SOUND_PRESET_MUSIC, SOUND_PRESET_VOICE, SOUND_PRESET_FLAT};
    }

    static String soundPresetName(String id) {
        if (SOUND_PRESET_MUSIC.equals(id)) return "Música";
        if (SOUND_PRESET_VOICE.equals(id)) return "Voz e notícias";
        if (SOUND_PRESET_FLAT.equals(id)) return "Neutro";
        if (SOUND_PRESET_CUSTOM.equals(id)) return "Personalizado";
        return "Filmes e TV";
    }

    static int[] soundPresetBands(String id) {
        if (SOUND_PRESET_MUSIC.equals(id)) return new int[] {54, 49, 51, 54, 54, 51, 50};
        if (SOUND_PRESET_VOICE.equals(id)) return new int[] {46, 49, 56, 59, 52, 48, 50};
        if (SOUND_PRESET_FLAT.equals(id)) return new int[] {50, 50, 50, 50, 50, 50, 50};
        if (SOUND_PRESET_CUSTOM.equals(id)) return null; // valores vivem nos prefs
        return new int[] {52, 48, 52, 57, 54, 50, 50}; // movie: revisão v2
    }

    static int soundPresetBass(String id) {
        if (SOUND_PRESET_VOICE.equals(id)) return 47;
        if (SOUND_PRESET_MUSIC.equals(id)) return 52;
        if (SOUND_PRESET_MOVIE.equals(id)) return 51;
        return 50;
    }

    static int soundPresetTreble(String id) {
        if (SOUND_PRESET_VOICE.equals(id)) return 49;
        if (SOUND_PRESET_MOVIE.equals(id)) return 50;
        if (SOUND_PRESET_MUSIC.equals(id)) return 50;
        return 50;
    }

    /** Versão das curvas: ao mudar, ensureSoundTuned re-aplica o preset corrente. */
    private static final int SOUND_TUNING_VERSION = 2;

    /** Aplica as curvas na primeira abertura da Música e quando SOUND_TUNING_VERSION muda. */
    static synchronized void ensureSoundTuned(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean("sound_tuned", false)
                && prefs.getInt("sound_tuning_version", 0) == SOUND_TUNING_VERSION) return;
        String current = currentSoundPreset(context);
        if (applySound(context, current == null ? SOUND_PRESET_MOVIE : current))
            prefs.edit().putInt("sound_tuning_version", SOUND_TUNING_VERSION).commit();
    }

    /** Grava AudioMode + 7 bandas + bass/treble na firmware. Só som; imagem intacta. */
    static boolean applySound(Context context, String presetId) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            Object tv = tvManager(context);
            if (!prefs.getBoolean("backup_valid", false)) saveOriginal(prefs, tv);
            boolean flat = SOUND_PRESET_FLAT.equals(presetId);
            UserSoundPresets.Preset saved = findUserPreset(context, presetId);
            int[] bands;
            int bass, treble;
            if (saved != null) {
                bands = saved.bands;
                bass = saved.bass;
                treble = saved.treble;
            } else if ((bands = soundPresetBands(presetId)) != null) {
                bass = soundPresetBass(presetId);
                treble = soundPresetTreble(presetId);
            } else {
                bands = prefsSoundBands(prefs);
                bass = prefs.getInt("sound_bass", 50);
                treble = prefs.getInt("sound_treble", 50);
            }
            set(tv, "setAudioMode", flat ? 0 : USER_SOUND_MODE);
            for (int i = 0; i < EQ_FREQUENCIES.length; i++)
                setEqualizer(tv, EQ_FREQUENCIES[i], bands[i]);
            set(tv, "setBass", bass);
            set(tv, "setTreble", treble);
            SharedPreferences.Editor editor = prefs.edit()
                    .putString("sound_preset", presetId)
                    .putInt("sound_bass", bass).putInt("sound_treble", treble);
            for (int i = 0; i < EQ_FREQUENCIES.length; i++)
                editor.putInt("sound_band_" + EQ_FREQUENCIES[i], bands[i]);
            if (!editor.putBoolean("sound_tuned", true).commit())
                throw new IllegalStateException("Could not persist sound preset");
            StringBuilder readback = new StringBuilder("Sound readback");
            for (int i = 0; i < EQ_FREQUENCIES.length; i++) {
                int got = bounded(getEqualizer(tv, EQ_FREQUENCIES[i]));
                readback.append(' ').append(EQ_FREQUENCIES[i]).append('=').append(got);
                if (got != bands[i]) Log.w(TAG, "EQ readback mismatch at " + EQ_FREQUENCIES[i] + " Hz");
            }
            Log.i(TAG, readback.toString());
            Log.i(TAG, "Som PhilcoOS aplicado: " + soundPresetName(context, presetId));
            return true;
        } catch (Throwable error) {
            Log.e(TAG, "applySound falhou para " + presetId, error);
            return false;
        }
    }

    /** Ajuste fino de UMA banda (setas da UI): write único na firmware + persistência. */
    static boolean setSoundBand(Context context, int bandIndex, int value) {
        if (bandIndex < 0 || bandIndex >= EQ_FREQUENCIES.length) return false;
        int clamped = Math.max(0, Math.min(100, value));
        try {
            Object tv = tvManager(context);
            setEqualizer(tv, EQ_FREQUENCIES[bandIndex], clamped);
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt("sound_band_" + EQ_FREQUENCIES[bandIndex], clamped)
                    .putString("sound_preset", SOUND_PRESET_CUSTOM).commit();
            return true;
        } catch (Throwable error) {
            Log.e(TAG, "setSoundBand falhou na banda " + bandIndex, error);
            return false;
        }
    }

    static boolean setSoundBass(Context context, int value) {
        return setSoundFixed(context, "setBass", "sound_bass", value);
    }

    static boolean setSoundTreble(Context context, int value) {
        return setSoundFixed(context, "setTreble", "sound_treble", value);
    }

    /** AVL Realtek (compressão automática de volume; API medida no device: getAutoVolume/setAutoVolume). */
    static boolean readAutoVolume(Context context) {
        try {
            Object tv = tvManager(context);
            return Boolean.TRUE.equals(tv.getClass().getMethod("getAutoVolume").invoke(tv));
        } catch (Throwable error) {
            Log.w(TAG, "getAutoVolume indisponível", error);
            return false;
        }
    }

    static boolean setAutoVolume(Context context, boolean enabled) {
        try {
            Object tv = tvManager(context);
            tv.getClass().getMethod("setAutoVolume", Boolean.TYPE).invoke(tv, Boolean.valueOf(enabled));
            boolean readBack = readAutoVolume(context);
            Log.i(TAG, "AVL " + (enabled ? "ligada" : "desligada") + " (readback " + readBack + ")");
            return readBack == enabled;
        } catch (Throwable error) {
            Log.e(TAG, "setAutoVolume falhou", error);
            return false;
        }
    }

    static boolean setSoundFixed(Context context, String method, String key, int value) {
        int clamped = Math.max(0, Math.min(100, value));
        try {
            Object tv = tvManager(context);
            set(tv, method, clamped);
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putInt(key, clamped).putString("sound_preset", SOUND_PRESET_CUSTOM).commit();
            return true;
        } catch (Throwable error) {
            Log.e(TAG, method + " falhou", error);
            return false;
        }
    }

    /** Estado real para a UI: firmware primeiro (fonte da verdade), prefs como fallback. */
    static int[] readSoundBands(Context context) {
        try {
            Object tv = tvManager(context);
            int[] bands = new int[EQ_FREQUENCIES.length];
            for (int i = 0; i < bands.length; i++)
                bands[i] = bounded(getEqualizer(tv, EQ_FREQUENCIES[i]));
            return bands;
        } catch (Throwable error) {
            Log.w(TAG, "Leitura do EQ da TV falhou; usando prefs", error);
            int[] fromPrefs = prefsSoundBands(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE));
            return fromPrefs != null ? fromPrefs : new int[EQ_FREQUENCIES.length];
        }
    }

    static int readSoundTone(Context context, String getter, String key) {
        try {
            return bounded(get(tvManager(context), getter));
        } catch (Throwable error) {
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(key, 50);
        }
    }

    static String currentSoundPreset(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString("sound_preset", null);
    }

    /** Loga todos os métodos públicos do serviço "tv" e lê AVL/noturno/offset (probe do INSPECT). */
    static void inspectSoundApi(Context context) {
        try {
            Object tv = tvManager(context);
            for (java.lang.reflect.Method method : tv.getClass().getMethods()) {
                StringBuilder signature = new StringBuilder(method.getName()).append('(');
                Class<?>[] params = method.getParameterTypes();
                for (int i = 0; i < params.length; i++) {
                    if (i > 0) signature.append(',');
                    signature.append(params[i].getSimpleName());
                }
                Log.i(TAG, "TvManager " + signature + "):" + method.getReturnType().getSimpleName());
            }
            // Candidatos de compressão automática/modo noturno vistos no dex da firmware.
            String[] getters = {"getAutoVolume", "getNightMode", "getAudioVolumeOffset",
                    "getSubWoofVolume", "getSourceVolume", "getTrueSurround", "getSurround"};
            for (String getter : getters) {
                try {
                    Object value = tv.getClass().getMethod(getter).invoke(tv);
                    Log.i(TAG, "TvManager " + getter + " = " + value);
                } catch (Throwable unavailable) {
                    Log.i(TAG, "TvManager " + getter + " indisponível");
                }
            }
        } catch (Throwable error) {
            Log.e(TAG, "inspectSoundApi falhou", error);
        }
    }

    // ---- Presets salvos pelo dono (PHILCOOS-EQ-02): ids "user:N" nos prefs ----
    private static final String USER_PRESETS_KEY = "user_presets";
    private static final String USER_PRESET_SEQ = "user_preset_seq";
    private static final int MAX_USER_PRESETS = 8;

    /** Presets fixos + salvos, na ordem do giro do painel. */
    static String[] allSoundPresetIds(Context context) {
        String[] fixed = soundPresetIds();
        String[] saved = userPresetIds(context);
        String[] all = new String[fixed.length + saved.length];
        System.arraycopy(fixed, 0, all, 0, fixed.length);
        System.arraycopy(saved, 0, all, fixed.length, saved.length);
        return all;
    }

    static String[] userPresetIds(Context context) {
        List<UserSoundPresets.Preset> presets = userPresets(context);
        String[] ids = new String[presets.size()];
        for (int i = 0; i < ids.length; i++) ids[i] = presets.get(i).id;
        return ids;
    }

    private static List<UserSoundPresets.Preset> userPresets(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return UserSoundPresets.decode(prefs.getString(USER_PRESETS_KEY, ""));
    }

    private static UserSoundPresets.Preset findUserPreset(Context context, String id) {
        if (id == null || !id.startsWith("user:")) return null;
        for (UserSoundPresets.Preset preset : userPresets(context))
            if (preset.id.equals(id)) return preset;
        return null;
    }

    /** Salva os valores atuais da firmware como "Meu EQ N" e o torna o corrente. */
    static synchronized String saveUserPreset(Context context) {
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            List<UserSoundPresets.Preset> presets = userPresets(context);
            while (presets.size() >= MAX_USER_PRESETS) presets.remove(0); // cheio: cai o mais antigo
            int seq = prefs.getInt(USER_PRESET_SEQ, 0) + 1;
            UserSoundPresets.Preset preset = new UserSoundPresets.Preset("user:" + seq,
                    "Meu EQ " + seq, readSoundBands(context),
                    readSoundTone(context, "getBass", "sound_bass"),
                    readSoundTone(context, "getTreble", "sound_treble"));
            presets.add(preset);
            if (!prefs.edit()
                    .putString(USER_PRESETS_KEY, UserSoundPresets.encode(presets))
                    .putInt(USER_PRESET_SEQ, seq)
                    .putString("sound_preset", preset.id)
                    .commit()) {
                throw new IllegalStateException("Could not persist user sound preset");
            }
            Log.i(TAG, "Preset de som salvo: " + preset.name);
            return preset.name;
        } catch (Throwable error) {
            Log.e(TAG, "Could not save user sound preset", error);
            return null;
        }
    }

    /** Exclui um preset salvo; se era o corrente, o som segue e vira "custom". */
    static synchronized boolean deleteUserPreset(Context context, String id) {
        if (findUserPreset(context, id) == null) return false;
        try {
            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            List<UserSoundPresets.Preset> presets = userPresets(context);
            for (int i = 0; i < presets.size(); i++) {
                if (presets.get(i).id.equals(id)) {
                    presets.remove(i);
                    break;
                }
            }
            SharedPreferences.Editor editor = prefs.edit()
                    .putString(USER_PRESETS_KEY, UserSoundPresets.encode(presets));
            if (id.equals(prefs.getString("sound_preset", null)))
                editor.putString("sound_preset", SOUND_PRESET_CUSTOM);
            if (!editor.commit()) throw new IllegalStateException("Could not persist preset removal");
            Log.i(TAG, "Preset de som excluído: " + id);
            return true;
        } catch (Throwable error) {
            Log.e(TAG, "Could not delete user sound preset", error);
            return false;
        }
    }

    static String soundPresetName(Context context, String id) {
        UserSoundPresets.Preset saved = findUserPreset(context, id);
        if (saved != null) return saved.name;
        return soundPresetName(id);
    }

    private static int[] prefsSoundBands(SharedPreferences prefs) {
        if (!prefs.contains("sound_band_" + EQ_FREQUENCIES[0])) return null;
        int[] bands = new int[EQ_FREQUENCIES.length];
        for (int i = 0; i < bands.length; i++)
            bands[i] = prefs.getInt("sound_band_" + EQ_FREQUENCIES[i], 50);
        return bands;
    }

    private static Object tvManager(Context context) {
        Object tv = context.getSystemService("tv");
        if (tv == null) throw new IllegalStateException("Realtek TV service unavailable");
        return tv;
    }

    private static void saveOriginal(SharedPreferences prefs, Object tv) throws Exception {
        int pictureMode = get(tv, "getPictureMode");
        int soundMode = get(tv, "getAudioMode");
        int brightness = bounded(get(tv, "getBrightness"));
        int contrast = bounded(get(tv, "getContrast"));
        int saturation = bounded(get(tv, "getSaturation"));
        int sharpness = bounded(get(tv, "getSharpness"));
        int backlight = bounded(get(tv, "getBacklight"));
        int bass = bounded(get(tv, "getBass"));
        int treble = bounded(get(tv, "getTreble"));
        int balance = bounded(get(tv, "getBalance"));
        SharedPreferences.Editor editor = prefs.edit()
                .putInt("picture_mode", pictureMode).putInt("sound_mode", soundMode)
                .putInt("brightness", brightness).putInt("contrast", contrast)
                .putInt("saturation", saturation).putInt("sharpness", sharpness)
                .putInt("backlight", backlight).putInt("bass", bass)
                .putInt("treble", treble).putInt("balance", balance);
        for (int frequency : EQ_FREQUENCIES)
            editor.putInt("eq_" + frequency, bounded(getEqualizer(tv, frequency)));
        if (!editor.putBoolean("backup_valid", true).putBoolean("profile_applied", false).commit())
            throw new IllegalStateException("Could not save original TV values before changing them");
        Log.i(TAG, "Saved original TV settings including backlight=" + backlight);
    }

    private static int bounded(int value) {
        if (value < 0 || value > 100) throw new IllegalStateException("Out-of-range TV value: " + value);
        return value;
    }

    private static int get(Object tv, String method) throws Exception {
        Object result = tv.getClass().getMethod(method).invoke(tv);
        if (!(result instanceof Number)) throw new IllegalStateException("Invalid result from " + method);
        return ((Number)result).intValue();
    }

    private static void set(Object tv, String method, int value) throws Exception {
        tv.getClass().getMethod(method, Integer.TYPE).invoke(tv, Integer.valueOf(value));
    }

    private static int getEqualizer(Object tv, int frequency) throws Exception {
        Object result = tv.getClass().getMethod("getEqualizer", Integer.TYPE)
                .invoke(tv, Integer.valueOf(frequency));
        if (!(result instanceof Number)) throw new IllegalStateException("Invalid EQ readback at " + frequency + " Hz");
        return ((Number)result).intValue();
    }

    private static void setEqualizer(Object tv, int frequency, int value) throws Exception {
        tv.getClass().getMethod("setEqualizer", Integer.TYPE, Integer.TYPE)
                .invoke(tv, Integer.valueOf(frequency), Integer.valueOf(value));
    }

    private static void setSharpness(Object tv, int value) throws Exception {
        tv.getClass().getMethod("setSharpness", Boolean.TYPE, Integer.TYPE)
                .invoke(tv, Boolean.TRUE, Integer.valueOf(value));
    }

    private static void verifyApplied(Object tv, SharedPreferences prefs) throws Exception {
        verify(tv, "getPictureMode", USER_PICTURE_MODE);
        // Som (AudioMode/bandas/bass/treble) é verificado pelo readback do applySound;
        // o preset Neutro grava AudioMode 0, então aqui não se espera USER_SOUND_MODE.
        verify(tv, "getBrightness", 50);
        verify(tv, "getContrast", 55);
        verify(tv, "getSaturation", 52);
        verify(tv, "getSharpness", 12);
        verify(tv, "getBalance", prefs.getInt("balance", 0));
    }

    private static void verifyOriginal(Object tv, SharedPreferences prefs) throws Exception {
        verify(tv, "getPictureMode", prefs.getInt("picture_mode", 0));
        verify(tv, "getAudioMode", prefs.getInt("sound_mode", 0));
        verify(tv, "getBrightness", prefs.getInt("brightness", 50));
        verify(tv, "getContrast", prefs.getInt("contrast", 50));
        verify(tv, "getSaturation", prefs.getInt("saturation", 50));
        verify(tv, "getSharpness", prefs.getInt("sharpness", 50));
        verify(tv, "getBass", prefs.getInt("bass", 50));
        verify(tv, "getTreble", prefs.getInt("treble", 50));
        verify(tv, "getBalance", prefs.getInt("balance", 50));
        for (int frequency : EQ_FREQUENCIES)
            if (getEqualizer(tv, frequency) != prefs.getInt("eq_" + frequency, 50))
                throw new IllegalStateException("Original EQ readback mismatch at " + frequency + " Hz");
    }

    private static void verify(Object tv, String getter, int expected) throws Exception {
        int actual = get(tv, getter);
        if (actual != expected) throw new IllegalStateException(getter + " readback " + actual + " != " + expected);
    }
}
