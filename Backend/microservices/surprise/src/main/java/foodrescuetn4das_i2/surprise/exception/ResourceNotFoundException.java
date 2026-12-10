package foodrescuetn4das_i2.surprise.exception;

import java.util.UUID;

/** Thrown when a basket, order or description does not exist. Mapped to HTTP 404. */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resource, UUID id) {
        super(resource + " " + id + " was not found");
    }
}
