#!/usr/bin/env bash
# Build (e opcionalmente instala) o APK do PHILCOOS ULTRA 777.
#
#   tools/dev/build.sh            -> assembleRelease --offline + SHA-256 do APK
#   tools/dev/build.sh install    -> compila e instala na TV (install -r)
#   tools/dev/build.sh <tarefa>   -> qualquer tarefa do Gradle (ex.: assembleDebug)
#
# Toolchain fixo em .toolchain/ (JDK 17, SDK, Gradle 8.9). Nao use o Gradle do PATH.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export JAVA_HOME="$ROOT/.toolchain/jdk17/jdk-17.0.21+9"
export ANDROID_SDK_ROOT="$ROOT/.toolchain/android-sdk"
export GRADLE_USER_HOME="$ROOT/.toolchain/gradle-home"
GRADLE="$ROOT/.toolchain/gradle-8.9/bin/gradle"
APK="$ROOT/source/philco-home/build/outputs/apk/release/philco-home-release.apk"
TV="${PHILCO_TV:-192.168.0.71:5555}"

TASK="assembleRelease"
INSTALL=0
case "${1:-}" in
  install) INSTALL=1 ;;
  "") : ;;
  -h|--help) sed -n '2,9p' "${BASH_SOURCE[0]}"; exit 0 ;;
  *) TASK="$1" ;;
esac

cd "$ROOT/source/philco-home"
"$GRADLE" "$TASK" --console=plain --offline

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
