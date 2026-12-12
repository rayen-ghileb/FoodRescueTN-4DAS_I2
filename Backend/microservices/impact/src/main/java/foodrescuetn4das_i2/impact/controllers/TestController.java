package foodrescuetn4das_i2.impact.controllers;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Smoke-test endpoint reachable directly (http://localhost:8084/impact/hello)
 * or through the API Gateway (http://localhost:8090/impact/hello).
 * The port in the answer shows which instance the Gateway load balancer picked.
 */
@RestController
public class TestController {

    @Value("${spring.application.name}")
    private String application;

    @Value("${server.port}")
    private String port;

    @GetMapping("/impact/hello")
    public Map<String, String> hello() {
        return Map.of(
                "service", application,
                "port", port,
                "message", "hello from the Impact Analytics microservice");
    }
}
