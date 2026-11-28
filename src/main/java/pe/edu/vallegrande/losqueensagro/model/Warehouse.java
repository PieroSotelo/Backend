package pe.edu.vallegrande.losqueensagro.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "warehouse")
public class Warehouse {

    @Id
    private String id;

    @Field("name")
    @NotBlank(message = "El nombre del almacén es obligatorio")
    @Size(max = 150, message = "El nombre del almacén no puede superar los 150 caracteres")
    private String name;

    @Field("address")
    @NotBlank(message = "La dirección del almacén es obligatoria")
    @Size(max = 200, message = "La dirección no puede superar los 200 caracteres")
    private String address;

    @JsonProperty("ubigeoCode")
    @Field("ubigeo_code")
    @NotBlank(message = "El código de ubigeo es obligatorio")
    @Pattern(regexp = "^\\d{6}$", message = "El código de ubigeo debe tener exactamente 6 dígitos")
    private String geographicCode;

    @Field("state")
    @Pattern(regexp = "^[AI]$", message = "El estado solo puede ser A o I")
    private String state;

    @Field("created_date")
    private LocalDateTime createdDate;

    @Field("update_date")
    private LocalDateTime updateDate;

    @Field("deleted_date")
    private LocalDateTime deletedDate;

    @Field("restored_date")
    private LocalDateTime restoredDate;
}
