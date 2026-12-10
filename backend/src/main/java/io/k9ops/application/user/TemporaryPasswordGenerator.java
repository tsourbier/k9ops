package io.k9ops.application.user;

import io.k9ops.domain.identity.PasswordPolicy;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

/** Generates a cryptographically random one-time password that satisfies the policy. */
@Component
public class TemporaryPasswordGenerator {

    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "!@#$%^&*-_=+?";
    private static final String ALL = LOWER + UPPER + DIGITS + SYMBOLS;
    private static final SecureRandom RANDOM = new SecureRandom();

    public String generate() {
        List<Character> characters = new ArrayList<>();
        characters.add(random(LOWER));
        characters.add(random(UPPER));
        characters.add(random(DIGITS));
        characters.add(random(SYMBOLS));
        for (int i = 4; i < 24; i++) {
            characters.add(random(ALL));
        }
        Collections.shuffle(characters, RANDOM);
        StringBuilder password = new StringBuilder(characters.size());
        characters.forEach(password::append);
        PasswordPolicy.validate(password.toString());
        return password.toString();
    }

    private char random(String alphabet) {
        return alphabet.charAt(RANDOM.nextInt(alphabet.length()));
    }
}
