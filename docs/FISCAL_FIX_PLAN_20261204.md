# Fiscal Fix Plan — 04/12/2026

## Contexto
- **Branch:** `pad/rev13-close-gaps`
- **Estado da árvore:** suja, com 721 linhas alteradas desde o commit `875f202`
- **Fonte de verdade:** pasta `docs/` (não usar cópias truncadas da raiz)

## Riscos estruturais (críticos)

1. **God classes** — classes grandes e difíceis de manter/testar:
   - `MainActivity`: 6209 linhas / 327 métodos
   - `MusicActivity`: 3249 linhas
   - `AuroraDynamicBarView`: 1542 linhas
   - `RemoteCommandServer`: 1134 linhas

2. **Zero testes automatizados** — não existem pastas `src/test` nem `androidTest`.

3. **Árvore suja há dias** — 721 linhas pendentes desde `875f202`, sem merge/revisão confirmada.

## Riscos altos

- **Lint baseline:** 1264+ linhas, com 3 categorias desabilitadas.
- **StaticFieldLeak** em `MainActivity:3085`.
- **WifiManagerPotentialLeak** (risco de vazamento de referência ao Wi-Fi).
- **Binários pesados no git:** `android19.jar` com 20,8 MB.

## Plano por prioridade

| Prioridade | Ação | Esforço | Responsável sugerido |
|------------|------|---------|----------------------|
| P0 | Remover/mitigar StaticFieldLeak (MainActivity:3085) e WifiManagerPotentialLeak | Pequeno | architect |
| P0 | Quebrar god classes iniciais (MainActivity, MusicActivity) | Grande | architect |
| P1 | Revisar e reduzir lint baseline; reativar categorias desabilitadas | Médio | reviewer |
| P1 | Mover binários pesados (android19.jar) fora do git (LFS ou exclusão) | Médio | reviewer |
| P2 | Criar suíte de testes automatizados (src/test e androidTest) | Grande | tester |
| P2 | Acompanhar e limpar árvore suja (721 linhas desde 875f202) | Médio | docs |
| P3 | Documentar decisões e rótulos de evidência no plano | Pequeno | docs |

## Rótulos de evidência

Fluxo obrigatório para cada item corrigido:

**ANALYZED → REPRODUCED → FIXED → REVIEWED → VISUALLY_CONFIRMED**

Regra de ouro: **compilar não valida produto.** Um build bem-sucedido não substitui teste funcional, revisão de código nem confirmação visual do comportamento.

## Correções aplicadas nesta sessão (04/12)

| # | Arquivo | Mudança | Status |
|---|---------|---------|--------|
| 1 | `source/philco-home/settings.gradle` | **Novo.** `pluginManagement`/`dependencyResolutionManagement` com google/mavenCentral. Corrige o CI vermelho (AGP não resolvia sem `google()`). | FIXED |
| 2 | `source/philco-home/build.gradle` | `java.exclude '**/test/**'` no main (teste não vaza pro app) + `debug { java.exclude '**/*.java' }` (probes de preview quebram build CLI/CI). + `testImplementation junit:4.13.2`. | FIXED |
| 3 | `source/philco-home/src/test/.../NewsContentFilterTest.java` | **Novo.** 1º teste automatizado JVM (9 casos). | FIXED |
| 4 | `.github/workflows/android-build.yml` | Passo `testDebugUnitTest` + upload de resultados. | FIXED |

## Evidências (tester/verificação)

| Item | Rótulo | Evidência | Data | Responsável |
|------|--------|-----------|------|-------------|
| Build Debug | COMPILED | `BUILD SUCCESSFUL in 37s` (após fixes); APK 4.693.940 bytes | 04/12 | tester |
| Build Release offline | COMPILED | `BUILD SUCCESSFUL in 28s` (`--offline`) | 04/12 | tester |
| 1º teste unitário | OFFLINE_VALIDATED | `tests=9 skipped=0 failures=0 errors=0` (NewsContentFilterTest) | 04/12 | tester |
| Harness dynbar | OFFLINE_VALIDATED | 32/32 PASS (exit 0) | 04/12 | tester |
| Harness diag | OFFLINE_VALIDATED | 20/20 PASS (exit 0) | 04/12 | tester |
| CI (GitHub) | REPRODUCED | Run #1 `failed` em 15s (commit 95aa792) — causa: `settings.gradle` ausente | 04/12 | fiscal |
| Visual (cards) | ANALYZED | Sobreposição de texto p3/p4/k5/k6; card desalinhado k6; toast truncado | 04/12 | vision |

> Pendente: rodar o CI após commitar as correções para confirmar verde (REVIEWED). Nenhuma validação em device foi feita nesta sessão.

## Commits desta sessao (branch pad/rev13-close-gaps)

| Commit | Conteúdo |
|--------|----------|
| `2c613fb` | P0: settings.gradle + build.gradle (excludes + junit) + 1o teste + CI testDebugUnitTest + docs |
| `20da251` | Security+lint: escopo /api/delete //api/move restrito a PhilcoOS; power() audit log; catch logging; WifiManager leak |
| `9006562` | StaticFieldLeak: weather AsyncTask -> estatico + WeakReference (lint confirma remocao do baseline) + WIP morph/kimi pre-existente (NAO validado em device) |

**Lint pos-fix:** `StaticFieldLeak` e `WifiManagerPotentialLeak` sairam do baseline ("not found in the project — perhaps they have been fixed"). Release e Debug compilam; teste 9/9.

## Ainda em aberto (proxima sessao)
- **Race CRITICA** `MusicPlaybackService` (player/prepared/status/queue multi-thread). Plano do reviewer: confinar MediaPlayer a um `HandlerThread "PhilcoPlayer"` (postar play/pause/resume/seekTo/release + listeners; ler estado pelo mesmo handler). **Precisa teste em device** — nao fazer no escuro.
- `power()`: auditoria ainda rasa (registrar metodo executado + resultado + IP de origem).
- Decomposicao da MainActivity (plano em PLANO_DECOMPOSICAO_MAINACTIVITY.md) — lotes de menor risco.
- Confirmar CI verde (abrir PR ou push em main; workflow nao roda em push de branch comum).
