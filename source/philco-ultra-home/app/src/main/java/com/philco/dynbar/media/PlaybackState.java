package com.philco.dynbar.media;

public final class PlaybackState {
    public enum Status { IDLE, PREPARING, PLAYING, PAUSED, STOPPED, COMPLETED, ERROR }
    public final Status status;
    public final Track track;
    public final int positionMs, durationMs;
    public final long serverTimeMs;
    public final int trackGen;
    public PlaybackState(Status status, Track track, int positionMs, int durationMs) {
        this(status, track, positionMs, durationMs, System.currentTimeMillis(), 0);
    }
    public PlaybackState(Status status, Track track, int positionMs, int durationMs, long serverTimeMs) {
        this(status, track, positionMs, durationMs, serverTimeMs, 0);
    }
    public PlaybackState(Status status, Track track, int positionMs, int durationMs, long serverTimeMs, int trackGen) {
        this.status = status; this.track = track;
        this.positionMs = Math.max(0, positionMs); this.durationMs = Math.max(0, durationMs);
        this.serverTimeMs = serverTimeMs;
        this.trackGen = trackGen;
    }
    public static PlaybackState idle() { return new PlaybackState(Status.IDLE, null, 0, 0); }
}
