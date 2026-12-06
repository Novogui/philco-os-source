package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** Protetor de tela leve: sem bitmaps, sem timers internos e sem alocacao no onDraw. */
public final class IdleView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final LinearGradient background = new LinearGradient(0, 0, 0, Theme.H,
            new int[]{0xFF05070C, 0xFF0B1422, 0xFF030407}, null, Shader.TileMode.CLAMP);
    private final float d;
    private final Typeface thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);

    private String clock = "--:--";
    private String date = "";
    private String network = "Wi-Fi —";
    private String track = "Nenhuma música";
    private String hint = "Pressione qualquer tecla para voltar";

    public IdleView(Context context) {
        super(context);
        d = context.getResources().getDisplayMetrics().density;
        setFocusable(false);
        setClickable(false);
        setBackgroundColor(Theme.BG);
        text.setColor(Theme.TEXT);
    }

    public void setContent(String clock, String date, String network, String track) {
        this.clock = clock == null ? "--:--" : clock;
        this.date = date == null ? "" : date;
        this.network = network == null ? "Wi-Fi —" : network;
        this.track = track == null ? "Nenhuma música" : track;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        fill.setShader(background);
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);

        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(thin);
        text.setTextSize(dp(138));
        text.setColor(Theme.TEXT);
        c.drawText(clock, w / 2f, h * 0.42f, text);

        text.setTypeface(Theme.LIGHT);
        text.setTextSize(dp(22));
        text.setColor(Theme.TEXT_MUTED);
        c.drawText(date, w / 2f, h * 0.42f + dp(46), text);

        text.setTextSize(dp(17));
        text.setColor(Theme.ACCENT);
        c.drawText(track, w / 2f, h * 0.64f, text);

        text.setTextSize(dp(14));
        text.setColor(Theme.TEXT_FAINT);
        c.drawText(network, w / 2f, h * 0.69f, text);

        text.setTextSize(dp(12));
        text.setColor(Theme.TEXT_FAINT);
        c.drawText(hint, w / 2f, h - dp(34), text);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private float dp(float value) { return value * d; }
}
