package foodrescuetn4das_i2.surprise.exception;

/** Another microservice needed by the operation does not answer (503). */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
