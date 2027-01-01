package esprit.tn.donationofferservice;

import esprit.tn.donationofferservice.config.SecurityConfig;
import esprit.tn.donationofferservice.controller.DonationOfferController;
import esprit.tn.donationofferservice.controller.ReservationController;
import esprit.tn.donationofferservice.service.DonationOfferService;
import esprit.tn.donationofferservice.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = {SecurityConfig.class, DonationOfferController.class, ReservationController.class})
class OfferSecurityTests {

    private static final String RESERVATION =
            "{\"foodItemId\":\"i\",\"quantity\":1,\"sourceType\":\"MATCH\",\"sourceId\":\"m\"}";

    @Autowired MockMvc mockMvc;
    @MockitoBean DonationOfferService offers;
    @MockitoBean ReservationService reservations;
    @MockitoBean JwtDecoder jwtDecoder;

    private static RequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void readingNeedsAToken() throws Exception {
        mockMvc.perform(get("/api/offers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/offers").with(as("CITIZEN"))).andExpect(status().isOk());
    }

    @Test
    void onlyADonorPublishes() throws Exception {
        mockMvc.perform(post("/api/offers").with(as("CITIZEN")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/offers").with(as("DONOR")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAServiceReservesStock() throws Exception {
        mockMvc.perform(post("/api/offers/1/reservations").with(as("DONOR"))
                .contentType(MediaType.APPLICATION_JSON).content(RESERVATION)).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/offers/1/reservations").with(as("SERVICE"))
                .contentType(MediaType.APPLICATION_JSON).content(RESERVATION)).andExpect(status().isCreated());
    }
}
