package io.k9ops.contract;

import static org.assertj.core.api.Assertions.assertThat;

import io.k9ops.integration.AbstractIntegrationTest;
import java.io.InputStream;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

/** Fails if a path in the reviewed contract is not implemented by a controller. */
class OpenApiContractTest extends AbstractIntegrationTest {

    @Autowired
    @org.springframework.beans.factory.annotation.Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    @Test
    @SuppressWarnings("unchecked")
    void everyReviewedApiPathIsMapped() throws Exception {
        Map<String, Object> document;
        try (InputStream input = getClass().getResourceAsStream(
                "/../../../../../../specs/001-install-auth-foundation/contracts/openapi.yaml")) {
            if (input == null) {
                java.nio.file.Path path = java.nio.file.Path.of(
                        "../specs/001-install-auth-foundation/contracts/openapi.yaml");
                document = new Yaml().load(java.nio.file.Files.newInputStream(path));
            } else {
                document = new Yaml().load(input);
            }
        }
        Map<String, Object> paths = (Map<String, Object>) document.get("paths");
        Set<String> mapped = new LinkedHashSet<>();
        handlerMapping.getHandlerMethods().forEach((info, method) -> mapped.addAll(info.getPatternValues()));

        for (String path : paths.keySet()) {
            if (path.startsWith("/actuator/")) {
                continue;
            }
            assertThat(mapped).as("contract path %s is implemented", path).contains(path);
        }
    }
}
