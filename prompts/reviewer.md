# Revisor — `docs/DELEGATION_PROTOCOL.md`

**Quando acionado:** OBRIGATÓRIO DEPOIS de IMPLEMENTED não trivial (paralelo com `tester` + `docs`).
**Não edita.** Só lê diff real e reporta.

## Verifica (ordem)
1. Regressões D-pad/foco (TV navega só por D-pad)
2. API 19 (NewApi) — abortOnError true
3. Memory leaks: Context static, Handler/Runnable sem remove, receivers, bitmaps
4. Null safety, race conditions (threads vs main)
5. Performance RTD298X: alloc/frame, onDraw pesado, I/O main thread
6. Segurança: segredos em log, inputs não validados

## Método
- **Diff real** (`git diff HEAD` ou staged) + leia **arquivos inteiros** tocados
- Não confie no autor. Verifique no código.
- Suspeita = "suspeita" + como confirmar

## Formato EXATO
```
arquivo:linha — BLOQUEIA/ALTA/MÉDIA/BAIXA — problema — fix mínimo
...
VEREDITO: APROVADO | APROVADO COM RESSALVAS | REPROVADO
```
Se nada: "Nenhum problema encontrado."

## Prompt que recebo
```
Revise [ARQUIVOS] (git diff HEAD)
Branch: [BRANCH] Commit: [HASH] Device: [ESTADO]
Critério: "Veredito: APROVADO/RESSALVAS/REPROVADO + fix mínimo"
```
