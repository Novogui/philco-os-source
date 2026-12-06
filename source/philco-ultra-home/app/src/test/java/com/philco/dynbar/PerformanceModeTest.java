package com.philco.dynbar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/**
 * Testes JVM puros de {@code PerformanceMode.delay(long baseMs, boolean enabled)}.
 *
 * <p>Espelha o antigo {@code MainActivity.performanceDelayMs(long)}:
 * <ul>
 *   <li>{@code enabled == false} -&gt; retorna {@code baseMs} inalterado;</li>
 *   <li>{@code enabled == true}  -&gt; retorna {@code Math.max(baseMs * 4L, 60000L)}.</li>
 * </ul>
 */
public final class PerformanceModeTest {

    /** Piso de 60 s aplicado quando o modo desempenho esta ligado. */
    private static final long MIN_ENABLED_MS = 60000L;

    @Test
    public void enabledMultipliesBaseByFourAboveFloor() {
        // 30000 * 4 = 120000 (> 60000): apenas *4, sem clamp.
        assertEquals(120000L, PerformanceMode.delay(30000L, true));
    }

    @Test
    public void enabledClampsBaseToSixtySecondFloor() {
        // baseMs * 4 < 60000 em todos os casos: clampa para 60000.
        assertEquals(MIN_ENABLED_MS, PerformanceMode.delay(1000L, true));   // 4000  -> 60000
        assertEquals(MIN_ENABLED_MS, PerformanceMode.delay(4000L, true));   // 16000 -> 60000
        assertEquals(MIN_ENABLED_MS, PerformanceMode.delay(9000L, true));   // 36000 -> 60000
        assertEquals(MIN_ENABLED_MS, PerformanceMode.delay(10000L, true));  // 40000 -> 60000
    }

    @Test
    public void enabledAtExactFloorBoundaryReturnsSixtySeconds() {
        // 15000 * 4 = 60000 exato: 60000.
        assertEquals(MIN_ENABLED_MS, PerformanceMode.delay(15000L, true));
    }

    @Test
    public void disabledReturnsBaseUnchanged() {
        assertEquals(1000L, PerformanceMode.delay(1000L, false));
        assertEquals(30000L, PerformanceMode.delay(30000L, false));
        assertEquals(120000L, PerformanceMode.delay(120000L, false));
    }

    @Test
    public void playbackDelayEnabledReturnsFourSeconds() {
        // Espelho do legado: modo desempenho ligado -> 4000 ms.
        assertEquals(4000L, PerformanceMode.playbackDelay(true));
    }

    @Test
    public void playbackDelayDisabledReturnsOneSecond() {
        // Espelho do legado: modo desempenho desligado -> 1000 ms.
        assertEquals(1000L, PerformanceMode.playbackDelay(false));
    }
}