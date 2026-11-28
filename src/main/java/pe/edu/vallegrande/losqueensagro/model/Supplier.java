package pe.edu.vallegrande.losqueensagro.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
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
@Document(collection = "supplier")
public class Supplier {

    @Id
    private String id;

    @Field("commercial_name")
    @NotBlank(message = "El nombre comercial es obligatorio")
    @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
    @Pattern(regexp = "^[\\p{L}\\s-]+$", message = "El nombre comercial solo debe contener letras, espacios y guiones")
    private String commercialName;

    @Field("phone")
    @NotBlank(message = "El telefono es obligatorio")
    @Pattern(regexp = "^\\d{9}$", message = "El telefono debe tener exactamente 9 digitos")
    private String phone;

    @Field("email")
    @NotBlank(message = "El correo electronico es obligatorio")
    @Email(message = "Ingrese un correo electronico valido")
    @Size(max = 150, message = "El correo electronico no puede superar los 150 caracteres")
    private String email;

    @JsonProperty("ubigeoCode")
    @Field("ubigeo_code")
    @NotBlank(message = "El codigo ubigeo es obligatorio")
    @Pattern(regexp = "^\\d{6}$", message = "El codigo ubigeo debe tener exactamente 6 digitos")
    private String geographicCode;

    @Field("ruc")
    @NotBlank(message = "El RUC es obligatorio")
    @Pattern(regexp = "^\\d{11}$", message = "El RUC debe tener exactamente 11 digitos")
    private String ruc;

    @Field("address")
    @NotBlank(message = "La direccion es obligatoria")
    @Size(max = 200, message = "La direccion no puede superar los 200 caracteres")
    private String address;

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