package foodrescuetn4das_i2.surprise.client;

import feign.RequestInterceptor;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/**
 * Feign calls use this service's own Keycloak account (client credentials), not the citizen's token:
 * a citizen must not be able to reserve donation stock directly.
 */
@Configuration
@EnableFeignClients(clients = DonationClient.class)
public class ServiceTokenConfig {

    @Bean
    OAuth2AuthorizedClientManager authorizedClientManager(ClientRegistrationRepository registrations,
                                                          OAuth2AuthorizedClientService clients) {
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
    }

    @Bean
    RequestInterceptor serviceToken(OAuth2AuthorizedClientManager manager) {
        // The manager keeps the token and asks for a new one when it expires.
        return template -> template.header("Authorization", "Bearer " + manager
                .authorize(OAuth2AuthorizeRequest.withClientRegistrationId("keycloak")
                        .principal("surprise-service")
                        .build())
                .getAccessToken().getTokenValue());
    }
}
