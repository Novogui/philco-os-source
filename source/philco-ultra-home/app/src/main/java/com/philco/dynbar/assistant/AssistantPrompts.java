package com.philco.dynbar.assistant;

/**
 * Respostas LOCAIS das 10 categorias do Assistente da Dynamic Bar.
 *
 * Regras (D-AI-04: sem rede, sem chave, sem cliente HTTP):
 * - resposta curta (<= 2 linhas), pt-BR;
 * - nunca inventa fato: fato ausente (cache de clima/faixa) vira resposta
 *   honesta de ausência;
 * - humor e sugestões são rotação determinística por dia do ano
 *   (nada aleatório: testável e estável entre execuções no mesmo dia);
 * - classe pura (sem android.*), compatível com API 19 / Java 7.
 */
public final class AssistantPrompts {

    public enum Category {
        SUMMARY, TIME, WEATHER_NOW, WEATHER_MOOD, JOKE, NEWS_MOOD,
        HOLIDAY, NOW_PLAYING, MUSIC_SUGGESTION, MOMENT
    }

    /** Fatos locais; campos nulos = fato ausente (ex.: sem cache de clima). */
    public static final class Facts {
        public final String hourMinute;   // "HH:MM" 24h
        public final String weekday;      // "segunda", pt-BR minúsculo, sem acento
        public final int day, month, year;
        public final int dayOfYear;
        public final String city, weatherDesc, temp;     // nullable (cache ausente)
        public final String playingTitle, playingArtist; // nullable (nada tocando)
        public final HolidayCalendar.Holiday nextHoliday; // nunca null
        public final int daysUntilHoliday;                // 0 = hoje é feriado

        public Facts(String hourMinute, String weekday, int day, int month, int year, int dayOfYear,
                     String city, String weatherDesc, String temp,
                     String playingTitle, String playingArtist,
                     HolidayCalendar.Holiday nextHoliday, int daysUntilHoliday) {
            this.hourMinute = hourMinute;
            this.weekday = weekday;
            this.day = day;
            this.month = month;
            this.year = year;
            this.dayOfYear = dayOfYear;
            this.city = city;
            this.weatherDesc = weatherDesc;
            this.temp = temp;
            this.playingTitle = playingTitle;
            this.playingArtist = playingArtist;
            this.nextHoliday = nextHoliday;
            this.daysUntilHoliday = daysUntilHoliday;
        }
    }

    public static final String[] LABELS = {
            "Resumo do dia",
            "Que horas são",
            "Clima agora",
            "Humor do clima",
            "Piada do dia",
            "Humor da notícia",
            "Próximo feriado",
            "O que está tocando",
            "Sugestão de música",
            "Sugestão do momento"
    };

    public static String categoryLabel(int i) {
        if (i < 0 || i >= LABELS.length) {
            return LABELS[0];
        }
        return LABELS[i];
    }

    private AssistantPrompts() { }

    public static String answer(int category, Facts f) {
        if (f == null) {
            return "Sem fatos para responder agora.";
        }
        Category cat = (category >= 0 && category < Category.values().length)
                ? Category.values()[category]
                : Category.SUMMARY;
        switch (cat) {
            case TIME:             return "São " + f.hourMinute + ".";
            case WEATHER_NOW:      return weatherNow(f);
            case WEATHER_MOOD:     return weatherMood(f);
            case JOKE:             return PIADAS[mod(f.dayOfYear, PIADAS.length)];
            case NEWS_MOOD:        return "Sem feed de notícias nesta Home — sem manchete, sem opinião.";
            case HOLIDAY:          return holiday(f);
            case NOW_PLAYING:      return nowPlaying(f);
            case MUSIC_SUGGESTION: return musicSuggestion(f);
            case MOMENT:           return moment(f);
            case SUMMARY:
            default:               return summary(f);
        }
    }

    // ------------------------------------------------------------------ partes

    private static String summary(Facts f) {
        StringBuilder sb = new StringBuilder();
        sb.append(f.weekday).append(", ").append(f.day).append('/').append(f.month)
          .append(" — ").append(f.hourMinute).append('.');
        if (hasWeather(f)) {
            sb.append(' ').append(f.temp).append(", ").append(f.weatherDesc);
            if (f.city != null && f.city.length() > 0) {
                sb.append(" em ").append(f.city);
            }
            sb.append('.');
        }
        if (f.daysUntilHoliday == 0) {
            sb.append(" Hoje é ").append(f.nextHoliday.name).append('!');
        } else if (f.daysUntilHoliday <= 7) {
            sb.append(" Faltam ").append(f.daysUntilHoliday).append(" dias para ")
              .append(f.nextHoliday.name).append('.');
        }
        if (f.playingTitle != null && f.playingTitle.length() > 0) {
            sb.append(" Tocando: ");
            if (f.playingArtist != null && f.playingArtist.length() > 0) {
                sb.append(f.playingArtist).append(" — ");
            }
            sb.append(f.playingTitle).append('.');
        }
        return sb.toString();
    }

    private static boolean hasWeather(Facts f) {
        return f.city != null && f.city.length() > 0
                && f.weatherDesc != null && f.weatherDesc.length() > 0
                && f.temp != null && f.temp.length() > 0;
    }

    private static String weatherNow(Facts f) {
        if (!hasWeather(f)) {
            return "Sem dados de clima agora (sem rede ou ainda buscando).";
        }
        StringBuilder sb = new StringBuilder("Em ");
        sb.append(f.city != null && f.city.length() > 0 ? f.city : "sua cidade");
        sb.append(": ").append(f.temp).append(", ").append(f.weatherDesc).append('.');
        return sb.toString();
    }

    private static String weatherMood(Facts f) {
        String d = f.weatherDesc == null ? "" : f.weatherDesc.toLowerCase(java.util.Locale.ROOT);
        String[] variants;
        if (containsAny(d, "trovoad", "trovao", "trovej", "tempestad")) {
            variants = MOOD_STORM;
        } else if (containsAny(d, "chuva", "chuvisco", "garoa", "pancada")) {
            variants = MOOD_RAIN;
        } else if (containsAny(d, "neve")) {
            variants = MOOD_SNOW;
        } else if (containsAny(d, "névoa", "neblina", "nevoeiro")) {
            variants = MOOD_FOG;
        } else if (containsAny(d, "sol", "limpo")) {
            variants = MOOD_SUN;
        } else if (d.length() == 0) {
            return "Clima em silêncio hoje — nem eu sei o que vestir.";
        } else {
            variants = MOOD_CLOUDY;
        }
        return variants[mod(f.dayOfYear, variants.length)];
    }

    private static String holiday(Facts f) {
        if (f.daysUntilHoliday == 0) {
            return "Hoje é " + f.nextHoliday.name + "!";
        }
        return "Próximo feriado: " + f.nextHoliday.name + " em " + f.nextHoliday.dateLabel()
                + " (faltam " + f.daysUntilHoliday + " dias).";
    }

    private static String nowPlaying(Facts f) {
        if (f.playingTitle == null || f.playingTitle.length() == 0) {
            return "Nada tocando agora. Abra Música e eu te ajudo.";
        }
        if (f.playingArtist != null && f.playingArtist.length() > 0) {
            return "Tocando agora: " + f.playingArtist + " — " + f.playingTitle + ".";
        }
        return "Tocando agora: " + f.playingTitle + ".";
    }

    private static String musicSuggestion(Facts f) {
        if (f.playingTitle != null && f.playingTitle.length() > 0) {
            StringBuilder sb = new StringBuilder("Fica nesse clima: ");
            if (f.playingArtist != null && f.playingArtist.length() > 0) {
                sb.append(f.playingArtist).append(" — ");
            }
            sb.append(f.playingTitle).append('.');
            return sb.toString();
        }
        return SUGESTOES[mod(f.dayOfYear, SUGESTOES.length)];
    }

    private static String moment(Facts f) {
        int hour = parseHour(f.hourMinute);
        String[] variants;
        if (hour < 12) {
            variants = MOMENT_MORNING;
        } else if (hour < 18) {
            variants = MOMENT_AFTERNOON;
        } else {
            variants = MOMENT_NIGHT;
        }
        String pick = variants[mod(f.dayOfYear, variants.length)];
        if (isWeekend(f.weekday)) {
            return "Fim de semana: " + pick;
        }
        return pick;
    }

    // ------------------------------------------------------------------ util

    private static int parseHour(String hourMinute) {
        if (hourMinute == null) {
            return 12;
        }
        int colon = hourMinute.indexOf(':');
        try {
            return Integer.parseInt(colon > 0 ? hourMinute.substring(0, colon) : hourMinute.trim());
        } catch (NumberFormatException e) {
            return 12;
        }
    }

    private static boolean isWeekend(String weekday) {
        if (weekday == null) {
            return false;
        }
        String w = weekday.toLowerCase(java.util.Locale.ROOT);
        return w.startsWith("sáb") || w.startsWith("sab") || w.startsWith("dom");
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) {
                return true;
            }
        }
        return false;
    }

    private static int mod(int v, int n) {
        return (v % n + n) % n; // floorMod e API 24; equiv. inteiro API 19 (REVIEW-20261208 P1)
    }

    // ------------------------------------------------------------- conteúdo

    private static final String[] PIADAS = {
            "Por que o livro de matemática foi ao médico? Porque tinha muitos problemas.",
            "O que o zero disse para o oito? Belo cinto!",
            "Por que o computador foi ao médico? Pegou um vírus.",
            "O que a impressora disse para o computador? Você aperta que eu já venho.",
            "Por que o esqueleto não foi à festa? Porque não tinha coragem.",
            "O que é que cai em pé e corre deitado? A chuva.",
            "O que tem páginas mas não é livro? O mapa.",
            "Por que o café foi preso? Foi pego com a boca na xícara.",
            "Qual é o cúmulo da paciência? Esperar o semáforo abrir dentro de um congestionamento.",
            "Por que o galo não usa bermuda? Porque é um frango estressado.",
            "O que o tomate foi fazer no banco? Tirar extrato.",
            "Por que a galinha atravessou a rua? Para chegar do outro lado.",
            "O que é, o que é: quanto mais se tira, maior fica? O buraco.",
            "Por que o livro de receitas está sempre calmo? Porque tem muita manteiga no fogo, mas nunca se queima.",
            "Qual é a fruta mais organizada do mundo? A uva — anda sempre em cacho.",
            "Por que o bule de chá é o mais paciente da cozinha? Porque ele sempre deixa em banho-maria."
    };

    private static final String[] SUGESTOES = {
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
    };

    private static final String[] MOOD_SUN = {
            "Um dia para sorrir: sol aberto nos dois turnos.",
            "Céu leve e cheio de brilho."
    };
    private static final String[] MOOD_CLOUDY = {
            "Clima cinza por fora, café quente por dentro.",
            "Nublado: o céu meio na dúvida, igual eu às segundas."
    };
    private static final String[] MOOD_RAIN = {
            "Chuva: desculpa oficial para ficar dentro com um bom casaco.",
            "Pingo d'água lá fora, aconchego aqui dentro."
    };
    private static final String[] MOOD_STORM = {
            "Trovoada à vista: melhor não desafiar o céu hoje.",
            "Trovão trovejando — longe das janelas e perto de um cobertor."
    };
    private static final String[] MOOD_SNOW = {
            "Neve?! Acho que o céu exagerou no filtro.",
            "Neve no ar — aproveite o cenário de filme."
    };
    private static final String[] MOOD_FOG = {
            "Nevoeiro: o mundo em modo misterioso.",
            "Neblina densa — dirija devagar e curta o clima de filme."
    };

    private static final String[] MOMENT_MORNING = {
            "Bom dia! Que tal alongar por 2 minutos antes de mergulhar no sofá?",
            "Bom dia! Um copo d'água antes do café faz milagre."
    };
    private static final String[] MOMENT_AFTERNOON = {
            "Boa tarde! Hora da pausa: levante, respire e beba água.",
            "Boa tarde! Uma pausa com água agora evita o cansaço das 15h."
    };
    private static final String[] MOMENT_NIGHT = {
            "Boa noite! Que tal desacelerar as telas por 20 minutos?",
            "Boa noite! Hora de diminuir a luz e guardar o dia."
    };
}
