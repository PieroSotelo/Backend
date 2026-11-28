package pe.edu.vallegrande.losqueensagro.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PersonJsonContractTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void preservesUbigeoCodeJsonPropertyAfterJavaFieldRename() throws Exception {
        Person person = objectMapper.readValue(
                "{\"ubigeoCode\":\"150101\"}",
                Person.class);

        assertEquals("150101", person.getGeographicCode());
        var json = objectMapper.readTree(objectMapper.writeValueAsString(person));
        assertEquals("150101", json.get("ubigeoCode").asText());
        assertFalse(json.has("geographicCode"));
    }
}
