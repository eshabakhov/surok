/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.security.Operation;
import java.util.List;
import java.util.Locale;

/**
 * All roles evaluated for one operation in the permission matrix.
 * For example, printing the collection compares school access with global access.
 *
 * @since 0.0.1
 */
public final class RlsMatrix implements Roles {

    /** Operation whose access is compared. */
    private final Operation operation;

    /** Requested language for role titles. */
    private final Locale locale;

    /**
     * New matrix roles.
     *
     * @param operation Operation whose access is compared
     * @param locale Requested language for role titles
     */
    public RlsMatrix(final Operation operation, final Locale locale) {
        this.operation = operation;
        this.locale = locale;
    }

    @Override
    public boolean contains(final RoleEnum role) {
        return this.list().stream().anyMatch(assigned -> role.name().equals(assigned.name()));
    }

    @Override
    public Role grant(final RoleEnum role) {
        throw new UnsupportedOperationException(
            String.format("Matrix roles cannot grant %s", role)
        );
    }

    @Override
    public List<Role> list() {
        return List.of(RoleEnum.values()).stream().<Role>map(
            role -> new RlMatrix(new RlNamed(role), this.operation, this.locale)
        ).toList();
    }

    @Override
    public void revoke(final long identity) {
        throw new UnsupportedOperationException(
            String.format("Matrix roles cannot revoke assignment %d", identity)
        );
    }

    @Override
    public <T> Media<T> print(final Media<T> media) throws Exception {
        return media.items("grant", this.list());
    }
}
