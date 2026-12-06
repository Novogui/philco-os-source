# PhilcoOS Ultra 777 — Estado atual (resumo curto)

**Data de referência:** 06/12/2026 11:03
**Branch:** `pad/rev13-close-gaps`
**HEAD:** `bda8b7c` (WIP preservado; **nada commitado** nesta rodada)
**Últimos commits:** `bda8b7c` (flicker A_DATA/timers/simplifier) · `d54eae9` (preferências/repouso/diagnóstico/apps) · `fe15d02` (media/remote) · `cee6e36` (port classes)
**Árvore:** `source/philco-ultra-home/` é a **Home oficial ativa**; `source/philco-home/` **congelado (legado)**. WIP inclui `ui/AerialWallpapers.java` (novo), `PerformanceMode.java` (novo), `HomeSurface`/`DynamicBarView`/`HomeActivity`/`Overlays` modificados, `PerformanceModeTest.java` (novo).
**APK ativo (build local):** 2.331.156 B, SHA-256 `ABA2CA24FFAF7725E0D340DD8C9CE8B64488E9EABA430F67DC4DE6FADD1EF627`; `adb install -r` Success em 06/12 11:02.
**Métricas da rodada:** 33 testes/0 falhas; lint 0 NewApi; 30 s com 0 FATAL/0 ANR; PSS `11.643 → 11.137 KB` (clean pós-restart `11.296 KB`); 12/12 estados da Dynamic Bar renderizam (vision) e Modo Desempenho liga/desliga com delays corretos; capturas `output/captures/redesign-{compact,dpad}-20261206-110226.png`, `aerial-states-montage-20261206-111036.png`, `aerial-perf-{on,off}-20261206-111135.png`. `gfxinfo`/frame time **não exposto pela ROM** (ORG-02, 06/12 ~11:50: `dumpsys gfxinfo` só dá contagem — 356 frames, 8 views — e `debug.hwui.profile=true` desde o boot do processo não produz timing; provado, não suposto). PSS pós-fix ORG-02 = 13.042 KB (home, D-pad ativo). Fix `pendingRecycle` ORG-02: build/testes/lint verdes, APK `1a153d05…` **não instalado** (TV com seu AERIAL-01).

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
| `versionCode` / `versionName` | `13` / `2.0-ultra-home` |
| SHA-256 | `ABA2CA24FFAF7725E0D340DD8C9CE8B64488E9EABA430F67DC4DE6FADD1EF627` (build PHILCOOS-AERIAL-01, `app-debug.apk`, 2.331.156 B) |
| Status na TV | `DEVICE_VALIDATED` + `VISUALLY_CONFIRMED` (`output/captures/redesign-{compact,dpad}-20261206-110226.png`; 0 FATAL/ANR do dynbar em 30 s; PSS 11.643→11.137 KB) |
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
| Modo Desempenho (toggle) | `DEVICE_VALIDATED` | Ligado/desligado na TV, persistido |
| Preview engine (layoutlib) + PhilcoPreview.exe | `VISUALLY_CONFIRMED` + `OFFLINE_VALIDATED` (watch ao vivo) | `tools/preview/tmp/vibe_*.png`; entradas [AGY] 03/12 no handoff |
| PhilcoDeploy.exe (deploy/backup) | `DEVICE_VALIDATED` | ciclo ~46 s; backup 3,88 MB em `tools/deploy/backup/`; botão "Restaurar" ainda pendente |
| Porte Esboço 3 — demo `com.philco.dynbar` v0.4 | `DEVICE_VALIDATED` | Check JVM 30/30; 6 estados na TV (`output/dynbar_tv*.png`, cópias em Downloads); BACK recolhe (2× sai); 0 FATAL |

**Validado na TV em 06/12:** Central Remota opt-in start/stop, PIN/endereço reais na barra, entrada Realtek TV↔HDMI1, barra com música real e Home sem mocks. Ver `AI_HANDOFF.md` (DYNBAR-MISSION-01).

---

## 4. Roadmap & Frentes (ordem de valor para API 19 / 512 MB)

> **Foco único:** `source/philco-ultra-home/` (`com.philco.dynbar`). `source/philco-home/` fica congelado como referência/fallback.

> **Sync ORG-01 (06/12 ~11:25):** itens 1.1, 1.2, 2.6, 2.7, 2.8 e 3.9 abaixo já estão `DEVICE_VALIDATED` (§3 + DYNBAR-MISSION-01/02 + AERIAL-01). Pendências reais: orçamento memória/gfxinfo (1.3), auditoria D-pad (1.4), testes JVM extras (1.5), reboot/IME (3.11), assistente offline (3.12) — e o commit seletivo do WIP, que aguarda ordem do dono.

### Marco 1 — Base, Redesign da Home, Dados Reais & 512 MB
1. **Redesign final da Home (`HomeSurface` + `Overlays`) + Apps da TV:** acabamento visual do launcher, fixação/curadoria de apps reais leves para API 19 (ex.: SmartTube 480p, Kodi 16.1, VLC 3.7.2, Total Commander 3.62) e remoção de resquícios mockados.
2. **Provedores reais na `DynamicBarView` (`Info` / `applyInfo()`):** conectar música real (`MusicPlaybackService` / `MediaStore`), Wi-Fi real, fonte Realtek real, estado da `RemoteCommandService` (PIN/porta) e clima (se leve/sem travar UI).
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

**Home nova (`philco-ultra-home`) já é a HOME padrão e única** (Haier + philco-home desabilitados; `com.tsb.tv` intacto). Overlays polidos e verificados por visão (grade de apps adaptativa, busca compacta, painel rápido com barras) — `DYNBAR-HOME-02`. **P0 do dono (sync ORG-01, 06/12):** (1) revisar o diff AERIAL-01 — revisão ERNIE cross-CLI: APROVADO COM RESSALVAS (`pendingRecycle` BAIXA em `HomeSurface.java:197-201`) — e autorizar o commit seletivo; (2) decidir o `android:enabled="false"` no manifest do `philco-home` (reversível; risco de recuperação: desinstalar o dynbar deixa a TV sem HOME); (3) autorizar arquivamento/limpeza (~11 MB de lixo seguro imediato; plano tmp/research na caixa, ORG-01). Próxima ação exata sempre no topo do `docs/AI_HANDOFF.md`.