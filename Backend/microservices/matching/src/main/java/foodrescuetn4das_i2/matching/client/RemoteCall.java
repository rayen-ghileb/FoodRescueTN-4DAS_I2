package foodrescuetn4das_i2.matching.client;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.server.ResponseStatusException;
import java.util.function.Supplier;

/** Translates the failure of another service into the answer of ours. */
public final class RemoteCall {
    private static final Logger LOG = LoggerFactory.getLogger(RemoteCall.class);
    private RemoteCall() {}

    /**
     * 404 there: {@code notFound} here (404). 409 there: {@code refused} here (409).
     * Service stopped, too slow or in error: 503.
     */
    public static <T> T call(String service, String notFound, String refused, Supplier<T> request) {
        try {
            return request.get();
        } catch (FeignException.NotFound | FeignException.BadRequest e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, notFound);
        } catch (FeignException.Conflict e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, refused);
        } catch (FeignException | OAuth2AuthorizationException e) {
            LOG.warn("{} call failed: {}", service, e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    service + " is not available, try again later");
        }
    }
}
