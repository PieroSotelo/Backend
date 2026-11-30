package pe.edu.vallegrande.losqueensagro.rest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

public final class AttachmentResponseSupport {

    private static final String CSV_MEDIA_TYPE = "text/csv";
    private static final String EXCEL_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private AttachmentResponseSupport() {
    }

    public static ResponseEntity<String> csvResponse(
            String content,
            String fileName) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment(fileName))
                .contentType(MediaType.parseMediaType(CSV_MEDIA_TYPE))
                .body(content);
    }

    public static ResponseEntity<byte[]> excelResponse(
            byte[] content,
            String fileName) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment(fileName))
                .contentType(MediaType.parseMediaType(EXCEL_MEDIA_TYPE))
                .body(content);
    }

    public static ResponseEntity<byte[]> pdfResponse(
            byte[] content,
            String fileName) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, attachment(fileName))
                .contentType(MediaType.APPLICATION_PDF)
                .body(content);
    }

    private static String attachment(String fileName) {
        return "attachment; filename=" + fileName;
    }
}
