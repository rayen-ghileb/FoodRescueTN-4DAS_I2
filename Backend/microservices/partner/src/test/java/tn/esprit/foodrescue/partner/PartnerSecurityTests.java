package tn.esprit.foodrescue.partner;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class PartnerSecurityTests {

    @Autowired MockMvc mvc;
    @MockBean JwtDecoder decoder;

    @Test
    void donorCannotEditSomeoneElsesPartner() throws Exception {
        String body = """
                {"name":"Demo","role":"DONOR","category":"RESTAURANT","email":"owner@test.tn",
                 "phone":"20000000","address":"Rue 1","city":"Tunis","registrationNumber":"OWN-001"}
                """;
        var donor = new SimpleGrantedAuthority("ROLE_DONOR");
        String created = mvc.perform(post("/api/partners").contentType("application/json").content(body)
                        .with(jwt().jwt(j -> j.subject("alice")).authorities(donor)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = com.jayway.jsonpath.JsonPath.read(created, "$.id");
        mvc.perform(put("/api/partners/" + id).contentType("application/json").content(body)
                        .with(jwt().jwt(j -> j.subject("bob")).authorities(donor)))
                .andExpect(status().isForbidden());
    }

    @Test
    void listIsPublic() throws Exception {
        mvc.perform(get("/api/partners")).andExpect(status().isOk());
    }

    @Test
    void deleteNeedsToken() throws Exception {
        mvc.perform(delete("/api/partners/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void donorCannotDelete() throws Exception {
        mvc.perform(delete("/api/partners/1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_DONOR"))))
                .andExpect(status().isForbidden());
    }
}
