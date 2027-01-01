package tn.esprit.foodrescue.partner.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(SecurityConfig::realmRoles);
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(c -> {})
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/", "/index.html", "/*.css", "/*.js", "/hello", "/error",
                                "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**", "/actuator/**").permitAll()
                        // documents and trust details need a login (documents: owner or admin, see controller)
                        .requestMatchers(HttpMethod.GET, "/api/partners/*/documents", "/api/partners/*/trust").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/partners/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/partners", "/api/partners/*/reviews")
                                .hasAnyRole("ADMIN", "DONOR", "CITIZEN")
                        // owner or admin, checked in the controller
                        .requestMatchers(HttpMethod.PUT, "/api/partners/*").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/partners/*/documents").authenticated()
                        .requestMatchers(HttpMethod.DELETE, "/api/partners/*/documents/*").authenticated()
                        // verify, reject, suspend, reactivate, trust events, delete partner
                        .anyRequest().hasRole("ADMIN"))
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(converter)))
                .build();
    }

    /** Keycloak puts roles in realm_access.roles; Spring expects ROLE_ authorities. */
    static Collection<GrantedAuthority> realmRoles(Jwt jwt) {
        Map<String, Object> access = jwt.getClaimAsMap("realm_access");
        if (access == null || !(access.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(r -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
    }
}
