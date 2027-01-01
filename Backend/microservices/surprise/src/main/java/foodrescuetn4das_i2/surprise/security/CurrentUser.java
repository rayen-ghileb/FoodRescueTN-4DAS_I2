package foodrescuetn4das_i2.surprise.security;

import org.springframework.security.core.Authentication;

import java.util.UUID;

/** The caller, read from the token: the client cannot choose who it is. */
public record CurrentUser(UUID id, boolean admin, boolean donor) {

    public static CurrentUser of(Authentication authentication) {
        return new CurrentUser(UUID.fromString(authentication.getName()),
                hasRole(authentication, "ADMIN"), hasRole(authentication, "DONOR"));
    }

    private static boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> ("ROLE_" + role).equals(authority.getAuthority()));
    }
}
