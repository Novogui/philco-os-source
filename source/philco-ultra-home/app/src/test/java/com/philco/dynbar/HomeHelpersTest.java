package com.philco.dynbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.philco.dynbar.assistant.HolidayCalendar;

import java.util.Calendar;

/** [HOME-HELPERS-01] Helpers puros extraidos de HomeActivity. */
public class HomeHelpersTest {

    // ---- volumePercentOf ----

    @Test public void volumePercentOf_basic() {
        assertEquals(50, HomeHelpers.volumePercentOf(5, 10));
        assertEquals(100, HomeHelpers.volumePercentOf(10, 10));
        assertEquals(0, HomeHelpers.volumePercentOf(0, 10));
    }

    @Test public void volumePercentOf_maxZero() {
        assertEquals(0, HomeHelpers.volumePercentOf(5, 0));
    }

    @Test public void volumePercentOf_rounding() {
        assertEquals(33, HomeHelpers.volumePercentOf(1, 3));
    }

    // ---- clampBrightness ----

    @Test public void clampBrightness_basic() {
        assertEquals(0.5f, HomeHelpers.clampBrightness(0.5f), 0.001f);
    }

    @Test public void clampBrightness_belowMin() {
        assertEquals(0.05f, HomeHelpers.clampBrightness(0f), 0.001f);
        assertEquals(0.05f, HomeHelpers.clampBrightness(-1f), 0.001f);
    }

    @Test public void clampBrightness_aboveMax() {
        assertEquals(1f, HomeHelpers.clampBrightness(1.5f), 0.001f);
        assertEquals(1f, HomeHelpers.clampBrightness(2f), 0.001f);
    }

    // ---- parseScanMap ----

    @Test public void parseScanMap_basic() {
        java.util.Map<Integer, Integer> map = HomeHelpers.parseScanMap("314=23,240=20");
        assertEquals(2, map.size());
        assertEquals(Integer.valueOf(23), map.get(314));
        assertEquals(Integer.valueOf(20), map.get(240));
    }

    @Test public void parseScanMap_nullAndEmpty() {
        assertEquals(0, HomeHelpers.parseScanMap(null).size());
        assertEquals(0, HomeHelpers.parseScanMap("").size());
        assertEquals(0, HomeHelpers.parseScanMap("   ").size());
    }

    @Test public void parseScanMap_invalidIgnored() {
        java.util.Map<Integer, Integer> map = HomeHelpers.parseScanMap("abc=23,314=xyz,0=5,314=0");
        assertEquals(0, map.size());
    }

    @Test public void parseScanMap_whitespace() {
        java.util.Map<Integer, Integer> map = HomeHelpers.parseScanMap("  314 = 23 , 240 = 20  ");
        assertEquals(2, map.size());
        assertEquals(Integer.valueOf(23), map.get(314));
    }

    // ---- daysUntil ----

    @Test public void daysUntil_nullReturnsZero() {
        assertEquals(0, HomeHelpers.daysUntil(null, null));
    }

    @Test public void daysUntil_sameDay() {
        Calendar now = Calendar.getInstance();
        HolidayCalendar.Holiday h = new HolidayCalendar.Holiday(now.get(Calendar.YEAR),
                now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH), "Test");
        assertEquals(0, HomeHelpers.daysUntil(now, h));
    }

    @Test public void daysUntil_future() {
        Calendar now = Calendar.getInstance();
        Calendar future = (Calendar) now.clone();
        future.add(Calendar.DAY_OF_YEAR, 5);
        HolidayCalendar.Holiday h = new HolidayCalendar.Holiday(future.get(Calendar.YEAR),
                future.get(Calendar.MONTH) + 1, future.get(Calendar.DAY_OF_MONTH), "Test");
        assertEquals(5, HomeHelpers.daysUntil(now, h));
    }
}