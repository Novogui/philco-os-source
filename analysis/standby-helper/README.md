# STANDBY-01 — helper root de standby (ARQUIVADO, não integrado)

## Decisão final do usuário (2026-12-01 ~04:10): **(A) manter escondido**

O botão "Energia da TV" fica **escondido** quando o app não tem `DEVICE_POWER`
(abordagem do Vibe, `MainActivity.java:4720-4729`). O **standby real da TV continua
sendo apenas a tecla POWER física do controle** (caminho nativo do firmware, que
desliga e religa a TV). O helper root **não foi integrado** ao app.

Coordenado entre Kimi (Beam Max) e Vibe em `docs/RESPOSTAS_AGENTES.md`
(entradas 03:58, 04:06, 04:10, 04:14).

## O que este diretório guarda

- `philco-standbyd.sh`: daemon root de referência. Observava o flag privado
  `/data/data/com.philco.ultra777.home/files/standby.request` a cada 2 s; ao ler
  `standby` executava `input keyevent 26` como root; `ping` só logava (teste do canal).

## Por que não foi adotado

- O app não tem `DEVICE_POWER` (`prot=signature`, não concedida a app sem a chave do
  firmware) e o `su` do firmware é `0755 root root`, sem setuid/daemon — não eleva.
- O daemon **não sobrevive a reboot** sem um gancho de boot em `/system`, e o usuário
  optou por **não** modificar `/system` nem integrar o helper.

## O que foi executado na decisão (A)

- Daemon confirmado **morto** (a TV fez boot; `ps` sem `standbyd`).
- Arquivos removidos do device: `/data/local/tmp/philco-standbyd.sh`, `.log`, e os flags
  `files/standby.request`/`standby.alive`.
- Script preservado aqui apenas para referência.

## Se um dia for reativar (não é o plano atual)

1. Integrar no app: em `executePowerAction`, quando `!hasDevicePowerPermission()`, escrever
   `standby` no flag — com **gate de vida** (heartbeat `standby.alive`, mtime<10s) e **só
   manual** (nada de auto-standby por inatividade).
2. Persistir o daemon via gancho de boot em `/system/etc/init.tvserver.sh` — **somente com
   autorização explícita do usuário e backup**.
