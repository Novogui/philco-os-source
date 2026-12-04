# AVISO - ARQUIVO DESCONTINUADO

Este arquivo na raiz e uma copia antiga e truncada. A fonte de verdade esta em:
- docs/AI_HANDOFF.md
- docs/AI_DECISIONS.md
- docs/AI_TEST_RESULTS.md

Nao use este arquivo como referencia. Mantido apenas por compatibilidade.

---


## MUSIC-01 — DEVICE_VALIDATED + pacote de onboarding (2026-11-28 11:50)
- **Task identifier:** PHILCOOS-MUSIC-01 (fechamento). Branch `main`, base `fd028db`, arvore suja, SEM commit.
- **DEVICE_VALIDATED (mini-player, 1280x720):** com faixa tocando, `DOWN` a partir do clima destaca **▶** (`d2_down2.png`); `←` duas vezes vai para `|◀` e depois `♫` (`e1.png`, `e2.png`); `→ →` volta a **▶** (`e3.png`); `OK` pausa (`e4.png`) e `OK` de novo retoma (`f1.png`/`g2.png`); `▶|` + OK troca de faixa (`p1_before_skip.png`).
- **Regressao encontrada e corrigida:** ao trocar de faixa o estado sem track derruba o card para GONE e o D-pad perdia o foco (saltava para "Paisagens"). `updateNowPlaying` passou a nao chamar `setVisibility` sem necessidade e a devolver o foco ao filho que estava focado.
- **Limitacao conhecida (nao corrigida):** a perda de foco na troca de faixa ainda ocorre quando o GONE e o VISIBLE vem em duas publicacoes separadas do servico (`p2_after_skip.png` mostra o foco em "Paisagens"). Correcao proposta, ~6 linhas: guardar o ultimo controle focado em campo (`lastMusicFocus`) e, no retorno para VISIBLE, devolver o foco somente se `getWindow().getCurrentFocus()` for nulo/decor (para nao roubar o foco do usuario).
- **Ferramentas novas (ajudam Codex/Antigravity):** `docs/AI_START_HERE.md` (ponto de entrada unico), `tools/dev/build.sh` (build/install com toolchain fixo + SHA-256), `tools/dev/tv.sh` (connect/focus/home/music/key/shot/logs/server/ping). Ambos testados nesta sessao.
- **APK final:** 3.552.363 bytes, SHA-256 `4edcf3a39b30785d67e6f8045c5d18a9051db7969d7ea65f51d8691dd5d02f43`, versionCode 7778. `INSTALLED` (install -r Success).

## REMOTE-01 — seis correcoes implementadas (2026-11-28 11:47)
- **IMPLEMENTED:** `RemoteCommandServer`: `sessionId` por sessao (limpo em `stop()` junto com o PIN), rota publica `GET /api/ping` (sem auth, **sem** renovar inatividade, sem contar tentativa), 429 com segundos restantes, `getAddress()` devolve `null` quando nao ha IP de LAN (antes virava `127.0.0.1`, inutil para o celular).
- **IMPLEMENTED (pagina):** `loginErr` no card de login, `showLogin(msg)`, `ping()` antes de autenticar, sessao guardada em `philcoRemoteSess`, 401/429 com mensagem visivel, poll com contador de falhas (3 seguidas voltam ao login), boot com verificacao de sessao em vez de `if(pin)start()`.
- **IMPLEMENTED (dialogo da TV):** `buildRemoteInfo()` como fonte unica, receiver de `ACTION_STATE` registrado ao abrir e removido no dismiss, mensagem explicita quando o start falha (porta 8766 em uso).
- **COMPILED + INSTALLED**, DEVICE_VALIDATED parcial por `curl`: `/api/ping` -> `{"session":"...","active":true,"ok":true}`; `/api/status` sem PIN -> `{"error":"Codigo incorreto","ok":false}`; HTML servido contem `loginErr`/`philcoRemoteSess`/`api/ping`.
- **Nao DEVICE_VALIDATED:** abrir o dialogo e ver o texto mudar sozinho; fluxo de PIN errado/lockout pela interface do navegador.
- **Higiene:** o servico iniciado para o teste foi parado (`am stopservice`); nenhum PIN real foi registrado em documento.
