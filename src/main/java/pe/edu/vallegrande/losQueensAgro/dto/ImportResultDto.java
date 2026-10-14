package pe.edu.vallegrande.losQueensAgro.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Resultado completo de una operación de importación masiva de proveedores.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportResultDto {

    /** Total de filas de datos procesadas (sin contar encabezado ni vacías). */
    private int totalRows;

    /** Número de filas importadas exitosamente. */
    private int imported;

    /** Número de filas omitidas por errores. */
    private int skipped;

    /** Detalle de cada error por fila. */
    private List<ImportErrorDto> errors;
}
