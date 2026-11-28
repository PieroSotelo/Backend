package pe.edu.vallegrande.losqueensagro.service.support;

import org.springframework.http.HttpStatus;
import org.springframework.http.codec.multipart.FilePart;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

public final class CsvContentReader {

    private CsvContentReader() {
    }

    public static Mono<String> read(FilePart file) {
        if (file == null || file.filename().isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Debe seleccionar un archivo CSV"));
        }
        return file.content()
                .reduce(new StringBuilder(), CsvContentReader::appendBuffer)
                .map(StringBuilder::toString);
    }

    private static StringBuilder appendBuffer(StringBuilder content, org.springframework.core.io.buffer.DataBuffer buffer) {
        byte[] bytes = new byte[buffer.readableByteCount()];
        buffer.read(bytes);
        org.springframework.core.io.buffer.DataBufferUtils.release(buffer);
        content.append(new String(bytes, StandardCharsets.UTF_8));
        return content;
    }
}
