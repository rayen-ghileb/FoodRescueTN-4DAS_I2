package foodrescuetn4das_i2.volunteer.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;


@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI volunteerOpenApi(Environment environment) {
        OpenAPI openApi = new OpenAPI()
                .info(new Info()
                        .title("FoodRescue TN - Volunteer Driver API")
                        .version("1.0.0")
                        .description("Driver self-service, volunteer administration, and driver availability for Matching & Pickup."));
        if (!isLocalTesting(environment)) {
            openApi.components(new Components()
                    .addSecuritySchemes("bearerAuth", new SecurityScheme()
                            .type(SecurityScheme.Type.HTTP)
                            .scheme("bearer")
                            .bearerFormat("JWT")));
        }
        return openApi;
    }

    @Bean
    OpenApiCustomizer activeProfileSecurityScheme(Environment environment) {
        return openApi -> {
            if (isLocalTesting(environment)) {
                openApi.getPaths().values().forEach(pathItem ->
                        pathItem.readOperations().forEach(operation -> operation.setSecurity(null)));
            }
        };
    }

    private boolean isLocalTesting(Environment environment) {
        return environment.acceptsProfiles(Profiles.of("local-testing", "swagger-local"));
    }
}
