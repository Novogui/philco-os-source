# AVISO - ARQUIVO DESCONTINUADO

Este arquivo na raiz e uma copia antiga e truncada. A fonte de verdade esta em:
- docs/AI_HANDOFF.md
- docs/AI_DECISIONS.md
- docs/AI_TEST_RESULTS.md

Nao use este arquivo como referencia. Mantido apenas por compatibilidade.

---


## MUSIC-01 — DEVICE_VALIDATED do mini-player (2026-11-28 11:40–11:51)
- **DEVICE_VALIDATED:** `DOWN` do clima -> foco em **▶** (`output/captures/musicfocus-20261128/d2_down2.png`); `←` -> `|◀` (`e1.png`), `←` -> `♫` (`e2.png`); `→ →` -> **▶** (`e3.png`); `OK` -> pausa, rotulo "pausada" (`e4.png`, `g2.png`); `OK` -> retoma (`f1.png`); `▶|` + `OK` -> proxima faixa (`p1_before_skip.png`).
- **VISUALLY_CONFIRMED:** os quatro alvos mostram anel de foco individual (nao mais o card inteiro).
- **Regressao observada:** na troca de faixa o foco salta para "Paisagens" (`p2_after_skip.png`, `f2.png`). Causa: publicacao intermediaria sem `track` -> card GONE -> foco do filho descartado. Mitigacao aplicada (`setVisibility` so quando muda + devolve foco); ainda reproduz quando GONE e VISIBLE chegam em duas publicacoes.
- **Estabilidade:** 0 FATAL EXCEPTION / 0 ANR no logcat durante toda a serie.

## REMOTE-01 — verificacao HTTP apos as correcoes (2026-11-28 11:47)
- **DEVICE_VALIDATED (API):** `curl http://192.168.0.71:8766/api/ping` -> `{"session":"<hex>","active":true,"ok":true}` (sem PIN, nao conta tentativa); `curl .../api/status` sem cabecalho -> `{"error":"Codigo incorreto","ok":false}` (HTTP 401).
- **COMPILED:** `tools/dev/build.sh` -> BUILD SUCCESSFUL 8 s, APK 3.552.363 bytes, SHA-256 `4edcf3a39b30785d67e6f8045c5d18a9051db7969d7ea65f51d8691dd5d02f43`.
- **Nao verificado:** dialogo da TV atualizando por broadcast; mensagem de "expirou" no navegador; 429 com segundos (exige 5 erros + espera de 60 s).
