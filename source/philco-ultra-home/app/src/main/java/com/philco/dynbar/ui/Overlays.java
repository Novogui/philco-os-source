package com.philco.dynbar.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import com.philco.dynbar.TvInputController;
import com.philco.dynbar.assistant.AssistantPrompts;
import com.philco.dynbar.weather.City;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Overlays da Home (grade de apps, painel rapido, wallpapers, energia, busca,
 * TV Hub). Desenho e navegacao proprios; efeitos colaterais passam pelo {@link Host}.
 */
public final class Overlays {

    public static final int NONE = 0, APPS = 1, QUICK = 2, WALL = 3, POWER = 4, SEARCH = 5, PREFS = 6,
            TV = 7, CITY = 8, AMBIENT = 9, ASSISTANT = 10;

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
        int city();
        void setCity(int index);
        String cityLabel();
        void refreshWeather();
        boolean reduceMotion();
        void setReduceMotion(boolean on);
        int idleMinutes();
        void setIdleMinutes(int minutes);
        boolean performanceMode();
        void setPerformanceMode(boolean on);
        void openDiagnostics();
        void closeOverlay();
        void toast(String message);

        // Ambiente (luz RGB da Home): cor da aura e intensidade 0..100.
        int ambientColor();
        boolean ambientCycle();
        void setAmbient(int argb, boolean cycle);
        int ambientLevel();
        void setAmbientLevel(int level);
        void invalidateSurface();
        android.content.Context context();

        // TV Hub: entrada Realtek ativa (-1 = firmware nao informou) e troca real.
        int activeInput();
        void switchInput(int index);

        // Assistente IA local: resposta da categoria (AssistantPrompts), sem rede.
        String assistantAnswer(int category);
    }

    private static final int KEY_SPACE = 26, KEY_DEL = 27, KEY_CLEAR = 28;
    private static final int RESULT_COLS = 6;
    private final android.graphics.Rect img = new android.graphics.Rect();   // destino de miniatura (zero alloc)
    private volatile Bitmap[] wallThumbs;           // miniaturas dos 15 papeis (decode off-main)
    private volatile boolean wallThumbsLoading;
    /** UI-002fix: invalidacao do worker de thumbs tem que chegar na UI thread (crash 22:58). */
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private int ambientLevelShown = -1;      // cache do texto de intensidade (zero alloc por frame)
    private String ambientLevelText = "0%";
    private android.graphics.LinearGradient ambientCycleGradient;   // reusado em drawAmbient

    private boolean sameAmbientColor(int argb) {
        // Ciclo nao corresponde a nenhum preset: nao marcar checkmark.
        if (host.ambientCycle()) return false;
        return (host.ambientColor() | 0xFF000000) == (argb | 0xFF000000);
    }
    private static final String[] WALL_NAMES = {"Aurora", "P\u00f4r do sol", "Oceano", "Floresta", "Grafite",
            "Amanhecer", "Areia", "Neblina", "Cidade", "Montanha", "C\u00e9u", "Noite", "Campo", "Costa", "Est\u00fadio"};
    private static final String[] PREFS_LABELS = {"Passo", "Anima\u00e7\u00f5es", "Papel", "Diagn\u00f3stico", "Modo desempenho", "Repouso", "Cidade", "Ambiente"};
    private static final int PREF_STEP = 0, PREF_MOTION = 1, PREF_WALL = 2,
            PREF_DIAG = 3, PREF_PERF = 4, PREF_IDLE = 5, PREF_CITY = 6, PREF_AMBIENT = 7;
    private static final String[] QUICK_ROWS = {"Volume do sistema", "Mudo", "Brilho da tela",
            "Papel de parede", "Central Remota", "Prefer\u00eancias", "Diagn\u00f3stico",
            "Configura\u00e7\u00f5es do Android", "Energia", "Sobre o PhilcoOS", "Assistente"};
    // Ícone Material por linha do Painel rápido (mesma ordem de QUICK_ROWS).
    private static final String[] QUICK_ICONS = {Icons.VOLUME_UP, Icons.VOLUME_OFF, Icons.BRIGHTNESS_HIGH,
            Icons.WALLPAPER, Icons.CAST, Icons.TUNE, Icons.INFO,
            Icons.SETTINGS, Icons.BOLT, Icons.INFO, Icons.EXPLORE};
    // Assistente IA local (100% offline): linhas = AssistantPrompts.LABELS.
    private static final String[] ASSIST_ROWS = AssistantPrompts.LABELS;
    private static final String[] ASSIST_ICONS = {Icons.INFO, Icons.SCHEDULE, Icons.WEATHER,
            Icons.CLOUDY, Icons.EXPLORE, Icons.NEWSPAPER, Icons.EVENT,
            Icons.MUSIC_NOTE, Icons.PODCASTS, Icons.SUNNY};
    private static final String[] POWER_ROWS = {"Tela em espera", "Reiniciar TV", "Desligar TV", "Cancelar"};
    // Ícone Material por linha de Preferências (mesma ordem de PREFS_LABELS).
    private static final String[] PREFS_ICONS = {Icons.VOLUME_UP, Icons.PALETTE, Icons.WALLPAPER,
            Icons.INFO, Icons.MEMORY, Icons.EVENT, Icons.LANGUAGE, Icons.PALETTE};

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

    // D6: pilha de overlays aninhados (QUICK->PREFS, QUICK->WALL, PREFS->WALL) para BACK voltar um nivel.
    private final ArrayList<Integer> back = new ArrayList<Integer>();
    private final ArrayList<Integer> backIndex = new ArrayList<Integer>();   // linha de origem em cada nivel

    // Assistente IA local: resposta da linha focada + cache de quebras de linha (zero alloc no desenho).
    private String assistantAnswer;
    private String[] assistantLines;

    private final StringBuilder query = new StringBuilder();
    private final ArrayList<AppEntry> results = new ArrayList<AppEntry>();
    private int keyIndex, resultIndex;
    private int resultScroll;                          // primeiro resultado visível (janela deslizante)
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

    /** Resumo de estado para diagnóstico/logcat. */
    public String toString() {
        return "Overlays{current=" + current + ", index=" + index
                + ", inResults=" + inResults + ", back=" + back.size() + "}";
    }

    public void open(int which) {
        // Saindo do wallpaper sem confirmar: devolve o papel de origem.
        if (current == WALL && wallOrigin >= 0) {
            host.previewWallpaper(wallOrigin);
            wallOrigin = -1;
        }
        if (current != NONE && which != NONE) { back.add(current); backIndex.add(index); }   // D6: empilha overlay+linha de origem
        current = which == NONE ? NONE : which;
        index = 0;
        inResults = false;
        if (which == WALL) {
            wallOrigin = host.wallpaper();
            index = wallOrigin;
            loadWallThumbs();
        }
        if (which == AMBIENT) index = 0;
        if (which == ASSISTANT) { assistantAnswer = null; assistantLines = null; }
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
        back.clear(); backIndex.clear();   // D6: fecha tudo, limpa a pilha
    }

    // ---------------------------------------------------------------- teclado

    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (current == SEARCH) { searchKey(keyCode, event); return true; }

        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (!back.isEmpty()) {
                int prev = back.remove(back.size() - 1);
                index = backIndex.remove(backIndex.size() - 1);   // D6: volta a linha de origem (ex.: Energia)
                if (current == WALL && wallOrigin >= 0) { host.previewWallpaper(wallOrigin); wallOrigin = -1; }
                current = prev;
                index = 0;
                inResults = false;
                if (prev == WALL) { wallOrigin = host.wallpaper(); index = wallOrigin; }
                else if (prev == SEARCH) { query.setLength(0); keyIndex = 0; resultIndex = 0; refilter(); }
                else if (prev == TV) { int at = host.activeInput(); tvCard = at < 0 ? 0 : Math.min(at, 4); index = tvCard; }
                return true;
            }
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
            if (current == WALL) {
                if (up) { if (index - 5 >= 0) index -= 5; }
                else { if (index + 5 < count) index += 5; }
            } else if (current == APPS || current == CITY || current == AMBIENT || current == ASSISTANT) {
                final int cols = (current == CITY || current == ASSISTANT) ? 2 : (current == WALL ? 5 : (current == AMBIENT ? 6 : appsCols()));
                final int size = current == CITY ? City.CITIES.length
                        : (current == ASSISTANT ? ASSIST_ROWS.length
                        : (current == WALL ? WALL_NAMES.length
                        : (current == AMBIENT ? AuroraFxView.PRESETS.length + 1 : host.apps().size())));
                if (up) { if (index - cols >= 0) index -= cols; }
                else {
                    // N7: na última linha parcial, desce para o último app em vez de travar.
                    final int below = index + cols;
                    if (below < size) index = below;
                    else if (index < size - 1) index = size - 1;
                }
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
        if (current == AMBIENT) return AuroraFxView.PRESETS.length + 2;   // 12 cores + tile Ciclo + tile de intensidade
        if (current == QUICK) return QUICK_ROWS.length;
        if (current == PREFS) return PREFS_LABELS.length;
        if (current == TV) return 8;   // 5 entradas + volume + brilho + remota
        if (current == ASSISTANT) return ASSIST_ROWS.length;
        if (current == CITY) return City.CITIES.length;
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
        switch (current) {
            case QUICK:
                if (index == 0) host.nudgeVolume(dir * host.volumeStep());
                else if (index == 2) host.nudgeBrightness(0.05f * dir);
                break;
            case TV:
                if (index < 5) { tvCard = Math.max(0, Math.min(4, index + dir)); index = tvCard; }   // D9: sem wrap na fileira de entradas
                else if (index == 5) host.nudgeVolume(dir * host.volumeStep());
                else if (index == 6) host.nudgeBrightness(0.05f * dir);
                break;
            case PREFS:
                if (index == PREF_STEP) cycleVolumeStep(dir);
                else if (index == PREF_MOTION) host.setReduceMotion(!host.reduceMotion());
                else if (index == PREF_PERF) host.setPerformanceMode(!host.performanceMode());
                else if (index == PREF_IDLE) cycleIdleMinutes(dir);
                break;
            case CITY:
            case ASSISTANT:
                index = Math.max(0, Math.min(count - 1, index + dir));
                break;
            default:
                index = wrap(index + dir, count);
                break;
        }
        if (current == WALL) host.previewWallpaper(index);
    }

    private void togglePinFocused() {
        ArrayList<AppEntry> list = host.apps();
        if (list == null || list.isEmpty()) return;
        AppEntry entry = list.get(Math.min(index, list.size() - 1));
        if (entry == null) return;
        // O Host persiste, reconstrui a grade e mostra o toast do resultado.
        // Se nao mudou (limite de fixados), avisa aqui.
        if (!host.togglePin(entry)) {
            host.toast("A Home comporta at\u00e9 " + AppCatalog.MAX_PINS + " apps fixados.");
        }
    }

    private void activate() {
        switch (current) {
            case APPS: {
                ArrayList<AppEntry> list = host.apps();
                if (list == null || list.isEmpty()) return;
                AppEntry entry = list.get(Math.min(index, list.size() - 1));
                if (entry != null) host.launch(entry);
                return;
            }
            case CITY: {
                if (City.CITIES == null || City.CITIES.length == 0) return;
                host.setCity(Math.max(0, Math.min(City.CITIES.length - 1, index)));
                return;
            }
            case WALL: {
                host.commitWallpaper(index);
                wallOrigin = -1;
                host.closeOverlay();
                return;
            }
            case QUICK: {
                if (index == 0) host.nudgeVolume(host.volumeStep());
                else if (index == 1) host.toggleMute();
                else if (index == 2) host.nudgeBrightness(0.1f);
                else if (index == 3) open(WALL);
                else if (index == 4) host.toggleRemote();
                else if (index == 5) open(PREFS);
                else if (index == 6) host.openDiagnostics();
                else if (index == 7) host.openSettings();
                else if (index == 10) open(ASSISTANT);  // Assistente IA local
                else if (index == 8) open(POWER);   // Energia: overlay de energia (antes orfao)
                else host.toast("PhilcoOS ULTRA 777 \u00b7 Home nativa \u00b7 API 19");
                return;
            }
            case ASSISTANT: {
                setAssistantAnswer(host.assistantAnswer(index));
                return;
            }
            case PREFS: {
                if (index == PREF_STEP) cycleVolumeStep(1);
                else if (index == PREF_MOTION) host.setReduceMotion(!host.reduceMotion());
                else if (index == PREF_WALL) open(WALL);
                else if (index == PREF_DIAG) host.openDiagnostics();
                else if (index == PREF_PERF) host.setPerformanceMode(!host.performanceMode());
                else if (index == PREF_IDLE) cycleIdleMinutes(1);
                else if (index == PREF_CITY) open(CITY);
                else if (index == PREF_AMBIENT) open(AMBIENT);
                return;
            }
            case AMBIENT: {
                final int nColors = AuroraFxView.PRESETS == null ? 0 : AuroraFxView.PRESETS.length;
                final int cicloIndex = nColors;          // tile "Ciclo"
                final int intensityIndex = nColors + 1;  // tile de intensidade
                if (index == cicloIndex) {
                    host.setAmbient(-1, true);
                    host.invalidateSurface();
                } else if (index == intensityIndex) {
                    // OK no tile de intensidade: cicla 0 -> 20 -> 40 -> 60 -> 80 -> 100 -> 0.
                    int lv = host.ambientLevel() + 20;
                    host.setAmbientLevel(lv > 100 ? 0 : lv);
                } else if (nColors > 0 && index >= 0 && index < nColors) {
                    host.setAmbient(AuroraFxView.PRESETS[index], false);
                    host.invalidateSurface();
                }
                return;
            }
            case TV: {
                // Entradas: troca real via TvInputController. Volume/brilho: OK = +1 passo.
                if (index < 5) host.switchInput(index);
                else if (index == 5) host.nudgeVolume(host.volumeStep());
                else if (index == 6) host.nudgeBrightness(0.1f);
                else if (index == 7) host.toggleRemote();
                return;
            }
            case POWER: {
                if (index == 0) host.toast("Standby depende do servi\u00e7o privilegiado da Philco.");
                else if (index == 1) host.toast("Reiniciar exige permiss\u00e3o de sistema.");
                else if (index == 2) host.toast("Desligar exige servi\u00e7o privilegiado da ROM.");
                else host.closeOverlay();
                return;
            }
            default:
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
        resultScroll = 0;   // N1: nova busca recomeça a janela do topo
        resultCount = results.size() + " app(s)";
    }

    // N1: mantém a janela de RESULT_COLS cobrindo o resultIndex (zero alocação).
    private void clampResultScroll() {
        final int max = Math.max(0, results.size() - RESULT_COLS);
        if (resultIndex < resultScroll) resultScroll = resultIndex;
        else if (resultIndex >= resultScroll + RESULT_COLS) resultScroll = resultIndex - RESULT_COLS + 1;
        if (resultScroll > max) resultScroll = max;
    }

    private void searchKey(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            host.closeOverlay();
            return;
        }
        if (!inResults || keyCode == KeyEvent.KEYCODE_DEL || event.getUnicodeChar() > 32) {
            if (inResults) inResults = false;   // D7: voltou ao teclado para corrigir a busca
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
                else if (!results.isEmpty()) { inResults = true; resultIndex = 0; resultScroll = 0; }
            }
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            if (inResults) { resultIndex = Math.max(0, resultIndex - 1); clampResultScroll(); }
            else keyIndex = Math.max(0, keyIndex - 1);
            return;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            if (inResults) { resultIndex = Math.min(results.size() - 1, resultIndex + 1); clampResultScroll(); }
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

        text.setColor(Theme.TEXT_MUTED);
        Icons.draw(c, titleIcon(), text, 26, left + 36, top + 52);
        label(c, title(), left + 72, top + 52, 28, Theme.TEXT, Theme.BOLD);
        boolean inApps = current == APPS;
        label(c, inApps
                        ? "\u2190 \u2192 \u2191 \u2193 navegar \u00b7 OK abre \u00b7 MENU fixa \u00b7 VOLTAR fechar"
                        : "\u2190 \u2192 \u2191 \u2193 navegar \u00b7 OK selecionar \u00b7 VOLTAR fechar",
                left + 36, bottom - 22, 12, Theme.TEXT_MUTED, Theme.REG);

        if (current == APPS) drawApps(c);
        else if (current == QUICK) drawQuick(c);
        else if (current == PREFS) drawPrefs(c);
        else if (current == WALL) drawWalls(c, left, top);
        else if (current == AMBIENT) drawAmbient(c, left, top);
        else if (current == SEARCH) drawSearch(c);
        else if (current == TV) drawTv(c, left, top);
        else if (current == CITY) drawCities(c);
        else if (current == ASSISTANT) drawAssistant(c, left, top);
        else drawPower(c, left, top);
    }

    private String title() {
        if (current == APPS) return "Aplicativos";
        if (current == QUICK) return "Painel r\u00e1pido";
        if (current == PREFS) return "Prefer\u00eancias";
        if (current == WALL) return "Papel de parede";
        if (current == SEARCH) return "Buscar aplicativos";
        if (current == TV) return "TV Hub";
        if (current == CITY) return "Cidade";
        if (current == AMBIENT) return "Ambiente";
        if (current == ASSISTANT) return "Assistente";
        return "Energia";
    }

    /** Ícone Material do overlay atual (cabeçalho do painel). */
    private String titleIcon() {
        if (current == APPS) return Icons.APPS;
        if (current == QUICK) return Icons.TUNE;
        if (current == PREFS) return Icons.SETTINGS;
        if (current == WALL) return Icons.WALLPAPER;
        if (current == SEARCH) return Icons.SEARCH;
        if (current == TV) return Icons.TV;
        if (current == CITY) return Icons.LOCATION_ON;
        if (current == AMBIENT) return Icons.PALETTE;
        if (current == ASSISTANT) return Icons.EXPLORE;
        return Icons.POWER;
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
                float ic = 64f;                 // ícone mais presente (era 56)
                a.icon.setBounds((int) (x + (tileW - ic) / 2f), (int) (y + 12),
                        (int) (x + (tileW + ic) / 2f), (int) (y + 12 + ic));
                a.icon.draw(c);
            }
            // Progressive disclosure: dica de fixação só no tile focado (o rodapé já
            // diz "OK abre · MENU fixa"); tiles fixados continuam identificados.
            String sub = focused
                    ? (host.isPinned(a) ? "FIXADO · MENU fixa/desafixa" : "MENU fixa/desafixa")
                    : (host.isPinned(a) ? "FIXADO" : null);
            float tw = measureText(a.shortLabel, focused ? 16 : 15, focused ? Theme.BOLD : Theme.MED);
            label(c, a.shortLabel, x + (tileW - tw) / 2f, y + tileH - 32, focused ? 16 : 15,
                    focused ? Theme.TEXT : Theme.TEXT_MUTED, focused ? Theme.BOLD : Theme.MED);
            if (sub != null) {
                float sw = measureText(sub, 11, Theme.REG);
                label(c, sub, x + (tileW - sw) / 2f, y + tileH - 13, 11,
                        focused ? Theme.ACCENT : Theme.TEXT_FAINT, Theme.REG);
            }
        }
        if (list.isEmpty()) label(c, "Nenhum aplicativo inicializ\u00e1vel encontrado.", 136, 220, 16, Theme.TEXT_MUTED, Theme.REG);
    }

    private void drawQuick(Canvas c) {
        // 11 linhas com Assistente: passo 40 (era 44) para caber no painel sem invadir o rodape.
        final int quickStep = QUICK_ROWS.length > 10 ? 40 : 44;
        for (int i = 0; i < QUICK_ROWS.length; i++) {
            float y = 150 + i * quickStep;
            boolean focused = i == index;
            tile(c, 136, y, 908, 42, focused);
            text.setColor(Theme.TEXT_MUTED);
            Icons.draw(c, QUICK_ICONS[i], text, 15, 144, y + 28);
            label(c, QUICK_ROWS[i], 196, y + 28, 15, Theme.TEXT, Theme.MED);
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

    /**
     * ASSIST-GLUE 20261208: completa o WIP da sessao-supervisor (a quota dela
     * esgotou com {@code Host.assistantAnswer} + call sites ja postos; faltavam
     * estes dois metodos e a arvore nao compilava). Grade 2x5 com as 10
     * categorias; OK preenche a resposta da categoria focada.
     */
    private void drawAssistant(Canvas c, float left, float top) {
        final int cols = 2, count = ASSIST_ROWS.length;
        final float x0 = left + 36, tileW = 512, gap = 20, pitch = 64, tileH = 52;
        final float answerY = top + 74 + 5 * pitch;
        for (int i = 0; i < count; i++) {
            final int col = i % cols, row = i / cols;
            final float x = x0 + col * (tileW + gap), y = top + 74 + row * pitch;
            boolean focused = i == index;
            tile(c, x, y, tileW, tileH, focused);
            text.setColor(focused ? Theme.ACCENT : Theme.TEXT_MUTED);
            Icons.draw(c, ASSIST_ICONS[i], text, 22, x + 30, y + tileH / 2f);
            label(c, ASSIST_ROWS[i], x + 56, y + tileH / 2f + 6, 15,
                    focused ? Theme.TEXT : Theme.TEXT_MUTED, Theme.MED);
        }
        // Resposta (event-driven: pre-quebrada em setAssistantAnswer, zero alloc aqui).
        box.set(x0, answerY, x0 + tileW * 2 + gap, answerY + 128);
        fill.setColor(0x14FFFFFF);
        c.drawRoundRect(box, 16, 16, fill);
        if (assistantLines != null) {
            for (int i = 0; i < assistantLines.length; i++) {
                label(c, assistantLines[i], x0 + 20, answerY + 34 + i * 24, 15, Theme.TEXT, Theme.MED);
            }
        } else {
            label(c, "Selecione uma categoria com OK.", x0 + 20, answerY + 34, 14,
                    Theme.TEXT_FAINT, Theme.REG);
        }
    }

    /** ASSIST-GLUE 20261208: guarda a resposta e pre-quebra as linhas (evento, nao desenho). */
    private void setAssistantAnswer(String answer) {
        assistantAnswer = answer == null ? "" : answer;
        if (assistantAnswer.length() == 0) { assistantLines = null; return; }
        ArrayList<String> lines = new ArrayList<String>();
        int from = 0, n = assistantAnswer.length();
        while (from < n && lines.size() < 4) {
            int end = Math.min(n, from + 66);
            if (end < n) {
                int cut = assistantAnswer.lastIndexOf(' ', end);
                if (cut > from + 20) end = cut;
            }
            lines.add(assistantAnswer.substring(from, end).trim());
            from = end;
        }
        if (from < n && lines.size() == 4) {
            lines.set(3, lines.get(3) + "\u2026");
        }
        assistantLines = lines.toArray(new String[lines.size()]);
    }

    private void drawPrefs(Canvas c) {
        String[] values = {host.volumeStep() + " n\u00edvel(is)", host.reduceMotion() ? "desligadas" : "ligadas",
                "abrir", "abrir", host.performanceMode() ? "ligado" : "desligado",
                host.idleMinutes() == 0 ? "desligado" : host.idleMinutes() + " min", host.cityLabel(),
                host.ambientLevel() <= 0 ? "desligada" : host.ambientLevel() + "%"};
        for (int i = 0; i < PREFS_LABELS.length; i++) {
            // 8 linhas: passo 46 — última base 472+56=528 < dica do rodapé (y=540).
            float y = 150 + i * 46;
            boolean focused = i == index;
            tile(c, 136, y, 908, 56, focused);
            text.setColor(Theme.TEXT_MUTED);
            Icons.draw(c, PREFS_ICONS[i], text, 20, 150, y + 36);
            label(c, PREFS_LABELS[i], 196, y + 36, 18, Theme.TEXT, Theme.MED);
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

    /** Grade de cidades (2 colunas; foco por anel; OK seleciona). */
    private void drawCities(Canvas c) {
        final int cols = 2, count = City.CITIES.length;
        final float x0 = 136, tileW = 512, gap = 20, pitch = 29, tileH = 26;
        for (int i = 0; i < count; i++) {
            final int col = i % cols, row = i / cols;
            final float x = x0 + col * (tileW + gap), y = 150 + row * pitch;
            boolean focused = i == index;
            tile(c, x, y, tileW, tileH, focused);
            City city = City.CITIES[i];
            label(c, city.name, x + 14, y + 18, 14, Theme.TEXT, Theme.MED);
            label(c, city.state, x + tileW - 34, y + 18, 12, Theme.TEXT_MUTED, Theme.REG);
        }
        label(c, "\u2191 \u2193 \u2190 \u2192 escolher \u00b7 OK seleciona \u00b7 VOLTAR volta", 600, 600, 12,
                Theme.TEXT_FAINT, Theme.REG);
    }

    private void drawWalls(Canvas c, float left, float top) {
        final int cols = 5, tw = 76, th = 104, gx = 10, gy = 16;
        for (int i = 0; i < WALL_NAMES.length; i++) {
            int col = i % cols, row = i / cols;
            float x = left + 36 + col * (tw + gx);
            float y = top + 90 + row * (th + gy);
            boolean focused = i == index;
            tile(c, x, y, tw, th, focused);
            Bitmap thumb = wallThumbs != null ? wallThumbs[i] : null;
            if (thumb != null && !thumb.isRecycled()) {
                img.set((int) x + 6, (int) y + 8, (int) x + tw - 6, (int) y + th - 34);
                c.drawBitmap(thumb, null, img, fill);
            } else {
                fill.setColor(wallColor(i));
                box.set(x + 6, y + 8, x + tw - 6, y + th - 34);
                c.drawRoundRect(box, 10, 10, fill);
            }
            label(c, WALL_NAMES[i], x + 6, y + th - 16, 10, Theme.TEXT_MUTED, Theme.REG);
        }
    }

    /** Miniaturas reais dos 15 papeis: decode off-main (nunca na UI) e 1x. */
    private void loadWallThumbs() {
        if (wallThumbs != null || wallThumbsLoading) return;
        wallThumbsLoading = true;
        final android.content.Context ctx = host.context();
        Thread worker = new Thread(new Runnable() {
            @Override public void run() {
                Bitmap[] out = new Bitmap[WALL_NAMES.length];
                for (int i = 0; i < out.length; i++) {
                    out[i] = HomeWallpapers.load(ctx, i, 64, 36);
                }
                wallThumbs = out;
                wallThumbsLoading = false;
                Overlays.Host h = host;
                if (h != null) uiHandler.post(new Runnable() {
                    @Override public void run() {
                        Overlays.Host hh = host;
                        if (hh != null) hh.invalidateSurface();
                    }
                });
            }
        });
        worker.setDaemon(true);
        worker.start();
    }

    private static int wallColor(int i) {
        int[] pal = {0xFF1C3D63, 0xFF8A3A30, 0xFF08304F, 0xFF12382A, 0xFF20232C,
                     0xFF3A6A8A, 0xFF8A7A30, 0xFF3A3A5A, 0xFF4A4A4A, 0xFF2A5A4A,
                     0xFF2A4A7A, 0xFF1A1A3A, 0xFF4A6A3A, 0xFF6A4A3A, 0xFF3A3A3A};
        return pal[i % pal.length];
    }

    private void drawAmbient(Canvas c, float left, float top) {
        final int cols = 6, tw = 70, th = 86, gx = 8, gy = 12;
        final int nColors = AuroraFxView.PRESETS.length;
        final int n = nColors + 2;   // 12 cores + tile Ciclo + tile de intensidade
        for (int i = 0; i < n; i++) {
            int col = i % cols, row = i / cols;
            float x = left + 36 + col * (tw + gx);
            float y = top + 90 + row * (th + gy);
            boolean focused = i == index;
            tile(c, x, y, tw, th, focused);
            if (i < nColors) {
                fill.setColor(AuroraFxView.PRESETS[i]);
                box.set(x + 6, y + 8, x + tw - 6, y + th - 20);
                c.drawRoundRect(box, 10, 10, fill);
                if (sameAmbientColor(AuroraFxView.PRESETS[i])) {
                    text.setColor(Theme.TEXT_ON_LIGHT);
                    Icons.draw(c, Icons.CHECK, text, 22, x + tw / 2f, y + (th - 12) / 2f);
                }
            } else if (i == nColors) {
                // Tile "Ciclo": gradiente de matiz indicando animacao ciclica (reusado).
                if (ambientCycleGradient == null) {
                    ambientCycleGradient = new android.graphics.LinearGradient(
                            x + 6, y + 8, x + tw - 6, y + th - 20,
                            new int[]{0xFFFF3B30, 0xFFFFCC00, 0xFF34C759, 0xFF0A84FF, 0xFFBF5AF2, 0xFFFF3B30},
                            null, android.graphics.Shader.TileMode.CLAMP);
                }
                fill.setShader(ambientCycleGradient);
                box.set(x + 6, y + 8, x + tw - 6, y + th - 20);
                c.drawRoundRect(box, 10, 10, fill);
                fill.setShader(null);
                if (host.ambientCycle()) {
                    text.setColor(Theme.TEXT_ON_LIGHT);
                    Icons.draw(c, Icons.CHECK, text, 22, x + tw / 2f, y + (th - 12) / 2f);
                }
                label(c, "Ciclo", x + 8, y + th - 4, 11, Theme.TEXT, Theme.MED);
            } else {
                // Tile de intensidade: mostra o nivel atual (texto cacheado, zero alloc).
                fill.setColor(0x22FFFFFF);
                box.set(x + 6, y + 8, x + tw - 6, y + th - 20);
                c.drawRoundRect(box, 10, 10, fill);
                if (ambientLevelShown != host.ambientLevel()) {
                    ambientLevelShown = host.ambientLevel();
                    ambientLevelText = ambientLevelShown + "%";
                }
                label(c, ambientLevelText, x + 8, y + th / 2f + 4, 14, Theme.TEXT, Theme.MED);
            }
        }
        label(c, "\u2190 \u2192 \u2191 \u2193 escolher \u00b7 OK seleciona \u00b7 VOLTAR volta", 600, 600, 12,
                Theme.TEXT_FAINT, Theme.REG);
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
            final int ri = resultScroll + i;   // N1: índice real na lista (janela deslizante)
            float x = 136 + i * 168, y = 344;
            boolean focused = inResults && ri == resultIndex;
            tile(c, x, y, 160, 150, focused);
            AppEntry a = results.get(ri);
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
            // N1: posição da janela em vez de "+N outros" (todos os resultados ficam alcançáveis).
            label(c, (resultScroll + 1) + "\u2013" + Math.min(resultScroll + show, results.size()) + " de " + results.size(), 136, 520, 12, Theme.TEXT_FAINT, Theme.REG);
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
