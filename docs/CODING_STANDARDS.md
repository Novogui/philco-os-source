# Coding Standards — PhilcoOS Ultra 777 (Codex/Claude Code Style)

> **Objetivo:** Agentes codam com a qualidade, autonomia e rigor do Codex/Claude Code, **sem perder** as restrições únicas do projeto (API 19, Realtek RTD298X, TV 1280×720, D-pad only, ~512MB).
>
> **Base:** Android Developers (rendering performance, memory management, TV UX, KitKat compat) + constraints do projeto.

---

## 🎯 Princípios Codex/Claude Code adaptados

| Princípio | Como aplicar no PhilcoOS |
|-----------|--------------------------|
| **Leia tudo antes de editar** | `git status` → leia arquivos inteiros tocados → entenda dependências |
| **Mudança mínima, coerente** | Um commit lógico = uma preocupação. Não refatore o que não foi pedido. |
| **Teste no device real** | `tools/dev/build.sh install` → `tools/dev/tv.sh logs` → `uiautomator dump` → screenshot |
| **Evidência > afirmação** | Nunca diga "funciona" sem log/XML/SHA-256/screenshot path |
| **API 19 é lei** | `minSdk=targetSdk=19`, `lint fatal NewApi`, zero APIs 21+ sem guard |
| **D-pad first** | Toda UI navega por `nextFocus*` + `focusSearch`; zero touch/hover |
| **Memória é escassa** | Zero alocação em `onDraw`/`onLayout`; Paint/Path/Shader `final` no ctor; bitmap `recycle()` |
| **Realtek é sagrado** | `TvManager`, `SourceMenu`, `TSB_Tv`, `RTKSettings`, CVTE, IR, Tuner, HAL, OMX — **nunca remova** |
| **Assinatura v1 + armeabi-v7a** | `enableV1Signing true`, `enableV2Signing false`, `ndk.abiFilters 'armeabi-v7a'` |
| **Documentação viva** | Atualize `docs/AI_HANDOFF.md`, `AI_DECISIONS.md`, `AI_TEST_RESULTS.md` via agente `docs` |

---

## 📝 Estilo de código (Java 8, API 19)

### Estrutura de classe
```java
// Cabeçalho: package, imports organizados (stdlib → android → libs → local)
package com.philco.ultra777.home.ui;

import android.content.Context;           // android
import android.graphics.Canvas;           // android
import android.graphics.Paint;            // android
import android.util.AttributeSet;         // android
import androidx.annotation.NonNull;       // androidx
import com.philco.ultra777.home.TvGlyphView; // local

// Classe: final se não for herdada; javadoc curto na classe
/**
 * View da Dynamic Bar — render 60fps, zero alocação no onDraw.
 * API 19: sem PathInterpolator, sem Animator, sem RenderEffect.
 */
public final class DynamicBarView extends View {

    // Constantes públicas primeiro
    public static final int MODE_CLOSED = 0;
    public static final int MODE_VOLUME = 1;
    // ...

    // Campos final (imutáveis) — Paint, Path, Shader, Matrix, RectF, float[]
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final float[] hs = new float[4];  // REUTILIZADO — não alocar no onDraw

    // Campos mutáveis (estado) — prefixo m
    private int mCurrentMode = MODE_CLOSED;
    private float mSheetProgress = 0f;

    // Construtores
    public DynamicBarView(Context context) { this(context, null); }
    public DynamicBarView(Context context, AttributeSet attrs) { this(context, attrs, 0); }
    public DynamicBarView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    // Init privado — toda configuração de Paint/Shader aqui
    private void init(Context context) {
        glassPaint.setStyle(Paint.Style.FILL);
        // ...
    }

    // API pública — verbos imperativos
    public void setMode(int mode) { ... }
    public void setSheetProgress(float progress) { ... }

    // onDraw — ZERO alocação, só leitura de campos + draw
    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        // 1. Calculos leves em variáveis locais primitivas
        final float w = getWidth();
        final float h = getHeight();
        barRect.set(0, 0, w, h);

        // 2. Draw calls — reutiliza hs[], barRect, glassPaint
        drawGlass(canvas);
        drawSheet(canvas);
        drawHairline(canvas);
    }

    // Métodos privados de draw — um por camada visual
    private void drawGlass(Canvas canvas) { ... }
    private void drawSheet(Canvas canvas) { ... }
    private void drawHairline(Canvas canvas) { ... }

    // Helpers puros (sem side effects) — static se possível
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
```

### Regras de nomeação
| Tipo | Convenção | Exemplo |
|------|-----------|---------|
| Classe/Interface | PascalCase | `DynamicBarView`, `DynamicBarController` |
| Método público | camelCase verbo | `setMode()`, `updateClock()`, `rebuildTexts()` |
| Campo mutável (instance) | `m` + PascalCase | `mCurrentMode`, `mSheetProgress` |
| Campo final (constante) | `UPPER_SNAKE_CASE` | `MODE_VOLUME`, `DEFAULT_RADIUS` |
| Campo final (objeto) | camelCase | `glassPaint`, `barRect`, `hs` |
| Parâmetro/local | camelCase | `canvas`, `progress`, `w` |
| Constante de classe | `static final UPPER_SNAKE` | `static final int ANIM_DURATION = 520;` |

### Comentários — só onde **não óbvio**
```java
// BOM: explica POR QUÊ (trade-off, bug workaround, spec)
/** hairline reset instantâneo ao diminuir — evita varredura reversa (500ms) igual ao CSS transition:none */
if (r < lastR) hairP.set(r);

// RUIM: explica O QUÊ (código já diz)
// set hairline progress to r
hairP.set(r);
```

---

## 🔧 Padrões específicos do projeto

### 1. Zero alocação no caminho quente (Android Vitals: "Eliminate allocations in draw")
```java
// ❌ ERRADO — aloca array a cada frame (trigger GC a cada 16ms)
float[] hs = {5f, 8f, 11f, 14f};

// ✅ CORRETO — campo final reutilizado, primitivos no stack
private final float[] hs = new float[4];
@Override protected void onDraw(Canvas c) {
    hs[0] = 5f; hs[1] = 8f; hs[2] = 11f; hs[3] = 14f;
    // ...
}
```

### 2. API 19 guards + degradação graciosa
```java
// ❌ ERRADO — API 21+ (crash no KitKat)
paint.setLetterSpacing(-0.01f);

// ✅ CORRETO — guard + fallback
if (Build.VERSION.SDK_INT >= 21) {
    paint.setLetterSpacing(-0.01f);
}
// API 19: degrada graciosamente (sem letter-spacing)
```

### 3. D-pad navigation — **a única forma confiável no KitKat** (Android TV docs)
```xml
<!-- layout XML: nextFocus* É OBRIGATÓRIO — focusSearch não navega no KitKat sem isso -->
<View
    android:id="@+id/volumeChip"
    android:nextFocusRight="@+id/muteChip"
    android:nextFocusLeft="@+id/sourceChip"
    android:focusable="true" />
```

```java
// Código: focusSearch + requestFocus (NÃO dispatchKeyEvent sintético — não funciona no KitKat)
@Override
public boolean onKeyDown(int keyCode, KeyEvent event) {
    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
        View next = focusSearch(View.FOCUS_RIGHT);
        if (next != null) return next.requestFocus();
    }
    return super.onKeyDown(keyCode, event);
}
```

**Focus order rules (TV):**
- Ordem lógica: esquerda→direita, cima→baixo
- `nextFocusDown/Up/Left/Right` em **todos** elementos focáveis
- Container **nunca** `focusable="true"` se ocupar tela cheia (rouba foco dos filhos)

### 4. Realtek middleware — wrapper defensivo (sobrevive a OEM changes)
```java
// SEMPRE verifique se a classe existe antes de usar
private static boolean hasTvManager() {
    try { Class.forName("com.realtek.TvManager"); return true; }
    catch (ClassNotFoundException e) { return false; }
}

// Uso: try/catch + log WARN (não crash)
if (hasTvManager()) {
    try { TvManager.getInstance().setSource(sourceId); }
    catch (Throwable t) { Log.w(TAG, "TvManager falhou", t); }
}
```

### 5. Conscrypt TLS 1.2 (KitKat nativo não negocia TLS 1.2+)
```java
// Em Application.onCreate() ou static init — ANTES de qualquer HTTPS
Security.insertProviderAt(Conscrypt.newProvider(), 1);
// OkHttp/URLConnection usam automaticamente
```

### 6. Bitmap & Drawable — recicle, não vaze (Android Memory: "Bitmap recycling")
```java
// ❌ ERRADO — vaza bitmap nativo
Bitmap b = BitmapFactory.decodeResource(res, R.drawable.wallpaper);

// ✅ CORRETO — inBitmap (API 19+) + recycle no ciclo de vida
BitmapFactory.Options opts = new BitmapFactory.Options();
opts.inMutable = true;
opts.inBitmap = reusableBitmap; // reusa buffer nativo
Bitmap b = BitmapFactory.decodeResource(res, R.drawable.wallpaper, opts);

// No onDetachedFromWindow / destroy:
if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
```

### 7. Handler/Thread — removeCallbacks no ciclo correto (evita leaks)
```java
private final Handler mHandler = new Handler(Looper.getMainLooper());
private final Runnable mTick = this::updateClock;

@Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    mHandler.post(mTick);
}

@Override protected void onDetachedFromWindow() {
    mHandler.removeCallbacks(mTick); // SEMPRE
    super.onDetachedFromWindow();
}
```

---

## ⚡ Otimizações de performance (Android Vitals + KitKat TV)

### Rendering 60fps (16ms/frame) — Choreographer
| Técnica | Por quê | Como |
|---------|---------|------|
| **Zero alocação em onDraw** | GC pause = frame drop | Paint/Path/Shader/Matrix/RectF/float[] `final` no ctor |
| **Primitivos locais** | Stack allocation é free | `final float w = getWidth();` não aloca |
| **Reutilize RectF/Path** | `new RectF()` = 48 bytes + GC | `barRect.set(...)` em campo final |
| **Evite `drawText` repetido** | Layout de texto é caro | `StaticLayout` cacheado ou `drawText` em loop simples |
| **`invalidate()` → `postInvalidateOnAnimation()`** | Sync com Choreographer (API 16+) | Evita frames intermediários |
| **`setWillNotDraw(false)` só se necessário** | View padrão não desenha | Override `onDraw` já implica draw |

### Memória ~512MB (Low Memory Killer prioriza apps grandes)
| Técnica | Impacto |
|---------|---------|
| **`inBitmap` + `inMutable`** | Reusa buffer nativo de bitmap (evita OOM) |
| **`LruCache` para drawables/bitmaps** | Cache LRU com `sizeOf()` em KB |
| **`Context.getApplicationContext()`** | Nunca segure `Activity`/`View` estático |
| **`WeakReference` para listeners** | Evita leak se holder morrer antes |
| **`onTrimMemory(TRIM_MEMORY_UI_HIDDEN)`** | Libera caches quando UI escondida |
| **Evite `Enum` — use `IntDef`/`StringDef`** | Enum = classe + objetos; IntDef = int puro |

### TV/Leanback UX (Android TV Design Guidelines)
| Regra | Implementação |
|-------|---------------|
| **Focus visible sempre** | `state_focused` no selector + `android:focusable="true"` |
| **Overscan seguro (64dp/10%)** | Conteúdo crítico dentro de `safeArea` (margin 64dp) |
| **Text size mínimo 12sp (32px @ 10ft)** | `sp` escala; teste em 1280×720 |
| **Contraste 4.5:1 mínimo** | Background escuro + texto branco + outline preto |
| **Animação 200-500ms** | `cubic-bezier(.32,.72,0,1)` — não linear |
| **Som de feedback em navegação** | `SoundPool` pré-carregado, `play()` em `onKeyDown` |

---

## 🧪 Testes — evidência obrigatória

| Tipo | Comando | Evidência esperada |
|------|---------|-------------------|
| Build | `tools/dev/build.sh` | `BUILD SUCCESSFUL` + SHA-256 do APK |
| Install | `tools/dev/build.sh install` | `Success` + `lastUpdateTime` |
| Logs | `tools/dev/tv.sh logs` | 0 FATAL / 0 ANR + tags app |
| UI/Foco | `adb shell uiautomator dump /sdcard/ui.xml` | `focused="true"` no elemento certo |
| Navegação | `tools/dev/tv.sh key 20 20 23` | Foco move ↓↓OK sem travar |
| Screenshot | `tools/dev/tv.sh shot` | PNG em `output/captures/<tema>-<DATA>/` |
| GPU Profile | `adb shell dumpsys gfxinfo <pkg>` | 0 frames > 16ms (ou < 5%) |
| Memory | `adb shell dumpsys meminfo <pkg>` | PSS < 100MB, sem leaks |

**Formato de reporte (agente `tester`):**
```
PASS — Build release — SHA-256: a1b2c3d4...
PASS — Install — lastUpdateTime=2026-12-03 15:30:12
PASS — Logs — 0 FATAL, 0 ANR, tags: DynamicBar, MainActivity
PASS — UI dump — bounds=[100,200][300,400] focused="true" text="Volume"
PASS — Navegação — ↓↓OK moveu foco Volume→Mute→OK
PASS — Screenshot — output/captures/dynamicbar-20261203/shot.png
PASS — GPU — 0 jank frames (16ms budget)
PASS — Memory — PSS 42MB, 0 leaked
RESUMO: 8 PASS, 0 FAIL, 0 BLOCKED
```

---

## 📋 Checklist de PR (agente verifica antes de dizer "feito")

```markdown
## Código
[ ] Leitura completa dos arquivos tocados (não só diff)
[ ] Mudança mínima + coerente com estilo existente
[ ] Zero alocação em onDraw/onLayout (Paint/Path/Shader final no ctor)
[ ] API 19: zero chamadas >19 sem guard / lint NewApi passa
[ ] D-pad: nextFocus* no XML + focusSearch no código
[ ] Realtek: wrappers defensivos, try/catch, logs de falha
[ ] Memória: bitmap recycle/inBitmap, Context não estático, Handler removeCallbacks
[ ] Primitivos locais em onDraw (zero new Object)

## Evidência
[ ] tools/dev/build.sh → BUILD SUCCESSFUL + SHA-256
[ ] tools/dev/build.sh install → Success
[ ] tools/dev/tv.sh logs → 0 FATAL/ANR
[ ] uiautomator dump → focused="true" onde esperado
[ ] Navegação D-pad testada
[ ] Screenshot salvo em output/captures/<tema>-<AAAAMMDD>/
[ ] dumpsys gfxinfo → 0 jank
[ ] dumpsys meminfo → PSS OK, sem leaks

## Documentação (via agente docs)
[ ] docs/AI_HANDOFF.md atualizado (formato padrão)
[ ] docs/AI_DECISIONS.md se decisão técnica
[ ] docs/AI_TEST_RESULTS.md com PASS/FAIL/BLOCKED + evidência
[ ] Inclui: commit hash, branch, APK version, SHA-256, device state
```

---

## 🚫 Anti-patterns proibidos

| Anti-pattern | Correção |
|--------------|----------|
| `new Object()` em `onDraw`/`onLayout` | Campo `final` no construtor + reutilização |
| `dispatchKeyEvent` sintético para navegação | `android:nextFocus*` + `focusSearch` |
| Container full-screen `focusable="true"` | Remove `focusable`; filhos navegam |
| `AudioManager.isStreamMute()` | `getStreamVolume(STREAM_MUSIC) == 0` |
| `adb exec-out screencap` | `adb shell screencap -p /sdcard/x.png` + `pull` |
| `git commit` / `push` automático | Prepara diff → propõe mensagem → usuário aplica |
| Editar `AI_HANDOFF.md` direto | Spawn agente `docs` |
| Dizer "funciona" sem evidência | `tester` + `vision` + `docs` obrigatórios |
| `Enum` em hot path | `@IntDef` / `@StringDef` + `int`/`String` |
| `SimpleDateFormat` em onDraw | Cache `SimpleDateFormat` + `StringBuilder` fora do draw |

---

## 🎨 Originalidade do projeto — preservar

1. **Glass & Aurora 2.0** — visual próprio (vidro .52/.76, rim .28/.04@36%, acento gold)
2. **Dynamic Bar tokens** — 396/468/28dp, rad 36, easing cubic-bezier(.32,.72,0,1)
3. **12 modos** — volume, wifi, source, weather, music, news, clock, gaming, transfer, mute, remote, nowifi
4. **Hairline progress** — reset instantâneo ao diminuir, 500ms linear ao aumentar
5. **Shimmer 3×** — só REMOTE/TRANSFER, clip arredondado, 2.2s × 3
6. **Backdrop** — pré-blur 320×180, sigma escalado, saturate 1.7, fallback #1B1E26
6. **D-pad first** — zero touch/hover/pointer; TV é controlada por controle remoto
7. **API 19 como feature** — CubicBezier próprio, sem Animator, sem RenderEffect

---

## 📚 Referências (Android Developers)

- **Rendering:** https://developer.android.com/topic/performance/rendering
- **Memory:** https://developer.android.com/topic/performance/memory
- **TV UX:** https://developer.android.com/tv/ux
- **TV Navigation:** https://developer.android.com/develop/ui/views/tv/navigation
- **Vitals:** https://developer.android.com/topic/performance/vitals
- **Bitmap optimization:** https://developer.android.com/topic/performance/memory#bitmaps

---

> **Resumo para agentes:** Código limpo, minimalista, testado no device real, documentado, **compatível API 19**, **D-pad first**, **Realtek preservado**, **visual Glass & Aurora intacto**, **60fps garantido**, **memória controlada**.