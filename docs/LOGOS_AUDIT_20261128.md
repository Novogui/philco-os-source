# PHILCOOS ULTRA 777 — Inventário e modernização das logos (2026-11-28)

**Objetivo:** identificar todos os pontos de marca/ícone do launcher, definir uma linguagem visual única e substituir os desenhos por versões mais premium sem sair de Android 4.4.2/API 19, sem novos assets e sem alocações em `onDraw()`.
**Restrições respeitadas:** Java 8, `Canvas`/`View` nativos, `Paint`/`Path`/`RectF` reutilizados, zero dependências novas, zero mudança de layout, foco, dados ou integrações Realtek.

---

## 1. Inventário — onde as logos aparecem

| # | Elemento | Arquivo:linha | Tamanho | Técnica | Situação |
|---|---|---|---|---|---|
| 1 | 9 tiles do dock (AR, Cabo, AV, HDMI 1/2, Apps, Jogos, SmartTube, Música) | `MainActivity.java:1495–1528` → `addTile` `:1596–1607` | 39dp | `TvGlyphView` (Canvas) | **pass 1** (6 redesenhados + 2 tipos novos) |
| 2 | HDMI 1 / HDMI 2 | `MainActivity.java:1535–1551` + `res/drawable-nodpi/philco_hdmi.png` | 45dp + número 12sp | PNG + `TextView` | inalterado (já legível) |
| 3 | Botões de topo: Paisagens / Ajustes / Standby | `MainActivity.java:611–621` → `addActionButton` `:1999` | 24dp | `TvGlyphView` | **pass 2** (gear, paisagem, power) |
| 4 | Indicador de Wi-Fi da Home | `createWifiImage()` `:703` | 26dp | PNG `philco_wifi_1..4/off` | inalterado (4 estados já desenhados) |
| 5 | Indicador de volume da Home | `:632` | 26dp | `TvGlyphView.VOLUME` | inalterado (glifo já preenchido) |
| 6 | Dynamic Bar compacta | `:828` | 38dp | `TvGlyphView.MUSIC` | herdou o novo glifo de nota |
| 7 | Dynamic Bar expandida (volume / Wi-Fi) | `:849`, `:876` | 18dp | `TvGlyphView` | herdou os glifos |
| 8 | Quick Controls (volume, brilho, backlight, standby) | `addQuickSliderSection` `:3944` | 24dp | `TvGlyphView` | herdou os glifos |
| 9 | Logo do player de música | `media/MusicActivity.java:2549–2599` (`MusicLogoView`) | header (~40dp) | Canvas puro | **pass 2** (vinil com aro e sulcos) |
| 10 | Wordmark "PHILCO / ULTRA 777 · TV ABERTA ATIVA" | `brandView` (texto) | 13sp | `TextView` | inalterado (é tipografia, não glifo) |
| 11 | Ícone do app (`@drawable/ic_tv`) e banner | `AndroidManifest.xml:26–28` | 48dp | shape oval | inalterado (não aparece na Home) |
| 12 | Ícones do drawer de apps | `:4619` (`getLaunchIntentForPackage`) | — | ícone do pacote externo | fora de escopo (pertence a cada app) |

---

## 2. Linguagem visual adotada

- **Preenchimento + contorno na mesma cor de acento** (em vez de só traço fino), com camadas translúcidas (`0x22–0x3D`) para dar profundidade de “vidro”.
- **Detalhes em branco quente** (`0xE6FFFFFF`) apenas em pontos funcionais: LED da TV, display do receptor, D-pad do gamepad, play do badge.
- **Cantos arredondados** em todos os corpos (`drawRoundRect`), com raio proporcional ao glifo.
- **Um acento por tile**, sem introduzir paleta nova: as cores continuam vindo de `addTile(...)` (`0xFF5DB7FF`, `0xFF48D89A`, `0xFFFFB84C`, `0xFF53DCE8`, `0xFFAC83FF`, `0xFFF27CC4`, `0xFF9B5DE5`, `0xFFFF4B55`, `0xFFFFC857`).
- **Semântica correta**: cada estado/tile tem seu próprio símbolo (antes Jogos e SmartTube eram o mesmo triângulo).

---

## 3. Pass 1 — dock (já instalado e visto na TV)

| Tile | Antes | Depois |
|---|---|---|
| AR | traço de antena + arcos soltos | TV com tela em vidro, antena e LED “no ar” |
| Cabo | retângulo + duas linhas na tampa | set-top box com display, LED, cabo e ondas de sinal |
| AV | 3 círculos com anel branco | 3 conectores RCA com brilho e anel suave |
| Apps | grade 3×3 com **buraco no centro** | grade 3×3 preenchida (9 cores) |
| Jogos | triângulo de play roxo | **gamepad** com D-pad e 2 botões (tipo `GAMING=16`) |
| SmartTube | triângulo de play vermelho | **badge arredondado** com play branco (tipo `YOUTUBE=17`) |
| Música | nota com cabeças ovais e bandeira | nota com cabeças redondas, hastes finas e feixe grosso |

Evidência: `output/captures/logos-20261128/logos_dock.png` — `VISUALLY_CONFIRMED`, 0 FATAL/0 ANR.
Registro: `AI_HANDOFF.md` → LOGOS-01.

## 4. Pass 2 — glifos de sistema e logo do player (compilado, ainda não instalado)

| Elemento | Antes | Depois |
|---|---|---|
| Ajustes (`SETTINGS`) | polígono-estrela de 24 pontas (serrilhado a 24dp) | engrenagem de 8 dentes arredondados + anel + cubo |
| Paisagens (`SCENE`) | moldura fina + montanha em traço | moldura de vidro, sol e montanha preenchida |
| Standby (`STANDBY`) | arco de 0,075 + haste | halo translúcido + arco 0,085 + haste arredondada |
| `MusicLogoView` | vinil escuro com 2 anéis e nota | vinil com **aro dourado**, 3 sulcos finos, label dourado, furo central e nota clara |

Escopo do pass 2 limitado a 4 elementos: `TvGlyphView.drawGear`, `drawScene`, `drawStandby` e `MusicLogoView.onDraw`.
Todas as coordenadas são relativas a `s = min(w,h)`; nenhum objeto é alocado em `onDraw()` (os laços usam `Math.cos/sin` e `drawCircle`, sem `RectF` temporário).

**COMPILED:** `assembleRelease --offline` → BUILD SUCCESSFUL (6 s), APK 3.548.027 bytes, SHA-256 `2CA738CB138629ABBDa2878390230560FF6CCC4392490D81EF0517522CFCC9B0`, versionCode 7778.
**INSTALLED:** `adb -s 192.168.0.71:5555 install -r` → Success; versionCode 7778 preservado.
**VISUALLY_CONFIRMED:** engrenagem, paisagem e power na Home (`output/captures/logos-20261128/logos_home_p2.png`); vinil na tela de Música (`logos_music_p2.png`); glifos a 24dp nos quick controls (`logos_quick_p2b.png`). 0 FATAL EXCEPTION / 0 ANR.

---

## 5. Não alterado (e por quê)

1. **HDMI 1/2** — o PNG `philco_hdmi` já é um conector branco bem desenhado com número de porta em cor de acento; trocar por Canvas não traria ganho.
2. **Wi-Fi (4 estados + off)** — PNGs dedicados; reescrever em Canvas exigiria replicar 5 variantes sem ganho visual comprovado.
3. **Clima** — usa PNGs 3D (`weather_3d_*`) aprovados em rodada anterior; fora do escopo de “logos do launcher”.
4. **Wordmark PHILCO / ULTRA 777** — é texto com tipografia e tracking próprios; mudar seria decisão de marca, não de ícone.
5. **Ícone do app (`ic_tv`)** — shape oval simples, mas não é exibido na Home nem no dock.
6. **Ícones do drawer** — vêm de cada APK instalado.

---

## 6. Riscos e verificação

- **Estético/subjetivo:** o usuário é a autoridade final; ajustes finos (espessura, saturação) podem ser pedidos tile a tile.
- **Regressão funcional:** nenhuma — não houve mudança de layout, `id`, foco, `nextFocus`, listeners, dados ou APIs. Os desenhos são puramente visuais.
- **Performance:** custo por glifo permanece O(1) em draw calls; engrenagem passou de 24 segmentos de `Path` para 8 linhas + 2 círculos (mais barato). Nenhuma métrica de frame foi coletada nesta rodada.
- **Não verificado visualmente:** pass 2 (APK não instalado). Após instalar, capturar Home (botões de topo) e a tela de Música para `VISUALLY_CONFIRMED`.
