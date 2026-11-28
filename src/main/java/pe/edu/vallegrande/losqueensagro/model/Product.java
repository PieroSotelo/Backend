package pe.edu.vallegrande.losqueensagro.model;

import jakarta.validation.constraints.PositiveOrZero;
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
@Document(collection = "product")
public class Product {

    @Id
    private String id;

    @Field("category_id")
    private String categoryId;

    @Field("supplier_id")
    private String supplierId;

    @Field("name")
    private String name;

    @Field("description")
    private String description;

    @Field("media_unit")
    private String mediaUnit;

    @Field("unit_price")
    private Double unitPrice;

    @PositiveOrZero(message = "La cantidad de stock no puede ser negativa")
    @Field ("quantity")
    private Integer quantity;

    @Field("expiration_date")
    private LocalDateTime expirationDate;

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
