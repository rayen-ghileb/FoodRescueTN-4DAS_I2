package foodrescuetn4das_i2.matching.controllers;

import org.springframework.security.oauth2.jwt.Jwt;
import java.util.Collection;
import java.util.Map;

/** Who does the action, read from the token. */
final class Actor {
    private Actor() {}

    static String name(Jwt user) {
        String username = user.getClaimAsString("preferred_username");
        return username == null ? user.getSubject() : username;
    }

    static boolean isAdmin(Jwt user) {
        Map<String, Object> access = user.getClaimAsMap("realm_access");
        return access != null && access.get("roles") instanceof Collection<?> roles && roles.contains("ADMIN");
    }
}
