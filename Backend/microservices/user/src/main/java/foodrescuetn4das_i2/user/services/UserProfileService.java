package foodrescuetn4das_i2.user.services;

import foodrescuetn4das_i2.user.entities.UserProfile;
import foodrescuetn4das_i2.user.repositories.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UserProfileService {
    private final UserProfileRepository repository;

    public List<UserProfile> findAll() {
        return repository.findAll();
    }

    public UserProfile findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    public UserProfile create(UserProfile user) {
        if (repository.existsByEmail(user.getEmail())) throw emailTaken();
        return repository.save(user);
    }

    public UserProfile update(Long id, UserProfile data) {
        UserProfile user = findById(id);
        if (repository.existsByEmailAndIdNot(data.getEmail(), id)) throw emailTaken();
        user.setEmail(data.getEmail());
        user.setFullName(data.getFullName());
        user.setPhone(data.getPhone());
        user.setRole(data.getRole());
        user.setNotifyEmail(data.isNotifyEmail());
        user.setNotifyPush(data.isNotifyPush());
        return repository.save(user);
    }

    public void delete(Long id) {
        repository.delete(findById(id));
    }

    private ResponseStatusException emailTaken() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Email already used");
    }
}
