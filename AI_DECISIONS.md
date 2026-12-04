# AVISO - ARQUIVO DESCONTINUADO

Este arquivo na raiz e uma copia antiga e truncada. A fonte de verdade esta em:
- docs/AI_HANDOFF.md
- docs/AI_DECISIONS.md
- docs/AI_TEST_RESULTS.md

Nao use este arquivo como referencia. Mantido apenas por compatibilidade.

---


## DEC 2026-11-28 11:46 — Central Remota: sessao de servidor em vez de PIN cego (Buffy)
- **Decisao:** o navegador passa a validar a sessao com `GET /api/ping` (publico, sem efeito colateral) antes de mandar o PIN; `sessionId` e aleatorio por sessao de servidor e nao e segredo.
- **Motivo:** com `if(pin)start()` o navegador reaproveitava PIN morto e cada recarga apos reiniciar a TV consumia uma das 5 tentativas, trancando o usuario por 60 s sem ele digitar nada. O ping tambem separa "TV desligada" de "codigo errado".
- **Nao renovar inatividade no ping:** o timeout de 30 min continua contando so atividade autenticada/util; ping de pagina aberta nao mantem o servidor vivo de graca.
- **Textos:** mensagens agora vivem no card de login (`loginErr`) e no dialogo da TV (`buildRemoteInfo`), que escuta `ACTION_STATE` — o PIN exibido e sempre o do servidor vivo.
- **Rejeitado:** trocar `pin.equals` por `MessageDigest.isEqual` — com 6 digitos, 5 tentativas e lockout, ataque de tempo nao e vetor real; seria complexidade sem ganho.

## DEC 2026-11-28 11:49 — Mini-player: foco e visibilidade andam juntos (Buffy)
- **Decisao:** `updateNowPlaying` so chama `setVisibility` quando a visibilidade realmente muda e devolve o foco ao filho que estava focado antes do GONE.
- **Motivo:** `setVisibility(GONE)` num pai limpa o foco do filho; a troca de faixa publica um estado sem `track` e o D-pad caia em "Paisagens" no meio do uso.
- **Limite conhecido:** se o servico publicar GONE e VISIBLE em chamadas separadas, o foco ainda se perde. Solucao proposta: campo `lastMusicFocus` + devolver foco apenas quando `getWindow().getCurrentFocus()` for nulo/decor.
