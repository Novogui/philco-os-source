package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Native, non-focusable renderer for {@link DynamicBarState}.
 *
 * <p>This is the Phase 1 step 2 comparison view: it is mounted next to the
 * legacy bar and kept GONE behind a preference flag. It never takes D-pad
 * focus and performs no work while hidden (no timers, no animation, no
 * allocation in {@link #render}).</p>
 */
public final class DynamicBarView extends LinearLayout {

    private static final int PANEL_FILL = 0xFF12171D;
    private static final int PANEL_STROKE = 0xFF3A424B;
    private static final int TEXT_WHITE = 0xFFF5F3EE;
    private static final int TEXT_DIM = 0xFFB9C1CD;
    private static final int GOLD = 0xFFD9B45E;
    private static final int GOLD_LIGHT = 0xFFF2D68D;
    private static final int CYAN = 0xFF57D6D0;
    private static final int WIFI_OFF = 0xFFFF8A80;
    private static final int GAMING = 0xFFB18CFF;

    private final GradientDrawable panel;
    private final TextView iconView;
    private final TextView titleView;
    private final TextView detailView;
    private final TextView stackView;
    private final View track;

    private DynamicBarState lastState;
    private boolean expanded;

    public DynamicBarView(Context context) {
        super(context);
        setOrientation(LinearLayout.VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(false);
        setFocusableInTouchMode(false);
        setClickable(false);
        setClipChildren(false);

        panel = new GradientDrawable();
        panel.setShape(GradientDrawable.RECTANGLE);
        panel.setColor(PANEL_FILL);
        panel.setStroke(dp(1), PANEL_STROKE);
        panel.setCornerRadius(dp(26));
        setBackgroundDrawable(panel);

        setPadding(dp(14), dp(8), dp(14), dp(8));

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        addView(row, new LayoutParams(-2, dp(36)));

        iconView = new TextView(context);
        iconView.setGravity(Gravity.CENTER);
        iconView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        iconView.setTypeface(Typeface.DEFAULT_BOLD);
        iconView.setTextColor(GOLD);
        iconView.setWidth(dp(34));
        iconView.setHeight(dp(34));
        GradientDrawable tile = new GradientDrawable();
        tile.setShape(GradientDrawable.RECTANGLE);
        tile.setColor(0x14FFFFFF);
        tile.setCornerRadius(dp(10));
        iconView.setBackgroundDrawable(tile);
        row.addView(iconView, new LayoutParams(dp(34), dp(34)));

        titleView = new TextView(context);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(TEXT_WHITE);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(dp(10), 0, 0, 0);
        row.addView(titleView, new LayoutParams(0, -2, 1f));

        stackView = new TextView(context);
        stackView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        stackView.setTextColor(TEXT_DIM);
        stackView.setPadding(dp(8), 0, 0, 0);
        stackView.setVisibility(View.GONE);
        row.addView(stackView, new LayoutParams(-2, -2));

        LinearLayout detailRow = new LinearLayout(context);
        detailRow.setOrientation(LinearLayout.HORIZONTAL);
        detailRow.setGravity(Gravity.CENTER_VERTICAL);
        detailRow.setVisibility(View.GONE);
        addView(detailRow, new LayoutParams(-2, dp(26)));

        detailView = new TextView(context);
        detailView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        detailView.setTextColor(TEXT_DIM);
        detailView.setSingleLine(true);
        detailView.setEllipsize(TextUtils.TruncateAt.END);
        detailRow.addView(detailView, new LayoutParams(0, -2, 1f));

        track = new View(context);
        track.setBackgroundColor(CYAN);
        detailRow.addView(track, new LayoutParams(dp(110), dp(4)));

        setExpanded(false);
    }

    /** Paints the already-arbitrated state. No allocations and no side effects when unchanged. */
    public void render(DynamicBarState state) {
        if (state == null || state.equals(lastState)) return;
        lastState = state;

        DynamicBarState.Kind kind = state.getKind();
        boolean idle = kind == DynamicBarState.Kind.IDLE;

        int accent = accentFor(kind);
        iconView.setText(glyphFor(kind));
        iconView.setTextColor(accent);

        String detail = state.getDetail();
        if (expanded) {
            titleView.setText(state.getTitle());
            detailView.setText(detail);
        } else {
            String compact = TextUtils.isEmpty(detail) ? state.getTitle()
                    : state.getTitle() + " \u00B7 " + detail;
            titleView.setText(compact);
        }
        titleView.setTextColor(idle ? TEXT_DIM : TEXT_WHITE);

        if (state.hasStack()) {
            stackView.setText("+" + state.getStackedPersistent());
            stackView.setVisibility(View.VISIBLE);
        } else {
            stackView.setVisibility(View.GONE);
        }

        track.setVisibility(kind == DynamicBarState.Kind.VOLUME ? View.VISIBLE : View.GONE);
    }

    /** Compact = one text line (52dp); expanded = title + detail (84dp). */
    public void setExpanded(boolean value) {
        if (expanded == value) return;
        expanded = value;
        View detailRow = getChildAt(1);
        if (detailRow != null) {
            detailRow.setVisibility(value && lastState != null ? View.VISIBLE : View.GONE);
        }
        // A altura vem do conteudo (linha 1 = 36dp + padding; linha 2 = 26dp).
        // Nao mexer em LayoutParams: a view pode ser filha de FrameLayout.
        if (lastState != null) {
            DynamicBarState cached = lastState;
            lastState = null;
            render(cached);
        }
    }

    public boolean isExpanded() { return expanded; }

    private static int accentFor(DynamicBarState.Kind kind) {
        switch (kind) {
            case MUTED: return GOLD_LIGHT;
            case WIFI_OFF: return WIFI_OFF;
            case GAMING: return GAMING;
            case TRANSFER: return CYAN;
            case REMOTE: return GOLD;
            case VOLUME: return CYAN;
            case TRACK: return GOLD;
            case NEWS: return TEXT_DIM;
            default: return GOLD;
        }
    }

    private static String glyphFor(DynamicBarState.Kind kind) {
        switch (kind) {
            case MUTED: return "!";
            case WIFI_OFF: return "W";
            case GAMING: return "G";
            case TRANSFER: return "\u2195";
            case REMOTE: return "R";
            case VOLUME: return "V";
            case TRACK: return "\u266B";
            case NEWS: return "N";
            default: return "\u2605";
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
