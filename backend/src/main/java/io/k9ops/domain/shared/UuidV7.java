package io.k9ops.domain.shared;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/** RFC 9562 UUID version 7 generator used for all K9Ops identifiers. */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID generate() {
        long timestamp = Instant.now().toEpochMilli() & 0xFFFF_FFFF_FFFFL;
        long randomA = RANDOM.nextInt() & 0x0FFFL;
        long mostSignificant = (timestamp << 16) | 0x7000L | randomA;
        long randomB = RANDOM.nextLong();
        long leastSignificant = (randomB & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;
        return new UUID(mostSignificant, leastSignificant);
    }

    public static String generateString() {
        return generate().toString();
    }
}
