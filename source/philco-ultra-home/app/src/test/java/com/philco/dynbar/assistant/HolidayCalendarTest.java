package com.philco.dynbar.assistant;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.philco.dynbar.assistant.HolidayCalendar.Holiday;

import org.junit.Test;

/** Testes JVM puros do calendario de feriados brasileiros (fase RED). */
public class HolidayCalendarTest {

    // ---------------------------------------------------------------- Pascoa

    @Test public void easter() {
        assertArrayEquals(new int[] {3, 31}, HolidayCalendar.easter(2024));
        assertArrayEquals(new int[] {4, 20}, HolidayCalendar.easter(2025));
        assertArrayEquals(new int[] {4, 5}, HolidayCalendar.easter(2026));
    }

    @Test public void carnival() {
        assertArrayEquals(new int[] {2, 13}, HolidayCalendar.carnival(2024));
        assertArrayEquals(new int[] {3, 4}, HolidayCalendar.carnival(2025));
        assertArrayEquals(new int[] {2, 17}, HolidayCalendar.carnival(2026));
    }

    @Test public void goodFriday() {
        assertArrayEquals(new int[] {4, 18}, HolidayCalendar.goodFriday(2025));
        assertArrayEquals(new int[] {4, 3}, HolidayCalendar.goodFriday(2026));
    }

    @Test public void corpusChristi() {
        assertArrayEquals(new int[] {5, 30}, HolidayCalendar.corpusChristi(2024));
        assertArrayEquals(new int[] {6, 19}, HolidayCalendar.corpusChristi(2025));
        assertArrayEquals(new int[] {6, 4}, HolidayCalendar.corpusChristi(2026));
    }

    // ----------------------------------------------------------- holidayName

    @Test public void holidayNameFeriadosFixos() {
        assertEquals("Ano Novo", HolidayCalendar.holidayName(2026, 1, 1));
        assertEquals("Tiradentes", HolidayCalendar.holidayName(2026, 4, 21));
        assertEquals("Dia do Trabalho", HolidayCalendar.holidayName(2026, 5, 1));
        assertEquals("Independência do Brasil", HolidayCalendar.holidayName(2026, 9, 7));
        assertEquals("Nossa Senhora Aparecida", HolidayCalendar.holidayName(2026, 10, 12));
        assertEquals("Finados", HolidayCalendar.holidayName(2026, 11, 2));
        assertEquals("Proclamação da República", HolidayCalendar.holidayName(2026, 11, 15));
        assertEquals("Natal", HolidayCalendar.holidayName(2026, 12, 25));
    }

    @Test public void holidayNameFeriadosMoveis() {
        assertEquals("Carnaval", HolidayCalendar.holidayName(2026, 2, 17));
        assertEquals("Sexta-feira Santa", HolidayCalendar.holidayName(2026, 4, 3));
        assertEquals("Corpus Christi", HolidayCalendar.holidayName(2026, 6, 4));
    }

    @Test public void holidayNameDatasComunsRetornaNull() {
        // Domingo de Pascoa NAO e feriado nacional.
        assertNull(HolidayCalendar.holidayName(2026, 4, 5));
        assertNull(HolidayCalendar.holidayName(2026, 7, 4));
    }

    // ------------------------------------------------------------- isHoliday

    @Test public void isHoliday() {
        assertTrue(HolidayCalendar.isHoliday(2026, 1, 1));
        assertFalse(HolidayCalendar.isHoliday(2026, 4, 5));
        assertTrue(HolidayCalendar.isHoliday(2026, 12, 25));
        assertFalse(HolidayCalendar.isHoliday(2026, 7, 4));
    }

    // ----------------------------------------------------------- nextHoliday

    @Test public void nextHolidayNaPropriaData() {
        // Data que ja e feriado devolve o proprio dia (Natal 2026).
        Holiday h = HolidayCalendar.nextHoliday(2026, 12, 25);
        assertNotNull(h);
        assertEquals(2026, h.year);
        assertEquals(12, h.month);
        assertEquals(25, h.day);
        assertEquals("Natal", h.name);

        Holiday t = HolidayCalendar.nextHoliday(2026, 4, 21);
        assertNotNull(t);
        assertEquals(2026, t.year);
        assertEquals(4, t.month);
        assertEquals(21, t.day);
        assertEquals("Tiradentes", t.name);

        Holiday n = HolidayCalendar.nextHoliday(2027, 1, 1);
        assertNotNull(n);
        assertEquals(2027, n.year);
        assertEquals(1, n.month);
        assertEquals(1, n.day);
        assertEquals("Ano Novo", n.name);
    }

    @Test public void nextHolidayViraParaAnoSeguinte() {
        // Depois do Natal de 2026 o proximo feriado e 1/jan/2027.
        Holiday dez26 = HolidayCalendar.nextHoliday(2026, 12, 26);
        assertNotNull(dez26);
        assertEquals(2027, dez26.year);
        assertEquals(1, dez26.month);
        assertEquals(1, dez26.day);
        assertEquals("Ano Novo", dez26.name);

        Holiday dez31 = HolidayCalendar.nextHoliday(2026, 12, 31);
        assertNotNull(dez31);
        assertEquals(2027, dez31.year);
        assertEquals(1, dez31.month);
        assertEquals(1, dez31.day);
        assertEquals("Ano Novo", dez31.name);
    }

    @Test public void nextHolidayNoMeioDoAno() {
        // 2/jan/2026 -> proximo fixo e 21/4 (Tiradentes); nada entre eles em 2026?
        // Na verdade Carnaval (17/2/2026) vem antes: o primeiro estritamente depois.
        Holiday h = HolidayCalendar.nextHoliday(2026, 1, 2);
        assertNotNull(h);
        assertEquals(2026, h.year);
        assertEquals(2, h.month);
        assertEquals(17, h.day);
        assertEquals("Carnaval", h.name);
    }

    // ------------------------------------------------- daysUntilNextHoliday

    @Test public void daysUntilNextHoliday() {
        assertEquals(6, HolidayCalendar.daysUntilNextHoliday(2026, 12, 26));
        assertEquals(1, HolidayCalendar.daysUntilNextHoliday(2026, 12, 31));
        assertEquals(0, HolidayCalendar.daysUntilNextHoliday(2026, 12, 25));
        assertEquals(0, HolidayCalendar.daysUntilNextHoliday(2027, 1, 1));
        assertEquals(0, HolidayCalendar.daysUntilNextHoliday(2026, 4, 21));
        assertEquals(2, HolidayCalendar.daysUntilNextHoliday(2026, 12, 30));
    }

    // ------------------------------------------------------------- dateLabel

    @Test public void holidayDateLabel() {
        Holiday h = new Holiday(2027, 1, 1, "Ano Novo");
        assertEquals("01/01/2027", h.dateLabel());
        assertEquals(2027, h.year);
        assertEquals(1, h.month);
        assertEquals(1, h.day);
        assertEquals("Ano Novo", h.name);
    }
}
