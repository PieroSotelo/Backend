package pe.edu.vallegrande.losqueensagro.service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class InvalidResourceException extends ResponseStatusException {
    public InvalidResourceException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
