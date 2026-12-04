#!/system/bin/sh
# philco-standbyd: observa um flag PRIVADO do app e executa standby como root.
# O app (sem DEVICE_POWER) escreve "standby" em files/standby.request.
# "ping" apenas registra no log (teste do canal, sem desligar).
DIR=/data/data/com.philco.ultra777.home/files
FLAG=$DIR/standby.request
LOG=/data/local/tmp/philco-standbyd.log
echo "$(date) standbyd started pid=$$" >> $LOG
while true; do
  if [ -f "$FLAG" ]; then
    CMD=$(cat "$FLAG" 2>/dev/null)
    rm -f "$FLAG"
    echo "$(date) request=[$CMD]" >> $LOG
    if [ "$CMD" = "standby" ]; then
      echo "$(date) executing keyevent 26" >> $LOG
      input keyevent 26
    fi
  fi
  sleep 2
done