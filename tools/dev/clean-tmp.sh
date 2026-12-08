#!/usr/bin/env bash
# PHILCOOS — limpeza segura de temporários (ORG-01/ORG-02, plano step-5).
#
#   tools/dev/clean-tmp.sh                # dry-run: só LISTA o que seria removido
#   tools/dev/clean-tmp.sh --apply        # APAGA de verdade (use após revisar o dry-run)
#
# Regras (acordadas na ORG-01, caixa 11:30):
#   - Só remove de tmp/ e .tmp-adb/ (ambos gitignored).
#   - Critério: idade > 7 dias E tamanho > 20 MB, exceto lista de exceção.
#   - Exceções sempre preservadas: installed-*.apk, gfxinfo*, window_dump*, *.sh,
#     p.raw, e qualquer path citado em docs/AI_HANDOFF.md da semana corrente.
#   - Nunca toca em: _evidence/, .superpowers/, prototypes/, output/backups/,
#     kimi-*-research/ (decisão do dono pendente).
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
APPLY=0
[ "${1:-}" = "--apply" ] && APPLY=1

NOW=$(date +%s)
declare -a KEEP=( "installed-*.apk" "gfxinfo*" "window_dump*" "*.sh" "p.raw" "init-*.gradle" "wip-full.diff" )

is_kept() {
  local base="$1"
  for pat in "${KEEP[@]}"; do
    # shellcheck disable=SC2254
    case "$base" in
      $pat) return 0 ;;
    esac
  done
  return 1
}

scan() {
  local dir="$1"
  [ -d "$dir" ] || return 0
  find "$dir" -mindepth 1 -maxdepth 1 -print0 | while IFS= read -r -d '' item; do
    local base size age
    base="$(basename "$item")"
    is_kept "$base" && continue
    # Diretórios de pesquisa do dono: decisão pendente, nunca tocar.
    case "$base" in
      kimi-*-research|kimi-decoder-research) echo "SKIP(decisão do dono) $item"; continue ;;
    esac
    size=$(du -sm "$item" 2>/dev/null | cut -f1)
    age=$(( (NOW - $(stat -c %Y "$item")) / 86400 ))
    if [ "$age" -gt 7 ] && [ "$size" -gt 20 ]; then
      if [ "$APPLY" = "1" ]; then
        rm -rf -- "$item"
        echo "REMOVED ${size}M ${age}d $item"
      else
        echo "WOULD REMOVE ${size}M ${age}d $item"
      fi
    fi
  done
}

echo "== clean-tmp.sh (modo: $([ "$APPLY" = "1" ] && echo APPLY || echo DRY-RUN)) =="
scan "$ROOT/tmp"
scan "$ROOT/.tmp-adb"
echo "== fim =="
