#!/system/bin/sh
# Garante /dev/input/event* em 777 durante todo o boot e tambem para nos que
# enumerarem DEPOIS do boot (gamepad reconectado, USB rebind), sem chmod manual.
#
# Roda UMA vez por TV, com adb root conectado:
#   adb push tools/dev/persist-input-perms.sh /data/local/tmp/
#   adb shell sh /data/local/tmp/persist-input-perms.sh
#
# Mecanismo: /init.rc, /ueventd.rc e /ueventd.<hw>.rc vivem no rootfs (ramdisk)
# e voltam ao original a cada reboot; /system e particao real. O firmware ja
# executa /system/etc/init.tvserver.sh como root no boot (service tvserver-setup),
# entao ele instala o helper e registra o uevent helper do kernel:
#   - /system/etc/philco-input-hotplug.sh: chamado pelo kernel em cada uevent,
#     age somente em SUBSYSTEM=input, DEVNAME=input/event*, ACTION=add e faz
#     chmod 777 no no. Sem polling: em idle nada executa.
#   - chmod unico no boot cobre os nos que ja existiam antes do helper.
# Backup do init.tvserver.sh original: /data/local/init.tvserver.sh.<data>.bak
TARGET=/system/etc/init.tvserver.sh
HELPER=/system/etc/philco-input-hotplug.sh

mount -o rw,remount /system 2>/dev/null
if [ ! -f "$TARGET" ]; then
    echo "missing $TARGET"
    exit 1
fi
cp -f "$TARGET" "/data/local/init.tvserver.sh.$(date +%Y%m%d).bak" 2>/dev/null

cat > "$HELPER" <<'EOF'
#!/system/bin/sh
# PhilcoOS REV13 — uevent helper: libera o no evdev de input assim que o kernel
# o anuncia, inclusive para dispositivos conectados muito depois do boot.
# Recebe SUBSYSTEM/DEVNAME/ACTION no ambiente do kernel; sai rapido para
# qualquer outro evento. Repete o chmod por ~1 s para cobrir a corrida com o
# ueventd criando o no.
[ "$SUBSYSTEM" = "input" ] || exit 0
case "$DEVNAME" in
    input/event*) ;;
    *) exit 0 ;;
esac
[ "$ACTION" = "add" ] || exit 0
i=0
while [ $i -lt 10 ]; do
    if [ -e "/dev/$DEVNAME" ]; then
        chmod 777 "/dev/$DEVNAME" && exit 0
    fi
    /system/bin/busybox usleep 100000
    i=$((i+1))
done
exit 0
EOF
chmod 755 "$HELPER"

# Remove o bloco antigo REV12 (janela fixa de 15 s), que fica no fim do arquivo.
if grep -q "PhilcoOS REV12" "$TARGET"; then
    LINE=$(grep -n "PhilcoOS REV12" "$TARGET" | head -1 | cut -d: -f1)
    head -n $((LINE-2)) "$TARGET" > "$TARGET.tmp" && mv "$TARGET.tmp" "$TARGET"
fi

if ! grep -q "PhilcoOS REV13" "$TARGET"; then
cat >> "$TARGET" <<'EOF'

# PhilcoOS REV13 (30/11/2026): permissao 777 em TODO /dev/input/event*, inclusive
# os que enumerarem depois do boot. Em vez de uma janela fixa de chmod, o uevent
# helper do kernel chama /system/etc/philco-input-hotplug.sh a cada evento; o
# helper so age em SUBSYSTEM=input, DEVNAME=input/event*, ACTION=add. Custo zero
# em idle: nada roda ate o kernel anunciar um no. O chmod unico abaixo cobre os
# nos que ja existiam antes do helper.
chmod 777 /dev/input/event* 2>/dev/null
echo /system/etc/philco-input-hotplug.sh > /proc/sys/kernel/hotplug
EOF
fi

sync
echo "patched"
