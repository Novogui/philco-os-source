package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * [preview] sonda do source set DEBUG: desenha o MESMO texto duas vezes, sem e
 * com tracking, para conferir no preview desktop se o letter-spacing portado
 * esta sendo aplicado. Nao entra no APK release.
 */
public final class TrackedLabelProbe extends LinearLayout {

    private static final int BG = 0xFF0A0C11;

    public TrackedLabelProbe(Context context) {
        this(context, null);
    }

    public TrackedLabelProbe(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TrackedLabelProbe(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);
        setBackgroundColor(BG);
        int pad = dp(40);
        setPadding(pad, pad, pad, pad);

        addView(make(context, "21:47", 0f, "sem tracking (baseline)"));
        addView(make(context, "21:47", TrackedLabel.TRACK_CLOCK, "com tracking -1.2px"));
        addView(make(context, "21:47", 0.72f, "com tracking +0.72px"));
        addView(make(context, "21:47", TrackedLabel.TRACK_PINNED_CHIP, "com tracking +1.68px"));
    }

    private LinearLayout make(Context c, String text, float trackPx, String caption) {
        TrackedLabel v = new TrackedLabel(c);
        v.setText(text);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22);
        v.setTextColor(Color.WHITE);
        v.setTrackingPx(trackPx);
        TextView cap = new TextView(c);
        cap.setText(caption);
        cap.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 11);
        cap.setTextColor(0xFF9AA4B2);
        cap.setPadding(0, dp(6), 0, dp(2));
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(HORIZONTAL);
        row.addView(v);
        row.addView(cap);
        return row;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}