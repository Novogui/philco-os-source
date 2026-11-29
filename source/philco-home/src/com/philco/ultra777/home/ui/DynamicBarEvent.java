package com.philco.ultra777.home.ui;

/**
 * Immutable Dynamic Bar event. Pure Java: no Android, no View, no Context.
 *
 * <p>P0 events are persistent until their owner clears them. P1 events carry a
 * time-to-live and are replaced by a newer event of the same type.</p>
 */
public final class DynamicBarEvent {

    public enum Type { MUTE, WIFI_OFF, GAMING, TRANSFER, REMOTE, VOLUME, TRACK, NEWS }

    public static final int PRIORITY_P0 = 0;
    public static final int PRIORITY_P1 = 1;

    private final Type type;
    private final int priority;
    private final String title;
    private final String detail;
    private final long ttlMs;

    public DynamicBarEvent(Type type, int priority, String title, String detail, long ttlMs) {
        if (type == null) throw new IllegalArgumentException("type == null");
        this.type = type;
        this.priority = priority;
        this.title = title == null ? "" : title;
        this.detail = detail == null ? "" : detail;
        this.ttlMs = ttlMs < 0L ? 0L : ttlMs;
    }

    // ── P0: persistent states ────────────────────────────────────────────────
    public static DynamicBarEvent muted() {
        return new DynamicBarEvent(Type.MUTE, PRIORITY_P0, "Áudio silenciado", "", 0L);
    }

    public static DynamicBarEvent wifiOff() {
        return new DynamicBarEvent(Type.WIFI_OFF, PRIORITY_P0, "Sem conexão Wi-Fi", "", 0L);
    }

    public static DynamicBarEvent gaming() {
        return new DynamicBarEvent(Type.GAMING, PRIORITY_P0, "GAMING · Moonlight", "", 0L);
    }

    public static DynamicBarEvent transfer() {
        return new DynamicBarEvent(Type.TRANSFER, PRIORITY_P0, "Transferência Wi-Fi ativa", "", 0L);
    }

    public static DynamicBarEvent remote(String pin) {
        return new DynamicBarEvent(Type.REMOTE, PRIORITY_P0, "Central remota",
                pin == null ? "" : pin, 0L);
    }

    // ── P1: transient feedback ───────────────────────────────────────────────
    public static final long TTL_VOLUME_MS = 1800L;
    public static final long TTL_TRACK_MS = 2600L;
    public static final long TTL_NEWS_MS = 3000L;

    public static DynamicBarEvent volume(int percent) {
        return new DynamicBarEvent(Type.VOLUME, PRIORITY_P1, "Volume",
                Math.max(0, Math.min(100, percent)) + "%", TTL_VOLUME_MS);
    }

    public static DynamicBarEvent track(String trackTitle, boolean playing) {
        return new DynamicBarEvent(Type.TRACK, PRIORITY_P1,
                trackTitle == null || trackTitle.length() == 0 ? "Música" : trackTitle,
                playing ? "tocando" : "pausada", TTL_TRACK_MS);
    }

    public static DynamicBarEvent news(String headline) {
        return new DynamicBarEvent(Type.NEWS, PRIORITY_P1, "Notícias",
                headline == null ? "" : headline, TTL_NEWS_MS);
    }

    public Type getType() { return type; }
    public int getPriority() { return priority; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }
    public long getTtlMs() { return ttlMs; }
    public boolean isPersistent() { return priority == PRIORITY_P0; }
}
