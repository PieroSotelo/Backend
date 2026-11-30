package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

public final class CsvLineParser {

    private static final char QUOTE = '"';
    private static final char SEPARATOR = ',';

    private CsvLineParser() {
    }

    public static List<String> parseLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder value = new StringBuilder();
        boolean quoted = false;

        for (int index = 0; index < line.length(); ) {
            ParseResult result = appendCharacter(
                    line, index, value, values, quoted);
            quoted = result.quoted();
            index = result.nextIndex();
        }
        if (quoted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV con comillas sin cerrar");
        }
        values.add(value.toString().trim());
        return values;
    }

    private static ParseResult appendCharacter(
            String line,
            int index,
            StringBuilder value,
            List<String> values,
            boolean quoted) {
        char current = line.charAt(index);
        if (current == QUOTE) {
            return appendQuote(line, index, value, quoted);
        }
        if (current == SEPARATOR && !quoted) {
            values.add(value.toString().trim());
            value.setLength(0);
            return new ParseResult(false, index + 1);
        }
        value.append(current);
        return new ParseResult(quoted, index + 1);
    }

    private static ParseResult appendQuote(
            String line,
            int index,
            StringBuilder value,
            boolean quoted) {
        if (quoted && index + 1 < line.length()
                && line.charAt(index + 1) == QUOTE) {
            value.append(QUOTE);
            return new ParseResult(true, index + 2);
        }
        return new ParseResult(!quoted, index + 1);
    }

    private record ParseResult(boolean quoted, int nextIndex) {
    }
}
