package foodrescuetn4das_i2.surprise.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";

    /** The errors every secured endpoint can return. */
    @Bean
    public OpenApiCustomizer securityResponses() {
        return document -> document.getPaths().values().stream()
                .flatMap(path -> path.readOperations().stream())
                .filter(operation -> operation.getSecurity() == null || !operation.getSecurity().isEmpty())
                .forEach(operation -> operation.getResponses()
                        .addApiResponse("401", new ApiResponse().description("Missing, invalid or expired token"))
                        .addApiResponse("403", new ApiResponse().description("The token does not have the required role")));
    }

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
