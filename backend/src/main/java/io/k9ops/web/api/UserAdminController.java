package io.k9ops.web.api;

import io.k9ops.application.PageResult;
import io.k9ops.application.user.UserAdminService;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.web.dto.UserCreateRequest;
import io.k9ops.web.dto.UserCreateResponse;
import io.k9ops.web.dto.UserDto;
import io.k9ops.web.dto.UserListResponse;
import io.k9ops.web.dto.UserUpdateRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/users")
public class UserAdminController {

    private final UserAdminService userAdminService;

    public UserAdminController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    public UserListResponse list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String sort) {
        PageResult<User> result = userAdminService.list(query, role, active, sort, page, size);
        return new UserListResponse(result.items().stream().map(UserDto::from).toList(),
                result.page(), result.size(), result.total());
    }

    @PostMapping
    public ResponseEntity<UserCreateResponse> create(@Valid @RequestBody UserCreateRequest request) {
        UserAdminService.UserCreated created = userAdminService.create(request.email(), request.displayName(),
                request.role());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new UserCreateResponse(UserDto.from(created.user()), created.temporaryPassword()));
    }

    @GetMapping("/{userId}")
    public UserDto get(@PathVariable UUID userId) {
        return UserDto.from(userAdminService.get(userId));
    }

    @PatchMapping("/{userId}")
    public UserDto update(@PathVariable UUID userId, @Valid @RequestBody UserUpdateRequest request) {
        User updated = userAdminService.update(userId, request.email(), request.displayName(), request.role(),
                request.version());
        return UserDto.from(updated);
    }

    @PostMapping("/{userId}/deactivate")
    public UserDto deactivate(@PathVariable UUID userId) {
        return UserDto.from(userAdminService.deactivate(userId));
    }

    @PostMapping("/{userId}/reactivate")
    public UserDto reactivate(@PathVariable UUID userId) {
        return UserDto.from(userAdminService.reactivate(userId));
    }

    @PostMapping("/{userId}/password-reset")
    public ResponseEntity<UserCreateResponse> resetPassword(@PathVariable UUID userId) {
        UserAdminService.PasswordReset reset = userAdminService.resetPassword(userId);
        return ResponseEntity.ok(new UserCreateResponse(UserDto.from(reset.user()), reset.temporaryPassword()));
    }

    @PostMapping("/{userId}/mfa-reset")
    public ResponseEntity<Void> resetMfa(@PathVariable UUID userId) {
        userAdminService.resetMfa(userId);
        return ResponseEntity.noContent().build();
    }
}
