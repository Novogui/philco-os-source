package com.philco.dynbar.media;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Helpers puros (sem dependencia de Context/Activity/View) extraidos de
 * {@link MusicActivity} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento; a delegacao
 * no MusicActivity nao altera nenhuma rota de biblioteca/playback.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE).
 */
public final class MusicMetadataHelpers {

    private MusicMetadataHelpers() { }

    /** Normaliza texto: remove acentos, lowercase, trim. */
    public static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }

    /** Texto desconhecido/vazio? */
    public static boolean isUnknown(String value) {
        if (value == null) return true;
        String trimmed = value.trim();
        if (trimmed.length() == 0) return true;
        return "<unknown>".equalsIgnoreCase(trimmed)
                || "unknown".equalsIgnoreCase(trimmed)
                || "Artista desconhecido".equalsIgnoreCase(trimmed)
                || "Faixa sem título".equalsIgnoreCase(trimmed);
    }

    /** Metadado seguro: desconhecido -> "". */
    public static String safeMetadata(String value) {
        return isUnknown(value) ? "" : value.trim();
    }

    /** Remove prefixo "artista - " do titulo quando presente. */
    public static String stripArtistPrefix(String title, String artist) {
        if (isUnknown(title) || isUnknown(artist)) return title == null ? "" : title;
        String prefix = artist.trim() + " - ";
        if (title.regionMatches(true, 0, prefix, 0, prefix.length()))
            return title.substring(prefix.length()).trim();
        return title;
    }

    /** Parseia nome de arquivo "artista - titulo.ext" em [titulo, artista]. */
    public static String[] parseFilename(String path) {
        if (path == null || path.length() == 0) return new String[] {"", ""};
        String name = path.substring(path.lastIndexOf('/') + 1)
                .replaceFirst("(?i)\\.(mp3|m4a|aac|flac|ogg|opus|wav|wma|3gp)$", "").trim();
        int separator = name.indexOf(" - ");
        if (separator > 0 && separator < name.length() - 3)
            return new String[] {name.substring(separator + 3).trim(), name.substring(0, separator).trim()};
        return new String[] {name, ""};
    }

    /** Direcao de D-pad analogico (hat/stick) para -1/0/1. */
    public static int padDirection(float hat, float stick) {
        if (hat < -0.5f || stick < -0.4f) return -1;
        if (hat > 0.5f || stick > 0.4f) return 1;
        return 0;
    }
}