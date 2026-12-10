package io.k9ops.application.port;

import io.k9ops.domain.identity.User;
import io.k9ops.domain.identity.UserRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

    Optional<User> findById(UUID id);

    Optional<User> findByEmail(String normalizedEmail);

    List<User> findPage(UserQuery query);

    long count(UserQuery query);

    void insert(User user);

    /** Updates every mutable column when the version still matches. */
    boolean update(User user);

    /** Locks all active administrator rows for the current transaction. */
    List<User> lockActiveAdmins();

    long countActiveAdmins();

    long countActiveUsers();

    /** Pending MFA enrollments older than the cutoff, for housekeeping. */
    List<User> findPendingMfaBefore(java.time.Instant cutoff);

    record UserQuery(String search, UserRole role, Boolean active, String sort, int page, int size) {
        public int offset() {
            return page * size;
        }
    }
}
