# PHILCOOS ULTRA 777 — Dynamic Bar: Proposta (Fase 1)

**Base:** auditoria `docs/DYNAMICBAR_AUDIT_20261128.md` (8 estados reais na TV, 2026-11-28).
**Status:** aguardando aprovação explícita. Nada implementado.
**Restrições:** API 19, Java 8, views nativas, zero dependências novas, sem tocar em Home/Música/Ajustes fora da barra.

---

## 1. Especificação visual

### 1.1 Estado compacto (ocioso/P0/P1)

| Item | Valor proposto | Motivo (medido na auditoria) |
|---|---|---|
| Posição | `TOP|LEFT`, `topMargin 24dp`, `leftMargin 352dp` | mantém o vão livre entre relógio (x≤312) e coluna direita (x≥796) |
| Altura | **52dp** | cabe texto de 20sp com respiro de 12dp |
| Largura | `minWidth 300dp`, `maxWidth 420dp` (termina em x≤772) | 24dp de folga até a coluna direita; hoje são 4dp |
| Raio | **26dp** | consistente nos dois estados (hoje 30→22) |
| Fundo | `TOKEN_PANEL_FILL #12171D` + stroke 1dp `#3A424B`, alpha 0.97 | identidade Glass & Aurora |
| Texto | **20sp** `sans-serif-medium`, `TOKEN_TEXT_WHITE`; estado inativo `TOKEN_TEXT_DIM` | hoje 13sp — ilegível a 2–3 m |
| Ícone | **30dp** em tile 34dp radius 10 (`0x14FFFFFF`) | hoje 38dp de glifo único (MUSIC) para tudo |
| Conteúdo | ícone do estado + **uma** linha de texto, `ellipsize END` | leitura em 1 segundo |

### 1.2 Estado expandido (evento)

| Item | Valor proposto |
|---|---|
| Posição | mesma âncora; altura automática (~**84dp**), largura fixa **440dp** (termina em x=792, **sem** colidir com x=796) |
| Raio | **26dp** (igual à compacta) |
| Linha 1 | glifo de volume 22dp + “40%” **18sp** + track 110×4dp + divisor + saída de áudio **18sp** (flex, sem `maxWidth 96`) |
| Linha 2 | faixa/estado **18sp** + chip de Wi‑Fi (glifo 18dp + SSID/barras **15sp**) alinhado à direita |
| P0 | a linha 2 vira o estado persistente (ex.: “GAMING · Moonlight”, “Central remota · 4821”), com cor de acento |
| Ações | nenhuma (barra continua `focusable=false` / `clickable=false`) |

### 1.3 Cores e movimento

- Tokens existentes: `PANEL_FILL`, `PANEL_STROKE`, `GOLD #D9B45E`, `CYAN #57D6D0`, `GREEN #50D3A0`, `TEXT_WHITE`, `TEXT_DIM`.
- Acento **só no ícone e no valor principal**; o resto permanece neutro — a barra não deve competir com o relógio nem com o clima.
- Entrada: `alpha 0→1` + `translationY 4dp→0`, **160ms** (`ViewPropertyAnimator`).
- Saída: `alpha 1→0`, **180ms**, com troca de conteúdo no fim (`withEndAction`) — sem animar largura/altura.
- Tema claro/escuro: não se aplica (a Home é sempre escura).

### 1.4 Legibilidade

- 20sp compacto / 18sp expandido ≈ 1,5× o atual (13sp), dentro do exigido pela spec (≥18sp).
- Ícones ≥ 22dp (spec ≥ 24dp para “principais”): o compacto usa 30dp; o expandido, 22dp por restrição de altura.
- Contraste: `#F5F3EE` sobre `#12171D` ≈ 15:1; `#B9C1CD` sobre o mesmo fundo ≈ 9:1.

---

## 2. Especificação de comportamento

### 2.1 O que cada estado mostra

| Nível | Estados | Compacto | Expandido |
|---|---|---|---|
| **P0 persistente** | Mudo, Wi‑Fi off, Gaming, Transferência, Central remota | ícone + texto do P0 mais recente (+ “+N” se houver outro ativo) | linha 2 = P0 |
| **P1 transitório** | Volume, mudança de faixa, notícias (só se aprovado) | ícone + texto do evento | linha 1/2 do evento |
| **P2 ocioso** | faixa atual → manchete → `fonte · saída` | ícone + texto | volume/saída/Wi‑Fi/faixa |

### 2.2 Gatilhos e duração

| Evento | Expande? | Duração |
|---|---|---|
| Início de reprodução (IDLE→PLAYING) | sim | 2600ms |
| Troca de faixa | sim | 2600ms |
| Volume (quando o app recebe a tecla) | sim | 1800ms |
| Mudo ligado/desligado | **sim** (P0) | 2600ms, depois volta ao P0 persistente na compacta |
| Wi‑Fi cai / volta | **sim** (P0) | 2600ms |
| Gaming inicia / retorna | **sim** (P0) | 2600ms |
| Transferência inicia / termina | **sim** (P0) | 2600ms |
| Central remota + PIN | **sim** (P0) | 2600ms |
| Notícias (clique na faixa) | **não** (só compacta) | 3000ms |
| Tick de notícias (10 s) | não | — |

> A expansão em P0 é a mudança de comportamento mais visível: hoje Gaming/mute/Wi‑Fi só trocam o texto da pílula e nunca aparecem no painel.

### 2.3 Concorrência (determinística)

1. P0 sempre vence P1 e P2.
2. P0 não expira; só o dono do evento o remove (`clear(type)`).
3. Vários P0 ativos: exibe o mais recente e um contador “+N”; não há perda silenciosa.
4. P1 tem **um** slot: novo P1 do mesmo tipo atualiza o texto e reinicia o TTL sem re-expandir (evita flicker de volume).
5. P1 de tipo diferente **substitui** o anterior (sem fila — não há benefício demonstrado).
6. Expiração do último P1 revela P2 imediatamente (um único timer agendado para a próxima expiração; corrige a defasagem atual de até 10 s).
7. Nenhum evento expirado pode reaparecer; `clearAllTransient()` limpa P1.

### 2.4 Ciclo de vida e foco

- Visível em toda a Home; **oculta** no screensaver e restaurada ao sair dele.
- Nunca focável, nunca consome D-pad; `nextFocus` intocado.
- Timers cancelados em `onPause`/`onDestroy`; nenhuma atualização após destroy.
- Em `MusicActivity` continua **não existindo** barra (mantém o comportamento atual).

### 2.5 Logs e testes

- Tag única **`DynamicBar`**, só transições: `state=<chave> reason=<evento> p0=<n> p1=<tipo>`.
- Gate por `PREF_DYNBAR_DEBUG` (padrão off) para não poluir o release.
- `DynamicBarArbitrator` em Java puro (sem `android.*`), com harness `main()` executável offline: casos de P0 vs P1, expiração, P0 múltiplo, P1 substituído, evento expirado.

---

## 3. Arquitetura e custo

```
DynamicBarController (Handler + 1 timer)
        ↓
DynamicBarArbitrator (Java puro, testável)
        ↓
DynamicBarState (imutável, strings já formatadas)
        ↓
DynamicBarView (LinearLayout nativo: 1 ícone + 2 textos + track)
```

- **Views nativas**, não Canvas: o conteúdo é predominantemente texto (18–20sp); `TextView` evita `StaticLayout` manual e medições próprias.
- Arquivos novos: `ui/DynamicBarEvent.java`, `ui/DynamicBarState.java`, `ui/DynamicBarArbitrator.java`, `ui/DynamicBarController.java`, `ui/DynamicBarView.java` (5 classes pequenas, ~450 linhas no total).
- `MainActivity`: troca ~7 setters por `controller.post(...)`; remove `updateDynamicBar`/`dynGetPriority`/flags `dyn*` só **depois** de migrar todos os pontos da auditoria.
- Sem novas permissões, sem serviços, sem threads novas (o timer usa o `foregroundHandler` existente).

---

## 4. Riscos e mitigação

| Risco | Mitigação |
|---|---|
| P0 falhar em aparecer (hoje é código morto) | migrar os 8 pontos da tabela da auditoria e testar cada um na TV |
| Barra maior cobrir a coluna direita | largura máxima 420 (compacta) / 440 (expandida) com verificação por dump |
| Leitura de volume Realtek sair da worker thread | manter `updateVolumeIndicator()` como está e só receber o resultado |
| Regressão no Gaming/saver | manter `gamingModeActive`, `PREF_GAMING_MODE_ACTIVE` e `isIdleScreensaverVisible()` como fontes |
| Flicker em eventos simultâneos | política de slot único + TTL reiniciado + 1 timer |

---

## 5. Ordem de implementação (após aprovação)

1. `DynamicBarEvent`/`State`/`Arbitrator` + harness de teste (sem tocar na Activity).
2. `DynamicBarView` nova, montada ao lado da atual e **oculta** por flag, para comparação visual.
3. Migração dos P0 (Gaming, Transferência, Central remota) e validação na TV.
4. Migração de playback/volume/notícias.
5. Remoção do código antigo + `grep` de símbolos `dyn*` para provar que não sobrou nada.
6. Regressão: D-pad, gamepad, saver, Moonlight, Música.

**Aprovação necessária:** confirmar dimensões/tipografia e a política de expansão em P0. Com o “ok”, começo pelo passo 1 (sem alterar comportamento visível).

---

## Apêndice A — mapa de migração (passos 3–5)

| Origem hoje | Chamada atual | Substituição |
|---|---|---|
| `MainActivity:318` observer de playback | `expandDynamicBar()` | `controller.post(track(title, playing), EXPAND)` |
| `:1933` clique na faixa de notícias | `dynP1NewsExpireMs = now+3000` | `controller.post(news(headline))` (sem expandir) |
| `:2941` leitura de volume Realtek | `updateDynamicBar()` | se o percentual mudou: `controller.post(volume(pct), EXPAND)` |
| `:3238` início do Moonlight | `setDynP0Gaming(true)` | `controller.post(gaming(), EXPAND)` |
| `:3399`, `:3410` fim do Moonlight | `setDynP0Gaming(false)` | `controller.clear(GAMING)` |
| `:290–296` receiver da central remota | `setDynP0Remote/Transfer` | `post(remote(pin), EXPAND)` + `post(transfer(), EXPAND)`; `clear(...)` ao terminar |
| mudo (hoje morto) | — | `post(muted(), EXPAND)` / `clear(MUTE)` em `updateVolumeIndicator` |
| Wi‑Fi off (hoje morto) | — | `post(wifiOff(), EXPAND)` / `clear(WIFI_OFF)` em `updateWifiIndicator` |
| `:1157` / `:1190` screensaver | `setVisibility(GONE/VISIBLE)` | `controller.setVisible(false/true)` |
| P2 ocioso (`updateDynamicBar` ramos finais) | strings montadas no método | `controller.setIdle(title, detail)` só quando o texto mudar |

O controller concentra: política de expansão (2600 ms para P0/troca de faixa, 1800 ms para volume), timer único via `nextExpiryAtMs()`, dedupe por `DynamicBarState.equals()` e visibilidade. A Activity deixa de ter flags `dyn*` e o método `updateDynamicBar()`.
