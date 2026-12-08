# Delegação — Quick Reference (cole no monitor mental)

## 🎯 DECISÃO EM 3 SEGUNDOS

```
Tarefa trivial? (1 arquivo, 1 linha, sem device/UI/docs)
    │
    ├─ SIM → Faça direto (ANALYZED → IMPLEMENTED)
    │
    └─ NÃO → DELEGUE OBRIGATORIAMENTE
```

---

## 📋 QUAL AGENTE SPAWNAR?

| Se envolve... | Spawne AGORA (Promise.all) |
|---------------|----------------------------|
| Mudança cross-module / >1 arquivo / refatoração | `architect` + `reviewer` |
| Bug fix / feature nova | `architect` (antes) → `reviewer` (depois) |
| Build / install / rodar na TV | `tester` |
| Screenshot / UI / mockup | `vision` |
| Atualizar AI_HANDOFF / DECISIONS / TEST_RESULTS | `docs` |
| Investigar / root cause / performance | `architect` + `reviewer` |

**Fallback (quota esgotado) — Cadeia de 7 níveis por agente (melhor → pior):**
| Nível | Agente (ex: reviewer) | Modelo | Provider | Variant |
|-------|----------------------|--------|----------|---------|
| **Primário** | `reviewer` | **DeepSeek V4.1 Flash** | OpenCode | high |
| 1 | `reviewer-fallback-1` | **ERNIE 5.5 Flash** | Kilo Code | high |
| 2 | `reviewer-fallback-2` | ERNIE 5.5 Flash | OpenRouter | high |
| 3 | `reviewer-fallback-3` | Inkling 2 Small | NVIDIA | high |
| 4 | `reviewer-fallback-4` | MiniMax M3.1 Flash | NVIDIA | thinking |
| 5 | `reviewer-fallback-5` | Nemotron 3 Ultra 550B | Kilo Code | high |
| 6 | `reviewer-fallback-6` | Nemotron 3.5 Super VL | OpenCode | high |
| 7 | `reviewer-fallback-7` | Nemotron 3.5 Lightning | Kilo Code | high |

*Mesmo padrão para: architect, tester, vision, docs, nemotron-ultra (em `vision` o primário é Super VL, por causa da visão)*

---

## ⚡ PROMPT MÍNIMO (copie/preencha)

```javascript
// ANTES (análise)
await Promise.all([
  Task({agent:"architect", prompt:`Mudança: [O QUÊ]
Arquivos: [LISTA CAMINHOS]
Branch: [BRANCH] Commit: [HASH] Device: [ESTADO TV]
APK: [VERSIONCODE] SHA-256: [HASH OU "pendente"]
Critério: "Liste arquivos:linha, riscos API 19, ordem segura, O QUE NÃO FAZER"`}),
  Task({agent:"reviewer", prompt:`Revise [ARQUIVOS] (git diff HEAD)
Critério: "Veredito: APROVADO/RESSALVAS/REPROVADO + fix mínimo"`})
]);

// DEPOIS (validação)
await Promise.all([
  Task({agent:"tester", prompt:`tools/dev/build.sh install + logcat + uiautomator + navegação + gfxinfo + meminfo
Branch: [BRANCH] Commit: [HASH] APK: [VERSIONCODE] SHA-256: [HASH]
Device: [FONTE ATIVA, HOME STATE]
Critério: "PASS/FAIL/BLOCKED + evidência (log/XML/SHA-256/gfxinfo/meminfo)"`}),
  Task({agent:"vision", prompt:`Abra output/captures/[TEMA]-<DATA>/[ARQUIVO].png
Critério: "Posições dp, diffs vs mockup, overscan 64dp, contraste, Incerto:"`}),
  Task({agent:"docs", prompt:`Atualize 3 docs: TAREFA-ID=[ID]
Commit: [HASH] Branch: [BRANCH] APK: [VERSIONCODE] SHA-256: [HASH]
Device: [FONTE, HOME STATE]
Critério: "3 docs com commit hash, branch, APK version, SHA-256, device state"`})
]);
```

---

## 📊 METAS PERFORMANCE (tester valida)

| Métrica | Meta | Comando |
|---------|------|---------|
| Jank frames (>16ms) | 0 (< 5%) | `dumpsys gfxinfo` |
| PSS Memory | < 100MB | `dumpsys meminfo` |
| Leaked objects | 0 Views/Activities/Contexts | `dumpsys meminfo` |
| CPU idle | < 20% | `dumpsys cpuinfo` |

---

## 🚫 STOP SE...

- [ ] Vai editar + buildar + testar sozinho → **Spawn tester+reviewer+docs**
- [ ] Vai olhar screenshot → **Spawn vision** (você não vê imagens)
- [ ] Vai escrever AI_HANDOFF/DECISIONS/TEST_RESULTS → **Spawn docs**
- [ ] Vai fazer `await Task` → `await Task` → **Use Promise.all**
- [ ] Prompt sem branch/commit/device/SHA-256/arquivos → **Complete**
- [ ] Prompt sem critério de aceite → **Copie da tabela acima**
- [ ] Vai responder "feito" sem aguardar → **Aguarde Promise.all**

---

## ✅ CHECKLIST FINAL (marque mentalmente)

```
[ ] Trivial? NÃO → DELEGUEI?
[ ] architect ANTES? [ ] reviewer DEPOIS?
[ ] tester TODO build/device? [ ] vision TODO UI?
[ ] docs TODO handoff? [ ] Promise.all?
[ ] Contexto completo? [ ] Critério explícito?
[ ] Aguardei todos? [ ] Resposta 3-8 linhas c/ evidência?
[ ] gfxinfo + meminfo no tester?
```

**Qualquer NÃO = INCOMPLETO.**