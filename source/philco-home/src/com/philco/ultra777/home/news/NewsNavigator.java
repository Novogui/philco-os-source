package com.philco.ultra777.home.news;

/**
 * [fiscal] Navegação PURA de índice das manchetes (Java puro, sem Android),
 * extraída da MainActivity (parte mecânica da frente News, de menor risco).
 * Substitui a aritmética de wrap/clamp que estava DUPLICADA em vários pontos
 * (cycleNewsManually, stepNews, renderNews, updateDynamicBar) — um lugar só para
 * a regra de wrap, com teste (NewsNavigatorTest). Semântica idêntica à anterior.
 *
 * <p>Contrato: os chamadores mantêm suas próprias guardas de {@code count} (ex.:
 * {@code n <= 1}) — estes métodos apenas fazem o wrap/clamp de um índice.
 */
public final class NewsNavigator {

    private NewsNavigator() { }

    /** Próximo índice com wrap: {@code (index + 1) % count}. */
    public static int next(int index, int count) {
        return (index + 1) % count;
    }

    /** Índice anterior com wrap: {@code (index - 1 + count) % count}. */
    public static int prev(int index, int count) {
        return (index - 1 + count) % count;
    }

    /** Wrap da Dynamic Bar: índice negativo vira 0; senão {@code index % count}. */
    public static int wrap(int index, int count) {
        return index < 0 ? 0 : index % count;
    }

    /** Clamp estrito do renderNews: fora de {@code [0,count)} vira 0. */
    public static int clampZero(int index, int count) {
        return (index < 0 || index >= count) ? 0 : index;
    }
}