package foodrescuetn4das_i2.user;

import foodrescuetn4das_i2.user.messaging.DriverAssigned;
import foodrescuetn4das_i2.user.messaging.MatchConfirmed;
import foodrescuetn4das_i2.user.services.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"eureka.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:test",
        "spring.rabbitmq.listener.simple.auto-startup=false"})
@AutoConfigureMockMvc
@Transactional
class UserApplicationTests {
    private static final String PROFILE = "{\"fullName\":\"Baraka Association\",\"phone\":\"+21698123456\",\"notifyEmail\":true}";

    @Autowired MockMvc mvc;
    @Autowired NotificationService notifications;

    private static RequestPostProcessor user(String name, String role) {
        return jwt().jwt(token -> token.subject(name).claim("email", name + "@foodrescue.tn")
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private int createProfile(String name, String role) throws Exception {
        String body = mvc.perform(post("/api/users").with(user(name, role))
                        .contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value(role))
                .andExpect(jsonPath("$.email").value(name + "@foodrescue.tn"))
                .andReturn().getResponse().getContentAsString();
        return com.jayway.jsonpath.JsonPath.read(body, "$.id");
    }

    @Test
    void aUserManagesOnlyTheirOwnProfile() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").with(user("baraka", "ASSOCIATION"))).andExpect(status().isNotFound());
        int id = createProfile("baraka", "ASSOCIATION");
        mvc.perform(get("/api/users/me").with(user("baraka", "ASSOCIATION")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.keycloakId").value("baraka"));
        mvc.perform(post("/api/users").with(user("baraka", "ASSOCIATION"))
                .contentType(MediaType.APPLICATION_JSON).content(PROFILE)).andExpect(status().isConflict());
        mvc.perform(get("/api/users").with(user("baraka", "ASSOCIATION"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/" + id).with(user("root", "ADMIN"))).andExpect(status().isOk());
        mvc.perform(delete("/api/users/" + id).with(user("root", "ADMIN"))).andExpect(status().isNoContent());
    }

    @Test
    void invalidProfileIs400() throws Exception {
        mvc.perform(post("/api/users").with(user("x", "CITIZEN")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"phone\":\"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void aConfirmedMatchNotifiesTheAssociationOnce() throws Exception {
        int id = createProfile("baraka", "ASSOCIATION");
        createProfile("sami", "DRIVER");
        mvc.perform(put("/api/users/" + id + "/partner").with(user("root", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"partnerId\":3}")).andExpect(status().isOk());

        MatchConfirmed event = new MatchConfirmed(UUID.randomUUID(), UUID.randomUUID(), "3", "1",
                new BigDecimal("10.00"), "2027-01-05T10:00");
        notifications.matchConfirmed(event);
        notifications.matchConfirmed(event);
        notifications.driverAssigned(new DriverAssigned(UUID.randomUUID(), UUID.randomUUID(), "sami", "2027-01-05T10:00"));

        String body = mvc.perform(get("/api/notifications").with(user("baraka", "ASSOCIATION")))
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].read").value(false))
                .andReturn().getResponse().getContentAsString();
        int notification = com.jayway.jsonpath.JsonPath.read(body, "$[0].id");
        mvc.perform(patch("/api/notifications/" + notification + "/read").with(user("sami", "DRIVER")))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/notifications/" + notification + "/read").with(user("baraka", "ASSOCIATION")))
                .andExpect(jsonPath("$.read").value(true));
        mvc.perform(get("/api/notifications").with(user("sami", "DRIVER"))).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void helloHealthAndDocsArePublic() throws Exception {
        for (String path : List.of("/users/hello", "/actuator/health", "/v3/api-docs")) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
    }
}
