package pe.edu.vallegrande.losqueensagro.service.support;

import java.util.ArrayList;
import java.util.List;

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

    public static String buildCsv(String header, List<String> rows) {
        List<String> lines = new ArrayList<>(rows.size() + 1);
        lines.add(header);
        lines.addAll(rows);
        return String.join("\n", lines) + "\n";
    }

    private static boolean requiresQuotes(String text) {
        return text.indexOf(COMMA) >= 0
                || text.indexOf(QUOTE) >= 0
                || text.indexOf(LINE_BREAK) >= 0;
    }
}
