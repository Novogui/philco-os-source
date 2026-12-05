package com.philco.ultra777.home.ui;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.philco.ultra777.home.util.DesignTokens;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Locale;

/**
 * [HOME-MENUS-01] Página "Aplicativos" da folha da Home — grade de apps
 * inicializáveis, refeita do zero sobre a folha integrada:
 *
 *  - catálogo carregado FORA da UI thread (o scan do PackageManager na main
 *    thread era jank/ANR em potencial com muitas apps — device de 512 MB);
 *  - catálogo em cache entre aberturas: abre instantâneo e revalida em segundo
 *    plano, trocando a grade só se algo mudou;
 *  - visual Glass & Aurora (DesignTokens): vidro escuro, hairline, anel de
 *    foco branco e escala 1.04 no item focado;
 *  - foco: corrente explícita de nextFocus* (padrão provado nesta TV); o
 *    primeiro item recebe o foco quando a grade aparece. BACK fecha a folha.
 */
public final class AppsSheetPage extends FrameLayout {

    /** Entrada de aplicativo inicializável. */
    public static final class AppEntry {
        public final String label;
        public final Intent intent;
        public final Drawable icon;
        AppEntry(String label, Intent intent, Drawable icon) {
            this.label = label;
            this.intent = intent;
            this.icon = icon;
        }
    }

    /** Abertura delegada (MainActivity.startExternal). */
    public interface Host { void onLaunchApp(AppEntry entry); }

    private static final int COLUMNS = 5;
    private static final int ITEM_H_DP = 112;
    private static final int MAX_GRID_H_DP = 430;
    // Ids sequenciais dos itens: a corrente nextFocus* abaixo usa aritmética de
    // id (vizinho = id ± 1 / ± COLUMNS), então os ids PRECISAM ser contíguos —
    // View.generateViewId() quebraria o clamp das bordas da grade.
    private static final int ITEM_ID_BASE = 0x700000;

    private final TextView statusView;
    private final ScrollView scroll;
    private final GridLayout grid;

    private Host host;
    private ArrayList<AppEntry> cached;
    private boolean loading;

    public AppsSheetPage(Context context) {
        super(context);
        setFocusable(false);
        setClickable(false);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);

        statusView = new TextView(context);
        statusView.setTextColor(DesignTokens.TOKEN_TEXT_DIM);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        statusView.setGravity(Gravity.CENTER);
        addView(statusView, new LayoutParams(LayoutParams.MATCH_PARENT, dp(120)));

        scroll = new ScrollView(context);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        scroll.setClipChildren(false);
        scroll.setVisibility(GONE);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        grid = new GridLayout(context);
        grid.setColumnCount(COLUMNS);
        grid.setOrientation(GridLayout.HORIZONTAL);
        grid.setClipChildren(false);
        scroll.addView(grid, new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    /**
     * Pinta a grade (cache imediato) e revalida o catálogo em segundo plano.
     * Seguro chamar a cada abertura da folha.
     */
    public void refresh(final Host host) {
        this.host = host;
        if (cached != null && !cached.isEmpty()) {
            showEntries(cached);
        } else {
            showStatus("Carregando aplicativos…");
        }
        if (loading) return;
        loading = true;
        final Thread loader = new Thread(new Runnable() {
            @Override public void run() {
                ArrayList<AppEntry> fresh = null;
                try {
                    fresh = loadCatalog();
                } catch (Throwable t) {
                    fresh = new ArrayList<AppEntry>(); // falha de PackageManager: página vazia, não crash
                }
                final ArrayList<AppEntry> result = fresh;
                loading = false;
                post(new Runnable() {
                    @Override public void run() {
                        if (sameCatalog(cached, result)) return;
                        cached = result;
                        if (isShown()) showEntries(cached);
                    }
                });
            }
        }, "apps-catalog");
        loader.setPriority(Thread.MIN_PRIORITY);
        loader.start();
    }

    /** Varredura + filtro + ordenação (portado do drawer antigo; roda em 2º plano). */
    private ArrayList<AppEntry> loadCatalog() {
        Context context = getContext();
        PackageManager pm = context.getPackageManager();
        ArrayList<AppEntry> entries = new ArrayList<AppEntry>();
        for (ApplicationInfo app : pm.getInstalledApplications(0)) {
            if (app == null || context.getPackageName().equals(app.packageName)) continue;
            Intent launch = pm.getLaunchIntentForPackage(app.packageName);
            if (launch == null || launch.resolveActivity(pm) == null) continue;
            CharSequence label = app.loadLabel(pm);
            Drawable icon;
            try {
                icon = app.loadIcon(pm);
            } catch (Throwable ignored) {
                try { icon = context.getApplicationInfo().loadIcon(pm); } catch (Throwable t2) { continue; }
            }
            entries.add(new AppEntry(label == null ? app.packageName : label.toString(), launch, icon));
        }
        Collections.sort(entries, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                return a.label.toLowerCase(new Locale("pt", "BR"))
                        .compareTo(b.label.toLowerCase(new Locale("pt", "BR")));
            }
        });
        HashSet<String> visibleLabels = new HashSet<String>();
        Iterator<AppEntry> iterator = entries.iterator();
        while (iterator.hasNext()) {
            AppEntry entry = iterator.next();
            String packageName = entry.intent.getComponent() == null
                    ? "" : entry.intent.getComponent().getPackageName();
            String normalized = entry.label.trim().toLowerCase(new Locale("pt", "BR"));
            // Mantém o drawer usável: SmartTube é o cliente YouTube escolhido;
            // labels que são o próprio nome de pacote são diagnóstico de vendor.
            if (packageName.startsWith("com.google.android.youtube")
                    || normalized.equals(packageName.toLowerCase(Locale.US))
                    || !visibleLabels.add(normalized)) {
                iterator.remove();
            }
        }
        return entries;
    }

    private static boolean sameCatalog(ArrayList<AppEntry> a, ArrayList<AppEntry> b) {
        if (a == b) return true;
        if (a == null || b == null || a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).label.equals(b.get(i).label)) return false;
        }
        return true;
    }

    private void showStatus(CharSequence message) {
        grid.removeAllViews();
        scroll.setVisibility(GONE);
        statusView.setText(message);
        statusView.setVisibility(VISIBLE);
    }

    private void showEntries(final ArrayList<AppEntry> entries) {
        if (entries.isEmpty()) {
            showStatus("Nenhum aplicativo inicializável foi encontrado.");
            return;
        }
        statusView.setVisibility(GONE);
        scroll.setVisibility(VISIBLE);
        grid.removeAllViews();
        int rows = (entries.size() + COLUMNS - 1) / COLUMNS;
        // Cap em PIXELS disponíveis: a folha ancora acima do dock, então a grade
        // nunca pode pedir mais altura do que a tela menos o chrome do painel —
        // o teto em dp sozinho não protege telas com densidade alta.
        int screenPx = getResources().getDisplayMetrics().heightPixels;
        int chromePx = dp(70 + 18 + 14 + 30 + 26 + 22); // margem inferior + paddings + título + rodapé + respiro
        int capPx = Math.max(dp(160), Math.min(dp(MAX_GRID_H_DP), screenPx - chromePx));
        int gridHeight = Math.min(dp(rows * (ITEM_H_DP + 10) + 4), capPx);
        scroll.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, gridHeight));

        // Largura do item = largura útil do painel (880dp - padding 26dp de cada
        // lado) dividida em COLUMNS, descontando as margens. Com a largura fixa
        // de 184dp a grade estourava o painel (5 x 194 = 970dp > 880dp).
        int panelW = Math.min(dp(880), getResources().getDisplayMetrics().widthPixels - dp(32));
        int itemW = Math.max(dp(96),
                (panelW - dp(52) - COLUMNS * dp(10)) / COLUMNS);
        for (int i = 0; i < entries.size(); i++) {
            grid.addView(buildItem(entries.get(i), i, entries.size()),
                    gridItemParams(i / COLUMNS, i % COLUMNS, itemW));
        }
        // Semeia o foco no primeiro item quando a grade aparece sem foco
        // (entrada da página ou fim do carregamento assíncrono).
        post(new Runnable() {
            @Override public void run() {
                if (!isShown() || findFocus() != null) return;
                View first = grid.getChildAt(0);
                if (first != null) first.requestFocus();
            }
        });
    }

    private View buildItem(final AppEntry entry, final int index, final int total) {
        Context context = getContext();
        final LinearLayout item = new LinearLayout(context);
        item.setId(ITEM_ID_BASE + index);
        item.setGravity(Gravity.CENTER);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(10), dp(8), dp(10), dp(8));
        item.setFocusable(true);
        item.setFocusableInTouchMode(true);
        item.setClickable(true);
        item.setContentDescription(entry.label);
        item.setBackgroundDrawable(itemGlass(false));
        item.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View view, boolean focused) {
                view.setBackgroundDrawable(itemGlass(focused));
                view.animate().cancel();
                view.animate().scaleX(focused ? 1.04f : 1f).scaleY(focused ? 1.04f : 1f)
                        .setDuration(120).start();
            }
        });
        item.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (host != null) host.onLaunchApp(entry);
            }
        });
        ImageView icon = new ImageView(context);
        icon.setImageDrawable(entry.icon);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        item.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView label = new TextView(context);
        label.setText(entry.label);
        label.setTextColor(DesignTokens.TOKEN_TEXT_WHITE);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(5);
        item.addView(label, labelParams);

        int column = index % COLUMNS, row = index / COLUMNS;
        int itemId = item.getId();
        int previous = column == 0 ? itemId : itemId - 1;
        int next = column == COLUMNS - 1 || index + 1 == total ? itemId : itemId + 1;
        int above = row == 0 ? itemId : itemId - COLUMNS;
        int below = index + COLUMNS >= total ? itemId : itemId + COLUMNS;
        item.setNextFocusLeftId(previous);
        item.setNextFocusRightId(next);
        item.setNextFocusUpId(above);
        item.setNextFocusDownId(below);
        return item;
    }

    private GridLayout.LayoutParams gridItemParams(int row, int column, int itemW) {
        GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                GridLayout.spec(row), GridLayout.spec(column));
        params.width = itemW;
        params.height = dp(ITEM_H_DP);
        params.setMargins(dp(5), dp(5), dp(5), dp(5));
        return params;
    }

    /** Vidro do item: preenchimento escuro + hairline; foco = anel branco (tokens). */
    private GradientDrawable itemGlass(boolean focused) {
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                focused
                        ? new int[]{0xF22A3444, 0xF01B2431}
                        : new int[]{0xE6242C36, 0xE61A2028});
        glass.setCornerRadius(dp(18));
        glass.setStroke(dp(focused ? 2 : 1),
                focused ? DesignTokens.TOKEN_FOCUS_RING : DesignTokens.TOKEN_PANEL_STROKE);
        return glass;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
