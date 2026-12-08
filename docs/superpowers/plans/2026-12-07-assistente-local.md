# Plano — Assistente IA Local na Dynamic Bar (PhilcoOS)

> **Para executores:** use skill `subagent-driven-development` — um subagente por tarefa, revisor independente por tarefa, e o `tester` na tarefa de validação. NÃO despache tarefas em paralelo que toquem os mesmos arquivos.
> **Data:** 2026-12-07 · **Branch:** `pad/rev13-close-gaps` · **Specs de origem:** `docs/superpowers/plans/2026-12-07-assistente-ia-dynamic-bar.md`, PDF "Assistente IA na Dynamic Bar" (`_evidence/pdf-plano-ia-20261207/plano.txt`)
> **Decisões vigentes:** `D-AI-01` (alvo = `source/philco-ultra-home`), `D-AI-02` (chave: EditText mascarado — fora do escopo por ora), `D-AI-04` (sem API, sem rede, 100% local) — `docs/AI_DECISIONS.md`.

**Goal:** Uma folha "Assistente" na Home oficial com 10 categorias respondidas localmente (sem rede, sem chave, sem cliente HTTP), alimentada por fatos já disponíveis no aparelho.

**Architecture:** Folha nova `Overlays.ASSISTANT` (padrão `QUICK`/`POWER` — lista + D-pad, zero animação) que consulta `HomeActivity` via `Overlays.Host` por um método novo `assistantAnswer(int category)`. As respostas vêm de `assistant/AssistantPrompts.java` (classe pura, testável em JVM, sem Android): clima/cidade do cache do `WeatherRepository`, feriado de `HolidayCalendar`, hora do relógio, faixa atual do player. A chave "guardada" (`ApiKeyStore`) fica pronta mas **não é consumida** nesta entrega.

**Tech Stack:** Java (nível 7/8, API 19), Views + Canvas (sem Compose/WebView), JUnit puro para a lógica, `Overlays` existente como casca.

## Constraints globais

- **API 19**: sem `java.time`, sem lambdas/stream/var; `HolidayCalendar` já é compatível.
- **Zero rede, zero permissão nova, zero dependência nova** (`app/build.gradle` não muda).
- **Zero alocação por frame** nos caminhos de desenho (`Overlays` desenha via `onDraw`): montagem de texto só ao trocar de linha, nunca por frame.
- **Não tocar**: `RemoteCommandServer`, `Tls12SocketFactory`, `NewsRepository` (legado), `DynamicBarModel` (não é necessário).
- **Anti-clobber:** `HomeActivity.java`, `HomeSurface.java`, `Overlays.java`, `DynamicBarView.java` têm WIP de outras sessões (working tree suja, 07/12). Nenhum subagente edita esses arquivos sem confirmação explícita nesta sessão de que a outra frente pausou. Antes de cada tarefa: `git diff --stat` nesses 4 arquivos + checagem de mtime.
- Commits: `pad/rev13-close-gaps`, mensagens em pt-BR, **sem push**, sem `reset/clean`.
- Tarefas 1–2 tocam código; Tarefa 0 é commit; Tarefa 3 é device; Tarefa 4 é docs. Nada de TV com o dono assistindo conteúdo.

## Review focus (o que quebra de verdade)

1. **Resposta inventada** — categoria sem fato disponível respondendo algo plausível (ex.: "previsão" sem cache). Regra: **sem fato ⇒ resposta honesta de ausência**, nunca suposição.
2. **Estado preso na folha** — abrir Assistente, responder, fechar: a folha não pode guardar `answer` de uma pergunta anterior aberta junto com outra (limpar no `open()`).
3. **Estouro de texto em 1280×720** — resposta longa corta no right-overflow; testar a maior resposta (Resumo do dia) com fonte real e quebra de linha.
4. **Foco perdido** — BACK devolve foco ao item de origem (mesmo `back`/`backIndex` já usados), sem roubar foco de outro widget.
5. **Commit varrendo WIP alheio** — `HomeActivity`/`Overlays` no index misturam WIP de outras sessões; a tarefa 0 nunca faz `git add` desses arquivos.

---

## Tarefa 0 — Commit do WIP validado (pré-requisito)

**O que está validado** (ver `docs/CURRENT_STATE.md` + `docs/RESPOSTAS_AGENTES.md`): Lote 1 clima DEVICE_VALIDATED (07/12); `ApiKeyStore`/`HolidayCalendar` com testes verdes (49 testes) mas sem consumidor.

**Commit 1 (seguro, arquivos novos e autocontidos):**
```bash
git add source/philco-ultra-home/app/src/main/java/com/philco/dynbar/assistant/ \
        source/philco-ultra-home/app/src/test/java/com/philco/dynbar/assistant/
git commit -m "feat(assistant): ApiKeyStore + HolidayCalendar (GREEN, sem consumidor ainda)"
```

**Commit 2 (DECISÃO DO DONO — escolher na revisão):**
- **Opção A (recomendada):** commitar `weather/` + `WeatherFormatterTest` + `Tls12SocketFactory.java` + `res/raw/*.pem` como "infra do clima (não fiada)" — coerente como biblioteca, compila no HEAD.
- **Opção B:** segurar tudo de clima; o WIP (HomeActivity/Overlays/DynamicBarView/...) fica para um commit único depois da integração, junto com esta feature.

**Nunca** `git add` em `HomeActivity.java`, `DynamicBarView.java`, `Overlays.java`, `DynamicBarModel.java`, `HomeSurface.java`, `media/`, `remote/`, `build.gradle`, `AndroidManifest.xml`, `AGENTS.md`, `docs/` (docs são de várias sessões), sem o dono ditar o recorte.

- [ ] `git status --porcelain` antes/depois; confirmar que os 2 commits contêm só os paths acima
- [ ] `tools/dev/build.sh ultra-home testDebugUnitTest` verde após os commits

## Tarefa 1 — `AssistantPrompts.java` (lógica local, pura)

**Criar:** `source/philco-ultra-home/app/src/main/java/com/philco/dynbar/assistant/AssistantPrompts.java`
**Teste:** `source/philco-ultra-home/app/src/test/java/com/philco/dynbar/assistant/AssistantPromptsTest.java`

**Interfaces fixas:**

```java
public final class AssistantPrompts {
    public enum Category {
        SUMMARY, TIME, WEATHER_NOW, WEATHER_MOOD, JOKE, NEWS_MOOD,
        HOLIDAY, NOW_PLAYING, MUSIC_SUGGESTION, MOMENT
    }
    /** Fatos locais; campos nulos = fato ausente (ex.: sem cache de clima). */
    public static final class Facts {
        public final String hourMinute;      // "14:32"
        public final String weekday;         // "segunda", pt-BR minúsculo
        public final int day, month, year;
        public final int dayOfYear;
        public final String city, weatherDesc, temp;      // nullable
        public final String playingTitle, playingArtist;  // nullable
        public final HolidayCalendar.Holiday nextHoliday; // nunca null (holiday sempre existe até 31/dez do ano+1)
        public final int daysUntilHoliday;
    }
    public static final String[] LABELS = { "Resumo do dia","Que horas são","Clima agora",
        "Humor do clima","Piada do dia","Humor da notícia","Próximo feriado",
        "O que está tocando","Sugestão de música","Sugestão do momento" };
    public static String categoryLabel(int i);            // LABELS[i]
    public static String answer(int category, Facts f);   // nunca retorna null/vazio
}
```

**Regras por categoria (resposta ≤ 2 linhas, pt-BR, sem inventar):**
- `SUMMARY`: `"<weekday>, <day>/<month> — <HH:MM>. [clima|clima com campo ausente omitido] [feriado se faltam ≤ 7 dias] [o que toca]"`
- `TIME`: `"São <HH:MM>."`
- `WEATHER_NOW`: com cache: `"Em <cidade>: <temp>, <desc>."`; sem cache: `"Sem dados de clima agora (sem rede ou ainda buscando)."`
- `WEATHER_MOOD`: linha fixa por faixa derivada de `weatherDesc` (sol/nublado/chuva/trovoada/neve/névoa/desconhecido) — escolher 2 variantes rotacionadas por `dayOfYear % 2`; sem descrição → `"Clima em silêncio hoje — nem eu sei o que vestir."`
- `JOKE`: `PIADAS[dayOfYear % PIADAS.length]` com ~16 piadas fixas de trocadilho leves, família-safe.
- `NEWS_MOOD`: `"Sem feed de notícias nesta Home — sem manchete, sem opinião."` (honesto: no módulo ativo não há fonte)
- `HOLIDAY`: `days == 0` → `"Hoje é <nome>!"`; senão `"Próximo feriado: <nome> em dd/MM (faltam N dias)."`
- `NOW_PLAYING`: com faixa → `"Tocando agora: <artista> — <título>."`; sem → `"Nada tocando agora. Abra Música e eu te ajudo."`
- `MUSIC_SUGGESTION`: com faixa → `"Fica nesse clima: <artista> — <título>."`; sem → item de lista fixa de ~12 clássicos BR/ internacionais, `SUGESTOES[dayOfYear % 12]`.
- `MOMENT`: por faixa de hora: <12 manhã (café/alongar), 12–18 tarde, ≥18 noite; 2 textos fixos por faixa
  + sábado/domingo prefixo de fim de semana.

- [ ] **Passo 1:** escrever `AssistantPromptsTest` com ≥ 20 casos (cada categoria + fato ausente + fronteira de feriado hoje/amanhã + rotação de piada). `tools/dev/build.sh ultra-home testDebugUnitTest` → **falha** (classe não existe).
- [ ] **Passo 2:** implementar `AssistantPrompts.java` (sem Android imports).
- [ ] **Passo 3:** suíte verde; nenhum outro teste quebrado.

## Tarefa 2 — Folha ASSISTENTE + fiação no `HomeActivity` (uma tarefa: a compilação exige os dois lados)

**Modificar:** `ui/Actions.java` (`OPEN_ASSISTANT = 58`), `ui/Overlays.java`, `HomeActivity.java` (só os pontos listados).

**2a. Actions + Host (interface):**
- `Actions.OPEN_ASSISTANT = 58` (próximo livre é 58).
- Em `Overlays.Host`: `String assistantAnswer(int category);` — obrigatório: `HomeActivity` é a única implementação e precisa compilar depois desta tarefa.

**2b. Overlays:**
- `Overlays.ASSISTANT = 10`; `ASSIST_ROWS = AssistantPrompts.LABELS` (import de `com.philco.dynbar.assistant.AssistantPrompts`); ícone: reusar `Icons.INFO` (ou glifo "✨" se já existir em `Icons.java`; **não** criar drawables).
- `count()` → `ASSIST_ROWS.length`; navegação ↑↓ estilo POWER (lista simples); OK → `activate()`: pede a resposta via `host.assistantAnswer(index)`, guarda em `assistantAnswer`/`assistantOpen` e **renderiza no próprio sheet** (bloco de resposta, estilo das "info rows" do TV Hub), não via toast.
- `open()`, `close()`, BACK e `back`/`backIndex`: mesma mecânica do QUICK (empilha/desempilha); **limpar `assistantAnswer` ao abrir** (Review focus #2).
- `drawAssistant(Canvas)`: título "Assistente", 10 linhas (46dp, fonte 14sp), linha selecionada com o highlight padrão; bloco de resposta abaixo (wrap 2–3 linhas, ellipsize no excedente). Zero alocação por frame: `StaticLayout` montado só quando `assistantAnswer` muda (padrão já usado em `drawSheet`).
- Entrada: em `QUICK_ROWS`, acrescentar `"Assistente"` como **11ª** linha (índice 10, sem renumerar) + case `10` no `activate` do QUICK → `open(ASSISTANT)`; ícone em `QUICK_ICONS` (mesmo índice).
- Comentários em pt-BR, `// [ASSIST-01]`.

**2c. HomeActivity:**
```java
@Override public String assistantAnswer(int category) {
    AssistantPrompts.Facts f = collectFacts();  // relógio real, cache de clima, HolidayCalendar, player atual
    return AssistantPrompts.answer(category, f);
}
```
- `collectFacts()`: `Calendar.getInstance()`, `hourMinute` formatado; `city/weatherDesc/temp` de `WeatherRepository.loadCached` (se `null` ou cidade divergente → null); faixa atual via `PlaybackState`/SessionManager se houver; `HolidayCalendar.nextHoliday` + `daysUntilNextHoliday`.
- `openOverlay`: `else if (which == Actions.OPEN_ASSISTANT) mapped = Overlays.ASSISTANT;` (perto de `:535`).
- `onBarChange`: `case Actions.OPEN_ASSISTANT:` ao lado dos demais (perto de `OPEN_QUICK`).
- **Não** mexer no rail do `HomeSurface` (escopo: só a folha). Sem rede; `collectFacts` só lê estado em memória.

- [ ] **Passo 1:** implementar 2a–2c.
- [ ] **Passo 2:** `tools/dev/build.sh ultra-home assembleDebug` verde + `testDebugUnitTest` verde + `lintDebug` com 0 NewApi.
- [ ] **Passo 3:** revisão por `reviewer` (diff completo; foco em foco/foco-devolução e alocação no onDraw).

## Tarefa 3 — Validação na TV (tester + vision)

- [ ] `tools/dev/build.sh install` (respeitar `tv.sh` só para inspeção; instalar via script do repo). `adb shell` confirmar `mResumedActivity = .HomeActivity`.
- [ ] Roteiro D-pad: Home → (rail/MENU) → Preferências? não: **Quick → "Assistente"** → percorrer 10 linhas ↑↓ → OK em cada uma → capturas (screencap no `/sdcard` + pull) de cada resposta; BACK devolve foco à linha de origem.
- [ ] 0 FATAL/0 ANR em `tv.sh logs`; 30 s de Home sem reinício do processo; `dumpsys meminfo` antes/depois anotado.
- [ ] `vision` revisa as 10 capturas (texto cortado? contraste? sobreposição?); registrar veredicto.
- [ ] Atualizar `docs/AI_TEST_RESULTS.md` + `docs/AI_HANDOFF.md` com evidência (rótulos honestos: DEVICE_VALIDATED/VISUALLY_CONFIRMED).

## Tarefa 4 — Fecho

- [ ] Handoff (`AI_HANDOFF.md`) + `AI_TEST_RESULTS.md` + entrada em `RESPOSTAS_AGENTES.md` (dono único por arquivo).
- [ ] Anotar como **fora de escopo/futuro**: chave de API (S4/S5 do plano de 07/12) **somente com aval do dono**; cliente HTTP; fonte de notícias real; `DemoActivity` (não usa `Overlays`, não muda).
- [ ] Lembrete final para o dono: plano `2026-12-07-assistente-ia-dynamic-bar.md` fica **superado** pelas tarefas 1–4 (aposentar ou anotar no topo).

## Riscos e notas

- **`HomeActivity` contestado:** se outra sessão estiver editando no momento da Tarefa 3, **parar e pedir confirmação** — nunca mesclar por cima.
- `res/raw/*.pem` + `weather/`: ver Tarefa 0 (não arrastar junto sem decisão do dono).
- `Icons.java`: conferir nomes antes de usar; não criar asset binário.
- As 10 respostas são **texto local estático** — revisão de copy é parte da Tarefa 2 (o dono pode vetar frases antes do device test).
