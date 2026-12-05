package com.philco.ultra777.home.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.philco.ultra777.home.util.DesignTokens;

/**
 * [HOME-MENUS-01] Folha integrada à janela para os menus da Home (Central de
 * controle, Mais opções, Aplicativos). Substitui os antigos Dialogs por um
 * overlay na própria janela — o mesmo padrão da folha da Dynamic Bar:
 *
 *  - o foco nunca sai da janela: o D-pad do controle e o sintético do gamepad
 *    funcionam sem o roteamento pickDpadWindow entre janelas de diálogo;
 *  - vidro da paleta Glass & Aurora (DesignTokens), mesmo idioma visual da
 *    barra Aurora (preenchimento escuro, hairline, cantos 24 dp);
 *  - entrada/saída animadas (alpha + translateY, 180 ms como a pill);
 *  - devolve o foco ao originador ao fechar (armadilha do foco, AGENTS.md).
 *
 * Responsabilidades da Home: abrir com o conteúdo da página, fechar no BACK
 * (guard no onKeyDown) e fechar no standby (SCREEN_OFF). O container raiz NUNCA
 * é focável — quem recebe foco é o conteúdo das páginas (AGENTS.md: container
 * focável com filhos focáveis = filhos inalcançáveis).
 */
public final class HomeSheetView extends FrameLayout {

    /** Chamado quando a folha começa a fechar (antes de devolver o foco). */
    public interface OnClosed { void onSheetClosed(); }

    private static final long ANIM_IN_MS = 180L;
    private static final long ANIM_OUT_MS = 140L;

    private final FrameLayout scrim;
    private final LinearLayout panel;
    private final TextView titleView;
    private final FrameLayout body;
    private final TextView footerView;

    private View opener;
    private View anchorView;
    private OnClosed onClosed;
    private boolean open;

    public HomeSheetView(Context context) {
        super(context);
        setVisibility(GONE);
        setClickable(false);
        setFocusable(false);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);

        scrim = new FrameLayout(context);
        scrim.setBackgroundColor(0x8E05080C);
        // Clickable consome toque sem virar alvo de foco (setClickable não altera
        // focusable): sem isso o tap atravessava o scrim e acionava o dock atrás.
        scrim.setClickable(true);
        scrim.setFocusable(false);
        addView(scrim, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(26), dp(18), dp(26), dp(14));
        panel.setClickable(false);
        panel.setFocusable(false);
        panel.setBackgroundDrawable(panelGlass());
        LayoutParams panelParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        addView(panel, panelParams);

        titleView = new TextView(context);
        titleView.setTextColor(DesignTokens.TOKEN_TEXT_WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        titleView.setTypeface(DesignTokens.TYPE_DISPLAY);
        panel.addView(titleView, wrap());

        body = new FrameLayout(context);
        body.setClickable(false);
        body.setFocusable(false);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = dp(6);
        panel.addView(body, bodyParams);

        footerView = new TextView(context);
        footerView.setTextColor(DesignTokens.TOKEN_TEXT_DIM);
        footerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        footerView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        LinearLayout.LayoutParams footerParams = wrap();
        footerParams.topMargin = dp(10);
        panel.addView(footerView, footerParams);
    }

    /** Vista da base do dock (o painel encosta acima dele, como na versão de dialogs). */
    public void setAnchorView(View view) { anchorView = view; }

    public void setOnClosed(OnClosed listener) { onClosed = listener; }

    /** Abre (ou troca de página mantendo a folha viva) com o conteúdo dado. */
    public void open(View content, CharSequence title, CharSequence footer,
                     View firstFocus, View openedFrom) {
        final boolean wasOpen = open;
        if (opener == null) opener = openedFrom;
        positionPanel();
        setVisibility(VISIBLE);
        titleView.setText(title == null ? "" : title);
        footerView.setText(footer == null ? "" : footer);
        body.removeAllViews();
        if (content != null) {
            body.addView(content, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        }
        open = true;
        if (!wasOpen) {
            setAlpha(0f);
            animate().cancel();
            animate().alpha(1f).setDuration(ANIM_IN_MS).start();
            panel.setTranslationY(dp(24));
            panel.animate().cancel();
            panel.animate().translationY(0f).setDuration(ANIM_IN_MS).start();
        }
        // Semeia o foco após o layout da página (armadilha FocusFinder/AGENTS.md).
        post(new Runnable() {
            @Override public void run() {
                if (!open) return;
                if (firstFocus != null && firstFocus.isShown()) {
                    firstFocus.requestFocus();
                } else {
                    seedFocus();
                }
            }
        });
    }

    public void close() { close(true); }

    /**
     * @param restoreFocus devolve o foco ao originador (false quando a tela
     *                     apaga/standby ou a folha fecha para abrir outra janela).
     */
    public void close(final boolean restoreFocus) {
        if (!open) return;
        open = false;
        // [review] Se o foco está DENTRO da folha, devolve-lo mesmo com
        // restoreFocus=false: o onDestroy remove o focused view e sem isso o
        // D-pad real fica morto na janela (review independente, 05/12).
        final boolean focusInside = findFocus() != null;
        // Avisa ANTES de esconder/devolver o foco: a Home usa este gancho para
        // desbloquear o foco dos filhos (o restore abaixo precisa disso).
        if (onClosed != null) onClosed.onSheetClosed();
        animate().cancel();
        animate().alpha(0f).setDuration(ANIM_OUT_MS).setListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator animation) {
                if (open) return; // reaberta durante a saída: não desmontar
                setVisibility(GONE);
                body.removeAllViews();
                setAlpha(1f);
                panel.setTranslationY(0f);
                final View target = opener;
                opener = null;
                if ((restoreFocus || focusInside) && target != null && target.getWindowToken() != null
                        && target.getVisibility() == VISIBLE) {
                    target.requestFocus();
                }
            }
        }).start();
        panel.animate().cancel();
        panel.animate().translationY(dp(24)).setDuration(ANIM_OUT_MS).start();
    }

    public boolean isOpen() { return open; }

    /** Foco atual dentro da folha (null se nenhum conteúdo tem foco). */
    public View sheetFocus() { return open ? findFocus() : null; }

    /** Primeiro alvo focável do conteúdo — semente para re-seed do D-pad sintético. */
    public View defaultFocusView() { return firstFocusable(body); }

    private void seedFocus() {
        if (findFocus() != null) return;
        View target = firstFocusable(body);
        if (target != null) target.requestFocus();
    }

    private static View firstFocusable(ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            if (child.isFocusable()) return child;
            if (child instanceof ViewGroup) {
                View deep = firstFocusable((ViewGroup) child);
                if (deep != null) return deep;
            }
        }
        return null;
    }

    /** Painel ancorado acima do dock (mesmo encaixe do antigo anchorSheetAboveNavibar). */
    private void positionPanel() {
        LayoutParams params = (LayoutParams) panel.getLayoutParams();
        int bottom = dp(70);
        if (anchorView != null) {
            int[] location = new int[2];
            anchorView.getLocationOnScreen(location);
            bottom = Math.max(dp(24),
                    getResources().getDisplayMetrics().heightPixels - location[1] + dp(10));
        }
        params.width = Math.min(dp(880),
                getResources().getDisplayMetrics().widthPixels - dp(32));
        if (params.bottomMargin != bottom) {
            params.bottomMargin = bottom;
            panel.setLayoutParams(params);
        } else {
            panel.setLayoutParams(params); // width pode ter mudado
        }
    }

    private GradientDrawable panelGlass() {
        GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xF7151B26, 0xEF0E131A});
        glass.setCornerRadius(dp(24));
        glass.setStroke(dp(1), DesignTokens.TOKEN_PANEL_STROKE);
        return glass;
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
