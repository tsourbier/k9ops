package io.k9ops.application.user;

import io.k9ops.application.port.UserRepository;
import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.util.List;
import org.springframework.stereotype.Component;

/** Prevents the last active administrator from being demoted or deactivated. */
@Component
public class LastAdminGuard {

    private final UserRepository userRepository;

    public LastAdminGuard(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Locks all active administrator rows first, so two concurrent demotions
     * cannot both observe another administrator and proceed.
     */
    public void ensureNotLastAdmin(User target, UserRole newRole, boolean newActive) {
        boolean remainsAdmin = newActive && newRole == UserRole.ADMIN;
        if (!target.isActiveAdmin() || remainsAdmin) {
            return;
        }
        List<User> admins = userRepository.lockActiveAdmins();
        long others = admins.stream().filter(admin -> !admin.id().equals(target.id())).count();
        if (others == 0) {
            throw new DomainException(ErrorCodes.USER_LAST_ADMIN,
                    "The last active administrator cannot be demoted or deactivated");
        }
    }
}
