package com.philco.dynbar.assistant;

/**
 * Calendario de feriados nacionais brasileiros (fixos + moveis).
 *
 * <p>Restricoes: Java 7 apenas (sem lambda/stream/var), sem {@code java.time}
 * (API 26), sem {@code android.*} e sem I/O. Aritmetica de data deterministica.</p>
 */
public final class HolidayCalendar {

    /** Um feriado (fixo ou movel) com data ja resolvida. */
    public static final class Holiday {
        public final int year;
        public final int month;   // 1..12
        public final int day;
        public final String name;

        public Holiday(int year, int month, int day, String name) {
            this.year = year;
            this.month = month;
            this.day = day;
            this.name = name;
        }

        /** "01/01/2027" */
        public String dateLabel() {
            StringBuilder sb = new StringBuilder(10);
            pad2(sb, day);
            sb.append('/');
            pad2(sb, month);
            sb.append('/');
            if (year < 1000) {
                sb.append('0');
            }
            sb.append(year);
            return sb.toString();
        }

        private static void pad2(StringBuilder sb, int value) {
            if (value < 10) {
                sb.append('0');
            }
            sb.append(value);
        }
    }

    // Feriados nacionais fixos (mes, dia, nome).
    private static final int[] FIXED_MONTH = { 1, 4, 5, 9, 10, 11, 11, 12 };
    private static final int[] FIXED_DAY = { 1, 21, 1, 7, 12, 2, 15, 25 };
    private static final String[] FIXED_NAME = {
            "Ano Novo",
            "Tiradentes",
            "Dia do Trabalho",
            "Independência do Brasil",
            "Nossa Senhora Aparecida",
            "Finados",
            "Proclamação da República",
            "Natal"
    };

    // Feriados moveis: deslocamento em dias a partir da Pascoa.
    private static final int CARNIVAL_OFFSET = -47;        // terca de Carnaval
    private static final int GOOD_FRIDAY_OFFSET = -2;      // Sexta-feira Santa
    private static final int CORPUS_CHRISTI_OFFSET = 60;
    private static final int[] MOVING_OFFSET = { CARNIVAL_OFFSET, GOOD_FRIDAY_OFFSET, CORPUS_CHRISTI_OFFSET };
    private static final String[] MOVING_NAME = { "Carnaval", "Sexta-feira Santa", "Corpus Christi" };

    /** 8 fixos + os 3 moveis. */
    private static final int HOLIDAYS_PER_YEAR = FIXED_NAME.length + MOVING_NAME.length;

    private HolidayCalendar() { }

    /** {mes, dia} da Pascoa pelo algoritmo de Gauss/Meeus. */
    public static int[] easter(int year) {
        int a = year % 19;
        int b = year / 100;
        int c = year % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31;
        int day = ((h + l - 7 * m + 114) % 31) + 1;
        return new int[] { month, day };
    }

    /** {mes, dia} da terca de Carnaval = Pascoa - 47 dias. */
    public static int[] carnival(int year) {
        return shiftEaster(year, CARNIVAL_OFFSET);
    }

    /** {mes, dia} da Sexta-feira Santa = Pascoa - 2 dias. */
    public static int[] goodFriday(int year) {
        return shiftEaster(year, GOOD_FRIDAY_OFFSET);
    }

    /** {mes, dia} de Corpus Christi = Pascoa + 60 dias. */
    public static int[] corpusChristi(int year) {
        return shiftEaster(year, CORPUS_CHRISTI_OFFSET);
    }

    public static boolean isHoliday(int year, int month, int day) {
        return holidayName(year, month, day) != null;
    }

    /** Nome do feriado OU null se a data nao for feriado. */
    public static String holidayName(int year, int month, int day) {
        if (month < 1 || month > 12 || day < 1 || day > 31) {
            return null;
        }
        for (int i = 0; i < FIXED_MONTH.length; i++) {
            if (FIXED_MONTH[i] == month && FIXED_DAY[i] == day) {
                return FIXED_NAME[i];
            }
        }
        long target = toEpochDay(year, month, day);
        long easter = easterEpochDay(year);
        for (int i = 0; i < MOVING_OFFSET.length; i++) {
            if (target == easter + MOVING_OFFSET[i]) {
                return MOVING_NAME[i];
            }
        }
        return null;
    }

    /** O proprio dia se for feriado; senao o proximo. Sempre devolve algo (no pior caso, 1/jan do ano seguinte). */
    public static Holiday nextHoliday(int year, int month, int day) {
        long target = toEpochDay(year, month, day);
        long[] days = new long[HOLIDAYS_PER_YEAR];
        String[] names = new String[HOLIDAYS_PER_YEAR];

        long best = Long.MAX_VALUE;
        String bestName = null;
        for (int y = year; y <= year + 1; y++) {
            int n = fillYear(y, days, names);
            for (int i = 0; i < n; i++) {
                if (days[i] >= target && days[i] < best) {
                    best = days[i];
                    bestName = names[i];
                }
            }
        }

        int[] civil = fromEpochDay(best);
        return new Holiday(civil[0], civil[1], civil[2], bestName);
    }

    /** Dias ate o proximo feriado; 0 se a propria data ja for feriado. */
    public static int daysUntilNextHoliday(int year, int month, int day) {
        Holiday next = nextHoliday(year, month, day);
        long from = toEpochDay(year, month, day);
        long to = toEpochDay(next.year, next.month, next.day);
        return (int) (to - from);
    }

    // ------------------------------------------------------------- internos

    private static int[] shiftEaster(int year, int offsetDays) {
        int[] civil = fromEpochDay(easterEpochDay(year) + offsetDays);
        return new int[] { civil[1], civil[2] };
    }

    /** Pascoa do ano em dias desde 1970-01-01. */
    private static long easterEpochDay(int year) {
        int[] easter = easter(year);
        return toEpochDay(year, easter[0], easter[1]);
    }

    /** Preenche dias/nomes dos feriados do ano; devolve quantos. */
    private static int fillYear(int year, long[] days, String[] names) {
        int n = 0;
        for (int i = 0; i < FIXED_MONTH.length; i++) {
            days[n] = toEpochDay(year, FIXED_MONTH[i], FIXED_DAY[i]);
            names[n] = FIXED_NAME[i];
            n++;
        }
        long easter = easterEpochDay(year);
        for (int i = 0; i < MOVING_OFFSET.length; i++) {
            days[n] = easter + MOVING_OFFSET[i];
            names[n] = MOVING_NAME[i];
            n++;
        }
        return n;
    }

    /** Dias desde 1970-01-01 (Howard Hinnant, proleptico gregoriano). */
    private static long toEpochDay(int year, int month, int day) {
        int y = year;
        int m = month;
        if (m <= 2) {
            y -= 1;
            m += 12;
        }
        long era = (y >= 0 ? y : y - 399) / 400;
        long yoe = y - era * 400;
        long doy = (153L * (m - 3) + 2) / 5 + day - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** {ano, mes, dia} a partir de dias desde 1970-01-01. */
    private static int[] fromEpochDay(long epochDay) {
        long z = epochDay + 719468;
        long era = (z >= 0 ? z : z - 146096) / 146097;
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp + (mp < 10 ? 3 : -9);
        if (m <= 2) {
            y += 1;
        }
        return new int[] { (int) y, (int) m, (int) d };
    }
}
