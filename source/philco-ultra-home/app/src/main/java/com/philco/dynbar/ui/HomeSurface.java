package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;

import com.philco.dynbar.SvgIcons;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * Superficie da Home "Ambiente" (porte do esboco aprovado, prototypes/home-esboco-aurora)
 * desenhada em Canvas (referencia 1280x720).
 *
 * Layout: rail lateral de icones (esquerda), relogio grande + data (centro),
 * status Wi-Fi real (direita) e dock de vidro na base com os apps fixados.
 * O TV Hub (entradas + sliders) vive em {@link Overlays#TV}.
 * REMCARD-20261208: card de musica REMOVIDO (pedido do dono â€” aparecia tambÃ©m
 * com overlay aberto). O estado do player segue vivo na DynamicBarView.
 *
 * Foco: par (linha, coluna) sobre duas zonas â€” rail e dock. Zero animacoes
 * continuas: todo redesenho e evento (tecla, TIME_TICK, estado do player,
 * conexao); {@code reduceMotion} desliga a micro-escala de foco.
 */
public final class HomeSurface extends View {

    public interface Host {
        boolean onAction(HomeItem item);
        void focusBar();
        int wallpaper();
        void openOverlay(int which);
        int ambientColor();
        boolean ambientCycle();
        ArrayList<AppEntry> apps();
        ArrayList<AppEntry> pinned();
    }

    private static final int ROW_RAIL = 0, ROW_DOCK = 1;

    // Geometria do layout Ambiente (aurora.html -> 1280x720).
    private static final int RAIL_Y = 150, RAIL_W = 60, RAIL_H = 52, RAIL_GAP = 6;
    private static final int CLOCK_X = 120, CLOCK_Y = 266, DATE_Y = 308;
    private static final int WIFI_RIGHT = 1156, WIFI_TOP = 172;
    private static final int DOCK_X = 104, DOCK_Y = 518, DOCK_W = 1072, DOCK_H = 150;
    private static final int DOCK_TILE_Y = 556, DOCK_TILE_W = 112, DOCK_TILE_H = 104, DOCK_GAP = 6, DOCK_PAD = 24;

    private static final String[] RAIL_LABELS = {"In\u00edcio", "Buscar", "Apps", "TV Hub", "M\u00fasica", "Ajustes"};
    private static final int[] RAIL_ICONS = {SvgIcons.HOME, SvgIcons.SEARCH, SvgIcons.GRID,
            SvgIcons.TVSET, SvgIcons.NOTE, SvgIcons.GEAR};
    private static final int[] RAIL_ACTIONS = {Actions.NAV_HOME, Actions.OPEN_SEARCH, Actions.OPEN_APPS,
            Actions.OPEN_TV, Actions.OPEN_MUSIC, Actions.OPEN_QUICK};

    private final Host host;
    private final Handler handler = new Handler();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint iconStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Rect dst = new Rect();
    private final SvgIcons.Icon[] icons = SvgIcons.build();
    private final Typeface thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);

    private final ArrayList<HomeRow> rows = new ArrayList<HomeRow>();

    private final SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR"));
    private String clock = "";
    private String date = "";
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            refreshClock();
            handler.postDelayed(this, 15000);
        }
    };

    // Cache de um unico wallpaper (lazy): evita manter 5 bitmaps 640x360 residentes.
    private Bitmap wallCache;
    private int wallCacheIndex = -1;
    /** Destaque tirado do wallpaper atual: foco, equalizador e realces seguem a foto. */
    private int accent = Theme.ACCENT;

    // Estado empurrado por eventos (nunca alocado no onDraw).
    private String wifiSsid = "", wifiSignal = "";
    private int wifiBars;

    private int focusRow = ROW_RAIL;
    private int focusCol = 0;
    // Ultima posicao dentro do rail; restaurada quando o foco volta para ele
    // (BACK, <- do dock, ^ do card) para a navegacao ser previsivel.
    private int railCol;

    private Overlays overlays;
    private boolean focusVisible = true;
    private boolean reduceMotion;

    private float scale = 1f, ox = 0f, oy = 0f;
    /** Opaco e so do wallpaper: nunca herda alfa/estado de outro desenho. */
    private final Paint wallPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);


    public HomeSurface(Context context, Host host) {
        super(context);
        this.host = host;
        setFocusable(true);
        setFocusableInTouchMode(true);
        // M2: sem LAYER_TYPE_SOFTWARE â€” a UI nao usa blur/clipPath AA; deixa a GPU compor.
        // setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        line.setStyle(Paint.Style.STROKE);
        iconStroke.setStyle(Paint.Style.STROKE);
        iconStroke.setStrokeWidth(2f);
        iconStroke.setStrokeCap(Paint.Cap.ROUND);
        iconStroke.setStrokeJoin(Paint.Join.ROUND);
        ensureWall(host.wallpaper());
        refreshClock();
        buildRows();
    }

    // ------------------------------------------------------------------ modelo

    private void buildRows() {
        rows.clear();

        HomeRow rail = new HomeRow(HomeRow.STYLE_TABS, null, RAIL_Y, RAIL_W, RAIL_H, RAIL_GAP, 24);
        for (int i = 0; i < RAIL_LABELS.length; i++) {
            rail.add(new HomeItem(HomeItem.KIND_TAB, RAIL_LABELS[i], null, Theme.ACCENT, RAIL_ACTIONS[i]));
        }
        rows.add(rail);

        HomeRow dock = new HomeRow(HomeRow.STYLE_APPS, null, DOCK_TILE_Y, DOCK_TILE_W, DOCK_TILE_H,
                DOCK_GAP, DOCK_X + DOCK_PAD);
        rows.add(dock);
        rebuildApps();
    }

    /** Reconstroi os tiles do dock quando o catalogo/fixados mudam. Nunca no onDraw. */
    public void rebuildApps() {
        if (rows.size() <= ROW_DOCK) return;
        HomeRow row = rows.get(ROW_DOCK);
        row.items.clear();
        ArrayList<AppEntry> pinned = host.pinned();
        int max = Math.min(pinned.size(), 6);
        for (int i = 0; i < max; i++) {
            AppEntry a = pinned.get(i);
            HomeItem item = new HomeItem(HomeItem.KIND_APP, a.shortLabel, null, 0xFFFFFFFF,
                    Actions.APP_OPEN, i);
            item.icon = a.icon;
            row.add(item);
        }
        row.add(new HomeItem(HomeItem.KIND_APP, "Ver todos", null, Theme.ACCENT, Actions.OPEN_APPS));
        if (focusRow == ROW_DOCK) focusCol = row.clamp(focusCol);
        invalidate();
    }

    public void resetFocus() {
        focusRow = ROW_RAIL;
        focusCol = 0;
        railCol = 0;
        invalidate();
    }

    public void setOverlays(Overlays value) { overlays = value; }

    /** Preferencia do dono: desliga a micro-escala de foco (empurrado por evento). */
    public void setReduceMotion(boolean value) {
        reduceMotion = value;
        invalidate();
    }

    /**
     * REMCARD-20261208: card de musica removido da Home (pedido do dono â€” era
     * "cafona" e aparecia tambem com o overlay de apps aberto). Metodo mantido
     * como no-op para nao tocar em HomeActivity (arquivo com lock de outra
     * sessao); o estado do player segue vivo na DynamicBarView e no service.
     */
    public void setMusicCard(String title, String artist, boolean playing, boolean hasTrack) {
        // no-op intencional
    }

    /** Status Wi-Fi real (WifiManager via HomeActivity), empurrado por evento. */
    public void setWifiSummary(String ssid, int bars, String signal) {
        String s = ssid == null ? "" : ssid;
        String g = signal == null ? "" : signal;
        if (s.equals(wifiSsid) && g.equals(wifiSignal) && bars == wifiBars) return;
        wifiSsid = s;
        wifiSignal = g;
        wifiBars = bars;
        invalidate();
    }

    private int activeInput = -1;

    /** Entrada Realtek ativa (TvInputController via HomeActivity), empurrada por evento. */
    public void setActiveInput(int index) {
        if (index == activeInput) return;
        activeInput = index;
        invalidate();
    }

    /** Atalho do TIME_TICK: o relogio da Surface cobre data e hora juntas. */
    public void refreshDate() { refreshClock(); }

    /** Relogio HH:mm + data; so redesenha quando o minuto muda (TIME_TICK). */
    public void refreshClock() {
        Date now = new Date();
        String nc = timeFmt.format(now);
        String nd = dateFmt.format(now);
        if (!nc.equals(clock) || !nd.equals(date)) {
            clock = nc;
            date = nd;
            invalidate();
        }
    }

    // ------------------------------------------------------------------ bitmaps

    private Bitmap ensureWall(int idx) {
        int safe = HomeWallpapers.index(idx);
        if (wallCacheIndex != safe || wallCache == null || wallCache.isRecycled()) {
            // Recicla o bitmap anterior agora (wallCache ja foi substituido; nao o desenhamos mais).
            if (wallCache != null && !wallCache.isRecycled()) wallCache.recycle();
            // Foto real da pilha de 15; se o decode falhar, cai no procedural antigo.
            Bitmap photo = HomeWallpapers.load(getContext(), safe, Theme.W, Theme.H);
            wallCache = photo != null ? photo : AerialWallpapers.make(safe, Theme.W, Theme.H);
            accent = HomeWallpapers.accentOf(wallCache);
            wallCacheIndex = safe;
        }
        return wallCache;
    }

    // ------------------------------------------------------------------ ciclo

    @Override protected void onFocusChanged(boolean gainFocus, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
        focusVisible = gainFocus;
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(clockTick);
    }

    @Override protected void onDetachedFromWindow() {
        handler.removeCallbacks(clockTick);
        if (wallCache != null && !wallCache.isRecycled()) wallCache.recycle();
        wallCache = null;
        wallCacheIndex = -1;
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        scale = Math.min(w / (float) Theme.W, h / (float) Theme.H);
        ox = (w - Theme.W * scale) / 2f;
        oy = (h - Theme.H * scale) / 2f;
    }

    // ------------------------------------------------------------------ desenho

    @Override protected void onDraw(Canvas real) {
        super.onDraw(real);
        real.save();
        real.translate(ox, oy);
        real.scale(scale, scale);
        Canvas c = real;

        drawBackdrop(c);
        drawBrand(c);
        drawRail(c, rows.get(ROW_RAIL), ROW_RAIL);
        drawClock(c);
        drawWifi(c);
        drawDock(c, rows.get(ROW_DOCK), ROW_DOCK);
        if (overlays != null && overlays.isOpen()) overlays.draw(c);
        real.restore();
    }

    private void drawBackdrop(Canvas c) {
        dst.set(0, 0, Theme.W, Theme.H);
        // Paint proprio: `fill` e compartilhado e chega aqui com o alfa do ultimo
        // desenho (os glass panels deixam alfa residual), o que pintava o fundo
        // quase preto.
        c.drawBitmap(ensureWall(host.wallpaper()), null, dst, wallPaint);
    }

    private void drawBrand(Canvas c) {
        label(c, "PHILCO", Theme.PAD_X, 40, 17, Theme.TEXT, Theme.BOLD);
        float w = measure("PHILCO", 17, Theme.BOLD);
        label(c, "ULTRA 777", Theme.PAD_X + w + 10, 39, 11, Theme.TEXT_FAINT, Theme.MED);
    }

    private void drawIcon(Canvas c, int id, float cx, float cy, float size, int color) {
        SvgIcons.Icon ic = icons[id];
        float s = size / 24f;
        c.save();
        c.translate(cx - size / 2f, cy - size / 2f);
        c.scale(s, s);
        if (!ic.stroke.isEmpty()) { iconStroke.setColor(color); c.drawPath(ic.stroke, iconStroke); }
        if (!ic.fill.isEmpty()) { iconFill.setColor(color); c.drawPath(ic.fill, iconFill); }
        c.restore();
    }

    private void drawRail(Canvas c, HomeRow row, int rowIndex) {
        for (int i = 0; i < row.size(); i++) {
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float x = row.padX, y = row.y + i * (row.itemH + row.gap);
            box.set(x, y, x + row.itemW, y + row.itemH);
            fill.setColor(focused ? Theme.SURFACE_FOCUS : 0x00000000);
            if (focused) c.drawRoundRect(box, 16, 16, fill);
            if (focused) {
                line.setColor(Theme.RING);
                line.setStrokeWidth(2f);
                c.drawRoundRect(box, 16, 16, line);
            }
            drawIcon(c, RAIL_ICONS[i], x + row.itemW / 2f, y + row.itemH / 2f, 26,
                    focused ? Theme.TEXT : Theme.TEXT_MUTED);
            if (focused) {
                // Pill com o rotulo (aurora .lb): so no item em foco.
                float lw = measure(RAIL_LABELS[i], 15, Theme.MED) + 28;
                box.set(x + row.itemW + 8, y + 8, x + row.itemW + 8 + lw, y + row.itemH - 8);
                fill.setColor(0xE6141A24);
                c.drawRoundRect(box, 22, 22, fill);
                line.setColor(Theme.GLASS_LINE);
                line.setStrokeWidth(2f);
                c.drawRoundRect(box, 22, 22, line);
                label(c, RAIL_LABELS[i], x + row.itemW + 22, y + row.itemH / 2f + 5, 15, Theme.TEXT, Theme.MED);
            }
        }
    }

    private void drawClock(Canvas c) {
        text.setTextAlign(Paint.Align.LEFT);
        label(c, clock, CLOCK_X, CLOCK_Y, 118, Theme.TEXT, thin);
        label(c, date, CLOCK_X + 4, DATE_Y, 21, Theme.TEXT_MUTED, Theme.LIGHT);
    }

    private void drawWifi(Canvas c) {
        boolean connected = wifiSsid.length() > 0 && !"Desconectado".equals(wifiSsid);
        text.setTextAlign(Paint.Align.RIGHT);
        label(c, "WI-FI", WIFI_RIGHT, WIFI_TOP, 13, Theme.TEXT_FAINT, Theme.MED);
        label(c, connected ? wifiSsid : "Sem rede", WIFI_RIGHT, WIFI_TOP + 34, 21,
                connected ? Theme.TEXT : Theme.TEXT_MUTED, Theme.LIGHT);
        if (connected) {
            float bx = WIFI_RIGHT - 25;
            float by = WIFI_TOP + 66;
            float[] hs = {5, 8, 11, 14};
            for (int i = 0; i < 4; i++) {
                fill.setColor(i < wifiBars ? Theme.ICE : 0x3DFFFFFF);
                box.set(bx + i * 7, by - hs[i], bx + i * 7 + 4, by);
                c.drawRoundRect(box, 2, 2, fill);
            }
            label(c, wifiSignal, WIFI_RIGHT, WIFI_TOP + 90, 14, Theme.TEXT_FAINT, Theme.REG);
        }
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void drawDock(Canvas c, HomeRow row, int rowIndex) {
        glassPanel(c, DOCK_X, DOCK_Y, DOCK_W, DOCK_H, 18);
        label(c, "SEUS APPS", DOCK_X + 24, DOCK_Y + 30, 13, Theme.TEXT_FAINT, Theme.MED);

        for (int i = 0; i < row.size(); i++) {
            HomeItem item = row.items.get(i);
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float x = row.padX + i * (row.itemW + row.gap);
            float y = row.y;
            float cx = x + row.itemW / 2f, cy = y + row.itemH / 2f;
            c.save();
            if (focused && !reduceMotion) c.scale(1.05f, 1.05f, cx, cy);

            if (focused) {
                box.set(x, y, x + row.itemW, y + row.itemH);
                fill.setColor(0x26FFFFFF);
                c.drawRoundRect(box, 14, 14, fill);
            }

            if (item.icon != null) {
                int pad = (row.itemW - 60) / 2;
                item.icon.setBounds((int) x + pad, (int) y + 6, (int) x + pad + 60, (int) y + 66);
                item.icon.draw(c);
            } else {
                box.set(x + 34, y + 10, x + row.itemW - 34, y + 62);
                fill.setColor(0x16FFFFFF);
                c.drawRoundRect(box, 12, 12, fill);
                float gw = measure("+", 26, Theme.LIGHT);
                label(c, "+", x + (row.itemW - gw) / 2f, y + 46, 26,
                        Theme.ACCENT, Theme.LIGHT);
            }
            float tw = measure(item.label, 13, Theme.MED);
            label(c, ellipsize(item.label, row.itemW, 13, Theme.MED), x + (row.itemW - tw) / 2f,
                    y + row.itemH - 12, 13, focused ? Theme.TEXT : Theme.TEXT_MUTED, Theme.MED);

            if (focused) {
                box.set(x, y, x + row.itemW, y + row.itemH);
                line.setColor(Theme.RING);
                line.setStrokeWidth(2.5f);
                c.drawRoundRect(box, 14, 14, line);
            }
            c.restore();
        }
    }

    /** Painel de vidro estatico do aurora.html (.glass): fill translucido, fio e brilho superior. */
    private void glassPanel(Canvas c, float x, float y, float w, float h, float r) {
        box.set(x, y, x + w, y + h);
        fill.setColor(Theme.GLASS);
        c.drawRoundRect(box, r, r, fill);
        line.setColor(Theme.GLASS_LINE);
        line.setStrokeWidth(1f);
        c.drawRoundRect(box, r, r, line);
        line.setColor(Theme.GLASS_HI);
        box.set(x + r * 0.6f, y + 1f, x + w - r * 0.6f, y + 2f);
        c.drawLine(box.left, box.top, box.right, box.top, line);
    }

    // ------------------------------------------------------------------ teclado

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (overlays != null && overlays.isOpen()) {
            boolean handled = overlays.onKeyUp(keyCode, event);
            invalidate();
            return handled;
        }
        return super.onKeyUp(keyCode, event);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (overlays != null && overlays.isOpen()) {
            boolean handled = overlays.onKeyDown(keyCode, event);
            invalidate();
            return handled;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (focusRow != ROW_RAIL) {
                focusRow = ROW_RAIL;
                focusCol = rows.get(ROW_RAIL).clamp(railCol);
                invalidate();
                return true;
            }
            // Home e a raiz: BACK no rail nao abre overlay de energia (queixa
            // central de navegabilidade). Consome e fica.
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (focusRow == ROW_RAIL) {
                if (focusCol == 0) { host.focusBar(); return true; }
                focusCol--;
                railCol = focusCol;
            } else {
                focusRow = ROW_RAIL;            // dock -> rail (mesma banda)
                focusCol = rows.get(ROW_RAIL).clamp(railCol);
            }
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (focusRow == ROW_RAIL) {
                HomeRow rail = rows.get(ROW_RAIL);
                if (focusCol < rail.size() - 1) {
                    focusCol++;                 // desce DENTRO da coluna do rail
                    railCol = focusCol;
                } else {
                    focusRow = ROW_DOCK;        // fim do rail -> dock
                    focusCol = 0;
                }
            } // dock: ja e a ultima zona
            focusCol = rows.get(focusRow).clamp(focusCol);
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            int step = keyCode == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1;
            if (focusRow == ROW_RAIL) {
                if (step < 0) { invalidate(); return true; } // borda esquerda: fica
                focusRow = ROW_DOCK;                         // RIGHT sai para o dock
                focusCol = 0;
            } else {
                HomeRow row = rows.get(ROW_DOCK);
                if (step < 0 && focusCol == 0) {
                    focusRow = ROW_RAIL;    // dock -> rail (mesma banda vertical)
                    focusCol = rows.get(ROW_RAIL).clamp(railCol);
                } else {
                    focusCol = ((focusCol + step) % row.size() + row.size()) % row.size();
                }
            }
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            HomeItem item = rows.get(focusRow).get(focusCol);
            if (item != null) host.onAction(item);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            host.openOverlay(Actions.OPEN_QUICK);   // MENU = ajustes rapidos, nao energia
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    // ------------------------------------------------------------- utilitarios

    private String ellipsize(String value, float maxPx, float size, Typeface tf) {
        if (value == null || value.length() == 0) return "";
        if (measure(value, size, tf) <= maxPx) return value;
        String cut = value;
        while (cut.length() > 1 && measure(cut + "\u2026", size, tf) > maxPx) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "\u2026";
    }

    private void label(Canvas c, String value, float x, float y, float size, int color, Typeface tf) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTypeface(tf);
        c.drawText(value == null ? "" : value, x, y, text);
    }

    private float measure(String value, float size, Typeface tf) {
        text.setTextSize(size);
        text.setTypeface(tf);
        return text.measureText(value == null ? "" : value);
    }
}
