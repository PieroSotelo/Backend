package pe.edu.vallegrande.losqueensagro.service.support;

public final class CsvValueFormatter {

    private static final char QUOTE = '"';
    private static final char COMMA = ',';
    private static final char LINE_BREAK = '\n';

    private CsvValueFormatter() {
    }

    public static String format(Object value) {
        if (value == null) {
            return "";
        }
        String text = value.toString();
        if (requiresQuotes(text)) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    private static boolean requiresQuotes(String text) {
        return text.indexOf(COMMA) >= 0
                || text.indexOf(QUOTE) >= 0
                || text.indexOf(LINE_BREAK) >= 0;
    }
}
