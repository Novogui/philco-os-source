package com.philco.dynbar;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Equivalente ao index.html: simulador de Home (referência 1280x720 dp) + Dynamic Bar + dock de estados.
 * Teclado/controle: setas, Enter (segurar 600ms atualiza notícias), +/-, M, 1-9 0 R N, Tab nos botões de transporte.
 */
public class DemoActivity extends Activity {

    private static final int[] DOCK = {
            DynamicBarModel.MODE_VOLUME, DynamicBarModel.MODE_WIFI, DynamicBarModel.MODE_WEATHER,
            DynamicBarModel.MODE_MUSIC, DynamicBarModel.MODE_NEWS, DynamicBarModel.MODE_CLOCK,
            DynamicBarModel.MODE_SOURCE, DynamicBarModel.MODE_MUTE, DynamicBarModel.MODE_GAMING,
            DynamicBarModel.MODE_TRANSFER, DynamicBarModel.MODE_REMOTE, DynamicBarModel.MODE_NOWIFI};
    private static final String[] DOCK_LABEL = {"1 Volume", "2 Wi-Fi", "3 Clima", "4 Música", "5 Notícias",
            "6 Relógio", "7 Fonte", "8 Mudo", "9 Gaming", "0 Transferência", "R Remoto", "N Sem Wi-Fi"};

    private DynamicBarView bar;
    private StageView stage;
    private final TextView[] dockBtns = new TextView[12];
    private float density;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;

        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF07080B);
        stage = new StageView(this);
        root.addView(stage, new FrameLayout.LayoutParams(-1, -1));

        bar = new DynamicBarView(this);
        bar.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT);
        lp.leftMargin = Math.round(560f * density - bar.getMeasuredWidth() / 2f);   // .barwrap: centro em x=560
        lp.topMargin = Math.round(22f * density - 20f * density);                    // top 22 - padding superior da view
        root.addView(bar, lp);

        root.addView(buildDock(), new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        setContentView(root);

        bar.setOnBarChangeListener(new DynamicBarView.OnBarChangeListener() {
            @Override public void onBarChanged(int action, DynamicBarModel m) { updateDock(m.mode); }
        });
        updateDock(bar.getModel().mode);
        bar.requestFocus();

        // backdrop: o que está atrás da barra, reduzido + saturado + borrado UMA vez (substitui backdrop-filter)
        root.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() {
                Bitmap src = stage.getBitmap();
                if (src == null) return;
                DisplayMetrics dm = getResources().getDisplayMetrics();
                bar.setBackdrop(BackdropUtil.makeBackdrop(src, 320, 180, 30f, 1.7f), dm.widthPixels, dm.heightPixels);
                root.getViewTreeObserver().removeGlobalOnLayoutListener(this);
            }
        });
    }

    /** BACK com controle: recolhe a barra; se já estiver recolhida, sai do demo. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && bar.getModel().expanded) {
            bar.getModel().setOpen(false);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);    // API 19
        }
    }

    // ------------------------------------------------------------------ dock
    private LinearLayout buildDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.VERTICAL);
        dock.setGravity(Gravity.CENTER_HORIZONTAL);
        dock.setAlpha(0.6f);
        dock.setPadding(0, 0, 0, Math.round(14 * density));
        TextView hint = new TextView(this);
        hint.setText("◀ ▶ ▲ ▼ · Enter = OK (segure p/ atualizar notícias) · + / − volume · M mudo");
        hint.setTextSize(11);
        hint.setTextColor(0xCCCFD6E4);
        hint.setGravity(Gravity.CENTER);
        dock.addView(hint);
        for (int row = 0; row < 2; row++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER);
            for (int i = row * 6; i < row * 6 + 6; i++) {
                final int mode = DOCK[i];
                TextView t = new TextView(this);
                t.setText(DOCK_LABEL[i]);
                t.setTextSize(11);
                t.setTypeface(Typeface.DEFAULT);
                t.setPadding(Math.round(10 * density), Math.round(5 * density), Math.round(10 * density), Math.round(5 * density));
                t.setFocusable(false);                       // só mouse/toque; o foco fica sempre na barra
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { bar.setPrimary(mode); bar.requestFocus(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMargins(Math.round(3 * density), Math.round(3 * density), Math.round(3 * density), Math.round(3 * density));
                r.addView(t, lp);
                dockBtns[i] = t;
            }
            dock.addView(r);
        }
        return dock;
    }

    private void updateDock(int mode) {
        for (int i = 0; i < dockBtns.length; i++) {
            boolean on = DOCK[i] == mode;
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(99 * density);
            g.setColor(on ? 0x2EFFFFFF : 0x0FFFFFFF);
            g.setStroke(Math.max(1, Math.round(density)), 0x1AFFFFFF);
            dockBtns[i].setBackgroundDrawable(g);            // setBackground() só existe a partir da API 16
            dockBtns[i].setTextColor(on ? 0xFFFFFFFF : 0xFFCFD6E4);
        }
    }

    // ------------------------------------------------------------------ fundo (wallpaper + home simulada)
    /** Desenha em unidades dp; o resultado é cacheado num Bitmap e também serve de origem do backdrop. */
    private static final class StageView extends View {
        private Bitmap cache;
        private final float d;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint clockP = new Paint(Paint.ANTI_ALIAS_FLAG), dateP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SimpleDateFormat hm = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
        private final SimpleDateFormat dt = new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR"));
        private final Handler h = new Handler();
        private final Runnable tick = new Runnable() {
            @Override public void run() { invalidate(); h.postDelayed(this, 1000); }
        };

        StageView(android.content.Context c) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            clockP.setColor(0xFFF5F7FB); clockP.setTextSize(44 * d);
            clockP.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
            dateP.setColor(0xA6F5F7FB); dateP.setTextSize(13 * d);
            dateP.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        }

        Bitmap getBitmap() { return cache; }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); h.postDelayed(tick, 1000); }
        @Override protected void onDetachedFromWindow() { h.removeCallbacks(tick); super.onDetachedFromWindow(); }

        @Override
        protected void onSizeChanged(int w, int hgt, int ow, int oh) {
            if (w <= 0 || hgt <= 0) return;
            cache = Bitmap.createBitmap(w, hgt, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(cache);
            c.scale(d, d);
            drawStatic(c, w / d, hgt / d);
        }

        private void radial(Canvas c, float w, float h, float cx, float cy, float rx, float ry, int color) {
            c.save();
            c.translate(cx, cy);
            c.scale(rx, ry);
            int rgb = color & 0xFFFFFF;
            p.setShader(new RadialGradient(0, 0, 1, new int[]{color, rgb}, new float[]{0f, 0.62f}, Shader.TileMode.CLAMP));
            c.drawRect(-4, -4, 4, 4, p);
            p.setShader(null);
            c.restore();
        }

        private void orb(Canvas c, float l, float t, float w, float h, int rgb) {   // blur(38px) aproximado por radial
            c.save();
            c.translate(l + w / 2f, t + h / 2f);
            float rx = w / 2f + 55f, ry = h / 2f + 55f;
            c.scale(rx, ry);
            p.setShader(new RadialGradient(0, 0, 1,
                    new int[]{(115 << 24) | rgb, (77 << 24) | rgb, (20 << 24) | rgb, rgb},
                    new float[]{0f, 0.45f, 0.75f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(-4, -4, 4, 4, p);
            p.setShader(null);
            c.restore();
        }

        private void drawStatic(Canvas c, float w, float h) {
            c.drawColor(0xFF0A0C11);
            radial(c, w, h, w * 0.50f, h * 1.15f, 900, 600, 0x991D4D4A);   // camadas do CSS, de baixo p/ cima
            radial(c, w, h, w * 0.92f, h * 0.08f, 760, 520, 0xCC5A1F4A);
            radial(c, w, h, w * 0.12f, 0f, 900, 520, 0xAA1C3D63);
            orb(c, 440, 8, 200, 90, 0x00E5FF);
            orb(c, 560, 30, 180, 90, 0xFF5FA2);
            orb(c, 680, 6, 150, 80, 0xFFD25E);

            // coluna da direita (3 cards) e tiles
            RectF r = new RectF();
            for (int i = 0; i < 3; i++) {
                r.set(w - 40 - 330, 26 + i * 100, w - 40, 26 + i * 100 + 88);
                p.setStyle(Paint.Style.FILL); p.setColor(0x0DFFFFFF); c.drawRoundRect(r, 24, 24, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(0x12FFFFFF); c.drawRoundRect(r, 24, 24, p);
            }
            int[] tc = {0xFF2A5FD0, 0xFFB83A7A, 0xFFD49A2A, 0xFF1F9A8A, 0xFF6A3FC0};
            float tw = (w - 88 - 4 * 18) / 5f;
            for (int i = 0; i < 5; i++) {
                float l = 44 + i * (tw + 18);
                r.set(l, 400, l + tw, 590);
                // linear-gradient(150deg, cor, #0d1016 85%)
                float dx = (float) Math.sin(Math.toRadians(150)), dy = (float) -Math.cos(Math.toRadians(150));
                float len = Math.abs(tw * dx) + Math.abs(190 * dy);
                float cx = l + tw / 2f, cy = 495;
                p.setStyle(Paint.Style.FILL);
                p.setShader(new LinearGradient(cx - dx * len / 2, cy - dy * len / 2, cx + dx * len / 2, cy + dy * len / 2,
                        new int[]{tc[i], 0xFF0D1016, 0xFF0D1016}, new float[]{0f, 0.85f, 1f}, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, 24, 24, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE); p.setColor(0x12FFFFFF); c.drawRoundRect(r, 24, 24, p);
            }
            p.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas c) {
            if (cache != null) c.drawBitmap(cache, 0, 0, null);
            Date now = new Date();
            c.save();
            c.scale(d, d);
            c.drawText(hm.format(now), 44, 26 + 44 * 0.78f, clockP);
            c.drawText(dt.format(now), 44, 26 + 44 + 4 + 13, dateP);
            c.restore();
        }
    }
}
