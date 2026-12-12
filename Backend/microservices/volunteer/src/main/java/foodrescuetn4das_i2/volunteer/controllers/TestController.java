package foodrescuetn4das_i2.volunteer.controllers;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {

    @GetMapping("/api/health")
    public HealthResponse health() {
        return new HealthResponse("UP", "volunteer");
    }

    public record HealthResponse(String status, String service) {
    }
}
