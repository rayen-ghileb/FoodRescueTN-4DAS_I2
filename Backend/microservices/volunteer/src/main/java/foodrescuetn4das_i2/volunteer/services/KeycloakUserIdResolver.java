package foodrescuetn4das_i2.volunteer.services;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("!local-testing & !swagger-local")
public class KeycloakUserIdResolver implements UserIdResolver {

    @Override
    public UUID userId(Authentication authentication) {
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            throw new IllegalStateException("A Keycloak JWT is required to resolve the authenticated user");
        }
        return UUID.fromString(jwtAuthentication.getToken().getSubject());
    }
}
