package pe.edu.vallegrande.losQueensAgro.model;

//Hacemos las Importaciónes de las Librerías que vamos a utilizar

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
@Document(collection = "product") //Nombre de la colección en MongoDB
public class Product {

    @Id
    private String id; //Identificador único del producto

    @Field("category_id")
    private String categoryId; //Identificador de la categoría a la que pertenece el producto

    @Field("supplier_id")
    private String supplierId; //Identificador del proveedor del producto

    @Field("name")
    private String name; //Nombre del producto

    @Field("description")
    private String description; //Descripción del producto

    @Field("media_unit")
    private String mediaUnit; //Unidad de medida del producto

    @Field("unit_price")
    private Double unitPrice; //Precio unitario del producto

    @PositiveOrZero(message = "La cantidad de stock no puede ser negativa")
    @Field ("quantity")
    private Integer quantity; //Cantidad de stock disponible del producto

    @Field("expiration_date")
    private LocalDateTime expirationDate; //Fecha de vencimiento del producto

    @Field("state")
    private String state; //Estado del producto (activo/inactivo)

    //CAMPOS DE AUDITORIA
    @Field("created_date")
    private LocalDateTime createdDate; //Fecha de creación del producto

    @Field("update_date")
    private LocalDateTime updateDate; //Fecha de última actualización del producto

    @Field("deleted_date")
    private LocalDateTime deletedDate; //Fecha de eliminación logica del producto

    @Field("restored_date")
    private LocalDateTime restoredDate; //Fecha de restauración del producto


    
}
