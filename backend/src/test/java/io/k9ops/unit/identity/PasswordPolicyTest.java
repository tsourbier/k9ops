package io.k9ops.unit.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.k9ops.domain.identity.PasswordPolicy;
import io.k9ops.domain.shared.DomainException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsAPasswordAtTheMinimumLength() {
        assertThatCode(() -> PasswordPolicy.validate("abcdefghijkl")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortWhitespaceAndOverlongPasswords() {
        assertThatThrownBy(() -> PasswordPolicy.validate("short")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("            ")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("a".repeat(129))).isInstanceOf(DomainException.class);
    }

    @Test
    void rejectsPasswordsDerivedFromTheIdentity() {
        assertThatThrownBy(() -> PasswordPolicy.validate("admin@example.com", "Admin",
                "admin-super-secret")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> PasswordPolicy.validate("user@example.com", "Alice Smith",
                "alicesmith-2026!")).isInstanceOf(DomainException.class);
    }
}
