package com.philco.ultra777.home;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Family-safe headline filter. Runs only while loading/refreshing news, never while drawing.
 * Pure Java so the exact production code can also be exercised by the offline harness.
 */
final class NewsContentFilter {
    private NewsContentFilter() {}

    /* Short words require a full-token match: this avoids "analise", "sexta" and "computa". */
    private static final Set<String> EXACT_WORDS = new HashSet<String>(Arrays.asList(
            "cu", "cus", "cuzao", "cuzoes", "cuzinho", "porra", "porras", "prr", "prra",
            "caralho", "caralhos", "caralhada", "caralhadas", "merda", "merdas", "merdinha",
            "bosta", "bostas", "bostinha", "puta", "putas", "puto", "putos", "pvta",
            "putaria", "putarias", "cacete", "cacetes", "foda", "fodas", "foder", "fode",
            "fodeu", "fodido", "fodida", "fodidos", "fodidas", "fudendo", "fudido", "fudida",
            "buceta", "bucetas", "bucetinha", "xoxota", "xoxotas", "xavasca", "perereca", "ppk",
            "piroca", "pirocas", "penis", "vagina", "vaginas", "clitoris", "vulva", "vulvas",
            "anus", "anal", "testiculo", "testiculos", "escroto", "escrotos", "scrotum",
            "genital", "genitais", "genitalia", "bunda", "bundas", "bundao", "sexo", "sexos",
            "sextape", "nude", "nudes", "nu", "nus", "nua", "nuas", "pelado", "pelada",
            "pelados", "peladas", "transar", "transa", "transou", "transando", "orgasmo",
            "orgasmos", "fetiche", "fetiches", "sensual", "erotico", "erotica", "porn", "porno",
            "pornos", "pornografia", "seio", "seios", "hentai", "xvideos", "xnxx", "pornhub", "onlyfans", "fuck", "fucked",
            "fucking", "fucker", "motherfucker", "shit", "shits", "bullshit", "bitch", "bitches",
            "asshole", "assholes", "bastard", "bastards", "cunt", "cunts", "pussy", "pussies",
            "sex", "sexy", "naked", "orgasm", "testicle", "testicles", "boob", "boobs", "tits",
            "mierda", "carajo", "joder", "jodido", "jodida", "chingada", "chingado", "cojones",
            "culo", "culos", "polla", "pollas", "mamada", "mamadas"
    ));

    /* Unambiguous stems may also be searched with separators removed (p.o.r.r.a, p0rr4). */
    private static final String[] FRAGMENTS = {
            "porra", "prra", "prr", "merda", "bosta", "caralh", "cralh", "bucet", "bceta", "xoxot",
            "xavasc", "pererec", "piroc", "penis", "pnis", "vagin", "clitoris", "testicul",
            "escrot", "genital", "cuzao", "cuzinh", "cacete", "foda", "foder", "fudendo",
            "sexo", "sexual", "sextape", "porn", "porno", "pornograf", "pornhub", "onlyfans", "xvideos",
            "xnxx", "nudes", "pelada", "pelado", "transando", "masturb", "orgasm", "ejacul",
            "erecao", "erectil", "erotic", "fetiche", "pedofil", "incest", "fuck", "motherfucker",
            "bullshit", "asshole", "bitch", "pussy", "cunt", "mierda", "carajo", "joder", "chingad",
            "cojones", "mamada"
    };

    /* The observed "p...." form has no letters left after punctuation is removed. */
    private static final Pattern MASKED_P = Pattern.compile(
            "(?<![a-z0-9])p\\s*(?:[._*?-]+\\s*){2,}a?(?![a-z0-9])");
    private static final Pattern SEPARATED_CU = Pattern.compile(
            "(?<![a-z0-9])c[\\s._*?-]+u(?![a-z0-9])");

    static boolean hasExplicitContent(String value) {
        if (value == null || value.length() == 0) return false;
        String lower = value.toLowerCase(Locale.ROOT);
        if (MASKED_P.matcher(lower).find() || SEPARATED_CU.matcher(lower).find()) return true;

        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        StringBuilder words = new StringBuilder(decomposed.length());
        StringBuilder compact = new StringBuilder(decomposed.length());
        boolean space = false;
        for (int i = 0; i < decomposed.length(); i++) {
            char c = decomposed.charAt(i);
            int type = Character.getType(c);
            if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                    || type == Character.ENCLOSING_MARK) continue;
            c = normalizeLeet(c);
            if (Character.isLetter(c)) {
                words.append(c);
                compact.append(c);
                space = false;
            } else if (!space && words.length() > 0) {
                words.append(' ');
                space = true;
            }
        }

        String normalizedWords = words.toString();
        String normalizedCompact = compact.toString();
        for (String fragment : FRAGMENTS) {
            if (normalizedWords.contains(fragment) || normalizedCompact.contains(fragment)) return true;
        }
        if (EXACT_WORDS.isEmpty()) return false;
        int start = 0;
        for (int i = 0; i <= normalizedWords.length(); i++) {
            if (i != normalizedWords.length() && normalizedWords.charAt(i) != ' ') continue;
            if (i > start && EXACT_WORDS.contains(normalizedWords.substring(start, i))) return true;
            start = i + 1;
        }
        return false;
    }

    private static char normalizeLeet(char c) {
        switch (c) {
            case '@': case '4': return 'a';
            case '3': return 'e';
            case '1': case '!': case '|': return 'i';
            case '0': return 'o';
            case '5': case '$': return 's';
            case '7': case '+': return 't';
            case '8': return 'b';
            case '6': case '9': return 'g';
            default: return c;
        }
    }
}
