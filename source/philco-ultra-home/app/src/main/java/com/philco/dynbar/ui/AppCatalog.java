package com.philco.dynbar.ui;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Catalogo de apps inicializaveis + fixados da Home.
 *
 * Deduplica por pacote (preferindo a atividade Leanback) e por rotulo (forks de
 * SmartTube). O scan roda uma vez no onCreate — o mesmo custo do app anterior,
 * mas agora fora da Activity.
 */
public final class AppCatalog {

    public static final int MAX_PINS = 6;
    private static final String PREF_PINS = "pins";
    private static final String PREF_PINS_ORDER = "pins_order";

    private final Locale locale = new Locale("pt", "BR");
    public final ArrayList<AppEntry> apps = new ArrayList<AppEntry>();
    public final ArrayList<AppEntry> pinned = new ArrayList<AppEntry>();

    /** Nome de exibicao por pacote, quando o label do proprio app nao e o desejado. */
    private static String displayLabel(String pkg, String label) {
        if ("org.smarttube.stable".equals(pkg)) return "SmarTube (YouTube)";
        return label;
    }

    public void load(Context context, SharedPreferences prefs) {
        apps.clear();
        pinned.clear();
        PackageManager pm = context.getPackageManager();
        LinkedHashMap<String, AppEntry> byPkg = new LinkedHashMap<String, AppEntry>();
        // LEANBACK_LAUNCHER existe como constante apenas a partir da API 21; literal evita lint NewApi em minSdk 19.
        String[] cats = {"android.intent.category.LEANBACK_LAUNCHER", Intent.CATEGORY_LAUNCHER};
        for (String cat : cats) {
            Intent query = new Intent(Intent.ACTION_MAIN);
            query.addCategory(cat);
            // Sem MATCH_DEFAULT_ONLY: Kodi, VLC e Total Commander declaram
            // CATEGORY_LAUNCHER sem CATEGORY_DEFAULT e sumiam do catalogo.
            List<ResolveInfo> found = pm.queryIntentActivities(query, 0);
            for (ResolveInfo ri : found) {
                if (ri.activityInfo == null) continue;
                String pkg = ri.activityInfo.packageName;
                String cls = ri.activityInfo.name;
                if (context.getPackageName().equals(pkg)) continue;
                CharSequence raw = ri.loadLabel(pm);
                String label = displayLabel(pkg, (raw == null || raw.length() == 0) ? pkg : raw.toString());
                android.graphics.drawable.Drawable icon = null;
                try { icon = ri.loadIcon(pm); } catch (Throwable ignored) { }
                AppEntry entry = new AppEntry(pkg, cls, label, icon);
                AppEntry prev = byPkg.get(pkg);
                boolean leanback = cls.toLowerCase(locale).contains("leanback");
                boolean prevLeanback = prev != null && prev.cls.toLowerCase(locale).contains("leanback");
                if (prev == null || (leanback && !prevLeanback)) byPkg.put(pkg, entry);
            }
        }
        LinkedHashMap<String, AppEntry> byLabel = new LinkedHashMap<String, AppEntry>();
        for (AppEntry entry : byPkg.values()) {
            String key = entry.label.toLowerCase(locale).trim();
            AppEntry prev = byLabel.get(key);
            if (prev == null || entry.cls.toLowerCase(locale).contains("leanback")) byLabel.put(key, entry);
        }
        apps.addAll(byLabel.values());
        final Collator collator = Collator.getInstance(locale);
        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                return collator.compare(a.label, b.label);
            }
        });

        Set<String> saved = prefs.getStringSet(PREF_PINS, new HashSet<String>());
        // StringSet nao preserva ordem; a chave pins_order mantem a ordem escolhida
        // pelo usuario estavel entre reinicios.
        String order = prefs.getString(PREF_PINS_ORDER, "");
        Set<String> added = new HashSet<String>();
        if (order.length() > 0) {
            for (String key : order.split("\\|")) {
                if (saved.contains(key)) addPinned(key, added);
            }
        }
        for (String key : saved) {
            if (pinned.size() >= MAX_PINS) break;
            addPinned(key, added);
        }
        if (pinned.isEmpty()) {
            for (AppEntry a : apps) {
                if (pinned.size() >= MAX_PINS) break;
                pinned.add(a);
            }
        }
    }

    private boolean addPinned(String key, Set<String> added) {
        if (key == null || key.length() == 0 || added.contains(key) || pinned.size() >= MAX_PINS) return false;
        for (AppEntry a : apps) {
            if (key.equals(a.key)) {
                pinned.add(a);
                added.add(key);
                return true;
            }
        }
        return false;
    }

    public boolean isPinned(AppEntry entry) {
        for (AppEntry p : pinned) if (p.key.equals(entry.key)) return true;
        return false;
    }

    /** @return false quando a Home ja tem o maximo de fixados. */
    public boolean togglePin(AppEntry entry) {
        for (int i = 0; i < pinned.size(); i++) {
            if (pinned.get(i).key.equals(entry.key)) {
                pinned.remove(i);
                return true;
            }
        }
        if (pinned.size() >= MAX_PINS) return false;
        pinned.add(entry);
        return true;
    }

    public void savePins(SharedPreferences prefs) {
        Set<String> keys = new HashSet<String>();
        StringBuilder order = new StringBuilder();
        for (AppEntry a : pinned) {
            keys.add(a.key);
            if (order.length() > 0) order.append('|');
            order.append(a.key);
        }
        prefs.edit().putStringSet(PREF_PINS, keys)
                .putString(PREF_PINS_ORDER, order.toString()).apply();
    }
}
