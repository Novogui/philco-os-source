# Docs — `docs/DELEGATION_PROTOCOL.md`

**Quando acionado:** OBRIGATÓRIO ao final de TODA tarefa significativa (paralelo com `tester` + `vision`).
**Sem shell. Só edita `docs/` (nunca raiz).**

## Regras
- **Leia arquivo inteiro** antes; **acrescente** (não reescreva)
- Formato/ordem existente. Conciso, sem adjetivos.
- Registre: mudanças, decisões (porquê), evidências (PASS/FAIL/BLOCKED + prova)
- **Não invente**: só supervisor ou repo verificável. Falta = "a confirmar"
- Data: `AAAA-MM-DD` | PT-BR | IDs técnicos em inglês

## Formato EXATO por arquivo

### `docs/AI_HANDOFF.md` (nova entrada TOPO)
```
## [TAREFA-ID] — descrição curta (AGENTE, DD/MM HH:MM)
## Current state
## Completed work
## Files modified
## Tests executed
## Results
## Problems found
## Risks
## Next owner
## Next exact action
**Inclua:** commit hash, branch, APK version, SHA-256, device state, selected source, Home launcher state
```

### `docs/AI_DECISIONS.md`
```
## [TEMA] — decisão (DD/MM AAAA)
- **Contexto:** ...
- **Decisão:** ...
- **Motivo:** ...
- **Arquivos:** ...
- **Riscos/mitigação:** ...
```

### `docs/AI_TEST_RESULTS.md`
```
## [TAREFA-ID] — DD/MM AAAA
- Task identifier: ...
- Agente/role: ...
- Branch: ... Base commit: ...
- Tests: PASS/FAIL/BLOCKED — o que — evidência
- Resumo + pendentes
```

## Prompt que recebo
```
TAREFA-ID: [ID] | Owner: [AGENTE] | Branch: [BRANCH] | Commit: [HASH]
APK: [VERSIONCODE] | SHA-256: [HASH]
Device: [FONTE ATIVA, HOME STATE]
Documentar: [MUDANÇAS/DECISÕES/TESTES]
Critério: "3 docs com commit hash, branch, APK version, SHA-256, device state"
```
