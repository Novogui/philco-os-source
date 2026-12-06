# PHILCOOS ULTRA 777 — COMECE AQUI (para agentes de IA)

**Leia este arquivo ANTES de qualquer tarefa.** Não repita descobertas, não quebre o que funciona.

---

## ⚡ Checklist de entrada (obrigatório)

```
[ ] tools/dev/tv.sh connect          # Conecta ADB à TV (192.168.0.71:5555)
[ ] tools/dev/tv.sh focus            # Verifica o que o usuário está fazendo
[ ] git status                       # Árvore suja = trabalho em andamento (não descarte)
[ ] Leia última entrada de docs/AI_HANDOFF.md
[ ] Leia docs/CURRENT_STATE.md
[ ] Leia docs/AI_DECISIONS.md (se vai propor mudança)
```

**Se o usuário estiver assistindo TV: NÃO injete teclas — espere ou peça.**

---

## Time de agentes (OpenCode)

- **56 agentes** em `opencode.json`: 7 papéis × (primário + 7 fallbacks).
- Papéis: `nemotron-ultra` (supervisor), `reviewer`, `architect`, `tester`, `vision`, `docs`, `simplifier`.
- Comandos (`~/.config/opencode/commands/`): `/autonomous`, `/build`, `/validar`, `/porte`, `/navegar`, `/medir`, `/colab`, `/handoff`, `/revisar`, `/testar`, `/planejar`, `/simplify`.
- Verificador: `node tools/dev/check-agents.js` (exit 0 = configuração válida).
- Método (depuração, TDD, revisão, worktrees): plugin Superpowers.

---

## 1. Produto em uma frase

Launcher premium para TV Philco PH42F10DSGWAVA (Android 4.4.2 / API 19, Realtek RTD298X, 1280×720): Home com dock, clima, notícias, mini-player, Dynamic Bar; controle de fonte Realtek, volume/mudo, Central Remota HTTP na LAN (porta 8766).

- Workspace: `C:\PhilcoOS` (nunca clone em outro lugar)
- Módulo ativo: `source/philco-ultra-home` · pacote `com.philco.dynbar` (Home padrão e única na TV) · `source/philco-home` congelado (legado/fallback)
- Alvo: 1280×720, 160 dpi, API 19, Java 8, Views + Canvas nativas
- **Proibido:** Compose, WebView como launcher, frameworks pesados, APIs > 19

---

## 2. Comandos essenciais (use wrappers)

| Ação | Comando |
|------|---------|
| Build Release + SHA-256 | `tools/dev/build.sh` |
| Build + Install na TV | `tools/dev/build.sh install` |
| Conectar ADB | `tools/dev/tv.sh connect` |
| Ver foco atual | `tools/dev/tv.sh focus` |
| Abrir Home / Música | `tools/dev/tv.sh home \| music` |
| Navegação D-pad | `tools/dev/tv.sh key 20 20 23` (19=↑ 20=↓ 21=← 22=→ 23=OK 4=Back) |
| Screenshot | `tools/dev/tv.sh shot` → `output/captures/` |
| Logs filtrados | `tools/dev/tv.sh logs` |
| Parar Central Remota | `tools/dev/tv.sh server stop` |

---

## 3. Armadilhas já pagas (NÃO REDESCOBRIR)

| Armadilha | Solução |
|-----------|---------|
| `FocusFinder` só acha candidatos **fora** do retângulo focado | Container focável com filhos focáveis = filhos inalcançáveis. Quem navega são os filhos. |
| `android:nextFocus*` = única forma confiável de encadear foco | `dispatchKeyEvent` sintético não navega no KitKat; use `focusSearch` + `requestFocus`. |
| Container full-screen focável | **Nunca faça** — some o foco. |
| `AudioManager.isStreamMute()` não existe no API 19 (`@hide`) | Use `getStreamVolume(STREAM_MUSIC) == 0` (helper `isMusicMuted`). |
| `adb exec-out screencap` falha nesta TV | Grave em `/sdcard` e faça `pull`. |
| Git Bash converte args começando com `/` | Use `MSYS2_ARG_CONV_EXCL='*'` e caminhos `C:/...`. |
| Teclas volume/mudo (24/25/164) não chegam ao `onKeyDown` | Firmware consome e mostra OSD dele. |
| `setVisibility` em pai com filho focado derruba foco | Devolva o foco no código após troca de faixa (ex.: `skipHomeTrack`). |

---

## 4. Rótulos de evidência (ordem obrigatória)

```
ANALYZED → IMPLEMENTED → COMPILED → OFFLINE_VALIDATED → INSTALLED → DEVICE_VALIDATED → VISUALLY_CONFIRMED
```

**Compilar não valida nada no produto.** Para toda claim, registre caminho do evidence ou linhas do log.

---

## 5. Estado atual (resumo)

| Item | Status | Evidência |
|------|--------|-----------|
| Home, dock, clima, notícias | `DEVICE_VALIDATED` | TV estável |
| Mini-player (foco D-pad) | `DEVICE_VALIDATED` | `♫ \|◀ ▶ ▶\|` |
| Logos dock + engrenagem/paisagem/power/vinil | `VISUALLY_CONFIRMED` | Screenshots |
| Dynamic Bar Fase 0 + Fase 1 passo 1 | `COMPILED` + harness 32/32 | `tools/dynbar_harness` |
| Central Remota | `DEVICE_VALIDATED` | start/stop no Painel Rápido, PIN real na barra (DYNBAR-MISSION-01/02) |
| Modo Desempenho / Aerial / Preferências / Diagnóstico / Repouso | `DEVICE_VALIDATED` | PHILCOOS-AERIAL-01 (06/12 11:02) |

**Último APK (06/12 11:02):** `com.philco.dynbar` v13 / `2.0-ultra-home`, SHA-256 `ABA2CA24FFAF7725E0D340DD8C9CE8B64488E9EABA430F67DC4DE6FADD1EF627` (2.331.156 B). Estado completo: `docs/CURRENT_STATE.md`.

---

## 6. Próximas tarefas (ordem sugerida)

1. **Revisar diff AERIAL-01 e commitar seletivamente** — WIP validado no device, aguardando ordem do dono (revisão ERNIE cross-CLI: APROVADO COM RESSALVAS; único achado BAIXA relevante: `HomeSurface.pendingRecycle` só recicla dentro do if de troca).
2. **Medir gfxinfo/frame time + validar comportamento pós-reboot** — pendências reais do AERIAL-01 (12 estados e Modo Desempenho já validados 06/12 ~11:10).
3. **Quirk do IME:** após cada `install -r`/reboot, reaplicar `ime set com.philco.dynbar/.ime.PhilcoQwertyIme` (IMMS KitKat reescreve o default). Com `android:process=":ime"` o teclado sobrevive à morte do processo do launcher (IME-PROCESS-01, validado).
4. **Organização do repo (ORG-01, 06/12):** plano de arquivo/limpeza e decisões pendentes do dono no topo de `docs/RESPOSTAS_AGENTES.md`.

---

## 7. Onde as coisas estão (referência rápida)

> **Atenção (ORG-01):** os caminhos abaixo são do módulo **legado** (`philco-home`, congelado). No módulo ativo (`philco-ultra-home`, pacote `com.philco.dynbar`): `HomeActivity.java`, `ui/HomeSurface.java`, `ui/Overlays.java`, `ui/AerialWallpapers.java`, `PerformanceMode.java`, `DynamicBarView.java`, `ime/PhilcoQwertyIme.java`, `ui/{IdleView,AppCatalog,DiagnosticsPanel}.java`.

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

---

## 8. Mapa de documentação (links úteis)

| Arquivo | Para que serve |
|---|---|
| `docs/CURRENT_STATE.md` | Estado resumido + tarefas abertas |
| `docs/AI_HANDOFF.md` | Histórico tarefas, arquivos, build, teste, próximo owner |
| `docs/AI_DECISIONS.md` | Decisões técnicas e rejeições com motivo |
| `docs/AI_TEST_RESULTS.md` | Resultados de teste por tarefa com capturas/métricas |
| `docs/DOCUMENTATION_INDEX.md` | Índice curado |
| `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` | Spec produto/UX + evidências |
| `docs/PHILCOOS_ULTRA_777_DESIGN.md` | Design visual (frames 1280×720) |
| `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md` | Plano revisado (Lotes A/B) |
| `docs/DYNAMICBAR_PHASE1_PROPOSAL.md` | Proposta Fase 1 Dynamic Bar |
| `docs/DIAGNOSTICS_PANEL_PROPOSAL.md` | Proposta painel diagnóstico |
| `AGENTS.md` (raiz) | Contrato de agentes |

> **⚠️ Regra de ouro:** `docs/` é a fonte de verdade. Arquivos `AI_HANDOFF.md`, `AI_DECISIONS.md`, `AI_TEST_RESULTS.md` na **raiz** são cópias antigas/truncadas — **não use como referência**.

---

## 9. Protocolo de delegação (supervisor)

**Arquivo:** `docs/DELEGATION_PROTOCOL.md` — Leitura obrigatória se você é o supervisor (`nemotron-ultra`).

| Regra de ouro | Ação |
|---------------|------|
| Não trabalhe sozinho | Delegação via `Task` tool obrigatória |
| Paralelismo | `Promise.all([Task, Task, Task])` |
| Contexto completo | Branch, commit, device state, arquivos, critério de aceite |
| Evidência real | Log, XML, SHA-256, screenshot path — sem sub-agente = não verificado |

**Anti-patterns:** editar+buildar+testar sozinho, olhar screenshot sem `vision`, atualizar docs sem `docs`, tasks sequenciais.

---

## 10. Backup antes de editar

```bash
cp X.java X.java.bak-<tema>-<AAAAMMDD-HHMM>
```
