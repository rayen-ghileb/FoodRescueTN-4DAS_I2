package foodrescuetn4das_i2.surprise.exception;

/** Thrown when the pickup code given at collection does not match the order. Mapped to HTTP 400. */
public class InvalidPickupCodeException extends RuntimeException {

    public InvalidPickupCodeException() {
        super("The pickup code does not match this order");
    }
}
