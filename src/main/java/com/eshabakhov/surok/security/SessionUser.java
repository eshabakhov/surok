/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security;

import com.eshabakhov.surok.user.UrAcAuth;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.user.OAuth2User;

/**
 * Local identity shared by password and OAuth sessions.
 *
 * @param uid Stable account identifier
 * @param username Login name
 * @param roles Authorities at login, used by Spring's authentication token
 * @since 0.0.1
 */
record SessionUser(long uid, String username, List<GrantedAuthority> roles)
    implements OAuth2User, Serializable {

    @Override
    public String getName() {
        return this.username;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return this.roles;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return Map.of();
    }

    /**
     * Copy the identity of an authenticated account.
     *
     * @param actor Account being authenticated
     * @return Session principal
     */
    static SessionUser from(final UrAcAuth actor) {
        return new SessionUser(
            actor.uid(), actor.getUsername(), List.copyOf(actor.getAuthorities())
        );
    }
}
