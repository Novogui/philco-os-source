package com.philco.dynbar.remote;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.os.IBinder;
import android.os.StatFs;
import android.provider.MediaStore;
import android.util.Log;
import android.view.KeyEvent;

import com.philco.dynbar.media.PlayerController;
import com.philco.dynbar.media.PlaybackState;
import com.philco.dynbar.media.VolumeMath;
import com.philco.dynbar.media.PlayerStateRepository;
import com.philco.dynbar.media.Track;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.channels.FileChannel;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;

/**
 * Centro de Comando remoto (Etapa 7B do plano master).
 *
 * Extende a Etapa 7 (transferencia Wi-Fi) sem substituir o receiver da MusicActivity:
 * uma pagina unica no navegador do celular controlavolume, musica, arquivos e energia.
 *
 * Seguranca: PIN de sessao de 6 digitos exibido apenas na TV, bloqueio apos 5 erros,
 * escuta somente na rede local, um upload por vez, limite de 250 MB, Sanitizacao de nomes,
 * dentro de pastas publicas de midia, e confirmacao explicita para desligar/reiniciar.
 */
final class RemoteCommandServer implements Runnable {
    private static final String TAG = "PhilcoRemote";
    private static final int PORT = 8766;
    private static final long MAX_UPLOAD_BYTES = 250L * 1024L * 1024L;
    private static final int MAX_HEADER_BYTES = 16384;
    // [vibe AUDIT-EXTERNO-01 H1] Prazo TOTAL para ler os headers: o soTimeout
    // do socket e por leitura, entao 1 byte a cada 7,9s segurava o accept loop
    // unico (slowloris) indefinidamente. 8s no total bastam para cliente LAN.
    private static final int HEADER_TOTAL_MS = 8000;
    private static final int MAX_FORM_BYTES = 65536;
    // [robustez] Teto de conexoes simultaneas (streams de audio contam aqui). Impede
    // esgotamento por flood; so rejeita o excedente, nao derruba quem ja esta.
    private static final int MAX_CONNS = 32;
    // Desliga a Central Remota apos 7 horas sem atividade (pedido do dono; antes 30 min).
    private static final int INACTIVITY_TIMEOUT_MS = 7 * 60 * 60 * 1000;
    private static final int CHECK_INTERVAL_MS = 10000;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MS = 60000L;

    private final Context context;
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final SecureRandom random = new SecureRandom();
    private final List<Runnable> pendingPlayerActions = new ArrayList<Runnable>();

    private volatile boolean running;
    private volatile boolean uploading;
    private final Object uploadLock = new Object();
    private volatile String pin;
    /** Identificador aleatorio da sessao atual; o PIN nao e revelado ao navegador. */
    private volatile String sessionId;
    /** Token efemero para <audio src="/api/audio?..."> sem vazar o PIN em URLs. */    private volatile String streamToken;
    private volatile long lastActivityMs;
    // Atômico: o pool elástico atende requests em paralelo e volatile não
    // torna o ++ seguro (duas threads podem perder incremento e atrasar o lockout).
    private final java.util.concurrent.atomic.AtomicInteger failedAttempts = new java.util.concurrent.atomic.AtomicInteger();
    private volatile long lockedUntilMs;

    private final SpeakerSyncHelper speakers = new SpeakerSyncHelper();
    private final Set<Socket> activeSockets = Collections.synchronizedSet(new HashSet<Socket>());
    private ServerSocket server;
    private Thread acceptThread;
    private ExecutorService requestPool;
    private volatile PlayerController player;
    private volatile boolean playerBound;

    private final Runnable inactivityCheck = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long now = System.currentTimeMillis();
            if (!uploading && now - lastActivityMs >= INACTIVITY_TIMEOUT_MS) {
                Log.i(TAG, "Remote command idle timeout; stopping service");
                RemoteCommandService.stop(context);
                return;
            }
            mainHandler.postDelayed(this, CHECK_INTERVAL_MS);
        }
    };

    private final ServiceConnection playerConnection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            PlayerController p = player;
            if (p != null) p.attach(binder);
            playerBound = true;
            List<Runnable> pending;
            synchronized (pendingPlayerActions) {
                pending = new ArrayList<Runnable>(pendingPlayerActions);
                pendingPlayerActions.clear();
            }
            for (Runnable action : pending) mainHandler.post(action);
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            playerBound = false;
        }
    };

    RemoteCommandServer(Context context) {
        this.context = context.getApplicationContext();
    }

    static int getPort() { return PORT; }

    synchronized void start() throws IOException {
        if (running) return;
        pin = String.format(Locale.US, "%06d", Integer.valueOf(100000 + random.nextInt(900000)));
        sessionId = Long.toHexString(random.nextLong());
        streamToken = String.format(Locale.US, "%012x", Long.valueOf(random.nextLong() & 0xFFFFFFFFFFFFL));
        speakers.clear();
        // A fresh session clears any previous lockout: restarting the Central
        // Remota on the TV must always let the new PIN be used immediately.
        failedAttempts.set(0);
        lockedUntilMs = 0L;
        lastActivityMs = System.currentTimeMillis();
        server = new ServerSocket(PORT, 16, InetAddress.getByName("0.0.0.0"));
        server.setSoTimeout(1000);
        // Pool elastico com threads daemon e teto via MAX_CONNS no accept loop:
        // stream de audio do speaker segura a conexao por minutos; um pool fixo de 10
        // estrangulava a Central com 3 speakers + navegador.
        requestPool = Executors.newCachedThreadPool(new ThreadFactory() {
            @Override public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "PhilcoRemoteReq");
                t.setDaemon(true);
                return t;
            }
        });
        running = true;
        acceptThread = new Thread(this, "PhilcoRemoteHttp");
        acceptThread.setDaemon(true);
        acceptThread.start();
        ensurePlayerBound();
        mainHandler.postDelayed(inactivityCheck, CHECK_INTERVAL_MS);
        RemoteCommandService.publishState();
    }

    synchronized void stop() {
        if (!running) return;
        running = false;
        mainHandler.removeCallbacks(inactivityCheck);
        try { if (server != null) server.close(); } catch (IOException ignored) { }
        if (acceptThread != null) acceptThread.interrupt();
        List<Socket> toClose;
        synchronized (activeSockets) {
            toClose = new ArrayList<Socket>(activeSockets);
            activeSockets.clear();
        }
        for (Socket s : toClose) {
            try { s.close(); } catch (IOException ignored) { }
        }
        if (requestPool != null) { requestPool.shutdownNow(); requestPool = null; }
        server = null;
        acceptThread = null;
        if (player != null && playerBound) {
            try { context.unbindService(playerConnection); } catch (Throwable ignored) { }
        }
        player = null;
        playerBound = false;
        synchronized (pendingPlayerActions) { pendingPlayerActions.clear(); }
        speakers.clear();
        // PIN e sessao morrem com o servidor: nada de codigo/expirado na tela.
        pin = null;
        sessionId = null;
        streamToken = null;
        failedAttempts.set(0);
        lockedUntilMs = 0L;
        Log.i(TAG, "Remote command listener stopped");
    }

    boolean isRunning() { return running; }
    boolean isUploading() { return uploading; }
    String getPin() { return pin; }
    int getSpeakerCount() { return speakers.count(System.currentTimeMillis()); }

    /** null quando nao ha IP de LAN: 127.0.0.1 nao serve para o celular. */
    String getAddress() {
        String ip = localAddress();
        if (ip == null || "0.0.0.0".equals(ip)) return null;
        return ip + ":" + PORT;
    }

    @Override public void run() {
        while (running && server != null && !server.isClosed()) {
            Socket socket = null;
            try {
                socket = server.accept();
                if (socket != null && !isLanPeer(socket)) {
                    Log.w(TAG, "Peer fora da LAN rejeitado: " + socket.getInetAddress());
                    try { socket.close(); } catch (IOException ignored) { }
                    continue;
                }
                if (socket != null && activeSockets.size() >= MAX_CONNS) {
                    Log.w(TAG, "Muitas conexoes (" + MAX_CONNS + "); rejeitando novo peer");
                    try { socket.close(); } catch (IOException ignored) { }
                    continue;
                }
                final Socket client = socket;
                ExecutorService pool = requestPool;
                if (client != null && pool != null && !pool.isShutdown()) {
                    activeSockets.add(client);
                    try {
                        pool.execute(new Runnable() {
                            @Override public void run() {
                                try {
                                    client.setSoTimeout(8000);
                                    handle(client);
                                } catch (java.net.SocketTimeoutException ignored) {
                                } catch (Exception error) {
                                    if (running) Log.w(TAG, "Remote request failed", error);
                                } finally {
                                    activeSockets.remove(client);
                                    try { client.close(); } catch (IOException ignored) { }
                                }
                            }
                        });
                    } catch (RejectedExecutionException rejected) {
                        activeSockets.remove(client);
                        try { client.close(); } catch (IOException ignored2) { }
                    }
                } else if (client != null) {
                    try { client.close(); } catch (IOException ignored) { }
                }
            } catch (java.net.SocketTimeoutException ignored) {
            } catch (RejectedExecutionException ignored) {
                if (socket != null) try { socket.close(); } catch (IOException ignored2) { }
            } catch (Exception error) {
                if (running) Log.w(TAG, "Remote accept failed", error);
                if (socket != null) try { socket.close(); } catch (IOException ignored2) { }
            }
        }
    }

    /** [review] LAN-only: so aceita peers na rede privada (site-local 10/172.16/192.168). */
    private static boolean isLanPeer(Socket socket) {
        InetAddress peer = socket.getInetAddress();
        return peer != null && peer.isSiteLocalAddress();
    }

    private void handle(Socket socket) throws Exception {
        // [vibe AUDIT-EXTERNO-01 H1] Entrada com buffer: readHeaders varre byte
        // a byte, mas de memoria (sem syscall por byte); bytes do corpo que
        // vierem no mesmo segmento TCP ficam preservados para readBody.
        InputStream input = new java.io.BufferedInputStream(socket.getInputStream(), 8192);
        OutputStream output = socket.getOutputStream();
        try { socket.setTcpNoDelay(true); } catch (Throwable ignored) { }
        for (int reqCount = 0; running && reqCount < 40; reqCount++) {
            String raw = readHeaders(input, socket, reqCount == 0 ? HEADER_TOTAL_MS : 5000L, reqCount > 0);
            if (raw == null) return;
            socket.setSoTimeout(8000);
            String[] lines = raw.split("\\r?\\n");
            if (lines.length == 0) {
                respond(output, 400, "Bad Request", jsonError("Solicitacao invalida"));
                return;
            }
            String[] request = lines[0].split(" ");
            if (request.length < 2) {
                respond(output, 400, "Bad Request", jsonError("Solicitacao invalida"));
                return;
            }
            String method = request[0];
            String target = request[1];
            String version = request.length >= 3 ? request[2] : "HTTP/1.1";
            boolean keepAlive = !headerValue(lines, "connection").toLowerCase(Locale.US).contains("close")
                    && !"HTTP/1.0".equalsIgnoreCase(version);

            // Caminho e query separados ANTES do roteamento: o navegador chama
            // /api/ping?_=... (cache-buster) e a comparacao com o alvo inteiro
            // fazia o ping cair na autenticacao (401) e travar o login.
            String path = target;
            Map<String, String> query = new HashMap<String, String>();
            int question = target.indexOf('?');
            if (question >= 0) {
                path = target.substring(0, question);
                query = parseForm(target.substring(question + 1));
            }

            // /api/ping: handshake publico e barato. Nao renova o timeout de
            // inatividade e nao conta tentativa de PIN; serve para o navegador
            // saber se o servidor esta vivo e se a sessao (PIN) ainda e a atual.
            if ("/api/ping".equals(path)) {
                if (!"GET".equals(method)) {
                    respond(output, 405, "Method Not Allowed", jsonError("Metodo nao permitido"));
                    return;
                }
                JSONObject info = new JSONObject();
                info.put("ok", true);
                info.put("active", running);
                info.put("session", sessionId == null ? JSONObject.NULL : sessionId);
                respond(output, 200, "OK", info.toString(), "application/json; charset=utf-8", keepAlive);
                if (!keepAlive) return;
                continue;
            }
            if ("OPTIONS".equals(method)) {
                respond(output, 204, "No Content", "", "application/json; charset=utf-8", keepAlive);
                if (!keepAlive) return;
                continue;
            }
            if ("GET".equals(method) && "/".equals(path)) {
                // A pagina em si e publica (so o PIN habilita as rotas /api/).
                // [vibe AUDIT-EXTERNO-01 M1] A pagina publica NAO renova a sessao de
                // 7h: so requisicao autenticada renova (o comentario la embaixo ja
                // dizia isso; o codigo aqui contradizia). Recarregar a pagina nao
                // pode manter o servidor vivo no lugar de quem tem o PIN.
                respond(output, 200, "OK", page(), "text/html; charset=utf-8", keepAlive);
                if (!keepAlive) return;
                continue;
            }

            if (!path.startsWith("/api/") && !"/upload".equals(path)) {
                respond(output, 404, "Not Found", jsonError("Rota nao encontrada"));
                return;
            }

            // Streaming de audio para a rede de speakers (<audio src="..."> nao envia
            // header X-Philco-Pin): usa token efemero de sessao, nunca o PIN na URL.
            if ("/api/audio".equals(path)) {
                boolean isHead = "HEAD".equals(method);
                if (!"GET".equals(method) && !isHead) {
                    respond(output, 405, "Method Not Allowed", jsonError("Metodo nao permitido"));
                    return;
                }
                String audioToken = query.get("token");
                String headerPin = headerValue(lines, "x-philco-pin");
                if (!pinMatches(streamToken, audioToken) && !pinMatches(pin, headerPin)) {
                    respond(output, 401, "Unauthorized", jsonError("Token de audio invalido"));
                    return;
                }
                lastActivityMs = System.currentTimeMillis();
                handleAudioStream(socket, output, lines, query, isHead);
                return;
            }

            // PIN somente no header: query string vaza em logs de proxy/navegador
            // e fica no histórico do lado cliente. A página embutida usa o header
            // (hdr()) em todas as chamadas.
            String token = headerValue(lines, "x-philco-pin");
            if (!authorize(token, output)) return;
            // So requisicao autenticada renova a sessao: um estranho na rede nao
            // consegue manter o servidor ligado tentando PINs errados.
            lastActivityMs = System.currentTimeMillis();

            if ("/upload".equals(path)) {
                if (!"POST".equals(method)) {
                    respond(output, 405, "Method Not Allowed", jsonError("Metodo nao permitido"));
                    return;
                }
                handleUpload(input, output, lines, query);
                return;
            }

            Map<String, String> form = new HashMap<String, String>();
            if ("POST".equals(method)) form = parseForm(readBody(input, lines, socket));
            JSONObject result;
            try {
                result = dispatch(path, method, query, form, socket);
            } catch (Throwable error) {
                Log.e(TAG, "Command failed: " + path, error);
                result = jsonError("O comando falhou na TV");
            }
            if (result == null) {
                respond(output, 404, "Not Found", jsonError("Rota nao encontrada"));
                return;
            }
            boolean canKeepAlive = keepAlive && ("GET".equals(method) || "POST".equals(method));
            respond(output, 200, "OK", result.toString(), "application/json; charset=utf-8", canKeepAlive);
            if (!canKeepAlive) return;
        }
    }

    private JSONObject dispatch(String path, String method, Map<String, String> query,
                                Map<String, String> form, Socket socket) throws Exception {
        if ("/api/status".equals(path) && "GET".equals(method)) return status();
        if ("/api/sync".equals(path) && "GET".equals(method)) return syncState(query, socket);
        if ("/api/storage".equals(path) && "GET".equals(method)) return storage();
        if ("/api/tracks".equals(path) && "GET".equals(method)) return tracks();
        if ("/api/files".equals(path) && "GET".equals(method)) return files();
        if ("/api/volume".equals(path) && "POST".equals(method)) return setVolume(form);
        if ("/api/mute".equals(path) && "POST".equals(method)) return setMute(form);
        if ("/api/playback".equals(path) && "POST".equals(method)) return playback(form);
        if ("/api/seek".equals(path) && "POST".equals(method)) return seek(form);
        if ("/api/play".equals(path) && "POST".equals(method)) return playTrack(form);
        if ("/api/delete".equals(path) && "POST".equals(method)) return deleteFiles(form);
        if ("/api/move".equals(path) && "POST".equals(method)) return moveFiles(form);
        if ("/api/power".equals(path) && "POST".equals(method)) return power(form);
        if ("/api/nav".equals(path) && "POST".equals(method)) return nav(form);
        return null;
    }

    /** [REMOTE-NAV-01] D-pad vindo do navegador. Su é NEGADO ao app (uid 10054,
     *  medido 06/12: "not allowed to su"), então nada de "input keyevent" via shell:
     *  broadcast interno (constantes em RemoteCommandService) e a Home injeta
     *  KeyEvent na própria janela (sem permissão). */

    /** Ação de navegação -> keycode (0 = inválida). Delega para {@link RemoteCommandHelpers}. */
    static int navKeyCode(String action) {
        return RemoteCommandHelpers.navKeyCode(action);
    }

    private JSONObject nav(Map<String, String> form) throws Exception {
        String action = form.get("action");
        int code = navKeyCode(action);
        if (code == 0) return jsonError("Acao de navegacao invalida");
        Intent nav = new Intent(RemoteCommandService.ACTION_NAV).setPackage(context.getPackageName());
        nav.putExtra(RemoteCommandService.EXTRA_NAV_KEY, code);
        context.sendBroadcast(nav);
        Log.i(TAG, "Central Remota: nav " + action);
        JSONObject out = new JSONObject();
        out.put("ok", true);
        out.put("action", action);
        return out;
    }

    private boolean authorize(String token, OutputStream output) throws Exception {
        long now = System.currentTimeMillis();
        // A CORRECT PIN is always honored, even while a lockout is active. The
        // lockout only protects against WRONG guesses; a valid token proves the
        // user has the code shown on the TV, so it must never be blocked by a
        // lockout that was triggered by stale stored PINs or other clients.
        // Previously the lockout check ran first, so a legitimate user could be
        // stuck re-entering the correct code and always getting 429.
        if (pinMatches(pin, token)) {
            failedAttempts.set(0);
            lockedUntilMs = 0L;
            return true;
        }
        // Wrong (or missing) PIN: if a lockout is active, report the remaining
        // time without extending it.
        if (now < lockedUntilMs) {
            long seconds = Math.max(1L, (lockedUntilMs - now + 999L) / 1000L);
            respond(output, 429, "Too Many Requests",
                    jsonError("Muitas tentativas. Aguarde " + seconds + " s."));
            return false;
        }
        if (failedAttempts.incrementAndGet() >= MAX_FAILED_ATTEMPTS) {
            lockedUntilMs = now + LOCKOUT_MS;
            failedAttempts.set(0);
            Log.w(TAG, "Remote PIN locked after repeated failures");
        }
        respond(output, 401, "Unauthorized", jsonError("Codigo incorreto"));
        return false;
    }

    /**
     * Comparacao do PIN em tempo constante: varre sempre todo o token
     * (tamanho fixo de varredura), sem early-return por byte — evita que um
     * cliente na rede meca quanto acertou pelo tempo de resposta.
     */
    private static boolean pinMatches(String expected, String provided) {
        return RemoteCommandHelpers.pinMatches(expected, provided);
    }

    private JSONObject status() throws Exception {
        JSONObject out = ok();
        out.put("ip", localAddress());
        out.put("port", PORT);
        out.put("uploading", uploading);
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        out.put("volume", audio == null ? 0 : Math.round(audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f
                / Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))));
        out.put("muted", isMusicMuted(audio));
        out.put("wifi", wifiName());
        PlaybackState state = currentPlaybackState();
        out.put("track", state != null && state.track != null ? state.track.title : "");
        out.put("playback", state == null ? "IDLE" : state.status.name());
        // Posicao/duracao da faixa para o painel mostrar o tempo e validar o seek.
        out.put("positionMs", state == null ? 0 : state.positionMs);
        out.put("durationMs", state == null ? 0 : state.durationMs);
        out.put("streamToken", streamToken == null ? "" : streamToken);
        out.put("speakersCount", getSpeakerCount());
        return out;
    }

    private PlaybackState currentPlaybackState() {
        if (playerBound && player != null) return player.getState();
        return PlayerStateRepository.get().getState();
    }

    private JSONObject syncState(Map<String, String> query, Socket socket) throws Exception {
        long now = System.currentTimeMillis();
        String sid = query.get("sid");
        if (sid != null && sid.length() > 64) sid = sid.substring(0, 64);
        if (sid != null && sid.length() > 0) {
            int before = speakers.count(now);
            if ("1".equals(query.get("off"))) {
                speakers.remove(sid, now);
            } else {
                String peerIp = socket != null && socket.getInetAddress() != null
                        ? socket.getInetAddress().getHostAddress() : "";
                String spkName = query.get("name");
                if (spkName != null && spkName.length() > 24) spkName = spkName.substring(0, 24);
                speakers.touch(sid, spkName, peerIp, now, parseInt(query.get("drift"), 0));
            }
            if (speakers.count(now) != before) RemoteCommandService.publishState();
        }
        PlaybackState state = currentPlaybackState();
        long serverNow = System.currentTimeMillis();
        JSONObject out = ok();
        out.put("serverTimeMs", serverNow);
        out.put("snapshotMs", state == null ? serverNow : state.serverTimeMs);
        out.put("status", state == null ? "IDLE" : state.status.name());
        out.put("positionMs", state == null ? 0 : state.positionMs);
        out.put("durationMs", state == null ? 0 : state.durationMs);
        out.put("trackGen", state == null ? 0 : state.trackGen);
        String trackId = "";
        String title = "";
        String artist = "";
        String streamPath = "";
        if (state != null && state.track != null) {
            trackId = trackKeyOf(state.track);
            title = state.track.title;
            artist = state.track.artist;
            if (streamToken != null && trackId.length() > 0) {
                streamPath = "/api/audio?id=" + URLEncoder.encode(trackId, "UTF-8")
                        + "&token=" + URLEncoder.encode(streamToken, "UTF-8");
            }
        }
        out.put("trackId", trackId);
        out.put("title", title);
        out.put("artist", artist);
        out.put("streamToken", streamToken == null ? "" : streamToken);
        out.put("streamPath", streamPath);

        List<SpeakerSyncHelper.Speaker> active = speakers.snapshot(serverNow);
        JSONArray spArr = new JSONArray();
        for (SpeakerSyncHelper.Speaker s : active) {
            JSONObject item = new JSONObject();
            item.put("id", s.id);
            item.put("name", s.name);
            item.put("ip", s.ip);
            item.put("driftMs", s.driftMs);
            spArr.put(item);
        }
        out.put("speakersCount", active.size());
        out.put("speakers", spArr);
        return out;
    }

    private static String trackKeyOf(Track track) {
        return RemoteCommandHelpers.trackKeyOf(track);
    }

    private Track resolveTrackByKey(String key) throws Exception {
        if (key == null || key.length() == 0) return null;
        PlaybackState state = currentPlaybackState();
        if (state != null && state.track != null && key.equals(trackKeyOf(state.track))) {
            return state.track;
        }
        if (cachedTracks.isEmpty()) tracks();
        for (Track t : cachedTracks) {
            if (key.equals(trackKeyOf(t))) return t;
        }
        return null;
    }

    private void handleAudioStream(Socket socket, OutputStream output, String[] lines,
                                   Map<String, String> query, boolean headOnly) throws Exception {
        String id = query.get("id");
        Track track = resolveTrackByKey(id);
        if (track == null || track.uri == null) {
            respond(output, 404, "Not Found", jsonError("Faixa nao encontrada"));
            return;
        }
        AssetFileDescriptor afd = null;
        InputStream in = null;
        try {
            long totalLen = -1L;
            String mime = SpeakerSyncHelper.mimeForName(track.title);
            if ("file".equalsIgnoreCase(track.uri.getScheme())) {
                File f = new File(track.uri.getPath());
                if (!f.isFile()) {
                    respond(output, 404, "Not Found", jsonError("Arquivo ausente"));
                    return;
                }
                totalLen = f.length();
                mime = SpeakerSyncHelper.mimeForName(f.getName());
                if (!headOnly) in = new FileInputStream(f);
            } else {
                ContentResolver cr = context.getContentResolver();
                String resolvedMime = cr.getType(track.uri);
                if (resolvedMime != null && resolvedMime.startsWith("audio/")) mime = resolvedMime;
                afd = cr.openAssetFileDescriptor(track.uri, "r");
                if (afd == null) {
                    respond(output, 404, "Not Found", jsonError("Audio indisponivel"));
                    return;
                }
                totalLen = afd.getLength();
                if (totalLen <= 0L) {
                    try { totalLen = afd.getParcelFileDescriptor().getStatSize(); } catch (Throwable ignored) { }
                }
                if (!headOnly) in = afd.createInputStream();
            }
            if (totalLen <= 0L) {
                respond(output, 404, "Not Found", jsonError("Tamanho desconhecido"));
                return;
            }
            String rangeHeader = headerValue(lines, "range");
            boolean hasRange = rangeHeader.length() > 0;
            SpeakerSyncHelper.ByteRange range = SpeakerSyncHelper.parseRange(hasRange ? rangeHeader : null, totalLen);
            if (!range.valid) {
                String hdr = "HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */" + totalLen
                        + "\r\nConnection: close\r\n\r\n";
                output.write(hdr.getBytes("ISO-8859-1"));
                output.flush();
                return;
            }
            if (!headOnly && range.start > 0L) {
                boolean seeked = false;
                if (in instanceof FileInputStream) {
                    try {
                        FileChannel fc = ((FileInputStream) in).getChannel();
                        fc.position(fc.position() + range.start);
                        seeked = true;
                    } catch (IOException ignored) { }
                }
                if (!seeked) skipFully(in, range.start);
            }
            long toSend = range.end - range.start + 1L;
            StringBuilder hdr = new StringBuilder();
            if (hasRange) {
                hdr.append("HTTP/1.1 206 Partial Content\r\n");
                hdr.append("Content-Range: bytes ").append(range.start).append('-').append(range.end)
                        .append('/').append(totalLen).append("\r\n");
            } else {
                hdr.append("HTTP/1.1 200 OK\r\n");
            }
            hdr.append("Content-Type: ").append(mime).append("\r\n");
            hdr.append("Content-Length: ").append(toSend).append("\r\n");
            hdr.append("Accept-Ranges: bytes\r\n");
            hdr.append("Cache-Control: private, max-age=60\r\n");
            hdr.append("Connection: close\r\n\r\n");
            output.write(hdr.toString().getBytes("ISO-8859-1"));
            output.flush();
            if (headOnly) return;

            socket.setSoTimeout(30000);
            try { socket.setTcpNoDelay(true); } catch (Throwable ignored) { }
            try { socket.setSendBufferSize(256 * 1024); } catch (Throwable ignored) { }
            OutputStream out = new java.io.BufferedOutputStream(output, 64 * 1024);
            byte[] buf = new byte[32768];
            long remaining = toSend;
            long sinceFlush = 0;
            boolean firstFlush = true;
            while (running && remaining > 0) {
                int read = in.read(buf, 0, (int) Math.min(buf.length, remaining));
                if (read < 0) break;
                out.write(buf, 0, read);
                remaining -= read;
                sinceFlush += read;
                if (firstFlush || sinceFlush >= 65536) {
                    out.flush();
                    sinceFlush = 0;
                    firstFlush = false;
                }
            }
            out.flush();
        } catch (IOException ignored) {
            // Cliente encerrou o stream (troca de faixa ou desconexao normal).
        } finally {
            if (in != null) try { in.close(); } catch (IOException ignored) { }
            if (afd != null) try { afd.close(); } catch (IOException ignored) { }
        }
    }

    private static void skipFully(InputStream in, long bytes) throws IOException {
        RemoteCommandHelpers.skipFully(in, bytes);
    }

    private JSONObject storage() throws Exception {
        JSONObject out = ok();
        JSONArray items = new JSONArray();
        addStorage(items, "Memoria interna", "/data");
        addStorage(items, "Armazenamento compartilhado", Environment.getExternalStorageDirectory().getAbsolutePath());
        out.put("items", items);
        return out;
    }

    private void addStorage(JSONArray items, String label, String path) {
        try {
            StatFs stat = new StatFs(path);
            long block = stat.getBlockSizeLong();
            long total = stat.getBlockCountLong() * block;
            long free = stat.getAvailableBlocksLong() * block;
            JSONObject entry = new JSONObject();
            entry.put("label", label);
            entry.put("total", total);
            entry.put("free", free);
            entry.put("used", Math.max(0L, total - free));
            items.put(entry);
        } catch (Throwable ignored) { }
    }

    private JSONObject tracks() throws Exception {
        JSONObject out = ok();
        JSONArray items = new JSONArray();
        List<Track> loaded = new ArrayList<Track>();
        ContentResolver resolver = context.getContentResolver();
        android.database.Cursor cursor = resolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
                        MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.DURATION,
                        MediaStore.Audio.Media.DATA},
                MediaStore.Audio.Media.IS_MUSIC + "!=0", null,
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC");
        if (cursor != null) {
            try {
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(0);
                    String title = text(cursor.getString(1), "Faixa sem titulo");
                    String artist = text(cursor.getString(2), "Artista desconhecido");
                    long duration = 0L;
                    try { duration = cursor.getLong(3); } catch (Throwable ignored) { }
                    String data = text(cursor.getString(4), "");
                    Uri uri = Uri.parse("content://media/external/audio/media/" + id);
                    loaded.add(new Track(uri, title, artist));
                    JSONObject item = new JSONObject();
                    item.put("id", id);
                    item.put("title", title);
                    item.put("artist", artist);
                    item.put("durationMs", duration);
                    item.put("path", data);
                    // [review] UI pode desabilitar o checkbox de itens que /api/delete
                    // recusaria (fora de PhilcoOS/), evitando a falha silenciosa.
                    item.put("deletable", isDeletable(new File(data)));
                    items.put(item);
                }
            } finally {
                cursor.close();
            }
        }
        if (items.length() > 0) cachedTracks = loaded;
        out.put("items", items);
        return out;
    }

    private volatile List<Track> cachedTracks = new ArrayList<Track>();

    private JSONObject files() throws Exception {
        JSONObject out = ok();
        JSONArray items = new JSONArray();
        List<File> found = new ArrayList<File>();
        File[] roots = transferRoots();
        for (File root : roots) {
            File[] children = root.listFiles();
            if (children == null) continue;
            for (File child : children) {
                if (child.isFile() && isAllowedMedia(child)) found.add(child);
            }
        }
        Collections.sort(found, new Comparator<File>() {
            @Override public int compare(File a, File b) {
                long delta = b.lastModified() - a.lastModified();
                return delta > 0 ? 1 : delta < 0 ? -1 : a.getName().compareTo(b.getName());
            }
        });
        int limit = Math.min(found.size(), 200);
        for (int i = 0; i < limit; i++) {
            File file = found.get(i);
            JSONObject item = new JSONObject();
            item.put("name", file.getName());
            item.put("path", file.getAbsolutePath());
            item.put("size", file.length());
            item.put("modified", file.lastModified());
            item.put("kind", kindOf(file));
            item.put("deletable", isDeletable(file));
            items.put(item);
        }
        out.put("items", items);
        return out;
    }

    private JSONObject setVolume(Map<String, String> form) throws Exception {
        int level = parseInt(form.get("level"), -1);
        if (level < 0 || level > 100) return jsonError("Volume deve estar entre 0 e 100");
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return jsonError("Audio indisponivel");
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        // Arrastar o volume com a TV muda nao pode deixar o slider em 50 e o som
        // em zero: no KitKat setStreamMute(true) zera o stream e esconde o valor.
        if (isMusicMuted(audio)) audio.setStreamMute(AudioManager.STREAM_MUSIC, false);
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, VolumeMath.percentToIndex(level, max), 0);
        RemoteCommandService.publishState();
        JSONObject out = ok();
        out.put("volume", level);
        return out;
    }

    private JSONObject setMute(Map<String, String> form) throws Exception {
        AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null) return jsonError("Audio indisponivel");
        String value = form.get("muted");
        boolean muted = "toggle".equals(value)
                ? !isMusicMuted(audio)
                : "true".equals(value) || "1".equals(value);
        audio.setStreamMute(AudioManager.STREAM_MUSIC, muted);
        RemoteCommandService.publishState();
        JSONObject out = ok();
        out.put("muted", isMusicMuted(audio));
        return out;
    }

    /**
     * Substituto KitKat de AudioManager.isStreamMute() (metodo @hide ate a API 23;
     * NoSuchMethodError em runtime no device-alvo). No KitKat, setStreamMute(true)
     * zera o volume do stream guardando o ultimo valor audivel, entao volume 0 == mudo.
     * REAPLICADO 14:58 — o overwrite de 14:27 (edicao concorrente) restaurou as
     * chamadas antigas; nao remover este helper sem substituir por equivalente KitKat.
     */
    private static boolean isMusicMuted(AudioManager audio) {
        return RemoteCommandHelpers.isMusicMuted(audio);
    }

    private JSONObject playback(Map<String, String> form) throws Exception {
        final String action = form.get("action");
        if (action == null) return jsonError("Acao informada");
        runWithPlayer(new Runnable() {
            @Override public void run() {
                if (player == null) return;
                if ("pause".equals(action)) player.pause();
                else if ("resume".equals(action)) player.resume();
                else if ("next".equals(action)) player.skipNext();
                else if ("previous".equals(action)) player.skipPrevious();
            }
        });
        return ok();
    }

    private JSONObject seek(Map<String, String> form) throws Exception {
        final int deltaMs = parseInt(form.get("delta"), 0);
        if (deltaMs == 0) return jsonError("Delta invalido");
        runWithPlayer(new Runnable() {
            @Override public void run() {
                if (player == null) return;
                PlaybackState state = player.getState();
                if (state == null || state.track == null || state.durationMs <= 0) return;
                int target = Math.max(0, Math.min(state.durationMs, state.positionMs + deltaMs));
                player.seekTo(target);
            }
        });
        return ok();
    }

    private JSONObject playTrack(Map<String, String> form) throws Exception {
        final long id = parseLong(form.get("id"), -1L);
        if (id < 0) return jsonError("Faixa invalida");
        if (cachedTracks.isEmpty()) tracks();
        // Snapshot da fila: o Runnable roda depois; se /api/tracks trocar
        // cachedTracks nesse intervalo, o indice calculado aqui (lista antiga)
        // casaria com a lista nova e tocaria outra faixa.
        final List<Track> queue = cachedTracks;
        final int index = indexOfTrack(queue, id);
        if (index < 0) return jsonError("Faixa nao encontrada na biblioteca");
        runWithPlayer(new Runnable() {
            @Override public void run() {
                if (player == null) return;
                player.setQueue(queue, false, 0);
                player.playQueueIndex(index, true);
            }
        });
        JSONObject out = ok();
        out.put("message", "Faixa enviada para a TV");
        return out;
    }

    private int indexOfTrack(List<Track> queue, long id) {
        for (int i = 0; i < queue.size(); i++) {
            String last = queue.get(i).uri.getLastPathSegment();
            if (last != null && parseLong(last, -1L) == id) return i;
        }
        return -1;
    }

    private JSONObject deleteFiles(Map<String, String> form) throws Exception {
        String[] paths = splitList(form.get("paths"));
        int deleted = 0, skipped = 0;
        for (String path : paths) {
            File file = new File(path);
            if (!isDeletable(file)) { skipped++; continue; }
            if (file.delete()) {
                deleted++;
                removeFromMediaStore(file);
            } else skipped++;
        }
        JSONObject out = ok();
        out.put("deleted", deleted);
        // [review] antes a negacao era SILENCIOSA ("0 arquivo(s) excluido(s)"): agora o
        // painel informa quantos ficaram de fora (fora de PhilcoOS/ ou falha de delete).
        out.put("skipped", skipped);
        out.put("message", deleted + " arquivo(s) excluido(s)"
                + (skipped > 0 ? " · " + skipped + " fora da pasta PhilcoOS/ (nao excluido)" : ""));
        return out;
    }

    private JSONObject moveFiles(Map<String, String> form) throws Exception {
        File destination = destinationFor(form.get("dest"));
        if (destination == null) return jsonError("Destino invalido");
        if (!destination.exists() && !destination.mkdirs()) return jsonError("Nao foi possivel criar a pasta de destino");
        String[] paths = splitList(form.get("paths"));
        String destinationPath = destination.getCanonicalPath();
        int moved = 0, skipped = 0;
        int alreadyThere = 0;
        for (String path : paths) {
            File source = new File(path);
            if (!isDeletable(source)) { skipped++; continue; }
            File sourceParent = source.getParentFile();
            // Mover para a propria pasta nao deve renomear o arquivo: sem esta
            // guarda, o alvo existia (era o proprio arquivo) e o uniqueFile()
            // gerava " (2)" a cada clique em Mover (ex.: "nome (2) (2).txt").
            if (sourceParent != null && sourceParent.getCanonicalPath().equals(destinationPath)) {
                alreadyThere++;
                continue;
            }
            File target = new File(destination, source.getName());
            if (target.exists()) target = uniqueFile(destination, source.getName());
            if (source.renameTo(target)) moved++; else skipped++; // [review] renameTo pode falhar (cross-FS)
        }
        JSONObject out = ok();
        out.put("moved", moved);
        out.put("alreadyThere", alreadyThere);
        // [review] nao falhar em silencio: informa o que ficou de fora (fora de PhilcoOS/ ou renameTo falhou).
        out.put("skipped", skipped);
        out.put("message", moved + " arquivo(s) movido(s)"
                + (alreadyThere > 0 ? " (" + alreadyThere + " ja estava(m) no destino)" : "")
                + (skipped > 0 ? " · " + skipped + " fora da pasta PhilcoOS/ (nao movido)" : ""));
        return out;
    }

    private JSONObject power(Map<String, String> form) throws Exception {
        String action = form.get("action");
        String confirm = form.get("confirm");
        // [fiscal] Trilha de auditoria: toda acao de energia (maior poder destrutivo,
        // executada via su/reinicio) fica registrada para diagnostico pos-evento.
        Log.w(TAG, "Central Remota requisitou acao de energia: " + action + " (confirm=" + confirm + ")");
        if ("standby".equals(action)) {
            if (!"STANDBY".equals(confirm)) return jsonError("Confirmacao invalida");
            String method = standby();
            if (method == null) { Log.w(TAG, "Central Remota: " + action + " recusado pela TV"); return jsonError("A TV recusou o standby"); }
            Log.i(TAG, "Central Remota: " + action + " executado via " + method);
            return powerResult(action, method);
        }
        if ("reboot".equals(action)) {
            if (!"REINICIAR".equals(confirm)) return jsonError("Confirmacao invalida");
            String method = shell("reboot", 5000L) ? "su" : null;
            if (method == null && hasDevicePower()) {
                method = powerManager("reboot") ? "PowerManager" : null;
            }
            if (method == null) { Log.w(TAG, "Central Remota: " + action + " falhou"); return jsonError("Nao foi possivel reiniciar a TV"); }
            Log.i(TAG, "Central Remota: " + action + " executado via " + method);
            return powerResult(action, method);
        }
        if ("shutdown".equals(action)) {
            if (!"DESLIGAR".equals(confirm)) return jsonError("Confirmacao invalida");
            String method = shell("reboot -p", 5000L) ? "su" : null;
            if (method == null) method = shell("setprop sys.powerctl shutdown", 5000L) ? "sys.powerctl" : null;
            if (method == null) { Log.w(TAG, "Central Remota: " + action + " recusado"); return jsonError("Desligamento recusado. Use o botao fisico da TV."); }
            Log.i(TAG, "Central Remota: " + action + " executado via " + method);
            return powerResult(action, method);
        }
        return jsonError("Acao de energia desconhecida");
    }

    private String standby() {
        if (hasDevicePower() && powerManager("goToSleep")) return "PowerManager";
        return shell("input keyevent 26", 5000L) ? "keyevent" : null;
    }

    private boolean hasDevicePower() {
        return context.checkCallingOrSelfPermission("android.permission.DEVICE_POWER")
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean powerManager(String action) {
        try {
            android.os.PowerManager manager = (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (manager == null) return false;
            if ("reboot".equals(action)) {
                android.os.PowerManager.class.getMethod("reboot", String.class).invoke(manager, "PhilcoOS");
            } else {
                android.os.PowerManager.class.getMethod("goToSleep", Long.TYPE)
                        .invoke(manager, Long.valueOf(System.currentTimeMillis()));
            }
            return true;
        } catch (Throwable error) {
            Log.w(TAG, "PowerManager " + action + " refused", error);
            return false;
        }
    }

    private boolean shell(String command, long timeoutMs) {
        Process process = null;
        try {
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (System.currentTimeMillis() < deadline) {
                try {
                    return process.exitValue() == 0;
                } catch (IllegalThreadStateException waiting) {
                    try { Thread.sleep(50L); } catch (InterruptedException interrupted) { return false; }
                }
            }
            return false;
        } catch (Throwable error) {
            Log.w(TAG, "su command failed: " + command, error);
            return false;
        } finally {
            if (process != null) {
                try { process.getInputStream().close(); } catch (IOException ignored) { }
                try { process.getErrorStream().close(); } catch (IOException ignored) { }
                try { process.getOutputStream().close(); } catch (IOException ignored) { }
                process.destroy();
            }
        }
    }

    private void handleUpload(InputStream input, OutputStream output, String[] lines,
                              Map<String, String> query) throws Exception {
        String expect = headerValue(lines, "expect").toLowerCase(Locale.US);
        if (expect.contains("100-continue")) {
            output.write("HTTP/1.1 100 Continue\r\n\r\n".getBytes("ISO-8859-1"));
            output.flush();
        }
        long length = contentLength(lines);
        String rawName = query.get("name");
        String name = sanitize(rawName);
        if (name == null) {
            respond(output, 400, "Bad Request", jsonError("Nome de arquivo invalido"));
            return;
        }
        if (length <= 0 || length > MAX_UPLOAD_BYTES) {
            respond(output, 413, "Payload Too Large", jsonError("Arquivo vazio ou maior que 250 MB"));
            return;
        }
        File parent = parentFor(name);
        if (parent == null) {
            respond(output, 415, "Unsupported Media Type", jsonError("Envie audio, imagem, video ou documento"));
            return;
        }
        if (!parent.exists() && !parent.mkdirs()) {
            respond(output, 507, "Insufficient Storage", jsonError("Nao foi possivel criar a pasta"));
            return;
        }
        StatFs stat = new StatFs(parent.getAbsolutePath());
        long free = stat.getAvailableBlocksLong() * stat.getBlockSizeLong();
        if (free < length + 8L * 1024L * 1024L) {
            respond(output, 507, "Insufficient Storage", jsonError("Pouco espaco livre na TV"));
            return;
        }
        synchronized (uploadLock) {
            if (uploading) {
                respond(output, 503, "Service Unavailable", jsonError("Aguarde o envio anterior"));
                return;
            }
            uploading = true;
        }
        File partial = new File(parent, name + ".part");
        RemoteCommandService.publishState();
        try {
            copyExactly(input, partial, length);
            File destination = new File(parent, name);
            if (destination.exists()) destination = uniqueFile(parent, name);
            if (!partial.renameTo(destination)) throw new IOException("Nao foi possivel finalizar o arquivo");
            MediaScannerConnection.scanFile(context, new String[]{destination.getAbsolutePath()}, null, null);
            JSONObject result = ok();
            result.put("message", "Recebido: " + destination.getName());
            respond(output, 201, "Created", result.toString(), "application/json; charset=utf-8");
            Log.i(TAG, "Upload completed: " + destination.getName() + " (" + length + " bytes)");
        } catch (Exception error) {
            if (partial.exists()) partial.delete();
            throw error;
        } finally {
            uploading = false;
            RemoteCommandService.publishState();
        }
    }

    private void copyExactly(InputStream input, File file, long count) throws Exception {
        FileOutputStream outputStream = new FileOutputStream(file);
        try {
            byte[] buffer = new byte[8192];
            long remaining = count;
            // Piso de ~512 KB/s: upload nao pode segurar o slot unico para sempre.
            long deadline = System.currentTimeMillis() + Math.max(30000L, count / 512L);
            while (remaining > 0) {
                if (System.currentTimeMillis() > deadline) throw new IOException("Upload lento demais (piso de vazao)");
                int read = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (read < 0) throw new IOException("Transferencia interrompida");
                outputStream.write(buffer, 0, read);
                remaining -= read;
            }
            outputStream.getFD().sync();
        } finally {
            outputStream.close();
        }
    }

    private void ensurePlayerBound() {
        if (player != null && playerBound) return;
        if (player == null) player = new PlayerController(context);
        try { player.bind(playerConnection); } catch (Throwable error) { Log.w(TAG, "Player bind failed", error); }
    }

    private void runWithPlayer(Runnable action) {
        ensurePlayerBound();
        if (playerBound) {
            mainHandler.post(action);
            return;
        }
        synchronized (pendingPlayerActions) {
            if (pendingPlayerActions.size() < 8) pendingPlayerActions.add(action);
        }
    }

    private void removeFromMediaStore(File file) {
        try {
            context.getContentResolver().delete(
                    MediaStore.Files.getContentUri("external"),
                    MediaStore.MediaColumns.DATA + "=?", new String[]{file.getAbsolutePath()});
        } catch (Throwable t) { Log.w(TAG, "removeFromMediaStore falhou para " + file, t); }
    }

    private static File[] transferRoots() {
        return new File[]{
                new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "PhilcoOS"),
                new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "PhilcoOS"),
                new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "PhilcoOS"),
                new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "PhilcoOS")
        };
    }

    private static File parentFor(String name) {
        String lower = name.toLowerCase(Locale.US);
        String type = Environment.DIRECTORY_DOWNLOADS;
        if (lower.matches(".*\\.(mp3|m4a|aac|ogg|wav|flac|opus)$")) type = Environment.DIRECTORY_MUSIC;
        else if (lower.matches(".*\\.(jpg|jpeg|png|webp)$")) type = Environment.DIRECTORY_PICTURES;
        else if (lower.matches(".*\\.(mp4|mkv|mov|3gp)$")) type = Environment.DIRECTORY_MOVIES;
        else if (!lower.matches(".*\\.(txt|json|pdf|zip)$")) return null;
        return new File(Environment.getExternalStoragePublicDirectory(type), "PhilcoOS");
    }

    private static File destinationFor(String kind) {
        if (kind == null) return null;
        String type;
        if ("music".equals(kind)) type = Environment.DIRECTORY_MUSIC;
        else if ("pictures".equals(kind)) type = Environment.DIRECTORY_PICTURES;
        else if ("movies".equals(kind)) type = Environment.DIRECTORY_MOVIES;
        else if ("download".equals(kind)) type = Environment.DIRECTORY_DOWNLOADS;
        else return null;
        return new File(Environment.getExternalStoragePublicDirectory(type), "PhilcoOS");
    }

    private static String sanitize(String raw) {
        if (raw == null || raw.length() == 0) return null;
        String name = new File(raw).getName().replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (name.length() == 0 || name.startsWith(".") || "..".equals(name)) return null;
        return name;
    }

    private static boolean isAllowedMedia(File file) {
        String lower = file.getName().toLowerCase(Locale.US);
        return lower.matches(".*\\.(mp3|m4a|aac|ogg|wav|flac|opus|jpg|jpeg|png|webp|mp4|mkv|mov|3gp|txt|json|pdf|zip)$");
    }

    private static String kindOf(File file) {
        String lower = file.getName().toLowerCase(Locale.US);
        if (lower.matches(".*\\.(mp3|m4a|aac|ogg|wav|flac|opus)$")) return "audio";
        if (lower.matches(".*\\.(jpg|jpeg|png|webp)$")) return "image";
        if (lower.matches(".*\\.(mp4|mkv|mov|3gp)$")) return "video";
        return "other";
    }

    private boolean isDeletable(File file) {
        try {
            if (!file.isFile() || !isAllowedMedia(file)) return false;
            String canonical = file.getCanonicalPath();
            // [fiscal AUDIT-EXTERNO-01] Escopo restrito a subpasta PhilcoOS de cada
            // pasta publica: o mesmo conjunto que transferRoots()/files() mostram na
            // pagina. Antes bastava estar sob Music/Pictures/Downloads/Movies, entao
            // /api/delete e /api/move podiam apagar/mover qualquer midia do usuario nao
            // gerenciada pelo app. Caminhos comparados de forma canonica (sem ..).
            for (File root : transferRoots()) {
                String allowed = root.getCanonicalPath() + File.separator;
                if (canonical.startsWith(allowed)) return true;
            }
            return false;
        } catch (Exception error) {
            return false;
        }
    }

    private static File uniqueFile(File parent, String name) {
        String stem = name;
        String extension = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            stem = name.substring(0, dot);
            extension = name.substring(dot);
        }
        int suffix = 2;
        File candidate;
        do { candidate = new File(parent, stem + " (" + suffix++ + ")" + extension); } while (candidate.exists());
        return candidate;
    }

    private String wifiName() {
        try {
            android.net.wifi.WifiManager wifi = (android.net.wifi.WifiManager)
                    context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wifi == null) return "indisponivel";
            android.net.wifi.WifiInfo info = wifi.getConnectionInfo();
            return info == null || info.getSSID() == null ? "offline" : info.getSSID();
        } catch (Throwable error) {
            return "indisponivel";
        }
    }

    private static String localAddress() {
        try {
            String fallback = null;
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface network = interfaces.nextElement();
                if (network.isLoopback() || !network.isUp()) continue;
                Enumeration<InetAddress> addresses = network.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && !address.isLoopbackAddress()) {
                        if (address.isSiteLocalAddress()) return address.getHostAddress();
                        if (fallback == null) fallback = address.getHostAddress();
                    }
                }
            }
            if (fallback != null) return fallback;
        } catch (Throwable t) { Log.w(TAG, "localAddress nao pode enumerar interfaces de rede", t); }
        return "0.0.0.0";
    }

    /**
     * [vibe AUDIT-EXTERNO-01 H1] Leitura dos headers com prazo TOTAL e soTimeout
     * dinâmico (min(restante, total)): um cliente que manda 1 byte a cada 7,9 s
     * era antes segurado para sempre pelo soTimeout por leitura; agora a conexão
     * cai em no máximo HEADER_TOTAL_MS. SocketTimeoutException fecha a conexão
     * em silêncio (o loop de accept já ignora) para não inundar o log sob ataque.
     */
    private static String readHeaders(InputStream input, Socket socket, long totalMs, boolean idleKeepAlive) throws Exception {
        long deadline = System.currentTimeMillis() + totalMs;
        byte[] bytes = new byte[MAX_HEADER_BYTES];
        int count = 0;
        while (count < bytes.length) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) {
                if (idleKeepAlive && count == 0) return null;
                throw new java.net.SocketTimeoutException("Prazo total dos headers estourado");
            }
            socket.setSoTimeout((int) Math.min(left, totalMs));
            int value;
            try {
                value = input.read();
            } catch (java.net.SocketTimeoutException e) {
                if (idleKeepAlive && count == 0) return null;
                throw e;
            }
            if (value < 0) {
                if (count == 0) return null;
                break;
            }
            bytes[count++] = (byte) value;
            if (count >= 4 && bytes[count - 4] == '\r' && bytes[count - 3] == '\n'
                    && bytes[count - 2] == '\r' && bytes[count - 1] == '\n')
                return new String(bytes, 0, count, "ISO-8859-1");
        }
        throw new IOException("Headers incompletos ou grandes demais");
    }

    private static String headerValue(String[] lines, String wanted) {
        return RemoteCommandHelpers.headerValue(lines, wanted);
    }

    private static long contentLength(String[] lines) {
        return RemoteCommandHelpers.contentLength(lines);
    }

    private static String readBody(InputStream input, String[] lines, Socket socket) throws Exception {
        long length = contentLength(lines);
        if (length <= 0) return "";
        if (length > MAX_FORM_BYTES) throw new IOException("Corpo da requisicao muito grande");
        // Prazo TOTAL (nao so por leitura): 1 byte a cada 7,9s nao pode segurar a thread.
        long deadline = System.currentTimeMillis() + 10000L;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        long remaining = length;
        byte[] buffer = new byte[4096];
        while (remaining > 0) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) throw new java.net.SocketTimeoutException("Prazo total do corpo estourado");
            socket.setSoTimeout((int) Math.min(left, 8000L));
            int read = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
            if (read < 0) break;
            bytes.write(buffer, 0, read);
            remaining -= read;
        }
        return new String(bytes.toByteArray(), "UTF-8");
    }

    private static Map<String, String> parseForm(String body) {
        return RemoteCommandHelpers.parseForm(body);
    }

    private static String[] splitList(String value) {
        return RemoteCommandHelpers.splitList(value);
    }

    private static int parseInt(String value, int fallback) {
        return RemoteCommandHelpers.parseInt(value, fallback);
    }

    private static long parseLong(String value, long fallback) {
        return RemoteCommandHelpers.parseLong(value, fallback);
    }

    private static String text(String value, String fallback) {
        return RemoteCommandHelpers.text(value, fallback);
    }

    private static JSONObject ok() throws Exception {
        return RemoteCommandHelpers.ok();
    }

    private static JSONObject powerResult(String action, String method) throws Exception {
        JSONObject out = ok();
        out.put("action", action);
        out.put("method", method);
        return out;
    }

    private static JSONObject jsonError(String message) {
        return RemoteCommandHelpers.jsonError(message);
    }

    private static void respond(OutputStream output, int code, String reason, JSONObject body) throws Exception {
        respond(output, code, reason, body.toString(), "application/json; charset=utf-8");
    }

    private static void respond(OutputStream output, int code, String reason, String body) throws Exception {
        respond(output, code, reason, body, "application/json; charset=utf-8");
    }

    private static void respond(OutputStream output, int code, String reason, String body, String type) throws Exception {
        respond(output, code, reason, body, type, false);
    }

    private static void respond(OutputStream output, int code, String reason, String body, String type, boolean keepAlive) throws Exception {
        byte[] bytes = body.getBytes("UTF-8");
        byte[] hdr = ("HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: " + type
                + "\r\nContent-Length: " + bytes.length
                + "\r\nConnection: " + (keepAlive ? "keep-alive\r\nKeep-Alive: timeout=15, max=40" : "close")
                + "\r\nCache-Control: no-store\r\n\r\n").getBytes("ISO-8859-1");
        byte[] packet = new byte[hdr.length + bytes.length];
        System.arraycopy(hdr, 0, packet, 0, hdr.length);
        System.arraycopy(bytes, 0, packet, hdr.length, bytes.length);
        output.write(packet);
        output.flush();
    }

    private static String page() {
        return "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<title>PhilcoOS - Central Remota</title><style>"
                + "*{box-sizing:border-box}html{scroll-behavior:smooth}body{margin:0;background:#0b0e15;color:#f5efe3;font:17px/1.45 sans-serif}"
                + ".wrap{max-width:860px;margin:0 auto;padding:18px 14px 40px}"
                + "h1{font-size:24px;margin:0 0 4px;color:#e8c878;letter-spacing:.06em}"
                + ".sub{color:#9aa7ba;font-size:14px;margin-bottom:16px}"
                + "#menu{position:sticky;top:0;z-index:9;display:grid;grid-template-columns:repeat(5,1fr);gap:6px;"
                + "background:rgba(11,14,21,.96);border-bottom:2px solid #3b3423;padding:10px 0;margin:0 -14px 18px;padding-left:14px;padding-right:14px}"
                + "#menu a{display:block;text-align:center;background:#232837;color:#e8c878;border:1px solid #5c5033;"
                + "border-radius:12px;padding:13px 4px;font-weight:bold;font-size:15px;letter-spacing:.04em;text-decoration:none}"
                + "#menu a:active{background:#e2c16f;color:#211b12}"
                + "section{scroll-margin-top:74px;margin-bottom:22px}"
                + "h2{font-size:20px;margin:0 0 12px;color:#f5efe3;text-transform:uppercase;letter-spacing:.09em;"
                + "border-left:6px solid #e2c16f;padding-left:12px}"
                + "h3{font-size:14px;margin:14px 0 8px;color:#e8c878;text-transform:uppercase;letter-spacing:.08em}"
                + ".card{background:#171b22;border:1px solid #3b3423;border-radius:16px;padding:18px;margin-bottom:14px}"
                + ".row{display:flex;gap:10px;align-items:center;flex-wrap:wrap}"
                + "button,input,select{font:inherit}button{background:#e2c16f;color:#211b12;border:0;border-radius:12px;"
                + "padding:13px 18px;font-weight:bold;font-size:16px;cursor:pointer;min-height:48px}"
                + "button.sec{background:#2b3039;color:#e8c878;border:1px solid #5c5033}button.danger{background:#3a2323;color:#ffb0a5;border:1px solid #7a3b36}"
                + "#pad{display:grid;grid-template-columns:repeat(3,1fr);gap:10px;max-width:360px;margin:4px auto 0}"
                + "#pad button{min-height:58px;font-size:18px}.padok{background:#2e5339;color:#fff;border:1px solid #4c8a5e;font-size:20px}"
                + "input,select{background:#222832;color:#f5efe3;border:1px solid #4a505c;border-radius:10px;padding:12px}"
                + "input[type=range]{width:100%;height:14px;padding:0;border-radius:999px;-webkit-appearance:none;"
                + "background:#3a4150;background-image:linear-gradient(#e2c16f,#e2c16f);background-repeat:no-repeat;"
                + "background-size:var(--fill,0%) 100%}"
                + "input[type=range]::-webkit-slider-thumb{-webkit-appearance:none;width:24px;height:24px;border-radius:50%;"
                + "background:#e2c16f;border:0}label{display:block;font-size:14px;color:#9aa7ba;margin:10px 0 4px}"
                + ".hidden{display:none}.pill{display:inline-block;background:#242a34;border-radius:999px;padding:4px 12px;"
                + "font-size:13px;color:#cbd5e3}.bar{height:8px;background:#242a34;border-radius:8px;overflow:hidden;margin:5px 0 12px}"
                + ".bar>i{display:block;height:100%;background:#e2c16f}.item{display:flex;gap:10px;align-items:center;"
                + "padding:11px 4px;border-bottom:1px solid #2a303a}.item:last-child{border:0}.item div{flex:1;min-width:0}"
                + ".item b{display:block;font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}"
                + ".item small{color:#9aa7ba;font-size:12px}.play{padding:9px 13px;font-size:14px}"
                + "#status{font-size:14px;color:#9aa7ba;min-height:22px;margin:10px 0}"
                + ".warn{color:#e8b26f;font-size:13px;margin-top:10px}.list{max-height:320px;overflow:auto}"
                + "</style></head><body><div class='wrap'>"
                + "<h1>PHILCOOS / CENTRAL REMOTA</h1><div class='sub'>Controle da TV na rede local</div>"
                + "<div id='login' class='card'><h2>Conectar</h2>"
                + "<p>Digite o codigo de 6 digitos mostrado na TV.</p>"
                + "<input id='pin' inputmode='numeric' maxlength='6' placeholder='Codigo da TV' style='width:100%;font-size:20px'>"
                + "<div id='loginErr' style='color:#ff9a8f;font-size:14px;min-height:18px;margin-top:8px'></div>"
                + "<div class='row' style='margin-top:4px'><button onclick='login()'>Conectar</button></div></div>"
                + "<div id='app' class='hidden'>"
                + "<nav id='menu'><a href='#sec-controle'>CONTROLE</a><a href='#sec-musicas'>MUSICAS</a>"
                + "<a href='#sec-arquivos'>ARQUIVOS</a><a href='#sec-speaker'>SPEAKER</a><a href='#sec-energia'>ENERGIA</a></nav>"
                + "<section id='sec-controle'>"
                + "<h2>Controle da TV</h2>"
                + "<div class='card'><div class='row'><span style='font-weight:bold;font-size:18px;flex:1'>Agora</span>"
                + "<span id='badge' class='pill'>conectado</span></div>"
                + "<label>Volume da TV <span id='volLabel'></span></label>"
                + "<input id='vol' type='range' min='0' max='100'>"
                + "<div class='row' style='margin-top:12px'><button id='mute' class='sec'>Mudo</button>"
                + "<button class='sec' onclick='playback(\"previous\")'>Anterior</button>"
                + "<button class='sec' onclick='playback(\"pause\")'>Pausar</button>"
                + "<button class='sec' onclick='playback(\"resume\")'>Retomar</button>"
                + "<button class='sec' onclick='playback(\"next\")'>Proxima</button></div>"
                + "<div class='row' style='margin-top:10px'>"
                + "<button class='sec' onclick='seek(-30000)'>-30s</button>"
                + "<button class='sec' onclick='seek(-10000)'>-10s</button>"
                + "<button class='sec' onclick='seek(-5000)'>-5s</button>"
                + "<button class='sec' onclick='seek(5000)'>+5s</button>"
                + "<button class='sec' onclick='seek(10000)'>+10s</button>"
                + "<button class='sec' onclick='seek(30000)'>+30s</button></div>"
                + "<div id='now' class='sub' style='margin:12px 0 0'></div></div>"
                + "<div class='card'><div class='row'><span style='font-weight:bold;font-size:18px;flex:1'>Navegacao</span>"
                + "<span class='pill'>D-pad</span></div>"
                + "<div id='pad'>"
                + "<span></span><button class='sec' onclick='nav(\"up\")'>&#9650;</button><span></span>"
                + "<button class='sec' onclick='nav(\"left\")'>&#9664;</button>"
                + "<button class='padok' onclick='nav(\"ok\")'>OK</button>"
                + "<button class='sec' onclick='nav(\"right\")'>&#9654;</button>"
                + "<span></span><button class='sec' onclick='nav(\"down\")'>&#9660;</button><span></span>"
                + "<span></span><button class='sec' onclick='nav(\"back\")'>Voltar</button><span></span>"
                + "</div>"
                + "<div class='sub' style='text-align:center'>Move o foco na TV como as setas do controle.</div></div>"
                + "</section>"
                + "<section id='sec-musicas'>"
                + "<h2>Musicas</h2>"
                + "<div class='card'><div id='tracks' class='list'></div>"
                + "<div class='row' style='margin-top:12px'><button onclick='playSelected()'>Tocar selecionada</button>"
                + "<button class='danger' onclick='deleteSelected(\"tracks\")'>Excluir selecionadas</button></div></div>"
                + "<h3>Armazenamento da TV</h3>"
                + "<div class='card'><div id='storage'></div></div>"
                + "</section>"
                + "<section id='sec-arquivos'>"
                + "<h2>Arquivos na TV</h2>"
                + "<div class='card'>"
                + "<label>Enviar varios arquivos do celular</label>"
                + "<input id='upload' type='file' multiple>"
                + "<div id='files' class='list' style='margin-top:12px'></div>"
                + "<div class='row' style='margin-top:12px'><select id='dest'>"
                + "<option value='music'>Mover para Musica</option><option value='pictures'>Mover para Fotos</option>"
                + "<option value='movies'>Mover para Videos</option><option value='download'>Mover para Downloads</option>"
                + "</select><button onclick='moveSelected()'>Mover</button>"
                + "<button class='danger' onclick='deleteSelected(\"files\")'>Excluir selecionados</button></div></div>"
                + "</section>"
                + "<section id='sec-speaker'>"
                + "<h2>Rede de Speakers</h2>"
                + "<div class='card'><div class='row'><span style='font-weight:bold;font-size:18px;flex:1'>Speaker deste aparelho</span>"
                + "<span id='spkBadge' class='pill'>desligado</span></div>"
                + "<div class='sub' style='margin:8px 0 12px'>A musica tocada na TV toca tambem neste aparelho em sincronia pela rede Wi-Fi.</div>"
                + "<div class='row'><input id='spkName' maxlength='24' placeholder='Nome deste speaker' style='flex:1;min-width:140px'>"
                + "<button id='spkBtn' onclick='toggleSpeaker()'>Ligar Speaker</button></div>"
                + "<label>Volume deste aparelho <span id='spkVolLbl'>100%</span></label>"
                + "<input id='spkVol' type='range' min='0' max='100' value='100'>"
                + "<label>Atraso manual <span id='spkDelayLbl'>0 ms</span></label>"
                + "<input id='spkDelay' type='range' min='-3000' max='3000' step='25' value='0'>"
                + "<div class='row' style='margin-top:10px'>"
                + "<button class='sec' onclick='nudgeDelay(-500)'>-500</button>"
                + "<button class='sec' onclick='nudgeDelay(-100)'>-100</button>"
                + "<button class='sec' onclick='setDelay(0)'>0</button>"
                + "<button class='sec' onclick='nudgeDelay(100)'>+100</button>"
                + "<button class='sec' onclick='nudgeDelay(500)'>+500</button></div>"
                + "<div class='sub' style='margin-top:4px'>Negativo adianta este aparelho; positivo atrasa. Ate +/-3 s.</div>"
                + "<div class='row' style='margin-top:10px'>"
                + "<button class='sec' id='spkAutoBtn' onclick='toggleAuto()'>Sincronia automatica: ligada</button>"
                + "<button class='sec' id='spkCalBtn' onclick='calibrateSpeaker()'>Recalibrar</button></div>"
                + "<div class='sub' style='margin-top:4px'>Automatica: busca o atraso sozinha (seek acima de 300 ms, ajuste fino abaixo disso).</div>"
                + "<h3>Equalizador deste speaker</h3>"
                + "<div class='row'><select id='eqPreset' style='flex:1'>"
                + "<option value='flat'>Plano</option><option value='filmes'>Filmes</option><option value='musica'>Musica</option>"
                + "<option value='voz'>Voz</option><option value='grave'>Grave</option><option value='agudo'>Agudo</option></select>"
                + "<button class='sec' onclick='applyEqPreset()'>Aplicar</button></div>"
                + "<div id='eqBands'></div><div id='eqHint' class='sub' style='margin-top:4px'>Ajuste ao vivo neste aparelho. O EQ da TV continua no painel da TV.</div>"
                + "<div id='spkPeers' class='sub' style='margin:12px 0 0'></div>"
                + "<audio id='spkAudio' preload='auto' playsinline style='display:none'></audio></div>"
                + "</section>"
                + "<section id='sec-energia'>"
                + "<h2>Energia</h2>"
                + "<div class='card'><div class='row'>"
                + "<button class='sec' onclick='power(\"standby\")'>Standby</button>"
                + "<button class='sec' onclick='power(\"reboot\")'>Reiniciar</button>"
                + "<button class='danger' onclick='power(\"shutdown\")'>Desligar</button></div>"
                + "<div class='warn'>Desligar usa acesso root da TV. Se o firmware recusar, use o botao fisico.</div></div>"
                + "</section>"
                + "<div id='status'></div><button class='sec' onclick='logout()'>Sair</button></div></div>"
                + "<script>"
                + "var pin=localStorage.getItem('philcoRemotePin')||'';"
                + "var sess=localStorage.getItem('philcoRemoteSess')||'';var netFails=0;var volBusy=false;"
                + "function status(m){document.getElementById('status').textContent=m||'';}"
                + "function loginMsg(m){document.getElementById('loginErr').textContent=m||'';}"
                + "function showLogin(m){if(typeof stopSpeaker==='function')stopSpeaker(false);localStorage.removeItem('philcoRemotePin');"
                + "localStorage.removeItem('philcoRemoteSess');pin='';sess='';netFails=0;volBusy=false;"
                + "document.getElementById('app').classList.add('hidden');"
                + "document.getElementById('login').classList.remove('hidden');loginMsg(m);}"
                + "function hdr(){return {'X-Philco-Pin':pin};}"
                + "async function ping(){var r=await fetch('/api/ping?_='+Date.now(),{cache:'no-store'});"
                + "return await r.json();}"
                + "async function req(path,opt){opt=opt||{};opt.headers=Object.assign(hdr(),opt.headers||{});"
                + "var r=await fetch(path,opt);var j=await r.json();"
                + "if(r.status===401){showLogin('Codigo incorreto ou expirado. Confira o codigo na TV.');"
                + "throw new Error('auth');}"
                + "if(r.status===429){showLogin(j.error||'Muitas tentativas. Aguarde 1 minuto.');"
                + "throw new Error('locked');}"
                + "netFails=0;if(!j.ok)throw new Error(j.error||'Falha');return j;}"
                + "async function login(){var v=document.getElementById('pin').value.trim();"
                + "if(v.length!==6){loginMsg('Digite os 6 digitos mostrados na TV.');return;}"
                + "loginMsg('Conectando...');var info;try{info=await ping();}"
                + "catch(e){loginMsg('Servidor desligado ou inacessivel. Ative a Central Remota na TV.');return;}"
                + "pin=v;sess=info.session||'';localStorage.setItem('philcoRemotePin',v);"
                + "localStorage.setItem('philcoRemoteSess',sess);loginMsg('');start();}"
                + "function logout(){stopSpeaker(true);localStorage.removeItem('philcoRemotePin');"
                + "localStorage.removeItem('philcoRemoteSess');pin='';sess='';"
                + "document.getElementById('pin').value='';document.getElementById('app').classList.add('hidden');"
                + "document.getElementById('login').classList.remove('hidden');loginMsg('');}"
                + "var spkId=localStorage.getItem('philcoSpeakerId')||('sp_'+Math.random().toString(36).slice(2,10));"
                + "localStorage.setItem('philcoSpeakerId',spkId);"
                + "var defSpkName=/Android/i.test(navigator.userAgent)?'Celular':(/iPhone|iPad/i.test(navigator.userAgent)?'iPhone':'Navegador');"
                + "var spkNameEl=document.getElementById('spkName');spkNameEl.value=localStorage.getItem('philcoSpeakerName')||defSpkName;"
                + "spkNameEl.addEventListener('change',function(){localStorage.setItem('philcoSpeakerName',spkNameEl.value.trim()||defSpkName);});"
                + "var spkAudio=document.getElementById('spkAudio');var spkOn=false;var spkTimer=null;"
                + "var spkTrack='';var spkTrackGen=-1;var spkSrc='';var spkDrift=0;"
                + "var spkDelay=parseInt(localStorage.getItem('philcoSpeakerDelay')||'0',10)||0;if(!isFinite(spkDelay))spkDelay=0;spkDelay=Math.max(-3000,Math.min(3000,spkDelay));"
                + "var spkAuto=true;try{spkAuto=localStorage.getItem('philcoSpkAuto')!=='0';}catch(e){}"
                + "try{localStorage.removeItem('philcoSpkMode');localStorage.removeItem('philcoSpkGain');}catch(e){}"
                + "var spkClk={ring:[],samples:[],bestRtt:null,offset:0,init:false,stable:false,stableTicks:0,lastOffset:0};"
                + "var spkCtl={hist:[],errEwma:0,ewmaInit:false};var spkStallUntil=0;var spkBadgeHold=0;var spkLastPos=-1;var spkSettleUntil=0;var spkFastUntil=0;var spkCtx=null;var spkCalBusy=false;var spkRate=1;"
                + "var spkVol=parseInt(localStorage.getItem('philcoSpeakerVol')||'100',10);if(isNaN(spkVol))spkVol=100;"
                + "var spkVolEl=document.getElementById('spkVol');var spkDelEl=document.getElementById('spkDelay');"
                + "function paintRange(el,pct){el.style.setProperty('--fill',pct+'%');}"
                + "function applySpkVol(v){spkVol=Math.max(0,Math.min(100,v));spkAudio.volume=spkEq?1:spkVol/100;if(spkEq)spkEq.master.gain.value=spkVol/100;spkVolEl.value=spkVol;"
                + "paintRange(spkVolEl,spkVol);document.getElementById('spkVolLbl').textContent=spkVol+'%';localStorage.setItem('philcoSpeakerVol',spkVol);}"
                + "function setDelay(ms){spkDelay=Math.max(-3000,Math.min(3000,ms));spkDelEl.value=spkDelay;"
                + "paintRange(spkDelEl,Math.round((spkDelay+3000)/60));document.getElementById('spkDelayLbl').textContent=(spkDelay>0?'+':'')+spkDelay+' ms';"
                + "localStorage.setItem('philcoSpeakerDelay',spkDelay);}"
                + "function nudgeDelay(d){setDelay(spkDelay+d);retargetAudio();}"
                + "spkVolEl.addEventListener('input',function(){applySpkVol(+spkVolEl.value);});"
                + "spkDelEl.addEventListener('input',function(){setDelay(+spkDelEl.value);});"
                + "spkDelEl.addEventListener('change',function(){retargetAudio();});"
                + "applySpkVol(spkVol);setDelay(spkDelay);"
                + "/*PURE-SYNC-BEGIN nucleo testavel em node. Sem DOM/fetch. Seek acima de 300 ms; rate +/-1,2% abaixo disso; sem integrador.*/"
                + "function spkClamp(v,lo,hi){return v<lo?lo:(v>hi?hi:v);}"
                + "function spkMedian(a){var b=a.slice().sort(function(x,y){return x-y;});var n=b.length;if(!n)return 0;return n%2?b[(n-1)>>1]:(b[n/2-1]+b[n/2])/2;}"
                + "function spkQuant10(v){return Math.round(v/10)*10;}"
                + "function spkBadgeMs(d){if(Math.abs(d)<=25)return 0;return spkQuant10(d);}"
                + "function spkSyncParams(){return{rttMaxMs:300,ewmaAlpha:0.15,maxRate:0.012,kp:0.012/90,hardSeekMs:300,deadbandMs:20,ringMax:20};}"
                + "function spkClockUpdate(st,smp,rtt,now,params){"
                + "if(!(rtt>=0)||rtt>params.rttMaxMs)return st;"
                + "st.ring.push(rtt);if(st.ring.length>params.ringMax)st.ring.shift();"
                + "st.bestRtt=Math.min.apply(null,st.ring);"
                + "if(rtt>st.bestRtt*1.5+20)return st;"
                + "if(st.init&&Math.abs(smp-st.offset)>1500){st.samples=[];st.init=false;}"
                + "st.samples.push(smp);if(st.samples.length>5)st.samples.shift();"
                + "var med=spkMedian(st.samples);"
                + "if(!st.init){st.offset=Math.round(med);st.init=true;}"
                + "else{var a=params.ewmaAlpha;st.offset=Math.round(st.offset*(1-a)+med*a);}"
                + "var d=Math.abs(st.offset-st.lastOffset);st.lastOffset=st.offset;"
                + "st.stableTicks=d<2?st.stableTicks+1:0;st.stable=st.stableTicks>=5;"
                + "return st;}"
                + "function targetSecCore(s,nowMs,offsetMs,delayTotalMs){"
                + "var srvNow=nowMs+offsetMs;"
                + "var adv=s.status==='PLAYING'?Math.max(0,srvNow-s.snapshotMs):0;"
                + "var ms=s.positionMs+adv+delayTotalMs;"
                + "if(ms<0)ms=0;if(s.durationMs>0&&ms>s.durationMs)ms=s.durationMs;"
                + "return ms/1000;}"
                + "function spkStep(st,errMs,params,stalled,readyOk){"
                + "errMs=+errMs||0;st.hist.push(errMs);if(st.hist.length>5)st.hist.shift();"
                + "var d=spkMedian(st.hist);"
                + "if(!st.ewmaInit){st.errEwma=d;st.ewmaInit=true;}else{st.errEwma=st.errEwma+0.5*(d-st.errEwma);}"
                + "var e=Math.round(st.errEwma);"
                + "var out={drift:e,action:'none',rate:1};"
                + "if(stalled||!readyOk||params.auto!==true)return out;"
                + "var ad=Math.abs(e);"
                + "if(ad>=params.hardSeekMs){out.action='seek';return out;}"
                + "if(ad>=params.deadbandMs){out.action='rate';out.rate=1+spkClamp(params.kp*e,-params.maxRate,params.maxRate);}"
                + "return out;}"
                + "function spkResetWindow(st){return{hist:[],errEwma:0,ewmaInit:false};}"
                + "function spkNextPollMs(status,fastUntilMs,nowMs,clkStable){if(status==='PREPARING'||nowMs<fastUntilMs||!clkStable)return 300;if(status==='PLAYING')return 450;return 900;}"
                + "/*PURE-SYNC-END*/"
                + "function spkNowMs(){return (typeof performance!=='undefined'&&performance.now)?performance.now():Date.now();}"
                + "function spkParams(){var p=spkSyncParams();p.auto=spkAuto;return p;}"
                + "function retargetAudio(){var s=lastSyncPayload;if(!s||!spkSrc||!spkAudio)return;var exp=targetSecFrom(s);try{if(spkAudio.readyState>=1&&Math.abs(spkAudio.currentTime-exp)>0.03){spkAudio.currentTime=exp;spkStallUntil=spkNowMs()+500;}}catch(e){}}"
                + "function noteSpkStall(){spkStallUntil=spkNowMs()+900;}"
                + "function toggleAuto(){spkAuto=!spkAuto;try{localStorage.setItem('philcoSpkAuto',spkAuto?'1':'0');}catch(e){}"
                + "if(!spkAuto){spkAudio.playbackRate=1;spkRate=1;}"
                + "paintAuto();}"
                + "function paintAuto(){var b=document.getElementById('spkAutoBtn');if(!b)return;b.textContent='Sincronia automatica: '+(spkAuto?'ligada':'desligada');b.style.background=spkAuto?'#2e5339':'';}"
                + "paintAuto();"
                + "var eqFreqs=[60,170,350,1000,3500,10000,16000];"
                + "var eqFreqNames=['60 Hz','170 Hz','350 Hz','1 kHz','3,5 kHz','10 kHz','16 kHz'];"
                + "var eqPresets={flat:[0,0,0,0,0,0,0],filmes:[4,3,1,0,2,3,2],musica:[3,2,1,0,2,3,3],voz:[-3,-2,0,3,4,2,0],grave:[6,5,3,1,0,0,-1],agudo:[-2,-1,0,1,3,5,6]};"
                + "var spkEqGains=[0,0,0,0,0,0,0];try{var eqs=JSON.parse(localStorage.getItem('philcoSpkEq')||'');if(eqs&&eqs.length===7)spkEqGains=eqs.map(function(v){return spkClamp(Math.round(v),-12,12);});}catch(e){}"
                + "var spkEq=null;var spkEqTried=false;"
                + "function ensureEq(){if(spkEq||spkEqTried)return spkEq;spkEqTried=true;try{var Ctx=window.AudioContext||window.webkitAudioContext;if(!Ctx)return null;var ctx=spkCtx||new Ctx();spkCtx=ctx;if(ctx.state==='suspended')ctx.resume();var src=ctx.createMediaElementSource(spkAudio);var prev=src;var filters=[];for(var i=0;i<eqFreqs.length;i++){var f=ctx.createBiquadFilter();f.type='peaking';f.frequency.value=eqFreqs[i];f.Q.value=1;f.gain.value=spkEqGains[i];prev.connect(f);prev=f;filters.push(f);}var master=ctx.createGain();master.gain.value=spkVol/100;prev.connect(master);master.connect(ctx.destination);spkAudio.volume=1;spkEq={ctx:ctx,filters:filters,master:master};}catch(err){spkEq=null;spkEqTried=false;var h=document.getElementById('eqHint');if(h)h.textContent='EQ indisponivel neste navegador; o audio continua normal.';}return spkEq;}"
                + "function paintEq(){var box=document.getElementById('eqBands');if(!box)return;box.innerHTML='';for(var i=0;i<eqFreqs.length;i++){var l=document.createElement('label');l.textContent=eqFreqNames[i]+' ';var v=document.createElement('span');v.id='eqv'+i;v.textContent=spkEqGains[i]+' dB';l.appendChild(v);box.appendChild(l);var r=document.createElement('input');r.type='range';r.min=-12;r.max=12;r.step=1;r.value=spkEqGains[i];r.setAttribute('data-band',i);r.style.setProperty('--fill',Math.round((spkEqGains[i]+12)/24*100)+'%');r.oninput=function(){var v=+this.value;setEqBand(+this.getAttribute('data-band'),v);this.style.setProperty('--fill',Math.round((v+12)/24*100)+'%');};box.appendChild(r);}}"
                + "function setEqBand(i,v){spkEqGains[i]=spkClamp(Math.round(+v||0),-12,12);var e=ensureEq();if(e)e.filters[i].gain.value=spkEqGains[i];var l=document.getElementById('eqv'+i);if(l)l.textContent=spkEqGains[i]+' dB';try{localStorage.setItem('philcoSpkEq',JSON.stringify(spkEqGains));}catch(e2){}}"
                + "function applyEqPreset(){var k=document.getElementById('eqPreset').value;var p=eqPresets[k]||eqPresets.flat;for(var i=0;i<7;i++)spkEqGains[i]=p[i];paintEq();var e=ensureEq();if(e)for(var j=0;j<7;j++)e.filters[j].gain.value=spkEqGains[j];try{localStorage.setItem('philcoSpkEq',JSON.stringify(spkEqGains));}catch(e2){}}"
                + "paintEq();"
                + "function setSpkBadge(t){document.getElementById('spkBadge').textContent=t;}"
                + "document.getElementById('spkBadge').style.cursor='pointer';document.getElementById('spkBadge').addEventListener('click',function(){if(spkOn&&spkAudio.paused)spkAudio.play().catch(function(){setSpkBadge('toque de novo para liberar audio');});});"
                + "function renderPeers(s){var a=s.speakers||[];var txt=a.length?('Rede ativa: TV + '+a.map(function(p){return esc(p.name);}).join(' + ')):'Rede: somente TV';document.getElementById('spkPeers').innerHTML=txt;}"
                + "function targetSecFrom(s){return targetSecCore(s,Date.now(),spkClk.offset,spkDelay+spkOutLatencyMs());}"
                + "function spkOutLatencyMs(){try{var c=spkCtx;if(!c)return 0;var l=(typeof c.outputLatency==='number'&&c.outputLatency>0)?c.outputLatency:(typeof c.baseLatency==='number'?c.baseLatency:0);return Math.max(0,Math.min(400,Math.round(l*1000)));}catch(e){return 0;}}"
                + "var lastSyncPayload=null;"
                + "spkAudio.addEventListener('canplay',function(){if(!spkOn||!lastSyncPayload)return;var s=lastSyncPayload;"
                + "if(s.trackId!==spkTrack)return;var t=targetSecFrom(s);"
                + "if(Math.abs(spkAudio.currentTime-t)>0.035)try{spkAudio.currentTime=t;}catch(e){}"
                + "if(s.status==='PLAYING'&&spkAudio.paused){spkAudio.playbackRate=1;spkAudio.play().catch(function(){setSpkBadge('toque para liberar audio');});}});"
                + "spkAudio.addEventListener('waiting',noteSpkStall);spkAudio.addEventListener('stalled',noteSpkStall);"
                + "spkAudio.addEventListener('seeking',function(){spkStallUntil=spkNowMs()+500;});spkAudio.addEventListener('seeked',function(){spkStallUntil=spkNowMs()+250;});"
                + "spkAudio.addEventListener('ended',noteSpkStall);spkAudio.addEventListener('pause',noteSpkStall);"
                + "async function burstClockSync(n){if(!spkOn||spkCalBusy)return null;spkCalBusy=true;var last=null;"
                + "try{var nm=encodeURIComponent((spkNameEl.value||'').trim()||defSpkName);"
                + "for(var i=0;i<(n||4)&&spkOn;i++){var t0=spkNowMs();"
                + "var s=await req('/api/sync?sid='+encodeURIComponent(spkId)+'&name='+nm+'&drift='+spkDrift);"
                + "var t1=spkNowMs();var rtt=t1-t0;lastSyncPayload=s;last=s;"
                + "var smp=s.serverTimeMs-Date.now()+rtt/2;spkClk=spkClockUpdate(spkClk,smp,rtt,Date.now(),spkParams());}"
                + "}catch(e){if(e&&(e.message==='auth'||e.message==='locked'))stopSpeaker(false);}finally{spkCalBusy=false;}return last;}"
                + "document.addEventListener('visibilitychange',function(){if(document.hidden){spkStallUntil=spkNowMs()+3.6e6;if(spkTimer){clearTimeout(spkTimer);spkTimer=null;}}"
                + "else if(spkOn){spkClk={ring:[],samples:[],bestRtt:null,offset:0,init:false,stable:false,stableTicks:0,lastOffset:0};spkCtl=spkResetWindow(spkCtl);spkRate=1;spkFastUntil=spkNowMs()+4000;spkStallUntil=spkNowMs()+400;if(!spkTimer)burstClockSync(4).then(function(){if(spkOn&&!spkTimer)syncTick();});}});"
                + "window.addEventListener('pagehide',function(){if(spkOn&&pin)try{fetch('/api/sync?sid='+encodeURIComponent(spkId)+'&off=1',{headers:hdr(),keepalive:true});}catch(e){}});"
                + "async function syncTick(){if(!spkOn)return;var pollMs=950;if(spkCalBusy){spkTimer=setTimeout(syncTick,150);return;}"
                + "var t0=spkNowMs();"
                + "try{var nm=encodeURIComponent((spkNameEl.value||'').trim()||defSpkName);"
                + "var s=await req('/api/sync?sid='+encodeURIComponent(spkId)+'&name='+nm+'&drift='+spkDrift);"
                + "var t1=spkNowMs();var rtt=t1-t0;lastSyncPayload=s;var smp=s.serverTimeMs-Date.now()+rtt/2;spkClk=spkClockUpdate(spkClk,smp,rtt,Date.now(),spkParams());"
                + "var trackChanged=(s.trackId!==spkTrack);var genChanged=(typeof s.trackGen==='number'&&spkTrackGen>=0&&s.trackGen!==spkTrackGen);"
                + "var posJump=(spkLastPos>=0&&!trackChanged&&s.status==='PLAYING'&&Math.abs(s.positionMs-spkLastPos)>4000);"
                + "spkLastPos=s.positionMs;var nowMs=spkNowMs();"
                + "renderPeers(s);document.getElementById('now').textContent=s.title?('Tocando: '+s.title+' - '+s.status):('Nenhuma faixa - '+s.status);"
                + "if(trackChanged){spkTrack=s.trackId;spkTrackGen=(typeof s.trackGen==='number'?s.trackGen:-1);spkSrc=s.streamPath||'';"
                + "spkCtl=spkResetWindow(spkCtl);spkDrift=0;spkRate=1;spkFastUntil=nowMs+4500;spkSettleUntil=nowMs+900;spkStallUntil=nowMs+700;"
                + "if(!spkSrc){spkAudio.pause();spkAudio.removeAttribute('src');spkAudio.load();setSpkBadge('aguardando musica');}"
                + "else{spkAudio.src=spkSrc;spkAudio.load();ensureEq();setSpkBadge(s.status==='PREPARING'?'pre-carregando faixa...':'carregando faixa...');}}"
                + "else if((genChanged||posJump)&&spkSrc){spkTrackGen=(typeof s.trackGen==='number'?s.trackGen:spkTrackGen);"
                + "spkCtl=spkResetWindow(spkCtl);spkDrift=0;spkRate=1;spkFastUntil=nowMs+4000;spkSettleUntil=nowMs+900;"
                + "var jExp=targetSecFrom(s);spkAudio.playbackRate=1;if(spkAudio.readyState>=1)try{spkAudio.currentTime=jExp;}catch(e){}"
                + "if(s.status==='PLAYING'&&spkAudio.paused&&spkAudio.readyState>=2)spkAudio.play().catch(function(){setSpkBadge('toque para liberar audio');});"
                + "setSpkBadge('ressincronizando...');}"
                + "else if(spkSrc&&s.status==='PLAYING'){if(typeof s.trackGen==='number')spkTrackGen=s.trackGen;var exp=targetSecFrom(s);"
                + "if(spkAudio.paused&&spkAudio.readyState>=2){try{if(Math.abs(spkAudio.currentTime-exp)>0.035)spkAudio.currentTime=exp;}catch(e){}spkAudio.playbackRate=1;spkAudio.play().catch(function(){setSpkBadge('toque para liberar audio');});}"
                + "else if(!spkAudio.paused){var stalled=nowMs<spkStallUntil||nowMs<spkSettleUntil;var readyOk=spkAudio.readyState>=3&&!document.hidden;"
                + "if(stalled||!readyOk){spkAudio.playbackRate=1;spkRate=1;if(nowMs-spkBadgeHold>1200){spkBadgeHold=nowMs;setSpkBadge(readyOk?'estabilizando...':'bufferizando...');}}"
                + "else{var r=spkStep(spkCtl,(exp-spkAudio.currentTime)*1000,spkParams(),false,true);spkDrift=r.drift;"
                + "if(r.action==='seek'){spkAudio.playbackRate=1;spkRate=1;spkSettleUntil=nowMs+600;spkCtl=spkResetWindow(spkCtl);try{spkAudio.currentTime=exp;}catch(e){}}"
                + "else{spkRate=r.rate;spkAudio.playbackRate=r.rate;}"
                + "if(r.action!=='none'||nowMs-spkBadgeHold>3000){spkBadgeHold=nowMs;"
                + "var dTxt=(r.drift>0?'+':'')+spkBadgeMs(r.drift)+' ms';var rTxt=(spkRate===1?'':' · '+(spkRate>1?'+':'-')+Math.round(Math.abs(spkRate-1)*1000)/10+'%');"
                + "setSpkBadge('em sincronia ('+dTxt+rTxt+')');}}}}"
                + "else if(spkSrc){if(typeof s.trackGen==='number')spkTrackGen=s.trackGen;if(!spkAudio.paused){spkAudio.pause();spkAudio.playbackRate=1;spkRate=1;spkCtl=spkResetWindow(spkCtl);}"
                + "var pExp=targetSecFrom(s);if((s.status==='PAUSED'||s.status==='PREPARING')&&spkAudio.readyState>=1&&Math.abs(spkAudio.currentTime-pExp)>0.05)try{spkAudio.currentTime=pExp;}catch(e){}"
                + "setSpkBadge(s.status==='PREPARING'?(spkAudio.readyState>=2?'pre-carregado':'pre-carregando...'):(s.status==='PAUSED'?'pausado com a TV':'aguardando play'));}"
                + "pollMs=spkNextPollMs(s.status,spkFastUntil,nowMs,spkClk.stable);"
                + "}catch(e){if(e&&(e.message==='auth'||e.message==='locked'))stopSpeaker(false);}"
                + "if(spkOn&&!document.hidden)spkTimer=setTimeout(syncTick,pollMs);}"
                + "function startSpeaker(){if(spkOn)return;spkOn=true;spkTrack='';spkTrackGen=-1;spkSrc='';spkDrift=0;spkLastPos=-1;"
                + "spkClk={ring:[],samples:[],bestRtt:null,offset:0,init:false,stable:false,stableTicks:0,lastOffset:0};"
                + "spkCtl={hist:[],errEwma:0,ewmaInit:false};spkDrift=0;spkRate=1;paintAuto();"
                + "spkStallUntil=0;spkBadgeHold=0;spkSettleUntil=0;spkFastUntil=spkNowMs()+5000;"
                + "document.getElementById('spkBtn').textContent='Desligar Speaker';setSpkBadge('calibrando relogio...');"
                + "try{var Ctx=window.AudioContext||window.webkitAudioContext;if(Ctx&&!spkCtx)spkCtx=new Ctx();"
                + "if(spkCtx&&spkCtx.state==='suspended')spkCtx.resume();spkAudio.play().catch(function(){});}catch(e){}"
                + "burstClockSync(4).then(function(){if(spkOn)syncTick();});}"
                + "function calibrateSpeaker(){if(!spkOn){startSpeaker();return;}if(spkTimer){clearTimeout(spkTimer);spkTimer=null;}"
                + "spkClk={ring:[],samples:[],bestRtt:null,offset:0,init:false,stable:false,stableTicks:0,lastOffset:0};"
                + "spkCtl=spkResetWindow(spkCtl);paintAuto();spkDrift=0;spkRate=1;spkFastUntil=spkNowMs()+5000;spkSettleUntil=spkNowMs()+600;spkStallUntil=0;"
                + "setSpkBadge('calibrando...');burstClockSync(5).then(function(){if(spkOn)syncTick();});}"
                + "function stopSpeaker(notify){spkOn=false;spkCalBusy=false;if(spkTimer){clearTimeout(spkTimer);spkTimer=null;}"
                + "spkAudio.pause();spkAudio.playbackRate=1;spkAudio.removeAttribute('src');spkAudio.load();spkTrack='';spkTrackGen=-1;spkSrc='';"
                + "document.getElementById('spkBtn').textContent='Ligar Speaker';setSpkBadge('desligado');"
                + "if(notify&&pin)req('/api/sync?sid='+encodeURIComponent(spkId)+'&off=1').catch(function(){});}"
                + "function toggleSpeaker(){if(spkOn)stopSpeaker(true);else startSpeaker();}"
                + "window.addEventListener('beforeunload',function(){if(spkOn&&pin)try{fetch('/api/sync?sid='+encodeURIComponent(spkId)+'&off=1',{headers:hdr(),keepalive:true});}catch(e){}});"
                + "function post(path,body){return req(path,{method:'POST',body:body});}"
                + "function nav(a){post('/api/nav','action='+a).catch(function(){});}"
                + "function bytes(n){n=Number(n)||0;return n>1073741824?(n/1073741824).toFixed(1)+' GB':"
                + "(n>1048576?(n/1048576).toFixed(1)+' MB':Math.round(n/1024)+' KB');}"
                + "function paintFill(v){document.getElementById('vol').style.setProperty('--fill',v+'%');}"
                + "function paintVol(v){var e=document.getElementById('vol');e.value=v;paintFill(v);}"
                + "function syncVolume(s){if(!volBusy)paintVol(s.volume);"
                + "document.getElementById('volLabel').textContent=s.volume+'%'+(s.muted?' \u00b7 mudo':'');"
                + "document.getElementById('mute').textContent=s.muted?'Ativar som':'Mudo';}"
                + "function esc(s){return String(s==null?'':s).replace(/[&<>\"']/g,function(c){"
                + "return {'&':'&amp;','<':'&lt;','>':'&gt;','\"':'&quot;',\"'\":'&#39;'}[c];});}"
                + "function renderStorage(j){var h='';(j.items||[]).forEach(function(x){var pct=x.total?Math.round(100*x.free/x.total):0;"
                + "h+='<b>'+esc(x.label)+'</b> '+bytes(x.free)+' livres de '+bytes(x.total)"
                + "+\"<div class='bar'><i style='width:'+pct+'%'></i></div>\";});"
                + "document.getElementById('storage').innerHTML=h;}"
                + "function renderTracks(j){var h='';(j.items||[]).forEach(function(x){"
                + "h+=\"<div class='item'><input type='checkbox' class='tid' data-id='\"+x.id+\"' data-path='\"+esc(x.path)+\"'\"+(x.deletable?'':' disabled')+\">\""
                + "+\"<div><b>\"+esc(x.title)+\"</b><small>\"+esc(x.artist)+\"</small></div>\""
                + "+\"<button class='play sec' onclick='playOne(\"+x.id+\")'>Tocar</button></div>\";});"
                + "document.getElementById('tracks').innerHTML=h||'<small>Nenhuma musica na biblioteca.</small>';}"
                + "function renderFiles(j){var h='';(j.items||[]).forEach(function(x){"
                + "h+=\"<div class='item'><input type='checkbox' class='fid' data-path='\"+esc(x.path)+\"'\"+(x.deletable?'':' disabled')+\">\""
                + "+\"<div><b>\"+esc(x.name)+\"</b><small>\"+esc(x.kind)+' - '+bytes(x.size)+'</small></div></div>';});"
                + "document.getElementById('files').innerHTML=h||'<small>Nenhum arquivo recebido ainda.</small>';}"
                + "function checkedPaths(cls){var a=[];document.querySelectorAll('.'+cls+':checked').forEach(function(e){"
                + "if(e.dataset.path)a.push(e.dataset.path);});return a.join('\\n');}"
                + "async function refresh(){try{var s=await req('/api/status');"
                + "syncVolume(s);"
                + "document.getElementById('badge').textContent=s.uploading?'enviando...':'conectado';"
                + "document.getElementById('now').textContent=s.track?('Tocando: '+s.track+' - '+s.playback):('Nenhuma faixa - '+s.playback);"
                + "renderTracks(await req('/api/tracks'));renderFiles(await req('/api/files'));"
                + "renderStorage(await req('/api/storage'));}catch(e){status(e.message);}}"
                + "function playOne(id){post('/api/play','id='+id).then(refresh).catch(function(e){status(e.message);});}"
                + "function playSelected(){var e=document.querySelector('.tid:checked');"
                + "if(!e){alert('Selecione uma musica.');return;}playOne(e.dataset.id);}"
                + "function deleteSelected(kind){var cls=kind==='tracks'?'tid':'fid';var paths=checkedPaths(cls);"
                + "if(!paths){alert('Selecione arquivos.');return;}if(!confirm('Excluir definitivamente?'))return;"
                + "post('/api/delete','paths='+encodeURIComponent(paths)).then(refresh).catch(function(e){status(e.message);});}"
                + "function moveSelected(){var paths=checkedPaths('fid');if(!paths){alert('Selecione arquivos.');return;}"
                + "var d=document.getElementById('dest').value;"
                + "post('/api/move','paths='+encodeURIComponent(paths)+'&dest='+d).then(refresh).catch(function(e){status(e.message);});}"
                + "function playback(a){post('/api/playback','action='+a).then(refresh).catch(function(e){status(e.message);});}"
                + "function seek(ms){post('/api/seek','delta='+ms).then(refresh).catch(function(e){status(e.message);});}"
                + "function power(a){var words={standby:'STANDBY',reboot:'REINICIAR',shutdown:'DESLIGAR'};"
                + "if(!confirm('Confirmar '+a+' da TV?'))return;var w=words[a];"
                + "var c=prompt('Digite '+w+' para confirmar:');if(c!==w)return;"
                + "post('/api/power','action='+a+'&confirm='+encodeURIComponent(c))"
                + ".then(function(j){status(j.method?('Comando enviado via '+j.method):'Comando enviado.');})"
                + ".catch(function(e){status(e.message);});}"
                + "var volEl=document.getElementById('vol');volEl.addEventListener('input',function(){volBusy=true;"
                + "paintFill(+volEl.value);document.getElementById('volLabel').textContent=volEl.value+'%';});"
                + "volEl.addEventListener('change',function(e){post('/api/volume','level='+e.target.value)"
                + ".then(function(){volBusy=false;paintVol(+e.target.value);refresh();})"
                + ".catch(function(err){volBusy=false;status(err.message);});});"
                + "document.getElementById('mute').addEventListener('click',function(){"
                + "post('/api/mute','muted=toggle').then(refresh).catch(function(e){status(e.message);});});"
                + "document.getElementById('upload').addEventListener('change',async function(e){var fs=e.target.files;"
                + "for(var i=0;i<fs.length;i++){var f=fs[i];status('Enviando '+(i+1)+'/'+fs.length+': '+f.name);"
                + "try{var r=await fetch('/upload?name='+encodeURIComponent(f.name),{method:'POST',headers:hdr(),body:f});"
                + "if(!r.ok){var j=await r.json();throw new Error(j.error||('HTTP '+r.status));}}"
                + "catch(err){status('Falha ao enviar '+f.name+': '+err.message);break;}}e.target.value='';status('Envio concluido.');refresh();});"
                + "function start(){volBusy=false;document.getElementById('login').classList.add('hidden');"
                + "document.getElementById('app').classList.remove('hidden');refresh();"
                + "if(!window.__poll){window.__poll=setInterval(function(){"
                + "if(!document.hidden&&!spkOn)req('/api/status').then(function(s){"
                + "syncVolume(s);document.getElementById('badge').textContent="
                + "s.uploading?'enviando...':'conectado';}).catch(function(e){var m=e&&e.message;"
                + "if(m==='auth'||m==='locked')return;"
                + "if(++netFails>=3)showLogin('Sem resposta da TV. Verifique se a Central Remota esta ligada.');"
                + "else status('Sem resposta do servidor...');});},4000);}}"
                + "(async function(){if(!pin)return;var info;try{info=await ping();}"
                + "catch(e){showLogin('Servidor desligado ou inacessivel. Ative a Central Remota na TV.');return;}"
                + "if((info.session||'')!==sess){showLogin('Codigo expirado: a TV reiniciou. Digite o novo codigo mostrado na TV.');return;}"
                + "start();})();"
                + "</script></body></html>";
    }
}
