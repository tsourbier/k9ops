package io.k9ops.web.dto;

import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import java.time.Instant;
import java.util.UUID;

public record UserDto(
        UUID id,
        String email,
        String displayName,
        UserRole role,
        boolean active,
        boolean mfaEnabled,
        boolean mustChangePassword,
        Instant createdAt,
        Instant updatedAt,
        int version) {

    public static UserDto from(User user) {
        return new UserDto(user.id(), user.email(), user.displayName(), user.role(), user.active(),
                user.mfaEnabled(), user.mustChangePassword(), user.createdAt(), user.updatedAt(), user.version());
    }
}
