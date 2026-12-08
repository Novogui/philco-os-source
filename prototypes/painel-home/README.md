# painel-home — telinha LED 32×32 + arranjador da Home

Protótipo em navegador (zero dependência, abre com duplo clique) com duas metades:

1. **Sisteminha do painel** — a telinha LED **32×32** portada **1:1** do app
   (`MatrixPanelCore.java` + `MatrixPanel.java`): mesmos glifos 5×7, mesma paleta,
   mesmo ciclo, mesmos tempos. O que você vê aqui é o que a TV desenha.
2. **Arranjador da Home** — as peças da Home (rail, barra, relógio+data, telinha,
   dock) nascem nas **posições reais** do app (constantes de `ui/HomeSurface.java`)
   e você arrasta até arranjar. Daí exporta as constantes Java prontas.

## Como usar

```
prototypes/painel-home/
├── index.html    ← abra este arquivo no navegador
├── estilos.css
├── painel.js     ← motor da telinha (port do Android)
└── arranjar.js   ← arranjador (drag, inspetor, export)
```

- **Arrastar**: clique e arraste qualquer peça. Snap de 2 px.
- **Ajuste fino**: selecione e use as **setas** (1 px; Shift+setas = 8 px) ou
  digite X/Y no inspetor.
- **Salvar** guarda no navegador (localStorage) — recarregar mantém o layout.
- **Padrão do app** restaura as posições atuais do `HomeSurface.java`.
- **Grade** mostra a malha de 32 px (4 células de LED).
- **Fundo** alterna wallpaper claro/escuro pra testar contraste do texto.

## Telinha (cartão lateral)

| Controle | Equivalente no app |
|---|---|
| Modo: Auto | ciclo real: REMOTE > MUSIC > CLOCK×2/DATE (slots de 6 s) |
| Modo: Relógio/Data/Música/Remoto | força o conteúdo (só no protótipo) |
| Tocando + Título/Artista | `MatrixPanel.setMusic(...)` (legenda sob o painel) |
| Flash remoto | `MatrixPanel.notifyRemote(...)` — ripple diamante 2,5 s |
| Boot | replay do arco-íris de 700 ms |
| reduceMotion | `MatrixPanel.setReduceMotion(...)` — congela espectro/dissolve/boot |

Detalhes fiéis: LED 5×5 + gap 1 (bitmap 191 + bezel 8 = 207), espectro de 8 barras
a ~15 fps com **peak-hold** (ponto branco caindo), notinha ♪ pulsando, dissolve
determinístico por pixel (220 ms), LED de power verde só no modo música.

## Levando o arranjo pro app

**Copiar Java** gera o snippet com os nomes reais das constantes — colar sobre as
linhas correspondentes de `source/philco-ultra-home/app/src/main/java/com/philco/dynbar/ui/HomeSurface.java`:

```java
private static final int RAIL_Y = 128;                 // X do rail é fixo no código
private static final int CLOCK_RIGHT = 1160, CLOCK_Y = 266, DATE_Y = 308;
private static final int DOCK_X = 104, DOCK_Y = 518, DOCK_W = 1072, DOCK_H = 150;
private static final int PANEL_X = 536, PANEL_Y = 260, PANEL_SIZE = 207;
```

Observações honestas:

- `CLOCK_Y`/`DATE_Y` são **baselines** de `drawText` no Canvas (o protótipo converte
  o topo da caixa pra baseline aproximando 0,76 em da fonte).
- O **X do rail não é constante** no app (está fixo no código) — se você mover o rail
  na horizontal, é mudança de código, não só de constante.
- O **pill da barra** é aproximação: a barra real é a `DynamicBarView` (superfície
  própria, com estados/folhas) e não usa essas constantes.
- A legenda da telinha segue o painel automaticamente (como no app).

## Não é simulador

Isto é uma **ferramenta de arranjo**, não um emulador da Home: sem foco/D-pad,
sem barra funcional, sem apps de verdade. Serve pra decidir GEOMETRIA (posições e
tamanhos) com fidelidade visual da telinha — depois o app compila e valida na TV
(`tools/dev/build.sh`, rotulação `INSTALLED`/`DEVICE_VALIDATED`/`VISUALLY_CONFIRMED`).
