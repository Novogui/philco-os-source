package com.philco.dynbar.media;

/**
 * Helpers puros (sem dependencia de Context/View) extraidos de
 * {@link EqualizerPanel} para serem testaveis na JVM. Cada metodo replica
 * exatamente a decisao anterior, preservando o comportamento.
 *
 * Guards: null/empty/bounds sao tratados defensivamente (nunca lancam NPE
 * ou ArrayIndexOutOfBounds).
 */
public final class EqualizerHelpers {

    private EqualizerHelpers() { }

    /** Passo de ajuste conforme repeat count (aceleracao de repeticao). */
    public static int stepsForRepeat(int repeatCount) {
        return repeatCount >= 8 ? 3 : repeatCount >= 4 ? 2 : 1;
    }

    /** Clamp de tom (0..100). */
    public static int clampTone(int value) {
        return Math.max(0, Math.min(100, value));
    }

    /** Direcao do ajuste: +1 para RIGHT, -1 para LEFT, 0 caso contrario. */
    public static int directionFor(int keyCode) {
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) return 1;
        if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) return -1;
        return 0;
    }

    /**
     * Indice do preset atual em ids, ou -1 se nao encontrado.
     */
    public static int indexOfPreset(String current, String[] ids) {
        if (current == null || ids == null) return -1;
        for (int i = 0; i < ids.length; i++) {
            if (current.equals(ids[i])) return i;
        }
        return -1;
    }

    /**
     * Id do proximo preset (ciclico). Retorna null se ids for vazio/null.
     */
    public static String nextPresetId(String current, String[] ids) {
        if (ids == null || ids.length == 0) return null;
        int index = indexOfPreset(current, ids);
        int next = (index + 1 + ids.length) % ids.length;
        return ids[next];
    }

    /**
     * Calcula o valor alvo de uma banda/ton apos ajuste.
     * Retorna o valor clampeado (0..100).
     */
    public static int adjustValue(int current, int direction, int repeatCount) {
        int step = stepsForRepeat(repeatCount);
        int target = current + direction * step;
        return clampTone(target);
    }

    /**
     * True se a string comeca com "user:" (preset salvo pelo usuario).
     */
    public static boolean isUserPreset(String presetId) {
        return presetId != null && presetId.startsWith("user:");
    }
}