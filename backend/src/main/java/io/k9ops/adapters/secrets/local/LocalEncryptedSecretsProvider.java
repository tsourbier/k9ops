package io.k9ops.adapters.secrets.local;

import io.k9ops.application.port.SecretsProvider;
import io.k9ops.config.K9OpsProperties;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Development and CI secrets adapter. AES-256-GCM with a 32-byte key read from a
 * protected file. The provider refuses to operate if the key file is missing or
 * readable by group or others.
 */
public class LocalEncryptedSecretsProvider implements SecretsProvider {

    private static final String PREFIX = "local://";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final K9OpsProperties.Local config;

    public LocalEncryptedSecretsProvider(K9OpsProperties.Local config) {
        this.config = config;
    }

    @Override
    public String put(String path, String plaintext) {
        try {
            Path file = fileFor(path);
            Files.createDirectories(file.getParent());
            byte[] iv = new byte[IV_BYTES];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(ciphertext, 0, payload, iv.length, ciphertext.length);
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            Files.write(temporary, Base64.getEncoder().encode(payload));
            setOwnerOnly(temporary);
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            return PREFIX + path;
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable("Local secrets provider could not store the secret");
        }
    }

    @Override
    public Optional<String> get(String reference) {
        try {
            Path file = fileFor(reference);
            if (!Files.exists(file)) {
                return Optional.empty();
            }
            byte[] payload = Base64.getDecoder().decode(Files.readAllBytes(file));
            if (payload.length <= IV_BYTES) {
                return Optional.empty();
            }
            byte[] iv = new byte[IV_BYTES];
            System.arraycopy(payload, 0, iv, 0, IV_BYTES);
            byte[] ciphertext = new byte[payload.length - IV_BYTES];
            System.arraycopy(payload, IV_BYTES, ciphertext, 0, ciphertext.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            return Optional.of(new String(cipher.doFinal(ciphertext), java.nio.charset.StandardCharsets.UTF_8));
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable("Local secrets provider could not read the secret");
        }
    }

    @Override
    public void delete(String reference) {
        try {
            Files.deleteIfExists(fileFor(reference));
        } catch (IOException e) {
            throw unavailable("Local secrets provider could not delete the secret");
        }
    }

    @Override
    public boolean isReachable() {
        try {
            return Files.exists(keyFile()) && permissionsAreProtected(keyFile());
        } catch (Exception e) {
            return false;
        }
    }

    private SecretKeySpec key() throws IOException {
        Path keyFile = keyFile();
        if (!Files.exists(keyFile)) {
            throw unavailable("Local secrets key file is missing");
        }
        if (!permissionsAreProtected(keyFile)) {
            throw unavailable("Local secrets key file must not be readable by group or others");
        }
        byte[] key = Files.readAllBytes(keyFile);
        if (key.length != 32) {
            throw unavailable("Local secrets key must be exactly 32 bytes");
        }
        return new SecretKeySpec(key, "AES");
    }

    private boolean permissionsAreProtected(Path path) throws IOException {
        Set<PosixFilePermission> permissions = Files.getPosixFilePermissions(path);
        return !permissions.contains(PosixFilePermission.GROUP_READ)
                && !permissions.contains(PosixFilePermission.GROUP_WRITE)
                && !permissions.contains(PosixFilePermission.GROUP_EXECUTE)
                && !permissions.contains(PosixFilePermission.OTHERS_READ)
                && !permissions.contains(PosixFilePermission.OTHERS_WRITE)
                && !permissions.contains(PosixFilePermission.OTHERS_EXECUTE);
    }

    private void setOwnerOnly(Path path) throws IOException {
        Files.setPosixFilePermissions(path, Set.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE));
    }

    private Path keyFile() {
        return Path.of(config.getKeyFile() == null || config.getKeyFile().isBlank()
                ? "k9ops-local.key"
                : config.getKeyFile());
    }

    private Path fileFor(String reference) {
        String path = reference == null ? "" : reference;
        if (path.startsWith(PREFIX)) {
            path = path.substring(PREFIX.length());
        }
        String safe = path.replaceAll("[^A-Za-z0-9._-]", "_");
        return Path.of(config.getDirectory()).resolve(safe + ".enc");
    }

    private DomainException unavailable(String message) {
        return new DomainException(ErrorCodes.SECRETS_UNAVAILABLE, message);
    }
}
