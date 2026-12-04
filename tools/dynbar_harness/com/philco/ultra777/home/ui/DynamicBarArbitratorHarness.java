package com.philco.ultra777.home.ui;

/**
 * Offline harness for {@link DynamicBarArbitrator}. Plain Java: run with
 * {@code java -cp <out> com.philco.ultra777.home.ui.DynamicBarArbitratorHarness}.
 * Exits with status 1 if any case fails.
 */
public final class DynamicBarArbitratorHarness {

    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        idleState();
        volumeExpires();
        persistentNeverExpires();
        persistentStackAndClear();
        transientReplacement();
        sameTypeRefreshes();
        clearTransientKeepsPersistent();
        nextExpiry();
        expiredEventsNeverReappear();
        stateEquality();

        System.out.println();
        System.out.println("RESULT " + (failed == 0 ? "ALL PASS" : "FAILURES " + failed)
                + " (" + passed + " checks passed)");
        if (failed != 0) System.exit(1);
    }

    // ── cases ───────────────────────────────────────────────────────────────
    private static void idleState() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.setIdle("Live From The Greenhouse", "pausada");
        DynamicBarState s = a.resolve(1000L);
        check("idle kind", s.getKind() == DynamicBarState.Kind.IDLE);
        check("idle title", "Live From The Greenhouse".equals(s.getTitle()));
        check("idle priority 2", s.getPriority() == 2);
        check("idle has no stack", !s.hasStack());
    }

    private static void volumeExpires() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(40), 0L);
        DynamicBarState s = a.resolve(100L);
        check("volume kind", s.getKind() == DynamicBarState.Kind.VOLUME);
        check("volume detail", "40%".equals(s.getDetail()));
        check("volume still live at ttl-1", a.resolve(DynamicBarEvent.TTL_VOLUME_MS - 1L)
                .getKind() == DynamicBarState.Kind.VOLUME);
        check("volume expired at ttl", a.resolve(DynamicBarEvent.TTL_VOLUME_MS)
                .getKind() == DynamicBarState.Kind.IDLE);
    }

    private static void persistentNeverExpires() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.gaming(), 0L);
        check("gaming after 1h", a.resolve(3600000L).getKind() == DynamicBarState.Kind.GAMING);
        check("gaming priority 0", a.resolve(3600000L).getPriority() == 0);
    }

    private static void persistentStackAndClear() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.gaming(), 10L);
        a.post(DynamicBarEvent.remote("4821"), 20L);
        DynamicBarState s = a.resolve(30L);
        check("newest P0 wins", s.getKind() == DynamicBarState.Kind.REMOTE);
        check("remote pin detail", "4821".equals(s.getDetail()));
        check("one stacked P0", s.getStackedPersistent() == 1);
        check("both P0 registered", a.persistentCount() == 2);

        a.clear(DynamicBarEvent.Type.REMOTE);
        DynamicBarState back = a.resolve(40L);
        check("clear one P0 reveals other", back.getKind() == DynamicBarState.Kind.GAMING);
        check("no stack left", !back.hasStack());
    }

    private static void transientReplacement() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(10), 0L);
        a.post(DynamicBarEvent.track("Faixa", true), 50L);
        DynamicBarState s = a.resolve(60L);
        check("newest P1 wins", s.getKind() == DynamicBarState.Kind.TRACK);
        check("track playing detail", "tocando".equals(s.getDetail()));
    }

    private static void sameTypeRefreshes() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(10), 0L);
        a.post(DynamicBarEvent.volume(55), 1500L);
        DynamicBarState s = a.resolve(1600L);
        check("same type replaced text", "55%".equals(s.getDetail()));
        check("ttl restarted", a.resolve(1500L + DynamicBarEvent.TTL_VOLUME_MS - 1L)
                .getKind() == DynamicBarState.Kind.VOLUME);
        check("single slot per type", a.transientCount() == 1);
    }

    private static void clearTransientKeepsPersistent() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.gaming(), 0L);
        a.post(DynamicBarEvent.volume(20), 0L);
        a.clearTransient();
        DynamicBarState s = a.resolve(10L);
        check("clearTransient keeps P0", s.getKind() == DynamicBarState.Kind.GAMING);
        check("no transient left", a.transientCount() == 0);
    }

    private static void nextExpiry() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        check("no timer when empty", a.nextExpiryAtMs(0L) == -1L);
        a.post(DynamicBarEvent.volume(10), 100L);            // expires at 1900
        a.post(DynamicBarEvent.news("manchete"), 200L);      // expires at 3200
        check("earliest expiry wins", a.nextExpiryAtMs(300L) == 1900L);
        check("only live expiry", a.nextExpiryAtMs(2000L) == 3200L);
        check("none after all expired", a.nextExpiryAtMs(5000L) == -1L);
        a.post(DynamicBarEvent.gaming(), 0L);
        check("P0 needs no timer", a.nextExpiryAtMs(6000L) == -1L);
    }

    private static void expiredEventsNeverReappear() {
        DynamicBarArbitrator a = new DynamicBarArbitrator();
        a.post(DynamicBarEvent.volume(10), 0L);
        a.resolve(DynamicBarEvent.TTL_VOLUME_MS);
        check("expired pruned", a.transientCount() == 0);
        check("still idle later", a.resolve(90000L).getKind() == DynamicBarState.Kind.IDLE);
    }

    private static void stateEquality() {
        DynamicBarState a = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "40%", 1, 0);
        DynamicBarState b = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "40%", 1, 0);
        DynamicBarState c = new DynamicBarState(DynamicBarState.Kind.VOLUME, "Volume", "41%", 1, 0);
        check("equal states", a.equals(b) && a.hashCode() == b.hashCode());
        check("different states", !a.equals(c));
    }

    // ── helpers ─────────────────────────────────────────────────────────────
    private static void check(String label, boolean condition) {
        if (condition) {
            passed++;
            System.out.println("PASS " + label);
        } else {
            failed++;
            System.out.println("FAIL " + label);
        }
    }

    private DynamicBarArbitratorHarness() { }
}
