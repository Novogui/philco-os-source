#!/bin/sh
# Pega o helper correto do repo e replace o /system/etc/philco-input-hotplug.sh
# (o atual pode estar com blocos extras do REV12/REV13b colados).
TARGET=/system/etc/philco-input-hotplug.sh
cp -f "$TARGET" /data/local/philco-input-hotplug.sh.20261130.bak 2>/dev/null
# Determina quantas linhas validas (ate o primeiro NOTE do README-esque que nao encaixa)
TOTAL=$(wc -l < "$TARGET")
KEEP=$((TOTAL-1))  # descarta a ultima linha introduzida por edicoes errantes
head -n "$KEEP" "$TARGET" > "$TARGET.tmp" && mv "$TARGET.tmp" "$TARGET"

# Esconde o helper no fim (nao ha; o script e apenas o helper)
 : 'ok'
