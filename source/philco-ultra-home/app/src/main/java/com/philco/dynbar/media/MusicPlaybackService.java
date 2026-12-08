package com.philco.dynbar.media;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.Visualizer;
import android.os.Binder;
import android.os.IBinder;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class MusicPlaybackService extends Service implements AudioManager.OnAudioFocusChangeListener {
    private static final String TAG = "PhilcoMusic";
    public final class LocalBinder extends Binder { public MusicPlaybackService getService() { return MusicPlaybackService.this; } }
    private final IBinder binder = new LocalBinder();
    private final PlayerStateRepository repo = PlayerStateRepository.get();
    /** [audio-reboot] Garante uma unica tentativa de retomada por ciclo de vida do servico. */
    private final java.util.concurrent.atomic.AtomicBoolean restoreAttempted =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    /**
     * [fiscal PLAYER_RACE_FIX] Monitor unico. Toda leitura/escrita de
     * {@code player/prepared/status/track/queue} passa por ele — fecha a race
     * multi-thread apontada pelo reviewer (threads: binder, foco de audio,
     * callbacks de Media/Visualizer, e o restore em background). publish/prefs
     * (I/O) e abandonAudioFocus (binder) rodam FORA do lock. Monitores Java sao
     * reentrantes, entao chamadas aninhadas entre metodos guardados nao travam.
     * VERIFICAR NA TV: ausencia de ANR sob giro rapido de faixa (device-gated).
     */
    private final Object lock = new Object();

    private AudioManager audio;
    private MediaPlayer player;
    private Track track;
    private PlaybackState.Status status = PlaybackState.Status.IDLE;
    private boolean prepared, resumeOnGain, previousRestartPending;
    private int trackGen;
    private final ArrayList<Track> queue = new ArrayList<Track>();
    private final PlaybackQueue playbackQueue = new PlaybackQueue(new Random());

    @Override public void onCreate() {
        super.onCreate();
        com.philco.dynbar.ui.DiagnosticsPanel.installCrashCounter(this);
        audio = (AudioManager)getSystemService(AUDIO_SERVICE);
        restorePlaybackModes();
        restorePersistedPlayback();
    }
    @Override public IBinder onBind(Intent intent) { return binder; }
    @Override public int onStartCommand(Intent intent, int flags, int startId) { return START_NOT_STICKY; }

    /**
     * Restaura shuffle/repeat persistidos antes de qualquer publicacao: sem isso o
     * primeiro snapshot grava repeat = 0 por cima da preferencia (bug 1->0 no restart).
     */
    private void restorePlaybackModes() {
        try {
            SharedPreferences prefs = getSharedPreferences(PlayerPrefs.NAME, Context.MODE_PRIVATE);
            playbackQueue.setModes(prefs.getBoolean(PlayerPrefs.KEY_SHUFFLE, false),
                    prefs.getInt(PlayerPrefs.KEY_REPEAT, PlayerPrefs.REPEAT_OFF));
        } catch (Throwable t) { Log.w(TAG, "restorePlaybackModes falhou", t); }
    }

    /**
     * [audio-reboot] O status e a faixa tocada vivem em memoria (PlayerStateRepository), entao
     * um reboot da TV os perdia e o som nao era retomado automaticamente. Gravamos o snapshot no
     * prefs do player e reconstruimos aqui para restaurar o audio apos o reboot.
     */
    private void persistPlaybackSnapshot() {
        try {
            SharedPreferences prefs = getSharedPreferences(PlayerPrefs.NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor edit = prefs.edit()
                    .putInt("playback_status", status == null ? PlaybackState.Status.IDLE.ordinal() : status.ordinal())
                    .putInt(PlayerPrefs.KEY_REPEAT, playbackQueue.repeatMode());
            // So sobrescreve last_uri quando ha faixa real; preserva o ultimo valor ao
            // publicar IDLE/erro (evita apagar o que a tela Musica usa em restoreLastSelection).
            if (track != null && track.uri != null) edit.putString("last_uri", track.uri.toString());
            edit.apply();
        } catch (Throwable t) { Log.w(TAG, "persistPlaybackSnapshot falhou", t); }
    }

    /** Repo + prefs FORA do lock (I/O nao pode rodar sob monitor). */
    private void publishAfter() { repo.publish(snapshotState()); persistPlaybackSnapshot(); }
    private void releaseFocusAndPublish() { publishAfter(); if (audio != null) audio.abandonAudioFocus(this); }

    /** [audio-reboot] Retoma a ultima trilha persistida, caso o boot tenha ocorrido com playback ativo.
     *  Roda em thread de fundo: a query do MediaStore nao pode bloquear a main thread (risco de ANR
     *  em bibliotecas grandes). Uma unica tentativa por ciclo de vida do servico. */
    private void restorePersistedPlayback() {
        if (!restoreAttempted.compareAndSet(false, true)) return;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    SharedPreferences prefs = getSharedPreferences(PlayerPrefs.NAME, Context.MODE_PRIVATE);
                    int statusOrdinal = prefs.getInt("playback_status", PlaybackState.Status.IDLE.ordinal());
                    String lastUri = prefs.getString("last_uri", null);
                    if (statusOrdinal != PlaybackState.Status.PLAYING.ordinal() || lastUri == null) return;
                    List<Track> tracks = MusicLibraryRepository.load(MusicPlaybackService.this);
                    Track target = null;
                    for (Track t : tracks) {
                        if (t.uri != null && lastUri.equals(t.uri.toString())) { target = t; break; }
                    }
                    if (target != null) play(target);
                } catch (Throwable t) { Log.w(TAG, "restorePersistedPlayback falhou", t); }
            }
        }, "PhilcoPlaybackRestore").start();
    }

    public void play(Track item) {
        if (item == null) {
            synchronized (lock) { failLocked(); }
            releaseFocusAndPublish(); // [review] focus retido em erro: abandonar (regressao vs fail() antigo)
            return;
        }
        final MediaPlayer target;
        synchronized (lock) {
            previousRestartPending = false;
            releaseLocked();
            trackGen++;
            track = item;
            status = PlaybackState.Status.PREPARING;
            player = new MediaPlayer();
            target = player;
            // [review] IPC/I/O (binder/arquivo) ficam FORA do lock: attachVisualizer,
            // setDataSource e requestAudioFocus rodam depois deste bloco.
            target.setAudioStreamType(AudioManager.STREAM_MUSIC);
            target.setOnPreparedListener(mp -> {
                synchronized (lock) { if (mp != player) return; prepared = true; }
                int focus = audio == null ? 0 : audio.requestAudioFocus(MusicPlaybackService.this,
                        AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                boolean failed = false;
                synchronized (lock) {
                    if (mp != player) return;
                    if (focus == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { if (!startLocked()) failed = true; }
                    else { failLocked(); failed = true; }
                }
                if (failed) releaseFocusAndPublish(); else publishAfter();
            });
            target.setOnCompletionListener(mp -> {
                // Decide SOB o lock; age FORA dele (playQueueIndex->play faz I/O de prefs).
                int repeatIdx = -1, nextIdx = -1;
                synchronized (lock) {
                    if (mp != player) return;
                    if (playbackQueue.repeatMode() == PlayerPrefs.REPEAT_TRACK && playbackQueue.current() >= 0) {
                        repeatIdx = playbackQueue.current();
                    } else {
                        int nx = playbackQueue.nextIndex();
                        if (nx >= 0) nextIdx = nx;
                        else status = PlaybackState.Status.COMPLETED;
                    }
                }
                if (repeatIdx >= 0) { playQueueIndex(repeatIdx, false); return; }
                if (nextIdx >= 0) { playQueueIndex(nextIdx, true); return; }
                publishAfter();
                audio.abandonAudioFocus(this);
            });
            target.setOnSeekCompleteListener(mp -> {
                synchronized (lock) { if (mp != player) return; }
                publishAfter();
            });
            target.setOnErrorListener((mp, what, extra) -> {
                synchronized (lock) { if (mp != player) return true; failLocked(); }
                releaseFocusAndPublish(); // [review] erro do player: devolver o foco
                return true;
            });
        }
        attachVisualizer(target);                 // binder - fora do lock
        try {
            target.setDataSource(this, item.uri); // I/O de arquivo/URI - fora do lock
            target.prepareAsync();
            publishAfter();
        } catch (Exception e) {
            // [review] setDataSource saiu do lock: um play obsoleto (target != player)
            // pode lancar — nao derruba o player atual nem rouba o foco dele.
            boolean mine;
            synchronized (lock) { mine = (target == player); if (mine) failLocked(); }
            if (mine) releaseFocusAndPublish();
        }
    }
    public void pause() {
        boolean changed = false;
        synchronized (lock) {
            if (player != null && prepared && player.isPlaying()) { player.pause(); status = PlaybackState.Status.PAUSED; changed = true; }
        }
        if (changed) publishAfter();
    }
    public void resume() {
        boolean canStart;
        synchronized (lock) { canStart = prepared && player != null; }
        if (!canStart) return;
        // [review] requestAudioFocus e IPC: fora do lock.
        int focus = audio.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        if (focus != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return;
        boolean startIt = false, failed = false;
        synchronized (lock) {
            resumeOnGain = false;
            if (player != null) player.setVolume(1f, 1f); // clear any transient duck before an explicit resume
            if (prepared && player != null && !player.isPlaying()) { if (!startLocked()) failed = true; else startIt = true; }
        }
        if (failed) releaseFocusAndPublish(); else if (startIt) publishAfter();
    }
    public void stop() {
        synchronized (lock) { releaseLocked(); status = PlaybackState.Status.STOPPED; }
        publishAfter();
        audio.abandonAudioFocus(this);
        stopSelf();
    }
    public void seekTo(int ms) {
        boolean moved = false;
        synchronized (lock) {
            if (prepared && player != null) {
                previousRestartPending = false;
                trackGen++;
                player.seekTo(Math.max(0, Math.min(ms, player.getDuration())));
                moved = true;
            }
        }
        if (moved) publishAfter();
    }

    // ---------------------------------------------------------- equalizador/visualizador [eq]

    private Visualizer visualizer;
    private EqualizerHolder equalizer;

    /**
     * [eq] Visualizador de audio: dados REAIS da faixa quando o HAL desta TV
     * suporta (a maioria dos Realtek nao suporta). Falha silenciosa: o
     * MusicLevels cai no modo sintetico e a animacao continua viva.
     */
    private void attachVisualizer(MediaPlayer target) {
        releaseVisualizer();
        try {
            int session = target.getAudioSessionId();
            if (session <= 0) return;
            Visualizer vis = new Visualizer(session);
            vis.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            // rate, waveform=true, fft=true
            vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) {
                    publishWaveform(waveform);
                }
                @Override public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {
                    publishFft(fft);
                }
            }, Visualizer.getMaxCaptureRate() / 2, true, true);
            vis.setEnabled(true);
            synchronized (lock) { visualizer = vis; }
            MusicLevels.clear();
            Log.i("PhilcoMusic", "Visualizer attached (session " + session + ")");
        } catch (Throwable t) {
            synchronized (lock) { visualizer = null; }
            Log.i("PhilcoMusic", "Visualizer indisponivel nesta TV: " + t.getClass().getSimpleName());
        }
    }

    private void releaseVisualizer() {
        Visualizer v;
        synchronized (lock) { v = visualizer; visualizer = null; }
        if (v == null) return;
        try { v.setEnabled(false); v.release(); } catch (Throwable ignored) { }
    }

    /** Onda → 9 bandas por fatias de amplitude (fallback quando nao ha FFT). */
    private void publishWaveform(byte[] waveform) {
        if (waveform == null || waveform.length == 0) return;
        int bands = MusicLevels.BANDS;
        float[] out = new float[bands];
        int size = waveform.length / bands;
        for (int b = 0; b < bands; b++) {
            int start = b * size;
            int end = Math.min(waveform.length, start + size);
            float sum = 0f;
            for (int i = start; i < end; i++) {
                float v = (waveform[i] & 0xFF) - 128f;
                sum += v < 0f ? -v : v;
            }
            out[b] = Math.min(1f, (sum / Math.max(1, end - start)) / 128f * 2.6f);
        }
        MusicLevels.publishReal(out);
    }

    /** FFT → 9 bandas logarítmicas (mais proximo do que o olho percebe como ritmo). */
    private void publishFft(byte[] fft) {
        if (fft == null || fft.length < 4) return;
        int bands = MusicLevels.BANDS;
        float[] magnitudes = new float[fft.length / 2];
        for (int i = 0; i < magnitudes.length; i++) {
            float re = fft[2 * i];
            float im = fft[2 * i + 1];
            magnitudes[i] = (float) Math.sqrt(re * re + im * im);
        }
        float[] out = new float[bands];
        int usable = Math.max(bands, magnitudes.length);
        for (int b = 0; b < bands; b++) {
            // Escala logaritmica: graves com menos bins, agudos com mais.
            int from = (int) Math.pow(usable, b / (float) bands);
            int to = (int) Math.pow(usable, (b + 1) / (float) bands);
            if (to <= from) to = from + 1;
            float sum = 0f;
            int n = 0;
            for (int i = from; i < to && i < magnitudes.length; i++) { sum += magnitudes[i]; n++; }
            float avg = n == 0 ? 0f : sum / n;
            out[b] = Math.min(1f, avg / 22f);
        }
        MusicLevels.publishReal(out);
    }

    /** [eq] Equalizador com presets e bandas, persistido entre faixas. */
    public boolean equalizerAvailable() { return EqualizerHolder.query(); }

    public String[] equalizerPresets() { return EqualizerHolder.presets(); }

    public int equalizerPreset() { return EqualizerHolder.currentPreset(); }

    public boolean equalizerUsePreset(int index) { return EqualizerHolder.applyPreset(index); }

    public short equalizerBands() { return EqualizerHolder.bandCount(); }

    public int equalizerBandLevel(int band) { return EqualizerHolder.bandLevel(band); }

    public boolean equalizerSetBand(int band, int millibels) {
        return EqualizerHolder.setBand(band, millibels);
    }

    public String equalizerSummary() { return EqualizerHolder.summary(); }

    /** Porta do equalizador: vive preso a sessao do MediaPlayer atual. */
    private static final class EqualizerHolder {
        private static android.media.audiofx.Equalizer eq;
        private static boolean supported;
        private static boolean probed;
        private static int preset;

        static boolean query() {
            if (probed) return supported;
            probed = true;
            try {
                eq = new android.media.audiofx.Equalizer(0, 0);
                supported = eq.getNumberOfPresets() > 0 || eq.getBandLevelRange() != null;
                release();
            } catch (Throwable t) { supported = false; eq = null; }
            return supported;
        }

        static String[] presets() {
            try {
                android.media.audiofx.Equalizer e = ensure();
                if (e == null) return new String[0];
                short count = e.getNumberOfPresets();
                String[] names = new String[count];
                for (short i = 0; i < count; i++) names[i] = e.getPresetName(i);
                return names;
            } catch (Throwable t) { return new String[0]; }
        }

        static short bandCount() {
            try {
                android.media.audiofx.Equalizer e = ensure();
                return e == null ? 0 : e.getNumberOfBands();
            } catch (Throwable t) { return 0; }
        }

        static int bandLevel(int band) {
            try {
                android.media.audiofx.Equalizer e = ensure();
                return e == null ? 0 : e.getBandLevel((short) band);
            } catch (Throwable t) { return 0; }
        }

        static boolean setBand(int band, int millibels) {
            try {
                android.media.audiofx.Equalizer e = ensure();
                if (e == null) return false;
                short[] range = e.getBandLevelRange();
                short clamped = (short) Math.max(range[0], Math.min(range[1], millibels));
                e.setBandLevel((short) band, clamped);
                return true;
            } catch (Throwable t) { return false; }
        }

        static boolean applyPreset(int index) {
            try {
                android.media.audiofx.Equalizer e = ensure();
                if (e == null) return false;
                e.usePreset((short) index);
                preset = index;
                return true;
            } catch (Throwable t) { return false; }
        }

        static int currentPreset() { return preset; }

        static String summary() {
            String[] names = presets();
            if (names.length == 0) return "Equalizador indisponível nesta TV";
            short bands = bandCount();
            return "Equalizador: " + names[Math.max(0, Math.min(names.length - 1, preset))]
                    + " · " + bands + " bandas";
        }

        private static android.media.audiofx.Equalizer ensure() {
            try {
                if (eq == null || !eq.getEnabled()) {
                    eq = new android.media.audiofx.Equalizer(0, 0);
                }
                return eq;
            } catch (Throwable t) { eq = null; return null; }
        }

        private static void release() {
            if (eq == null) return;
            try { eq.release(); } catch (Throwable ignored) { }
            eq = null;
        }
    }
    public java.util.List<Track> queueSnapshot() {
        synchronized (lock) { return new java.util.ArrayList<Track>(queue); }
    }

    public int currentQueueIndex() {
        synchronized (lock) { return playbackQueue.current(); }
    }

    public boolean isPlaying() {
        synchronized (lock) { return player != null && prepared && player.isPlaying(); }
    }
    public PlaybackState snapshotState() {
        synchronized (lock) {
            int pos = 0, dur = 0;
            try {
                if (prepared && player != null) {
                    pos = player.getCurrentPosition();
                    dur = player.getDuration();
                }
            } catch (Exception e) { Log.w(TAG, "snapshotState nao pode posicao/duracao", e); }
            return new PlaybackState(status, track, pos, dur, System.currentTimeMillis(), trackGen);
        }
    }
    public PlaybackState getState() { return snapshotState(); }

    // ---- internos: ASSUMEM o lock ja adquirido (reentrantes entre si) ----
    private boolean startLocked() {
        try {
            if (prepared && player != null) {
                player.setVolume(1f, 1f);
                player.start();
                status = PlaybackState.Status.PLAYING;
            }
            return true;
        } catch (IllegalStateException e) { failLocked(); return false; }
    }
    private void failLocked() { releaseLocked(); status = PlaybackState.Status.ERROR; }
    private void releaseLocked() {
        prepared = false;
        if (player != null) { player.release(); player = null; }
        releaseVisualizer();
        MusicLevels.clear();
    }

    public void setQueue(List<Track> items, boolean shuffle, int repeat) {
        synchronized (lock) {
            queue.clear();
            if (items != null) queue.addAll(items);
            ArrayList<String> uris = new ArrayList<String>(queue.size());
            for (Track item : queue) uris.add(item.uri.toString());
            playbackQueue.set(uris, shuffle, repeat, track == null ? null : track.uri.toString());
        }
    }

    public void playQueueIndex(int index, boolean rememberCurrent) {
        Track toPlay = null;
        synchronized (lock) {
            if (index < 0 || index >= queue.size()) return;
            Track next = queue.get(index);
            playbackQueue.moveTo(index,
                    rememberCurrent && track != null ? track.uri.toString() : null);
            previousRestartPending = false;
            toPlay = next;
        }
        if (toPlay != null) play(toPlay); // fora do lock: play() republica seu proprio
    }

    public boolean skipNext() {
        int next;
        synchronized (lock) { next = playbackQueue.nextIndex(); }
        if (next < 0) return false;
        playQueueIndex(next, true);
        return true;
    }

    public boolean skipPrevious() {
        boolean seekToZero = false, doSkip = false;
        int previous = -1;
        synchronized (lock) {
            if (playbackQueue.isEmpty()) return false;
            PlaybackState state = snapshotState();
            if (state.track == null) { doSkip = true; } // fallback: adianta
            else if (state.positionMs >= 45000 && !previousRestartPending) { seekToZero = true; previousRestartPending = true; }
            else { previousRestartPending = false; previous = playbackQueue.previousIndex(); }
        }
        if (seekToZero) { seekTo(0); return true; }
        if (doSkip) { skipNext(); return true; }
        if (previous < 0) return false;
        playQueueIndex(previous, false);
        return true;
    }
    @Override public void onAudioFocusChange(int change) {
        boolean startIt = false, duck = false, pause = false, focusFail = false;
        synchronized (lock) {
            if (change == AudioManager.AUDIOFOCUS_GAIN) {
                if (resumeOnGain) { if (!startLocked()) focusFail = true; else startIt = true; }
                resumeOnGain = false;
                if (player != null) player.setVolume(1f, 1f);
            } else if (change == AudioManager.AUDIOFOCUS_LOSS) {
                resumeOnGain = false;
                if (player != null && prepared && player.isPlaying()) { player.pause(); status = PlaybackState.Status.PAUSED; pause = true; }
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                resumeOnGain = isPlaying();
                pause = player != null && prepared && player.isPlaying();
                if (pause) { player.pause(); status = PlaybackState.Status.PAUSED; }
            } else if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK && player != null) {
                player.setVolume(.2f, .2f);
            }
        }
        if (focusFail) releaseFocusAndPublish(); else if (startIt || pause) publishAfter();
    }
    @Override public void onDestroy() {
        synchronized (lock) { releaseLocked(); }
        if (audio != null) audio.abandonAudioFocus(this);
        super.onDestroy();
    }
}