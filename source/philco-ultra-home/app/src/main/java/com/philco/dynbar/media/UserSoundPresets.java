package com.philco.dynbar.media;

import java.util.ArrayList;
import java.util.List;

/**
 * Codec dos presets de EQ salvos pelo dono (PHILCOOS-EQ-02). Um preset por
 * segmento "id|nome|b1,b2,b3,b4,b5,b6,b7|bass|treble", presets separados por ';'.
 * Puro Java (sem classes Android) para ser testável em JVM — os nomes são gerados
 * pelo app ("Meu EQ N") e nunca contêm '|' nem ';'.
 */
final class UserSoundPresets {
    /** Um preset salvo: 7 bandas + grave + agudo. */
    static final class Preset {
        final String id;
        final String name;
        final int[] bands;
        final int bass;
        final int treble;

        Preset(String id, String name, int[] bands, int bass, int treble) {
            this.id = id;
            this.name = name;
            this.bands = bands;
            this.bass = bass;
            this.treble = treble;
        }
    }

    private UserSoundPresets() { }

    /** Decodifica tolerante: null/vazio → lista vazia; segmento inválido é pulado. */
    static List<Preset> decode(String raw) {
        List<Preset> presets = new ArrayList<Preset>();
        if (raw == null || raw.length() == 0) return presets;
        for (String segment : raw.split(";")) {
            Preset preset = parseSegment(segment);
            if (preset != null) presets.add(preset);
        }
        return presets;
    }

    static String encode(List<Preset> presets) {
        StringBuilder out = new StringBuilder();
        for (Preset preset : presets) {
            if (out.length() > 0) out.append(';');
            out.append(preset.id).append('|').append(preset.name).append('|');
            for (int i = 0; i < preset.bands.length; i++) {
                if (i > 0) out.append(',');
                out.append(preset.bands[i]);
            }
            out.append('|').append(preset.bass).append('|').append(preset.treble);
        }
        return out.toString();
    }

    private static Preset parseSegment(String segment) {
        if (segment == null) return null;
        String[] parts = segment.split("\\|", -1);
        if (parts.length != 5 || parts[0].isEmpty() || parts[1].isEmpty()) return null;
        int[] bands = parseBands(parts[2]);
        if (bands == null) return null;
        try {
            return new Preset(parts[0], parts[1], bands,
                    clamp(Integer.parseInt(parts[3].trim())),
                    clamp(Integer.parseInt(parts[4].trim())));
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private static int[] parseBands(String raw) {
        String[] parts = raw.split(",");
        if (parts.length != 7) return null;
        int[] bands = new int[7];
        try {
            for (int i = 0; i < 7; i++) bands[i] = clamp(Integer.parseInt(parts[i].trim()));
        } catch (NumberFormatException error) {
            return null;
        }
        return bands;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
