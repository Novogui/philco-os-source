package com.philco.ultra777.home.media;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Testes JVM puros da matemática de volume (extraída e compartilhada). */
public class VolumeMathTest {

    @Test public void clampPercent() {
        assertEquals(0, VolumeMath.clampPercent(-5));
        assertEquals(0, VolumeMath.clampPercent(0));
        assertEquals(50, VolumeMath.clampPercent(50));
        assertEquals(100, VolumeMath.clampPercent(100));
        assertEquals(100, VolumeMath.clampPercent(150));
    }

    @Test public void clampStep() {
        assertEquals(1, VolumeMath.clampStep(0));
        assertEquals(1, VolumeMath.clampStep(-3));
        assertEquals(3, VolumeMath.clampStep(3));
        assertEquals(5, VolumeMath.clampStep(9));
    }

    @Test public void indexToPercent() {
        assertEquals(0, VolumeMath.indexToPercent(0, 15));      // 0/15
        assertEquals(33, VolumeMath.indexToPercent(5, 15));     // 500/15=33
        assertEquals(100, VolumeMath.indexToPercent(15, 15));
        assertEquals(50, VolumeMath.indexToPercent(7, 14));
        assertEquals(0, VolumeMath.indexToPercent(3, 0));       // max<=0 -> 0 (seguro)
    }

    @Test public void percentToIndex() {
        assertEquals(0, VolumeMath.percentToIndex(0, 15));
        assertEquals(5, VolumeMath.percentToIndex(33, 15));     // 33*15/100=4.95 -> 5
        assertEquals(15, VolumeMath.percentToIndex(100, 15));
        assertEquals(15, VolumeMath.percentToIndex(150, 15));   // clamp 100 -> max
        assertEquals(0, VolumeMath.percentToIndex(50, 0));      // max<=0 -> 0
    }

    @Test public void extremos() {
        // conversao e lossy (arredondamento); so garantimos os extremos fixos.
        assertEquals(0, VolumeMath.indexToPercent(VolumeMath.percentToIndex(0, 15), 15));
        assertEquals(100, VolumeMath.indexToPercent(VolumeMath.percentToIndex(100, 15), 15));
        assertEquals(0, VolumeMath.percentToIndex(VolumeMath.indexToPercent(0, 15), 15));
        assertEquals(15, VolumeMath.percentToIndex(VolumeMath.indexToPercent(15, 15), 15));
    }
}