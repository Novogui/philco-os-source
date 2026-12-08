package com.philco.dynbar.media;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Painel de equalização do som da TV (PHILCOOS-EQ-01). Presets + 7 bandas + tom,
 * tudo escrito na firmware Realtek na hora (TvTuningProfile). Navegação D-pad com
 * cadeia de foco determinística — mesmo modelo do menu de opções da Música.
 */
final class EqualizerPanel {
    private static final int GOLD = 0xffd9b45e;
    private static final int GOLD_FOCUS = 0xffffd985;
    private static final int WHITE = 0xfff7f3eb;
    private static final int MUTED = 0xffb9b5ad;
    private static final int[] EQ_FREQUENCIES = {100, 500, 1200, 3000, 5000, 10000, 18000};
    private static final String[] BAND_LABELS =
            {"100 Hz", "500 Hz", "1,2 kHz", "3 kHz", "5 kHz", "10 kHz", "18 kHz"};

    private EqualizerPanel() { }

    static void show(final Context host) {
        final int[] bands = TvTuningProfile.readSoundBands(host);
        final int[] state = new int[bands.length];
        System.arraycopy(bands, 0, state, 0, bands.length);

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(host, 16), dp(host, 14), dp(host, 16), dp(host, 12));

        // Cabeçalho no padrão do menu de opções.
        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView glyph = label(host, "≈", 15, GOLD, true);
        glyph.setGravity(Gravity.CENTER);
        GradientDrawable chip = new GradientDrawable();
        chip.setShape(GradientDrawable.OVAL);
        chip.setColor(0x2bd4b365);
        chip.setStroke(dp(host, 1), 0x55d4b365);
        glyph.setBackground(chip);
        header.addView(glyph, new LinearLayout.LayoutParams(dp(host, 28), dp(host, 28)));
        LinearLayout headerText = new LinearLayout(host);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setGravity(Gravity.CENTER_VERTICAL);
        headerText.setPadding(dp(host, 10), 0, 0, 0);
        header.addView(headerText, new LinearLayout.LayoutParams(0, -1, 1f));
        headerText.addView(label(host, "Equalizador de som", 18, WHITE, true),
                new LinearLayout.LayoutParams(-2, dp(host, 24)));
        headerText.addView(label(host, "Caixas da TV · aplica na hora", 11, MUTED, false),
                new LinearLayout.LayoutParams(-2, dp(host, 18)));
        content.addView(header, new LinearLayout.LayoutParams(-1, dp(host, 38)));
        View divider = new View(host);
        divider.setBackgroundColor(0x33d4b365);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(-1, dp(host, 1));
        dividerParams.topMargin = dp(host, 10);
        content.addView(divider, dividerParams);

        final TextView presetValue = label(host, "", 10, GOLD_FOCUS, true);
        final TextView[] bandValues = new TextView[state.length];
        final TextView bassValue = label(host, "", 10, GOLD_FOCUS, true);
        final TextView trebleValue = label(host, "", 10, GOLD_FOCUS, true);

        final AlertDialog[] holder = new AlertDialog[1];

        // Linha de preset: OK gira o preset (fixos + salvos) e aplica tudo de uma vez;
        // segurar OK exclui o preset salvo que estiver em uso.
        LinearLayout presetRow = adjustableRow(host, "Preset",
                "OK troca · segurar OK exclui um preset salvo", presetValue);
        presetRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String current = TvTuningProfile.currentSoundPreset(host);
                String[] ids = TvTuningProfile.allSoundPresetIds(host);
                String next = EqualizerHelpers.nextPresetId(current, ids);
                if (next != null && TvTuningProfile.applySound(host, next)) {
                    int[] fresh = TvTuningProfile.readSoundBands(host);
                    System.arraycopy(fresh, 0, state, 0, Math.min(fresh.length, state.length));
                    refreshAll(host, presetValue, bandValues, bassValue, trebleValue, state);
                }
            }
        });
        presetRow.setLongClickable(true);
        presetRow.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                String current = TvTuningProfile.currentSoundPreset(host);
                if (!EqualizerHelpers.isUserPreset(current)) return false;
                if (!TvTuningProfile.deleteUserPreset(host, current)) return false;
                refreshPresetLabel(host, presetValue);
                return true;
            }
        });
        content.addView(presetRow, rowParams(host));

        // 7 bandas: ←/→ ajusta (com aceleração de repetição), write único na firmware.
        for (int i = 0; i < state.length; i++) {
            final int bandIndex = i;
            TextView value = label(host, "", 10, GOLD_FOCUS, true);
            bandValues[i] = value;
            LinearLayout row = adjustableRow(host, BAND_LABELS[i],
                    "← → ajusta", value);
            row.setOnKeyListener(new View.OnKeyListener() {
                @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                    boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
                    if (EqualizerHelpers.directionFor(keyCode) != 0) {
                        if (down) {
                            int direction = EqualizerHelpers.directionFor(keyCode);
                            int clamped = EqualizerHelpers.adjustValue(state[bandIndex], direction, event.getRepeatCount());
                            if (clamped != state[bandIndex]
                                    && TvTuningProfile.setSoundBand(host, bandIndex, clamped)) {
                                state[bandIndex] = clamped;
                                bandValues[bandIndex].setText(String.valueOf(state[bandIndex]));
                                refreshPresetLabel(host, presetValue);
                            }
                        }
                        return true;
                    }
                    return false;
                }
            });
            content.addView(row, rowParams(host));
        }

        // Bass e Treble: mesmo idioma das bandas.
        LinearLayout bassRow = adjustableRow(host, "Grave (Bass)", "← → ajusta", bassValue);
        bassRow.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                return adjustTone(host, keyCode, event, "setBass", "sound_bass",
                        bassValue, presetValue);
            }
        });
        content.addView(bassRow, rowParams(host));
        LinearLayout trebleRow = adjustableRow(host, "Agudo (Treble)", "← → ajusta", trebleValue);
        trebleRow.setOnKeyListener(new View.OnKeyListener() {
            @Override public boolean onKey(View v, int keyCode, KeyEvent event) {
                return adjustTone(host, keyCode, event, "setTreble", "sound_treble",
                        trebleValue, presetValue);
            }
        });
        content.addView(trebleRow, rowParams(host));

        // AVL: compressão automática de volume da firmware (Realtek setAutoVolume).
        // Nivela diálogo baixo x explosão alta — resolve o que EQ sozinho não resolve.
        final TextView avlValue = label(host,
                TvTuningProfile.readAutoVolume(host) ? "Ligada" : "Desligada", 10, GOLD_FOCUS, true);
        LinearLayout avlRow = adjustableRow(host, "Compressão (AVL)",
                "OK liga/desliga · nivela volume entre diálogo e explosões", avlValue);
        avlRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (TvTuningProfile.setAutoVolume(host, !TvTuningProfile.readAutoVolume(host)))
                    avlValue.setText(TvTuningProfile.readAutoVolume(host) ? "Ligada" : "Desligada");
            }
        });
        content.addView(avlRow, rowParams(host));

        // Salvar: grava o EQ atual como "Meu EQ N" (vira o preset corrente).
        final TextView saveValue = label(host, "—", 10, GOLD_FOCUS, true);
        LinearLayout saveRow = adjustableRow(host, "Salvar EQ atual",
                "OK salva os valores de agora como novo preset", saveValue);
        saveRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String name = TvTuningProfile.saveUserPreset(host);
                if (name != null) {
                    saveValue.setText(name);
                    refreshPresetLabel(host, presetValue);
                }
            }
        });
        content.addView(saveRow, rowParams(host));

        // Fechar.
        TextView close = label(host, "Fechar", 13, GOLD_FOCUS, true);
        close.setId(View.generateViewId());
        close.setGravity(Gravity.CENTER);
        close.setFocusable(true);
        close.setClickable(true);
        close.setContentDescription("Fechar equalizador");
        close.setBackground(roundRect(host, 0x3323262b, 0x66d8b766, dp(host, 14), dp(host, 1)));
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1, dp(host, 40));
        closeParams.topMargin = dp(host, 8);
        content.addView(close, closeParams);
        close.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                close.setBackground(roundRect(host, focused ? 0xffe7cb83 : 0x3323262b,
                        focused ? 0xffffe6a3 : 0x66d8b766, dp(host, 14), dp(host, 1)));
                close.setTextColor(focused ? 0xff211b12 : GOLD_FOCUS);
            }
        });
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });

        // Cadeia de foco determinística: cada linha conhece a vizinha; as pontas
        // entregam ao Fechar e o Fechar devolve para a primeira/última linha.
        LinearLayout all = content;
        View first = presetRow;
        View last = trebleRow;
        View previous = null;
        for (int i = 0; i < all.getChildCount(); i++) {
            View child = all.getChildAt(i);
            if (child == null || child == close || !child.isFocusable()) continue;
            if (child.getId() == View.NO_ID) child.setId(View.generateViewId());
            if (previous != null) previous.setNextFocusDownId(child.getId());
            child.setNextFocusUpId(previous == null ? close.getId() : previous.getId());
            child.setNextFocusDownId(close.getId());
            previous = child;
        }
        if (previous != null) previous.setNextFocusDownId(close.getId());
        first.setNextFocusUpId(close.getId());
        close.setNextFocusUpId(previous == null ? first.getId() : previous.getId());
        close.setNextFocusDownId(first.getId());

        final AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle(null)
                .setView(content)
                .create();
        holder[0] = dialog;
        // PHILCOOS-EQ-02 (UI-003): o painel agora aceita qualquer Context (abre da
        // Home/Preferências sem passar pelo app Música). O registro no sistema de
        // dialogs da MusicActivity (BACK fecha, anti-empilhamento) fica condicional;
        // em outros hosts o AlertDialog usa o BACK nativo.
        if (host instanceof MusicActivity) ((MusicActivity) host).trackDialog(dialog);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(dialogBackground(host));
            dialog.getWindow().setLayout(dp(host, 500), WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
        refreshAll(host, presetValue, bandValues, bassValue, trebleValue, state);
        content.post(new Runnable() {
            @Override public void run() {
                if (presetRow.isFocusable()) presetRow.requestFocus();
            }
        });
    }

    /** Grava bass/treble pela seta e atualiza rótulos; retorna true se consumiu. */
    private static boolean adjustTone(Context host, int keyCode, KeyEvent event,
            String method, String key, TextView value, TextView presetValue) {
        if (host == null || event == null || value == null) return false;
        boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (EqualizerHelpers.directionFor(keyCode) != 0) {
            if (down) {
                try {
                    int current = Integer.parseInt(value.getText().toString());
                    int direction = EqualizerHelpers.directionFor(keyCode);
                    int target = EqualizerHelpers.adjustValue(current, direction, event.getRepeatCount());
                    if (target != current && TvTuningProfile.setSoundFixed(host, method, key, target)) {
                        value.setText(String.valueOf(target));
                        refreshPresetLabel(host, presetValue);
                    }
                } catch (NumberFormatException ignored) { }
            }
            return true;
        }
        return false;
    }

    /** Linha ajustável no estilo das rows do menu de opções. */
    private static LinearLayout adjustableRow(Context host, String title,
            String subtitle, TextView valueView) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(host, 10), 0, dp(host, 12), 0);
        row.setFocusable(true);
        row.setClickable(true);
        row.setContentDescription(title + ". " + subtitle);
        row.setBackground(roundRect(host, 0x2b23272e, 0x22ffffff, dp(host, 14), dp(host, 1)));
        TextView heading = label(host, title, 14, WHITE, true);
        heading.setSingleLine(true);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(0, -2, 1f);
        headingParams.leftMargin = dp(host, 6);
        row.addView(heading, headingParams);
        valueView.setGravity(Gravity.CENTER);
        valueView.setSingleLine(true);
        valueView.setBackground(roundRect(host, 0x2bd4b365, 0x00000000, dp(host, 10), 0));
        row.addView(valueView, new LinearLayout.LayoutParams(dp(host, 64), dp(host, 26)));
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean focused) {
                v.setBackground(roundRect(host, focused ? 0xffe7cb83 : 0x3323262b,
                        focused ? 0xffffe6a3 : 0x44ffffff, dp(host, 14), dp(host, 1)));
                TextView headingView = (TextView) ((LinearLayout) v).getChildAt(0);
                headingView.setTextColor(focused ? 0xff211b12 : WHITE);
                TextView valueView1 = (TextView) ((LinearLayout) v).getChildAt(1);
                valueView1.setTextColor(focused ? 0xff55441f : GOLD_FOCUS);
            }
        });
        return row;
    }

    private static LinearLayout.LayoutParams rowParams(Context host) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(host, 46));
        params.topMargin = dp(host, 5);
        return params;
    }



    private static void refreshAll(Context host, TextView presetValue,
            TextView[] bandValues, TextView bassValue, TextView trebleValue, int[] state) {
        int[] fresh = TvTuningProfile.readSoundBands(host);
        System.arraycopy(fresh, 0, state, 0, Math.min(fresh.length, state.length));
        for (int i = 0; i < bandValues.length && i < state.length; i++)
            bandValues[i].setText(String.valueOf(state[i]));
        bassValue.setText(String.valueOf(
                TvTuningProfile.readSoundTone(host, "getBass", "sound_bass")));
        trebleValue.setText(String.valueOf(
                TvTuningProfile.readSoundTone(host, "getTreble", "sound_treble")));
        refreshPresetLabel(host, presetValue);
    }

    private static void refreshPresetLabel(Context host, TextView presetValue) {
        presetValue.setText(TvTuningProfile.soundPresetName(
                host, TvTuningProfile.currentSoundPreset(host)));
    }

    private static TextView label(Context host, String text, int size,
            int color, boolean bold) {
        TextView view = new TextView(host);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private static GradientDrawable roundRect(Context host, int fill, int stroke,
            int radiusDp, int strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(host, radiusDp));
        drawable.setColor(fill);
        if (strokeDp > 0) drawable.setStroke(dp(host, strokeDp), stroke);
        return drawable;
    }

    private static GradientDrawable dialogBackground(Context host) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {0xf7141720, 0xf720242e});
        drawable.setCornerRadius(dp(host, 16));
        return drawable;
    }

    private static int dp(Context host, int value) {
        return (int) (value * host.getResources().getDisplayMetrics().density + 0.5f);
    }
}
