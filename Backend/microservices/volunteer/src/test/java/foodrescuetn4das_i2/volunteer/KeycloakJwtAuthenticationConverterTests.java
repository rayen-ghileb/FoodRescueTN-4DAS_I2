package foodrescuetn4das_i2.volunteer;

import foodrescuetn4das_i2.volunteer.config.SecurityConfig.KeycloakJwtAuthenticationConverter;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeycloakJwtAuthenticationConverterTests {

    @Test
    void mapsKeycloakRealmRolesToSpringAuthorities() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(UUID.randomUUID().toString())
                .claim("realm_access", Map.of("roles", List.of("DRIVER", "MS2")))
                .build();

        var authentication = new KeycloakJwtAuthenticationConverter().convert(jwt);

        assertEquals(
                List.of(new SimpleGrantedAuthority("ROLE_DRIVER"), new SimpleGrantedAuthority("ROLE_MS2")),
                authentication.getAuthorities().stream()
                        .sorted(java.util.Comparator.comparing(Object::toString))
                        .toList()
        );
    }

    @Test
    void ignoresMalformedRealmRoleClaims() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(UUID.randomUUID().toString())
                .claim("realm_access", Map.of("roles", "not-a-list"))
                .build();

        assertEquals(0, new KeycloakJwtAuthenticationConverter().convert(jwt).getAuthorities().size());
    }
}
