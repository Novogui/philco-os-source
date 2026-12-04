# Mapa de Porte — Dynamic Bar (HTML/CSS → Java/Canvas, API 19)

Protótipo: `prototypes/dynbar-vision-pro/` · Alvo: `AuroraDynamicBarView` (API 19, 1280×720)

---

## 🔴 Restrição única e crítica: `backdrop-filter` não existe

O protótipo usa `backdrop-filter: blur(30px) saturate(1.7)`. **Na API 19 não há blur de backdrop**:
- `RenderEffect` → API 29. Inexistente.
- `View.setBackgroundBlurRadius` → API 31. Inexistente.

**Solução aprovada (custo zero por frame):**
1. O `AuroraBackdropView` já decodifica o wallpaper em `RGB_565`. Manter **uma** cópia
   reduzida (ex.: 320×180) com blur aplicado em `ARGB_8888`, atualizada **só** quando o
   wallpaper muda.
2. Na `onDraw()` da barra, desenhar um `Bitmap` da região correspondente (mesma escala) e
   por cima o gradiente de vidro. Isso reproduz o efeito "vidro sobre o fundo" sem blur
   em tempo real.
3. Fallback: se o bitmap não existir, usar `--glass-solid` (#1B1E26) — o protótipo já
   faz isso via `@supports`.

> Custo medido aceitável: 1 `drawBitmap` + 2 shaders por frame. Zero alocação em `onDraw`.

---

## Tokens (`:root` → Java)

| Token CSS | Valor | Java (constante) |
|---|---|---|
| `--glass-top` / `--glass-bot` | `rgba(56,62,78,.52)` / `rgba(6,7,10,.76)` | `int[] GLASS = {0x85383E4E, 0xC206070A}` |
| `--glass-solid` | `#1b1e26` | `0xFF1B1E26` (fallback sem backdrop) |
| `--rim-hi` / `--rim-lo` | `rgba(255,255,255,.28)` / `rgba(0,0,0,.6)` | `{0x47FFFFFF, 0x99000000}` |
| `--text` / `--text-dim` | `#f5f7fb` / `rgba(245,247,251,.64)` | `0xFFF5F7FB` / `0xA3F5F7FB` |
| `--cyan` / `--rose` / `--amber` | `0,229,255` / `255,95,162` / `255,210,94` | `0x00E5FF` / `0xFF5FA2` / `0xFFD25E` |
| `--gold` | `#FFD25E` | `0xFFFFD25E` (hairline tocando) |
| `--r` | `28px` | `28dp` → px em runtime |
| `--w` / `--w-open` | `396px` / `468px` | `396dp` / `468dp` |
| `--ease` | `cubic-bezier(.32,.72,0,1)` | `PathInterpolator(0.32f, 0.72f, 0f, 1f)` |
| `--dur-open` / `--dur-close` | `170ms` / `130ms` | `170` / `130` |
| `--dur-morph` | `520ms` | `520` |
| texto | `17/500` · apoio `12/300` | `17sp` / `12sp` |

---

## Camadas → draw calls (`onDraw`)

Ordem exata do protótipo. Cada item = 1 operação, na ordem:

| # | Camada CSS | Como desenhar em Canvas |
|---|---|---|
| 1 | `.bar` vidro (gradiente 160°) | `canvas.drawBitmap(backdrop)` → `drawRoundRect()` com `LinearGradient(160°, GLASS)` |
| 2 | `.bar::before` reflexo especular | `RadialGradient(0,0, …, WHITE .22 → 0)` + `LinearGradient(115°)` — **pré-alocar shaders** |
| 3 | `.rim` borda 1px | `Paint.setStyle(STROKE)`, `strokeWidth = 1dp`, `LinearGradient(150°, rimHi → rimLo)`, `drawRoundRect` |
| 4 | `.sh` shimmer | `LinearGradient` diagonal branco `.22`, `Canvas.save()` + `clipPath(roundRect)` + `translate(-w → +w)` + `restore()` |
| 5 | `.row` conteúdo | texto (`StaticLayout` ou `Canvas.drawText`), `drawRoundRect` dos cards, bitmaps de ícone |
| 6 | `.sheet` folha | idem, com `alpha` e `translationY` aplicados |
| 7 | `.hair` 3px | `drawRoundRect` com largura proporcional (ver abaixo) |

**Regras de performance (obrigatórias, já validadas no projeto):**
- `Paint`, `Path`, `LinearGradient` **todos campos `final`**, criados no construtor.
- Nenhuma alocação em `onDraw()`. Shaders criados uma vez e reusados
  (`LinearGradient` aceita posições; para o acento usar `setColor` em Paint simples).
- Ícones em `RGB_565` quando possível.
- Sem `BlurMaskFilter` em `onDraw` — custa caro. Glow = `Paint.setShadowLayer` fora do
  caminho quente, ou um `Bitmap` pré-renderizado (o `AuroraBorder` já faz isso).

---

## Animações

| CSS | Java (API 19) |
|---|---|
| `--dur-morph 520ms` width/height | `ValueAnimator` sobre `LayoutParams` + `requestLayout()`; ou `ValueAnimator` + `setScaleX/Y` se a barra for `View` própria |
| `.sheet` open `170ms` alpha+translateY | `ObjectAnimator.ofFloat(sheet, "alpha", 0→1)` + `translationY -6dp→0` |
| `.sheet` close `130ms` | idem, invertido |
| `.hair b` `transition transform .5s linear` | `ValueAnimator` atualizando um campo `progress` → `onDraw` usa largura = `w * progress` |
| `.vs b` volume `transform 140ms` | `ValueAnimator` de `scaleY` no fill da barra vertical |
| `bar.animate([scale .94/.985 → 1])` 480ms | `ObjectAnimator.ofFloat(bar,"scaleX",…)` + `scaleY` — só em modos de alerta P0 |
| `shim 2.2s 3` | `ValueAnimator` de `-1f → 1f` em loop 3x, `setRepeatCount(3)` |
| swap de conteúdo `90ms` | fade out do conteúdo, trocar `String`, fade in |

**`prefers-reduced-motion`:** verificar em runtime
`Settings.System.getFloat(getContentResolver(), Settings.System.ANIMATOR_DURATION_SCALE, 1f) == 0f`
→ pular todas as animações (equivalente exato do media query).

---

## Estados → API da view

O protótipo já expõe `state → {ac, k, row, sheet, say, hair, sh}`. Portar 1:1:

```java
public static final int MODE_VOLUME=0, MODE_WIFI=1, MODE_WEATHER=2, MODE_MUSIC=3,
    MODE_NEWS=4, MODE_CLOCK=5, MODE_SOURCE=6, MODE_MUTE=7, MODE_GAMING=8,
    MODE_TRANSFER=9, MODE_REMOTE=10, MODE_NOWIFI=11;

// Acento por estado (igual ao AC{} do app.js)
private static final int[] ACCENT = { CYAN, CYAN, AMBER, AMBER, CYAN, CYAN, CYAN, ROSE, CYAN, AMBER, CYAN, AMBER };

// Setters (equivalentes aos que MainActivity já usa)
setPrimary(int mode)      // acento + conteúdo principal
setStatus(String, String)  // título / apoio
setTrack(String, String, boolean playing, boolean hasTrack)
setDetails(...)           // chips/cards da folha
setVolume(int percent)    // P1: expande ~2s e recolhe (já existe via dynP1VolumeExpireMs)
```

**Estados P0** (`mute, gaming, transfer, remote, nowifi`) → pill levemente menor
(`scale .94`) + acento de alerta. No Android: `setScaleX/setScaleY(.94f)` na view.

**Hairline:** `data-hair=music` → dourado quando `playing`, cinza quando pausado;
`data-hair=xfer` → âmbar. Largura = `progress` (0..1).

---

## Checklist de portabilidade

- [ ] **Backdrop blur**: bitmap reduzido + blur pré-computado (ver seção 1) — **bloqueador**
- [ ] `Paint`/`Path`/`LinearGradient` como campos finais; zero alocação em `onDraw`
- [ ] `dp()` e `sp()` convertidos no construtor, não em `onDraw`
- [ ] `setLayerType(LAYER_TYPE_HARDWARE)` **não** usar (GPU limitada); `SOFTWARE` se precisar de shadow
- [ ] Textos com `StaticLayout` reaproveitado; `setText` só quando o texto muda
- [ ] `ANIMATOR_DURATION_SCALE == 0` → sem animação
- [ ] Medir `PSS`/frame time antes e depois (regra do projeto: *measure first*)
- [ ] Testar os 12 estados + foco D-pad + stick na TV real

---

## O que **não** portar

| Item do protótipo | Motivo |
|---|---|
| `backdrop-filter: blur()` | inexistente na API 19 — usar bitmap pré-blur |
| `mask-composite: xor` (rim) | usar `Paint` stroke com `LinearGradient` (resultado igual) |
| CSS Grid/Flex | layout nativo com `LinearLayout`/`FrameLayout` já resolve |
| `:focus-visible` | foco sempre visível em TV (`isFocused()` no `onDraw`) |