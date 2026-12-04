package com.philco.ultra777.home;

/** Offline regression checks for the exact production NewsContentFilter source. */
public final class NewsContentFilterHarness {
    private static int checks;

    public static void main(String[] args) {
        // Real offending cache entry observed on the television on 2026-12-01.
        blocked("Itália multa Netflix por piada com pênis da estátua de Davi");
        blocked("PÊNIS, vagina, vulva e clitóris são termos explícitos");
        blocked("Manchete com porra explícita");
        blocked("Grafia p0rr4 disfarçada");
        blocked("Grafia p.o.r.r.a separada");
        blocked("Grafia p*rr* mascarada");
        blocked("Manchete com p.... censurado");
        blocked("Manchete com p....a censurado");
        blocked("Manchete com p . . . . separado");
        blocked("Manchete com c*ralho mascarado");
        blocked("Manchete com c4r4lh0 numérico");
        blocked("Manchete com p3n1s numérico");
        blocked("Manchete com p3 n1 s separado");
        blocked("Manchete com s3x0 numérico");
        blocked("Manchete com F U C K separado");
        blocked("Manchete com s e x o separado");
        blocked("Manchete com buc3t4 numérico");
        blocked("Conteúdo pornográfico e masturbação");
        blocked("Conteúdo sexual explícito");
        blocked("Conteúdo com orgasmo e ejaculação");
        blocked("Conteúdo com pedofilia");
        blocked("Conteúdo com mierda e cojones");

        // False-positive guards: ordinary words, names and current clean cache entries.
        allowed("Sexta-feira terá feira livre e sexto dia de programação");
        allowed("Análise internacional e analistas comentam o cenário");
        allowed("Computação em nuvem: esta empresa computaria mais dados");
        allowed("Imputado é termo jurídico; Pinto e Dick Cheney são sobrenomes");
        allowed("Círculo e circulação não são termos explícitos");
        allowed("Cono significa cone em espanhol");
        allowed("Venezuela apresenta plano de governo 'apoiado' pelos EUA e anuncia indulto a presos políticos");
        allowed("A pesquisadora da USP que testa modelo pioneiro para prever rota de tempestades e ajudar Defesa Civil");
        allowed("Secretário de Trump diz que países têm direito de derrubar 'ameaças espaciais' em seu espaço aéreo");
        allowed("O pequeno e rico país europeu que atrai onda de brasileiros com 'cidadania herdada'");
        allowed("Maioria dos alemães apoia proibir venda de fogos de artifício");
        allowed("Afeganistão: a suposta substituição de nomes de mulheres afegãs");
        allowed("Pela 1ª vez em uma década, mais venezuelanos voltam ao seu país do que saem");
        allowed(null);
        allowed("");
        allowed("Notícia internacional absolutamente neutra");

        System.out.println("RESULT ALL PASS (" + checks + " checks passed)");
    }

    private static void blocked(String text) {
        checks++;
        if (!NewsContentFilter.hasExplicitContent(text)) {
            throw new AssertionError("NOT BLOCKED: " + text);
        }
    }

    private static void allowed(String text) {
        checks++;
        if (NewsContentFilter.hasExplicitContent(text)) {
            throw new AssertionError("FALSE POSITIVE: " + text);
        }
    }
}
