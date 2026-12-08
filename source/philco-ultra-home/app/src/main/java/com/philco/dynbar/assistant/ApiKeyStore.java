package com.philco.dynbar.assistant;

public final class ApiKeyStore {

    public static final int MAX_KEY_LENGTH = 512;
    public static final String PREFS_NAME = "philco_assistant";
    public static final String PREF_KEY = "api_key";
    public static final String PREF_MODEL_OK = "model_ok";
    public static final String KEY_FILE_PREFIX = "philco_key";
    public static final String KEY_FILE_SUFFIX = ".txt";

    private ApiKeyStore() { }

    /**
     * Regras de normalização:
     * 1. raw == null → null.
     * 2. Remove BOM inicial (U+FEFF), remove \r\n/\r no fim, aplica trim().
     * 3. Se ficou vazio → null.
     * 4. Se contém '=', corta depois do primeiro '=' e aplica trim() de novo.
     * 5. Se ficou vazio → null.
     * 6. Remove aspas envolventes CASADAS (" ou ') — só se as duas existirem e o conteúdo tiver >= 1 char — depois trim().
     * 7. Se ficou vazio → null.
     * 8. Se contém QUALQUER caractere de whitespace (Character.isWhitespace) → null (chave não tem espaço interno).
     * 9. Se length() > 512 → null.
     * 10. Devolve a string.
     */
    public static String normalizeKeyLine(String raw) {
        if (raw == null) {
            return null;
        }

        // BOM pode vir antes ou depois do espaco inicial: pula o lixo da frente de uma vez.
        int start = 0;
        while (start < raw.length()) {
            char ch = raw.charAt(start);
            if (ch != '\uFEFF' && ch != ' ' && ch != '\t') break;
            start++;
        }
        String s = raw.substring(start).trim();
        if (s.length() == 0) {
            return null;
        }

        int equals = s.indexOf('=');
        if (equals >= 0) {
            s = s.substring(equals + 1).trim();
            if (s.length() == 0) {
                return null;
            }
        }

        if (s.length() >= 2) {
            char first = s.charAt(0);
            char last = s.charAt(s.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                s = s.substring(1, s.length() - 1).trim();
                if (s.length() == 0) {
                    return null;
                }
            }
        }

        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return null;
            }
        }

        if (s.length() > MAX_KEY_LENGTH) {
            return null;
        }
        return s;
    }

    /**
     * content é o texto inteiro do arquivo. Divide em linhas; a primeira
     * linha que normalizeKeyLine normalizar para valor não-nulo é a chave; se nenhuma → null; null → null.
     */
    public static String extractKeyFromFile(String content) {
        if (content == null) {
            return null;
        }
        int start = 0;
        while (true) {
            int newline = content.indexOf('\n', start);
            String line = newline < 0 ? content.substring(start) : content.substring(start, newline);
            String key = normalizeKeyLine(line);
            if (key != null) {
                return key;
            }
            if (newline < 0) {
                return null;
            }
            start = newline + 1;
        }
    }

    /**
     * Arrays paralelos. Devolve o nome com o maior modifiedAt;
     * empate → o de índice MAIOR (último). Se qualquer array for null, vazio, ou os tamanhos divergirem → null.
     */
    public static String pickMostRecentCandidate(String[] fileNames, long[] modifiedAt) {
        if (fileNames == null || modifiedAt == null) {
            return null;
        }
        if (fileNames.length == 0 || modifiedAt.length == 0) {
            return null;
        }
        if (fileNames.length != modifiedAt.length) {
            return null;
        }
        int best = 0;
        for (int i = 1; i < fileNames.length; i++) {
            if (modifiedAt[i] >= modifiedAt[best]) {
                best = i;
            }
        }
        return fileNames[best];
    }

    /**
     * true se name começa com "philco_key" e termina com ".txt" (case-sensitive) e
     * name.length() >= prefix.length() + suffix.length() (o nome exato "philco_key.txt" vale).
     *
     * <p>O trecho entre prefixo e sufixo precisa ser vazio ou o padrão de cópia do
     * sistema de arquivos — {@code " (n)"} com n em dígitos —, senão nomes como
     * {@code philco_keyBackup.txt} passariam pelo filtro de importação.</p>
     */
    public static boolean isKeyFileName(String fileName) {
        if (fileName == null) {
            return false;
        }
        if (!fileName.startsWith(KEY_FILE_PREFIX) || !fileName.endsWith(KEY_FILE_SUFFIX)) {
            return false;
        }
        if (fileName.length() < KEY_FILE_PREFIX.length() + KEY_FILE_SUFFIX.length()) {
            return false;
        }
        String middle = fileName.substring(KEY_FILE_PREFIX.length(),
                fileName.length() - KEY_FILE_SUFFIX.length());
        if (middle.length() == 0) {
            return true;
        }
        int end = middle.length() - 1;
        if (end < 3 || middle.charAt(0) != ' ' || middle.charAt(1) != '(' || middle.charAt(end) != ')') {
            return false;
        }
        for (int i = 2; i < end; i++) {
            if (!Character.isDigit(middle.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
