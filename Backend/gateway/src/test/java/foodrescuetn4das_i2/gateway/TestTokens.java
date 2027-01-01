package foodrescuetn4das_i2.gateway;

import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

/** Replaces Keycloak: "Bearer test-only" is a donor, "Bearer admin" an administrator. */
@TestConfiguration
class TestTokens {
    @Bean @Primary ReactiveJwtDecoder testDecoder() {
        return token -> switch (token) {
            case "test-only" -> Mono.just(jwt(token, "DONOR"));
            case "admin" -> Mono.just(jwt(token, "ADMIN"));
            default -> Mono.error(new BadJwtException("unknown token"));
        };
    }
    private static Jwt jwt(String token, String role) {
        return Jwt.withTokenValue(token).header("alg", "none").subject("test")
                .claim("realm_access", Map.of("roles", List.of(role))).build();
    }
}
