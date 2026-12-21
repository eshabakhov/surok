/*
 * © 2025-2026 Eset Shabakhov. Surok
 */
package com.eshabakhov.surok.security.permission;

import com.eshabakhov.surok.user.Roles;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Permission granted by any expected role among current scoped assignments.
 * For example, a director's role applies only within the supplied school.
 *
 * @since 0.0.1
 */
public final class PermissionAssigned implements Permission {

    /** Evaluation using current assignments. */
    private final BooleanSupplier check;

    /**
     * New permission without a school context.
     *
     * @param global Current global roles
     * @param expected Permitted roles
     */
    public PermissionAssigned(final Roles global, final Set<Roles.RoleEnum> expected) {
        this(
            () -> expected.stream().filter(
                role -> role == Roles.RoleEnum.ADMIN || role == Roles.RoleEnum.ANONYMOUS
            ).anyMatch(global::contains)
        );
    }

    /**
     * New permission with account and target-school roles.
     *
     * @param global Current global roles
     * @param local Current roles in the target school
     * @param expected Permitted roles
     */
    public PermissionAssigned(
        final Roles global, final Supplier<Roles> local, final Set<Roles.RoleEnum> expected
    ) {
        this(
            () -> expected.contains(Roles.RoleEnum.ADMIN) && global.contains(Roles.RoleEnum.ADMIN)
                || expected.stream().anyMatch(local.get()::contains)
        );
    }

    /**
     * New permission evaluated on demand.
     *
     * @param check Assignment check
     */
    private PermissionAssigned(final BooleanSupplier check) {
        this.check = check;
    }

    @Override
    public boolean allows() {
        return this.check.getAsBoolean();
    }
}
