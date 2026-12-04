# PhilcoOS Ultra 777 — Saúde da documentação (29/11/2026)

**Escopo:** todos os `.md` do repositório, exceto `.toolchain/` e `.git/`.

## Resumo

- Arquivos `.md` fora de `.toolchain/`: **70**
- Arquivos sem título H1 na primeira linha não vazia: **6**
- Arquivos que não são UTF-8 válido: **1** (`docs/AI_HANDOFF.md`, por bytes legados)
- Cópias antigas/truncadas na raiz marcadas como descontinuadas: **3**

## Arquivos sem H1 (baixo risco)

São arquivos de conhecimento do plugin (`.vibe/.../KNOWLEDGE.md`) e
`prompts/tarefa.md`. Eles usam front matter YAML ou são instruções de tarefa,
não documentação de produto. Não alterar sem necessidade: o formato YAML
precisa permanecer válido.

## Arquivo não-UTF-8

`docs/AI_HANDOFF.md` contém bytes legados (mojibake) e não pode ser reescrito
como texto sem corromper evidência. Novas entradas são anexadas em ASCII.
Não tentar "normalizar" o arquivo inteiro.

## Cópias da raiz (descontinuadas)

`AI_HANDOFF.md`, `AI_DECISIONS.md` e `AI_TEST_RESULTS.md` na raiz são cópias
antigas e truncadas. Receberam um banner de descontinuação; os bytes originais
foram preservados. Use sempre as versões em `docs/`.

## Recomendações

1. Manter `docs/CURRENT_STATE.md` atualizado a cada mudança relevante de estado.
2. Consultar `docs/DOCUMENTATION_FULL_INDEX.md` antes de criar um documento novo
   (evitar duplicação).
3. Anexar evidência nova em `docs/AI_HANDOFF.md` em ASCII quando o arquivo
   continuar não-UTF-8.
4. Não reescrever os grandes arquivos de evidência para "limpar" acentuação:
   o custo de risco é maior que o benefício.

## Índices

- Índice curado: `docs/DOCUMENTATION_INDEX.md`
- Índice completo (70 arquivos): `docs/DOCUMENTATION_FULL_INDEX.md`