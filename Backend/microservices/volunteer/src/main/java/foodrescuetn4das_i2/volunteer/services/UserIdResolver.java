package foodrescuetn4das_i2.volunteer.services;

import org.springframework.security.core.Authentication;

import java.util.UUID;

public interface UserIdResolver {

    UUID userId(Authentication authentication);
}
