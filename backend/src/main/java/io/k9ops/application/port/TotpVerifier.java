package io.k9ops.application.port;

import java.time.Instant;

public interface TotpVerifier {

    String generateSecret();

    boolean verify(String secret, String code, Instant at);

    String otpauthUri(String issuer, String accountName, String secret);
}
