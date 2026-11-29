package com.philco.ultra777.home.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;

/**
 * Owns arbitration, the single expiry timer and state dedupe for the Dynamic Bar.
 *
 * <p>All callbacks run on the caller's (main) handler. The controller is inert:
 * it holds no Android view of its own until {@link #attach} is called, so it can
 * be created before the comparison view is mounted. No work happens while the
 * view is detached or destroyed.</p>
 */
public final class DynamicBarController {

    private static final String TAG = "DynamicBar";
    private static final String PREFS = "dynbar";
    private static final String PREF_DEBUG = "debug";
    private static final long P0_EXPAND_MS = 2600L;

    private final DynamicBarArbitrator arbitrator = new DynamicBarArbitrator();
    private final Handler handler;
    private final boolean debug;

    private DynamicBarView view;
    private DynamicBarState lastRendered;
    private String lastReason = "init";
    private long expandUntilMs = -1L;
    private boolean visible = true;
    private boolean destroyed;

    private final Runnable timer = new Runnable() {
        @Override public void run() { render(); }
    };

    public DynamicBarController(Context context, Handler handler) {
        this.handler = handler;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.debug = prefs.getBoolean(PREF_DEBUG, false);
    }

    /** Mounts (or detaches, with {@code null}) the renderer. */
    public void attach(DynamicBarView target) {
        this.view = target;
        render();
    }

    /** Registers a P0/P1 event. {@code reason} is only used in the debug log. */
    public void post(DynamicBarEvent event, boolean expand, String reason) {
        if (destroyed || event == null) return;
        long now = SystemClock.elapsedRealtime();
        arbitrator.post(event, now);
        lastReason = reason == null ? event.getType().name() : reason;
        if (expand) {
            long ttl = event.getTtlMs();
            expandUntilMs = now + (ttl > 0L ? ttl : P0_EXPAND_MS);
        }
        schedule(now);
        render();
    }

    /** Convenience overload: expand persistent states and volume/track, never news. */
    public void post(DynamicBarEvent event, boolean expand) {
        post(event, expand, event == null ? null : event.getType().name());
    }

    /** Removes one event type without disturbing the others. */
    public void clear(DynamicBarEvent.Type type, String reason) {
        if (destroyed || type == null) return;
        arbitrator.clear(type);
        lastReason = reason == null ? "clear:" + type.name() : reason;
        long now = SystemClock.elapsedRealtime();
        if (arbitrator.resolve(now).getPriority() == 2) expandUntilMs = -1L;
        schedule(now);
        render();
    }

    public void clear(DynamicBarEvent.Type type) { clear(type, null); }

    /** Drops every transient event, keeping P0 states. */
    public void clearTransient() {
        if (destroyed) return;
        arbitrator.clearTransient();
        lastReason = "clearTransient";
        long now = SystemClock.elapsedRealtime();
        schedule(now);
        render();
    }

    /** Idle (P2) content: track title, headline or source/output. */
    public void setIdle(String title, String detail) {
        if (destroyed) return;
        arbitrator.setIdle(title, detail);
        lastReason = "idle";
        render();
    }

    /** Hidden on the screensaver and restored on exit. */
    public void setVisible(boolean value) {
        if (destroyed || visible == value) return;
        visible = value;
        if (!visible) expandUntilMs = -1L;
        render();
    }

    public boolean isVisible() { return visible; }

    /** Cancels the timer and drops the view reference. Safe to call repeatedly. */
    public void destroy() {
        destroyed = true;
        handler.removeCallbacks(timer);
        view = null;
    }

    /** Exactly one delayed callback, scheduled for the earliest relevant deadline. */
    private void schedule(long now) {
        handler.removeCallbacks(timer);
        long next = arbitrator.nextExpiryAtMs(now);
        if (expandUntilMs > now && (next < 0L || expandUntilMs < next)) next = expandUntilMs;
        if (next > 0L) handler.postDelayed(timer, next - now);
    }

    private void render() {
        if (destroyed) return;
        long now = SystemClock.elapsedRealtime();
        DynamicBarState state = arbitrator.resolve(now);
        boolean wantExpanded = visible && expandUntilMs > now && state.getPriority() != 2;

        if (view != null) {
            view.setExpanded(wantExpanded);
            view.render(state);
        }

        if (!state.equals(lastRendered)) {
            lastRendered = state;
            if (debug) {
                Log.d(TAG, "state=" + state.getKind() + " reason=" + lastReason
                        + " p0=" + arbitrator.persistentCount()
                        + " p1=" + arbitrator.transientCount());
            }
        }
    }
}
