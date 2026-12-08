# Plano de execução — Assistente IA na Dynamic Bar (PhilcoOS)

**Origem:** `C:\FISCAL PHILCOOS\Plano_Assistente_IA_PhilcoOS.pdf` (35 páginas, uso pessoal).
**Texto extraído:** `_evidence/pdf-plano-ia-20261207/plano.txt` (pypdf 7.3.0, 77.589 chars, 1.207 linhas).
**Data do plano:** 2026-12-07. **Branch:** `pad/rev13-close-gaps` · **HEAD:** `43f6e4a`.
**Árvore:** suja e PRESERVADA. Nenhum commit nesta entrega.
**Sessões:** 7 × (60 min de trabalho + 5 min de pausa) ≈ 7 h 35 min de relógio.

> **REVISÃO DE 07/12/2026 — etapa de API PULADA por ordem do dono.**
> O dono mandou *"pular essa etapa de api e continuar o resto, sem erros, melhore"*.
> Consequência: **S1, S2, S6 e S7 ficam ADIADAS** (spike de provedor, handshake TLS, cliente de
> IA, piloto com IA na TV). O que resta é **100 % local**: guardar a chave, importá-la de arquivo,
> calcular feriados e responder às 10 categorias **com fatos locais, sem rede e sem chave**.
> A chave passa a ser *guardada para a frente futura*, não *usada*. Detalhes em `D-AI-04`
> (`docs/AI_DECISIONS.md`).

Rótulos usados aqui: `ANALYZED` (fonte/lido), `OFFLINE_VALIDATED` (teste sem device),
`DEVICE_VALIDATED` (rodou na TV), `VISUALLY_CONFIRMED` (olho na tela). Nada neste documento
passa de `ANALYZED`: é plano, não resultado.

---

## 0. Divergência bloqueante — medida, não inferida

O PDF aponta o alvo como `C:/PhilcoOS/source/philco-home` e cita âncoras `arquivo:linha`
(Apêndice A). **Todos os âncoras conferem — no módulo legado.** Medido em 2026-12-07:

| Âncora do PDF | Legado: confere? | Valor medido |
|---|---|---|
| `AuroraDynamicBarView.java:39,41-65` | sim | `class AuroraDynamicBarView extends LinearLayout` + `interface Listener` |
| `AuroraDynamicBarView.java:1415-1428` | sim | `buildAssistantRows()` com 4 linhas, ações **30-33** |
| `MainActivity.java:113,2803` | sim | `PREFS = "philco_home"` / `preferences()` |
| `MainActivity.java:3031-3057` | sim | `askForCity()` — diálogo de texto salvando em prefs |
| `MainActivity.java:3210-3239` | sim | `readHttps()` — timeouts, TLS 1.2, teto 128 KB |
| `RemoteCommandServer.java:49,737,833,902` | sim (em `.../home/remote/`) | PIN LAN, `handleUpload`, `transferRoots`, `uniqueFile` |
| `AndroidManifest.xml:4-5,18-19,32,52,55` | sim | `versionCode 7778`, INTERNET, `allowBackup=false`, IME |

**Mas o legado não é o produto.** `source/philco-home/AndroidManifest.xml:98` traz
`android:enabled="false"` na `.MainActivity`: o alvo do PDF **não abre**. A Home real é
`source/philco-ultra-home` (`com.philco.dynbar`, `versionCode 24`, `versionName 2.0-ultra-home`,
`app/build.gradle:10-11`).

Consequência dura: o PDF assume que a folha do Assistente **já existe** ("Modificar:
AuroraDynamicBarView.java (linhas e ações 34-39 para prompts 4-9)"). No módulo ativo **não existe
folha de Assistente, não existe diálogo de texto na Home e não existe pacote `assistant/`** —
medido: zero ocorrências de `ASSIST|Assistente|assistant` nos 14 arquivos do módulo ativo.

### Mapa de contrato PDF (legado) → módulo ativo

| PDF (legado, congelado) | Equivalente real no ativo |
|---|---|
| `AuroraDynamicBarView.Listener` (`:41-65`) | `DynamicBarView.OnBarChangeListener` (`DynamicBarView.java:55`, `onBarChanged(int, DynamicBarModel)`) |
| ações `30-33` da folha | `ui/Actions.java` (`OPEN_SEARCH=54`… último `57`; próximo livre **58**) |
| `buildAssistantRows()` (`:1415-1428`) | **não existe** → criar `Overlays.ASSISTANT` + `ASSIST_ROWS` no padrão `QUICK_ROWS`/`POWER_ROWS` (`Overlays.java:67,74`) |
| `chain()`/`tailChain()` de foco | mesmo padrão em `Overlays` (`:184-187,221-225`) |
| `MainActivity.askForCity` (`:3031`) | Home não tem diálogo de texto; padrão real é `MusicActivity.java:1530-1550` (`EditText` + `setOnEditorActionListener`) |
| `MainActivity.readHttps` (`:3210`) | `weather/WeatherRepository.java:213-228` (`HttpsURLConnection` + `Tls12SocketFactory.create`, `TIMEOUT_MS=5000`, `MAX_BODY_CHARS=128*1024`) — **não será usado nesta frente** |
| prefs `philco_home` | `HomeActivity.java:118` `getSharedPreferences(PREF, MODE_PRIVATE)` |
| `AndroidManifest.xml:4-5` versionCode | `app/build.gradle:10` (manifest não tem versionCode) |
| 18 testes JVM no legado | 10 suítes / 53 testes no ativo (gate 2026-12-07) |
| `RemoteCommandServer` upload | `remote/RemoteCommandServer.java` do ativo (ler antes de tocar) |
| IME próprio (`:52,55`) | `ime/PhilcoQwertyIme` + `ime/QwertyKeyboardView` no ativo |

**Armadilha medida:** o PDF manda "confirmar por busca um único implementador do `Listener`".
São **dois** em cada módulo: legado `MainActivity.java:675` + `AuroraDynamicBarPreview.java:93`;
ativo `HomeActivity.java:69` (`implements`) + `DemoActivity.java:66` (anônimo). Mudar assinatura
exige tocar os dois.

---

## 1. Decisões que precisam do dono (não do implementador)

| ID | Decisão | Padrão | Bloqueia |
|---|---|---|---|
| **D0** | Módulo alvo | **DECIDIDA** — `source/philco-ultra-home` (`D-AI-01`, `DEVICE_VALIDATED`) | feito |
| **D1** | Provedor padrão | **ADIADA** — etapa de API pulada por ordem do dono (`D-AI-04`); `D-AI-03` suspensa, **não ratificada** | nada nesta frente |
| **D2** | Ordem 120b × 20b | **ADIADA** — depende do spike | nada nesta frente |
| **D3** | Campo da chave | **DECIDIDA** — `EditText` mascarado + IME ativo (`D-AI-02`); Canvas descartado | S4 |
| **D4** | Feriados | só nacionais na v1 | S8 |
| **D5** | Mostrar "Buscando…" | **ADIADA** — sem rede, não há busca | nada nesta frente |
| **D6** | Teto de caracteres do toast | medir no S9 (local) | S9 |
| **D7** | `source/philco-home/AndroidManifest.xml:98` `enabled="false"` | manter congelado; não reativar | — |

**Status das decisões (07/12, registrado em `docs/AI_DECISIONS.md`):** D0 = `D-AI-01` (provada no
device: `mHomeProcess = com.philco.dynbar`, `mResumedActivity = .HomeActivity`, `v24` em
`/data/app/com.philco.dynbar-2.apk`; legado instalado é `v777`, mais velho que o próprio fonte).
D3 = `D-AI-02` (fechada por medição, ver abaixo). D1 = `D-AI-03` **suspensa por `D-AI-04`**
(não ratificada, sem medição — não tratar como fato).

**Consequência de D3 sobre o texto do PDF:** o critério C2/C7 do PDF manda "digitar pelo
`PhilcoQwertyIme`", mas o IME **padrão** medido no aparelho é `com.android.inputmethod.latin/.LatinIME`
(o Philco está habilitado, porém não é o padrão). O critério passa a ser: *digitar com o **IME ativo**
no device e confirmar a máscara*. Trocar o IME padrão do aparelho **não** faz parte desta frente.

---

## 2. Sessões (60 min + 5 min de pausa)

Regra de sessão: **cada uma termina com evidência registrada ou é declarada falha.** Sem
"continuo na próxima". Pausa de 5 min é obrigatória e não é usada para compilar.

> **Contagem desta frente:** S0 concluída · **S1, S2, S6, S7 ADIADAS** · S3, S4, S5, S8, S9, S10, S11
> = **7 sessões × 65 min**. S4 e S5 dependem do **lock de `HomeActivity.java`** estar livre
> (outra sessão, trabalho de clima) — confirmar antes de escrever.

### S0 — Fixar alvo e contratos (60+5) · **CONCLUÍDA**
- **Dono:** supervisor + `architect` (leitura); shell só do supervisor.
- **Entrada:** este plano, §0.
- **Saída:** D0/D3 registradas em `docs/AI_DECISIONS.md`; tabela §0 aceita ou corrigida.
- **Aceite:** decisão escrita com o número medido que a sustenta; zero edição de código.
- **Não fazer:** tocar `source/philco-home`; "consertar" o `enabled=false`.
- **Status:** **CONCLUÍDA 07/12/2026** — `D-AI-01` (provada no device) e `D-AI-02` (fechada por
  medição de IME/grid). `D-AI-03` nasceu provisória e foi suspensa por `D-AI-04`.

### S1 — ~~Spike provedor/modelo no PC~~ · **ADIADA**
- **Motivo da adiamento:** ordem do dono (07/12) — "pular essa etapa de api". Sem chave real,
  sem cotação de plano, sem chamada de rede.
- **O que fica `UNVERIFIED`:** IDs de modelo vigentes, cota da conta, latência real, escolha entre
  `gpt-oss-120b` e `gpt-oss-20b`, OpenRouter `:free` como fallback.
- **Não fazer:** escolher provedor "de cabeça" quando a frente for retomada.

### S2 — ~~Spike TLS na pilha API 19~~ · **ADIADA**
- **Motivo:** mesma ordem do dono; sem endpoint não há handshake a provar.
- **O que fica `UNVERIFIED`:** se `Tls12SocketFactory` + Conscrypt fecham handshake com o endpoint
  do provedor na API 19 (o clima **já** prova TLS 1.2 com Open-Meteo — `D-VISUAL-02` — mas
  endpoint de IA é outro).
- **Não fazer:** integrar cliente de IA antes do handshake provar.

### S3 — `ApiKeyStore` + `normalizeKeyLine` (60+5) · PDF Tarefa 2, lógica
- **Dono:** implementador (`general`).
- **Arquivo-dono:** `source/philco-ultra-home/app/src/main/java/com/philco/dynbar/assistant/ApiKeyStore.java` (novo) + `src/test/java/.../assistant/ApiKeyStoreTest.java` (novo).
- **Mudanças:** `load/save/clear`; `normalizeKeyLine` puro; `extractKeyFromFile`;
  `pickMostRecentCandidate`; `isKeyFileName`.
- **Aceite (TDD):** testes escritos e **vistos falhar** antes da função; cobrem linha simples,
  `VAR=valor`, aspas, BOM, só espaços, espaço interno, >512 chars, vazio. `OFFLINE_VALIDATED`.
- **Não fazer:** ler `Downloads` nesta sessão (é S5); logar a chave; **usar** a chave em rede.
- **Status:** **EM EXECUÇÃO 07/12/2026** (fase RED dispatched).

### S4 — Campo da chave na Home + regressão zero (60+5) · PDF Tarefa 2, UI
- **Dono:** implementador; verificação `vision` + `tester`.
- **Arquivo-dono:** `HomeActivity.java`, `ui/Overlays.java`, `ui/Actions.java` (um dono só).
- **Pré-condição:** lock de `HomeActivity.java` livre (outra sessão).
- **Mudanças:** diálogo/campo mascarado (D3); salvar vazio limpa chave + cache de modelo;
  assinatura nova no `OnBarChangeListener` **com os 2 implementadores atualizados**
  (`HomeActivity:69`, `DemoActivity:66`).
- **Aceite:** 4 linhas atuais idênticas às de hoje na TV (regressão zero); digitar com o **IME ativo**
  do device (medido: `LatinIME`) e confirmar a máscara; a chave não aparece na tela nem no logcat.
  `DEVICE_VALIDATED`.
- **Não fazer:** mudar assinatura sem atualizar os 2 implementadores; `setVisibility(GONE)` em pai
  com filho focado (derruba foco — armadilha já paga); **chamar** a chave em rede.
- **Nota de escopo (D-AI-04):** o campo **guarda** a chave; o botão "Assistente" da folha responde
  **localmente** nesta frente. A chave não é consumida por rede em nenhuma hipótese agora.

### S5 — Importação do `philco_key.txt` (60+5) · PDF Tarefa 3
- **Dono:** implementador; `tester` na TV.
- **Arquivo-dono:** `assistant/ApiKeyStore.java` (`importPending`), `HomeActivity.java`.
- **Mudanças:** candidata **mais recente** (`philco_key (2).txt` vence); teto 4096 bytes;
  save + apagar candidatas **só após sucesso**; inválido não apaga nem sobrescreve.
- **Aceite:** teste JVM da seleção; na TV, toast "Chave importada." e
  `Downloads/PhilcoOS` sem `philco_key*.txt`; repetir envio importa a nova.
- **Não fazer:** alterar `RemoteCommandServer` na v1 (PDF é explícito).

### S6 — ~~Cliente de IA mínimo + fallback~~ · **ADIADA**
- **Motivo:** ordem do dono — sem API, não há cliente de IA.
- **O que fica `UNVERIFIED`:** formato da resposta (`choices[0].message.content`), Bearer, teto de
  corpo, timeout, tratamento de 401/429, cache de modelo.
- **Não fazer:** criar `assistant/AssistantAiClient.java` nesta frente.

### S7 — ~~Piloto na TV: clima + piada, falhas induzidas~~ · **ADIADA**
- **Motivo:** mesma ordem do dono; sem chamada de IA não há piloto de IA.
- **O que fica `UNVERIFIED`:** C1/C2/C6 do PDF (resposta real do modelo), fallback por 401/429,
  troca de candidato.
- **Substituto local:** S9 entrega as **mesmas 10 categorias** respondidas com fatos locais, e S10
  valida o checklist **local** (C1–C8 sem rede).

### S8 — `HolidayCalendar` (60+5) · PDF Tarefa 5, feriados
- **Dono:** implementador (`general`).
- **Arquivo-dono:** `assistant/HolidayCalendar.java` + teste (novos).
- **Vetores que travam o teste** (Páscoa por Gauss; o teste trava o valor, não a fonte):
  Páscoa 2024-03-31, 2025-04-20, 2026-04-05; Carnaval 2025-03-04; Sexta-feira Santa 2025-04-18;
  Corpus Christi 2025-06-19; `nextHoliday` em 26/dez → 01/jan do ano seguinte; em dia de feriado → 0
  dias; 31/dez e 01/jan sem off-by-one.
- **Aceite:** todos verdes; nenhuma consulta de rede para feriado. `OFFLINE_VALIDATED`.
- **Não fazer:** perguntar feriado à IA (PDF R5: feriado é calculado, nunca perguntado).
- **Status:** **EM EXECUÇÃO 07/12/2026** (fase RED dispatched).

### S9 — `AssistantPrompts` + 10 categorias + foco D-pad, **tudo local** (60+5) · PDF Tarefa 5, UI
- **Dono:** implementador (`AssistantPrompts` + `Overlays`) e `tester` no foco.
- **Arquivo-dono:** `assistant/AssistantPrompts.java` (novo), `ui/Overlays.java`, `DynamicBarModel.java`.
- **Mapeamento fixo:** 0 Resumo, 1 Horas, 2 Clima agora, 3 Fonte (existentes) · 4 Humor do clima,
  5 Piada do dia, 6 Humor da notícia, 7 Próximo feriado, 8 Sugestão de música,
  9 Sugestão do momento (novos).
- **Sem API (D-AI-04):** cada resposta é montada **localmente** a partir do fato local — nenhum
  prompt é enviado a endpoint, nenhum endpoint é chamado, a chave não participa da resposta.
  Humor = texto fixo por categoria; Piada do dia = lista local rotacionada por dia do ano;
  Sugestão = da biblioteca/faixa local.
- **Aceite:** cada categoria injeta o fato local certo (cidade/temp, manchete, feriado, faixa);
  folha navegável do topo ao fim e de volta, BACK devolve foco ao pill; zero chamada de rede
  (verificável no logcat e no `git diff --stat`).
- **Não fazer:** inventar manchete quando `DEFAULT_NEWS` está vazio; criar cliente HTTP.

### S10 — Build offline, instalação, checklist **local** C1–C10 (60+5) · PDF Tarefa 6
- **Dono:** `tester` + supervisor.
- **Saída:** SHA-256 e tamanho do APK; `_evidence/ai-<data>/` com o checklist **local**;
  `git diff --stat` provando zero dependência, zero permissão nova e **zero cliente de IA**.
- **Aceite:** build verde com SHA registrado; `install -r` (nunca desinstalar); 30 s de Home sem
  FATAL/ANR atribuível à mudança; PSS antes/depois anotado.
- **Não fazer:** desinstalar o launcher (apaga a chave e dados); misturar com a frente
  demo→launcher da Dynamic Bar.

### S11 — Rollback ensaiado, apagamento e handoff (60+5)
- **Dono:** `tester` (rollback) + `docs` (handoff).
- **Saída:** APK anterior reinstalado e Assistente local confirmado; novo reinstalado depois do ok;
  C9 (apagamento) com o caminho **realmente** executado; `docs/AI_HANDOFF.md` + `AI_TEST_RESULTS.md`.
- **Aceite:** rollback funcionou de verdade; rótulos honestos; lista do que ficou `UNVERIFIED`
  (tudo que era da etapa de API).
- **Não fazer:** commit/push; apagar evidência.

---

## 3. Critérios de aceite do produto (PDF §16, adaptados ao ativo **sem a etapa de API**)

1. Sem chave, as 4 linhas atuais respondem **exatamente** como hoje — regressão zero na TV.
2. Chave digitada e chave importada produzem o mesmo estado salvo; salvar vazio e limpar dados
   removem a chave.
3. Importador escolhe a candidata mais recente, rejeita inválido sem apagar a chave boa nem o
   arquivo, e apaga as candidatas após sucesso.
4. As 10 categorias respondem curta em pt-BR com o **fato local** certo (hora, cidade/temp,
   manchete, feriado, faixa) — **sem rede, sem chave, sem latência**.
5. Feriados batem com os vetores do S8 e com o calendário oficial federal do ano.
6. **Nenhuma chamada de IA**: sem cliente HTTP de IA, sem uso da chave, sem polling, sem chamada em
   UI thread/`onDraw`; log sem chave; nenhum arquivo de chave em fonte, APK ou pasta pública após
   importação.
7. Build offline verde com SHA; instalação e rollback ensaiados; rótulos honestos.
8. Diff final sem dependência nova, sem permissão nova, sem tocar
   `RemoteCommandServer`/`NewsRepository`/`Tls12SocketFactory`.

**Substituído por `D-AI-04`:** o critério 4 do PDF original ("degrada para fallback com
sem-chave, sem-rede, 401, 429 e modelo indisponível") — a degradação **vira o comportamento
único**, porque não existe chamada para degradar.

---

## 4. Delegação (um dono por arquivo)

| Sessão | Dono | Arquivos exclusivos | Evidência exigida |
|---|---|---|---|
| S0 | supervisor | `docs/AI_DECISIONS.md` | decisão + número |
| S1/S2 | — | — | **ADIADA** |
| S3 | `general` | `assistant/ApiKeyStore.java`, teste | testes falhando→verdes |
| S4 | `general` | `HomeActivity.java`, `ui/Overlays.java`, `ui/Actions.java` | logcat + screenshot |
| S5 | `general` | `assistant/ApiKeyStore.java` (retoma) | `ls` de `Downloads/PhilcoOS` |
| S6/S7 | — | — | **ADIADA** |
| S8 | `general` | `assistant/HolidayCalendar.java`, teste | vetores verdes |
| S9 | `general` + `tester` | `assistant/AssistantPrompts.java`, `ui/Overlays.java` | foco ponta a ponta |
| S10 | `tester` | nenhum | SHA + checklist local |
| S11 | `tester` + `docs` | `docs/AI_HANDOFF.md`, `AI_TEST_RESULTS.md` | rollback + C9 |

**Como revisar o que volta** (regra "confie, mas verifique"):
- `docs`, `reviewer` e `architect` **não têm shell**: relatório deles é leitura de arquivo, nunca
  saída de comando. Toda contagem/diff é reexecutada pelo supervisor.
- Aceitar só com caminho de evidência; "deve funcionar" não conta.
- Verificar que o subagente tocou **só** os arquivos da sua linha da tabela.
- Verificar que nenhuma linha existente foi removida sem justificativa (insertion-only quando for docs).
- Contagens de árvore suja e mtime de XML são **voláteis**: exigir data/hora do snapshot.
- **Limite de provedor:** se um subagente falhar com "Free usage limit reached", isso é
  infraestrutura, não código — reenviar em série (não em paralelo) ou trocar para o próximo
  fallback da cadeia; **nunca** preencher o resultado "na mão" sem registrar que o subagente falhou.

---

## 5. O que NÃO fazer (lista curta)

- Não implementar em `source/philco-home` (congelado, `enabled="false"`).
- Não reativar `.MainActivity` do legado sem ordem do dono.
- Não commitar, não `reset --hard`, não `clean`, não `force-push`.
- Não criar timer/automação de pausa sem pedir — a pausa é operacional, o relógio é do dono.
- Não colar chave real em evidência, doc, log ou código.
- Não adicionar dependência, permissão ou SDK de IA.
- Não instalar build de spike como versão final.
- Não tocar `RemoteCommandServer`, `NewsRepository` nem `Tls12SocketFactory`.
- Não misturar esta frente com a integração demo→launcher da Dynamic Bar.
- **Não criar cliente de IA, não chamar endpoint, não escolher provedor nesta frente** (`D-AI-04`).
- **Não consumir a chave guardada** — ela fica salva para a frente de API, quando ela voltar.
