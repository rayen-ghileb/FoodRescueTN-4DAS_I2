package foodrescuetn4das_i2.volunteer.services;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile({"local-testing", "swagger-local"})
public class LocalTestingUserIdResolver implements UserIdResolver {

    private static final UUID LOCAL_TEST_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Override
    public UUID userId(Authentication authentication) {
        return LOCAL_TEST_USER_ID;
    }
}
