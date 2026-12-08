package com.philco.dynbar.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.philco.dynbar.assistant.AssistantPrompts.Facts;
import com.philco.dynbar.assistant.HolidayCalendar.Holiday;

import org.junit.Test;

/** Testes JVM puros do AssistantPrompts (fase RED → GREEN). */
public class AssistantPromptsTest {

    // ============================================================ Fábrica de Facts

    private Facts fullFacts() {
        Holiday h = new Holiday(2026, 4, 21, "Tiradentes");
        return new Facts(
            "14:32", "quarta", 15, 4, 2026, 105,
            "São Paulo", "sol", "28°C",
            "Bohemian Rhapsody", "Queen",
            h, 6
        );
    }

    private Facts noWeatherFacts() {
        Holiday h = new Holiday(2026, 4, 21, "Tiradentes");
        return new Facts(
            "09:00", "segunda", 20, 4, 2026, 110,
            null, null, null,
            null, null,
            h, 1
        );
    }

    private Facts noMusicFacts() {
        Holiday h = new Holiday(2026, 12, 25, "Natal");
        return new Facts(
            "18:45", "sexta", 25, 12, 2026, 359,
            "Rio de Janeiro", "chuva", "22°C",
            null, null,
            h, 0
        );
    }

    private Facts minimalFacts() {
        Holiday h = new Holiday(2026, 1, 1, "Ano Novo");
        return new Facts(
            "00:00", "domingo", 1, 1, 2026, 1,
            null, null, null,
            null, null,
            h, 0
        );
    }

    private Facts factsWith(int dayOfYear, String weekday, String hourMinute,
                            String city, String weatherDesc, String temp,
                            String playingTitle, String playingArtist,
                            Holiday nextHoliday, int daysUntilHoliday) {
        return new Facts(
            hourMinute, weekday, 15, 4, 2026, dayOfYear,
            city, weatherDesc, temp,
            playingTitle, playingArtist,
            nextHoliday, daysUntilHoliday
        );
    }

    private Holiday holiday(String name, int day, int month, int year) {
        return new Holiday(year, month, day, name);
    }

    // ============================================================ categoryLabel

    @Test public void categoryLabelValidos() {
        for (int i = 0; i < AssistantPrompts.LABELS.length; i++) {
            assertEquals(AssistantPrompts.LABELS[i], AssistantPrompts.categoryLabel(i));
        }
    }

    @Test public void categoryLabelForaDaFaixa() {
        assertEquals(AssistantPrompts.LABELS[0], AssistantPrompts.categoryLabel(-1));
        assertEquals(AssistantPrompts.LABELS[0], AssistantPrompts.categoryLabel(10));
        assertEquals(AssistantPrompts.LABELS[0], AssistantPrompts.categoryLabel(99));
    }

    // ============================================================ answer fallback

    @Test public void answerCategoriaInvalidaCaiNoSummary() {
        Facts f = fullFacts();
        String summary = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), f);
        String invalid = AssistantPrompts.answer(99, f);
        assertEquals(summary, invalid);
    }

    // ============================================================ TIME

    @Test public void timeExato() {
        Facts f = factsWith(100, "quarta", "14:32", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        assertEquals("São 14:32.", AssistantPrompts.answer(AssistantPrompts.Category.TIME.ordinal(), f));

        f = factsWith(100, "quarta", "00:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        assertEquals("São 00:00.", AssistantPrompts.answer(AssistantPrompts.Category.TIME.ordinal(), f));

        f = factsWith(100, "quarta", "23:59", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        assertEquals("São 23:59.", AssistantPrompts.answer(AssistantPrompts.Category.TIME.ordinal(), f));
    }

    // ============================================================ WEATHER_NOW

    @Test public void weatherNowComCache() {
        Facts f = factsWith(100, "quarta", "12:00", "São Paulo", "sol", "28°C", null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_NOW.ordinal(), f);
        assertEquals("Em São Paulo: 28°C, sol.", ans);
    }

    @Test public void weatherNowSemCache() {
        Facts f = factsWith(100, "quarta", "12:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_NOW.ordinal(), f);
        assertEquals("Sem dados de clima agora (sem rede ou ainda buscando).", ans);
    }

    @Test public void weatherNowCidadeNullMasOutrosPresentes() {
        // city null → frase honesta
        Facts f = factsWith(100, "quarta", "12:00", null, "sol", "28°C", null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_NOW.ordinal(), f);
        assertEquals("Sem dados de clima agora (sem rede ou ainda buscando).", ans);
    }

    // ============================================================ SUMMARY (4 de 8 combinações)

    @Test public void summaryCompleto() {
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), fullFacts());
        assertTrue(ans.contains("quarta, 15/4 — 14:32."));
        assertTrue(ans.contains("28°C, sol em São Paulo."));
        assertTrue(ans.contains("Faltam 6 dias para Tiradentes."));
        assertTrue(ans.contains("Tocando: Queen — Bohemian Rhapsody."));
    }

    @Test public void summarySemClimaSemFeriadoProximoSemMusica() {
        Holiday h = new Holiday(2026, 12, 25, "Natal"); // longe
        Facts f = new Facts("10:00", "terça", 15, 6, 2026, 166, null, null, null, null, null, h, 30);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), f);
        assertTrue(ans.startsWith("terça, 15/6 — 10:00."));
        assertFalse(ans.contains("em "));
        assertFalse(ans.contains("Faltam"));
        assertFalse(ans.contains("Tocando"));
    }

    @Test public void summaryComClimaSemFeriadoProximoSemMusica() {
        Holiday h = new Holiday(2026, 12, 25, "Natal");
        Facts f = new Facts("10:00", "terça", 15, 6, 2026, 166, "Curitiba", "nublado", "18°C", null, null, h, 30);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), f);
        assertTrue(ans.contains("18°C, nublado em Curitiba."));
        assertFalse(ans.contains("Faltam"));
        assertFalse(ans.contains("Tocando"));
    }

    @Test public void summarySemClimaComFeriadoProximoSemMusica() {
        Holiday h = new Holiday(2026, 4, 21, "Tiradentes");
        Facts f = new Facts("10:00", "quarta", 15, 4, 2026, 105, null, null, null, null, null, h, 3);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), f);
        assertFalse(ans.contains("em "));
        assertTrue(ans.contains("Faltam 3 dias para Tiradentes."));
        assertFalse(ans.contains("Tocando"));
    }

    @Test public void summaryComFeriadoHoje() {
        Holiday h = new Holiday(2026, 12, 25, "Natal");
        Facts f = new Facts("08:00", "sábado", 25, 12, 2026, 359, "Porto Alegre", "chuva", "20°C", "Noite Feliz", "Coral", h, 0);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.SUMMARY.ordinal(), f);
        assertTrue(ans.contains("Hoje é Natal!"));
        assertTrue(ans.contains("Tocando: Coral — Noite Feliz."));
    }

    // ============================================================ HOLIDAY

    @Test public void holidayHoje() {
        Holiday h = new Holiday(2026, 4, 21, "Tiradentes");
        Facts f = factsWith(111, "quinta", "10:00", null, null, null, null, null, h, 0);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.HOLIDAY.ordinal(), f);
        assertEquals("Hoje é Tiradentes!", ans);
    }

    @Test public void holidayAmanha() {
        Holiday h = new Holiday(2026, 4, 22, "Feriado Inventado"); // synthetic
        Facts f = factsWith(111, "quinta", "10:00", null, null, null, null, null, h, 1);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.HOLIDAY.ordinal(), f);
        assertEquals("Próximo feriado: Feriado Inventado em 22/04/2026 (faltam 1 dias).", ans);
    }

    @Test public void holidayProximoComDataFormatada() {
        Holiday h = new Holiday(2026, 9, 7, "Independência do Brasil");
        Facts f = factsWith(100, "domingo", "10:00", null, null, null, null, null, h, 145);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.HOLIDAY.ordinal(), f);
        assertTrue(ans.contains("Independência do Brasil"));
        assertTrue(ans.contains("07/09/2026"));
        assertTrue(ans.contains("faltam 145 dias"));
    }

    // ============================================================ JOKE

    @Test public void jokeDeterministicoMesmoDayOfYear() {
        Facts f1 = factsWith(100, "segunda", "10:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        Facts f2 = factsWith(100, "terça", "14:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String j1 = AssistantPrompts.answer(AssistantPrompts.Category.JOKE.ordinal(), f1);
        String j2 = AssistantPrompts.answer(AssistantPrompts.Category.JOKE.ordinal(), f2);
        assertEquals(j1, j2);
        assertNotNull(j1);
        assertFalse(j1.isEmpty());
    }

    @Test public void jokeDiasDiferentesPodemSerDiferentes() {
        Facts f1 = factsWith(1, "segunda", "10:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        Facts f2 = factsWith(2, "terça", "10:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String j1 = AssistantPrompts.answer(AssistantPrompts.Category.JOKE.ordinal(), f1);
        String j2 = AssistantPrompts.answer(AssistantPrompts.Category.JOKE.ordinal(), f2);
        // Podem ser iguais ou diferentes (array tem 16 itens), só não vazios
        assertNotNull(j1);
        assertNotNull(j2);
        assertFalse(j1.isEmpty());
        assertFalse(j2.isEmpty());
    }

    @Test public void jokeNuncaVazio() {
        for (int d = 1; d <= 366; d++) {
            Facts f = factsWith(d, "segunda", "10:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
            String j = AssistantPrompts.answer(AssistantPrompts.Category.JOKE.ordinal(), f);
            assertNotNull("dayOfYear=" + d, j);
            assertFalse("dayOfYear=" + d, j.isEmpty());
        }
    }

    // ============================================================ MUSIC_SUGGESTION

    @Test public void musicSuggestionSemMusicaTocandoContemTracoEItemDaLista() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MUSIC_SUGGESTION.ordinal(), f);
        assertTrue(ans.contains("—"));
        // Verifica que é um dos itens da lista SUGESTOES
        boolean found = false;
        for (String s : new String[] {
            "Tim Maia — Não Quero Dinheiro (Só Quero Amar)",
            "Marisa Monte — Ainda Lembro",
            "Chico Buarque — Construção",
            "Caetano Veloso — Sampa",
            "Gilberto Gil — Aquele Abraço",
            "Rita Lee — Ovelha Negra",
            "Legião Urbana — Tempo Perdido",
            "Paralamas do Sucesso — Alagados",
            "Titãs — Epitáfio",
            "Djavan — Oceano",
            "Ivan Lins — Madalena",
            "Milton Nascimento — Canção da América"
        }) {
            if (ans.equals(s)) { found = true; break; }
        }
        assertTrue("Resposta não está na lista de sugestões: " + ans, found);
    }

    @Test public void musicSuggestionComMusicaTocandoFicaNesseClima() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, "Imagine", "John Lennon", holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MUSIC_SUGGESTION.ordinal(), f);
        assertEquals("Fica nesse clima: John Lennon — Imagine.", ans);
    }

    @Test public void musicSuggestionComMusicaTocandoSemArtista() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, "Instrumental", null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MUSIC_SUGGESTION.ordinal(), f);
        assertEquals("Fica nesse clima: Instrumental.", ans);
    }

    // ============================================================ NEWS_MOOD

    @Test public void newsMoodSempreFraseFixa() {
        Facts f = fullFacts();
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.NEWS_MOOD.ordinal(), f);
        assertEquals("Sem feed de notícias nesta Home — sem manchete, sem opinião.", ans);

        f = noWeatherFacts();
        ans = AssistantPrompts.answer(AssistantPrompts.Category.NEWS_MOOD.ordinal(), f);
        assertEquals("Sem feed de notícias nesta Home — sem manchete, sem opinião.", ans);
    }

    // ============================================================ MOMENT

    @Test public void momentManha() {
        Facts f = factsWith(100, "quarta", "09:30", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MOMENT.ordinal(), f);
        assertTrue(ans.contains("café") || ans.contains("alongar") || ans.contains("respir") || ans.contains("hidrat") || ans.contains("sorri"));
        assertFalse(ans.startsWith("Fim de semana:"));
    }

    @Test public void momentTarde() {
        Facts f = factsWith(100, "quarta", "14:30", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MOMENT.ordinal(), f);
        assertTrue(ans.contains("água") || ans.contains("levantar") || ans.contains("estique") || ans.contains("pausa") || ans.contains("renov"));
        assertFalse(ans.startsWith("Fim de semana:"));
    }

    @Test public void momentNoite() {
        Facts f = factsWith(100, "quarta", "20:30", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MOMENT.ordinal(), f);
        assertTrue(ans.contains("desaceler") || ans.contains("desconect") || ans.contains("diminua") || ans.contains("largue") || ans.contains("calma") || ans.contains("sono"));
        assertFalse(ans.startsWith("Fim de semana:"));
    }

    @Test public void momentFimDeSemanaPrefixa() {
        // sábado de manhã
        Facts f = factsWith(100, "sábado", "09:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.MOMENT.ordinal(), f);
        assertTrue("Deve começar com 'Fim de semana: ', era: " + ans, ans.startsWith("Fim de semana:"));

        // domingo à noite
        f = factsWith(100, "domingo", "21:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        ans = AssistantPrompts.answer(AssistantPrompts.Category.MOMENT.ordinal(), f);
        assertTrue("Deve começar com 'Fim de semana: ', era: " + ans, ans.startsWith("Fim de semana:"));
    }

    // ============================================================ WEATHER_MOOD (spot checks)

    @Test public void weatherMoodSolVariants() {
        Holiday h = holiday("X", 1, 1, 2026);
        Facts f1 = factsWith(100, "segunda", "10:00", "SP", "sol", "30°C", null, null, h, 5);
        Facts f2 = factsWith(101, "terça", "10:00", "SP", "sol", "30°C", null, null, h, 5);
        String a1 = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_MOOD.ordinal(), f1);
        String a2 = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_MOOD.ordinal(), f2);
        assertNotNull(a1);
        assertNotNull(a2);
        assertFalse(a1.isEmpty());
        assertFalse(a2.isEmpty());
        // Variam por dayOfYear % 2
        assertTrue(a1.contains("sorrir") || a1.contains("brilho") || a1.contains("leve"));
        assertTrue(a2.contains("sorrir") || a2.contains("brilho") || a2.contains("leve"));
    }

    @Test public void weatherMoodSemDescricao() {
        Facts f = factsWith(100, "segunda", "10:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.WEATHER_MOOD.ordinal(), f);
        assertEquals("Clima em silêncio hoje — nem eu sei o que vestir.", ans);
    }

    // ============================================================ NOW_PLAYING

    @Test public void nowPlayingTocandoComArtista() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, "Bohemian Rhapsody", "Queen", holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.NOW_PLAYING.ordinal(), f);
        assertEquals("Tocando agora: Queen — Bohemian Rhapsody.", ans);
    }

    @Test public void nowPlayingTocandoSemArtista() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, "Instrumental", null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.NOW_PLAYING.ordinal(), f);
        assertEquals("Tocando agora: Instrumental.", ans);
    }

    @Test public void nowPlayingNadaTocando() {
        Facts f = factsWith(100, "quarta", "14:00", null, null, null, null, null, holiday("X", 1, 1, 2026), 5);
        String ans = AssistantPrompts.answer(AssistantPrompts.Category.NOW_PLAYING.ordinal(), f);
        assertEquals("Nada tocando agora. Abra Música e eu te ajudo.", ans);
    }

    // ============================================================ 10 categorias com fato completo

    @Test public void todasCategoriasComFatoCompletoNaoNuloNaoVazio() {
        Facts f = fullFacts();
        for (int i = 0; i < AssistantPrompts.Category.values().length; i++) {
            String ans = AssistantPrompts.answer(i, f);
            assertNotNull("Categoria " + i + " retornou null", ans);
            assertFalse("Categoria " + i + " retornou vazio", ans.isEmpty());
        }
    }
}