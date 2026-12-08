#!/usr/bin/env bash
# Build (e opcionalmente instala) o APK do PHILCOOS ULTRA 777.
#
#   tools/dev/build.sh                         -> modulo ultra-home (Home ativa): assembleDebug + SHA-256
#   tools/dev/build.sh legacy                  -> modulo legacy (launcher antigo): assembleRelease + SHA-256
#   tools/dev/build.sh <modulo> <tarefa>       -> qualquer tarefa do Gradle (ex.: assembleDebug, lintDebug)
#   tools/dev/build.sh [<modulo>] install      -> compila e instala na TV (install -r)
#   tools/dev/build.sh [<modulo>] --print-plan -> imprime MODULE/PROJ/TASK/APK/CMD e sai sem chamar o Gradle
#   tools/dev/build.sh -h                      -> esta ajuda
#
# Modulos: ultra-home = source/philco-ultra-home (subprojeto :app, so debug signing)
#          legacy     = source/philco-home (projeto raiz, release assinado v1)
# Modulo tambem via env PHILCO_MODULE; default ultra-home.
#
# Toolchain fixo em .toolchain/ (JDK 17, SDK, Gradle 8.9). Nao use o Gradle do PATH.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export JAVA_HOME="$ROOT/.toolchain/jdk17/jdk-17.0.21+9"
export ANDROID_SDK_ROOT="$ROOT/.toolchain/android-sdk"
export GRADLE_USER_HOME="$ROOT/.toolchain/gradle-home"
GRADLE="$ROOT/.toolchain/gradle-8.9/bin/gradle"
TV="${PHILCO_TV:-192.168.0.71:5555}"

# Modulo = qual app compilar: ultra-home (Home ativa) ou legacy (launcher antigo).
MODULE="${PHILCO_MODULE:-ultra-home}"
TASK=""
INSTALL=0
PLAN=0
EXTRA_ARGS=()

usage() { sed -n '2,/^set -euo/p' "${BASH_SOURCE[0]}" | sed '$d'; }

# Tarefa do Gradle: evita tratar o 1o argumento como modulo quando ele e uma tarefa
# (compatibilidade com "build.sh install", "build.sh assembleDebug", "build.sh lintDebug").
looks_like_task() {
  case "$1" in
    assemble*|bundle*|lint*|clean*|test*|connected*|install*|uninstall*|dependenc*|properties*|tasks*|wrapper*|signingReport|:*) return 0 ;;
  esac
  return 1
}

POS=0
for ARG in "$@"; do
  POS=$((POS + 1))
  case "$ARG" in
    ultra-home|legacy) MODULE="$ARG" ;;
    -h|--help) usage; exit 0 ;;
    --print-plan|print-plan) PLAN=1 ;;
    install) INSTALL=1 ;;
    -*) EXTRA_ARGS+=("$ARG") ;;   # flags do Gradle (ex.: --tasks) passam direto
    *)
      if [ "$POS" = "1" ] && ! looks_like_task "$ARG"; then
        echo "Modulo invalido: $ARG" >&2
        echo "Valores validos: ultra-home | legacy (1o argumento ou env PHILCO_MODULE)" >&2
        echo "Se '$ARG' era uma tarefa do Gradle, passe o modulo antes: build.sh ultra-home $ARG" >&2
        exit 2
      fi
      if [ -z "$TASK" ]; then TASK="$ARG"; else EXTRA_ARGS+=("$ARG"); fi ;;
  esac
done

case "$MODULE" in
  ultra-home)
    # Home ativa: com.philco.dynbar, subprojeto :app, apenas signingConfigs.debug.
    PROJ="$ROOT/source/philco-ultra-home"
    TASK_PREFIX=":app:"
    APK="$PROJ/app/build/outputs/apk/debug/app-debug.apk"
    DEFAULT_TASK="assembleDebug"
    ;;
  legacy)
    # Launcher antigo: com.philco.ultra777.home, projeto raiz, release assinado v1 (desabilitado na TV).
    PROJ="$ROOT/source/philco-home"
    TASK_PREFIX=""
    APK="$PROJ/build/outputs/apk/release/philco-home-release.apk"
    DEFAULT_TASK="assembleRelease"
    ;;
  *)
    echo "Modulo invalido: $MODULE" >&2
    echo "Valores validos: ultra-home | legacy (1o argumento ou env PHILCO_MODULE)" >&2
    exit 2
    ;;
esac

[ -n "$TASK" ] || TASK="$DEFAULT_TASK"

GRADLE_CMD=("$GRADLE" "$TASK_PREFIX$TASK" --console=plain --offline)
# tmpdir host-especifico (o TEMP padrao do Windows nega acesso aos work
# actions do AGP): injetado via command line, que vence o gradle.properties
# commitado — o arquivo no repo fica neutro e o CI Linux nao ve caminho C:/.
GRADLE_CMD+=("-Dorg.gradle.jvmargs=-Xmx512m -Djava.io.tmpdir=$(cygpath -m "$ROOT/.toolchain/tmp")")
if [ "${#EXTRA_ARGS[@]}" -gt 0 ]; then
  GRADLE_CMD+=("${EXTRA_ARGS[@]}")
fi

if [ "$MODULE" = "ultra-home" ]; then
  case "$TASK" in
    *[Rr]elease*)
      echo "AVISO: modulo ultra-home nao tem release signing (so signingConfigs.debug)." >&2
      echo "       '$TASK' geraria app-release-unsigned.apk, que NAO instala na TV." >&2
      echo "       Use assembleDebug (default) ou configure release signing antes." >&2
      ;;
  esac
fi

# --print-plan: mostra o plano exato e sai com 0, sem chamar o Gradle.
if [ "$PLAN" = "1" ]; then
  echo "MODULE=$MODULE"
  echo "PROJ=$PROJ"
  echo "TASK=$TASK"
  echo "APK=$APK"
  echo "CMD=cd $PROJ && ${GRADLE_CMD[*]}"
  exit 0
fi

cd "$PROJ"
"${GRADLE_CMD[@]}"

if [ -f "$APK" ]; then
  echo "APK: $(stat -c%s "$APK") bytes"
  sha256sum "$APK" | cut -d' ' -f1
fi

if [ "$INSTALL" = "1" ]; then
  # Git Bash converte argumentos com '/' inicial; adb instal precisa do caminho cru.
  export MSYS2_ARG_CONV_EXCL='*'
  ADB="$ROOT/.toolchain/android-sdk/platform-tools/adb.exe"
  "$ADB" connect "$TV" >/dev/null 2>&1 || true
  "$ADB" -s "$TV" install -r "$(cygpath -m "$APK")"
fi
