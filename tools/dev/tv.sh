#!/usr/bin/env bash
# Atalhos de TV/ADB do PHILCOOS ULTRA 777 (Git Bash no Windows).
#
#   tools/dev/tv.sh connect           conecta em 192.168.0.71:5555
#   tools/dev/tv.sh focus             janela com foco (cheque antes de injetar tecla)
#   tools/dev/tv.sh home | music      abre a Home / a tela de Musica
#   tools/dev/tv.sh key 20 20 23      envia keyevents (19=up 20=down 21=left 22=right 23=ok 4=back)
#   tools/dev/tv.sh shot [arquivo]    screenshot em output/captures/
#   tools/dev/tv.sh logs [linhas]     FATAL/ANR e tags do app
#   tools/dev/tv.sh server [start|stop]  Central Remota (porta 8766)
#   tools/dev/tv.sh ping              testa /api/ping na TV
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export MSYS2_ARG_CONV_EXCL='*'
ADB="${ADB:-$ROOT/.toolchain/android-sdk/platform-tools/adb.exe}"
TV="${PHILCO_TV:-192.168.0.71:5555}"
PKG="com.philco.ultra777.home"

sh_adb() { "$ADB" -s "$TV" shell "$1"; }

cmd="${1:-help}"
[ $# -gt 0 ] && shift || true

case "$cmd" in
  connect) "$ADB" connect "$TV" ;;
  focus)   sh_adb "dumpsys window | grep mCurrentFocus" ;;
  home)    sh_adb "am start -n $PKG/.MainActivity" ;;
  music)   sh_adb "am start -n $PKG/.media.MusicActivity" ;;
  key)
    for k in "$@"; do sh_adb "input keyevent $k"; sleep 0.4; done ;;
  shot)
    out="${1:-$ROOT/output/captures/shot-$(date +%Y%m%d-%H%M%S).png}"
    mkdir -p "$(dirname "$out")"
    sh_adb "screencap -p /sdcard/_philco_shot.png"
    # exec-out screencap falha nesta TV; sempre gravar no /sdcard e puxar.
    "$ADB" -s "$TV" pull "/sdcard/_philco_shot.png" "$(cygpath -m "$out")" >/dev/null
    echo "$out" ;;
  logs)
    sh_adb "logcat -d -t ${1:-300} | grep -E 'FATAL EXCEPTION|ANR in|PhilcoRemote|DynamicBar|Home mini-player'" ;;
  server)
    case "${1:-status}" in
      start) sh_adb "am startservice -n $PKG/.remote.RemoteCommandService" ;;
      stop)  sh_adb "am stopservice -n $PKG/.remote.RemoteCommandService" ;;
      *)     sh_adb "dumpsys activity service $PKG/.remote.RemoteCommandService | grep remote_command_" ;;
    esac ;;
  ping)
    curl -s -m 5 "http://${TV%%:*}:8766/api/ping"; echo ;;
  *)
    sed -n '2,13p' "${BASH_SOURCE[0]}" ;;
esac
