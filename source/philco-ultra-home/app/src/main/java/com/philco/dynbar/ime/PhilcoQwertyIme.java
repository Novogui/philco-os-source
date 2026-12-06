package com.philco.dynbar.ime;

import android.inputmethodservice.InputMethodService;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

/**
 * [IME-QWERTY-01] Teclado do sistema PhilcoOS — substitui o LatinIME do
 * firmware na TV (o AOSP keyboard é inutilizável no controle remoto: teclas
 * miúdas, sem pt-BR, foco imprevisível). Design: vidro + borda aurora, D-pad
 * navega o teclado (não o cursor), OK pressiona, dead keys de acento.
 *
 * Manifest: service com BIND_INPUT_METHOD + @xml/method. Ativação:
 *   adb shell ime enable com.philco.ultra777.home/.ime.PhilcoQwertyIme
 *   adb shell ime set   com.philco.ultra777.home/.ime.PhilcoQwertyIme
 */
public class PhilcoQwertyIme extends InputMethodService {

    private QwertyKeyboardView keyboard;

    private final QwertyKeyboardView.Host host = new QwertyKeyboardView.Host() {
        @Override public void onCommitText(String text) {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.commitText(text, 1);
        }

        @Override public void onDeleteBackspace() {
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.deleteSurroundingText(1, 0);
        }

        @Override public void onEditorAction() {
            InputConnection ic = getCurrentInputConnection();
            if (ic == null) return;
            EditorInfo info = getCurrentInputEditorInfo();
            int action = info == null ? EditorInfo.IME_ACTION_UNSPECIFIED
                    : (info.actionId != 0 ? info.actionId
                        : info.imeOptions & EditorInfo.IME_MASK_ACTION);
            if (action != EditorInfo.IME_ACTION_UNSPECIFIED && action != EditorInfo.IME_ACTION_NONE) {
                ic.performEditorAction(action);
            } else if (!sendDefaultEditorAction(true)) {
                ic.commitText("\n", 1);
            }
        }
    };

    /**
     * KitKat suprime IME implícito quando o firmware declara teclado físico
     * (o remoto Realtek registra keylayout e o InputMethodService da ROM
     * decide "decide show input" = false). Em TV o teclado virtual é o único;
     * mostrar sempre, implícito ou explícito.
     */
    @Override public boolean onEvaluateInputViewShown() {
        super.onEvaluateInputViewShown();
        return true;
    }

    @Override public View onCreateInputView() {
        keyboard = new QwertyKeyboardView(this, host);
        keyboard.requestFocus();
        return keyboard;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        if (keyboard != null) keyboard.resetFor(info);
    }

    /** D-pad navega o teclado; BACK volta pro handler padrão (fecha). */
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyboard != null && keyboard.handleKeyDown(keyCode)) return true;
        return super.onKeyDown(keyCode, event);
    }

    @Override public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyboard != null && keyboard.handleKeyUp(keyCode)) return true;
        return super.onKeyUp(keyCode, event);
    }
}
