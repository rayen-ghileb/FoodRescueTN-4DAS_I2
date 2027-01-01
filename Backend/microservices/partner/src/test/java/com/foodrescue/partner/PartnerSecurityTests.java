package com.foodrescue.partner;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = PartnerServiceApplication.class, properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class PartnerSecurityTests {

    @Autowired MockMvc mockMvc;

    private static RequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void helloDocsAndPageArePublic() throws Exception {
        for (String path : new String[]{"/hello", "/v3/api-docs", "/index.html", "/actuator/health"}) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    void partnersNeedAToken() throws Exception {
        mockMvc.perform(get("/api/partners")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/partners/1").with(as("CITIZEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Boulangerie El Medina"));
    }

    @Test
    void onlyAnAdministratorVerifiesAPartner() throws Exception {
        String body = "{\"status\":\"VERIFIED\"}";
        mockMvc.perform(patch("/api/partners/3/status").with(as("ASSOCIATION"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/partners/3/status").with(as("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mockMvc.perform(get("/api/partners/3/eligibility").with(as("SERVICE")))
                .andExpect(jsonPath("$.eligible").value(true));
    }

    @Test
    void aCitizenCannotRegisterAPartner() throws Exception {
        mockMvc.perform(post("/api/partners").with(as("CITIZEN"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/partners").with(as("DONOR"))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
    }
}
