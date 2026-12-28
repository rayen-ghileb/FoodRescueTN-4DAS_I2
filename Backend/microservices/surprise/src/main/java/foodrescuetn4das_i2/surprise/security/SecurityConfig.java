package foodrescuetn4das_i2.surprise.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Validates the Keycloak token again (the Gateway already did) and checks the role: 403 if it is missing. */
@Configuration
public class SecurityConfig {

    private static final String API = "/api/surprise-baskets";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(API + "/hello", API + "/swagger-ui.html", API + "/swagger-ui/**",
                                API + "/v3/api-docs/**", "/error").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info", "/actuator/metrics/**",
                                "/actuator/prometheus").permitAll()
                        // orders: the citizen buys, the shop checks the pickup code
                        .requestMatchers(HttpMethod.GET, API + "/**").authenticated()
                        .requestMatchers(API + "/orders/*/collect").hasAnyRole("DONOR", "ADMIN")
                        .requestMatchers(API + "/orders", API + "/orders/**").hasAnyRole("CITIZEN", "ADMIN")
                        // baskets are managed by the shop
                        .requestMatchers(API, API + "/**").hasAnyRole("DONOR", "ADMIN")
                        .anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(server -> server.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
                .build();
    }

    /** Keycloak puts the roles in realm_access.roles; Spring expects ROLE_xxx authorities. */
    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> access = jwt.getClaimAsMap("realm_access");
        if (access == null || !(access.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
