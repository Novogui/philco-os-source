# PhilcoOS Ultra 777 — Estado atual (resumo curto)

**Data de referência:** 07/12/2026 (Lotes 1-4 concluídos; Pacote Visual F0/A/B; base 06/12 21:40)
**Branch:** `pad/rev13-close-gaps`
**HEAD:** `43f6e4a` (handoff do checkpoint `c0f35ab`; base do PERF-PORT commitada em `c0f35ab` por outra sessão)
**Últimos commits:** `43f6e4a` (handoff checkpoint) · `c0f35ab` (QA fixes + Home Ambiente; inclui base do Modo desempenho) · `bda8b7c` (flicker A_DATA/timers/simplifier) · `d54eae9` (preferências/repouso/diagnóstico/apps)
**Árvore:** `source/philco-ultra-home/` é a **Home oficial ativa**; `source/philco-home/` **congelado (legado)**. O grosso do WIP foi commitado em `c0f35ab` (AerialWallpapers, PerformanceMode(+Test), `HomeSurface`/`DynamicBarView`/`HomeActivity`/`Overlays`); restam 21 arquivos modificados / 2353 inserções / 163 deleções (+21 untracked; número volátil enquanto outras sessões editam — medido 07/12 11:45 com git diff --stat HEAD) + mudanças dos Lotes 1-3 (`HomeActivity.java`, `WeatherRepository.java`, `RemoteCommandServer.java`) não commitadas — **Lotes 1-4 concluídos em 07/12, árvore suja preservada, nenhum commit**.
**APK ativo (build local Lote 1/2):** 3.547.166 B (conteúdo 32 entradas / 3.121.122 B comprimidos / `classes.dex` 882.648 B); SHA-256 instalado `f2316c2860c55289eebd5f9c8392314dfa119900688f85781304cdc4547ee45b` (versionCode 24); `adb install -r` Success.
**APK ativo (build local Lote 3):** SHA-256 instalado `5a545d4bb21204e5e1de9675da5e6087f06ea59ded630ef2073c25088302f4be` (versionCode 24); instalado e servindo.
**Clima (Lote 1, 07/12):** fix do cache + 2 bugs de review — **VALIDADO no device**. Bug 1: `onOk` não chamava `saveCache` (cache nunca salvo; `weather_time` parado em 1796600673688) → corrigido, `weather_time` novo + "Céu limpo". Bug 2 (ALTA): `setCity` não invalidava `weather_time` → até 15 min com clima da cidade anterior sob rótulo da nova → corrigido com `invalidateCache(Context)` + guard `snapshot.cityIndex != weatherCity`. Bug 3 (MÉDIA): `onOk` gravava sob `weatherCity` mutável → troca durante fetch persistia cidade antiga → corrigido com `cityAtFetch` capturado antes do fetch. Evidência device (`_evidence/clima-cityswitch-20261207.txt`): troca para Natal (índice 16), range "Natal · 3 dias", `weather_time` regenerado, cache antigo substituído, regressão pós-Home manteve cidade nova, 0 FATAL/ANR. UI determinística (Florianópolis) **BLOCKED** por interferência de spawn duplicado (ver Lote 4). Chip `29°C`/`28°C` e folha do Relógio aberta **VISUALLY_CONFIRMED** em 07/12 (146 dp; 311 px folga).
**Pacote Visual — fases:** **F0** (infra TLS — Conscrypt + `Tls12SocketFactory` + PEMs) e **A** (fontes/ícones — Google Sans Flex + Material Symbols PUA, `DEVICE_VALIDATED` no device, 6 PASS/1 FAIL deferido à Fase E) **concluídas e validadas** · **B** (clima+cidade — `weather/` + overlay CIDADE; validada no device, ver Lote 1 acima) **concluída e validada** · **C — Wallpapers PENDENTE**: `ui/WallpaperStore` + overlay WALL (grade, OK aplica, MENU baixar/remover) + download via manifesto JSON (infra TLS já provada pelo clima); aguarda **OK da Vibe sobre `ui/HomeSurface.java`** (ponto de consumo em `ensureWall`/`onDetachedFromWindow`; pedido no mailbox `RESPOSTAS_AGENTES.md`) · **D (descanso: IdleView + rotação de wallpapers + clima) pendente** · **E (barra minimalista — folhas 1 card, banda de cabeçalho; depende de A+B) pendente**. Spec: `docs/superpowers/specs/2026-12-07-visual-pack-design.md`; decisões: `D-VISUAL-01`/`D-VISUAL-02`.
**Métricas (07/12 ~15:2x, AI-GREEN-01):** **102 testes JVM / 0 falhas / 0 erros / 0 skipped** (XML do módulo ativo; inclui as suítes `assistant` que estavam em RED), lint **0 `NewApi`** (exit 0), APK debug **3.546.275 B** SHA-256 `a42e6ef3…fdf9c` — **gerado, não instalado**; logs em `_evidence/medir-01/`.
**Métricas da rodada:** 53 testes JVM/0 falhas (medido 07/12 11:28 nos XML do módulo ativo; a rodada começou com 33 e cresceu 33→38→42→53); lint 0 NewApi (41 warnings, medido 07/12 11:43 em _evidence/gate-20261207/lint-results-debug.txt; o "34" anterior era da rodada de 33 testes); 0 FATAL/0 ANR; PSS ~11,3–13,4 MB (final 11.580 KB); Modo desempenho liga/desliga via D-pad (info 30 s↔120 s, news 9 s↔60 s, playback 1 s↔4 s) e PREFS de 6 linhas sem sobreposição (vision); capturas `output/captures/perf-02-*.png`, `perf-03-home-20261206-145613.png`. `gfxinfo`/frame time **não exposto pela ROM** (ORG-02). TV Hub segue **pendente de validação visual** (WIP do AGY).
**EQ-03+04 (19:55):** curvas v2 do dono aplicadas e confirmadas por readback (Filmes e TV {52,48,52,57,54,50,50}; Música e Voz revisadas idem); `SOUND_TUNING_VERSION` re-aplica o preset corrente; row "Compressão (AVL)" (API real `setAutoVolume`, medida `false`); sonda INSPECT inventaria a API do TvManager (1036 métodos em `.tmp-adb/tvmanager_api.txt`); **root confirmado** (adb shell uid=0). APK **v19 instalado** (Success); 42 testes/0 falhas, lint 0 NewApi; efeito auditivo e visual do painel **pendentes** (teclas adb suspensas). Ver topo de AI_TEST_RESULTS.

**EQ-01+02 (20:15):** Equalizador de som + presets salvos pelo usuário implementados (`TvTuningProfile`/`EqualizerPanel`/`UserSoundPresets` NOVO) — preset "Filmes e TV" aplicado e persistente (confirmado pós-reboot); fix EQ-01b (apply() não reverte mais o EQ); APK **v17 instalado** (Success); 42 testes/0 falhas, lint 0 NewApi; validação visual do painel **pendente** (3 colisões de uso concorrente 18:36-19:35 — teclas adb suspensas; MENU/82 vira HOME). Ver topo de AI_TEST_RESULTS. Equalizador de som implementado (`media/TvTuningProfile.java`/`media/EqualizerPanel.java` NOVO/`media/MusicActivity.java`/manifest) — preset "Filmes e TV" aplicado e confirmado por readback da firmware; APK **v15** no device (fix EQ-01b local como **v16**, instalação pendente de TV livre); lint 0 NewApi, 38 testes/0 falhas; validação visual do painel **pendente** (TV sob controle físico do dono 18:36–18:40; MENU/82 vira HOME nesta platform). Ver topo de AI_TEST_RESULTS/AI_HANDOFF.

> Este arquivo é o "resumo de bolso" para agentes novos. O histórico completo e a
> evidência ficam em `docs/AI_HANDOFF.md`, `docs/AI_DECISIONS.md` e
> `docs/AI_TEST_RESULTS.md`. O índice de documentos está em
> `docs/DOCUMENTATION_INDEX.md`.

**Time de agentes:** 56 agentes (7 papéis × 8) · 12 comandos · verificador `node tools/dev/check-agents.js`.

---

## 1. Produto em uma frase

Launcher premium para a TV Philco PH42F10DSGWAVA (Android 4.4.2 / API 19,
Realtek RTD298X, 1280×720): Home com dock, clima, notícias, mini-player e
Dynamic Bar; controle de fonte Realtek, volume/mudo, Central Remota HTTP na LAN.

---

## 2. Último APK instalado (registrado)

| Campo | Valor |
|-------|-------|
| **App ativo (HOME padrão)** | `com.philco.dynbar` (`source/philco-ultra-home/`) — única HOME ativa (sem chooser) |
| `versionCode` / `versionName` | `24` / `2.0-ultra-home` |
| SHA-256 | `5a545d4bb21204e5e1de9675da5e6087f06ea59ded630ef2073c25088302f4be` (build Lote 3, instalado e servindo 07/12; anterior: `f2316c2860c55289eebd5f9c8392314dfa119900688f85781304cdc4547ee45b`, Lote 1/2, instalado 12:50 07/12; `a988809b…`, app-debug **3.129.099 B** v24, byte-idêntico ao APK puxado do device 07/12; `/system` segue v13 `E901AC7D…`) |
| Status na TV | `DEVICE_VALIDATED` (VISUAL-F0+A: 6 PASS/1 FAIL, 0 FATAL/ANR, PSS 16.723 KB; `output/captures/navfixA-20261207/`; `_evidence/review-visual-a-20261207.md`). **VISUALLY_CONFIRMED não reivindicado** — cadeia VL degradada (prova = pixel-diff). NAV-FIX-03: 7 PASS/0 FAIL/1 BLOCKED, PSS 15.381 KB. |
| Launchers fallback | `com.philco.ultra777.home` (v7778) e `com.haiersoft.launcherproject2995hk` desabilitados (`pm disable-user`, reversível) |
| Middleware Realtek | `com.tsb.tv` intacto |

---

## 3. Funcionalidades validadas

| Funcionalidade | Status | Evidência |
|----------------|--------|-----------|
| Home, dock, clima, notícias | `DEVICE_VALIDATED` | TV estável |
| Mini-player (foco D-pad) | `DEVICE_VALIDATED` | `♫ \|◀ ▶ ▶\|` |
| Logos dock + engrenagem/paisagem/power/vinil | `VISUALLY_CONFIRMED` | Screenshots |
| Dynamic Bar Fase 0 + Fase 1 passo 1 | `COMPILED` | Harness 32/32 (`tools/dynbar_harness`) |
| Central Remota (6 correções robustez) | `DEVICE_VALIDATED` | start/stop no chip/Painel Rápido; PIN e endereço reais na barra; `output/captures/dynbar-mission-20261206/bar-remote-pin.png` |
| Screensaver (clock/data/clima/Wi-Fi/now-playing) | `DEVICE_VALIDATED` | Tick progresso + marquee |
| Fontes Realtek (AR=27, Cable=1, AV=5, HDMI1=18, HDMI2=17) | `DEVICE_VALIDATED` | troca real TV(27)→HDMI1(18), `PlayingSource=18` e `Tv_strategy` |
| Barra sem mocks / música real | `DEVICE_VALIDATED` | faixa real `Genesis - Follow You...`; sem fila → `Nenhuma música` |
| Home: entrada ativa + Central Remota | `VISUALLY_CONFIRMED` | `home-final.png` (anel HDMI1) e `quick-remote-active/off.png` |
| Fixados com ordem persistida | `DEVICE_VALIDATED` | 6 fixados (Definições, Navegador, SmartTube, YouTube, Kodi, VLC) sobreviveram a 2 reboots |
| Preferências / Diagnóstico / Repouso | `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` | `prefs.png`, `diagnostics.png`, `idle.png`; relógio/Wi-Fi/faixa reais |
| Transferência LAN | `DEVICE_VALIDATED` | HTTP 201, WAV 16.044 B em `/sdcard/Music/PhilcoOS`, 23 faixas; `lan-transfer-after.png` |
| Apps leves | `DEVICE_VALIDATED` | Kodi 16.1 / VLC 3.7.2 / Total Commander 3.62d instalados; `vlc.png`, `total-commander.png` |
| Modo Desempenho (toggle) | `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` | Portado do legado (PHILCOOS-PERF-PORT-01); toggle ON/OFF via D-pad, PREFS 6 linhas; `perf-02-*.png`, `perf-03-home-20261206-145613.png` |
| Preview engine (layoutlib) + PhilcoPreview.exe | `VISUALLY_CONFIRMED` + `OFFLINE_VALIDATED` (watch ao vivo) | `tools/preview/tmp/vibe_*.png`; entradas [AGY] 03/12 no handoff |
| PhilcoDeploy.exe (deploy/backup) | `DEVICE_VALIDATED` | ciclo ~46 s; backup 3,88 MB em `tools/deploy/backup/`; botão "Restaurar" ainda pendente |
| Porte Esboço 3 — demo `com.philco.dynbar` v0.4 | `DEVICE_VALIDATED` | Check JVM 30/30; 6 estados na TV (`output/dynbar_tv*.png`, cópias em Downloads); BACK recolhe (2× sai); 0 FATAL |

| Navegação D-pad da Dynamic Bar (NAV-FIX-01) | `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` (ressalvas) | 10 PASS/0 FAIL; D3/D4/D6/D7/D9/N1/N2/N7; `output/captures/navfix-20261206/` (43 PNG); `_evidence/navfix*-diff-20261206.txt` |
| Features destravadas (NAV-FIX-03): ciclo 12 modos, Energia no QUICK, backIndex, limpeza de casos mortos | `DEVICE_VALIDATED` (VISUALLY_CONFIRMED não reivindicado — VL degradada) | 7 PASS/0 FAIL/1 BLOCKED; ciclo 12 frames, QUICK 10 linhas passo 44, Energia 93,1%/BACK 0,2%, rail 6, regressões 92,5–93,6%; PSS 15.381 KB; `output/captures/navfix3-20261206/`; `_evidence/review-navfix3-20261206.md` |
| Limpeza de apps (só necessário) | `DEVICE_VALIDATED` | third-party 140→9 (keep-set Kodi/VLC/SmartTube/TotalCommander/Retroarch/Limelight/SkyTube/Amaze/Lightning); 131 uninstalls, 3 protegidos desabilitados; Home 17 apps, 3 fixados, pins intactos; `_evidence/app-inventory-after-*`, `_evidence/app-uninstall-list/results-20261206.txt` |
| Pacote Visual F0+A (infra TLS + fontes/ícones) | `DEVICE_VALIDATED` (VISUALLY_CONFIRMED não reivindicado — VL degradada) | 6 PASS/1 FAIL; PUA renderiza (QUICK ink 5,45% vs 0,65%), Google Sans sem fallback (126K+126K+9K), texto +11%, PSS 16.723 KB; FAIL glifo do cabeçalho deferido à Fase E; `output/captures/navfixA-20261207/`; `_evidence/review-visual-{f0,a}-20261207.md` |
| Pacote Visual Fase B (clima+cidade) | `DEVICE_VALIDATED` | Clima real Open-Meteo (TLS 1.2/Conscrypt) + overlay CIDADE; cache 15 min; bug de cache pós-troca de cidade corrigido e revalidado (Lote 1, 07/12, `_evidence/clima-cityswitch-20261207.txt`); UI determinística BLOCKED por spawn duplicado |

**Validado na TV em 06/12:** Central Remota opt-in start/stop, PIN/endereço reais na barra, entrada Realtek TV↔HDMI1, barra com música real e Home sem mocks. Ver `AI_HANDOFF.md` (DYNBAR-MISSION-01).

---

## 4. Roadmap & Frentes (ordem de valor para API 19 / 512 MB)

> **Foco único:** `source/philco-ultra-home/` (`com.philco.dynbar`). `source/philco-home/` fica congelado como referência/fallback.

> **Sync ORG-01 (06/12 ~11:25):** itens 1.1, 1.2, 2.6, 2.7, 2.8 e 3.9 abaixo já estão `DEVICE_VALIDATED` (§3 + DYNBAR-MISSION-01/02 + AERIAL-01). Pendências reais: orçamento memória/gfxinfo (1.3), auditoria D-pad (1.4), testes JVM extras (1.5), reboot/IME (3.11), assistente offline (3.12) — e o commit seletivo do WIP, que aguarda ordem do dono.

### Marco 1 — Base, Redesign da Home, Dados Reais & 512 MB
1. **Redesign final da Home (`HomeSurface` + `Overlays`) + Apps da TV:** acabamento visual do launcher, fixação/curadoria de apps reais leves para API 19 (ex.: SmartTube 480p, Kodi 16.1, VLC 3.7.2, Total Commander 3.62) e remoção de resquícios mockados. **Aguardando OK da Vibe sobre `ui/HomeSurface.java` (pedido no mailbox `RESPOSTAS_AGENTES.md`)**.
2. **Provedores reais na `DynamicBarView` (`Info` / `applyInfo()`):** conectar música real (`MusicPlaybackService` / `MediaStore`), Wi-Fi real, fonte Realtek real, estado da `RemoteCommandService` (PIN/porta) e clima (já validado no Lote 1).
3. **Orçamento de memória e frame time (512 MB):** medir PSS, `gfxinfo`, decode de bitmaps e comportamento `reduceMotion`; manter `wallCache` único em `HomeSurface` e enxugar modos mortos da barra.
4. **Auditoria de D-pad e foco:** validar cadeias `nextFocus*`, restauração de foco após overlays/troca de faixa, e zero container full-screen focável.
5. **Testes JVM de regressão:** expandir `source/philco-ultra-home/app/src/test/` (e `Check.java`) para `DynamicBarModel` (`A_DATA`, `tick` wrap, volume bump/restore) e busca/overlays.

### Marco 2 — Mídia, Central Remota, Preferências & Idle
6. **Integração real Central Remota ↔ `MusicPlaybackService`:** validar fluxo HTTP/PIN na TV, transferência Wi-Fi local e ações seguras de energia no pacote `com.philco.dynbar`.
7. **Modo Idle / Screensaver leve:** relógio, data, música tocando e Wi-Fi com baixo consumo.
8. **Tela de Preferências / Ajustes da Home:** passo de volume, `reduceMotion`, seleção de papel de parede e opções da barra sem UI pesada.

### Marco 3 — Diagnóstico, Acessibilidade & Resiliência
9. **Painel de Diagnóstico (`DiagnosticsPanel`):** expor PSS, frame timing, fonte ativa e estado dos serviços na nova Home.
10. **Acessibilidade e leitura de sofá (720p):** contraste, tamanhos mínimos e halos de foco consistentes.
11. **Resiliência de atualização/reboot:** validar restauração do IME (`PhilcoQwertyIme`) e estado da HOME após `install -r` ou reboot.
12. **Assistente offline:** regras locais (música, fonte, volume, PIN remoto), sem dependência de rede/LLM.

---

## 5. Limitações conhecidas (não redescubra)

| Limitação | Workaround |
|-----------|------------|
| `TvManager.standBy()` desativado por segurança de wake | Use `PowerManager.goToSleep` |
| Sem controle IR funcional | Use ADB `input keyevent` ou navegação D-pad |
| `isStreamMute()` não existe no API 19 | Use `getStreamVolume(STREAM_MUSIC) == 0` (helper `isMusicMuted`) |
| `adb exec-out screencap` falha | `adb shell screencap -p /sdcard/s.png` + `adb pull` |
| Git Bash converte args começando com `/` | `MSYS2_ARG_CONV_EXCL='*'` + caminhos `C:/...` |
| `setVisibility` em pai com filho focado derruba foco | Devolva foco no código (ex.: `skipHomeTrack`) |
| SmartTube 720p: crash nativo após ~2 min (SIGSEGV) | Não prometa 720p estável; investigue `loader:ChunkSam`/`dlfree` |
| Player nativo Realtek rejeita 720p local ("Video resolution not supported") | Matriz testada: até 320×240 falha; não isola limite de resolução |
| Teclas de volume/mudo do controle (24/25/164) não chegam a `onKeyDown` | Firmware (`com.tsb.tv`) consome e mostra OSD — re-confirmado no demo Esboço 3 |

---

## 6. Comandos rápidos

```bash
tools/dev/build.sh              # assembleRelease offline + SHA-256
tools/dev/build.sh install      # compila e instala na TV
tools/dev/tv.sh connect         # adb connect 192.168.0.71:5555
tools/dev/tv.sh focus           # janela em foco
tools/dev/tv.sh home | music    # abre Home / Música
tools/dev/tv.sh key 20 20 23    # ↑↓←→ OK
tools/dev/tv.sh shot            # screenshot em output/captures/
tools/dev/tv.sh logs            # FATAL/ANR + tags do app
tools/dev/tv.sh server stop     # para a Central Remota
```

---

## 7. Arquivos-chave (referência rápida)

| Assunto | Arquivo |
|---|---|
| Home, dock, clima, notícias, mini-player | `MainActivity.java` |
| Glifos/ícones do sistema | `TvGlyphView.java` |
| Player e tela de Música | `media/MusicActivity.java`, `media/MusicPlaybackService.java` |
| Central Remota HTTP | `remote/RemoteCommandServer.java`, `remote/RemoteCommandService.java` |
| **Nova** Dynamic Bar (núcleo) | `ui/DynamicBar*.java` + `tools/dynbar_harness` |
| Diagnostics Panel | `ui/DiagnosticsPanel.java` |
| Auditorias e decisões | `docs/DYNAMICBAR_AUDIT_20261128.md`, `docs/AI_DECISIONS.md` |
| Capturas de evidência | `output/captures/<tema>-<AAAAMMDD>/` |
| Preview engine (layoutlib) | `tools/preview/` |

---

## 8. Rótulos de evidência (ordem obrigatória)

```
ANALYZED → IMPLEMENTED → COMPILED → OFFLINE_VALIDATED → INSTALLED → DEVICE_VALIDATED → VISUALLY_CONFIRMED
```

**Compilar não valida nada no produto.** Para toda claim, registre caminho do evidence ou linhas do log.

---

## 9. Próximo passo concreto

**Home nova (`philco-ultra-home`) já é a HOME padrão e única** (Haier + philco-home desabilitados; `com.tsb.tv` intacto). Overlays polidos e verificados por visão (grade de apps adaptativa, busca compacta, painel rápido com barras) — `DYNBAR-HOME-02`. **Lotes 1-4 de 07/12 concluídos** (clima fix+validado, Central Remota ±700ms+áudio validado, Speakers modo auto offline-validado, regras de processo registradas).

**Próximas ações exatas (ordem):**
1. **Dono:** testar o modo automático no celular com a Central Remota (botão Auto + potência) e reportar.
2. **Fase C (WallpaperStore):** após OK da Vibe sobre `ui/HomeSurface.java` (pedido no mailbox `RESPOSTAS_AGENTES.md`) — implementar `WallpaperStore` + overlay WALL (20+ baixados) + download via manifesto (infra de rede JÁ PROVADA pelo clima no Lote 1).
3. **P0 do dono (sync ORG-01, 06/12):** (1) revisar o diff AERIAL-01 — revisão ERNIE cross-CLI: APROVADO COM RESSALVAS (`pendingRecycle` BAIXA em `HomeSurface.java:197-201`) — e autorizar o commit seletivo; (2) decidir o `android:enabled="false"` no manifest do `philco-home` (reversível; risco de recuperação: desinstalar o dynbar deixa a TV sem HOME); (3) autorizar arquivamento/limpeza (~11 MB de lixo seguro imediato; plano tmp/research na caixa, ORG-01).

Próxima ação exata sempre no topo do `docs/AI_HANDOFF.md`.