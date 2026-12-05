package com.philco.ultra777.home.util;

/**
 * [fiscal] Rotulo da saida de audio em pt-BR (Java puro, sem Android, testavel).
 * Espelha a decisao que era privada na MainActivity: Bluetooth tem prioridade
 * sobre fone de ouvido; sem nenhum dos dois, alto-falante da TV.
 */
public final class AudioLabels {

    private AudioLabels() { }

    public static String label(boolean bluetoothA2dpOn, boolean wiredHeadsetOn) {
        if (bluetoothA2dpOn) return "Bluetooth";
        if (wiredHeadsetOn) return "Fone de ouvido";
        return "Alto-falante da TV";
    }
}