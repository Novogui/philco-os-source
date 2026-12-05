# Dynamic Bar — Mapa do porte Esboço 3 → launcher (AuroraDynamicBarView)

> 04/12/2026 — supervisor AGY. Análise (architect + inspeção direta). Nada de UI foi alterado
> além de `ui/BackdropUtil.java` (novo). Serve para guiar as fatias do porte sem re-analisar.

## Ponto de partida (verificado hoje)

| Peça | Estado | Evidência |
|---|---|---|
| `ui/BackdropUtil.java` (blur 3× box + saturação, API 19) | **CRIADO** (este porte), compila `--release 8` vs `android-19.jar` | arquivo novo |
| `AuroraDynamicBarView.java` | 1674 linhas; commitado em `1a2e428` (tween do volume); **não mexer sem avisar na RESPOSTAS** | git log |
| `MainActivity.java` | **em mutação ativa** (deslocamento de pacotes `src/test` → `src`, novo `source/`, 01:50–21:55) | git status, mtime 21:50–21:55 |
| Build do tree | **VERMELHO durante a migração** (`cannot find symbol` / `org.junit` — testes movidos para o main set sem junit no classpath do app) | `:assembleDebug` 21:5x |

## O que a demo tem e o launcher NÃO tem (verificado em código)

| Peça (demo) | Launcher | Custo | Risco |
|---|---|---|---|
| Backdrop pré-borrado atrás do pill (`DynamicBarView.java:705-720`; `setBackdrop:313-319`) | **Ausente** — vidro é gradiente fixo (`PillMaterial`) sem wallpaper | Médio | +1 draw com `BitmapShader`/frame; matriz deve acompanhar o morph |
| Folha como extensão do vidro (`DynamicBarView.java:661-668`) | **Parcial** — `zonesPanel` sem fundo; só `submenuPanel` tem fundo próprio (`AuroraDynamicBarView:1649-1657`) | Médio/Grande | churn de layout; z-order |
| Cards label/valor em grade 2col (`drawCard:931-963`) | **Ausente** — folha = lista full-width (`addSheetRow:1174`) | Médio | foco D-pad 4 direções (KitKat: só `nextFocus*`/focusSearch+requestFocus) |
| Hairline de progresso sob o transporte (`drawHair:762-780`) | **Ausente** na barra (só no card da Home) | Pequeno | 1 invalidate/s; desenhar com Canvas, nunca como View extra por frame |
| Shimmer remoto/transferência | Ausente | Pequeno | draw cost |
| Tween/morph 520ms/entrada/anel de foco/`PillMaterial` | **Já portado** | — | — |
| Grid de fonte com ativa (`drawCard:1030-1034`) | Parcial (só modo centro) | Pequeno/Médio | precisa do dado real (existe: `Settings.System PlayingSource`) |
| Forecast 4 cards / Wi-Fi IP-velocidade | **Sem dado** — não portar (mock no demo) | — | inventar dado = não |
| Volume (slider + rows) | Já existe e foi **corrigido no `1a2e428`** | — | **não tocar** |

## O que NÃO portar (decisão)

- Reducer/`DynamicBarModel` de 12 modos — launcher já tem estados P0 (mudo/gaming/transferência/
  remoto/sem-wifi) via `setStatus` em MainActivity (`:1218-1251`) e modos de centro; o value da demo são os dados, não a máquina.
- Conversão das folhas SUB_* em grade — D-pad já funciona; pioraria sem ganho.
- Hairline de transferência (demo não tem % real), forecast/Wi-Fi sem fonte de dados.

## Fatias propostas (ordem)

1. **S1 — Backdrop** (medido antes): ler brilho real atrás do pill nos 15 wallpapers (média ~63/255 no lote atual, faixa 0–101 → blur quase invisível em 08/10/13). Só ligar se o dono usa wallpaper claro. Mudanças: `AuroraBackdropView` ganha `renderSmall(w,h)` reusando crop+scrim; `AuroraDynamicBarView` aceita `setBackdrop(bitmap)` e desenha antes do `pillMaterial` (matriz reusada, `Paint` de campo, zero alocação/frame); `MainActivity` regera só em troca de cena/foto. **Esperando:** migração do tree terminar + `assembleDebug` verde. Aceite: log `backdrop rebuild=1` por wallpaper; screenshot A/B; PSS +≤1 MB; gfxinfo sem regressão.
2. **S2 — Hairline de música** (`setProgress(pos,dur,playing)` + draw track+fill, reset instantâneo na troca de faixa; chamada 1×/s de onde `nowPlayingProgress` já é atualizado em `MainActivity:~2391`). Aceite: avança 1×/s; congela no pause; zera na troca; CPU igual.
3. **S3 — Cards reais** (grade 2col só em FONTE (4 entradas + ativa, dado real) e WI-FI (SSID/dBm/barras reais)); `SheetCard` novo; **foco 4 direções explícito** (`nextFocusUp/Down/Left/Right`); `closeSubmenu` hoje faz `removeAllViews` **antes** de `setSheetVisible(false)` (`:1056-1057`) — corrigir a ordem, senão o foco morre e o dock “rouba” a seleção (`MainActivity:6280,6297`). Aceite: D-pad completo entra/sai da grade; BACK fecha; dock não recebe foco espúrio.
4. **S4 — Superfície contínua pill+folha** (uma peça 468×sheet; clip no `barRect` como o demo). Só depois de S1–S3 medidas; aceite: frame do morph ≤ baseline +10%.

## Riscos específicos

- `AuroraDynamicBarView` é campo compartilhado entre agentes — avisar na caixa antes de editar; nunca commitar junto com WIP alheio.
- `updateDynamicBar()` tem 12+ call sites — setter novo precisa de early-return no-op (como `setText`, `:1668-1671`), senão a folha repinta por evento.
- Morph faz `requestLayout` por frame (`:855-860,878-883`); **nunca** adicionar View de progresso por frame — hairline é Canvas puro.
- `PillMaterial` reconstrói 2 bitmaps ~31× no morph (~520 ms) — não aumentar a frequência.
- TV em uso (exibindo telas de sistema) durante sessões de teste — instalações e injeção de teclas só com o dono liberando.

## Estado atual (04/12)

- `ui/BackdropUtil.java` portado e compilado (`javac --release 8` vs `android-19.jar`). Nada mais tocado; `AuroraDynamicBarView` intocado.
- Bloqueios: migração do tree em curso (testes/debug-src movidos para `src/`; build vermelho); `MainActivity` em edição concorrente; TV ocupada.
- Próximo passo exato: quando o build voltar ao verde, rodar `:assembleDebug` → então **S2** (hairline; 1 linha em `MainActivity` onde `nowPlayingProgress` é atualizado) → medir com `tv.sh` com a TV liberada; S1 só se o dono confirmar wallpapers claros.
