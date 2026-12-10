package io.k9ops.adapters.security;

import io.k9ops.application.auth.ResolvedSession;
import io.k9ops.application.auth.SessionService;
import io.k9ops.application.security.CurrentUser;
import io.k9ops.domain.identity.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Resolves the opaque session cookie on every request and reloads the user so
 * role and active-status changes take effect immediately. Restricted session
 * states receive only the RESTRICTED authority.
 */
@Component
public class SessionAuthenticationFilter extends OncePerRequestFilter {

    private final SessionService sessionService;
    private final String cookieName;

    public SessionAuthenticationFilter(
            SessionService sessionService,
            @org.springframework.beans.factory.annotation.Value("${k9ops.security.cookie-name:K9OPS_SESSION}") String cookieName) {
        this.sessionService = sessionService;
        this.cookieName = cookieName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SecurityContextHolder.clearContext();
        String token = readCookie(request);
        if (token != null) {
            sessionService.resolve(token).ifPresent(resolved -> authenticate(resolved, request));
        }
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticate(ResolvedSession resolved, HttpServletRequest request) {
        User user = resolved.user();
        CurrentUser principal = new CurrentUser(
                user.id(), user.email(), user.displayName(), user.role(),
                resolved.session().id(), resolved.session().state());
        List<SimpleGrantedAuthority> authorities = resolved.session().state().isActive()
                ? List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()))
                : List.of(new SimpleGrantedAuthority("ROLE_RESTRICTED"));
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        request.setAttribute("k9ops.session", resolved.session());
        request.setAttribute("k9ops.currentUser", principal);
    }

    private String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (cookieName.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
