package com.philco.dynbar.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/**
 * Superficie da Home desenhada em Canvas (referencia 1280x720).
 *
 * Estrutura: uma lista de {@link HomeRow} (abas, destaque, prateleiras), cada
 * uma com itens e geometria. O foco e um par (linha, coluna) — sem "zonas"
 * numeradas espalhadas pelo codigo. Idioma visual: fundo cinematografico escuro
 * tipo Apple TV, abas e prateleiras tipo Google TV, anel branco de foco.
 */
public final class HomeSurface extends View {

    public interface Host {
        boolean onAction(HomeItem item);
        void focusBar();
        int wallpaper();
        int activeInput();
        void openOverlay(int which);
        ArrayList<AppEntry> apps();
        ArrayList<AppEntry> pinned();
    }

    private static final int ROW_NAV = 0, ROW_HERO = 1, ROW_INPUTS = 2, ROW_APPS = 3, ROW_UTILS = 4;

    // A Dynamic Bar recolhida mede ~44 dp no topo: a navegacao comeca logo abaixo sem buraco vazio.
    private static final int NAV_Y = 76, NAV_H = 38;
    private static final int HERO_Y = 128, HERO_H = 116;
    private static final int INP_Y = 282, INP_H = 44;
    private static final int APP_Y = 368, APP_H = 104;
    private static final int UTIL_Y = 516, UTIL_H = 44;

    private static final String HERO_EYEBROW = "PHILCO PH42F10  \u00b7  ANDROID 4.4  \u00b7  512 MB";
    private static final String HERO_TITLE = "Central da TV";
    private static final String HERO_SUB = "Escolha uma entrada abaixo, ajuste som e brilho ou abra seus aplicativos.";

    private static final String[] INPUT_NAMES = {"TV", "HDMI 1", "HDMI 2", "AV", "USB"};
    private static final int[] INPUT_COLORS = {0xFF00D8D0, 0xFFFF6BA7, 0xFFFFD25E, 0xFF46D99A, 0xFF62AEFF};

    private final Host host;
    private final Handler handler = new Handler();

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF box = new RectF();
    private final Rect dst = new Rect();

    // Shaders fixos (1280x720): criados uma vez, nenhuma alocacao no onDraw.
    private final LinearGradient scrimSh = new LinearGradient(0, 0, 0, Theme.H,
            new int[]{0x55060810, 0x8006080E, 0x9906080F}, null, Shader.TileMode.CLAMP);
    private final LinearGradient vignetteSh = new LinearGradient(0, 0, Theme.W * 0.8f, 0,
            new int[]{0x6605070B, 0x0005070B}, null, Shader.TileMode.CLAMP);
    private final LinearGradient heroSh = new LinearGradient(Theme.PAD_X, HERO_Y,
            Theme.PAD_X + Theme.CONTENT_W, HERO_Y + HERO_H,
            new int[]{0xFF172233, 0xFF0E141E, 0xFF090D14}, null, Shader.TileMode.CLAMP);

    private final ArrayList<HomeRow> rows = new ArrayList<HomeRow>();

    private final SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d 'de' MMMM", new Locale("pt", "BR"));
    private String date = "";
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            // A hora fica na Dynamic Bar; aqui só a data muda (1x/dia) — evita
            // redesenho 1280x720 a cada 15s (M1 da auditoria).
            String nd = dateFmt.format(new Date());
            if (!nd.equals(date)) { date = nd; invalidate(); }
            handler.postDelayed(this, 15000);
        }
    };

    // Cache de um unico wallpaper (lazy): evita manter 5 bitmaps 640x360 residentes.
    private Bitmap wallCache;
    private int wallCacheIndex = -1;

    private int focusRow = ROW_HERO;
    private int focusCol = 0;
    private int activeInput = -1;

    private Overlays overlays;
    private boolean focusVisible = true;

    private float scale = 1f, ox = 0f, oy = 0f;

    public HomeSurface(Context context, Host host) {
        super(context);
        this.host = host;
        setFocusable(true);
        setFocusableInTouchMode(true);
        // M2: sem LAYER_TYPE_SOFTWARE — a UI nao usa blur/clipPath AA; deixa a GPU compor.
        // setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        line.setStyle(Paint.Style.STROKE);
        ensureWall(host.wallpaper());
        date = dateFmt.format(new Date());
        buildRows();
    }

    // ------------------------------------------------------------------ modelo

    private void buildRows() {
        rows.clear();

        HomeRow nav = new HomeRow(HomeRow.STYLE_TABS, null, NAV_Y, 118, NAV_H, 8, Theme.PAD_X);
        nav.add(new HomeItem(HomeItem.KIND_TAB, "In\u00edcio", null, Theme.ACCENT, Actions.NAV_HOME));
        nav.add(new HomeItem(HomeItem.KIND_TAB, "Apps", null, Theme.ACCENT, Actions.NAV_APPS));
        nav.add(new HomeItem(HomeItem.KIND_TAB, "TV & Som", null, Theme.ACCENT, Actions.NAV_TV));
        nav.add(new HomeItem(HomeItem.KIND_TAB, "Buscar", null, Theme.ACCENT, Actions.OPEN_SEARCH));
        nav.add(new HomeItem(HomeItem.KIND_TAB, "Ajustes", null, Theme.ACCENT, Actions.NAV_SETTINGS));
        rows.add(nav);

        HomeRow hero = new HomeRow(HomeRow.STYLE_HERO, null, HERO_Y, Theme.CONTENT_W, HERO_H, 0, Theme.PAD_X);
        hero.add(new HomeItem(HomeItem.KIND_ACTION, "Painel R\u00e1pido", null, 0xFFFFFFFF, Actions.OPEN_QUICK));
        hero.add(new HomeItem(HomeItem.KIND_ACTION, "Todos os Apps", null, 0xFFFFFFFF, Actions.OPEN_APPS));
        hero.add(new HomeItem(HomeItem.KIND_ACTION, "Papel de Parede", null, 0xFFFFFFFF, Actions.OPEN_WALL));
        rows.add(hero);

        HomeRow inputs = new HomeRow(HomeRow.STYLE_CHIPS, "ENTRADAS", INP_Y, 150, INP_H, 12, Theme.PAD_X);
        activeInput = host.activeInput();
        for (int i = 0; i < INPUT_NAMES.length; i++) {
            inputs.add(new HomeItem(HomeItem.KIND_CHIP, INPUT_NAMES[i], null, INPUT_COLORS[i],
                    Actions.INPUT_SWITCH, i));
        }
        rows.add(inputs);

        HomeRow apps = new HomeRow(HomeRow.STYLE_APPS, "APLICATIVOS", APP_Y, 116, APP_H, 16, Theme.PAD_X);
        rows.add(apps);
        rebuildApps();

        HomeRow utils = new HomeRow(HomeRow.STYLE_CHIPS, "ATALHOS DA TV", UTIL_Y, 176, UTIL_H, 12, Theme.PAD_X);
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "Buscar App", null, 0xFF62AEFF, Actions.OPEN_SEARCH));
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "Papel de Parede", null, 0xFFFF6BA7, Actions.OPEN_WALL));
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "Ajustes", null, 0xFF46D99A, Actions.NAV_SETTINGS));
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "M\u00fasica", null, 0xFF62AEFF, Actions.OPEN_MUSIC));
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "Central Remota", null, 0xFF46D99A, Actions.TOGGLE_REMOTE));
        utils.add(new HomeItem(HomeItem.KIND_CHIP, "Energia", null, 0xFFFFD25E, Actions.OPEN_POWER));
        rows.add(utils);
    }

    /** Reconstroi os tiles quando o catalogo/fixados mudam. Nunca no onDraw. */
    public void rebuildApps() {
        if (rows.size() <= ROW_APPS) return;
        HomeRow row = rows.get(ROW_APPS);
        row.items.clear();
        ArrayList<AppEntry> pinned = host.pinned();
        int max = Math.min(pinned.size(), 7);
        for (int i = 0; i < max; i++) {
            AppEntry a = pinned.get(i);
            HomeItem item = new HomeItem(HomeItem.KIND_APP, a.shortLabel, null, 0xFFFFFFFF,
                    Actions.APP_OPEN, i);
            item.icon = a.icon;
            row.add(item);
        }
        row.add(new HomeItem(HomeItem.KIND_APP, "Ver todos", null, Theme.ACCENT, Actions.OPEN_APPS));
        if (focusRow == ROW_APPS) focusCol = row.clamp(focusCol);
        invalidate();
    }

    public void resetFocus() {
        focusRow = ROW_HERO;
        focusCol = 0;
        invalidate();
    }

    /** Marca a entrada Realtek ativa sem reconstruir a lista de linhas. */
    public void setActiveInput(int index) {
        if (activeInput == index) return;
        activeInput = index;
        invalidate();
    }

    public void setOverlays(Overlays value) { overlays = value; }

    // ------------------------------------------------------------------ bitmaps

    private Bitmap makeWall(int idx, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        Canvas c = new Canvas(b);
        int top, mid, glow;
        switch (idx) {
            case 1: top = 0xFF23123F; mid = 0xFF4A1F48; glow = 0x99FF9A45; break;
            case 2: top = 0xFF05182C; mid = 0xFF07274A; glow = 0x992A78F0; break;
            case 3: top = 0xFF08180F; mid = 0xFF0E2C1F; glow = 0x993CC76C; break;
            case 4: top = 0xFF0C0D11; mid = 0xFF121419; glow = 0x664A5160; break;
            default: top = 0xFF0A0C11; mid = 0xFF16304D; glow = 0x995A1F4A; break;
        }
        fill.setShader(new LinearGradient(0, 0, 0, h, new int[]{top, mid, 0xFF06070B},
                null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(new RadialGradient(w * 0.72f, h * 0.88f, w * 0.85f,
                new int[]{glow, glow & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, fill);
        fill.setShader(null);
        return b;
    }

    private Bitmap ensureWall(int idx) {
        int safe = ((idx % 5) + 5) % 5;
        if (wallCacheIndex != safe || wallCache == null || wallCache.isRecycled()) {
            if (wallCache != null && !wallCache.isRecycled()) wallCache.recycle();
            wallCache = makeWall(safe, 640, 360);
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
        drawBrandAndClock(c);

        for (int i = ROW_HERO; i < rows.size(); i++) {
            HomeRow row = rows.get(i);
            if (row.style == HomeRow.STYLE_HERO) drawHero(c, row, i);
            else {
                if (row.title != null) {
                    label(c, row.title, row.padX, row.y - 16f, 12,
                            Theme.TEXT_MUTED, Theme.MED);
                }
                if (row.style == HomeRow.STYLE_APPS) drawApps(c, row, i);
                else drawChips(c, row, i);
            }
        }

        drawTabs(c, rows.get(ROW_NAV), ROW_NAV);
        if (overlays != null && overlays.isOpen()) overlays.draw(c);
        real.restore();
    }

    private void drawBackdrop(Canvas c) {
        dst.set(0, 0, Theme.W, Theme.H);
        c.drawBitmap(ensureWall(host.wallpaper()), null, dst, fill);
        fill.setShader(scrimSh);
        c.drawRect(0, 0, Theme.W, Theme.H, fill);
        // Escurece a esquerda: texto do destaque sempre legivel.
        fill.setShader(vignetteSh);
        c.drawRect(0, 0, Theme.W, Theme.H, fill);
        fill.setShader(null);
    }

    private void drawBrandAndClock(Canvas c) {
        label(c, "PHILCO", Theme.PAD_X, 40, 17, Theme.TEXT, Theme.BOLD);
        float w = measure("PHILCO", 17, Theme.BOLD);
        label(c, "ULTRA 777", Theme.PAD_X + w + 10, 39, 10, Theme.TEXT_FAINT, Theme.REG);
    }

    private void drawTabs(Canvas c, HomeRow row, int rowIndex) {
        for (int i = 0; i < row.size(); i++) {
            HomeItem item = row.items.get(i);
            float x = row.padX + i * (row.itemW + row.gap);
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float pad = 6f;
            box.set(x, row.y + pad, x + row.itemW, row.y + row.itemH - pad);
            if (focused) {
                fill.setColor(0xFFFFFFFF);
                c.drawRoundRect(box, 20, 20, fill);
            }
            int color = focused ? Theme.TEXT_ON_LIGHT
                    : (focusRow != ROW_NAV && i == 0 ? Theme.ACCENT : Theme.TEXT_MUTED);
            float tw = measure(item.label, 14, focused ? Theme.MED : Theme.REG);
            label(c, item.label, x + (row.itemW - tw) / 2f, row.y + row.itemH / 2f + 5, 14, color,
                    focused ? Theme.MED : Theme.REG);
        }
    }

    private void drawHero(Canvas c, HomeRow row, int rowIndex) {
        float left = row.padX, top = row.y, right = row.padX + row.itemW, bottom = row.y + row.itemH;
        box.set(left, top, right, bottom);
        fill.setShader(heroSh);
        c.drawRoundRect(box, 20, 20, fill);
        fill.setShader(null);
        line.setColor(0x22FFFFFF);
        line.setStrokeWidth(1f);
        c.drawRoundRect(box, 20, 20, line);

        label(c, HERO_EYEBROW, left + 26, top + 26, 11, Theme.ACCENT, Theme.BOLD);
        label(c, HERO_TITLE, left + 26, top + 56, 24, Theme.TEXT, Theme.MED);
        label(c, HERO_SUB, left + 26, top + 76, 11, Theme.TEXT_MUTED, Theme.REG);

        float bx = left + 26;
        for (int i = 0; i < row.size(); i++) {
            HomeItem item = row.items.get(i);
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float y = top + 84;
            float w = measure(item.label, 12, Theme.MED) + 34;
            box.set(bx, y, bx + w, y + 24);
            if (focused) {
                fill.setColor(0xFFFFFFFF);
                c.drawRoundRect(box, 16, 16, fill);
            } else {
                fill.setColor(0x22FFFFFF);
                c.drawRoundRect(box, 16, 16, fill);
                line.setColor(0x30FFFFFF);
                line.setStrokeWidth(1f);
                c.drawRoundRect(box, 16, 16, line);
            }
            int color = focused ? Theme.TEXT_ON_LIGHT : Theme.TEXT;
            label(c, item.label, bx + 17, y + 16, 12, color, focused ? Theme.BOLD : Theme.MED);
            bx += w + 12;
        }
    }

    private void drawApps(Canvas c, HomeRow row, int rowIndex) {
        for (int i = 0; i < row.size(); i++) {
            HomeItem item = row.items.get(i);
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float x = row.padX + i * (row.itemW + row.gap);
            float y = row.y;
            float cx = x + row.itemW / 2f, cy = y + row.itemH / 2f;
            c.save();
            if (focused) c.scale(1.06f, 1.06f, cx, cy);

            box.set(x, y, x + row.itemW, y + row.itemH);
            fill.setColor(focused ? 0x30FFFFFF : 0x16FFFFFF);
            c.drawRoundRect(box, 20, 20, fill);

            if (item.icon != null) {
                int pad = (row.itemW - 56) / 2;
                item.icon.setBounds((int) x + pad, (int) y + 14, (int) x + pad + 56, (int) y + 70);
                item.icon.draw(c);
            } else {
                float ix = x + (row.itemW - 40) / 2f;
                box.set(ix, y + 22, ix + 40, y + 62);
                fill.setColor(item.accent == Theme.ACCENT ? 0x33FFD25E : 0x33FFFFFF);
                c.drawRoundRect(box, 12, 12, fill);
                String glyph = "+";
                float gw = measure(glyph, 24, Theme.LIGHT);
                label(c, glyph, x + (row.itemW - gw) / 2f, y + 50, 24,
                        item.accent == Theme.ACCENT ? Theme.ACCENT : Theme.TEXT, Theme.LIGHT);
            }
            float tw = measure(item.label, 12, Theme.MED);
            label(c, item.label, x + (row.itemW - tw) / 2f, y + row.itemH - 12, 12,
                    focused ? Theme.TEXT : Theme.TEXT_MUTED, Theme.MED);

            if (focused) {
                box.set(x, y, x + row.itemW, y + row.itemH);
                line.setColor(Theme.RING);
                line.setStrokeWidth(2.5f);
                c.drawRoundRect(box, 20, 20, line);
            }
            c.restore();
        }
    }

    private void drawChips(Canvas c, HomeRow row, int rowIndex) {
        for (int i = 0; i < row.size(); i++) {
            HomeItem item = row.items.get(i);
            boolean focused = focusVisible && focusRow == rowIndex && focusCol == i;
            float x = row.padX + i * (row.itemW + row.gap);
            float y = row.y;
            box.set(x, y, x + row.itemW, y + row.itemH);
            fill.setColor(focused ? 0x36FFFFFF : 0x18FFFFFF);
            c.drawRoundRect(box, row.itemH / 2f, row.itemH / 2f, fill);
            fill.setColor(item.accent);
            c.drawCircle(x + 20, y + row.itemH / 2f, 5f, fill);
            label(c, item.label, x + 34, y + row.itemH / 2f + 5, 13, Theme.TEXT,
                    focused ? Theme.MED : Theme.REG);
            if (focused) {
                line.setColor(Theme.RING);
                line.setStrokeWidth(2f);
                c.drawRoundRect(box, row.itemH / 2f, row.itemH / 2f, line);
            } else if (item.action == Actions.INPUT_SWITCH && item.payload == activeInput) {
                line.setColor(item.accent);
                line.setStrokeWidth(2f);
                c.drawRoundRect(box, row.itemH / 2f, row.itemH / 2f, line);
            }
        }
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
            if (focusRow != ROW_NAV) {
                focusRow = ROW_NAV;
                focusCol = 0;
                invalidate();
                return true;
            }
            host.openOverlay(Actions.OPEN_POWER);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (focusRow == ROW_NAV) {
                host.focusBar();
                return true;
            }
            focusRow--;
            clampColumn();
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (focusRow < rows.size() - 1) focusRow++;
            clampColumn();
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            HomeRow row = rows.get(focusRow);
            int count = Math.max(1, row.size());
            int step = (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) ? -1 : 1;
            focusCol = ((focusCol + step) % count + count) % count;
            invalidate();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            HomeItem item = rows.get(focusRow).get(focusCol);
            if (item != null) host.onAction(item);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            host.openOverlay(Actions.OPEN_POWER);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void clampColumn() {
        if (focusRow < 0) focusRow = 0;
        if (focusRow >= rows.size()) focusRow = rows.size() - 1;
        focusCol = rows.get(focusRow).clamp(focusCol);
        // (activeSection derivado: na Home, a aba "Inicio" fica destacada.)
    }

    // ------------------------------------------------------------- utilitarios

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
