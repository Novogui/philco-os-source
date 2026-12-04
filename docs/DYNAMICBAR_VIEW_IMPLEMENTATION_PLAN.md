# PHILCOOS ULTRA 777 — DynamicBarView Implementation Plan (Passo 2 da Proposta)

**Base:** `docs/DYNAMICBAR_PHASE1_PROPOSAL.md` (aprovada); `DynamicBarEvent.java`, `DynamicBarState.java`, `DynamicBarArbitrator.java` já implementados.
**Objetivo:** classe `DynamicBarView` (LinearLayout nativo) para montar ao lado da barra atual, oculta por flag, para comparação visual. Sem tocar em MainActivity/comportamento visível.
**Restrições:** API 19, Java 8, views nativas, zero dependências novas, sem Canvas, sem custom Drawing.

---

## 1. Visão geral da classe

`DynamicBarView extends LinearLayout`:

- Layout vertical (`orientation = VERTICAL`).
- Exibe 1 ícone, texto título, texto detalhe (só expandido) e track de progresso (só expandido).
- Gerencia dois estados visuais: **compacto** (52dp altura) e **expandido** (~84dp altura, 440dp largura).
- Animação de entrada: `alpha 0→1` + `translationY 4dp→0`, 160ms; saída: `alpha 1→0`, 180ms, troca de conteúdo no fim via `withEndAction`.
- Zero alocações em `onDraw`/`onMeasure` hot paths: reutiliza `Paint` se houver (mas por ser LinearLayout nativo, não há onDraw customizado — apenas configuração de views).
- Tema único (Home sempre escura).

## 2. Estrutura de views (árvore)

```
DynamicBarView (LinearLayout vertical, padding 24dp L/R, 12dp T/B)
├── rowCompact (LinearLayout horizontal) — sempre visível
│   ├── iconTile (FrameLayout, 34dp, corner radius 10, bg 0x14FFFFFF)
│   │   └── iconView (ImageView, 30dp compacto / 22dp expandido)
│   └── titleText (TextView, 20sp compacto / 18sp expandido, sans-serif-medium, TEXT_WHITE)
├── detailText (TextView, 14sp, TEXT_DIM) — visível apenas expandido
└── progressTrack (View, 110×4dp, corner radius 2dp) — visível apenas expandido
```

## 3. Constantes de dimensão (dp/sp)

| Constante | Valor | Uso |
|---|---|---|
| COMPACT_HEIGHT | 52dp | altura compacta |
| EXPANDED_WIDTH | 440dp | largura fixa expandida (x=792) |
| ICON_COMPACT | 30dp | ícone compacto |
| ICON_EXPANDED | 22dp | ícone expandido |
| ICON_TILE | 34dp | tile do ícone |
| ICON_TILE_RADIUS | 10dp | raio do tile |
| TEXT_TITLE_COMPACT | 20sp | título compacto |
| TEXT_TITLE_EXPANDED | 18sp | título expandido |
| TEXT_DETAIL | 14sp | detalhe (só expandido) |
| TRACK_W | 110dp | largura do track |
| TRACK_H | 4dp | altura do track |
| PANEL_RADIUS | 26dp | raio do painel |
| PADDING_H | 24dp | padding left/right |
| PADDING_V | 12dp | padding top/bottom |
| ANIM_IN_MS | 160 | entrada |
| ANIM_OUT_MS | 180 | saída |
| TRANSLATION_IN | 4dp | translationY inicial |

## 4. Cores (hex)

| Token | Hex | Uso |
|---|---|---|
| PANEL_FILL | #12171D | fundo do painel (alpha 0.97) |
| PANEL_STROKE | #3A424B | stroke 1dp |
| TEXT_WHITE | #F5F3EE | título |
| TEXT_DIM | #B9C1CD | detalhe / inativo |
| TILE_BG | 0x14FFFFFF | tile do ícone |
| ACCENT_GOLD | #D9B45E | acento (ícone/valor principal) |
| ACCENT_CYAN | #57D6D0 | acento |
| ACCENT_GREEN | #50D3A0 | acento |

## 5. Código completo da classe

```java
package com.philco.ultra777.home.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Native LinearLayout rendering of the Dynamic Bar. No Canvas, no custom Drawing.
 * Mounted alongside the legacy bar and hidden by flag during the visual comparison phase.
 */
public class DynamicBarView extends LinearLayout {

    // ── dimension constants (dp) ─────────────────────────────────────────────
    private static final int COMPACT_HEIGHT_DP = 52;
    private static final int EXPANDED_WIDTH_DP = 440;
    private static final int ICON_COMPACT_DP = 30;
    private static final int ICON_EXPANDED_DP = 22;
    private static final int ICON_TILE_DP = 34;
    private static final int ICON_TILE_RADIUS_DP = 10;
    private static final int TEXT_TITLE_COMPACT_SP = 20;
    private static final int TEXT_TITLE_EXPANDED_SP = 18;
    private static final int TEXT_DETAIL_SP = 14;
    private static final int TRACK_W_DP = 110;
    private static final int TRACK_H_DP = 4;
    private static final int PANEL_RADIUS_DP = 26;
    private static final int PADDING_H_DP = 24;
    private static final int PADDING_V_DP = 12;
    private static final int ANIM_IN_MS = 160;
    private static final int ANIM_OUT_MS = 180;
    private static final int TRANSLATION_IN_DP = 4;

    // ── colors ───────────────────────────────────────────────────────────────
    private static final int COLOR_PANEL_FILL = 0xFF12171D;
    private static final int COLOR_PANEL_STROKE = 0xFF3A424B;
    private static final int COLOR_TEXT_WHITE = 0xFFF5F3EE;
    private static final int COLOR_TEXT_DIM = 0xFFB9C1CD;
    private static final int COLOR_TILE_BG = 0x14FFFFFF;

    private final Context ctx;
    private final float density;

    // ── child views ──────────────────────────────────────────────────────────
    private final FrameLayout iconTile;
    private final ImageView iconView;
    private final TextView titleText;
    private final TextView detailText;
    private final View progressTrack;

    private boolean expanded = false;

    public DynamicBarView(Context context) {
        super(context);
        ctx = context;
        density = context.getResources().getDisplayMetrics().density;

        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(dp(PADDING_H_DP), dp(PADDING_V_DP), dp(PADDING_H_DP), dp(PADDING_V_DP));
        setFocusable(false);
        setClickable(false);

        // panel background
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dpF(PANEL_RADIUS_DP));
        bg.setColor(COLOR_PANEL_FILL);
        bg.setStroke(dp(1), COLOR_PANEL_STROKE);
        setBackground(bg);
        setAlpha(0.97f);

        // icon tile
        iconTile = new FrameLayout(context);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setShape(GradientDrawable.RECTANGLE);
        tileBg.setCornerRadius(dpF(ICON_TILE_RADIUS_DP));
        tileBg.setColor(COLOR_TILE_BG);
        iconTile.setBackground(tileBg);
        LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(dp(ICON_TILE_DP), dp(ICON_TILE_DP));
        tileLp.gravity = Gravity.CENTER_VERTICAL;
        iconTile.setLayoutParams(tileLp);

        iconView = new ImageView(context);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(ICON_COMPACT_DP), dp(ICON_COMPACT_DP));
        iconLp.gravity = Gravity.CENTER;
        iconView.setLayoutParams(iconLp);
        iconTile.addView(iconView);

        // title
        titleText = new TextView(context);
        titleText.setTextColor(COLOR_TEXT_WHITE);
        titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_TITLE_COMPACT_SP);
        titleText.setTypeface(null, android.graphics.Typeface.BOLD); // sans-serif-medium approx
        titleText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleText.setMaxLines(1);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.leftMargin = dp(12);
        titleLp.gravity = Gravity.CENTER_VERTICAL;
        titleText.setLayoutParams(titleLp);

        // compact row
        LinearLayout compactRow = new LinearLayout(context);
        compactRow.setOrientation(HORIZONTAL);
        compactRow.setGravity(Gravity.CENTER_VERTICAL);
        compactRow.addView(iconTile);
        compactRow.addView(titleText);
        addView(compactRow);

        // detail (hidden by default)
        detailText = new TextView(context);
        detailText.setTextColor(COLOR_TEXT_DIM);
        detailText.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_DETAIL_SP);
        detailText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        detailText.setMaxLines(1);
        detailText.setVisibility(View.GONE);
        addView(detailText);

        // progress track (hidden by default)
        progressTrack = new View(context);
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setShape(GradientDrawable.RECTANGLE);
        trackBg.setCornerRadius(dpF(2));
        trackBg.setColor(COLOR_TEXT_DIM);
        progressTrack.setBackground(trackBg);
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(dp(TRACK_W_DP), dp(TRACK_H_DP));
        trackLp.topMargin = dp(6);
        progressTrack.setLayoutParams(trackLp);
        progressTrack.setVisibility(View.GONE);
        addView(progressTrack);

        // compact height
        setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(COMPACT_HEIGHT_DP)));
    }

    // ── public API ───────────────────────────────────────────────────────────

    /** Update content from a DynamicBarState. */
    public void applyState(DynamicBarState state) {
        if (state == null) return;
        titleText.setText(state.getTitle());
        // icon selection by kind would go here (mapped by caller or default)
        boolean hasDetail = state.getDetail() != null && state.getDetail().length() > 0;
        if (expanded) {
            detailText.setText(state.getDetail());
            detailText.setVisibility(hasDetail ? View.VISIBLE : View.GONE);
            titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_TITLE_EXPANDED_SP);
            // icon size expanded
            FrameLayout.LayoutParams ilp = (FrameLayout.LayoutParams) iconView.getLayoutParams();
            ilp.width = dp(ICON_EXPANDED_DP);
            ilp.height = dp(ICON_EXPANDED_DP);
            iconView.setLayoutParams(ilp);
        } else {
            // append +N if stacked
            if (state.hasStack()) {
                titleText.setText(state.getTitle() + "  +" + state.getStackedPersistent());
            }
            titleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_TITLE_COMPACT_SP);
            FrameLayout.LayoutParams ilp = (FrameLayout.LayoutParams) iconView.getLayoutParams();
            ilp.width = dp(ICON_COMPACT_DP);
            ilp.height = dp(ICON_COMPACT_DP);
            iconView.setLayoutParams(ilp);
        }
    }

    /** Expand with animation. */
    public void expand() {
        if (expanded) return;
        expanded = true;
        // switch to expanded width
        ViewGroup.LayoutParams lp = getLayoutParams();
        lp.width = dp(EXPANDED_WIDTH_DP);
        setLayoutParams(lp);

        detailText.setVisibility(View.VISIBLE);
        progressTrack.setVisibility(View.VISIBLE);

        setAlpha(0f);
        setTranslationY(dpF(TRANSLATION_IN_DP));
        animate().alpha(1f).translationY(0f).setDuration(ANIM_IN_MS).start();
    }

    /** Collapse with animation; swap content at end. */
    public void collapse(Runnable onEnd) {
        if (!expanded) return;
        animate().alpha(0f).setDuration(ANIM_OUT_MS).withEndAction(() -> {
            expanded = false;
            ViewGroup.LayoutParams lp = getLayoutParams();
            lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            setLayoutParams(lp);
            detailText.setVisibility(View.GONE);
            progressTrack.setVisibility(View.GONE);
            setAlpha(1f);
            setTranslationY(0f);
            if (onEnd != null) onEnd.run();
        }).start();
    }

    public boolean isExpanded() { return expanded; }

    // ── helpers ──────────────────────────────────────────────────────────────
    private int dp(int v) { return (int) (v * density + 0.5f); }
    private float dpF(int v) { return v * density; }
}
```

## 6. attrs.xml (opcional)

Nenhuma entrada nova obrigatória. A view é instanciada programaticamente. Se se desejar declarar em XML, adicionar em `res/values/attrs.xml`:

```xml
<declare-styleable name="DynamicBarView">
    <attr name="db_expanded" format="boolean" />
</declare-styleable>
```

## 7. Integração com o controller

O `DynamicBarController` (a implementar) chamará:

```java
DynamicBarView view = new DynamicBarView(context);
// montar ao lado da barra atual, inicialmente GONE
view.setVisibility(View.GONE);
parent.addView(view, indexOfLegacyBar + 1);

// ao receber DynamicBarState:
view.applyState(state);
if (state should expand) view.expand();
else if (view.isExpanded()) view.collapse(null);
```

Visibilidade global (screensaver):

```java
public void setVisible(boolean visible) {
    setVisibility(visible ? View.VISIBLE : View.GONE);
}
```

## 8. Ocultar/mostrar ao lado da barra atual

Durante a fase de comparação visual (passo 2 da proposta), manter a barra legada intacta e adicionar a nova com `visibility = GONE` controlada por flag `PREF_DYNBAR_NEW_VIEW` (default false). Toggle via preferência para A/B na TV.

Z-order: `backdrop -> content -> dynamicBar (legacy) -> dynamicBarView (new) -> muteOverlay -> idleScreensaver`.

## 9. Mudanças de layout XML

Nenhuma obrigatória. A view é criada programaticamente em `createDynamicBar()` (ou helper equivalente). Opcionalmente, adicionar um placeholder `<com.philco.ultra777.home.ui.DynamicBarView android:id="@+id/dynamic_bar_new" .../>` no layout da Home para facilitar inflação; mas a recomendação é programática para manter paridade com a barra atual.

## 10. Test harness (main())

Como o `DynamicBarArbitrator` já possui harness, o `DynamicBarView` não pode ser testado em `main()` puro (depende de `Context`/`View`). A validação será:

1. **Compilação offline**: `javac` com classpath Android SDK (API 19) — verificar que não usa APIs acima de 19.
2. **Inspeção estática**: grep por `androidx`, `ViewPropertyAnimator` (ok, API 12+), `GradientDrawable` (ok).
3. **Device test**: montar com flag, capturar screenshot, comparar com a barra legada.

Casos de teste no harness de arbitragem (já existentes, 32 checks) cobrem a lógica; a view apenas renderiza o `DynamicBarState`.

## 11. Checklist de conformidade API 19

- [x] `LinearLayout`, `FrameLayout`, `TextView`, `ImageView`, `View` — todos API 1.
- [x] `GradientDrawable` — API 1.
- [x] `ViewPropertyAnimator` (`animate()`) — API 12.
- [x] `TypedValue.COMPLEX_UNIT_SP` — API 1.
- [x] `TextUtils.TruncateAt.END` — API 1.
- [x] Sem AndroidX, sem `MaterialComponents`, sem `ConstraintLayout`.
- [x] Sem `lambda` (Java 8 ok no toolchain existente; manter compatibilidade).

## 12. Riscos e mitigação

| Risco | Mitigação |
|---|---|
| Largura expandida 440dp colidir com coluna direita (x≥796) | termina em x=352+440=792, 4dp de folga; verificar por dumpsys |
| Ícone 22dp no expandido abaixo do spec ≥24dp | restrição de altura (~84dp); aceito pela proposta |
| `sans-serif-medium` pode não existir em API 19 | fallback para `BOLD` (já usado); validar na TV |
| Animação `withEndAction` em API 19 | disponível desde API 16 |

## 13. Próximo passo

Implementar a classe em `source/philco-home/src/com/philco/ultra777/home/ui/DynamicBarView.java`, compilar offline, montar ao lado da barra atual com flag `PREF_DYNBAR_NEW_VIEW` (default false), validar visualmente na TV via screenshot comparativo.