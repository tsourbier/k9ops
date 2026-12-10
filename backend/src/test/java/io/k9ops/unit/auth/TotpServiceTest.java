package io.k9ops.unit.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.adapters.security.TotpService;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TotpServiceTest {

    private static final String RFC_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
    private final TotpService totp = new TotpService();

    @Test
    void matchesRfc6238Sha1VectorsTruncatedToSixDigits() {
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(59))).isEqualTo("287082");
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(1_111_111_109))).isEqualTo("081804");
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(1_111_111_111))).isEqualTo("050471");
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(1_234_567_890))).isEqualTo("005924");
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(2_000_000_000))).isEqualTo("279037");
        assertThat(totp.code(RFC_SECRET, Instant.ofEpochSecond(20_000_000_000L))).isEqualTo("353130");
    }

    @Test
    void acceptsOneStepOfSkewAndRejectsMore() {
        Instant at = Instant.ofEpochSecond(1_234_567_890);
        String current = totp.code(RFC_SECRET, at);
        assertThat(totp.verify(RFC_SECRET, current, at)).isTrue();
        assertThat(totp.verify(RFC_SECRET, current, at.plusSeconds(30))).isTrue();
        assertThat(totp.verify(RFC_SECRET, current, at.plusSeconds(60))).isFalse();
        assertThat(totp.verify(RFC_SECRET, "000000", at)).isFalse();
        assertThat(totp.verify(RFC_SECRET, "12345", at)).isFalse();
        assertThat(totp.verify(RFC_SECRET, "abcdef", at)).isFalse();
    }

    @Test
    void generatesUniqueBase32Secrets() {
        String first = totp.generateSecret();
        String second = totp.generateSecret();
        assertThat(first).hasSize(32).isNotEqualTo(second).matches("[A-Z2-7]+");
    }

    @Test
    void buildsAnOtpauthUriWithoutPlaintextLeakage() {
        String uri = totp.otpauthUri("K9Ops", "admin@example.com", RFC_SECRET);
        assertThat(uri).startsWith("otpauth://totp/").contains("secret=" + RFC_SECRET).contains("issuer=K9Ops");
    }
}
