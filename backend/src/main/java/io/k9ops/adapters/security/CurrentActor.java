package io.k9ops.adapters.security;

import io.k9ops.application.security.ActorProvider;
import io.k9ops.application.security.CurrentUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Reads the principal resolved by {@link SessionAuthenticationFilter}. */
@Component
public class CurrentActor implements ActorProvider {

    @Override
    public CurrentUser current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentUser user)) {
            return null;
        }
        return user;
    }
}
