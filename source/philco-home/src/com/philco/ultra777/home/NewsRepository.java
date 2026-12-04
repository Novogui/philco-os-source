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
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;

/**
 * Etapa 4 — Noticias leves para a Home.
 *
 * Busca manual de feeds RSS de mercado/financas (Money Times Mercados,
 * InfoMoney, Valor) em paralelo, com TLS 1.2 (reutiliza Tls12SocketFactory),
 * parseando apenas titulo/fonte/horario com XmlPullParser, cache em
 * SharedPreferences (sem imagens, sem download de paginas inteiras).
 * Atualizacao apenas por acao do usuario (OK na faixa de noticias); offline
 * mostra cache + aviso.
 *
 * Politica editorial (pedido do usuario): somente mercado/acoes/cambio/juros.
 * O filtro {@link #isNoise(String)} normaliza acentos e descarta fofoca,
 * politica partidaria, crimes/golpes, violencia, loteria/apostas, promocao
 * de produto e conteudo indecente.
 */
final class NewsRepository {
    private static final class Feed {
        final String url;
        final String label;

        Feed(String url, String label) {
            this.url = url;
            this.label = label;
        }
    }

    /**
     * Feeds internacionais (pedido do dono: "mais internacionais"), nesta ordem
     * de prioridade. [vibe] 01/12: revertido o set de economia (Money Times/
     * InfoMoney/Valor) — o dono pediu pauta internacional sem fofoca; o filtro
     * editorial (isNoise) continua em todos. URLs 200 diretos, sem redirect.
     */
    private static final Feed[] FEEDS = {
            new Feed("https://g1.globo.com/rss/g1/mundo/", "G1 Mundo"),
            new Feed("https://feeds.bbci.co.uk/portuguese/rss.xml", "BBC Brasil"),
            new Feed("https://rss.dw.com/rdf/rss-br-all", "DW Brasil"),
    };

    private static final String PREFS = "philco_news";
    private static final String KEY_TITLES = "titles";
    private static final String KEY_SOURCE = "source";
    private static final String KEY_UPDATED = "updated";
    private static final int MAX_ITEMS = 8;
    private static final int MAX_BYTES = 256 * 1024;
    private static final int TIMEOUT_MS = 8000;
    /** Prazo total de todos os feeds em paralelo antes de desistir de um deles. */
    private static final int JOIN_BUDGET_MS = 14000;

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
        String source = prefs.getString(KEY_SOURCE, "Mercado");
        long updated = prefs.getLong(KEY_UPDATED, 0L);
        String raw = prefs.getString(KEY_TITLES, "");
        List<String> titles = new ArrayList<String>();
        if (raw != null && raw.length() > 0) {
            String[] parts = raw.split("\\n");
            for (String p : parts) {
                if (p != null && p.trim().length() > 0 && !isNoise(p.trim())) titles.add(p.trim());
            }
        }
        return new Snapshot(source, updated, titles, true, titles.isEmpty() ? "Sem cache" : null);
    }

    static Snapshot refresh(Context context) {
        List<String[]> results = new ArrayList<String[]>(); // {label, titlesJoined}
        List<Thread> workers = new ArrayList<Thread>();
        for (int i = 0; i < FEEDS.length; i++) {
            final Feed feed = FEEDS[i];
            final String[] slot = new String[2];
            results.add(slot);
            Thread t = new Thread(new Runnable() {
                @Override public void run() {
                    slot[0] = feed.label;
                    slot[1] = fetchTitles(context, feed.url);
                }
            }, "news-" + feed.label);
            t.start();
            workers.add(t);
        }
        // Orçamento global (nao por thread): evita esperar ate 3x JOIN_BUDGET_MS.
        long deadline = System.currentTimeMillis() + JOIN_BUDGET_MS;
        for (Thread t : workers) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0) break;
            try { t.join(remaining); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }

        // Intercala os feeds (G1 Mundo -> BBC Brasil -> DW Brasil), deduplica e
        // respeita o filtro editorial.
        List<String> titles = new ArrayList<String>();
        Set<String> seen = new HashSet<String>();
        List<String> usedLabels = new ArrayList<String>();
        int cursor = 0;
        while (titles.size() < MAX_ITEMS) {
            boolean advanced = false;
            for (int i = 0; i < results.size() && titles.size() < MAX_ITEMS; i++) {
                String[] slot = results.get(i);
                if (slot == null || slot[1] == null || slot[1].length() == 0) continue;
                String[] items = slot[1].split("\\n");
                if (cursor < items.length) {
                    String t = items[cursor].trim();
                    String key = normalize(t);
                    if (t.length() > 0 && seen.add(key)) {
                        titles.add(t);
                        if (!usedLabels.contains(slot[0])) usedLabels.add(slot[0]);
                    }
                    advanced = true;
                }
            }
            if (!advanced) break;
            cursor++;
        }

        if (titles.isEmpty()) {
            Snapshot c = loadCached(context);
            return new Snapshot(c.source, c.updatedAt, c.titles, true, "Sem itens");
        }

        StringBuilder joined = new StringBuilder();
        for (String t : titles) {
            if (joined.length() > 0) joined.append('\n');
            joined.append(t);
        }
        StringBuilder label = new StringBuilder();
        for (String l : usedLabels) {
            if (label.length() > 0) label.append(" · ");
            label.append(l);
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putString(KEY_TITLES, joined.toString())
                .putString(KEY_SOURCE, label.toString())
                .putLong(KEY_UPDATED, System.currentTimeMillis())
                .apply();

        return new Snapshot(label.toString(), System.currentTimeMillis(), titles, false, null);
    }

    /** Baixa e parsea um feed, devolvendo os titulos (ja filtrados) separados por \n. */
    private static String fetchTitles(Context context, String feedUrl) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(feedUrl);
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
            if (code < 200 || code >= 300) return "";

            List<String> titles = new ArrayList<String>();
            InputStream bounded = new BoundedInputStream(connection.getInputStream(), MAX_BYTES);
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(bounded, "UTF-8");
            int event = parser.getEventType();
            boolean inItem = false;
            boolean inTitle = false;
            boolean inDescription = false;
            StringBuilder title = new StringBuilder();
            StringBuilder description = new StringBuilder();
            while (event != XmlPullParser.END_DOCUMENT && titles.size() < MAX_ITEMS * 2) {
                if (event == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    if ("item".equals(tag)) {
                        inItem = true;
                        title.setLength(0);
                        description.setLength(0);
                    } else if (inItem && "title".equals(tag)) {
                        inTitle = true;
                    } else if (inItem && ("description".equals(tag) || "encoded".equals(tag))) {
                        inDescription = true;
                    }
                } else if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
                    if (inTitle) {
                        appendLimited(title, parser.getText(), 512);
                    } else if (inDescription) {
                        // A manchete pode ser neutra enquanto o resumo traz o termo explicito.
                        appendLimited(description, parser.getText(), 2048);
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    String tag = parser.getName();
                    if ("title".equals(tag)) {
                        inTitle = false;
                    } else if ("description".equals(tag) || "encoded".equals(tag)) {
                        inDescription = false;
                    } else if ("item".equals(tag)) {
                        String t = title.toString().trim();
                        if (t.length() > 0 && !isNoise(t)
                                && !NewsContentFilter.hasExplicitContent(description.toString())) {
                            titles.add(t);
                        }
                        inItem = false;
                        inTitle = false;
                        inDescription = false;
                    }
                }
                event = parser.next();
            }
            StringBuilder out = new StringBuilder();
            for (String t : titles) {
                if (out.length() > 0) out.append('\n');
                out.append(t);
            }
            return out.toString();
        } catch (Throwable t) {
            // Diagnóstico: sem isso um feed fora do ar só "some" do rótulo.
            android.util.Log.w("NewsRepository", "Feed falhou: " + feedUrl + " ("
                    + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
            return "";
        } finally {
            if (connection != null) try { connection.disconnect(); } catch (Throwable ignored) {}
        }
    }

    /**
     * Filtro editorial: mantem so mercado/financas. Compara sem acentos e em
     * minusculas. Arrays alocados dentro do metodo sao aceitaveis aqui porque o
     * filtro roda no thread de refresh (nunca em onDraw); o volume e de dezenas
     * de titulos por atualizacao manual.
     */
    private static boolean isNoise(String title) {
        // loadCached() passa pelo mesmo filtro: termos novos removem manchetes antigas sem refresh.
        if (NewsContentFilter.hasExplicitContent(title)) return true;
        String lower = normalize(title);
        if (lower.startsWith("videos:")) return true;
        if (lower.startsWith("assista aos telejornais")) return true;
        if (lower.startsWith("assista ao ")) return true;
        if (lower.startsWith("webstor")) return true;
        if (lower.startsWith("quiz") || lower.startsWith("teste:")) return true;
        if (lower.contains("telejornais da tv")) return true;

        // Fofoca / celebridade / reality / novela
        final String[] gossip = {
                "bbb", "big brother", "a fazenda", "reality", "novela",
                "celebridade", "celebridades", "famoso", "famosos", "famosa", "famosas",
                "fofoca", "fofocas", "treta", "polemica", "vazou", "webstory",
        };
        // Conteudo indecente / escandalo sexual
        final String[] indecent = {
                "sexo", "sexual", "sexuais", "sextape", "nudes", "onlyfans",
                "porno", "pornografia", "erotico", "erotic", "pelada", "pelado",
                "seio", "traicao", "tiktok", "viralizou", "meme", "memes", "viral",
        };
        // Politica partidaria: ocupa o feed sem ser pauta de mercado. Nomes
        // (ex.: ministro da Fazenda) NAO entram: aparecem em manchete de dolar/juros.
        final String[] politics = {
                "eleicao", "eleicoes", "eleitoral", "eleitor", "candidato", "candidata",
                "presidenciavel", "presidente da republica", "partido", "congresso",
                "senado", "senador", "camara dos deputados", "deputado", "deputada",
                "vereador", "prefeito", "governador", "impeachment", "reeleicao",
                "stf", "supremo tribunal", "stf ",
        };
        // Lacunas populateares do filtro acima. Termos artificialmente amplos
        // ("governo", "politica", "camara") ficam de fora de proposito: aparecem
        // em pauta de mercado (politica monetaria, governo anuncia juros, etc.).
        final String[] politicsContext = {
                "politica partidaria", "partidarismo", "partidario", "partidaria",
                "campanha eleitoral", "comite politico",
                "politicagem", "filiacao partidaria", "palacio do planalto",
                "senado federal", "congressista", "congressistas",
        };
        // Crimes, golpes, violencia e gore (a manchete de loteria/prisao vinha do G1)
        final String[] crime = {
                "golpe", "golpes", "fraude", "fraudes", "estelionato", "esquema de",
                "assassinat", "homicid", "morto", "mortos", "morre", "matou",
                "baleado", "tiroteio", "sangue", "estupro", "atentado", "refem",
                "foi preso", "presa pela", "prisao", "detido", "policia", "operacao policial",
                "acidente", "tragedia", "desastre", "tornado", "enchente",
        };
        // Loteria, apostas e promocao de produto (InvestingPro/Black Friday apareceram no feed)
        final String[] promo = {
                "loteria", "mega-sena", "lotofacil", "apostas", "aposta esportiva",
                "cassino", "bet365", "black friday", "cyber monday", "investingpro",
                "cupom", "desconto", "promocao", "assinatura", "curso online", "webinar",
        };
        for (String k : gossip) if (lower.contains(k)) return true;
        for (String k : indecent) if (lower.contains(k)) return true;
        for (String k : politics) if (lower.contains(k)) return true;
        for (String k : politicsContext) if (lower.contains(k)) return true;
        for (String k : crime) if (lower.contains(k)) return true;
        for (String k : promo) if (lower.contains(k)) return true;
        return false;
    }

    private static void appendLimited(StringBuilder target, String value, int limit) {
        int remaining = limit - target.length();
        if (remaining <= 0 || value == null || value.length() == 0) return;
        target.append(value, 0, Math.min(value.length(), remaining));
    }

    /** Minusculas + sem acentos, para comparacao robusta de palavras-chave. */
    private static String normalize(String s) {
        String lower = s.toLowerCase();
        String form = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return form.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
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
