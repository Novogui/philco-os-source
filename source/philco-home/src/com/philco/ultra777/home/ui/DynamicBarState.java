package com.philco.ultra777.home.ui;

/**
 * Immutable result of the arbitration: everything the view needs to render,
 * already decided. No Android types, no event history.
 */
public final class DynamicBarState {

    public enum Kind { IDLE, MUTED, WIFI_OFF, GAMING, TRANSFER, REMOTE, VOLUME, TRACK, NEWS }

    private final Kind kind;
    private final String title;
    private final String detail;
    private final int priority;
    private final int stackedPersistent;

    public DynamicBarState(Kind kind, String title, String detail, int priority, int stackedPersistent) {
        this.kind = kind == null ? Kind.IDLE : kind;
        this.title = title == null ? "" : title;
        this.detail = detail == null ? "" : detail;
        this.priority = priority;
        this.stackedPersistent = Math.max(0, stackedPersistent);
    }

    public static DynamicBarState idle(String title, String detail) {
        return new DynamicBarState(Kind.IDLE, title, detail, 2, 0);
    }

    public Kind getKind() { return kind; }
    public String getTitle() { return title; }
    public String getDetail() { return detail; }
    public int getPriority() { return priority; }
    /** Number of additional P0 states hidden behind the visible one ("+N"). */
    public int getStackedPersistent() { return stackedPersistent; }
    public boolean hasStack() { return stackedPersistent > 0; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DynamicBarState)) return false;
        DynamicBarState other = (DynamicBarState) o;
        return priority == other.priority
                && stackedPersistent == other.stackedPersistent
                && kind == other.kind
                && title.equals(other.title)
                && detail.equals(other.detail);
    }

    @Override public int hashCode() {
        int result = kind.hashCode();
        result = 31 * result + title.hashCode();
        result = 31 * result + detail.hashCode();
        result = 31 * result + priority;
        result = 31 * result + stackedPersistent;
        return result;
    }

    @Override public String toString() {
        return "DynamicBarState{" + kind + ", p=" + priority
                + (stackedPersistent > 0 ? ", +" + stackedPersistent : "")
                + ", title='" + title + "'"
                + (detail.length() > 0 ? ", detail='" + detail + "'" : "") + "}";
    }
}
