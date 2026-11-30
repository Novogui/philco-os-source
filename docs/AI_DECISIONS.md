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
