/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import lombok.EqualsAndHashCode;

/**
 * Persisted role assignment in a global or school account.
 *
 * @since 0.0.1
 */
@EqualsAndHashCode
final class RoleAssigned implements Role {

    /** Assignment identifier. */
    private final long id;

    /** Assigned role name. */
    private final String name;

    /**
     * New role assignment.
     *
     * @param id Assignment identifier within the account's scope
     * @param name Assigned role name
     */
    RoleAssigned(final long id, final String name) {
        this.id = id;
        this.name = name;
    }

    @Override
    public long uid() {
        return this.id;
    }

    @Override
    public String name() {
        return this.name;
    }
}
