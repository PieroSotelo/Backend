package pe.edu.vallegrande.losqueensagro.service.exception;

public class ReportGenerationException extends RuntimeException {

    public ReportGenerationException(String reportName, Throwable cause) {
        super("No se pudo generar el reporte " + reportName, cause);
    }
}
