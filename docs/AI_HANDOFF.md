# REMOTE-TIMEOUT-01 — Central Remota desliga após 7 h (2026-11-30 15:18 -03:00)

## Current state
- Pedido do dono: Central Remota só desligar após **7 horas** de inatividade (antes 30 min).
- **INSTALLED** na TV (`192.168.0.71:5555`), `lastUpdateTime=2026-11-30 15:18:45`. Servidor ativo (HTTP 200).
- APK SHA-256 `05090E315A1A68E67E83B0ACD908F0889948BFF74424C949AD4538CA844D0D73`. Nenhum commit.

## Files modified
- `remote/RemoteCommandServer.java`: `INACTIVITY_TIMEOUT_MS` = `7 * 60 * 60 * 1000` (era `30 * 60 * 1000`). Comentário atualizado.
- `MainActivity.java`: texto do painel "desliga sozinho após 30 min" → "após 7 h" (+ comentário do receiver).

## Results
- `IMPLEMENTED`, `COMPILED` (`BUILD SUCCESSFUL in 13s`), `INSTALLED` (`Success`). Servidor ativo após restart com o novo timeout.
- Não medido o desligamento real de 7 h (impraticável aguardar); mudança é de constante única e o caminho de timeout já existia.

## Next owner
Dono. Nenhuma ação pendente.

# REMOTE-MOVE-01 — Central Remota renomeava ao mover para a mesma pasta (2026-11-30 13:55 -03:00)

## Current state
- Correção **instalada e validada na TV** (`192.168.0.71:5555`) via API HTTP da Central Remota.
- APK `philco-home-release.apk`: SHA-256 `F342809068DF9F666909136F35B1307F512C185D6F90C8754D2A4EEF236B7BB9`.
- `lastUpdateTime=2026-11-30 13:55:26`. Nenhum commit; árvore suja preservada.
- Central Remota deixada ativa (PIN da sessão gerado no servidor; exibido na TV).

## Bug relatado
Dono moveu um arquivo `.txt` para "Downloads" pela Central Remota e o nome virou `nome (2) (2).txt`.

## Root cause
`RemoteCommandServer.moveFiles()` calculava `target = new File(destination, source.getName())`. Arquivos `.txt` já nascem em `Download/PhilcoOS` (ver `parentFor`), e o destino "Downloads" (`destinationFor("download")`) é **a mesma pasta**. Assim `target.exists()` era verdadeiro (o alvo era o próprio arquivo) e `uniqueFile()` gerava `" (2)"`; `renameTo()` então renomeava o arquivo na mesma pasta. Cada clique em Mover somava mais um sufixo. O "0 KB" exibido na UI era só arredondamento (o arquivo tem 73 bytes; nenhum dado foi perdido).

## Fix
Guarda em `moveFiles()`: se `source.getParentFile().getCanonicalPath()` == `destination.getCanonicalPath()`, o arquivo é pulado (contado em `alreadyThere`) em vez de renomeado. Resposta agora inclui `alreadyThere` e a mensagem informa quantos já estavam no destino.

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/remote/RemoteCommandServer.java` (só `moveFiles`).

## Tests executed (TV, API HTTP)
- `POST /api/move` com `dest=download` e o path real `/storage/emulated/0/Download/PhilcoOS/openrouter api key (2) (2).txt` (a mesma pasta) →
  `{"moved":0,"alreadyThere":1,"ok":true,"message":"0 arquivo(s) movido(s) (1 ja estava(m) no destino)"}`.
- Nome inalterado: `ls /sdcard/Download/PhilcoOS/` → `openrouter api key (2) (2).txt`, 73 bytes (não virou `(2) (2) (2)`).
- `/api/files` confirma `size:73`, `name` inalterado.

## Results
- `IMPLEMENTED`, `COMPILED` (`BUILD SUCCESSFUL in 15s`), `INSTALLED` (`Success`), `DEVICE_VALIDATED` via API.

## Risks / notes
- Path real da UI é `/storage/emulated/0/...`; `/sdcard/...` é o mesmo local via symlink, mas o `isDeletable` usa canonical path — testes devem usar o path real de `/api/files`.
- Não foi lido o conteúdo do arquivo de API key do dono (privacidade preservada).

## Next owner
Dono. Nenhuma ação pendente; se quiser, o nome atual `(2) (2)` pode ser normalizado manualmente (não alterado automaticamente para não tocar em arquivo do dono).

# MUSIC-SEEK-NAV-01 — acesso ao Volume e ••• (2026-11-30 12:06 -03:00)

## Current state
- Correção **instalada e validada na TV** (`192.168.0.71:5555`) com `uiautomator`.
- APK `philco-home-release.apk`: SHA-256 `25656AEFF7C2419ADC29CDBBDD6F67A8829525E2A06AF2E3FD9A509EE3EA8CDE`.
- `lastUpdateTime=2026-11-30 12:06:42`. Nenhum commit; árvore suja preservada.
- TV deixada na Música, faixa pausada, volume restaurado para 5%.

## Completed work
- Timestamp exige OK para entrar no ajuste; fora dele, LEFT/RIGHT navegam (toggle ← timestamp → Volume → `•••`).
- Navegação fora do ajuste usa `focusSearch()` + `requestFocus()` (o `SeekBar` nativo também consome setas).
- **Gate do gamepad** em `dispatchSyntheticDpad()` exige `seekAdjusting` — este trecho havia sido **perdido por edição concorrente** (fonte sobrescrita às 11:21) e foi reaplicado.
- `updateSeekAffordance()` agora é chamado na criação (após `wireNavigation()`), então o `contentDescription` já nasce no texto novo.
- `contentDescription` padrão corrigido na linha de criação do seekBar.

## Root cause da falha anterior ("vai o tempo de qualquer maneira")
1. Edição concorrente sobrescreveu a fonte às 11:21, revertendo o gate `seekAdjusting` do gamepad.
2. O `contentDescription` novo só era aplicado no `onFocusChange`; sem faixa/foco o dump mostrava o texto antigo, dando falsa impressão de APK velho.
3. O `uiautomator dump` falha com `could not get idle state` enquanto a faixa toca (tick de 1 s) — pausar a faixa resolve o dump.

## Tests executed (TV, faixa carregada, volume mutado durante o teste)
- Reproduzir → RIGHT → **Próxima faixa** → RIGHT → **Tempo da faixa** → RIGHT → **Volume** ✓
- Volume → RIGHT → **••• (Opções de música)**; LEFT volta Volume → timestamp ✓
- OK no timestamp → foco vira **"Ajustando tempo… OK conclui"** ✓
- 3× RIGHT no ajuste → elapsed **8:05 → 8:35** (+30 s = 3×10 s) ✓
- OK sai do ajuste → foco volta a "Tempo da faixa…"; RIGHT **navega para Volume e o tempo NÃO muda** (8:35 fixo) ✓
- OK no Volume → abre o slider (2 SeekBars: timestamp + volume) ✓
- OK em ••• → abre diálogo **Fila de reprodução / Excluir faixa selecionada / Excluir faixa atual / Fechar** ✓

## Results
- `IMPLEMENTED`, `COMPILED` (`BUILD SUCCESSFUL in 12s`), `INSTALLED` (`Success`), `DEVICE_VALIDATED` com `uiautomator`.

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/media/MusicActivity.java`.
- Registros: `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_HANDOFF.md`.

## Risks
- Edição concorrente pode reverter o gate do gamepad de novo — revisar o diff antes de qualquer rebuild.

## Next owner
Dono. Nenhuma ação pendente; se o comportamento regredir, verificar primeiro se a fonte ainda contém `seekAdjusting` no `dispatchSyntheticDpad()`.

# D-PAD-FIX-01 — conserto do controle em diálogos (2026-11-30 03:56 -03:00)

## Current state
- **Tarefa/agente:** AGY (Beam Max) — correção pontual do D-pad sintético (stick/HAT do gamepad) dentro dos diálogos da Home.
- **Branch/base:** `main` @ `459a9fc`; árvore suja preservada (outra sessão editou o mesmo arquivo às 03:40 para remover o tilt 3D — essas linhas **não** são desta tarefa).
- **Commit:** nenhum. **Instalação:** nenhuma.
- **APK:** `com.philco.ultra777.home`, versionCode `7778`, versionName `1.0.0-ultra777`; SHA-256 `4AC9DEFF9A18C857A867107AA3D9539017A10099B57DCCDA8B1910956356B9B9`; 4.037.190 bytes.
- **Device state:** `adb devices` sem dispositivos anexos; TV **não** foi testada.
- **Selected source:** `settings system PlayingSource=17` (HDMI 2) é o último registro conhecido em docs; não foi relido nesta rodada.
- **Home launcher state:** PhilcoOS segue como launcher padrão; não foi alterado.

## Completed work
1. `showModalDialog(final AlertDialog)` passou a `showModalDialog(final Dialog)` para aceitar os diálogos customizados.
2. Registro como `activeModalDialog` em: Central Remota, seletor de foto de parede, prompt de host Moonlight, diálogo de lançamento do Moonlight, diálogo "retomar música?", ações de energia, confirmação de energia e menu de jogo (4 ombros). `OnDismissListener` limpa o registro.
3. `showPowerActions()` fecha o Quick Controls antes de abrir o menu/confirmação de energia — evita duas janelas vivas competindo pelo D-pad.
4. `dispatchSyntheticDpad()` deixou de usar a cadeia fixa de `else if`: novo `pickDpadWindow()` escolhe a janela que **contém o foco**; sem foco em nenhuma, usa a última janela registrada e, por fim, a da Home.
5. `dialogContent()` + `firstFocusable()` re-semearam o foco no primeiro filho focável visível do diálogo quando a janela está sem foco (antes só semeava `tile_smarttube`/app drawer).
6. MENU **não** foi alterado: continua em `launchSettings()` (decisão do dono em 30/11).

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java` (o diff atual tem 89 inserções/72 remoções, incluindo alterações concorrentes de terceiros; as desta tarefa são as seis listadas acima).
- Backup criado: `source/philco-home/src/com/philco/ultra777/home/MainActivity.java.bak-dpad-20261130-0355` (313.411 bytes).
- `docs/AI_DECISIONS.md`, `docs/AI_HANDOFF.md`, `docs/AI_TEST_RESULTS.md`, `docs/BEAM_MAX_UIUX_ADDITIONS_20261130.md` (registro/revisão documental).

## Tests executed
- `gradle.bat assembleRelease --console=plain --offline` → `BUILD SUCCESSFUL in 6s`, sem `error:`.
- `git diff --check` no arquivo alterado → sem erros de whitespace.
- `aapt dump badging` no APK gerado → `versionCode='7778'`.
- `adb devices` → lista vazia; nenhum teste no device executado.
- Verificação de integridade do arquivo: 5.972 linhas CRLF, 0 caracteres de substituição U+FFFD; `isEdgeOf` (código auxiliar descartado) removido — 0 referências.

## Results
- `IMPLEMENTED` para as seis mudanças acima.
- `COMPILED` + `OFFLINE_VALIDATED` para o build de release.
- `DEVICE_VALIDATED` / `VISUALLY_CONFIRMED`: **não executado**. A correção lógica está compilada, mas o comportamento real do stick nos diálogos depende da TV.

## Problems found
- A cadeia antiga priorizava status → quick controls → joystick → modal; com janelas sobrepostas, o D-pad podia ir para a janela errada.
- Diálogos construídos diretamente com `.show()` não eram registrados; o analógico continuava movendo os tiles da Home.
- Quando um diálogo abria sem view focada, `focused == null` e não havia semente fora do drawer → nenhum movimento era aplicado.

## Risks
- Sem device, não há evidência de que o anel de foco apareça corretamente nos diálogos nativos do `AlertDialog` (botões). Mitigação: teste obrigatório na TV antes de qualquer instalação.
- O arquivo está sendo editado por outra sessão: qualquer continuação deve começar com `git status` e diff.
- A correção é pontual; o `SurfaceHost` do documento de arquitetura ainda não existe. Não confundir as duas entregas.

## Next owner
Dono (liberar a TV) → Codex/AGY para validação no device; depois Codex para a Fase 0 completa do documento de arquitetura.

## Next exact action
Com a TV conectada: `adb connect 192.168.0.71:5555`, instalar o APK (`adb install -r`), abrir cada um dos 8 diálogos registrados e segurar cada direção do stick/HAT por 5 s, conferindo que os tiles da Home **não** se movem; depois registrar `DEVICE_VALIDATED` com log/screenshots. Sem TV, **não** instalar e não promover a mudança.

# BEAM-MAX — arquitetura das novas UI/UX (2026-11-30 03:45 -03:00)

## Current state
- **Tarefa/agente:** AGY (Beam Max) — arquitetura, sem implementação.
- **Branch/base:** `main` @ `459a9fc`, árvore suja. Outra sessão editava `MainActivity.java` às 03:40:53 (remoção do tilt 3D); números de linha do documento são aproximados.
- **Entrega:** `docs/BEAM_MAX_UIUX_ADDITIONS_20261130.md` (documento único, propostas priorizadas, contratos Java, orçamento de memória, fases).
- **Escopo recusado de propósito:** novo "Hub de Ajustes" (duplicaria Quick Controls) e EPG sem fonte de dados provada.

## Completed work
1. Mapa real das superfícies existentes com evidência de arquivo/linha (Home, dock, Dynamic Bar legada, Quick Controls, app drawer, Central Remota, Diagnóstico, Gaming, transferência).
2. Arquitetura da camada `SurfaceHost`/`SurfaceChrome`/`PhilcoTokens` e troca da cadeia de janelas do D-pad sintético por uma consulta única.
3. Seis superfícies especificadas com geometria 1280×720, grafo de foco, contratos Java, custo e critérios de aceite.
4. Orçamento de memória ancorado nas medições reais (PSS 20.712–41.060 kB; 456.492 kB totais).

## Files modified
- `docs/BEAM_MAX_UIUX_ADDITIONS_20261130.md` (novo)
- `docs/AI_DECISIONS.md`, `docs/AI_HANDOFF.md` (registro desta rodada)

## Tests executed
- Nenhum: trabalho de arquitetura. Nada compilado, instalado ou executado no device.

## Results
- `ANALYZED` para o mapa de código e as restrições de plataforma.
- Nenhum `IMPLEMENTED`, `COMPILED`, `INSTALLED` ou `DEVICE_VALIDATED`.

## Problems found
- `ui/DynamicBar*` e `ui/DiagnosticsPanel.show()` existem e compilam, mas não estão montados/chamados na Home — código morto que viraria um terceiro modelo de notificação sem decisão.
- `dispatchSyntheticDpad()` depende de uma cadeia fixa de diálogos; qualquer superfície nova não registrada deixa o controle analógico mudo dentro dela (classe de bug já vista no app drawer).
- Não há fonte de grade de canais no app; EPG fica bloqueado até prova.

## Risks
- Trocar MENU de "Ajustes nativos" para "Central de Comando" mexe em caminho provado (mitigado por preferência de rollback).
- Todas as fases tocam o mesmo arquivo (`MainActivity.java`), hoje em edição concorrente: execução tem de ser sequencial.

## Next owner
Dono (decisão A sobre MENU) e depois Codex para a Fase 0.

## Next exact action
Após autorização, criar `ui/PhilcoTokens.java`, `ui/SurfaceHost.java` e `ui/SurfaceChrome.java`, trocar a cadeia do D-pad por `surfaceHost.currentWindow()` e registrar os cinco diálogos legados sem alterar conteúdo; backup antes, `tools/dev/build.sh` depois, sem `install` até a TV estar livre.

# HOME-POLISH-01 — correção do MainActivity e acabamento da Home

## Current state
- **Tarefa/agente:** HOME-POLISH-01 · Codex/OpenCode, implementação e integração · 2026-11-29 18:19 -03:00.
- **Branch/base:** `main` · `46fa527da6407eac5afe2372efeb8f4e6903adbe`.
- **Objetivo:** corrigir o `MainActivity.java`, melhorar o acabamento visual da Home e preservar as funções e a geometria já validadas.
- **Trabalho preexistente:** alterações staged de Dynamic Bar, Diagnóstico, música, notícias e documentação foram preservadas; nenhum reset/clean/commit foi feito. O marcador `RASCUNHA` anterior permanece no arquivo.
- **Dispositivo:** `192.168.0.71:5555` indisponível (`focus`: device not found; `connect`: timeout 10060). Fonte Realtek, estado do HOME e tela atual não foram consultados nem alterados; não se infere o estado atual da TV.
- **APK candidato:** `versionCode 7778` · `1.0.0-ultra777` · 4.037.216 bytes · SHA-256 `F503250042CDC0D9D945A35C777322CDD5C57D93C60509A36C3DC23EEE22AB90`.
- **Arquivo arquivado:** `output/releases/philco-home-HOME-POLISH-F5032500-20261129.apk`; cópia com hash idêntico ao build.

## Completed work
1. **MainActivity:** `createHome()` reindentado e comentários corrigidos; quebras malformadas `CR CR LF` normalizadas para `LF`. Antes: 5.954 ocorrências no blob de base; depois: zero `CR` no arquivo. Backup `MainActivity.java.bak-home-polish-20261129-1730` preservado.
2. **Contraste e identidade:** relógio, clima, atalhos e dock passaram a usar gradientes estáticos grafite/azul-petróleo com filetes dourados discretos. Nenhum blur, dependência ou asset novo.
3. **Dock:** títulos 12→13sp e subtítulos 9→10sp; caption agora mostra nome + função em uma cápsula escura e só aparece com um tile focado. Ordem, IDs, ações, 9 tiles e geometria 1040×110 preservados.
4. **Clima:** cidade 16→17sp, condição 11→12sp; chips `Máx.`/`Mín.` empilhados em 76×18dp para não cortar os rótulos. Dados Open-Meteo e ações inalterados.
5. **Foco:** ao ocultar o mini-player focado, `weather_box` recebe o foco em vez de ele poder cair na raiz. Revisão estática independente final: **APROVADO**.
6. **API 19:** acesso restante ao `WifiManager` no painel de status agora usa `getApplicationContext()`; removido o `WifiManagerLeak` correspondente e a busca duplicada `weather_box` apontada pelo lint.

## Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md` (somente registros desta sessão nesta rodada)
- **Inspecionados sem edição funcional:** `AuroraBackdropView.java`, `TvGlyphView.java`, `tools/dev/build.sh`, `docs/PHILCOOS_ULTRA_777_DESIGN.md` e capturas `output/after-clean.png` / `home_dock_named_20261129.png`.

## Tests executed
- `bash tools/dev/build.sh`: falhou antes do Gradle porque o wrapper resolveu `JAVA_HOME=/mnt/c/...`; mesmo bloqueio ambiental já documentado.
- Gradle Windows direto, JDK/SDK/Gradle locais: `assembleRelease lintRelease --console=plain --offline` → **BUILD SUCCESSFUL**, 50 tarefas.
- `git diff --check -- MainActivity.java`: sem erros; verificação de bytes: `CR=0`.
- `aapt dump badging`: pacote `com.philco.ultra777.home`, code 7778, min/target API 19.
- `zipalign -c 4`: PASS. `apksigner verify --min-sdk-version 19`: exit 0, v1=true, v2/v3=false, mesmo certificado SHA-256 `b52e3604...f9aa`.
- Revisão estática independente do diff final: nenhum problema real nos trechos alterados; veredito APROVADO.

## Results
- **ANALYZED / IMPLEMENTED / COMPILED / OFFLINE_VALIDATED** para as mudanças acima.
- `lintRelease` concluiu; relatório final `source/philco-home/build/reports/lint-results-release.txt`: **12 errors, 143 warnings** legados/permitidos por `abortOnError false` (antes nesta rodada: 13/144). Sem ocorrências de `NewApi`, `DrawAllocation`, `CutPasteId` ou `WifiManagerLeak` no relatório final. Não se declara lint limpo.
- **Não houve** `INSTALLED`, `DEVICE_VALIDATED` ou `VISUALLY_CONFIRMED`; nenhuma tecla foi injetada e nenhum APK foi instalado.

## Problems found
- O blob de base continha `CR CR LF` em todo o `MainActivity.java`, causando diff de arquivo inteiro e falsos trailing whitespaces.
- Os chips de máxima/mínima tinham apenas 44dp por linha e não comportavam rótulo + valor + padding.
- Ocultar o mini-player focado não tinha fallback explícito de foco.
- O wrapper de build continua incompatível com este ambiente `/mnt/c`; usar o Gradle Windows direto até correção separada do wrapper.

## Risks
- Contraste, caption e chips ainda precisam de confirmação visual na TV real; compilação e revisão geométrica não substituem essa evidência.
- O APK inclui também o trabalho preexistente já staged no workspace; este handoff não reivindica autoria nem nova validação desses recursos.
- Os 12 erros/143 avisos de lint permanecem registrados e não foram ocultados; vários são constantes OEM/permissão intencional, mas exigem triagem separada.

## Next owner
Codex, com a TV ligada e livre; depois Antigravity/revisão visual se disponível.

## Next exact action
Executar `tools/dev/tv.sh connect && tools/dev/tv.sh focus`. Somente se a Home estiver livre, instalar `output/releases/philco-home-HOME-POLISH-F5032500-20261129.apk` com `adb install -r`, restaurar/confirmar PhilcoOS como HOME e capturar 1280×720. Verificar caption ao trocar todos os tiles, `Máx.`/`Mín.`, contraste e o caso player focado → parar/remover faixa → foco no clima. Não alterar fonte, volume ou firmware durante esse smoke test visual.

---

## 2026-11-29

- **Código:** rascunha isolada dos comentários mock em `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`.
- **Revisão feita:** nenhuma revisão de funcionalidade nesta rodada. Apenas um marcador de rascunha foi inserido para que os comentários mock fiquem separados do commit de revisão de olhos-frescos da Home.
- **Destino decidido:** o trecho mock não entra no commit de Home. Fica como rascunha isolada, fora do commit de revisão da Home (dock/legenda/jogo/player/música/menu/layout).

### Commit de rascunha
- Hash: `ba5ff0fe8887a8c182a58dc3e364c55931e2be4c`
- Branch: `main`
- Mensagem: `rascunha: isolar comentários mock_review em MainActivity.java`
- Arquivo da rascunha: `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- Escopo pretendido: comentário only; sem dock, legenda, jogo, player, música, menu ou layout.

### Próximo limite claro
- Próximo commit adicional (revisão de olhos-frescos da Home) não pode incluir o trecho mock.
- Se surgir qualquer dúvida sobre o que vai no commit de Home, usar este registro como referência.

## Sessão 2026-11-29 — lote offline (Dynamic Bar, Favoritar, isNoise, Diagnóstico)

### Current state
- **Base commit:** `ba5ff0fe8887a8c182a58dc3e364c55931e2be4c` (branch `main`).
- **APK:** `versionCode 7778` · `1.0.0-ultra777`, 4.038.046 bytes, SHA-256 `0a3b871ae179ecc7ab4c9bfcb39953dd01b8023c87047e737e28f1b9ccfd3851`.
- **TV:** fora do ar. `tools/dev/tv.sh focus` e `connect` falharam (`device 192.168.0.71:5555 not found` / timeout 10060). Nenhuma tecla injetada, nenhum APK instalado.
- **Árvore:** já havia trabalho de outro agente staged em `docs/AI_HANDOFF.md` e `docs/AI_DECISIONS.md` (redução grande). Não foi tocado. Backups `*.bak-<tema>-20261129` criados antes de cada edição.

### Completed work
1. **Dynamic Bar Fase 1 passo 2** — `DynamicBarController` + `DynamicBarView` novos. View montada ao lado da atual, `GONE` por padrão (flag `dynbar_compare_view`), `focusable=false`. P0/P1/idle alimentados pelos setters existentes; timer cancelado no `onDestroy`.
2. **Pill "Favoritar"** — `favoriteButton.setId(View.generateViewId())` mais saídas UP/DOWN/LEFT/RIGHT explícitas em `wireNavigation()`. Antes `list.setNextFocusLeftId(NO_ID)` caía no FocusFinder geométrico.
3. **Filtro `isNoise`** — array `politicsContext` com termos partidários inequívocos; pauta de mercado ("política monetária", "governo", "câmara") preservada de propósito. Cache já refiltra em `loadCached()`.
4. **Painel de Diagnóstico** — `DiagnosticsPanel` + `DiagnosticsFormat`: identidade, uptime, fonte Realtek, PSS/heap, Wi-Fi sem SSID/MAC, IP, quedas, SHA-256 em thread de fundo, export sanitizado, botões com `nextFocus` explícito. Abertura por MENU long-press e por "Diagnóstico (i)" no Quick Controls; fechamento em `onPause`/`onDestroy`/`ACTION_SCREEN_OFF`. Contador de quedas encadeado no `MainActivity` e nos dois serviços.

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- `.../home/ui/DynamicBarController.java` (novo), `.../home/ui/DynamicBarView.java` (novo)
- `.../home/media/MusicActivity.java` (+ `.bak-favorite-20261129`)
- `.../home/NewsRepository.java` (+ `.bak-isnoise-20261129`)
- `.../home/ui/DiagnosticsPanel.java` (novo), `.../home/ui/DiagnosticsFormat.java` (novo)
- `.../home/remote/RemoteCommandService.java`, `.../home/media/MusicPlaybackService.java` (+ baks)
- `tools/diag_harness/com/philco/ultra777/home/ui/DiagnosticsFormatHarness.java` (novo)

### Tests executed
- `assembleRelease --offline` via Gradle direto (o wrapper falha neste PowerShell porque resolve `$ROOT` como `/mnt/c/...`): **BUILD SUCCESSFUL**.
- Harness Dynamic Bar: `RESULT ALL PASS (32 checks passed)`.
- Harness DiagnosticsFormat: `RESULT ALL PASS (20 checks passed)`.
- `tools/dev/tv.sh focus` / `connect`: falharam; TV indisponível.

### Results
- `IMPLEMENTED` + `COMPILED` + `OFFLINE_VALIDATED` para os quatro itens.
- Nenhum `INSTALLED`, `DEVICE_VALIDATED` ou `VISUALLY_CONFIRMED` nesta sessão.
- **Git:** arquivos de código deixados no index (`git add`), mas o `git commit`
  foi negado pelo harness de permissões. Não houve bypass. O commit das mudanças
  de docs staged pelo outro agente também foi evitado (usar `git commit --only
  <paths>` quando a permissão for liberada).

### Problems found
- `ui.X` não resolveu dentro de `MainActivity` neste compilador; nome totalmente qualificado `com.philco.ultra777.home.ui.X` resolveu.
- `DynamicBarView` não pode fazer cast de `LayoutParams` para `LinearLayout.LayoutParams` (é filha de `FrameLayout`); altura agora vem do conteúdo.
- `javac` com encoding windows-1252 falhou em acentos; usar `-encoding UTF-8`.

### Risks
- MENU passou a abrir Ajustes no `ACTION_UP` (long-press abre diagnóstico). Se o firmware engolir o long-press, o caminho "Diagnóstico (i)" continua válido.
- Pill de Favoritar agora tem ID novo: baselines de `uiautomator dump` com `resource-id` precisam ser atualizadas.
- `isNoise` continua blacklist incompleta; a manchete exata da pendência não está no repositório. Correção é ampliação conservadora, não prova.
- Painel nunca foi aberto na TV: PSS ainda não conferido com `dumpsys meminfo`, SHA do painel não conferido com o do `build.sh`.

### Next owner
Codex (implementação/integração), com Antigravity revisando estática e contraste.

### Next exact action
Com a TV ligada: `tools/dev/tv.sh connect && tools/dev/tv.sh focus`; se livre, `tools/dev/build.sh install`, abrir o painel por MENU long-press e pelo "i", exportar e comparar SHA/PSS; validar LEFT→Favoritar por `uiautomator dump`. Diálogo da Central Remota (tarefa 1 do `CURRENT_STATE.md`) segue pendente.

## 2026-11-30 — UX flat + supervisão dos modelos

### Current state
- Branch `main`; base commit `459a9fc5b91b03124ceaedb4866a1eb5c27b041b`. Mudanças de código desta tarefa seguem no working tree, sem commit.
- Versão do módulo: versionCode 7778 / versionName `1.0.0-ultra777` (build.gradle, inalterado).
- TV offline: `adb devices` vazio e `192.168.0.71:5555 not found`; nenhum INSTALLED/DEVICE_VALIDATED.
- Home launcher inalterada: package, assinatura e manifest preservados.

### Completed work
1. Home plana: removidos `setCameraDistance`, `setPivotX/Y` e `setRotationY(8f)` do card de horário.
2. Menus Paisagens e Central de Controle planos: removidos `applyMenuTilt` (rotationY 7°) e a moldura `menuShell`/`MENU_SHELL_PAD_DP`; largura dos diálogos em 620/650 dp.
3. Sombras de texto pesadas suavizadas: relógio 4→1,5 dp, legenda do dock 3→1,5 dp, nota do player 5→2 dp.
4. Supervisão dos seis modelos de `opencode.json` (beam-max, reviewer, architect, tester, vision, docs): JSON válido, 6/6 prompts existem, papéis read-only conferidos (`edit/write: deny` em reviewer, architect, tester, vision). Corrigido o comando de build nos prompts de beam-max e tester, que apontavam para um wrapper que falha neste host.

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- `source/philco-home/src/com/philco/ultra777/home/media/MusicActivity.java`
- `prompts/beam-max.md`, `prompts/tester.md`
- `docs/AI_DECISIONS.md`, `docs/AI_HANDOFF.md`

### Tests executed
- `tools/dev/build.sh` → `assembleRelease --offline`: BUILD SUCCESSFUL (37 s). APK 4.037.000 bytes, SHA-256 `e7d775a9d04dc8816df6b4534de6c30d3303f160443d0c6c534229de5c20ef4b`.
- `python -c "json.load(open('opencode.json'))"`: JSON OK; prompts resolvem.
- `adb devices`: lista vazia — device indisponível para install/teste.

### Results
- `IMPLEMENTED` + `COMPILED` para a UX flat.
- Reviewer (papel, exercido nesta sessão): APROVADO COM RESSALVAS — sem merge markers, sem API fora do nível 19, sem novo Handler/receiver; ressalva única é a ausência de verificação no device.
- Tester: BLOCKED (TV offline). Vision: BLOCKED (nenhum screenshot novo; não houve análise de imagem). Architect: mudança localizada em duas Activities, sem cruzamento de módulos.

### Problems found
- `prompts/beam-max.md` e `prompts/tester.md` ensinavam `gradlew.bat assembleRelease --offline`; neste host o wrapper falha e o caminho válido é `tools/dev/build.sh` (toolchain fixo em `.toolchain/`). Corrigido nos dois prompts.
- `docs/AI_DECISIONS.md` (DEC-2026-11-29) cita `ba5ff0f` como commit da rascunha; o objeto existe mas não é alcançável por nenhuma ref, e o marker está em `459a9fc`. Divergência registrada, histórico não reescrito.

### Risks
- Contraste do relógio e encaixe dos dois diálogos sem a moldura de 20 dp não foram vistos na TV.
- Em `MusicActivity` o `dp()` retorna int, por isso a nota do player ficou em 2 dp (1,5 dp não compila).

### Next owner
Codex (integração/device), com `vision` para comparar screenshot com `docs/design/frames_1280x720/`.

### Next exact action
Com a TV ligada: `tools/dev/tv.sh connect && tools/dev/build.sh install`; abrir Home, Paisagens e Central de Controle; capturar `adb shell screencap -p /sdcard/s.png` + `adb pull` e pedir análise ao vision. Commit somente com autorização do usuário.

### Addendum 2026-11-30 03:57 — supervisão detectou edição concorrente
- Outro modelo (opencode) alterou `MainActivity.java` às 03:55:55 durante esta sessão: `showModalDialog(Dialog)` (assinatura ampliada de `AlertDialog` para `Dialog`) aplicado em 6 pontos, registro de `activeModalDialog` no diálogo remoto e novos `pickDpadWindow`/`dialogContent`/`firstFocusable` para o D-pad sintético. Nada foi revertido nem commitado.
- `COMPILED` no estado combinado: `tools/dev/build.sh` → BUILD SUCCESSFUL, APK 4.037.190 bytes, SHA-256 `4ac9deff9a18c857a867107aa3d9539017a10099b57dccda8b1910956356b9b9`.
- Reviewer (achados): (1) BAIXA — `showModalDialog` sobrescreve `setOnDismissListener`; nenhum chamador define listener antes hoje, mas a ordem vira armadilha para código futuro; (2) BAIXA — linhas em branco duplicadas no bloco novo (~5815); (3) nenhuma API acima do nível 19; `firstFocusable` recursivo é limitado pela árvore do diálogo.
- Conflito de processo: dois agentes escrevendo no mesmo working directory (AGENTS.md §5). Recomendação: um único modelo edita por vez ou worktree separado.

### Fechamento da supervisão 04:00–04:28 (2026-11-30)
- Janela monitorada por script (`tmp/supervision_0428.log`), 81 arquivos em `source/`, `docs/` e `prompts/`. Nenhuma alteração de código entre 04:00 e 04:28; só docs (04:02–04:03), escritos pelo modelo que implementou D-PAD-FIX-01.
- `COMPILED` no fechamento: `tools/dev/build.sh` → BUILD SUCCESSFUL (6 s), APK 4.037.190 bytes, SHA-256 `4ac9deff9a18c857a867107aa3d9539017a10099b57dccda8b1910956356b9b9`; `MainActivity` inalterado desde 03:55:55 e `MusicActivity` desde 03:41:35.
- D-PAD-FIX-01 confere com o código: 8 chamadas de `showModalDialog` + 1 definição, backup `MainActivity.java.bak-dpad-20261130-0355` presente.
- Correção de evidência: `AI_TEST_RESULTS.md` (04:02) registra o comando como `gradle.bat assembleRelease --console=plain --offline`; nesta máquina o build válido é o Gradle de `.toolchain` via `tools/dev/build.sh`. Registro preservado; comando correto anotado aqui.
- Pendências: `INSTALLED`, `DEVICE_VALIDATED` e `VISUALLY_CONFIRMED` seguem bloqueados (TV offline às 04:28).

## 2026-11-30 04:33 — CORR-01: correções da supervisão

### Current state
- Branch `main`, base `459a9fc5b91b03124ceaedb4866a1eb5c27b041b`. UX flat + D-PAD-FIX-01 + CORR-01 no working tree, sem commit.
- APK: versionCode 7778 / `1.0.0-ultra777`, 4.037.236 bytes, SHA-256 `325161cc21c9f08c6051eab810087ddec3532129ece1857a2509b3fe0472c2b7`.
- TV offline (`adb devices` vazio); nenhum `INSTALLED`/`DEVICE_VALIDATED`.
- Home launcher, package e assinatura inalterados.

### Completed work
1. `showModalDialog(Dialog)` agora delega para `showModalDialog(Dialog, OnDismissListener)`: o registro de `activeModalDialog` não descarta mais o listener de quem chama; o overload encadeia um listener extra.
2. Removidas as linhas em branco duplicadas no bloco novo do D-pad sintético.
3. `AI_DECISIONS.md`: correção da referência `ba5ff0f` (sem ref) → marker em `459a9fc`.
4. `AI_TEST_RESULTS.md`: correção do comando de build registrado como `gradle.bat`; o executável neste host é `tools/dev/build.sh`.

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_HANDOFF.md`

### Tests executed
- `tools/dev/build.sh` → BUILD SUCCESSFUL (8 s), APK 4.037.236 bytes, SHA-256 `325161cc...`.
- `git diff --numstat` do `MainActivity.java`: 99 inserções / 73 remoções; CRLF preservado (5.981 linhas).

### Results
- `IMPLEMENTED` + `COMPILED`. Sem device, o comportamento do D-pad e o visual seguem não verificados.

### Problems found
- Registros anteriores citavam `gradle.bat` e o commit `ba5ff0f` sem ref. Nenhum resultado histórico foi reescrito; as correções foram acrescentadas.

### Risks
- O overload novo ainda não é usado por nenhum chamador; é o caminho seguro para chamadas futuras.

### Next owner
Codex/device.

### Next exact action
Com a TV ligada: instalar o APK `325161cc`, abrir os 8 diálogos e segurar cada direção por 5 s com stick/HAT; confirmar Home plana e diálogos sem tilt.

### Addendum CORR-01 — EOL
- `MainActivity.java` normalizado de CRLF para LF (5.981 linhas), alinhado ao `.gitattributes`; o aviso de CRLF do Git desapareceu para o arquivo e o diff ficou em 99+/73-.
- APK inalterado: 4.037.236 bytes, SHA-256 `325161cc21c9f08c6051eab810087ddec3532129ece1857a2509b3fe0472c2b7` (mesmo conteúdo compilado).

## 2026-11-30 04:41 — DEVICE: Home plana validada e data corrigida

### Current state
- Branch `main`, base `459a9fc`; mudanças no working tree (commit pendente nesta rodada).
- APK instalado: 4.037.212 bytes, SHA-256 `4526c9cbfe7c0c39e137192f42604e86228ad6cb4cfd4a96e019308269049cef`, versionCode 7778 / `1.0.0-ultra777`.
- TV online em `192.168.0.71:5555` (Android 4.4.2, `sys.boot_completed=1`). Home launcher e assinatura preservados.

### Completed work
1. Correção da data do card do relógio: dia abreviado + linha única; o segundo trecho era cortado pela borda do card.
2. Validação visual da Home plana e dos diálogos Paisagens/Central de Controle no aparelho.
3. Validação D-pad com chaves reais: entrada, navegação dentro do diálogo e retorno de foco ao chip que abriu.

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`
- `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_HANDOFF.md`

### Tests executed
- `tools/dev/build.sh install` → BUILD SUCCESSFUL + `Success`.
- `adb shell screencap` + `uiautomator dump` antes/depois da correção.
- `adb logcat -d` sem `FATAL`/`AndroidRuntime` do pacote; `Displayed ... +1s134ms`.

### Results
- `IMPLEMENTED` + `COMPILED` + `INSTALLED` + `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` para Home e os dois diálogos.

### Problems found
- O corte da data existia antes da remoção do tilt; só apareceu na captura em 1280×720.

### Risks
- Stick/HAT do controle (caminho `dispatchSyntheticDpad`) não foi exercitado fisicamente; só teclas via ADB.
- Nenhuma medição de PSS/frame time nesta rodada.

### Next owner
Codex (device), vision para comparação com `docs/design/frames_1280x720/`.

### Next exact action
Abrir Paisagens com o controle físico e segurar cada direção por 5 s; conferir o stick/HAT nos dois diálogos e medir PSS antes/depois.
- Commits desta rodada: `9a53d7b` (código) e `fddbcf8` (docs); árvore limpa para `source/` e `docs/` exceto `ui/DynamicBarController.java`, que já estava modificado antes desta sessão e ficou fora dos commits.

## 2026-11-30 04:56 — rodada de fechamento: DynamicBar, eixo/HAT e varredura visual

### Current state
- Branch `main`. Commits desta rodada: `9a53d7b` (Home plana), `fddbcf8` + `ea91bb6` (docs), `f71d08b` (DynamicBar), `546542e` (harness) e o commit de docs que contém esta entrada.
- APK instalado: 4.037.212 bytes, SHA-256 `4526c9cbfe7c0c39e137192f42604e86228ad6cb4cfd4a96e019308269049cef`, versionCode 7778 / `1.0.0-ultra777`.
- TV online (`192.168.0.71:5555`, Android 4.4.2). `MainActivity` em foco; Home launcher e assinatura preservados.
- Árvore: nenhum arquivo rastreado modificado em `source/` após `546542e`. Seguem não rastreados artefatos anteriores desta e de outras sessões (`docs/*.md` de planejamento e `tools/dev`, `tools/dynbar_harness`), não produzidos nesta rodada.

### Completed work
1. `ui/DynamicBarController.java` resolvido: mantido (não revertido) porque corrige o reagendamento do timer; commit próprio com justificativa. Não é visual e o `DynamicBarView` v2 não está montado.
2. Prova de eixo real no aparelho: `ABS_X` injetado no nó do gamepad move o foco da Home; leitor evdev confirmado no logcat.
3. HAT: `ABS_HAT0X` injetado é visível no `getevent` mas não move o foco em nenhum dos dois caminhos; coberto por harness JVM 31/31 e registrado como não validado.
4. Varredura visual com estado mutado e diálogos abertos: nenhum texto cortado em cards/diálogos; único overlap é o OSD de volume do sistema sobre o rodapé da Central (UI do firmware).

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/ui/DynamicBarController.java`
- `tools/pad_harness/com/philco/ultra777/home/PadAxisLogicHarness.java` (novo)
- `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_HANDOFF.md`

### Tests executed
- `tools/dev/build.sh install` → BUILD SUCCESSFUL + `Success` (APK acima).
- `adb shell input keyevent` + `uiautomator dump`: D-pad real, foco e retorno em Paisagens/Central.
- `sendevent` de `ABS_X` no gamepad → foco mudou; `sendevent` de `ABS_HAT0X` → foco não mudou.
- `tools/pad_harness`: 31/31 PASS. Harness do árbitro: 32/32 PASS.
- `adb logcat`: sem `FATAL`/`AndroidRuntime` do pacote.

### Results
- `IMPLEMENTED` + `COMPILED` + `INSTALLED` + `DEVICE_VALIDATED` (D-pad e eixo analógico) + `VISUALLY_CONFIRMED` (Home, Paisagens, Central, estado mutado).
- `BLOCKED` para HAT injetado/físico.

### Problems found
- Após reboot o app não abre o nó evdev do gamepad (`su` negado ao uid 10039), então os eixos dependem do fallback do framework, que neste firmware não entrega MotionEvents de joystick — analógicos/HAT ficam mudos até um `chown/chmod` root manual. Comportamento observado, não corrigível pelo app sem privilégio.
- Injeção de HAT via evdev não é absorvida pelo leitor do app, mesmo aparecendo no `getevent`.

### Risks
- Controle físico (stick/HAT reais) segue sem teste humano; até lá o caminho do gamepad não pode ser promovido.
- Sem medição de PSS/frame time nesta rodada.

### Next owner
Codex/device com o controle em mãos.

### Next exact action
Com o gamepad físico: abrir Paisagens e a Central e mover com stick e HAT; confirmar foco e retorno. Se o HAT falhar no controle real, instrumentar `PadRawInput` com log de código/valor antes de qualquer mudança.

### Fechamento da rodada (2026-11-30 04:56)
- Reinstalado o APK do commit atual (`f4a99f3`): `tools/dev/build.sh install` → BUILD SUCCESSFUL + `Success`, 4.037.212 bytes, SHA-256 `4526c9cbfe7c0c39e137192f42604e86228ad6cb4cfd4a96e019308269049cef` — idêntico ao anterior, porque o `DynamicBarController` não entra no APK release (nenhuma referência).
- Pós-instalação: `MainActivity` em foco, HOME continua abrindo o PhilcoOS (launcher padrão preservado) e `FATAL EXCEPTION` = 0 no logcat.
- Capturas finais: `output/captures/home_flat_final_20261130.png`, `output/captures/paisagem_flat_final_20261130.png`, `output/captures/central_controle_mudo_20261130.png`.
- Árvore rastreada limpa em `main` (sem diff em `source/`, `docs/` ou `tools/`); seguem apenas artefatos não rastreados de sessões anteriores.

## PAD-02 — controle de gamepad completo e persistente (2026-11-30 05:22)

### Current state
- Branch `main`; último commit desta rodada: ver `git log` (código, tool e docs em commits
  separados). APK 4.037.437 bytes, SHA-256
  `475dd17de49269960e47f59687adaac00ada8a82d1aa7a6a068dfc14b9884f65`, instalado e em foco.
- TV Android 4.4.2: após reboot, `event3`/`event4` ficam `777` por script de boot;
  `PadRawInput` abre o nó sem nenhum comando manual; HOME continua PhilcoOS.

### Completed work
- REV12 no `PadRawInput`: HAT aplicado direto (o debounce descartava toques reais
  press+release no mesmo report); `HatDebounce` removido; latch mantido.
- Aviso de disponibilidade + chip “Sem controle” na linha de status da Home.
- `tools/dev/persist-input-perms.sh`: grava o `chmod 777 /dev/input/event*` no
  `/system/etc/init.tvserver.sh` (executado pelo service `tvserver-setup` no boot).

### Files modified
- `source/philco-home/src/.../PadRawInput.java`, `.../MainActivity.java`
- `tools/pad_harness/.../PadAxisLogicHarness.java` (27 checks)
- `tools/dev/persist-input-perms.sh` (novo)
- `docs/AI_DECISIONS.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_HANDOFF.md`

### Tests executed / Results
- Harness JVM: ALL PASS 27/0. Device: reboot sem root manual, nó 777, stick e HAT movendo
  foco, HOME ok, 0 FATAL, chip de degradação aparecendo/sumindo conforme permissão.

### Problems found
- `ueventd`/`init` no rootfs (ramdisk) não persistem — regra 0666 perdida no reboot.
- Debounce de 30 ms engolia toque de HAT (causa raiz do “HAT não move foco”).

### Risks
- HAT com press físico real ainda não testado; janela de 15 s do chmod no boot cobre
  enumeração tardia do USB, mas um pad conectado muito depois do boot não é liberado.
- `/system` modificado (backup `/data/local/init.tvserver.sh.20261130.bak`); `777` amplia
  acesso aos nós de input. Reversão: restaurar o backup e reiniciar.
- Toast de aviso não visto em captura (o chip persistente foi confirmado).

### Next owner / Next exact action
- Codex: conectar o controle físico e confirmar HAT/analógico com presses reais; medir
  PSS/frame time da Home com o leitor evdev ativo.

## MUSIC-MENU-01 — Menu "•••" do app Música: foco sequencial e layout compacto

- **Agent / role:** Codex (implementação + dispositivo). **Date:** 2026-11-30 15:45.
- **Branch / base:** `pad/rev13-close-gaps` @ `62055e1`. A árvore já estava suja com
  `MainActivity.java`, `RemoteCommandServer.java` e docs de outra frente; nada disso foi
  alterado por esta tarefa.

### Current state
`DEVICE_VALIDATED`. O menu "•••" navega linha por linha, sem saltos e sem vazar da janela;
o layout caiu de ~683 px para ~380 px de altura na tela de 720p.

### Completed work
- Reproduzido no aparelho: com nada tocando, o menu mostrava 8 linhas, 3 delas cinzas
  (não focáveis). O `FocusFinder` saltava essas linhas — DOWN ia de "Reprodução aleatória"
  direto para "Excluir faixa selecionada", e o diálogo ocupava quase a tela inteira.
- `showMoreMenu` só monta linhas de ações disponíveis (sem faixa carregada, "Detalhes",
  "Favoritos" e "Excluir faixa atual" simplesmente não entram), então todo item visível é
  visitado pelo D-pad.
- Novo `wireMenuFocusChain`: cadeia explícita `nextFocusUp/Down` entre as linhas, primeira
  volta para a última, última entrega o foco a "Fechar", e LEFT/RIGHT ficam na própria
  linha. Vale para teclas reais e para o stick (`dispatchSyntheticDpad` usa `focusSearch`
  na janela do diálogo).
- Linhas mais baixas (52 dp, margem 5 dp), cabeçalho 38 dp, "Fechar" 40 dp: o menu agora
  cabe com folga vertical em 1280×720/160 dpi.
- `restoreLastSelection` também preenche a barra do player: antes o cartão "Sua faixa"
  mostrava a última música e a barra inferior continuava em "Escolha uma música".

### Files modified
- `source/philco-home/src/com/philco/ultra777/home/media/MusicActivity.java`
- `docs/AI_HANDOFF.md`, `docs/AI_TEST_RESULTS.md`, `docs/AI_DECISIONS.md` (registro)
- Capturas: `output/captures/music-menu-sequential-20261130.png`,
  `music-menu-playing-20261130.png`, `music-player-restore-sync-20261130.png`

### Tests executed / Results
- `assembleRelease --offline`: BUILD SUCCESSFUL; APK 4.038.103 bytes,
  SHA-256 `1771ad3c02c0ccaa5996071a4e5a57eceacfd0575110a619248aff1af3d349b3`; instalado
  com `adb install -r` → `Success`.
- No aparelho, `uiautomator dump` a cada DOWN: sem faixa tocando → 281/338/395/452/512 px
  (4 linhas + Fechar, retorna à primeira); com faixa tocando → 167…561 px em passos de
  57 + Fechar em 569, retornando à primeira linha. Nenhum salto, nenhuma saída da janela.

### Problems found
- O "pulo" não era perda de evento: eram linhas desabilitadas entre as habilitadas, mais um
  diálogo alto demais para 720p.
- `list.getSelectedItemPosition()` pode voltar `INVALID_POSITION` depois de iniciar a
  reprodução; nesse caso "Excluir faixa selecionada" não aparece (comportamento seguro).

### Risks
- Esconder ações indisponíveis muda o texto do menu em relação a builds anteriores; quem
  procurava "Excluir faixa atual" sem nada carregado não encontra mais a linha.
- Cadeia de foco é circular (Fechar → primeira linha), então o menu nunca devolve o foco ao
  player sem BACK/OK — intencional.

### Next owner / Next exact action
- Codex: rodar o mesmo teste com o controle físico (stick) no menu, para confirmar a cadeia
  pelo caminho `PadRawInput` → `dispatchSyntheticDpad`.

### Stick path — fechamento (2026-11-30, 2ª rodada)

- **Status:** `DEVICE_VALIDATED` pelo stick, nos dois estados, mais fechar/reentrar.
- **Dois ajustes que o stick exigiu** (as teclas já passavam):
  1. o anel de foco estava assimétrico — UP na primeira linha ia para a última; agora UP na
     primeira vai para "Fechar" e DOWN em "Fechar" volta à primeira (`wireMenuFocusChain`);
  2. `dispatchSyntheticDpad` só tratava como lista rolável a lista da biblioteca; em listas de
     diálogo o stick escapava para "Fechar". Agora qualquer `ListView` focado rola a seleção,
     o mesmo ramo usado pelas teclas.
- **Build/instalação:** `assembleRelease --offline` BUILD SUCCESSFUL; APK 4.038.182 bytes,
  SHA-256 `f78b3ecc32172fad00bc6c52c5329d18c093d13608a73513b49a6b7d7a340750`; `adb install -r`
  → `Success` (16:16:30).
- **Percurso pelo stick** (`sendevent /dev/input/event3`, segurando ~350 ms): sem faixa
  224→281→338→395→452→Fechar(512)→224 e UP 224→512→452→…→224; com faixa
  139→196→253→310→367→424→481→538→Fechar(598)→139; A em "Fechar" fecha, o foco volta ao
  "•••" e A reabre na primeira linha, seguindo 196→253→310. Fila de reprodução rola com o
  stick e A inicia a faixa; diálogo LAN fica parado no único item focável, como nas teclas.
- **Evidência:** `docs/AI_TEST_RESULTS.md` (entrada da 2ª rodada) e
  `output/captures/music-menu-stick-playing-20261130.png`,
  `music-menu-stick-fechar-20261130.png`.
- **Próximo passo:** commit escopado de `MusicActivity.java` + estes três docs (as mudanças
  pendentes de `MainActivity.java`, `RemoteCommandServer.java` e
  `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` continuam fora).
