package com.twinspace.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component("userAccess")
public class UserAccessAuthorization {
    public boolean canAccess(Long userId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))) {
            return true;
        }
        return authentication.getPrincipal() instanceof AuthenticatedUser user
            && user.id().equals(userId);
    }
}
