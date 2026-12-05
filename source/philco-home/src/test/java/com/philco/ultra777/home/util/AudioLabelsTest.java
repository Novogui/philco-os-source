package com.philco.ultra777.home.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Testes JVM puros do rotulo da saida de audio (AudioLabels). */
public class AudioLabelsTest {

    @Test public void bluetoothTemPrioridade() {
        assertEquals("Bluetooth", AudioLabels.label(true, false));
        assertEquals("Bluetooth", AudioLabels.label(true, true));
    }

    @Test public void foneSemBluetooth() {
        assertEquals("Fone de ouvido", AudioLabels.label(false, true));
    }

    @Test public void semNadaAltoFalanteDaTv() {
        assertEquals("Alto-falante da TV", AudioLabels.label(false, false));
    }
}