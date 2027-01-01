package esprit.tn.donationofferservice.client;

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
 * Adds a token to the Feign calls. It belongs to this service (client credentials), not to the user,
 * and is renewed when it expires.
 */
@Configuration
@EnableFeignClients(clients = PartnerClient.class)
public class ServiceTokenConfig {

    @Bean
    OAuth2AuthorizedClientManager authorizedClientManager(ClientRegistrationRepository registrations,
                                                          OAuth2AuthorizedClientService clients) {
        return new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
    }

    @Bean
    RequestInterceptor serviceToken(OAuth2AuthorizedClientManager manager) {
        return template -> template.header("Authorization", "Bearer " + manager
                .authorize(OAuth2AuthorizeRequest.withClientRegistrationId("keycloak")
                        .principal("donation-service")
                        .build())
                .getAccessToken().getTokenValue());
    }
}
