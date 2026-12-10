package io.k9ops.web.error;

import io.k9ops.application.audit.AuditService;
import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.audit.AuditAction;
import io.k9ops.domain.shared.ErrorCodes;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.stereotype.Component;

@Component
public class ApiAccessDeniedHandler implements AccessDeniedHandler {

    private final ProblemResponseWriter writer;
    private final ActorProvider actorProvider;
    private final AuditService auditService;

    public ApiAccessDeniedHandler(ProblemResponseWriter writer, ActorProvider actorProvider,
            AuditService auditService) {
        this.writer = writer;
        this.actorProvider = actorProvider;
        this.auditService = auditService;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException accessDeniedException) throws IOException {
        boolean csrfFailure = hasCause(accessDeniedException, InvalidCsrfTokenException.class)
                || hasCause(accessDeniedException, MissingCsrfTokenException.class)
                || accessDeniedException.getMessage() != null
                        && accessDeniedException.getMessage().toLowerCase().contains("csrf");
        CurrentUser current = actorProvider.current();
        if (!csrfFailure && current != null) {
            auditService.denied(current.auditActor(), AuditAction.AUTHZ_DENIED, "ENDPOINT",
                    request.getRequestURI(), Map.of("method", request.getMethod()));
        }
        if (csrfFailure) {
            writer.write(response, 403, ErrorCodes.CSRF_REJECTED, "CSRF validation failed",
                    "The request did not include a valid CSRF token.", 0);
            return;
        }
        writer.write(response, 403, ErrorCodes.AUTH_FORBIDDEN, "Forbidden",
                "You are not authorized to perform this action.", 0);
    }

    private boolean hasCause(Throwable throwable, Class<? extends Throwable> type) {
        Throwable current = throwable;
        while (current != null) {
            if (type.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
