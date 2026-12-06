# PhilcoOS Ultra 777 — Índice de documentação

**Data de referência:** 03/12/2026
**Escopo:** documentos do repositório que importam para o produto e para a
coordenação de agentes. Material de terceiros em `.toolchain/`, `output/` e
`prompts/` não é listado aqui.

> **Regra de ouro: `docs/` é a fonte de verdade.** Os arquivos `AI_HANDOFF.md`,
> `AI_DECISIONS.md` e `AI_TEST_RESULTS.md` na **raiz** do repositório são cópias
> antigas e truncadas; **não usem como referência**.

---

## 📖 Ordem de leitura recomendada (novos agentes)

1. `docs/AI_START_HERE.md` — **Ponto de entrada único** (comandos, armadilhas, estado, tarefas)
2. `docs/CURRENT_STATE.md` — Estado resumido (APK, validado, tarefas abertas, limitações)
3. `docs/AI_HANDOFF.md` — Última entrada = contexto imediato do que está acontecendo
4. `AGENTS.md` (raiz) — Contrato de agentes: papéis, regras, modelo, evidência
5. `docs/DOCUMENTATION_INDEX.md` — Este arquivo (navegação)

---

## 1. Porta de entrada (leia primeiro)

| Arquivo | Para que serve |
|---|---|
| `docs/AI_START_HERE.md` | **Ponto de entrada único** para agentes: comandos, armadilhas já pagas, estado atual, tarefas abertas. |
| `docs/CURRENT_STATE.md` | Resumo curto do estado atual (APK, validado, tarefas abertas, limitações, comandos). |
| `AGENTS.md` (raiz) | Contrato de agentes: papéis, regras, segurança, modelo primário (DeepSeek V4.1 Flash) + cadeia de fallback, critérios de evidência. |
| `README.md` (raiz) | Visão geral do produto, estrutura, build e assinatura. |

---

## 2. Coordenação e evidência (fonte de verdade)

| Arquivo | Para que serve | Atualize quando |
|---|---|---|
| `docs/AI_HANDOFF.md` | Histórico de tarefas, arquivos modificados, build, teste, próximo owner/ação. | **Após toda tarefa significativa** |
| `docs/AI_DECISIONS.md` | Decisões técnicas e rejeições, com motivo. | Ao decidir/rejeitar algo técnico |
| `docs/AI_TEST_RESULTS.md` | Resultados de teste por tarefa, com capturas e métricas. | Após rodar testes no device |

---

## 3. Produto, arquitetura e design

| Arquivo | Para que serve |
|---|---|
| `docs/PHILCOOS_ULTRA_777_GLASS_AURORA.md` | Documento principal do produto (Glass & Aurora 2.0) — spec + evidências. |
| `docs/PHILCOOS_ULTRA_777_DESIGN.md` | Spec de produto, UX/UI e direção de arte (frames 1280×720). |
| `docs/PHILCOOS_ULTRA_777_ARCHITECTURE.md` | Arquitetura do sistema. |
| `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md` | Plano revisado (Lotes A e B), escopo e ordem de execução. |
| `docs/PORTING_INVENTORY.md` | Inventário read-only do porte Central Remota/Música para o módulo ativo (06/12). |
| `docs/PHILCOOS_BUILD_STRATEGY.md` | Estratégia de build. |
| `docs/BUILD_PACKAGING_REQUIREMENTS.md` | Requisitos de empacotamento. |
| `docs/SYSTEM_MANIFEST.md` | Manifesto do sistema. |

---

## 4. Hardware, firmware e plataforma

| Arquivo | Para que serve |
|---|---|
| `docs/DEVICE_PROFILE.md` | Perfil do dispositivo. |
| `docs/HARDWARE_DEPENDENCIES.md` | Dependências de hardware. |
| `docs/ORIGINAL_FIRMWARE_ANALYSIS.md` | Análise do firmware original. |
| `docs/PARTITION_ANALYSIS.md` | Layout de partições. |
| `docs/EXTRACTION_BLOCKER.md` | Bloqueios de extração. |
| `docs/REMOVAL_CANDIDATES_WITH_EVIDENCE.md` | Candidatos a remoção com evidência. |
| `docs/VERIFIED_KEEP_COMPONENTS.md` | Componentes confirmados para manter. |
| `docs/TECHNICAL_AUDIT.md` | Auditoria técnica. |
| `docs/REAR_DPAD_KEYPAD_REVERSE_ENGINEERING_20261123.md` | Engenharia reversa do D-pad traseiro. |
| `docs/INVESTIGATION_UPDATE_PERSISTENCE.md` | Investigação de persistência. |

---

## 5. Validação e baseline

| Arquivo | Para que serve |
|---|---|
| `docs/BASELINE_VALIDATION.md` | Validação de baseline. |
| `docs/DEVELOPMENT_COPY_VALIDATION.md` | Validação da cópia de desenvolvimento. |
| `docs/OPEN_QUESTIONS.md` | Perguntas em aberto. |

---

## 6. UI, Dynamic Bar e design de componentes

| Arquivo | Para que serve | Status |
|---|---|---|
| `docs/DYNAMICBAR_AUDIT_20261128.md` | Auditoria da Dynamic Bar (8 estados reais na TV). | Referência |
| `docs/DYNAMICBAR_PHASE1_PROPOSAL.md` | Proposta Fase 1 Dynamic Bar (núcleo puro + view). | **Implementada** (ativa no produto) |
| `docs/LOGOS_AUDIT_20261128.md` | Auditoria de logos. | Referência |
| `docs/design/frames_1280x720/` | Frames de design 1280×720 (referência visual). | Referência |

---

## 7. Propostas (status)

| Arquivo | Status | Próxima ação |
|---|---|---|
| `docs/DIAGNOSTICS_PANEL_PROPOSAL.md` | **Implementada** (`ui/DiagnosticsPanel.java` em uso — AI_DECISIONS DYNBAR-MISSION-02) | — |
| `docs/DYNAMICBAR_PHASE1_PROPOSAL.md` | **Implementada** (Fase 1 passo 1 ativa na barra) | — |

---

## 8. Multimídia e streaming

| Arquivo | Para que serve |
|---|---|
| `output/moonlight_apollo_compat.md` | Compatibilidade Moonlight/Apollo. |
| `docs/PHILCOOS_ULTRA_777_PLAN_REVISED.md` | Inclui Gaming Mode com Moonlight (Lote A). |

---

## 9. Ferramentas e automação

| Caminho | Para que serve |
|---|---|
| `tools/dev/build.sh` | Build release offline + SHA-256 do APK. |
| `tools/dev/tv.sh` | Conexão ADB, foco, Home/Música, teclas, screenshot, logs, servidor/ping. |
| `tools/dynbar_harness` | Harness de testes do núcleo da Dynamic Bar (32 testes). |
| `tools/preview/` | Preview engine (layoutlib) — render headless validado. |

---

## 10. Regra de higiene documental (obrigatória)

- **Antes de editar:** leia a última entrada de `docs/AI_HANDOFF.md`.
- **Não apague** evidência anterior; registre a nova em cima.
- **Não trate** as cópias da raiz (`AI_HANDOFF.md`, `AI_DECISIONS.md`, `AI_TEST_RESULTS.md`) como fonte de verdade.
- **Atualize** `docs/CURRENT_STATE.md` quando o estado do produto mudar de forma relevante (APK, fonte, tarefa concluída).
- **Registre** no handoff: commit hash, branch, APK version, APK SHA-256, device state, selected source, Home launcher state.

---

## 11. Protocolo de delegação (novo)

| Arquivo | Para que serve |
|---|---|
| `docs/DELEGATION_PROTOCOL.md` | **Protocolo obrigatório** de delegação para o supervisor (`nemotron-ultra`): quando delegar, templates de prompt, fluxos padrão, anti-patterns, checklist. |

---

## 12. Índices e saúde documental

- Índice completo (todos os 70+ `.md` fora de `.toolchain/`):
  `docs/DOCUMENTATION_FULL_INDEX.md`
- Saúde da documentação (contagens, arquivos não-UTF-8, cópias descontinuadas):
  `docs/DOCUMENTATION_HEALTH.md`

---

## 12. Referência rápida de código (arquivos Java principais)

| Arquivo | Responsabilidade |
|---|---|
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