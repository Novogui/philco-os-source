# AuroraDynamicBar — ESPECIFICAÇÃO VISUAL (produto, gira na TV)

> Extraído de `src/com/philco/ultra777/home/AuroraDynamicBarView.java` (1355 linhas) +
> `AuroraBorder.java` (110) + `MainActivity.java` (hospedagem) + `TvGlyphView.java` (ícones).
> `dp()` = `(int)(v*density+0.5f)` (L1354); px abaixo assumem density=2.0 (1280×720 hdpi).
> Fonte: análise read-only de agente, 03/12/2026 18:2x. **Não editar sem revalidar na TV.**

## 1. Geometria
| Item | dp | px @2.0 |
|---|---|---|
| Barra (root LinearLayout VERTICAL) | largura = MATCH_PARENT − dp(56)E − dp(48)D; altura WRAP_CONTENT; gravity TOP|CENTER_HORIZONTAL; topMargin dp(28) | largura real no habitat = 1280−208 = 1072 |
| Preview (debug XML) | 468dp × wrap; container paddingTop 22dp; fundo #0A0C11 | 936 |
| Pill (filho 0) | largura total, altura wrap, horizontal, CENTER_VERTICAL; padding dp(14)h / dp(8)v | 28/16 |
| Raio de canto pill / folha | dp(48) | 96 |
| Item VOL e WI-FI | largura fixa dp(118) | 236 |
| Item centro | largura 0 + weight 1f | resto |
| Grupo focável | padding dp(10)h / dp(4)v; raio foco dp(14) | 20/8, 28 |
| Arte (capa) | 54×54, raio dp(8); glifo 30×30; miniEq 44×44 | 108/60/88 |
| Transporte | prev 36×36 (glifo 18), play 44×44 (glifo 28, raio 22, margens dp(4)), next 36×36 | 72/88 |
| Divisor | dp(1) × dp(52), margens l/r dp(14) | 2×104 |
| Slider volume | container dp(12) × dp(64), leftMargin dp(10); trilha 2dp; thumb 10×10 raio dp(6) | 24×128 |
| Folha (submenu) | largura total, altura wrap, padding dp(14)h dp(2)top dp(10)bottom, raio dp(48), stroke dp(1) | 28/4/20 |
| Linha da folha | minHeight dp(44), padding dp(12)/dp(9); divisor 1dp leftMargin dp(44); hint topMargin dp(8); ícone 22×22 | 88 |
| Valor "◀ n% ▶" | minWidth dp(56), margens dp(10) | 112 |
| Entrada da folha | translationY −dp(6) | −12 |
| Entrada da barra | translationY −dp(10) | −20 |

## 2. Camadas (ordem de pintura)
Root `onDraw` (L680–683): `super.onDraw(canvas)` → **filhos primeiro**, depois `auroraBorder.draw(canvas,w,h)`.
1. Fundo pill — GradientDrawable horizontal (L1320–1328), canto dp(48) + stroke hairline.
2. Fundo folha — GradientDrawable vertical (L1330–1338), mesmo raio.
3. Conteúdo filho: colunas/itens, divisores 1dp (0x26FFFFFF), sliders, MiniEqView.onDraw (L128–156).
4. AuroraBorder.draw (L90–101): blit do bitmap de glow por cima (dst = −padPx … w+padPx, FILTER_BITMAP_FLAG), depois stroke RGB quando música ativa.
Sem sombra projetada, sem elevação, sem setShadowLayer (grep: 0).

## 3. Cores
`TEXT 0xFFF5F3EE`, `DIM 0xFFB9C1CD`, `CYAN 0xFF57D6D0`, `GOLD 0xFFF2D68D`, `TRACK 0x33FFFFFF`, `DIVIDER 0x26FFFFFF`, `SHEET_BG_TOP 0xE62A2036`, `SHEET_BG_BOTTOM 0xE61B2431`.
Inline: pill gradiente `0xE8522E44 / 0xE8262B33 ×2 / 0xE8203C40`; strokes `0x40FFFFFF dp1` / `0xDDFFFFFF dp2`; folha stroke `0x33FFFFFF`; foco `fill 0x28FFFFFF + stroke 0xDDFFFFFF dp1.5`; play idle `0x20FFFFFF`; arte `0x66FFFFFF`; divisor de linha `0x1AFFFFFF`;acentos `0xFF80DEEA` mute/passo, `0xFF70DCD2` som TV, `0xFF7FD8E8` RGB/modos/detalhes, `0xFFFF8A80` Wi-Fi off, `0xFF9FB0C4` centerDetail/hint. `AuroraBorder`: `PINK 0xFFFF5FA8`, `AMBER 0xFFFFB74D`, `CYAN 0xFF4FD2FF`. MiniEq `0xFF57D6D0` / `0xFFF2D68D`.

## 4. Tipografia
Famílias: `MEDIUM = sans-serif-medium`, `LIGHT = sans-serif-light`. Factory único `label()` (L1222–1234): setTextSize(SP), singleLine, ellipsize END, `includeFontPadding=false`, não focável.
Tamanhos: 9sp nowPlaying; 10sp wifiDetail/weatherDesc/hint; 11sp weather/centerDetail; 12sp volumeLabel/wifiLabel/hint; 13sp trackArtist/◀▶; 14sp título de linha; 15sp valor; 16sp trackTitle/temp; 20sp headline Relógio; 22sp clockView. Pesos: só NORMAL.
**LETTER-SPACING: NÃO.** grep `letterSpacing|setLetterSpacing` = 0 no pacote home. Tracking hoje é só caixa literal ("NOW PLAYING", "PHILCOOS", "NOTÍCIAS", "RELÓGIO").

## 5. Easing / animação
- `DecelerateInterpolator` único (L212).
- Entrada: alpha 0→1 + translationY −dp(10)→0, **180 ms** (L82, 733–745).
- Folha: alpha 0→1 + translationY −dp(6)→0, **140 ms** (L83, 858–862).
- Foco do item: scaleX/Y 1.05f, **120 ms**, interpolador default (L1287–1289).
- Auto-hide da Home: alpha→0 + translationY −dp(8), **220 ms**; retorno 180 ms.
- fps: `RGB_FRAME_MS = 83L` (~12 fps) via rgbTick+invalidate; `FRAME_MS = 50L` (~20 fps) no MiniEqView; relógio = tick por minuto.
- Interrupção: sempre `animate().cancel()` antes de novo animate; `updateRgbAnimation()` remove + re-post; throttle de entrada 500 ms; `onDetachedFromWindow` cancela tudo + recycle + reset.

## 6. Glow / borda RGB (AuroraBorder.java)
- Glow estático: pré-render 1× em Bitmap ARGB_8888 a RES=0.5f; padPx = max(6f, h*0.12f); 3 passes com **LinearGradient horizontal** {PINK, AMBER, CYAN} @ {0, 0.5, 1}, CLAMP: (a) BlurMaskFilter(9k) stroke 7k alpha 150; (b) BlurMaskFilter(3.5k) stroke 3.5k alpha 210; (c) sem mask, stroke 2.4k, alpha 255.
- RGB música: **LinearGradient horizontal de 8 stops**, REPEAT, stroke max(1.5f, h*0.022f), alpha 225, retângulo (2,2,w−2,h−2). Animação = `Matrix.setTranslate` sobre o shader — **LINEAR, não cônico/sweep**. Só quando `canAnimateRgb() = rgbEnabled && attached && musicPlaying && isShown && windowVisible`.

## 7. Blur
**SIM, mas limitado e pré-render único, nunca por frame.** `BlurMaskFilter` só em `AuroraBorder.rebuild()` (L62, L66), sobre Canvas software do bitmap meio-res (doc: "API 19: BlurMaskFilter não funciona em canvas HW — aqui ele só roda no rebuild()"). Nenhum blur em tempo real. Sem RenderScript, sem RenderEffect, sem setShadowLayer.

## 8. Ícones (TvGlyphView.java)
Vetorial por código: `drawPath/drawLine/drawCircle/drawRoundRect/drawText`, sem VectorDrawable, sem bitmap, Paint único cacheado. Base `s = min(w,h)`, stroke `s*0.055`, Cap/Join ROUND. Usados: PLAY(0) (fill+stroke mesmo path), WIFI(9), VOLUME(10), MUSIC(15), NEWS(18), WEATHER(8), APPS(6) (grid 3×3), SETTINGS(7) (engrenagem 8 dentes), ANTENNA(1). `◀`/`▶` da folha são TextView, não vetor.

## 9. Hit-testing
Sem onTouchEvent e sem hit-test manual (grep: nenhum onTouch). Clique = `setOnClickListener` nos grupos focáveis. Long-press: volBtn → mute; centerBtn → onCenterLongClick. Foco = OnFocusChangeListener trocando BackgroundDrawable + scale. Teclado: dispatchKeyEvent consome ◀▶ na folha de Volume; OnKeyListener na primeira linha fecha com ▲; navegação por nextFocus*.

## 10. Estados
- Submenus: SUB_NONE=0, SUB_VOLUME=1, SUB_WIFI=2, SUB_MUSIC=3, SUB_NEWS=4, SUB_MODES=5. Segundo OK no mesmo item fecha.
- Modos do centro: AUTO=0, NEWS=1, WEATHER=2, SYSTEM=3, CLOCK=4, SOURCE=5.
- Conteúdo do centro: com faixa (transporte + miniEq) × sem faixa ("PHILCOOS / Ultra 777"); headline 2 linhas em notícias.
- Status P0: gaming, transferência, central remota, mudo, sem Wi-Fi.
- Clima presente/ausente; Wi-Fi conectado/sem rede; mudo; RGB ligado/desligado; passo de volume 1..5.
- Demos (debug): music, volume, wifi, weather, news, clock, source, gaming, system, mute, nowifi.