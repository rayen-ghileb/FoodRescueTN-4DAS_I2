package foodrescuetn4das_i2.user.services;

import foodrescuetn4das_i2.user.dto.UserRequest;
import foodrescuetn4das_i2.user.dto.UserResponse;
import foodrescuetn4das_i2.user.entities.Role;
import foodrescuetn4das_i2.user.entities.UserProfile;
import foodrescuetn4das_i2.user.repositories.NotificationRepository;
import foodrescuetn4das_i2.user.repositories.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class UserProfileService {
    private final UserProfileRepository repository;
    private final NotificationRepository notifications;

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return repository.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) { return UserResponse.from(get(id)); }

    @Transactional(readOnly = true)
    public UserResponse findMine(Jwt token) { return UserResponse.from(getMine(token)); }

    /** Links a Keycloak account to its FoodRescue profile; the password never leaves Keycloak. */
    public UserResponse create(UserRequest request, Jwt token) {
        String email = token.getClaimAsString("email");
        if (email == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The Keycloak account has no email");
        }
        if (repository.existsByKeycloakId(token.getSubject())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This account already has a profile");
        }
        // A profile created before Keycloak was connected is taken over by its owner.
        UserProfile user = repository.findByEmail(email).orElseGet(UserProfile::new);
        user.setKeycloakId(token.getSubject());
        user.setEmail(email);
        user.setRole(roleOf(token));
        apply(user, request);
        return UserResponse.from(repository.save(user));
    }

    public UserResponse updateMine(UserRequest request, Jwt token) {
        UserProfile user = getMine(token);
        apply(user, request);
        return UserResponse.from(user);
    }

    public UserResponse update(Long id, UserRequest request) {
        UserProfile user = get(id);
        apply(user, request);
        return UserResponse.from(user);
    }

    /** Done by an administrator: it decides who receives the notifications of a partner. */
    public UserResponse linkPartner(Long id, Long partnerId) {
        UserProfile user = get(id);
        if (user.getRole() != Role.DONOR && user.getRole() != Role.ASSOCIATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only a donor or an association has a partner");
        }
        user.setPartnerId(partnerId);
        return UserResponse.from(user);
    }

    public void delete(Long id) {
        UserProfile user = get(id);
        notifications.deleteByUser_Id(id);
        repository.delete(user);
    }

    private void apply(UserProfile user, UserRequest request) {
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone());
        user.setNotifyEmail(Boolean.TRUE.equals(request.notifyEmail()));
        user.setNotifyPush(Boolean.TRUE.equals(request.notifyPush()));
    }

    private UserProfile get(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private UserProfile getMine(Jwt token) {
        return repository.findByKeycloakId(token.getSubject())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No profile yet: create it first"));
    }

    private static Role roleOf(Jwt token) {
        Map<String, Object> access = token.getClaimAsMap("realm_access");
        Collection<?> roles = access != null && access.get("roles") instanceof Collection<?> r ? r : List.of();
        return Stream.of(Role.values()).filter(role -> roles.contains(role.name())).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "This account has no FoodRescue role"));
    }
}
