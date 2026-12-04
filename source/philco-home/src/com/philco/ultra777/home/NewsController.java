package com.philco.ultra777.home;

import android.content.Context;

import com.philco.ultra777.home.news.NewsNavigator;

/**
 * [fiscal] Estado + navegação das manchetes, extraído da MainActivity (frente News).
 * Fica no pacote {@code home} porque {@code NewsRepository.Snapshot} é package-private.
 * A aritmética de wrap/clamp vive no {@link NewsNavigator} (puro, testado).
 *
 * <p><b>DEVICE-PENDENTE:</b> validar o ciclo de notícias na TV (◀▶ manual, auto-ciclo
 * de 10 s, refresh). Comportamento preservado por delegação; reverível num commit.
 */
final class NewsController {
    private NewsRepository.Snapshot snapshot;
    private int index;

    void loadCached(Context context) { snapshot = NewsRepository.loadCached(context); index = 0; }
    void set(NewsRepository.Snapshot snap) { snapshot = snap; index = 0; }

    NewsRepository.Snapshot snapshot() { return snapshot; }
    boolean hasTitles() { return snapshot != null && snapshot.hasTitles(); }
    int count() { return hasTitles() ? snapshot.titles.size() : 0; }
    int index() { return index; }

    /** Índice para exibição (wrap) usado pela Dynamic Bar. */
    int displayIndex() { int total = count(); return total == 0 ? 0 : NewsNavigator.wrap(index, total); }
    String titleAt(int i) { return hasTitles() ? snapshot.titles.get(i) : null; }

    /** Clamp estrito (renderNews): fora de [0,count) vira 0. */
    void clamp() { int n = count(); index = n > 0 ? NewsNavigator.clampZero(index, n) : 0; }
    void advance() { int n = count(); if (n > 0) index = NewsNavigator.next(index, n); }
    void retreat() { int n = count(); if (n > 0) index = NewsNavigator.prev(index, n); }
}