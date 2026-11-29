package com.philco.ultra777.home.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Deterministic priority arbiter for the Dynamic Bar. Pure Java (no Android),
 * so the whole decision table can be exercised by a plain {@code main()}.
 *
 * <p>Rules:</p>
 * <ol>
 *   <li>P0 always wins over P1 and the idle state.</li>
 *   <li>P0 never expires; only {@link #clear} removes it. Each event type owns
 *       one slot, so clearing one never removes another.</li>
 *   <li>Every P0 type stays registered; the most recent is displayed and the
 *       remaining ones are reported as a "+N" stack.</li>
 *   <li>P1 keeps one slot per type with its own TTL; the newest live event is
 *       displayed, so a different type replaces the previous one.</li>
 *   <li>Expired P1 events are pruned and can never reappear.</li>
 * </ol>
 */
public final class DynamicBarArbitrator {

    private static final class Entry {
        final DynamicBarEvent event;
        final long postedAtMs;

        Entry(DynamicBarEvent event, long postedAtMs) {
            this.event = event;
            this.postedAtMs = postedAtMs;
        }

        boolean isAlive(long nowMs) {
            return event.getTtlMs() == 0L || nowMs - postedAtMs < event.getTtlMs();
        }

        long expiresAtMs() {
            return postedAtMs + event.getTtlMs();
        }
    }

    /** Most recent first. At most one entry per {@link DynamicBarEvent.Type}. */
    private final ArrayList<Entry> persistent = new ArrayList<Entry>(5);
    private final EnumMap<DynamicBarEvent.Type, Entry> transientEntries =
            new EnumMap<DynamicBarEvent.Type, Entry>(DynamicBarEvent.Type.class);
    private String idleTitle = "PhilcoOS";
    private String idleDetail = "";

    /** Registers an event. P0 events move to the front; P1 events replace their own type. */
    public void post(DynamicBarEvent event, long nowMs) {
        if (event == null) return;
        Entry entry = new Entry(event, nowMs);
        if (event.isPersistent()) {
            removePersistent(event.getType());
            persistent.add(0, entry);
        } else {
            transientEntries.put(event.getType(), entry);
        }
    }

    /** Removes one event type (P0 or P1) without touching the others. */
    public void clear(DynamicBarEvent.Type type) {
        if (type == null) return;
        removePersistent(type);
        transientEntries.remove(type);
    }

    /** Removes every P1 event, keeping all P0 states intact. */
    public void clearTransient() {
        transientEntries.clear();
    }

    /** Idle (P2) content supplied by the controller: track, headline or source/output. */
    public void setIdle(String title, String detail) {
        this.idleTitle = title == null ? "" : title;
        this.idleDetail = detail == null ? "" : detail;
    }

    /** The state that must be on screen at {@code nowMs}. */
    public DynamicBarState resolve(long nowMs) {
        pruneExpired(nowMs);
        Entry top = persistent.isEmpty() ? null : persistent.get(0);
        if (top != null) {
            DynamicBarEvent event = top.event;
            return new DynamicBarState(kindOf(event.getType()), event.getTitle(), event.getDetail(),
                    DynamicBarEvent.PRIORITY_P0, persistent.size() - 1);
        }
        Entry newest = null;
        for (Entry entry : transientEntries.values()) {
            if (newest == null || entry.postedAtMs > newest.postedAtMs) newest = entry;
        }
        if (newest != null) {
            DynamicBarEvent event = newest.event;
            return new DynamicBarState(kindOf(event.getType()), event.getTitle(), event.getDetail(),
                    DynamicBarEvent.PRIORITY_P1, 0);
        }
        return DynamicBarState.idle(idleTitle, idleDetail);
    }

    /**
     * Absolute epoch-ms of the next P1 expiry, or {@code -1} when no timer is needed.
     * The controller schedules exactly one callback from this value.
     */
    public long nextExpiryAtMs(long nowMs) {
        long next = -1L;
        for (Entry entry : transientEntries.values()) {
            long at = entry.expiresAtMs();
            if (at <= nowMs) continue;
            if (next < 0L || at < next) next = at;
        }
        return next;
    }

    /** Number of registered P0 states (exposed for logging and tests). */
    public int persistentCount() { return persistent.size(); }

    /** Number of registered P1 states (exposed for logging and tests). */
    public int transientCount() { return transientEntries.size(); }

    private void pruneExpired(long nowMs) {
        Iterator<Map.Entry<DynamicBarEvent.Type, Entry>> it = transientEntries.entrySet().iterator();
        while (it.hasNext()) {
            if (!it.next().getValue().isAlive(nowMs)) it.remove();
        }
    }

    private void removePersistent(DynamicBarEvent.Type type) {
        for (int i = persistent.size() - 1; i >= 0; i--) {
            if (persistent.get(i).event.getType() == type) persistent.remove(i);
        }
    }

    private static DynamicBarState.Kind kindOf(DynamicBarEvent.Type type) {
        switch (type) {
            case MUTE: return DynamicBarState.Kind.MUTED;
            case WIFI_OFF: return DynamicBarState.Kind.WIFI_OFF;
            case GAMING: return DynamicBarState.Kind.GAMING;
            case TRANSFER: return DynamicBarState.Kind.TRANSFER;
            case REMOTE: return DynamicBarState.Kind.REMOTE;
            case VOLUME: return DynamicBarState.Kind.VOLUME;
            case TRACK: return DynamicBarState.Kind.TRACK;
            case NEWS: return DynamicBarState.Kind.NEWS;
            default: return DynamicBarState.Kind.IDLE;
        }
    }
}
