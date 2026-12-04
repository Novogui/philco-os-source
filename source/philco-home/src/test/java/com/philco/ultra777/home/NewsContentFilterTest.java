package com.philco.ultra777.home;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Testes JVM puros do filtro family-safe de manchetes.
 *
 * <p>Primeiro teste automatizado do projeto (antes nao havia src/test).
 * Cobre o codigo de producao real (NewsContentFilter e package-private, por isso
 * o teste vive no mesmo pacote) e o bug aberto conhecido: mancheta "penis" deve
 * ser barrada (consta em EXACT_WORDS) sem gerar falsos positivos em palavras
 * legítimas que contêm os radicais como substring ("analise", "sexta").
 */
public class NewsContentFilterTest {

    @Test public void manchetaBenignaPassa() {
        assertFalse(NewsContentFilter.hasExplicitContent(
                "Festival de cinema abre inscricoes para curtas independentes"));
    }

    @Test public void palavraExplicitaEhBarrada() {
        assertTrue(NewsContentFilter.hasExplicitContent("Manchete com penis"));
    }

    @Test public void radicalComSeparadorEhBarrado() {
        assertTrue(NewsContentFilter.hasExplicitContent("p.o.r.n.o gratis"));
    }

    @Test public void formaMascaradaPaeEhBarrada() {
        assertTrue(NewsContentFilter.hasExplicitContent("censurado p.... na capa"));
    }

    @Test public void leetEhNormalizado() {
        assertTrue(NewsContentFilter.hasExplicitContent("conteudo p0rn0"));
    }

    @Test public void acentoNaoDisfarca() {
        assertTrue(NewsContentFilter.hasExplicitContent("puta merda"));
    }

    @Test public void analiseNaoEhFalsoPositivo() {
        // "anal" esta em EXACT_WORDS mas exige token inteiro; "analise" nao casa.
        assertFalse(NewsContentFilter.hasExplicitContent("A analise do mercado subiu"));
    }

    @Test public void sextaNaoEhFalsoPositivo() {
        // "sex"/"sexo" nao podem casar como substring de "sexta" (dia da semana).
        assertFalse(NewsContentFilter.hasExplicitContent("Partida na sexta-feira"));
    }

    @Test public void vazioENuloSaoSeguros() {
        assertFalse(NewsContentFilter.hasExplicitContent(null));
        assertFalse(NewsContentFilter.hasExplicitContent(""));
    }
}