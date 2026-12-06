package com.philco.ultra777.home.ime;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * [IME-QWERTY-01] Teclado QWERTY pt-BR desenhado em Canvas (estilo da casa:
 * vidro + borda aurora, zero XML, zero bitmaps). Substitui o LatinIME do
 * firmware, inadequado para controle remoto/idosos:
 *
 *  - navegação por D-pad com seleção própria (a Home roteia as teclas — o
 *    comportamento padrão do framework move o cursor do texto em vez de
 *    navegar o teclado); OK pressiona; segurar OK no ⌫ repete o apagamento;
 *  - toque também funciona (air mouse), mesmo pipeline da seleção;
 *  - dead keys ´ ^ ~ para acentos (´+a → á), ç na segunda fileira;
 *  - página 123/abc; auto-capitalização de início de frase (controlada pelo
 *    EditorInfo e pelo que o próprio teclado commita);
 *  - postInvalidate em vez de ValueAnimator (o framework zera animadores
 *    nesta TV — ver AGENTS.md); feedback visual de tecla via flash curto.
 */
final class QwertyKeyboardView extends View {

    /** Ações que só o serviço pode executar (InputConnection vive lá). */
    interface Host {
        void onCommitText(String text);
        void onDeleteBackspace();
        void onEditorAction();
    }

    private static final int PAGE_LETTERS = 0, PAGE_SYMBOLS = 1;
    private static final java.util.Locale PT_BR = new java.util.Locale("pt", "BR");

    private static final int TYPE_CHAR = 0, TYPE_SHIFT = 1, TYPE_PAGE = 2,
            TYPE_BACKSPACE = 3, TYPE_SPACE = 4, TYPE_ENTER = 5, TYPE_ACCENT = 6;

    /** Tecla: rótulo desenhado, texto commitado (null = ação) e peso na linha. */
    private static final class Key {
        final String label;
        final String commit;
        final int type;
        final float weight;
        Key(String label, String commit, int type, float weight) {
            this.label = label;
            this.commit = commit;
            this.type = type;
            this.weight = weight;
        }
    }

    private static final Key[][] PAGE_ABC = {
        row("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        row("a", "s", "d", "f", "g", "h", "j", "k", "l", "ç"),
        { new Key("▲", null, TYPE_SHIFT, 1.5f),
          new Key("z", "z", TYPE_CHAR, 1f), new Key("x", "x", TYPE_CHAR, 1f),
          new Key("c", "c", TYPE_CHAR, 1f), new Key("v", "v", TYPE_CHAR, 1f),
          new Key("b", "b", TYPE_CHAR, 1f), new Key("n", "n", TYPE_CHAR, 1f),
          new Key("m", "m", TYPE_CHAR, 1f),
          new Key(",", ",", TYPE_CHAR, 1f),
          new Key("DEL", null, TYPE_BACKSPACE, 1.5f) },
        { new Key("123", null, TYPE_PAGE, 1.5f),
          new Key("´", "´", TYPE_ACCENT, 1.5f),
          new Key("espaço", " ", TYPE_SPACE, 5f),
          new Key(".", ".", TYPE_CHAR, 1.5f),
          new Key("OK", null, TYPE_ENTER, 3.5f) },
    };

    private static final Key[][] PAGE_123 = {
        row("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        row("@", "#", "$", "%", "&", "*", "+", "-", "=", ":"),
        row("(", ")", "\"", "'", "!", "?", ";", ".", ",", "_"),
        { new Key("ABC", null, TYPE_PAGE, 1.5f),
          new Key("^", "^", TYPE_ACCENT, 1.5f),
          new Key("espaço", " ", TYPE_SPACE, 5f),
          new Key("~", "~", TYPE_ACCENT, 1.5f),
          new Key("OK", null, TYPE_ENTER, 3.5f) },
    };

    private static Key[] row(String... letters) {
        Key[] keys = new Key[letters.length];
        for (int i = 0; i < letters.length; i++) {
            keys[i] = new Key(letters[i], letters[i], TYPE_CHAR, 1f);
        }
        return keys;
    }

    private final Host host;

    private final Paint panelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint panelStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private int page = PAGE_LETTERS;
    private int selRow, selCol;
    private boolean shiftOn;
    private char pendingAccent;
    private boolean pressed;

    /** Flash de tecla pressionada (sem ValueAnimator: postInvalidate curto). */
    private long flashUntil;

    /** Repetição do backspace enquanto OK está seguro. */
    private final Runnable backspaceRepeat = new Runnable() {
        @Override public void run() {
            if (pressed && selectedKey() != null && selectedKey().type == TYPE_BACKSPACE) {
                host.onDeleteBackspace();
                postDelayed(this, 80L);
            }
        }
    };

    QwertyKeyboardView(Context context, Host host) {
        super(context);
        this.host = host;
        setFocusable(true);
        setFocusableInTouchMode(true);

        int[] glass = {0xF2522E44, 0xF2262B33, 0xF2203C40};
        panelPaint.setShader(new LinearGradient(0, 0, 0, 1, glass, null, Shader.TileMode.CLAMP));
        panelStroke.setStyle(Paint.Style.STROKE);
        panelStroke.setStrokeWidth(dp(1));
        keyFill.setStyle(Paint.Style.FILL);
        keyStroke.setStyle(Paint.Style.STROKE);
        labelPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        smallPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
    }

    /** Estado inicial por tipo de campo: números abrem na página 123. */
    void resetFor(android.view.inputmethod.EditorInfo info) {
        pendingAccent = 0;
        pressed = false;
        removeCallbacks(backspaceRepeat);
        boolean numeric = info != null
                && (info.inputType & android.text.InputType.TYPE_MASK_CLASS) != android.text.InputType.TYPE_CLASS_TEXT;
        page = numeric ? PAGE_SYMBOLS : PAGE_LETTERS;
        int caps = info == null ? 0 : (info.inputType & (android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        shiftOn = caps != 0;
        clampSelection();
        invalidate();
    }

    // ---- Teclado físico/D-pad (o serviço e o próprio view roteiam aqui) ----

    boolean handleKeyDown(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: move(-1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: move(1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP: move(0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: move(0, 1); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                pressSelected();
                return true;
            case KeyEvent.KEYCODE_DEL:
                host.onDeleteBackspace();
                return true;
            default:
                return false;
        }
    }

    boolean handleKeyUp(int keyCode) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            releasePress();
            return true;
        }
        return false;
    }

    private void move(int dc, int dr) {
        Key[][] keys = rows();
        int row = Math.max(0, Math.min(keys.length - 1, selRow + dr));
        selRow = row;
        selCol = Math.max(0, Math.min(keys[row].length - 1, selCol + dc));
        // ↑↓ mantém a coluna quando possível; clamp evita coluna inexistente.
        if (dr != 0) selCol = Math.min(selCol, keys[row].length - 1);
        invalidate();
    }

    private void pressSelected() {
        Key key = selectedKey();
        if (key == null) return;
        pressed = true;
        flashUntil = android.os.SystemClock.uptimeMillis() + 140L;
        activate(key);
        if (key.type == TYPE_BACKSPACE) {
            postDelayed(backspaceRepeat, 450L); // primeiro repeat após 450 ms
        }
        invalidate();
    }

    private void releasePress() {
        pressed = false;
        removeCallbacks(backspaceRepeat);
        invalidate();
    }

    private void activate(Key key) {
        switch (key.type) {
            case TYPE_CHAR: {
                String text = key.commit;
                if (pendingAccent != 0) {
                    String composed = compose(pendingAccent, text.charAt(0));
                    text = composed != null ? composed : String.valueOf(pendingAccent) + text;
                    pendingAccent = 0;
                } else if (shiftOn && text.length() == 1) {
                    text = text.toUpperCase(PT_BR);
                }
                host.onCommitText(text);
                // Auto-capitalização: fim de frase religa o shift; letra baixa desliga.
                shiftOn = isSentenceEnd(text);
                break;
            }
            case TYPE_ACCENT:
                pendingAccent = key.commit.charAt(0);
                break;
            case TYPE_SHIFT:
                shiftOn = !shiftOn;
                break;
            case TYPE_PAGE:
                page = page == PAGE_LETTERS ? PAGE_SYMBOLS : PAGE_LETTERS;
                pendingAccent = 0;
                clampSelection();
                break;
            case TYPE_BACKSPACE:
                host.onDeleteBackspace();
                break;
            case TYPE_SPACE:
                host.onCommitText(" ");
                shiftOn = false;
                break;
            case TYPE_ENTER:
                host.onEditorAction();
                break;
            default:
                break;
        }
    }

    private static boolean isSentenceEnd(String text) {
        return text.endsWith(".") || text.endsWith("!") || text.endsWith("?")
                || text.endsWith("\n") || text.trim().length() == 0;
    }

    /** Dead key: acento + vogal/consoante suportada → caractere composto. */
    private static String compose(char accent, char letter) {
        switch (accent) {
            case '´':
                switch (letter) {
                    case 'a': return "á"; case 'e': return "é"; case 'i': return "í";
                    case 'o': return "ó"; case 'u': return "ú";
                    case 'A': return "Á"; case 'E': return "É"; case 'I': return "Í";
                    case 'O': return "Ó"; case 'U': return "Ú";
                }
                break;
            case '^':
                switch (letter) {
                    case 'a': return "â"; case 'e': return "ê"; case 'o': return "ô";
                    case 'A': return "Â"; case 'E': return "Ê"; case 'O': return "Ô";
                }
                break;
            case '~':
                switch (letter) {
                    case 'a': return "ã"; case 'o': return "õ";
                    case 'A': return "Ã"; case 'O': return "Õ";
                }
                break;
            default:
                break;
        }
        return null;
    }

    private Key[][] rows() { return page == PAGE_LETTERS ? PAGE_ABC : PAGE_123; }

    private Key selectedKey() {
        Key[][] keys = rows();
        if (selRow < 0 || selRow >= keys.length) return null;
        Key[] rowKeys = keys[selRow];
        if (selCol < 0 || selCol >= rowKeys.length) return null;
        return rowKeys[selCol];
    }

    private void clampSelection() {
        Key[][] keys = rows();
        selRow = Math.max(0, Math.min(keys.length - 1, selRow));
        selCol = Math.max(0, Math.min(keys[selRow].length - 1, selCol));
    }

    // ---- Toque (air mouse): mesmo caminho da seleção ----

    @Override public boolean onTouchEvent(MotionEvent event) {
        Key[][] keys = rows();
        int[] hit = keyAt(event.getX(), event.getY());
        if (hit == null) return false;
        selRow = hit[0];
        selCol = hit[1];
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            pressed = true;
            flashUntil = android.os.SystemClock.uptimeMillis() + 140L;
            invalidate();
            return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            activate(keys[selRow][selCol]);
            pressed = false;
            invalidate();
            return true;
        }
        invalidate();
        return true;
    }

    private int[] keyAt(float x, float y) {
        Key[][] keys = rows();
        float top = dp(10);
        for (int r = 0; r < keys.length; r++) {
            float bottom = top + dp(46);
            if (y < top || y > bottom) { top = bottom + dp(6); continue; }
            float left = dp(10);
            float totalWeight = totalWeight(keys[r]);
            for (int c = 0; c < keys[r].length; c++) {
                float kw = keyWidth(keys[r].length, totalWeight, keys[r][c].weight);
                if (x >= left && x <= left + kw) return new int[]{r, c};
                left += kw + dp(6);
            }
            return null;
        }
        return null;
    }

    // ---- Desenho ----

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = dp(10) + 4 * dp(46) + 3 * dp(6) + dp(8);
        setMeasuredDimension(getDefaultSize(getSuggestedMinimumWidth(), widthMeasureSpec), height);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        int[] glass = {0xF2522E44, 0xF2262B33, 0xF2203C40};
        panelPaint.setShader(new LinearGradient(0, 0, w, h, glass, null, Shader.TileMode.CLAMP));
        panelStroke.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{0x88FF5FA8, 0x8800E5FF}, null, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        rect.set(dp(6), 0, w - dp(6), h - dp(2));
        canvas.drawRoundRect(rect, dp(14), dp(14), panelPaint);
        canvas.drawRoundRect(rect, dp(14), dp(14), panelStroke);

        Key[][] keys = rows();
        float top = dp(10);
        boolean flash = android.os.SystemClock.uptimeMillis() < flashUntil;
        for (int r = 0; r < keys.length; r++) {
            float left = dp(10);
            float totalWeight = totalWeight(keys[r]);
            for (int c = 0; c < keys[r].length; c++) {
                Key key = keys[r][c];
                float kw = keyWidth(keys[r].length, totalWeight, key.weight);
                boolean selected = r == selRow && c == selCol;
                rect.set(left, top, left + kw, top + dp(46));

                keyFill.setColor(0x00000000);
                keyStroke.setStrokeWidth(0);
                if (key.type == TYPE_ENTER) {
                    keyFill.setColor(selected ? 0x3300E5FF : 0x1E00E5FF);
                } else if (key.type == TYPE_BACKSPACE) {
                    keyFill.setColor(selected ? 0x33FF5FA8 : 0x22FF5FA8);
                } else if (key.type == TYPE_SHIFT || key.type == TYPE_PAGE
                        || key.type == TYPE_ACCENT) {
                    keyFill.setColor(selected ? 0x38FFFFFF : 0x24FFFFFF);
                } else {
                    keyFill.setColor(selected ? 0x2EFFFFFF : 0x16FFFFFF);
                }
                if (selected && pressed && flash) keyFill.setColor(0x46FFFFFF);
                canvas.drawRoundRect(rect, dp(9), dp(9), keyFill);

                if (selected) {
                    keyStroke.setStrokeWidth(dp(1.5f));
                    keyStroke.setColor(pendingAccent != 0 && key.type == TYPE_ACCENT
                            ? 0xFFFFD98E : 0xDDFFFFFF);
                    canvas.drawRoundRect(rect, dp(9), dp(9), keyStroke);
                } else if (pendingAccent != 0 && key.type == TYPE_ACCENT) {
                    // Acento aguardando vogal: realce âmbar na própria tecla.
                    keyStroke.setStrokeWidth(dp(1.5f));
                    keyStroke.setColor(0x99FFD98E);
                    canvas.drawRoundRect(rect, dp(9), dp(9), keyStroke);
                }

                float cx = rect.centerX(), cy = rect.centerY();
                if (key.type == TYPE_SPACE) {
                    smallPaint.setColor(0x8EC9D3E0);
                    smallPaint.setTextSize(dp(11));
                    canvas.drawText(key.label, cx, cy + dp(4), smallPaint);
                } else if (key.type == TYPE_ENTER) {
                    labelPaint.setColor(0xFF7FE8F2);
                    labelPaint.setTextSize(dp(15));
                    labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                    canvas.drawText(key.label, cx, cy + dp(5), labelPaint);
                    labelPaint.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                } else if (key.type == TYPE_SHIFT) {
                    smallPaint.setColor(shiftOn ? 0xFFFFD98E : 0xFFC9D3E0);
                    smallPaint.setTextSize(dp(16));
                    canvas.drawText(key.label, cx, cy + dp(6), smallPaint);
                } else if (key.type == TYPE_PAGE || key.type == TYPE_BACKSPACE) {
                    smallPaint.setColor(0xFFC9D3E0);
                    smallPaint.setTextSize(dp(13));
                    canvas.drawText(key.label, cx, cy + dp(5), smallPaint);
                } else {
                    labelPaint.setColor(pendingAccent != 0 && key.type == TYPE_ACCENT
                            ? 0xFFFFD98E : 0xFFF5F7FB);
                    labelPaint.setTextSize(dp(17));
                    canvas.drawText(key.label, cx, cy + dp(6), labelPaint);
                }
                left += kw + dp(6);
            }
            top += dp(46) + dp(6);
        }

        if (pendingAccent != 0) {
            smallPaint.setColor(0xFFFFD98E);
            smallPaint.setTextSize(dp(11));
            canvas.drawText("acento " + pendingAccent + " + vogal", w - dp(16),
                    dp(16), smallPaint);
        }
    }

    private static float totalWeight(Key[] row) {
        float total = 0;
        for (Key key : row) total += key.weight;
        return total;
    }

    private float keyWidth(int count, float totalWeight, float weight) {
        float avail = getWidth() - 2 * dp(10) - (count - 1) * dp(6);
        return avail * weight / totalWeight;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
