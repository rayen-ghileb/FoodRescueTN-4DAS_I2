package foodrescuetn4das_i2.user.controllers;

import foodrescuetn4das_i2.user.dto.NotificationResponse;
import foodrescuetn4das_i2.user.services.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Created from the events of the other services")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    @Operation(summary = "My notifications, most recent first")
    public List<NotificationResponse> mine(@AuthenticationPrincipal Jwt token) {
        return service.findMine(token.getSubject());
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one of my notifications as read")
    public NotificationResponse markRead(@PathVariable("id") Long id, @AuthenticationPrincipal Jwt token) {
        return service.markRead(id, token.getSubject());
    }
}
