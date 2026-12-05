# PhilcoOS Ultra 777 — Estado atual (resumo curto)

**Data de referência:** 05/12/2026
**Branch:** `pad/rev13-close-gaps`
**HEAD:** `1eafc01` (docs do fechamento dos lotes)
**Últimos commits:** `1eafc01` (docs) · `d19063a` (foco da folha) · `1bc331f` (review) · `c489557` (tick do volume) · `089b393` (hairline S2) · `0995501` (Home v2) · `fa87792` (menus) · `6eaf25e` (time de agentes)
**Árvore:** código commitado; restam `_evidence/` e o WIP do protótipo dynbar (fora do launcher)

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
| `versionCode` | 7778 |
| `versionName` | 1.0.0-ultra777 |
| SHA-256 | `aa8e264ee3c5141b4916ec0bf98b79675562b00a44ac995a2e90c05af663428f` (4.082.199 bytes) |
| Instalado na TV | 05/12/2026 12:25:03 (`lastUpdateTime` do device; host registrou 12:16) |
| Fonte ativa | Home do PhilcoOS em foco |
| Central Remota | ATIVA em `192.168.0.71:8766` (parar: `tools/dev/tv.sh server stop`) |
| Modo Desempenho | Implementado (toggle em Mais opções), preferência persistida |

**Demo separado na TV:** `com.philco.dynbar` v0.4 (versionCode 2) — porte do "Esboço 3" da Dynamic Bar, keystore próprio (`build/demo.keystore` no protótipo), validado; não interfere no launcher.

---

## 3. Funcionalidades validadas

| Funcionalidade | Status | Evidência |
|----------------|--------|-----------|
| Home, dock, clima, notícias | `DEVICE_VALIDATED` | TV estável |
| Mini-player (foco D-pad) | `DEVICE_VALIDATED` | `♫ \|◀ ▶ ▶\|` |
| Logos dock + engrenagem/paisagem/power/vinil | `VISUALLY_CONFIRMED` | Screenshots |
| Dynamic Bar Fase 0 + Fase 1 passo 1 | `COMPILED` | Harness 32/32 (`tools/dynbar_harness`) |
| Central Remota (6 correções robustez) | `INSTALLED` | `/api/ping` + 401 OK via curl |
| Screensaver (clock/data/clima/Wi-Fi/now-playing) | `DEVICE_VALIDATED` | Tick progresso + marquee |
| Fontes Realtek (AR=27, Cable=1, AV=5, HDMI1=18, HDMI2=17) | `DEVICE_VALIDATED` | `PlayingSource=17` restaurado |
| Modo Desempenho (toggle) | `DEVICE_VALIDATED` | Ligado/desligado na TV, persistido |
| Preview engine (layoutlib) + PhilcoPreview.exe | `VISUALLY_CONFIRMED` + `OFFLINE_VALIDATED` (watch ao vivo) | `tools/preview/tmp/vibe_*.png`; entradas [AGY] 03/12 no handoff |
| PhilcoDeploy.exe (deploy/backup) | `DEVICE_VALIDATED` | ciclo ~46 s; backup 3,88 MB em `tools/deploy/backup/`; botão "Restaurar" ainda pendente |
| Porte Esboço 3 — demo `com.philco.dynbar` v0.4 | `DEVICE_VALIDATED` | Check JVM 30/30; 6 estados na TV (`output/dynbar_tv*.png`, cópias em Downloads); BACK recolhe (2× sai); 0 FATAL |

**⚠️ Falta validar na TV:** Diálogo da Central Remota (abrir/iniciar/fechar/reabrir, servidor down → texto muda, nenhum PIN morto)

---

## 4. Tarefas abertas (ordem sugerida)

| # | Tarefa | Arquivo de referência | Prioridade |
|---|--------|----------------------|------------|
| 1 | **Dono testa o demo Esboço 3 v0.4 com o controle real e aprova o visual** | `prototypes/dynbar-esboco3-android/AGENTS.md` + `docs/RESPOSTAS_AGENTES.md` [VIBE] 22:35 | **P0** (porta de entrada) |
| 2 | Validar diálogo Central Remota na TV | `docs/AI_HANDOFF.md` (última entrada) | **P0** |
| 3 | Testar fluxo PIN no navegador (erro, 5 tentativas, PIN expirado) | `docs/AI_HANDOFF.md` | **P0** |
| 4 | **Integrar peças do Esboço 3 na `AuroraDynamicBarView`** (12 modos, folha com cards, transporte, hairline, pré-blur via `BackdropUtil`) | `docs/AI_HANDOFF.md` → DYNBAR-DEMO-01 | **P1** (aguarda #1) |
| 5 | PhilcoDeploy.exe: exercitar botão "Restaurar" | `docs/AI_HANDOFF.md` [AGY] 03/12 17:30 | **P1** |
| 6 | Pill "Favoritar" inalcançável por D-pad (MusicActivity) | `MainActivity.java:519` | **P1** |
| 7 | Revisão de segurança 12 MÉDIO (corrida PadRawInput :175, escopo /api/delete, evdev stop()/read(), PIN em query string, etc.) | `docs/AI_HANDOFF.md` | **P2** (sessão dedicada) |
| 8 | Manchete política passando por `isNoise` (`penis`→EXACT_WORDS) | `NewsContentFilter.java` (arquivo do Kimi) | **P2** |
| 9 | Lote B: transferência Wi-Fi, RSS, fotos como wallpaper | `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md` | **P2** |
| 10 | Implementar `DIAGNOSTICS_PANEL_PROPOSAL.md` (painel de evidência) | `docs/DIAGNOSTICS_PANEL_PROPOSAL.md` | **P2** (aguarda autorização) |

**Supersedida:** "Fase 1 passo 2" (`DynamicBarView` v2 com flag `dynbar_compare_view`) já está IMPLEMENTED e a Aurora assumiu o lugar da ilha — a frente viva da barra agora é o Esboço 3 (#4).

**Bloqueada:** Lote A — sessão real de Moonlight (aguarda log do host DellG15 para o 403).

**Esperando ordem expressa do dono:** commit geral — árvore suja desde `875f202`, nada commitado por regra.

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

**Decisão em jogo (dono):** testar o demo Esboço 3 (v0.4) com o controle real e aprovar o visual → destrava a integração na `AuroraDynamicBarView` (objetivo final da frente Dynamic Bar). Em paralelo, P0 de produto: diálogo Central Remota + fluxo PIN (evidência em `output/captures/remote-dialog-20261203/`). Próxima ação exata sempre no topo do `docs/AI_HANDOFF.md`.