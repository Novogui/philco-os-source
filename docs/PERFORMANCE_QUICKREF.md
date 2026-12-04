# Performance Quick Reference — PhilcoOS Ultra 777 (KitKat TV)

> **Meta:** 60fps (16ms/frame) no RTD298X ~512MB — **zero jank, zero OOM**

---

## ⚡ onDraw — ZERO ALOCAÇÃO (regra #1)

```java
// ✅ CERTO — campos final reutilizados
private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
private final RectF rect = new RectF();
private final float[] tmp = new float[4];

@Override protected void onDraw(Canvas c) {
    rect.set(0, 0, getWidth(), getHeight());  // muta, não aloca
    tmp[0] = 1f; tmp[1] = 2f;                 // primitivos no stack
    c.drawRect(rect, paint);
}

// ❌ ERRADO — aloca a cada frame (GC pause = jank)
Paint p = new Paint();
RectF r = new RectF();
float[] f = {1f, 2f};
```

**Checklist onDraw:**
- [ ] Zero `new` (Object, Array, String, Wrapper)
- [ ] Zero `String.format`, `StringBuilder` (cache fora)
- [ ] Zero `SimpleDateFormat`, `Date`, `Calendar`
- [ ] Zero `Math.` que cria objeto (use primitivos)
- [ ] Paint/Path/Shader/Matrix/RectF/float[] → `final` no construtor

---

## 🎯 D-pad Navigation — KitKat TV (a única forma que funciona)

```xml
<!-- XML: nextFocus* OBRIGATÓRIO em TODOS focáveis -->
<View
    android:id="@+id/volumeChip"
    android:nextFocusRight="@+id/muteChip"
    android:nextFocusLeft="@+id/sourceChip"
    android:nextFocusUp="@+id/dockRow"
    android:nextFocusDown="@+id/sheetRow"
    android:focusable="true" />
```

```java
// Java: focusSearch + requestFocus (NÃO dispatchKeyEvent sintético)
@Override public boolean onKeyDown(int keyCode, KeyEvent e) {
    if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
        View next = focusSearch(View.FOCUS_RIGHT);
        return next != null && next.requestFocus();
    }
    return super.onKeyDown(keyCode, e);
}
```

**Regras de ouro:**
- Container full-screen **nunca** `focusable="true"` (rouba foco dos filhos)
- Ordem lógica: esquerda→direita, cima→baixo
- `state_focused` no selector = feedback visual obrigatório
- Overscan seguro: conteúdo crítico dentro de 64dp (10%)

---

## 🧠 Memória ~512MB — Low Memory Killer

| Técnica | Código |
|---------|--------|
| **inBitmap** (API 19+) | `opts.inMutable=true; opts.inBitmap=reusableBitmap;` |
| **LruCache** | `new LruCache<Bitmap>(maxKB) { protected int sizeOf(Bitmap b) { return b.getByteCount()/1024; } }` |
| **ApplicationContext** | `context.getApplicationContext()` — nunca `Activity`/`View` estático |
| **WeakReference** | `new WeakReference<>(listener)` para callbacks |
| **onTrimMemory** | Libera cache em `TRIM_MEMORY_UI_HIDDEN` / `TRIM_MEMORY_RUNNING_LOW` |
| **IntDef/StringDef** | `@IntDef({MODE_VOLUME, MODE_WIFI})` — zero Enum overhead |
| **Bitmap.recycle()** | `if (bmp!=null && !bmp.isRecycled()) bmp.recycle();` em `onDetachedFromWindow` |

---

## 🖼️ Bitmap & Drawable

```java
// Decode otimizado (API 19+)
BitmapFactory.Options opts = new BitmapFactory.Options();
opts.inMutable = true;
opts.inPreferredConfig = Bitmap.Config.RGB_565;  // 2 bytes/px vs 4 (ARGB_8888)
opts.inSampleSize = calculateInSampleSize(opts, targetW, targetH);
Bitmap bmp = BitmapFactory.decodeResource(res, R.drawable.wallpaper, opts);

// Reusa buffer nativo (inBitmap)
if (reusableBitmap != null && reusableBitmap.isMutable()
    && reusableBitmap.getWidth() == bmp.getWidth()
    && reusableBitmap.getHeight() == bmp.getHeight()) {
    opts.inBitmap = reusableBitmap;
}
```

---

## ⏱️ Handler / Thread / Animation

```java
// Handler no main thread — SEMPRE removeCallbacks
private final Handler handler = new Handler(Looper.getMainLooper());
private final Runnable tick = this::updateClock;

@Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    handler.post(tick);  // ou postDelayed(tick, 1000);
}

@Override protected void onDetachedFromWindow() {
    handler.removeCallbacks(tick);  // OBRIGATÓRIO — evita leak
    super.onDetachedFromWindow();
}

// Animação: ValueAnimator (API 11+) — NÃO ObjectAnimator (mais overhead)
// Ou CubicBezier próprio + postInvalidateOnAnimation (API 16+)
```

---

## 🌐 Network / TLS (KitKat)

```java
// Conscrypt = TLS 1.2 no KitKat (nativo não negocia)
Security.insertProviderAt(Conscrypt.newProvider(), 1);  // Application.onCreate()

// OkHttp usa automaticamente — timeout curto para TV
OkHttpClient client = new OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .build();
```

---

## 📊 Evidência de Performance (tester obrigatório)

```bash
# GPU — frames > 16ms (jank)
adb shell dumpsys gfxinfo com.philco.ultra777.home

# Memória — PSS, leaks
adb shell dumpsys meminfo com.philco.ultra777.home

# CPU — hotspots
adb shell dumpsys cpuinfo com.philco.ultra777.home

# UI hierarchy — bounds, focused
adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml
```

**Metas:**
- **Jank frames:** 0 (ou < 5% do total)
- **PSS:** < 100MB (ideal < 60MB)
- **Leaked:** 0 Views, 0 Activities, 0 Contexts
- **CPU:** < 20% média em idle

---

## 🚫 Anti-patterns → STOP

| ❌ Detectou | ✅ Fix Imediato |
|------------|-----------------|
| `new Paint()` em onDraw | `final Paint paint = new Paint();` no ctor |
| `String.format()` em onDraw | Cache `String` fora + `StringBuilder` se dinâmico |
| `dispatchKeyEvent` para navegar | `nextFocus*` XML + `focusSearch` Java |
| `Enum` em hot path | `@IntDef` + `int` |
| `Activity` estático | `getApplicationContext()` |
| `handler.post()` sem remove | `removeCallbacks` em `onDetachedFromWindow` |
| `Bitmap` sem recycle | `recycle()` + `inBitmap` |
| `SimpleDateFormat` em loop | Cache `SimpleDateFormat` + `StringBuilder` |

---

## ✅ Checklist Rápido (antes de PR)

```
[ ] onDraw: zero alocação (Paint/Path/Shader/RectF/float[] final no ctor)
[ ] D-pad: nextFocus* em TODOS focáveis + focusSearch no código
[ ] Memória: inBitmap + LruCache + WeakReference + onTrimMemory
[ ] Bitmap: RGB_565 + inSampleSize + recycle no detach
[ ] Handler: removeCallbacks em onDetachedFromWindow
[ ] TLS: Conscrypt provider registrado
[ ] API 19: zero chamadas >19 sem guard (lint NewApi passa)
[ ] Evidência: gfxinfo 0 jank + meminfo 0 leak + uiautomator focused=true
```

**Qualquer `[ ]` = NÃO → não merge.**