package foodrescuetn4das_i2.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What a user can choose. The email and the role come from Keycloak. */
public record UserRequest(
        @Schema(example = "Amira Citizen") @NotBlank @Size(max = 120) String fullName,
        @Schema(example = "+21698123456")
        @Pattern(regexp = "^\\+?[0-9 ]{8,15}$", message = "must be a valid phone number") String phone,
        Boolean notifyEmail,
        Boolean notifyPush) {}
