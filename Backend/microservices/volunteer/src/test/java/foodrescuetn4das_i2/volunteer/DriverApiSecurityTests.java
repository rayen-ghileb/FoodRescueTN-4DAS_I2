package foodrescuetn4das_i2.volunteer;

import foodrescuetn4das_i2.volunteer.entities.DriverProfile;
import foodrescuetn4das_i2.volunteer.repositories.DriverProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class DriverApiSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DriverProfileRepository driverProfileRepository;

    @Test
    void healthAndOpenApiArePublic() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", is("FoodRescue TN - Volunteer Driver API")))
                .andExpect(jsonPath("$.paths['/api/drivers'].post.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/health'].get.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/drivers/availability/{slotId}/book'].post").exists())
                .andExpect(jsonPath("$.paths['/api/drivers/availability/{slotId}/release'].post").exists());
    }

    @Test
    void driverCanCreateProfileUsingJwtSubjectAsExternalUserId() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/drivers")
                        .with(keycloakJwt(userId, "DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"maxTravelKm": 25}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", is(userId.toString())))
                .andExpect(jsonPath("$.verificationStatus", is("PENDING")))
                .andExpect(jsonPath("$.maxTravelKm", is(25)));
    }

    @Test
    void driverCannotAccessAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/drivers")
                        .with(keycloakJwt(UUID.randomUUID(), "DRIVER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessVolunteerManagementEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/drivers")
                        .with(keycloakJwt(UUID.randomUUID(), "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void matchingRoleCanSearchAvailableDrivers() throws Exception {
        mockMvc.perform(get("/api/drivers/available")
                        .queryParam("lat", "36.8")
                        .queryParam("lng", "10.2")
                        .with(keycloakJwt(UUID.randomUUID(), "MS2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));
    }

    @Test
    void candidateSearchRejectsCoordinatesOutsideWgs84Bounds() throws Exception {
        mockMvc.perform(get("/api/drivers/available")
                        .queryParam("lat", "91")
                        .queryParam("lng", "10.2")
                        .with(keycloakJwt(UUID.randomUUID(), "MS2")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void documentedAvailabilityRouteAllowsOnlyTheProfileOwner() throws Exception {
        UUID userId = UUID.randomUUID();
        DriverProfile driver = new DriverProfile();
        driver.setUserId(userId);
        driver.setMaxTravelKm(25);
        driver = driverProfileRepository.saveAndFlush(driver);
        String request = """
                {
                  "slots": [
                    {
                      "startsAt": "2026-12-01T10:00:00+01:00",
                      "endsAt": "2026-12-01T12:00:00+01:00"
                    }
                  ]
                }
                """;

        mockMvc.perform(put("/api/drivers/{driverId}/availability", driver.getId())
                        .with(keycloakJwt(userId, "DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status", is("FREE")));

        mockMvc.perform(put("/api/drivers/{driverId}/availability", driver.getId())
                        .with(keycloakJwt(UUID.randomUUID(), "DRIVER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound());
    }

    @Test
    void unauthenticatedDriverEndpointIsRejected() throws Exception {
        mockMvc.perform(get("/api/drivers/me"))
                .andExpect(status().isUnauthorized());
    }

    private static SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor keycloakJwt(
            UUID subject,
            String role
    ) {
        return jwt().jwt(token -> token
                .subject(subject.toString())
                .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
