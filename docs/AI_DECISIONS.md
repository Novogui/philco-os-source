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
