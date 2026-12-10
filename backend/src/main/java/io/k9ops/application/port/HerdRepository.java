package io.k9ops.application.port;

import io.k9ops.domain.herd.Herd;
import io.k9ops.domain.herd.HerdEnvironment;
import java.util.Optional;
import java.util.UUID;

public interface HerdRepository {

    void insertHerd(Herd herd);

    void insertEnvironment(HerdEnvironment environment);

    Optional<Herd> findHerdBySlug(String slug);

    Optional<HerdEnvironment> findEnvironment(UUID herdId, String slug);
}
