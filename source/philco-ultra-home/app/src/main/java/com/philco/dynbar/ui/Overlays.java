package com.philco.dynbar.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.KeyEvent;

import com.philco.dynbar.TvInputController;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Overlays da Home (grade de apps, painel rapido, wallpapers, energia, busca,
 * TV Hub). Desenho e navegacao proprios; efeitos colaterais passam pelo {@link Host}.
 */
public final class Overlays {

    public static final int NONE = 0, APPS = 1, QUICK = 2, WALL = 3, POWER = 4, SEARCH = 5, PREFS = 6,
            TV = 7;

    public interface Host {
        ArrayList<AppEntry> apps();
        void launch(AppEntry entry);
        boolean togglePin(AppEntry entry);
        boolean isPinned(AppEntry entry);
        int volumePercent();
        void nudgeVolume(int steps);
        boolean isMuted();
        void toggleMute();
        float brightness();
        void nudgeBrightness(float delta);
        int wallpaper();
        void previewWallpaper(int index);
        void commitWallpaper(int index);
        void openSettings();
        boolean remoteActive();
        void toggleRemote();
        int volumeStep();
        void setVolumeStep(int step);
        boolean reduceMotion();
        void setReduceMotion(boolean on);
        int idleMinutes();
        void setIdleMinutes(int minutes);
        boolean performanceMode();
        void setPerformanceMode(boolean on);
        void openDiagnostics();
        void closeOverlay();
        void toast(String message);

        // TV Hub: entrada Realtek ativa (-1 = firmware nao informou) e troca real.
        int activeInput();
        void switchInput(int index);
    }

    private static final int KEY_SPACE = 26, KEY_DEL = 27, KEY_CLEAR = 28;
    private static final int RESULT_COLS = 6;
    private static final String[] WALL_NAMES = {"Aurora", "P\u00f4r do sol", "Oceano", "Floresta", "Grafite"};
    private static final String[] PREFS_LABELS = {"Passo", "Anima\u00e7\u00f5es", "Papel", "Diagn\u00f3stico", "Modo desempenho", "Repouso"};
    private static final int PREF_STEP = 0, PREF_MOTION = 1, PREF_WALL = 2,
            PREF_DIAG = 3, PREF_PERF = 4, PREF_IDLE = 5;
    private static final String[] QUICK_ROWS = {"Volume do sistema", "Mudo", "Brilho da tela",
            "Papel de parede", "Central Remota", "Prefer\u00eancias", "Diagn\u00f3stico",
            "Configura\u00e7\u00f5es do Android", "Sobre o PhilcoOS"};
    private static final String[] POWER_ROWS = {"Tela em espera", "Reiniciar TV", "Desligar TV", "Cancelar"};

    private final Host host;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF box = new RectF();

    private int current = NONE;
    private int index;
    private boolean inResults;
    private int tvCard;             // coluna memorizada na fileira de entradas do TV Hub

    // Wallpaper de origem (preview nao confirmado). -1 = nada a restaurar.
    private int wallOrigin = -1;

    private final StringBuilder query = new StringBuilder();
    private final ArrayList<AppEntry> results = new ArrayList<AppEntry>();
    private int keyIndex, resultIndex;
    private String resultCount = "";                 // cache (evita concatenação por frame)
    private static final Locale PT_BR = new Locale("pt", "BR");
    private final String[] keys = new String[29];

    public Overlays(Host host) {
        this.host = host;
        for (int i = 0; i < 26; i++) keys[i] = String.valueOf((char) ('A' + i));
        keys[KEY_SPACE] = "ESPA\u00c7O";
        keys[KEY_DEL] = "APAGAR";
        keys[KEY_CLEAR] = "LIMPAR";
        text.setColor(Theme.TEXT);
        line.setStyle(Paint.Style.STROKE);
    }

    public boolean isOpen() { return current != NONE; }

    public void open(int which) {
        // Saindo do wallpaper sem confirmar: devolve o papel de origem.
        if (current == WALL && wallOrigin >= 0) {
            host.previewWallpaper(wallOrigin);
            wallOrigin = -1;
        }
        current = which == NONE ? NONE : which;
        index = 0;
        inResults = false;
        if (which == WALL) {
            wallOrigin = host.wallpaper();
            index = wallOrigin;
        }
        if (which == TV) {
            // Comeca na entrada ativa real (quando o firmware informa).
            int at = host.activeInput();
            tvCard = at < 0 ? 0 : Math.min(at, 4);
            index = tvCard;
        }
        if (which == SEARCH) {
            query.setLength(0);
            keyIndex = 0;
            resultIndex = 0;
            refilter();
        }
    }

    public void close() {
        if (current == WALL && wallOrigin >= 0) host.previewWallpaper(wallOrigin);
        wallOrigin = -1;
        current = NONE;
    }

    // ---------------------------------------------------------------- teclado

    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (current == SEARCH) { searchKey(keyCode, event); return true; }

        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            host.closeOverlay();
            return true;
        }
        if (current == APPS && keyCode == KeyEvent.KEYCODE_MENU) {
            togglePinFocused();
            return true;
        }
        int count = count();
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) { horizontal(-1); return true; }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) { horizontal(1); return true; }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            final boolean up = keyCode == KeyEvent.KEYCODE_DPAD_UP;
            if (current == TV) {
                // Fileiras: 0 = entradas (5 cards), 1 = volume, 2 = brilho, 3 = remota.
                int row = index < 5 ? 0 : index - 4;
                int col = index < 5 ? index : tvCard;
                row = up ? Math.max(0, row - 1) : Math.min(3, row + 1);
                index = row == 0 ? Math.min(col, 4) : 4 + row;
                if (index < 5) tvCard = index;
                return true;
            }
            if (current == APPS) {
                final int cols = appsCols();
                if (up) { if (index - cols >= 0) index -= cols; }
                else if (index + cols < host.apps().size()) index += cols;
            } else {
                index = up ? Math.max(0, index - 1) : Math.min(count - 1, index + 1);
            }
            if (current == WALL) host.previewWallpaper(index);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            activate();
            return true;
        }
        return true;
    }

    public boolean onKeyUp(int keyCode, KeyEvent event) {
        return current != NONE;
    }

    private int count() {
        if (current == APPS) return Math.max(1, host.apps().size());
        if (current == WALL) return WALL_NAMES.length;
        if (current == QUICK) return QUICK_ROWS.length;
        if (current == PREFS) return PREFS_LABELS.length;
        if (current == TV) return 8;   // 5 entradas + volume + brilho + remota
        return POWER_ROWS.length;
    }

    /** Colunas da grade de apps: adapta ao numero de apps (1..6) e e usada tambem na navegacao. */
    private int appsCols() {
        return Math.max(1, Math.min(6, host.apps().size()));
    }

    private float measureText(String value, float size, android.graphics.Typeface tf) {
        text.setTextSize(size);
        text.setTypeface(tf);
        return text.measureText(value == null ? "" : value);
    }

    private static int wrap(int value, int count) {
        if (count <= 0) return 0;
        int v = value % count;
        return v < 0 ? v + count : v;
    }

    private void horizontal(int dir) {
        int count = count();
        if (current == QUICK && index == 0) host.nudgeVolume(dir * host.volumeStep());
        else if (current == QUICK && index == 2) host.nudgeBrightness(0.05f * dir);
        else if (current == TV && index < 5) { tvCard = wrap(index + dir, 5); index = tvCard; }
        else if (current == TV && index == 5) host.nudgeVolume(dir * host.volumeStep());
        else if (current == TV && index == 6) host.nudgeBrightness(0.05f * dir);
        else if (current == PREFS && index == PREF_STEP) cycleVolumeStep(dir);
        else if (current == PREFS && index == PREF_MOTION) host.setReduceMotion(!host.reduceMotion());
        else if (current == PREFS && index == PREF_PERF) host.setPerformanceMode(!host.performanceMode());
        else if (current == PREFS && index == PREF_IDLE) cycleIdleMinutes(dir);
        else index = wrap(index + dir, count);
        if (current == WALL) host.previewWallpaper(index);
    }

    private void togglePinFocused() {
        ArrayList<AppEntry> list = host.apps();
        if (list.isEmpty()) return;
        AppEntry entry = list.get(Math.min(index, list.size() - 1));
        // O Host persiste, reconstrui a grade e mostra o toast do resultado.
        // Se nao mudou (limite de fixados), avisa aqui.
        if (!host.togglePin(entry)) {
            host.toast("A Home comporta at\u00e9 " + AppCatalog.MAX_PINS + " apps fixados.");
        }
    }

    private void activate() {
        if (current == APPS) {
            ArrayList<AppEntry> list = host.apps();
            if (list.isEmpty()) return;
            AppEntry entry = list.get(Math.min(index, list.size() - 1));
            host.launch(entry);
            return;
        }
        if (current == WALL) {
            host.commitWallpaper(index);
            wallOrigin = -1;
            host.closeOverlay();
            return;
        }
        if (current == QUICK) {
            if (index == 0) host.nudgeVolume(host.volumeStep());
            else if (index == 1) host.toggleMute();
            else if (index == 2) host.nudgeBrightness(0.1f);
            else if (index == 3) open(WALL);
            else if (index == 4) host.toggleRemote();
            else if (index == 5) open(PREFS);
            else if (index == 6) host.openDiagnostics();
            else if (index == 7) host.openSettings();
            else host.toast("PhilcoOS ULTRA 777 \u00b7 Home nativa \u00b7 API 19");
            return;
        }
        if (current == PREFS) {
            if (index == 0) cycleVolumeStep(1);
            else if (index == 1) host.setReduceMotion(!host.reduceMotion());
            else if (index == 2) open(WALL);
            else if (index == 3) host.openDiagnostics();
            else if (index == 4) host.setPerformanceMode(!host.performanceMode());
            else cycleIdleMinutes(1);
            return;
        }
        if (current == TV) {
            // Entradas: troca real via TvInputController. Volume/brilho: OK = +1 passo.
            if (index < 5) host.switchInput(index);
            else if (index == 5) host.nudgeVolume(host.volumeStep());
            else if (index == 6) host.nudgeBrightness(0.1f);
            else if (index == 7) host.toggleRemote();
            return;
        }
        if (current == POWER) {
            if (index == 0) host.toast("Standby depende do servi\u00e7o privilegiado da Philco.");
            else if (index == 1) host.toast("Reiniciar exige permiss\u00e3o de sistema.");
            else if (index == 2) host.toast("Desligar exige servi\u00e7o privilegiado da ROM.");
            else host.closeOverlay();
            return;
        }
    }

    // ----------------------------------------------------------------- busca

    private void refilter() {
        results.clear();
        String q = query.toString().toLowerCase(PT_BR).trim();
        for (AppEntry a : host.apps()) {
            if (q.length() == 0 || a.label.toLowerCase(PT_BR).contains(q)) results.add(a);
        }
        if (resultIndex >= results.size()) resultIndex = Math.max(0, results.size() - 1);
        resultCount = results.size() + " app(s)";
    }

    private void searchKey(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            host.closeOverlay();
            return;
        }
        if (!inResults) {
            if (keyCode == KeyEvent.KEYCODE_DEL) {
                if (query.length() > 0) query.deleteCharAt(query.length() - 1);
                refilter();
                return;
            }
            int ch = event.getUnicodeChar();
            if (ch > 32 && ch < 127) {
                char c = (char) ch;
                if (Character.isLetterOrDigit(c) || c == ' ') {
                    query.append(c);
                    refilter();
                }
                return;
            }
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            if (inResults) inResults = false;
            else keyIndex = Math.max(0, keyIndex - 10);
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            if (!inResults) {
                if (keyIndex + 10 < keys.length) keyIndex += 10;
                else if (!results.isEmpty()) { inResults = true; resultIndex = 0; }
            }
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (inResults) resultIndex = Math.max(0, resultIndex - 1);
            else keyIndex = Math.max(0, keyIndex - 1);
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (inResults) resultIndex = Math.min(Math.min(results.size(), RESULT_COLS) - 1, resultIndex + 1);
            else keyIndex = Math.min(keys.length - 1, keyIndex + 1);
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (inResults) {
                if (!results.isEmpty()) host.launch(results.get(Math.min(resultIndex, results.size() - 1)));
                return;
            }
            if (keyIndex == KEY_SPACE) query.append(' ');
            else if (keyIndex == KEY_DEL) {
                if (query.length() > 0) query.deleteCharAt(query.length() - 1);
            } else if (keyIndex == KEY_CLEAR) query.setLength(0);
            else query.append(keys[keyIndex]);
            refilter();
        }
    }

    // ---------------------------------------------------------------- desenho

    public void draw(Canvas c) {
        fill.setColor(0xE6050710);
        c.drawRect(0, 0, Theme.W, Theme.H, fill);
        float left = 100, top = 88, right = 1180, bottom = 632;
        box.set(left, top, right, bottom);
        fill.setColor(0xF2121419);
        c.drawRoundRect(box, 26, 26, fill);
        line.setColor(0x22FFFFFF);
        line.setStrokeWidth(1.5f);
        c.drawRoundRect(box, 26, 26, line);

        label(c, title(), left + 36, top + 52, 28, Theme.TEXT, Theme.BOLD);
        boolean inApps = current == APPS;
        label(c, inApps
                        ? "\u2190 \u2192 \u2191 \u2193 navegar \u00b7 OK abre \u00b7 MENU fixa \u00b7 VOLTAR fechar"
                        : "\u2190 \u2192 \u2191 \u2193 navegar \u00b7 OK selecionar \u00b7 VOLTAR fechar",
                left + 36, bottom - 22, 12, Theme.TEXT_MUTED, Theme.REG);

        if (current == APPS) drawApps(c);
        else if (current == QUICK) drawQuick(c);
        else if (current == PREFS) drawPrefs(c);
        else if (current == WALL) drawWalls(c, left, top);
        else if (current == SEARCH) drawSearch(c);
        else if (current == TV) drawTv(c, left, top);
        else drawPower(c, left, top);
    }

    private String title() {
        if (current == APPS) return "Aplicativos";
        if (current == QUICK) return "Painel r\u00e1pido";
        if (current == PREFS) return "Prefer\u00eancias";
        if (current == WALL) return "Papel de parede";
        if (current == SEARCH) return "Buscar aplicativos";
        if (current == TV) return "TV Hub";
        return "Energia";
    }

    private void drawApps(Canvas c) {
        ArrayList<AppEntry> list = host.apps();
        int cols = appsCols();
        int perPage = cols * 3;
        int start = (index / perPage) * perPage;
        int pageCount = Math.min(perPage, list.size() - start);
        int rows = (pageCount + cols - 1) / cols;
        float gap = 20f, availW = 1144f - 136f, availH = 600f - 176f;
        float tileW = (availW - (cols - 1) * gap) / cols;
        float tileH = 128f, rowGap = 12f;
        float blockH = rows * tileH + (rows - 1) * rowGap;
        float y0 = 176f + Math.max(0f, (availH - blockH) / 2f);
        for (int i = start; i < list.size() && i < start + perPage; i++) {
            int slot = i - start, col = slot % cols, row = slot / cols;
            float x = 136 + col * (tileW + gap), y = y0 + row * (tileH + rowGap);
            boolean focused = i == index;
            tile(c, x, y, tileW, tileH, focused);
            AppEntry a = list.get(i);
            if (a.icon != null) {
                float ic = 56f;
                a.icon.setBounds((int) (x + (tileW - ic) / 2f), (int) (y + 16),
                        (int) (x + (tileW + ic) / 2f), (int) (y + 16 + ic));
                a.icon.draw(c);
            }
            String sub = host.isPinned(a) ? "FIXADO" : "MENU fixa/desafixa";
            float tw = measureText(a.shortLabel, 15, Theme.MED);
            label(c, a.shortLabel, x + (tileW - tw) / 2f, y + tileH - 34, 15, Theme.TEXT, Theme.MED);
            float sw = measureText(sub, 11, Theme.REG);
            label(c, sub, x + (tileW - sw) / 2f, y + tileH - 14, 11, Theme.TEXT_FAINT, Theme.REG);
        }
        if (list.isEmpty()) label(c, "Nenhum aplicativo inicializ\u00e1vel encontrado.", 136, 220, 16, Theme.TEXT_MUTED, Theme.REG);
    }

    private void drawQuick(Canvas c) {
        for (int i = 0; i < QUICK_ROWS.length; i++) {
            float y = 150 + i * 50;
            boolean focused = i == index;
            tile(c, 136, y, 908, 42, focused);
            label(c, QUICK_ROWS[i], 164, y + 28, 15, Theme.TEXT, Theme.MED);
            if (i == 0 || i == 2) {
                int pctVal = i == 0 ? host.volumePercent() : Math.round(host.brightness() * 100);
                float pct = pctVal / 100f;
                float bx = 520, bw = 440, by = y + 17, bh = 8;
                box.set(bx, by, bx + bw, by + bh);
                fill.setColor(0x22FFFFFF);
                c.drawRoundRect(box, bh / 2f, bh / 2f, fill);
                box.set(bx, by, bx + bw * pct, by + bh);
                fill.setColor(Theme.ACCENT);
                c.drawRoundRect(box, bh / 2f, bh / 2f, fill);
                label(c, pctVal + "%", 1000, y + 28, 14, Theme.ACCENT, Theme.BOLD);
            } else if (i == 1) {
                label(c, host.isMuted() ? "mudo" : "som ativo", 970, y + 28, 13, Theme.TEXT_MUTED, Theme.REG);
            } else if (i == 4) {
                label(c, host.remoteActive() ? "ativa" : "desligada", 970, y + 28, 13,
                        host.remoteActive() ? Theme.ACCENT : Theme.TEXT_MUTED, Theme.REG);
            }
        }
    }

    private void drawPrefs(Canvas c) {
        String[] values = {host.volumeStep() + " n\u00edvel(is)", host.reduceMotion() ? "desligadas" : "ligadas",
                "abrir", "abrir", host.performanceMode() ? "ligado" : "desligado",
                host.idleMinutes() == 0 ? "desligado" : host.idleMinutes() + " min"};
        for (int i = 0; i < PREFS_LABELS.length; i++) {
            float y = 150 + i * 62;
            boolean focused = i == index;
            tile(c, 136, y, 908, 56, focused);
            label(c, PREFS_LABELS[i], 164, y + 36, 18, Theme.TEXT, Theme.MED);
            label(c, values[i], 920, y + 36, 15, Theme.ACCENT, Theme.BOLD);
        }
        label(c, "\u2190 \u2192 altera \u00b7 OK abre/aplica", 600, 540, 12, Theme.TEXT_FAINT, Theme.REG);
    }

    private void cycleVolumeStep(int dir) {
        int step = host.volumeStep();
        if (dir > 0) step = step >= 3 ? 1 : step + 1;
        else step = step <= 1 ? 3 : step - 1;
        host.setVolumeStep(step);
    }

    private void cycleIdleMinutes(int dir) {
        int[] values = {0, 5, 10, 15};
        int current = host.idleMinutes();
        int at = 0;
        for (int i = 0; i < values.length; i++) if (values[i] == current) at = i;
        at = (at + (dir > 0 ? 1 : values.length - 1)) % values.length;
        host.setIdleMinutes(values[at]);
    }

    private void drawWalls(Canvas c, float left, float top) {
        for (int i = 0; i < WALL_NAMES.length; i++) {
            float x = left + 36 + i * 204;
            boolean focused = i == index;
            tile(c, x, top + 90, 188, 150, focused);
            fill.setColor(wallColor(i));
            box.set(x + 8, top + 98, x + 180, top + 206);
            c.drawRoundRect(box, 12, 12, fill);
            label(c, WALL_NAMES[i], x + 8, top + 228, 13, Theme.TEXT_MUTED, Theme.REG);
        }
    }

    private static int wallColor(int i) {
        if (i == 1) return 0xFF8A3A30;
        if (i == 2) return 0xFF08304F;
        if (i == 3) return 0xFF12382A;
        if (i == 4) return 0xFF20232C;
        return 0xFF1C3D63;
    }

    private void drawPower(Canvas c, float left, float top) {
        label(c, "A\u00e7\u00f5es reais dependem do TvManager/permiss\u00e3o da ROM.",
                left + 36, top + 92, 12, Theme.TEXT_FAINT, Theme.REG);
        for (int i = 0; i < POWER_ROWS.length; i++) {
            float y = top + 150 + i * 74;
            boolean focused = i == index;
            tile(c, left + 36, y, 620, 44, focused);
            label(c, POWER_ROWS[i], left + 60, y + 30, 16, Theme.TEXT, Theme.REG);
        }
    }

    private void drawSearch(Canvas c) {
        // Campo de consulta.
        box.set(136, 156, 1144, 198);
        fill.setColor(0x1FFFFFFF);
        c.drawRoundRect(box, 14, 14, fill);
        String shown = query.length() == 0 ? "Digite com as teclas abaixo ou no teclado..." : query.toString();
        label(c, shown, 158, 184, 20, query.length() == 0 ? Theme.TEXT_FAINT : Theme.TEXT, Theme.MED);
        label(c, resultCount, 1060, 184, 12, Theme.TEXT_MUTED, Theme.REG);

        // Teclado 10 x 3 compacto (deixa mais altura para os resultados).
        for (int i = 0; i < keys.length; i++) {
            int col = i % 10, row = i / 10;
            float x = 136 + col * 100, y = 210 + row * 38;
            boolean focused = !inResults && i == keyIndex;
            tile(c, x, y, 88, 32, focused);
            boolean wide = i >= KEY_SPACE;
            label(c, keys[i], x + (wide ? 8 : 30), y + 22, wide ? 10 : 16,
                    focused ? Theme.TEXT : Theme.TEXT_MUTED, Theme.BOLD);
        }

        // Resultados: cards maiores e mais altos, logo abaixo do teclado.
        int show = Math.min(results.size(), RESULT_COLS);
        for (int i = 0; i < show; i++) {
            float x = 136 + i * 168, y = 344;
            boolean focused = inResults && i == resultIndex;
            tile(c, x, y, 160, 150, focused);
            AppEntry a = results.get(i);
            if (a.icon != null) {
                a.icon.setBounds((int) x + 52, (int) y + 18, (int) x + 108, (int) y + 74);
                a.icon.draw(c);
            }
            label(c, a.shortLabel, x + 12, y + 108, 14, Theme.TEXT, Theme.MED);
            label(c, "OK abre", x + 12, y + 130, 11, Theme.TEXT_FAINT, Theme.REG);
        }
        if (results.isEmpty()) {
            label(c, "Nenhum app corresponde \u00e0 busca.", 136, 380, 15, Theme.TEXT_MUTED, Theme.REG);
        } else if (results.size() > RESULT_COLS) {
            label(c, "+" + (results.size() - RESULT_COLS) + " outros \u2014 refine a busca", 136, 520, 12, Theme.TEXT_FAINT, Theme.REG);
        }
    }

    private void drawTv(Canvas c, float left, float top) {
        // Fileira de entradas: as 5 fontes reais do TvInputController (USB orienta app).
        int active = host.activeInput();
        for (int i = 0; i < TvInputController.NAMES.length; i++) {
            float x = left + 36 + i * 205;
            boolean focused = i == index;
            tile(c, x, top + 84, 185, 150, focused);
            label(c, TvInputController.NAMES[i], x + 16, top + 116, 20, Theme.TEXT, Theme.BOLD);
            String state;
            int stateColor;
            if (i == active) { state = "Ativa"; stateColor = Theme.ACCENT; }
            else if (i == 4) { state = "via app de m\u00eddia"; stateColor = Theme.TEXT_FAINT; }
            else if (active < 0) { state = "\u2014"; stateColor = Theme.TEXT_FAINT; }
            else { state = "dispon\u00edvel"; stateColor = Theme.TEXT_MUTED; }
            label(c, state, x + 16, top + 142, 12, stateColor, Theme.REG);
            label(c, "OK troca", x + 16, top + 216, 11, focused ? Theme.ACCENT : Theme.TEXT_FAINT, Theme.REG);
        }
        if (active < 0) {
            label(c, "Firmware n\u00e3o informou a entrada ativa \u2014 troque e o estado atualiza.",
                    left + 36, top + 262, 12, Theme.TEXT_FAINT, Theme.REG);
        }

        // Sliders reais (mesmos controles do Painel r\u00e1pido).
        sliderRow(c, top + 292, "Volume", host.volumePercent(), index == 5);
        sliderRow(c, top + 356, "Brilho", Math.round(host.brightness() * 100), index == 6);

        // Central Remota: estado real do servi\u00e7o.
        boolean rem = host.remoteActive();
        tile(c, left + 36, top + 420, 908, 42, index == 7);
        label(c, "Central Remota", left + 60, top + 446, 15, Theme.TEXT, Theme.MED);
        label(c, rem ? "ativa \u00b7 OK desliga" : "desligada \u00b7 OK liga", 940, top + 446, 13,
                rem ? Theme.ACCENT : Theme.TEXT_MUTED, Theme.REG);
    }

    private void sliderRow(Canvas c, float y, String name, int pctVal, boolean focused) {
        tile(c, 136, y, 908, 42, focused);
        label(c, name, 164, y + 28, 15, Theme.TEXT, Theme.MED);
        float pct = pctVal / 100f;
        float bx = 520, bw = 440, by = y + 17, bh = 8;
        box.set(bx, by, bx + bw, by + bh);
        fill.setColor(0x22FFFFFF);
        c.drawRoundRect(box, bh / 2f, bh / 2f, fill);
        box.set(bx, by, bx + bw * pct, by + bh);
        fill.setColor(Theme.ACCENT);
        c.drawRoundRect(box, bh / 2f, bh / 2f, fill);
        label(c, pctVal + "%", 1000, y + 28, 14, Theme.ACCENT, Theme.BOLD);
    }

    // ------------------------------------------------------------- utilitarios

    private void tile(Canvas c, float x, float y, float w, float h, boolean focused) {
        box.set(x, y, x + w, y + h);
        if (focused) {
            fill.setColor(0x33FFFFFF);
            c.drawRoundRect(box, 16, 16, fill);
            line.setColor(Theme.RING);
            line.setStrokeWidth(2.5f);
            c.drawRoundRect(box, 16, 16, line);
        } else {
            fill.setColor(0x14FFFFFF);
            c.drawRoundRect(box, 16, 16, fill);
        }
    }

    private void label(Canvas c, String value, float x, float y, float size, int color, android.graphics.Typeface tf) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTypeface(tf);
        c.drawText(value == null ? "" : value, x, y, text);
    }
}
