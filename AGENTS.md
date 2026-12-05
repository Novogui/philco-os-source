# PHILCOOS ULTRA 777 — AGENTS.md (Compact)

> **Canonical workspace:** `C:\PhilcoOS` (nunca use cópias em `~/Downloads`, temp, etc.)

---

## ⚡ QUICK START (30 seg)

```bash
# 1. Conectar TV
tools/dev/tv.sh connect

# 2. Build + Install
tools/dev/build.sh install

# 3. Testar navegação
tools/dev/tv.sh key 20 20 23   # ↓ ↓ OK

# 4. Ver logs
tools/dev/tv.sh logs
```

**Antes de qualquer tarefa:** leia `docs/AI_START_HERE.md` → `docs/CURRENT_STATE.md` → última entrada de `docs/AI_HANDOFF.md`.

---

## Projeto em uma linha
Home launcher customizado para **TV Philco PH42F10DSGWAVA** — Android 4.4.2 (API 19), SoC Realtek RTD298X, tela 1280×720. UI em Views nativas + Canvas, zero Jetpack Compose, zero WebView.

---

## Módulo principal
```
source/philco-home/
├── src/com/philco/ultra777/home/   # Java (minSdk=targetSdk=19)
├── src/com/philco/ultra777/home/ui/    # Dynamic Bar, Diagnostics
├── src/com/philco/ultra777/home/media/ # Player música
├── src/com/philco/ultra777/home/remote/ # Central Remota HTTP
├── AndroidManifest.xml             # versionCode=7778, versionName=1.0.0-ultra777
├── build.gradle                    # AGP 8.7.3, compileSdk 35, JDK 17
├── gradlew / gradlew.bat
└── res/                            # drawable-nodpi (wallpapers, ícones HDMI)
```

**Package:** `com.philco.ultra777.home`  
**Assinatura release:** v1 JAR signing apenas (`.toolchain/philco-release.jks` + `.toolchain/signing.properties` — **fora do git**)

---

## Comandos essenciais

| Ação | Comando |
|------|---------|
| Build Debug | `cd source/philco-home && gradlew.bat assembleDebug` |
| Build Release + SHA-256 | `tools/dev/build.sh` |
| Build + Install na TV | `tools/dev/build.sh install` |
| Conectar ADB | `tools/dev/tv.sh connect` (192.168.0.71:5555) |
| Screenshot | `tools/dev/tv.sh shot` → `output/captures/` |
| Logs filtrados | `tools/dev/tv.sh logs` |
| Navegação D-pad | `tools/dev/tv.sh key 20 20 23` (↑ ↓ ← → OK) |
| Abrir Home / Música | `tools/dev/tv.sh home \| music` |
| Foco atual | `tools/dev/tv.sh focus` |
| Parar Central Remota | `tools/dev/tv.sh server stop` |

**Variáveis de ambiente (se não usar wrappers):**
```bash
JAVA_HOME=.toolchain/jdk17/jdk-17.0.21+9
ANDROID_SDK_ROOT=.toolchain/android-sdk
GRADLE_USER_HOME=.toolchain/gradle-home
# Gradle 8.9 em .toolchain/gradle-8.9
```

---

## 🚫 Constraints críticos (não negocie)

| Regra | Por quê |
|-------|---------|
| **API 19 obrigatória** | Dispositivo roda KitKat; `minSdk=targetSdk=19` |
| **Lint `NewApi` = FATAL** | Chamada API 21+ quebra em runtime; `abortOnError true` |
| **Sem Compose / WebView / frameworks pesados** | RAM/CPU limitados (~512 MB) |
| **Preserve Realtek middleware** | `TvManager`, `SourceMenu`, `TSB_Tv`, `RTKSettings`, CVTE key service, IR, Tuner, Audio/Video HAL, OMX — **nunca remova por nome "obsoleto"** |
| **Assinatura v1 + armeabi-v7a** | `enableV1Signing true`, `enableV2Signing false`, `ndk.abiFilters 'armeabi-v7a'` |
| **Conscrypt única lib nativa** | `org.conscrypt:conscrypt-android:2.5.2` para TLS 1.2 no KitKat |

---

## ✅ Validação — rótulos exatos (ordem obrigatória)

```
ANALYZED → IMPLEMENTED → COMPILED → OFFLINE_VALIDATED → INSTALLED → DEVICE_VALIDATED → VISUALLY_CONFIRMED
```

| Rótulo | Significado |
|--------|-------------|
| `ANALYZED` | Fonte/logs inspecionados |
| `IMPLEMENTED` | Mudanças no source |
| `COMPILED` | Build passou |
| `OFFLINE_VALIDATED` | Testes sem device |
| `INSTALLED` | APK instalado na TV |
| `DEVICE_VALIDATED` | Função testada no device real |
| `VISUALLY_CONFIRMED` | Saída física confirmada |

**Nunca confunda estados.** Para toda claim, registre caminho do evidence ou linhas do log. **Compilar não valida nada no produto.**

---

## 📚 Documentação fonte de verdade (em `docs/`)

| Arquivo | Propósito | Leia quando |
|---------|-----------|-------------|
| `AI_START_HERE.md` | **Ponto de entrada único** para agentes | **SEMPRE — primeiro arquivo** |
| `CURRENT_STATE.md` | Estado resumido + tarefas abertas | Início da sessão |
| `AI_HANDOFF.md` | Histórico de tarefas, arquivos, build, teste, próximo owner/ação | Antes de editar |
| `AI_DECISIONS.md` | Decisões técnicas e rejeições com motivo | Antes de propor mudança |
| `AI_TEST_RESULTS.md` | Resultados de teste por tarefa com capturas/métricas | Para ver o que já foi testado |
| `DOCUMENTATION_INDEX.md` | Índice curado dos arquivos principais | Navegação |
| `RESPOSTAS_AGENTES.md` | **Caixa de mensagens entre agentes** (nova entrada sempre no TOPO, template no arquivo) | Antes de editar arquivo compartilhado; para reportar/revisar trabalho de outro agente — **nunca edite em silêncio** |
| `PHILCOOS_ULTRA_777_GLASS_AURORA.md` | Spec de produto/UX + evidências | Design/arquitetura |
| `PHILCOOS_ULTRA_777_DESIGN.md` | Design visual (frames 1280×720) | UI/UX |
| `PHILCOOS_ULTRA_777_PLAN_REVISED.md` | Plano revisado (Lotes A e B) | Escopo/ordem |
| `DYNAMICBAR_PHASE1_PROPOSAL.md` | Proposta Fase 1 Dynamic Bar | Dynamic Bar |
| `DIAGNOSTICS_PANEL_PROPOSAL.md` | Proposta painel de diagnóstico | Diagnostics |

> **⚠️ Regra de ouro:** `docs/` é a fonte de verdade. Os arquivos `AI_HANDOFF.md`, `AI_DECISIONS.md`, `AI_TEST_RESULTS.md` na **raiz** são cópias antigas/truncadas — **não use como referência**.

---

## 🌿 Git / Branches sugeridos

| Agente | Branch |
|--------|--------|
| Codex (impl) | `codex/ui-implementation`, `codex/multimedia-tests`, `codex/moonlight-integration` |
| Antigravity (design/pesquisa) | `antigravity/ui-design`, `antigravity/firmware-audit` |
| Uso geral (Vibe, Buffy, …) | `pad/rev13-close-gaps` (branch de trabalho atual, já publicada no origin) |

**Antes de editar:** `git status`, registre commit base, inspecione diffs existentes.  
**Nunca:** `reset --hard`, `clean`, `force-push` automáticos.  
**Commit/push somente por ordem expressa do dono.** Alguns CLIs bloqueiam por hook (neste caso prepare o diff e proponha a mensagem para o usuário aplicar). Quando o dono ordena, push normal (nunca force) para `origin` = `https://github.com/Novogui/philco-os-source` — `main` por fast-forward e a branch de trabalho junto (precedente: `95aa792`, 03/12).

---

## 🤝 Handoff obrigatório (atualize `docs/AI_HANDOFF.md` após tarefa significativa)

```
## Current state
## Completed work
## Files modified
## Tests executed
## Results
## Problems found
## Risks
## Next owner
## Next exact action
```

**Sempre inclua:** commit hash, branch, APK version, APK SHA-256, device state, selected source, Home launcher state.

---

## 🔐 Segredos — nunca comite

- `.toolchain/signing.properties` (keystore path, passwords, key alias)
- Cookies, Authorization headers, PoToken, Botguard, senhas, chaves de assinatura
- Verifique `.gitignore` antes de adicionar artifacts

---

## 🔧 Firmware — investigação offline apenas

- Scripts: `scripts/extract_firmware.py`, `scripts/inventory_firmware.py`, `scripts/validate_baseline.py`
- **Não flashe/escrita partições** em trabalho autônomo de rotina
- Antes de propor mudanças: board revision, SoC exato, panel, partition layout, firmware correspondence, NVRAM/calibração/MAC preservados, backup verificado, recovery capability, failure modes documentados

---

## 📁 Referências rápidas de código

| Arquivo | Responsabilidade |
|---------|------------------|
| `MainActivity.java` | Home UI, dock (9 tiles), clima, wallpaper, source switching, volume/mute, quick control |
| `AuroraBackdropView.java` | Wallpapers (15 JPEGs, RGB_565, decode on demand) |
| `AuroraDynamicBarView.java` + `AuroraBorder.java` | Dynamic Bar legada + animação RGB (música) |
| `ui/DynamicBar*.java` | **Nova** Dynamic Bar (Estado, Evento, Controller, Arbitrator, View) |
| `ui/DiagnosticsPanel.java` | Painel de diagnóstico (nova) |
| `TvGlyphView.java` | Ícones vetoriais reutilizados (Paint/Path cacheados) |
| `MusicPlaybackService.java` + `PlayerController.java` | Player de música local |
| `MusicActivity.java` | Tela de Música (biblioteca, mini-player, favoritos) |
| `RemoteCommandServer.java` / `RemoteCommandService.java` | Central Remota HTTP (porta 8766) |
| `WifiSignal.java` + `NewsRepository.java` | Wi-Fi / clima (Open-Meteo HTTPS + Conscrypt) |
| `DockCaptionView.java` | Legenda do tile em foco (branco + outline preto 4.2dp) |
| `IdleAuroraLinesView.java` | Screensaver (clock/data/clima/Wi-Fi/now-playing) |
| `PadRawInput.java` | Input raw do gamepad (HAT/stick) |
| `prototypes/dynbar-esboco3-android/` | **Porte Java/API 19 do Esboço 3** da Dynamic Bar — demo `com.philco.dynbar` v0.4 validado na TV (tem `AGENTS.md` próprio com build, validação e regras) |
| `tools/deploy/` · `tools/preview/` | PhilcoDeploy.exe (deploy/backup na TV) · PhilcoPreview (render desktop da barra real via layoutlib) |

---

## ⚙️ CI (GitHub Actions)

`.github/workflows/android-build.yml` → `assembleDebug` no Ubuntu (JDK 17, SDK 35, Build Tools 35.0.0). Publica APK Debug como artifact (14 dias). **Não faz deploy, install na TV, nem assinatura release.**

---

## 🧠 Armadilhas já pagas (não redescubra)

| Armadilha | Solução |
|-----------|---------|
| `FocusFinder` só acha candidatos **fora** do retângulo focado | Container focável com filhos focáveis = filhos inalcançáveis. Quem navega são os filhos. |
| `android:nextFocus*` é a única forma confiável de encadear foco | `dispatchKeyEvent` sintético não navega no KitKat; use `focusSearch` + `requestFocus`. |
| Nunca faça container que ocupa a janela inteira ser focável | Some o foco. |
| `AudioManager.isStreamMute()` não existe no API 19 (`@hide`) | Use `getStreamVolume(STREAM_MUSIC) == 0` (helper `isMusicMuted`). |
| `adb exec-out screencap` falha nesta TV | Grave em `/sdcard` e faça `pull`. |
| Git Bash converte argumentos que começam com `/` | Use `MSYS2_ARG_CONV_EXCL='*'` e caminhos `C:/...` no `adb install/pull`. |
| Teclas volume/mudo (24/25/164) não chegam ao `onKeyDown` | Firmware consome e mostra OSD dele. |
| `setVisibility` em pai com filho focado derruba o foco | Ao trocar faixa, o card do mini-player pisca GONE; devolva o foco no código. |

---

## 📋 Protocolo de Delegação Obrigatória

**Arquivos:**
- `docs/DELEGATION_PROTOCOL.md` — Completo (tabelas, código pronto, anti-patterns, fluxos, metas performance)
- `docs/DELEGATION_QUICKREF.md` — **Quick reference** (decisão 3 seg, prompt mínimo, checklist, metas GPU/memória)
- `docs/CODING_STANDARDS.md` — **Codex/Claude Code style** completo (estilo, API 19, D-pad, memória, Realtek)
- `docs/PERFORMANCE_QUICKREF.md` — **Performance kit** (onDraw zero alloc, bitmap, D-pad, Handler, metas 60fps/512MB)

**Regra absoluta:** Supervisor (`nemotron-ultra`) **NÃO IMPLEMENTA, NÃO BUILDA, NÃO TESTA, NÃO DOCUMENTA SOZINHO** em tarefas não triviais.

| Resumo | Ação |
|--------|------|
| Trivial? (1 arquivo, 1 linha, sem device/UI/docs) | Faça direto |
| **Não trivial?** | **DELEGUE OBRIGATORIAMENTE** via `Task` + `Promise.all` |
| Paralelismo | `Promise.all([Task, Task, Task])` sempre |
| Contexto no prompt | Branch, commit, device state, APK version, SHA-256, arquivos, critério de aceite |
| Evidência | Real (log, XML, SHA-256, gfxinfo, meminfo, screenshot) — **sem sub-agente = "não verificado"** |

**Anti-patterns → STOP imediato:** editar+buildar+testar sozinho, olhar screenshot sem `vision`, atualizar docs sem `docs`, tasks sequenciais, prompt sem contexto/critério, **tester sem gfxinfo/meminfo**.

---

## 🏷️ Modelo de agente (opencode.json) — Cadeia de 7 fallbacks

> **Regra:** a ordem é sempre **melhor → pior** (Artificial Analysis Intelligence Index). Primário = DeepSeek. Nunca inverta a cadeia.

| Agente | Primário (DeepSeek) | FB1 (ERNIE Kilo) | FB2 (ERNIE OpenRouter) | FB3 (Inkling 2 Small) | FB4 (MiniMax M3.1 Flash) | FB5 (Nemotron 3 Ultra) | FB6 (Super VL) | FB7 (Lightning) |
|--------|--------------------|------------------|------------------------|-----------------------|--------------------------|------------------------|----------------|-----------------|
| `nemotron-ultra` | `opencode/deepseek-v4.1-flash-free` (high) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |
| `reviewer` | `opencode/deepseek-v4.1-flash-free` (max) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |
| `architect` | `opencode/deepseek-v4.1-flash-free` (max) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |
| `tester` | `opencode/deepseek-v4.1-flash-free` (high) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |
| `vision` | `kilo/nvidia/nemotron-3.5-super-vl:free` (high) — **precisa de visão** | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) |
| `docs` | `opencode/deepseek-v4.1-flash-free` (high) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |
| `simplifier` | `opencode/deepseek-v4.1-flash-free` (high) | `kilo/baidu/ernie-5.5-flash-preview:free` (high) | `openrouter/baidu/ernie-5.5-flash-preview:free` (high) | `nvidia/thinkingmachines/inkling-2-small` (max) | `nvidia/minimaxai/minimax-m3.1-flash` (thinking) | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (high) | `opencode/nemotron-3.5-super-vl-free` (high) | `kilo/nvidia/nemotron-3.5-lightning:free` (high) |

**Variantes:** Supervisor/Tester/Docs/Simplifier = `high` | Arquiteto/Revisor = `max` | ERNIE e Lightning só aceitam até `high` | MiniMax só aceita `thinking` | `vision` fica no Super VL (DeepSeek é text-only).

**Plugin `model-fallback` (global `~/.config/opencode/opencode.jsonc`):** cadeia `ERNIE Kilo → ERNIE OpenRouter → Inkling 2 Small → MiniMax M3.1 Flash → Nemotron 3 Ultra → Super VL → Lightning`; o primário (DeepSeek) não entra na cadeia — se ele cair, o plugin usa o 1º item.

---

## 🏁 Princípio de engenharia

> **MEÇA PRIMEIRO. PROJETE COM PROPÓSITO. IMPLEMENTE LEVE. TESTE NO DEVICE REAL. PRESERVE CAMINHO DE RECUPERAÇÃO. DOCUMENTE TUDO.**