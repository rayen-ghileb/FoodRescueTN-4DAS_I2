package foodrescuetn4das_i2.surprise.exception;

/** Thrown when a request conflicts with the current state (stock, status...). Mapped to HTTP 409. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
