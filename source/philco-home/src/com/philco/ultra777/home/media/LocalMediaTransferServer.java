package com.philco.ultra777.home.media;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.os.Environment;
import android.os.StatFs;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.security.SecureRandom;
import java.util.Enumeration;
import java.util.Locale;

/** Short-lived, LAN-only receiver for music and photo files; it runs only while its dialog is open. */
final class LocalMediaTransferServer implements Runnable {
    interface Listener { void onFileReceived(File file); void onError(String message); }

    private static final String TAG = "PhilcoFileTransfer";
    private static final int PORT = 8765;
    private static final long MAX_BYTES = 250L * 1024L * 1024L;
    private static final int MAX_HEADER_BYTES = 16384;
    // [vibe AUDIT-EXTERNO-01 H1] Prazo TOTAL dos headers (o soTimeout e por
    // leitura; sem isso, 1 byte a cada 29,9 s segurava o servidor sozinho).
    private static final int HEADER_TOTAL_MS = 8000;
    // [vibe AUDIT-EXTERNO-01 H2] Lockout de PIN espelhando RemoteCommandServer:
    // antes eram tentativas ilimitadas com equals() (compare nao constante).
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCKOUT_MS = 60000L;
    private final Context context;
    private final Listener listener;
    private final String pairingCode;
    private volatile boolean closed;
    // Threads de handle() sao sequenciais (um accept loop single-thread), entao
    // campos simples bastam; se um dia virar pool, sincronizar aqui primeiro.
    private int failedAttempts;
    private long lockedUntilMs;
    private ServerSocket server;

    LocalMediaTransferServer(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
        pairingCode = String.format(Locale.US, "%06d", Integer.valueOf(new SecureRandom().nextInt(900000) + 100000));
    }

    String start() throws Exception {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))
            throw new IllegalStateException("O armazenamento da TV não está disponível");
        server = new ServerSocket(PORT, 4, InetAddress.getByName("0.0.0.0"));
        server.setSoTimeout(1000);
        Thread thread = new Thread(this, "PhilcoMediaTransfer");
        thread.setDaemon(true);
        thread.start();
        return localAddress() + ":" + PORT;
    }

    String getPairingCode() { return pairingCode; }

    @Override public void run() {
        while (!closed && server != null && !server.isClosed()) {
            Socket socket = null;
            try {
                socket = server.accept();
                // [review] LAN-only: rejeita peer fora da rede privada (escuta segue em
                // 0.0.0.0, entao o alcance nas interfaces da TV fica preservado).
                if (socket != null && !isLanPeer(socket)) {
                    Log.w(TAG, "Peer fora da LAN rejeitado: " + socket.getInetAddress());
                    continue;
                }
                socket.setSoTimeout(30000);
                handle(socket);
            } catch (java.net.SocketTimeoutException ignored) {
            } catch (Exception error) {
                if (!closed) Log.w(TAG, "LAN transfer request failed", error);
            } finally {
                if (socket != null) try { socket.close(); } catch (Exception ignored) { }
            }
        }
    }

    /** [review] LAN-only: so peers na rede privada (site-local). */
    private static boolean isLanPeer(Socket socket) {
        InetAddress peer = socket.getInetAddress();
        return peer != null && peer.isSiteLocalAddress();
    }

    private void handle(Socket socket) throws Exception {
        // [vibe AUDIT-EXTERNO-01 H1] Entrada com buffer; bytes do corpo que
        // chegarem junto com os headers ficam preservados para copyExactly.
        InputStream input = new java.io.BufferedInputStream(socket.getInputStream(), 8192);
        OutputStream output = socket.getOutputStream();
        String headers = readHeaders(input, socket, HEADER_TOTAL_MS);
        socket.setSoTimeout(30000);
        String[] lines = headers.split("\\r?\\n");
        if (lines.length == 0) { respond(output, 400, "Bad request", "Solicitação inválida"); return; }
        String[] request = lines[0].split(" ");
        if (request.length < 2) { respond(output, 400, "Bad request", "Solicitação inválida"); return; }
        String method = request[0];
        String target = request[1];
        if ("GET".equals(method) && "/".equals(target)) {
            respond(output, 200, "OK", htmlPage(), "text/html; charset=utf-8");
            return;
        }
        if ("OPTIONS".equals(method)) { respond(output, 204, "No Content", ""); return; }
        if (!"POST".equals(method) || !target.startsWith("/upload?")) {
            respond(output, 404, "Not Found", "Rota não encontrada"); return;
        }
        String token = headerValue(lines, "x-philco-key");
        if (!authorize(token, output)) return;
        long length = contentLength(lines);
        if (length <= 0 || length > MAX_BYTES) {
            respond(output, 413, "Payload Too Large", "Arquivo vazio ou maior que 250 MB"); return;
        }
        String name;
        try { name = URLDecoder.decode(queryParam(target, "name"), "UTF-8"); }
        catch (Exception invalidName) { respond(output, 400, "Bad Request", "Nome inválido"); return; }
        if (name == null || name.length() == 0) { respond(output, 400, "Bad Request", "Nome inválido"); return; }
        File destination = destinationFor(name);
        if (destination == null) { respond(output, 415, "Unsupported Media Type", "Envie somente áudio ou imagem"); return; }
        File parent = destination.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) { respond(output, 507, "Insufficient Storage", "Não foi possível criar a pasta"); return; }
        StatFs storage = new StatFs(parent.getAbsolutePath());
        long freeBytes = storage.getAvailableBlocksLong() * storage.getBlockSizeLong();
        if (freeBytes < length + 8L * 1024L * 1024L) {
            respond(output, 507, "Insufficient Storage", "Há pouco espaço livre na TV"); return;
        }
        File partial = new File(parent, destination.getName() + ".part");
        try {
            copyExactly(input, partial, length);
            if (destination.exists()) destination = uniqueFile(parent, destination.getName());
            if (!partial.renameTo(destination)) throw new java.io.IOException("Não foi possível finalizar o arquivo");
        } catch (Exception error) {
            if (partial.exists()) partial.delete();
            respond(output, 500, "Internal Server Error", "A transferência falhou");
            throw error;
        }
        respond(output, 201, "Created", "Recebido: " + destination.getName());
        final File received = destination;
        MediaScannerConnection.scanFile(context, new String[]{received.getAbsolutePath()}, null,
                (path, uri) -> { if (listener != null) listener.onFileReceived(received); });
    }

    /**
     * [vibe AUDIT-EXTERNO-01 H1] Mesmo contrato de RemoteCommandServer.readHeaders:
     * prazo TOTAL + soTimeout dinâmico; estouro vira SocketTimeoutException (o
     * loop de accept ignora em silêncio, sem inundar o log sob ataque).
     */
    private static String readHeaders(InputStream input, Socket socket, long totalMs) throws Exception {
        long deadline = System.currentTimeMillis() + totalMs;
        byte[] bytes = new byte[MAX_HEADER_BYTES];
        int count = 0;
        while (count < bytes.length) {
            long left = deadline - System.currentTimeMillis();
            if (left <= 0) throw new java.net.SocketTimeoutException("Prazo total dos headers estourado");
            socket.setSoTimeout((int) Math.min(left, totalMs));
            int value = input.read();
            if (value < 0) break;
            bytes[count++] = (byte) value;
            if (count >= 4 && bytes[count - 4] == '\r' && bytes[count - 3] == '\n'
                    && bytes[count - 2] == '\r' && bytes[count - 1] == '\n')
                return new String(bytes, 0, count, "ISO-8859-1");
        }
        throw new java.io.IOException("HTTP headers are incomplete or too large");
    }

    /**
     * [vibe AUDIT-EXTERNO-01 H2] PIN do transfer com compare em tempo constante
     * e lockout 5/60 s, espelhando RemoteCommandServer (sem acoplar os pacotes).
     * Igual ao Remote: PIN correto é honrado mesmo durante um lockout ativo —
     * o bloqueio existe só contra chutes errados.
     */
    private boolean authorize(String token, OutputStream output) throws Exception {
        long now = System.currentTimeMillis();
        if (pinMatches(pairingCode, token)) {
            failedAttempts = 0;
            lockedUntilMs = 0L;
            return true;
        }
        if (now < lockedUntilMs) {
            long seconds = Math.max(1L, (lockedUntilMs - now + 999L) / 1000L);
            respond(output, 429, "Too Many Requests", "Muitas tentativas. Aguarde " + seconds + " s.");
            return false;
        }
        failedAttempts++;
        if (failedAttempts >= MAX_FAILED_ATTEMPTS) {
            lockedUntilMs = now + LOCKOUT_MS;
            failedAttempts = 0;
            Log.w(TAG, "Transfer PIN locked after repeated failures");
        }
        respond(output, 403, "Forbidden", "Código incorreto");
        return false;
    }

    /** Varredura de tamanho fixo, sem early-return por byte (sem medição de tempo). */
    private static boolean pinMatches(String expected, String provided) {
        if (expected == null || provided == null || expected.length() == 0) return false;
        int diff = expected.length() ^ provided.length(); // [review] comprimentos diferentes ja reprovam
        int n = Math.max(expected.length(), provided.length());
        for (int i = 0; i < n; i++) {
            char e = i < expected.length() ? expected.charAt(i) : 0x2A;
            char p = i < provided.length() ? provided.charAt(i) : 0x2B;
            diff |= e ^ p;
        }
        return diff == 0;
    }

    /**
     * [vibe AUDIT-EXTERNO-01 M2] Valor real da query (?a=b&c=d). O antigo
     * indexOf("name=")+5 devolvia lixo ("oad?foo=bar") quando o parâmetro não
     * existia e colava parâmetros seguintes no nome do arquivo.
     */
    private static String queryParam(String target, String wanted) {
        int question = target.indexOf('?');
        if (question < 0) return null;
        for (String pair : target.substring(question + 1).split("&")) {
            int equals = pair.indexOf('=');
            if (equals > 0 && wanted.equals(pair.substring(0, equals))) return pair.substring(equals + 1);
        }
        return null;
    }

    private static String headerValue(String[] lines, String wanted) {
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0 && wanted.equalsIgnoreCase(line.substring(0, colon).trim()))
                return line.substring(colon + 1).trim();
        }
        return "";
    }

    private static long contentLength(String[] lines) {
        try { return Long.parseLong(headerValue(lines, "content-length")); }
        catch (NumberFormatException ignored) { return -1L; }
    }

    private static void copyExactly(InputStream input, File file, long count) throws Exception {
        FileOutputStream output = new FileOutputStream(file);
        try {
            byte[] bytes = new byte[8192];
            long remaining = count;
            while (remaining > 0) {
                int read = input.read(bytes, 0, (int)Math.min(bytes.length, remaining));
                if (read < 0) throw new java.io.IOException("Transfer ended early");
                output.write(bytes, 0, read);
                remaining -= read;
            }
            output.getFD().sync();
        } finally { output.close(); }
    }

    private static File destinationFor(String rawName) {
        if (rawName == null) return null;
        String name = rawName.substring(Math.max(rawName.lastIndexOf('/'), rawName.lastIndexOf('\\')) + 1)
                .replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (name.length() == 0 || name.startsWith(".") || name.length() > 200) return null; // teto evita FileNotFoundException
        String lower = name.toLowerCase(Locale.US);
        String directory;
        if (lower.matches(".*\\.(mp3|m4a|aac|ogg|wav|flac|opus)$")) directory = Environment.DIRECTORY_MUSIC;
        else if (lower.matches(".*\\.(jpg|jpeg|png|webp)$")) directory = Environment.DIRECTORY_PICTURES;
        else return null;
        return new File(new File(Environment.getExternalStoragePublicDirectory(directory), "PhilcoOS"), name);
    }

    private static File uniqueFile(File parent, String name) {
        String stem = name, extension = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { stem = name.substring(0, dot); extension = name.substring(dot); }
        int suffix = 2;
        File candidate;
        do { candidate = new File(parent, stem + " (" + suffix++ + ")" + extension); }
        while (candidate.exists());
        return candidate;
    }

    private static String htmlPage() {
        return "<!doctype html><html><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<meta charset='utf-8'><title>PhilcoOS</title><style>body{font:18px sans-serif;background:#17191d;color:#f5efe3;margin:24px}"
                + "main{max-width:560px;margin:auto;background:#24262a;border:1px solid #d8b867;border-radius:20px;padding:22px}"
                + "input,button{font:inherit;margin:10px 0;width:100%;padding:14px;box-sizing:border-box;border-radius:12px}"
                + "button{background:#e2c16f;border:0;color:#211b12;font-weight:bold}small{color:#c9c3b8}</style>"
                + "<main><h2>Enviar para PhilcoOS</h2><p>Escolha uma música ou foto e digite o código mostrado na TV.</p>"
                + "<input id='code' inputmode='numeric' maxlength='6' placeholder='Código de 6 dígitos'>"
                + "<input id='file' type='file' accept='audio/*,image/jpeg,image/png,image/webp'>"
                + "<button onclick='sendFile()'>Enviar arquivo</button><small id='status'>Conectado somente à rede local</small></main>"
                + "<script>function sendFile(){var f=document.getElementById('file').files[0],c=document.getElementById('code').value;"
                + "if(!f||c.length!==6){alert('Escolha um arquivo e digite o código da TV.');return;}"
                + "var x=new XMLHttpRequest();x.open('POST','/upload?name='+encodeURIComponent(f.name));"
                + "x.setRequestHeader('X-Philco-Key',c);x.setRequestHeader('Content-Type','application/octet-stream');"
                + "x.onload=function(){document.getElementById('status').textContent=x.responseText;};"
                + "x.onerror=function(){document.getElementById('status').textContent='Falha de conexão. Verifique se celular e TV estão na mesma rede.';};"
                + "document.getElementById('status').textContent='Enviando '+f.name+'…';x.send(f);}</script></html>";
    }

    private static void respond(OutputStream output, int code, String reason, String body) throws Exception {
        respond(output, code, reason, body, "text/plain; charset=utf-8");
    }

    private static void respond(OutputStream output, int code, String reason, String body, String type) throws Exception {
        byte[] bytes = body.getBytes("UTF-8");
        String headers = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: " + type
                + "\r\nContent-Length: " + bytes.length + "\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n";
        output.write(headers.getBytes("ISO-8859-1"));
        output.write(bytes);
        output.flush();
    }

    private static String localAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces != null && interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();
            if (!network.isUp()) continue; // [review] ignora interface DOWN/virtual (url inalquecavel)
            Enumeration<InetAddress> addresses = network.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress address = addresses.nextElement();
                if (address instanceof Inet4Address && !address.isLoopbackAddress()) return address.getHostAddress();
            }
        }
        throw new IllegalStateException("A TV não tem endereço IPv4 na rede local");
    }

    void close() {
        closed = true;
        if (server != null) try { server.close(); } catch (Exception ignored) { }
    }
}
