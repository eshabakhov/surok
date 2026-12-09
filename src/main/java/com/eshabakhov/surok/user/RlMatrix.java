/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.user;

import com.eshabakhov.surok.Media;
import com.eshabakhov.surok.UrAccount;
import com.eshabakhov.surok.security.Operation;
import com.eshabakhov.surok.security.permission.Permission;
import java.util.Locale;
import java.util.ResourceBundle;

/**
 * Role decorated with its translated title and access scope for an operation.
 * For example, the same director role has school access to buildings but no federal editing rights.
 *
 * @since 0.0.1
 */
public final class RlMatrix implements Role {

    /** Represented role. */
    private final Role origin;

    /** Evaluated operation. */
    private final Operation operation;

    /** Requested language for role titles. */
    private final Locale locale;

    /**
     * New role in an operation matrix.
     *
     * @param origin Represented role
     * @param operation Evaluated operation
     * @param locale Requested language for role titles
     */
    public RlMatrix(final Role origin, final Operation operation, final Locale locale) {
        this.origin = origin;
        this.operation = operation;
        this.locale = locale;
    }

    @Override
    public long uid() {
        return this.origin.uid();
    }

    @Override
    public String name() {
        return this.origin.name();
    }

    @Override
    public <T> Media<T> print(final Media<T> media) {
        final Roles.RoleEnum role = Roles.RoleEnum.valueOf(this.name());
        final Permission own;
        final Permission external;
        if (role == Roles.RoleEnum.ANONYMOUS) {
            own = this.operation.permission(new UrAnonymous());
            external = own;
        } else {
            final UrAccount actor = new UrAcRole(1L, role);
            own = this.operation.permission(actor, actor.schools());
            external = this.operation.permission(actor, new UrAcRole(2L, role).schools());
        }
        final boolean allowed = own.allows();
        final String scope;
        if (allowed && external.allows()) {
            scope = "all";
        } else if (allowed) {
            scope = "school";
        } else {
            scope = "denied";
        }
        return media.with("role", this.name()).with(
            "title", ResourceBundle.getBundle("localization.roles", this.locale)
                .getString(this.name())
        ).with("scope", scope);
    }
}
