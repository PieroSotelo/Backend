package pe.edu.vallegrande.losQueensAgro.model;

import jakarta.validation.constraints.NotBlank;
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
@Document(collection = "category")
public class Category {

    @Id
    private String id;

    @Field("name")
    @NotBlank(message = "El nombre de la categoría es obligatorio")
    @Size(max = 150, message = "El nombre de la categoría no puede superar los 150 caracteres")
    private String name;

    @Field("description")
    @Size(max = 500, message = "La descripción no puede superar los 500 caracteres")
    private String description;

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
