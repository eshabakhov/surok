/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import java.util.Collection;
import java.util.List;

/**
 * Immutable role assignments supplied in memory.
 * For example, {@code new RolesFake(List.of(new RoleNamed(Roles.RoleEnum.ANONYMOUS)))}
 * represents an anonymous visitor's role.
 *
 * @since 0.0.1
 */
public final class RolesFake implements Roles {

    /** Represented roles. */
    private final List<Role> items;

    /**
     * New roles with predefined assignments.
     *
     * @param items Represented assignments
     */
    public RolesFake(final Collection<Role> items) {
        this(List.copyOf(items));
    }

    /**
     * New roles backed by an immutable list.
     *
     * @param items Immutable assignments
     */
    private RolesFake(final List<Role> items) {
        this.items = items;
    }

    @Override
    public List<Role> list() {
        return this.items;
    }
}
