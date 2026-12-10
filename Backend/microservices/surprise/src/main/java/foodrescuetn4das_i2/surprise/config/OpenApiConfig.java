package foodrescuetn4das_i2.surprise.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI surpriseOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Surprise Basket Marketplace API")
                        .version("v1")
                        .description("FoodRescue TN service for discounted surplus-food baskets, orders and pickup codes. "
                                + "Call it through the API Gateway with a Keycloak access token (Authorize button)."))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Keycloak access token, without the 'Bearer ' prefix")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }
}
