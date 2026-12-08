## D-UI-02 — Remoção TOTAL do véu de faixas do wallpaper; proibido reintroduzir sem ordem explícita do dono (08/12/2026)
- **Contexto:** D-UI-01 fixou um véu de 4 faixas sobre a Home (y {7–77, 110–360, 396–512, 486–690}; `STRIPE_BAND={false,true,true,true}` → v=1 nas faixas 1–3; base `VEIL_DARK`; modo cinema). O dono REJEITOU o resultado na TV ("TIRA todas AS LISTRAS PRETAS… coisa que nem criei" … "QUE NÃO SE REPITA"): as faixas cobriam ~70% da altura útil e a foto sumia atrás de quase-preto. Medição (PIL sobre `wallpaper_01.jpg`): luminância média pós-véu caía para 13–34 (originais 56–143) — 75–90% da luz da foto perdida.
- **Decisão:** Remoção TOTAL do subsistema de véu do `ui/HomeSurface.java`: `BAND_Y0/Y1/FX/FA`, `STRIPE_BAND`, `bandVeil`, `initBandVeil()`/`buildVeil()`/`drawVeil()` e as 4 chamadas em onDraw; e de `Theme.VEIL_DARK`/`VEIL_LIGHT` (sem outro uso). A Home volta a desenhar o wallpaper sem nenhum retângulo de ocultação. **PROIBIDO reintroduzir véu, faixa, banda, gradiente-escuro fixo ou overlay semitransparente sobre o wallpaper por conta própria — só com ordem EXPLÍCITA do dono.** Se aparecer problema de contraste de texto, a correção NÃO pode ser trazer o véu de volta sem essa ordem.
- **Motivo:** Ordem direta do dono (terceira iteração rejeitada: UI-002 adaptativo → fixo → rejeitado). Um véu fixo é determinístico, mas determinismo não substitui a aprovação visual do dono.
- **Arquivos:** `source/philco-ultra-home/app/src/main/java/com/philco/dynbar/ui/HomeSurface.java` (remoção completa da seção de véu + import `LinearGradient`); `ui/Theme.java` (remoção de `VEIL_DARK`/`VEIL_LIGHT`). Nenhuma outra classe tocada.
- **Verificação:** build `assembleDebug` OK (6s), APK 4118538 B, SHA-256 `86c849b410f6c2a58ac7755f2f683743a3521be1f6e0662143f73b85207b67c5`; `testDebugUnitTest` 324/324 verde (24 classes, 0 falhas). NÃO instalado na TV nesta sessão (slot de device reservado ao tester da outra sessão); validação visual PENDENTE.
- **Riscos/mitigação:** legibilidade do texto branco sobre wallpapers claros não medida após a remoção; se reprovar, tratar com sombra de texto ou ajuste de cor do texto — NUNCA com véu reintroduzido sem ordem explícita.
- **Reversível?** Tecnicamente sim (recriar constantes/métodos), mas exige ORDEM EXPLÍCITA do dono; reverter por conta própria viola esta decisão.
- **Fonte:** rejeição do dono; medição `tmp/opencode/measure_veil.py` (resultados no mailbox, entrada 11:4x); build/testes desta sessão; `docs/RESPOSTAS_AGENTES.md`.

---

## D-UI-01 — UI da Home fixa: sem adaptação por wallpaper; contraste vem de cores fixas (08/12/2026)
> **PARCIALMENTE REVOGADA por D-UI-02 (08/12/2026):** o subsistema de faixas descrito aqui foi REMOVIDO por ordem do dono. Nunca reintroduzir sem ordem explícita.
- **Contexto:** A UI-002 adaptava tinta ao wallpaper (`probeBands()`/`bandOf()`/`lumOf()` + `bandMin`/`bandMax`/`bandPaper` + accessors de tinta) para buscar contraste mínimo em papéis claros. O subsistema exigia medição por papel, colidiu com edições concorrentes (ver D-PROCESS-04) e o resultado visual não foi aceito integralmente pelo dono.
- **Decisão:** Remover a adaptação por wallpaper do `ui/HomeSurface.java` e manter **um único caminho de desenho**: cores fixas (`Theme.TEXT`/`TEXT_FAINT`/`TEXT_MUTED`/`GLASS`/`ICE`/`ACCENT`). O subsistema de faixas descrito aqui foi removido por D-UI-02 (NÃO existe nenhum veu).
- **Motivo:** Determinismo visual — a mesma UI para qualquer wallpaper, sem estado derivado de bitmap, sem probe em `onDraw` e sem duas rotas de cor. Elimina a classe de conflito que já quebrou a árvore (D-PROCESS-04) e reduz superfície de manutenção. A alternância "modo papel" era a origem da regressão de contraste e do patch de anel/foco (P0-1 do UI-002).
- **Arquivos:** `source/philco-ultra-home/app/src/main/java/com/philco/dynbar/ui/HomeSurface.java` (remoção de `probeBands`/`bandOf`/`lumOf`/`bandMin`/`bandMax`/`bandPaper`, accessors de tinta e imports `java.util.Arrays`/`RadialGradient`); `ui/Theme.java` (remoção dos tokens sem uso).
- **Riscos/mitigação:** legibilidade sobre papéis claros não foi medida por script nesta rodada (PIL indisponível); mitigação = reexecutar o sweep dos 15 com medição de contraste e reabrir a decisão se o dono reprovar. Cores continuam centralizadas, então um ajuste futuro é local e único.
- **Reversível?** Sim — backups no diretório (`.bak-CRISP-20261208`, `.bak-REMCARD-20261208`, entre outros; qual é o estado imediatamente anterior: a confirmar). Não há commit desta rodada.
- **Fonte:** `_evidence/ui002-removal-evidence-summary.txt`; `docs/RESPOSTAS_AGENTES.md` (entrada `[docs]` de 08/12 12:1x e `[sessao-supervisor]` 11:4x).

---

## D-MUSIC-03 — O contrato das prefs do player vive só em `PlayerPrefs`; aliases `PlaybackQueue.REPEAT_*` removidos na simplificação (08/12/2026)
- **Contexto:** A correção de D-MUSIC-01 deixou `PlaybackQueue.REPEAT_OFF/QUEUE/TRACK` como aliases de `PlayerPrefs.REPEAT_*` — duas nomenclaturas para o mesmo valor, ou seja, duas chances de divergirem. A simplificação do diff (papel simplifier) mostrou que os aliases não têm uso próprio: todos os call sites podem apontar direto para `PlayerPrefs`, que já é a fonte única do arquivo de prefs, das chaves e do clamp.
- **Opções:** A) manter os aliases como fachada de `PlaybackQueue`; B) remover os aliases e usar `PlayerPrefs.REPEAT_*` em todos os call sites; C) mover as constantes de volta para `PlaybackQueue` e deixar `PlayerPrefs` depender delas.
- **Escolha:** **B.** `PlayerPrefs` é o dono do contrato (é ele que já carrega `NAME`, `KEY_*` e `clampRepeat`); `PlaybackQueue` é a fila, não o contrato de persistência. C inverteria a dependência (o contrato passaria a depender da estrutura de dados). Na mesma rodada: `PlaybackQueue.set()` passou a delegar os modos a `setModes()` (fim da duplicação shuffle/clamp), `clampRepeat` voltou a uma linha (`Math.max/Math.min`) e `MusicActivity.cycleRepeat()` passou a usar `% (PlayerPrefs.REPEAT_TRACK + 1)` em vez do número mágico `3`.
- **Custo/consequência:** `PlaybackQueue` perde 3 constantes; nenhum arquivo novo, nenhuma dependência nova, nenhum contrato alterado (mesmo arquivo de prefs, mesmas chaves, mesmo intervalo 0..2). Comportamento observável **inalterado** — coberto pela suíte de 142 testes rodada após cada passo.
- **Reversível?** sim — backups `.bak-SIMPLIFY-20261208` em `PlaybackQueue.java`, `PlayerPrefs.java`, `MusicPlaybackService.java`, `MusicActivity.java`, `PlaybackQueueTest.java` e `PlayerPrefsTest.java`.
- **Fonte:** `docs/RESPOSTAS_AGENTES.md` (entrada de 08/12/2026 04:2x); `docs/AI_HANDOFF.md` PHILCOOS-HANDOFF-43; `docs/AI_TEST_RESULTS.md` (rodada REPEAT-MODE-SIMPLIFY).

---

## D-MUSIC-01 — O Service restaura `repeat_mode`/`shuffle` das prefs ao nascer; contrato das prefs centralizado em `PlayerPrefs` (08/12/2026)
- **Contexto:** A preferência `repeat_mode` revertia de 1 para 0 na correlação com force-stops/instalações (relatado pelo dono). Causa raiz verificada no código: `MusicPlaybackService.onCreate()` (linha 46-51) só restaurava `last_uri`/`playback_status`; o `PlaybackQueue` nasce com `repeatMode = 0`, e o primeiro `persistPlaybackSnapshot()` gravava esse 0 por cima da preferência do usuário. Agravante: o nome do arquivo de prefs e os nomes das chaves eram literais soltos, duplicados em `MusicActivity` e `MusicPlaybackService` — divergência silenciosa, sem erro visível.
- **Opções:** A) `onCreate` ler `repeat_mode` e reenviar a fila inteira (`setQueue`) — repopula a fila com o que o Service ainda não sabe e mistura estado de UI com estado do player; B) método dedicado de modos (`setModes`) que só restaura shuffle/repeat, sem tocar na fila nem no índice atual; C) o Service deixa de gravar `repeat_mode` (perde a consistência do snapshot de áudio).
- **Escolha:** **B.** `media/PlayerPrefs.java` (novo, Java puro) centraliza `NAME`/`KEY_SHUFFLE`/`KEY_REPEAT` e `clampRepeat(0..2)`; `PlaybackQueue.setModes()` restaura os modos preservando fila e índice; `MusicPlaybackService.restorePlaybackModes()` roda **sincronamente em `onCreate`, antes** de `restorePersistedPlayback()` (nenhuma publicação pode sair antes da restauração); `MusicActivity` migra as 4 ocorrências de literal. As constantes `REPEAT_*` passaram a viver **apenas** em `PlayerPrefs` (os aliases de `PlaybackQueue` foram removidos depois — ver D-MUSIC-03).
- **Custo/consequência:** +1 arquivo de produção; `PlaybackQueue` ganha 1 setter e 1 getter; comportamento observável muda **no sentido pretendido**: após restart do Service, a repetição automática volta a funcionar como configurada. `apply()` nas escritas de preferência foi mantido (ver D-MUSIC-02).
- **Reversível?** sim — backups `.bak-REPEAT-20261208` em `PlaybackQueue.java`, `MusicPlaybackService.java` e `MusicActivity.java`; reverter o backup + apagar `PlayerPrefs.java` restaura o estado anterior (com o bug).
- **Fonte:** Anomalia relatada pelo dono e publicada em `docs/RESPOSTAS_AGENTES.md` (entrada `[BUG]`); leitura do código (`MusicPlaybackService.java:46-98`, `:60-71`, `PlaybackQueue.java:26-45`, `MusicActivity.java:259-263`, `:1003-1015`).

---

## D-MUSIC-02 — `apply()` nas preferências de estado fica como está; a troca por `commit()` depende do dono (08/12/2026)
- **Contexto:** `MusicActivity` grava `shuffle` e `repeat_mode` com `SharedPreferences.Editor.apply()` (commit em memória imediato, flush em disco em background). Um kill abrupto do processo pode perder o valor. É a segunda causa, complementar à de D-MUSIC-01, da anomalia `repeat_mode` 1→0.
- **Opções:** A) `commit()` apenas para `repeat_mode` e `shuffle` (I/O síncrono, só na ação rara do usuário); B) `commit()` em todas as preferências do player; C) manter `apply()` (status quo).
- **Escolha:** **C por agora** — a decisão é do dono e está registrada como **D-04** do plano (`docs/PLANO_MELHORIA_HOME.pdf`, cap. 17). A correção estrutural de D-MUSIC-01 já elimina a fonte observada da queda (o Service zerando o valor); trocar `apply()` por `commit()` altera quando o I/O ocorre na main thread e não deve entrar sem aval.
- **Custo/consequência:** persiste uma janela (pequena) de perda de preferência em kill abrupto.
- **Reversível?** sim — trocar `apply()` por `commit()` em 2 linhas de `MusicActivity.java` (recomendação registrada: só nas duas chaves de estado).
- **Fonte:** Anomalia do dono; `MusicActivity.java:1003-1015`.

---

## D-PROCESS-05 — Fila de device: lockfile `.tmp-adb/device.lock` PROPOSTO, aguardando decisão do dono (08/12/2026)
- **Contexto:** Em uma única noite, 4 instalações externas (23:10, 23:22, 23:29, 23:30) derrubaram 2 sessões do dono na TV; ele escalou 3× no mailbox sem resposta e parou de usar a TV para não disputar a fila. A regra "1 device task = 1 spawn" + "ler o mailbox" é de-coordinate, não mecânica: depende de cada agente lembrar de consultar o mailbox antes de instalar. O ground truth desta rodada confirma o padrão: `lastUpdateTime=2026-12-08 03:15:28` (install de outra sessão) enquanto o APK local era de 03:23:11.
- **Opções:** A) manter só a regra do protocolo (ler o mailbox + 1 spawn); B) adotar lockfile `.tmp-adb/device.lock` com `<epoch> <agente> <motivo> <pid>` — quem vai instalar cria, quem encontra pid vivo não instala e avisa, lock com pid morto há >30 min pode ser removido, remove-se ao terminar a validação; C) servidor/fila central com alocação automática de slot.
- **Escolha:** **B proposta; C rejeitada por ora.** Até a decisão, a regra atual permanece (install só pelo supervisor, 1 device task = 1 spawn). A opção C exige um serviço sempre ativo e não se justifica para um dispositivo único.
- **Custo/consequência:** +1 arquivo +1 script de verificação + disciplina de limpeza; risco de lock órfão (mitigado pelo critério de pid morto >30 min). B não substitui o protocolo: evita a colisão mesmo quando o mailbox não é lido.
- **Reversível?** sim — remover o arquivo e o script; a regra atual continua válida.
- **Fonte:** Relato do dono no mailbox (entradas `[PROCESSO]` de 08/12); Trecho 6 do plano (`docs/PLANO_MELHORIA_HOME.pdf`, cap. 14.3); decisão **D-03** do plano (cap. 17).

---

## D-PROCESS-04 — Conflito de edição não-postado: reconciliar na direção do estado DEVICE_VALIDATED (08/12/2026)
- **Contexto:** Em 08/12/2026 ~02:0x, enquanto a sessão [Vibe] executava CRISP-UI em `HomeSurface.java` (escopo postado no mailbox às 02:0x), uma edição paralela NÃO postada substituiu o sistema de véus adaptativo UI-002 (`probeBands()` + campos bandMin/bandMax/bandPaper + 8 helpers de tinta) por um veil fixo (`initBandVeil`, sempre cinema), **mantendo os call sites** `ink()/inkMuted()/midPaper()/dockPaper()/dockInk()/dockMuted()` — a árvore parou de compilar (`cannot find symbol`, ~15 erros). O estado validado (APK b98ac955, DEVICE_VALIDATED + VISUALLY_CONFIRMED pelo dono) continha o probe; o refactor não tinha escada nem entrada no mailbox.
- **Decisão:** Reconciliar na direção do **estado DEVICE_VALIDATED**: restaurar campos + `probeBands()` + `bandOf()` + `lumOf()` + helpers de tinta do `.bak-REMCARD-20261208` (script `tmp/reconcile_veil.py`, 7 blocos com count exato), preservando REMCARD + CRISP. NÃO completar o refactor alheio (mataria o modo papel = regressão de contraste UI-002 sem decisão do dono).
- **Motivo:** Único estado com escada completa e aprovação visual do dono; refactor sem escopo postado não pode prevalecer sobre estado validado; a árvore precisa compilar para entregar a ordem vigente do dono (CRISP).
- **Aplicação:** Quem retomar o refactor de veil/tinta deve partir do arquivo reconciliado (helpers de volta; `buildVeil(v, paper, ...)` intacto) e postar escopo ANTES de editar; colisão de lock (`HomeSurface` era da sessão [Vibe]) registrada em `docs/RESPOSTAS_AGENTES.md`.
- **Reversão:** `diff ui/HomeSurface.java ui/HomeSurface.java.bak-CRISP-20261208` mostra exatamente CRISP+RECON; para voltar ao refactor não-postado, os blocos estão em `tmp/reconcile_veil.py` (invertível) — mas exigiria também reescrever os call sites do rail/wifi/dock.
- **Fonte:** Build quebrado 08/12/2026 02:1x; reconciliação verificada com build+134 testes+lint e validada na TV (APK 1c972d54).

---

## D-PROCESS-01 — 1 tarefa de device = 1 spawn; confirmar entrega antes de respawn (07/12/2026)
- **Contexto:** Em 07/12/2026, spawnizei `tester-fallback-2` para uma tarefa de device (deu "modelo indisponível"); sem confirmar, spawnizei `tester-fallback-3` para a MESMA tarefa. A sessão do fallback-2 **sobreviveu e COMPLETOU** → dois agentes meus instalaram/teclaram/logcat na mesma TV simultaneamente, cada um tomando o outro por intruso. Resultado: interferência física, UI determinística BLOCKED, evidência corrompida.
- **Decisão:** **1 tarefa de device = 1 spawn único**. Antes de respawnar qualquer agente de device, **confirmar se a sessão anterior já entregou** (resultado em `docs/RESPOSTAS_AGENTES.md`).
- **Motivo:** Evitar interferência física real no hardware único (TV), corrupção de evidência (logcat/screenshot mistos), e gasto duplicado de cota.
- **Aplicação:** Obrigatória para `tester`, `tester-fallback-*`, `vision`, `vision-fallback-*` em tarefas que usam `tools.dev.tv.sh` / adb / screencap / logcat.
- **Reversão:** Não se aplica — é regra de processo, não de código.
- **Fonte:** Incidente real em 07/12/2026 (Lote 4 deste handoff).

---

## D-PROCESS-02 — Cota free esgotada: supervisor assume implementações pontuais; registrar no mailbox (07/12/2026)
- **Contexto:** Em 07/12/2026, a cota diária dos modelos free (`opencode/deepseek-v4.1-flash-free`, `kilo/baidu/ernie-5.5-flash-preview:free`, etc.) esgotou em múltiplos horários. Agentes caíram ("modelo indisponível") e se recuperaram depois. O supervisor (`nemotron-ultra`) assumiu implementações pontuais para não travar a entrega.
- **Decisão:** Quando a cota free esgotar e agentes caírem, o **supervisor implementa direto** (sem delegar) e **registra no `docs/RESPOSTAS_AGENTES.md`** o que fez, em qual arquivo, e por que não delegou.
- **Motivo:** Manter fluxo de entrega sem depender de cota de terceiros; rastreabilidade total do que foi feito "à mão" pelo supervisor.
- **Arquivos afetados:** Quaisquer que o supervisor edite durante queda de cota (ex.: `HomeActivity.java`, `RemoteCommandServer.java`, `WeatherRepository.java` em 07/12).
- **Riscos/mitigação:** Supervisor não tem validação automática de device → exigir que tester/vision validem depois que a cota voltar; registrar no handoff como "supervisor implementou, tester validou depois".
- **Fonte:** Quedas de cota em 07/12/2026 (múltiplos horários).

---

## D-PROCESS-03 — WIP alheio quebra suíte conjunta: isolar compile com assembleDebug (07/12/2026)
- **Contexto:** Em 07/12/2026 ~15:1x, `testDebugUnitTest` falhou porque `com.philco.dynbar.assistant.ApiKeyStore` (WIP de outro ator, stub com testes quebrados) não compila. Meu código (clima/remote/speakers) **não depende** dos testes alheios.
- **Decisão:** Quando WIP de outro ator quebra `testDebugUnitTest` conjunto, **buildar só `assembleDebug`** (meu compile não depende dos testes alheios). Não tocar no código alheio; não "consertar" testes de outro dono.
- **Motivo:** Preservar isolamento de responsabilidades; não assumir dívida técnica de outro ator; manter velocidade de entrega do próprio escopo.
- **Aplicação:** Sempre que `testDebugUnitTest` falhar por código **não meu** (verificar com `grep`/`git diff` antes de agir).
- **Fonte:** Build falhou às 15:1x por `ApiKeyStore` alheio; contornado com `assembleDebug` isolado.

---

## D-PROCESS-04 — Método padrão: extrair HTML/JS servido + testar puro em node + provar identidade byte a byte (07/12/2026)
- **Contexto:** No Lote 3 (Speakers), a página HTML/JS é servida pela TV (`RemoteCommandServer.java` → `page()`). Para testar o núcleo de sincronização (JS puro) sem depender de navegador/celular, extraí a página servida e testei em node.
- **Decisão:** Para qualquer lógica servida via HTTP pela TV (HTML/JS/JSON):
  1. **Extrair a página servida** no device (`_evidence/extract-page.js` via adb shell `cat /proc/.../fd/...` ou `curl` local) — prova que o que roda na TV é o que testamos.
  2. **Testar funções puras em node** (v24 no host) — `pure-sync.test.js` + `harness.js` (63/63 PASS).
  3. **Provar identidade byte a byte** entre página servida e fonte (`diff <(curl -s http://tv:8766/) source/.../RemoteCommandServer.java` via script) — garante que não há drift entre fonte e device.
- **Motivo:** Elimina "funciona no meu navegador mas não na TV"; testa a lógica real que roda no device; evidência inegável para reviewer.
- **Arquivos de evidência:** `_evidence/extract-page.js`, `_evidence/js-tests/pure-sync.test.js`, `_evidence/js-tests/harness.js`, `_evidence/virtual-speaker-*.txt`.
- **Fonte:** Lote 3 de 07/12/2026 (Speakers modo auto).

---

## D-AI-04 — Etapa de API do Assistente IA ADIADA por ordem do dono; a frente segue 100% local, com a chave apenas GUARDADA (07/12/2026)
- **Contexto:** o PDF "Plano do Assistente IA na Dynamic Bar" estruturou a entrega em torno de um provedor de IA real (Groq Free / OpenRouter `:free`), com spike de provedor, handshake TLS na API 19, cliente HTTP com `Bearer`, e piloto na TV com falhas induzidas. O dono mandou, em 07/12/2026: *"pular essa etapa de api e continuar o resto, sem erros, melhore"*. A etapa de API está, portanto, **adiada por ordem do dono** — não por falha técnica.
- **Decisão:** a frente continua **sem nenhuma chamada de rede de IA**. Concretamente: (a) o **S1** (spike de provedor/modelo) e o **S2** (handshake TLS na pilha API 19) ficam **ADIADOS**; (b) o **S6** (cliente de IA) e o **S7** (piloto de IA na TV) ficam **ADIADOS**; (c) **não** existe `assistant/AssistantAiClient.java` nesta frente; (d) as 10 categorias da folha do Assistente respondem **localmente**, montadas a partir dos fatos já disponíveis no device (hora, cidade/temperatura, manchete de `DEFAULT_NEWS`, feriado calculado, faixa em reprodução); (e) a chave do provedor passa a ser **guardada** (digitada ou importada) para a frente de API futura — **não é consumida** por rede em nenhuma hipótese agora.
- **Consequência sobre `D-AI-03`:** `D-AI-03` (Groq Free provisório, modelos `gpt-oss-120b`/`gpt-oss-20b`) fica **suspensa e não ratificada**. Não é decisão de provedor: é default de uma frente adiada. **Não tratar Groq/OpenRouter como fato** — IDs de modelo, cotas e nomes de plano continuam voláteis e sem medição.
- **Motivo:** o pedido é explícito e a etapa de API é a única parte do plano que depende de credencial externa, cota de terceiro e estado de rede — exatamente o que "pular" remove. Todo o resto do plano (chave, importação de arquivo, feriados, prompts, foco D-pad, build/install/rollback/handoff) é executável **offline** e não depende de provedor.
- **O que fica `UNVERIFIED` (e precisa constar no handoff):** (i) IDs de modelo vigentes e cota da conta; (ii) latência real de resposta do modelo; (iii) se `Tls12SocketFactory` + Conscrypt fecham handshake com o endpoint de IA na API 19 (o clima **já** prova TLS 1.2 com Open-Meteo — `D-VISUAL-02` — mas endpoint de IA é outro); (iv) formato da resposta (`choices[0].message.content`), `Bearer`, teto de corpo, timeout, tratamento de 401/429 e cache de modelo; (v) qualquer critério do PDF que dependa de resposta remota (C1/C2/C6).
- **Riscos/mitigação:** (a) o critério de aceite 4 do PDF ("degrada para fallback com sem-chave, sem-rede, 401, 429") deixa de existir como cenário de degradação — **a degradação vira o comportamento único**, e isso está reescrito no §3 do plano; (b) guardar uma chave que nada consome pode parecer功能 morta ⇒ a UI deve declarar que a chave fica salva para a frente de IA; (c) risco de alguém "completar" a etapa por conta própria durante a S9 ⇒ o item está na lista de "o que NÃO fazer" do plano.
- **Reversão:** trivial e isolada — quando a frente de API voltar, ela entra como sessões novas (spike → handshake → cliente → piloto) **antes** de qualquer wiring; o plano `docs/superpowers/plans/2026-12-07-assistente-ia-dynamic-bar.md` já reserva os IDs S1/S2/S6/S7 para ela, sem renumerar o resto.
- **Fonte:** mensagem do dono (07/12/2026) + revisão do plano de 07/12/2026 (S1/S2/S6/S7 marcados ADIADOS, §3 critério 4 substituído). **Sem medição nova** — é decisão de escopo, não de técnica.

---

## D-AI-01 — Assistente IA vai no módulo ATIVO (`philco-ultra-home`), não no legado `enabled=false`; o PDF aponta o alvo errado (07/12/2026)
- **Contexto:** o PDF "Plano do Assistente IA na Dynamic Bar" declara como base `C:/PhilcoOS/source/philco-home` e cita 7 âncoras `arquivo:linha` (Apêndice A). Conferi os 7: **todos existem e batem** — em `source/philco-home/src/com/philco/ultra777/home/` (`AuroraDynamicBarView.java:39,41-65,1415-1428`; `MainActivity.java:113,2803,3031,3210`; `remote/RemoteCommandServer.java:49,737,833,902`; `AndroidManifest.xml:4-5,18-19,32,52,55`). Mas `source/philco-home/AndroidManifest.xml:98` traz `android:enabled="false"` na `.MainActivity`: o alvo do PDF **não abre**. O módulo ativo é `source/philco-ultra-home` (`com.philco.dynbar`, `versionCode 24` em `app/build.gradle:10`; o manifest do ativo **não** tem `versionCode`).
- **Evidência no device (192.168.0.71, 07/12):** `dumpsys activity` → `mHomeProcess: ProcessRecord{… com.philco.dynbar}` e `mResumedActivity: com.philco.dynbar/.HomeActivity`; `mCurrentFocus = com.philco.dynbar/com.philco.dynbar.HomeActivity`. `dumpsys package` → `data/app/com.philco.dynbar-2.apk` **versionCode=24**, mais um `system/app/PhilcoUltra777.apk` **versionCode=13** do mesmo pacote; `com.philco.ultra777.home` está instalado (**v777** instalado, manifest da árvore diz 7778 ⇒ APK instalado do legado é mais velho que o fonte), declara HOME, **mas está DESABILITADO** (`pm list packages -d` o lista; `dumpsys` `enabled=2`), enquanto `com.philco.dynbar` é o **único pacote Philco habilitado** (`pm list packages -e`).
- **Decisão:** implementar o Assistente IA em `source/philco-ultra-home` (`com.philco.dynbar`), traduzindo os contratos do PDF para o que existe lá: `DynamicBarView.OnBarChangeListener` (`:55`) no lugar de `AuroraDynamicBarView.Listener`; `ui/Actions` (próximo id livre **58**) + `ui/Overlays` (`QUICK_ROWS`/`POWER_ROWS`/`chain`) no lugar das ações 30-33 da folha legada; `weather/WeatherRepository:213-228` + `Tls12SocketFactory` no lugar de `readHttps`; `app/build.gradle:10` para versionCode.
- **Não fazer:** editar `source/philco-home`; reativar `.MainActivity` do legado; tratar o legado como produto.
- **Motivo:** o PDF está correto sobre *como* fazer, e errado sobre *onde*. Implementar no legado produziria código que não aparece na TV.
- **Riscos/mitigação:** (a) a folha do Assistente **não existe** no ativo ⇒ o PDF subestima escopo na parte que chama de "modificar"; criar `Overlays.ASSISTANT` faz parte do trabalho, não é ajuste; (b) `OnBarChangeListener` tem **2** implementadores no ativo (`HomeActivity.java:69`, `DemoActivity.java:66`) — o PDF manda "confirmar um único implementador" e essa premissa é falsa nos dois módulos; (c) atualização OTA do pacote de sistema v13 pode competir com o v24 em `/data` — não mexer.
- **Reversão:** se o dono decidir reativar o legado, esta decisão cai e exige reverter `enabled="false"` + reinstalar + retestar foco; nada aqui impede.
- **Fonte:** leitura do PDF (`_evidence/pdf-plano-ia-20261207/plano.txt` §Apêndice A, §14) + `dumpsys` no device + `git status` (árvore suja preservada, sem commit).

---

## D-AI-02 — Campo da chave = `EditText` mascarado com o IME ativo; campo Canvas (`Overlays.SEARCH`) descartado por não digitar `gsk_…` (07/12/2026)
- **Contexto:** o PDF exige chave digitável na TV "pelo PhilcoQwertyIme" com máscara de senha (Tarefa 2, C2/C7). Existiam duas rotas no ativo: (a) `EditText` + IME, padrão já usado em `media/MusicActivity.java:1530-1558`; (b) campo desenhado no Canvas, padrão `ui/Overlays.java` `SEARCH`.
- **Medição que decidiu:** o `SEARCH` do Canvas filtra `Character.isLetterOrDigit(c)` (`Overlays.java:363-367`) e seu grid tem 26 letras (`:107`) — não digita `_`, `-` nem a mistura de caixa de uma chave `gsk_…`. Já o teclado próprio tem duas páginas (`QwertyKeyboardView.java:38,58,75` — `PAGE_ABC` e `PAGE_123`) e commita texto por `InputConnection` (`PhilcoQwertyIme.java:24-26`). Mesmo a rota (a) exige um alvo editável: sem `EditText` o `InputMethodService` não tem onde commitar.
- **Estado medido no aparelho:** IMEs habilitados = `com.android.inputmethod.latin/.LatinIME` **e** `com.philco.dynbar/.ime.PhilcoQwertyIme`; IME **padrão = LatinIME** (`settings get secure default_input_method`). Ou seja: o critério do PDF ("digitar pelo PhilcoQwertyIme") **não é** o estado atual da TV.
- **Decisão:** campo = `EditText` `setSingleLine(true)` + `setInputType(TYPE_CLASS_TEXT | TYPE_TEXT_VARIATION_PASSWORD)`, aberto por `InputMethodManager.showSoftInput`; salvar vazio limpa a chave e o cache de modelo; o campo **funciona com o IME ativo**, e trocar o IME padrão do aparelho **não** faz parte desta frente. A rota principal do dono continua sendo o `philco_key.txt` pela Central Remota (Tarefa 3).
- **Motivo:** é a única rota do ativo que digita o alfabeto completo de uma chave, já existe no repo e é reversível sem tocar em teclado ou em serviço.
- **Riscos/mitigação:** (a) o critério C2 do PDF precisa ser reescrito como "digitar com o IME ativo" — registrar isso na validação, não fingir que o PhilcoQwertyIme foi usado; (b) `EditText` em diálogo pode roubar foco do D-pad ⇒ devolver foco ao fechar (armadilha já paga: `setVisibility` em pai com filho focado derruba foco); (c) máscara não é criptografia — a chave fica em `SharedPreferences` privado, como no PDF.
- **Reversão:** trocar por campo Canvas exige estender o grid para dígitos e `_` e mascarar no `onDraw`; fica registrado como rejeitado, não como impossível.
- **Fonte:** `Overlays.java`, `QwertyKeyboardView.java`, `PhilcoQwertyIme.java`, `MusicActivity.java` + `ime list -s` / `settings get secure default_input_method` no device.

---

## D-AI-03 — Provedor padrão PROVISÓRIO: Groq Free (`gpt-oss-120b` × `gpt-oss-20b`); só vale depois do spike com números (07/12/2026)
- **Status:** **provisória e bloqueante.** Não é decisão fechada: é o default que o spike do S1 confirma ou derruba.
- **Contexto:** o PDF (§5, §15.1 P1/P2, Apêndice D) fixa Groq Free como padrão e OpenRouter `:free` como alternativa, com as candidatas `gpt-oss-120b` e `gpt-oss-20b`, e proíbe escrever código antes do spike. IDs de modelo, cotas e nomes de plano são voláteis (o próprio Apêndice D manda reconfirmar no dia).
- **Decisão (provisória):** default = Groq Free (compatível OpenAI); fallback = OpenRouter `:free`; ordem final entre 120b e 20b definida por latência/cota medidas em **3 repetições × 2 modelos**, registradas em `_evidence/ai-spike-<data>/spike.md`.
- **Critério de ratificação (S1/S2):** 3 chamadas por modelo com status HTTP e latência; cotas da conta conferidas no console; ID vigente confirmado; e handshake TLS 1.2 provado na pilha do device (`Tls12SocketFactory` + Conscrypt, ver D-VISUAL-02) antes de integrar.
- **Se falhar:** cota/ID errado ⇒ OpenRouter `:free`; TLS não fecha na API 19 ⇒ a frente **para** no spike (o PDF é explícito) e o Assistente fica no modo local.
- **Não fazer:** escolher modelo por reputação; colar a chave em evidência, doc ou log; adicionar SDK de IA.
- **Reversão:** trivial — provedor e modelos vivem em constantes de um único arquivo (`assistant/AssistantAiClient.java`, ainda não criado).
- **Fonte:** PDF §5, §15.1, Apêndice D. **Sem medição ainda** — por isso o status é provisório.

---

## D-VISUAL-02 — TLS 1.2 no device: Conscrypt puro (sem wrapper de protocolos); provedor de clima NUNCA tinha funcionado no legado (07/12/2026)
- **Contexto:** Fase B (clima real) exigiu HTTPS no KitKat. O porte fiel do `Tls12SocketFactory` do legado falhou no device ("No enabled protocols"); TLSv1.2 da plataforma também ("handshake failure" — Cloudflare/Open-Meteo rejeita as cifras do OpenSSL do KitKat).
- **Decisão:** `SSLContext.getInstance("TLSv1.2", Conscrypt.newProvider())` usado DIRETO como SSLSocketFactory da conexão, sem wrapper/`setEnabledProtocols` (os sockets do Conscrypt já negociam TLSv1.2 com cifras modernas). Trust manager preservado: sistema + roots pinados ISRG X1/DigiCert G2. Resultado: `clima ok: Joinville 22° Nublado`.
- **Reversão:** voltar ao wrapper legado (não funciona neste device) — evidência em `_evidence/visual-b-build2/build3-20261207.txt`.

---

## D-VISUAL-01 — Pacote Visual: Google Sans Flex (OFL) no lugar da Sans proprietária; Material Symbols por codepoint PUA; subset de 51 glifos; cabeçalho da folha deferido à Fase E; abiFilters armeabi-v7a (07/12 2026)
- **Contexto:** dono pediu fontes "da samsung" e visual "top"; design aprovado (`docs/superpowers/specs/2026-12-07-visual-pack-design.md`) com revisão de 2 arquitetos + 2 revisores. API 19 estrita, Java 7, ~512 MB, zero alocação em onDraw.
- **Decisão:**
  1. **Google Sans Flex (OFL) instanciada em 400/500** em vez da Google Sans clássica (proprietária) — `assets/fonts/GoogleSansFlex-400.ttf`/`-500.ttf` (129 KB cada).
  2. **Material Symbols por codepoint PUA** (U+E000+), não ligaduras — GSUB/ligadura não funciona na API 19; SvgIcons (Path) segue base, Material entra como complemento.
  3. **Subset de 51 glifos** (9.536 B) via fonttools (`_evidence/fontprep.py`, mapa `_evidence/material-symbols-map.json`); o variable de 10,7 MB foi descartado.
  4. **Cabeçalho da folha deferido à Fase E** — glifo `sheetIcon()` sobrepondo conteúdo (MÉDIA do revisor); `sheetIcon()` fica reservado (mapa dos 12 modos) e o desenho no cabeçalho foi removido; Fase E redesenha as folhas com banda de cabeçalho.
  5. **`abiFilters "armeabi-v7a"`** no `defaultConfig` — sem isso o APK empacotava 4 ABIs nativas (~8,1 MB); `Tls12SocketFactory.getInstance` **public** (revisor pegou package-private que quebraria `weather/` em subpacote na Fase B).
- **Motivo:** licença OFL permite distribuição; PUA é a única forma de ícone vetorial por fonte no KitKat; subset mantém o APK leve; deferir o cabeçalho evita regressão visual sem redesenho; abiFilters respeita a ABI única do device.
- **Arquivos:** `app/build.gradle`, `Tls12SocketFactory.java` (novo), `res/raw/{isrg_root_x1,digicert_global_root_g2}.pem` (novos), `assets/fonts/*` (novos), `ui/Theme.java`, `ui/Icons.java` (novo), `ui/Overlays.java`, `HomeActivity.java`, `DynamicBarView.java`, docs.
- **Riscos/mitigação:** (a) cadeia VL degradada → `VISUALLY_CONFIRMED` adiado (prova = pixel-diff); (b) versionCode 19 é bump concorrente — não normalizar; (c) árvore suja compartilhada — commit só por ordem do dono, separando arquivos; (d) APK 3,53 MB < ~8 MB (anti-goal) — monitorar nas fases C/D.
- **Fonte:** mensagem do dono (autorização total) + design spec 2026-12-07 + reviews F0/Fase A.

## D-EQ-03/04 — curvas v2 do dono como direção oficial; AVL via setAutoVolume (API medida); sonda INSPECT vira inventário da API Realtek (06/12 2026)
- **Contexto:** análise do dono apontou defeitos nas curvas v1 (18 kHz inaudível, agudo estridente, 100 Hz sem headroom, sibilância na voz); perguntou por AVL, root e JamesDSP.
- **Opções:** A) manter curvas v1; B) adotar curvas do dono como direção; C) medir com ruído rosa antes.
- **Escolha:** B imediato (reversível em 1 OK via preset Neutro; `SOUND_TUNING_VERSION` re-aplica sozinho), C fica para o dono (posição de escuta não é reproduzível por agente). AVL: o nome na Realtek é **AutoVolume** (não há "AVL" no dex); `setAutoVolume(boolean)` medido no device → toggle real, não botão falso. Root confirmado → JamesDSP legado é viável, mas /system só com ordem expressa + backup (regra crítica).
- **Custo/consequência:** INSPECT agora loga ~1036 métodos (uma vez por broadcast, custo desprezível); lista em `.tmp-adb/tvmanager_api.txt` vira referência para futuros controles (BassBoost, TSB, DistortionControl, SubWoof, VolumeOffset).
- **Reversível?** sim — curvas v1 no histórico do arquivo; AVL desliga com o mesmo toggle.
- **Fonte:** mensagem do dono (análise EQ) 06/12; AGENTS.md regra de /system.

## D-NAV-FIX-03 — ciclo dos 12 modos na recolhida, "Energia" no QUICK, remoção de casos mortos, backIndex e regra anti-laudo-VL-fabricado (06/12 2026)
- **Contexto:** features inacessíveis na barra recolhida/Painel Rápido; BACK de overlay não voltava à linha de origem; `HomeActivity.onAction` com 9 casos mortos; incidente em que agente vision text-only fabricou laudo visual.
- **Decisão:**
  1. **Ciclo dos 12 modos** na recolhida (◀▶) via `MODE_COUNT`, mutuamente exclusivo do caminho expandido (bump/volume/fonte/brilho intactos).
  2. **"Energia" no QUICK** (overlay POWER destravado; QUICK 10 linhas, passo 44, sem sobrepor rodapé).
  3. **9 casos mortos removidos** de `onAction` (sem órfãos).
  4. **backIndex:** BACK do overlay volta à linha de origem (ex.: Energia 8), não reseta p/ 0.
  5. **Regra anti-laudo-VL:** cruzar todo laudo de agente vision com evidência textual (strings do APK / pixel-diff) antes de aceitar VISUALLY_CONFIRMED; laudo VL só vale com modelo VL nativo.
- **Motivo:** destravar o que o dono não alcançava sem inventar UI; `MODE_COUNT` evita hardcode; backIndex preserva contexto; regra de evidência evita claims visuais falsos.
- **Arquivos:** `HomeActivity.java`, `DynamicBarView.java`, `ui/Overlays.java`, `app/build.gradle`, docs.
- **Riscos/mitigação:** (a) borda de 2 s (bump+recolhida+◀▶ troca modo) aceita; (b) `pctVal+"%"` pré-existente por frame; (c) `/system` v13 vs `/data` v15 — reboot pode reverter; (d) cadeia VL degradada — VISUALLY_CONFIRMED adiado.

## D-NAV-FIX-01 — limpeza de apps por desinstalação (método do dono) e D3 delegada ao framework (nextFocusDownId) (06/12 2026)
- **Contexto:** dono pediu "otimize... deixe só o necessário" (limpeza de apps) e "arrume a navegabilidade da dynbar"; a barra precisava de semântica D-pad correta na API 19.
- **Decisões:**
  1. **Limpeza por desinstalação** (método escolhido pelo dono): third-party 140 → 9; keep-set Kodi/VLC/SmartTube/TotalCommander/Retroarch/Limelight/SkyTube/Amaze/Lightning. 3 apps de sistema protegidos não desinstaláveis → desabilitados.
  2. **D3 delegada ao framework** (`nextFocusDownId`): recolhida ▼ expande; expandida ▼ desce — aprovado pelos 2 revisores (APROVADO COM RESSALVAS, só BAIXAs).
  3. **D1 idle focável** mantida (COMPILED/OFFLINE_VALIDATED); validação no device adiada por exigir 5 min de repouso.
- **Motivo:** preservar apps úteis e remover o supérfluo sem tocar `/system`; usar o encadeamento nativo de foco é a forma confiável no KitKat (armadilha já paga: `dispatchKeyEvent` sintético não navega).
- **Arquivos:** `HomeActivity.java`, `DynamicBarView.java`, `ui/Overlays.java`, `app/build.gradle`, docs.
- **Riscos/mitigação:** (a) `/system` v13 vs `/data` v14 — reboot pode reverter (regra SYSAPP-FIX-01); (b) 3 apps protegidos ficam desabilitados (reversível); (c) árvore suja com WIP alheio — commit só por ordem do dono, separando arquivos.

## D-PERF-PORT-01 — "Modo desempenho" portado com playback próprio, idle 30 s e perf OFF por default (06/12 2026)
- **Contexto:** o launcher legado (`source/philco-home`, `MainActivity.performance_mode`) atrasa news/info/playback (base×4, piso 60 s) para poupar CPU/RAM; o dono pediu o mesmo recurso na Home oficial `source/philco-ultra-home` (`com.philco.dynbar`), API 19/512 MB.
- **Decisões:**
  1. **Playback com `playbackDelay` próprio (4 s / 1 s)** em vez do ×4 com piso 60 s — preserva progresso visível na barra; **diverge do legado de propósito** (o legado aplicaria 60 s de piso e travaria o progresso).
  2. **Idle screen mantém `updateIdleContent()` a 30 s** mesmo em modo desempenho — só a `syncBarInfo` pesada é suprimida; economiza sem congelar relógio/data/clima do repouso.
  3. **Perf OFF por default**; persistência em `philco_ultra_home/performance_mode`; **sem BootReceiver** (home/IME = config do dispositivo, não forçados por boot).
  4. **PREFS ganhou 6ª linha** ("Modo desempenho", índice 4; Repouso passa a 5); `y=150+i*62` sem sobreposição (validado visualmente).
  5. **Simplificações pós-review aplicadas** (constantes `PREF_*`, `infoDelay` hoisted, ternário→delay puro) — **zero mudança comportamental**.
  6. **Base commitada em `c0f35ab`** por outra sessão (checkpoint autorizado pelo dono); apenas as 3 micro-simplificações pós-review seguem não commitadas — commit somente com ordem expressa do dono.
- **Motivo:** manter API 19, baixo custo e progresso de mídia visível; reaproveitar o `PerformanceMode` já existente em vez de duplicar lógica; não forçar HOME/IME no boot evita reboot loops e preserva recuperação.
- **Arquivos:** `PerformanceMode.java` (novo), `PerformanceModeTest.java` (novo), `HomeActivity.java`, `DynamicBarView.java`, `ui/Overlays.java`, docs.
- **Riscos/mitigação:** (a) divergência do legado no playback é intencional — documentada; (b) árvore sob edição concorrente (AGY) — reler antes de editar; (c) reboot reseta IME (histórico) — reconferir.

## D-AURORA-HUB-01 — TV Hub do Ambiente com dados reais e sem mocks; OK nos sliders = nudge (06/12 2026)
- **Contexto:** condição 2 do dono (zero mocks) para o porte do `aurora.html`; o TV Hub precisava de entradas de TV, volume, brilho e Central Remota sem inventar estado.
- **Opções:** A) renderizar entradas/estados fixos ("Neon Horizon", "AO VIVO") como no esboço HTML; B) ler tudo de `TvInputController`/`WifiManager`/`RemoteCommandService` e mostrar estado honesto quando o firmware não informa.
- **Escolha:** B — cards usam `TvInputController.NAMES`, badge "Ativa" só quando `readActiveIndex() >= 0`, senão "—" + aviso "Firmware não informou a entrada ativa"; USB mostra "via app de mídia" (o firmware não tem ID de fonte USB); remota reflete `RemoteCommandService.isActive()`.
- **Custo/consequência:** `host.activeInput()` é consultado a cada draw do overlay (binder leve via `Settings.System` + reflexão só no fallback) — aceitável porque o overlay só redesenha em evento de tecla; mesmo padrão de `host.volumePercent()` no Painel rápido.
- **Semântica de OK:** volume/brilho = nudge (+1 passo / +0.1), igual ao Painel rápido; OK na remota alterna o serviço; OK em entrada chama `TvInputController.switchTo` (real, com fallback ao seletor OEM).
- **Contrato preservado:** `HomeSurface.setActiveInput`/`refreshDate` re-adicionados (change-guarded) porque código do AGY os chama; `refreshDate` delega a `refreshClock` (relógio e data atualizam juntos no TIME_TICK).
- **Reversível?** sim — nada commitado; base `bda8b7c`.
- **Fonte:** ordem do dono 06/12 (aurora.html com 4 condições); esboço `prototypes/home-esboco-aurora/aurora.html`.

## PHILCOOS-AERIAL-01 — port Qwen integrado ao módulo oficial, não em projeto autônomo (06/12 2026)
- **Contexto:** o dono pediu para continuar/melhorar o redesign da Home; o port Java do Qwen estava solto em Downloads (`com.philcoos.ultra777.home`) e não compunha com o módulo ativo `com.philco.dynbar`.
- **Opções:** A) criar projeto Gradle autônomo em `redesign home`; B) integrar as partes úteis ao `source/philco-ultra-home` (HEAD `bda8b7c`), preservando o WIP.
- **Escolha:** B, porque o módulo oficial já tem Dynamic Bar, mídia/controles remotos, IME, repouso e catálogo; um projeto paralelo duplicaria tudo e não seria a Home da TV. O HTML fica como referência visual.
- **Custo/consequência:** `AerialWallpapers` (5 papéis 640×360 RGB_565, scrims baked) substitui o `makeWall` do `HomeSurface`; `drawBackdrop` cai para 1 passada; `pendingRecycle` evita reciclar bitmap no draw; receivers de tempo/conectividade/pacotes e `PerformanceMode` entram no ciclo existente.
- **Reversível?** sim — WIP não commitado; HEAD `bda8b7c` recupera o estado anterior.
- **Fonte:** relatório do agente executor + validação AGY em 06/12 11:01–11:03 (build 33 testes, APK `ABA2…EF627`, 0 FATAL/ANR, vision TV→HDMI 1).

---
## DYNBAR-MISSION-02 — Preferências leves, repouso nativo, catálogo sem MATCH_DEFAULT_ONLY e apps oficiais (06/12 2026)
- **Contexto:** Home API 19/512 MB já sem mocks; faltavam controles do dono, proteção de tela, acesso ao diagnóstico e apps de mídia/arquivos.
- **Decisões:**
  1. **Preferências em `SharedPreferences`:** `volume_step` (1–3), `reduce_motion`, `idle_minutes` (0/5/10/15). A barra aceita `setReduceMotion` com override explícito; não foi criado banco, DI ou dependência.
  2. **Repouso:** `IdleView` Canvas puro, com Paints/Typefaces/Shader de campo e nenhuma alocação no `onDraw`; o timer vive no `Handler` da Activity, não na View. 5 min por padrão e qualquer tecla restaura Home/barra.
  3. **Diagnóstico:** reaproveita `DiagnosticsPanel.show(Activity)` já existente; entrada pelo Painel Rápido, sem duplicar coleta nem rodar em background periódico.
  4. **Catálogo:** `queryIntentActivities(..., 0)` porque `MATCH_DEFAULT_ONLY` excluía Kodi/VLC/TC (declaram `CATEGORY_LAUNCHER` sem `CATEGORY_DEFAULT`). A lista continua limitada por `CATEGORY_LAUNCHER`/`LEANBACK_LAUNCHER` e deduplicada por pacote.
  5. **Apps leves:** somente APKs oficiais (Kodi mirror oficial; VLC VideoLAN com `.sha256`; TC no repositório F-Droid oficial do autor). Conferir SHA-256, `apksigner`, `minSdk`, ABI e PSS antes/depois; sem GMS, root ou escrita em `/system`.
  6. **Fixados:** preservar a seleção original e acrescentar Kodi/VLC; Total Commander fica em “Ver todos”. Gravar `pins` + `pins_order` com classes completas, porque `AppEntry.key` usa `pkg/classe` absoluta.
- **Motivo:** manter API 19, baixo custo e comportamento previsível; o catálogo antigo escondia launchers válidos e a seleção automática fixava apps de sistema pouco úteis.
- **Arquivos:** `HomeActivity.java`, `DynamicBarView.java`, `ui/Overlays.java`, `ui/AppCatalog.java`, `ui/IdleView.java` (novo), docs.
- **Riscos:** `screencap` KitKat não captura a superfície nativa do Kodi; VLC `targetSdk 36` abriu em API 19, mas DRM/vídeo não foi testado; Total Commander 3.62d depende de aceite de privacidade; 61,9 MB + 48,0 MB reduziram `/data` livre de 2,3 GB para 1,9 GB.

---
## DYNBAR-MISSION-01 — fonte Realtek por reflexão, remoto opt-in e remoção de mocks (06/12 2026)
- **Contexto:** Home `com.philco.dynbar` em API 19/512 MB; barra ainda tinha defaults fictícios (`Neon Horizon`, `férias_2026.zip`, `Pixel 8`, `120 Hz · VRR`, clima/notícias fixos) e a Central Remota subia HTTP 8766 em todo `onCreate`.
- **Decisões:**
  1. **Entrada Realtek:** `TvInputController` usa `getSystemService("tv")` + `setSource(Integer)` por reflexão (TV=27, HDMI1=18, HDMI2=17, AV=5), persiste `PlayingSource`, emite `com.realtek.TVSignalAlarm.SourceChange` e abre `com.tsb.tv/.Tv_strategy`; falha cai em `com.hikeen.xymenu/.SourceMenu`. O retorno booleano de `setSource` é ignorado como confirmação; vale `PlayingSource`/`getCurLiveSource`.
  2. **Central Remota opt-in:** removido `startService(RemoteCommandService)` do `onCreate`; usuário liga/desliga pelo chip `Central Remota` ou Painel Rápido. A barra lê `isActive/getPin/getAddress` reais.
  3. **Sem mocks:** `DynamicBarModel` usa `Nenhuma música` quando não há fila real; clima/notícias/jogo/transferência não têm provedor real e saíram dos atalhos de teclado do produto (continuam no núcleo/Demo para evolução). `applyInfo` atualiza sem fade para Wi-Fi/PIN não piscarem.
  4. **Ordem de fixados:** `pins_order` em `String` mantém a ordem, porque `StringSet` não garante ordem no Android.
  5. **UI:** anel da entrada ativa na Home, chip Central Remota e estado ativa/desligada no Painel Rápido; sem novos bitmaps/blur ou alocação em `onDraw`.
- **Arquivos:** `TvInputController.java` (novo), `DynamicBarModel.java`, `DynamicBarView.java`, `HomeActivity.java`, `Actions.java`, `AppCatalog.java`, `HomeSurface.java`, `Overlays.java`, `DynamicBarModelTest.java` (novo).
- **Riscos:** `setSource` pode retornar `false` mesmo aplicando a fonte (firmware); reboot/transferência LAN não revalidados; modos sem provedor real não devem ser anunciados como prontos; legado de sistema segue instalado e desabilitado (`enabled=2`).

---
## PHILCOOS-HYDROGEN-01 — keystore único de debug + banner/leanback + remoção do label de data independente (06/12 2026)
- **Contexto:** TV Android 4.4.2/API 19, Home `com.philco.dynbar` ativa. HYDROGEN-01 (Tasks 1–5 + lintfix) precisava de assinatura reprodutível, manifesto de launcher válido e remoção do texto de data que aparecia fora da pílula central-direita. Base `824ad95097ee099153f2ddf48620a69857857d6b`, branch `pad/rev13-close-gaps`; árvore suja preservada, sem commit, sem código.
- **Decisao:** (1) **keystore único** `.toolchain/philco-dynbar-debug.keystore` (cópia de `tmp/android-home/debug.keystore`, SHA-256 `file0A018E25…C7EC`, cert `C7:74` = `c77410bd…0705a`) e `build.gradle` debug `v1=true`/`v2=false`; (2) `tmp/build-install.sh` e `.tmp-adb/init-ime-sign.gradle` canonizados (backups `.bak-HYDROGEN-01-20261206-000628`); (3) manifest `leanback required=false` + `LEANBACK_LAUNCHER` + `android:banner=@drawable/tv_banner`; (4) novo `res/drawable/tv_banner.xml` (261 B) cópia exata do legacy (SHA-256 `06AF3629…8425638`); (5) `HomeSurface` removeu **somente** o canto direito, mantendo `wallCache[5]` lazy 2.304.000 B/recycle; (6) `source/philco-home/` congelado sem diff.
- **Motivo:** assinatura v1 é o único esquema que o API 19 valida; `banner`/`LEANBACK_LAUNCHER` são exigidos para o launcher aparecer na tela inicial Android TV; o `UnusedAttribute` do `banner` (API 21) é benigno em minSdk 19 (só metadata, ignorado em runtime). O rótulo de data independente no canto superior direito era redundante — a data já vive na pílula da Dynamic Bar; removê-lo limpa a UI sem perder informação. `vision` confirmou canto superior direito vazio e data única contida na pílula.
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/CURRENT_STATE.md`, `docs/RESPOSTAS_AGENTES.md`; `source/philco-ultra-home/app/src/main/res/drawable/tv_banner.xml` (261 B); `source/philco-ultra-home/app/build.gradle` (debug signing). Evidencias: `output/logs/hydrogen-01-build-install-final-20261206-003446.log`, `output/logs/hydrogen-01-baseline-20261205-234534.log`, `output/captures/hydrogen-01/{home-compact,bar-clock-expanded}.png`.
- **Riscos/mitigacao:** (a) `banner` `UnusedAttribute` (API 21) ignorado em API 19 — benigno, registrado; (b) keystore de debug é **público**, não serve para release (release usa `.toolchain/philco-release.jks`); (c) HOME revertido por `pm disable-user` — reversível por `pm enable-user`; (d) GMS/Netflix não reabertos; (e) incerteza do `vision` é apenas histórico/componente, **não** geometria.

---

## PHILCOOS-CLEANUP-01 — remover 2 apps lixo com backup verificado; concorrência externa registrada, não presumida (05/12 2026)
- **Contexto:** TV Android 4.4.2/API 19, `/data` 2,2G livres, Home dynbar. Dois pacotes sem uso: `com.google.android.youtube` (stub 1.0, 10.322 B, UID de sistema) e `com.android.vending` (33.1.16-19, 27.613.741 B, nao funcional, 49 grants). Base `cee37f14`; HEAD final `74beda78` (commits externos de outros agentes; nenhum nosso).
- **Decisao:** remover **apenas** esses 2 alvos, com **backup previo obrigatorio** em `output/backup/apps-cleanup-20261205-230313/` e conferencia de SHA-256 local == device; sem `su`/root, sem escrita em `/system`/`/vendor`, sem abrir apps, sem outros alvos. Remocao/reinstalacao externa do dynbar observada no log e **registrada como concorrente**, nao atribuida aos nossos comandos.
- **Motivo:** o stub YouTube e lixo de fabrica com UID de sistema; a Play Store nao funciona (sem GMS/GSF, `AuthenticatorException`) e carrega 49 grants privilegiados. Backup com hash verificado permite reverter por reinstalacao manual. Escopo conservador evita remover apps que o dono usa (YouTube TV, Netflix, SmartTube, VLC/Limelight).
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/RESPOSTAS_AGENTES.md`. Evidencias: `output/logs/apps-cleanup-20261205-230313.log` (UTF-16LE, 932 linhas), `output/backup/apps-cleanup-20261205-230313/{com.google.android.youtube.apk,com.android.vending.apk}`. Nenhum codigo alterado.
- **Riscos/mitigacao:** (a) restauracao so por `adb install` manual dos backups — documentado; (b) assinaturas antigas inseguras — **nao recomendar restaurar**; (c) arvore/device sob edicao concorrente (dynbar removido e reinstalado por outro agente) — revalidar `pm path`/foco antes de agir; (d) nenhum outro app lixo removido — decisao do dono para etapa 2, sem presumir; (e) `Couldn't delete native library directory` no log e esperado, sem impacto.

---

## PHILCOOS-APPS-01 — Play Store so em user-space e agora DISABLED_USER; sem GMS/GSF; Netflix bloqueado por Widevine, nao por minSdk (05/12 2026)
- **Contexto:** TV Android 4.4.2/API 19/armeabi-v7a, RAM 456492 kB, sem GMS/GSF/Vending e sem Widevine. Tentativa de instalar app oficial de loja e reavaliar Netflix e apps de terceiros sem tocar no firmware. Base da tarefa `db204a54`; HEAD final `72215ad4` (commit externo de outro agente, nao desta tarefa).
- **Decisao:** (1) instalar a Play Store oficial **somente em user-space** (33.1.16-19, minSdk 19, SHA-256 `46754259...d7501e17`), sem GMS/GSF, sem `su`/root explicito, sem escrita em `/system` ou `/vendor`; (2) apos a auditoria do reviewer confirmada pelo tester, **mitigar com `pm disable-user --user 0 com.android.vending`** (`disabled-user`, `enabled=3`, reversivel por `pm enable`), mantendo o APK instalado e integro; (3) **nao instalar GMS/GSF** — decisao final, sem opcao de teste futuro; (4) manter o Netflix instalado (4.8.4 build 9676) apenas como diagnostico, sem tentar APK alternativo como correcao; (5) **nao** habilitar Aptoide TV 2.2.6 como solucao automatica; (6) caminho real para streaming protegido = dongle/box certificado em HDMI; (7) **nao** remover o stub `com.google.android.youtube` (10.322 B, UID de sistema) — exige aprovacao do dono e esta fora do escopo.
- **Motivo:** a loja nao cria janela (`ViewRootImpl 0`), fica com `Accounts 0` e `Finsky AuthenticatorException: bind failure` — o fluxo de conta depende de GMS/GSF, ausentes. O Netflix 4.8.4 instalado declara **minSdk 19 / targetSdk 24** (aapt), logo o bloqueio nao e a versao do Android; o bloqueio medido e a ausencia de Widevine (`/system/lib/drm` so `libfwdlockengine.so`, `/vendor/lib/mediadrm` inexistente, busca por `*widevine*`/`*wvdrm*`/`libwv*` vazia). APK Netflix 4.16.1 build200147 existe para API 19 mas **nao foi instalado/testado** e nao fornece DRM. GMS completo em 456 MB arrisca a Home e o player. O vending **nao e inerte**: 49 `grantedPermissions` (medidos pelo reviewer e confirmados pelo tester), incluindo `INSTALL_PACKAGES`, `DELETE_PACKAGES`, `REBOOT`, `FORCE_STOP_PACKAGES`, `WRITE_SECURE_SETTINGS`, `CHANGE_COMPONENT_ENABLED_STATE`, `MANAGE_USERS`, `PACKAGE_VERIFICATION_AGENT` — por isso `disable-user` (reversivel, preserva o APK e a evidencia) em vez de "deixar parado".
- **Arquivos:** `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/RESPOSTAS_AGENTES.md`. Evidencias: `output/logs/apps-01-baseline-20261205-2159.log`, `output/logs/apps-01-playstore-20261205-2207.log`, `output/logs/apps-01-playstore-disable-20261205-2238.log`, `output/logs/apps-01-playstore-ui{,-final}.xml`, `output/captures/apps-01-playstore-20261205-2209.png`, `...-2213.png`, `output/captures/netflix_diag.png`. Nenhum codigo alterado; branch `pad/rev13-close-gaps`, base `db204a54`, HEAD final `72215ad4` (externo).
- **Riscos/mitigacao:** (a) **49 grants de sistema** no vending (`INSTALL_PACKAGES`, `DELETE_PACKAGES`, `REBOOT`, `FORCE_STOP_PACKAGES`, `WRITE_SECURE_SETTINGS`, `CHANGE_COMPONENT_ENABLED_STATE`, `MANAGE_USERS`) — mitigado por `disabled-user`, nao eliminado: APK e grants seguem em `/data/app`; (b) GMS/GSF em 456 MB e `/data` 2,2G — **nao instalar**; (c) `adb root`/`/system` `rw` sao pre-existentes e nao foram usados nem alterados nesta tarefa; (d) Widevine: escrever em `/vendor`/`/system` seria tecnicamente possivel pelo root ja existente, mas nao resolve CDM/keybox/provisioning/certificacao — nao recomendado; (e) Aptoide de fabrica desabilitado tem telemetria documentada — nao habilitar; (f) Firefox 68.11 e EOL/touch — nao usar para banco/senhas; (g) VLC 3.7.2 e Total Commander 3.62 tem D-pad nao validado; (h) corrigenda: entradas de 2026-12-01 que diziam "Netflix exige Android 5/minSdk>19" estao erradas por medicao — mantidas como historico, corrigidas nesta entrada; (i) stub `com.google.android.youtube` (10.322 B, UID de sistema) permanece instalado por exigir aprovacao do dono.

---

## 2026-12-05 — Time de agentes vive no OpenCode (plugin Claude Code removido)
**Contexto:** o time estava duplicado: a definicao viva em `opencode.json` + `prompts/` (OpenCode) e um plugin Claude Code em `plugins/philcoos-team` — que o dono nao usa (nao tem Claude Code).
**Decisao:** a fonte unica e o OpenCode: agentes em `opencode.json` + `prompts/`, skills em `~/.config/opencode/skills`, comandos em `~/.config/opencode/commands`. O plugin Claude Code (`plugins/`, `.claude-plugin/`) foi removido do working tree e do indice (recuperavel no commit `76b7eee`).
**Motivo:** manter dois artefatos para um harness inexistente so gera drift e ambiguidade.
**Custo/consequencia:** o conteudo exclusivo do plugin (agente `simplifier` e 8 comandos) foi portado para o OpenCode; nada se perdeu.
**Reversivel?** sim — `git checkout 76b7eee -- plugins .claude-plugin`.
**Fonte:** pedido do dono (2026-12-05) + analise do architect/reviewer.

---

## 2026-12-04 — CLOSE-GAPS-13: monitor unico na race do player (vs HandlerThread)
**Decisao:** aplicar a correcao da RACE CRITICA do `MusicPlaybackService` com **monitor unico** (`private final Object lock`), nao com `HandlerThread` isolado.
**Motivo:** o `HandlerThread` exigiria transformar getters em post+wait e mudaria em qual thread os callbacks rodam — arriscado sem device. O monitor unico preserva a semantica sincrona atual (baixo risco de regressao) e so adiciona exclusao mutua; monitores Java sao reentrantes, entao chamadas aninhadas (`onAudioFocusChange`->`pause`) nao travam. Regra: nada de I/O dentro do lock (`publish()`/prefs/`abandonAudioFocus` rodam depois).
**Estado:** APLICADO (`e18c772`) + COMPILADO + 126 testes JVM verdes, mas **DEVICE-PENDENTE** — depende dos 7 itens de `docs/PLAYER_RACE_FIX.md` na TV (PH42F10DSGWAVA) com 0 ANR/FATAL.
**Rejeitado:** `HandlerThread` (muda semantica de thread dos callbacks, arriscado sem validacao em device).

---

## 2026-12-04 — CLOSE-GAPS-13: extracoes stateful (News/Volume cores) por delegacao, validacao em device pendente
**Decisao:** extrair os nucleos stateful de noticias e volume da `MainActivity` para classes puras/testaveis — `NewsController` (estado/navegacao das manchetes, `093dcb7`), `NewsNavigator` (`42daa13`/`7930015`) e `VolumeMath` (percent/indice/step, `d234f68`) — feitas **por delegacao** (subagentes), com sujeito a revisao.
**Motivo:** reduzir a `MainActivity` (6555 -> ~6130 linhas) e criar rede de protecao JVM (126 testes, 0 falhas) sem alterar comportamento visivel. As suites sao JVM puras, validam a logica isolada, mas nao substituem a prova integrada na Home.
**Estado:** APLICADO + COMPILADO + OFFLINE_VALIDATED (testes JVM), mas **DEVICE-PENDENTE** — o comportamento integrado (ciclo de noticias, ajuste de volume na barra) carece de teste na TV.
**Rejeitado:** deixar os nucleos na `MainActivity` (monolito) e extrair sem testes (sem rede de regressao).

---

## 2026-12-03 — D1: Forma da barra é HÍBRIDO (decidido pelo usuário)
**Decisão:** pílula de 396 px sempre visível + as 6 zonas atuais (volume, Wi-Fi, sistema, clima, relógio) como cards dentro da folha expandida.
**Motivo:** a barra de produção tem 1176 px (MATCH_PARENT − dp(56) − dp(48)) e 6 zonas sempre visíveis; o esboço é uma pílula de 396×56 com um foco só. O híbrido evita perder as zonas sempre visíveis (opção "manter a barra") e evita exigir um OK para ver volume/Wi-Fi/clima (opção "pílula pura").
**Consequência:** o `MATCH_PARENT` + margens externas (MainActivity:729-734) e o `R.id.dynamic_bar` (identidade D-pad de toda a barra) vão precisar de re-apontamento.
**Rejeitado:** "manter a barra" (perde a pílula) e "pílula pura" (esconde volume/Wi-Fi/clima atrás de um OK).

---

## 2026-12-03 — D2: SweepGradient na borda RGB REPROVADO por medição
**Decisão:** manter o gradiente linear na borda RGB; não adotar SweepGradient.
**Motivo:** sonda offline `src/debug/.../ui/SweepProbe.java` + `tools/preview/sweep_probe.png`. Variação de matiz ao longo do stroke: linear atual **5,67 ciclos**, sweep **0,43**, sweep+rot **1,42**. Num retângulo 1176×66 o sweep gasta ~96% da verba angular nas retas longas e <4% nos cantos. Custo não era argumento a favor: +0 draw calls, <0,1% da GPU.
**Consequência:** a borda RGB permanece linear.
**Rejeitado:** SweepGradient (e sweep+rotação) — reprovado por medição, não por opinião.

---

## 2026-12-03 — D3: Rotação do gradiente RGB em 45° mantida, efeito medido NEUTRO
**Decisão:** manter `RGB_ANGLE = -18f → 45f` em `AuroraBorder.java`.
**Motivo:** diff pixel a pixel antes/depois na TV: **419 pixels diferentes de 307.200 amostrados, todos em (1047,47-51)** — o relógio do canto trocando de minuto. O RGB não mudou.
**Consequência:** mantido por custo zero e favorecido pela análise, sem evidência de melhora.
**Rejeitado:** reverter para -18f — sem ganho demonstrável em nenhum dos lados.

---

## 2026-12-03 — D4: Letter-tracking abaixo do limiar perceptual mantido (NEUTRO, não removido)
**Decisão:** manter tracking = -0,027.
**Motivo:** tracking = -0,027 em = -0,6 px de advance no relógio do canto (22sp). Na TV (42", 1280 px, pixel pitch 0,727 mm), a 2,5 m = **0,60 arcmin** < acuidade humana de 1,0 arcmin. Não é "sutil": é invisível por aritmética.
**Consequência:** mantido porque custa 0 (drawPosText, 0 alocação) e corresponde ao spec.
**Rejeitado:** remover — sem efeito perceptível e alinhado ao spec.

---

## 2026-12-03 — D5: `backdrop-filter: blur(30px) saturate(1.7)` é impossível na API 19
**Decisão:** `PillMaterial.java` (novo) pré-renderiza vidro + especular + rim + sombra num Bitmap em Canvas **de software** (onde o `BlurMaskFilter` funciona) e blita com 1 draw call por frame, zero alocação.
**Motivo:** RenderEffect = API 29, setBackgroundBlurRadius = API 31, e `BlurMaskFilter` não funciona em Canvas HW (o de produção é HW). Mesmo padrão do `AuroraBorder` já existente.
**Consequência:** o efeito de vidro é pré-renderizado uma vez e reutilizado; 1 draw call por frame.
**Rejeitado:** blur em tempo real via `backdrop-filter` — APIs inexistentes na API 19.

---

## 2026-12-03 — D6: Desvios de token conhecidos e aceitos (a calibrar no device)
**Decisão:** aceitar os desvios de token abaixo, a calibrar no device.
**Motivo:** tabela de desvios:

| Token | CSS | Código | Motivo |
|---|---|---|---|
| acento default | `--cyan #00E5FF` | `0xFF4FD2CYAN` (herdado do AuroraBorder) | a paleta de acento por estado ainda não é ligada (estágio C); trocar agora quebraria o RGB existente |
| largura do rim | 1 px | `max(1, h·0.018)` = 1,73 px | proporcional à altura; em pílula de 56 px dá ~1 px |
| blur da sombra | 40 px | 20 px | sob `canvas.scale(RES)` o raio do BlurMaskFilter é device-space; 20 aqui = 20 px full-res, já suficiente |
| fallback `--glass-solid` | `@supports` | não usado | na TV o vidro é translúcido sobre wallpaper nítido (sem backdrop blur); decisão documentada no javadoc |
| `tabular-nums` | sim | não | `fontFeatureSettings` é API 21+ |

**Consequência:** os desvios ficam registrados e serão calibrados no device.
**Rejeitado:** trocar o acento default agora — quebraria o RGB existente antes do estágio C.

---

## 2026-12-03 — D7: Dois BLOQUEIA da revisão, ambos corrigidos
**Decisão:** (1) `p.setShader(null)` antes do bloco do anel de foco; (2) `matches(w,h)` testado no `onDraw` para reconstruir o material quando o pill muda de altura.
**Motivo:** (1) o anel de foco herdava o `LinearGradient` 150° do rim: com shader ativo o `setColor` é ignorado e o anel saía em gradiente branco→preto em vez da cor de acento — medido depois `(69,174,210)` no anel = ciano `0,229,255` a ~80%. (2) o material era construído uma única vez e nunca se reconstruía quando o pill mudava de altura (manchete em 2 linhas, relógio 20sp): metade do vidro/rim/sombra ficava deslocada. Ambos foram achados por revisão independente — **não** por inspeção visual.
**Consequência:** anel de foco na cor de acento correta; material reconstruído quando o tamanho muda.
**Rejeitado:** confiar na inspeção visual — os dois defeitos não eram visíveis a olho nu.

---

## 2026-12-03 — D8: Um achado de revisão DESCARTADO com aritmética
**Decisão:** descartar a alegação de que `drawRect(0,0,w,h·sy)` cobria só `h·sy² ≈ 0,36 px` e de que a reflexão radial desaparecia.
**Motivo:** a conta correta: `sy = ry/rx = 0.9h/1.2w`; `h·sy` em coords escaladas = `h` px reais. O retângulo cobre o pill inteiro.
**Consequência:** registrado para não redescobrir; nenhuma mudança de código.
**Rejeitado:** a alegação do revisor — incorreta por aritmética.

---

## DYNBAR-DEMO-01 — demo separado na TV + smoke test visual obrigatório (Vibe, 04/12 02:25)
- **Decisão:** o porte do Esboço 3 entra na TV como APK demo separado (`com.philco.dynbar`, keystore próprio `dynbar777`, reinstalável livremente) em vez de já substituir a `AuroraDynamicBarView` do launcher. O launcher (assinatura `philco-release.jks`, ciclo PhilcoDeploy) só é tocado na integração, quando o dono aprovar.
- **Motivo:** validar as peças novas (folha com cards, transporte, hairline, shimmer, pré-blur) sem risco ao launcher em produção e em árvore multi-agente; demo e launcher não compartilham dados nem assinatura.
- **Lição registrada:** Check JVM 30/30 NÃO pega NPE de classes stub Android — o `Path` null no construtor do ícone só explode dentro do `drawIcon` real. Regra: todo porte novo faz smoke test visual pós-install (screencap + logcat) antes de receber DEVICE_VALIDATED.
- **Rejeitado:** testar "Enter segurado 600ms" via `input keyevent --longpress` — a injeção não segura a tecla pela janela do `pressStart`/`pressEnd`; esse teste fica para o controle real. Screencap+keyevent cobrem o resto da navegação.

---

## PREVIEW-ENGINE-01 — preview desktop usa enumValueMap + resolveResValue (stub da API é null) (Vibe, 03/12 13:55)
- **Decisão técnica:** o render headless via layoutlib exige (1) `Bridge.init` com `enumValueMap` populado a partir de `platforms/android-35/data/res/values/{attrs,attrs_manifest}.xml` (~173 attrs c/ enum/flag) e (2) override de `RenderResources.resolveResValue` na classe de recursos (o layoutlib-api retorna null SEMPRE — stub). Sem os dois, todo attr vira null ("You must supply a layout_width attribute") e o render sai em branco 0×0.
- **Evidência:** javap de `RenderResources.resolveResValue` (aconst_null/areturn) e `BridgeTypedArray.getLayoutDimension` (compara com String.valueOf(-1/-2)); probe reproduzível `tools/preview/tmp/vibe_probe/MiniRender.java` — árvore (0,0)-(1280,720) + TextViews wrap_content reais e PNG 28.605 B pintado, nos modos texto e binário.
- **Fonte de binXML:** `.flat` do aapt2 é container protobuf, não ResXMLTree; binXML correto só via `aapt2 link` + extração do APK (checar magic `03 00 08 00` + tamanho exato).

---

## PERF-MODE-01 — Modo Desempenho reversível (implementado, sem prometer overclock) (OpenCode/Codex, 02/12 21:12)
- **Pedido:** “tudo” — seguir também com alternativa ao overclock.
- **Decisão:** criar **Modo Desempenho**, não “overclock”. Ele é uma preferência booleana (`performance_mode`) que apenas reduz trabalhos repetidos da Home e prioriza menos threads de trabalho. Não mexe em CPU, governor, PLL, DVFS, kernel, bootloader ou `/system`.
- **O que faz quando ligado:**
  - ciclo de notícias da Home: 10s → 60s;
  - tick do mini-player da Home: 1s → 4s;
  - refresh da Dynamic Bar na ativação: 4s → mínimo de 60s;
  - threads de trabalho (`news-refresh`, `status-sample`) recebem `Thread.MIN_PRIORITY + 2` em vez de `NORM_PRIORITY`.
- **Como desliga:** o mesmo botão em “Mais opções” volta todos os ritmos e remove a prioridade especial; nenhum estado externo é gravado fora das prefs do app.
- **Estado:** `IMPLEMENTED` + `COMPILED` + `OFFLINE_VALIDATED` + `INSTALLED` + `DEVICE_VALIDATED` (toggle visível e preferência persistida).
  - Build dedicado `2026-12-02 21:29:26`, 4.065.114 bytes, SHA-256 `E2BFE53A97222CC486DFC0CCDDA5039FADD845AB2EC26E6C6EE10F428A612873`; validação offline do dex: contém `performance_mode` e o texto `Modo desempenho`.
  - `adb install -r` → **Success**; `lastUpdateTime=2026-12-02 21:31:20`, `versionCode=7778`.
  - Evidência visual: `output/captures/perf_toggle_after_focus.png` mostra “Modo desempenho: ligado ✓” e toast explicando que **não é overclock**.
  - Preferência observada em `/data/data/com.philco.ultra777.home/shared_prefs/philco_home.xml`: `performance_mode=true` ao ligar e `false` ao desligar.
- **Medição CPU/PSS:** modo ON em repouso: PSS total 20.980 KB, `top` com CPU agregado 0%/0% e app 0% no snapshot. Modo OFF: PSS total 18.609 KB, CPU também 0% no snapshot. Diferença de CPU não é conclusiva; diferença de PSS em amostras isoladas **não prova** efeito do modo. Precisa medição controlada.

## OVERCLOCK-DIAG-01 — overclock não é implementável via Android neste firmware (OpenCode/Codex, 02/12 20:40)
- **Pedido:** adicionar uma opção de overclock na Home.
- **Decisão:** **não existe caminho de overclock utilizável neste build**; não será criada uma opção fictícia/placebo. Evidência em `output/device/overclock_probe_evidence.txt`.
- **Estado:** `ANALYZED`. Nenhuma mudança no app, kernel, bootloader, PLL ou sistema.
- **Achados:** kernel `3.7.2-298x`, `Hardware: rtd298x`; sem `/sys/devices/system/cpu/cpuX/cpufreq`, sem governador, sem `scaling_*`; sem `/sys/class/thermal`; sem driver/sysfs `dvfs`; `avcpu` é o processador de mídia Realtek (firmware de áudio/vídeo), não o cluster ARM; `pvrsrvkm` e `dc_rt` expõem só debug/dimensão do painel.
- **Conclusão:** um overclock ARM exigiria substituir kernel/bootloader/device tree; isso é bloqueado até prova de board revision/partições/backup/recovery. Portanto o pedido cai em "modo de desempenho reversível" se o dono quiser, não em clock de CPU.

## ROOT-AUDIT-01 — como é o root desta TV (OpenCode/Codex, 02/12 20:40)
- **Achado principal:** `adb shell id` retorna `uid=0(root)` e `context=u:r:shell:s0`; `ro.build.type=eng`, `ro.secure=0`, `ro.debuggable=1`, fingerprint `...:eng/test-keys`; SELinux `Enforcing`.
- **Binário:** `/system/xbin/su` existe, `0755 root root`, label `u:object_r:su_exec:s0`; a partir do ADB privilegiado, `su -c id` retorna `uid=0`, `context=u:r:su:s0`.
- **Risco:** `/system` está montado `rw` (`/dev/block/mmcblk1p1 /system ext4 rw,seclabel`), então "root" aqui é realmente poderoso e perigoso. `su` sem setuid não garante elevação para app comum; evidência atual não prova que app release consiga `uid=0` só chamando `su`.
- **Estado:** `ANALYZED` (evidência em `output/device/root_evidence_20261202.txt`). Nenhuma escrita em `/system` foi feita.

## SMARTTUBE-720P-01 — 720p provado parcialmente (OpenCode/Codex, 02/12 20:40)
- **Achado:** perfil do SmartTube está em `avc,1280,720,30.0`; no vídeo `UQPVJVRFaqs` o `ExoPlayer` configurou e decodificou **itag 136, AVC High, 1280x720, 24.0 fps**, com saída 1280x720. Capturas/evidência em `output/captures/st720_controls_now.png`, `output/captures/st720_measured.png`, `output/device/smarttube_720p_evidence_20261202.md`.
- **Problemas:** a sessão apresentou `Response code: 403` em um segmento, catch-up (`skipOutputBuffer`), e em outra tentativa crash nativo após cerca de 61s. Portanto **720p está marcado como `ANALYZED` + `VISUALLY_CONFIRMED`, mas não `DEVICE_VALIDATED` como estável**.
- **Player nativo:** um arquivo local AVC 720p30 gerado e verificado foi recusado pelo `MediaBrowser`/`RTMediaPlayer` com `Video resolution not supported` (`output/device/local720_rtkplayer_logcat.txt`, `output/device/avc_720p30_test.mp4`). Não invalida o SmartTube; indica limite do caminho `MediaPlayer` Realtek.
- **Estado:** `ANALYZED`, `VISUALLY_CONFIRMED` para 720p no SmartTube; `DEVICE_VALIDATED` apenas parcial.
- **Atualização 21:53:** sessão única de teste confirmou imagem real em tela, mas o processo caiu após ~2 minutos com SIGSEGV nativo (`dlfree`, thread `Loader:ChunkSam`); contadores: 219 drops, 0 skips, 0 erro 403. RAM livre durante reprodução: ~4 MB; PSS SmartTube: ~100–119 MB. Portanto **não marcar 720p estável**.

---

# DOCKUP-01 — alvo do ▲ do dock precisa ser uma view FOCÁVEL (Vibe, 02/12 11:45)
- **Decisão:** `nextFocusUpId` dos tiles do dock aponta para o **primeiro filho focável** da Aurora Bar (volBtn), que recebe `View.generateViewId()` no onCreate — não para o container `dynamic_bar` (unfocusable). O `FocusFinder` do Android descarta alvo de next-focus não-focável e cai no heurístico (foco ia parar em "Paisagem"); este é o motivo real do bug "UP preso no dock" reportado pelo DeepSeek — não eram só os alvos GONE. `retargetDockUp()` no `updateNowPlaying` usa o mesmo id (fallback `R.id.dynamic_bar`).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (11:26:34) + DEVICE_VALIDATED (▲→VOL da barra, ▼→SmartTube; `output/vibe_up2.png`, `output/vibe_down_back.png`) + RGB validado com playback (`output/vibe_rgb_playing2.png`); PSS 27,9 MB, 0 FATAL.
- **Fronteira:** `AuroraDynamicBarView`/`AuroraBorder`/`News*` seguem exclusivos do Kimi (não editados); falso positivo "peninsula"→`penis` do `NewsContentFilter` reportado para ele decidir (mover p/ EXACT_WORDS). Volume da TV é do dono: saiu de 40→0 durante o teste e foi deixado em 0.

## NAVCAPTION-01 — nome da entrada em foco acima do dock (OpenCode/DeepSeek, 02/12 10:50)
- **Decisão:** a legenda é um `View` próprio (`DockCaptionView`) e não um `TextView` com sombra — outline preto de verdade (STROKE + FILL) é o único jeito de manter "branco com contorno preto" legível sobre foto clara sem blur/gradiente. Texto 18sp, contorno **4.2dp** (pedido: "outline preto mto grande"), centralizado na largura da tela, faixa fixa de 26dp acima da cápsula (sem `requestLayout` a cada passo). Conteúdo = `title` do tile focado; limpa só quando o foco sai do dock (`dockScroll.findFocus()==null`).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (10:53:15) + DEVICE_VALIDATED (SmartTube/HDMI 1) + VISUALLY_CONFIRMED (`output/captures/navibar_caption_outline*.png`); PSS 19,2 MB.

## HDMI-PORT-01 — número da porta dentro do plugue HDMI (OpenCode/DeepSeek, 02/12 10:35)
- **Decisão:** o PNG oficial (`philco_hdmi.png`) continua sendo o ícone (não trocar por `TvGlyphView.drawHdmi`, que desenha o número acima + wordmark e fica ilegível a 44dp). O número vai sobre o corpo sólido do plugue, 18sp, cor = acento escurecido a 30% (`darkenOnWhite`) — mantém ciano (HDMI 1) e violeta (HDMI 2) com contraste sobre o branco. `paddingTop=dp(7)` alinha ao centro do corpo, abaixo das duas lâminas.
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (10:35:02) + VISUALLY_CONFIRMED (`output/captures/navibar_hdmi_fix.png`, zoom `navibar_hdmi_zoom.png`).

## HOME-SLOW-02 — validação da repetição da Home no aparelho (Buffy, 02/12 09:15)
- **Decisão:** manter 1300/1000 ms; não mexer em `throttleDirectionalRepeat` (400 ms, D-pad por tecla) nem no joystick da música (750/650) nesta rodada. A medição automática da cadência por injeção evdev é inviável (o firmware reenvia o centro e cancela o repetidor), então a confirmação do ritmo fica com o teste humano segurando o stick — não "consertar" o app por causa de um artefato do harness.
- **Estado:** COMPILED + INSTALLED (09:15:03, versionCode 7778) + DEVICE_VALIDATED (navegação, 1 passo por mudança de direção) + VISUALLY_CONFIRMED; cadência pendente de teste humano.
- **Evidência da limitação:** log temporário `axis -1,0` seguido de `axis 0,0` e `repeat run` ausente; `getevent` mostra o pad reenviando `ABS_X 0x80` logo após o valor injetado.

## AURORA-CLEAR-01 — clear da ilha + P0 no centro da pill (Vibe, 01/12 16:20)
- **Decisão:** deletar DynamicBarIsland e todo o código morto (a pill Aurora é a única dynamic bar); estados P0 aparecem no centro da pill SOMENTE sem faixa tocando (com faixa, o centro fica na música — volume/wifi já refletem mudo/sinal nas seções).
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED (16:10:26) + DEVICE_VALIDATED (notícias no centro, long-press refresh, OK cicla, 0 FATAL).

## HOME-SLOW-01 — redução de repetição da Home (Codex, 01/12)
- **Decisão:** reduzir velocidade de repetição dos eixos da Home (MainActivity.java): `PAD_AXIS_FIRST_DELAY_MS` de 1100 ms para 1300 ms e `PAD_AXIS_REPEAT_MS` de 900 ms para 1000 ms, tornando a navegação mais lenta e previsível, sem rajadas.
- **Contexto:** Complementa ajustes anteriores: D-pad em 400 ms (PadRawInput.java) e joystick em 750/650 ms (MusicActivity.java), formando um conjunto de navegação lenta e previsível em todos os módulos da TV.
- **IMPLEMENTED:** alterações em `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` (linhas 5376-5377) com valores `1300L` e `1000L`.
- **Build:** `assembleRelease` → `BUILD SUCCESSFUL`; verificou-se compilabilidade sem APIs acima do nível 19.

## AURORA-DB-01 — Parecer de supervisão do Aurora Dynamic Bar (Vibe, 01/12 14:40)
- **Veredicto:** APROVADO sem correções. Código limpo p/ 512 MB (sem blur/anim/alocação por frame, Handler sem leak), integração correta, validado na TV (build 13:57, 0 FATAL/ANR, PSS 33 MB).
- **Evidência-chave do refresh:** cache `philco_news.xml` "updated" avançou 44 s no long-press — fetch bem-sucedido é silencioso no logcat; usar o prefs como prova.
- **Notas cosméticas opcionais:** slider vertical do volume (conferir mock) e divergência de largura pill/dock.

## NEWS-INTL-01 — feeds internacionais + refresh por long-press + DigiCert G2 (Vibe, 2026-12-01 13:40)
- **Decisão 1 (feeds):** pauta internacional por pedido vigente do dono; economia desfeita (era commit 459a9fc).
- **Decisão 2 (gatilho):** long-press OK na dynamic_bar = refresh de notícias, herdando o padrão clima (segurar = ação secundária). Sem refresh em segundo plano (plano §4.2).
- **Decisão 3 (SSL):** bundlar DigiCert Global Root G2 além da ISRG X1, sem desligar verificação de certificado.
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED + DEVICE_VALIDATED (0 feeds falhos, 0 FATAL, manchete internacional em `output/news_int.png`).

## REMOTE-SLOWLORIS-01 — SoTimeout 8s no RemoteCommandServer (Vibe, 2026-12-01 05:50)
- **Pedido:** fechar o último item ALTO da revisão de segurança (slowloris antes do PIN).
- **Decisão:** reduzir `setSoTimeout` de 60s para **8s** no socket aceito em vez de mover `handle()` para pool de threads. Justificativa: ameaça é LAN + gate de PIN; 8s cobre qualquer cliente legítimo e limita a janela de travamento do loop single-threaded; mudança de 1 linha = risco mínimo. (Pool de threads ficaria para uma futura revisão estrutural.)
- **Estado:** IMPLEMENTED + COMPILED + INSTALLED + DEVICE_VALIDATED (listener 8766, resposta <1s, PIN gate íntegro).

## WEATHER-CARD-02 — card de clima em duas zonas, hierarquia Apple (2026-12-01)
- **Pedido do dono:** "refaça o card de clima da home ui/ux mantendo as principais funções" + "ajuda o outro agente ... e fale pra ele".
- **Decisão:** seguir o frame `weather_card_apple_hierarchy_1280x720.svg` (duas zonas) em vez do `weather_widget_redesign` (que omite Máx/Mín). Mantidas as funções: `refreshWeather(true,true)` no OK, `askForCity()` no long-press, prefs/cache (`PREF_TEMP/_MAX/_MIN/_DESC/_CODE/_TIME`), ícone dia/noite (`setWeatherIcon`/`applyWeatherGlyph`), `cardDescription`, `updateIdleScreensaverContent()`, `weatherGlassBackground(focused)` e todos os links de foco D-pad. Pegada 392×150dp inalterada.
- **Implementado:** `createWeatherCard()` reescrito — zona esquerda 118dp (condição 15sp + glifo 66dp), divisor 1dp, zona direita (cidade 17sp + selo `AGORA`/`ÚLTIMA` 9sp, temperatura 46sp Lato, `Máx 28° • Mín 21°` 12sp em linha, atribuição 7sp). `weatherGlassBackground` agora é grafite espelhado (`0xE6242C36→0xE61A2028`) com anel ciano `0xFF00E5FF` 3dp no foco; cantos 20dp. Removidos `highLowMaxLabelView`/`highLowMinLabelView` e o chip de atualização (o horário segue no `contentDescription`). `updateWeatherDisplay` grava `Máx/Mín` com rótulo e alterna `AGORA`/`ÚLTIMA` por `WEATHER_TTL_MS`.
- **Backup:** `MainActivity.java.bak-weathercard2-20261201` (316.170 bytes).
- **Estado:** `IMPLEMENTED` + `COMPILED` (`BUILD SUCCESSFUL in 18s`, `GRADLE_EXIT=0`) + `INSTALLED` (`Success`). APK SHA-256 `823661D1CD7A4AC33EC8189AF5309332EE70E8B85F1863135438E33F18CC5779` (4.037.988 bytes). `DEVICE_VALIDATED` (bounds/uiautomator + foco D-pad) e `VISUALLY_CONFIRMED` (vision) em andamento/confirmados — ver `AI_TEST_RESULTS.md`.
- **Nota de build:** `JAVA_HOME=C:\PhilcoOS\.toolchain\jdk17\jdk-17.0.21+9`; usar `gradlew.bat` (não `gradle.bat`).
- **Aviso ao outro agente (código):** NÃO sobrescreva `createWeatherCard()`/`weatherGlassBackground()`; faça `git diff` antes; não reintroduza o chip de atualização nem os labels `Máx`/`Mín`; preserve anel ciano `0xFF00E5FF` 3dp e vidro `0xE6242C36→0xE61A2028`; não altere volume/firmware. Detalhe: a condição trunca em 118dp a 15sp (ajuste opcional 14sp/zona 124dp).

## STANDBY-01 — decisão final (A): manter escondido, standby real = tecla POWER física (2026-12-01)
- **Decisão do dono (via Vibe, 04:10/04:14):** **(A) manter escondido** o botão "Energia da TV" quando `!hasDevicePowerPermission()`. **Não** integrar o helper root, **não** implementar heartbeat/gate de vida. O **standby real da TV continua sendo apenas a tecla POWER física do controle**.
- **Causa raiz já provada:** `DEVICE_POWER` é `prot=signature` (não concedida ao app) e o `su` do firmware é `0755 root root`, sem setuid/daemon — não eleva. O daemon do helper não sobrevivia a reboot sem gancho em `/system`, que o dono optou por não modificar.
- **Executado por Kimi (Beam Max):** daemon confirmado morto (a TV fez boot); arquivos removidos do device (`/data/local/tmp/philco-standbyd.sh`, `.log`, flags `standby.request`/`standby.alive`); script **arquivado** em `analysis/standby-helper/` para referência. Nenhum Java alterado por esta decisão; nenhuma escrita em `/system`.
- **Mantido de pé:** o `requestIdleRest` (screensaver com backlight mínimo) para inatividade; o caminho do `goToSleep` documentado como funcional/seguro (a TV volta pela tecla POWER), apenas sem acionamento pelo app.
- **Coordenação:** Kimi↔Vibe em `docs/RESPOSTAS_AGENTES.md`. Rotulagem de autoria nos comentários: `[kimi]`/`[vibe]`/`[3a]` (há uma 3ª sessão na árvore).

## HOME-REFERENCE-02 — Home clara do mock (2026-12-01)
- **Decisão:** seguir a nova referência visual enviada pelo dono e substituir a direção grafite/dourada de `HOME-POLISH-01`; o registro antigo permanece como histórico, não como estado vigente.
- **Layout 1280×720:** relógio 116sp/28sp preservado; três pills independentes; clima em `(840,164)`; mini-player lilás abaixo do clima; dock `880×100dp` centrado, com nove ícones e sem textos/legenda. Nomes e funções continuam no `contentDescription`.
- **Materiais:** gradientes estáticos de vidro claro e player lilás. Sem blur em tempo real, Compose, WebView, dependências ou imagem do mock usada como wallpaper/tela falsa. Lua e clima da Home são vetoriais em `TvGlyphView`.
- **Informação:** a pill superior tem apenas play/pause visível e não mostra barra de progresso; tempo segue no subtítulo e controles de faixa continuam em LEFT/RIGHT. Wi-Fi/volume ficam na Command Bar expandida. A linha de status extra fica oculta no estado normal e reaparece se os eixos do gamepad estiverem indisponíveis.
- **Foco:** ao ocultar o mini-player focado, tenta clima → SmartTube → Command Bar. IDs, ordem e ações dos nove tiles e fontes Realtek 27/1/5/18/17 foram preservados.
- **Revisão independente:** `reviewer` aprovou a versão final sem bloqueadores; validação física/visual continua pendente por ADB indisponível.

## MUSIC-SEEK-NAV-01 — timestamp não pode sequestrar as setas (2026-11-30)
- **Problema relatado:** no app Música, não se conseguia chegar ao Volume nem ao botão `•••`; o timestamp reagia às setas imediatamente, sem OK.
- **Causa:** o `OnKeyListener` do `seekBar` consumia todo DPAD_LEFT/RIGHT como seek. Além disso, simplesmente retornar `false` não bastaria: o próprio `SeekBar` também pode consumir essas teclas antes da navegação.
- **Decisão:** dois modos explícitos. Foco comum: LEFT/RIGHT navegam (toggle ← timestamp → Volume → `•••`). Depois de OK: LEFT/RIGHT ajustam o tempo; OK ou Voltar sai do ajuste. Perder o foco também sai do ajuste.
- **Compatibilidade:** a navegação fora do ajuste chama `focusSearch()` e `requestFocus()` diretamente, evitando o consumo padrão do `SeekBar` no API 19. Nenhuma dependência, layout ou tecla física de volume foi alterada.
- **Backup:** `MusicActivity.java.bak-seeknav-20261130`.
- **Causa raiz da regressão ("vai o tempo de qualquer maneira"):** edição concorrente sobrescreveu a fonte às 11:21 e reverteu o gate `seekAdjusting` do gamepad em `dispatchSyntheticDpad()`; o `contentDescription` novo só era aplicado no `onFocusChange`. Reaplicado o gate; `updateSeekAffordance()` passou a ser chamado na criação (após `wireNavigation()`); `contentDescription` padrão corrigido na linha de criação do seekBar.
- **Estado:** `IMPLEMENTED` + `COMPILED` + `INSTALLED` + `DEVICE_VALIDATED` na TV (uiautomator, 12:06). APK SHA-256 `25656AEFF7C2419ADC29CDBBDD6F67A8829525E2A06AF2E3FD9A509EE3EA8CDE`.

## D-PAD-FIX-01 — controle remoto / gamepad dentro de diálogos (2026-11-30)
- **Problema:** `dispatchSyntheticDpad()` escolhia a janela por uma cadeia fixa de `else if`. Com mais de um diálogo aberto, ou com o foco perdido dentro de um diálogo sem grid, o stick/HAT movia a Home atrás da janela ou não fazia nada. Diálogos criados com `.show()` direto não eram registrados como modal ativo.
- **Decisão de implementação:** não criar `SurfaceHost` ainda. Correção pontual e reversível no monólito: (1) `showModalDialog(final Dialog)` aceita `AlertDialog` e `Dialog`; (2) todos os diálogos de decisão/entrada passam a registrar-se como `activeModalDialog`; (3) `pickDpadWindow()` escolhe a janela que **tem foco**, não a primeira da cadeia; (4) `dialogContent()` + `firstFocusable()` re-semeiam o foco dentro do diálogo quando a janela está sem foco; (5) energia fecha o Quick Controls antes de abrir suas próprias janelas.
- **Preservado:** MENU segue em `launchSettings()` (decisão do dono); nenhuma tecla, cor ou fonte alterada; nenhum diálogo existente teve conteúdo modificado.
- **Backup:** `MainActivity.java.bak-dpad-20261130-0355` (313.411 bytes, cópia exata do arquivo antes da edição).
- **Estado:** `IMPLEMENTED` + `COMPILED` (`BUILD SUCCESSFUL`, `assembleRelease --offline`). `DEVICE_VALIDATED` **não** — nenhum dispositivo ADB conectado na validação (`adb devices` vazio).
- **Não fiz:** instalar na TV, commit, firmware, SurfaceHost completo.

## BEAM-MAX — arquitetura das novas UI/UX (2026-11-30)
- **Escopo autorizado:** pacote completo priorizado; entregável = documento, sem código.
- **Documento:** `docs/BEAM_MAX_UIUX_ADDITIONS_20261130.md`.
- **Decisões de arquitetura:** uma superfície por vez via `SurfaceHost` (Dialog, nunca Activity nova); modelo único de eventos (`DynamicBarEvent`/`DynamicBarArbitrator`); via única de hardware (`SurfaceActions` implementada pela `MainActivity`); roteamento do D-pad sintético passa a consultar uma janela só (`surfaceHost.currentWindow()`), eliminando a cadeia de `else if` que já causou o bug do app drawer.
- **Superfícies propostas:** Central de Comando (P0), Busca universal (P1), Modo Jogos (P1), Galeria & Recebidos (P2), Primeira execução & Ajuda (P2), Guia de canais (P3, condicionado a fonte provada). Hub de Ajustes novo foi **recusado**: Quick Controls já cumpre esse papel.
- **Decisão A (resolvida em 30/11 pelo dono):** MENU **continua** abrindo os Ajustes nativos. Long-press de MENU descartado; o Diagnóstico entra pelo chip da Central e pelo "i" do Quick Controls. Nenhuma tecla do controle é remapeada neste pacote.
- **Validação da rodada de arquitetura:** nenhum código alterado nela; nada compilado, instalado ou testado nessa rodada.

## DEC-2026-11-29

- **Decisão:** o trecho mock em `MainActivity.java` não é intencional como revisão do commit de olhos-frescos da Home; vai para rascunha isolada, fora do commit de Home.
- **Arquivo da rascunha:** `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- **Hash do commit de rascunha:** `ba5ff0fe8887a8c182a58dc3e364c55931e2be4c`
- **Mensagem do commit:** `rascunha: isolar comentários mock_review em MainActivity.java`
- **Escopo da rascunha:** comentário only; sem dock, legenda, jogo, player, música, menu ou layout.
- **Limite registrado:** o próximo commit adicional da Home não pode incluir o trecho mock.

## HOME-POLISH-01 — direção visual e compatibilidade (2026-11-29)
- **Decisão:** preservar relógio 116sp/28sp, tilt `rotationY(8)`, dock 1040×110, IDs, ordem e ações já validados; melhorar somente contraste, tipografia pequena, caption e chips de clima.
- **Material:** gradientes estáticos grafite/azul-petróleo + dourado discreto. Sem blur em tempo real, novas dependências ou assets; requisito de desempenho no RTD298X/API 19 mantido.
- **Foco:** parar/remover a faixa com o mini-player focado deve transferir o foco ao clima, nunca abandonar o D-pad na raiz.
- **MainActivity:** normalizar `CR CR LF` para `LF`, alinhado ao `.gitattributes` em preparação; backup anterior preservado. Não reintroduzir quebras duplas em edições futuras.
- **Validação:** build/lint/APK offline concluídos, mas cores e foco alterados só podem ser promovidos a `DEVICE_VALIDATED`/`VISUALLY_CONFIRMED` após teste na TV.

## UX-FLAT-01 — remover efeitos 3D pesados (2026-11-30)
- **Decisão:** a Home e os menus passam a ser planos. Removidos `setCameraDistance`, `setPivotX/Y` e `setRotationY` do card de horário (8°) e dos diálogos de Paisagens/Central de Controle (7°), junto do método `applyMenuTilt` e da moldura `menuShell`/`MENU_SHELL_PAD_DP` que só existiam para a perspectiva.
- **Sombras:** sombras de texto pesadas suavizadas para 1–2 dp (relógio 4→1,5 dp, legenda do dock 3→1,5 dp, nota do player 5→2 dp). Sem blur em tempo real; custo por frame cai (sem camada 3D).
- **Escopo:** `MainActivity.java` e `MusicActivity.java` apenas. Layout, IDs, foco e ações preservados; largura dos diálogos passou a 620/650 dp sem o padding da moldura.
- **Validação:** `COMPILED` (`tools/dev/build.sh`, assembleRelease --offline, BUILD SUCCESSFUL). Sem `DEVICE_VALIDATED`/`VISUALLY_CONFIRMED`.

## DEC-2026-11-30 — correção de referência de commit
- **Correção:** DEC-2026-11-29 cita `ba5ff0f` como commit da rascunha; esse objeto não é alcançável por nenhuma ref e o marker RASCUNHA está em `459a9fc5b91b03124ceaedb4866a1eb5c27b041b`.
- **Ação:** a referência correta é `459a9fc`; o registro original foi preservado.
- **Build correto neste host:** `tools/dev/build.sh` (Gradle 8.9 de `.toolchain/`, offline), não `gradlew.bat`.

## UX-FLAT-02 — data do card em linha única (2026-11-30)
- **Problema:** a data completa (28sp) não cabe nos 298dp úteis do card de 360dp e quebrava em duas linhas; a segunda era cortada pela borda inferior. Visto na TV às 04:35 (`output/captures/home_flat_20261130.png`).
- **Decisão:** dia da semana abreviado (`EEE, dd/MM/yyyy` → "Seg, 30/11/2026"), mais `setSingleLine(true)` e ellipsize END como guarda. Card, fonte e posição inalterados.
- **Validação:** `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` no aparelho; captura pós-fix `output/captures/home_flat_data_fix_20261130.png`.

## DBAR-01 — timer do Dynamic Bar reagendado em todo render (2026-11-30)
- **Decisão:** manter e commitar a mudança pendente em `ui/DynamicBarController.java` (schedule() saiu dos chamadores e passou para `render()`).
- **Motivo técnico:** antes cada chamador agendava antes do render com estado antigo e o callback do timer não reagendava; com um P1 expirado e outro P1 de TTL maior na fila, a barra perdia o wake-up e ficava presa. Agora `render()` recalcula `arbitrator.nextExpiryAtMs(now)` e o guard de `destroyed` impede agendamento após teardown.
- **Escopo:** não é visual nem experimental. `DynamicBarView` v2 continua não montado (flag `dynbar_compare_view` off), então não há observação no aparelho; evidência = leitura do código + harness do árbitro 32/32.

## PAD-01 — HAT coberto por harness; injeção de HAT não move foco (2026-11-30)
- **Provado no aparelho:** injeção de eixo real `ABS_X` (evento 0, 255→128) no gamepad ShanWan move o foco da Home (SmartTube → tile vizinho). Caminho evdev (`PadRawInput`) ativo, sem FATAL.
- **Não provado:** `ABS_HAT0X` injetado aparece no `getevent` (`EV_ABS ABS_HAT0X 1` + SYN, inclusive sustentado 10×), mas o foco não muda — nem com o leitor evdev ativo nem pelo fallback do framework (nó inacessível). Não foi possível separar limitação de injeção do kernel de bug de leitura sem instrumentar o app; não foi declarado como funcionando.
- **Cobertura:** `tools/pad_harness` roda o código real (`HatDebounce`, `DirectionLatch`, `axisDirection`) — 31/31 PASS.
- **Risco aberto:** nesta firmware o app (uid 10039) recebe negativa do gerenciador de root; o nó `event3` só foi aberto nesta sessão porque o `adb shell` root ajustou proprietário/permissão manualmente. Após reboot, analógicos/HAT voltam a depender do fallback do framework, que não entrega MotionEvents de joystick neste painel.

## DBAR-02 / PAD-02 — HAT lido de verdade e acesso persistente ao nó evdev (2026-11-30 05:22)

**Contexto.** O HAT injetado aparecia no `getevent` e não movia o foco; após reboot o
launcher recebia `su: uid 10039 not allowed to su` e ficava sem eixos.

**Causa raiz do HAT (bug real de leitura, não só da injeção).** O kernel entrega o toque
de HAT como press+release no mesmo report (`ABS_HAT0X 1` seguido de `0` antes do SYN).
O `HatDebounce` de 30 ms exigia uma segunda leitura para confirmar o press; ao ver o `0`
descartava a pendência inteira, então *todo toque curto* (inclusive de dedo) sumia — só
um HAT segurado por mais de 30 ms funcionava. Evidência de dispositivo: após remover o
debounce, o mesmo pacote injetado passou a mover o foco.

**Decisão.** `REV12`: valor de HAT aplicado direto, sem debounce. `HAT0` é digital
(−1/0/1), não há ruído analógico a filtrar; a supressão de rajada continua no
`DirectionLatch` (200 ms), que já impede alternância rápida. O `HatDebounce` foi removido
(código morto) e o harness passou a fixar o contrato do toque: press+release = um passo.

**Persistência do acesso ao nó.** Descoberta: `/init.rc`, `/ueventd.rc` e
`/ueventd.rtd298x.rc` vivem no **rootfs (ramdisk)** — a regra `/dev/input/event* 0666`
gravada lá sumiu no reboot (verificado: `grep -c` = 0 depois de reiniciar). `/system` é
partição real e persiste. O firmware já executa `/system/etc/init.tvserver.sh` como root
no boot (`service tvserver-setup`, oneshot); o bloco REV12 nesse script roda
`chmod 777 /dev/input/event*` por 15 s (o pad USB pode enumerar depois do boot).
Backup do original: `/data/local/init.tvserver.sh.20261130.bak`. Script reprodutível no
repo: `tools/dev/persist-input-perms.sh` (idempotente, com marcador).
Modo `777` (e não `666`) por decisão do usuário nesta rodada; o nó é recriado a cada
boot, então a permissão ampla vale só para os nós de input e é restaurada pelo script.

**Degradação visível.** `PadRawInput.AvailabilityListener` avisa a Home quando o nó não
abre. A Home mostra o chip âmbar **“Sem controle”** na linha de status (oculto no caso
normal) e registra `Gamepad axes unavailable`; ao voltar a abrir, o chip some e loga
`Gamepad axes available`. Sem isso o app ficava silenciosamente sem eixos.

**Riscos assumidos.** (1) Alteração em `/system` documentada e com backup; reversível
restaurando o `.bak`. (2) `777` amplia leitura/escrita dos nós de input para qualquer
processo — é o que o usuário pediu; (3) toque físico no HAT ainda não testado com o
controle na mão (só injeção evdev e harness); (4) o toast de aviso não foi observado em
captura (o chip persistente foi).

## MUSIC-MENU-01 — Foco do menu "•••" do app Música (2026-11-30)

- **Contexto:** o menu de opções do player "pulava" linhas com o D-pad e ocupava quase toda a
  tela de 720p. Medido no aparelho com `uiautomator dump` a cada DOWN.
- **Decisão 1 — esconder ações indisponíveis em vez de acinzentá-las.** Linha desabilitada não
  é focável, então o `FocusFinder` salta por cima dela: era exatamente a sensação de "pular a
  lista". Alternativa descartada: manter as linhas e aceitar o salto (o problema continua) ou
  deixá-las focáveis (OK não faria nada).
- **Decisão 2 — cadeia de foco explícita (`wireMenuFocusChain`)** em vez de geometria. Vale
  para as teclas reais e para o stick, porque `dispatchSyntheticDpad` usa `focusSearch` na
  janela do diálogo. Também elimina a possibilidade de o foco vazar para a activity atrás.
- **Decisão 3 — compactar para 52 dp de linha** em vez de envolver o conteúdo num `ScrollView`.
  Um diálogo que rola esconde opções e complica o ponteiro/IR; cabendo com folga em 720p, todas
  as opções ficam visíveis ao mesmo tempo.
- **Decisão 4 — `restoreLastSelection` sincroniza a barra do player** com o cartão "Sua faixa".
  A divergência ("Escolha uma música" com capa carregada) era o que dava aparência de tela
  inacabada ao reabrir o app.
- **Decisão 5 — anel de foco fechado nos dois sentidos.** UP na primeira linha leva a
  "Fechar" e DOWN em "Fechar" volta à primeira. O anel anterior (UP da primeira → última)
  só aparecia como bug pelo stick, que injeta um passo por report; com as teclas o Foco
  parecia correto. Alternativa descartada: deixar o `FocusFinder` escolher por geometria —
  "Fechar" está centralizado abaixo das linhas e o salto dependia da coluna do foco.
- **Decisão 6 — tratar `ListView` genérico em `dispatchSyntheticDpad`.** O caso especial da
  lista da biblioteca virou regra geral: se o foco está numa lista (inclusive dentro de
  diálogo), o stick move a seleção em vez de `focusSearch`. Motivo: em "Fila de reprodução"
  e nos diálogos LAN o stick pulava para "Fechar" enquanto as setas rolavam a lista — duas
  sensações diferentes para a mesma tela. Risco assumido: em lista de um único item o passo
  não sai da lista (mesmo comportamento já observado nas teclas).

### 7. Dynamic Bar como ilha unica e interativa (DYNBAR-ISLAND-01, 2026-12-01)

**Contexto:** a Command Bar v2 misturava estado e apresentacao na Activity, nunca recebia
◀ ▶ pelo stick e mantinha P1 sem repaint. O usuario pediu refazer a barra do zero, com
design Apple, leve e interativa.

**Decisoes:**
1. **Uma view, um alvo de foco.** `DynamicBarIsland` (LinearLayout nativo) concentra
   cabecalho, progresso e folha de detalhes. A Activity so entrega o contexto decidido;
   nao existem mais flags/flags de view nem troca de duas variantes (compacta/expandida).
2. **Largura fixa de 396dp, centro da tela.** Garante leitura estavel (sem pulo de layout
   ao trocar estado) e termina em x=838, 2px antes da coluna direita (x=840), 26px depois
   do relogio (x=416). Raio 24 nos dois estados (antes 30 -> 22).
3. **Design contido:** gradiente grafite quase opaco sobre o wallpaper, hairline branca de
   1dp e 2dp no foco, um unico acento por estado (ouro para midia, ciano para noticias/
   Wi-Fi, roxo para Gaming, vermelho para falta de Wi-Fi). Tipografia 17/12sp em vez de
   13-14sp, para leitura a 2-3 m.
4. **Progresso honesto:** a hairline so aparece quando representa posicao de midia ou
   volume; nos demais estados o row fica INVISIBLE (mantem altura, nao vira divisor).
5. **Stick e teclas pelo mesmo contrato.** `handleHorizontal(direction)` e consultado por
   `dispatchSyntheticDpad` antes do `focusSearch`; `onKeyDown` cobre o teclado. Consome a
   tecla somente quando ha midia, para a barra nao virar armadilha de foco.
6. **Volume como P1 curto.** `updateVolumeIndicator` arma 2s e expande a barra; um unico
   `dynBarRefresh` e agendado para o fim do P1 mais curto (volume/manchete), corrigindo a
   expiracao sem repaint.
7. **Custo:** zero dependencias novas, zero Canvas customizado, drawables recriados so no
   construtor, `setText` guardado por `TextUtils.equals`, sem animacao continua e sem
   timer dedicado.


8. **Estado pausado legivel no texto da barra.** Quando a midia esta pausada e existe
   artista, o subtitulo vira `Artista · Pausada` (sem artista: "Pausada" nos dois casos).
   O acento cinza e o titulo esmaecido continuam, mas sozinhos nao davam um estado
   legivel a 2-3 m; com o texto, a prova no stick fica auto-explicativa na captura.
9. **Esquerda usa a regra do player, nao uma regra propria.** A barra so delega
   `skipPrevious()`; por isso, com mais de 45 s de faixa, a primeira esquerda reinicia a
   faixa e a segunda vai para a anterior. Manter a semantica do `MusicPlaybackService`
   evita dois comportamentos para a mesma tecla (Home e Musica).

10. **Drawable nunca compartilhado entre views.** `GradientDrawable` guarda um unico
    `bounds`; no KitKat a view so reaplica `setBounds()` quando o proprio tamanho muda.
    Um fundo reaproveitado por varios chips pintava com bounds vencidos e o chip perdia
    os cantos, parecendo cortado. Cada view recebe a sua instancia (custo: um objeto por
    chip no construtor). Regra para fundos novos: nao reutilizar instancia entre views.

11. **Ponto fraco da injeção sintética (sendevent) para testar a repeticao do stick.**
    A repeticao de skip pelo hold vem do `padAxisRepeat` (MAIN_ACTIVITY: FIRST_DELAY_MS=1100,
    REPEAT_MS=900): agendado uma vez que `handlePadAxis(dx,dy)` define `padAxisX/Y != 0` e
    chama `dispatchSyntheticDpad`; o runnable se reassenta a cada REPEAT_MS enquanto
    `padAxisX/Y != 0`, e para quando o `DirectionLatch` (`PadRawInput`) despacha
    `(0,0)` (release do stick ou retorno ao centro). O `PadRawInput` lê os eixos do
    gamepad conectado diretamente do evdev (`/dev/input/event3` no ShanWan 20bc:5500),
    independentemente do framework; o HAT0 (D-pad) e os sticks ABS_X/Y alimentam o
    `ReaderFilter` e o `DirectionLatch`.

    Injecao sintetica (sendevent) nao replica o hold fisico por dois motivos:
    (a) o controle fisico emite relatorios continuos enquanto o stick esta segurado
    (ShanWan ~250 Hz), o que mantem o latch alimentado; o sendevent so injeta os eventos
    que o script emite, sem o stream de repouso/centro que o hardware fornece;
    (b) sem injetar um release (value voltando a 0 / HAT0 para 0), o `padAxisX/Y` nao
    volta a zero e o `padAxisRepeat` repete **indefinidamente** — ou seja, a injecao
    paga um repeat infinito (risco de rajada) em vez do hold controlado, ou, se injeta
    press+release rapido, Simula apenas toques (1-2 skips) e nao um hold sustentado.
    Logo, nao se pode validar a repeticao pelo hold com sendevent: o resultado e
    enganador (ou infinito, ou toque unico) e nao replica o comportamento do controle
    conectado.

    **Decisao:** a repeticao do stick devera ser testada com o controle USB conectado
    sendo operado fisicamente (hold de ◀/▶ por alguns segundos, com musica tocando e a
    barra em foco), com registro de skips (track name antes/depois via /api/status),
    foco (view hierarchy / dumpsys) e FATAL (logcat -d). A injecao sintetica so serve
    para confirmar o mecanismo de um único passo (FIRST_DELAY transitando antes do
    release) ou para analisar o risco de repeat infinito; nao para validar o hold de
    repeticao. O teste definitivo e manual, com o controle fisico.

## NETFLIX-WIDEVINE-GMS-01 — diagnóstico (2026-12-01)

- **Decisão:** **não instalar Play Store nem tentar Widevine/GMS neste aparelho.**
  Netflix não funcionará: sem Widevine DRM (`/vendor/lib/mediadrm` não existe), sem Google
  Play Services, e a versão instalada exige APIs do Android 5.0+ (API 21+). Adicionar
  Widevine + GMS seria operação de firmware (modificar `/vendor/lib/mediadrm/` e
  `/system/priv-app/`), arriscada, não reversível e fora do escopo do PhilcoOS.
- **Evidência:** logcat mediaserver `Failed to open plugin directory /vendor/lib/mediadrm`;
  `/system/lib/drm` só tem `libfwdlockengine.so`; nenhum pacote GMS/GSF/Vending/auth
  instalado; Netflix referencia `getPackageInstaller`, `getDevices`, `setLetterSpacing`
  (API 21+); Netflix abre e mostra "Não foi possível carregar os dados".
- **Alternativa:** usar YouTube, YouTube TV e SmartTube (já instalados). Para streaming
  protegido, usar dispositivo externo via HDMI2 (PhilcoOS já tem HDMI2 restaurado com
  PlayingSource=17).
- **Estado:** ANALYZED + DEVICE_VALIDATED (diagnóstico completo, sem instalação).

---

## D-CI-01 — CI passa a buildar o módulo ATIVO (ultra-home), não o legado (08/12/2026)
**Fato medido:** o workflow buildava `source/philco-home` (legado congelado, `MainActivity` desabilitada) — o CI nunca validou o produto `com.philco.dynbar`; o commit `2c613fb` dizia "CI verde" para o módulo errado.
**Decisão:** workflow roda `:app:testDebugUnitTest` + `:app:assembleDebug` em `source/philco-ultra-home` (Gradle 8.9 via setup-gradle, SDK 35, triggers `main` + `pad/**` + PR + dispatch). Keystore debug efêmero gerado no CI (`.toolchain/` é gitignored) — artefato de CI nunca instala na TV.
**Reversão:** `git revert` do commit do workflow.

## D-IP-01 — Firmware proprietário Realtek sai do índice git (08/12/2026)
**Fato medido:** `analysis/installed_tv_20170531/` = 19,4 MB de binários Realtek/Philco (framework.dex 9,0M, services.dex 3,3M, TSB_Tv.dex 1,2M, .so, jars) trackeados em repo PÚBLICO.
**Decisão:** `git rm --cached` + `.gitignore analysis/installed_tv_*/`. Arquivos ficam no disco local. **O HISTÓRICO ainda contém os binários** — purga (`git filter-repo` + force-push, reescreve todos os SHAs) só por ordem expressa do dono.
**Risco residual:** enquanto não purgado, os binários seguem acessíveis no GitHub por SHA antigo.

## D-SYNC-01 — Sincronia dos speakers: PLL é o design canônico; teste sobe para o repo (08/12/2026)
**Fato medido:** na thread Qwen do dono havia um "contrato 07/12" com integrador (seek 180 ms, rate 2%, `effDelayTotal`, `spkScaleParams`); a árvore em produção tem PLL puro (`spkSyncParams`, seek 300 ms, rate 1,2%) já robustecido (mediana-5 no drift, guard NaN/rtt, prazos de corpo/upload, caps sid/name, keep-alive 5 s, badge clicável). O teste órfão apontado pela auditoria já estava reconciliado com o PLL na árvore.
**Decisão:** PLL é o canônico. Teste canônico agora NO REPO: `tools/dev/js-tests/pure-sync.test.js` — roda direto contra o Java: `node tools/dev/js-tests/pure-sync.test.js source/philco-ultra-home/app/src/main/java/com/philco/dynbar/remote/RemoteCommandServer.java` → 50/50. Design com integrador NÃO aplicado; reabrir só se medição em device (3+ speakers) mostrar deriva >2%.
**Correções próprias incluídas (build+testes verdes):** snapshot de fila no `playTrack` (corrida: índice da lista antiga casava com `setQueue` lendo o campo de novo dentro do Runnable) e `failedAttempts` vira `AtomicInteger` (volatile não torna `++` seguro com pool elástico).
