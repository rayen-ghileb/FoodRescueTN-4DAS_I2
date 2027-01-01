package foodrescuetn4das_i2.user.controllers;

import foodrescuetn4das_i2.user.dto.PartnerLinkRequest;
import foodrescuetn4das_i2.user.dto.UserRequest;
import foodrescuetn4das_i2.user.dto.UserResponse;
import foodrescuetn4das_i2.user.services.UserProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Profile of the Keycloak users")
@RequiredArgsConstructor
public class UserProfileController {
    private final UserProfileService service;

    @GetMapping("/me")
    @Operation(summary = "My profile")
    public UserResponse me(@AuthenticationPrincipal Jwt token) { return service.findMine(token); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create my profile (first sign-in)")
    public UserResponse create(@Valid @RequestBody UserRequest request, @AuthenticationPrincipal Jwt token) {
        return service.create(request, token);
    }

    @PutMapping("/me")
    @Operation(summary = "Update my profile")
    public UserResponse updateMe(@Valid @RequestBody UserRequest request, @AuthenticationPrincipal Jwt token) {
        return service.updateMine(request, token);
    }

    @GetMapping
    @Operation(summary = "List the users (ADMIN)")
    public List<UserResponse> all() { return service.findAll(); }

    @GetMapping("/{id}")
    @Operation(summary = "Read one user (ADMIN)")
    public UserResponse one(@PathVariable("id") Long id) { return service.findById(id); }

    @PutMapping("/{id}")
    @Operation(summary = "Update a user (ADMIN)")
    public UserResponse update(@PathVariable("id") Long id, @Valid @RequestBody UserRequest request) {
        return service.update(id, request);
    }

    @PutMapping("/{id}/partner")
    @Operation(summary = "Say which partner a donor or association represents (ADMIN)")
    public UserResponse linkPartner(@PathVariable("id") Long id, @Valid @RequestBody PartnerLinkRequest request) {
        return service.linkPartner(id, request.partnerId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a user (ADMIN)")
    public void delete(@PathVariable("id") Long id) { service.delete(id); }
}
