package pe.edu.vallegrande.losQueensAgro.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "ubigeo")
public class Ubigeo {

    @Id
    private String id;

    @Field("code")
    private String code;

    @Field("region")
    private String region;

    @Field("province")
    private String province;

    @Field("district")
    private String district;
}
