package pe.edu.vallegrande.losqueensagro.service.support;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CsvLineParserTest {

    @Test
    void parsesQuotedCommasAndEscapedQuotes() {
        assertEquals(
                List.of("value", "text, with comma", "quoted \"text\""),
                CsvLineParser.parseLine("value,\"text, with comma\",\"quoted \"\"text\"\"\""));
    }

    @Test
    void rejectsUnclosedQuotedFields() {
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> CsvLineParser.parseLine("value,\"unclosed"));

        assertEquals(400, exception.getStatusCode().value());
    }
}
