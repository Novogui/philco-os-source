package com.philco.dynbar;

/**
 * Helpers puros (sem dependencia de Context) extraidos de
 * {@link TvInputController} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class TvInputHelpers {

    private TvInputHelpers() { }

    /** IDs de fonte Realtek (mesmos do firmware). */
    public static final int[] IDS = {27, 18, 17, 5, -1};

    /** Nomes das entradas (mesmos do firmware). */
    public static final String[] NAMES = {"TV", "HDMI 1", "HDMI 2", "AV", "USB"};

    /** True se o id de fonte e conhecido pelo firmware. */
    public static boolean known(int id) {
        for (int value : IDS) if (value == id) return true;
        return false;
    }

    /** True se o indice e valido (0..length-1). */
    public static boolean isValidIndex(int index) {
        return index >= 0 && index < IDS.length;
    }

    /** Id de fonte para o indice, ou -1 se invalido. */
    public static int sourceIdForIndex(int index) {
        if (!isValidIndex(index)) return -1;
        return IDS[index];
    }

    /** Indice para o id de fonte, ou -1 se nao encontrado. */
    public static int indexForSourceId(int id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i] == id) return i;
        return -1;
    }

    /** True se o indice corresponde a USB (sourceId < 0). */
    public static boolean isUsbIndex(int index) {
        return isValidIndex(index) && IDS[index] < 0;
    }

    /** Nome da entrada para o indice, ou null se invalido. */
    public static String nameForIndex(int index) {
        if (!isValidIndex(index)) return null;
        return NAMES[index];
    }

    /** Numero de entradas. */
    public static int inputCount() {
        return IDS.length;
    }
}