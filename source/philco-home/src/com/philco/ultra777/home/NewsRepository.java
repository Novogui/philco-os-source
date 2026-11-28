package com.philco.ultra777.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.HttpsURLConnection;

/**
 * Etapa 4 — Noticias leves para a Home.
 *
 * Busca manual de um feed RSS (G1) com TLS 1.2 (reutiliza Tls12SocketFactory),
 * parsea apenas titulo/fonte/horario com XmlPullParser, cache em SharedPreferences
 * (sem imagens, sem download de paginas inteiras). Atualizacao apenas por acao do
 * usuario (OK na faixa de noticias); offline mostra cache + aviso.
 */
final class NewsRepository {
    static final String FEED_URL = "https://g1.globo.com/rss/g1/";

    private static final String PREFS = "philco_news";
    private static final String KEY_TITLES = "titles";
    private static final String KEY_SOURCE = "source";
    private static final String KEY_UPDATED = "updated";
    private static final int MAX_ITEMS = 6;
    private static final int MAX_BYTES = 256 * 1024;
    private static final int TIMEOUT_MS = 8000;

    static final class Snapshot {
        final String source;
        final long updatedAt;
        final List<String> titles;
        final boolean fromCache;
        final String error;

        Snapshot(String source, long updatedAt, List<String> titles, boolean fromCache, String error) {
            this.source = source == null ? "Noticias" : source;
            this.updatedAt = updatedAt;
            this.titles = titles == null ? new ArrayList<String>() : titles;
            this.fromCache = fromCache;
            this.error = error;
        }

        boolean hasTitles() { return !titles.isEmpty(); }
    }

    static Snapshot loadCached(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String source = prefs.getString(KEY_SOURCE, "G1");
        long updated = prefs.getLong(KEY_UPDATED, 0L);
        String raw = prefs.getString(KEY_TITLES, "");
        List<String> titles = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split("\\n");
            for (String p : parts) {
                if (p != null && p.trim().length() > 0) titles.add(p.trim());
            }
        }
        return new Snapshot(source, updated, titles, true, titles.isEmpty() ? "Sem cache" : null);
    }

    static Snapshot refresh(Context context) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(FEED_URL);
            connection = (HttpURLConnection) url.openConnection();
            if (connection instanceof HttpsURLConnection) {
                ((HttpsURLConnection) connection).setSSLSocketFactory(
                        Tls12SocketFactory.getInstance(context.getApplicationContext()));
            }
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", "PhilcoOS/777");
            connection.setInstanceFollowRedirects(true);

            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                Snapshot cached = loadCached(context);
                return new Snapshot(cached.source, cached.updatedAt, cached.titles, true, "HTTP " + code);
            }

            List<String> titles = new ArrayList<String>();
            String source = "G1";
            InputStream bounded = new BoundedInputStream(connection.getInputStream(), MAX_BYTES);
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(bounded, "UTF-8");
            int event = parser.getEventType();
            boolean inItem = false;
            String currentTag = null;
            StringBuilder text = new StringBuilder();
            while (event != XmlPullParser.END_DOCUMENT && titles.size() < MAX_ITEMS) {
                if (event == XmlPullParser.START_TAG) {
                    currentTag = parser.getName();
                    if ("item".equals(currentTag)) {
                        inItem = true;
                        text.setLength(0);
                    } else if ("channel".equals(currentTag) && !inItem) {
                        // nothing
                    } else if ("title".equals(currentTag) && !inItem) {
                        // channel title
                    }
                } else if (event == XmlPullParser.TEXT) {
                    if (text.length() < 512) text.append(parser.getText());
                } else if (event == XmlPullParser.END_TAG) {
                    String tag = parser.getName();
                    if ("title".equals(tag) && inItem) {
                        String t = text.toString().trim();
                        if (t.length() > 0 && !isNoise(t)) titles.add(t);
                    } else if ("title".equals(tag) && !inItem && source.equals("G1")) {
                        String t = text.toString().trim();
                        if (t.length() > 0 && t.length() < 40) source = t;
                    } else if ("item".equals(tag)) {
                        inItem = false;
                    }
                    text.setLength(0);
                    currentTag = null;
                }
                event = parser.next();
            }

            if (titles.isEmpty()) {
                Snapshot c = loadCached(context);
                return new Snapshot(c.source, c.updatedAt, c.titles, true, "Sem itens");
            }

            SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            StringBuilder joined = new StringBuilder();
            for (String t : titles) {
                if (joined.length() > 0) joined.append('\n');
                joined.append(t);
            }
            prefs.edit()
                    .putString(KEY_TITLES, joined.toString())
                    .putString(KEY_SOURCE, source)
                    .putLong(KEY_UPDATED, System.currentTimeMillis())
                    .apply();

            return new Snapshot(source, System.currentTimeMillis(), titles, false, null);
        } catch (Throwable t) {
            Snapshot c = loadCached(context);
            String msg = (t.getMessage() != null && t.getMessage().length() > 0)
                    ? t.getMessage() : t.getClass().getSimpleName();
            if (msg.length() > 60) msg = msg.substring(0, 60);
            return new Snapshot(c.source, c.updatedAt, c.titles, true,
                    "Sem conexão: " + msg);
        } finally {
            if (connection != null) try { connection.disconnect(); } catch (Throwable ignored) {}
        }
    }

    private static boolean isNoise(String title) {
        String lower = title.toLowerCase();
        if (lower.startsWith("vídeos:") || lower.startsWith("videos:")) return true;
        if (lower.startsWith("assista aos telejornais")) return true;
        if (lower.startsWith("assista ao ")) return true;
        if (lower.contains("telejornais da tv")) return true;
        return false;
    }

    private static final class BoundedInputStream extends InputStream {
        private final InputStream base;
        private int remaining;

        BoundedInputStream(InputStream base, int limit) {
            this.base = base;
            this.remaining = limit;
        }

        @Override
        public int read() throws IOException {
            if (remaining <= 0) return -1;
            int b = base.read();
            if (b >= 0) remaining--;
            return b;
        }

        @Override
        public int read(byte[] buffer, int off, int len) throws IOException {
            if (remaining <= 0) return -1;
            int toRead = Math.min(len, remaining);
            int n = base.read(buffer, off, toRead);
            if (n > 0) remaining -= n;
            return n;
        }

        @Override
        public void close() throws IOException { base.close(); }
    }
}
