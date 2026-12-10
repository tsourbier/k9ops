package io.k9ops.adapters.secrets.openbao;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.k9ops.application.port.SecretsProvider;
import io.k9ops.config.K9OpsProperties;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/** OpenBao KV v2 adapter. The token is supplied by the deployment and never logged. */
public class OpenBaoSecretsProvider implements SecretsProvider {

    private static final String PREFIX = "openbao://";

    private final K9OpsProperties.OpenBao config;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenBaoSecretsProvider(K9OpsProperties.OpenBao config, ObjectMapper objectMapper) {
        this.config = config;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public String put(String path, String plaintext) {
        requireConfigured();
        try {
            String body = objectMapper.writeValueAsString(
                    java.util.Map.of("data", java.util.Map.of("value", plaintext)));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/v1/" + mount() + "/data/" + normalize(path)))
                    .header("X-Vault-Token", config.getToken())
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .PUT(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw unavailable("OpenBao rejected the write with status " + response.statusCode());
            }
            return PREFIX + mount() + "/" + normalize(path);
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable("OpenBao is unavailable");
        }
    }

    @Override
    public Optional<String> get(String reference) {
        requireConfigured();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/v1/" + mount() + "/data/" + pathFromReference(reference)))
                    .header("X-Vault-Token", config.getToken())
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) {
                return Optional.empty();
            }
            if (response.statusCode() / 100 != 2) {
                throw unavailable("OpenBao rejected the read with status " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode value = root.path("data").path("data").path("value");
            return value.isTextual() ? Optional.of(value.asText()) : Optional.empty();
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable("OpenBao is unavailable");
        }
    }

    @Override
    public void delete(String reference) {
        requireConfigured();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/v1/" + mount() + "/metadata/" + pathFromReference(reference)))
                    .header("X-Vault-Token", config.getToken())
                    .timeout(Duration.ofSeconds(10))
                    .DELETE()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2 && response.statusCode() != 404) {
                throw unavailable("OpenBao rejected the delete with status " + response.statusCode());
            }
        } catch (DomainException e) {
            throw e;
        } catch (Exception e) {
            throw unavailable("OpenBao is unavailable");
        }
    }

    @Override
    public boolean isReachable() {
        if (config.getAddress() == null || config.getAddress().isBlank() || config.getToken().isBlank()) {
            return false;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl() + "/v1/sys/health"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            return status == 200 || status == 429 || status == 472 || status == 473;
        } catch (Exception e) {
            return false;
        }
    }

    private void requireConfigured() {
        if (config.getAddress() == null || config.getAddress().isBlank()) {
            throw unavailable("OpenBao address is not configured");
        }
        if (config.getToken() == null || config.getToken().isBlank()) {
            throw unavailable("OpenBao token is not configured");
        }
    }

    private String baseUrl() {
        return config.getAddress().endsWith("/")
                ? config.getAddress().substring(0, config.getAddress().length() - 1)
                : config.getAddress();
    }

    private String mount() {
        return config.getMount() == null || config.getMount().isBlank() ? "secret" : config.getMount();
    }

    private String normalize(String path) {
        return path.replaceAll("^/+", "");
    }

    private String pathFromReference(String reference) {
        if (reference == null) {
            throw unavailable("Secret reference is missing");
        }
        if (reference.startsWith(PREFIX)) {
            String withoutPrefix = reference.substring(PREFIX.length());
            int slash = withoutPrefix.indexOf('/');
            return slash < 0 ? withoutPrefix : withoutPrefix.substring(slash + 1);
        }
        return normalize(reference);
    }

    private DomainException unavailable(String message) {
        return new DomainException(ErrorCodes.SECRETS_UNAVAILABLE, message);
    }
}
