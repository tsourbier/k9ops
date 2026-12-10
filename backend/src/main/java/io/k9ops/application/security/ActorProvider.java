package io.k9ops.application.security;

import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;

/** Supplies the authenticated principal for the current request. */
public interface ActorProvider {

    CurrentUser current();

    default CurrentUser requireCurrent() {
        CurrentUser user = current();
        if (user == null) {
            throw new DomainException(ErrorCodes.AUTH_REQUIRED, "Authentication is required");
        }
        return user;
    }

    default void requireAdmin() {
        CurrentUser user = requireCurrent();
        if (!user.isAdmin()) {
            throw new DomainException(ErrorCodes.AUTH_FORBIDDEN, "Administrator role is required");
        }
    }
}
