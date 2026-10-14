package pe.edu.vallegrande.losQueensAgro.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Representa un error puntual en una fila del archivo de importación masiva.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportErrorDto {

    /** Número de fila real del archivo (1-based, incluyendo la fila de encabezados). */
    private int row;

    /** Nombre del campo que falló la validación (p. ej. "ruc", "email"). */
    private String field;

    /** Descripción legible del motivo del error. */
    private String message;
}
