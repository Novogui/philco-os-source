package com.philco.dynbar.remote;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Helpers puros para a rede de speakers sincronizados (HTTP Range 206, MIME e
 * registro de speakers ativos com TTL). Sem dependencias Android para rodar na JVM.
 */
final class SpeakerSyncHelper {

    static final int MAX_SPEAKERS = 16;
    static final long SPEAKER_TTL_MS = 8000L;

    static final class ByteRange {
        final long start;
        final long end;
        final boolean valid;

        ByteRange(long start, long end, boolean valid) {
            this.start = start;
            this.end = end;
            this.valid = valid;
        }
    }

    static final class Speaker {
        final String id;
        String name;
        String ip;
        long lastSeenMs;
        int driftMs;

        Speaker(String id, String name, String ip, long lastSeenMs, int driftMs) {
            this.id = id;
            this.name = name;
            this.ip = ip;
            this.lastSeenMs = lastSeenMs;
            this.driftMs = driftMs;
        }
    }

    private final Map<String, Speaker> speakers = new LinkedHashMap<String, Speaker>();

    /** Faz o parse de cabecalhos {@code Range: bytes=start-end}. */
    static ByteRange parseRange(String header, long totalLength) {
        if (totalLength <= 0) return new ByteRange(0, -1, false);
        if (header == null || header.length() == 0) return new ByteRange(0, totalLength - 1, true);
        String trimmed = header.trim().toLowerCase(Locale.US);
        if (!trimmed.startsWith("bytes=")) return new ByteRange(0, -1, false);
        String spec = trimmed.substring(6).trim();
        int comma = spec.indexOf(',');
        if (comma >= 0) spec = spec.substring(0, comma).trim();
        int dash = spec.indexOf('-');
        if (dash < 0) return new ByteRange(0, -1, false);
        String left = spec.substring(0, dash).trim();
        String right = spec.substring(dash + 1).trim();
        try {
            if (left.length() == 0) {
                if (right.length() == 0) return new ByteRange(0, -1, false);
                long suffix = Long.parseLong(right);
                if (suffix <= 0) return new ByteRange(0, -1, false);
                long start = Math.max(0L, totalLength - suffix);
                return new ByteRange(start, totalLength - 1, true);
            }
            long start = Long.parseLong(left);
            long end = right.length() == 0 ? totalLength - 1 : Long.parseLong(right);
            if (start < 0 || start >= totalLength || end < start) return new ByteRange(0, -1, false);
            if (end >= totalLength) end = totalLength - 1;
            return new ByteRange(start, end, true);
        } catch (NumberFormatException ignored) {
            return new ByteRange(0, -1, false);
        }
    }

    static String mimeForName(String nameOrPath) {
        if (nameOrPath == null) return "audio/mpeg";
        String lower = nameOrPath.toLowerCase(Locale.US);
        if (lower.endsWith(".m4a") || lower.endsWith(".mp4")) return "audio/mp4";
        if (lower.endsWith(".aac")) return "audio/aac";
        if (lower.endsWith(".ogg") || lower.endsWith(".opus")) return "audio/ogg";
        if (lower.endsWith(".wav")) return "audio/wav";
        if (lower.endsWith(".flac")) return "audio/flac";
        return "audio/mpeg";
    }

    static String cleanSpeakerName(String raw) {
        if (raw == null) return "Speaker";
        String cleaned = raw.replaceAll("[\\r\\n\\t]+", " ").trim();
        if (cleaned.length() == 0) return "Speaker";
        return cleaned.length() > 24 ? cleaned.substring(0, 24) : cleaned;
    }

    synchronized void touch(String id, String name, String ip, long nowMs, int driftMs) {
        pruneLocked(nowMs);
        if (id == null || id.length() == 0) return;
        String safeId = id.length() > 36 ? id.substring(0, 36) : id;
        Speaker existing = speakers.get(safeId);
        if (existing != null) {
            existing.name = cleanSpeakerName(name);
            existing.ip = ip == null ? "" : ip;
            existing.lastSeenMs = nowMs;
            existing.driftMs = driftMs;
            return;
        }
        if (speakers.size() >= MAX_SPEAKERS) {
            Iterator<String> it = speakers.keySet().iterator();
            if (it.hasNext()) { it.next(); it.remove(); }
        }
        speakers.put(safeId, new Speaker(safeId, cleanSpeakerName(name), ip == null ? "" : ip, nowMs, driftMs));
    }

    synchronized void remove(String id, long nowMs) {
        pruneLocked(nowMs);
        if (id != null) speakers.remove(id);
    }

    synchronized void clear() {
        speakers.clear();
    }

    synchronized int count(long nowMs) {
        pruneLocked(nowMs);
        return speakers.size();
    }

    synchronized List<Speaker> snapshot(long nowMs) {
        pruneLocked(nowMs);
        List<Speaker> out = new ArrayList<Speaker>(speakers.size());
        for (Speaker s : speakers.values()) {
            out.add(new Speaker(s.id, s.name, s.ip, s.lastSeenMs, s.driftMs));
        }
        return out;
    }

    private void pruneLocked(long nowMs) {
        for (Iterator<Map.Entry<String, Speaker>> it = speakers.entrySet().iterator(); it.hasNext(); ) {
            if (nowMs - it.next().getValue().lastSeenMs > SPEAKER_TTL_MS) it.remove();
        }
    }
}
