package foodrescuetn4das_i2.surprise.controllers;

import foodrescuetn4das_i2.surprise.dto.OrderRequest;
import foodrescuetn4das_i2.surprise.exception.BusinessRuleException;
import foodrescuetn4das_i2.surprise.exception.ResourceNotFoundException;
import foodrescuetn4das_i2.surprise.exception.ServiceUnavailableException;
import foodrescuetn4das_i2.surprise.security.SecurityConfig;
import foodrescuetn4das_i2.surprise.service.BasketOrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BasketOrderController.class)
@Import(SecurityConfig.class)
class BasketOrderControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BasketOrderService orderService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    private static RequestPostProcessor as(String role) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void withoutTokenReturns401AndWithTheWrongRole403() throws Exception {
        String body = "{\"basketId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}";
        mockMvc.perform(post("/api/surprise-baskets/orders").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/surprise-baskets/orders").with(as("DONOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/surprise-baskets/orders/{id}/collect", UUID.randomUUID()).with(as("CITIZEN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"K7Q2M9XA\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void donationServiceDownReturns503() throws Exception {
        when(orderService.create(any(), any())).thenThrow(new ServiceUnavailableException("try again later", null));
        mockMvc.perform(post("/api/surprise-baskets/orders").with(as("CITIZEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basketId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("/problems/service-unavailable"));
    }

    @Test
    void invalidBodyReturns400ProblemDetailsWithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/surprise-baskets/orders").with(as("CITIZEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basketId\":null,\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.errors.basketId").value("basketId is required"))
                .andExpect(jsonPath("$.errors.quantity").value("quantity must be at least 1"));
    }

    @Test
    void unknownOrderReturns404ProblemDetails() throws Exception {
        UUID id = UUID.randomUUID();
        when(orderService.findById(eq(id), any())).thenThrow(new ResourceNotFoundException("Order", id));

        mockMvc.perform(get("/api/surprise-baskets/orders/{id}", id).with(as("CITIZEN")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Order " + id + " was not found"));
    }

    @Test
    void notEnoughStockReturns409ProblemDetails() throws Exception {
        when(orderService.create(any(OrderRequest.class), any())).thenThrow(new BusinessRuleException("Only 1 basket(s) left"));

        mockMvc.perform(post("/api/surprise-baskets/orders").with(as("CITIZEN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"basketId\":\"" + UUID.randomUUID() + "\",\"quantity\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Business rule violated"))
                .andExpect(jsonPath("$.detail").value("Only 1 basket(s) left"));
    }

    @Test
    void malformedIdReturns400() throws Exception {
        mockMvc.perform(get("/api/surprise-baskets/orders/not-a-uuid").with(as("CITIZEN")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
}
