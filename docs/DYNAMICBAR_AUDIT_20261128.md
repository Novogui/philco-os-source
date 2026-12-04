# PHILCOOS ULTRA 777 — Dynamic Bar: Auditoria (Fase 0)

**Data:** 2026-11-28 07:50–08:05
**Dispositivo:** Philco PH42F10DSGW · Realtek RTD298X · Android 4.4.2 / API 19 · 1280×720 · density 1.0 (1dp = 1px)
**APK em teste:** versionCode 7778 · versionName 1.0.0-ultra777 (build anterior à rodada LOGOS-01)
**ADB:** `192.168.0.71:5555` · Home (`com.philco.ultra777.home/.MainActivity`) em foco
**Escopo desta fase:** SOMENTE leitura. Nenhuma linha de código de produção foi alterada para produzir este documento.
**Status:** `ANALYZED` (código) + `VISUALLY_CONFIRMED` (8 estados reais) · 0 FATAL EXCEPTION / 0 ANR nas sessões de captura.

---

## 1. Onde a Dynamic Bar vive hoje

Toda a implementação está em `source/philco-home/src/com/philco/ultra777/home/MainActivity.java`.
Não existe pacote `ui/`, não existe controller/arbitrator/view separados e **não existe nenhum log com a tag `DynamicBar`** (0 ocorrências no repositório).

| Arquivo:linha | Símbolo | Papel |
|---|---|---|
| `MainActivity.java:256` | `dynamicBar`, `dynamicBarCompact`, `dynamicBarExpanded` | containers da barra |
| `:257` | `dynCompactGlyph`, `dynWifiGlyphExpanded`, `dynVolumeGlyphExpanded` | glifos |
| `:258` | `dynCompactLabel`, `dynWifiLabel`, `dynVolumeLabel`, `dynOutputLabel`, `dynNowLabel` | textos |
| `:258` | `dynClockLabel` | **campo morto** (declarado, nunca lido) |
| `:259` | `dynVolumeTrack`, `dynVolumeFill` | barra de volume |
| `:260` | `dynamicBarExpandedVisible` | estado visual (expandida/recolhida) |
| `:261` | `lastDynVolumeWidth` | cache de largura do fill |
| `:815–899` | `createDynamicBar()` | constrói as duas variantes (compacta + expandida fixa) |
| `:573–578` | inserção na root | `TOP\|LEFT`, `topMargin 28dp`, `leftMargin 352dp` |
| `:964–1094` | `updateDynamicBar()` | **monólito**: decide prioridade E escreve 11 views |
| `:1099–1103` | `dynGetPriority()` | arbitragem P0/P1/P2 por flags |
| `:1106–1143` | `setDynP0Muted/WifiOff/Gaming/Transfer/Remote`, `setDynP1Music/Volume` | API pública de eventos |
| `:919–934` | `expandDynamicBar()` | troca compacta→expandida, `scaleY 0.88→1`, `alpha 0.6→1`, 170 ms, auto-hide 3200 ms |
| `:936–961` | `collapseDynamicBar()` | 190 ms para `alpha 0`, `withEndAction` troca de volta |
| `:301–303` | `dynamicBarHide` | `Runnable` do auto-hide |

Ordem de camadas na root (FrameLayout): `backdrop` (:560) → `content` (:568) → **`dynamicBar` (:578)** → `muteOverlay` (:685) → `idleScreensaver` (:688). A barra fica acima do conteúdo e abaixo do mute/screensaver.

A barra é `setFocusable(false)` + `setClickable(false)`: hoje ela **não participa do D-pad** e não rouba foco.

---

## 2. Pontos de integração (todos os emissores reais)

| Arquivo:linha | Método/campo | Evento | Comportamento real |
|---|---|---|---|
| `MainActivity.java:312–322` | `homePlaybackObserver.onStateChanged` | `PlayerStateRepository` → PLAYING | `expandDynamicBar()` **somente** na transição “não tocava → tocando” com `homeActive`; depois `updateDynamicBar()` |
| `:195–210` | `newsCycleRunnable` | ciclo de 10 s | troca a manchete e chama `updateDynamicBar()` (não expande) |
| `:1865` | clique na faixa de notícias | `refreshNews(true)` | em `:1933` arma `dynP1NewsExpireMs = now + 3000` e chama `updateDynamicBar()` |
| `:2903–2945` | `updateVolumeIndicator()` | leitura Realtek (worker `PhilcoRealtekControls`) | atualiza `lastVolumePercent/lastVolumeMuted` e chama `updateDynamicBar()`; **não** arma P1 de volume |
| `:3238` | `launchMoonlight()` | OK no tile Jogos | `setDynP0Gaming(true)` |
| `:3399`, `:3410` | `cleanupGamingMode()`, `checkGamingModeResume()` | volta do Moonlight | `setDynP0Gaming(false)` |
| `:424` | `onCreate` | marca `PREF_GAMING_MODE_ACTIVE` órfã | `setDynP0Gaming(false)` |
| `:287–297` | `remoteStateReceiver` | broadcast `RemoteCommandService.ACTION_STATE` | `dynRemotePin`, `setDynP0Remote(active)`, `setDynP0Transfer(uploading)`, `updateVolumeIndicator()` |
| `:3606–3609` | `syncRemoteState()` | `onResume` | sincroniza remote/transfer via API estática do serviço |
| `:1157` | `showIdleScreensaver()` | idle 5 min | `dynamicBar.setVisibility(GONE)` |
| `:1190` | `finishDismissIdleScreensaver()` | retorno do saver | `alpha/scaleY = 1` + `VISIBLE` |
| `:919` | `expandDynamicBar()` | guarda | não expande com saver visível |
| `:3094` | `onPause()` | saída da Home | `removeCallbacks(dynamicBarHide)` |
| `:3116+` | `onDestroy()` | fim da Activity | `foregroundHandler.removeCallbacksAndMessages(null)` |
| `remote/RemoteCommandService.java:93–97` | `broadcastState()` | servidor HTTP local | `EXTRA_ACTIVE`, `EXTRA_PIN`, `EXTRA_UPLOADING` |

Chamadas indiretas relevantes: `updateSystemIndicators()` (:2797 → Wi-Fi + volume) roda em `onResume`; `renderNews()` não chama a barra (só o ciclo de 10 s e o refresh).

---

## 3. Máquina de estados REAL (diverge da intenção do código)

### 3.1 P0 — persistentes
Efetivamente funcionais: **Gaming**, **Transferência**, **Central remota (PIN)**.
**Mortos:** `dynP0Muted` e `dynP0WifiOff` nunca recebem `true` — `setDynP0Muted()` e `setDynP0WifiOff()` não têm nenhum chamador no repositório.

### 3.2 P1 — transitórios
Efetivamente funcional: **apenas Notícias** (3 s, disparado pelo clique na faixa).
**Mortos:** `setDynP1Music()` e `setDynP1Volume()` também não têm chamadores → os ramos “Volume N%” e “faixa · tocando/pausada” como P1 são inalcançáveis.

### 3.3 P2 — ocioso
Faixa atual (tocando/pausada) → manchete de notícias → fallback `fonte · saída de áudio [· Sem Wi-Fi]`.

### 3.4 Consequências verificadas
1. **Mudo e “Sem conexão Wi-Fi” nunca aparecem na barra** (o firmware só desenha o ícone de mute no canto; a pílula continua mostrando música).
2. **Volume não gera feedback na barra**: as teclas 24/25 são consumidas pelo firmware (OSD próprio) e não chegam ao `onKeyDown` do launcher — confirmado por logcat (`injectKeyEvent` + `TvManagerService GetMute`, nenhum callback do app) e por screenshot.
3. **P0 não expande**: Gaming/Transfer/Remote apenas trocam o texto da pílula compacta. A expansão só existe para “começou a tocar”.
4. **A variante expandida não tem slot para P0/P1**: ao expandir, o estado persistente (ex.: GAMING) desaparece e dá lugar a volume/saída/Wi-Fi/faixa.
5. **Prioridade P0 é exclusiva**: cadeia `if/else` — com Gaming + Central remota ativos, só o primeiro é exibido. Limpar um não afeta o outro (cada setter escreve sua flag), mas não há composição.
6. **Sem fila**: não existe enfileiramento de P1; expiração de P1 não agenda repaint (só é reavaliada no próximo evento/ciclo de 10 s ou no fim do collapse).

---

## 4. Geometria e tipografia medidas na TV (px = dp)

| Elemento | Valor real | Evidência |
|---|---|---|
| Compacta | `[352,30][652,78]` ≈ **300×48** (`minWidth 260`, raio **30**) | `dyn_home_idle.xml` / `dyn_home_idle.png` |
| Expandida | `[352,28][792,100]` ≈ **440×72** (largura fixa `440dp`, raio **22**) | `dyn_expanded2.png` |
| Folga à direita | **4 px** até a coluna direita (x=796) | idem |
| Glifo compacto | 38×38 com tile radius 12 | `createDynamicBar():828` |
| Glifos da linha expandida | 18×18 (volume, Wi-Fi) | `:849`, `:876` |
| Texto (todos os rótulos) | **13sp** | `:830`, `:841`, `:860`, `:871`, `:891` |
| Track de volume | 84×10, fill 4dp | `:868–874` |
| Truncamentos fixos | saída `maxWidth 96`, SSID `maxWidth 96`, now `maxWidth 400`, compacta `340` | `:857`, `:878`, `:894` |

Cores em uso: `TOKEN_PANEL_FILL #12171D`, `TOKEN_PANEL_STROKE #3A424B`, `TOKEN_GOLD #D9B45E`, `TOKEN_GOLD_LIGHT #F2D68D`, `TOKEN_CYAN #57D6D0`, `TOKEN_TEXT_WHITE #F5F3EE`, `TOKEN_TEXT_DIM #B9C1CD`. Tipografia `sans-serif-medium` / `sans-serif-light`.

> Nota de discrepância documental: `docs/AI_HANDOFF.md` (UI006) registra compacta “max 650 via `maxWidth(574)`” e expandida “570”. O código atual usa `maxWidth(340)` e largura fixa **440**. Prevalece a medição no device (300/440); o registro antigo ficou desatualizado.

---

## 5. Problemas encontrados

| # | Problema | Impacto |
|---|---|---|
| P1 | 4 dos 7 setters públicos são código morto (mute, Wi-Fi off, P1 música, P1 volume) | estados prometidos pela especificação não existem |
| P2 | Expansão só na transição de playback | volume/gaming/notícias não têm o “momento de destaque” |
| P3 | Expandida não representa P0/P1 | expandir esconde justamente o estado persistente |
| P4 | Tipografia 13sp em tudo | ilegível a 2–3 m; a própria spec pede ≥18sp |
| P5 | `maxWidth 96` em saída e SSID | “Alto-falante da..”, “BITTENCOU..” cortados (visto na TV) |
| P6 | Largura fixa 440 com 4 px de folga | não cabe texto maior sem colidir com a coluna direita |
| P7 | Estado + apresentação no mesmo método de 130 linhas | difícil testar/evoluir; 11 views e 7 flags na Activity |
| P8 | Strings e consultas refeitas a cada chamada, inclusive tick de 10 s | churn de GC/layout; `setLayoutParams` no fill de volume |
| P9 | Glifo `MUSIC` para tudo (mudo, Wi-Fi, gaming, notícia) e raio 30↔22 | semântica fraca e “salto” visual ao alternar estados |
| P10 | Nenhum log `DynamicBar`, nenhum teste isolável do árbitro | impossível provar transições sem screenshot |

---

## 6. Dependências que NÃO podem ser removidas

1. `PlayerStateRepository` + `homePlaybackObserver` (fonte única do playback).
2. Contrato de broadcast `RemoteCommandService.ACTION_STATE` + `EXTRA_ACTIVE/PIN/UPLOADING`.
3. Leitura Realtek de volume/mute via serviço `"tv"` + `AudioManager` no `quickControlWorker` (não mover para a UI thread).
4. `WifiSignal` e `updateWifiIndicator()` (barra usa `wifiSignal.bars`, `lastWifiSsid`, `wifiStateColor`).
5. `NewsRepository.Snapshot` + `newsIndex` + ciclo de 10 s.
6. `isIdleScreensaverVisible()` como guarda de visibilidade/expansão.
7. `gamingModeActive` / `PREF_GAMING_MODE_ACTIVE` (ciclo do modo jogo).
8. Ordem de camadas da root e o fato de a barra ser não-focável (protege o D-pad).

---

## 7. Evidências da captura (todas reais, via `adb shell screencap`)

Diretório: `output/captures/dynbar-audit-20261128/` (gitignored)

| Estado | Arquivo | O que mostra |
|---|---|---|
| Idle / screensaver | `dyn_idle.png` | relógio grande; **barra oculta** (correto) |
| Home ociosa (pausada) | `dyn_home_idle.png` + `.xml` | pílula compacta 300×48, 13sp, faixa “· pausada”, notícias ao lado |
| Expandida | `dyn_expanded2.png` | painel 440×72, volume 40%, “Alto-falante da..”, “BITTENCOU..”, faixa truncada |
| Compacta tocando | `dyn_playing.png`, `dyn_playing_compact.png` | pílula com “· tocando” após o auto-hide |
| Volume + | `dyn_vol_up.png` | OSD **do firmware** (41) no rodapé; pílula inalterada |
| Volume − | `dyn_vol_down.png` | OSD do firmware (40); pílula inalterada |
| Mute | `dyn_mute.png` | ícone de mute do firmware no canto; pílula segue “tocando” |
| Gaming (P0) | `dyn_gaming_dialog.png` | pílula “GAMING · Moonlight” **sem expandir**, com glifo de música |
| Retorno do Gaming | `dyn_gaming_return.png` + `dyn_return.xml` | pílula volta para a faixa pausada |

Logcat: 0 `FATAL EXCEPTION`, 0 `ANR in com.philco.*` em todas as sessões.

---

## 8. Estados não reproduzidos por ADB e como reproduzir

| Estado | Por que não foi capturado | Como reproduzir |
|---|---|---|
| Wi-Fi desligado | o ADB é TCP sobre Wi-Fi (`192.168.0.71:5555`); desligar o Wi-Fi derruba o próprio controle | desligar o Wi-Fi no menu Realtek com a TV em uso, ou testar por Ethernet; hoje o estado **nem aparece** (flag morta) |
| Transferência Wi-Fi | exige upload HTTP em andamento | abrir Ajustes → “Central remota (celular)”, enviar um arquivo pelo navegador e capturar durante o upload |
| Central remota com PIN | exige subir o servidor HTTP local, com implicação de segurança | Ajustes → “Central remota (celular)” → iniciar; o PIN aparece na pílula (`Central remota · NNNN`) |
| Teclas de volume/mute reais do controle | o firmware consome as teclas antes do app | usar o controle físico e observar que só o OSD do firmware aparece |

---

## 9. Limitações da auditoria

- As medições vêm de `uiautomator dump` + `screencap`; `dump` falha intermitentemente com playback ativo (a captura de tela não falha).
- Não houve medição de PSS/CPU/frame time da barra nesta fase.
- O comportamento de “dois eventos simultâneos” foi inferido do código (`if/else`), não filmado.
- Nenhum teste de estresse (eventos em rajada) foi executado.

---

## 10. O que a Fase 1 (proposta) precisa decidir

1. Dimensões/tipografia da compacta e da expandida com ≥18sp e folga segura até x=796.
2. Conteúdo da expandida por prioridade (P0 precisa de slot próprio).
3. Política de expansão: quais eventos expandem (P0, volume, faixa) e por quanto tempo.
4. Se P1 diferentes são fila ou substituição; como expiração revela o próximo estado.
5. Conteúdo ocioso (faixa vs notícia vs fonte/saída) e periodicidade.
6. Conjunto mínimo de logs `DynamicBar` (só transições) e testes Java puros do árbitro.

**Nada foi implementado.** A Fase 1 depende de aprovação explícita do usuário.
