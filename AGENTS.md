# PHILCOOS ULTRA 777 — AGENTS.md (Compact)

> **Workspace canônico:** `C:\PhilcoOS` — nunca use cópias em `~/Downloads`, temp, etc.

---

## Projeto em uma linha
Home launcher ativo para **TV Philco PH42F10DSGWAVA** — Android 4.4.2 (API 19), SoC Realtek RTD298X, 1280×720, ~512 MB RAM. UI nativa (Views + Canvas), zero Compose/WebView.

---

## Dois módulos — **ativo vs legado congelado**

| | **ATIVO (ultra-home)** | **LEGADO CONGELADO (philco-home)** |
|---|---|---|
| Caminho | `source/philco-ultra-home/` (projeto raiz; subprojeto `:app`) | `source/philco-home/` (projeto raiz único) |
| Package / Launcher | `com.philco.dynbar` — **único HOME habilitado na TV** (`HomeActivity` com `HOME` + `LEANBACK_LAUNCHER`) | `com.philco.ultra777.home` — `MainActivity` tem `android:enabled="false"` (linha 98), **não roda** |
| Version | `versionCode 24`, `versionName 2.0-ultra-home` | `versionCode 7778`, `versionName 1.0.0-ultra777` |
| Signing | **Só debug** (`signingConfigs.debug`, `.toolchain/philco-dynbar-debug.keystore`), `enableV1Signing true`, `enableV2Signing false` — `assembleRelease` gera **unsigned** que não instala | Release v1 JAR (`.toolchain/philco-release.jks` + `.toolchain/signing.properties`, fora do git) |
| minSdk/targetSdk | 19 / 19 | 19 / 19 |
| Java / AGP | Java 8 (source/target), AGP 8.7.3, compileSdk 35 | Java 8 (source/target), AGP 8.7.3, compileSdk 35 |
| Nativo | `org.conscrypt:conscrypt-android:2.5.2` (única lib, armeabi-v7a) | mesmo |
| **Regra** | **Editar aqui** | **Não editar** (decisão `docs/AI_DECISIONS.md` D-AI-01) |

**Entrypoints ativos:** `.HomeActivity` (HOME + LEANBACK_LAUNCHER), `.media.MusicActivity`, `.media.MusicPlaybackService`, `.remote.RemoteCommandService` → `remote/RemoteCommandServer` (porta 8766), `.remote.BootReceiver` (declarado p/ `BOOT_COMPLETED`, mas o broadcast **não chega** neste firmware — ver quirks), `.media.TvTuningReceiver`, `.ime.PhilcoQwertyIme` (`android:process=":ime"` está no manifest).

**Códigos-chave ativos:** `HomeActivity.java`, `ui/HomeSurface.java`, `ui/Overlays.java`, `ui/AerialWallpapers.java`, `DynamicBarView.java`, `DynamicBarModel.java`, `PerformanceMode.java`, `ime/PhilcoQwertyIme.java`, `media/{MusicActivity,MusicPlaybackService,PlaybackQueue,PlaybackState,PlayerFormatter,VolumeMath,TvTuningProfile,EqualizerPanel,UserSoundPresets}.java`, `remote/{RemoteCommandServer,RemoteCommandService,BootReceiver,SpeakerSyncHelper}.java`, `weather/{WeatherRepository,WeatherFormatter,City}.java`, `assistant/{ApiKeyStore,HolidayCalendar}.java`, `ui/{IdleView,AppCatalog,DiagnosticsPanel,Icons}.java`.

---

## Build / Teste / Lint / Device (use **só** `tools/dev/build.sh` e `tools/dev/tv.sh`)

| Ação | Comando |
|------|---------|
| Build debug + SHA-256 (ativo) | `tools/dev/build.sh` (default `MODULE=ultra-home`, tarefa `:app:assembleDebug`) |
| Build release + SHA-256 (legado) | `tools/dev/build.sh legacy` |
| Qualquer tarefa Gradle (ativo) | `tools/dev/build.sh ultra-home <tarefa>` (ex.: `lintDebug`, `testDebugUnitTest`) |
| Build + install na TV (ativo) | `tools/dev/build.sh install` (ou `tools/dev/build.sh ultra-home install`) |
| Plano seco (sem chamar Gradle) | `tools/dev/build.sh --print-plan` |
| Conectar ADB | `tools/dev/tv.sh connect` (192.168.0.71:5555) |
| Foco atual | `tools/dev/tv.sh focus` |
| Injetar D-pad | `tools/dev/tv.sh key 20 20 23` (19=↑ 20=↓ 21=← 22=→ 23=OK 4=Back) |
| Screenshot | `tools/dev/tv.sh shot [arquivo]` → `output/captures/` (usa `/sdcard` + pull; `exec-out` falha) |
| Logs filtrados | `tools/dev/tv.sh logs [n]` (FATAL/ANR + tags app) |
| Abrir Home / Música (BUG: usa PKG legado) | **Não use** `tv.sh home\|music` — veja armadilha abaixo. Use direto: `.toolchain/android-sdk/platform-tools/adb.exe -s 192.168.0.71:5555 shell am start -n com.philco.dynbar/.HomeActivity` (ou `.media.MusicActivity`; o Service é só na linha abaixo, via `am startservice`) |
| Central Remota | `tools/dev/tv.sh server start|stop|status` (BUG: atinge legado). Direto: `.toolchain/android-sdk/platform-tools/adb.exe -s 192.168.0.71:5555 shell am startservice -n com.philco.dynbar/.remote.RemoteCommandService` |
| Ping HTTP :8766 | `tools/dev/tv.sh ping` (package-agnostic, funciona) |
| Testes JVM (12 classes no ativo) | `tools/dev/build.sh ultra-home testDebugUnitTest` — XML do ativo em `source/philco-ultra-home/app/build/test-results/testDebugUnitTest/*.xml` (o CI publica XML do legado) |
| Lint ativo | `fatal 'NewApi'` + `disable ExpiredTargetSdkVersion/WrongConstant/ProtectedPermissions` — **sem baseline** |

**Toolchain fixo** em `.toolchain/` (JDK 17.0.21+9, Android SDK, Gradle 8.9, `GRADLE_USER_HOME`). O script já exporta `JAVA_HOME`, `ANDROID_SDK_ROOT`, `GRADLE_USER_HOME`. **NUNCA use `gradlew.bat`/`./gradlew`**: o wrapper só existe no módulo legado (`source/philco-home/gradlew`) e crasha neste host (4 `hs_err_pid*.log` em `source/philco-home/`); o módulo ativo não tem wrapper nenhum. `tools/dev/build.sh` é Git Bash/MSYS2 (`cygpath`, `MSYS2_ARG_CONV_EXCL`) — não roda em PowerShell puro.
**`--offline` fixo** (`tools/dev/build.sh:87`): sem rede — não adicione dependência nova sem plano; o cache está em `.toolchain/gradle-home`.

**CI (`.github/workflows/android-build.yml`):** roda `assembleDebug` + `testDebugUnitTest` no **módulo LEGADO** — não builda o ativo. Artifact 14 dias, sem install/deploy/assinatura.

---

## Constraints críticos (não negocie)

- **API 19 obrigatória** — `minSdk=targetSdk=19`; `NewApi` = FATAL no lint.
- **Sem Compose / WebView / frameworks pesados** — RAM/CPU limitados (~512 MB).
- **Preserve Realtek middleware** — `TvManager`, `SourceMenu`, `TSB_Tv`, `RTKSettings`, CVTE key service, IR, Tuner, Audio/Video HAL, OMX, `com.tsb.tv` — **nunca remova por nome "obsoleto"**.
- **Assinatura v1 + armeabi-v7a** — KitKat só valida v1; `enableV2Signing false`, `abiFilters 'armeabi-v7a'`.
- **Conscrypt 2.5.2 única lib nativa** — TLS 1.2 no KitKat.
- **PROIBIDO — véu/faixas escuras sobre o wallpaper** — nenhum véu, faixa, banda, gradiente-escuro fixo ou overlay semitransparente/opaco sobre o wallpaper sem ordem EXPLÍCITA do dono. Removidos em 08/12/2026 (`D-UI-02`, `docs/AI_DECISIONS.md`) após rejeição do dono ("coisa demoníaca, que não se repita"). Se faltar contraste de texto, a solução NÃO é reintroduzir véu por conta própria.

---

## Validação — rótulos exatos (ordem obrigatória)

```
ANALYZED → IMPLEMENTED → COMPILED → OFFLINE_VALIDATED → INSTALLED → DEVICE_VALIDATED → VISUALLY_CONFIRMED
```

- `ANALYZED` fonte/logs inspecionados · `IMPLEMENTED` mudança no source · `COMPILED` build passou · `OFFLINE_VALIDATED` testes sem device · `INSTALLED` APK na TV · `DEVICE_VALIDATED` função testada no device real · `VISUALLY_CONFIRMED` saída física confirmada

**Nunca confunda estados.** "Compilar não valida nada no produto." Evidência: `output/captures/` (screenshots) e `_evidence/` (logcat, PSS/meminfo, diffs, medições).

---

## Quirks do device (verificados)

- TV: 192.168.0.71:5555, Android 4.4.2/API 19. Root adb disponível.
- **Se o dono estiver assistindo TV: não injetar teclas.**
- **NUNCA `am force-stop com.philco.dynbar`**: reverte o IME default para LatinIME (o IMMS do KitKat reescreve o default a cada `install -r`/reboot → reaplicar `ime set`, ver armadilhas). O default de fábrica é LatinIME, não o Philco QWERTY — confirme com `settings get secure default_input_method` (`docs/AI_DECISIONS.md:69`; `docs/RESPOSTAS_AGENTES.md:212`).
- Teclas 24/25/164 (volume/mudo) consumidas pelo firmware → nunca chegam ao `onKeyDown`.
- Foco/D-pad: `android:nextFocus*` no XML + `focusSearch`/`requestFocus` no código; `dispatchKeyEvent` sintético não navega; container full-screen focável some o foco; `setVisibility` em pai com filho focado derruba o foco (devolva no código).
- Limitações: SmartTube 720p crasha (SIGSEGV ~2 min — `docs/CURRENT_STATE.md:116`); player nativo Realtek rejeita 720p local; `TvManager.standBy()` desativado → usar `PowerManager.goToSleep`; sem controle IR funcional (use ADB/D-pad).
- `TvTuningReceiver` registra actions de **dois** packages (`com.philco.ultra777.home.*` e `com.philco.dynbar.*`) — as antigas **não são lixo**.
- **`BOOT_COMPLETED` não chega ao app** neste firmware (whitelist CVTE; nem `am broadcast` entrega) — o reboot é coberto pelo `HomeActivity.onCreate`, que é o caminho garantido (`docs/AI_HANDOFF.md:477,482`).

---

## Armadilhas que custam caro (verificadas)

| Armadilha | Consequência | Correção |
|-----------|--------------|----------|
| `tools/dev/tv.sh:18` tem `PKG="com.philco.ultra777.home"` hardcoded | `tv.sh home\|music\|server` atinge app desabilitado/vazio | Use adb direto: `am start -n com.philco.dynbar/...`; status real da Central = `dumpsys activity service com.philco.dynbar/.remote.RemoteCommandService` (`remote_command_pin=`) |
| `gradlew.bat` neste host | Crash JVM (`hs_err_pid*.log`) | Use **só** `tools/dev/build.sh` |
| Módulo ativo não tem release signing | `assembleRelease` gera `app-release-unsigned.apk` que não instala | Use `assembleDebug` (default) |
| CI builda o módulo legado | Verde no CI ≠ ativo builda | Rode `tools/dev/build.sh` localmente |
| `adb exec-out screencap` | Falha silenciosa nesta ROM | `screencap -p /sdcard/...` + `adb pull` |
| Tecla MENU (82) | Vira HOME (IME intercepta) | Não use MENU; use D-pad/OK/Back |
| IME não reaplicado após `install -r` | Teclado quebrado até reboot | `.toolchain/android-sdk/platform-tools/adb.exe -s 192.168.0.71:5555 shell ime set com.philco.dynbar/.ime.PhilcoQwertyIme` |
| Container full-screen focável | Foco some (FocusFinder só acha fora) | Container **não focável**; filhos navegam via `nextFocus*` |
| `setVisibility(GONE)` em pai com filho focado | Foco derrubado, card pisca | Devolva foco no código após troca |
| `AudioManager.isStreamMute()` | Não existe em API 19 (`@hide`) | `getStreamVolume(STREAM_MUSIC) == 0` |
| Git Bash converte `/` inicial | `adb install /caminho` falha | `MSYS2_ARG_CONV_EXCL='*'` + caminhos `C:/...` (já no `build.sh`) |
| `gfxinfo` não exposto | Não há métrica de frame time | Não prometa |
| WIP de outro ator quebrando `testDebugUnitTest` | Suíte vermelha sem culpa sua | Isole com `assembleDebug`, não toque no código alheio (D-PROCESS-03) |
| 2 agentes na mesma TV | Evidência corrompida | **1 device task = 1 spawn**; confirme `docs/RESPOSTAS_AGENTES.md` antes de respawnar (D-PROCESS-01) |
| Manifest do ativo sem `versionCode`/`versionName`/`package` | Procurar no `AndroidManifest.xml` não acha — vivem em `app/build.gradle` (linhas 4, 10, 11) | Editar só `app/build.gradle` |
| Legado tem fontes em `src/` (não `src/main/java`) | Editar `src/main/java` no legado não compila — `java.srcDirs = ['src']` e `src/debug/**`/`src/test/**` excluídos do MAIN | Editar `source/philco-home/src/` (`source/philco-home/build.gradle:17,23-28`) |

---

## Delegação e evidência (obrigatório para tarefa não trivial)

- Supervisor (`nemotron-ultra`) **NÃO implementa, NÃO builda, NÃO testa, NÃO documenta sozinho** — delegue via `Task` + `Promise.all` (paralelo).
- Roles: `architect` (análise), `reviewer` (revisão), `tester` (build/install/device), `vision` (screenshots — **obrigatório para UI**), `docs` (handoff), `simplifier`.
- Prompt de delegação **deve conter**: branch, commit, device state, APK versionCode, SHA-256, arquivos alvo, critério de aceite explícito.
- **Evidência sem sub-agente = "não verificado".** Tester sem logcat/meminfo/PSS é insuficiente (a ROM não expõe `gfxinfo`).
- Cota free esgotando: supervisor pode implementar pontualmente e **registrar em `docs/RESPOSTAS_AGENTES.md`** o que fez e por que não delegou (D-PROCESS-02).

---

## Git / Segredos

- Antes de editar: `git status` + commit base. **Árvore suja = trabalho em andamento → preservar**, nunca descartar. Nunca `reset --hard`, `clean`, `push --force`, `branch -D`.
- **Commit/push só por ordem expressa do dono** (prepare o diff e proponha a mensagem). `origin` = `https://github.com/Novogui/philco-os-source`.
- Segredos fora do git (`.gitignore`): `.toolchain/` (JDK/SDK/Gradle, keystores, `signing.properties`), `*.jks`, `*.keystore`, `*.apk`, `local.properties`, `output/`, `.tmp-adb/`. Nunca comitar.
- **`_evidence/` não está no `.gitignore`** (screenshots/logs com PIN da Central Remota) — nunca `git add -A` sem revisar; adicione `_evidence/` ao `.gitignore` ou comite seletivamente.
- Backup antes de editar arquivo do produto: `.bak-<tema>-<data>` (vale para código, **não para este AGENTS.md** — histórico git é o backup).

---

## Firmware — investigação offline apenas

- Scripts: `scripts/extract_firmware.py`, `inventory_firmware.py`, `validate_baseline.py`, `compare_firmware.py`, `repack_firmware.py`, `verify_outer_firmware.py`, `create_dev_copy.py`, `validate_dev_copy.py`, `promote_*_release.ps1`, `build_slim_stage.ps1`, `integrate_launcher.ps1`, `rasterize_*.py`, `generate_idle_aurora_png.py`.
- **Nada de flashear/escrever partições** em trabalho autônomo de rotina.
- Antes de propor mudança: board revision, SoC, panel, layout de partições, NVRAM/calibração/MAC preservados, backup verificado, recovery capability, failure modes documentados.

---

## Documentação (fonte de verdade = `docs/`)

**Ordem de leitura:** `docs/AI_START_HERE.md` → `docs/CURRENT_STATE.md` → última entrada de `docs/AI_HANDOFF.md`. **O §2 de `AI_START_HERE.md` está desatualizado** (diz que `build.sh` = release e manda `tv.sh home|music`): use a tabela de comandos deste arquivo. Índice: `docs/DOCUMENTATION_INDEX.md`.

**Arquivos na raiz (`AI_HANDOFF.md`, `AI_DECISIONS.md`, `AI_TEST_RESULTS.md`) são cópias antigas/truncadas — não use.**

**Handoff obrigatório** após tarefa significativa: em `docs/AI_HANDOFF.md`, seções `Current state / Completed work / Files modified / Tests executed / Results / Problems found / Risks / Next owner / Next exact action` + commit hash, branch, APK versionCode, SHA-256, device state, Home ativa.

**Standards completos:** `docs/CODING_STANDARDS.md` (API 19, zero alocação em onDraw/onLayout, D-pad first, Realtek preservado, 60fps, ~512MB) e `docs/PERFORMANCE_QUICKREF.md`.

**Config de agentes/modelos:** `opencode.json` (projeto) e `~/.config/opencode/opencode.jsonc` (global); verificador `node tools/dev/check-agents.js`. **Não duplique aqui.**

**Protocolo de delegação completo:** `docs/DELEGATION_PROTOCOL.md` + quickref `docs/DELEGATION_QUICKREF.md`.
