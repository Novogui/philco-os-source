package com.philco.ultra777.home;

import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads EV_ABS (axis) events directly from gamepad evdev nodes.
 *
 * Necessário nesta plataforma: o InputReader do firmware Realtek (Android 4.4.2)
 * classifica o gamepad como SOURCE_JOYSTICK, mas nunca entrega MotionEvents de
 * joystick às janelas de aplicativos (dispatchGenericMotionEvent/onGenericMotionEvent
 * não disparam), mesmo com eventos visíveis no getevent. O evdev entrega uma cópia
 * dos eventos para cada leitor, então esta leitura não rouba eventos do sistema.
 *
 * REV9 — Xbox 360 / PS3 (analógicos e D-pad):
 *  - findGamepadNodes() aceita famílias de nome além de "GamePad" (Controller,
 *    Joystick, Xbox/X-Box, PLAYSTATION, Microsoft, Sony, Wireless —
 *    case-insensitive), com gate de segurança: precisa ter eixo de stick
 *    (ABS_X/ABS_Y) ou HAT0, e bloco BTN_* de gamepad/joystick no bitmap KEY
 *    (exclui touchpad/airmouse/teclado "Wireless" sem botões de gamepad).
 *  - Não assume mais escala 0..255. Não há absinfo em /sys nesta kernel, então a
 *    faixa real é inferida: semente pelo nome (drivers xpad/Xbox:
 *    -32768..32767, centro 0; DInput/PS3/genérico: 0..255, centro 128 — o pad
 *    ShanWan 20bc:5500 validado tem ABS_X/Y min 0 max 255 flat 15, comprovado
 *    por getevent -p) e refinamento pelos extremos observados. Deadzone e
 *    release ficam proporcionais à amplitude real: 50/25 na meia-escala 128,
 *    exatamente os valores anteriores no pad genérico validado (o ruído de
 *    repouso ±45 do ShanWan a ~250 Hz continua filtrado). Amostra negativa em
 *    eixo semeado "unsigned" vira perfil signed (re-centra em 0) — cobre pads
 *    tipo "Wireless Controller" (-32768..32767) que o nome não delata.
 *  - Um leitor por nó, cada um com histerese própria: dois pads conectados ao
 *    mesmo tempo (ex.: Xbox 360 + PS3) são lidos em paralelo; antes, só o
 *    primeiro nó da lista era servido (read bloqueante sequencial).
 *
 * Somente eixos são processados aqui; botões (EV_KEY) continuam no caminho do
 * framework (KeyboardInputMapper + mapGamepadKey) — inclusive o D-pad em EV_KEY
 * (KEY_UP/DOWN/LEFT/RIGHT → DPAD_* via Generic.kl), que já navega pelo pipeline
 * nativo; nada é duplicado aqui.
 *
 * REV10 — redução de sensibilidade (tuning, sem mudança de arquitetura):
 *  - Deadzone/release sobem para 70/40 (proporcionais à amplitude, DEN=128): no
 *    ShanWan validado (0..255, ruído de repouso até ±45 a ~250 Hz) a folga do
 *    limiar de entrada sobre o ruído passa de 5 para 25. O centro continua
 *    tratado como zero pelo kernel (flat 15 confirmado por getevent -p) e pela
 *    deadzone (±15 ≪ 70) — sem tolerância adicional necessária.
 *  - HAT0 (D-pad): valor != 0 exige 2 leituras consecutivas iguais antes de
 *    valer (debounce simples). Como o núcleo de input do Linux filtra valores
 *    EV_ABS repetidos (um hat segurado pode emitir UM único evento em pads que
 *    só reportam na mudança), uma pendência não contrariada por leitura
 *    posterior é confirmada após HAT_CONFIRM_MS — sem isso o D-pad morreria
 *    nesses pads. Zero (soltar) é aplicado de imediato, nunca retido.
 *  - Debounce de direção: mudança de direção que ocorre em menos de
 *    DIRECTION_DEBOUNCE_MS da última mudança despachada é retida (latch) e
 *    despachada quando a janela fecha, vencendo a última direção oferecida —
 *    evita rajada por ruído sem engolir movimento deliberado: pressão retida
 *    abandonada antes da janela é descartada se jovem (< FLUSH_MIN_MS) e
 *    despachada junto com o retorno se madura. Paradas (retorno a zero) são
 *    imediatas, para nunca reter o fim do movimento (o listener auto-repete
 *    enquanto a direção não volta a zero).
 *
 * REV11 — acesso ao evdev (26/11→27/11/2026):
 *  - Nesta firmware o nó de eixos do ShanWan ("event3") é criado como
 *    system:system 0660; o app em /data/app (u0_a39) não consegue abri-lo e,
 *    sem log algum, os analógicos e o HAT0 simplesmente não funcionavam.
 *    Agora, antes de abrir cada nó descoberto, garantimos o acesso com
 *    acesso restrito 0660 com proprietário UID do app, somente nos nós que
 *    passaram no filtro de gamepad; a operação é repetida após reconexão.
 */
public final class PadRawInput {

    public interface Listener {
        /** Direção contínua atual: dx/dy em {-1, 0, 1}. Chamado apenas em mudança. */
        void onPadAxis(int dx, int dy);
    }

    private static final String TAG = "PadRawInput";

    private static final int EV_ABS = 0x03;
    private static final int ABS_X = 0x00;
    private static final int ABS_Y = 0x01;
    private static final int ABS_HAT0X = 0x10;
    private static final int ABS_HAT0Y = 0x11;
    // Deadzone/histerese como fração da amplitude real do eixo. Na meia-escala
    // 128 do pad genérico validado (0..255), valem os limiares afinados da
    // REV10 (entrada 70 / soltura 40) — o ruído de repouso do ShanWan (±45 a
    // ~250 Hz) fica com folga de 25 abaixo do limiar de entrada. O centro é
    // zero pelo flat 15 do kernel (getevent -p) e pela própria deadzone (±15 é
    // bem menor que 70) — nenhuma tolerância adicional de centro.
    private static final int DEADZONE_NUM = 70;
    private static final int RELEASE_NUM = 40;
    private static final int DEADZONE_DEN = 128;
    // REV10 — debounce de mudança de direção (evita rajada por ruído).
    private static final long DIRECTION_DEBOUNCE_MS = 200L;

    // REV11 — repetição de tecla direcional (seta segurada).
    // Tanto o driver do controle remoto quanto o D-pad digital do gamepad
    // entregam repeats muito rápidos (~50 ms) e o foco "voa" na Home e no
    // player. Aqui um repeat só é aceito a cada KEY_REPEAT_MIN_MS; o primeiro
    // toque nunca é atrasado. Não interfere em OK, VOLTAR, volume ou mídia.
    private static final long KEY_REPEAT_MIN_MS = 250L;
    private static int lastRepeatKey = 0;
    private static long lastRepeatAt = 0L;

    /**
     * @return true quando este evento é um repeat direcional rápido demais e
     *         deve ser consumido sem mover o foco.
     */
    public static boolean throttleDirectionalRepeat(android.view.KeyEvent event) {
        if (event == null) return false;
        if (event.getAction() != android.view.KeyEvent.ACTION_DOWN) return false;
        if (event.getRepeatCount() == 0) return false;
        int keyCode = event.getKeyCode();
        if (keyCode != android.view.KeyEvent.KEYCODE_DPAD_LEFT
                && keyCode != android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                && keyCode != android.view.KeyEvent.KEYCODE_DPAD_UP
                && keyCode != android.view.KeyEvent.KEYCODE_DPAD_DOWN) return false;
        long now = SystemClock.uptimeMillis();
        if (keyCode == lastRepeatKey && now - lastRepeatAt < KEY_REPEAT_MIN_MS) return true;
        lastRepeatKey = keyCode;
        lastRepeatAt = now;
        return false;
    }
    // Idade mínima de uma pressão retida para ser despachada no retorno a
    // zero/à direção anterior (abaixo disso é tratada como ruído).
    private static final long FLUSH_MIN_MS = 60L;
    // REV10 — HAT0: pendência != 0 confirmada por tempo quando não há 2
    // leituras consecutivas (pads que só emitem eventos na mudança de valor).
    private static final long HAT_CONFIRM_MS = 30L;
    // Semente por perfil de nome, refinada pelos extremos observados.
    private static final int SEED_CENTER_UNSIGNED = 128;
    private static final int SEED_AMP_UNSIGNED = 128;
    private static final int SEED_CENTER_SIGNED = 0;
    private static final int SEED_AMP_SIGNED = 8192; // ~25% do curso -32768..32767
    private static final long RESCAN_DELAY_MS = 15000L;
    private static final long OPEN_RETRY_DELAY_MS = 15000L;
    private static final long SU_TIMEOUT_MS = 3000L;

    // Famílias de nome aceitas (comparação em lowercase). "x-box" cobre
    // grafias como "X-Box" que não contêm "xbox".
    private static final String[] NAME_KEYWORDS = {
        "gamepad", "controller", "joystick", "xbox", "x-box",
        "playstation", "microsoft", "sony", "wireless"
    };

    private final android.os.Handler handler;
    private final Listener listener;
    private Thread scanner;
    private final Object readerLock = new Object();
    private final Map<String, Thread> readers = new HashMap<String, Thread>();
    // Leitores que de fato conseguiram abrir o nó (geração corrente). Protegido por readerLock.
    private final java.util.Set<Thread> openedReaders = new java.util.HashSet<Thread>();
    // Streams abertos por leitor. stop() fecha cada um para desbloquear o
    // read() bloqueante (FileInputStream não responde a interrupt()). Protegido por readerLock.
    private final java.util.Set<FileInputStream> openStreams = new java.util.HashSet<FileInputStream>();
    private volatile boolean running = false;
    private volatile int generation = 0;

    public PadRawInput(android.os.Handler handler, Listener listener) {
        this.handler = handler;
        this.listener = listener;
    }

    public synchronized void start() {
        if (running) return;
        running = true;
        final int myGen = ++generation;
        scanner = new Thread(new Runnable() {
            @Override public void run() { scanLoop(myGen); }
        }, "PadRawInput");
        scanner.setPriority(Thread.MIN_PRIORITY);
        scanner.start();
    }

    /**
     * true se há ao menos um nó evdev de gamepad aberto e sendo lido agora.
     * A MainActivity usa isto para decidir se cai no fallback do framework
     * (sem acesso ao nó, p.ex. logo após reboot, os analógicos/HAT não ficam mortos).
     */
    public boolean hasActiveReader() {
        synchronized (readerLock) {
            for (Thread t : openedReaders) {
                if (t != null && t.isAlive()) return true;
            }
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
        generation++;
        Thread s = scanner;
        scanner = null;
        if (s != null) s.interrupt();
        java.util.ArrayList<FileInputStream> toClose;
        synchronized (readerLock) {
            for (Thread t : readers.values()) {
                if (t != null) t.interrupt();
            }
            readers.clear();
            openedReaders.clear();
            toClose = new java.util.ArrayList<FileInputStream>(openStreams);
            openStreams.clear();
        }
        // Fechar o stream faz o read() bloqueante do leitor lançar IOException
        // e o thread sair no finally — stop() volta de imediato.
        for (FileInputStream stream : toClose) {
            try { stream.close(); } catch (IOException ignored) { }
        }
    }

    /** Descobre nós periodicamente e mantém um leitor por gamepad conectado. */
    private void scanLoop(final int myGen) {
        Map<String, Long> lastOpenAttempt = new HashMap<String, Long>();
        while (running && generation == myGen) {
            PadNode[] nodes = findGamepadNodes();
            boolean anyReaderAlive = false;
            long now = android.os.SystemClock.elapsedRealtime();
            for (int i = 0; running && generation == myGen && i < nodes.length; i++) {
                final PadNode node = nodes[i];
                Thread existing;
                synchronized (readerLock) { existing = readers.get(node.path); }
                if (existing != null && existing.isAlive()) {
                    anyReaderAlive = true;
                    continue;
                }
                Long last = lastOpenAttempt.get(node.path);
                if (last != null && now - last.longValue() < OPEN_RETRY_DELAY_MS) continue;
                lastOpenAttempt.put(node.path, Long.valueOf(now));
                Thread reader = new Thread(new Runnable() {
                    @Override public void run() { readNode(node, myGen); }
                }, "PadRawInput-" + node.path);
                reader.setPriority(Thread.MIN_PRIORITY);
                synchronized (readerLock) { readers.put(node.path, reader); }
                reader.start();
                anyReaderAlive = true;
            }
            if (!running) return;
            sleep(anyReaderAlive ? 500L : RESCAN_DELAY_MS);
        }
    }

    private void readNode(final PadNode node, final int myGen) {
        final StickAxis axisX = new StickAxis(node.name);
        final StickAxis axisY = new StickAxis(node.name);
        final ReaderFilter filter = new ReaderFilter(axisX, axisY, myGen);
        FileInputStream in = null;
        ensureAccess(node.path);
        try {
            in = new FileInputStream(node.path);
        } catch (IOException error) {
            // Com o chmod REV11 isso só deve acontecer com o pad desconectado;
            // logar evita o silêncio que escondeu o bug da permissão por dias.
            android.util.Log.w(TAG, "Could not open " + node.path + ": " + error.getMessage());
            removeReader(node.path);
            return;
        }
        android.util.Log.i(TAG, "Reading axes from " + node.path + " (\"" + node.name + "\")");
        // Se stop() correu entre o open() e o registro, fechar o stream e sair
        // sem registrar (evita read() bloqueante segurando a thread).
        if (!running || generation != myGen) {
            try { in.close(); } catch (IOException ignored) { }
            removeReader(node.path);
            return;
        }
        synchronized (readerLock) {
            openStreams.add(in);
            if (running && generation == myGen) openedReaders.add(Thread.currentThread());
        }
        try {
            byte[] buf = new byte[256];
            int n;
            while (running && generation == myGen && (n = in.read(buf)) > 0) {
                // struct input_event em 32 bits: timeval(8) + type(2) + code(2) + value(4)
                // Um relógio por lote: resolução de ~4 ms basta para janelas de
                // 30/60/120 ms e evita ler o relógio a cada evento.
                final long now = android.os.SystemClock.elapsedRealtime();
                for (int off = 0; running && generation == myGen && off + 16 <= n; off += 16) {
                    int type = u16(buf, off + 8);
                    int code = u16(buf, off + 10);
                    if (type != EV_ABS) continue;
                    filter.onEvent(code, s32(buf, off + 12), now);
                }
            }
        } catch (IOException ignored) {
            // Pad desconectado no meio da leitura (ou stop() fechou o stream).
        } finally {
            filter.active = false;
            synchronized (readerLock) {
                openedReaders.remove(Thread.currentThread());
                openStreams.remove(in);
            }
            if (in != null) {
                try { in.close(); } catch (IOException ignored) { }
            }
            removeReader(node.path);
        }
    }

    private void removeReader(String path) {
        synchronized (readerLock) {
            if (readers.get(path) == Thread.currentThread()) readers.remove(path);
        }
    }

    /**
     * REV11: o driver cria o nó de eixos do gamepad como system:system 0660 nesta
     * firmware. Sem root o FileInputStream falha e o PadRawInput fica mudo. Pedimos
     * (via su) chown para o UID do app + chmod 660, somente para o nó já identificado
     * como gamepad, com timeout curto para não bloquear o thread leitor se o
     * gerenciador de root demorar.
     */
    private static void ensureAccess(String path) {
        File node = new File(path);
        if (node.canRead()) return;
        Process process = null;
        try {
            int uid = android.os.Process.myUid();
            // O nó fica acessível somente ao UID deste aplicativo (0660).
            // chmod 660 sem ajustar o proprietário system:system não resolveria.
            // O toolbox do Android 4.4 aceita "uid.gid"; ":" só em versões novas.
            // Tenta os dois formatos antes do chmod.
            String ids = uid + "." + uid;
            String idsColon = uid + ":" + uid;
            String command = "(chown " + ids + " '" + path + "' || chown " + idsColon + " '" + path
                    + "') && chmod 660 '" + path + "'";
            process = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            long deadline = SystemClock.elapsedRealtime() + SU_TIMEOUT_MS;
            int code = -99;
            while (SystemClock.elapsedRealtime() < deadline) {
                try {
                    code = process.exitValue();
                    break;
                } catch (IllegalThreadStateException waiting) {
                    sleep(50L);
                }
            }
            if (code == -99) {
                android.util.Log.w(TAG, "evdev permission update timed out for " + path);
                return;
            }
            android.util.Log.i(TAG, "evdev owner=app mode=660 " + path + " -> exit " + code
                    + ", readable=" + node.canRead() + ", stdout=" + drain(process.getInputStream())
                    + ", stderr=" + drain(process.getErrorStream()));
        } catch (Throwable error) {
            android.util.Log.w(TAG, "evdev permission update failed for " + path + ": " + error.getMessage());
        } finally {
            if (process != null) process.destroy();
        }
    }

    private static String drain(java.io.InputStream stream) {
        try {
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[512];
            int read;
            while ((read = stream.read(buffer)) > 0) bytes.write(buffer, 0, read);
            return new String(bytes.toByteArray(), "UTF-8").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    /** Nó evdev de gamepad: caminho + nome do dispositivo (para o perfil de eixo). */
    private static final class PadNode {
        final String path;
        final String name;
        PadNode(String path, String name) { this.path = path; this.name = name; }
    }

    /**
     * Faixa real de um eixo de stick, inferida em runtime: nesta kernel não há
     * absinfo em /sys (comprovado: /sys/class/input/inputN/device só expõe o
     * diretório USB). Semente pelo perfil do nome, extremos observados ampliam
     * a amplitude (nunca encolhem abaixo da semente).
     */
    private static final class StickAxis {
        int center;
        int minObserved;
        int maxObserved;
        boolean signedProfile;
        boolean correctionLogged;

        StickAxis(String deviceName) {
            signedProfile = isSignedProfile(deviceName);
            center = signedProfile ? SEED_CENTER_SIGNED : SEED_CENTER_UNSIGNED;
            minObserved = center;
            maxObserved = center;
        }

        /** Absorve a amostra e devolve o offset em relação ao centro corrente. */
        int update(int value) {
            if (!signedProfile && value < -1) {
                // Assinatura inequívoca: eixo 0..255 jamais emite negativo.
                // Ex.: "Wireless Controller" (DualShock 4, -32768..32767).
                signedProfile = true;
                center = SEED_CENTER_SIGNED;
                minObserved = 0;
                maxObserved = 0;
                if (!correctionLogged) {
                    correctionLogged = true;
                    android.util.Log.i(TAG,
                            "Negative sample on unsigned-seeded axis; re-centering to 0 (signed profile)");
                }
            }
            if (value < minObserved) minObserved = value;
            if (value > maxObserved) maxObserved = value;
            return value - center;
        }

        /** Amplitude corrente: extremos observados, nunca abaixo da semente. */
        int amplitude() {
            int observed = Math.max(maxObserved - center, center - minObserved);
            int floor = signedProfile ? SEED_AMP_SIGNED : SEED_AMP_UNSIGNED;
            return Math.max(observed, floor);
        }
    }

    /**
     * REV10 — Confirmação de leitura de HAT0 (D-pad): valor != 0 exige 2
     * leituras consecutivas iguais antes de valer. Zero é aplicado de imediato
     * (soltar nunca é retido nem precisa de confirmação). Como o núcleo de
     * input do Linux filtra valores EV_ABS repetidos, um hat segurado emite um
     * único evento em pads que só reportam na mudança — a pendência não
     * contrariada por leitura posterior é então confirmada após
     * HAT_CONFIRM_MS. Lógica pura (tempo chega por parâmetro) para o harness.
     */
    private static final class HatDebounce {
        private int pending;    // valor != 0 aguardando confirmação (0 = nenhum)
        private long pendingAt;
        private int confirmed;  // valor confirmado corrente (0 = centro)

        int offer(int value, long now) {
            if (value == 0) {
                pending = 0;
                confirmed = 0;
                return 0;
            }
            if (value == pending) {
                confirmed = value;
                pending = 0;
                return confirmed;
            }
            pending = value;
            pendingAt = now;
            return confirmed;
        }

        /** Confirma a pendência se a janela expirou sem contradição. */
        int expire(long now) {
            if (pending != 0 && now - pendingAt >= HAT_CONFIRM_MS) {
                confirmed = pending;
                pending = 0;
            }
            return confirmed;
        }

        boolean isPending() { return pending != 0; }

        long deadline() { return pendingAt + HAT_CONFIRM_MS; }
    }

    /**
     * REV10 — Debounce de mudança de direção: mudança que ocorre em menos de
     * DIRECTION_DEBOUNCE_MS da última mudança despachada é retida (latch) e
     * despachada quando a janela fecha, vencendo a última direção oferecida —
     * uma rajada de ruído (alternância rápida) produz no máximo 1 comando.
     * Retorno a zero é IMEDIATO: parar nunca é retido (o listener auto-repete
     * enquanto a direção não volta a zero). Uma pressão retida que é abandonada
     * antes da janela é descartada como ruído se jovem (< FLUSH_MIN_MS) ou
     * despachada junto com o abandono se madura — qualquer pressão segurada
     * >= FLUSH_MIN_MS produz exatamente 1 passo. Lógica pura (tempo por
     * parâmetro) para o harness.
     */
    private static final class DirectionLatch {
        private int dx, dy; // última direção despachada (0,0 no repouso)
        private long lastChangeAt = Long.MIN_VALUE / 2;
        private boolean pendValid;
        private int pendDx, pendDy;
        private long pendFirstAt;

        int curDx() { return dx; }

        int curDy() { return dy; }

        boolean hasPending() { return pendValid; }

        long deadline() { return pendValid ? lastChangeAt + DIRECTION_DEBOUNCE_MS : 0L; }

        /**
         * Oferece a direção bruta. Devolve quantas direções escreveu em
         * {@code out} a partir de {@code start}: 0 = nada a despachar,
         * 1 = uma direção, 2 = passo retido seguido de parada imediata.
         */
        int offer(int rawDx, int rawDy, long now, int[] out, int start) {
            if (pendValid && rawDx == pendDx && rawDy == pendDy) return 0;
            if (!pendValid && rawDx == dx && rawDy == dy) return 0;
            if (rawDx == 0 && rawDy == 0) {
                boolean flush = pendValid && now - pendFirstAt >= FLUSH_MIN_MS;
                int px = pendDx, py = pendDy;
                pendValid = false;
                if (flush) {
                    out[start] = px;
                    out[start + 1] = py;
                    out[start + 2] = 0;
                    out[start + 3] = 0;
                    dx = 0;
                    dy = 0;
                    lastChangeAt = now;
                    return 2;
                }
                if (dx == 0 && dy == 0) return 0;
                dx = 0;
                dy = 0;
                lastChangeAt = now;
                out[start] = 0;
                out[start + 1] = 0;
                return 1;
            }
            if (dx == rawDx && dy == rawDy) {
                // Voltou à direção despachada: pendência jovem morde o nada;
                // madura é despachada (passo deliberado retido pela janela).
                if (!pendValid) return 0;
                boolean flush = now - pendFirstAt >= FLUSH_MIN_MS;
                int px = pendDx, py = pendDy;
                pendValid = false;
                if (flush) {
                    out[start] = px;
                    out[start + 1] = py;
                    lastChangeAt = now;
                    return 1;
                }
                return 0;
            }
            // Mudança para direção != despachada: retida se dentro da janela.
            if (!pendValid) pendFirstAt = now;
            pendDx = rawDx;
            pendDy = rawDy;
            pendValid = true;
            if (now >= lastChangeAt + DIRECTION_DEBOUNCE_MS) {
                dx = rawDx;
                dy = rawDy;
                pendValid = false;
                lastChangeAt = now;
                out[start] = rawDx;
                out[start + 1] = rawDy;
                return 1;
            }
            return 0;
        }

        /** Despacha a pendência se a janela fechou; devolve true se despachou. */
        boolean fire(long now, int[] out) {
            if (!pendValid || now < lastChangeAt + DIRECTION_DEBOUNCE_MS) return false;
            dx = pendDx;
            dy = pendDy;
            pendValid = false;
            lastChangeAt = now;
            out[0] = dx;
            out[1] = dy;
            return true;
        }
    }

    /**
     * REV10 — Estado de filtragem por leitor: confirmação de HAT0, latch de
     * direção e tick agendado no Handler principal para cobrir fluxos
     * silenciosos (pads que só emitem eventos na mudança de valor). Toda a
     * mutação acontece sob o lock do próprio objeto: eventos no thread leitor,
     * tick no thread principal.
     */
    private final class ReaderFilter {
        private final StickAxis axisX;
        private final StickAxis axisY;
        private final int myGen;
        final HatDebounce hatXf = new HatDebounce();
        final HatDebounce hatYf = new HatDebounce();
        final DirectionLatch latch = new DirectionLatch();
        volatile boolean active = true;
        private boolean tickPosted;
        private int hatX, hatY;                 // valores HAT0 confirmados
        private int stickOffsetX, stickOffsetY; // últimos offsets do stick
        private final int[] out = new int[6];   // até 3 despachos (pares dx,dy)

        ReaderFilter(StickAxis axisX, StickAxis axisY, int myGen) {
            this.axisX = axisX;
            this.axisY = axisY;
            this.myGen = myGen;
        }

        /** Processa um evento EV_ABS (code/value) e despacha mudanças de direção. */
        synchronized void onEvent(int code, int value, long now) {
            if (code == ABS_HAT0X) hatX = hatXf.offer(value, now);
            else if (code == ABS_HAT0Y) hatY = hatYf.offer(value, now);
            else if (code == ABS_X) stickOffsetX = axisX.update(value);
            else if (code == ABS_Y) stickOffsetY = axisY.update(value);
            else return;
            pump(now);
        }

        /** Tick: confirma pendências de HAT0 por tempo e reavalia a direção. */
        private final Runnable tick = new Runnable() {
            @Override public void run() {
                synchronized (ReaderFilter.this) {
                    tickPosted = false;
                    if (!active || !running || generation != myGen) return;
                    long now = android.os.SystemClock.elapsedRealtime();
                    hatX = hatXf.expire(now);
                    hatY = hatYf.expire(now);
                    pump(now);
                }
            }
        };

        /** Recalcula a direção corrente, alimenta o latch e agenda o tick. */
        private void pump(long now) {
            int rawDx = axisDirection(hatX, stickOffsetX, axisX.amplitude(), latch.curDx());
            int rawDy = axisDirection(hatY, stickOffsetY, axisY.amplitude(), latch.curDy());
            int count = 0;
            if (latch.fire(now, out)) count = 1;
            // O offer também precisa rodar quando a direção bruta voltou à
            // despachada mas HÁ pendência: é o retorno a zero/direção anterior
            // que cancela (jovem) ou despacha (madura) a pressão retida — sem
            // isso o tick despacharia um passo fantasma.
            if (rawDx != latch.curDx() || rawDy != latch.curDy() || latch.hasPending()) {
                count += latch.offer(rawDx, rawDy, now, out, 2 * count);
            }
            for (int i = 0; i < count; i++) {
                final int fx = out[2 * i], fy = out[2 * i + 1];
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (running && generation == myGen) listener.onPadAxis(fx, fy);
                    }
                });
            }
            maybeTick(now);
        }

        private void maybeTick(long now) {
            if (tickPosted) return;
            long deadline = Long.MAX_VALUE;
            if (latch.hasPending()) deadline = Math.min(deadline, latch.deadline());
            if (hatXf.isPending()) deadline = Math.min(deadline, hatXf.deadline());
            if (hatYf.isPending()) deadline = Math.min(deadline, hatYf.deadline());
            if (deadline == Long.MAX_VALUE) return;
            tickPosted = true;
            handler.postDelayed(tick, Math.max(0L, deadline - now));
        }
    }

    /** Encontra os nós evdev de gamepads via /proc/bus/input/devices. */
    private static PadNode[] findGamepadNodes() {
        ArrayList<PadNode> nodes = new ArrayList<PadNode>();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader("/proc/bus/input/devices"), 8192);
            Pattern eventPattern = Pattern.compile("event[0-9]+");
            String line, name = null, handlers = null, abs = null, key = null;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("I: ")) {
                    flushNode(nodes, eventPattern, name, handlers, abs, key);
                    name = null;
                    handlers = null;
                    abs = null;
                    key = null;
                } else if (line.startsWith("N: ")) {
                    name = line;
                } else if (line.startsWith("H: ")) {
                    handlers = line;
                } else if (line.startsWith("B: ABS=")) {
                    abs = line;
                } else if (line.startsWith("B: KEY=")) {
                    key = line;
                }
            }
            flushNode(nodes, eventPattern, name, handlers, abs, key);
        } catch (IOException ignored) {
        } finally {
            if (r != null) {
                try { r.close(); } catch (IOException ignored) { }
            }
        }
        return nodes.toArray(new PadNode[nodes.size()]);
    }

    private static void flushNode(ArrayList<PadNode> nodes, Pattern eventPattern,
                                  String nameLine, String handlers, String abs, String key) {
        if (nameLine == null || handlers == null) return;
        if (abs == null || key == null) return;
        String name = extractName(nameLine);
        if (!isGamepadName(name)) return;
        // Apenas interfaces que realmente declaram eixos EV_ABS (exigência
        // mantida da REV8: "B: ABS=0" e interfaces sem ABS são descartadas —
        // evita travar na interface de teclado/HOME do mesmo pad).
        long[] absBits = parseBitmap(abs);
        if (isEmptyBitmap(absBits)) return;
        // Gate de segurança para os nomes novos ("Wireless", "Controller"...):
        // precisa parecer gamepad — eixo de stick (ABS_X/ABS_Y) ou HAT0, e
        // bloco BTN_JOYSTICK/BTN_GAMEPAD no bitmap KEY. Exclui touchpad/
        // airmouse (BTN_TOUCH) e teclado sem fio.
        boolean hasStickAxis = bitSet(absBits, ABS_X) || bitSet(absBits, ABS_Y);
        boolean hasHat = bitSet(absBits, ABS_HAT0X) || bitSet(absBits, ABS_HAT0Y);
        if (!(hasStickAxis || hasHat)) return;
        long[] keyBits = parseBitmap(key);
        boolean hasGamepadButtons = !isZeroWord(keyBits, 9); // bits 288..319
        if (!(hasGamepadButtons || hasHat)) return;
        Matcher m = eventPattern.matcher(handlers);
        while (m.find()) nodes.add(new PadNode("/dev/input/" + m.group(), name));
    }

    private static boolean isGamepadName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.US);
        for (int i = 0; i < NAME_KEYWORDS.length; i++) {
            if (n.contains(NAME_KEYWORDS[i])) return true;
        }
        return false;
    }

    /**
     * Perfil signed semeado pelo nome: drivers xpad (Xbox 360) reportam sticks
     * -32768..32767 com centro 0. Todo o resto (DInput/PS3/genérico validado)
     * parte de 0..255 com centro 128.
     */
    private static boolean isSignedProfile(String deviceName) {
        if (deviceName == null) return false;
        String n = deviceName.toLowerCase(Locale.US);
        return n.contains("xbox") || n.contains("x-box") || n.contains("microsoft");
    }

    private static String extractName(String line) {
        int a = line.indexOf('"');
        int b = a >= 0 ? line.indexOf('"', a + 1) : -1;
        return (a >= 0 && b > a) ? line.substring(a + 1, b) : "";
    }

    /** Converte "B: KEY=ffff0000 0 ..." em words long (hex, sem sinal). */
    private static long[] parseBitmap(String line) {
        int eq = line.indexOf('=');
        if (eq < 0) return new long[0];
        String[] parts = line.substring(eq + 1).trim().split("\\s+");
        long[] words = new long[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { words[i] = Long.parseLong(parts[i], 16); }
            catch (NumberFormatException e) { words[i] = 0L; }
        }
        return words;
    }

    /**
     * Bit lógico de um bitmap de /proc/bus/input/devices: os words são impressos
     * do mais alto para o mais baixo (o último cobre os bits 0..31).
     */
    private static boolean bitSet(long[] printed, int bit) {
        int idx = printed.length - 1 - (bit / 32);
        if (idx < 0 || idx >= printed.length) return false;
        return (printed[idx] & (1L << (bit % 32))) != 0;
    }

    /** Algum bit do word lógico (32 bits) está setado? */
    private static boolean isZeroWord(long[] printed, int logicalWord) {
        int idx = printed.length - 1 - logicalWord;
        if (idx < 0 || idx >= printed.length) return true;
        return printed[idx] == 0;
    }

    private static boolean isEmptyBitmap(long[] printed) {
        for (int i = 0; i < printed.length; i++) {
            if (printed[i] != 0) return false;
        }
        return true;
    }

    /**
     * Direção com histerese por eixo (regra REV8, limiares proporcionais à
     * amplitude real, afinados em 70/40 pela REV10): cruza a deadzone para
     * entrar, só volta a zero quando o valor afrouxa abaixo da zona de release.
     * O hat (D-pad ABS_HAT0X/Y) chega já confirmado pelo HatDebounce (valor
     * != 0 em 2 leituras ou janela de confirmação) e tem prioridade.
     */
    private static int axisDirection(int hat, int stickOffset, int amplitude, int current) {
        int enter = (amplitude * DEADZONE_NUM) / DEADZONE_DEN;
        int release = (amplitude * RELEASE_NUM) / DEADZONE_DEN;
        int candidate;
        if (hat < 0 || stickOffset < -enter) candidate = -1;
        else if (hat > 0 || stickOffset > enter) candidate = 1;
        else candidate = 0;
        if (candidate != 0 || current == 0 || candidate == current) return candidate;
        // Solta a direção somente fora da zona de histerese; um valor ainda
        // "afirmativo" (entre RELEASE e DEADZONE) mantém a direção atual.
        if (current < 0 && (hat < 0 || stickOffset < -release)) return -1;
        if (current > 0 && (hat > 0 || stickOffset > release)) return 1;
        return 0;
    }

    private static int u16(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8);
    }

    private static int s32(byte[] b, int off) {
        return (b[off] & 0xFF) | ((b[off + 1] & 0xFF) << 8)
                | ((b[off + 2] & 0xFF) << 16) | ((b[off + 3] & 0xFF) << 24);
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
