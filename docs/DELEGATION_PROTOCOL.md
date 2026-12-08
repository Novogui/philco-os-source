# Protocolo de Delegação Obrigatória — PHILCOOS ULTRA 777

> **REGRA ABSOLUTA:** O supervisor (`nemotron-ultra`) **NÃO IMPLEMENTA, NÃO BUILDA, NÃO TESTA, NÃO DOCUMENTA SOZINHO** em tarefas não triviais.
>
> **Delegação = spawn via `Task` tool em paralelo (`Promise.all`).** Sem delegação = tarefa incompleta.
> Evidência sem sub-agente = **"não verificado"**.

---

## 🔄 Fallback de modelo (quota esgotada) — Cadeia de 7 níveis

> Ordem obrigatória: **melhor → pior** (Artificial Analysis Intelligence Index). Primário = DeepSeek.

| Nível | Modelo | Provider | ID no OpenCode | Quando usar |
|-------|--------|----------|----------------|-------------|
| **Primário** | **DeepSeek V4.1 Flash** | OpenCode | `opencode/deepseek-v4.1-flash-free` (variant: high) | Padrão (melhor índice). `vision` usa Super VL |
| **Fallback 1** | **ERNIE 5.5 Flash** | Kilo Code | `kilo/baidu/ernie-5.5-flash-preview:free` (variant: high) | Quota DeepSeek esgotada |
| **Fallback 2** | ERNIE 5.5 Flash | OpenRouter | `openrouter/baidu/ernie-5.5-flash-preview:free` (variant: high) | Quota ERNIE (Kilo) esgotada |
| **Fallback 3** | Inkling 2 Small | NVIDIA | `nvidia/thinkingmachines/inkling-2-small` (variant: high) | Quota ERNIE esgotada |
| **Fallback 4** | MiniMax M3.1 Flash | NVIDIA | `nvidia/minimaxai/minimax-m3.1-flash` (variant: thinking) | Quota Inkling esgotada |
| **Fallback 5** | Nemotron 3 Ultra 550B | Kilo Code | `kilo/nvidia/nemotron-3-ultra-550b-a55b:free` (variant: high) | Quota MiniMax esgotada |
| **Fallback 6** | Nemotron 3.5 Super VL | OpenCode | `opencode/nemotron-3.5-super-vl-free` (variant: high) | Quota Nemotron 3 Ultra esgotada |
| **Fallback 7** | Nemotron 3.5 Lightning | Kilo Code | `kilo/nvidia/nemotron-3.5-lightning:free` (variant: high) | Último recurso |

### Agentes com cadeia completa (7 fallbacks cada)

| Agente | Primário | FB1 (ERNIE Kilo) | FB2 (ERNIE OpenRouter) | FB3 (Inkling) | FB4 (MiniMax) | FB5 (Nemotron 3 Ultra) | FB6 (Super VL) | FB7 (Lightning) |
|--------|----------|------------------|------------------------|---------------|---------------|------------------------|----------------|-----------------|
| `nemotron-ultra` | `nemotron-ultra` | `nemotron-ultra-fallback-1` | `nemotron-ultra-fallback-2` | `nemotron-ultra-fallback-3` | `nemotron-ultra-fallback-4` | `nemotron-ultra-fallback-5` | `nemotron-ultra-fallback-6` | `nemotron-ultra-fallback-7` |
| `reviewer` | `reviewer` | `reviewer-fallback-1` | `reviewer-fallback-2` | `reviewer-fallback-3` | `reviewer-fallback-4` | `reviewer-fallback-5` | `reviewer-fallback-6` | `reviewer-fallback-7` |
| `architect` | `architect` | `architect-fallback-1` | `architect-fallback-2` | `architect-fallback-3` | `architect-fallback-4` | `architect-fallback-5` | `architect-fallback-6` | `architect-fallback-7` |
| `tester` | `tester` | `tester-fallback-1` | `tester-fallback-2` | `tester-fallback-3` | `tester-fallback-4` | `tester-fallback-5` | `tester-fallback-6` | `tester-fallback-7` |
| `vision` | `vision` | `vision-fallback-1` | `vision-fallback-2` | `vision-fallback-3` | `vision-fallback-4` | `vision-fallback-5` | `vision-fallback-6` | `vision-fallback-7` |
| `docs` | `docs` | `docs-fallback-1` | `docs-fallback-2` | `docs-fallback-3` | `docs-fallback-4` | `docs-fallback-5` | `docs-fallback-6` | `docs-fallback-7` |

### Como trocar no spawn `Task`

```javascript
// Se quota esgotar, troque o agent para o próximo nível:
Task({ agent: "reviewer-fallback-1", ... })  // ERNIE 5.5 Flash (Kilo, high)
Task({ agent: "reviewer-fallback-2", ... })  // ERNIE 5.5 Flash (OpenRouter, high)
Task({ agent: "reviewer-fallback-3", ... })  // Inkling 2 Small (NVIDIA, high)
Task({ agent: "reviewer-fallback-4", ... })  // MiniMax M3.1 Flash (NVIDIA, thinking)
Task({ agent: "reviewer-fallback-5", ... })  // Nemotron 3 Ultra 550B (NVIDIA, high)
Task({ agent: "reviewer-fallback-6", ... })  // Nemotron 3.5 Super VL (OpenCode, high)
Task({ agent: "reviewer-fallback-7", ... })  // Nemotron 3.5 Lightning (Kilo, high)

// Variantes recomendadas:
// - Supervisor/Tester/Docs: "high"
// - Supervisor/Reviewer/Arquiteto/Tester/Docs/Simplifier: "high"
// - ERNIE e Lightning só aceitam até "high"; MiniMax só aceita "thinking"
// - Vision: "high" (Super VL/Ultra/Lightning têm visão nativa; DeepSeek é text-only)
```

> **Nota:** o plugin `model-fallback` faz a troca automática em erros recuperáveis (quota, 429, 5xx). O supervisor só precisa trocar o `agent` no spawn `Task` se quiser forçar um nível específico.

---

## ⚡ Decisão rápida: DELEGAR OU NÃO?

```mermaid
flowchart TD
    A[Tarefa recebida] --> B{Trivial?<br/>1 arquivo, 1 linha,<br/>sem device, sem UI}
    B -->|SIM| C[Faça direto<br/>ANALYZED → IMPLEMENTED]
    B -->|NÃO| D[DELEGAÇÃO OBRIGATÓRIA]
    D --> E[Tipo de tarefa?]
    E -->|Refatoração/cross-module| F[architect + reviewer ANTES]
    E -->|Bug fix/feature| G[architect ANTES → reviewer DEPOIS]
    E -->|Build/install/device| H[tester SEMPRE]
    E -->|UI/screenshot| I[vision SEMPRE]
    E -->|Docs/handoff| J[docs SEMPRE]
    E -->|Investigação/root cause| K[architect + reviewer]
    F --> L[Promise.all paralelo]
    G --> L
    H --> L
    I --> L
    J --> L
    K --> L
    L --> M[Aguarde resultados]
    M --> N[Consolide evidência real]
    N --> O[Resposta final: 3-8 linhas]
```

**Trivial =** correção de typo, ajuste de constante, comentário, 1 linha em 1 arquivo, sem build/device/UI/docs.
**Tudo o mais = DELEGUE.**

---

## 🎯 Tabela de delegação obrigatória

| Se a tarefa envolve... | Spawne (paralelo) | Critério de aceite no prompt |
|------------------------|-------------------|------------------------------|
| **Mudança em >1 arquivo OU cross-module** | `architect` + `reviewer` (ANTES) | "Liste arquivos:linha, riscos API 19, ordem segura, O QUE NÃO FAZER" |
| **Bug fix / feature nova** | `architect` (antes) → `reviewer` (depois) | "Veredito: APROVADO/RESSALVAS/REPROVADO + fix mínimo por achado" |
| **Build / install / rodar na TV** | `tester` (SEMPRE) | "PASS/FAIL/BLOCKED + evidência (log/XML/SHA-256/gfxinfo/meminfo/screenshot)" |
| **UI / screenshot / mockup** | `vision` (SEMPRE) | "Posições dp, diffs vs mockup, overscan 64dp, contraste, Incerto:" |
| **Atualizar AI_HANDOFF/DECISIONS/TEST_RESULTS** | `docs` (SEMPRE) | "Atualize 3 docs com commit hash, branch, APK version, SHA-256, device state" |
| **Investigação / root cause / performance** | `architect` + `reviewer` | "Causa raiz + arquivos:linha + fix mínimo + riscos" |

---

## 📊 Metas de Performance Obrigatórias (tester valida)

| Métrica | Meta | Como medir |
|---------|------|------------|
| **Jank frames (>16ms)** | 0 (ou < 5%) | `adb shell dumpsys gfxinfo <pkg>` |
| **PSS Memory** | < 100MB (ideal < 60MB) | `adb shell dumpsys meminfo <pkg>` |
| **Leaked objects** | 0 Views, 0 Activities, 0 Contexts | `adb shell dumpsys meminfo <pkg>` |
| **CPU idle** | < 20% | `adb shell dumpsys cpuinfo <pkg>` |
| **Zero alocação onDraw** | Verificado no código + lint | Code review + `dumpsys gfxinfo` |

> **Se tester não reportar gfxinfo/meminfo → evidência incompleta → BLOCKED**

---

## 📋 Código pronto para copiar/colar

### Fase 1: ANTES de implementar (análise paralela)
```javascript
// Use SEMPRE para: refatoração, feature nova, cross-module, investigação
const [arch, rev] = await Promise.all([
  Task({
    agent: "architect",
    description: "Arquitetura: impacto da mudança X",
    prompt: `Analise o impacto de [MUDANÇA PROPOSTA] em:
- Arquivos tocados (liste com linhas exatas)
- Dependências cruzadas (quem chama quem)
- Riscos: API 19 (NewApi), memory (~512MB), D-pad focus, Realtek middleware
- Ordem segura de execução (etapas reversíveis)
- O QUE NÃO FAZER

Contexto:
- Branch: [branch] | Commit base: [hash] | Device: [estado TV]
- APK version: [versionCode] | SHA-256: [hash ou "pendente"]
- Arquivos alvo: [lista caminhos]
- Critério de aceite: "Liste arquivos:linha, riscos API 19, ordem segura, O QUE NÃO FAZER"`
  }),
  Task({
    agent: "reviewer",
    description: "Revisão cética: riscos API 19, leaks, regressões",
    prompt: `Revise o código atual em [ARQUIVOS ALVO] (git diff HEAD se houver mudanças):
- Regressões de foco/D-pad na UI de TV
- APIs > 19 (NewApi) — abortOnError true no lint
- Memory leaks: Context static, Handler/Runnable sem remove, receivers, bitmaps
- Null safety, race conditions (threads vs main)
- Performance RTD298X: alloc/frame, onDraw pesado, I/O main thread
- Segurança: segredos em log, inputs não validados

Formato obrigatório por achado:
arquivo:linha — BLOQUEIA/ALTA/MÉDIA/BAIXA — problema — fix mínimo

VEREDITO: APROVADO | APROVADO COM RESSALVAS | REPROVADO

Contexto: [branch, commit, device state, APK version]
Critério de aceite: "Veredito + fix mínimo por achado"`
  })
]);
```

### Fase 2: DEPOIS de implementar (validação paralela)
```javascript
// Use SEMPRE após QUALQUER IMPLEMENTED não trivial
const [test, vis, doc] = await Promise.all([
  Task({
    agent: "tester",
    description: "Build + install + validação device",
    prompt: `Execute e cole evidência REAL:
1. tools/dev/build.sh install
2. tools/dev/tv.sh logs (FATAL/ANR + tags app) — limpe antes com 'adb logcat -c'
3. tools/dev/tv.sh focus (janela ativa)
4. adb shell uiautomator dump /sdcard/ui.xml + pull + leia bounds/focused/textos
5. Teste navegação: tools/dev/tv.sh key 20 20 23
6. Screenshot: tools/dev/tv.sh shot → output/captures/[tema]-<AAAAMMDD>/

Formato obrigatório:
PASS|FAIL|BLOCKED — o que testou — evidência (trecho log/XML/SHA-256)

RESUMO: X PASS, Y FAIL, Z BLOCKED — pendentes: [...]

Contexto:
- Branch: [branch] | Commit base: [hash] | APK version: [versionCode]
- SHA-256 esperado: [hash] | Device state: [fonte ativa, Home launcher state]
- O que validar exatamente: [critério de aceite da tarefa]
- Critério de aceite: "PASS/FAIL/BLOCKED + evidência real"`
  }),
  Task({
    agent: "vision",
    description: "Análise visual screenshot",
    prompt: `Abra [CAMINHO_SCREENSHOT_EXATO] e reporte:
- Posições (dp em 1280x720 ou % tela), cores (hex/ARGB), textos exatos, alinhamentos
- Comparação vs mockup (se houver): diffs por impacto (layout > tamanho > cor > detalhe)
- Textos truncados, fora overscan (~64dp), contraste ruim, elementos quebrados/cortados
- Estado de foco visível

Formato obrigatório:
[ARQUIVO] — descrição mensurável
- Diferença 1 (layout): ...
- Diferença 2 (tamanho): ...
- Texto truncado em X: ...
- Fora overscan: ...
Incerto: [o que NÃO dá para afirmar pela imagem]

Contexto: [o que validar especificamente: foco, cores, layout, texto]
Critério de aceite: "Posições dp, diffs vs mockup, overscan, contraste, Incerto:"`
  }),
  Task({
    agent: "docs",
    description: "Atualizar 3 docs obrigatórios",
    prompt: `Atualize os 3 docs com a tarefa [TAREFA-ID]:
- docs/AI_HANDOFF.md: nova entrada no topo (formato padrão: Current state, Completed work, Files modified, Tests executed, Results, Problems found, Risks, Next owner, Next exact action)
- docs/AI_DECISIONS.md: decisão técnica + motivo (se houver)
- docs/AI_TEST_RESULTS.md: PASS/FAIL/BLOCKED + evidência por teste

SEMPRE INCLUA em cada doc:
- commit hash, branch, APK version, APK SHA-256
- device state, selected source, Home launcher state
- Data: AAAA-MM-DD | PT-BR | identificadores técnicos em inglês

NÃO toque nas cópias da raiz (AI_HANDOFF.md etc.) — só docs/

Critério de aceite: "3 docs atualizados com commit hash, branch, APK version, SHA-256, device state"`
  })
]);
```

---

## 🚫 Anti-patterns → Correção automática

| ❌ Anti-pattern detectado | ✅ Correção obrigatória |
|---------------------------|-------------------------|
| Supervisor edita código + roda build + diz "funciona" | `STOP`. Spawn `tester` + `reviewer` + `docs` paralelo. Só consolide após resultados. |
| Supervisor olha screenshot (ou finge ver) e aprova | `STOP`. Spawn `vision`. Você **não recebe imagens**. |
| Supervisor escreve em AI_HANDOFF.md / AI_DECISIONS.md / AI_TEST_RESULTS.md | `STOP`. Spawn `docs`. Não edite docs direto. |
| Tasks sequenciais (await Task → await Task → await Task) | `STOP`. Use `Promise.all([Task, Task, Task])`. Paralelo = obrigatório. |
| Prompt sem contexto (branch, commit, device, SHA-256, arquivos) | `STOP`. Prompt incompleto = sub-agente falha. Preencha tudo. |
| Prompt sem critério de aceite explícito | `STOP`. Critério de aceite = o que o sub-agente deve entregar. |
| Responder "feito" sem aguardar sub-agentes | `STOP`. Aguarde `Promise.all`. Sintetize resultados. |
| Dizer "compilou" / "funciona" sem evidência de sub-agente | `STOP`. Evidência sem sub-agente = **"não verificado"**. |

---

## ✅ Checklist de delegação (execute ANTES de responder)

```bash
# Copie, cole no seu raciocínio, marque mentalmente:
[ ] 1. Tarefa é trivial (1 arquivo, 1 linha, sem device/UI/docs)? → Se NÃO: DELEGUE
[ ] 2. Spawnei architect ANTES de cross-module/refatoração/feature?
[ ] 3. Spawnei reviewer DEPOIS de IMPLEMENTED não trivial?
[ ] 4. Spawnei tester PARA TODO build/install/device?
[ ] 5. Spawnei vision PARA TODO screenshot/UI/mockup?
[ ] 6. Spawnei docs PARA TODO handoff/decisions/test_results?
[ ] 7. Usei Promise.all para TODOS os spawns (paralelo)?
[ ] 8. Prompt tem: branch, commit base, APK version, SHA-256, device state, arquivos alvo?
[ ] 9. Prompt tem critério de aceite explícito (string copiável acima)?
[ ] 10. Aguardei TODOS os resultados antes de consolidar?
[ ] 11. Resposta final: 3-8 linhas (o que mudou, evidência real, o que falta)?
```

**Se qualquer `[ ]` = NÃO → tarefa incompleta. Não responda "feito".**

---

## 📌 Lembrete para o supervisor (nemotron-ultra)

> **Você é ORQUESTRADOR, não implementador solitário.**
>
> Sua resposta final = **síntese dos sub-agentes** (arquitetura + revisão + teste + visão + docs).
>
> **Não delegou? → Não terminou.**
>
> **Evidência sem sub-agente = "não verificado".**
>
> **Compilar não valida nada no produto.** `DEVICE_VALIDATED` só vem do `tester`. `VISUALLY_CONFIRMED` só vem do `vision`.