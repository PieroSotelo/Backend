package pe.edu.vallegrande.losqueensagro.model;

import com.fasterxml.jackson.annotation.JsonProperty;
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
@Document(collection = "person")
public class Person {

    @Id
    private String id; // Mongo genera ObjectIds de tipo String

    @JsonProperty("ubigeoCode")
    @Field("ubigeo_code")
    private String geographicCode;

    @Field("name")
    private String name;

    @Field("last_name")
    private String lastName;

    @Field("document_type")
    private String documentType;

    @Field("document_number")
    private String documentNumber;

    @Field("phone")
    private String phone;

    @Field("email")
    private String email;

    @Field("role")
    private String role;

    @Field("street")
    private String street;

    @Field("password")
    private String password;

    @Field("state")
    private String state;

    // CAMPOS DE AUDITORÍA
    @Field("created_date")
    private LocalDateTime createdDate;

    @Field("update_date")
    private LocalDateTime updateDate;

    @Field("deleted_date")
    private LocalDateTime deletedDate;

    @Field("restored_date")
    private LocalDateTime restoredDate;
}