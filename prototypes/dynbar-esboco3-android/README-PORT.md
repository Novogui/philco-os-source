# Dynamic Bar Esboço 3 — porte Java/Canvas API 19 (reconstrução)

Reconstrução local do porte interrompido (Claude, limite de uso) a partir do transcript
fornecido pelo usuário. Onde o Claude parou: logo após compilar limpo contra android-19;
a checagem numérica (Check.java) não tinha sido executada por ele — aqui foi, e passou.

## Arquivos

| Arquivo | Origem |
|---|---|
| `DynamicBarModel.java` | verbatim do transcript |
| `BackdropUtil.java` | verbatim (1 comentário restaurado) |
| `DynamicBarView.java` | verbatim (1191 linhas) |
| `DemoActivity.java` | verbatim (dock simplificado p/ array 1D — semântica idêntica) |
| `AndroidManifest.xml`, `build.gradle`, `settings.gradle`, `app/build.gradle` | verbatim |
| `CubicBezier.java` | **reescrito** (não aparecia no transcript): LINEAR/EASE/EASE_OUT; EASE = .32,.72,0,1; EASE_OUT = 0,0,.58,1 (bate 0.685 @ 0.5) |
| `SvgIcons.java` | **reescrito** (não aparecia): parser SVG (M m L l H h V v A a Z z + flags compactas) + 15 ícones da tabela P do app.js + conversão endpoint→center de arcos (W3C) |
| `check/Check.java` | reescrito, estendido com os 3 testes de arco do porte original |

## Validação (evidência)

- `javac --release 8 -cp android19.jar` (jar API 19 real, fonte Sable — a mesma do porte
  original): **exit 0**, só nota de deprecação (`setBackgroundDrawable`, igual ao original).
- `java -cp "out;android19.jar" com.philco.dynbar.Check`: **30/30 OK, 0 falhas**:
  - EASE: .1=0.270 .25=0.779 .5=0.955 .75=0.992 (idêntico ao porte original)
  - EASE_OUT(.5)=0.685
  - modelo: bump do volume guarda modo anterior, restore devolve, xfer clampa em 100,
    faixa dá wrap 214s→próxima, fmt 3:34 / 1:05, stepTrack(-1)
  - arcos SVG: wifi (12.00, 20.61; start −129.3°; sweep 78.6°; bulge p/ cima OK),
    canto do src (18.5, 5.5; −90°; 90°), shackle do lock (12, 8; 180°; 180°)
  - eventos do listener: 57 (mesma contagem do porte original)

## Pendente (não feito aqui)

1. APK do demo (`com.philco.dynbar`) — o gradle do projeto pode empacotar; instalar na TV
   como app SEPARADO (não toca no launcher).
2. Integração de verdade: evoluir `AuroraDynamicBarView` do launcher com as peças do Esboço 3
   (12 modos, folha com cards, transporte, hairline, shimmer, backdrop pré-borrado). O
   `ui/CubicBezier` do launcher já é a mesma curva validada.
3. `Prefs-reduced-motion` já coberto (`ANIMATOR_DURATION_SCALE == 0`).

## 04/12/2026 — v0.5: revisão de robustez portada e EXERCITADA NA TV

Base: v0.4 (DEVICE_VALIDATED) + revisões trazidas do pacote `DynamicBar_Android_API19_revisado.zip`
(inspeção estática do autor; verificadas aqui antes de portar):

- `DynamicBarModel`: cópia defensiva em setNewsList/setTracks/setSources (nulls → placeholder/ignorados),
  `setMode` rejeita fora de [0, MODE_COUNT), `headline()` tolera lista vazia/nula, `tick()` preserva o
  remanescente ao cruzar faixas, ignora dt NaN/∞/negativo, avança múltiplas faixas atrasadas
  (máx. 1 ciclo por tick; o dt real do `tickRun` é 0,5 s).
- `DynamicBarView`: `onAttachedToWindow` limpa callbacks antes de reagendar (sem duplicação),
  `onDetachedFromWindow` zera estado de toque, toque solto fora dos limites cancela a ação
  (sem disparo acidental), `ACTION_CANCEL` tratado.
- `Check.java`: expectativa de `wrap pos` atualizada 0 → 0.3 (remanescente preservado, por design).
  Demais asserts intactos: **30/30 PASS**.
- **NÃO** portado do zip: reescrita do `SvgIcons` (removia `arcCenter`, útil ao harness) e os itens
  v0.5 do zip (`Info`/`applyInfo()`, `PAD_TOP_DP`, `srcCells` dinâmico) — ficam para a fase de
  integração na `AuroraDynamicBarView` (evita portar dois passos de uma vez).
- Build/instalação: `aapt2 link --version-code 3 --version-name 0.5` → `d8 --release --min-api 19` →
  jarsigner (`build/demo.keystore`) → zipalign; APK `PhilcoDynBar-demo-v0.5.apk`,
  SHA-256 AF8EDB512EF8C24269DEE74CC068C40FBAB4833B1FF683486CDD4971ADEFE8B7.
- **Na TV** (PH42F10DSGWAVA, adb 192.168.0.71:5555): install OK; launch (música expandida),
  volume, notícias, remoto (PIN fake), foco D-pad no transporte (halo dourado ⏸ / ▶▶), colapso via BACK.
  Sem FATAL/ANR no logcat do período. PSS/frame-time não medidos.
- Anomalia não fechada: na 1ª sequência (8,12,46,11 + BACK) a demo saiu para a Home de uma vez; o replay
  (11,TAB,TAB,BACK) manteve a demo colapsada na tela. Sem evidência de crash (pid vivo; sem FATAL/ANR);
  coincidiu com a outra sessão mexendo na TV (reinstall/reboot). Revalidar com a TV parada.
- Harness próprio dos itens novos: 15/15 asserts (efeitos colaterais de setters, guarda de dt, A_DATA, wrap com remanescente).
