#!/system/bin/sh
# Libera os nos evdev do gamepad para o launcher (uid do app) em todo boot,
# sem chmod manual via adb. Roda UMA vez por TV, com adb root conectado:
#
#   adb push tools/dev/persist-input-perms.sh /data/local/tmp/
#   adb shell sh /data/local/tmp/persist-input-perms.sh
#
# Por que aqui: /init.rc, /ueventd.rc e /ueventd.<hw>.rc vivem no rootfs
# (ramdisk) e voltam ao original a cada reboot; /system e particao real. O
# service tvserver-setup (init.<hw>.rc) executa /system/etc/init.tvserver.sh
# como root no boot, por isso o chmod entra nele. Backup do original fica em
# /data/local/init.tvserver.sh.<data>.bak.
TARGET=/system/etc/init.tvserver.sh
MARKER="PhilcoOS REV12"

mount -o rw,remount /system 2>/dev/null
if [ ! -f "$TARGET" ]; then
    echo "missing $TARGET"
    exit 1
fi
cp -f "$TARGET" "/data/local/init.tvserver.sh.$(date +%Y%m%d).bak" || exit 1
if grep -q "$MARKER" "$TARGET"; then
    echo "already patched"
    exit 0
fi
cat >> "$TARGET" <<'EOF'

# PhilcoOS REV12 (30/11/2026): libera os nos evdev do gamepad para o launcher
# (uid 10039) sem chmod manual via adb a cada boot. Os arquivos de ueventd e
# init vivem no ramdisk (rootfs) e nao persistem; /system persiste. O pad USB
# pode enumerar alguns segundos depois do boot, por isso a janela de repeticao.
i=0
while [ $i -lt 15 ]; do
    chmod 777 /dev/input/event* 2>/dev/null
    i=$((i+1))
    sleep 1
done
EOF
sync
echo "patched"
