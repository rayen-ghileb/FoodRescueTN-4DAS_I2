package foodrescuetn4das_i2.user.controllers;

import foodrescuetn4das_i2.user.entities.UserProfile;
import foodrescuetn4das_i2.user.services.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "http://localhost:4200")
@RequiredArgsConstructor
public class UserProfileController {
    private final UserProfileService service;

    @GetMapping
    public List<UserProfile> all() { return service.findAll(); }

    @GetMapping("/{id}")
    public UserProfile one(@PathVariable("id") Long id) { return service.findById(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfile create(@Valid @RequestBody UserProfile user) { return service.create(user); }

    @PutMapping("/{id}")
    public UserProfile update(@PathVariable("id") Long id, @Valid @RequestBody UserProfile user) {
        return service.update(id, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) { service.delete(id); }
}
