package io.k9ops.application.port;

import io.k9ops.domain.policy.SystemPolicy;
import java.util.Optional;

public interface PolicyRepository {

    Optional<SystemPolicy> find();

    void insert(SystemPolicy policy);

    boolean update(SystemPolicy policy);
}
