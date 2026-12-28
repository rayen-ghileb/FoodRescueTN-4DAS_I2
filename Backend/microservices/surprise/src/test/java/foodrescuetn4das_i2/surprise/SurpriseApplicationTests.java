package foodrescuetn4das_i2.surprise;

import foodrescuetn4das_i2.surprise.controllers.SurpriseBasketController;
import foodrescuetn4das_i2.surprise.security.SecurityConfig;
import foodrescuetn4das_i2.surprise.service.SurpriseBasketService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SurpriseBasketController.class)
@Import(SecurityConfig.class)
class SurpriseApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SurpriseBasketService basketService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void helloReturnsExactPlainText() throws Exception {
        mockMvc.perform(get("/api/surprise-baskets/hello"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
                .andExpect(content().string("hello im surprise busket"));
    }
}
