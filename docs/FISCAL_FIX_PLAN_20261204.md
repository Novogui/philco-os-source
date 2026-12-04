# Fiscal Fix Plan — 04/12/2026

## Contexto
- **Branch:** `pad/rev13-close-gaps` — **HEAD `f636591`** (verificado em `.git/refs/heads/pad/rev13-close-gaps`)
- **Estado da árvore:** 12 commits nesta sessão; 2 mudanças em andamento **não commitadas** (testes `DynamicBarEvent`/`DynamicBarState` e Lote 2 weather)
- **Fonte de verdade:** pasta `docs/` (não usar cópias truncadas da raiz)

## Riscos estruturais

1. **God classes** — classes grandes e difíceis de manter/testar:
   - `MainActivity`: **6172 linhas no HEAD `f636591`** (Lote 1: 6555 → 6172; working tree atual maior, Lote 2 weather em andamento)
   - `MusicActivity`: 3249 linhas
   - `AuroraDynamicBarView`: 1542 linhas
   - `RemoteCommandServer`: 1134 linhas

2. **Zero testes automatizados** — **RESOLVIDO**: 5 suítes JVM puro, 51 testes, 0 falhas (ver "Feito (evidência)").

3. **Árvore suja há dias** — **RESOLVIDO** pelos 12 commits desta sessão; restam 2 mudanças em andamento.

## Riscos altos

- **Lint baseline:** 1264+ linhas, com 3 categorias desabilitadas. `StaticFieldLeak` e `WifiManagerPotentialLeak` já eliminados; redução do baseline e reativação das categorias seguem em aberto.
- ~~**StaticFieldLeak** em `MainActivity:3085`~~ — **RESOLVIDO** (commit `9006562`).
- ~~**WifiManagerPotentialLeak**~~ — **RESOLVIDO** (commit `20da251`).
- **Binários pesados no git:** `android19.jar` com 20,8 MB (em aberto).

## Plano por prioridade

| Prioridade | Ação | Esforço | Responsável sugerido | Situação |
|------------|------|---------|----------------------|----------|
| P0 | Remover/mitigar StaticFieldLeak (MainActivity:3085) e WifiManagerPotentialLeak | Pequeno | architect | **Feito** |
| P0 | Quebrar god classes iniciais (MainActivity, MusicActivity) | Grande | architect | **Parcial** — Lote 1 feito; Lotes 3+ abertos |
| P1 | Revisar e reduzir lint baseline; reativar categorias desabilitadas | Médio | reviewer | **Parcial** — 2 achados removidos |
| P1 | Mover binários pesados (android19.jar) fora do git (LFS ou exclusão) | Médio | reviewer | Em aberto |
| P2 | Criar suíte de testes automatizados (src/test e androidTest) | Grande | tester | **Feito** (JVM puro; sem androidTest) |
| P2 | Acompanhar e limpar árvore suja (721 linhas desde 875f202) | Médio | docs | **Feito** — 12 commits; 2 em andamento |
| P3 | Documentar decisões e rótulos de evidência no plano | Pequeno | docs | **Feito** |

## Rótulos de evidência

Fluxo obrigatório para cada item corrigido:

**ANALYZED → REPRODUCED → FIXED → REVIEWED → VISUALLY_CONFIRMED**

Regra de ouro: **compilar não valida produto.** Um build bem-sucedido não substitui teste funcional, revisão de código nem confirmação visual do comportamento.

## Feito (evidência)

| # | Item | Evidência | Commit | Data |
|---|------|-----------|--------|------|
| 1 | **Build reproduzível** — `settings.gradle` já existia no git (estava deletado localmente) | `BUILD SUCCESSFUL` (Debug e Release) | `2c613fb` | 04/12 |
| 2 | **CI corrigido** — probes em `src/debug` quebravam `compileDebugJavaWithJavac`; agora excluídos do variant debug | Correção aplicada; **execução verde do workflow a confirmar** | `2c613fb` | 04/12 |
| 3 | **5 suítes de teste JVM puro no CI** | `NewsContentFilter` 9 + `PlaybackQueue` 11 + `DiagnosticsFormat` 9 + `DynamicBarArbitrator` 15 + `ColorMath` 7 = **51 testes, 0 falhas** | vários | 04/12 |
| 4 | **Segurança** — escopo de `/api/delete` e `/api/move` restrito a `*/PhilcoOS`; `power()` com auditoria | Código em `RemoteCommandServer` | `20da251` | 04/12 |
| 5 | **Lint** — `StaticFieldLeak` e `WifiManagerPotentialLeak` eliminados do `lint-baseline` | "not found in the project — perhaps they have been fixed" | `20da251`, `9006562` | 04/12 |
| 6 | **Decomposição MainActivity — Lote 1** — `util/ColorMath`, `util/DesignTokens`, `util/HomeConst` | `MainActivity` 6555 → **6172 linhas no HEAD** | vários | 04/12 |
| 7 | **Documentação** — plano e handoff atualizados com decisões e evidências | este arquivo + `docs/AI_HANDOFF.md` | — (não commitado) | 04/12 |

### Commits desta sessão (branch `pad/rev13-close-gaps`)

| Commit | Conteúdo |
|--------|----------|
| `2c613fb` | P0: settings.gradle + build.gradle (excludes + junit) + 1º teste + CI `testDebugUnitTest` + docs |
| `20da251` | Security+lint: escopo `/api/delete` e `/api/move` restrito a PhilcoOS; power() audit log; catch logging; WifiManager leak |
| `9006562` | StaticFieldLeak: weather AsyncTask → estático + WeakReference (lint confirma remoção do baseline) + WIP morph/kimi pré-existente (NÃO validado em device) |
| `f636591` | **HEAD** — fechamento da sessão |

> Demais commits da sessão: `29c259f`, `48093c4`, `fd277a5`, `e93c0aa`, `628ca75`, `808f51e`, `b149e27`, `11abfb8` — conteúdo individual **a confirmar** (não reconstruído nesta entrada).

## Em aberto

- **Race CRÍTICA `MusicPlaybackService`** (player/prepared/status/queue multi-thread). Patch pronto em `docs/PLAYER_RACE_FIX.md` (monitor único), **NÃO aplicado**. **Device-gated**: exige teste na TV `PH42F10DSGWAVA` — não fazer no escuro.
- **Decomposição da MainActivity — Lotes 3+** (plano em `PLANO_DECOMPOSICAO_MAINACTIVITY.md`, raiz do repo). Lote 1 concluído.
- **2 mudanças em andamento (não commitadas):** testes `DynamicBarEvent`/`DynamicBarState` e Lote 2 weather.
- **`power()`:** auditoria evoluiu (`20da251`), mas cobertura de método/resultado/IP de origem **a confirmar**.
- **Reduzir o lint baseline** e reativar as 3 categorias desabilitadas.
- **`android19.jar` (20,8 MB)** fora do git (LFS ou exclusão).
- **Confirmar CI verde** (abrir PR ou push em `main`; o workflow não roda em push de branch comum).
- **Cosméticos de cards (vision, ANALYZED):** sobreposição de texto p3/p4/k5/k6; card desalinhado k6; toast truncado.
