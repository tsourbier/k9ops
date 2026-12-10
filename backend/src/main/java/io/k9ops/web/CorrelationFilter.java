package io.k9ops.web;

import io.k9ops.application.audit.CorrelationContext;
import io.k9ops.domain.shared.UuidV7;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Assigns a correlation ID to every request and propagates it to logs and audit. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {

    private static final Pattern VALID = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    private final ClientAddressResolver addressResolver;

    public CorrelationFilter(ClientAddressResolver addressResolver) {
        this.addressResolver = addressResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String inbound = request.getHeader("X-Correlation-ID");
        boolean trusted = addressResolver.isTrusted(request.getRemoteAddr());
        String correlationId = trusted && inbound != null && VALID.matcher(inbound).matches()
                ? inbound
                : UuidV7.generateString();
        CorrelationContext.set(correlationId);
        MDC.put("correlationId", correlationId);
        response.setHeader("X-Correlation-ID", correlationId);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove("correlationId");
            CorrelationContext.clear();
        }
    }
}
