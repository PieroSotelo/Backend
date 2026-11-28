package pe.edu.vallegrande.losqueensagro.model;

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
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "ubigeo")
public class GeographicLocation {

    @Id
    private String id;

    @Field("code")
    @NotBlank(message = "El código de ubigeo es obligatorio")
    @Pattern(regexp = "^\\d{6}$", message = "El código de ubigeo debe tener exactamente 6 dígitos")
    private String code;

    @Field("region")
    @NotBlank(message = "La región es obligatoria")
    @Size(max = 100, message = "La región no puede superar los 100 caracteres")
    private String region;

    @Field("province")
    @NotBlank(message = "La provincia es obligatoria")
    @Size(max = 100, message = "La provincia no puede superar los 100 caracteres")
    private String province;

    @Field("district")
    @NotBlank(message = "El distrito es obligatorio")
    @Size(max = 100, message = "El distrito no puede superar los 100 caracteres")
    private String district;

    @Field("state")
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
